package dev.rik.island.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/** Drawn with Canvas instead of an icon library (SPEC 4). */
internal enum class Glyph { Play, Pause, Next, Previous, Answer, HangUp, Bolt }

/** Rotates the hang-up receiver (opening down) so its opening faces top-right, like a classic call icon. */
private const val ANSWER_ROTATION_DEGREES = -135f

@Composable
internal fun GlyphButton(
    glyph: Glyph,
    label: String,
    buttonSize: Dp = 44.dp,
    glyphSize: Dp = 20.dp,
    background: Color = Color.Transparent,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(background)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(glyph, Color.White, Modifier.size(glyphSize))
    }
}

@Composable
internal fun GlyphIcon(glyph: Glyph, color: Color, modifier: Modifier) {
    Canvas(modifier) { drawGlyph(glyph, color) }
}

private fun DrawScope.drawGlyph(glyph: Glyph, color: Color) {
    val w = size.width
    val h = size.height
    fun triangle(tipX: Float, baseX: Float) = Path().apply {
        moveTo(baseX, 0f)
        lineTo(tipX, h / 2)
        lineTo(baseX, h)
        close()
    }
    when (glyph) {
        Glyph.Play -> drawPath(triangle(tipX = w, baseX = w * 0.15f), color)
        Glyph.Pause -> {
            val bar = Size(w * 0.3f, h)
            drawRoundRect(color, Offset(w * 0.1f, 0f), bar, CornerRadius(bar.width / 4))
            drawRoundRect(color, Offset(w * 0.6f, 0f), bar, CornerRadius(bar.width / 4))
        }
        Glyph.Next -> {
            drawPath(triangle(tipX = w * 0.74f, baseX = 0f), color)
            drawRect(color, Offset(w * 0.8f, 0f), Size(w * 0.16f, h))
        }
        Glyph.Previous -> {
            drawRect(color, Offset(w * 0.04f, 0f), Size(w * 0.16f, h))
            drawPath(triangle(tipX = w * 0.26f, baseX = w), color)
        }
        Glyph.HangUp -> drawReceiver(color)
        Glyph.Answer -> rotate(ANSWER_ROTATION_DEGREES) { drawReceiver(color) }
        Glyph.Bolt -> drawPath(
            Path().apply {
                moveTo(w * 0.58f, 0f)
                lineTo(w * 0.14f, h * 0.58f)
                lineTo(w * 0.46f, h * 0.58f)
                lineTo(w * 0.38f, h)
                lineTo(w * 0.86f, h * 0.40f)
                lineTo(w * 0.54f, h * 0.40f)
                close()
            },
            color,
        )
    }
}

/** A telephone receiver lying on its back: an arc with an ear- and mouthpiece at each end. */
private fun DrawScope.drawReceiver(color: Color) {
    val w = size.width
    val h = size.height
    val stroke = w * 0.2f
    val radius = w * 0.42f
    val center = Offset(w / 2, h * 0.86f)
    val startAngle = 200f
    val sweep = 140f
    drawArc(
        color = color,
        startAngle = startAngle,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = Offset(center.x - radius, center.y - radius),
        size = Size(radius * 2, radius * 2),
        style = Stroke(stroke, cap = StrokeCap.Round),
    )
    listOf(startAngle, startAngle + sweep).forEach { degrees ->
        val radians = Math.toRadians(degrees.toDouble())
        drawCircle(
            color,
            radius = stroke * 0.8f,
            center = Offset(center.x + radius * cos(radians).toFloat(), center.y + radius * sin(radians).toFloat()),
        )
    }
}

/** Battery outline with a fill for [level] (0–1); the nub sits on the right. */
internal fun DrawScope.drawBattery(level: Float, fill: Color, outline: Color) {
    val w = size.width
    val h = size.height
    val nubWidth = w * 0.08f
    val bodyWidth = w - nubWidth - w * 0.03f
    val stroke = h * 0.1f
    val corner = CornerRadius(h * 0.22f)
    drawRoundRect(outline, Offset(stroke / 2, stroke / 2), Size(bodyWidth - stroke, h - stroke), corner, style = Stroke(stroke))
    drawRoundRect(outline, Offset(w - nubWidth, h * 0.32f), Size(nubWidth, h * 0.36f), CornerRadius(nubWidth / 2))
    val inset = stroke * 1.8f
    val fillWidth = (bodyWidth - inset * 2) * level.coerceIn(0f, 1f)
    if (fillWidth > 0f) {
        drawRoundRect(fill, Offset(inset, inset), Size(fillWidth, h - inset * 2), CornerRadius(h * 0.1f))
    }
}
