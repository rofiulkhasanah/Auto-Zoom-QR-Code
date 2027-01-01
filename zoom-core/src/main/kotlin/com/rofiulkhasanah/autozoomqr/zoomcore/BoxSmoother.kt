package com.rofiulkhasanah.autozoomqr.zoomcore

import com.rofiulkhasanah.autozoomqr.zoomcore.ZoomPolicy.Companion.MILLIS
import com.rofiulkhasanah.autozoomqr.zoomcore.model.Box

/** Parameters of [BoxSmoother]. */
data class SmoothingPolicy(
    /** EMA weight of a new detection (0..1). Lower = smoother but slower. */
    val alpha: Float = 0.3f,
    /** Keep showing the last box this long after the QR disappears. */
    val holdNanos: Long = 500 * MILLIS,
    /** A detection whose center is farther than this (normalized) is treated as another QR. */
    val jumpDistance: Float = 0.25f,
    /** Switch to another QR only after it was seen this many frames in a row. */
    val framesToSwitch: Int = 5
)

/** EMA smoothing of the tracked box. Sticks to the same QR when another one shows up elsewhere. */
class BoxSmoother(var policy: SmoothingPolicy = SmoothingPolicy()) {
    private var current: Box? = null
    private var lastSeenNanos: Long = Long.MIN_VALUE
    private var jumpFrames = 0

    /** Feeds one frame. [box] is `null` when nothing was detected. Returns the box to show, or `null`. */
    fun update(box: Box?, nowNanos: Long): Box? {
        val tracked = current
        if (box == null) return holdOrDrop(nowNanos)
        if (tracked == null) {
            accept(box, nowNanos)
            return box
        }
        if (tracked.distanceTo(box) > policy.jumpDistance) {
            jumpFrames++
            if (jumpFrames < policy.framesToSwitch) return holdOrDrop(nowNanos)
            accept(box, nowNanos)
            return box
        }
        jumpFrames = 0
        val smoothed = tracked.lerp(box, policy.alpha)
        current = smoothed
        lastSeenNanos = nowNanos
        return smoothed
    }

    /** Call when the camera zoom changed by [factor] so the tracked box stays where the QR now is. */
    fun rescale(factor: Float) {
        current = current?.scaledAroundCenter(factor)
    }

    fun reset() {
        current = null
        lastSeenNanos = Long.MIN_VALUE
        jumpFrames = 0
    }

    private fun accept(box: Box, nowNanos: Long) {
        current = box
        lastSeenNanos = nowNanos
        jumpFrames = 0
    }

    private fun holdOrDrop(nowNanos: Long): Box? {
        val tracked = current ?: return null
        if (nowNanos - lastSeenNanos <= policy.holdNanos) return tracked
        reset()
        return null
    }
}
