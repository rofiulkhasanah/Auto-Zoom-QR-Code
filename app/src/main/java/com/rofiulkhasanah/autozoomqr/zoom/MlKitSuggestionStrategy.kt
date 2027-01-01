package com.rofiulkhasanah.autozoomqr.zoom

import com.rofiulkhasanah.autozoomqr.zoomcore.ManualOverride
import com.rofiulkhasanah.autozoomqr.zoomcore.ZoomPolicy
import com.rofiulkhasanah.autozoomqr.zoomcore.model.ZoomDecision
import kotlin.math.min

/** Mode B: follow ML Kit's `ZoomSuggestionOptions`, capped at the safe zoom, paused by manual zoom. */
class MlKitSuggestionStrategy(policy: ZoomPolicy) : ZoomStrategy {
    override val mode = ZoomMode.MLKIT
    private val manualOverride = ManualOverride(policy.manualOverrideNanos)

    override var policy: ZoomPolicy = policy
        set(value) {
            field = value
            manualOverride.durationNanos = value.manualOverrideNanos
        }

    override fun onFrame(input: FrameInput) = ZoomDecision.NONE

    override fun onMlKitSuggestion(ratio: Float, cameraMaxZoom: Float, nowNanos: Long): Float? {
        if (manualOverride.isActive(nowNanos)) return null
        return ratio.coerceIn(policy.minZoom, min(policy.maxSafeZoom, cameraMaxZoom))
    }

    override fun onManualZoom(nowNanos: Long) = manualOverride.trigger(nowNanos)

    override fun reset(nowNanos: Long) = manualOverride.reset()
}
