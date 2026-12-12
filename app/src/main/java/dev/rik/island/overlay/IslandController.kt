package dev.rik.island.overlay

import android.app.PendingIntent
import dev.rik.island.data.BatteryAlert
import dev.rik.island.data.BatteryStatus
import dev.rik.island.data.CallInfo
import dev.rik.island.data.IslandNotification
import dev.rik.island.data.IslandRepository
import dev.rik.island.data.MediaInfo
import dev.rik.island.settings.IslandSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

sealed interface IslandUiState {
    val expanded: Boolean

    data object Idle : IslandUiState {
        override val expanded = false
    }

    data class Media(val media: MediaInfo, override val expanded: Boolean) : IslandUiState

    /** [redacted]: device is locked and the notification isn't public, so show only the app name. */
    data class Banner(
        val notification: IslandNotification,
        override val expanded: Boolean,
        val redacted: Boolean,
    ) : IslandUiState

    /** Incoming calls are always shown as a card, so [expanded] only applies to ongoing calls. */
    data class Call(val call: CallInfo, override val expanded: Boolean) : IslandUiState

    data class Battery(val alert: BatteryAlert, val status: BatteryStatus, override val expanded: Boolean) : IslandUiState
}

/**
 * Turns repository data and user gestures into what the island shows.
 * Priority: incoming call > banner > battery alert > ongoing call > music > idle (SPEC 3.6a).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class IslandController(
    scope: CoroutineScope,
    private val sendIntent: (PendingIntent) -> Unit,
) {
    /** Which activity the user expanded. Expansion follows the activity, not the slot. */
    private val expandedId = MutableStateFlow<String?>(null)

    /** Media is shown while playing, and for a grace period after pausing so the user can resume. */
    private val visibleMedia: Flow<MediaInfo?> =
        combine(IslandRepository.media, IslandSettings.state.map { it.musicEnabled }.distinctUntilChanged()) { media, enabled ->
            media.takeIf { enabled }
        }.transformLatest { media ->
            emit(media)
            if (media != null && !media.isPlaying) {
                delay(PAUSED_MEDIA_GRACE_MS)
                emit(null)
            }
        }

    private val visibleBanner: Flow<Pair<IslandNotification, Boolean>?> = combine(
        IslandRepository.notification,
        IslandRepository.deviceLocked,
        IslandSettings.state.map { it.showContentWhenLocked }.distinctUntilChanged(),
    ) { notification, locked, showWhenLocked ->
        notification?.let { it to (locked && it.isPrivate && !showWhenLocked) }
    }

    private val visibleBattery: Flow<Pair<BatteryAlert, BatteryStatus>?> = combine(
        IslandRepository.batteryAlert,
        IslandRepository.battery,
        IslandSettings.state.map { it.batteryAlertsEnabled }.distinctUntilChanged(),
    ) { alert, status, enabled ->
        if (alert != null && status != null && enabled) alert to status else null
    }

    val state: StateFlow<IslandUiState> = combine(
        IslandRepository.call,
        visibleBanner,
        visibleBattery,
        visibleMedia,
        expandedId,
    ) { call, banner, battery, media, expanded ->
        when {
            call != null && call.incoming -> IslandUiState.Call(call, expanded = false)
            banner != null -> IslandUiState.Banner(banner.first, expanded == banner.first.key, redacted = banner.second)
            battery != null -> IslandUiState.Battery(battery.first, battery.second, expanded == BATTERY_ID)
            call != null -> IslandUiState.Call(call, expanded == callId(call))
            media != null -> IslandUiState.Media(media, expanded == MEDIA_ID)
            else -> IslandUiState.Idle
        }
    }.stateIn(scope, SharingStarted.Eagerly, IslandUiState.Idle)

    init {
        autoCollapse(
            scope,
            key = { (it as? IslandUiState.Banner)?.takeUnless { banner -> banner.expanded }?.notification?.key },
            durationMs = { IslandSettings.state.value.autoCollapseSeconds * 1_000L },
            clear = IslandRepository::clear,
        )
        autoCollapse(
            scope,
            key = { (it as? IslandUiState.Battery)?.takeUnless { battery -> battery.expanded }?.alert?.id },
            durationMs = { BATTERY_ALERT_MS },
            clear = IslandRepository::clearBatteryAlert,
        )
    }

    /**
     * Clears a transient item after [durationMs] while it's on screen and collapsed.
     * Keyed on the item alone, so unrelated state changes (e.g. media position) don't restart the timer.
     */
    private fun autoCollapse(scope: CoroutineScope, key: (IslandUiState) -> Any?, durationMs: () -> Long, clear: () -> Unit) {
        scope.launch {
            state.map(key).distinctUntilChanged().collectLatest { visibleKey ->
                if (visibleKey != null) {
                    delay(durationMs())
                    clear()
                }
            }
        }
    }

    fun onTap() {
        when (val current = state.value) {
            IslandUiState.Idle -> Unit
            is IslandUiState.Banner ->
                if (current.expanded) open(current.notification) else expand(current)
            is IslandUiState.Media ->
                if (current.expanded) openAndCollapse(current.media.sessionActivity) else expand(current)
            is IslandUiState.Call ->
                if (current.call.incoming || current.expanded) openAndCollapse(current.call.contentIntent) else expand(current)
            is IslandUiState.Battery ->
                if (current.expanded) expandedId.value = null else expand(current)
        }
    }

    fun onLongPress() {
        val current = state.value
        if (current !is IslandUiState.Call || !current.call.incoming) expand(current)
    }

    fun onOutsideTouch() {
        expandedId.value = null
    }

    fun open(notification: IslandNotification) {
        openAndCollapse(notification.contentIntent)
        if (notification.autoCancel) IslandRepository.dismiss(notification) else IslandRepository.clear()
    }

    fun dismiss(notification: IslandNotification) {
        expandedId.value = null
        IslandRepository.dismiss(notification)
    }

    fun togglePlayback(media: MediaInfo) {
        if (media.isPlaying) media.controls.pause() else media.controls.play()
    }

    fun skipNext(media: MediaInfo) = media.controls.skipToNext()

    fun skipPrevious(media: MediaInfo) = media.controls.skipToPrevious()

    fun answer(call: CallInfo) {
        call.answerIntent?.let(sendIntent)
    }

    fun decline(call: CallInfo) {
        call.declineIntent?.let(sendIntent)
    }

    fun hangUp(call: CallInfo) {
        call.hangUpIntent?.let(sendIntent)
        expandedId.value = null
    }

    private fun expand(state: IslandUiState) {
        expandedId.value = when (state) {
            IslandUiState.Idle -> null
            is IslandUiState.Banner -> state.notification.key
            is IslandUiState.Media -> MEDIA_ID
            is IslandUiState.Call -> callId(state.call)
            is IslandUiState.Battery -> BATTERY_ID
        }
    }

    private fun openAndCollapse(intent: PendingIntent?) {
        intent?.let(sendIntent)
        expandedId.value = null
    }

    private fun callId(call: CallInfo) = "call:${call.key}"

    private companion object {
        const val MEDIA_ID = "media"
        const val BATTERY_ID = "battery"
        const val PAUSED_MEDIA_GRACE_MS = 30_000L
        const val BATTERY_ALERT_MS = 3_500L
    }
}
