package com.rofiulkhasanah.autozoomqr.camera

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrSnapshotMathTest {
    // Buffer 1280 x 720, as delivered by the analysis use case in portrait (rotation 90).
    private val w = 1280
    private val h = 720

    @Test
    fun `upright point maps back to the buffer for every rotation`() {
        // Buffer point (100, 50) rotated clockwise gives these upright points.
        val buffer = floatArrayOf(100f, 50f)
        assertArrayEquals(buffer, QrSnapshotMath.uprightToBuffer(floatArrayOf(100f, 50f), 0, w, h), 0.001f)
        assertArrayEquals(buffer, QrSnapshotMath.uprightToBuffer(floatArrayOf(h - 50f, 100f), 90, w, h), 0.001f)
        assertArrayEquals(buffer, QrSnapshotMath.uprightToBuffer(floatArrayOf(w - 100f, h - 50f), 180, w, h), 0.001f)
        assertArrayEquals(buffer, QrSnapshotMath.uprightToBuffer(floatArrayOf(50f, w - 100f), 270, w, h), 0.001f)
    }

    @Test
    fun `region is the bounding box plus margin`() {
        val corners = floatArrayOf(200f, 100f, 400f, 120f, 390f, 300f, 210f, 290f)

        val region = QrSnapshotMath.region(corners, w, h, marginFraction = 0.1f)!!

        // Longer side 200 -> margin 20.
        assertEquals(PixelRegion(180, 80, 420, 320), region)
    }

    @Test
    fun `region is clamped to the buffer`() {
        val corners = floatArrayOf(-30f, -10f, 100f, -10f, 100f, 100f, -30f, 100f)

        val region = QrSnapshotMath.region(corners, w, h, marginFraction = 0f)!!

        assertEquals(0, region.left)
        assertEquals(0, region.top)
    }

    @Test
    fun `region fully outside the buffer is null`() {
        val corners = floatArrayOf(-50f, -50f, -10f, -50f, -10f, -10f, -50f, -10f)

        assertNull(QrSnapshotMath.region(corners, w, h, marginFraction = 0f))
    }

    @Test
    fun `ink table stretches contrast and inverts`() {
        val ink = QrSnapshotMath.inkTable(contrast = 1.6f)

        assertEquals(255, ink[0].toInt() and 0xFF) // black stays full ink
        assertEquals(0, ink[255].toInt() and 0xFF) // white stays paper
        assertEquals(127, ink[128].toInt() and 0xFF) // mid-grey unchanged
        assertEquals(0, ink[210].toInt() and 0xFF) // light grey pushed to white
    }
}
