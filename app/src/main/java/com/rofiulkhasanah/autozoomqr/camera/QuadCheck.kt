package com.rofiulkhasanah.autozoomqr.camera

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Rejects OpenCV `detect()` results that can't be a QR. On a laptop keyboard or text, `detect()` often
 * returns crossed, thin or out-of-frame quads. Treated as "QR seen", they restart the blind zoom (C3)
 * and make Mode C zoom out (V29e log, 2026-12-31: 23 of 25 detections were junk).
 */
object QuadCheck {
    /** Longest side / shortest side. A QR is square; this leaves room for perspective. */
    const val MAX_SIDE_RATIO = 1.6f

    /** Even the smallest QR (21 modules) needs about 1 px per module. */
    const val MIN_SIDE_PX = 16f

    /** Allowed overshoot past the frame edge, in pixels. */
    private const val EDGE_TOLERANCE = 2f

    /** [corners] = `[x0, y0, ..., x3, y3]` in pixels of a [width] x [height] image. */
    fun isPlausibleQr(
        corners: FloatArray,
        width: Int,
        height: Int,
        maxSideRatio: Float = MAX_SIDE_RATIO,
        minSide: Float = MIN_SIDE_PX
    ): Boolean {
        if (corners.size != 8) return false
        for (i in 0 until 4) {
            val x = corners[i * 2]
            val y = corners[i * 2 + 1]
            if (x < -EDGE_TOLERANCE || y < -EDGE_TOLERANCE || x > width + EDGE_TOLERANCE || y > height + EDGE_TOLERANCE) {
                return false
            }
        }

        var shortest = Float.MAX_VALUE
        var longest = 0f
        var turn = 0
        for (i in 0 until 4) {
            val j = (i + 1) % 4
            val k = (i + 2) % 4
            val ex = corners[j * 2] - corners[i * 2]
            val ey = corners[j * 2 + 1] - corners[i * 2 + 1]
            val fx = corners[k * 2] - corners[j * 2]
            val fy = corners[k * 2 + 1] - corners[j * 2 + 1]
            val side = hypot(ex, ey)
            shortest = min(shortest, side)
            longest = max(longest, side)
            // Convex quad: every corner turns the same way. Crossed or folded quads fail here.
            val cross = ex * fy - ey * fx
            val sign = if (cross > 0f) {
                1
            } else if (cross < 0f) {
                -1
            } else {
                0
            }
            if (sign == 0 || (turn != 0 && sign != turn)) return false
            turn = sign
        }
        return shortest >= minSide && longest <= shortest * maxSideRatio
    }
}
