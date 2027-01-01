package com.rofiulkhasanah.autozoomqr.zoomcore

import com.rofiulkhasanah.autozoomqr.zoomcore.ZoomPolicy.Companion.MILLIS
import com.rofiulkhasanah.autozoomqr.zoomcore.ZoomPolicy.Companion.SECONDS

/**
 * Step zoom while no QR is detected at all: a QR that is too small to detect at 1x may show up at 2x or 3x.
 *
 * After the QR was last seen (defaults):
 * ```
 * 0 s ─ idle ─► 1.5 s: 1x ─► 3.0 s: 2x ─► 4.0 s: 3x ─► 5.0 s: 1x ─► 6.5 s: 2x ...
 * ```
 * The first 1x step also resets the zoom when the QR is lost.
 */
class ProgressiveZoomScheduler(
    private val steps: List<Float> = listOf(2f, 3f),
    private val idleNanos: Long = 1500 * MILLIS,
    private val holdNanos: Long = 1 * SECONDS,
    private val baseZoom: Float = 1f
) {
    init {
        require(steps.isNotEmpty()) { "steps must not be empty" }
        require(idleNanos > 0 && holdNanos > 0) { "durations must be positive" }
    }

    /** Zoom to use [sinceLastSeenNanos] after the last detection, or `null` to keep the current zoom. */
    fun targetZoom(sinceLastSeenNanos: Long, maxZoom: Float): Float? {
        if (sinceLastSeenNanos < idleNanos) return null
        val cycle = idleNanos + steps.size * holdNanos
        val position = (sinceLastSeenNanos - idleNanos) % cycle
        val zoom = if (position < idleNanos) {
            baseZoom
        } else {
            steps[((position - idleNanos) / holdNanos).toInt()]
        }
        return zoom.coerceAtMost(maxZoom)
    }
}
