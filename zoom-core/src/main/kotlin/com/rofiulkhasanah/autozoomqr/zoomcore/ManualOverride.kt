package com.rofiulkhasanah.autozoomqr.zoomcore

/** Last manual zoom, so auto-zoom can back off for a while. */
class ManualOverride(var durationNanos: Long = ZoomPolicy().manualOverrideNanos) {
    private var activeUntilNanos: Long = Long.MIN_VALUE

    fun trigger(nowNanos: Long) {
        activeUntilNanos = nowNanos + durationNanos
    }

    fun isActive(nowNanos: Long): Boolean = nowNanos < activeUntilNanos

    fun reset() {
        activeUntilNanos = Long.MIN_VALUE
    }
}
