package dev.rik.island.overlay

import android.graphics.Rect
import android.view.WindowInsets
import android.view.WindowManager

/** Where the island anchors, in physical pixels. */
data class CutoutAnchor(
    val centerX: Int,
    val top: Int,
    val width: Int,
    val height: Int,
    val screenWidth: Int,
)

/**
 * Reads the top camera cutout at runtime. Never hardcode it: it changes with rotation and differs per device.
 * Without a top cutout (e.g. landscape), the anchor falls back to the centre of the status bar.
 */
fun locateCutout(windowManager: WindowManager): CutoutAnchor {
    val metrics = windowManager.currentWindowMetrics
    val bounds = metrics.bounds
    val cutout = listOf(metrics, windowManager.maximumWindowMetrics)
        .firstNotNullOfOrNull { it.windowInsets.displayCutout?.boundingRectTop?.takeUnless(Rect::isEmpty) }

    if (cutout != null) {
        return CutoutAnchor(cutout.centerX(), cutout.top, cutout.width(), cutout.height(), bounds.width())
    }
    val statusBar = metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
    return CutoutAnchor(
        centerX = bounds.centerX(),
        top = statusBar / 4,
        width = statusBar / 2,
        height = statusBar / 2,
        screenWidth = bounds.width(),
    )
}
