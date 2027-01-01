package com.rofiulkhasanah.autozoomqr.ui

/** Fields of a WiFi QR (`WIFI:S:name;T:WPA;P:secret;H:false;;`). */
data class WifiQr(val ssid: String, val security: String?, val password: String?, val hidden: Boolean) {
    companion object {
        /**
         * Parses the WiFi QR format. Fields can come in any order; `\` escapes `;`, `:`, `,`, `"` and `\`.
         * Returns `null` when [raw] is not a WiFi QR or has no network name.
         */
        fun parse(raw: String): WifiQr? {
            if (!raw.startsWith(PREFIX, ignoreCase = true)) return null
            val fields = mutableMapOf<String, String>()
            val field = StringBuilder()
            var escaped = false
            fun endField() {
                val text = field.toString()
                field.clear()
                val colon = text.indexOf(':')
                if (colon > 0) fields.putIfAbsent(text.substring(0, colon).uppercase(), text.substring(colon + 1))
            }
            for (c in raw.substring(PREFIX.length)) {
                when {
                    escaped -> {
                        field.append(c)
                        escaped = false
                    }
                    c == '\\' -> escaped = true
                    c == ';' -> endField()
                    else -> field.append(c)
                }
            }
            endField()

            val ssid = fields["S"]?.takeIf { it.isNotEmpty() } ?: return null
            val security = fields["T"]?.takeUnless { it.isEmpty() || it.equals("nopass", ignoreCase = true) }
            return WifiQr(
                ssid = ssid,
                security = security,
                password = fields["P"]?.takeIf { it.isNotEmpty() },
                hidden = fields["H"].equals("true", ignoreCase = true)
            )
        }

        /** Fallback for WiFi values [parse] can't read: hides every `P:` value in the raw text. */
        fun maskPassword(raw: String): String = PASSWORD.replace(raw) { it.groupValues[1] + MASK }

        /** Fixed length, so the mask doesn't give away how long the password is. */
        const val MASK = "••••••••"

        private const val PREFIX = "WIFI:"
        private val PASSWORD = Regex("""(?i)((?:^WIFI:|;)P:)(?:\\.|[^;])*""")
    }
}
