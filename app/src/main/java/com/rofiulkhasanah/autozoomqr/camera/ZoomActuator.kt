package com.rofiulkhasanah.autozoomqr.camera

import com.rofiulkhasanah.autozoomqr.zoomcore.model.Point

/** Camera controls used by the ViewModel. Thread-safe, faked in tests. */
interface ZoomActuator {
    /** Zoom to [ratio]. With [animate], the change is spread over a few frames. */
    fun setZoom(ratio: Float, animate: Boolean = true)

    /** Focus on a point in normalized preview coordinates. */
    fun focusAt(point: Point)

    fun enableTorch(enabled: Boolean)
}
