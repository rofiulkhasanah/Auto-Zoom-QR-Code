package com.rofiulkhasanah.autozoomqr.zoomcore

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ManualOverrideTest {
    @Test
    fun `active only during the override duration`() {
        val override = ManualOverride(durationNanos = 3 * SEC)
        assertFalse(override.isActive(0))

        override.trigger(nowNanos = 1 * SEC)

        assertTrue(override.isActive(3 * SEC))
        assertFalse(override.isActive(4 * SEC))
    }
}
