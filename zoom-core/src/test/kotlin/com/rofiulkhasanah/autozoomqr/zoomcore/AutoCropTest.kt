package com.rofiulkhasanah.autozoomqr.zoomcore

import com.rofiulkhasanah.autozoomqr.zoomcore.model.Box
import com.rofiulkhasanah.autozoomqr.zoomcore.model.ViewSize
import org.junit.Assert.assertEquals
import org.junit.Test

class AutoCropTest {
    // Scan box: 650 px square in the middle of a 1000 x 2000 preview.
    private val view = ViewSize(1000f, 2000f)

    @Test
    fun `small centered QR is enlarged to fill 70 percent of the box`() {
        // 200 px QR in the middle: 650 * 0.7 / 200 = 2.275.
        val crop = AutoCrop.transform(Box(0.4f, 0.45f, 0.6f, 0.55f), view)

        assertEquals(2.275f, crop.scale, EPS)
        assertQrCenterOnScreenCenter(crop, Box(0.4f, 0.45f, 0.6f, 0.55f))
    }

    @Test
    fun `off-center QR is moved into the box`() {
        // QR in the top-left corner: center (100, 300) px.
        val qr = Box(0.05f, 0.125f, 0.15f, 0.175f)

        val crop = AutoCrop.transform(qr, view)

        assertQrCenterOnScreenCenter(crop, qr)
    }

    @Test
    fun `scale is limited to the max scale`() {
        // 20 px QR would need 22.75x.
        val crop = AutoCrop.transform(Box(0.49f, 0.495f, 0.51f, 0.505f), view)

        assertEquals(AutoCrop.DEFAULT_MAX_SCALE, crop.scale, EPS)
    }

    @Test
    fun `QR bigger than the box is only centered, never shrunk`() {
        val qr = Box(0.0f, 0.3f, 0.9f, 0.75f)

        val crop = AutoCrop.transform(qr, view)

        assertEquals(1f, crop.scale, EPS)
        assertQrCenterOnScreenCenter(crop, qr)
    }

    private fun assertQrCenterOnScreenCenter(crop: CropTransform, qr: Box) {
        val screenX = qr.centerX * view.width * crop.scale + crop.translationX
        val screenY = qr.centerY * view.height * crop.scale + crop.translationY
        assertEquals(view.width / 2f, screenX, 0.01f)
        assertEquals(view.height / 2f, screenY, 0.01f)
    }

    private companion object {
        const val EPS = 1e-4f
    }
}
