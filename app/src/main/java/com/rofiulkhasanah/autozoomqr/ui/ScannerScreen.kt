package com.rofiulkhasanah.autozoomqr.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rofiulkhasanah.autozoomqr.R
import com.rofiulkhasanah.autozoomqr.google.GmsScannerLauncher
import com.rofiulkhasanah.autozoomqr.ui.theme.AutoZoomQrTheme
import com.rofiulkhasanah.autozoomqr.zoom.ZoomMode
import com.rofiulkhasanah.autozoomqr.zoomcore.ScanArea
import com.rofiulkhasanah.autozoomqr.zoomcore.SmoothingPolicy
import com.rofiulkhasanah.autozoomqr.zoomcore.ZoomPolicy
import com.rofiulkhasanah.autozoomqr.zoomcore.model.Box
import com.rofiulkhasanah.autozoomqr.zoomcore.model.Hint
import kotlin.math.abs
import kotlinx.coroutines.delay

/** Callbacks for the stateless [ScannerScreen]. */
class ScannerActions(
    val onModeSelected: (ZoomMode) -> Unit = {},
    val onToggleTorch: () -> Unit = {},
    val onToggleDebug: () -> Unit = {},
    val onManualZoom: (Float) -> Unit = {},
    val onPinch: (Float) -> Unit = {},
    val onGoogleScanner: () -> Unit = {},
    val onScanAgain: () -> Unit = {},
    val onPolicyChange: (ZoomPolicy) -> Unit = {},
    val onSmoothingChange: (SmoothingPolicy) -> Unit = {},
    val onMessageShown: () -> Unit = {},
    val onRetryCamera: () -> Unit = {}
)

/** Permission gate, then the scanner. */
@Composable
fun ScannerRoute(viewModel: ScannerViewModel = viewModel()) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasCameraPermission(context)) }
    var permanentlyDenied by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        granted = isGranted
        permanentlyDenied = !isGranted &&
            context.findActivity()?.let { !ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.CAMERA) } == true
    }
    // Permission can be granted in Settings while the app is in the background.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = hasCameraPermission(context) }

    if (!granted) {
        PermissionScreen(
            permanentlyDenied = permanentlyDenied,
            onRequest = { launcher.launch(Manifest.permission.CAMERA) },
            onOpenSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
                )
            }
        )
        return
    }

    val state by viewModel.state.collectAsStateWithLifecycle()
    val googleFailedText = stringResource(R.string.google_scanner_failed)
    val actions = remember(viewModel) {
        ScannerActions(
            onModeSelected = viewModel::selectMode,
            onToggleTorch = viewModel::toggleTorch,
            onToggleDebug = viewModel::toggleDebug,
            onManualZoom = viewModel::onManualZoom,
            onPinch = viewModel::onPinch,
            onGoogleScanner = {
                viewModel.onGoogleScanStarted()
                GmsScannerLauncher(context).scan(
                    onResult = viewModel::onGoogleScanResult,
                    onCancelled = viewModel::onGoogleScanCancelled,
                    onError = { e ->
                        Log.w(TAG, "Google Code Scanner failed", e)
                        viewModel.onGoogleScanFailed(googleFailedText)
                    }
                )
            },
            onScanAgain = viewModel::scanAgain,
            onPolicyChange = viewModel::updatePolicy,
            onSmoothingChange = viewModel::updateSmoothing,
            onMessageShown = viewModel::onMessageShown,
            onRetryCamera = viewModel::retryCamera
        )
    }
    ScannerScreen(state = state, actions = actions) { modifier -> CameraPreview(viewModel, modifier, state.cameraRetryKey) }
}

