package com.rofiulkhasanah.autozoomqr.zoomcore

import com.rofiulkhasanah.autozoomqr.zoomcore.model.Box
import kotlin.math.abs

/**
 * Auto-crop target that moves calmly while searching:
 * - starts after [confirmFrames] detections in a row (one-frame false positives are ignored)
 * - holds the last box for [holdNanos] after the QR is lost
 * - ignores changes smaller than [deadband]
 */
class CropStabilizer(
    private val confirmFrames: Int = 3,
    private val holdNanos: Long = 800 * ZoomPolicy.MILLIS,
    private val deadband: Float = 0.02f
) {
    private var target: Box? = null
    private var streak = 0
    private var lastSeenNanos = 0L

    /**
     * [seen]: raw detection in this frame. [box]: smoothed box from [BoxSmoother].
     * Returns the crop target, or `null` for no crop.
     */
    fun update(seen: Boolean, box: Box?, nowNanos: Long): Box? {
        if (!seen) {
            streak = 0
            if (target != null && nowNanos - lastSeenNanos > holdNanos) target = null
            return target
        }
        streak++
        lastSeenNanos = nowNanos
        if (box == null) return target
        val current = target
        if (current == null) {
            if (streak >= confirmFrames) target = box
        } else if (moved(current, box)) {
            target = box
        }
        return target
    }

    /** Call when the camera zoom changed by [factor], like [BoxSmoother.rescale]. */
    fun rescale(factor: Float) {
        target = target?.scaledAroundCenter(factor)
    }

    fun reset() {
        target = null
        streak = 0
    }

    private fun moved(from: Box, to: Box): Boolean = from.distanceTo(to) >= deadband ||
        abs(from.width - to.width) >= deadband ||
        abs(from.height - to.height) >= deadband
}
