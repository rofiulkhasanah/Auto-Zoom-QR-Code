package com.rofiulkhasanah.autozoomqr.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rofiulkhasanah.autozoomqr.R
import com.rofiulkhasanah.autozoomqr.ui.theme.AutoZoomQrTheme

/** Shown before the camera permission prompt. */
@Composable
fun PermissionScreen(permanentlyDenied: Boolean, onRequest: () -> Unit, onOpenSettings: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(stringResource(R.string.permission_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(
                stringResource(if (permanentlyDenied) R.string.permission_denied_body else R.string.permission_body),
                textAlign = TextAlign.Center
            )
            if (permanentlyDenied) {
                Button(onClick = onOpenSettings) { Text(stringResource(R.string.permission_open_settings)) }
            } else {
                Button(onClick = onRequest) { Text(stringResource(R.string.permission_allow)) }
            }
        }
    }
}

@Preview
@Composable
private fun PermissionScreenPreview() {
    AutoZoomQrTheme { PermissionScreen(permanentlyDenied = false, onRequest = {}, onOpenSettings = {}) }
}

@Preview
@Composable
private fun PermissionScreenDeniedPreview() {
    AutoZoomQrTheme { PermissionScreen(permanentlyDenied = true, onRequest = {}, onOpenSettings = {}) }
}
