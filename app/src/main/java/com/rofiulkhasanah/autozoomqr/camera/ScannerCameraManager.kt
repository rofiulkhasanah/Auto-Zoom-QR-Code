package com.rofiulkhasanah.autozoomqr.camera

import android.content.Context
import android.util.Log
import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.rofiulkhasanah.autozoomqr.R
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** Camera info for the debug panel and docs/benchmark.md. */
data class CameraFacts(val minZoom: Float, val maxZoom: Float, val hasFlash: Boolean, val cameraSummary: String)

/**
 * Binds Preview + ImageAnalysis (720p, latest frame only) in one UseCaseGroup sharing the
 * PreviewView's ViewPort, and keeps the mapper up to date.
 */
class ScannerCameraManager(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val previewView: PreviewView,
    private val analyzer: ImageAnalysis.Analyzer,
    private val mapper: PreviewCoordinateMapper,
    private val onCameraReady: (Camera, CameraFacts) -> Unit,
    private val onError: (Throwable) -> Unit
) {
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private var provider: ProcessCameraProvider? = null
    private var released = false
    private var analysis: ImageAnalysis? = null

    private val layoutListener = android.view.View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        mapper.refresh(previewView)
    }

    fun start() {
        previewView.addOnLayoutChangeListener(layoutListener)
        previewView.previewStreamState.observe(lifecycleOwner) { state ->
            if (state == PreviewView.StreamState.STREAMING) mapper.refresh(previewView)
        }
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (released) return@addListener
            try {
                provider = future.get()
                bindWhenLaidOut()
            } catch (e: Exception) {
                onError(e)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    /**
     * [cleanup] runs on the analyzer thread after the last frame, so OpenCV and ML Kit
     * resources aren't freed mid-frame.
     */
    fun release(cleanup: () -> Unit) {
        released = true
        previewView.removeOnLayoutChangeListener(layoutListener)
        analysis?.clearAnalyzer()
        provider?.unbindAll()
        executor.execute(cleanup)
        executor.shutdown()
    }

    private fun bindWhenLaidOut() {
        if (released) return
        val viewPort = previewView.viewPort
        if (viewPort == null) {
            // PreviewView has no size yet: try again after the next layout pass.
            previewView.post { bindWhenLaidOut() }
            return
        }
        val cameraProvider = provider ?: return
        val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(
                        ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
                    )
                    .build()
            )
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
            .also {
                it.setAnalyzer(executor, analyzer)
                this.analysis = it
            }
        val group = UseCaseGroup.Builder()
            .setViewPort(viewPort)
            .addUseCase(preview)
            .addUseCase(analysis)
            .build()

        try {
            cameraProvider.unbindAll()
            val camera = cameraProvider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, group)
            mapper.refresh(previewView)
            onCameraReady(camera, describe(cameraProvider, camera))
        } catch (e: Exception) {
            Log.e(TAG, "Camera bind failed", e)
            onError(e)
        }
    }

    private fun describe(cameraProvider: ProcessCameraProvider, camera: Camera): CameraFacts {
        val zoom = camera.cameraInfo.zoomState.value
        val infos = cameraProvider.availableCameraInfos
        val back = infos.count { it.lensFacing == CameraSelector.LENS_FACING_BACK }
        val front = infos.count { it.lensFacing == CameraSelector.LENS_FACING_FRONT }
        val summary = context.getString(R.string.camera_summary, infos.size, back, front)
        val facts = CameraFacts(
            minZoom = zoom?.minZoomRatio ?: 1f,
            maxZoom = zoom?.maxZoomRatio ?: 1f,
            hasFlash = camera.cameraInfo.hasFlashUnit(),
            cameraSummary = summary
        )
        Log.i(TAG, "Camera facts: $facts")
        return facts
    }

    private companion object {
        const val TAG = "ScannerCamera"
    }
}
