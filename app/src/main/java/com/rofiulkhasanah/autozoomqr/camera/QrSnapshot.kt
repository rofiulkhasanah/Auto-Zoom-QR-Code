package com.rofiulkhasanah.autozoomqr.camera

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import androidx.camera.core.ImageProxy
import java.nio.ByteBuffer

/**
 * Cuts the decoded QR out of the frame and warps it into an upright square for the scan box.
 *
 * Reads only the Y plane inside the QR's bounding box into an ALPHA_8 bitmap, to keep memory low.
 * Works in analysis coordinates, so it doesn't depend on the preview mapping.
 */
object QrSnapshot {
    /**
     * Output size follows the QR's size in the frame: a far QR has few pixels, so a bigger
     * bitmap would just be blurrier. RGB_565: 128 KB at 256 px, 288 KB at 384 px.
     */
    private const val MIN_SIZE = 256
    private const val MAX_SIZE = 384

    /** Quiet zone, fraction of the output size. */
    private const val MARGIN = 0.08f

    /** Keeps the outer modules from being clipped. */
    private const val CLIP_PAD = 4f

    /** Extra pixels read around the bounding box, fraction of its longer side. */
    private const val REGION_MARGIN = 0.06f

    /** Pushes a dull camera image towards black and white. */
    private val INK = QrSnapshotMath.inkTable(contrast = 1.6f)

    /**
     * [corners]: 4 ML Kit points (x0, y0, x1, y1, ...) in upright coordinates, clockwise from
     * top-left. Call before [image] is closed.
     */
    fun create(image: ImageProxy, corners: FloatArray): Bitmap? {
        if (corners.size != 8) return null
        val width = image.width
        val height = image.height
        val rotation = image.imageInfo.rotationDegrees
        val bufferCorners = QrSnapshotMath.uprightToBuffer(corners, rotation, width, height)
        val region = QrSnapshotMath.region(bufferCorners, width, height, REGION_MARGIN) ?: return null

        val size = maxOf(region.width, region.height).coerceIn(MIN_SIZE, MAX_SIZE)
        val ink = readInk(image, region)
        try {
            // region -> buffer -> upright -> square (perspective warp)
            val matrix = Matrix().apply {
                setTranslate(region.left.toFloat(), region.top.toFloat())
                postConcat(bufferToUpright(rotation, width, height))
            }
            val start = size * MARGIN
            val end = size - start
            val square = floatArrayOf(start, start, end, start, end, end, start, end)
            val toSquare = Matrix()
            if (!toSquare.setPolyToPoly(corners, 0, square, 0, 4)) return null
            matrix.postConcat(toSquare)

            // Grayscale only, RGB_565 is enough.
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
            Canvas(out).apply {
                drawColor(Color.WHITE)
                clipRect(start - CLIP_PAD, start - CLIP_PAD, end + CLIP_PAD, end + CLIP_PAD)
                // ALPHA_8 is drawn with the paint color: black ink on white.
                drawBitmap(ink, matrix, Paint(Paint.FILTER_BITMAP_FLAG).apply { color = Color.BLACK })
            }
            return out
        } finally {
            // Only needed for the warp.
            ink.recycle()
        }
    }

    /** Y plane inside [region], mapped through [QrSnapshotMath.inkTable]. */
    private fun readInk(image: ImageProxy, region: PixelRegion): Bitmap {
        val plane = image.planes[0]
        val source = plane.buffer.duplicate()
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val bitmap = Bitmap.createBitmap(region.width, region.height, Bitmap.Config.ALPHA_8)
        val rowBytes = bitmap.rowBytes
        val pixels = ByteArray(rowBytes * region.height)
        val row = ByteArray(region.width)
        for (y in 0 until region.height) {
            val rowStart = (region.top + y) * rowStride + region.left * pixelStride
            if (pixelStride == 1) {
                source.position(rowStart)
                source.get(row, 0, region.width)
            } else {
                for (x in 0 until region.width) row[x] = source.get(rowStart + x * pixelStride)
            }
            val offset = y * rowBytes
            for (x in 0 until region.width) pixels[offset + x] = INK[row[x].toInt() and 0xFF]
        }
        bitmap.copyPixelsFromBuffer(ByteBuffer.wrap(pixels))
        return bitmap
    }

    /** Buffer -> upright (ML Kit) coordinates. */
    private fun bufferToUpright(rotation: Int, width: Int, height: Int) = Matrix().apply {
        postRotate(rotation.toFloat())
        val bounds = RectF(0f, 0f, width.toFloat(), height.toFloat())
        mapRect(bounds)
        postTranslate(-bounds.left, -bounds.top)
    }
}
