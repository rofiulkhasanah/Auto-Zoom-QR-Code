package com.rofiulkhasanah.autozoomqr.zoomcore

import com.rofiulkhasanah.autozoomqr.zoomcore.model.Box
import com.rofiulkhasanah.autozoomqr.zoomcore.model.Hint
import com.rofiulkhasanah.autozoomqr.zoomcore.model.ViewSize
import com.rofiulkhasanah.autozoomqr.zoomcore.model.ZoomCommand
import com.rofiulkhasanah.autozoomqr.zoomcore.model.ZoomDecision
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Mode C auto-zoom. Gets the smoothed QR box and current zoom each frame and decides whether
 * to zoom. Rules in PLAN.md §4.5.
 */
class AutoZoomController(policy: ZoomPolicy = ZoomPolicy(), private val scheduler: ProgressiveZoomScheduler = ProgressiveZoomScheduler()) {
    var policy: ZoomPolicy = policy
        set(value) {
            field = value
            manualOverride.durationNanos = value.manualOverrideNanos
        }

    private val manualOverride = ManualOverride(policy.manualOverrideNanos)
    private var lastSeenNanos: Long? = null
    private var lastChangeNanos: Long? = null

    /** The user zoomed by hand: pause auto-zoom for [ZoomPolicy.manualOverrideNanos]. */
    fun onManualZoom(nowNanos: Long) = manualOverride.trigger(nowNanos)

    /** Start a new attempt (app start, "Scan lagi", mode change). */
    fun reset(nowNanos: Long) {
        lastSeenNanos = nowNanos
        lastChangeNanos = null
        manualOverride.reset()
    }

    /**
     * @param box smoothed QR box in normalized preview coordinates, or `null` when no QR is tracked.
     * @param view preview size in pixels (gives the real aspect ratio).
     * @param currentZoom current camera zoom ratio.
     * @param cameraMaxZoom the camera's own maximum zoom ratio.
     */
    fun update(box: Box?, view: ViewSize, currentZoom: Float, nowNanos: Long, cameraMaxZoom: Float): ZoomDecision {
        val maxZoom = min(policy.maxSafeZoom, cameraMaxZoom)
        val manual = manualOverride.isActive(nowNanos)
        if (box == null) return noQr(currentZoom, nowNanos, maxZoom, manual)

        lastSeenNanos = nowNanos
        val qrRatio = max(box.width * view.width, box.height * view.height) / view.shortSide
        val hint = hintFor(box)
        val idle = ZoomDecision(hint = hint, qrRatio = qrRatio)
        if (manual) return idle
        if (qrRatio in policy.deadbandMin..policy.deadbandMax) return idle

        var desired = currentZoom * policy.targetRatio / qrRatio
        // Zoom is always centered: zooming in on an off-center QR pushes it out of the frame.
        if (desired > currentZoom && hint != Hint.NONE) return idle
        desired = desired.coerceIn(currentZoom / policy.maxStepFactor, currentZoom * policy.maxStepFactor)
        if (desired > currentZoom) desired = min(desired, currentZoom * maxFactorKeepingQrInFrame(box))
        desired = desired.coerceIn(policy.minZoom, max(policy.minZoom, maxZoom))

        val lastChange = lastChangeNanos
        if (lastChange != null && nowNanos - lastChange < policy.cooldownNanos) return idle
        if (abs(desired / currentZoom - 1f) < policy.minChangeFraction) return idle

        lastChangeNanos = nowNanos
        return ZoomDecision(ZoomCommand(desired, focus = box.center), hint, qrRatio)
    }

    private fun noQr(currentZoom: Float, nowNanos: Long, maxZoom: Float, manual: Boolean): ZoomDecision {
        val lastSeen = lastSeenNanos ?: nowNanos.also { lastSeenNanos = it }
        if (manual) return ZoomDecision.NONE
        val target = scheduler.targetZoom(nowNanos - lastSeen, maxZoom) ?: return ZoomDecision.NONE
        if (abs(target / currentZoom - 1f) < policy.minChangeFraction) return ZoomDecision.NONE
        return ZoomDecision(ZoomCommand(target))
    }

    /** Direction hint when the QR center is outside the central safe area. */
    fun hintFor(box: Box): Hint {
        val dx = box.centerX - 0.5f
        val dy = box.centerY - 0.5f
        val half = policy.safeAreaFraction / 2f
        if (abs(dx) <= half && abs(dy) <= half) return Hint.NONE
        return if (abs(dx) >= abs(dy)) {
            if (dx < 0) Hint.MOVE_LEFT else Hint.MOVE_RIGHT
        } else {
            if (dy < 0) Hint.MOVE_UP else Hint.MOVE_DOWN
        }
    }

    /**
     * Largest zoom factor that still keeps the whole QR inside the frame (with a margin).
     * After a zoom of `k`, a point at offset `d` from the center moves to `d * k`.
     */
    private fun maxFactorKeepingQrInFrame(box: Box): Float {
        val limit = 0.5f - policy.edgeMarginFraction
        val reachX = abs(box.centerX - 0.5f) + box.width / 2f
        val reachY = abs(box.centerY - 0.5f) + box.height / 2f
        val reach = max(reachX, reachY)
        if (reach <= 0f) return Float.MAX_VALUE
        return max(1f, limit / reach)
    }
}
