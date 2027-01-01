package com.rofiulkhasanah.autozoomqr.camera

import android.graphics.Bitmap
import com.rofiulkhasanah.autozoomqr.zoomcore.model.Point

/** QR decoded by ML Kit in one frame. */
data class DecodedQr(
    val rawValue: String,
    /** ML Kit `Barcode.valueType` (URL, TEXT, WIFI, ...). */
    val valueType: Int,
    /** Normalized preview coordinates, empty if mapping failed. */
    val corners: List<Point>,
    /**
     * Builds the sticker ([QrSnapshot]). Lazy, so rejected frames don't pay for it.
     * Only valid inside [FrameSink.onFrame], the frame is closed afterwards.
     */
    val snapshot: () -> Bitmap? = { null }
)

/** What the analyzer found in one frame. Kept simple so the ViewModel can be tested without a camera. */
data class FrameResult(
    /** OpenCV corners, normalized preview coordinates. Empty if nothing was found. */
    val detectedCorners: List<Point>,
    val decoded: DecodedQr?,
    /** Size of the preview view in pixels. */
    val viewWidth: Float,
    val viewHeight: Float,
    val timestampNanos: Long,
    val openCvMillis: Float,
    /** `null` when ML Kit was skipped for this frame. */
    val mlKitMillis: Float?
)

/** Receives analyzer output. Implemented by the ViewModel. */
interface FrameSink {
    /** `false` pauses analysis (after a successful scan, or while Mode A is open). */
    fun isAnalyzing(): Boolean

    /** `true` when ML Kit should run with zoom suggestions (Mode B). */
    fun useZoomSuggestion(): Boolean

    fun onFrame(frame: FrameResult)
}
