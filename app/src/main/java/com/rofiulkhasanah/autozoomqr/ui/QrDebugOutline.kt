package com.rofiulkhasanah.autozoomqr.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.rofiulkhasanah.autozoomqr.zoomcore.model.Point

/**
 * Draws where the app thinks the QR is, to check the coordinate mapping.
 * Yellow: OpenCV, green: ML Kit, cyan: auto-crop target.
 */
@Composable
fun QrDebugOutline(state: ScannerUiState, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = Stroke(width = 3.dp.toPx())
        state.box?.let { box ->
            drawRect(
                color = DebugCyan,
                topLeft = Offset(box.left * size.width, box.top * size.height),
                size = Size(box.width * size.width, box.height * size.height),
                style = stroke
            )
        }
        drawQuad(state.debug.openCvCorners, DebugYellow, stroke)
        drawQuad(state.debug.mlKitCorners, DebugGreen, stroke)
    }
}

private fun DrawScope.drawQuad(points: List<Point>, color: Color, stroke: Stroke) {
    if (points.size < 2) return
    val path = Path().apply {
        points.forEachIndexed { i, p ->
            val x = p.x * size.width
            val y = p.y * size.height
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    drawPath(path, color, style = stroke)
    // Dot on the first corner, makes a mirrored or rotated mapping obvious.
    drawCircle(color, radius = 6.dp.toPx(), center = Offset(points[0].x * size.width, points[0].y * size.height))
}

private val DebugYellow = Color(0xFFFFEB3B)
private val DebugGreen = Color(0xFF00E676)
private val DebugCyan = Color(0xFF00E5FF)
