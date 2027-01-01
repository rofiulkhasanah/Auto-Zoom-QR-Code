package com.rofiulkhasanah.autozoomqr.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiQrTest {
    @Test
    fun `reads name, security and password`() {
        assertEquals(WifiQr("Kantor", "WPA", "rahasia123", hidden = false), WifiQr.parse("WIFI:S:Kantor;T:WPA;P:rahasia123;;"))
    }

    @Test
    fun `field order does not matter and the prefix is case-insensitive`() {
        assertEquals(WifiQr("Kantor", "WPA", "rahasia123", hidden = true), WifiQr.parse("wifi:P:rahasia123;H:true;T:WPA;S:Kantor;;"))
    }

    @Test
    fun `escaped characters are kept in the value`() {
        val wifi = WifiQr.parse("""WIFI:S:Rumah\;Lt 2;T:WPA;P:a\:b\;c\\d;;""")!!

        assertEquals("Rumah;Lt 2", wifi.ssid)
        assertEquals("""a:b;c\d""", wifi.password)
    }

    @Test
    fun `open network has no security and no password`() {
        val wifi = WifiQr.parse("WIFI:S:Kafe;T:nopass;P:;;")!!

        assertNull(wifi.security)
        assertNull(wifi.password)
    }

    @Test
    fun `fallback mask hides the password, escaped semicolons included`() {
        assertEquals("WIFI:T:WPA;P:••••••••;;", WifiQr.maskPassword("WIFI:T:WPA;P:rahasia;;"))
        assertEquals("WIFI:P:••••••••;S:x;;", WifiQr.maskPassword("""WIFI:P:a\;b;S:x;;"""))
        assertEquals("WIFI:S:SuperP:ok;;", WifiQr.maskPassword("WIFI:S:SuperP:ok;;"))
    }

    @Test
    fun `not a WiFi QR or missing name gives null`() {
        assertNull(WifiQr.parse("https://contoh.id"))
        assertNull(WifiQr.parse("WIFI:T:WPA;P:rahasia;;"))
        assertTrue(WifiQr.parse("WIFI:S:x;;") != null)
    }
}
