package com.example.ui.sheets

import com.example.data.schedule
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BillsTab
import com.example.data.CloudConnection
import com.example.data.CloudInboxItem
import com.example.data.daysUntilIso
import com.example.data.formatDueLabel
import com.example.data.formatInr
import com.example.ui.components.SegmentedControl
import com.example.ui.theme.HisabTheme
import com.example.viewmodel.HisabUiState
import com.example.viewmodel.HisabViewModel

data class AppNotificationEntry(
    val id: String,
    val dismissKey: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val badgeColor: Color,
    val badgeBg: Color,
    val icon: ImageVector,
    val isUnread: Boolean,
    val action: NotificationAction
)

sealed interface NotificationAction {
    data object OpenSpending : NotificationAction
    data class OpenGroup(val id: String) : NotificationAction
    data object OpenCloud : NotificationAction
    data class OpenBills(val tab: BillsTab) : NotificationAction
    data class OpenPerson(val personId: String) : NotificationAction
}

/** Counts all active, non-dismissed notifications (cloud items, requests, due bills, pending debts). */
fun countActiveNotifications(
    state: HisabUiState,
    socialState: HisabViewModel.CloudSocialState
): Int {
    val dismissed = state.prefs.dismissedNotificationIds
    val cloudInboxUnread = socialState.inboxItems.count {
        it.state == "new" && "alert:inbox_${it.id}" !in dismissed
    }
    val incomingReqs = socialState.connections.count {
        it.status == "pending" && it.direction == "incoming" && "alert:req_${it.id}" !in dismissed
    }
    val dueSubs = state.subscriptions.count { sub ->
        !sub.paused &&
            (daysUntilIso(sub.nextDue)?.let { it <= 7 } == true) &&
            "alert:sub_${sub.id}_${sub.nextDue}" !in dismissed
    }
    val dueEmis = state.loans.count { loan ->
        val next = loan.schedule()
            .rows.getOrNull(loan.paidCount)
        next != null &&
            (daysUntilIso(next.date)?.let { it <= 7 } == true) &&
            "alert:emi_${loan.id}_${next.index}" !in dismissed
    }
    val pendingDebts = state.debts.count {
        it.verifiedStatus == "pending" && "alert:debt_${it.id}" !in dismissed
    }
    return cloudInboxUnread + incomingReqs + dueSubs + dueEmis + pendingDebts
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsSheet(
    state: HisabUiState,
    socialState: HisabViewModel.CloudSocialState,
    onDismiss: () -> Unit,
    onAction: (NotificationAction) -> Unit,
    onClear: (Set<String>) -> Unit = {}
) {
    val colors = HisabTheme.colors
    val hide = state.prefs.hideAmounts
    val dismissed = state.prefs.dismissedNotificationIds

    val badgeRequest = stringResource(R.string.notif_badge_request)
    val badgeNew = stringResource(R.string.notif_badge_new)
    val badgeOverdue = stringResource(R.string.notif_badge_overdue)
    val badgeToday = stringResource(R.string.notif_badge_today)
    val badgeDueSoon = stringResource(R.string.notif_badge_due_soon)
    val badgeEmi = stringResource(R.string.notif_badge_emi)
    val badgePending = stringResource(R.string.notif_badge_pending)
    val badgeLedger = stringResource(R.string.notif_badge_ledger)
    val badgeExpense = stringResource(R.string.notif_badge_expense)
    val badgeGroup = stringResource(R.string.notif_badge_group)

    val alertItems = buildList {
        // Incoming friend requests
        socialState.connections
            .filter { it.status == "pending" && it.direction == "incoming" }
            .filter { "alert:req_${it.id}" !in dismissed }
            .forEach { conn: CloudConnection ->
                add(
                    AppNotificationEntry(
                        id = "req_${conn.id}",
                        dismissKey = "alert:req_${conn.id}",
                        title = "${conn.displayName.ifBlank { conn.publicId }} wants to connect",
                        subtitle = conn.publicId.ifBlank { "Tap to accept or decline" },
                        badge = badgeRequest,
                        badgeColor = colors.blue,
                        badgeBg = colors.blueSoft,
                        icon = Icons.Outlined.PersonAddAlt,
                        isUnread = true,
                        action = NotificationAction.OpenCloud
                    )
                )
            }

        // Unread cloud inbox items (matches countActiveNotifications)
        socialState.inboxItems
            .filter { it.state == "new" }
            .filter { "alert:inbox_${it.id}" !in dismissed }
            .forEach { item: CloudInboxItem ->
                add(
                    AppNotificationEntry(
                        id = "inbox_${item.id}",
                        dismissKey = "alert:inbox_${item.id}",
                        title = item.title.ifBlank { "Cloud update" },
                        subtitle = if (hide) "Private update" else item.subtitle.ifBlank { "${item.currencyCode} ${item.amountMinor / 100.0}" },
                        badge = badgeNew,
                        badgeColor = colors.blue,
                        badgeBg = colors.blueSoft,
                        icon = Icons.Outlined.CloudDone,
                        isUnread = true,
                        action = NotificationAction.OpenCloud
                    )
                )
            }

        // Upcoming or overdue subscriptions (within 7 days)
        state.subscriptions
            .filter { !it.paused }
            .filter { "alert:sub_${it.id}_${it.nextDue}" !in dismissed }
            .mapNotNull { sub ->
                val days = daysUntilIso(sub.nextDue) ?: return@mapNotNull null
                if (days > 7) return@mapNotNull null
                Triple(sub, days, formatDueLabel(sub.nextDue))
            }
            .sortedBy { it.second }
            .forEach { (sub, days, dueText) ->
                val urgent = days <= 1
                add(
                    AppNotificationEntry(
                        id = "sub_${sub.id}",
                        dismissKey = "alert:sub_${sub.id}_${sub.nextDue}",
                        title = "${sub.name} · ${formatInr(sub.amount, hide)}",
                        subtitle = dueText,
                        badge = when {
                            days < 0 -> badgeOverdue
                            days == 0 -> badgeToday
                            else -> badgeDueSoon
                        },
                        badgeColor = if (urgent) colors.red else colors.amber,
                        badgeBg = if (urgent) colors.redSoft else colors.amber.copy(alpha = 0.14f),
                        icon = Icons.Outlined.ReceiptLong,
                        isUnread = urgent,
                        action = NotificationAction.OpenBills(BillsTab.SUBS)
                    )
                )
            }

        // Upcoming or overdue EMIs (within 7 days)
        state.loans
            .mapNotNull { loan ->
                val row = loan.schedule().rows.getOrNull(loan.paidCount) ?: return@mapNotNull null
                if ("alert:emi_${loan.id}_${row.index}" in dismissed) return@mapNotNull null
                val days = daysUntilIso(row.date) ?: return@mapNotNull null
                if (days > 7) return@mapNotNull null
                Triple(loan, row, days)
            }
            .sortedBy { it.third }
            .forEach { (loan, row, days) ->
                val urgent = days <= 1
                add(
                    AppNotificationEntry(
                        id = "emi_${loan.id}",
                        dismissKey = "alert:emi_${loan.id}_${row.index}",
                        title = "${loan.name} EMI #${row.index} · ${formatInr(row.emi.toDouble(), hide)}",
                        subtitle = formatDueLabel(row.date),
                        badge = when {
                            days < 0 -> badgeOverdue
                            days == 0 -> badgeToday
                            else -> badgeEmi
                        },
                        badgeColor = if (urgent) colors.red else colors.amber,
                        badgeBg = if (urgent) colors.redSoft else colors.amber.copy(alpha = 0.14f),
                        icon = Icons.Outlined.Schedule,
                        isUnread = urgent,
                        action = NotificationAction.OpenBills(BillsTab.EMIS)
                    )
                )
            }

        // Pending unconfirmed person debts ONLY (matches countActiveNotifications)
        val personMap = state.people.associateBy { it.id }
        state.debts
            .filter { it.verifiedStatus == "pending" }
            .filter { "alert:debt_${it.id}" !in dismissed }
            .forEach { debt ->
                val pName = personMap[debt.personId]?.name ?: "Someone"
                add(
                    AppNotificationEntry(
                        id = "debt_${debt.id}",
                        dismissKey = "alert:debt_${debt.id}",
                        title = "$pName · ${formatInr(debt.amount, hide)}",
                        subtitle = listOf(debt.date, debt.note).filter { it.isNotBlank() }.joinToString(" · "),
                        badge = badgePending,
                        badgeColor = colors.amber,
                        badgeBg = colors.amber.copy(alpha = 0.14f),
                        icon = Icons.Outlined.NotificationsNone,
                        isUnread = true,
                        action = NotificationAction.OpenPerson(debt.personId)
                    )
                )
            }
    }

    val activityItems = buildList {
        socialState.inboxItems
            .filter { it.state != "new" }
            .filter { "activity:inbox_${it.id}" !in dismissed }
            .forEach { item: CloudInboxItem ->
                add(
                    AppNotificationEntry(
                        id = "inbox_${item.id}",
                        dismissKey = "activity:inbox_${item.id}",
                        title = item.title.ifBlank { "Cloud update" },
                        subtitle = if (hide) "Private update" else item.subtitle.ifBlank { "${item.currencyCode} ${item.amountMinor / 100.0}" },
                        badge = item.subjectStatus.replaceFirstChar { it.uppercase() },
                        badgeColor = colors.textMuted,
                        badgeBg = colors.card2,
                        icon = Icons.Outlined.CloudDone,
                        isUnread = false,
                        action = NotificationAction.OpenCloud
                    )
                )
            }

        val personMap = state.people.associateBy { it.id }
        state.debts
            .filter { it.verifiedStatus != "pending" }
            .filter { "activity:debt_${it.id}" !in dismissed }
            .sortedByDescending { it.createdAt }
            .take(30)
            .forEach { debt ->
                val pName = personMap[debt.personId]?.name ?: "Someone"
                add(
                    AppNotificationEntry(
                        id = "debt_${debt.id}",
                        dismissKey = "activity:debt_${debt.id}",
                        title = "$pName · ${formatInr(debt.amount, hide)}",
                        subtitle = listOf(debt.date, debt.note).filter { it.isNotBlank() }.joinToString(" · "),
                        badge = badgeLedger,
                        badgeColor = colors.textMuted,
                        badgeBg = colors.card2,
                        icon = Icons.Outlined.NotificationsNone,
                        isUnread = false,
                        action = NotificationAction.OpenPerson(debt.personId)
                    )
                )
            }
        state.expenses
            .filter { "activity:expense_${it.id}" !in dismissed }
            .sortedByDescending { it.date }
            .take(30)
            .forEach { expense ->
                add(
                    AppNotificationEntry(
                        id = "expense_${expense.id}",
                        dismissKey = "activity:expense_${expense.id}",
                        title = expense.note.ifBlank { badgeExpense },
                        subtitle = "${expense.date} · ${formatInr(expense.amount, hide)}",
                        badge = badgeExpense,
                        badgeColor = colors.text,
                        badgeBg = colors.card2,
                        icon = Icons.Outlined.Schedule,
                        isUnread = false,
                        action = NotificationAction.OpenSpending
                    )
                )
            }
        state.groupItems
            .filter { "activity:group_${it.id}" !in dismissed }
            .sortedByDescending { it.createdAt }
            .take(30)
            .forEach { entry ->
                add(
                    AppNotificationEntry(
                        id = "group_${entry.id}",
                        dismissKey = "activity:group_${entry.id}",
                        title = entry.title,
                        subtitle = "${entry.dateLabel} · ${formatInr(entry.amount, hide)}",
                        badge = badgeGroup,
                        badgeColor = colors.text,
                        badgeBg = colors.card2,
                        icon = Icons.Outlined.Schedule,
                        isUnread = false,
                        action = NotificationAction.OpenGroup(entry.groupId)
                    )
                )
            }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val items = if (selectedTab == 0) alertItems else activityItems

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.elevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("notifications_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.notifications_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.text
                    )
                    if (alertItems.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colors.card2,
                            border = BorderStroke(1.dp, colors.border)
                        ) {
                            Text(
                                text = "${alertItems.size}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.text,
                                modifier = Modifier
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .testTag("notifications_alert_count")
                            )
                        }
                    }
                }
                if (items.isNotEmpty()) {
                    TextButton(
                        onClick = { onClear(items.map { it.dismissKey }.toSet()) },
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.textMuted),
                        modifier = Modifier.testTag("notifications_clear_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ClearAll,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.notifications_clear_all),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            SegmentedControl(
                options = listOf(
                    "${stringResource(R.string.notifications_tab_alerts)} (${alertItems.size})",
                    stringResource(R.string.notifications_tab_activity)
                ),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
                trackColor = colors.card2,
                trackBorder = BorderStroke(1.dp, colors.border),
                testTagPrefix = "notif_tab"
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (items.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(colors.card2)
                            .border(1.dp, colors.border, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsNone,
                            contentDescription = null,
                            tint = colors.textMuted,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Text(
                        text = stringResource(
                            if (selectedTab == 0) R.string.notifications_empty_title
                            else R.string.notifications_activity_empty_title
                        ),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.text
                    )
                    Text(
                        text = stringResource(
                            if (selectedTab == 0) R.string.notifications_empty_hint
                            else R.string.notifications_activity_empty_hint
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    items.forEachIndexed { idx, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .testTag("notif_item_${entry.id}")
                                .clickable {
                                    onDismiss()
                                    onAction(entry.action)
                                }
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(entry.badgeBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = entry.icon,
                                    contentDescription = null,
                                    tint = entry.badgeColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (entry.isUnread) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = colors.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = entry.subtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = entry.badgeBg
                            ) {
                                Text(
                                    text = entry.badge,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = entry.badgeColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (idx < items.lastIndex) {
                            HorizontalDivider(color = colors.border, thickness = 1.dp)
                        }
                    }
                }
            }
        }
    }
}
