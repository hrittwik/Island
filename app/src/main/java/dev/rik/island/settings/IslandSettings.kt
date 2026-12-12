package dev.rik.island.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class IslandPrefs(
    val enabled: Boolean = true,
    val autoCollapseSeconds: Int = 4,
    val animationSpeed: Float = 1f,
    val widthScale: Float = 1f,
    val heightScale: Float = 1f,
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 0f,
    val musicEnabled: Boolean = true,
    val showContentWhenLocked: Boolean = false,
    val batteryAlertsEnabled: Boolean = true,
)

/** App-wide settings. Both services run in the app process, so one StateFlow keeps them in sync. */
object IslandSettings {
    private const val FILE = "island_settings"
    private const val ENABLED = "enabled"
    private const val AUTO_COLLAPSE = "auto_collapse_seconds"
    private const val ANIMATION_SPEED = "animation_speed"
    private const val WIDTH_SCALE = "width_scale"
    private const val HEIGHT_SCALE = "height_scale"
    private const val OFFSET_X = "offset_x_dp"
    private const val OFFSET_Y = "offset_y_dp"
    private const val MUSIC = "music_enabled"
    private const val CONTENT_WHEN_LOCKED = "show_content_when_locked"
    private const val BATTERY_ALERTS = "battery_alerts_enabled"

    private lateinit var prefs: SharedPreferences
    private val _state = MutableStateFlow(IslandPrefs())
    val state: StateFlow<IslandPrefs> = _state.asStateFlow()

    fun init(context: Context) {
        prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        _state.value = read()
    }

    fun update(transform: (IslandPrefs) -> IslandPrefs) {
        val next = transform(_state.value)
        _state.value = next
        prefs.edit {
            putBoolean(ENABLED, next.enabled)
            putInt(AUTO_COLLAPSE, next.autoCollapseSeconds)
            putFloat(ANIMATION_SPEED, next.animationSpeed)
            putFloat(WIDTH_SCALE, next.widthScale)
            putFloat(HEIGHT_SCALE, next.heightScale)
            putFloat(OFFSET_X, next.offsetXDp)
            putFloat(OFFSET_Y, next.offsetYDp)
            putBoolean(MUSIC, next.musicEnabled)
            putBoolean(CONTENT_WHEN_LOCKED, next.showContentWhenLocked)
            putBoolean(BATTERY_ALERTS, next.batteryAlertsEnabled)
        }
    }

    private fun read(): IslandPrefs {
        val defaults = IslandPrefs()
        return IslandPrefs(
            enabled = prefs.getBoolean(ENABLED, defaults.enabled),
            autoCollapseSeconds = prefs.getInt(AUTO_COLLAPSE, defaults.autoCollapseSeconds),
            animationSpeed = prefs.getFloat(ANIMATION_SPEED, defaults.animationSpeed),
            widthScale = prefs.getFloat(WIDTH_SCALE, defaults.widthScale),
            heightScale = prefs.getFloat(HEIGHT_SCALE, defaults.heightScale),
            offsetXDp = prefs.getFloat(OFFSET_X, defaults.offsetXDp),
            offsetYDp = prefs.getFloat(OFFSET_Y, defaults.offsetYDp),
            musicEnabled = prefs.getBoolean(MUSIC, defaults.musicEnabled),
            showContentWhenLocked = prefs.getBoolean(CONTENT_WHEN_LOCKED, defaults.showContentWhenLocked),
            batteryAlertsEnabled = prefs.getBoolean(BATTERY_ALERTS, defaults.batteryAlertsEnabled),
        )
    }
}
