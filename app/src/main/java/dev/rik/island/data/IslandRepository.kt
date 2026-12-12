package dev.rik.island.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Hand-off point between the notification listener and the overlay, which run as separate services. */
object IslandRepository {
    private val _media = MutableStateFlow<MediaInfo?>(null)
    val media: StateFlow<MediaInfo?> = _media.asStateFlow()

    private val _call = MutableStateFlow<CallInfo?>(null)
    val call: StateFlow<CallInfo?> = _call.asStateFlow()

    private val _battery = MutableStateFlow<BatteryStatus?>(null)
    val battery: StateFlow<BatteryStatus?> = _battery.asStateFlow()

    private val _batteryAlert = MutableStateFlow<BatteryAlert?>(null)
    val batteryAlert: StateFlow<BatteryAlert?> = _batteryAlert.asStateFlow()

    private val _deviceLocked = MutableStateFlow(false)
    val deviceLocked: StateFlow<Boolean> = _deviceLocked.asStateFlow()

    private val _notification = MutableStateFlow<IslandNotification?>(null)
    val notification: StateFlow<IslandNotification?> = _notification.asStateFlow()

    private val _dismissRequests = MutableSharedFlow<String>(extraBufferCapacity = 8)

    /** Keys the listener should cancel in the system shade. */
    val dismissRequests: SharedFlow<String> = _dismissRequests.asSharedFlow()

    fun show(notification: IslandNotification) {
        _notification.value = notification
    }

    fun onRemovedFromShade(key: String) {
        _notification.update { if (it?.key == key) null else it }
    }

    fun clear() {
        _notification.value = null
    }

    fun dismiss(notification: IslandNotification) {
        clear()
        _dismissRequests.tryEmit(notification.key)
    }

    fun setMedia(media: MediaInfo?) {
        _media.value = media
    }

    fun setDeviceLocked(locked: Boolean) {
        _deviceLocked.value = locked
    }

    fun setCall(call: CallInfo) {
        _call.value = call
    }

    fun onCallRemoved(key: String) {
        _call.update { if (it?.key == key) null else it }
    }

    fun setBattery(status: BatteryStatus) {
        _battery.value = status
    }

    fun showBatteryAlert(alert: BatteryAlert) {
        _batteryAlert.value = alert
    }

    fun clearBatteryAlert() {
        _batteryAlert.value = null
    }
}
