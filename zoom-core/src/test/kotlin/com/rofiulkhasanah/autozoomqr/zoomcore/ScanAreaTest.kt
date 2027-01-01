package com.rofiulkhasanah.autozoomqr.zoomcore

import com.rofiulkhasanah.autozoomqr.zoomcore.model.ViewSize
import org.junit.Assert.assertEquals
import org.junit.Test

class ScanAreaTest {
    @Test
    fun `box is a centered square of 65 percent of the short side`() {
        val view = ViewSize(1000f, 2000f)
        val area = ScanArea.box(view)

        // 650 px square in a 1000 x 2000 preview.
        assertEquals(0.175f, area.left, EPS)
        assertEquals(0.825f, area.right, EPS)
        assertEquals(0.3375f, area.top, EPS)
        assertEquals(0.6625f, area.bottom, EPS)
        assertEquals(area.width * view.width, area.height * view.height, 0.01f)
    }

    private companion object {
        const val EPS = 1e-4f
    }
}
