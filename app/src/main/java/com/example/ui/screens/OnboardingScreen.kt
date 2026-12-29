package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.dimensionResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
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
import com.example.ui.components.OnboardingAction
import com.example.ui.components.LocalReducedMotion
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.SegmentedControl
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

    BackHandler(enabled = pagerState.currentPage > 0) {
        scope.launch {
            if (reducedMotion) {
                pagerState.scrollToPage(pagerState.currentPage - 1)
            } else {
                pagerState.animateScrollToPage(pagerState.currentPage - 1)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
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
            // Top bar with Skip action
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isLastPage,
                    enter = fadeIn(tween(if (reducedMotion) 0 else 180)),
                    exit = fadeOut(tween(if (reducedMotion) 0 else 180))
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

            // Footer: dots + primary action + optional sign in
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(R.string.step_welcome, R.string.step_features, R.string.profile_title).forEachIndexed { idx, label ->
                        val reached = idx <= pagerState.currentPage
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(24.dp).background(
                                    if (reached) colors.primaryButtonBg else colors.card2, CircleShape
                                ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${idx + 1}", color = if (reached) colors.primaryButtonFg else colors.textMuted,
                                    style = MaterialTheme.typography.labelMedium)
                            }
                            Text(stringResource(label), color = if (reached) colors.text else colors.textMuted,
                                style = MaterialTheme.typography.labelSmall)
                        }
                        if (idx < ONBOARDING_PAGE_COUNT - 1) {
                            Spacer(Modifier.width(22.dp).height(2.dp).background(
                                if (idx < pagerState.currentPage) colors.text else colors.borderStrong
                            ))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                OnboardingAction(
                    onClick = {
                        if (isLastPage) {
                            onFinish(nameInput)
                        } else {
                            scope.launch {
                                val next = (pagerState.currentPage + 1).coerceAtMost(ONBOARDING_PAGE_COUNT - 1)
                                if (reducedMotion) {
                                    pagerState.scrollToPage(next)
                                } else {
                                    pagerState.animateScrollToPage(next)
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("onboarding_primary_btn")
                ) {
                    Text(
                        text = stringResource(
                            if (isLastPage) R.string.onboarding_get_started else R.string.onboarding_next
                        ),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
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

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = stringResource(R.string.onboarding_slide1_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.text,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = stringResource(R.string.onboarding_slide1_body),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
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

        Spacer(modifier = Modifier.height(28.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OnboardingFeatureRow(
                icon = Icons.Outlined.AccountBalanceWallet,
                iconTint = colors.green,
                iconBg = colors.greenSoft,
                title = stringResource(R.string.onboarding_feature_balance_title),
                body = stringResource(R.string.onboarding_feature_balance_body)
            )
            OnboardingFeatureRow(
                icon = Icons.Outlined.Group,
                iconTint = colors.blue,
                iconBg = colors.blueSoft,
                title = stringResource(R.string.onboarding_feature_splits_title),
                body = stringResource(R.string.onboarding_feature_splits_body)
            )
            OnboardingFeatureRow(
                icon = Icons.Outlined.ReceiptLong,
                iconTint = colors.amber,
                iconBg = colors.amber.copy(alpha = 0.16f),
                title = stringResource(R.string.onboarding_feature_bills_title),
                body = stringResource(R.string.onboarding_feature_bills_body)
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
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.card,
        unfocusedContainerColor = colors.card,
        focusedBorderColor = colors.borderStrong,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.text,
        unfocusedTextColor = colors.text,
        focusedPlaceholderColor = colors.textMuted,
        unfocusedPlaceholderColor = colors.textMuted,
        focusedLabelColor = colors.textMuted,
        unfocusedLabelColor = colors.textMuted
    )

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
                .semantics {
                    contentDescription = editAvatarCd
                }
                .testTag("onboarding_avatar_btn")
                .clickable(role = Role.Button, onClick = onEditAvatar)
                .padding(4.dp),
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

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = stringResource(R.string.onboarding_slide3_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.text,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.onboarding_slide3_body),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        com.example.ui.components.HisabLabeledField(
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

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = stringResource(R.string.onboarding_theme_label),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textMuted,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp, start = 4.dp)
        )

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
