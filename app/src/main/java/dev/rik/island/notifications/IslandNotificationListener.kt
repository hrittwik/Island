package dev.rik.island.notifications

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Person
import android.content.ComponentName
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.graphics.drawable.toBitmap
import dev.rik.island.data.CallInfo
import dev.rik.island.data.IslandNotification
import dev.rik.island.data.IslandRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch

class IslandNotificationListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Keys already shown, so `only-alert-once` updates (e.g. a growing chat thread) don't re-pop the island. */
    private val alertedKeys = mutableSetOf<String>()

    private var mediaTracker: MediaSessionTracker? = null

    override fun onListenerConnected() {
        scope.launch {
            IslandRepository.dismissRequests.collect { key -> cancelNotification(key) }
        }
        mediaTracker = MediaSessionTracker(this, ComponentName(this, IslandNotificationListener::class.java))
            .also { it.start() }
    }

    override fun onListenerDisconnected() {
        scope.coroutineContext.cancelChildren()
        mediaTracker?.stop()
        mediaTracker = null
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        sbn.toCallInfo()?.let {
            IslandRepository.setCall(it)
            return
        }
        if (!shouldShow(sbn)) return
        val notification = sbn.toIslandNotification() ?: return
        if (isSensitiveContent(notification.title, notification.text)) return
        alertedKeys += sbn.key
        IslandRepository.show(notification)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        alertedKeys -= sbn.key
        IslandRepository.onRemovedFromShade(sbn.key)
        IslandRepository.onCallRemoved(sbn.key)
    }

    private fun shouldShow(sbn: StatusBarNotification): Boolean {
        val flags = sbn.notification.flags
        val isGroupSummary = flags and Notification.FLAG_GROUP_SUMMARY != 0
        val isRepeatAlert = flags and Notification.FLAG_ONLY_ALERT_ONCE != 0 && sbn.key in alertedKeys
        // Players keep a dismissible media notification when paused; the music view already covers it.
        val isMedia = sbn.notification.extras.containsKey(Notification.EXTRA_MEDIA_SESSION) ||
            sbn.notification.category == Notification.CATEGORY_TRANSPORT
        return !sbn.isOngoing &&
            !isGroupSummary &&
            !isRepeatAlert &&
            !isMedia &&
            isImportantEnough(sbn.key)
    }

    private fun isImportantEnough(key: String): Boolean {
        val ranking = Ranking()
        val found = currentRanking?.getRanking(key, ranking) == true
        return !found || ranking.importance >= NotificationManager.IMPORTANCE_DEFAULT
    }

    private fun StatusBarNotification.toIslandNotification(): IslandNotification? {
        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return null

        return IslandNotification(
            key = key,
            packageName = packageName,
            appName = appLabel(packageName),
            title = title,
            text = text,
            icon = loadIcon(this),
            contentIntent = notification.contentIntent,
            autoCancel = notification.flags and Notification.FLAG_AUTO_CANCEL != 0,
            isPrivate = notification.visibility != Notification.VISIBILITY_PUBLIC,
        )
    }

    /**
     * Calls come from the dialer's notification, so no phone permissions are needed.
     * CallStyle (Google Phone, WhatsApp) carries the caller and quick actions; other dialers get a plain fallback.
     */
    private fun StatusBarNotification.toCallInfo(): CallInfo? {
        val extras = notification.extras
        val isCallStyle = extras.getString(Notification.EXTRA_TEMPLATE) == Notification.CallStyle::class.java.name
        if (!isCallStyle && notification.category != Notification.CATEGORY_CALL) return null

        val person = extras.getParcelable(Notification.EXTRA_CALL_PERSON, Person::class.java)
        val answerIntent = extras.getParcelable(Notification.EXTRA_ANSWER_INTENT, PendingIntent::class.java)
        val photo = person?.icon?.loadDrawable(this@IslandNotificationListener)
            ?: notification.getLargeIcon()?.loadDrawable(this@IslandNotificationListener)

        return CallInfo(
            key = key,
            appName = appLabel(packageName),
            callerName = person?.name?.toString()
                ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
            photo = photo?.toBitmap(ICON_SIZE_PX, ICON_SIZE_PX),
            // CallStyle.forIncomingCall is the only variant with an answer action.
            incoming = if (isCallStyle) answerIntent != null else notification.fullScreenIntent != null,
            startedAtMs = notification.`when`.takeIf { extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) && it > 0 },
            answerIntent = answerIntent,
            declineIntent = extras.getParcelable(Notification.EXTRA_DECLINE_INTENT, PendingIntent::class.java),
            hangUpIntent = extras.getParcelable(Notification.EXTRA_HANG_UP_INTENT, PendingIntent::class.java),
            contentIntent = notification.contentIntent,
        )
    }

    /** Prefers the sender's photo (large icon), falling back to the app icon. */
    private fun loadIcon(sbn: StatusBarNotification): Bitmap? {
        val drawable: Drawable? = sbn.notification.getLargeIcon()?.loadDrawable(this) ?: appIcon(sbn.packageName)
        return drawable?.toBitmap(ICON_SIZE_PX, ICON_SIZE_PX)
    }

    private fun appIcon(pkg: String): Drawable? = try {
        packageManager.getApplicationIcon(pkg)
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }

    private fun appLabel(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        pkg
    }

    private companion object {
        const val ICON_SIZE_PX = 128
    }
}
