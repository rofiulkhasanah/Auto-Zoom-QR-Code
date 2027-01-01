package com.rofiulkhasanah.autozoomqr.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.google.mlkit.vision.barcode.common.Barcode
import com.rofiulkhasanah.autozoomqr.R
import com.rofiulkhasanah.autozoomqr.ui.theme.AutoZoomQrTheme
import com.rofiulkhasanah.autozoomqr.zoom.ZoomMode

/** Dismissing the sheet counts as "Scan lagi". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultBottomSheet(result: ScanResult, onScanAgain: () -> Unit) {
    val context = LocalContext.current
    val link = remember(result) { linkOf(result) }
    val wifi = remember(result) { wifiOf(result) }
    ModalBottomSheet(
        onDismissRequest = onScanAgain,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        // Transparent: the overlay already dims the background and the sticker should stay sharp.
        scrimColor = Color.Transparent
    ) {
        ResultContent(
            result = result,
            link = link,
            wifi = wifi,
            // For WiFi the password is what people need; it is copied as sensitive.
            onCopy = {
                val password = wifi?.password
                if (password != null) copyToClipboard(context, password, sensitive = true) else copyToClipboard(context, result.rawValue)
            },
            onOpen = { link?.let { openUrl(context, it.url) } },
            onScanAgain = onScanAgain
        )
    }
}

@Composable
fun ResultContent(
    result: ScanResult,
    link: WebLink?,
    onCopy: () -> Unit,
    onOpen: () -> Unit,
    onScanAgain: () -> Unit,
    wifi: WifiQr? = null
) {
    val empty = result.rawValue.isBlank()
    val blocked = !empty && link == null && result.valueType == Barcode.TYPE_URL
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 16.dp)
    ) {
        if (!empty) {
            Text(
                typeLabel(if (blocked) Barcode.TYPE_TEXT else result.valueType),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (link != null) {
            // Where the link really goes, so a lookalike link is easier to spot.
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(link.host, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f, fill = false))
                if (!link.secure) {
                    Text(
                        stringResource(R.string.result_link_insecure),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        }
        if (empty) {
            Text(stringResource(R.string.result_empty), style = MaterialTheme.typography.titleMedium)
        } else if (wifi != null) {
            // Never show the raw WiFi value: it has the password in plain text.
            WifiDetails(wifi, Modifier.padding(top = 4.dp))
        } else {
            SelectionContainer(Modifier.padding(top = 4.dp)) {
                Text(
                    // A WiFi value we couldn't parse may still hold a password.
                    if (result.valueType == Barcode.TYPE_WIFI) WifiQr.maskPassword(result.rawValue) else result.rawValue,
                    style = if (link != null) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
                    color = if (link != null) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
                    modifier = Modifier
                        .heightIn(max = 160.dp)
                        .verticalScroll(rememberScrollState())
                )
            }
        }
        if (blocked) {
            Text(
                stringResource(R.string.result_link_blocked),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        Text(
            metaText(result),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
        // The main action follows the content: open a safe link, copy anything else.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when {
                // Nothing to copy or open: scanning again is the only useful action.
                empty -> Button(onClick = onScanAgain, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.result_scan_again)) }
                link != null -> {
                    OutlinedButton(onClick = onCopy, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.result_copy)) }
                    Button(onClick = onOpen, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.result_open)) }
                }
                else -> Button(onClick = onCopy, modifier = Modifier.weight(1f)) {
                    Text(stringResource(if (wifi?.password != null) R.string.result_copy_password else R.string.result_copy))
                }
            }
        }
        if (!empty) {
            TextButton(
                onClick = onScanAgain,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) { Text(stringResource(R.string.result_scan_again)) }
        }
    }
}

@Composable
private fun WifiDetails(wifi: WifiQr, modifier: Modifier = Modifier) {
    var showPassword by rememberSaveable(wifi) { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(wifi.ssid, style = MaterialTheme.typography.titleLarge)
        if (wifi.hidden) {
            Text(
                stringResource(R.string.wifi_hidden_network),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        WifiRow(stringResource(R.string.wifi_security), wifi.security ?: stringResource(R.string.wifi_open))
        val password = wifi.password ?: return@Column
        Row(verticalAlignment = Alignment.CenterVertically) {
            WifiRow(
                stringResource(R.string.wifi_password),
                if (showPassword) password else WifiQr.MASK,
                Modifier.weight(1f)
            )
            TextButton(onClick = { showPassword = !showPassword }) {
                Text(stringResource(if (showPassword) R.string.wifi_hide else R.string.wifi_show))
            }
        }
    }
}

@Composable
private fun WifiRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier) {
        Text("$label: ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun wifiOf(result: ScanResult): WifiQr? = if (result.valueType == Barcode.TYPE_WIFI) WifiQr.parse(result.rawValue) else null

/** ML Kit's URL type allows a missing scheme; plain text must spell out http(s) to become a link. */
private fun linkOf(result: ScanResult): WebLink? = LinkCheck.parse(result.rawValue, allowNoScheme = result.valueType == Barcode.TYPE_URL)

