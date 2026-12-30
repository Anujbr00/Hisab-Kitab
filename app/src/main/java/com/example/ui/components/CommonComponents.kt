package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.IconButton
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MainTab
import com.example.data.formatInr
import com.example.ui.theme.HisabTheme
import com.example.viewmodel.PlaneEvent
import com.example.viewmodel.ToastMessage

@Composable
fun VerifiedTick(modifier: Modifier = Modifier, size: Dp = 15.dp) {
    val colors = HisabTheme.colors
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.blue),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = stringResource(R.string.cd_verified_user),
            tint = Color.White,
            modifier = Modifier.size(size * 0.72f)
        )
    }
}

@Composable
fun HisabCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    cornerRadius: Dp = 24.dp,
    padding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = HisabTheme.colors
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clip(shape).pressClickable(pressedScale = 0.985f, onClick = onClick)
                } else Modifier
            ),
        shape = shape,
        color = colors.card,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(modifier = Modifier.padding(padding), content = content)
    }
}

@Composable
fun RollingCurrencyText(
    amount: Double,
    hideAmounts: Boolean,
    reducedMotion: Boolean,
    isDebtRed: Boolean,
    fontSize: TextUnit = 48.sp,
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    val textColor by animateColorAsState(
        targetValue = if (isDebtRed) colors.red else colors.text,
        animationSpec = tween(if (reducedMotion) 0 else 320),
        label = "hero_color"
    )
    val currencySymbol = com.example.ui.theme.LocalAppCurrency.current.symbol
    val display = if (hideAmounts) "${currencySymbol}••••" else formatInr(kotlin.math.abs(amount), hide = false)

    if (reducedMotion || hideAmounts) {
        Text(
            text = display,
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = fontSize,
                lineHeight = fontSize * 1.06f,
                letterSpacing = (-1.6).sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = textColor,
            maxLines = 1,
            modifier = modifier
        )
    } else {
        Row(modifier = modifier, verticalAlignment = Alignment.Bottom) {
            display.forEachIndexed { idx, ch ->
                if (ch.isDigit()) {
                    AnimatedContent(
                        targetState = ch,
                        transitionSpec = {
                            (slideInVertically(
                                animationSpec = tween(
                                    durationMillis = 460 + (idx * 40).coerceAtMost(260),
                                    easing = FastOutSlowInEasing
                                )
                            ) { h -> h / 2 } + fadeIn(tween(240)))
                                .togetherWith(
                                    slideOutVertically(
                                        animationSpec = tween(280, easing = FastOutSlowInEasing)
                                    ) { h -> -h / 2 } + fadeOut(tween(160))
                                )
                        },
                        label = "odometer_$idx"
                    ) { digit ->
                        Text(
                            text = digit.toString(),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = fontSize,
                                lineHeight = fontSize * 1.06f,
                                letterSpacing = (-1.2).sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = textColor,
                            maxLines = 1
                        )
                    }
                } else {
                    Text(
                        text = ch.toString(),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = fontSize,
                            lineHeight = fontSize * 1.06f,
                            letterSpacing = (-1.2).sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = textColor,
                        maxLines = 1,
                        modifier = Modifier.alignByBaseline()
                    )
                }
            }
        }
    }
}

