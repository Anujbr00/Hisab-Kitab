package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppThemeMode
import com.example.ui.components.HisabCard
import com.example.ui.components.HisabLabeledField
import com.example.ui.components.LocalReducedMotion
import com.example.ui.components.OnboardingSteps
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.SegmentedControl
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.ThemeSwapToggle
import com.example.ui.components.UiverseSweepButton
import com.example.ui.theme.HisabTheme
import com.example.viewmodel.HisabUiState
import kotlinx.coroutines.launch

private const val ONBOARDING_PAGE_COUNT = 3

@Composable
fun OnboardingScreen(
    state: HisabUiState,
    onSelectTheme: (AppThemeMode) -> Unit,
    onEditAvatar: () -> Unit,
    onFinish: (name: String) -> Unit,
    onOpenAuth: (name: String) -> Unit
) {
    val colors = HisabTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val pagerState = rememberPagerState(pageCount = { ONBOARDING_PAGE_COUNT })
    val scope = rememberCoroutineScope()
    var nameInput by rememberSaveable { mutableStateOf("") }

    val isLastPage = pagerState.currentPage == ONBOARDING_PAGE_COUNT - 1

    val goToPage: (Int) -> Unit = { target ->
        scope.launch {
            val clamped = target.coerceIn(0, ONBOARDING_PAGE_COUNT - 1)
            if (reducedMotion) pagerState.scrollToPage(clamped)
            else pagerState.animateScrollToPage(clamped)
        }
    }

    BackHandler(enabled = pagerState.currentPage > 0) {
        goToPage(pagerState.currentPage - 1)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .pointerInput(Unit) { detectTapGestures {} }
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .align(Alignment.Center)
                .padding(horizontal = dimensionResource(R.dimen.screen_gutter)),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header: Back + Step Counter + Skip + Progress Bar moved to the TOP
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.CenterStart) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = pagerState.currentPage > 0,
                            enter = fadeIn(tween(if (reducedMotion) 0 else 180)),
                            exit = fadeOut(tween(if (reducedMotion) 0 else 150))
                        ) {
                            IconButton(
                                onClick = { goToPage(pagerState.currentPage - 1) },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.card)
                                    .border(1.dp, colors.border, CircleShape)
                                    .testTag("onboarding_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = stringResource(R.string.action_back),
                                    tint = colors.text
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterEnd) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !isLastPage,
                            enter = fadeIn(tween(if (reducedMotion) 0 else 180)),
                            exit = fadeOut(tween(if (reducedMotion) 0 else 150))
                        ) {
                            TextButton(
                                onClick = { onFinish(nameInput) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("onboarding_skip_btn")
                            ) {
                                Text(
                                    text = stringResource(R.string.onboarding_skip),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textMuted
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Single connected 3-step indicator
                OnboardingSteps(
                    steps = listOf(
                        stringResource(R.string.step_welcome),
                        stringResource(R.string.step_features),
                        stringResource(R.string.profile_title)
                    ),
                    currentStep = pagerState.currentPage,
                    onStepClick = { target -> goToPage(target) }
                )
            }

            // Pager slides
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                when (page) {
                    0 -> WelcomeSlide()
                    1 -> FeaturesSlide()
                    else -> PersonalizeSlide(
                        nameInput = nameInput,
                        onNameChange = { nameInput = it },
                        avatarNamePreview = nameInput.ifBlank { state.prefs.username.ifBlank { "You" } },
                        avatarPreset = state.prefs.avatarPreset,
                        avatarPhotoPath = state.prefs.avatarPhotoPath,
                        themeMode = state.prefs.themeMode,
                        onEditAvatar = onEditAvatar,
                        onSelectTheme = onSelectTheme
                    )
                }
            }

            // Footer: split-ink sweep primary CTA + optional sign in
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UiverseSweepButton(
                    text = stringResource(
                        if (isLastPage) R.string.onboarding_get_started else R.string.onboarding_next
                    ),
                    onClick = {
                        if (isLastPage) onFinish(nameInput)
                        else goToPage(pagerState.currentPage + 1)
                    },
                    testTag = "onboarding_primary_btn",
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLastPage) {
                        TextButton(
                            onClick = { onOpenAuth(nameInput) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("onboarding_signin_btn")
                        ) {
                            Text(
                                text = stringResource(R.string.onboarding_sign_in),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WelcomeSlide() {
    val colors = HisabTheme.colors
    val isPreview = LocalInspectionMode.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val glowColor = colors.blue.copy(alpha = 0.16f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowColor, Color.Transparent),
                            radius = size.maxDimension * 0.65f
                        )
                    )
                }
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(28.dp))
                .then(
                    if (!colors.isDark) {
                        Modifier.border(1.dp, colors.border, RoundedCornerShape(28.dp))
                    } else Modifier
                )
        ) {
            AsyncImage(
                model = R.drawable.img_onboarding_hero_1798398079799,
                contentDescription = stringResource(R.string.onboarding_hero_cd),
                contentScale = ContentScale.Crop,
                placeholder = if (isPreview) painterResource(R.drawable.img_onboarding_hero_1798398079799) else null,
                error = if (isPreview) painterResource(R.drawable.img_onboarding_hero_1798398079799) else null,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.height(26.dp))

        Text(
            text = stringResource(R.string.onboarding_slide1_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.text,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.onboarding_slide1_body),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.height(18.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TrustPill(icon = Icons.Outlined.WifiOff, label = stringResource(R.string.onboarding_pill_offline))
            TrustPill(icon = Icons.Outlined.Lock, label = stringResource(R.string.onboarding_pill_lock))
            TrustPill(icon = Icons.Outlined.Public, label = stringResource(R.string.onboarding_pill_currency))
        }
    }
}

@Composable
private fun TrustPill(icon: ImageVector, label: String) {
    val colors = HisabTheme.colors
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = colors.card,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = colors.textMuted
            )
        }
    }
}

