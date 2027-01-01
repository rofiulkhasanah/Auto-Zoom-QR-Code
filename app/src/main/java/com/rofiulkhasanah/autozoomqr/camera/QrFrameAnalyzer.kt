package com.rofiulkhasanah.autozoomqr.camera

import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.rofiulkhasanah.autozoomqr.zoomcore.model.Point

/**
 * Per frame: OpenCV finds the QR on a small gray image, ML Kit decodes (when OpenCV found
 * something, or every [mlKitEveryNFrames] frames), corners are mapped to the preview and the
 * result goes to [sink]. The frame is closed after ML Kit is done.
 */
class QrFrameAnalyzer(
    private val detector: OpenCvQrDetector,
    private val decoder: MlKitQrDecoder,
    private val mapper: PreviewCoordinateMapper,
    private val sink: FrameSink,
    private val mlKitEveryNFrames: Int = 3
) : ImageAnalysis.Analyzer {
    private var frameIndex = 0L
    private var lastGeometry = ""
    private var lastBoxLogNanos = 0L
    private val stats = FrameStats()

    override fun analyze(image: ImageProxy) {
        image.use {
            if (!sink.isAnalyzing()) return
            val geometry = mapper.geometry ?: return
            try {
                process(image, geometry)
            } catch (e: Exception) {
                Log.w(TAG, "Frame analysis failed", e)
            }
        }
    }

    private fun process(image: ImageProxy, geometry: PreviewGeometry) {
        frameIndex++
        logGeometryChange(image, geometry)
        val start = SystemClock.elapsedRealtimeNanos()
        val rawCorners = detector.detect(image)
        val afterOpenCv = SystemClock.elapsedRealtimeNanos()

        val runMlKit = rawCorners != null || frameIndex % mlKitEveryNFrames == 0L
        val decoded = if (runMlKit) decoder.decode(image, sink.useZoomSuggestion()) else null
        val afterMlKit = SystemClock.elapsedRealtimeNanos()

        val detectedCorners = rawCorners?.let { mapper.mapRaw(image, it) }.orEmpty()
        val decodedQr = decoded?.let { raw ->
            DecodedQr(
                rawValue = raw.rawValue,
                valueType = raw.valueType,
                corners = raw.corners?.let { mapper.mapRotated(image, it) }.orEmpty(),
                snapshot = {
                    raw.corners?.let { corners ->
                        runCatching { QrSnapshot.create(image, corners) }
                            .onFailure { Log.w(TAG, "QR snapshot failed", it) }
                            .getOrNull()
                    }
                }
            )
        }
        logBoxes(afterMlKit, rawCorners, detectedCorners, decoded?.corners, decodedQr?.corners)
        stats.add(
            afterMlKit,
            (afterOpenCv - start) / 1e6f,
            detector.lastUsedFullRes,
            detector.lastRejected,
            if (runMlKit) (afterMlKit - afterOpenCv) / 1e6f else null
        )

        sink.onFrame(
            FrameResult(
                detectedCorners = detectedCorners,
                decoded = decodedQr,
                viewWidth = geometry.width,
                viewHeight = geometry.height,
                timestampNanos = afterMlKit,
                openCvMillis = (afterOpenCv - start) / 1e6f,
                mlKitMillis = if (runMlKit) (afterMlKit - afterOpenCv) / 1e6f else null
            )
        )
    }

    /** Logs size, rotation and crop rect when they change. */
    private fun logGeometryChange(image: ImageProxy, geometry: PreviewGeometry) {
        val text = "analysis ${image.width}x${image.height} rot=${image.imageInfo.rotationDegrees} " +
            "crop=${image.cropRect.toShortString()} preview=${geometry.width.toInt()}x${geometry.height.toInt()}"
        if (text != lastGeometry) {
            lastGeometry = text
            Log.i(TAG, text)
        }
    }

    /** Raw and mapped corners, at most once a second. For checking the mapping on a device. */
    private fun logBoxes(now: Long, openCvRaw: FloatArray?, openCvMapped: List<Point>, mlKitRaw: FloatArray?, mlKitMapped: List<Point>?) {
        if (openCvRaw == null && mlKitRaw == null) return
        if (now - lastBoxLogNanos < 1_000_000_000L) return
        lastBoxLogNanos = now
        fun FloatArray?.fmt() = this?.joinToString(",", "[", "]") { "%.0f".format(it) } ?: "-"
        fun List<Point>?.fmt() = this?.joinToString(",", "[", "]") { "(%.3f,%.3f)".format(it.x, it.y) } ?: "-"
        val openCvSource = if (detector.lastUsedFullRes) "full" else "small"
        Log.d(
            TAG,
            "opencv($openCvSource) raw=${openCvRaw.fmt()} mapped=${openCvMapped.fmt()} | " +
                "mlkit raw=${mlKitRaw.fmt()} mapped=${mlKitMapped.fmt()}"
        )
    }

    /** Per-second summary for device tests: frame rate and the cost of OpenCV (full-frame tries) and ML Kit. */
    private class FrameStats {
        private var windowStart = 0L
        private var frames = 0
        private var fullRes = 0
        private var rejected = 0
        private var openCvTotal = 0f
        private var openCvMax = 0f
        private var mlKitTotal = 0f
        private var mlKitRuns = 0

        fun add(now: Long, openCvMillis: Float, usedFullRes: Boolean, rejectedQuad: Boolean, mlKitMillis: Float?) {
            if (windowStart == 0L) windowStart = now
            frames++
            if (usedFullRes) fullRes++
            if (rejectedQuad) rejected++
            openCvTotal += openCvMillis
            openCvMax = maxOf(openCvMax, openCvMillis)
            if (mlKitMillis != null) {
                mlKitTotal += mlKitMillis
                mlKitRuns++
            }
            if (now - windowStart < 1_000_000_000L) return
            val mlKitAvg = if (mlKitRuns > 0) mlKitTotal / mlKitRuns else 0f
            Log.d(
                TAG,
                "stats fps=$frames opencv avg=%.1f max=%.1f ms fullRes=$fullRes/$frames rejected=$rejected mlkit avg=%.1f ms x$mlKitRuns"
                    .format(openCvTotal / frames, openCvMax, mlKitAvg)
            )
            windowStart = now
            frames = 0
            fullRes = 0
            rejected = 0
            openCvTotal = 0f
            openCvMax = 0f
            mlKitTotal = 0f
            mlKitRuns = 0
        }
    }

    private companion object {
        const val TAG = "QrFrameAnalyzer"
    }
}
