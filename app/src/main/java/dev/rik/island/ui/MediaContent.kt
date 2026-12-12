package dev.rik.island.ui

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.rik.island.data.MediaInfo
import dev.rik.island.overlay.IslandController
import dev.rik.island.overlay.IslandDimens
import kotlinx.coroutines.delay

private val WaveBarDurationsMs = listOf(420, 560, 360, 500)
private const val WAVE_REST_LEVEL = 0.25f
private const val PROGRESS_TICK_MS = 500L

private fun MediaInfo.accentColor() = accent?.let { Color(it) } ?: Color.White

@Composable
internal fun MediaCompact(media: MediaInfo, dimens: IslandDimens) {
    Row(
        Modifier.fillMaxSize().padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(media.art, dimens.compactHeight - 10.dp, corner = 6.dp)
        Spacer(Modifier.weight(1f))
        Waveform(
            media.isPlaying,
            media.accentColor(),
            Modifier.padding(end = 6.dp).width(20.dp).height(dimens.compactHeight * 0.45f),
        )
    }
}

@Composable
internal fun MediaExpanded(media: MediaInfo, dimens: IslandDimens, controller: IslandController) {
    val accent = media.accentColor()
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        CameraRow(dimens) {
            Text("Now playing", Modifier.weight(1f), color = IslandColors.Secondary, fontSize = 12.sp, maxLines = 1)
            Spacer(Modifier.width(dimens.cameraClearance))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                Waveform(media.isPlaying, accent, Modifier.width(20.dp).height(14.dp))
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Artwork(media.art, 56.dp, corner = 10.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    media.title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(media.artist, color = IslandColors.Secondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Spacer(Modifier.height(12.dp))
        PlaybackProgress(media, accent)
        Spacer(Modifier.weight(1f))

        Row(
            Modifier.fillMaxWidth().padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlyphButton(Glyph.Previous, "Previous") { controller.skipPrevious(media) }
            GlyphButton(
                if (media.isPlaying) Glyph.Pause else Glyph.Play,
                if (media.isPlaying) "Pause" else "Play",
                buttonSize = 52.dp,
                glyphSize = 26.dp,
            ) { controller.togglePlayback(media) }
            GlyphButton(Glyph.Next, "Next") { controller.skipNext(media) }
        }
    }
}

@Composable
private fun Artwork(art: Bitmap?, size: Dp, corner: Dp) {
    val image = remember(art) { art?.asImageBitmap() }
    val shape = RoundedCornerShape(corner)
    if (image != null) {
        Image(image, contentDescription = null, modifier = Modifier.size(size).clip(shape), contentScale = ContentScale.Crop)
    } else {
        Box(Modifier.size(size).clip(shape).background(IslandColors.Placeholder))
    }
}

/** Only the playing variant animates, so a paused waveform costs no frames. */
@Composable
private fun Waveform(playing: Boolean, color: Color, modifier: Modifier) {
    if (playing) {
        val transition = rememberInfiniteTransition(label = "waveform")
        val levels = WaveBarDurationsMs.mapIndexed { index, durationMs ->
            transition.animateFloat(
                initialValue = WAVE_REST_LEVEL,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(durationMs, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "bar$index",
            )
        }
        WaveBars(modifier, color) { index -> levels[index].value }
    } else {
        WaveBars(modifier, color) { WAVE_REST_LEVEL }
    }
}

@Composable
private fun WaveBars(modifier: Modifier, color: Color, level: (Int) -> Float) {
    // Levels are read inside the draw phase, so animation only redraws and never recomposes.
    Canvas(modifier) {
        val count = WaveBarDurationsMs.size
        val barWidth = size.width / (count * 2 - 1)
        repeat(count) { index ->
            val barHeight = size.height * level(index)
            drawRoundRect(
                color = color,
                topLeft = Offset(index * barWidth * 2, (size.height - barHeight) / 2),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2),
            )
        }
    }
}

@Composable
private fun PlaybackProgress(media: MediaInfo, accent: Color) {
    if (media.durationMs <= 0) return // Live streams have no duration.

    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(media.isPlaying, media.positionUpdatedAt) {
        now = SystemClock.elapsedRealtime()
        while (media.isPlaying) {
            delay(PROGRESS_TICK_MS)
            now = SystemClock.elapsedRealtime()
        }
    }
    val position = media.positionAt(now)
    val fraction = (position.toFloat() / media.durationMs).coerceIn(0f, 1f)

    Column {
        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(IslandColors.ButtonFill)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(accent))
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text(formatDuration(position), color = IslandColors.Secondary, fontSize = 11.sp)
            Spacer(Modifier.weight(1f))
            Text("-" + formatDuration(media.durationMs - position), color = IslandColors.Secondary, fontSize = 11.sp)
        }
    }
}
