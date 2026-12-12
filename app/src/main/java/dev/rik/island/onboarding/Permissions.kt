package dev.rik.island.onboarding

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import dev.rik.island.notifications.IslandNotificationListener
import dev.rik.island.overlay.IslandAccessibilityService

data class PermissionStatus(
    val notificationAccess: Boolean,
    val accessibility: Boolean,
    val batteryUnrestricted: Boolean,
)

fun Context.readPermissionStatus() = PermissionStatus(
    notificationAccess = packageName in NotificationManagerCompat.getEnabledListenerPackages(this),
    accessibility = isIslandAccessibilityEnabled(),
    batteryUnrestricted = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName),
)

private fun Context.isIslandAccessibilityEnabled(): Boolean =
    getSystemService(AccessibilityManager::class.java)
        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        .any {
            it.resolveInfo.serviceInfo.packageName == packageName &&
                it.resolveInfo.serviceInfo.name == IslandAccessibilityService::class.java.name
        }

fun Context.notificationAccessIntent() = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
    .putExtra(
        Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
        ComponentName(this, IslandNotificationListener::class.java).flattenToString(),
    )

fun accessibilityIntent() = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

/** Side-loaded apps on Android 15 must "Allow restricted settings" here before Accessibility can be enabled. */
fun Context.appInfoIntent() =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))

fun Context.batteryExemptionIntent() =
    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.fromParts("package", packageName, null))
