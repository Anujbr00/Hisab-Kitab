package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AvatarStorage
import com.example.data.UserPrefs
import com.example.data.computePersonStats
import com.example.data.formatInr
import com.example.data.periodReport
import com.example.data.schedule
import com.example.ui.components.HisabCard
import com.example.ui.components.LocalReducedMotion
import com.example.ui.components.PersonAvatar
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.VerifiedTick
import com.example.ui.components.pressClickable
import com.example.ui.theme.HisabTheme
import com.example.viewmodel.HisabUiState
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

@Composable
fun ProfileScreen(
    ledger: HisabUiState,
    prefs: UserPrefs,
    onBack: () -> Unit,
    onEditName: () -> Unit,
    onEditAvatar: () -> Unit,
    onOpenAuth: () -> Unit,
    onOpenCloudSocial: () -> Unit,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val colors = HisabTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val reducedMotion = LocalReducedMotion.current
    val isSignedIn = prefs.signedInEmail.isNotBlank()
    val hasPublicId = prefs.publicId.isNotBlank()
    val hide = prefs.hideAmounts

    var photoExpanded by remember { mutableStateOf(false) }
    var showQr by remember { mutableStateOf(false) }
    var qrBitmap by remember(prefs.publicId) { mutableStateOf<ImageBitmap?>(null) }

    val stats = remember(ledger.people, ledger.debts, ledger.expenses, ledger.subscriptions, ledger.loans, ledger.viewYear, ledger.viewMonth) {
        val periodSpending = ledger.periodReport().spending
        var owedToYou = 0.0
        var youOwe = 0.0
        val topDebtors = ledger.people.map { p ->
            val s = computePersonStats(p.id, ledger.debts)
            if (s.confirmed > 0) owedToYou += s.confirmed
            if (s.confirmed < 0) youOwe += abs(s.confirmed)
            p to s.confirmed
        }
            .filter { it.second > 0.01 }
            .sortedByDescending { it.second }
        val activeBills = ledger.subscriptions.count { !it.paused } +
            ledger.loans.count { it.paidCount < it.schedule().rows.size }
        ProfileLedgerSummary(
            periodSpending = periodSpending,
            owedToYou = owedToYou,
            youOwe = youOwe,
            activeBills = activeBills,
            topDebtors = topDebtors
        )
    }

    LaunchedEffect(showQr, prefs.publicId) {
        if (showQr && prefs.publicId.isNotBlank() && qrBitmap == null) {
            qrBitmap = withContext(Dispatchers.Default) {
                generateQrBitmap(prefs.publicId, sizePx = 720)
            }
        }
    }

    val expandedPhotoScale by animateFloatAsState(
        targetValue = if (photoExpanded) 1f else 0.72f,
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "profile_photo_expand_scale"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = dimensionResource(R.dimen.screen_gutter), vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.card)
                            .border(1.dp, colors.border, CircleShape)
                            .testTag("profile_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.action_back),
                            tint = colors.text
                        )
                    }
                    Text(
                        text = stringResource(R.string.profile_title),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.6).sp
                        ),
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Sync / account status badge
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isSignedIn) colors.blueSoft else colors.card2,
                    border = BorderStroke(
                        1.dp,
                        if (isSignedIn) colors.blue.copy(alpha = 0.35f) else colors.border
                    )
                ) {
                    Text(
                        text = if (isSignedIn) "Synced" else "Local",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isSignedIn) colors.blue else colors.textMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = dimensionResource(R.dimen.screen_gutter), vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Hero Identity Section with soft ambient glow
                    StaggeredEntrance(index = 0) {
                        val glowColor = if (isSignedIn) colors.blue.copy(alpha = 0.18f) else colors.textMuted.copy(alpha = 0.10f)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawBehind {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(glowColor, Color.Transparent),
                                            center = center.copy(y = 66.dp.toPx()),
                                            radius = 120.dp.toPx()
                                        )
                                    )
                                }
                                .padding(top = 6.dp, bottom = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                Box(
                                    modifier = Modifier
                                        .size(116.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = 2.5.dp,
                                            color = if (isSignedIn) colors.blue.copy(alpha = 0.55f) else colors.borderStrong,
                                            shape = CircleShape
                                        )
                                        .padding(4.dp)
                                        .clip(CircleShape)
                                        .testTag("profile_avatar_expand_btn")
                                        .pressClickable(pressedScale = 0.94f) { photoExpanded = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    ProfileAvatar(
                                        name = prefs.username.ifBlank { "You" },
                                        avatarPreset = prefs.avatarPreset,
                                        avatarPhotoPath = prefs.avatarPhotoPath,
                                        avatarUrl = prefs.avatarUrl,
                                        size = 108.dp
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .testTag("profile_edit_avatar_btn")
                                        .clickable(onClick = onEditAvatar),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = colors.primaryButtonBg,
                                        border = BorderStroke(2.5.dp, colors.bg),
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.PhotoCamera,
                                                contentDescription = stringResource(R.string.profile_change_photo),
                                                tint = colors.primaryButtonFg,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .testTag("profile_edit_name_btn")
                                    .clickable(onClick = onEditName)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = prefs.username.ifBlank { "You" },
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = stringResource(R.string.cd_edit_name),
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(17.dp)
                                )
                            }

                            Text(
                                text = if (isSignedIn) prefs.signedInEmail else stringResource(R.string.settings_guest_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.profile_photo_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textPending,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Financial Snapshot Card (replaces raw unstyled ledger block)
                    StaggeredEntrance(index = 1) {
                        HisabCard(padding = 18.dp, cornerRadius = 22.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(colors.card2),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AccountBalanceWallet,
                                            contentDescription = null,
                                            tint = colors.text,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = "Ledger snapshot",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = colors.text
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = colors.card2,
                                    border = BorderStroke(1.dp, colors.border)
                                ) {
                                    Text(
                                        text = "${prefs.currency.code} ${prefs.currency.symbol}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.textMuted,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ProfileStatTile(
                                    icon = Icons.Outlined.TrendingUp,
                                    iconColor = colors.green,
                                    label = "They owe you",
                                    value = formatInr(stats.owedToYou, hide),
                                    valueColor = colors.green,
                                    modifier = Modifier.weight(1f)
                                )
                                ProfileStatTile(
                                    icon = Icons.Outlined.TrendingDown,
                                    iconColor = colors.red,
                                    label = "You owe them",
                                    value = formatInr(stats.youOwe, hide),
                                    valueColor = colors.red,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ProfileStatTile(
                                    icon = Icons.Outlined.AccountBalanceWallet,
                                    iconColor = colors.amber,
                                    label = "Period spend",
                                    value = formatInr(stats.periodSpending, hide),
                                    valueColor = colors.text,
                                    modifier = Modifier.weight(1f)
                                )
                                ProfileStatTile(
                                    icon = Icons.Outlined.ReceiptLong,
                                    iconColor = colors.blue,
                                    label = "Active bills",
                                    value = "${stats.activeBills}",
                                    valueColor = colors.text,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            HorizontalDivider(color = colors.border, thickness = 1.dp)
                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Who owes you",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.text
                                )
                                if (stats.topDebtors.isNotEmpty()) {
                                    Text(
                                        text = "${stats.topDebtors.size} active",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textMuted
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            if (stats.topDebtors.isEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.card2)
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = colors.green,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "All square — no confirmed balances owed to you.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textMuted
                                    )
                                }
                            } else {
                                stats.topDebtors.forEachIndexed { idx, (person, amount) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        PersonAvatar(person = person, size = 34.dp, showVerifiedBadge = false)
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                text = person.name,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                color = colors.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (person.verified) VerifiedTick()
                                        }
                                        Text(
                                            text = formatInr(amount, hide),
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = colors.green
                                        )
                                    }
                                    if (idx < stats.topDebtors.lastIndex) {
                                        HorizontalDivider(color = colors.border, thickness = 1.dp)
                                    }
                                }
                            }
                        }
                    }

                    // Unique ID + QR Share Card
                    StaggeredEntrance(index = 2) {
                        HisabCard(padding = 18.dp, cornerRadius = 22.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.profile_unique_id_label),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.textMuted
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = when {
                                            hasPublicId -> prefs.publicId
                                            isSignedIn -> "Syncing ID…"
                                            else -> "Sign in to get ID"
                                        },
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                            letterSpacing = 0.8.sp
                                        ),
                                        color = if (hasPublicId) colors.blue else colors.textMuted
                                    )
                                }
                                if (hasPublicId) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        IconButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(prefs.publicId))
                                                onCopied("Copied ID ${prefs.publicId}")
                                            },
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(colors.card2)
                                                .border(1.dp, colors.border, CircleShape)
                                                .testTag("profile_copy_id_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.ContentCopy,
                                                contentDescription = stringResource(R.string.profile_copy_id),
                                                tint = colors.text,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { showQr = !showQr },
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(if (showQr) colors.primaryButtonBg else colors.blueSoft)
                                                .border(
                                                    1.dp,
                                                    if (showQr) colors.primaryButtonBg else colors.blue.copy(alpha = 0.35f),
                                                    CircleShape
                                                )
                                                .testTag("profile_qr_toggle_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.QrCode2,
                                                contentDescription = stringResource(R.string.profile_show_qr),
                                                tint = if (showQr) colors.primaryButtonFg else colors.blue,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (isSignedIn) {
                                    stringResource(R.string.profile_unique_id_desc)
                                } else {
                                    stringResource(R.string.profile_guest_id_desc)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )

                            AnimatedVisibility(
                                visible = showQr && hasPublicId,
                                enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically() + fadeIn(tween(200)) + scaleIn(initialScale = 0.92f),
                                exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically() + fadeOut(tween(150)) + scaleOut(targetScale = 0.94f)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(22.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, colors.border),
                                        shadowElevation = 6.dp,
                                        modifier = Modifier.size(216.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(14.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val bmp = qrBitmap
                                            if (bmp != null) {
                                                Image(
                                                    bitmap = bmp,
                                                    contentDescription = stringResource(R.string.profile_qr_cd, prefs.publicId),
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    OutlinedButton(
                                        enabled = qrBitmap != null,
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(1.dp, colors.borderStrong),
                                        onClick = {
                                            runCatching {
                                                val directory = java.io.File(context.cacheDir, "shared_cards").apply { mkdirs() }
                                                val file = java.io.File.createTempFile("profile-", ".png", directory)
                                                file.outputStream().use {
                                                    check(qrBitmap!!.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it))
                                                }
                                                val uri = androidx.core.content.FileProvider.getUriForFile(
                                                    context,
                                                    "${context.packageName}.fileprovider",
                                                    file
                                                )
                                                val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                                    type = "image/png"
                                                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                                    clipData = android.content.ClipData.newRawUri("Profile QR", uri)
                                                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(android.content.Intent.createChooser(share, "Share profile QR"))
                                            }.onFailure { onCopied("Could not share profile QR") }
                                        },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Share,
                                            contentDescription = null,
                                            tint = colors.text,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Share QR", color = colors.text)
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(R.string.profile_qr_hint, prefs.publicId),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textMuted,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            if (isSignedIn) {
                                Button(
                                    onClick = onOpenCloudSocial,
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.primaryButtonBg,
                                        contentColor = colors.primaryButtonFg
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("profile_open_cloud_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CloudSync,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.profile_connect_btn),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            } else {
                                Button(
                                    onClick = onOpenAuth,
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.primaryButtonBg,
                                        contentColor = colors.primaryButtonFg
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("profile_sign_in_btn")
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_sign_in_email),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                    }

                    // Secondary Change Photo Action
                    StaggeredEntrance(index = 3) {
                        OutlinedButton(
                            onClick = onEditAvatar,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, colors.borderStrong),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("profile_change_photo_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = null,
                                tint = colors.text,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.profile_change_photo),
                                color = colors.text,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }

        // Animated expand popup when tapping the circular profile picture
        AnimatedVisibility(
            visible = photoExpanded,
            enter = fadeIn(tween(if (reducedMotion) 0 else 200)),
            exit = fadeOut(tween(if (reducedMotion) 0 else 160))
        ) {
            val savedBitmap = remember(prefs.avatarPhotoPath) {
                AvatarStorage.loadBitmap(prefs.avatarPhotoPath)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.88f))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { photoExpanded = false }
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                IconButton(
                    onClick = { photoExpanded = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .testTag("profile_photo_popup_close")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = Color.White
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = expandedPhotoScale
                            scaleY = expandedPhotoScale
                        }
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) {}
                ) {
                    if (savedBitmap != null) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(2.dp, Color.White.copy(alpha = 0.28f)),
                            color = colors.card,
                            modifier = Modifier
                                .widthIn(max = 300.dp)
                                .fillMaxWidth(0.78f)
                                .aspectRatio(3.5f / 4.5f)
                        ) {
                            Image(
                                bitmap = savedBitmap,
                                contentDescription = prefs.username,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(240.dp)
                                .clip(CircleShape)
                                .border(3.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            ProfileAvatar(
                                name = prefs.username.ifBlank { "You" },
                                avatarPreset = prefs.avatarPreset,
                                avatarPhotoPath = prefs.avatarPhotoPath,
                                avatarUrl = prefs.avatarUrl,
                                size = 234.dp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))
                    Button(
                        onClick = {
                            photoExpanded = false
                            onEditAvatar()
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoCamera,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.profile_change_photo),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

private data class ProfileLedgerSummary(
    val periodSpending: Double,
    val owedToYou: Double,
    val youOwe: Double,
    val activeBills: Int,
    val topDebtors: List<Pair<com.example.data.PersonEntity, Double>>
)

@Composable
private fun ProfileStatTile(
    icon: ImageVector,
    iconColor: Color,
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.card2,
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun generateQrBitmap(content: String, sizePx: Int): ImageBitmap? {
    if (content.isBlank()) return null
    return runCatching {
        val hints = mapOf(
            EncodeHintType.MARGIN to 4,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (matrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE
            }
        }
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }.asImageBitmap()
    }.getOrNull()
}
