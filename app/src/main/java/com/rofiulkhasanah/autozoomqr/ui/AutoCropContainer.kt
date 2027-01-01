package com.rofiulkhasanah.autozoomqr.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.rofiulkhasanah.autozoomqr.zoomcore.AutoCrop
import com.rofiulkhasanah.autozoomqr.zoomcore.CropTransform
import com.rofiulkhasanah.autozoomqr.zoomcore.model.Box
import com.rofiulkhasanah.autozoomqr.zoomcore.model.ViewSize

/**
 * Scales and shifts [content] so the tracked QR [box] ends up in the scan box.
 *
 * Only the drawing changes. The PreviewView keeps its layout size, otherwise the analysis
 * coordinates would stop matching. Needs PreviewView in COMPATIBLE (TextureView) mode.
 */
@Composable
fun AutoCropContainer(
    box: Box?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    /** Faster spring, used on success. */
    settle: Boolean = false,
    content: @Composable (Modifier) -> Unit
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val target = remember(box, enabled, size) {
        if (!enabled || box == null || size.width == 0 || size.height == 0) {
            CropTransform.IDENTITY
        } else {
            AutoCrop.transform(box, ViewSize(size.width.toFloat(), size.height.toFloat()))
        }
    }
    // Slow while tracking to hide detector noise, faster on success.
    val spec = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = if (settle) Spring.StiffnessMediumLow else Spring.StiffnessVeryLow
    )
    // Read inside graphicsLayer so the animation redraws without recomposing the screen.
    val scale = animateFloatAsState(target.scale, spec, label = "cropScale")
    val translationX = animateFloatAsState(target.translationX, spec, label = "cropX")
    val translationY = animateFloatAsState(target.translationY, spec, label = "cropY")

    Box(modifier.onSizeChanged { size = it }) {
        content(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = scale.value
                    scaleY = scale.value
                    this.translationX = translationX.value
                    this.translationY = translationY.value
                }
        )
    }
}
