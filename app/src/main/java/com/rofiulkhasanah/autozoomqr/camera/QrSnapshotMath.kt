package com.rofiulkhasanah.autozoomqr.camera

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

/** Region of the camera buffer, in buffer pixels. [right] and [bottom] are exclusive. */
data class PixelRegion(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/** Math for [QrSnapshot], no Android types so it runs in JVM tests. */
object QrSnapshotMath {
    /** Upright (ML Kit) coordinates back to raw buffer coordinates. */
    fun uprightToBuffer(points: FloatArray, rotationDegrees: Int, bufferWidth: Int, bufferHeight: Int): FloatArray {
        val w = bufferWidth.toFloat()
        val h = bufferHeight.toFloat()
        val out = FloatArray(points.size)
        for (i in points.indices step 2) {
            val ux = points[i]
            val uy = points[i + 1]
            val (bx, by) = when (rotationDegrees) {
                90 -> uy to h - ux
                180 -> w - ux to h - uy
                270 -> w - uy to ux
                else -> ux to uy
            }
            out[i] = bx
            out[i + 1] = by
        }
        return out
    }

    /** Bounding box of [points] plus [marginFraction] of its longer side, clamped to the buffer. */
    fun region(points: FloatArray, bufferWidth: Int, bufferHeight: Int, marginFraction: Float): PixelRegion? {
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (i in points.indices step 2) {
            minX = minOf(minX, points[i])
            maxX = maxOf(maxX, points[i])
            minY = minOf(minY, points[i + 1])
            maxY = maxOf(maxY, points[i + 1])
        }
        val margin = max(maxX - minX, maxY - minY) * marginFraction
        val region = PixelRegion(
            left = floor(minX - margin).toInt().coerceIn(0, bufferWidth),
            top = floor(minY - margin).toInt().coerceIn(0, bufferHeight),
            right = ceil(maxX + margin).toInt().coerceIn(0, bufferWidth),
            bottom = ceil(maxY + margin).toInt().coerceIn(0, bufferHeight)
        )
        return region.takeIf { it.width > 0 && it.height > 0 }
    }

    /** Luma -> ink alpha. Stretches contrast around mid-gray, then inverts (dark pixel = more ink). */
    fun inkTable(contrast: Float): ByteArray = ByteArray(256) { luma ->
        val stretched = (128f + (luma - 128f) * contrast).roundToInt().coerceIn(0, 255)
        (255 - stretched).toByte()
    }
}
