// From Uiverse.io by alexroumi - https://uiverse.io/alexroumi/shy-sloth-91
// MIT License, Copyright (c) alexroumi (Alexander Roumeliotis)

package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.PersonEntity
import com.example.ui.theme.HisabTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Adapted from Uiverse.io by alexroumi (shy-sloth-91):
 * Rounded 15.dp elevated button with a left-to-right 250ms fill sweep and split ink
 * inversion on hover, press, AND quick tap (so mobile users always see the full sweep).
 */
@Composable
fun UiverseSweepButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val reducedMotion = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()

    val sweepAnim = remember { Animatable(0f) }
    var isBursting by remember { mutableStateOf(false) }

    val activeHold = (pressed || hovered) && enabled
    LaunchedEffect(activeHold, isBursting, reducedMotion) {
        if (isBursting) return@LaunchedEffect
        val target = if (activeHold) 1f else 0f
        if (reducedMotion) {
            sweepAnim.snapTo(target)
        } else {
            sweepAnim.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = if (activeHold) 240 else 220, easing = FastOutSlowInEasing)
            )
        }
    }

    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion && enabled) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 500f),
        label = "uiverse_scale"
    )

    val baseBg = Color(0xFFE8E8E8)
    val baseFg = Color(0xFF212121)
    val fillBg = Color(0xFF212121)
    val fillFg = Color(0xFFE9E9E9)
    val btnShape = RoundedCornerShape(15.dp)
    val progress = sweepAnim.value.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .heightIn(min = 52.dp)
            .shadow(
                elevation = if (enabled) (12f - 4f * progress).dp else 0.dp,
                shape = btnShape,
                ambientColor = Color.Black.copy(alpha = 0.27f),
                spotColor = Color.Black.copy(alpha = 0.27f)
            )
            .clip(btnShape)
            .background(if (enabled) baseBg else baseBg.copy(alpha = 0.5f))
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(
                enabled = enabled && !isBursting,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (reducedMotion) {
                        onClick()
                    } else {
                        scope.launch {
                            isBursting = true
                            sweepAnim.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 230, easing = FastOutSlowInEasing)
                            )
                            delay(70L)
                            onClick()
                            delay(40L)
                            sweepAnim.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                            )
                            isBursting = false
                        }
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        // Dark sweep fill clipped strictly left -> right matching Uiverse ::before
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawWithContent {
                    if (progress > 0.001f) {
                        clipRect(right = size.width * progress) {
                            drawRect(color = fillBg)
                        }
                    }
                }
        )

        // Base dark text
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold
            ),
            color = if (enabled) baseFg else baseFg.copy(alpha = 0.5f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 25.dp, vertical = 14.dp)
        )

        // Split-inverted light text clipped along the exact moving sweep edge
        if (enabled && progress > 0.001f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawWithContent {
                        clipRect(right = size.width * progress) {
                            this@drawWithContent.drawContent()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = fillFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 25.dp, vertical = 14.dp)
                )
            }
        }
    }
}

/**
 * Overlapping circular avatar stack (daisyUI avatar-group style) with a "+N" overflow pill,
 * staggered spring entrance, and tactile fan-out animation on press/hover.
 */
data class GroupAvatarMember(
    val name: String,
    val person: PersonEntity? = null
)

