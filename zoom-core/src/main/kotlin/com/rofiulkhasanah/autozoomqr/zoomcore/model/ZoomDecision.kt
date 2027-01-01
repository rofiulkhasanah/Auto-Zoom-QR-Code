package com.rofiulkhasanah.autozoomqr.zoomcore.model

/** Direction the user should point the phone so the QR moves toward the center. */
enum class Hint { NONE, MOVE_LEFT, MOVE_RIGHT, MOVE_UP, MOVE_DOWN }

/** Ask the camera to zoom to [targetZoom] and, when known, focus on [focus]. */
data class ZoomCommand(val targetZoom: Float, val focus: Point? = null)

/**
 * Result of one zoom update.
 *
 * @property command zoom change to apply, or `null` to keep the current zoom.
 * @property hint direction hint to show to the user.
 * @property qrRatio QR size compared to the short side of the preview (null when no QR is tracked).
 */
data class ZoomDecision(val command: ZoomCommand? = null, val hint: Hint = Hint.NONE, val qrRatio: Float? = null) {
    companion object {
        val NONE = ZoomDecision()
    }
}
