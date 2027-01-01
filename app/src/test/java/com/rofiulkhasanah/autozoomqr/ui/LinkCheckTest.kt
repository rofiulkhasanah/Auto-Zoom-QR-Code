package com.rofiulkhasanah.autozoomqr.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkCheckTest {
    @Test
    fun `https link is opened as is`() {
        val link = LinkCheck.parse("https://contoh.id/absen?kelas=A1", allowNoScheme = false)!!

        assertEquals("https://contoh.id/absen?kelas=A1", link.url)
        assertEquals("contoh.id", link.host)
        assertTrue(link.secure)
    }

    @Test
    fun `http link is allowed but marked insecure`() {
        val link = LinkCheck.parse("HTTP://Contoh.ID", allowNoScheme = false)!!

        assertEquals("contoh.id", link.host)
        assertFalse(link.secure)
    }

    @Test
    fun `link without scheme gets https when ML Kit says it is a URL`() {
        assertEquals("https://www.contoh.id/promo", LinkCheck.parse("www.contoh.id/promo", allowNoScheme = true)?.url)
        assertEquals("https://contoh.id:8080/x", LinkCheck.parse("contoh.id:8080/x", allowNoScheme = true)?.url)
        assertNull(LinkCheck.parse("www.contoh.id", allowNoScheme = false))
    }

    @Test
    fun `other schemes are never opened`() {
        listOf(
            "intent://scan/#Intent;scheme=zxing;package=com.example;end",
            "javascript:alert(1)",
            "file:///sdcard/secret.txt",
            "content://com.example.provider/data",
            "tel:08123456789",
            "market://details?id=com.example"
        ).forEach { assertNull(it, LinkCheck.parse(it, allowNoScheme = true)) }
    }

    @Test
    fun `the real host is shown, not the user-info trick`() {
        assertEquals("evil.example", LinkCheck.parse("https://bank.co.id@evil.example/login", allowNoScheme = false)?.host)
    }

    @Test
    fun `plain text, empty values and unreadable hosts are not links`() {
        assertNull(LinkCheck.parse("HELLO-ZOOM", allowNoScheme = true))
        assertNull(LinkCheck.parse("halo dunia.com", allowNoScheme = true))
        assertNull(LinkCheck.parse("   ", allowNoScheme = true))
        assertNull(LinkCheck.parse("https://bänk.example", allowNoScheme = false))
    }
}
