package com.rofiulkhasanah.autozoomqr.camera

import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageProxy
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.ZoomSuggestionOptions
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage

/** Raw ML Kit result; corners are in the rotated (upright) image coordinates. */
class RawDecode(val rawValue: String, val valueType: Int, val corners: FloatArray?)

/**
 * Two ML Kit clients: a plain one and one with zoom suggestions for Mode B.
 * The zoom callback comes on the main thread.
 */
class MlKitQrDecoder(private val onZoomSuggestion: (Float) -> Boolean) {
    private val plainScanner: BarcodeScanner = BarcodeScanning.getClient(baseOptions().build())

    @Volatile
    private var zoomScanner: BarcodeScanner? = null

    /** Create the Mode B client once the camera's max zoom is known. */
    fun configureZoomSuggestion(maxSupportedZoomRatio: Float) {
        val options = baseOptions()
            .setZoomSuggestionOptions(
                ZoomSuggestionOptions.Builder { ratio -> onZoomSuggestion(ratio) }
                    .setMaxSupportedZoomRatio(maxSupportedZoomRatio)
                    .build()
            )
            .build()
        zoomScanner?.close()
        zoomScanner = BarcodeScanning.getClient(options)
    }

    /** Blocking, so the frame can be closed right after. */
    @androidx.annotation.OptIn(ExperimentalGetImage::class)
    fun decode(image: ImageProxy, useZoomSuggestion: Boolean): RawDecode? {
        val mediaImage = image.image ?: return null
        val input = InputImage.fromMediaImage(mediaImage, image.imageInfo.rotationDegrees)
        val scanner = if (useZoomSuggestion) zoomScanner ?: plainScanner else plainScanner
        val barcodes = Tasks.await(scanner.process(input))
        val barcode = barcodes.firstOrNull { it.rawValue != null } ?: return null
        val corners = barcode.cornerPoints?.takeIf { it.size == 4 }?.let { points ->
            FloatArray(8).also { out ->
                points.forEachIndexed { i, p ->
                    out[i * 2] = p.x.toFloat()
                    out[i * 2 + 1] = p.y.toFloat()
                }
            }
        }
        return RawDecode(barcode.rawValue!!, barcode.valueType, corners)
    }

    fun close() {
        plainScanner.close()
        zoomScanner?.close()
    }

    private fun baseOptions() = BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE)
}
