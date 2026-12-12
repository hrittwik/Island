package dev.rik.island.overlay

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import dev.rik.island.settings.IslandPrefs

/** Single source of island sizes, shared by the overlay window and the Compose UI. */
data class IslandDimens(
    val compactWidth: Dp,
    /** Compact width while music plays: room for art and waveform either side of the camera. */
    val mediaCompactWidth: Dp,
    /** Compact width for text beside the camera (call timer, "Charging"). */
    val wideCompactWidth: Dp,
    val compactHeight: Dp,
    val bannerWidth: Dp,
    val bannerHeight: Dp,
    val expandedHeight: Dp,
    /** Smaller expanded card for ongoing calls and battery details. */
    val cardHeight: Dp,
    /** Horizontal gap kept free around the camera hole in the top row. */
    val cameraClearance: Dp,
)

private val CompactPadding = 12.dp
private val MinCompactHeight = 30.dp
private val MinCompactWidth = 96.dp
private const val COMPACT_ASPECT = 3.4f
private val ScreenEdgeMargin = 12.dp
private val BannerBodyHeight = 60.dp
private val ExpandedBodyHeight = 176.dp
private val CameraGap = 16.dp
private val MediaEarPadding = 28.dp
private val WideEarWidth = 84.dp
private val CardBodyHeight = 104.dp

fun islandDimens(anchor: CutoutAnchor, prefs: IslandPrefs, density: Density): IslandDimens = with(density) {
    val compactHeight = max(anchor.height.toDp() + CompactPadding, MinCompactHeight) * prefs.heightScale
    val compactWidth = max(compactHeight * COMPACT_ASPECT, MinCompactWidth) * prefs.widthScale
    // Centred on the camera, so the banner can only be as wide as twice the shorter side.
    val halfSpan = minOf(anchor.centerX, anchor.screenWidth - anchor.centerX).toDp()
    val cameraClearance = anchor.width.toDp() + CameraGap
    val bannerWidth = halfSpan * 2 - ScreenEdgeMargin * 2
    IslandDimens(
        compactWidth = compactWidth,
        mediaCompactWidth = max(compactWidth, cameraClearance + compactHeight * 2 + MediaEarPadding),
        wideCompactWidth = min(max(compactWidth, cameraClearance + WideEarWidth * 2), bannerWidth),
        compactHeight = compactHeight,
        bannerWidth = bannerWidth,
        bannerHeight = compactHeight + BannerBodyHeight,
        expandedHeight = compactHeight + ExpandedBodyHeight,
        cardHeight = compactHeight + CardBodyHeight,
        cameraClearance = cameraClearance,
    )
}