@Composable
fun FloatingBottomNav(
    activeTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    val reducedMotion = LocalReducedMotion.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 428.dp)
                .fillMaxWidth()
                .shadow(18.dp, RoundedCornerShape(999.dp), clip = false),
            shape = RoundedCornerShape(999.dp),
            color = colors.navBg,
            border = BorderStroke(1.dp, colors.borderStrong)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                val totalW = maxWidth
                val fabW = 68.dp
                val slotW = (totalW - fabW) / 4f
                val indicatorOffset = when (activeTab) {
                    MainTab.HOME -> 0.dp
                    MainTab.BILLS -> slotW
                    MainTab.PEOPLE -> slotW * 2 + fabW
                    MainTab.SPENDING -> slotW * 3 + fabW
                }
                val animatedOffset by animateDpAsState(
                    targetValue = indicatorOffset + (slotW - 48.dp) / 2f,
                    animationSpec = if (reducedMotion) tween(0) else spring(
                        dampingRatio = 0.78f,
                        stiffness = 440f
                    ),
                    label = "nav_pill_offset"
                )

                // Sliding active pill centered vertically behind selected tab icon
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = animatedOffset)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colors.card3)
                        .border(1.dp, colors.borderStrong, CircleShape)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.width(slotW), contentAlignment = Alignment.Center) {
                        NavIconSlot(
                            selected = activeTab == MainTab.HOME,
                            selectedIcon = Icons.Rounded.Home,
                            unselectedIcon = Icons.Outlined.Home,
                            contentDescription = stringResource(R.string.nav_home),
                            testTag = "nav_home",
                            onClick = { onSelectTab(MainTab.HOME) }
                        )
                    }
                    Box(modifier = Modifier.width(slotW), contentAlignment = Alignment.Center) {
                        NavIconSlot(
                            selected = activeTab == MainTab.BILLS,
                            selectedIcon = Icons.Rounded.AccountBalanceWallet,
                            unselectedIcon = Icons.Outlined.AccountBalanceWallet,
                            contentDescription = stringResource(R.string.nav_bills),
                            testTag = "nav_bills",
                            onClick = { onSelectTab(MainTab.BILLS) }
                        )
                    }

                    // Center pill FAB (+)
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .width(fabW)
                            .height(48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .testTag("fab_add_entry")
                            .pressClickable(pressedScale = 0.90f, onClick = onAddClick),
                        shape = RoundedCornerShape(999.dp),
                        color = colors.primaryButtonBg,
                        shadowElevation = 6.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.nav_add),
                                tint = colors.primaryButtonFg,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Box(modifier = Modifier.width(slotW), contentAlignment = Alignment.Center) {
                        NavIconSlot(
                            selected = activeTab == MainTab.PEOPLE,
                            selectedIcon = Icons.Rounded.Groups,
                            unselectedIcon = Icons.Outlined.Groups,
                            contentDescription = stringResource(R.string.nav_people),
                            testTag = "nav_people",
                            onClick = { onSelectTab(MainTab.PEOPLE) }
                        )
                    }
                    Box(modifier = Modifier.width(slotW), contentAlignment = Alignment.Center) {
                        NavIconSlot(
                            selected = activeTab == MainTab.SPENDING,
                            selectedIcon = Icons.Rounded.Insights,
                            unselectedIcon = Icons.Outlined.Insights,
                            contentDescription = stringResource(R.string.nav_spending),
                            testTag = "nav_spending",
                            onClick = { onSelectTab(MainTab.SPENDING) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NavIconSlot(
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = HisabTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val iconScale by animateFloatAsState(
        targetValue = if (selected && !reducedMotion) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = 460f
        ),
        label = "nav_icon_scale"
    )
    val tint by animateColorAsState(
        targetValue = if (selected) colors.text else colors.textMuted,
        animationSpec = tween(if (reducedMotion) 0 else 200),
        label = "nav_icon_tint"
    )

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .testTag(testTag)
            .pressClickable(pressedScale = 0.88f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (selected) selectedIcon else unselectedIcon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                }
        )
    }
}

