package com.rofiulkhasanah.autozoomqr.camera

import kotlin.math.hypot
import kotlin.math.max

/**
 * Chooses the image size for OpenCV `detect()`. Pure logic, so it is unit tested without OpenCV.
 *
 * The downscaled image is fast but misses far QRs (under about 2 px per module). So:
 * - while nothing is found, the full frame is also tried every [fullResEveryNMisses] frames
 * - a QR found only in the full frame keeps the full frame until it is [minDownscaledSide] px
 *   in the downscaled image (for example after auto-zoom), then the cheap path is used again
 */
class DetectionResolution(private val fullResEveryNMisses: Int = 3, private val minDownscaledSide: Float = 60f) {
    private var misses = 0
    private var stayFullRes = false

    init {
        require(fullResEveryNMisses > 0) { "fullResEveryNMisses must be positive" }
    }

    /** `false` while a small QR is tracked in the full frame. */
    fun tryDownscaledFirst(): Boolean = !stayFullRes

    /** The downscaled image found nothing. Returns `true` when the full frame should be tried now. */
    fun onDownscaledMiss(): Boolean {
        misses++
        return misses % fullResEveryNMisses == 0
    }

    /** The full frame found nothing. */
    fun onFullResMiss() {
        stayFullRes = false
    }

    /** A QR was found. [longestSide] is in full-frame pixels, [scale] is downscaled / full. */
    fun onFound(longestSide: Float, scale: Float, fullRes: Boolean) {
        misses = 0
        stayFullRes = fullRes && longestSide * scale < minDownscaledSide
    }

    companion object {
        /** Longest side of the quad `[x0, y0, ..., x3, y3]`. */
        fun longestSide(corners: FloatArray): Float {
            var longest = 0f
            for (i in 0 until 4) {
                val j = (i + 1) % 4
                longest = max(longest, hypot(corners[j * 2] - corners[i * 2], corners[j * 2 + 1] - corners[i * 2 + 1]))
            }
            return longest
        }
    }
}
