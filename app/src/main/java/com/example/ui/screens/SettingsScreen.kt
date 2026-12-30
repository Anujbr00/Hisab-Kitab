@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.example.ui.components.SegmentedControl
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.pressClickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MoveToInbox
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppCurrency
import com.example.data.AppLanguage
import com.example.data.AppThemeMode
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.SettingSwitch
import com.example.ui.theme.HisabTheme
import com.example.viewmodel.HisabUiState

@Composable
fun SettingsScreen(
    onCheckUpdates: () -> Unit,
    unresolvedCount: Int = 0,
    onReviewCurrency: () -> Unit = {},
    state: HisabUiState,
    syncStatus: String,
    conflict: String?,
    onSync: () -> Unit,
    onResolve: (Boolean) -> Unit,
    onImportGuest: () -> Unit,
    guestCounts: suspend () -> String,
    onBack: () -> Unit,
    onEditName: () -> Unit,
    onEditAvatar: () -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenCategories: () -> Unit,
    onExportCsv: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onImportKhatabook: () -> Unit = {},
    onSelectMonthStart: () -> Unit,
    onSelectTheme: (AppThemeMode) -> Unit,
    onOpenUpiId: () -> Unit,
    onToggleHideAmounts: (Boolean) -> Unit,
    onToggleReducedMotion: (Boolean) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit = {},
    onSelectCurrency: (AppCurrency) -> Unit = {},
    onToggleAppLock: (Boolean) -> Unit = {},
    onToggleBiometric: (Boolean) -> Unit = {},
    onChangePin: () -> Unit = {},
    biometricAvailable: Boolean = false,
    onOpenAuth: () -> Unit,
    onSignOut: () -> Unit,
    onOpenProfile: () -> Unit = {},
    onToggleAutoBillReminders: (Boolean) -> Unit = {},
    onRegisterPush: (String) -> Unit = {},
    onUnregisterPush: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val colors = HisabTheme.colors
    val prefs = state.prefs
    val isSignedIn = prefs.signedInEmail.isNotBlank()
    var confirmImport by remember { mutableStateOf(false) }
    var showCurrencyDialog by remember { mutableStateOf(false) }
    var showPushDialog by remember { mutableStateOf(false) }
    if (showPushDialog) {
        var pushUrl by remember(prefs.pushTopicUrl) { mutableStateOf(prefs.pushTopicUrl) }
        val trimmed = pushUrl.trim()
        val validUrl = trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        com.example.ui.components.AppDialogCard(
            title = stringResource(R.string.settings_push_notifications),
            subtitle = stringResource(R.string.settings_push_subtitle),
            onDismiss = { showPushDialog = false }
        ) {
            com.example.ui.components.AppTextField(
                value = pushUrl,
                onValueChange = { pushUrl = it },
                label = stringResource(R.string.settings_push_label),
                placeholder = stringResource(R.string.settings_push_placeholder),
                testTag = "settings_push_url_input"
            )
            Spacer(modifier = Modifier.height(4.dp))
            com.example.ui.components.PrimaryPillButton(
                text = stringResource(R.string.settings_push_save),
                enabled = validUrl,
                onClick = {
                    onRegisterPush(trimmed)
                    showPushDialog = false
                },
                testTag = "settings_push_save_btn"
            )
            if (prefs.pushTopicUrl.isNotBlank()) {
                com.example.ui.components.SecondaryPillButton(
                    text = stringResource(R.string.settings_push_remove),
                    onClick = {
                        onUnregisterPush()
                        showPushDialog = false
                    },
                    testTag = "settings_push_remove_btn"
                )
            }
            com.example.ui.components.SecondaryPillButton(
                text = stringResource(R.string.action_close),
                onClick = { showPushDialog = false }
            )
        }
    }
    if (showCurrencyDialog) {
        com.example.ui.components.AppDialogCard(
            title = stringResource(R.string.settings_currency),
            subtitle = "Applies across your home balance, spending charts, and new entries.",
            onDismiss = { showCurrencyDialog = false }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppCurrency.entries.forEach { curr ->
                    val selected = prefs.currency == curr
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) colors.card3 else colors.card,
                        border = BorderStroke(1.dp, if (selected) colors.text.copy(alpha = 0.4f) else colors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .testTag("currency_option_${curr.code.lowercase()}")
                            .clickable {
                                onSelectCurrency(curr)
                                showCurrencyDialog = false
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = curr.label,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = colors.text
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = colors.green,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            com.example.ui.components.SecondaryPillButton(
                text = stringResource(R.string.action_close),
                onClick = { showCurrencyDialog = false }
            )
        }
    }
    if (confirmImport) {
        var counts by remember { mutableStateOf("") }
        androidx.compose.runtime.LaunchedEffect(Unit) { counts = guestCounts() }
        com.example.ui.components.AppConfirmDialog(
            title = "Import guest entries?",
            message = "Copy this device's guest ledger to ${prefs.signedInEmail}. The guest copy stays on this device. No entries will be shared with contacts." +
                if (counts.isNotBlank()) "\n\n$counts" else "",
            confirmText = "Import entries",
            onConfirm = {
                confirmImport = false
                onImportGuest()
            },
            onDismiss = { confirmImport = false }
        )
    }
    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0 }
    }
    val dividerAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = tween(180),
        label = "settings_bar_divider"
    )
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        // Fixed opaque top bar with round back button on the left and title next to it
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.bg)
                .windowInsetsPadding(WindowInsets.statusBars)
                .testTag("settings_top_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = dimensionResource(R.dimen.screen_gutter), vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.card)
                        .border(1.dp, colors.border, CircleShape)
                        .testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.action_back),
                        tint = colors.text
                    )
                }
                Text(
                    text = stringResource(R.string.action_settings),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 28.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.7).sp
                    ),
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        onSelectTheme(if (colors.isDark) AppThemeMode.LIGHT else AppThemeMode.DARK)
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.card)
                        .border(1.dp, colors.border, CircleShape)
                        .testTag("settings_theme_toggle")
                ) {
                    Icon(
                        imageVector = if (colors.isDark) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                        contentDescription = stringResource(if (colors.isDark) R.string.switch_light else R.string.switch_dark),
                        tint = colors.text,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            HorizontalDivider(
                color = colors.border,
                thickness = 1.dp,
                modifier = Modifier.graphicsLayer { alpha = dividerAlpha }
            )
        }

        // Scrollable Settings list below the fixed top bar
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds(),
            contentPadding = PaddingValues(start = dimensionResource(R.dimen.screen_gutter), end = dimensionResource(R.dimen.screen_gutter), top = 12.dp, bottom = 36.dp + navBarBottom)
        ) {

            // Profile Header (Avatar + Editable Name, no email — email lives in Account)
            item {
                StaggeredEntrance(index = 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .testTag("settings_open_profile_row")
                            .pressClickable(pressedScale = 0.98f, onClick = onOpenProfile)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ProfileAvatar(
                            name = prefs.username.ifBlank { "You" },
                            avatarPreset = prefs.avatarPreset,
                            avatarPhotoPath = prefs.avatarPhotoPath,
                            avatarUrl = prefs.avatarUrl,
                            size = 58.dp,
                            showEditBadge = true,
                            modifier = Modifier
                                .testTag("settings_edit_avatar_btn")
                                .pressClickable(pressedScale = 0.92f, onClick = onOpenProfile)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = prefs.username.ifBlank { "You" },
                                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                                    color = colors.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = stringResource(R.string.cd_edit_name),
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            val subtitleText = when {
                                isSignedIn && prefs.publicId.isNotBlank() -> prefs.publicId
                                prefs.upiId.isNotBlank() -> prefs.upiId
                                !isSignedIn -> stringResource(R.string.settings_guest_subtitle)
                                else -> ""
                            }
                            if (subtitleText.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = subtitleText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            // 1. Account
            item {
                StaggeredEntrance(index = 1) {
                    SettingsSection(title = stringResource(R.string.settings_section_account)) {
                        if (isSignedIn) {
                            row {
                                SettingsRow(
                                    icon = Icons.Outlined.Email,
                                    title = prefs.signedInEmail,
                                    subtitle = prefs.publicId.takeIf { it.isNotBlank() },
                                    trailingValue = "",
                                    testTag = "settings_account_email_profile",
                                    onClick = onOpenProfile
                                )
                            }
                            row {
                                SettingsRow(
                                    icon = Icons.Outlined.CloudDone,
                                    title = stringResource(R.string.settings_ledger_sync),
                                    subtitle = syncStatus,
                                    trailingValue = "",
                                    showChevron = false,
                                    testTag = "settings_sync_status",
                                    onClick = null
                                )
                            }
                            if (conflict == null) {
                                row {
                                    SettingsRow(
                                        icon = Icons.Outlined.Sync,
                                        title = stringResource(R.string.settings_sync_now),
                                        trailingValue = "",
                                        testTag = "settings_sync_now",
                                        onClick = onSync
                                    )
                                }
                            } else {
                                row {
                                    SettingsRow(
                                        icon = Icons.Outlined.Smartphone,
                                        title = stringResource(R.string.settings_keep_device_change),
                                        trailingValue = "",
                                        testTag = "settings_resolve_keep_device",
                                        onClick = { onResolve(true) }
                                    )
                                }
                                row {
                                    SettingsRow(
                                        icon = Icons.Outlined.CloudDownload,
                                        title = stringResource(R.string.settings_use_cloud_change),
                                        trailingValue = "",
                                        testTag = "settings_resolve_use_cloud",
                                        onClick = { onResolve(false) }
                                    )
                                }
                            }
                            row {
                                SettingsRow(
                                    icon = Icons.Outlined.NotificationsActive,
                                    title = stringResource(R.string.settings_push_notifications),
                                    subtitle = prefs.pushTopicUrl.ifBlank { stringResource(R.string.settings_push_not_set) },
                                    trailingValue = "",
                                    testTag = "settings_push_notifications",
                                    onClick = { showPushDialog = true }
                                )
                            }
                            row {
                                SettingsRow(
                                    icon = Icons.AutoMirrored.Outlined.Logout,
                                    title = stringResource(R.string.auth_action_sign_out),
                                    trailingValue = "",
                                    showChevron = false,
                                    titleColor = colors.red,
                                    iconTint = colors.red,
                                    testTag = "settings_sign_out",
                                    onClick = onSignOut
                                )
                            }
                        } else {
                            row {
                                SettingsRow(
                                    icon = Icons.AutoMirrored.Outlined.Login,
                                    title = stringResource(R.string.settings_sign_in_email),
                                    subtitle = stringResource(R.string.settings_guest_subtitle),
                                    trailingValue = "",
                                    testTag = "settings_sign_in",
                                    onClick = onOpenAuth
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            // 2. Preferences
            item {
                StaggeredEntrance(index = 2) {
                    SettingsSection(title = stringResource(R.string.settings_section_preferences)) {
                        row {
                            SettingsRow(
                                icon = Icons.Outlined.CalendarMonth,
                                title = stringResource(R.string.settings_month_starts_on),
                                trailingValue = ordinalDay(prefs.monthStartDay),
                                testTag = "settings_month_start",
                                onClick = onSelectMonthStart
                            )
                        }
                        row {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp)
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Translate,
                                        contentDescription = stringResource(R.string.settings_language),
                                        tint = colors.text.copy(alpha = 0.85f),
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_language),
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = colors.text
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                SegmentedControl(
                                    options = AppLanguage.entries.map { it.nativeLabel },
                                    selectedIndex = prefs.appLanguage.ordinal,
                                    onSelect = { onSelectLanguage(AppLanguage.entries[it]) },
                                    optionTestTags = AppLanguage.entries.map { "lang_${it.code}" },
                                    trackColor = colors.card2,
                                    trackBorder = BorderStroke(1.dp, colors.border),
                                    indicatorColor = colors.card3,
                                    horizontalTextPadding = 6.dp,
                                    modifier = Modifier.widthIn(max = 180.dp)
                                )
                            }
                        }
                        row {
                            SettingsRow(
                                icon = Icons.Outlined.Language,
                                title = stringResource(R.string.settings_currency),
                                trailingValue = prefs.currency.label,
                                showChevron = true,
                                testTag = "settings_currency",
                                onClick = { showCurrencyDialog = true }
                            )
                        }
                        row {
                            SettingsRow(
                                icon = Icons.Outlined.QrCode2,
                                title = stringResource(R.string.settings_upi_id),
                                trailingValue = if (prefs.upiId.isBlank()) "Add" else prefs.upiId,
                                testTag = "settings_upi_id",
                                onClick = onOpenUpiId
                            )
                        }
                        row {
                            SettingsSwitchRow(
                                icon = Icons.Outlined.Animation,
                                title = stringResource(R.string.settings_reduced_motion),
                                subtitle = stringResource(R.string.settings_reduced_motion_desc),
                                checked = prefs.reducedMotion,
                                onCheckedChange = onToggleReducedMotion,
                                testTag = "switch_reduced_motion"
                            )
                        }
                        row {
                            SettingsSwitchRow(
                                icon = Icons.Outlined.Repeat,
                                title = stringResource(R.string.settings_auto_bill_reminders),
                                subtitle = stringResource(R.string.settings_auto_bill_reminders_desc),
                                checked = prefs.autoBillReminders,
                                onCheckedChange = onToggleAutoBillReminders,
                                testTag = "switch_auto_bill_reminders"
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            // 3. Privacy & security
            item {
                StaggeredEntrance(index = 3) {
                    SettingsSection(title = stringResource(R.string.settings_section_privacy)) {
                        row {
                            SettingsSwitchRow(
                                icon = Icons.Outlined.VisibilityOff,
                                title = stringResource(R.string.settings_hide_balance),
                                subtitle = stringResource(R.string.settings_hide_balance_desc),
                                checked = prefs.hideAmounts,
                                onCheckedChange = onToggleHideAmounts,
                                testTag = "switch_hide_balance"
                            )
                        }
                        row {
                            SettingsSwitchRow(
                                icon = Icons.Outlined.Lock,
                                title = stringResource(R.string.settings_app_lock),
                                subtitle = stringResource(R.string.settings_app_lock_desc),
                                checked = prefs.appLockEnabled,
                                onCheckedChange = onToggleAppLock,
                                testTag = "switch_app_lock"
                            )
                        }
                        if (prefs.appLockEnabled) {
                            if (biometricAvailable) {
                                row {
                                    SettingsSwitchRow(
                                        icon = Icons.Outlined.Fingerprint,
                                        title = stringResource(R.string.settings_biometric_unlock),
                                        subtitle = stringResource(R.string.settings_biometric_desc),
                                        checked = prefs.appLockBiometric,
                                        onCheckedChange = onToggleBiometric,
                                        testTag = "switch_biometric_lock"
                                    )
                                }
                            }
                            row {
                                SettingsRow(
                                    icon = Icons.Outlined.Password,
                                    title = stringResource(R.string.settings_change_pin),
                                    trailingValue = "",
                                    testTag = "settings_change_pin",
                                    onClick = onChangePin
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            // 4. Manage
            item {
                StaggeredEntrance(index = 4) {
                    SettingsSection(title = stringResource(R.string.settings_section_manage)) {
                        row {
                            SettingsRow(
                                icon = Icons.Outlined.Repeat,
                                title = stringResource(R.string.settings_recurring),
                                trailingValue = "",
                                testTag = "settings_manage_recurring",
                                onClick = onOpenRecurring
                            )
                        }
                        row {
                            SettingsRow(
                                icon = Icons.Outlined.GridView,
                                title = stringResource(R.string.settings_categories),
                                trailingValue = "",
                                testTag = "settings_manage_categories",
                                onClick = onOpenCategories
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            // 5. Your data
            item {
                StaggeredEntrance(index = 5) {
                    SettingsSection(title = stringResource(R.string.settings_section_data)) {
                        row {
                            SettingsRow(
                                icon = Icons.Outlined.IosShare,
                                title = stringResource(R.string.settings_export_csv),
                                trailingValue = "",
                                testTag = "settings_export_csv",
                                onClick = onExportCsv
                            )
                        }
                        row {
                            SettingsRow(
                                icon = Icons.Outlined.Save,
                                title = stringResource(R.string.settings_export_backup),
                                trailingValue = stringResource(R.string.settings_backup_json_label),
                                testTag = "settings_export_backup",
                                onClick = onExportBackup
                            )
                        }
                        row {
                            SettingsRow(
                                icon = Icons.Outlined.FolderOpen,
                                title = stringResource(R.string.settings_import_backup),
                                trailingValue = stringResource(R.string.settings_backup_restore_label),
                                testTag = "settings_import_backup",
                                onClick = onImportBackup
                            )
                        }
                        row {
                            SettingsRow(
                                icon = Icons.Outlined.MenuBook,
                                title = stringResource(R.string.settings_import_khatabook),
                                trailingValue = stringResource(R.string.settings_khatabook_label),
                                testTag = "settings_import_khatabook",
                                onClick = onImportKhatabook
                            )
                        }
                        if (isSignedIn) {
                            row {
                                SettingsRow(
                                    icon = Icons.Outlined.MoveToInbox,
                                    title = stringResource(R.string.settings_import_guest),
                                    trailingValue = "",
                                    testTag = "settings_import_guest",
                                    onClick = { confirmImport = true }
                                )
                            }
                        }
                        if (unresolvedCount > 0) {
                            row {
                                SettingsRow(
                                    icon = Icons.Outlined.Language,
                                    title = "Review currency for $unresolvedCount entries",
                                    trailingValue = "",
                                    testTag = "settings_review_currency",
                                    onClick = onReviewCurrency
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            // 6. About
            item {
                StaggeredEntrance(index = 6) {
                    SettingsSection(title = stringResource(R.string.settings_section_about)) {
                        row {
                            SettingsRow(
                                icon = Icons.Outlined.SystemUpdate,
                                title = stringResource(R.string.settings_check_updates),
                                trailingValue = "",
                                testTag = "settings_check_updates",
                                onClick = onCheckUpdates
                            )
                        }
                    }
                }
            }
        }
    }
}

private class SettingsSectionScope {
    val rows = mutableListOf<@Composable () -> Unit>()

    fun row(content: @Composable () -> Unit) {
        rows.add(content)
    }
}

@Composable
private fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    content: SettingsSectionScope.() -> Unit
) {
    val colors = HisabTheme.colors
    val scope = SettingsSectionScope().apply(content)
    if (scope.rows.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.9.sp
            ),
            color = colors.textMuted,
            modifier = Modifier.padding(start = 6.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = colors.card,
            border = BorderStroke(1.dp, colors.borderStrong),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
            ) {
                scope.rows.forEachIndexed { idx, rowContent ->
                    rowContent()
                    if (idx < scope.rows.lastIndex) {
                        HorizontalDivider(
                            color = colors.border,
                            thickness = 1.dp,
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    trailingValue: String,
    testTag: String,
    onClick: (() -> Unit)?,
    subtitle: String? = null,
    showChevron: Boolean = true,
    titleColor: Color = HisabTheme.colors.text,
    iconTint: Color = HisabTheme.colors.text.copy(alpha = 0.85f)
) {
    val colors = HisabTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .then(
                if (onClick != null) Modifier.pressClickable(pressedScale = 0.99f, onClick = onClick)
                else Modifier
            )
            .testTag(testTag)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = colors.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (trailingValue.isNotBlank() || showChevron) {
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (trailingValue.isNotBlank()) {
                    Text(
                        text = trailingValue,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (showChevron) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val colors = HisabTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = colors.text.copy(alpha = 0.85f),
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = colors.text
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = colors.textMuted
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        SettingSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            testTag = testTag
        )
    }
}

private fun ordinalDay(day: Int): String = when {
    day in 11..13 -> "${day}th"
    day % 10 == 1 -> "${day}st"
    day % 10 == 2 -> "${day}nd"
    day % 10 == 3 -> "${day}rd"
    else -> "${day}th"
}
