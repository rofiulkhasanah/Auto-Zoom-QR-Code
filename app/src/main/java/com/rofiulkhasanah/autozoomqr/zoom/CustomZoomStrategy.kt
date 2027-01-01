package com.rofiulkhasanah.autozoomqr.zoom

import com.rofiulkhasanah.autozoomqr.zoomcore.AutoZoomController
import com.rofiulkhasanah.autozoomqr.zoomcore.ZoomPolicy
import com.rofiulkhasanah.autozoomqr.zoomcore.model.ZoomDecision

/** Mode C: own algorithm from `:zoom-core` (QR position from OpenCV, step zoom while nothing is found). */
class CustomZoomStrategy(policy: ZoomPolicy) : ZoomStrategy {
    override val mode = ZoomMode.CUSTOM
    private val controller = AutoZoomController(policy)

    override var policy: ZoomPolicy
        get() = controller.policy
        set(value) {
            controller.policy = value
        }

    override fun onFrame(input: FrameInput): ZoomDecision =
        controller.update(input.box, input.view, input.currentZoom, input.nowNanos, input.cameraMaxZoom)

    override fun onMlKitSuggestion(ratio: Float, cameraMaxZoom: Float, nowNanos: Long): Float? = null

    override fun onManualZoom(nowNanos: Long) = controller.onManualZoom(nowNanos)

    override fun reset(nowNanos: Long) = controller.reset(nowNanos)
}
