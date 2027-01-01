package com.rofiulkhasanah.autozoomqr.camera

import androidx.annotation.OptIn
import androidx.camera.core.ImageProxy
import androidx.camera.view.PreviewView
import androidx.camera.view.TransformExperimental
import androidx.camera.view.transform.CoordinateTransform
import androidx.camera.view.transform.ImageProxyTransformFactory
import androidx.camera.view.transform.OutputTransform
import com.rofiulkhasanah.autozoomqr.zoomcore.model.Point

// CoordinateTransform is still @TransformExperimental in CameraX 1.7.

/** Snapshot of the PreviewView taken on the main thread (its getters are `@UiThread`). */
@OptIn(TransformExperimental::class)
class PreviewGeometry(val transform: OutputTransform, val width: Float, val height: Float)

/**
 * Analysis coordinates -> normalized PreviewView coordinates, via CameraX CoordinateTransform.
 * Preview and ImageAnalysis must share one ViewPort.
 */
@OptIn(TransformExperimental::class)
class PreviewCoordinateMapper {
    @Volatile
    var geometry: PreviewGeometry? = null
        private set

    // isUsingCropRect stays false: OpenCV and ML Kit return whole-buffer coordinates. With true,
    // every box moved by the crop offset (72 px on the emulator's 1280x720 buffer).

    /** For OpenCV results: raw, unrotated buffer coordinates. */
    private val rawFactory = ImageProxyTransformFactory()

    /** For ML Kit results: ML Kit returns coordinates of the rotated (upright) image. */
    private val rotatedFactory = ImageProxyTransformFactory().apply { isUsingRotationDegrees = true }

    /** Call on the main thread whenever the PreviewView layout or stream changes. */
    fun refresh(previewView: PreviewView) {
        val transform = previewView.outputTransform ?: return
        if (previewView.width == 0 || previewView.height == 0) return
        geometry = PreviewGeometry(transform, previewView.width.toFloat(), previewView.height.toFloat())
    }

    fun mapRaw(image: ImageProxy, corners: FloatArray): List<Point> = map(rawFactory, image, corners)

    fun mapRotated(image: ImageProxy, corners: FloatArray): List<Point> = map(rotatedFactory, image, corners)

    private fun map(factory: ImageProxyTransformFactory, image: ImageProxy, corners: FloatArray): List<Point> {
        val target = geometry ?: return emptyList()
        val points = corners.copyOf()
        CoordinateTransform(factory.getOutputTransform(image), target.transform).mapPoints(points)
        return List(points.size / 2) { i -> Point(points[i * 2] / target.width, points[i * 2 + 1] / target.height) }
    }
}
