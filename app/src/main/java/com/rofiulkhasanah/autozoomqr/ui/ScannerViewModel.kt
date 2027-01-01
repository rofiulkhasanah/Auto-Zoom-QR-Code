package com.rofiulkhasanah.autozoomqr.ui

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import com.rofiulkhasanah.autozoomqr.camera.CameraFacts
import com.rofiulkhasanah.autozoomqr.camera.FrameResult
import com.rofiulkhasanah.autozoomqr.camera.FrameSink
import com.rofiulkhasanah.autozoomqr.camera.ZoomActuator
import com.rofiulkhasanah.autozoomqr.zoom.FrameInput
import com.rofiulkhasanah.autozoomqr.zoom.ZoomMode
import com.rofiulkhasanah.autozoomqr.zoom.ZoomStrategy
import com.rofiulkhasanah.autozoomqr.zoomcore.BoxSmoother
import com.rofiulkhasanah.autozoomqr.zoomcore.CropStabilizer
import com.rofiulkhasanah.autozoomqr.zoomcore.SmoothingPolicy
import com.rofiulkhasanah.autozoomqr.zoomcore.ZoomPolicy
import com.rofiulkhasanah.autozoomqr.zoomcore.model.Box
import com.rofiulkhasanah.autozoomqr.zoomcore.model.Hint
import com.rofiulkhasanah.autozoomqr.zoomcore.model.ViewSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Glue between the frame analyzer, the zoom strategy and the UI.
 *
 * `onFrame` runs on the analyzer thread and user actions on the main thread, hence the lock.
 * [clock] must match the frame timestamps (`SystemClock.elapsedRealtimeNanos`).
 */