/** Stateless layout. Previews pass a placeholder as [cameraContent]. */
@Composable
fun ScannerScreen(state: ScannerUiState, actions: ScannerActions, cameraContent: @Composable (Modifier) -> Unit) {
    val view = LocalView.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showSheet by remember { mutableStateOf(false) }

    LaunchedEffect(state.result) {
        showSheet = false
        if (state.result != null) {
            if (!state.result.fromGoogleScanner) {
                view.performHapticFeedback(
                    if (Build.VERSION.SDK_INT >=
                        Build.VERSION_CODES.R
                    ) {
                        HapticFeedbackConstants.CONFIRM
                    } else {
                        HapticFeedbackConstants.LONG_PRESS
                    }
                )
                // Let the sticker (and the B/C crop) land before the sheet opens.
                val stuck = state.result.snapshot != null || state.mode != ZoomMode.OFF
                delay(if (stuck) STICK_ANIMATION_MILLIS else SUCCESS_ANIMATION_MILLIS)
            }
            showSheet = true
        }
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            actions.onMessageShown()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Off is the baseline: no auto-zoom, no crop.
        AutoCropContainer(
            box = state.cropBox,
            enabled = state.mode != ZoomMode.OFF,
            settle = state.phase == ScanPhase.SUCCESS,
            modifier = Modifier.fillMaxSize()
        ) {
            Box(it) {
                cameraContent(Modifier.fillMaxSize())
                // Inside the crop, so the outline moves with the preview.
                if (state.debugVisible) QrDebugOutline(state, Modifier.fillMaxSize())
            }
        }
        ScannerOverlay(
            phase = state.phase,
            // May already be recycled if the UI was recreated.
            sticker = state.result?.snapshot?.takeIf { state.phase == ScanPhase.SUCCESS && !it.isRecycled },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ -> if (zoom != 1f) actions.onPinch(zoom) }
                }
        )
        StatusUnderBox(state, Modifier.fillMaxSize())
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TopBar(state, actions)
            if (state.debugVisible) {
                DebugPanel(
                    state = state,
                    onPolicyChange = actions.onPolicyChange,
                    onSmoothingChange = actions.onSmoothingChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            BottomControls(state, actions)
        }
        if (state.cameraFailed) CameraErrorPanel(actions.onRetryCamera, Modifier.fillMaxSize())
        SnackbarHost(
            snackbarHostState,
            Modifier
                .align(Alignment.BottomCenter)
                .systemBarsPadding()
        )
    }

    val result = state.result
    if (showSheet && result != null) ResultBottomSheet(result, actions.onScanAgain)
}

@Composable
private fun TopBar(state: ScannerUiState, actions: ScannerActions) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        ModeSelector(
            state.mode,
            actions.onModeSelected,
            Modifier
                .weight(1f, fill = false)
                .padding(end = 8.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.camera?.hasFlash == true) {
                RoundToggle(
                    checked = state.torchOn,
                    onToggle = actions.onToggleTorch,
                    icon = if (state.torchOn) R.drawable.ic_flash_on else R.drawable.ic_flash_off,
                    description = stringResource(R.string.torch)
                )
            }
            RoundToggle(
                checked = state.debugVisible,
                onToggle = actions.onToggleDebug,
                icon = R.drawable.ic_bug,
                description = stringResource(R.string.debug)
            )
        }
    }
}

/** Compact pill selector in the same style as the round toggles. */
@Composable
private fun ModeSelector(selected: ZoomMode, onSelect: (ZoomMode) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(4.dp)
            .selectableGroup()
    ) {
        ZoomMode.entries.forEach { mode ->
            val isSelected = mode == selected
            val background by animateColorAsState(if (isSelected) Color.White else Color.Transparent, label = "modeBg")
            val content by animateColorAsState(if (isSelected) Color.Black else Color.White, label = "modeFg")
            val description = stringResource(modeDescription(mode))
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(background)
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(mode) })
                    .semantics { contentDescription = description }
                    .heightIn(min = 40.dp)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(modeChip(mode)), color = content, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
    }
}

@Composable
private fun BottomControls(state: ScannerUiState, actions: ScannerActions) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (abs(state.zoomRatio - 1f) > 0.05f) {
            Surface(color = Color(0x99000000), shape = RoundedCornerShape(50)) {
                Text(
                    stringResource(R.string.zoom_value, state.zoomRatio),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }
        val minZoom = state.minUsableZoom
        val maxZoom = state.maxUsableZoom
        if (maxZoom > minZoom) {
            val sliderDescription = stringResource(R.string.zoom_slider_description)
            Slider(
                value = state.zoomRatio.coerceIn(minZoom, maxZoom),
                onValueChange = actions.onManualZoom,
                valueRange = minZoom..maxZoom,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = sliderDescription }
            )
        }
        TextButton(
            onClick = actions.onGoogleScanner,
            enabled = !state.googleScannerRunning,
            colors = ButtonDefaults.textButtonColors(contentColor = Color.White.copy(alpha = 0.8f))
        ) {
            Text(stringResource(R.string.google_scanner_button), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun CameraErrorPanel(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .background(Color.Black.copy(alpha = 0.85f))
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.camera_error_title), style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(
                stringResource(R.string.camera_error_body),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.8f),
                textAlign = TextAlign.Center
            )
            Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
        }
    }
}

