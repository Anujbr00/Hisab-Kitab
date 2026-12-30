@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class
)

package com.example.ui.screens

import com.example.R
import com.example.data.principalRemaining
import com.example.data.schedule
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BillsTab
import com.example.data.LoanEntity
import com.example.data.SubscriptionEntity
import com.example.data.computeEmiSchedule
import com.example.data.formatDisplayDate
import com.example.data.formatInr
import com.example.ui.components.EmiLogoBadge
import com.example.ui.components.HisabCard
import com.example.ui.components.LocalReducedMotion
import com.example.ui.components.SegmentedControl
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.SubscriptionLogoBadge
import com.example.ui.components.pressClickable
import com.example.ui.theme.HisabTheme
import com.example.viewmodel.HisabUiState
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun BillsScreen(
    state: HisabUiState,
    onSelectBillsTab: (BillsTab) -> Unit,
    onAddClick: () -> Unit,
    onSkipSub: (SubscriptionEntity) -> Unit,
    onReverseSub: (SubscriptionEntity, String) -> Unit,
    onExtraPrincipal: (LoanEntity, Long, LoanEntity) -> Unit,
    onReverseEmi: (LoanEntity, com.example.data.ExpenseEntity) -> Unit,
    onMarkSubPaid: (SubscriptionEntity) -> Unit,
    onToggleSubPaused: (SubscriptionEntity) -> Unit,
    onUpdateSub: (SubscriptionEntity) -> Unit = {},
    onDeleteSub: (String) -> Unit,
    onMarkEmiPaid: (LoanEntity, Double) -> Unit,
    onUpdateLoan: (LoanEntity) -> Unit = {},
    onDeleteLoan: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    val haptics = LocalHapticFeedback.current
    val hide = state.prefs.hideAmounts
    val isSubs = state.billsTab == BillsTab.SUBS
    var editingSub by remember { mutableStateOf<SubscriptionEntity?>(null) }
    var editingLoan by remember { mutableStateOf<LoanEntity?>(null) }

    editingSub?.let { sub ->
        com.example.ui.sheets.EditSubscriptionSheet(
            sub = sub,
            onDismiss = { editingSub = null },
            onSave = { updated ->
                onUpdateSub(updated)
                editingSub = null
            },
            onDelete = { id ->
                onDeleteSub(id)
                editingSub = null
            }
        )
    }
    editingLoan?.let { loan ->
        com.example.ui.sheets.EditLoanSheet(
            loan = loan,
            onDismiss = { editingLoan = null },
            onSave = { updated ->
                onUpdateLoan(updated)
                editingLoan = null
            },
            onDelete = { id ->
                onDeleteLoan(id)
                editingLoan = null
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
        contentPadding = PaddingValues(start = dimensionResource(R.dimen.screen_gutter), end = dimensionResource(R.dimen.screen_gutter), top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Bills & EMIs",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.text
                )
                Button(
                    onClick = onAddClick,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primaryButtonBg,
                        contentColor = colors.primaryButtonFg
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("btn_add_bill")
                ) {
                    Text(text = "+ Add", style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            SegmentedControl(
                options = listOf("Subscriptions", "EMI Loans"),
                selectedIndex = if (isSubs) 0 else 1,
                onSelect = { onSelectBillsTab(if (it == 0) BillsTab.SUBS else BillsTab.EMIS) },
                testTagPrefix = "bills_seg"
            )
        }

        if (isSubs) {
            val activeSubs = state.subscriptions.filter { !it.paused }
            val monthlyTotal = activeSubs.sumOf { s ->
                when (s.cycle) {
                    "yearly" -> s.amount / 12.0
                    "quarterly" -> s.amount / 3.0
                    else -> s.amount
                }
            }.roundToLong()

            item {
                HisabCard(padding = 16.dp, cornerRadius = 20.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Monthly recurring", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = formatInr(monthlyTotal, hide),
                                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                                color = colors.text
                            )
                        }
                        Text(
                            text = "${activeSubs.size} active",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textMuted
                        )
                    }
                }
            }

            if (state.subscriptions.isEmpty()) {
                item {
                    HisabCard {
                        Text(
                            text = stringResource(R.string.bills_no_subs),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted
                        )
                    }
                }
            } else {
                items(state.subscriptions, key = { it.id }) { sub ->
                    HisabCard(
                        padding = 16.dp,
                        cornerRadius = 20.dp,
                        modifier = Modifier
                            .testTag("sub_card_${sub.id}")
                            .combinedClickable(
                                onClick = { editingSub = sub },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    editingSub = sub
                                }
                            )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SubscriptionLogoBadge(name = sub.name, size = 40.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sub.name + if (sub.paused) stringResource(R.string.bills_paused_suffix) else "",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (sub.paused) colors.textMuted else colors.text
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                val platformLocale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
                                Text(
                                    text = "${sub.cycle.replaceFirstChar { it.titlecase(platformLocale) }} · ${stringResource(R.string.bills_due_fmt, formatDisplayDate(sub.nextDue))}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textMuted
                                )
                            }
                            Text(
                                text = formatInr(sub.amount, hide),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = colors.text
                            )
                            com.example.ui.components.EntryMoreButton(
                                entryLabel = sub.name,
                                onClick = { editingSub = sub }
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        val recentPayment = state.expenses.filter { it.id.startsWith("sub_${sub.id}_") }
                            .maxByOrNull { it.id.substringAfterLast('_') }
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ActionPill(
                                label = stringResource(R.string.bills_skip_renewal),
                                bg = colors.card,
                                fg = colors.textMuted,
                                border = BorderStroke(1.dp, colors.border),
                                testTag = "skip_sub_${sub.id}",
                                onClick = { onSkipSub(sub) }
                            )
                            if (recentPayment != null && com.example.data.nextRenewal(sub, recentPayment.id.substringAfterLast('_')) == sub.nextDue) {
                                ActionPill(
                                    label = stringResource(R.string.bills_reverse_payment),
                                    bg = colors.card,
                                    fg = colors.textMuted,
                                    border = BorderStroke(1.dp, colors.border),
                                    testTag = "reverse_sub_${sub.id}",
                                    onClick = { onReverseSub(sub, recentPayment.id) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val largeCompact = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.5f && maxWidth < 300.dp
                            androidx.compose.foundation.layout.FlowRow(
                                maxItemsInEachRow = if (largeCompact) 2 else Int.MAX_VALUE,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ActionPill(
                                    label = stringResource(R.string.bills_mark_paid),
                                    bg = colors.primaryButtonBg,
                                    fg = colors.primaryButtonFg,
                                    testTag = "pay_sub_${sub.id}",
                                    onClick = { onMarkSubPaid(sub) }
                                )
                                ActionPill(
                                    label = stringResource(if (sub.paused) R.string.bills_resume else R.string.bills_pause),
                                    bg = colors.card2,
                                    fg = colors.text,
                                    testTag = "pause_sub_${sub.id}",
                                    onClick = { onToggleSubPaused(sub) }
                                )
                                ActionPill(
                                    label = stringResource(R.string.bills_delete),
                                    bg = colors.redSoft,
                                    fg = colors.red,
                                    testTag = "del_sub_${sub.id}",
                                    onClick = { onDeleteSub(sub.id) }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val remainingPrincipal = state.loans.sumOf { loan ->
                loan.principalRemaining() / 100.0
            }

            item {
                HisabCard(padding = 16.dp, cornerRadius = 20.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Remaining principal", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = formatInr(remainingPrincipal, hide),
                                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                                color = colors.text
                            )
                        }
                        Text(
                            text = "${state.loans.size} ${if (state.loans.size == 1) "loan" else "loans"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textMuted
                        )
                    }
                }
            }

            if (state.loans.isEmpty()) {
                item {
                    HisabCard {
                        Text(
                            text = "No EMI loans yet. Tap + Add to calculate a schedule.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted
                        )
                    }
                }
            } else {
                item {
                    Text(
                        text = "Hold any loan to edit",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                items(state.loans, key = { it.id }) { loan ->
                    val schedule = loan.schedule()
                    val nextRow = schedule.rows.getOrNull(loan.paidCount)
                    val remaining = (nextRow?.emi ?: 0.0) - loan.installmentPaid
                    var editingSchedule by remember(loan) { mutableStateOf(false) }
                    if (editingSchedule) com.example.ui.sheets.LenderScheduleDialog(loan, { editingSchedule = false }, onExtraPrincipal)
                    val targetProgress = (loan.paidCount.toFloat() / loan.tenure.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val reduced = LocalReducedMotion.current
                    val animatedProgress by animateFloatAsState(
                        targetValue = targetProgress,
                        animationSpec = tween(if (reduced) 0 else 600),
                        label = "emi_progress_${loan.id}"
                    )

                    StaggeredEntrance(index = 1, triggerKey = state.billsTab) {
                        HisabCard(
                            padding = 16.dp,
                            cornerRadius = 20.dp,
                            modifier = Modifier
                                .testTag("loan_card_${loan.id}")
                                .combinedClickable(
                                    onClick = { editingLoan = loan },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        editingLoan = loan
                                    }
                                )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EmiLogoBadge(size = 40.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = loan.name,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.text
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${loan.paidCount}/${loan.tenure} paid · ${loan.rate}% p.a. · Payoff ${formatDisplayDate(schedule.payoffDate)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textMuted
                                    )
                                }
                                Text(
                                    text = if (nextRow != null) formatInr(remaining, hide) else stringResource(R.string.people_settled),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (nextRow != null) colors.text else colors.green
                                )
                                com.example.ui.components.EntryMoreButton(
                                    entryLabel = loan.name,
                                    onClick = { editingLoan = loan }
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = colors.blue,
                                trackColor = colors.card3
                            )
                            val latest = com.example.data.latestInstallmentPayment(loan, state.expenses)
                            if (nextRow != null || latest != null) {
                                Spacer(modifier = Modifier.height(12.dp))
                                androidx.compose.foundation.layout.FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (nextRow != null) {
                                        ActionPill(
                                            label = "Extra principal payment",
                                            bg = colors.card,
                                            fg = colors.textMuted,
                                            border = BorderStroke(1.dp, colors.border),
                                            testTag = "extra_emi_${loan.id}",
                                            onClick = { editingSchedule = true }
                                        )
                                    }
                                    if (latest != null) {
                                        ActionPill(
                                            label = "Reverse latest payment",
                                            bg = colors.card,
                                            fg = colors.textMuted,
                                            border = BorderStroke(1.dp, colors.border),
                                            testTag = "reverse_emi_${loan.id}",
                                            onClick = { onReverseEmi(loan, latest) }
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            androidx.compose.foundation.layout.FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (nextRow != null) {
                                    ActionPill(
                                        label = "Mark EMI #${nextRow.index} paid",
                                        bg = colors.primaryButtonBg,
                                        fg = colors.primaryButtonFg,
                                        testTag = "pay_emi_${loan.id}",
                                        onClick = { onMarkEmiPaid(loan, remaining) }
                                    )
                                }
                                ActionPill(
                                    label = stringResource(R.string.bills_delete),
                                    bg = colors.redSoft,
                                    fg = colors.red,
                                    testTag = "del_emi_${loan.id}",
                                    onClick = { onDeleteLoan(loan.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionPill(
    label: String,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color,
    testTag: String,
    border: BorderStroke? = null,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = border,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .testTag(testTag)
            .pressClickable(pressedScale = 0.94f, onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = fg
            )
        }
    }
}
