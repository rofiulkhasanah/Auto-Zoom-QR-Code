package com.rofiulkhasanah.autozoomqr

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rofiulkhasanah.autozoomqr.ui.ScannerRoute
import com.rofiulkhasanah.autozoomqr.ui.theme.AutoZoomQrTheme
import org.opencv.android.OpenCVLoader

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val openCvReady = OpenCVLoader.initLocal()
        if (!openCvReady) Log.e(TAG, "OpenCV native library failed to load (arm64-v8a only)")
        setContent {
            AutoZoomQrTheme {
                if (openCvReady) {
                    ScannerRoute()
                } else {
                    Surface(Modifier.fillMaxSize()) {
                        Column(
                            Modifier.padding(32.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(stringResource(R.string.opencv_failed_title), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.opencv_failed_body), textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }

    private companion object {
        const val TAG = "MainActivity"
    }
}
