package com.rofiulkhasanah.autozoomqr.ui

import android.graphics.Bitmap
import com.rofiulkhasanah.autozoomqr.camera.CameraFacts
import com.rofiulkhasanah.autozoomqr.zoom.ZoomMode
import com.rofiulkhasanah.autozoomqr.zoomcore.CropStabilizer
import com.rofiulkhasanah.autozoomqr.zoomcore.SmoothingPolicy
import com.rofiulkhasanah.autozoomqr.zoomcore.ZoomPolicy
import com.rofiulkhasanah.autozoomqr.zoomcore.model.Box
import com.rofiulkhasanah.autozoomqr.zoomcore.model.Hint
import com.rofiulkhasanah.autozoomqr.zoomcore.model.Point

/** Permission and camera errors are handled by the screen, not here. */
enum class ScanPhase { SEARCHING, DETECTED, ZOOMING, OFF_CENTER, SUCCESS }

/** A finished scan, shown in the bottom sheet. */
data class ScanResult(
    val rawValue: String,
    /** ML Kit `Barcode.valueType`. */
    val valueType: Int,
    val elapsedMillis: Long,
    /** `null` for Mode A. */
    val mode: ZoomMode?,
    /** `null` for Mode A, which doesn't use our camera. */
    val zoomRatio: Float?,
    val frames: Int?,
    val fromGoogleScanner: Boolean = false,
    /** Straightened QR image for the scan box. `null` for Mode A or if it could not be cut out. */
    val snapshot: Bitmap? = null
)

/** Live numbers for the debug panel. */
data class DebugInfo(
    val fps: Int = 0,
    val openCvMillis: Float = 0f,
    val mlKitMillis: Float? = null,
    val qrRatio: Float? = null,
    val elapsedMillis: Long = 0,
    val frames: Int = 0,
    /** Raw OpenCV corners, for the debug outline. */
    val openCvCorners: List<Point> = emptyList(),
    /** ML Kit corners of the last decoded frame, for the debug outline. */
    val mlKitCorners: List<Point> = emptyList()
)

data class ScannerUiState(
    val mode: ZoomMode = ZoomMode.CUSTOM,
    val phase: ScanPhase = ScanPhase.SEARCHING,
    /** Tracked QR, normalized preview coordinates. */
    val box: Box? = null,
    /** Auto-crop target: [box] after [CropStabilizer] (confirmed, held, less jitter). */
    val cropBox: Box? = null,
    val hint: Hint = Hint.NONE,
    val zoomRatio: Float = 1f,
    val camera: CameraFacts? = null,
    val torchOn: Boolean = false,
    /** No QR seen for a while in this attempt: show a "move closer / use torch" hint. */
    val notFoundForLong: Boolean = false,
    /** QR tracked for a while but still not decoded (blurry, damaged, too small). */
    val hardToRead: Boolean = false,
    val debugVisible: Boolean = false,
    val policy: ZoomPolicy = APP_ZOOM_POLICY,
    val smoothing: SmoothingPolicy = SmoothingPolicy(),
    val debug: DebugInfo = DebugInfo(),
    val result: ScanResult? = null,
    val googleScannerRunning: Boolean = false,
    /** Camera could not be bound. The technical reason is only logged. */
    val cameraFailed: Boolean = false,
    /** Bumped by "Coba lagi" so the camera is bound again. */
    val cameraRetryKey: Int = 0,
    /** One-off snackbar message, cleared by `onMessageShown()`. */
    val message: String? = null
) {
    /** Highest zoom the slider and auto-zoom may use. */
    val maxUsableZoom: Float get() = minOf(policy.maxSafeZoom, camera?.maxZoom ?: policy.maxSafeZoom)
    val minUsableZoom: Float get() = camera?.minZoom?.coerceAtMost(1f)?.coerceAtLeast(policy.minZoom) ?: 1f
}

/**
 * Safe-area rule off (1.0): the auto-crop brings off-center QRs into the box anyway.
 * The cap that keeps the QR inside the frame still applies.
 */
val APP_ZOOM_POLICY = ZoomPolicy(safeAreaFraction = 1f)
