package dev.rik.island.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.rik.island.data.CallInfo
import dev.rik.island.overlay.IslandController
import dev.rik.island.overlay.IslandDimens

private const val TICK_MS = 1_000L

@Composable
internal fun IncomingCall(call: CallInfo, dimens: IslandDimens, controller: IslandController) {
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        CameraRow(dimens) {
            Text("Incoming call", Modifier.weight(1f), color = IslandColors.Secondary, fontSize = 12.sp, maxLines = 1)
            Spacer(Modifier.width(dimens.cameraClearance))
            Text(
                call.appName,
                Modifier.weight(1f),
                color = IslandColors.Secondary,
                fontSize = 12.sp,
                maxLines = 1,
                textAlign = TextAlign.End,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            CallerPhoto(call, 40.dp)
            Spacer(Modifier.width(12.dp))
            CallerName(call, Modifier.weight(1f))
            if (call.declineIntent != null) {
                GlyphButton(Glyph.HangUp, "Decline", glyphSize = 22.dp, background = IslandColors.Red) { controller.decline(call) }
                Spacer(Modifier.width(10.dp))
            }
            if (call.answerIntent != null) {
                GlyphButton(Glyph.Answer, "Answer", glyphSize = 22.dp, background = IslandColors.Green) { controller.answer(call) }
            }
        }
    }
}

@Composable
internal fun OngoingCallCompact(call: CallInfo, dimens: IslandDimens) {
    Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            GlyphIcon(Glyph.Answer, IslandColors.Green, Modifier.size(dimens.compactHeight * 0.5f))
        }
        Spacer(Modifier.width(dimens.cameraClearance))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Text(callDuration(call) ?: "Call", color = IslandColors.Green, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun OngoingCallExpanded(call: CallInfo, dimens: IslandDimens, controller: IslandController) {
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        CameraRow(dimens) {
            Text(call.appName, Modifier.weight(1f), color = IslandColors.Secondary, fontSize = 12.sp, maxLines = 1)
            Spacer(Modifier.width(dimens.cameraClearance))
            Text(
                callDuration(call).orEmpty(),
                Modifier.weight(1f),
                color = IslandColors.Green,
                fontSize = 12.sp,
                textAlign = TextAlign.End,
            )
        }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            CallerPhoto(call, 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                CallerName(call, Modifier)
                Text("On call", color = IslandColors.Secondary, fontSize = 13.sp)
            }
            if (call.hangUpIntent != null) {
                GlyphButton(
                    Glyph.HangUp,
                    "Hang up",
                    buttonSize = 48.dp,
                    glyphSize = 24.dp,
                    background = IslandColors.Red,
                ) { controller.hangUp(call) }
            }
        }
    }
}

/** Ticks only while a call view is on screen. */
@Composable
private fun callDuration(call: CallInfo): String? {
    val now = rememberWallClock(TICK_MS)
    return call.startedAtMs?.let { formatDuration(now - it) }
}

@Composable
private fun CallerName(call: CallInfo, modifier: Modifier) {
    Text(
        call.callerName,
        modifier,
        color = Color.White,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Contact photo, or the caller's initial when there is none. */
@Composable
private fun CallerPhoto(call: CallInfo, size: Dp) {
    val photo: Bitmap? = call.photo
    val image = remember(photo) { photo?.asImageBitmap() }
    if (image != null) {
        Image(image, contentDescription = null, modifier = Modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
    } else {
        Box(
            Modifier.size(size).clip(CircleShape).background(IslandColors.Placeholder),
            contentAlignment = Alignment.Center,
        ) {
            Text(call.callerName.take(1).uppercase(), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium)
        }
    }
}
