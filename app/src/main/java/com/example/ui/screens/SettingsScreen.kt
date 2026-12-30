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
import androidx.compose.ui.draw.rotate
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Save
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
    onToggleUpiSmsImport: (Boolean) -> Unit = {},
    onScanUpiSms: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val colors = HisabTheme.colors
    val prefs = state.prefs
    val isSignedIn = prefs.signedInEmail.isNotBlank()
    var confirmImport by remember { mutableStateOf(false) }
    var showCurrencyDialog by remember { mutableStateOf(false) }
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

            // Profile Header (Avatar + Editable Name + Local storage note)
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
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = when {
                                isSignedIn && prefs.publicId.isNotBlank() -> "${prefs.publicId} · ${prefs.signedInEmail}"
                                isSignedIn -> prefs.signedInEmail
                                prefs.upiId.isNotBlank() -> prefs.upiId
                                else -> stringResource(R.string.settings_guest_subtitle)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                }
                Spacer(modifier = Modifier.height(16.dp))

                // Account login / sign-out card right at the top under profile header
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.card,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (!isSignedIn) {
                                Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .testTag("settings_sign_in")
                                    .pressClickable(pressedScale = 0.985f, onClick = onOpenAuth)
                            } else Modifier
                        )
                ) {
                    if (isSignedIn) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .testTag("settings_account_email_profile")
                                    .clickable(onClick = onOpenProfile)
                                    .padding(vertical = 4.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_section_account),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textMuted
                                )
                                Text(
                                    text = prefs.signedInEmail,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(colors.red.copy(alpha = 0.14f))
                                    .testTag("settings_sign_out")
                                    .pressClickable(pressedScale = 0.95f, onClick = onSignOut)
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Logout,
                                    contentDescription = stringResource(R.string.auth_action_sign_out),
                                    tint = colors.red,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.auth_action_sign_out),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.red
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(colors.card2),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Login,
                                        contentDescription = stringResource(R.string.settings_sign_in_email),
                                        tint = colors.text,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = stringResource(R.string.settings_sign_in_email),
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_guest_subtitle),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))
            }

            // Streamlined Quick Actions Row (only real HisabKitab actions)
            if (isSignedIn) item {
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Text("Account ledger", style = MaterialTheme.typography.titleMedium)
                    Text(syncStatus, style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
                    if (conflict == null) {
                        androidx.compose.material3.TextButton(onClick = onSync) { Text("Sync now") }
                    } else {
                        androidx.compose.material3.TextButton(onClick = { onResolve(true) }) { Text("Keep device change") }
                        androidx.compose.material3.TextButton(onClick = { onResolve(false) }) { Text("Use cloud change") }
                    }
                    androidx.compose.material3.TextButton(onClick = { confirmImport = true }) { Text("Import guest entries") }
                }
            }

            item {
                StaggeredEntrance(index = 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        QuickActionTile(
                            icon = Icons.Outlined.Repeat,
                            label = "Recurring",
                            testTag = "settings_quick_recurring",
                            onClick = onOpenRecurring,
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionTile(
                            icon = Icons.Outlined.GridView,
                            label = "Categories",
                            testTag = "settings_quick_categories",
                            onClick = onOpenCategories,
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionTile(
                            icon = Icons.Outlined.IosShare,
                            label = "Export CSV",
                            testTag = "settings_quick_export",
                            onClick = onExportCsv,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(28.dp))
            }

            // Section: Preferences
            item {
                StaggeredEntrance(index = 2) {
                    Column {
                SectionHeader(stringResource(R.string.settings_section_preferences))
                Spacer(modifier = Modifier.height(8.dp))

                SettingsRow(
                    icon = Icons.Outlined.CalendarMonth,
                    title = "Month starts on",
                    trailingValue = ordinalDay(prefs.monthStartDay),
                    testTag = "settings_month_start",
                    onClick = onSelectMonthStart
                )
                HorizontalDivider(color = colors.border, thickness = 1.dp)

                // Language Segmented Control (English / हिंदी)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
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
                            tint = colors.text,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.settings_language),
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = colors.text
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    SegmentedControl(
                        options = AppLanguage.entries.map { it.nativeLabel },
                        selectedIndex = prefs.appLanguage.ordinal,
                        onSelect = { onSelectLanguage(AppLanguage.entries[it]) },
                        optionTestTags = AppLanguage.entries.map { "lang_${it.code}" },
                        trackColor = colors.card,
                        trackBorder = BorderStroke(1.dp, colors.border),
                        indicatorColor = colors.card3,
                        horizontalTextPadding = 6.dp,
                        modifier = Modifier.widthIn(max = 180.dp)
                    )
                }
                HorizontalDivider(color = colors.border, thickness = 1.dp)

                SettingsRow(
                    icon = Icons.Outlined.QrCode2,
                    title = "UPI ID",
                    trailingValue = if (prefs.upiId.isBlank()) "Add" else prefs.upiId,
                    testTag = "settings_upi_id",
                    onClick = onOpenUpiId
                )
                HorizontalDivider(color = colors.border, thickness = 1.dp)

                SettingsRow(
                    icon = Icons.Outlined.Language,
                    title = stringResource(R.string.settings_currency),
                    trailingValue = prefs.currency.label,
                    showChevron = true,
                    testTag = "settings_currency",
                    onClick = { showCurrencyDialog = true }
                )
                HorizontalDivider(color = colors.border, thickness = 1.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Animation,
                            contentDescription = stringResource(R.string.settings_reduced_motion),
                            tint = colors.text,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.settings_reduced_motion),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = colors.text
                            )
                            Text(
                                text = stringResource(R.string.settings_reduced_motion_desc),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textMuted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    SettingSwitch(
                        checked = prefs.reducedMotion,
                        onCheckedChange = onToggleReducedMotion,
                        testTag = "switch_reduced_motion"
                    )
                }
                HorizontalDivider(color = colors.border, thickness = 1.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Repeat,
                            contentDescription = stringResource(R.string.settings_auto_bill_reminders),
                            tint = colors.text,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.settings_auto_bill_reminders),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = colors.text
                            )
                            Text(
                                text = stringResource(R.string.settings_auto_bill_reminders_desc),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textMuted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    SettingSwitch(
                        checked = prefs.autoBillReminders,
                        onCheckedChange = onToggleAutoBillReminders,
                        testTag = "switch_auto_bill_reminders"
                    )
                }
                HorizontalDivider(color = colors.border, thickness = 1.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = stringResource(R.string.settings_upi_sms_import),
                            tint = colors.text,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.settings_upi_sms_import),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = colors.text
                            )
                            Text(
                                text = stringResource(R.string.settings_upi_sms_import_desc),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textMuted
                            )
                            if (prefs.upiSmsImportEnabled) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = colors.card2,
                                    border = BorderStroke(1.dp, colors.borderStrong),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable(onClick = onScanUpiSms)
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_upi_sms_scan),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.text,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    SettingSwitch(
                        checked = prefs.upiSmsImportEnabled,
                        onCheckedChange = onToggleUpiSmsImport,
                        testTag = "switch_upi_sms_import"
                    )
                }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }

            // Section: Privacy
            item {
                StaggeredEntrance(index = 3) {
                    Column {
                SectionHeader(stringResource(R.string.settings_section_privacy))
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VisibilityOff,
                            contentDescription = stringResource(R.string.settings_hide_balance),
                            tint = colors.text,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.settings_hide_balance),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = colors.text
                            )
                            Text(
                                text = stringResource(R.string.settings_hide_balance_desc),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textMuted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    SettingSwitch(
                        checked = prefs.hideAmounts,
                        onCheckedChange = onToggleHideAmounts,
                        testTag = "switch_hide_balance"
                    )
                }

                HorizontalDivider(color = colors.border, thickness = 1.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = stringResource(R.string.settings_app_lock),
                            tint = colors.text,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.settings_app_lock),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = colors.text
                            )
                            Text(
                                text = stringResource(R.string.settings_app_lock_desc),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textMuted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    SettingSwitch(
                        checked = prefs.appLockEnabled,
                        onCheckedChange = onToggleAppLock,
                        testTag = "switch_app_lock"
                    )
                }

                if (prefs.appLockEnabled) {
                    if (biometricAvailable) {
                        HorizontalDivider(color = colors.border, thickness = 1.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Fingerprint,
                                    contentDescription = stringResource(R.string.settings_biometric_unlock),
                                    tint = colors.text,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.settings_biometric_unlock),
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                        color = colors.text
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_biometric_desc),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textMuted
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            SettingSwitch(
                                checked = prefs.appLockBiometric,
                                onCheckedChange = onToggleBiometric,
                                testTag = "switch_biometric_lock"
                            )
                        }
                    }
                    HorizontalDivider(color = colors.border, thickness = 1.dp)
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

                Spacer(modifier = Modifier.height(24.dp))
            }

            // Section: Your data
            item {
                StaggeredEntrance(index = 4) {
                    Column {
                SectionHeader("Your data")
                androidx.compose.material3.TextButton(onClick = onCheckUpdates) { Text("Check for updates") }
                if (unresolvedCount > 0) androidx.compose.material3.TextButton(onClick = onReviewCurrency) { Text("Review currency for $unresolvedCount entries") }
                Spacer(modifier = Modifier.height(8.dp))

                SettingsRow(
                    icon = Icons.Outlined.Save,
                    title = stringResource(R.string.settings_export_backup),
                    trailingValue = stringResource(R.string.settings_backup_json_label),
                    testTag = "settings_export_backup",
                    onClick = onExportBackup
                )
                HorizontalDivider(color = colors.border, thickness = 1.dp)

                SettingsRow(
                    icon = Icons.Outlined.FolderOpen,
                    title = stringResource(R.string.settings_import_backup),
                    trailingValue = stringResource(R.string.settings_backup_restore_label),
                    testTag = "settings_import_backup",
                    onClick = onImportBackup
                )
                HorizontalDivider(color = colors.border, thickness = 1.dp)

                SettingsRow(
                    icon = Icons.Outlined.Description,
                    title = stringResource(R.string.settings_share_csv),
                    trailingValue = "Export CSV",
                    testTag = "settings_export_csv",
                    onClick = onExportCsv
                )
                HorizontalDivider(color = colors.border, thickness = 1.dp)

                SettingsRow(
                    icon = Icons.Outlined.FolderOpen,
                    title = stringResource(R.string.settings_import_khatabook),
                    trailingValue = stringResource(R.string.settings_khatabook_label),
                    testTag = "settings_import_khatabook",
                    onClick = onImportKhatabook
                )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge.copy(
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        ),
        color = HisabTheme.colors.text
    )
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .testTag(testTag)
            .pressClickable(pressedScale = 0.93f, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier.size(56.dp),
            shape = CircleShape,
            color = colors.card,
            border = BorderStroke(1.dp, colors.border)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = colors.text,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = colors.textMuted,
            maxLines = 1
        )
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    trailingValue: String,
    testTag: String,
    onClick: (() -> Unit)?,
    showChevron: Boolean = true,
    titleColor: Color = HisabTheme.colors.text,
    iconTint: Color = HisabTheme.colors.text
) {
    val colors = HisabTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clip(RoundedCornerShape(10.dp)).pressClickable(pressedScale = 0.98f, onClick = onClick)
                else Modifier
            )
            .testTag(testTag)
            .padding(vertical = 15.dp, horizontal = 2.dp),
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
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = trailingValue,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showChevron) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun ordinalDay(day: Int): String = when {
    day in 11..13 -> "${day}th"
    day % 10 == 1 -> "${day}st"
    day % 10 == 2 -> "${day}nd"
    day % 10 == 3 -> "${day}rd"
    else -> "${day}th"
}
