package com.rofiulkhasanah.autozoomqr.ui

import com.rofiulkhasanah.autozoomqr.camera.CameraFacts
import com.rofiulkhasanah.autozoomqr.camera.DecodedQr
import com.rofiulkhasanah.autozoomqr.camera.FrameResult
import com.rofiulkhasanah.autozoomqr.camera.ZoomActuator
import com.rofiulkhasanah.autozoomqr.zoom.ZoomMode
import com.rofiulkhasanah.autozoomqr.zoomcore.model.Hint
import com.rofiulkhasanah.autozoomqr.zoomcore.model.Point
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ScannerViewModelTest {
    private var now = 0L
    private val actuator = FakeZoomActuator()
    private lateinit var viewModel: ScannerViewModel

    @Before
    fun setUp() {
        viewModel = ScannerViewModel(clock = { now })
        viewModel.onCameraReady(actuator, CameraFacts(minZoom = 1f, maxZoom = 8f, hasFlash = true, cameraSummary = "test"))
        actuator.zooms.clear()
    }

    @Test
    fun `decoded QR ends the attempt with timing data and pauses analysis`() {
        viewModel.onFrame(frame(at = 100 * MS, corners = qr(0.45f, 0.55f)))
        viewModel.onFrame(frame(at = 1240 * MS, corners = qr(0.45f, 0.55f), decoded = "HELLO-ZOOM"))

        val state = viewModel.state.value
        assertEquals(ScanPhase.SUCCESS, state.phase)
        val result = state.result!!
        assertEquals("HELLO-ZOOM", result.rawValue)
        assertEquals(1240L, result.elapsedMillis)
        assertEquals(2, result.frames)
        assertEquals(ZoomMode.CUSTOM, result.mode)
        assertFalse(viewModel.isAnalyzing())
    }

    @Test
    fun `scan again resets zoom and ignores the same QR for two seconds`() {
        viewModel.onFrame(frame(at = 100 * MS, decoded = "SAME"))
        now = 1 * SEC
        viewModel.scanAgain()

        assertTrue(viewModel.isAnalyzing())
        assertNull(viewModel.state.value.result)
        assertEquals(listOf(1f), actuator.zooms)

        viewModel.onFrame(frame(at = 2 * SEC, decoded = "SAME"))
        assertNull(viewModel.state.value.result)

        viewModel.onFrame(frame(at = 3100 * MS, decoded = "SAME"))
        assertEquals("SAME", viewModel.state.value.result?.rawValue)
    }

    @Test
    fun `mode C zooms in on a small centered QR`() {
        viewModel.onFrame(frame(at = 100 * MS, corners = qr(0.47f, 0.53f)))

        assertEquals(ScanPhase.ZOOMING, viewModel.state.value.phase)
        assertTrue(actuator.zooms.single() > 1f)
        assertNotNull(actuator.focus)
    }

    @Test
    fun `mode Off never zooms automatically`() {
        viewModel.selectMode(ZoomMode.OFF)
        actuator.zooms.clear()

        repeat(3) { i -> viewModel.onFrame(frame(at = (100 + i * 33) * MS, corners = qr(0.47f, 0.53f))) }

        assertEquals(ScanPhase.DETECTED, viewModel.state.value.phase)
        assertTrue(actuator.zooms.isEmpty())
    }

    @Test
    fun `a one-frame detection keeps the searching look and does not move the crop`() {
        viewModel.selectMode(ZoomMode.OFF)

        viewModel.onFrame(frame(at = 100 * MS, corners = qr(0.47f, 0.53f)))

        val state = viewModel.state.value
        assertEquals(ScanPhase.SEARCHING, state.phase)
        assertNotNull(state.box)
        assertNull(state.cropBox)

        viewModel.onFrame(frame(at = 133 * MS, corners = qr(0.47f, 0.53f)))
        viewModel.onFrame(frame(at = 166 * MS, corners = qr(0.47f, 0.53f)))
        assertNotNull(viewModel.state.value.cropBox)
    }

    @Test
    fun `mode B applies ML Kit suggestions only in mode B`() {
        assertFalse(viewModel.onMlKitZoomSuggestion(3f))

        viewModel.selectMode(ZoomMode.MLKIT)
        actuator.zooms.clear()

        assertTrue(viewModel.useZoomSuggestion())
        assertTrue(viewModel.onMlKitZoomSuggestion(3f))
        assertEquals(listOf(3f), actuator.zooms)
    }

    @Test
    fun `changing mode starts a new attempt`() {
        viewModel.onFrame(frame(at = 100 * MS, corners = qr(0.47f, 0.53f)))

        viewModel.selectMode(ZoomMode.MLKIT)

        val state = viewModel.state.value
        assertEquals(ZoomMode.MLKIT, state.mode)
        assertEquals(ScanPhase.SEARCHING, state.phase)
        assertNull(state.box)
        assertEquals(0, state.debug.frames)
    }

    @Test
    fun `off-center QR is tracked for the auto-crop and zoomed without a hint`() {
        // Small QR near the top-left corner. The app policy has no safe-area rule (auto-crop moves it into the box).
        viewModel.onFrame(frame(at = 100 * MS, corners = qr(0.10f, 0.16f, centerY = 0.2f)))

        val state = viewModel.state.value
        assertEquals(ScanPhase.ZOOMING, state.phase)
        assertEquals(Hint.NONE, state.hint)
        assertNotNull(state.box)
        // Capped so the QR stays in the frame: below the 1.5x step.
        val zoom = actuator.zooms.single()
        assertTrue(zoom > 1f && zoom < 1.5f)
    }

    @Test
    fun `decoded QR anywhere in the frame is accepted and kept for the crop`() {
        viewModel.onFrame(frame(at = 100 * MS, corners = qr(0.70f, 0.80f, centerY = 0.85f), decoded = "CORNER"))

        val state = viewModel.state.value
        assertEquals("CORNER", state.result?.rawValue)
        assertEquals(0.75f, state.box!!.centerX, 1e-4f)
    }

    @Test
    fun `QR snapshot is made only for the accepted frame, not for an ignored one`() {
        var snapshots = 0
        fun decodedFrame(at: Long) = frame(at = at, corners = qr(0.45f, 0.55f), decoded = "HELLO-ZOOM").let {
            it.copy(
                decoded = it.decoded!!.copy(snapshot = {
                    snapshots++
                    null
                })
            )
        }

        viewModel.onFrame(decodedFrame(at = 100 * MS))
        assertEquals(1, snapshots)

        viewModel.scanAgain()
        viewModel.onFrame(decodedFrame(at = 200 * MS)) // same QR right after "scan again": ignored
        assertEquals(1, snapshots)
    }

    @Test
    fun `not-found hint appears after 8 s without any QR and clears when one is seen`() {
        viewModel.onFrame(frame(at = 7900 * MS))
        assertFalse(viewModel.state.value.notFoundForLong)

        viewModel.onFrame(frame(at = 8100 * MS))
        assertTrue(viewModel.state.value.notFoundForLong)

        viewModel.onFrame(frame(at = 8200 * MS, corners = qr(0.45f, 0.55f)))
        assertFalse(viewModel.state.value.notFoundForLong)
    }

    @Test
    fun `hard-to-read hint appears after a QR is tracked for 5 s without decoding, and clears when it is lost`() {
        viewModel.selectMode(ZoomMode.OFF)
        for (t in 0..4900 step 100) viewModel.onFrame(frame(at = t * MS, corners = qr(0.45f, 0.55f)))
        assertFalse(viewModel.state.value.hardToRead)

        for (t in 5000..5400 step 100) viewModel.onFrame(frame(at = t * MS, corners = qr(0.45f, 0.55f)))
        assertTrue(viewModel.state.value.hardToRead)

        // Lost: the smoother (500 ms) and the crop hold (800 ms) let go, then the hint clears.
        for (t in 5500..7500 step 100) viewModel.onFrame(frame(at = t * MS))
        assertFalse(viewModel.state.value.hardToRead)
    }

    @Test
    fun `camera error can be retried, and a working camera clears it`() {
        viewModel.onCameraError()
        assertTrue(viewModel.state.value.cameraFailed)

        viewModel.retryCamera()
        assertFalse(viewModel.state.value.cameraFailed)
        assertEquals(1, viewModel.state.value.cameraRetryKey)

        viewModel.onCameraError()
        viewModel.onCameraReady(actuator, CameraFacts(minZoom = 1f, maxZoom = 8f, hasFlash = true, cameraSummary = "test"))
        assertFalse(viewModel.state.value.cameraFailed)
    }

    @Test
    fun `google scanner result is shown without zoom data`() {
        viewModel.onGoogleScanStarted()
        assertFalse(viewModel.isAnalyzing())
        now = 2 * SEC

        viewModel.onGoogleScanResult("https://contoh.id", valueType = 8)

        val result = viewModel.state.value.result!!
        assertTrue(result.fromGoogleScanner)
        assertEquals(2000L, result.elapsedMillis)
        assertNull(result.zoomRatio)
    }

    private fun frame(at: Long, corners: List<Point> = emptyList(), decoded: String? = null) = FrameResult(
        detectedCorners = corners,
        decoded = decoded?.let { DecodedQr(it, valueType = 7, corners = corners) },
        viewWidth = 1000f,
        viewHeight = 2000f,
        timestampNanos = at,
        openCvMillis = 10f,
        mlKitMillis = 20f
    )

    /** Square QR in a 1000 x 2000 preview, from [from] to [to] horizontally, around [centerY]. */
    private fun qr(from: Float, to: Float, centerY: Float = 0.5f): List<Point> {
        val halfHeight = (to - from) / 4f
        return listOf(
            Point(from, centerY - halfHeight),
            Point(to, centerY - halfHeight),
            Point(to, centerY + halfHeight),
            Point(from, centerY + halfHeight)
        )
    }

    private class FakeZoomActuator : ZoomActuator {
        val zooms = mutableListOf<Float>()
        var focus: Point? = null
        var torch = false

        override fun setZoom(ratio: Float, animate: Boolean) {
            zooms += ratio
        }

        override fun focusAt(point: Point) {
            focus = point
        }

        override fun enableTorch(enabled: Boolean) {
            torch = enabled
        }
    }

    private companion object {
        const val MS = 1_000_000L
        const val SEC = 1_000_000_000L
    }
}
