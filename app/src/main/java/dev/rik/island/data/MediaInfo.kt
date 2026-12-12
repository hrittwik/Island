package dev.rik.island.data

import android.app.PendingIntent
import android.graphics.Bitmap
import android.media.session.MediaController
import androidx.annotation.ColorInt

data class MediaInfo(
    val packageName: String,
    val title: String,
    val artist: String,
    val art: Bitmap?,
    @ColorInt val accent: Int?,
    val isPlaying: Boolean,
    val durationMs: Long,
    val positionMs: Long,
    /** `SystemClock.elapsedRealtime()` when [positionMs] was reported. */
    val positionUpdatedAt: Long,
    val speed: Float,
    val controls: MediaController.TransportControls,
    val sessionActivity: PendingIntent?,
) {
    /** Live position: players report it only on state changes, so extrapolate while playing. */
    fun positionAt(elapsedRealtime: Long): Long {
        if (!isPlaying) return positionMs
        val position = positionMs + ((elapsedRealtime - positionUpdatedAt) * speed).toLong()
        return if (durationMs > 0) position.coerceIn(0, durationMs) else position.coerceAtLeast(0)
    }
}
