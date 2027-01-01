package com.rofiulkhasanah.autozoomqr.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectionResolutionTest {
    // 1280 px analysis frame scaled to 640 px.
    private val scale = 0.5f

    @Test
    fun `while nothing is found, the full frame is tried every third frame`() {
        val resolution = DetectionResolution(fullResEveryNMisses = 3)

        val fullResTries = (1..9).map {
            assertTrue(resolution.tryDownscaledFirst())
            resolution.onDownscaledMiss().also { tryFull -> if (tryFull) resolution.onFullResMiss() }
        }

        assertEquals(listOf(false, false, true, false, false, true, false, false, true), fullResTries)
    }

    @Test
    fun `a far QR found in the full frame keeps the full frame until it is big enough`() {
        val resolution = DetectionResolution(minDownscaledSide = 60f)

        // 80 px in the full frame = 40 px downscaled: too small for the downscaled image.
        resolution.onFound(longestSide = 80f, scale = scale, fullRes = true)
        assertFalse(resolution.tryDownscaledFirst())

        // Zoomed in: 160 px = 80 px downscaled, so the cheap path works again.
        resolution.onFound(longestSide = 160f, scale = scale, fullRes = true)
        assertTrue(resolution.tryDownscaledFirst())
    }

    @Test
    fun `losing the QR in the full frame goes back to the downscaled image`() {
        val resolution = DetectionResolution()
        resolution.onFound(longestSide = 80f, scale = scale, fullRes = true)

        resolution.onFullResMiss()

        assertTrue(resolution.tryDownscaledFirst())
    }

    @Test
    fun `a detection resets the miss count`() {
        val resolution = DetectionResolution(fullResEveryNMisses = 3)
        resolution.onDownscaledMiss()
        resolution.onDownscaledMiss()

        resolution.onFound(longestSide = 200f, scale = scale, fullRes = false)

        assertFalse(resolution.onDownscaledMiss())
        assertFalse(resolution.onDownscaledMiss())
        assertTrue(resolution.onDownscaledMiss())
    }

    @Test
    fun `longest side is measured between neighbouring corners`() {
        // Tilted 3-4-5 square: every side is 50 px.
        val corners = floatArrayOf(0f, 0f, 30f, 40f, -10f, 70f, -40f, 30f)

        assertEquals(50f, DetectionResolution.longestSide(corners), 0.001f)
    }
}
