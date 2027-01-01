package com.rofiulkhasanah.autozoomqr.zoomcore

import com.rofiulkhasanah.autozoomqr.zoomcore.model.Box
import com.rofiulkhasanah.autozoomqr.zoomcore.model.ViewSize

/** Fixed scan box in the middle of the preview. */
object ScanArea {
    /** Side of the square scan box as a fraction of the preview's short side. */
    const val DEFAULT_FRACTION = 0.65f

    /** Centered square scan box, in normalized preview coordinates. */
    fun box(view: ViewSize, fraction: Float = DEFAULT_FRACTION): Box {
        val side = view.shortSide * fraction
        val halfWidth = side / view.width / 2f
        val halfHeight = side / view.height / 2f
        return Box(0.5f - halfWidth, 0.5f - halfHeight, 0.5f + halfWidth, 0.5f + halfHeight)
    }
}
