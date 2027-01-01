package com.rofiulkhasanah.autozoomqr.zoomcore.model

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** A point in normalized preview coordinates: (0, 0) is top-left, (1, 1) is bottom-right. */
data class Point(val x: Float, val y: Float)

/** Size of the visible preview in pixels. Used to turn normalized sizes into real proportions. */
data class ViewSize(val width: Float, val height: Float) {
    val shortSide: Float get() = min(width, height)
}

/** Axis-aligned box in normalized preview coordinates. */
data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
    val center: Point get() = Point(centerX, centerY)

    fun distanceTo(other: Box): Float = hypot(centerX - other.centerX, centerY - other.centerY)

    /** Linear interpolation: `fraction = 0` keeps this box, `fraction = 1` returns [other]. */
    fun lerp(other: Box, fraction: Float): Box = Box(
        left = left + (other.left - left) * fraction,
        top = top + (other.top - top) * fraction,
        right = right + (other.right - right) * fraction,
        bottom = bottom + (other.bottom - bottom) * fraction
    )

    /** Scales around the preview center, the way a camera zoom of [factor] moves the QR. */
    fun scaledAroundCenter(factor: Float): Box = Box(
        left = 0.5f + (left - 0.5f) * factor,
        top = 0.5f + (top - 0.5f) * factor,
        right = 0.5f + (right - 0.5f) * factor,
        bottom = 0.5f + (bottom - 0.5f) * factor
    )

    companion object {
        /** Bounding box of the given corners (OpenCV or ML Kit give 4 corners of the QR). */
        fun fromPoints(points: List<Point>): Box? {
            if (points.isEmpty()) return null
            var left = Float.MAX_VALUE
            var top = Float.MAX_VALUE
            var right = -Float.MAX_VALUE
            var bottom = -Float.MAX_VALUE
            for (p in points) {
                left = min(left, p.x)
                top = min(top, p.y)
                right = max(right, p.x)
                bottom = max(bottom, p.y)
            }
            return Box(left, top, right, bottom)
        }
    }
}
