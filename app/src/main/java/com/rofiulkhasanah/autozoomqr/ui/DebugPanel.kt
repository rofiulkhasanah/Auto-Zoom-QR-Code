package com.rofiulkhasanah.autozoomqr.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rofiulkhasanah.autozoomqr.R
import com.rofiulkhasanah.autozoomqr.camera.CameraFacts
import com.rofiulkhasanah.autozoomqr.ui.theme.AutoZoomQrTheme
import com.rofiulkhasanah.autozoomqr.zoomcore.SmoothingPolicy
import com.rofiulkhasanah.autozoomqr.zoomcore.ZoomPolicy
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Live numbers and tuning sliders. */
@Composable
fun DebugPanel(
    state: ScannerUiState,
    onPolicyChange: (ZoomPolicy) -> Unit,
    onSmoothingChange: (SmoothingPolicy) -> Unit,
    modifier: Modifier = Modifier
) {
    val debug = state.debug
    val camera = state.camera
    val policy = state.policy
    Surface(modifier, color = Color(0xCC000000), shape = MaterialTheme.shapes.medium) {
        Column(
            Modifier
                .padding(12.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(stringResource(R.string.debug_title), style = MaterialTheme.typography.titleSmall)
            val small = MaterialTheme.typography.bodySmall
            Text(
                stringResource(R.string.debug_zoom, state.zoomRatio, camera?.minZoom ?: 1f, camera?.maxZoom ?: 1f, policy.maxSafeZoom),
                style = small
            )
            camera?.let {
                Text(
                    stringResource(R.string.debug_camera, it.cameraSummary, stringResource(if (it.hasFlash) R.string.yes else R.string.no)),
                    style = small
                )
            }
            Text(stringResource(R.string.debug_frames, debug.fps, debug.frames, debug.elapsedMillis.toInt()), style = small)
            Text(
                stringResource(
                    R.string.debug_timing,
                    debug.openCvMillis,
                    debug.mlKitMillis?.let { stringResource(R.string.debug_millis, it) } ?: stringResource(R.string.not_available)
                ),
                style = small
            )
            Text(
                stringResource(
                    R.string.debug_qr_ratio,
                    debug.qrRatio?.let { stringResource(R.string.debug_ratio, it) } ?: stringResource(R.string.not_available),
                    stringResource(state.mode.labelRes)
                ),
                style = small
            )

            LabeledSlider(stringResource(R.string.debug_target_ratio, policy.targetRatio), policy.targetRatio, 0.2f..0.8f) {
                onPolicyChange(policy.copy(targetRatio = it))
            }
            LabeledSlider(stringResource(R.string.debug_alpha, state.smoothing.alpha), state.smoothing.alpha, 0.1f..1f) {
                onSmoothingChange(state.smoothing.copy(alpha = it))
            }
            val cooldownMs = (policy.cooldownNanos / ZoomPolicy.MILLIS).toFloat()
            LabeledSlider(stringResource(R.string.debug_cooldown, cooldownMs.roundToInt()), cooldownMs, 50f..1000f) {
                onPolicyChange(policy.copy(cooldownNanos = it.roundToLong() * ZoomPolicy.MILLIS))
            }
            val maxZoom = maxOf(camera?.maxZoom ?: 10f, 1.5f)
            LabeledSlider(
                stringResource(R.string.debug_max_safe_zoom, policy.maxSafeZoom),
                policy.maxSafeZoom.coerceIn(1f, maxZoom),
                1f..maxZoom
            ) {
                onPolicyChange(policy.copy(maxSafeZoom = it))
            }
        }
    }
}

@Composable
private fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp))
    Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.fillMaxWidth())
}

@Preview
@Composable
private fun DebugPanelPreview() {
    AutoZoomQrTheme {
        DebugPanel(
            state = ScannerUiState(
                zoomRatio = 2.4f,
                camera = CameraFacts(1f, 10f, true, "3 kamera (belakang 2, depan 1)"),
                debug = DebugInfo(fps = 24, openCvMillis = 12.5f, mlKitMillis = 30.1f, qrRatio = 0.21f, elapsedMillis = 1240, frames = 37)
            ),
            onPolicyChange = {},
            onSmoothingChange = {}
        )
    }
}
