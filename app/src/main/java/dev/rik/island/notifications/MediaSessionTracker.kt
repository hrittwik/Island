package dev.rik.island.notifications

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import androidx.core.graphics.scale
import androidx.palette.graphics.Palette
import dev.rik.island.data.IslandRepository
import dev.rik.island.data.MediaInfo

/**
 * Follows the most relevant media session and publishes it to [IslandRepository].
 * Only works while [listenerComponent] has notification access, so the listener owns its lifetime.
 */
class MediaSessionTracker(context: Context, private val listenerComponent: ComponentName) {

    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private var current: MediaController? = null
    private var art: ProcessedArt? = null

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) = reselect()
        override fun onSessionDestroyed() = reselect()
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { reselect() }

    fun start() {
        manager.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent)
        reselect()
    }

    fun stop() {
        manager.removeOnActiveSessionsChangedListener(sessionsListener)
        follow(null)
        IslandRepository.setMedia(null)
    }

    /** Playing session first; otherwise stay on the one we follow while it exists; otherwise the top session. */
    private fun reselect() {
        val sessions = manager.getActiveSessions(listenerComponent)
        val next = sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: sessions.firstOrNull { it.sessionToken == current?.sessionToken }
            ?: sessions.firstOrNull()
        if (next?.sessionToken != current?.sessionToken) follow(next)
        publish()
    }

    private fun follow(next: MediaController?) {
        current?.unregisterCallback(callback)
        current = next
        next?.registerCallback(callback)
    }

    private fun publish() {
        val controller = current
        val metadata = controller?.metadata
        val state = controller?.playbackState
        if (controller == null || metadata == null || state == null || state.state !in SHOWN_STATES) {
            IslandRepository.setMedia(null)
            return
        }
        val processed = processArt(metadata)
        IslandRepository.setMedia(
            MediaInfo(
                packageName = controller.packageName,
                title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
                    ?: metadata.description.title?.toString().orEmpty(),
                artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
                    ?: metadata.description.subtitle?.toString().orEmpty(),
                art = processed?.scaled,
                accent = processed?.accent,
                isPlaying = state.state == PlaybackState.STATE_PLAYING || state.state == PlaybackState.STATE_BUFFERING,
                durationMs = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION),
                positionMs = state.position,
                positionUpdatedAt = state.lastPositionUpdateTime,
                speed = state.playbackSpeed,
                controls = controller.transportControls,
                sessionActivity = controller.sessionActivity,
            ),
        )
    }

    /** Scaling and palette extraction run only when the artwork itself changes, not on every state update. */
    private fun processArt(metadata: MediaMetadata): ProcessedArt? {
        val source = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata.description.iconBitmap
            ?: return null
        art?.takeIf { it.source === source }?.let { return it }

        val scaled = source.scale(ART_SIZE_PX, ART_SIZE_PX)
        val palette = Palette.from(scaled).generate()
        val accent = (palette.vibrantSwatch ?: palette.lightVibrantSwatch ?: palette.dominantSwatch)?.rgb
        return ProcessedArt(source, scaled, accent).also { art = it }
    }

    private class ProcessedArt(val source: Bitmap, val scaled: Bitmap, val accent: Int?)

    private companion object {
        const val ART_SIZE_PX = 192
        val SHOWN_STATES = setOf(PlaybackState.STATE_PLAYING, PlaybackState.STATE_PAUSED, PlaybackState.STATE_BUFFERING)
    }
}
