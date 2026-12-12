package dev.rik.island.data

import android.app.PendingIntent
import android.graphics.Bitmap

data class IslandNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val icon: Bitmap?,
    val contentIntent: PendingIntent?,
    val autoCancel: Boolean,
    /** False only for notifications the app marked public, i.e. safe to show on the lock screen. */
    val isPrivate: Boolean,
)
