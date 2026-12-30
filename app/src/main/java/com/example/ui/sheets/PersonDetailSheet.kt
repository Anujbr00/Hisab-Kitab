package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DebtEntity
import com.example.data.PersonEntity
import com.example.data.computePersonStats
import com.example.data.formatInr
import com.example.data.minorUnits
import com.example.ui.components.HisabCard
import com.example.ui.components.PersonAvatar
import com.example.ui.components.VerifiedTick
import com.example.ui.components.pressClickable
import com.example.ui.theme.HisabTheme
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PersonDetailSheet(
    person: PersonEntity,
    debts: List<DebtEntity>,
    connections: List<com.example.data.CloudConnection>,
    agreedMinor: Long?,
    onLink: (com.example.data.CloudConnection) -> Unit,
    onShare: (DebtEntity) -> Unit,
    linked: Boolean,
    hideAmounts: Boolean,
    sharedEntryIds: Set<String> = emptySet(),
    onClose: () -> Unit,
    onAvatarClick: () -> Unit,
    onDeletePerson: () -> Unit,
    onVerifyDebt: (String) -> Unit,
    onEditDebt: (DebtEntity) -> Unit = {},
    onDeleteDebt: (String) -> Unit,
    onGuardedEditMessage: () -> Unit = {},
    onRecordReturn: () -> Unit,
    onAddEntry: () -> Unit,
    onRemind: () -> Unit = {}
) {
    BackHandler(onBack = onClose)
    val colors = HisabTheme.colors
    val haptics = LocalHapticFeedback.current
    var menuDebtId by remember { mutableStateOf<String?>(null) }
    var pendingDeleteDebt by remember { mutableStateOf<DebtEntity?>(null) }
    val personDebts = debts
        .filter { it.personId == person.id }
        .sortedBy { it.date + it.id }
    val stats = computePersonStats(person.id, debts)
    val confirmedMinor = minorUnits(stats.confirmed)
    val hasUnconfirmed = personDebts.any {
        it.verifiedStatus == "pending" && (it.dir == "they_owe" || it.dir == "i_returned")
    }
    val canRemind = stats.confirmed > 0L || hasUnconfirmed

    pendingDeleteDebt?.let { target ->
        com.example.ui.components.AppConfirmDialog(
            title = stringResource(R.string.person_entry_delete_title),
            message = stringResource(R.string.person_entry_delete_message),
            confirmText = stringResource(R.string.action_delete),
            dismissText = stringResource(R.string.action_cancel),
            destructive = true,
            onConfirm = {
                pendingDeleteDebt = null
                onDeleteDebt(target.id)
            },
            onDismiss = { pendingDeleteDebt = null }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.elevated)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.card)
                    .border(1.dp, colors.border, CircleShape)
                    .testTag("pd_close")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.action_back),
                    tint = colors.text
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .testTag("pd_avatar_button")
                    .pressClickable(pressedScale = 0.96f, onClick = onAvatarClick)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                PersonAvatar(
                    person = person,
                    size = 42.dp,
                    showVerifiedBadge = person.verified,
                    showEditBadge = !person.verified
                )
                Spacer(modifier = Modifier.padding(horizontal = 5.dp))
                Column(horizontalAlignment = Alignment.Start) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = person.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.text
                        )
                        if (person.verified) VerifiedTick()
                    }
                    Text(
                        text = if (person.verified) "Verified · app profile" else "Tap avatar to edit",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
            }

            com.example.ui.components.HisabMenuButton(
                icon = Icons.Filled.MoreVert,
                contentDescription = "Person options",
                title = person.name,
                anchorTestTag = "pd_menu_btn",
                items = buildList {
                    if (!person.verified) {
                        add(
                            com.example.ui.components.HisabMenuItemData(
                                label = "Edit avatar",
                                icon = Icons.Outlined.Edit,
                                testTag = "pd_menu_avatar",
                                onClick = onAvatarClick
                            )
                        )
                    }
                    if (canRemind) {
                        add(
                            com.example.ui.components.HisabMenuItemData(
                                label = if (person.verified) "Send reminder" else "Share reminder card",
                                icon = Icons.Outlined.NotificationsActive,
                                testTag = "pd_menu_remind",
                                onClick = onRemind
                            )
                        )
                    }
                    add(
                        com.example.ui.components.HisabMenuItemData(
                            label = stringResource(R.string.action_delete),
                            icon = Icons.Outlined.DeleteOutline,
                            destructive = true,
                            testTag = "pd_delete_person",
                            onClick = onDeletePerson
                        )
                    )
                }
            )
        }
        HorizontalDivider(color = colors.border, thickness = 1.dp)

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                if (agreedMinor != null) Text("Mutually confirmed  ${formatInr(agreedMinor / 100.0, hideAmounts)}")
                if (!linked && connections.isNotEmpty()) {
                    var candidate by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<com.example.data.CloudConnection?>(null) }
                    val contacts = connections.filter { it.status == "accepted" && it.publicId.isNotBlank() }
                    com.example.ui.components.HisabDropdown("Link existing account", contacts.map { "${it.displayName} · ${it.publicId}" },
                        null, { label -> candidate = contacts.first { "${it.displayName} · ${it.publicId}" == label } })
                    candidate?.let { c ->
                        com.example.ui.components.AppConfirmDialog(
                            title = "Link ${person.name}?",
                            message = "${c.displayName} · ${c.publicId}. No entries will be shared automatically.",
                            confirmText = "Link account",
                            onConfirm = {
                                onLink(c)
                                candidate = null
                            },
                            onDismiss = { candidate = null }
                        )
                    }
                }
                HisabCard(padding = 16.dp, cornerRadius = 20.dp) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.person_remaining_balance),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textMuted
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val balColor = when {
                            confirmedMinor > 0L -> colors.green
                            confirmedMinor < 0L -> colors.red
                            else -> colors.text
                        }
                        Text(
                            text = formatInr(abs(stats.confirmed), hideAmounts),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 25.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = balColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("pd_balance_text")
                        )
                        if (minorUnits(stats.pending) != 0L) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pd_pending_row"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.home_pending),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textMuted,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = formatInr(stats.pending, hideAmounts, showSign = true),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colors.textMuted,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("pd_pending_text")
                                )
                            }
                        }
                    }
                    if (linked) connections.firstOrNull { it.publicId == person.publicId }?.lastReminder?.let {
                        Text("Last reminder · ${it.label}", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                    }
                    if (canRemind) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = colors.border, thickness = 1.dp)
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (person.verified) colors.blueSoft else colors.card2,
                            border = BorderStroke(
                                1.dp,
                                if (person.verified) colors.blue.copy(alpha = 0.35f) else colors.borderStrong
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .testTag("pd_remind_button")
                                .pressClickable(pressedScale = 0.97f, onClick = onRemind)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                            ) {
                                Icon(
                                    imageVector = if (person.verified) Icons.Outlined.NotificationsActive else Icons.Outlined.Share,
                                    contentDescription = null,
                                    tint = if (person.verified) colors.blue else colors.text,
                                    modifier = Modifier.padding(end = 2.dp)
                                )
                                Text(
                                    text = if (linked) "Send reminder" else stringResource(R.string.reminder_btn_share_card),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (person.verified) colors.blue else colors.text
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            if (personDebts.isEmpty()) {
                item {
                    Text(
                        text = "No entries with ${person.name} yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
            } else {
                items(personDebts, key = { it.id }) { debt ->
                    val isGave = debt.dir == "they_owe" || debt.dir == "i_returned"
                    val isPending = debt.verifiedStatus == "pending"
                    val isGuarded = debt.id.startsWith("group/") ||
                        debt.sharedPaymentId.isNotBlank() ||
                        debt.id in sharedEntryIds

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = if (isGave) Alignment.CenterEnd else Alignment.CenterStart
                    ) {
                        Box {
                        val bubbleShape = RoundedCornerShape(
                            topStart = 16.dp,
                            topEnd = 16.dp,
                            bottomStart = if (isGave) 16.dp else 4.dp,
                            bottomEnd = if (isGave) 4.dp else 16.dp
                        )
                        Surface(
                            shape = bubbleShape,
                            color = if (isGave) colors.card else colors.card2,
                            border = BorderStroke(
                                width = if (isPending) 1.5.dp else 1.dp,
                                color = if (isPending) colors.textPending else colors.border
                            ),
                            modifier = Modifier
                                .widthIn(max = 290.dp)
                                .clip(bubbleShape)
                                .testTag("debt_entry_${debt.id}")
                                .combinedClickable(
                                    onClick = { menuDebtId = debt.id },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        menuDebtId = debt.id
                                    }
                                )
                        ) {
                            Column(modifier = Modifier.padding(13.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = formatInr(debt.amount, hideAmounts),
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (isPending) colors.textPending else colors.text,
                                        modifier = Modifier.weight(1f)
                                    )
                                    com.example.ui.components.EntryMoreButton(
                                        entryLabel = debt.note.ifBlank { formatInr(debt.amount, hideAmounts) },
                                        onClick = { menuDebtId = debt.id }
                                    )
                                }
                                Text(
                                    text = debt.note.ifBlank { stringResource(if (isGave) R.string.person_debt_you_gave else R.string.person_debt_you_got) },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.text
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${com.example.data.formatDisplayDate(debt.date)} · ${debt.method} · ${stringResource(if (isPending) R.string.person_debt_pending_verification else R.string.person_debt_recorded)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                                val alreadyShared = debt.sharedPaymentId.isNotBlank() || debt.id in sharedEntryIds
                                if (linked && !alreadyShared) {
                                    androidx.compose.material3.TextButton(onClick = { onShare(debt) }) {
                                        Text(stringResource(R.string.person_debt_share))
                                    }
                                }
                                if (debt.paymentCurrency.isNotBlank()) Text(stringResource(R.string.person_debt_paid_fmt, debt.paymentCurrency, debt.paymentAmount.toString()))
                                if (isPending) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = colors.primaryButtonBg,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(999.dp))
                                                .testTag("verify_debt_${debt.id}")
                                                .clickable { onVerifyDebt(debt.id) }
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.person_debt_verify),
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = colors.primaryButtonFg
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = colors.redSoft,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(999.dp))
                                                .testTag("remove_debt_${debt.id}")
                                                .clickable { onDeleteDebt(debt.id) }
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.person_debt_remove),
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = colors.red
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        DropdownMenu(
                            expanded = menuDebtId == debt.id,
                            onDismissRequest = { menuDebtId = null },
                            containerColor = colors.elevated,
                            shape = RoundedCornerShape(16.dp),
                            tonalElevation = 8.dp
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.person_entry_edit), color = colors.text) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = null,
                                        tint = colors.text
                                    )
                                },
                                modifier = Modifier.testTag("debt_menu_edit_${debt.id}"),
                                onClick = {
                                    menuDebtId = null
                                    if (isGuarded) onGuardedEditMessage() else onEditDebt(debt)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_delete), color = colors.red) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = null,
                                        tint = colors.red
                                    )
                                },
                                modifier = Modifier.testTag("debt_menu_delete_${debt.id}"),
                                onClick = {
                                    menuDebtId = null
                                    if (isGuarded) onGuardedEditMessage() else pendingDeleteDebt = debt
                                }
                            )
                        }
                        }
                    }
                }
            }
        }

        // Sticky Footer
        Surface(color = colors.card, border = BorderStroke(1.dp, colors.border)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onRecordReturn,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.card2,
                        contentColor = colors.text
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pd_record_return")
                ) {
                    Text("Record return", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = onAddEntry,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primaryButtonBg,
                        contentColor = colors.primaryButtonFg
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pd_add_entry")
                ) {
                    Text("Add entry", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
