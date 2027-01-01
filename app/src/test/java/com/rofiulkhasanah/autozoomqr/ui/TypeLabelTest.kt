package com.rofiulkhasanah.autozoomqr.ui

import com.google.mlkit.vision.barcode.common.Barcode
import com.rofiulkhasanah.autozoomqr.R
import org.junit.Assert.assertEquals
import org.junit.Test

class TypeLabelTest {
    @Test
    fun `every known ML Kit type has its own label, only unknown is "Lainnya"`() {
        val known = listOf(
            Barcode.TYPE_CONTACT_INFO,
            Barcode.TYPE_EMAIL,
            Barcode.TYPE_ISBN,
            Barcode.TYPE_PHONE,
            Barcode.TYPE_PRODUCT,
            Barcode.TYPE_SMS,
            Barcode.TYPE_TEXT,
            Barcode.TYPE_URL,
            Barcode.TYPE_WIFI,
            Barcode.TYPE_GEO,
            Barcode.TYPE_CALENDAR_EVENT,
            Barcode.TYPE_DRIVER_LICENSE
        )
        val labels = known.map(::typeLabelRes)

        assertEquals("each type gets a different label", known.size, labels.toSet().size)
        assertEquals(false, R.string.result_type_other in labels)
        assertEquals(R.string.result_type_other, typeLabelRes(Barcode.TYPE_UNKNOWN))
    }
}
