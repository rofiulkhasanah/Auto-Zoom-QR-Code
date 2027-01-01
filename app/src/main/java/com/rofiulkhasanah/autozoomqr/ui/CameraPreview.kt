package com.rofiulkhasanah.autozoomqr.ui

import androidx.camera.core.ZoomState
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rofiulkhasanah.autozoomqr.camera.CameraXZoomActuator
import com.rofiulkhasanah.autozoomqr.camera.MlKitQrDecoder
import com.rofiulkhasanah.autozoomqr.camera.OpenCvQrDetector
import com.rofiulkhasanah.autozoomqr.camera.PreviewCoordinateMapper
import com.rofiulkhasanah.autozoomqr.camera.QrFrameAnalyzer
import com.rofiulkhasanah.autozoomqr.camera.ScannerCameraManager

/** PreviewView, not CameraXViewfinder: CoordinateTransform needs its outputTransform. */
@Composable
fun CameraPreview(viewModel: ScannerViewModel, modifier: Modifier = Modifier, retryKey: Int = 0) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val previewView = remember {
        PreviewView(context).apply {
            // TextureView, needed for the graphicsLayer crop.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner, previewView, retryKey) {
        val mapper = PreviewCoordinateMapper()
        val detector = OpenCvQrDetector()
        val decoder = MlKitQrDecoder(viewModel::onMlKitZoomSuggestion)
        val analyzer = QrFrameAnalyzer(detector, decoder, mapper, viewModel)
        val zoomObserver = Observer<ZoomState> { viewModel.onZoomState(it.zoomRatio) }
        var zoomLiveData: LiveData<ZoomState>? = null

        val manager = ScannerCameraManager(
            context = context,
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            analyzer = analyzer,
            mapper = mapper,
            onCameraReady = { camera, facts ->
                decoder.configureZoomSuggestion(facts.maxZoom)
                zoomLiveData = camera.cameraInfo.zoomState.also { it.observe(lifecycleOwner, zoomObserver) }
                viewModel.onCameraReady(CameraXZoomActuator(camera, previewView, scope), facts)
            },
            // ScannerCameraManager already logs the exception.
            onError = { viewModel.onCameraError() }
        )
        manager.start()

        onDispose {
            zoomLiveData?.removeObserver(zoomObserver)
            viewModel.onCameraReleased()
            manager.release {
                decoder.close()
                detector.release()
            }
        }
    }

    AndroidView(factory = { previewView }, modifier = modifier)
}