@Composable
private fun FeaturesSlide() {
    val colors = HisabTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.onboarding_slide2_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.text,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.onboarding_slide2_body),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StaggeredEntrance(index = 0) {
                OnboardingFeatureRow(
                    icon = Icons.Outlined.AccountBalanceWallet,
                    iconTint = colors.green,
                    iconBg = colors.greenSoft,
                    title = stringResource(R.string.onboarding_feature_balance_title),
                    body = stringResource(R.string.onboarding_feature_balance_body)
                )
            }
            StaggeredEntrance(index = 1) {
                OnboardingFeatureRow(
                    icon = Icons.Outlined.Group,
                    iconTint = colors.blue,
                    iconBg = colors.blueSoft,
                    title = stringResource(R.string.onboarding_feature_splits_title),
                    body = stringResource(R.string.onboarding_feature_splits_body)
                )
            }
            StaggeredEntrance(index = 2) {
                OnboardingFeatureRow(
                    icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                    iconTint = colors.amber,
                    iconBg = colors.amber.copy(alpha = 0.16f),
                    title = stringResource(R.string.onboarding_feature_bills_title),
                    body = stringResource(R.string.onboarding_feature_bills_body)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = colors.card,
            border = BorderStroke(1.dp, colors.border)
        ) {
            Text(
                text = "QR Sync · Reminders · CSV Export · हिंदी",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = colors.textMuted,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun OnboardingFeatureRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    body: String
) {
    val colors = HisabTheme.colors
    HisabCard(cornerRadius = 22.dp, padding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.text
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            }
        }
    }
}

@Composable
private fun PersonalizeSlide(
    nameInput: String,
    onNameChange: (String) -> Unit,
    avatarNamePreview: String,
    avatarPreset: String,
    avatarPhotoPath: String,
    themeMode: AppThemeMode,
    onEditAvatar: () -> Unit,
    onSelectTheme: (AppThemeMode) -> Unit
) {
    val colors = HisabTheme.colors
    val editAvatarCd = stringResource(R.string.onboarding_cd_edit_avatar)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .border(2.dp, colors.borderStrong, CircleShape)
                .semantics { contentDescription = editAvatarCd }
                .testTag("onboarding_avatar_btn")
                .clickable(role = Role.Button, onClick = onEditAvatar)
                .padding(5.dp),
            contentAlignment = Alignment.Center
        ) {
            ProfileAvatar(
                name = avatarNamePreview,
                avatarPreset = avatarPreset,
                avatarPhotoPath = avatarPhotoPath,
                size = 92.dp,
                showEditBadge = true
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.onboarding_tap_avatar),
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.onboarding_slide3_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.text,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.onboarding_slide3_body),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.height(22.dp))

        HisabLabeledField(
            label = stringResource(R.string.onboarding_name_label),
            value = nameInput,
            onValueChange = onNameChange,
            placeholder = stringResource(R.string.onboarding_name_placeholder),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done
            ),
            inputTestTag = "onboarding_name_input",
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp, start = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.onboarding_theme_label),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textMuted
            )
            ThemeSwapToggle(
                isDark = colors.isDark,
                onToggle = {
                    onSelectTheme(if (colors.isDark) AppThemeMode.LIGHT else AppThemeMode.DARK)
                },
                testTag = "onboarding_theme_swap"
            )
        }

        SegmentedControl(
            options = AppThemeMode.entries.map { it.label },
            selectedIndex = themeMode.ordinal,
            onSelect = { onSelectTheme(AppThemeMode.entries[it]) },
            trackColor = colors.card,
            trackBorder = BorderStroke(1.dp, colors.border),
            testTagPrefix = "onboarding_theme"
        )
    }
}
