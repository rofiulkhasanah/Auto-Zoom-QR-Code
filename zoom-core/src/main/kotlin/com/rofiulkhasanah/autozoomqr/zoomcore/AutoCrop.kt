package com.rofiulkhasanah.autozoomqr.zoomcore

import com.rofiulkhasanah.autozoomqr.zoomcore.model.Box
import com.rofiulkhasanah.autozoomqr.zoomcore.model.ViewSize
import kotlin.math.max

/**
 * Scale and shift applied to the preview on screen, in pixels:
 * `screen = preview * scale + translation`, with the origin at the top-left corner.
 */
data class CropTransform(val scale: Float, val translationX: Float, val translationY: Float) {
    companion object {
        val IDENTITY = CropTransform(1f, 0f, 0f)
    }
}

/**
 * Scales and shifts the preview so the tracked QR lands in the scan box.
 *
 * Camera zoom is always centered and can't bring an off-center QR into the box, so the crop
 * does that on screen. Camera zoom (B/C) still adds real detail for decoding.
 */
object AutoCrop {
    /** The QR should fill this fraction of the scan box side. */
    const val DEFAULT_FILL = 0.7f

    /** Max on-screen scale. Beyond this the upscaled preview gets too blurry. */
    const val DEFAULT_MAX_SCALE = 3f

    /**
     * @param qr tracked QR box in normalized preview coordinates.
     * @param view preview size in pixels.
     */
    fun transform(
        qr: Box,
        view: ViewSize,
        fill: Float = DEFAULT_FILL,
        maxScale: Float = DEFAULT_MAX_SCALE,
        boxFraction: Float = ScanArea.DEFAULT_FRACTION
    ): CropTransform {
        val qrSide = max(qr.width * view.width, qr.height * view.height)
        val boxSide = view.shortSide * boxFraction
        // Never shrink the preview: a QR bigger than the box is only centered.
        val scale = if (qrSide > 0f) (boxSide * fill / qrSide).coerceIn(1f, maxScale) else 1f
        // Put the QR center on the screen center, which is the center of the scan box.
        return CropTransform(
            scale = scale,
            translationX = view.width / 2f - qr.centerX * view.width * scale,
            translationY = view.height / 2f - qr.centerY * view.height * scale
        )
    }
}
