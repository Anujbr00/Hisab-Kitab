package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.Composable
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
    onMarkSubPaid: (SubscriptionEntity) -> Unit,
    onToggleSubPaused: (SubscriptionEntity) -> Unit,
    onDeleteSub: (String) -> Unit,
    onMarkEmiPaid: (LoanEntity) -> Unit,
    onDeleteLoan: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    val hide = state.prefs.hideAmounts
    val isSubs = state.billsTab == BillsTab.SUBS

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 112.dp),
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
                            text = "No subscriptions yet. Tap + Add to track recurring bills.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted
                        )
                    }
                }
            } else {
                items(state.subscriptions, key = { it.id }) { sub ->
                    HisabCard(padding = 16.dp, cornerRadius = 20.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SubscriptionLogoBadge(name = sub.name, size = 40.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sub.name + if (sub.paused) " (Paused)" else "",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (sub.paused) colors.textMuted else colors.text
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${sub.cycle.replaceFirstChar { it.titlecase(Locale.getDefault()) }} · Due ${formatDisplayDate(sub.nextDue)}",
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
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ActionPill(
                                label = "Mark paid",
                                bg = colors.primaryButtonBg,
                                fg = colors.primaryButtonFg,
                                testTag = "pay_sub_${sub.id}",
                                onClick = { onMarkSubPaid(sub) }
                            )
                            ActionPill(
                                label = if (sub.paused) "Resume" else "Pause",
                                bg = colors.card2,
                                fg = colors.text,
                                testTag = "pause_sub_${sub.id}",
                                onClick = { onToggleSubPaused(sub) }
                            )
                            ActionPill(
                                label = "Delete",
                                bg = colors.redSoft,
                                fg = colors.red,
                                testTag = "del_sub_${sub.id}",
                                onClick = { onDeleteSub(sub.id) }
                            )
                        }
                    }
                }
            }
        } else {
            val remainingPrincipal = state.loans.sumOf { loan ->
                val sch = computeEmiSchedule(loan.principal, loan.rate, loan.tenure, loan.firstEmiDate)
                sch.rows.drop(loan.paidCount).sumOf { it.principal }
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
                items(state.loans, key = { it.id }) { loan ->
                    val schedule = computeEmiSchedule(loan.principal, loan.rate, loan.tenure, loan.firstEmiDate)
                    val nextRow = schedule.rows.getOrNull(loan.paidCount)
                    val targetProgress = (loan.paidCount.toFloat() / loan.tenure.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val reduced = LocalReducedMotion.current
                    val animatedProgress by animateFloatAsState(
                        targetValue = targetProgress,
                        animationSpec = tween(if (reduced) 0 else 600),
                        label = "emi_progress_${loan.id}"
                    )

                    StaggeredEntrance(index = 1, triggerKey = state.billsTab) {
                        HisabCard(padding = 16.dp, cornerRadius = 20.dp) {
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
                                    text = if (nextRow != null) formatInr(nextRow.emi, hide) else "Paid",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (nextRow != null) colors.text else colors.green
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
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (nextRow != null) {
                                    ActionPill(
                                        label = "Mark EMI #${nextRow.index} paid",
                                        bg = colors.primaryButtonBg,
                                        fg = colors.primaryButtonFg,
                                        testTag = "pay_emi_${loan.id}",
                                        onClick = { onMarkEmiPaid(loan) }
                                    )
                                }
                                ActionPill(
                                    label = "Delete",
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
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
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
