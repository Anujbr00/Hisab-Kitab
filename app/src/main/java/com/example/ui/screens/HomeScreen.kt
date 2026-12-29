package com.example.ui.screens

import com.example.data.schedule
import com.example.data.periodReport
import com.example.data.isoToUtcMillis
import com.example.data.AppCurrency
import com.example.data.inCurrency
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.BillsTab
import com.example.data.computeEmiSchedule
import com.example.data.computePersonStats
import com.example.data.daysInMonth
import com.example.data.daysUntilIso
import com.example.data.formatDueLabel
import com.example.data.formatInr
import com.example.data.monthPrefix
import com.example.ui.components.EmiLogoBadge
import com.example.ui.components.HisabCard
import com.example.ui.components.PersonAvatar
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.RollingCurrencyText
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.SubscriptionLogoBadge
import com.example.ui.components.VerifiedTick
import com.example.ui.components.pressClickable
import com.example.ui.components.rememberDrawProgress
import com.example.ui.theme.HisabTheme
import com.example.viewmodel.HisabUiState
import kotlin.math.abs

private data class UpcomingPaymentItem(
    val id: String,
    val title: String,
    val subtitleKind: String,
    val dueDateIso: String,
    val amount: Double,
    val isEmi: Boolean
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    fullState: HisabUiState,
    reviewCount: Int,
    onReviewShared: () -> Unit,
    onCurrency: (AppCurrency) -> Unit,
    unresolvedCount: Int = 0,
    onReviewCurrency: () -> Unit = {},
    state: HisabUiState,
    onTogglePrivacy: () -> Unit,
    onOpenSettings: () -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenGroups: () -> Unit,
    onOpenPerson: (String) -> Unit,
    onOpenBills: (BillsTab) -> Unit = {},
    onOpenProfile: () -> Unit = {},
    notificationCount: Int = 0,
    onOpenNotifications: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    val hide = state.prefs.hideAmounts

    var owedToYou = 0.0
    var youOwe = 0.0
    var pendToYou = 0.0
    var pendYouOwe = 0.0
    state.people.forEach { p ->
        val s = computePersonStats(p.id, state.debts)
        if (s.confirmed > 0) owedToYou += s.confirmed
        if (s.confirmed < 0) youOwe += abs(s.confirmed)
        if (s.pending > 0) pendToYou += s.pending
        if (s.pending < 0) pendYouOwe += abs(s.pending)
    }

    val owedIsLarger = owedToYou >= youOwe
    val bigVal = if (owedIsLarger) owedToYou else youOwe
    val smallVal = if (owedIsLarger) youOwe else owedToYou
    val pendingBeside = if (owedIsLarger) pendToYou else pendYouOwe
    val report = state.periodReport()
    val lastDay = ((isoToUtcMillis(report.end)!! - isoToUtcMillis(report.start)!!) / 86400000L).toInt()
    fun periodDay(date: String): Int? {
        if (date < report.start || date >= report.end) return null
        return (((isoToUtcMillis(date) ?: return null) - isoToUtcMillis(report.start)!!) / 86400000L).toInt() + 1
    }
    val debtDays = state.debts.mapNotNull { periodDay(it.date) }.toSet()
    val expenseDays = report.entries.mapNotNull { periodDay(it.date) }.toSet()

    val upcomingPayments = buildList {
        state.subscriptions
            .filter { !it.paused }
            .forEach { sub ->
                add(
                    UpcomingPaymentItem(
                        id = "sub_${sub.id}",
                        title = sub.name,
                        subtitleKind = "Subscription",
                        dueDateIso = sub.nextDue,
                        amount = sub.amount,
                        isEmi = false
                    )
                )
            }
        state.loans.forEach { loan ->
            val schedule = loan.schedule()
            val nextRow = schedule.rows.getOrNull(loan.paidCount)
            if (nextRow != null) {
                add(
                    UpcomingPaymentItem(
                        id = "emi_${loan.id}",
                        title = loan.name,
                        subtitleKind = "EMI #${nextRow.index}",
                        dueDateIso = nextRow.date,
                        amount = nextRow.emi - loan.installmentPaid,
                        isEmi = true
                    )
                )
            }
        }
    }.sortedBy { it.dueDateIso }.take(4)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
        contentPadding = PaddingValues(start = dimensionResource(R.dimen.screen_gutter), end = dimensionResource(R.dimen.screen_gutter), top = 8.dp, bottom = 112.dp)
    ) {
        if (unresolvedCount > 0) item {
            androidx.compose.material3.TextButton(onClick = onReviewCurrency) { Text("$unresolvedCount entries need a currency") }
        }

        // Locked Top Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .weight(1f, fill = false)
                            .testTag("home_profile_btn")
                            .clickable(onClick = onOpenProfile)
                            .padding(end = 6.dp, top = 4.dp, bottom = 4.dp, start = 2.dp)
                    ) {
                        ProfileAvatar(
                            name = state.prefs.username.ifBlank { "You" },
                            avatarPreset = state.prefs.avatarPreset,
                            avatarPhotoPath = state.prefs.avatarPhotoPath,
                            size = 34.dp
                        )
                        Text(
                            text = state.prefs.username.ifBlank { "You" },
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.text
                        )
                    }
                    IconButton(
                        onClick = onTogglePrivacy,
                        modifier = Modifier.testTag("btn_toggle_privacy")
                    ) {
                        Icon(
                            imageVector = if (hide) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = stringResource(R.string.action_toggle_privacy),
                            tint = colors.textMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box {
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.card)
                                .border(1.dp, colors.border, CircleShape)
                                .testTag("btn_open_notifications")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = stringResource(R.string.action_notifications),
                                tint = colors.text,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (notificationCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 6.dp, end = 6.dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(colors.red)
                                    .border(1.5.dp, colors.bg, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (notificationCount > 9) "9+" else "$notificationCount",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = 9.sp
                                    ),
                                    color = androidx.compose.ui.graphics.Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.card)
                            .border(1.dp, colors.border, CircleShape)
                            .testTag("btn_open_settings")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.action_settings),
                            tint = colors.text,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Hero Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(if (owedIsLarger) R.string.home_owed_to_you else R.string.home_you_owe),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = colors.textMuted
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPrevMonth,
                        modifier = Modifier.testTag("home_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.action_prev_month),
                            tint = colors.textMuted
                        )
                    }
                    IconButton(
                        onClick = onNextMonth,
                        modifier = Modifier.testTag("home_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.action_next_month),
                            tint = colors.textMuted
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RollingCurrencyText(
                    amount = bigVal,
                    hideAmounts = hide,
                    reducedMotion = state.prefs.reducedMotion,
                    isDebtRed = !owedIsLarger,
                    rollTrigger = state.rollTrigger,
                    fontSize = 48.sp,
                    modifier = Modifier
                        .alignByBaseline()
                        .testTag("home_hero_amount")
                )
                if (pendingBeside > 0 && !hide) {
                    Text(
                        text = "+${formatInr(pendingBeside)}",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colors.textPending,
                        maxLines = 1,
                        modifier = Modifier.alignByBaseline()
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (owedIsLarger) {
                    "${stringResource(R.string.home_you_owe)} ${formatInr(smallVal, hide)}"
                } else {
                    "${stringResource(R.string.home_owed_to_you)} ${formatInr(smallVal, hide)}"
                },
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = colors.textMuted
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val overdue = upcomingPayments.filter { it.dueDateIso < com.example.data.todayIso() }
                overdue.forEach { bill ->
                    androidx.compose.material3.TextButton(onClick = { onOpenBills(if (bill.isEmi) BillsTab.EMIS else BillsTab.SUBS) }) {
                        Text("Overdue · ${bill.title} · ${formatInr(bill.amount, hide)}")
                    }
                }
                if (reviewCount > 0) androidx.compose.material3.TextButton(onClick = onReviewShared) { Text("Review $reviewCount shared entries") }
                Text("Spending ${formatInr(report.spending, hide)} · Cash paid ${formatInr(report.cashPaid, hide)}")
                Text("Period beginning ${report.start}", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                AppCurrency.entries.forEach { currency ->
                    val ledger = fullState.inCurrency(currency.code)
                    val balance = ledger.people.sumOf { computePersonStats(it.id, ledger.debts).confirmed }
                    if (currency == state.prefs.currency || ledger.debts.isNotEmpty() || ledger.expenses.isNotEmpty() ||
                        ledger.groupItems.isNotEmpty() || ledger.loans.isNotEmpty() || ledger.subscriptions.isNotEmpty()) {
                        androidx.compose.material3.TextButton(onClick = { onCurrency(currency) }) {
                            Text("${currency.code} · Net ${formatInr(balance, hide, cur = currency)}")
                        }
                    }
                }
            }
        }

        // Dashed Timeline with animated stems
        item {
            Spacer(modifier = Modifier.height(26.dp))
            val dashColor = colors.textMuted.copy(alpha = 0.28f)
            val dotGreen = colors.green
            val dotRed = colors.red
            val dotWhite = colors.text.copy(alpha = 0.55f)
            val timelineProgress = rememberDrawProgress(
                triggerKey = "${state.viewYear}-${state.viewMonth}-${debtDays.size}-${expenseDays.size}",
                durationMs = 700,
                delayMs = 120L
            )
            StaggeredEntrance(index = 1, triggerKey = "${state.viewYear}-${state.viewMonth}") {
                Column {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(78.dp)
                    ) {
                        val baselineY = size.height - 4f
                        drawLine(
                            color = dashColor,
                            start = Offset(0f, baselineY),
                            end = Offset(size.width * timelineProgress, baselineY),
                            strokeWidth = 3f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                        )

                        val allDays = (debtDays + expenseDays).sorted()
                        allDays.forEachIndexed { i, day ->
                            val frac = ((day - 1).toFloat() / (lastDay - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
                            val x = frac * size.width
                            val hasDebt = day in debtDays
                            val stemH = if (hasDebt) 34f else 18f
                            val localGrow = ((timelineProgress - i * 0.08f) / 0.45f).coerceIn(0f, 1f)
                            val animatedStem = stemH * localGrow
                            val col = when {
                                hasDebt && !owedIsLarger -> dotRed
                                hasDebt -> dotGreen
                                else -> dotWhite
                            }
                            if (localGrow > 0f) {
                                drawLine(
                                    color = col.copy(alpha = 0.45f * localGrow),
                                    start = Offset(x, baselineY),
                                    end = Offset(x, baselineY - animatedStem),
                                    strokeWidth = 3f
                                )
                                drawCircle(
                                    color = col,
                                    radius = (if (hasDebt) 6f else 4f) * localGrow,
                                    center = Offset(x, baselineY - animatedStem)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("1", "8", "15", "22", lastDay.toString()).forEach { day ->
                            Text(
                                text = day,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = colors.textMuted
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(22.dp))
        }

        // Confirmed / Pending Summary Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.home_confirmed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatInr(if (owedIsLarger) owedToYou else youOwe, hide),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colors.text
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.home_pending),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted,
                        textAlign = TextAlign.End
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatInr(pendToYou + pendYouOwe, hide),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colors.textPending,
                        textAlign = TextAlign.End
                    )
                }
            }
        }

        // Recent Entries Card
        item {
            StaggeredEntrance(index = 2) {
                HisabCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.home_recent_entries),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.text
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .testTag("home_split_bill_link")
                                .pressClickable(pressedScale = 0.94f, onClick = onOpenGroups)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.home_split_bill),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = colors.textMuted
                            )
                        }
                    }

                val recent = state.people.take(4)
                if (recent.isEmpty()) {
                    Text(
                        text = stringResource(R.string.home_empty_entries),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted,
                        modifier = Modifier.padding(vertical = 18.dp)
                    )
                } else {
                    recent.forEachIndexed { idx, p ->
                        val stats = computePersonStats(p.id, state.debts)
                        val mainText = when {
                            stats.confirmed > 0 -> formatInr(stats.confirmed, hide)
                            stats.confirmed < 0 -> "You owe ${formatInr(abs(stats.confirmed), hide)}"
                            else -> "Settled"
                        }
                        val mainColor = if (stats.confirmed < 0) colors.red else colors.text

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .testTag("home_person_${p.id}")
                                .clickable { onOpenPerson(p.id) }
                                .padding(vertical = 12.dp, horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                PersonAvatar(
                                    person = p,
                                    size = 40.dp,
                                    showVerifiedBadge = p.verified
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = p.name,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.text
                                        )
                                        if (p.verified) VerifiedTick()
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = if (p.verified) "Verified app user" else "On this device",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textMuted
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = mainText,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = if (stats.confirmed < 0) FontWeight.SemiBold else FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = mainColor
                                )
                                if (stats.pending != 0.0 && !hide) {
                                    Text(
                                        text = "${if (stats.pending > 0) "+" else "−"}${formatInr(abs(stats.pending))}",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = colors.textPending
                                    )
                                }
                            }
                        }
                        if (idx < recent.lastIndex) {
                            HorizontalDivider(color = colors.border, thickness = 1.dp)
                        }
                    }
                }
            }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }

        // Upcoming Payments (EMIs & Subscriptions) Card
        item {
            StaggeredEntrance(index = 3, triggerKey = "${state.subscriptions.size}-${state.loans.size}") {
                HisabCard(modifier = Modifier.testTag("home_upcoming_payments_card")) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.home_upcoming_payments_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.text
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .testTag("home_manage_bills_link")
                                .pressClickable(pressedScale = 0.94f) {
                                    onOpenBills(
                                        if (upcomingPayments.firstOrNull()?.isEmi == true) BillsTab.EMIS
                                        else BillsTab.SUBS
                                    )
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.home_manage_bills),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = colors.textMuted
                            )
                        }
                    }

                    if (upcomingPayments.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenBills(BillsTab.SUBS) }
                                .padding(vertical = 12.dp, horizontal = 2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.home_upcoming_empty_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.text
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.home_upcoming_empty_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textMuted
                            )
                        }
                    } else {
                        upcomingPayments.forEachIndexed { idx, item ->
                            val daysLeft = daysUntilIso(item.dueDateIso)
                            val dueColor = when {
                                daysLeft != null && daysLeft < 0 -> colors.red
                                daysLeft != null && daysLeft <= 3 -> colors.amber
                                else -> colors.textMuted
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .testTag("home_upcoming_${item.id}")
                                    .clickable {
                                        onOpenBills(if (item.isEmi) BillsTab.EMIS else BillsTab.SUBS)
                                    }
                                    .padding(vertical = 11.dp, horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (item.isEmi) {
                                    EmiLogoBadge(size = 40.dp)
                                } else {
                                    SubscriptionLogoBadge(name = item.title, size = 40.dp)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.text,
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${formatDueLabel(item.dueDateIso)} · ${item.subtitleKind}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = dueColor,
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = formatInr(item.amount, hide),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colors.text
                                )
                            }
                            if (idx < upcomingPayments.lastIndex) {
                                HorizontalDivider(color = colors.border, thickness = 1.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}
