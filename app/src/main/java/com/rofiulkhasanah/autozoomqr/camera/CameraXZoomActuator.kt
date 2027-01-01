package com.rofiulkhasanah.autozoomqr.camera

import android.os.SystemClock
import android.util.Log
import androidx.camera.core.Camera
import androidx.camera.core.FocusMeteringAction
import androidx.camera.view.PreviewView
import com.rofiulkhasanah.autozoomqr.zoomcore.model.Point
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Zoom and focus through CameraX. Zoom is stepped over [animationMillis] so the preview doesn't jump. */
class CameraXZoomActuator(
    private val camera: Camera,
    private val previewView: PreviewView,
    private val scope: CoroutineScope,
    private val animationMillis: Long = 200
) : ZoomActuator {
    private var animation: Job? = null
    private var animationTarget: Float? = null
    private var lastFocusMillis = 0L

    override fun setZoom(ratio: Float, animate: Boolean) {
        scope.launch(Dispatchers.Main) {
            val state = camera.cameraInfo.zoomState.value ?: return@launch
            val target = ratio.coerceIn(state.minZoomRatio, state.maxZoomRatio)
            if (abs(target - state.zoomRatio) >= 0.05f) Log.d(TAG, "zoom %.2f -> %.2f".format(state.zoomRatio, target))
            if (!animate) {
                animation?.cancel()
                animationTarget = null
                camera.cameraControl.setZoomRatio(target)
                return@launch
            }
            if (animation?.isActive == true && animationTarget == target) return@launch
            animation?.cancel()
            animationTarget = target
            val from = state.zoomRatio
            if (abs(from - target) < 0.01f) return@launch
            animation = launch {
                val steps = (animationMillis / FRAME_MILLIS).coerceAtLeast(1)
                for (i in 1..steps) {
                    camera.cameraControl.setZoomRatio(from + (target - from) * i / steps)
                    delay(FRAME_MILLIS)
                }
            }
        }
    }

    override fun focusAt(point: Point) {
        scope.launch(Dispatchers.Main) {
            val now = SystemClock.elapsedRealtime()
            // Re-focusing every frame makes the lens hunt; once per second is enough.
            if (now - lastFocusMillis < FOCUS_INTERVAL_MILLIS) return@launch
            if (previewView.width == 0 || previewView.height == 0) return@launch
            lastFocusMillis = now
            val meteringPoint = previewView.meteringPointFactory.createPoint(
                point.x * previewView.width,
                point.y * previewView.height
            )
            val action = FocusMeteringAction.Builder(meteringPoint, FocusMeteringAction.FLAG_AF)
                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                .build()
            camera.cameraControl.startFocusAndMetering(action)
        }
    }

    override fun enableTorch(enabled: Boolean) {
        scope.launch(Dispatchers.Main) { camera.cameraControl.enableTorch(enabled) }
    }

    private companion object {
        const val TAG = "ZoomActuator"
        const val FRAME_MILLIS = 16L
        const val FOCUS_INTERVAL_MILLIS = 1000L
    }
}