@Composable
private fun typeLabel(valueType: Int): String = stringResource(typeLabelRes(valueType))

/** Label for ML Kit's `Barcode.valueType`. Only the label changes; the actions stay Salin / Buka. */
@StringRes
internal fun typeLabelRes(valueType: Int): Int = when (valueType) {
    Barcode.TYPE_URL -> R.string.result_type_url
    Barcode.TYPE_TEXT -> R.string.result_type_text
    Barcode.TYPE_WIFI -> R.string.result_type_wifi
    Barcode.TYPE_PHONE -> R.string.result_type_phone
    Barcode.TYPE_EMAIL -> R.string.result_type_email
    Barcode.TYPE_SMS -> R.string.result_type_sms
    Barcode.TYPE_CONTACT_INFO -> R.string.result_type_contact
    Barcode.TYPE_GEO -> R.string.result_type_geo
    Barcode.TYPE_CALENDAR_EVENT -> R.string.result_type_calendar
    Barcode.TYPE_PRODUCT -> R.string.result_type_product
    Barcode.TYPE_ISBN -> R.string.result_type_isbn
    Barcode.TYPE_DRIVER_LICENSE -> R.string.result_type_driver_license
    else -> R.string.result_type_other
}

@Composable
private fun metaText(result: ScanResult): String {
    val modeLabel = stringResource(result.mode?.labelRes ?: R.string.mode_a_google)
    return if (result.fromGoogleScanner || result.zoomRatio == null || result.frames == null) {
        stringResource(R.string.result_meta_google, modeLabel, result.elapsedMillis.toInt())
    } else {
        stringResource(R.string.result_meta, modeLabel, result.elapsedMillis.toInt(), result.zoomRatio, result.frames)
    }
}

private fun copyToClipboard(context: Context, value: String, sensitive: Boolean = false) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    val clip = ClipData.newPlainText(context.getString(R.string.clip_label), value)
    // Android 13+ hides the clipboard preview for sensitive content.
    if (sensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    }
    clipboard.setPrimaryClip(clip)
    Toast.makeText(context, R.string.result_copied, Toast.LENGTH_SHORT).show()
}

/** [value] must come from [LinkCheck]. */
private fun openUrl(context: Context, value: String) {
    try {
        // BROWSABLE: only apps that accept links from the web may handle it.
        context.startActivity(Intent(Intent.ACTION_VIEW, value.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.result_open_failed, Toast.LENGTH_SHORT).show()
    }
}

@Preview
@Composable
private fun ResultContentPreview() {
    AutoZoomQrTheme {
        Surface {
            ResultContent(
                result = ScanResult("https://contoh.id/absen?kelas=A1", Barcode.TYPE_URL, 1240, ZoomMode.CUSTOM, 2.6f, 37),
                link = WebLink("https://contoh.id/absen?kelas=A1", "contoh.id", secure = true),
                onCopy = {},
                onOpen = {},
                onScanAgain = {}
            )
        }
    }
}

@Preview
@Composable
private fun ResultContentGooglePreview() {
    AutoZoomQrTheme {
        Surface {
            ResultContent(
                result = ScanResult("HELLO-ZOOM", Barcode.TYPE_TEXT, 2100, null, null, null, fromGoogleScanner = true),
                link = null,
                onCopy = {},
                onOpen = {},
                onScanAgain = {}
            )
        }
    }
}

@Preview
@Composable
private fun ResultContentWifiPreview() {
    AutoZoomQrTheme {
        Surface {
            ResultContent(
                result = ScanResult("WIFI:S:Kantor;T:WPA;P:rahasia123;;", Barcode.TYPE_WIFI, 900, ZoomMode.CUSTOM, 1.5f, 12),
                link = null,
                wifi = WifiQr("Kantor", "WPA", "rahasia123", hidden = false),
                onCopy = {},
                onOpen = {},
                onScanAgain = {}
            )
        }
    }
}