/** Round icon button on the camera, filled white when on. */
@Composable
private fun RoundToggle(checked: Boolean, onToggle: () -> Unit, @DrawableRes icon: Int, description: String) {
    FilledIconToggleButton(
        checked = checked,
        onCheckedChange = { onToggle() },
        colors = IconButtonDefaults.filledIconToggleButtonColors(
            containerColor = Color.Black.copy(alpha = 0.45f),
            contentColor = Color.White,
            checkedContainerColor = Color.White,
            checkedContentColor = Color.Black
        )
    ) {
        Icon(painterResource(icon), contentDescription = description)
    }
}

/** Status line right below the scan box, where the user is already looking. */
@Composable
private fun StatusUnderBox(state: ScannerUiState, modifier: Modifier = Modifier) {
    // Same size and position as the box in ScannerOverlay (full screen, not inset by system bars).
    BoxWithConstraints(modifier) {
        val side = min(maxWidth, maxHeight) * ScanArea.DEFAULT_FRACTION
        Text(
            statusText(state),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium.copy(
                shadow = Shadow(Color.Black.copy(alpha = 0.6f), blurRadius = 8f)
            ),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = (maxHeight + side) / 2 + 20.dp, start = 32.dp, end = 32.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
    }
}

@Composable
private fun statusText(state: ScannerUiState): String = stringResource(
    when {
        state.googleScannerRunning -> R.string.status_google_running
        state.phase == ScanPhase.SUCCESS -> R.string.status_success
        state.phase == ScanPhase.OFF_CENTER -> when (state.hint) {
            Hint.MOVE_LEFT -> R.string.hint_left
            Hint.MOVE_RIGHT -> R.string.hint_right
            Hint.MOVE_UP -> R.string.hint_up
            Hint.MOVE_DOWN, Hint.NONE -> R.string.hint_down
        }
        state.hardToRead && state.camera?.hasFlash == true -> R.string.status_hard_to_read
        state.hardToRead -> R.string.status_hard_to_read_no_flash
        state.phase == ScanPhase.ZOOMING -> R.string.status_zooming
        state.phase == ScanPhase.DETECTED -> R.string.status_detected
        state.notFoundForLong && state.camera?.hasFlash == true -> R.string.status_not_found
        state.notFoundForLong -> R.string.status_not_found_no_flash
        else -> R.string.status_searching
    }
)

private fun modeChip(mode: ZoomMode): Int = when (mode) {
    ZoomMode.OFF -> R.string.mode_off_chip
    ZoomMode.MLKIT -> R.string.mode_b_chip
    ZoomMode.CUSTOM -> R.string.mode_c_chip
}

private fun modeDescription(mode: ZoomMode): Int = when (mode) {
    ZoomMode.OFF -> R.string.mode_off_description
    ZoomMode.MLKIT -> R.string.mode_b_description
    ZoomMode.CUSTOM -> R.string.mode_c_description
}

private fun hasCameraPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private const val TAG = "ScannerScreen"

private const val SUCCESS_ANIMATION_MILLIS = 300L

/** Sticker pop-in plus crop settle time. */
private const val STICK_ANIMATION_MILLIS = 650L

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun ScannerScreenZoomingPreview() {
    AutoZoomQrTheme {
        ScannerScreen(
            state = ScannerUiState(
                phase = ScanPhase.ZOOMING,
                box = Box(0.4f, 0.35f, 0.6f, 0.45f),
                zoomRatio = 2.4f
            ),
            actions = ScannerActions()
        ) { modifier -> Box(modifier.background(Color(0xFF455A64))) }
    }
}

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun ScannerScreenOffCenterPreview() {
    AutoZoomQrTheme {
        ScannerScreen(
            state = ScannerUiState(
                phase = ScanPhase.OFF_CENTER,
                hint = Hint.MOVE_LEFT,
                box = Box(0.02f, 0.4f, 0.2f, 0.5f),
                debugVisible = true
            ),
            actions = ScannerActions()
        ) { modifier -> Box(modifier.background(Color(0xFF455A64))) }
    }
}
