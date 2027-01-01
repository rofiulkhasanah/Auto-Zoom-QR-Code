package com.rofiulkhasanah.autozoomqr.camera

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuadCheckTest {
    // Raw analysis buffer on the V29e.
    private val w = 1280
    private val h = 720

    private fun plausible(vararg corners: Float) = QuadCheck.isPlausibleQr(corners, w, h)

    @Test
    fun `square and rotated or slightly tilted squares are accepted`() {
        assertTrue(plausible(100f, 100f, 200f, 100f, 200f, 200f, 100f, 200f))
        // Rotated 45 degrees.
        assertTrue(plausible(300f, 100f, 400f, 200f, 300f, 300f, 200f, 200f))
        // Corner order reversed (counter-clockwise).
        assertTrue(plausible(100f, 100f, 100f, 200f, 200f, 200f, 200f, 100f))
    }

    @Test
    fun `real QR detections from the V29e log are accepted`() {
        assertTrue(plausible(757f, 242f, 756f, 400f, 596f, 500f, 606f, 298f))
        assertTrue(plausible(990f, 423f, 998f, 610f, 862f, 586f, 876f, 456f))
    }

    @Test
    fun `junk detections from a laptop keyboard in the V29e log are rejected`() {
        // Not convex (crossed corners).
        assertFalse(plausible(1086f, 264f, 1066f, 34f, 1056f, 48f, 1216f, 232f))
        // Two identical corners.
        assertFalse(plausible(1188f, 276f, 1092f, 358f, 1092f, 358f, 1274f, 0f))
        // Far outside the frame.
        assertFalse(plausible(818f, 430f, 532f, 112f, 532f, -18826f, 1240f, 676f))
        // Long thin shape: sides 4.3x apart.
        assertFalse(plausible(1263f, 24f, 1100f, 192f, 1052f, 218f, 1082f, 0f))
        // Sides 2x apart.
        assertFalse(plausible(844f, 510f, 809f, 622f, 712f, 719f, 717f, 486f))
        // One side only 13 px.
        assertFalse(plausible(1185f, 181f, 1139f, 178f, 1165f, 151f, 1175f, 143f))
    }

    @Test
    fun `wrong number of values is rejected`() {
        assertFalse(QuadCheck.isPlausibleQr(floatArrayOf(0f, 0f, 10f, 10f), w, h))
    }
}
