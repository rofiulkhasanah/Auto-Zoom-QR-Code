package com.rofiulkhasanah.autozoomqr.zoom

import androidx.annotation.StringRes
import com.rofiulkhasanah.autozoomqr.R
import com.rofiulkhasanah.autozoomqr.zoomcore.ZoomPolicy
import com.rofiulkhasanah.autozoomqr.zoomcore.model.Box
import com.rofiulkhasanah.autozoomqr.zoomcore.model.ViewSize
import com.rofiulkhasanah.autozoomqr.zoomcore.model.ZoomDecision

/** Detection, overlay and decoding are the same in every mode, only zoom differs. */
enum class ZoomMode(@StringRes val labelRes: Int) {
    OFF(R.string.mode_off),
    MLKIT(R.string.mode_b),
    CUSTOM(R.string.mode_c)
}

/** Input for one frame. */
data class FrameInput(val box: Box?, val view: ViewSize, val currentZoom: Float, val cameraMaxZoom: Float, val nowNanos: Long)

/** Decides how the zoom changes. One implementation per [ZoomMode]. Not thread-safe. */
interface ZoomStrategy {
    val mode: ZoomMode

    var policy: ZoomPolicy

    /** Called for every analyzed frame. */
    fun onFrame(input: FrameInput): ZoomDecision

    /** Zoom suggested by ML Kit; returns the zoom to apply, or `null` to ignore it. */
    fun onMlKitSuggestion(ratio: Float, cameraMaxZoom: Float, nowNanos: Long): Float?

    /** The user zoomed by hand (pinch or slider). */
    fun onManualZoom(nowNanos: Long)

    /** New attempt: app start, "Scan lagi" or mode change. */
    fun reset(nowNanos: Long)

    companion object {
        fun create(mode: ZoomMode, policy: ZoomPolicy): ZoomStrategy = when (mode) {
            ZoomMode.OFF -> NoZoomStrategy(policy)
            ZoomMode.MLKIT -> MlKitSuggestionStrategy(policy)
            ZoomMode.CUSTOM -> CustomZoomStrategy(policy)
        }
    }
}