class ScannerViewModel(private val clock: () -> Long = { SystemClock.elapsedRealtimeNanos() }) :
    ViewModel(),
    FrameSink {

    private val lock = Any()
    private val _state = MutableStateFlow(ScannerUiState())
    val state: StateFlow<ScannerUiState> = _state.asStateFlow()

    @Volatile private var analyzing = true

    @Volatile private var actuator: ZoomActuator? = null

    private var strategy: ZoomStrategy = ZoomStrategy.create(_state.value.mode, _state.value.policy)
    private val smoother = BoxSmoother(_state.value.smoothing)
    private var smootherZoom = 1f
    private val cropStabilizer = CropStabilizer()
    private var attemptStartNanos = clock()
    private var lastSeenNanos = attemptStartNanos
    private var trackedSinceNanos: Long? = null
    private var frames = 0
    private val frameTimes = ArrayDeque<Long>()
    private var zoomingUntilNanos = 0L
    private var ignoreValue: String? = null
    private var ignoreUntilNanos = 0L
    private var googleScanStartNanos = 0L

    // ---- Camera lifecycle ----

    fun onCameraReady(actuator: ZoomActuator, facts: CameraFacts) = synchronized(lock) {
        this.actuator = actuator
        _state.update { it.copy(camera = facts, cameraFailed = false) }
        startAttempt(clock())
    }

    fun onCameraReleased() {
        actuator = null
    }

    fun onCameraError() = _state.update { it.copy(cameraFailed = true) }

    fun retryCamera() = _state.update { it.copy(cameraFailed = false, cameraRetryKey = it.cameraRetryKey + 1) }

    /** Current zoom from CameraX `zoomState`. */
    fun onZoomState(ratio: Float) = _state.update { it.copy(zoomRatio = ratio) }

    // ---- FrameSink (analyzer thread) ----

    override fun isAnalyzing(): Boolean = analyzing

    override fun useZoomSuggestion(): Boolean = _state.value.mode == ZoomMode.MLKIT

    override fun onFrame(frame: FrameResult): Unit = synchronized(lock) {
        if (!analyzing) return
        val now = frame.timestampNanos
        frames++
        frameTimes.addLast(now)
        while (frameTimes.isNotEmpty() && now - frameTimes.first() > ONE_SECOND) frameTimes.removeFirst()

        val current = _state.value
        val zoom = current.zoomRatio
        if (zoom != smootherZoom && smootherZoom > 0f) {
            smoother.rescale(zoom / smootherZoom)
            cropStabilizer.rescale(zoom / smootherZoom)
            smootherZoom = zoom
        }

        val decodedBox = frame.decoded?.corners?.let(Box::fromPoints)?.takeIf(::isVisible)
        val detectedBox = Box.fromPoints(frame.detectedCorners)?.takeIf(::isVisible)
        val box = smoother.update(detectedBox ?: decodedBox, now)
        val seen = detectedBox != null || decodedBox != null
        if (seen) lastSeenNanos = now
        val cropBox = cropStabilizer.update(seen = seen, box = box, nowNanos = now)
        // Counted from when the QR was confirmed, so a one-frame false positive doesn't start it.
        trackedSinceNanos = if (cropBox == null) null else trackedSinceNanos ?: now
        val elapsed = (now - attemptStartNanos) / ONE_MILLI
        val debug = DebugInfo(
            fps = frameTimes.size,
            openCvMillis = frame.openCvMillis,
            mlKitMillis = frame.mlKitMillis ?: current.debug.mlKitMillis,
            qrRatio = current.debug.qrRatio,
            elapsedMillis = elapsed,
            frames = frames,
            openCvCorners = frame.detectedCorners,
            mlKitCorners = frame.decoded?.corners.orEmpty()
        )

        val decoded = frame.decoded
        val ignored = decoded?.rawValue == ignoreValue && now < ignoreUntilNanos
        if (decoded != null && !ignored) {
            analyzing = false
            _state.update {
                it.copy(
                    phase = ScanPhase.SUCCESS,
                    box = decodedBox ?: box,
                    cropBox = decodedBox ?: box,
                    hint = Hint.NONE,
                    debug = debug,
                    result = ScanResult(
                        rawValue = decoded.rawValue,
                        valueType = decoded.valueType,
                        elapsedMillis = elapsed,
                        mode = it.mode,
                        zoomRatio = zoom,
                        frames = frames,
                        snapshot = decoded.snapshot()
                    )
                )
            }
            return
        }

        val decision = strategy.onFrame(
            FrameInput(
                box = box,
                view = ViewSize(frame.viewWidth, frame.viewHeight),
                currentZoom = zoom,
                cameraMaxZoom = current.camera?.maxZoom ?: 1f,
                nowNanos = now
            )
        )
        decision.command?.let { command ->
            actuator?.setZoom(command.targetZoom)
            command.focus?.let { actuator?.focusAt(it) }
            zoomingUntilNanos = now + ZOOMING_LABEL_NANOS
        }
        val phase = when {
            box == null -> ScanPhase.SEARCHING
            decision.hint != Hint.NONE -> ScanPhase.OFF_CENTER
            now < zoomingUntilNanos -> ScanPhase.ZOOMING
            // Not confirmed yet, could be a false positive.
            cropBox == null -> ScanPhase.SEARCHING
            else -> ScanPhase.DETECTED
        }
        _state.update {
            it.copy(
                phase = phase,
                box = box,
                cropBox = cropBox,
                hint = decision.hint,
                notFoundForLong = now - lastSeenNanos > NOT_FOUND_HINT_NANOS,
                hardToRead = trackedSinceNanos?.let { now - it > HARD_TO_READ_HINT_NANOS } ?: false,
                // Debug data changes every frame. Only push it while the panel is open, otherwise the
                // whole screen recomposes per frame and the animations stutter.
                debug = if (it.debugVisible) debug.copy(qrRatio = decision.qrRatio) else it.debug
            )
        }
    }

    /** ML Kit zoom suggestion (Mode B). Called on the main thread. */
    fun onMlKitZoomSuggestion(ratio: Float): Boolean = synchronized(lock) {
        if (!analyzing) return false
        val now = clock()
        val target = strategy.onMlKitSuggestion(ratio, _state.value.camera?.maxZoom ?: 1f, now) ?: return false
        val camera = actuator ?: return false
        camera.setZoom(target)
        zoomingUntilNanos = now + ZOOMING_LABEL_NANOS
        true
    }

    // ---- User actions (main thread) ----

    fun selectMode(mode: ZoomMode): Unit = synchronized(lock) {
        if (mode == _state.value.mode) return
        strategy = ZoomStrategy.create(mode, _state.value.policy)
        _state.update { it.copy(mode = mode) }
        startAttempt(clock())
    }

    /** "Scan lagi" button or bottom sheet dismissed. */
    fun scanAgain() = synchronized(lock) {
        val now = clock()
        ignoreValue = _state.value.result?.rawValue
        ignoreUntilNanos = now + IGNORE_SAME_NANOS
        startAttempt(now)
    }

    /** Slider value. Pauses auto-zoom for a few seconds. */
    fun onManualZoom(ratio: Float) = synchronized(lock) {
        strategy.onManualZoom(clock())
        val current = _state.value
        actuator?.setZoom(ratio.coerceIn(current.minUsableZoom, current.maxUsableZoom), animate = false)
    }

    /** Pinch gesture: [scale] is the change since the previous event. */
    fun onPinch(scale: Float) = onManualZoom(_state.value.zoomRatio * scale)

    fun toggleTorch() {
        val enabled = !_state.value.torchOn
        actuator?.enableTorch(enabled)
        _state.update { it.copy(torchOn = enabled) }
    }

    fun toggleDebug() = _state.update { it.copy(debugVisible = !it.debugVisible) }

    fun updatePolicy(policy: ZoomPolicy) = synchronized(lock) {
        strategy.policy = policy
        _state.update { it.copy(policy = policy) }
    }

    fun updateSmoothing(smoothing: SmoothingPolicy) = synchronized(lock) {
        smoother.policy = smoothing
        _state.update { it.copy(smoothing = smoothing) }
    }

    fun onMessageShown() = _state.update { it.copy(message = null) }

    // ---- Mode A: Google Code Scanner ----

    fun onGoogleScanStarted() = synchronized(lock) {
        analyzing = false
        googleScanStartNanos = clock()
        _state.update { it.copy(googleScannerRunning = true) }
    }

    fun onGoogleScanResult(rawValue: String, valueType: Int) = synchronized(lock) {
        val elapsed = (clock() - googleScanStartNanos) / ONE_MILLI
        _state.update {
            it.copy(
                googleScannerRunning = false,
                phase = ScanPhase.SUCCESS,
                box = null,
                result = ScanResult(rawValue, valueType, elapsed, mode = null, zoomRatio = null, frames = null, fromGoogleScanner = true)
            )
        }
    }

    fun onGoogleScanCancelled() = synchronized(lock) {
        _state.update { it.copy(googleScannerRunning = false) }
        startAttempt(clock())
    }

    fun onGoogleScanFailed(message: String) = synchronized(lock) {
        _state.update { it.copy(googleScannerRunning = false, message = message) }
        startAttempt(clock())
    }

    /** Every attempt starts from the same state, so scan times are comparable. */
    private fun startAttempt(now: Long) {
        smoother.reset()
        cropStabilizer.reset()
        strategy.reset(now)
        attemptStartNanos = now
        lastSeenNanos = now
        trackedSinceNanos = null
        frames = 0
        frameTimes.clear()
        zoomingUntilNanos = 0L
        actuator?.setZoom(1f)
        analyzing = true
        _state.update {
            it.copy(
                phase = ScanPhase.SEARCHING,
                box = null,
                cropBox = null,
                hint = Hint.NONE,
                notFoundForLong = false,
                hardToRead = false,
                result = null,
                debug = DebugInfo()
            )
        }
    }

    /** Ignore QR codes whose center is outside the visible preview. */
    private fun isVisible(box: Box): Boolean = box.centerX in 0f..1f && box.centerY in 0f..1f

    override fun onCleared() {
        actuator = null
    }

    private companion object {
        const val ONE_MILLI = 1_000_000L
        const val ONE_SECOND = 1_000_000_000L
        const val ZOOMING_LABEL_NANOS = 400 * ONE_MILLI
        const val IGNORE_SAME_NANOS = 2 * ONE_SECOND
        const val NOT_FOUND_HINT_NANOS = 8 * ONE_SECOND
        const val HARD_TO_READ_HINT_NANOS = 5 * ONE_SECOND
    }
}
