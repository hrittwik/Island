package dev.rik.island.ui

import android.os.BatteryManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.rik.island.data.BatteryAlert
import dev.rik.island.data.BatteryAlertKind
import dev.rik.island.data.BatteryStatus
import dev.rik.island.data.ChargeSource
import dev.rik.island.overlay.IslandDimens
import kotlin.math.ceil

private const val FILL_ANIMATION_MS = 900
private const val LOW_LEVEL = 15
private val BatteryOutline = Color.White.copy(alpha = 0.55f)

@Composable
internal fun BatteryAlertCompact(alert: BatteryAlert, status: BatteryStatus, dimens: IslandDimens) {
    val tint = when (alert.kind) {
        BatteryAlertKind.Plugged -> IslandColors.Green
        BatteryAlertKind.Low -> IslandColors.Red
        BatteryAlertKind.Unplugged -> Color.White
    }
    val label = when (alert.kind) {
        BatteryAlertKind.Plugged -> if (status.full) "Charged" else "Charging"
        BatteryAlertKind.Unplugged -> "On battery"
        BatteryAlertKind.Low -> "Low battery"
    }
    Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            if (alert.kind == BatteryAlertKind.Plugged) {
                GlyphIcon(Glyph.Bolt, tint, Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(label, color = tint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        Spacer(Modifier.width(dimens.cameraClearance))
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Text("${status.levelPercent}%", color = tint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(6.dp))
            BatteryGauge(
                level = status.levelPercent / 100f,
                fill = tint,
                riseFromEmpty = alert.kind == BatteryAlertKind.Plugged,
                modifier = Modifier.size(26.dp, 13.dp),
            )
        }
    }
}

/** Live: re-renders as the level, temperature or estimate changes while open. */
@Composable
internal fun BatteryExpanded(status: BatteryStatus, dimens: IslandDimens) {
    val tint = when {
        status.plugged -> IslandColors.Green
        status.levelPercent <= LOW_LEVEL -> IslandColors.Red
        else -> Color.White
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        CameraRow(dimens) {
            Text("Battery", Modifier.weight(1f), color = IslandColors.Secondary, fontSize = 12.sp)
            Spacer(Modifier.width(dimens.cameraClearance))
            Text(
                "${status.levelPercent}%",
                Modifier.weight(1f),
                color = tint,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.End,
            )
        }
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            BatteryGauge(status.levelPercent / 100f, tint, riseFromEmpty = false, modifier = Modifier.size(64.dp, 30.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Text(statusLine(status), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(
                    "Health: ${healthLabel(status.health)} · %.1f °C".format(status.temperatureC),
                    color = IslandColors.Secondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Battery outline whose fill animates to [level]; when [riseFromEmpty] it starts at zero (the charging animation). */
@Composable
private fun BatteryGauge(level: Float, fill: Color, riseFromEmpty: Boolean, modifier: Modifier) {
    val animated = remember { Animatable(if (riseFromEmpty) 0f else level) }
    LaunchedEffect(level) {
        animated.animateTo(level, tween(FILL_ANIMATION_MS, easing = FastOutSlowInEasing))
    }
    // Read in the draw phase: the animation redraws without recomposing.
    Canvas(modifier) { drawBattery(animated.value, fill, BatteryOutline) }
}

private fun statusLine(status: BatteryStatus): String = when {
    status.full -> "Fully charged"
    !status.plugged -> "On battery"
    else -> listOfNotNull(sourceLabel(status.source), status.chargeTimeRemainingMs?.let(::timeToFull)).joinToString(" · ")
}

private fun sourceLabel(source: ChargeSource) = when (source) {
    ChargeSource.Wall -> "Wall charger"
    ChargeSource.Usb -> "USB"
    ChargeSource.Wireless -> "Wireless"
    ChargeSource.Dock -> "Dock"
    ChargeSource.None -> null
}

private fun timeToFull(ms: Long): String {
    val minutes = ceil(ms / 60_000.0).toInt()
    return if (minutes >= 60) "~${minutes / 60} h ${minutes % 60} min to full" else "~$minutes min to full"
}

private fun healthLabel(health: Int) = when (health) {
    BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
    BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheating"
    BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
    BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
    BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
    BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
    else -> "Unknown"
}
