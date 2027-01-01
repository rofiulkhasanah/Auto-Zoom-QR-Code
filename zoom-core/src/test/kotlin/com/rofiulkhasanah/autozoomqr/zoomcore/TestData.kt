package com.rofiulkhasanah.autozoomqr.zoomcore

import com.rofiulkhasanah.autozoomqr.zoomcore.model.Box

const val MS = ZoomPolicy.MILLIS
const val SEC = ZoomPolicy.SECONDS

/** Square-ish QR box centered at (cx, cy) with the given normalized width and height. */
fun boxAt(cx: Float, cy: Float, w: Float, h: Float = w): Box = Box(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)