@Composable
fun AvatarGroup(
    members: List<GroupAvatarMember>,
    modifier: Modifier = Modifier,
    avatarSize: Dp = 32.dp,
    overlap: Dp = 12.dp,
    maxVisible: Int = 3,
    ringColor: Color = HisabTheme.colors.card,
    onClick: (() -> Unit)? = null
) {
    val colors = HisabTheme.colors
    val reducedMotion = LocalReducedMotion.current
    if (members.isEmpty()) return

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    val fannedOut = (pressed || hovered) && !reducedMotion

    val effectiveOverlap by animateDpAsState(
        targetValue = if (fannedOut) (overlap - 7.dp).coerceAtLeast(2.dp) else overlap,
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = 380f
        ),
        label = "avatar_group_overlap"
    )

    val visible = members.take(maxVisible)
    val overflow = (members.size - maxVisible).coerceAtLeast(0)
    val count = visible.size + if (overflow > 0) 1 else 0
    val totalWidth = avatarSize + (avatarSize - effectiveOverlap) * (count - 1).coerceAtLeast(0)

    val entrance = remember(members.size) { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(members.size, reducedMotion) {
        if (reducedMotion) {
            entrance.snapTo(1f)
        } else {
            entrance.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 320f)
            )
        }
    }

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
    } else Modifier

    Box(
        modifier = modifier
            .width(totalWidth)
            .height(avatarSize)
            .then(clickableModifier)
    ) {
        visible.forEachIndexed { idx, member ->
            val xOffset = (avatarSize - effectiveOverlap) * idx * entrance.value
            val itemScale = if (reducedMotion) 1f else (0.72f + 0.28f * entrance.value)
            Box(
                modifier = Modifier
                    .offset(x = xOffset)
                    .zIndex((count - idx).toFloat())
                    .graphicsLayer {
                        scaleX = itemScale
                        scaleY = itemScale
                        alpha = entrance.value.coerceIn(0f, 1f)
                    }
                    .size(avatarSize)
                    .clip(CircleShape)
                    .background(ringColor)
                    .padding(2.dp)
                    .clip(CircleShape)
            ) {
                val p = member.person
                if (p != null) {
                    PersonAvatar(
                        person = p,
                        size = avatarSize - 4.dp,
                        showVerifiedBadge = false
                    )
                } else {
                    ProfileAvatar(
                        name = member.name,
                        size = avatarSize - 4.dp
                    )
                }
            }
        }
        if (overflow > 0) {
            val xOffset = (avatarSize - effectiveOverlap) * visible.size * entrance.value
            Box(
                modifier = Modifier
                    .offset(x = xOffset)
                    .zIndex(0f)
                    .graphicsLayer {
                        scaleX = if (reducedMotion) 1f else (0.7f + 0.3f * entrance.value)
                        scaleY = if (reducedMotion) 1f else (0.7f + 0.3f * entrance.value)
                        alpha = entrance.value.coerceIn(0f, 1f)
                    }
                    .size(avatarSize)
                    .clip(CircleShape)
                    .background(ringColor)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(colors.card3),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+${overflow.coerceAtMost(99)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (avatarSize <= 30.dp) 9.sp else 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = colors.text,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Animated Sun <-> Moon rotating theme toggle (daisyUI swap-rotate style).
 * Sun rotates out (+90°) while Moon rotates in (-90° -> 0°) with bouncy overshoot spring
 * and warm amber / cool slate background ring transitions.
 */
@Composable
fun ThemeSwapToggle(
    isDark: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "theme_swap_toggle"
) {
    val colors = HisabTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val rotSpec = if (reducedMotion) tween<Float>(0) else spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = 280f
    )
    val fadeSpec = tween<Float>(durationMillis = if (reducedMotion) 0 else 260, easing = FastOutSlowInEasing)

    val sunProgress by animateFloatAsState(
        targetValue = if (isDark) 0f else 1f,
        animationSpec = rotSpec,
        label = "swap_sun_progress"
    )
    val moonProgress by animateFloatAsState(
        targetValue = if (isDark) 1f else 0f,
        animationSpec = rotSpec,
        label = "swap_moon_progress"
    )
    val sunAlpha by animateFloatAsState(
        targetValue = if (isDark) 0f else 1f,
        animationSpec = fadeSpec,
        label = "swap_sun_alpha"
    )
    val moonAlpha by animateFloatAsState(
        targetValue = if (isDark) 1f else 0f,
        animationSpec = fadeSpec,
        label = "swap_moon_alpha"
    )
    val pillBg by animateColorAsState(
        targetValue = if (isDark) colors.card2 else colors.amber.copy(alpha = 0.16f),
        animationSpec = tween(if (reducedMotion) 0 else 280),
        label = "swap_bg"
    )
    val pillBorder by animateColorAsState(
        targetValue = if (isDark) colors.borderStrong else colors.amber.copy(alpha = 0.45f),
        animationSpec = tween(if (reducedMotion) 0 else 280),
        label = "swap_border"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.88f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 500f),
        label = "swap_press"
    )

    IconButton(
        onClick = onToggle,
        interactionSource = interactionSource,
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .size(48.dp)
            .clip(CircleShape)
            .background(pillBg)
            .border(1.dp, pillBorder, CircleShape)
            .semantics {
                contentDescription = if (isDark) "Switch to light theme" else "Switch to dark theme"
            }
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Outlined.LightMode,
                contentDescription = null,
                tint = colors.amber,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        rotationZ = (1f - sunProgress) * 90f
                        scaleX = 0.45f + 0.55f * sunProgress.coerceAtLeast(0f)
                        scaleY = 0.45f + 0.55f * sunProgress.coerceAtLeast(0f)
                        alpha = sunAlpha.coerceIn(0f, 1f)
                    }
            )
            Icon(
                imageVector = Icons.Outlined.DarkMode,
                contentDescription = null,
                tint = colors.text,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        rotationZ = (moonProgress - 1f) * 90f
                        scaleX = 0.45f + 0.55f * moonProgress.coerceAtLeast(0f)
                        scaleY = 0.45f + 0.55f * moonProgress.coerceAtLeast(0f)
                        alpha = moonAlpha.coerceIn(0f, 1f)
                    }
            )
        }
    }
}

