package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.R
import kotlin.math.roundToInt

/** Frames rendered from assets/motion/receipt/scene.rml using the Rive CLI. */
@Composable
fun ReceiptMotion(event: Any, modifier: Modifier = Modifier) {
    MotionAtlas(R.drawable.receipt_motion, event, modifier)
}

@Composable
fun ConnectionMotion(event: Any, modifier: Modifier = Modifier) {
    MotionAtlas(R.drawable.connection_motion, event, modifier)
}

@Composable
private fun MotionAtlas(@androidx.annotation.DrawableRes resource: Int, event: Any, modifier: Modifier) {
    val atlas = ImageBitmap.imageResource(resource)
    val reduce = LocalReducedMotion.current
    val progress = remember(event, reduce) { Animatable(if (reduce) 19f else 0f) }
    LaunchedEffect(progress) {
        if (!reduce) progress.animateTo(19f, tween(633, easing = LinearEasing))
    }
    Canvas(modifier) {
        val frame = progress.value.roundToInt()
        drawImage(atlas, IntOffset(frame % 5 * 160, frame / 5 * 160), IntSize(160, 160),
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
    }
}
