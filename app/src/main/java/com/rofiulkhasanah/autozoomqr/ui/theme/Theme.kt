package com.rofiulkhasanah.autozoomqr.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Scan box colors. */
object ScanColors {
    val Idle = Color(0xFFFFFFFF)
    val Working = Color(0xFFFFC107)
    val Success = Color(0xFF4CAF50)
    val Scrim = Color(0x80000000)

    /** Behind the sticker on success. */
    val SuccessScrim = Color(0xD9000000)
}

/** Camera screen, so dark theme only. */
@Composable
fun AutoZoomQrTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(primary = ScanColors.Working, secondary = ScanColors.Success),
        content = content
    )
}
