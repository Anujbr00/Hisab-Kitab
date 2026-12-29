package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.shares
import com.example.data.personalNet
import com.example.data.GroupCategories
import com.example.data.GroupDetailTab
import com.example.data.GroupEntity
import com.example.data.GroupItemEntity
import com.example.data.GroupTypes
import com.example.data.computeGroupNet
import com.example.data.evalMathExpression
import com.example.data.formatInr
import com.example.data.hasOperator
import com.example.data.links
import com.example.ui.components.CalculatorKeypad
import com.example.ui.components.HisabCard
import com.example.ui.components.SegmentedControl
import com.example.ui.components.SettingSwitch
import com.example.ui.theme.HisabTheme
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun GroupDetailSheet(
    group: GroupEntity,
    people: List<com.example.data.PersonEntity>,
    onSaveMembers: (GroupEntity) -> Unit,
    allItems: List<GroupItemEntity>,
    activeTab: GroupDetailTab,
    simplifyDebts: Boolean,
    suggestions: List<com.example.data.SettlementSuggestion>,
    onSelectTab: (GroupDetailTab) -> Unit,
    onToggleSimplify: () -> Unit,
    onClose: () -> Unit,
    onDeleteGroup: () -> Unit,
    onAddExpenseClick: () -> Unit,
    onOpenItemDetail: (GroupItemEntity) -> Unit,
    onOpenUpiQr: (String, String) -> Unit,
    onRecordSettlement: (String, Double) -> Unit,
    onRemindCopied: (String) -> Unit
) {
    BackHandler(onBack = onClose)
    val colors = HisabTheme.colors
    val clipboard = LocalClipboardManager.current
    var showMembers by remember { mutableStateOf(false) }
    val groupItems = allItems.filter { it.groupId == group.id }
    val net = computeGroupNet(group, allItems)
    var expandedMember by remember(group.id) {
        mutableStateOf(group.members.firstOrNull { it != "You" })
    }

    val heroColor = when {
        net.total >= 0.01 -> colors.green
        net.total <= -0.01 -> colors.red
        else -> colors.textMuted
    }
    val heroLabel = when {
        net.total >= 0.01 -> "You get back"
        net.total <= -0.01 -> "You owe"
        else -> "All square"
    }
    val breakdown = net.owes.entries
        .filter { abs(it.value) >= 0.01 }
        .joinToString(" · ") { "${it.key} ${formatInr(abs(it.value))}" }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.elevated)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.card)
                    .border(1.dp, colors.border, CircleShape)
                    .testTag("gd_close")
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.action_back), tint = colors.text)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${group.icon} ${group.name}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.text
                )
                Text(
                    text = "${group.type} · ${group.members.size} members",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textMuted
                )
            }
            com.example.ui.components.HisabMenuButton(
                icon = Icons.Filled.MoreVert,
                contentDescription = "Group options",
                title = group.name,
                anchorTestTag = "gd_menu_btn",
                items = listOf(
                    com.example.ui.components.HisabMenuItemData(
                        label = "Manage members",
                        icon = Icons.Outlined.Group,
                        testTag = "gd_menu_members",
                        onClick = { showMembers = true }
                    ),
                    com.example.ui.components.HisabMenuItemData(
                        label = "Add expense",
                        icon = Icons.Outlined.Add,
                        testTag = "gd_menu_add_tx",
                        onClick = onAddExpenseClick
                    ),
                    com.example.ui.components.HisabMenuItemData(
                        label = "Delete group",
                        icon = Icons.Outlined.DeleteOutline,
                        destructive = true,
                        testTag = "gd_delete_group",
                        onClick = onDeleteGroup
                    )
                )
            )
        }
        val headerLinks = group.links()
        val headerMembers = group.members.map { m ->
            val personMatch = people.firstOrNull {
                it.id == headerLinks[m] || (m != "You" && it.name.equals(m, ignoreCase = true))
            }
            com.example.ui.components.GroupAvatarMember(name = m, person = personMatch)
        }
        if (headerMembers.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp)
                    .clickable { showMembers = true },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                com.example.ui.components.AvatarGroup(
                    members = headerMembers,
                    avatarSize = 34.dp,
                    overlap = 12.dp,
                    maxVisible = 4,
                    ringColor = colors.elevated,
                    onClick = { showMembers = true }
                )
                Text(
                    text = "Manage members",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.blue
                )
            }
        }
        HorizontalDivider(color = colors.border, thickness = 1.dp)

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(heroLabel, style = MaterialTheme.typography.labelLarge, color = heroColor)
                Text(
                    text = formatInr(abs(net.total)),
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 44.sp, fontFeatureSettings = "tnum"),
                    color = colors.text
                )
                Text(
                    text = if (breakdown.isNotBlank()) "from $breakdown" else "Nobody owes anybody",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textMuted
                )
                Spacer(modifier = Modifier.height(14.dp))
                SegmentedControl(
                    options = GroupDetailTab.entries.map { it.label },
                    selectedIndex = activeTab.ordinal,
                    onSelect = { onSelectTab(GroupDetailTab.entries[it]) },
                    testTagPrefix = "gd_tab"
                )
            }

            when (activeTab) {
                GroupDetailTab.EXPENSES -> {
                    if (groupItems.isEmpty()) {
                        item {
                            HisabCard(padding = 28.dp) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("🧾", fontSize = 30.sp)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("Nothing split yet", style = MaterialTheme.typography.titleMedium, color = colors.text)
                                    Text(
                                        "Add the last dinner or movie you split.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textMuted
                                    )
                                }
                            }
                        }
                    } else {
                        item {
                            HisabCard(padding = 12.dp) {
                                groupItems.forEachIndexed { idx, item ->
                                    val lent = item.personalNet()

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onOpenItemDetail(item) }
                                            .padding(vertical = 11.dp, horizontal = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title.ifBlank { item.category },
                                                style = MaterialTheme.typography.titleMedium,
                                                color = colors.text
                                            )
                                            Text(
                                                text = "${item.paidBy} paid ${formatInr(item.amount)} · ${item.dateLabel}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colors.textMuted
                                            )
                                        }
                                        Text(
                                            text = if (lent == 0.0) "No balance change" else "${if (lent >= 0) "You lent" else "You owe"} ${formatInr(abs(lent))}",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = if (lent >= 0) colors.green else colors.red
                                        )
                                    }
                                    if (idx < groupItems.lastIndex) {
                                        HorizontalDivider(color = colors.border, thickness = 1.dp)
                                    }
                                }
                            }
                        }
                    }
                }

                GroupDetailTab.SETTLE -> {
                    if (simplifyDebts) item {
                        HisabCard(padding = 14.dp) {
                            Text("Suggested payments", style = MaterialTheme.typography.titleMedium)
                            if (suggestions.isEmpty()) Text("No shorter route among confirmed group entries.")
                            suggestions.forEach { route ->
                                Text("${route.payer} pays ${route.receiver} ${formatInr(route.minor / 100.0)}")
                                Text(route.entries.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    val entries = net.owes.entries.filter { abs(it.value) >= 0.01 }
                    if (entries.isEmpty()) {
                        item {
                            HisabCard(padding = 20.dp) {
                                Text(
                                    text = "All settled up!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    } else {
                        item {
                            HisabCard(padding = 14.dp) {
                                entries.forEachIndexed { idx, (member, amt) ->
                                    val isExp = expandedMember == member
                                    val amtFmt = formatInr(abs(amt))
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    expandedMember = if (isExp) null else member
                                                }
                                                .padding(vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(member, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.text)
                                                Text(
                                                    text = if (amt > 0) "owes you" else "you owe",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (amt > 0) colors.green else colors.red
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = amtFmt,
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    color = colors.text
                                                )
                                                Icon(
                                                    imageVector = if (isExp) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                                    contentDescription = "Expand",
                                                    tint = colors.textMuted
                                                )
                                            }
                                        }
                                        if (isExp) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(bottom = 10.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Button(
                                                    onClick = { onOpenUpiQr(member, amtFmt) },
                                                    shape = RoundedCornerShape(999.dp),
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = colors.primaryButtonBg,
                                                        contentColor = colors.primaryButtonFg
                                                    ),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("My QR", style = MaterialTheme.typography.labelMedium)
                                                }
                                                Button(
                                                    onClick = {
                                                        clipboard.setText(AnnotatedString("Hey $member, friendly reminder for $amtFmt from ${group.name}!"))
                                                        onRemindCopied(member)
                                                    },
                                                    shape = RoundedCornerShape(999.dp),
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = colors.card2,
                                                        contentColor = colors.text
                                                    ),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("Remind", style = MaterialTheme.typography.labelMedium)
                                                }
                                                Button(
                                                    onClick = { onRecordSettlement(member, amt) },
                                                    shape = RoundedCornerShape(999.dp),
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = colors.card2,
                                                        contentColor = colors.text
                                                    ),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("Record", style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                        }
                                    }
                                    if (idx < entries.lastIndex) {
                                        HorizontalDivider(color = colors.border, thickness = 1.dp)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        HisabCard(padding = 14.dp, cornerRadius = 20.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Simplify debts", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.text)
                                    Text("Fewer payments, same totals", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                                }
                                SettingSwitch(
                                    checked = simplifyDebts,
                                    onCheckedChange = { onToggleSimplify() },
                                    testTag = "switch_simplify_debts"
                                )
                            }
                        }
                    }
                }

                GroupDetailTab.TOTALS -> {
                    val expenses = groupItems.filter { it.mode == "expense" }
                    val totalSpent = expenses.sumOf { it.amount }
                    val myShare = expenses.sumOf { it.shares()["You"] ?: 0L } / 100.0
                    val myPaid = expenses.filter { it.paidBy == "You" }.sumOf { it.amount }
                    val byCat = expenses.groupBy { it.category }.mapValues { (_, l) -> l.sumOf { it.amount } }

                    item {
                        HisabCard(padding = 16.dp) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Group spent", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                                    Text(formatInr(totalSpent), style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"), color = colors.text)
                                    Text("${expenses.size} expense(s)", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Your share", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                                    Text(formatInr(myShare), style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"), color = colors.text)
                                    Text("You paid ${formatInr(myPaid)}", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                                }
                            }
                            if (byCat.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                byCat.forEach { (cat, amt) ->
                                    val pct = if (totalSpent > 0) ((amt / totalSpent) * 100.0).roundToInt() else 0
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(cat, style = MaterialTheme.typography.labelLarge, color = colors.text)
                                        Text("${formatInr(amt)} ($pct%)", style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = colors.text)
                                    }
                                    Spacer(modifier = Modifier.height(5.dp))
                                    LinearProgressIndicator(
                                        progress = { (pct / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
                                        color = colors.orange,
                                        trackColor = colors.card3
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(color = colors.card, border = BorderStroke(1.dp, colors.border)) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Button(
                    onClick = onAddExpenseClick,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primaryButtonBg,
                        contentColor = colors.primaryButtonFg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("gd_add_expense_btn")
                ) {
                    Text("+ Add expense", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }

    if (showMembers) {
        NewGroupSheet(
            existingGroup = group,
            people = people,
            onClose = { showMembers = false },
            onCreateGroup = { _, _, _, _, _ -> },
            onUpdateGroup = { updated ->
                onSaveMembers(updated)
                showMembers = false
            },
            onDeleteGroup = {
                showMembers = false
                onDeleteGroup()
            }
        )
    }
    }
}

@Composable
fun NewGroupSheet(
    onClose: () -> Unit,
    onCreateGroup: (name: String, type: String, icon: String, members: List<String>, splitPref: String) -> Unit,
    existingGroup: GroupEntity? = null,
    people: List<com.example.data.PersonEntity> = emptyList(),
    onUpdateGroup: ((GroupEntity) -> Unit)? = null,
    onDeleteGroup: (() -> Unit)? = null
) {
    BackHandler(onBack = onClose)
    val colors = HisabTheme.colors
    val isEdit = existingGroup != null
    val originalMembers = remember(existingGroup?.id) {
        existingGroup?.members.orEmpty().toSet()
    }
    val initialInactive = remember(existingGroup?.id) {
        existingGroup?.inactiveMembersCsv.orEmpty().split("||").filter { it.isNotBlank() }.toSet()
    }
    val initialLinks = remember(existingGroup?.id) {
        runCatching {
            val obj = if (existingGroup?.contactLinks.isNullOrBlank()) org.json.JSONObject() else org.json.JSONObject(existingGroup!!.contactLinks)
            obj.keys().asSequence().associateWith { obj.getString(it) }
        }.getOrDefault(emptyMap())
    }

    var selectedType by remember(existingGroup?.id) { mutableStateOf(existingGroup?.type?.ifBlank { "Friends" } ?: "Friends") }
    var name by remember(existingGroup?.id) { mutableStateOf(existingGroup?.name ?: "") }
    var splitPref by remember(existingGroup?.id) { mutableStateOf(existingGroup?.splitPreference?.ifBlank { "Half each" } ?: "Half each") }
    var members by remember(existingGroup?.id) {
        mutableStateOf(if (existingGroup != null) existingGroup.members else listOf("You", "Sajan", "Vikas"))
    }
    var inactive by remember(existingGroup?.id) { mutableStateOf(initialInactive) }
    var links by remember(existingGroup?.id) { mutableStateOf(initialLinks) }
    var showLinks by remember { mutableStateOf(false) }
    var memberInput by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    val activeMembers = members.filter { it !in inactive }
    val excludedMembers = members.filter { it in inactive && it != "You" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.elevated)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.card)
                    .border(1.dp, colors.border, CircleShape)
                    .testTag("ng_close_btn")
            ) {
                Icon(Icons.Filled.Close, stringResource(R.string.action_close), tint = colors.text)
            }
            Text(
                text = if (isEdit) "Edit group" else "New group",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.text
            )
            Spacer(modifier = Modifier.size(48.dp))
        }
        HorizontalDivider(color = colors.border)

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GroupTypes.forEach { (type, emoji) ->
                    val active = selectedType == type
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.card,
                        border = BorderStroke(if (active) 2.dp else 1.dp, if (active) colors.text else colors.border),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { selectedType = type }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(emoji, fontSize = 24.sp)
                            Text(
                                type,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) colors.text else colors.textMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            com.example.ui.components.AppTextField(
                value = name,
                onValueChange = { name = it },
                label = "Group name",
                placeholder = "Friday dinners",
                testTag = "ng_name_input"
            )

            if (selectedType == "Couple") {
                Spacer(modifier = Modifier.height(14.dp))
                Text("How do you two usually split?", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Half each", "In a ratio", "It varies").forEach { opt ->
                        val active = splitPref == opt
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) colors.primaryButtonBg else colors.card,
                            border = BorderStroke(1.dp, if (active) Color.Transparent else colors.border),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { splitPref = opt }
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    opt,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (active) colors.primaryButtonFg else colors.textMuted
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Text("Who's in?", style = MaterialTheme.typography.labelLarge, color = colors.textMuted)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                activeMembers.forEach { m ->
                    val isLinked = !links[m].isNullOrBlank()
                    com.example.ui.components.MemberAvatarChip(
                        name = m,
                        removable = m != "You",
                        verified = isLinked,
                        onRemove = {
                            if (isEdit && m in originalMembers) {
                                inactive = inactive + m
                            } else {
                                members = members - m
                                links = links - m
                            }
                        }
                    )
                }
            }

            if (isEdit && excludedMembers.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Excluded from new splits (tap to re-add)",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    excludedMembers.forEach { m ->
                        com.example.ui.components.MemberAvatarChip(
                            name = m,
                            muted = true,
                            modifier = Modifier.clickable { inactive = inactive - m }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                com.example.ui.components.AppTextField(
                    value = memberInput,
                    onValueChange = { memberInput = it },
                    placeholder = "A name, like Priya",
                    modifier = Modifier.weight(1f),
                    testTag = "ng_member_input"
                )
                Button(
                    onClick = {
                        val trimmed = memberInput.trim()
                        if (trimmed.isNotEmpty()) {
                            if (trimmed in inactive) {
                                inactive = inactive - trimmed
                            } else if (trimmed !in members) {
                                members = members + trimmed
                            }
                            memberInput = ""
                        }
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.card2, contentColor = colors.text),
                    modifier = Modifier.height(50.dp).testTag("ng_add_member_btn")
                ) {
                    Text("Add")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isEdit) "Removed existing members are excluded from new splits while keeping past expenses intact."
                else "Everyone added here counts in the group split.",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textMuted
            )

            if (isEdit && people.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.card,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showLinks = !showLinks },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Link ledger contacts",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.text
                                )
                                Text(
                                    text = "Optional · connect members to people in your ledger",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                            }
                            Icon(
                                imageVector = if (showLinks) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                contentDescription = null,
                                tint = colors.textMuted
                            )
                        }
                        if (showLinks) {
                            Spacer(modifier = Modifier.height(12.dp))
                            members.filter { it != "You" }.forEach { m ->
                                val linkedPerson = people.find { it.id == links[m] }
                                val label = linkedPerson?.name ?: "Unlinked"
                                com.example.ui.components.HisabDropdown(
                                    label = m,
                                    items = listOf("Unlinked") + people.map { it.name },
                                    selectedItem = label,
                                    onSelect = { chosen ->
                                        val match = people.find { it.name == chosen }
                                        links = if (match == null) links - m else links + (m to match.id)
                                    }
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }
                }
            }

            if (isEdit && onDeleteGroup != null) {
                Spacer(modifier = Modifier.height(20.dp))
                com.example.ui.components.DestructivePillButton(
                    text = "Delete group",
                    testTag = "ng_delete_group_btn",
                    onClick = { confirmDelete = true }
                )
            }
        }

        Surface(color = colors.card, border = BorderStroke(1.dp, colors.border)) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                com.example.ui.components.PrimaryPillButton(
                    text = if (isEdit) "Save changes" else "Start group",
                    testTag = if (isEdit) "ng_save_group_btn" else "ng_start_group_btn",
                    onClick = {
                        val icon = GroupTypes.find { it.first == selectedType }?.second ?: "☕"
                        if (isEdit && existingGroup != null && onUpdateGroup != null) {
                            val linksObj = org.json.JSONObject()
                            links.forEach { (k, v) -> if (v.isNotBlank()) linksObj.put(k, v) }
                            onUpdateGroup(
                                existingGroup.copy(
                                    name = name.trim().ifEmpty { existingGroup.name },
                                    type = selectedType,
                                    icon = icon,
                                    splitPreference = splitPref,
                                    membersCsv = members.joinToString("||"),
                                    inactiveMembersCsv = inactive.filter { it in members && it != "You" }.joinToString("||"),
                                    contactLinks = if (linksObj.length() > 0) linksObj.toString() else ""
                                )
                            )
                        } else {
                            onCreateGroup(name, selectedType, icon, members, splitPref)
                        }
                    }
                )
            }
        }
    }

    if (confirmDelete && existingGroup != null && onDeleteGroup != null) {
        com.example.ui.components.AppConfirmDialog(
            title = "Delete ${existingGroup.name}?",
            message = "This permanently removes the group and its split history from your device.",
            confirmText = "Delete group",
            destructive = true,
            confirmTestTag = "confirm_delete_group_btn",
            onConfirm = {
                confirmDelete = false
                onDeleteGroup()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
fun GroupAddTxSheet(
    group: GroupEntity,
    onClose: () -> Unit,
    onSave: (mode: String, title: String, category: String, amount: Double, paidBy: String, splitWith: List<String>, shares: List<Long>) -> Unit
) {
    BackHandler(onBack = onClose)
    val colors = HisabTheme.colors
    var mode by remember { mutableStateOf("expense") }
    var expr by remember { mutableStateOf("0") }
    var category by remember { mutableStateOf(GroupCategories.first()) }
    var title by remember { mutableStateOf("") }
    val activeMembers = group.members.filter { it !in group.inactiveMembersCsv.split("||") }
    var paidBy by remember { mutableStateOf(activeMembers.firstOrNull() ?: "You") }
    var selectedMembers by remember { mutableStateOf(activeMembers) }
    var catMenu by remember { mutableStateOf(false) }
    var paidMenu by remember { mutableStateOf(false) }

    val amount = evalMathExpression(expr)
    var splitMode by remember { mutableStateOf(if (group.splitPreference.contains("ratio", true)) "Ratio" else "Equal") }
    val weights = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    val exact = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    val orderedMembers = activeMembers.filter { it in selectedMembers }
    val totalMinor = runCatching { com.example.data.minorUnits(amount) }.getOrDefault(0L)
    val shares = runCatching {
        when {
            orderedMembers.isEmpty() -> emptyList()
            splitMode == "Amounts" -> orderedMembers.map { com.example.data.minorUnits(exact[it].orEmpty().toDouble()) }
            else -> com.example.data.allocateShares(totalMinor, orderedMembers.map {
                if (splitMode == "Ratio") (weights[it] ?: "1").toInt() else 1
            })
        }
    }.getOrDefault(emptyList())
    val valid = totalMinor > 0 && shares.size == orderedMembers.size && shares.all { it >= 0 } && shares.sum() == totalMinor
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.card,
        unfocusedContainerColor = colors.card,
        focusedBorderColor = colors.borderStrong,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.text,
        unfocusedTextColor = colors.text
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.elevated)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.clip(CircleShape).background(colors.card).border(1.dp, colors.border, CircleShape)
            ) {
                Icon(Icons.Filled.Close, stringResource(R.string.action_close), tint = colors.text)
            }
            SegmentedControl(
                options = listOf("Expense", "Loan"),
                selectedIndex = if (mode == "expense") 0 else 1,
                onSelect = { idx ->
                    mode = if (idx == 0) "expense" else "loan"
                    selectedMembers = if (mode == "loan") {
                        listOf(group.members.firstOrNull { it != paidBy } ?: paidBy)
                    } else {
                        group.members
                    }
                },
                modifier = Modifier.weight(1f, fill = false).width(210.dp)
            )
            Spacer(modifier = Modifier.size(48.dp))
        }
        HorizontalDivider(color = colors.border)

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(18.dp)
        ) {
            Text(
                text = "${com.example.ui.theme.LocalAppCurrency.current.symbol}$expr",
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 46.sp, fontFeatureSettings = "tnum"),
                color = colors.text,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = if (hasOperator(expr)) "= ${formatInr(amount)}" else "",
                style = MaterialTheme.typography.labelLarge,
                color = colors.amber,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().height(20.dp)
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                com.example.ui.components.HisabDropdown(
                    label = "",
                    items = GroupCategories,
                    selectedItem = category,
                    onSelect = { category = it },
                    fieldHeightMinDp = 56,
                    anchorTestTag = "group_tx_category_dropdown",
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("What was it?") },
                    singleLine = true,
                    shape = RoundedCornerShape(13.dp),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            HisabCard(padding = 14.dp, cornerRadius = 20.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(if (mode == "loan") "Lent by" else "Paid by", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                    com.example.ui.components.HisabDropdown(
                        label = "",
                        items = activeMembers,
                        selectedItem = paidBy,
                        onSelect = { paidBy = it },
                        fieldHeightMinDp = 48,
                        anchorTestTag = "group_tx_paidby_dropdown",
                        modifier = Modifier.weight(1f)
                    )
                    Text(if (mode == "loan") "lent to" else "split equally", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    activeMembers.forEach { m ->
                        val selected = m in selectedMembers
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                                selectedMembers = if (mode == "loan") {
                                    listOf(m)
                                } else {
                                    if (selected) (selectedMembers - m) else (selectedMembers + m)
                                }
                            }.padding(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) colors.card3 else colors.card2)
                                    .border(if (selected) 2.dp else 1.dp, if (selected) colors.text else colors.borderStrong, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(m.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = colors.text)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(m, style = MaterialTheme.typography.labelSmall, color = if (selected) colors.text else colors.textMuted)
                        }
                    }
                }
            }
        }

        if (mode == "expense") {
            Row { listOf("Equal", "Ratio", "Amounts").forEach { option ->
                androidx.compose.material3.TextButton(onClick = { splitMode = option }) { Text(if (option == splitMode) "✓ $option" else option) }
            } }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                orderedMembers.forEachIndexed { i, member ->
                    if (splitMode == "Equal") Text("$member ${formatInr((shares.getOrNull(i) ?: 0L) / 100.0)}")
                    else OutlinedTextField(
                        value = if (splitMode == "Ratio") weights[member] ?: "1" else exact[member].orEmpty(),
                        onValueChange = { if (splitMode == "Ratio") weights[member] = it else exact[member] = it },
                        label = { Text("$member · ${formatInr((shares.getOrNull(i) ?: 0L) / 100.0)}") },
                        singleLine = true, modifier = Modifier.width(145.dp))
                }
            }
        }
        Surface(color = colors.card, border = BorderStroke(1.dp, colors.border)) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                CalculatorKeypad(onKeyPress = { expr = updateExpr(expr, it) })
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        onSave(mode, title, category, amount, paidBy, orderedMembers, if (mode == "loan") emptyList() else shares)
                        onClose()
                    },
                    enabled = if (mode == "loan") totalMinor > 0 && orderedMembers.size == 1 && paidBy !in orderedMembers else valid,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primaryButtonBg,
                        contentColor = colors.primaryButtonFg,
                        disabledContainerColor = colors.card3,
                        disabledContentColor = colors.text.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text(if (mode == "loan") "Record loan" else "Add expense", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}
