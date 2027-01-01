package com.rofiulkhasanah.autozoomqr.zoomcore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoxSmootherTest {
    private val smoother = BoxSmoother(SmoothingPolicy(alpha = 0.5f))

    @Test
    fun `first detection is shown as is`() {
        val box = boxAt(0.5f, 0.5f, 0.2f)

        assertEquals(box, smoother.update(box, 0))
    }

    @Test
    fun `next detections are smoothed with EMA`() {
        smoother.update(boxAt(0.50f, 0.5f, 0.2f), 0)

        val smoothed = smoother.update(boxAt(0.60f, 0.5f, 0.2f), 33 * MS)!!

        assertEquals(0.55f, smoothed.centerX, 0.0001f)
    }

    @Test
    fun `box is held for 500 ms after the QR disappears, then dropped`() {
        val box = boxAt(0.5f, 0.5f, 0.2f)
        smoother.update(box, 0)

        assertEquals(box, smoother.update(null, 400 * MS))
        assertNull(smoother.update(null, 600 * MS))
    }

    @Test
    fun `stays on the tracked QR when another QR appears far away`() {
        val tracked = boxAt(0.3f, 0.3f, 0.2f)
        smoother.update(tracked, 0)

        repeat(4) { i ->
            val shown = smoother.update(boxAt(0.8f, 0.8f, 0.2f), (i + 1) * 33 * MS)
            assertEquals(tracked, shown)
        }
    }

    @Test
    fun `switches to the other QR after it is seen five frames in a row`() {
        smoother.update(boxAt(0.3f, 0.3f, 0.2f), 0)
        val other = boxAt(0.8f, 0.8f, 0.2f)

        var shown = smoother.update(other, 33 * MS)
        repeat(4) { i -> shown = smoother.update(other, (i + 2) * 33 * MS) }

        assertEquals(other, shown)
    }

    @Test
    fun `rescale moves the box like a centered zoom`() {
        smoother.update(boxAt(0.6f, 0.5f, 0.1f), 0)

        smoother.rescale(2f)
        val shown = smoother.update(null, 10 * MS)!!

        assertEquals(0.7f, shown.centerX, 0.0001f)
        assertEquals(0.2f, shown.width, 0.0001f)
    }
}
