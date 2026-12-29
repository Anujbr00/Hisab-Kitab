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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import com.example.data.computeEmiSchedule
import com.example.data.daysUntilIso
import com.example.data.formatDueLabel
import com.example.data.formatInr
import com.example.ui.theme.HisabTheme
import com.example.viewmodel.HisabUiState
import com.example.viewmodel.HisabViewModel

data class AppNotificationEntry(
    val id: String,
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

/** Counts all active notifications (unread cloud items, incoming requests, due bills, pending debts). */
fun countActiveNotifications(
    state: HisabUiState,
    socialState: HisabViewModel.CloudSocialState
): Int {
    val cloudInboxUnread = socialState.inboxItems.count { it.state == "new" }
    val incomingReqs = socialState.connections.count { it.status == "pending" && it.direction == "incoming" }
    val dueSubs = state.subscriptions.count { sub ->
        !sub.paused && (daysUntilIso(sub.nextDue)?.let { it <= 7 } == true)
    }
    val dueEmis = state.loans.count { loan ->
        val next = loan.schedule()
            .rows.getOrNull(loan.paidCount)
        next != null && (daysUntilIso(next.date)?.let { it <= 7 } == true)
    }
    val pendingDebts = state.debts.count { it.verifiedStatus == "pending" }
    return cloudInboxUnread + incomingReqs + dueSubs + dueEmis + pendingDebts
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsSheet(
    state: HisabUiState,
    socialState: HisabViewModel.CloudSocialState,
    onDismiss: () -> Unit,
    onAction: (NotificationAction) -> Unit
) {
    val colors = HisabTheme.colors
    val hide = state.prefs.hideAmounts

    val items = buildList {
        // Incoming friend requests
        socialState.connections
            .filter { it.status == "pending" && it.direction == "incoming" }
            .forEach { conn: CloudConnection ->
                add(
                    AppNotificationEntry(
                        id = "req_${conn.id}",
                        title = "${conn.displayName.ifBlank { conn.publicId }} wants to connect",
                        subtitle = conn.publicId.ifBlank { "Tap to accept or decline" },
                        badge = "Request",
                        badgeColor = colors.blue,
                        badgeBg = colors.blueSoft,
                        icon = Icons.Outlined.PersonAddAlt,
                        isUnread = true,
                        action = NotificationAction.OpenCloud
                    )
                )
            }

        // Cloud inbox items
        socialState.inboxItems.forEach { item: CloudInboxItem ->
            val unread = item.state == "new"
            add(
                AppNotificationEntry(
                    id = "inbox_${item.id}",
                    title = item.title.ifBlank { "Cloud update" },
                    subtitle = if (hide) "Private update" else item.subtitle.ifBlank { "${item.currencyCode} ${item.amountMinor / 100.0}" },
                    badge = if (unread) "New" else item.subjectStatus.replaceFirstChar { it.uppercase() },
                    badgeColor = if (unread) colors.blue else colors.textMuted,
                    badgeBg = if (unread) colors.blueSoft else colors.card2,
                    icon = Icons.Outlined.CloudDone,
                    isUnread = unread,
                    action = NotificationAction.OpenCloud
                )
            )
        }

        // Upcoming or overdue subscriptions (within 7 days)
        state.subscriptions
            .filter { !it.paused }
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
                        title = "${sub.name} · ${formatInr(sub.amount, hide)}",
                        subtitle = "Subscription · $dueText",
                        badge = if (days < 0) "Overdue" else if (days == 0) "Today" else "Due soon",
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
                val row = loan.schedule()
                    .rows.getOrNull(loan.paidCount) ?: return@mapNotNull null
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
                        title = "${loan.name} EMI #${row.index} · ${formatInr(row.emi.toDouble(), hide)}",
                        subtitle = formatDueLabel(row.date),
                        badge = if (days < 0) "Overdue" else if (days == 0) "Today" else "EMI",
                        badgeColor = if (urgent) colors.red else colors.amber,
                        badgeBg = if (urgent) colors.redSoft else colors.amber.copy(alpha = 0.14f),
                        icon = Icons.Outlined.Schedule,
                        isUnread = urgent,
                        action = NotificationAction.OpenBills(BillsTab.EMIS)
                    )
                )
            }

        // Pending unconfirmed person debts
        val personMap = state.people.associateBy { it.id }
        state.debts
            .forEach { debt ->
                val person = personMap[debt.personId]
                val pName = person?.name ?: "Someone"
                add(
                    AppNotificationEntry(
                        id = "debt_${debt.id}",
                        title = "$pName · ${formatInr(debt.amount, hide)}",
                        subtitle = listOf(debt.date, debt.note).filter { it.isNotBlank() }.joinToString(" · "),
                        badge = if (debt.verifiedStatus == "pending") "Pending" else "Ledger",
                        badgeColor = colors.amber,
                        badgeBg = colors.amber.copy(alpha = 0.14f),
                        icon = Icons.Outlined.NotificationsNone,
                        isUnread = debt.verifiedStatus == "pending",
                        action = NotificationAction.OpenPerson(debt.personId)
                    )
                )
            }
        state.expenses.forEach { expense ->
            add(AppNotificationEntry("expense_${expense.id}", expense.note.ifBlank { "Expense" },
                "${expense.date} · ${formatInr(expense.amount, hide)}", "Expense", colors.text,
                colors.card2, Icons.Outlined.Schedule, false, NotificationAction.OpenSpending))
        }
        state.groupItems.forEach { entry ->
            add(AppNotificationEntry("group_${entry.id}", entry.title,
                "${entry.dateLabel} · ${formatInr(entry.amount, hide)}", "Group", colors.text,
                colors.card2, Icons.Outlined.Schedule, false, NotificationAction.OpenGroup(entry.groupId)))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.elevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("notifications_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.notifications_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.text
                )
                if (items.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.card2,
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Text(
                            text = "${items.size}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.text,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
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
                        text = stringResource(R.string.notifications_empty_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.text
                    )
                    Text(
                        text = stringResource(R.string.notifications_empty_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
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
