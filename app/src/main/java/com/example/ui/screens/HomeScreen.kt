package com.example.ui.screens

import com.example.data.schedule
import com.example.data.periodReport
import com.example.data.isoToUtcMillis
import com.example.data.AppCurrency
import com.example.data.inCurrency
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.BillsTab
import com.example.data.computeEmiSchedule
import com.example.data.computePersonStats
import com.example.data.daysInMonth
import com.example.data.daysUntilIso
import com.example.data.formatCompactInr
import com.example.data.formatDisplayDate
import com.example.data.formatDueLabel
import com.example.data.formatInr
import com.example.data.monthPrefix
import com.example.data.utcMillisToIso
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
    val startMs = isoToUtcMillis(report.start)
    val endMs = isoToUtcMillis(report.end)
    val lastDay = if (startMs != null && endMs != null && endMs > startMs) {
        ((endMs - startMs) / 86400000L).toInt().coerceIn(28, 31)
    } else {
        daysInMonth(state.viewYear, state.viewMonth)
    }
    fun periodDay(date: String): Int? {
        if (startMs == null || date < report.start || date >= report.end) return null
        return (((isoToUtcMillis(date) ?: return null) - startMs) / 86400000L).toInt() + 1
    }
    val dailyTotals = remember(report.start, report.entries, lastDay) {
        val buckets = DoubleArray(lastDay)
        report.entries.forEach { entry ->
            val day = periodDay(entry.date) ?: return@forEach
            if (day in 1..lastDay) buckets[day - 1] += entry.amount
        }
        buckets.toList()
    }
    val maxDailySpending = remember(dailyTotals) { dailyTotals.maxOrNull() ?: 0.0 }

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
                            avatarUrl = state.prefs.avatarUrl,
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
                                    .padding(top = 4.dp, end = 4.dp)
                                    .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                                    .clip(CircleShape)
                                    .background(colors.red)
                                    .border(1.5.dp, colors.bg, CircleShape)
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (notificationCount > 99) "99+" else "$notificationCount",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = 11.sp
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val overdue = upcomingPayments.filter { it.dueDateIso < com.example.data.todayIso() }
                if (overdue.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        overdue.forEach { bill ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = colors.redSoft,
                                border = BorderStroke(1.dp, colors.red.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onOpenBills(if (bill.isEmi) BillsTab.EMIS else BillsTab.SUBS) }
                            ) {
                                Text(
                                    text = stringResource(R.string.home_overdue_fmt, bill.title, formatInr(bill.amount, hide)),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colors.red,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
                if (reviewCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.blueSoft,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onReviewShared)
                    ) {
                        Text(
                            text = stringResource(R.string.home_review_shared_fmt, reviewCount),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.blue,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.card,
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Text(
                            text = stringResource(R.string.home_spending_chip, formatInr(report.spending, hide)),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.text,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.card,
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Text(
                            text = stringResource(R.string.home_cash_chip, formatInr(report.cashPaid, hide)),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = colors.textMuted,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.home_period_start_fmt, formatDisplayDate(report.start)),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textMuted
                )
            }
        }

        // Explicit currency wallets — every currency with data stays visible, one active at a time
        item {
            val visibleCurrencies = AppCurrency.entries.filter { currency ->
                val ledger = fullState.inCurrency(currency.code)
                currency == state.prefs.currency || ledger.debts.isNotEmpty() || ledger.expenses.isNotEmpty() ||
                    ledger.groupItems.isNotEmpty() || ledger.loans.isNotEmpty() || ledger.subscriptions.isNotEmpty()
            }
            if (visibleCurrencies.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.home_wallets_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textMuted
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        visibleCurrencies.forEach { currency ->
                            val ledger = fullState.inCurrency(currency.code)
                            val balance = ledger.people.sumOf { computePersonStats(it.id, ledger.debts).confirmed }
                            val selected = currency == state.prefs.currency
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) colors.primaryButtonBg else colors.card,
                                border = BorderStroke(1.dp, if (selected) colors.primaryButtonBg else colors.borderStrong),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .testTag("home_wallet_${currency.code}")
                                    .clickable { onCurrency(currency) }
                            ) {
                                Text(
                                    text = "${currency.code} · ${formatInr(balance, hide, cur = currency)}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (selected) colors.primaryButtonFg else colors.text,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Daily Spending Bar Chart (scaled to highest day, tap/drag to inspect)
        item {
            Spacer(modifier = Modifier.height(22.dp))
            var selectedDayIndex by remember(report.start, state.prefs.currency) { mutableStateOf<Int?>(null) }
            val chartMax = if (maxDailySpending > 0.0) maxDailySpending else 1.0
            val gridColor = colors.border
            val barColor = colors.text.copy(alpha = 0.78f)
            val barDimColor = colors.text.copy(alpha = 0.22f)
            val barSelectedColor = colors.green
            val barGuideColor = colors.textMuted.copy(alpha = 0.35f)
            val zeroLabel = "${com.example.ui.theme.LocalAppCurrency.current.symbol}0"
            val barProgress = rememberDrawProgress(
                triggerKey = "${report.start}-${state.prefs.currency.code}-${dailyTotals.sum().toLong()}",
                durationMs = 640,
                delayMs = 80L
            )
            val selectedIso = remember(selectedDayIndex, startMs) {
                val idx = selectedDayIndex ?: return@remember null
                if (startMs == null) null else utcMillisToIso(startMs + idx * 86_400_000L)
            }
            val selectedAmount = selectedDayIndex?.let { dailyTotals.getOrNull(it) } ?: 0.0

            StaggeredEntrance(index = 1, triggerKey = "${state.viewYear}-${state.viewMonth}") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_daily_chart")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.home_chart_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.text
                        )
                        if (selectedDayIndex != null && selectedIso != null) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = colors.card2,
                                border = BorderStroke(1.dp, colors.borderStrong),
                                modifier = Modifier.testTag("home_chart_tooltip")
                            ) {
                                Text(
                                    text = "${formatDisplayDate(selectedIso)} · ${formatInr(selectedAmount, hide)}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colors.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        } else if (maxDailySpending > 0.0) {
                            val peakIdx = dailyTotals.indexOf(maxDailySpending)
                            val peakIso = if (startMs != null) utcMillisToIso(startMs + peakIdx * 86_400_000L) else null
                            Text(
                                text = if (peakIso != null) {
                                    stringResource(
                                        R.string.home_chart_peak_fmt,
                                        formatDisplayDate(peakIso),
                                        formatInr(maxDailySpending, hide)
                                    )
                                } else {
                                    stringResource(R.string.home_chart_hint)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.textMuted,
                                maxLines = 1
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.home_chart_empty),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted,
                                maxLines = 1
                            )
                        }
                    }

                    val yLabelStyle = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontFeatureSettings = "tnum"
                    )
                    val displayMax = maxDailySpending.coerceAtLeast(100.0)
                    val maxLabel = if (hide) "••" else formatCompactInr(displayMax)
                    val midLabel = if (hide) "••" else formatCompactInr(displayMax / 2.0)
                    val minLabel = if (hide) "••" else zeroLabel
                    val baselineColor = colors.text.copy(alpha = 0.88f)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Tightly fits the longest Y-axis label, flush left with title & Confirmed text
                        Column(
                            modifier = Modifier
                                .width(IntrinsicSize.Max)
                                .height(136.dp)
                                .testTag("home_daily_chart_yaxis"),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.Start
                        ) {
                            Text(
                                text = maxLabel,
                                style = yLabelStyle,
                                color = colors.textMuted,
                                textAlign = TextAlign.Start,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = midLabel,
                                style = yLabelStyle,
                                color = colors.textMuted,
                                textAlign = TextAlign.Start,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = minLabel,
                                style = yLabelStyle,
                                color = colors.textMuted,
                                textAlign = TextAlign.Start,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Plot area + X-axis dates move together in remaining width
                        Column(modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(136.dp)
                            ) {
                                if (maxDailySpending <= 0.0) {
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("home_daily_chart_baseline")
                                    ) {
                                        val dotRadius = 3.dp.toPx()
                                        val lineStart = dotRadius
                                        val lineEnd = (size.width - dotRadius).coerceAtLeast(lineStart)
                                        val baselineY = size.height - 5.dp.toPx()

                                        drawLine(
                                            color = baselineColor,
                                            start = Offset(lineStart, baselineY),
                                            end = Offset(lineEnd, baselineY),
                                            strokeWidth = 2.dp.toPx()
                                        )
                                        val tickCount = 5
                                        for (i in 0 until tickCount) {
                                            val frac = i / (tickCount - 1).toFloat()
                                            val cx = lineStart + (lineEnd - lineStart) * frac
                                            drawCircle(
                                                color = baselineColor,
                                                radius = dotRadius,
                                                center = Offset(cx, baselineY)
                                            )
                                        }
                                    }
                                } else {
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .pointerInput(lastDay, dailyTotals) {
                                                fun pickIndex(x: Float): Int {
                                                    if (size.width <= 0 || lastDay <= 0) return 0
                                                    val frac = (x / size.width.toFloat()).coerceIn(0f, 0.9999f)
                                                    return (frac * lastDay).toInt().coerceIn(0, lastDay - 1)
                                                }
                                                detectTapGestures { offset ->
                                                    val idx = pickIndex(offset.x)
                                                    selectedDayIndex = if (selectedDayIndex == idx) null else idx
                                                }
                                            }
                                            .pointerInput(lastDay, dailyTotals) {
                                                fun pickIndex(x: Float): Int {
                                                    if (size.width <= 0 || lastDay <= 0) return 0
                                                    val frac = (x / size.width.toFloat()).coerceIn(0f, 0.9999f)
                                                    return (frac * lastDay).toInt().coerceIn(0, lastDay - 1)
                                                }
                                                detectHorizontalDragGestures(
                                                    onDragStart = { offset -> selectedDayIndex = pickIndex(offset.x) },
                                                    onHorizontalDrag = { change, _ ->
                                                        change.consume()
                                                        selectedDayIndex = pickIndex(change.position.x)
                                                    }
                                                )
                                            }
                                    ) {
                                        val w = size.width
                                        val h = size.height
                                        val topPad = 4f
                                        val botPad = 2f
                                        val usableH = (h - topPad - botPad).coerceAtLeast(1f)
                                        val baselineY = h - botPad

                                        // Horizontal grid lines at max, mid, 0
                                        for (i in 0..2) {
                                            val y = topPad + (usableH / 2f) * i
                                            drawLine(
                                                color = gridColor,
                                                start = Offset(0f, y),
                                                end = Offset(w, y),
                                                strokeWidth = if (i == 2) 2f else 1.25f,
                                                pathEffect = if (i < 2) PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) else null
                                            )
                                        }

                                        val count = lastDay.coerceAtLeast(1)
                                        val slotW = w / count
                                        val barW = (slotW * 0.72f).coerceIn(3f, 22f)
                                        val radius = CornerRadius(x = (barW / 2.2f).coerceAtMost(8f), y = (barW / 2.2f).coerceAtMost(8f))

                                        // Guide line for selected day
                                        selectedDayIndex?.let { sel ->
                                            val cx = sel * slotW + slotW / 2f
                                            drawLine(
                                                color = barGuideColor,
                                                start = Offset(cx, topPad),
                                                end = Offset(cx, baselineY),
                                                strokeWidth = 2f
                                            )
                                        }

                                        for (i in 0 until count) {
                                            val amt = dailyTotals.getOrElse(i) { 0.0 }
                                            if (amt <= 0.0) continue
                                            val ratio = (amt / chartMax).toFloat().coerceIn(0f, 1f)
                                            val barH = (usableH * ratio * barProgress).coerceAtLeast(if (barProgress > 0.1f) 4f else 0f)
                                            val left = i * slotW + (slotW - barW) / 2f
                                            val top = baselineY - barH
                                            val fill = when {
                                                selectedDayIndex == i -> barSelectedColor
                                                selectedDayIndex != null -> barDimColor
                                                else -> barColor
                                            }
                                            drawRoundRect(
                                                color = fill,
                                                topLeft = Offset(left, top),
                                                size = Size(barW, barH),
                                                cornerRadius = radius
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                listOf("1", "8", "15", "22", lastDay.toString()).forEach { day ->
                                    Text(
                                        text = day,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = colors.textMuted
                                    )
                                }
                            }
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

                val latestActivityByPerson = state.debts
                    .groupBy { it.personId }
                    .mapValues { (_, list) -> list.maxOfOrNull { it.createdAt } ?: 0L }
                val recent = state.people
                    .sortedByDescending { latestActivityByPerson[it.id] ?: it.createdAt }
                    .distinctBy { if (it.publicId.isNotBlank()) it.publicId.trim().uppercase() else it.id }
                    .take(4)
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
                            stats.confirmed < 0 -> "${stringResource(R.string.home_you_owe)} ${formatInr(abs(stats.confirmed), hide)}"
                            else -> stringResource(R.string.home_settled)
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
