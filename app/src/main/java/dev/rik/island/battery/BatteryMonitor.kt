package dev.rik.island.battery

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.SystemClock
import dev.rik.island.data.BatteryAlert
import dev.rik.island.data.BatteryAlertKind
import dev.rik.island.data.BatteryStatus
import dev.rik.island.data.ChargeSource
import dev.rik.island.data.IslandRepository

/**
 * Publishes battery status and alerts from the sticky `ACTION_BATTERY_CHANGED` broadcast — no polling.
 * Alerts come from transitions between consecutive updates, so the first update after [start] is silent.
 */
class BatteryMonitor(private val context: Context) {

    private val batteryManager = context.getSystemService(BatteryManager::class.java)
    private var previous: BatteryStatus? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = onBatteryChanged(intent)
    }

    fun start() {
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), Context.RECEIVER_NOT_EXPORTED)
    }

    fun stop() {
        context.unregisterReceiver(receiver)
        previous = null
    }

    private fun onBatteryChanged(intent: Intent) {
        val status = intent.toBatteryStatus() ?: return
        IslandRepository.setBattery(status)
        val last = previous
        previous = status
        if (last == null) return

        val alert = when {
            status.plugged && !last.plugged -> BatteryAlertKind.Plugged
            !status.plugged && last.plugged -> BatteryAlertKind.Unplugged
            !status.plugged && LOW_LEVELS.any { status.levelPercent <= it && last.levelPercent > it } -> BatteryAlertKind.Low
            else -> null
        }
        alert?.let { IslandRepository.showBatteryAlert(BatteryAlert(it, SystemClock.elapsedRealtime())) }
    }

    private fun Intent.toBatteryStatus(): BatteryStatus? {
        val level = getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return null

        val source = when (getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)) {
            BatteryManager.BATTERY_PLUGGED_AC -> ChargeSource.Wall
            BatteryManager.BATTERY_PLUGGED_USB -> ChargeSource.Usb
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> ChargeSource.Wireless
            BatteryManager.BATTERY_PLUGGED_DOCK -> ChargeSource.Dock
            else -> ChargeSource.None
        }
        return BatteryStatus(
            levelPercent = level * 100 / scale,
            source = source,
            full = getIntExtra(BatteryManager.EXTRA_STATUS, -1) == BatteryManager.BATTERY_STATUS_FULL,
            health = getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN),
            temperatureC = getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f,
            chargeTimeRemainingMs = batteryManager.computeChargeTimeRemaining()
                .takeIf { source != ChargeSource.None && it > 0 },
        )
    }

    private companion object {
        val LOW_LEVELS = listOf(15, 5)
    }
}
