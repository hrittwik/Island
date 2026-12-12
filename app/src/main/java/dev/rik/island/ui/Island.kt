package dev.rik.island.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.rik.island.overlay.IslandController
import dev.rik.island.overlay.IslandDimens
import dev.rik.island.overlay.IslandUiState
import kotlin.math.abs

internal object IslandColors {
    val Black = Color(0xFF000000)
    val Border = Color.White.copy(alpha = 0.10f)
    val Secondary = Color(0xFF9A9AA0)
    val ButtonFill = Color.White.copy(alpha = 0.16f)
    val Placeholder = Color(0xFF2C2C2E)
    val Green = Color(0xFF30D158)
    val Red = Color(0xFFFF453A)
}

private val ExpandedCorner = 36.dp
private val SwipeDismissDistance = 96.dp
private const val DAMPING = 0.78f
private const val ACCENT_GRADIENT_ALPHA = 0.28f

private data class IslandShape(val width: Dp, val height: Dp, val corner: Dp)

private fun shapeFor(state: IslandUiState, dimens: IslandDimens): IslandShape {
    val compactCorner = dimens.compactHeight / 2
    val banner = IslandShape(dimens.bannerWidth, dimens.bannerHeight, dimens.bannerHeight / 2)
    val expanded = IslandShape(dimens.bannerWidth, dimens.expandedHeight, ExpandedCorner)
    val card = IslandShape(dimens.bannerWidth, dimens.cardHeight, ExpandedCorner)
    val wide = IslandShape(dimens.wideCompactWidth, dimens.compactHeight, compactCorner)
    return when (state) {
        IslandUiState.Idle -> IslandShape(dimens.compactWidth, dimens.compactHeight, compactCorner)
        is IslandUiState.Banner -> if (state.expanded) expanded else banner
        is IslandUiState.Media ->
            if (state.expanded) expanded else IslandShape(dimens.mediaCompactWidth, dimens.compactHeight, compactCorner)
        is IslandUiState.Call -> when {
            state.call.incoming -> banner
            state.expanded -> card
            else -> wide
        }
        is IslandUiState.Battery -> if (state.expanded) card else wide
    }
}

@Composable
fun Island(
    state: IslandUiState,
    dimens: IslandDimens,
    animationSpeed: Float,
    controller: IslandController,
) {
    val spec = spring(DAMPING, Spring.StiffnessMediumLow * animationSpeed, Dp.VisibilityThreshold)
    val target = shapeFor(state, dimens)
    val width by animateDpAsState(target.width, spec, label = "width")
    val height by animateDpAsState(target.height, spec, label = "height")
    val corner by animateDpAsState(target.corner, spec, label = "corner")
    val shape = RoundedCornerShape(corner)

    val haptics = LocalHapticFeedback.current
    val dismissPx = with(LocalDensity.current) { SwipeDismissDistance.toPx() }
    var dragX by remember { mutableFloatStateOf(0f) }
    val banner = state as? IslandUiState.Banner

    val accent = (state as? IslandUiState.Media)?.takeIf { it.expanded }?.media?.accent
    val background = accent?.let { Brush.verticalGradient(listOf(Color(it).copy(alpha = ACCENT_GRADIENT_ALPHA), IslandColors.Black)) }
        ?: SolidColor(IslandColors.Black)
    val bordered = banner != null || state.expanded || (state as? IslandUiState.Call)?.call?.incoming == true

    Box(
        Modifier
            .graphicsLayer {
                translationX = dragX
                alpha = 1f - (abs(dragX) / (dismissPx * 2)).coerceAtMost(0.6f)
            }
            .size(width, height)
            .clip(shape)
            .background(background)
            .then(if (bordered) Modifier.border(1.dp, IslandColors.Border, shape) else Modifier)
            .pointerInput(controller) {
                detectTapGestures(
                    onTap = { controller.onTap() },
                    onLongPress = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        controller.onLongPress()
                    },
                )
            }
            .pointerInput(banner?.notification?.key) {
                val target = banner?.notification ?: return@pointerInput
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (abs(dragX) > dismissPx) controller.dismiss(target)
                        dragX = 0f
                    },
                    onDragCancel = { dragX = 0f },
                ) { _, delta -> dragX += delta }
            },
    ) {
        AnimatedContent(
            targetState = state,
            contentKey = {
                when (it) {
                    IslandUiState.Idle -> "idle"
                    is IslandUiState.Banner -> "banner-${it.expanded}"
                    is IslandUiState.Media -> "media-${it.expanded}"
                    is IslandUiState.Call -> if (it.call.incoming) "call-incoming" else "call-${it.expanded}"
                    is IslandUiState.Battery -> "battery-${it.expanded}"
                }
            },
            transitionSpec = { fadeIn(tween(180, delayMillis = 90)) togetherWith fadeOut(tween(90)) },
            label = "content",
        ) { current ->
            when (current) {
                IslandUiState.Idle -> Unit
                is IslandUiState.Banner -> BannerContent(current, dimens, controller)
                is IslandUiState.Media ->
                    if (current.expanded) MediaExpanded(current.media, dimens, controller) else MediaCompact(current.media, dimens)
                is IslandUiState.Call -> when {
                    current.call.incoming -> IncomingCall(current.call, dimens, controller)
                    current.expanded -> OngoingCallExpanded(current.call, dimens, controller)
                    else -> OngoingCallCompact(current.call, dimens)
                }
                is IslandUiState.Battery ->
                    if (current.expanded) BatteryExpanded(current.status, dimens) else BatteryAlertCompact(current.alert, current.status, dimens)
            }
        }
    }
}
