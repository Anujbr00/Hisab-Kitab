package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Globally signals whether the user enabled Reduced Motion in Settings. */
val LocalReducedMotion = compositionLocalOf { false }

/**
 * Adds crisp tactile spring press scaling with ripple feedback.
 * Honors [LocalReducedMotion] automatically.
 */
fun Modifier.pressClickable(
    pressedScale: Float = 0.985f,
    boundedRipple: Boolean = true,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 650f
        ),
        label = "press_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = ripple(bounded = boundedRipple),
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Staggered spring entrance (subtle slide up + fade in) for cards and sections.
 * Immediately visible when [LocalReducedMotion] is enabled.
 */
@Composable
fun StaggeredEntrance(
    index: Int,
    modifier: Modifier = Modifier,
    triggerKey: Any? = Unit,
    offsetYDp: Float = 4f,
    delayStepMs: Long = 12L,
    content: @Composable () -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val progress = remember(triggerKey) { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(triggerKey, reducedMotion) {
        if (reducedMotion) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        val delayMs = (index * delayStepMs).coerceAtMost(48L)
        if (delayMs > 0L) delay(delayMs)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 380f
            )
        )
    }

    val p = progress.value
    Box(
        modifier = modifier.graphicsLayer {
            alpha = p.coerceIn(0f, 1f)
            translationY = (1f - p) * offsetYDp.dp.toPx()
        }
    ) {
        content()
    }
}

/** Smoothly animates a normalized progress value from 0 -> target for charts and bars. */
@Composable
fun rememberDrawProgress(
    triggerKey: Any?,
    durationMs: Int = 780,
    delayMs: Long = 60L
): Float {
    val reducedMotion = LocalReducedMotion.current
    val progress = remember(triggerKey) { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(triggerKey, reducedMotion) {
        if (reducedMotion) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        if (delayMs > 0L) delay(delayMs)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMs,
                easing = androidx.compose.animation.core.FastOutSlowInEasing
            )
        )
    }
    return progress.value
}