@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "seg",
    optionTestTags: List<String>? = null,
    trackColor: Color = HisabTheme.colors.card2,
    trackBorder: BorderStroke? = null,
    indicatorColor: Color = HisabTheme.colors.card3,
    selectedTextColor: Color = HisabTheme.colors.text,
    unselectedTextColor: Color = HisabTheme.colors.textMuted,
    inset: Dp = 4.dp,
    minTouchHeight: Dp = 48.dp,
    horizontalTextPadding: Dp = 8.dp
) {
    if (options.isEmpty()) return
    val reducedMotion = LocalReducedMotion.current
    val count = options.size
    val safeIdx = selectedIndex.coerceIn(0, count - 1)
    val animatedIndex by animateFloatAsState(
        targetValue = safeIdx.toFloat(),
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = 0.80f,
            stiffness = 460f
        ),
        label = "seg_active_index"
    )
    val minInnerHeight = (minTouchHeight - inset * 2).coerceAtLeast(32.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minTouchHeight)
            .clip(RoundedCornerShape(999.dp))
            .background(trackColor)
            .then(
                if (trackBorder != null) Modifier.border(trackBorder, RoundedCornerShape(999.dp))
                else Modifier
            )
            .padding(inset)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // Sliding highlight sized directly from the inner track bounds (1/count width, full inner height)
            Box(
                modifier = Modifier
                    .fillMaxWidth(1f / count)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = size.width * animatedIndex
                    }
                    .clip(RoundedCornerShape(999.dp))
                    .background(indicatorColor)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                options.forEachIndexed { idx, label ->
                    val active = idx == safeIdx
                    val txtColor by animateColorAsState(
                        targetValue = if (active) selectedTextColor else unselectedTextColor,
                        animationSpec = tween(if (reducedMotion) 0 else 180),
                        label = "seg_txt_$idx"
                    )
                    val tag = optionTestTags?.getOrNull(idx) ?: "${testTagPrefix}_$idx"
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = minInnerHeight)
                            .clip(RoundedCornerShape(999.dp))
                            .testTag(tag)
                            .clickable { onSelect(idx) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = txtColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = horizontalTextPadding, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettingSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String = "setting_switch",
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.primaryButtonBg else colors.card3,
        animationSpec = tween(if (reducedMotion) 0 else 200),
        label = "switch_track"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) colors.primaryButtonFg else Color.White,
        animationSpec = tween(if (reducedMotion) 0 else 200),
        label = "switch_thumb"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = 0.72f,
            stiffness = 520f
        ),
        label = "switch_offset"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .testTag(testTag)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp, horizontal = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(50.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(trackColor)
                .padding(3.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}

@Composable
fun CalculatorKeypad(
    onKeyPress: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    val rows = listOf(
        listOf("7", "8", "9", "÷"),
        listOf("4", "5", "6", "×"),
        listOf("1", "2", "3", "−"),
        listOf(".", "0", "back", "+")
    )
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                row.forEach { key ->
                    val isOp = key in listOf("÷", "×", "−", "+")
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isOp) colors.card3 else Color.Transparent)
                            .border(
                                width = 1.dp,
                                color = if (isOp) colors.borderStrong else colors.border,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .testTag("key_$key")
                            .pressClickable(pressedScale = 0.90f) { onKeyPress(key) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (key == "back") {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "Backspace",
                                tint = colors.text,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Text(
                                text = key,
                                fontSize = if (isOp) 22.sp else 21.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.text
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UndoToastBanner(
    toast: ToastMessage?,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = toast != null,
        enter = slideInVertically(
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
        ) { -it - 40 } + fadeIn(),
        exit = slideOutVertically { -it - 40 } + fadeOut(),
        modifier = modifier
    ) {
        toast?.let { t ->
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = HisabTheme.colors.primaryButtonBg,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (t.undoAction != null) ReceiptMotion(t, Modifier.size(32.dp))
                    Text(
                        text = t.text,
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.labelLarge,
                        color = HisabTheme.colors.primaryButtonFg,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (t.undoAction != null) {
                        Text(
                            text = "Undo",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = TextDecoration.Underline
                            ),
                            color = Color(0xFF0B6E3F),
                            modifier = Modifier
                                .testTag("toast_undo_button")
                                .clickable(onClick = onUndo)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, stringResource(R.string.dismiss_toast), tint = HisabTheme.colors.primaryButtonFg)
                    }
                }
            }
        }
    }
}

@Composable
fun PaperPlaneOverlay(plane: PlaneEvent?) {
    if (plane == null) return
    if (LocalReducedMotion.current) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ReceiptMotion(plane, Modifier.size(80.dp)) }
        return
    }
    val progress = remember(plane.id) { Animatable(0f) }
    LaunchedEffect(plane.id) {
        progress.animateTo(1f, animationSpec = tween(1150, easing = FastOutSlowInEasing))
    }
    val p = progress.value
    val offsetX = (-70f + p * 185f).dp
    val offsetY = (55f - p * 170f).dp
    val scale = if (p < 0.35f) 0.72f + (p / 0.35f) * 0.36f else 1.08f - ((p - 0.35f) / 0.65f) * 0.52f
    val alpha = when {
        p < 0.2f -> p / 0.2f
        p > 0.75f -> (1f - p) / 0.25f
        else -> 1f
    }
    val ringScale = 0.6f + p * 1.4f
    val ringAlpha = ((1f - p) * 0.4f).coerceIn(0f, 0.4f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.80f)),
        contentAlignment = Alignment.Center
    ) {
        // Expanding soft confirmation ring
        Box(
            modifier = Modifier
                .size(120.dp)
                .scale(ringScale)
                .alpha(ringAlpha)
                .border(2.dp, Color.White, CircleShape)
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = "Sent",
                tint = Color.White,
                modifier = Modifier
                    .size(72.dp)
                    .offset(x = offsetX, y = offsetY)
                    .scale(scale)
                    .rotate(-22f)
                    .alpha(alpha)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = plane.text,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                modifier = Modifier
                    .alpha(alpha.coerceAtLeast(if (p in 0.2f..0.8f) 1f else 0f))
                    .graphicsLayer {
                        translationY = (1f - p.coerceIn(0f, 0.3f) / 0.3f) * 14.dp.toPx()
                    }
            )
        }
    }
}