/**
 * Connected horizontal onboarding step indicator (daisyUI steps style) with
 * animated left-to-right connector fill, active step spring pop & halo ring,
 * and animated digit-to-checkmark transition.
 */
@Composable
fun OnboardingSteps(
    steps: List<String>,
    currentStep: Int,
    onStepClick: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    val reducedMotion = LocalReducedMotion.current

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        steps.forEachIndexed { idx, label ->
            val completed = idx < currentStep
            val active = idx == currentStep
            val highlighted = completed || active
            val circleBg by animateColorAsState(
                targetValue = if (highlighted) colors.primaryButtonBg else colors.card2,
                animationSpec = tween(if (reducedMotion) 0 else 280),
                label = "step_bg_$idx"
            )
            val circleFg by animateColorAsState(
                targetValue = if (highlighted) colors.primaryButtonFg else colors.textMuted,
                animationSpec = tween(if (reducedMotion) 0 else 280),
                label = "step_fg_$idx"
            )
            val circleScale by animateFloatAsState(
                targetValue = if (active) 1.12f else 1f,
                animationSpec = if (reducedMotion) tween(0) else spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = 380f
                ),
                label = "step_scale_$idx"
            )
            val haloAlpha by animateFloatAsState(
                targetValue = if (active) 0.22f else 0f,
                animationSpec = tween(if (reducedMotion) 0 else 300),
                label = "step_halo_$idx"
            )
            val lineBeforeProgress by animateFloatAsState(
                targetValue = if (idx <= currentStep) 1f else 0f,
                animationSpec = tween(
                    durationMillis = if (reducedMotion) 0 else 360,
                    easing = FastOutSlowInEasing
                ),
                label = "step_line_before_$idx"
            )
            val lineAfterProgress by animateFloatAsState(
                targetValue = if (idx < currentStep) 1f else 0f,
                animationSpec = tween(
                    durationMillis = if (reducedMotion) 0 else 360,
                    easing = FastOutSlowInEasing
                ),
                label = "step_line_after_$idx"
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (onStepClick != null && idx <= currentStep) {
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onStepClick(idx) }
                        } else Modifier
                    )
                    .padding(vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left connector line
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .background(if (idx == 0) Color.Transparent else colors.border)
                    ) {
                        if (idx > 0 && lineBeforeProgress > 0.001f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(lineBeforeProgress)
                                    .height(3.dp)
                                    .background(colors.primaryButtonBg)
                            )
                        }
                    }

                    // Step node with active halo + spring scale + digit/check crossfade
                    Box(
                        modifier = Modifier.size(34.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (haloAlpha > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(colors.primaryButtonBg.copy(alpha = haloAlpha))
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .graphicsLayer {
                                    scaleX = circleScale
                                    scaleY = circleScale
                                }
                                .clip(CircleShape)
                                .background(circleBg)
                                .border(
                                    width = if (highlighted) 0.dp else 1.dp,
                                    color = colors.borderStrong,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(
                                targetState = completed,
                                transitionSpec = {
                                    if (reducedMotion) {
                                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                    } else {
                                        (scaleIn(initialScale = 0.5f, animationSpec = spring(dampingRatio = 0.55f)) + fadeIn(tween(180))) togetherWith
                                            (scaleOut(targetScale = 0.5f) + fadeOut(tween(120)))
                                    }
                                },
                                label = "step_icon_$idx"
                            ) { isDone ->
                                if (isDone) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = circleFg,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = circleFg
                                    )
                                }
                            }
                        }
                    }

                    // Right connector line
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .background(if (idx == steps.lastIndex) Color.Transparent else colors.border)
                    ) {
                        if (idx < steps.lastIndex && lineAfterProgress > 0.001f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(lineAfterProgress)
                                    .height(3.dp)
                                    .background(colors.primaryButtonBg)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (highlighted) colors.text else colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Shimmering skeleton primitives & full-screen loading placeholder (daisyUI skeleton style).
 * Uses measured component width so the shimmer wave sweeps smoothly edge-to-edge on any screen size.
 */
@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp
) {
    val colors = HisabTheme.colors
    val reducedMotion = LocalReducedMotion.current
    var size by remember { mutableStateOf(IntSize.Zero) }

    val base = colors.card2
    val highlight = if (colors.isDark) Color(0xFF3A3A44) else Color.White.copy(alpha = 0.90f)

    val brush = if (reducedMotion || size.width == 0) {
        Brush.linearGradient(listOf(base, base))
    } else {
        val transition = rememberInfiniteTransition(label = "skeleton_shimmer")
        val progress by transition.animateFloat(
            initialValue = -0.6f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1150, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "skeleton_progress"
        )
        val w = size.width.toFloat()
        val startX = w * (progress - 0.35f)
        val endX = w * (progress + 0.35f)
        Brush.linearGradient(
            colors = listOf(base, highlight, base),
            start = Offset(startX, 0f),
            end = Offset(endX, size.height.toFloat().coerceAtLeast(1f) * 0.4f)
        )
    }

    Box(
        modifier = modifier
            .onSizeChanged { size = it }
            .clip(RoundedCornerShape(cornerRadius))
            .background(brush)
    )
}

@Composable
fun AppLoadingSkeleton(modifier: Modifier = Modifier) {
    val colors = HisabTheme.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .padding(horizontal = 24.dp, vertical = 48.dp)
            .testTag("app_loading_skeleton"),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Top header bar skeleton
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SkeletonBox(modifier = Modifier.size(36.dp), cornerRadius = 999.dp)
                SkeletonBox(modifier = Modifier.width(104.dp).height(16.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonBox(modifier = Modifier.size(40.dp), cornerRadius = 999.dp)
                SkeletonBox(modifier = Modifier.size(40.dp), cornerRadius = 999.dp)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        // Hero card skeleton (matches daisyUI skeleton block)
        SkeletonBox(modifier = Modifier.fillMaxWidth().height(136.dp), cornerRadius = 24.dp)
        SkeletonBox(modifier = Modifier.width(120.dp).height(16.dp))
        SkeletonBox(modifier = Modifier.fillMaxWidth().height(16.dp))
        SkeletonBox(modifier = Modifier.fillMaxWidth().height(16.dp))
        Spacer(modifier = Modifier.height(8.dp))
        // Secondary card skeleton
        SkeletonBox(modifier = Modifier.fillMaxWidth().height(128.dp), cornerRadius = 24.dp)
        SkeletonBox(modifier = Modifier.width(156.dp).height(14.dp))
        SkeletonBox(modifier = Modifier.fillMaxWidth().height(14.dp))
    }
}

/**
 * HeroUI Native Menu-inspired compound sub-menu backed by a themed Compose DropdownMenu,
 * with a rotating/highlighted anchor button and staggered item slide-in.
 */
data class HisabMenuItemData(
    val label: String,
    val icon: ImageVector? = null,
    val subtitle: String? = null,
    val destructive: Boolean = false,
    val enabled: Boolean = true,
    val testTag: String? = null,
    val onClick: () -> Unit
)

@Composable
fun HisabMenuButton(
    icon: ImageVector,
    contentDescription: String,
    items: List<HisabMenuItemData>,
    modifier: Modifier = Modifier,
    anchorTestTag: String? = null,
    title: String? = null
) {
    val colors = HisabTheme.colors
    val reducedMotion = LocalReducedMotion.current
    var expanded by remember { mutableStateOf(false) }

    val iconRot by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = 380f
        ),
        label = "menu_anchor_rot"
    )
    val anchorBg by animateColorAsState(
        targetValue = if (expanded) colors.card3 else colors.card,
        animationSpec = tween(if (reducedMotion) 0 else 200),
        label = "menu_anchor_bg"
    )
    val anchorBorder by animateColorAsState(
        targetValue = if (expanded) colors.borderStrong else colors.border,
        animationSpec = tween(if (reducedMotion) 0 else 200),
        label = "menu_anchor_border"
    )

    Box(modifier = modifier) {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier
                .clip(CircleShape)
                .background(anchorBg)
                .border(1.dp, anchorBorder, CircleShape)
                .then(if (anchorTestTag != null) Modifier.testTag(anchorTestTag) else Modifier)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = colors.text,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = iconRot }
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = colors.elevated,
            border = BorderStroke(1.dp, colors.borderStrong),
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 12.dp
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textMuted,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                HorizontalDivider(color = colors.border, thickness = 1.dp)
            }
            items.forEachIndexed { idx, item ->
                val fg = when {
                    !item.enabled -> colors.textMuted.copy(alpha = 0.5f)
                    item.destructive -> colors.red
                    else -> colors.text
                }
                val itemEnter = remember(expanded, idx) { Animatable(if (reducedMotion || !expanded) 1f else 0f) }
                LaunchedEffect(expanded) {
                    if (expanded && !reducedMotion) {
                        delay(idx * 35L)
                        itemEnter.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(dampingRatio = 0.8f, stiffness = 460f)
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .graphicsLayer {
                            alpha = itemEnter.value.coerceIn(0f, 1f)
                            translationY = (1f - itemEnter.value) * -10.dp.toPx()
                        }
                        .then(if (item.testTag != null) Modifier.testTag(item.testTag) else Modifier)
                        .clickable(enabled = item.enabled) {
                            expanded = false
                            item.onClick()
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (item.icon != null) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!item.subtitle.isNullOrBlank()) {
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (idx < items.lastIndex && item.destructive != items[idx + 1].destructive) {
                    HorizontalDivider(color = colors.border, thickness = 1.dp)
                }
            }
        }
    }
}

