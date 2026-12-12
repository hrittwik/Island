package dev.rik.island.data

enum class ChargeSource { None, Wall, Usb, Wireless, Dock }

data class BatteryStatus(
    val levelPercent: Int,
    val source: ChargeSource,
    val full: Boolean,
    /** A `BatteryManager.BATTERY_HEALTH_*` value. */
    val health: Int,
    val temperatureC: Float,
    /** Null when the device gives no estimate. */
    val chargeTimeRemainingMs: Long?,
) {
    val plugged: Boolean get() = source != ChargeSource.None
}

enum class BatteryAlertKind { Plugged, Unplugged, Low }

/** [id] makes repeated alerts of the same kind distinct, so each one restarts its own timer. */
data class BatteryAlert(val kind: BatteryAlertKind, val id: Long)
