package com.rofiulkhasanah.autozoomqr.zoomcore

/** Mode C tuning. Defaults from PLAN.md §4.5. Times in nanoseconds, like frame timestamps. */
data class ZoomPolicy(
    /** Ideal QR size as a fraction of the preview's short side. */
    val targetRatio: Float = 0.45f,
    /** No zoom change while the QR ratio is inside [deadbandMin, deadbandMax]. */
    val deadbandMin: Float = 0.30f,
    val deadbandMax: Float = 0.60f,
    /** Largest zoom change in one step (x1.5 up or /1.5 down). */
    val maxStepFactor: Float = 1.5f,
    /** Minimum time between two zoom steps. */
    val cooldownNanos: Long = 250 * MILLIS,
    /** Ignore changes smaller than this fraction (5%) to avoid tiny jitter. */
    val minChangeFraction: Float = 0.05f,
    val minZoom: Float = 1f,
    /** Upper limit for auto-zoom even if the camera supports more (digital zoom gets blurry). */
    val maxSafeZoom: Float = 5f,
    /** Zoom in only when the QR center is inside this central fraction of the preview (60%). */
    val safeAreaFraction: Float = 0.6f,
    /** Keep the QR at least this far from the preview edge after zooming. */
    val edgeMarginFraction: Float = 0.05f,
    /** How long auto-zoom pauses after a manual pinch or slider change. */
    val manualOverrideNanos: Long = 3 * SECONDS
) {
    companion object {
        const val MILLIS = 1_000_000L
        const val SECONDS = 1_000_000_000L
    }
}
