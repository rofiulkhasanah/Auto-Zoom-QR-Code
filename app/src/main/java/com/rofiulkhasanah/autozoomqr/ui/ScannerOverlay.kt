package com.rofiulkhasanah.autozoomqr.ui

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.rofiulkhasanah.autozoomqr.ui.theme.ScanColors
import com.rofiulkhasanah.autozoomqr.zoomcore.AutoCrop
import com.rofiulkhasanah.autozoomqr.zoomcore.ScanArea
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Dark scrim with a fixed scan box in the middle. The box pulses while searching, turns
 * yellow when a QR is tracked and green on success, when [sticker] pops in.
 * Same size as [ScanArea.box], which [AutoCrop] aims for.
 */
@Composable
fun ScannerOverlay(phase: ScanPhase, modifier: Modifier = Modifier, sticker: Bitmap? = null) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val rect = remember(size) { scanRect(size) }
    val stickerImage = remember(sticker) { sticker?.asImageBitmap() }
    ReleaseWhenHidden(sticker)
    val stickerIn = remember { Animatable(0f) }
    LaunchedEffect(stickerImage) {
        stickerIn.snapTo(0f)
        // A bit of overshoot, so it lands in the box.
        if (stickerImage != null) stickerIn.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow))
    }

    val transition = rememberInfiniteTransition(label = "scanner")
    val breath by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(BREATH_MILLIS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath"
    )
    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(SWEEP_MILLIS, easing = SweepEasing), RepeatMode.Restart),
        label = "sweep"
    )
    // Fade out instead of cutting off when the phase changes.
    val breathAmount by animateFloatAsState(if (phase == ScanPhase.SEARCHING) 1f else 0f, tween(400), label = "breathAmount")
    val lineAlpha by animateFloatAsState(if (phase == ScanPhase.SUCCESS) 0f else 1f, tween(250), label = "lineAlpha")

    val successScale = remember { Animatable(1f) }
    LaunchedEffect(phase) {
        if (phase == ScanPhase.SUCCESS) {
            successScale.animateTo(1.04f, tween(120, easing = FastOutSlowInEasing))
            successScale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
        }
    }
    val color by animateColorAsState(
        targetValue = when (phase) {
            ScanPhase.SUCCESS -> ScanColors.Success
            // QR tracked
            ScanPhase.DETECTED, ScanPhase.ZOOMING -> ScanColors.Working
            else -> ScanColors.Idle
        },
        animationSpec = tween(300),
        label = "boxColor"
    )

    Canvas(
        modifier
            .onSizeChanged { size = it }
            // Offscreen, so BlendMode.Clear only cuts the scrim.
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    ) {
        val scale = (1f + BREATH_SCALE * breath * breathAmount) * successScale.value
        val r = rect.scaledAroundCenter(scale)
        val radius = HOLE_RADIUS.toPx()
        val hole = Path().apply { addRoundRect(RoundRect(r, CornerRadius(radius))) }
        drawRect(lerp(ScanColors.Scrim, ScanColors.SuccessScrim, stickerIn.value.coerceIn(0f, 1f)))
        drawPath(hole, Color.Transparent, blendMode = BlendMode.Clear)
        clipPath(hole) {
            if (lineAlpha > 0f) drawScanLine(r, sweep, color, lineAlpha)
            stickerImage?.let { drawSticker(it, r, stickerIn.value) }
        }
        drawCornerBrackets(r, radius, color)
    }
}

/**
 * Recycles the sticker once it is hidden instead of waiting for GC. Posted, so the frame being
 * drawn is done with it. Callers skip recycled bitmaps.
 */
@Composable
private fun ReleaseWhenHidden(sticker: Bitmap?) {
    DisposableEffect(sticker) {
        onDispose {
            if (sticker != null) Handler(Looper.getMainLooper()).post { sticker.recycle() }
        }
    }
}

/** Centered square of [ScanArea.DEFAULT_FRACTION] of the short side, in pixels. */
private fun scanRect(size: IntSize): Rect {
    val w = size.width.toFloat()
    val h = size.height.toFloat()
    if (w == 0f || h == 0f) return Rect.Zero
    val side = min(w, h) * ScanArea.DEFAULT_FRACTION
    return Rect(Offset((w - side) / 2f, (h - side) / 2f), Size(side, side))
}

