package com.rofiulkhasanah.autozoomqr.zoom

import com.rofiulkhasanah.autozoomqr.zoomcore.ZoomPolicy
import com.rofiulkhasanah.autozoomqr.zoomcore.model.ZoomDecision

/** Off: baseline without auto-zoom. Only manual zoom changes the zoom. */
class NoZoomStrategy(override var policy: ZoomPolicy) : ZoomStrategy {
    override val mode = ZoomMode.OFF

    override fun onFrame(input: FrameInput) = ZoomDecision.NONE

    override fun onMlKitSuggestion(ratio: Float, cameraMaxZoom: Float, nowNanos: Long): Float? = null

    override fun onManualZoom(nowNanos: Long) = Unit

    override fun reset(nowNanos: Long) = Unit
}