/**
 * HeroUI v3 Form-style container providing consistent field rhythm and an optional
 * animated inline error banner.
 */
@Composable
fun HisabForm(
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
    verticalSpacing: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = HisabTheme.colors
    val reducedMotion = LocalReducedMotion.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing)
    ) {
        content()
        AnimatedVisibility(
            visible = !errorMessage.isNullOrBlank(),
            enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically() + fadeIn(),
            exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically() + fadeOut()
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.red.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, colors.red.copy(alpha = 0.38f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_error_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = colors.red,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = colors.red
                    )
                }
            }
        }
    }
}

/**
 * UI Library Password Field style: label above, lock icon, reveal toggle, optional animated
 * strength bar with crossfading label, and inline error message.
 */
@Composable
fun HisabPasswordField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "••••••••",
    visible: Boolean? = null,
    onToggleVisible: (() -> Unit)? = null,
    showStrengthBar: Boolean = false,
    helperText: String? = null,
    errorText: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    inputTestTag: String? = null,
    toggleTestTag: String? = null
) {
    val colors = HisabTheme.colors
    val reducedMotion = LocalReducedMotion.current
    var internalVisible by remember { mutableStateOf(false) }
    val isShown = visible ?: internalVisible
    val handleToggle = onToggleVisible ?: { internalVisible = !internalVisible }

    val strengthScore = remember(value) {
        if (value.isEmpty()) 0 else {
            var score = 0
            if (value.length >= 6) score++
            if (value.length >= 8) score++
            if (value.any { it.isDigit() } && value.any { it.isLetter() }) score++
            if (value.any { !it.isLetterOrDigit() } || (value.any { it.isUpperCase() } && value.any { it.isLowerCase() })) score++
            score.coerceIn(1, 4)
        }
    }
    val strengthColor = when (strengthScore) {
        1 -> colors.red
        2 -> colors.amber
        3 -> colors.blue
        4 -> colors.green
        else -> colors.border
    }
    val strengthLabel = when (strengthScore) {
        1 -> "Weak"
        2 -> "Fair"
        3 -> "Strong"
        4 -> "Very strong"
        else -> ""
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HisabLabeledField(
            label = label,
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            errorText = errorText,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null
                )
            },
            trailingIcon = {
                IconButton(
                    onClick = handleToggle,
                    modifier = Modifier.then(if (toggleTestTag != null) Modifier.testTag(toggleTestTag) else Modifier)
                ) {
                    Icon(
                        imageVector = if (isShown) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (isShown) "Hide password" else "Show password"
                    )
                }
            },
            visualTransformation = if (isShown) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            inputTestTag = inputTestTag
        )
        AnimatedVisibility(
            visible = showStrengthBar && value.isNotEmpty(),
            enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically() + fadeIn(),
            exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically() + fadeOut()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(4) { idx ->
                    val filled = idx < strengthScore
                    val segFill by animateFloatAsState(
                        targetValue = if (filled) 1f else 0f,
                        animationSpec = tween(if (reducedMotion) 0 else 220, easing = FastOutSlowInEasing),
                        label = "pw_seg_fill_$idx"
                    )
                    val segColor by animateColorAsState(
                        targetValue = strengthColor,
                        animationSpec = tween(if (reducedMotion) 0 else 200),
                        label = "pw_seg_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.border)
                    ) {
                        if (segFill > 0.001f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(segFill)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(segColor)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(4.dp))
                AnimatedContent(
                    targetState = strengthLabel,
                    transitionSpec = {
                        if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        else fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    },
                    label = "pw_label_swap"
                ) { lbl ->
                    Text(
                        text = lbl,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = strengthColor
                    )
                }
            }
        }
        if (!helperText.isNullOrBlank() && errorText.isNullOrBlank()) {
            Text(
                text = helperText,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted,
                modifier = Modifier.padding(start = 2.dp)
            )
        }
    }
}

