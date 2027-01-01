package com.rofiulkhasanah.autozoomqr.zoomcore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressiveZoomSchedulerTest {
    private val scheduler = ProgressiveZoomScheduler()

    @Test
    fun `no change during the idle time`() {
        assertNull(scheduler.targetZoom(1400 * MS, maxZoom = 10f))
    }

    @Test
    fun `steps 1x then 2x then 3x and repeats`() {
        assertEquals(1f, scheduler.targetZoom(1600 * MS, 10f))
        assertEquals(2f, scheduler.targetZoom(3100 * MS, 10f))
        assertEquals(3f, scheduler.targetZoom(4100 * MS, 10f))
        assertEquals(1f, scheduler.targetZoom(5100 * MS, 10f))
        assertEquals(2f, scheduler.targetZoom(6600 * MS, 10f))
    }

    @Test
    fun `steps are capped by max zoom`() {
        assertEquals(2.5f, scheduler.targetZoom(4100 * MS, maxZoom = 2.5f))
    }
}
