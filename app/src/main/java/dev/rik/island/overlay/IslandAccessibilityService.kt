package dev.rik.island.overlay

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.KeyguardManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import dev.rik.island.battery.BatteryMonitor
import dev.rik.island.data.IslandRepository
import dev.rik.island.settings.IslandPrefs
import dev.rik.island.settings.IslandSettings
import dev.rik.island.ui.Island
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * Hosts the island. An accessibility overlay is the only public window type that reliably
 * draws over the status bar and camera cutout without SYSTEM_ALERT_WINDOW.
 */
class IslandAccessibilityService : AccessibilityService() {

    private val scope = MainScope()
    private val lifecycleOwner = OverlayLifecycleOwner()
    private val anchor = MutableStateFlow<CutoutAnchor?>(null)
    private lateinit var windowManager: WindowManager
    private lateinit var controller: IslandController
    private var islandView: ComposeView? = null
    private lateinit var batteryMonitor: BatteryMonitor

    /** Lock state drives lock-screen redaction of notification content. */
    private val lockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = publishLockState()
    }

    override fun onServiceConnected() {
        windowManager = getSystemService(WindowManager::class.java)
        controller = IslandController(scope, ::sendIntent)
        lifecycleOwner.start()
        anchor.value = locateCutout(windowManager)

        val lockEvents = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        registerReceiver(lockReceiver, lockEvents, RECEIVER_NOT_EXPORTED)
        publishLockState()
        batteryMonitor = BatteryMonitor(this).also { it.start() }

        scope.launch {
            combine(anchor.filterNotNull(), IslandSettings.state, ::Pair).collect { (cutout, prefs) ->
                if (prefs.enabled) showIsland(cutout, prefs) else hideIsland()
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::windowManager.isInitialized) anchor.value = locateCutout(windowManager)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        // onDestroy can run without onServiceConnected (e.g. the user disables it mid-bind).
        if (::controller.isInitialized) {
            unregisterReceiver(lockReceiver)
            batteryMonitor.stop()
        }
        hideIsland()
        scope.cancel()
        lifecycleOwner.destroy()
        super.onDestroy()
    }

    private fun showIsland(cutout: CutoutAnchor, prefs: IslandPrefs) {
        val params = layoutParams(cutout, prefs)
        val existing = islandView
        if (existing == null) {
            val view = createIslandView()
            windowManager.addView(view, params)
            islandView = view
        } else {
            windowManager.updateViewLayout(existing, params)
        }
    }

    private fun hideIsland() {
        islandView?.let(windowManager::removeView)
        islandView = null
    }

    @SuppressLint("ClickableViewAccessibility") // ACTION_OUTSIDE is not a click.
    private fun createIslandView() = ComposeView(this).apply {
        setViewTreeLifecycleOwner(lifecycleOwner)
        setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE) controller.onOutsideTouch()
            false
        }
        setContent {
            val state by controller.state.collectAsState()
            val prefs by IslandSettings.state.collectAsState()
            val cutout by anchor.collectAsState()
            val density = LocalDensity.current
            cutout?.let {
                Island(state, islandDimens(it, prefs, density), prefs.animationSpeed, controller)
            }
        }
    }

    /** The window wraps the pill only, so touches beside it reach the app underneath. */
    private fun layoutParams(cutout: CutoutAnchor, prefs: IslandPrefs): WindowManager.LayoutParams {
        val density = Density(this)
        val compactHeightPx = with(density) { islandDimens(cutout, prefs, density).compactHeight.roundToPx() }
        val offsetX = with(density) { prefs.offsetXDp.dp.roundToPx() }
        val offsetY = with(density) { prefs.offsetYDp.dp.roundToPx() }

        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = cutout.centerX - cutout.screenWidth / 2 + offsetX
            // Centre the compact pill vertically on the camera; expansion grows downwards from here.
            y = (cutout.top + cutout.height / 2 - compactHeightPx / 2 + offsetY).coerceAtLeast(0)
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            fitInsetsTypes = 0
            title = "Island"
        }
    }

    private fun publishLockState() {
        IslandRepository.setDeviceLocked(getSystemService(KeyguardManager::class.java).isKeyguardLocked)
    }

    private fun sendIntent(intent: PendingIntent) {
        val options = ActivityOptions.makeBasic()
            .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            .toBundle()
        try {
            intent.send(this, 0, null, null, null, null, options)
        } catch (e: PendingIntent.CanceledException) {
            Log.w(TAG, "Notification's intent was already cancelled", e)
        }
    }

    private companion object {
        const val TAG = "IslandService"
    }
}