/**
 * UI Library OTP Input style: individual rounded square digit boxes with active focus scale,
 * animated blinking cursor caret, snappy dot pop-in, and error state.
 */
@Composable
fun HisabOtpPinInput(
    length: Int = 4,
    enteredLength: Int,
    isError: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    val reducedMotion = LocalReducedMotion.current

    val cursorAlpha = if (reducedMotion) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "otp_caret_blink")
        val a by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "otp_caret_alpha"
        )
        a
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(length) { idx ->
            val filled = idx < enteredLength
            val focused = idx == enteredLength && !isError
            val borderColor by animateColorAsState(
                targetValue = when {
                    isError -> colors.red
                    focused -> colors.text
                    filled -> colors.primaryButtonBg
                    else -> colors.borderStrong
                },
                animationSpec = tween(if (reducedMotion) 0 else 160),
                label = "otp_border_$idx"
            )
            val bgColor by animateColorAsState(
                targetValue = when {
                    isError -> colors.red.copy(alpha = 0.14f)
                    filled -> colors.card2
                    else -> colors.card
                },
                animationSpec = tween(if (reducedMotion) 0 else 160),
                label = "otp_bg_$idx"
            )
            val cellScale by animateFloatAsState(
                targetValue = if (focused && !reducedMotion) 1.06f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 420f),
                label = "otp_cell_scale_$idx"
            )
            val dotScale by animateFloatAsState(
                targetValue = if (filled) 1f else 0f,
                animationSpec = if (reducedMotion) tween(0) else spring(
                    dampingRatio = 0.45f,
                    stiffness = 500f
                ),
                label = "otp_dot_scale_$idx"
            )

            Box(
                modifier = Modifier
                    .size(width = 56.dp, height = 62.dp)
                    .graphicsLayer {
                        scaleX = cellScale
                        scaleY = cellScale
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .background(bgColor)
                    .border(
                        width = if (focused || isError) 2.dp else 1.2.dp,
                        color = borderColor,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .testTag("otp_cell_$idx"),
                contentAlignment = Alignment.Center
            ) {
                if (filled) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .graphicsLayer {
                                scaleX = dotScale
                                scaleY = dotScale
                            }
                            .clip(CircleShape)
                            .background(if (isError) colors.red else colors.text)
                    )
                } else if (focused) {
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .height(24.dp)
                            .alpha(cursorAlpha)
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.text)
                    )
                }
            }
        }
    }
}
