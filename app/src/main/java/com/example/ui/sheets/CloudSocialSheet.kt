package com.example.ui.sheets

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.ui.components.SegmentedControl
import com.example.ui.components.ConnectionMotion
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.data.CloudConnection
import com.example.data.formatDisplayDate
import com.example.data.formatInr
import com.example.ui.components.HisabCard
import com.example.ui.components.HisabLabeledField
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.testTag
import com.example.ui.components.LocalReducedMotion
import com.example.ui.theme.HisabTheme
import com.example.viewmodel.HisabViewModel

@Composable
fun CloudSocialSheet(
    publicId: String,
    socialState: HisabViewModel.CloudSocialState,
    onClose: () -> Unit,
    onRefresh: () -> Unit,
    onLookup: (String) -> Unit,
    onClearLookup: () -> Unit,
    onSendRequest: (String) -> Unit,
    onRespondConnection: (connectionId: String, action: String) -> Unit,
    onSendSharedDebt: (counterpartyUserId: String, iAmCreditor: Boolean, amount: Double, note: String) -> Unit,
    onRespondSharedDebt: (debtId: String, action: String, reasonCode: String, note: String) -> Unit,
    onSendSharedSettlement: (counterpartyUserId: String, iAmPayer: Boolean, amount: Double, note: String) -> Unit,
    ledger: com.example.viewmodel.HisabUiState,
    account: String,
    onMatch: (com.example.data.CloudSettlement, com.example.data.PersonEntity, String?) -> Unit,
    onRespondSharedSettlement: (settlementId: String, action: String, reasonCode: String, note: String) -> Unit,
    onOpenInboxItem: (String) -> Unit
) {
    BackHandler(onBack = onClose)
    val colors = HisabTheme.colors
    var tabIndex by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var sendTarget by remember { mutableStateOf<CloudConnection?>(null) }
    var sendIsSettlement by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.card)
                            .border(1.dp, colors.border, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Back",
                            tint = colors.text
                        )
                    }
                    Column {
                        Text(
                            text = "Cloud Ledger",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.text
                        )
                        if (publicId.isNotBlank()) {
                            Text(
                                text = "Your ID: $publicId",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.blue
                            )
                        }
                    }
                }
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Refresh",
                        tint = colors.textMuted
                    )
                }
            }

            val tabLabels = listOf("Inbox (${socialState.inboxItems.count { it.state == "new" }})", "Connections", "Shared")
            val tabIcons = listOf(Icons.Outlined.Inbox, Icons.Outlined.Group, Icons.Outlined.ReceiptLong)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp).selectableGroup()
                    .background(colors.card2, CircleShape).padding(4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabLabels.forEachIndexed { index, label ->
                    val selected = index == tabIndex
                    val tint = if (selected) colors.primaryButtonFg else colors.textMuted
                    Row(
                        Modifier.clip(CircleShape)
                            .background(if (selected) colors.primaryButtonBg else colors.card2)
                            .testTag("cloud_social_tab_$index")
                            .selectable(selected, role = Role.Tab) { tabIndex = index }
                            .then(if (LocalReducedMotion.current) Modifier else Modifier.animateContentSize())
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(tabIcons[index], if (selected) null else label, tint = tint, modifier = Modifier.size(22.dp))
                        if (selected) Text(label, color = tint, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = colors.border)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (tabIndex) {
                    0 -> {
                        if (socialState.inboxItems.isEmpty() && socialState.busy) {
                            item { SocialSkeleton() }
                        } else if (socialState.inboxItems.isEmpty()) {
                            item {
                                Text(
                                    text = "No paper-plane inbox items yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textMuted
                                )
                            }
                        } else {
                            items(socialState.inboxItems, key = { it.id }) { item ->
                                HisabCard(
                                    modifier = Modifier.clickable {
                                        if (item.state == "new") onOpenInboxItem(item.id)
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.text
                                            )
                                            if (item.subtitle.isNotBlank()) {
                                                Text(
                                                    text = item.subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.textMuted
                                                )
                                            }
                                            Text(
                                                text = if (item.state == "new") "New · Tap to mark opened" else "Opened",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (item.state == "new") colors.blue else colors.textMuted
                                            )
                                        }
                                        if (item.amountMinor > 0) {
                                            Text(
                                                text = "${item.currencyCode} ${item.amountMinor / 100.0}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = colors.text
                                            )
                                        }
                                    }
                                    if (item.itemType == "debt" && item.subjectStatus == "pending" && item.subjectId.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    onOpenInboxItem(item.id)
                                                    onRespondSharedDebt(item.subjectId, "confirm", "other", "")
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = colors.green)
                                            ) { Text("Confirm") }
                                            OutlinedButton(
                                                onClick = {
                                                    onOpenInboxItem(item.id)
                                                    onRespondSharedDebt(item.subjectId, "dispute", "amount_incorrect", "")
                                                }
                                            ) { Text("Dispute") }
                                        }
                                    } else if (item.itemType == "settlement" && item.subjectStatus == "pending" && item.subjectId.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    onOpenInboxItem(item.id)
                                                    onRespondSharedSettlement(item.subjectId, "confirm", "other", "")
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = colors.green)
                                            ) { Text("Confirm") }
                                            OutlinedButton(
                                                onClick = {
                                                    onOpenInboxItem(item.id)
                                                    onRespondSharedSettlement(item.subjectId, "dispute", "amount_incorrect", "")
                                                }
                                            ) { Text("Dispute") }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        item {
                            HisabCard {
                                Text(
                                    text = "Connect by HK-ID or Email",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.text
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                HisabLabeledField(
                                    label = "HK-7X4M9P or email",
                                    value = searchQuery,
                                    onValueChange = {
                                        searchQuery = it
                                        onClearLookup()
                                    },
                                    placeholder = "HK-7X4M9P",
                                    inputTestTag = "cloud_lookup_input"
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onLookup(searchQuery) },
                                        enabled = !socialState.busy && !socialState.lookingUp && searchQuery.isNotBlank(),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.primaryButtonBg,
                                            contentColor = colors.primaryButtonFg
                                        )
                                    ) { Text("Lookup") }
                                    if (socialState.lookupResult != null && socialState.lookupQuery == searchQuery.trim()) {
                                        Button(
                                            onClick = { onSendRequest(socialState.lookupQuery) },
                                            enabled = !socialState.busy && socialState.lookupResult.userId != account,
                                            colors = ButtonDefaults.buttonColors(containerColor = colors.blue)
                                        ) { Text("Send Request") }
                                    }
                                }
                                socialState.lookupResult?.takeIf { socialState.lookupQuery == searchQuery.trim() }?.let { user ->
                                    Spacer(modifier = Modifier.height(8.dp))
                                    ConnectionMotion(user.userId, Modifier.size(46.dp).clip(CircleShape))
                                    Text(
                                        text = "${user.displayName} (${user.publicId})",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.green
                                    )
                                }
                                socialState.lookupError?.let { err ->
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(text = err, style = MaterialTheme.typography.bodySmall, color = colors.red)
                                }
                            }
                        }

                        items(socialState.connections, key = { it.id }) { conn ->
                            HisabCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = conn.displayName.ifBlank { conn.publicId },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.text
                                        )
                                        Text(
                                            text = "${conn.publicId} · ${conn.status}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textMuted
                                        )
                                    }
                                    if (conn.status == "accepted") {
                                        var actionsOpen by remember(conn.id) { mutableStateOf(false) }
                                        Box {
                                            IconButton(onClick = { actionsOpen = true }) {
                                                Icon(Icons.Outlined.MoreVert, stringResource(R.string.contact_actions, conn.displayName.ifBlank { conn.publicId }))
                                            }
                                            DropdownMenu(
                                                expanded = actionsOpen,
                                                onDismissRequest = { actionsOpen = false },
                                                containerColor = colors.elevated,
                                                border = BorderStroke(1.dp, colors.borderStrong),
                                                shape = RoundedCornerShape(18.dp),
                                                shadowElevation = 12.dp
                                            ) {
                                                listOf(R.string.add_shared_debt to false, R.string.record_settlement to true).forEach { (label, settlement) ->
                                                    DropdownMenuItem(
                                                        text = { Text(stringResource(label), color = colors.text) },
                                                        onClick = {
                                                            actionsOpen = false
                                                            sendIsSettlement = settlement
                                                            sendTarget = conn
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (conn.status == "pending" && conn.direction == "incoming") {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onRespondConnection(conn.id, "accept") },
                                            colors = ButtonDefaults.buttonColors(containerColor = colors.green)
                                        ) { Text("Accept") }
                                        OutlinedButton(
                                            onClick = { onRespondConnection(conn.id, "reject") }
                                        ) { Text("Reject") }
                                        TextButton(
                                            onClick = { onRespondConnection(conn.id, "block") }
                                        ) { Text("Block", color = colors.red) }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        if (socialState.sharedDebts.isEmpty() && socialState.sharedSettlements.isEmpty()) {
                            item {
                                Text(
                                    text = "No shared debts or settlements yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textMuted
                                )
                            }
                        }
                        items(socialState.sharedDebts, key = { "d_${it.id}" }) { debt ->
                            HisabCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (debt.iAmCreditor) "They owe you · ${debt.counterpartyName}" else "You owe · ${debt.counterpartyName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.text
                                        )
                                        if (debt.note.isNotBlank()) {
                                            Text(text = debt.note, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                                        }
                                        Text(
                                            text = "${debt.status} · ${debt.delivery.label} · ${formatDisplayDate(debt.entryDate)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textMuted
                                        )
                                    }
                                    Text(
                                        text = "${debt.currencyCode} ${debt.amountRupees}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (debt.iAmCreditor) colors.green else colors.red
                                    )
                                }
                                if (debt.status != "cancelled") {
                                    var correction by remember(debt.id) { mutableStateOf<String?>(null) }
                                    debt.corrections.forEach { c ->
                                        Text("${debt.currencyCode} ${c.from / 100.0} → ${c.to / 100.0} · ${c.status}")
                                        if (!c.mine && c.status == "pending") androidx.compose.material3.TextButton(onClick = {
                                            onRespondSharedDebt(debt.id, "proposal", "accept", c.id)
                                        }) { Text("Accept correction") }
                                    }
                                    androidx.compose.material3.TextButton(onClick = { correction = "" }) { Text("Propose correction") }
                                    correction?.let { value ->
                                        val validCorrection = value.matches(Regex("[0-9]{1,12}(\\.[0-9]{1,2})?")) && (value.toDoubleOrNull() ?: 0.0) > 0
                                        com.example.ui.components.AppDialogCard(
                                            title = "Propose a corrected amount",
                                            subtitle = "Your contact can review and accept this updated amount.",
                                            onDismiss = { correction = null }
                                        ) {
                                            com.example.ui.components.AppTextField(
                                                value = value,
                                                onValueChange = { correction = it },
                                                label = "Amount (${debt.currencyCode})",
                                                placeholder = "0",
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            com.example.ui.components.PrimaryPillButton(
                                                text = "Propose",
                                                enabled = validCorrection,
                                                onClick = {
                                                    onRespondSharedDebt(debt.id, "proposal", "amount", value)
                                                    correction = null
                                                }
                                            )
                                            com.example.ui.components.SecondaryPillButton(
                                                text = "Cancel",
                                                onClick = { correction = null }
                                            )
                                        }
                                    }
                                }
                                if (debt.status == "pending") {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (debt.createdByMe) {
                                            OutlinedButton(onClick = { onRespondSharedDebt(debt.id, "cancel", "other", "") }) {
                                                Text("Cancel")
                                            }
                                        } else {
                                            Button(
                                                onClick = { onRespondSharedDebt(debt.id, "confirm", "other", "") },
                                                colors = ButtonDefaults.buttonColors(containerColor = colors.green)
                                            ) { Text("Confirm") }
                                            OutlinedButton(onClick = {
                                                onRespondSharedDebt(debt.id, "dispute", "amount_incorrect", "")
                                            }) { Text("Dispute") }
                                        }
                                    }
                                }
                            }
                        }
                        items(socialState.sharedSettlements, key = { "s_${it.id}" }) { s ->
                            HisabCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (s.iAmPayer) "Settlement paid · ${s.counterpartyName}" else "Settlement received · ${s.counterpartyName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.text
                                        )
                                        if (s.note.isNotBlank()) {
                                            Text(text = s.note, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                                        }
                                        Text(
                                            text = "${s.status} · ${s.delivery.label} · ${formatDisplayDate(s.paidOn)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textMuted
                                        )
                                    }
                                    Text(
                                        text = "${s.currencyCode} ${s.amountRupees}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.blue
                                    )
                                }
                                if (s.status == "confirmed") {
                                    val peer = if (s.iAmPayer) s.receiverUserId else s.payerUserId
                                    val peerId = socialState.connections.find { it.userId == peer }?.publicId
                                    val person = ledger.people.find { it.publicId.isNotBlank() && it.publicId == peerId }
                                    if (person != null) {
                                        val recorded = ledger.debts.filter { it.personId == person.id && it.currencyCode == s.currencyCode }
                                        val sameRequest = recorded.find { it.sharedPaymentId == s.id || com.example.data.sharedEntryId(account, it.id) == s.id }
                                        if (sameRequest != null) Text("Recorded in your ledger") else {
                                            var review by remember(s.id) { mutableStateOf(false) }
                                            val matches = recorded.filter { it.sharedPaymentId.isBlank() && it.date == s.paidOn &&
                                                it.dir == (if (s.iAmPayer) "i_returned" else "they_returned") &&
                                                com.example.data.minorUnits(it.amount) == s.amountMinor }
                                            androidx.compose.material3.TextButton(onClick = { review = true }) {
                                                Text(if (matches.isEmpty()) "Record in my ledger" else "Review possible matching payment")
                                            }
                                            if (review) {
                                                com.example.ui.components.AppDialogCard(
                                                    title = "Match this payment?",
                                                    subtitle = "Choose a payment you already recorded, or keep this as a separate transfer.",
                                                    onDismiss = { review = false }
                                                ) {
                                                    matches.forEach { match ->
                                                        com.example.ui.components.SecondaryPillButton(
                                                            text = "${match.date} · ${match.note.ifBlank { match.id }}",
                                                            onClick = {
                                                                onMatch(s, person, match.id)
                                                                review = false
                                                            }
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    com.example.ui.components.PrimaryPillButton(
                                                        text = "Record separately",
                                                        onClick = {
                                                            onMatch(s, person, null)
                                                            review = false
                                                        }
                                                    )
                                                    com.example.ui.components.SecondaryPillButton(
                                                        text = "Later",
                                                        onClick = { review = false }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (s.status == "pending") {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (s.createdByMe) {
                                            OutlinedButton(onClick = { onRespondSharedSettlement(s.id, "cancel", "other", "") }) {
                                                Text("Cancel")
                                            }
                                        } else {
                                            Button(
                                                onClick = { onRespondSharedSettlement(s.id, "confirm", "other", "") },
                                                colors = ButtonDefaults.buttonColors(containerColor = colors.green)
                                            ) { Text("Confirm") }
                                            OutlinedButton(onClick = {
                                                onRespondSharedSettlement(s.id, "dispute", "amount_incorrect", "")
                                            }) { Text("Dispute") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    sendTarget?.let { target ->
        var amountStr by remember { mutableStateOf("") }
        var noteStr by remember { mutableStateOf("") }
        var firstOption by remember { mutableStateOf(true) }
        val parsedAmt = amountStr.toDoubleOrNull() ?: 0.0
        com.example.ui.components.AppDialogCard(
            title = if (sendIsSettlement) "Send settlement" else "Send shared debt",
            subtitle = "To ${target.displayName}",
            onDismiss = { sendTarget = null }
        ) {
            SegmentedControl(
                options = if (sendIsSettlement) listOf("I paid", "They paid") else listOf("They owe me", "I owe them"),
                selectedIndex = if (firstOption) 0 else 1,
                onSelect = { firstOption = it == 0 },
                testTagPrefix = "cloud_send_dir"
            )
            com.example.ui.components.AppTextField(
                value = amountStr,
                onValueChange = { amountStr = it },
                label = "Amount (${com.example.ui.theme.LocalAppCurrency.current.symbol})",
                placeholder = "500",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                testTag = "cloud_send_amount"
            )
            com.example.ui.components.AppTextField(
                value = noteStr,
                onValueChange = { noteStr = it },
                label = "Note (optional)",
                placeholder = "Dinner split",
                testTag = "cloud_send_note"
            )
            Spacer(modifier = Modifier.height(4.dp))
            com.example.ui.components.PrimaryPillButton(
                text = "Send",
                enabled = parsedAmt > 0.0,
                onClick = {
                    if (parsedAmt > 0.0) {
                        if (sendIsSettlement) {
                            onSendSharedSettlement(target.userId, firstOption, parsedAmt, noteStr)
                        } else {
                            onSendSharedDebt(target.userId, firstOption, parsedAmt, noteStr)
                        }
                        sendTarget = null
                    }
                }
            )
            com.example.ui.components.SecondaryPillButton(
                text = "Cancel",
                onClick = { sendTarget = null }
            )
        }
    }
}


@Composable
private fun SocialSkeleton() {
    val colors = HisabTheme.colors
    val description = stringResource(R.string.lookup_loading)
    Column(
        Modifier.fillMaxWidth().semantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Spacer(Modifier.fillMaxWidth().height(72.dp).background(colors.card2, RoundedCornerShape(12.dp)))
        listOf(0.45f, 1f, 0.8f).forEach { width ->
            Spacer(Modifier.fillMaxWidth(width).height(12.dp).background(colors.card2, RoundedCornerShape(4.dp)))
        }
    }
}
