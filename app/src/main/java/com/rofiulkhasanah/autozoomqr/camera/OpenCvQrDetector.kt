package com.rofiulkhasanah.autozoomqr.camera

import androidx.camera.core.ImageProxy
import kotlin.math.max
import kotlin.math.roundToInt
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import org.opencv.objdetect.QRCodeDetector

/**
 * Finds the QR's 4 corners without decoding, with OpenCV `QRCodeDetector.detect()`.
 * Uses the Y plane scaled down to [targetLongSide] px, plus the full frame for far QRs
 * (see [DetectionResolution]). Analyzer thread only.
 */
class OpenCvQrDetector(private val targetLongSide: Int = 640, private val resolution: DetectionResolution = DetectionResolution()) {
    private val detector = QRCodeDetector()
    private var gray = Mat()
    private val small = Mat()
    private val points = Mat()
    private var bytes = ByteArray(0)

    /** `true` when the last [detect] call searched the full frame (for logs). */
    var lastUsedFullRes = false
        private set

    /** `true` when the last [detect] call dropped a quad that can't be a QR (for logs). */
    var lastRejected = false
        private set

    /** Corners as `[x0, y0, x1, y1, x2, y2, x3, y3]` in raw (unrotated) image buffer pixels, or `null`. */
    fun detect(image: ImageProxy): FloatArray? {
        val width = image.width
        val height = image.height
        copyLuminance(image, width, height)
        lastUsedFullRes = false
        lastRejected = false

        val scale = targetLongSide.toFloat() / max(width, height)
        if (scale >= 1f) return find(gray, 1f)

        if (resolution.tryDownscaledFirst()) {
            Imgproc.resize(
                gray,
                small,
                Size((width * scale).roundToInt().toDouble(), (height * scale).roundToInt().toDouble()),
                0.0,
                0.0,
                Imgproc.INTER_AREA
            )
            find(small, scale)?.let { corners ->
                resolution.onFound(DetectionResolution.longestSide(corners), scale, fullRes = false)
                return corners
            }
            if (!resolution.onDownscaledMiss()) return null
        }

        lastUsedFullRes = true
        val corners = find(gray, 1f)
        if (corners == null) {
            resolution.onFullResMiss()
        } else {
            resolution.onFound(DetectionResolution.longestSide(corners), scale, fullRes = true)
        }
        return corners
    }

    /** Runs `detect()` on [input] and maps the corners back to full-frame pixels. */
    private fun find(input: Mat, scale: Float): FloatArray? {
        val found = detector.detect(input, points)
        if (!found || points.empty() || points.total() < 4) return null

        val corners = FloatArray(8)
        points.get(0, 0, corners)
        for (i in corners.indices) corners[i] = corners[i] / scale
        if (QuadCheck.isPlausibleQr(corners, gray.cols(), gray.rows())) return corners
        lastRejected = true
        return null
    }

    fun release() {
        gray.release()
        small.release()
        points.release()
    }

    private fun copyLuminance(image: ImageProxy, width: Int, height: Int) {
        val plane = image.planes[0]
        val buffer = plane.buffer.duplicate().apply { rewind() }
        val rowStride = plane.rowStride
        val size = width * height
        if (bytes.size != size) bytes = ByteArray(size)
        if (rowStride == width) {
            buffer.get(bytes, 0, size)
        } else {
            for (row in 0 until height) {
                buffer.position(row * rowStride)
                buffer.get(bytes, row * width, width)
            }
        }
        if (gray.rows() != height || gray.cols() != width) {
            gray.release()
            gray = Mat(height, width, CvType.CV_8UC1)
        }
        gray.put(0, 0, bytes)
    }
}
