package dev.rik.island.data

import android.app.PendingIntent
import android.graphics.Bitmap

data class CallInfo(
    val key: String,
    val appName: String,
    val callerName: String,
    val photo: Bitmap?,
    val incoming: Boolean,
    /** Wall-clock start for the duration chronometer; null if the dialer doesn't show one. */
    val startedAtMs: Long?,
    val answerIntent: PendingIntent?,
    val declineIntent: PendingIntent?,
    val hangUpIntent: PendingIntent?,
    val contentIntent: PendingIntent?,
)