private fun Rect.scaledAroundCenter(factor: Float): Rect {
    if (factor == 1f) return this
    val c = center
    return Rect(
        c.x - width * factor / 2f,
        c.y - height * factor / 2f,
        c.x + width * factor / 2f,
        c.y + height * factor / 2f
    )
}

/** Scan line moving down with a faint trail. Fades in at the top and out at the bottom. */
private fun DrawScope.drawScanLine(box: Rect, progress: Float, color: Color, alpha: Float) {
    val y = box.top + box.height * progress
    val edgeFade = sin(PI.toFloat() * progress)
    val a = alpha * edgeFade
    if (a <= 0f) return
    val glow = 40.dp.toPx()
    drawRect(
        brush = Brush.verticalGradient(listOf(Color.Transparent, color.copy(alpha = 0.25f * a)), startY = y - glow, endY = y),
        topLeft = Offset(box.left, y - glow),
        size = Size(box.width, glow)
    )
    drawLine(
        brush = Brush.horizontalGradient(
            listOf(Color.Transparent, color.copy(alpha = 0.9f * a), Color.Transparent),
            startX = box.left,
            endX = box.right
        ),
        start = Offset(box.left, y),
        end = Offset(box.right, y),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round
    )
}

/** Fills the hole, scales in from 90% while fading in. */
private fun DrawScope.drawSticker(image: ImageBitmap, box: Rect, progress: Float) {
    if (progress <= 0f) return
    val r = box.scaledAroundCenter(0.9f + 0.1f * progress)
    drawImage(
        image = image,
        dstOffset = IntOffset(r.left.roundToInt(), r.top.roundToInt()),
        dstSize = IntSize(r.width.roundToInt(), r.height.roundToInt()),
        alpha = progress.coerceIn(0f, 1f),
        filterQuality = FilterQuality.Medium
    )
}

/** Corner brackets that follow the hole's rounded corners, drawn just outside it. */
private fun DrawScope.drawCornerBrackets(hole: Rect, holeRadius: Float, color: Color) {
    val stroke = 4.dp.toPx()
    val gap = stroke / 2f + 2.dp.toPx()
    val r = hole.inflate(gap)
    val radius = holeRadius + gap
    val arm = min(r.width, r.height) * 0.2f
    val d = radius * 2f
    val path = Path().apply {
        // Top-left
        moveTo(r.left, r.top + arm)
        lineTo(r.left, r.top + radius)
        arcTo(Rect(r.left, r.top, r.left + d, r.top + d), 180f, 90f, false)
        lineTo(r.left + arm, r.top)
        // Top-right
        moveTo(r.right - arm, r.top)
        lineTo(r.right - radius, r.top)
        arcTo(Rect(r.right - d, r.top, r.right, r.top + d), 270f, 90f, false)
        lineTo(r.right, r.top + arm)
        // Bottom-right
        moveTo(r.right, r.bottom - arm)
        lineTo(r.right, r.bottom - radius)
        arcTo(Rect(r.right - d, r.bottom - d, r.right, r.bottom), 0f, 90f, false)
        lineTo(r.right - arm, r.bottom)
        // Bottom-left
        moveTo(r.left + arm, r.bottom)
        lineTo(r.left + radius, r.bottom)
        arcTo(Rect(r.left, r.bottom - d, r.left + d, r.bottom), 90f, 90f, false)
        lineTo(r.left, r.bottom - arm)
    }
    drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private val HOLE_RADIUS = 20.dp
private const val BREATH_SCALE = 0.02f
private const val BREATH_MILLIS = 900
private const val SWEEP_MILLIS = 2000

/** Ease-in-out, so the line doesn't start abruptly. */
private val SweepEasing = CubicBezierEasing(0.37f, 0f, 0.63f, 1f)

@Preview(widthDp = 360, heightDp = 640, showBackground = true, backgroundColor = 0xFF607D8B)
@Composable
private fun ScannerOverlaySearchingPreview() {
    ScannerOverlay(phase = ScanPhase.SEARCHING)
}

@Preview(widthDp = 360, heightDp = 640, showBackground = true, backgroundColor = 0xFF607D8B)
@Composable
private fun ScannerOverlayZoomingPreview() {
    ScannerOverlay(phase = ScanPhase.ZOOMING)
}
