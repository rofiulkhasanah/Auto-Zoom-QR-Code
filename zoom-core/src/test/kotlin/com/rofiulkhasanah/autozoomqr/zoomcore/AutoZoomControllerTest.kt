package com.rofiulkhasanah.autozoomqr.zoomcore

import com.rofiulkhasanah.autozoomqr.zoomcore.model.Hint
import com.rofiulkhasanah.autozoomqr.zoomcore.model.ViewSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AutoZoomControllerTest {
    // Square preview keeps the ratio math easy: qrRatio == normalized box width.
    private val square = ViewSize(1000f, 1000f)
    private lateinit var controller: AutoZoomController

    @Before
    fun setUp() {
        controller = AutoZoomController()
        controller.reset(nowNanos = 0)
    }

    @Test
    fun `small centered QR zooms in`() {
        val decision = controller.update(boxAt(0.5f, 0.5f, 0.10f), square, currentZoom = 1f, nowNanos = 10 * MS, cameraMaxZoom = 10f)

        val command = decision.command!!
        assertTrue("expected zoom in, got ${command.targetZoom}", command.targetZoom > 1f)
        assertEquals(0.10f, decision.qrRatio!!, 0.001f)
        assertEquals(0.5f, command.focus!!.x, 0.001f)
    }

    @Test
    fun `QR inside deadband keeps zoom`() {
        val decision = controller.update(boxAt(0.5f, 0.5f, 0.45f), square, 2f, 10 * MS, 10f)

        assertNull(decision.command)
        assertEquals(Hint.NONE, decision.hint)
    }

    @Test
    fun `too big QR zooms out but not below min zoom`() {
        val decision = controller.update(boxAt(0.5f, 0.5f, 0.9f), square, 1.2f, 10 * MS, 10f)

        assertEquals(1f, decision.command!!.targetZoom, 0.001f)
    }

    @Test
    fun `one step never exceeds max step factor`() {
        val decision = controller.update(boxAt(0.5f, 0.5f, 0.02f), square, 1f, 10 * MS, 10f)

        assertEquals(1.5f, decision.command!!.targetZoom, 0.001f)
    }

    @Test
    fun `zoom never exceeds max safe zoom or camera max`() {
        val atSafeLimit = controller.update(boxAt(0.5f, 0.5f, 0.05f), square, 4.5f, 10 * MS, 10f)
        assertEquals(5f, atSafeLimit.command!!.targetZoom, 0.001f)

        controller.reset(0)
        val atCameraLimit = controller.update(boxAt(0.5f, 0.5f, 0.05f), square, 3.5f, 10 * MS, cameraMaxZoom = 4f)
        assertEquals(4f, atCameraLimit.command!!.targetZoom, 0.001f)
    }

    @Test
    fun `cooldown blocks a second step`() {
        val qr = boxAt(0.5f, 0.5f, 0.10f)
        assertNotNull(controller.update(qr, square, 1f, 10 * MS, 10f).command)

        assertNull(controller.update(qr, square, 1.5f, 100 * MS, 10f).command)
        assertNotNull(controller.update(qr, square, 1.5f, 300 * MS, 10f).command)
    }

    @Test
    fun `off-center QR does not zoom in and gives a direction hint`() {
        val left = controller.update(boxAt(0.1f, 0.5f, 0.08f), square, 1f, 10 * MS, 10f)
        assertNull(left.command)
        assertEquals(Hint.MOVE_LEFT, left.hint)

        val bottom = controller.update(boxAt(0.5f, 0.9f, 0.08f), square, 1f, 20 * MS, 10f)
        assertEquals(Hint.MOVE_DOWN, bottom.hint)
    }

    @Test
    fun `zoom in is limited so the QR stays inside the frame`() {
        // Center offset 0.25 + half width 0.05 = 0.30 reach; limit 0.45 -> max factor 1.5.
        val decision = controller.update(boxAt(0.75f, 0.5f, 0.10f), square, 1f, 10 * MS, 10f)
        // 0.75 is inside the safe area (0.2..0.8), so zoom is allowed but capped.
        assertEquals(Hint.NONE, decision.hint)
        assertEquals(1.5f, decision.command!!.targetZoom, 0.001f)

        controller.reset(0)
        // Reach 0.29 + 0.14 = 0.43 -> max factor 1.047 -> change is below 5%, so no command.
        assertNull(controller.update(boxAt(0.79f, 0.5f, 0.28f), square, 1f, 10 * MS, 10f).command)
    }

    @Test
    fun `lost QR returns to 1x after the idle time`() {
        controller.update(boxAt(0.5f, 0.5f, 0.10f), square, 3f, 0, 10f)

        assertNull(controller.update(null, square, 3f, 1 * SEC, 10f).command)
        assertEquals(1f, controller.update(null, square, 3f, 1600 * MS, 10f).command!!.targetZoom, 0.001f)
    }

    @Test
    fun `manual zoom pauses auto zoom for three seconds`() {
        val qr = boxAt(0.5f, 0.5f, 0.10f)
        controller.onManualZoom(nowNanos = 0)

        assertNull(controller.update(qr, square, 1f, 2 * SEC, 10f).command)
        assertNull(controller.update(null, square, 1f, 2900 * MS, 10f).command)
        assertNotNull(controller.update(qr, square, 1f, 3100 * MS, 10f).command)
    }

    @Test
    fun `qr ratio uses real pixels on a tall preview`() {
        // Portrait preview 1000 x 2000: a box 0.2 wide is 200 px, short side is 1000 px.
        val tall = ViewSize(1000f, 2000f)
        val decision = controller.update(boxAt(0.5f, 0.5f, w = 0.2f, h = 0.1f), tall, 1f, 10 * MS, 10f)

        assertEquals(0.2f, decision.qrRatio!!, 0.001f)
    }

    @Test
    fun `hint thresholds follow the safe area`() {
        assertEquals(Hint.NONE, controller.hintFor(boxAt(0.79f, 0.21f, 0.1f)))
        assertEquals(Hint.MOVE_RIGHT, controller.hintFor(boxAt(0.85f, 0.5f, 0.1f)))
        assertEquals(Hint.MOVE_UP, controller.hintFor(boxAt(0.5f, 0.1f, 0.1f)))
    }
}
