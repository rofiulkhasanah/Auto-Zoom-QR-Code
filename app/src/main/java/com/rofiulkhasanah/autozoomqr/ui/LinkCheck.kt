package com.rofiulkhasanah.autozoomqr.ui

import java.net.URI

/** A web link from a QR that is safe to hand to a browser. */
data class WebLink(val url: String, val host: String, val secure: Boolean)

/**
 * Decides whether a QR value may be opened as a link. Only http and https are allowed; anything
 * else (`intent:`, `javascript:`, `file:`, ...) is shown as text and can only be copied.
 */
object LinkCheck {
    private val SCHEME = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):(.*)$")

    /**
     * Returns the link to open, or `null` when [raw] must not be opened.
     * With [allowNoScheme] (ML Kit said it's a URL), `www.contoh.id` becomes `https://www.contoh.id`.
     */
    fun parse(raw: String, allowNoScheme: Boolean): WebLink? {
        val text = raw.trim()
        if (text.isEmpty() || text.any { it.isWhitespace() }) return null

        val match = SCHEME.find(text)
        // "contoh.id:8080/x" is a host and port, not a scheme.
        val scheme = match?.groupValues?.get(1)?.lowercase()?.takeUnless { looksLikeHostAndPort(it, match.groupValues[2]) }
        val url = when (scheme) {
            null -> if (allowNoScheme) "https://$text" else return null
            "http", "https" -> text
            else -> return null
        }

        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        // Null for hosts URI can't read, e.g. non-ASCII ones: safer not to open those.
        val host = uri.host?.lowercase() ?: return null
        if (scheme == null && '.' !in host) return null

        return WebLink(url = url, host = host, secure = uri.scheme.equals("https", ignoreCase = true))
    }

    private fun looksLikeHostAndPort(scheme: String, rest: String): Boolean =
        '.' in scheme || rest.takeWhile { it != '/' }.let { it.isNotEmpty() && it.all(Char::isDigit) }
}
