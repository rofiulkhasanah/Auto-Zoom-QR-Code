package com.rofiulkhasanah.autozoomqr.google

import android.content.Context
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/**
 * Mode A: Google Code Scanner. Runs Google's own UI, so our overlay, counters and zoom
 * strategies don't apply.
 */
class GmsScannerLauncher(private val context: Context) {
    fun scan(onResult: (rawValue: String, valueType: Int) -> Unit, onCancelled: () -> Unit, onError: (Exception) -> Unit) {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
        GmsBarcodeScanning.getClient(context, options)
            .startScan()
            .addOnSuccessListener { barcode ->
                val value = barcode.rawValue
                if (value != null) onResult(value, barcode.valueType) else onCancelled()
            }
            .addOnCanceledListener(onCancelled)
            .addOnFailureListener(onError)
    }
}
