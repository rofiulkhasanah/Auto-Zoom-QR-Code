package com.rofiulkhasanah.autozoomqr.zoomcore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class CropStabilizerTest {
    private val stabilizer = CropStabilizer(confirmFrames = 3, holdNanos = 800 * MS, deadband = 0.02f)
    private val box = boxAt(0.5f, 0.5f, 0.2f)

    @Test
    fun `crop starts only after the QR is seen on 3 frames in a row`() {
        assertNull(stabilizer.update(seen = true, box = box, nowNanos = 0))
        assertNull(stabilizer.update(seen = true, box = box, nowNanos = 33 * MS))
        assertEquals(box, stabilizer.update(seen = true, box = box, nowNanos = 66 * MS))
    }

    @Test
    fun `a one-frame false positive never moves the crop`() {
        stabilizer.update(seen = true, box = box, nowNanos = 0)
        assertNull(stabilizer.update(seen = false, box = box, nowNanos = 33 * MS))
        assertNull(stabilizer.update(seen = true, box = box, nowNanos = 66 * MS))
    }

    @Test
    fun `crop is held for 800 ms after the QR is lost, then released`() {
        confirm(box)

        assertEquals(box, stabilizer.update(seen = false, box = null, nowNanos = 700 * MS))
        assertNull(stabilizer.update(seen = false, box = null, nowNanos = 1000 * MS))
    }

    @Test
    fun `small jitter keeps the same target, a real move updates it`() {
        val first = confirm(box)

        assertSame(first, stabilizer.update(seen = true, box = boxAt(0.51f, 0.5f, 0.2f), nowNanos = 100 * MS))
        val moved = boxAt(0.56f, 0.5f, 0.2f)
        assertEquals(moved, stabilizer.update(seen = true, box = moved, nowNanos = 133 * MS))
    }

    @Test
    fun `rescale follows a camera zoom change`() {
        confirm(box)
        stabilizer.rescale(2f)

        assertEquals(0.4f, stabilizer.update(seen = false, box = null, nowNanos = 100 * MS)!!.width, 0.0001f)
    }

    private fun confirm(b: com.rofiulkhasanah.autozoomqr.zoomcore.model.Box) = (0 until 3).map { i ->
        stabilizer.update(seen = true, box = b, nowNanos = i * 33 * MS)
    }.last()!!
}
