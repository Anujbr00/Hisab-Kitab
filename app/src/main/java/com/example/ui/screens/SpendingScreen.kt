@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.dimensionResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.*
import com.example.data.categoryById
import com.example.data.formatInr
import com.example.data.monthLabel
import com.example.data.monthPrefix
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.HisabCard
import com.example.ui.components.LocalReducedMotion
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.WeeklyTrendChart
import com.example.ui.theme.HisabTheme
import com.example.viewmodel.HisabUiState

@Composable
fun SpendingScreen(
    state: HisabUiState,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onUpdateExpense: (ExpenseEntity) -> Unit = {},
    onDeleteExpense: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    val haptics = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current
    val hide = state.prefs.hideAmounts
    val prefix = monthPrefix(state.viewYear, state.viewMonth)
    val report = state.periodReport()
    val start = report.start
    val monthExpenses = report.entries
    val total = report.spending
    val cashPaid = report.cashPaid
    var selectedCategoryId by remember(start) { mutableStateOf<String?>(null) }
    var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }

    editingExpense?.let { exp ->
        com.example.ui.sheets.EditExpenseSheet(
            expense = exp,
            onDismiss = { editingExpense = null },
            onSave = { updated ->
                onUpdateExpense(updated)
                editingExpense = null
            },
            onDelete = { id ->
                onDeleteExpense(id)
                editingExpense = null
            }
        )
    }
    val weeklyTotals = MutableList(4) { 0.0 }
    monthExpenses.forEach { e ->
        val elapsed = (((isoToUtcMillis(e.date) ?: return@forEach) - (isoToUtcMillis(start) ?: return@forEach)) / 86400000).toInt()
        weeklyTotals[(elapsed / 7).coerceIn(0, 3)] += e.amount
    }

    val byCat = monthExpenses
        .groupBy { it.categoryId }
        .map { (catId, list) -> categoryById(catId) to list.sumOf { it.amount } }
        .filter { it.second > 0.0 }
        .sortedByDescending { it.second }
    val excludedCardPayments = state.expenses
        .filter { it.categoryId == "card_payment" && it.date >= report.start && it.date < report.end }
        .sumOf { it.amount }
    val roundedPcts = remember(byCat, total) {
        if (total <= 0.0 || byCat.isEmpty()) List(byCat.size) { 0 }
        else {
            val raw = byCat.map { (it.second / total) * 100.0 }
            val floors = raw.map { kotlin.math.floor(it).toInt() }.toMutableList()
            var rem = (100 - floors.sum()).coerceAtLeast(0)
            raw.indices
                .sortedByDescending { raw[it] - floors[it] }
                .take(rem)
                .forEach { floors[it] += 1 }
            floors
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
        contentPadding = PaddingValues(start = dimensionResource(R.dimen.screen_gutter), end = dimensionResource(R.dimen.screen_gutter), top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.spending_spent_in, monthLabel(state.viewMonth)),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = colors.textMuted
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPrevMonth,
                        modifier = Modifier.testTag("spend_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.action_prev_month),
                            tint = colors.textMuted
                        )
                    }
                    IconButton(
                        onClick = onNextMonth,
                        modifier = Modifier.testTag("spend_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.action_next_month),
                            tint = colors.textMuted
                        )
                    }
                }
            }
            Text(
                text = formatInr(total, hide),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 46.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = colors.text
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(
                    R.string.spending_cash_paid_from,
                    formatInr(cashPaid, hide),
                    formatDisplayDate(start)
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted
            )
        }

        item {
            StaggeredEntrance(index = 1, triggerKey = prefix) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.spending_monthly_trend),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.text
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    if (!hide) {
                        WeeklyTrendChart(weeklyTotals = weeklyTotals, animationKey = prefix)
                    }
                }
            }
        }

        item {
            StaggeredEntrance(index = 2, triggerKey = prefix) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.spending_by_category),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.text
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    HisabCard(modifier = Modifier.testTag("spending_category_breakdown_card")) {
                    CategoryDonutChart(
                        items = byCat,
                        total = total,
                        animationKey = "$prefix-${monthExpenses.size}-$total",
                        hideAmounts = hide,
                        selectedCategoryId = selectedCategoryId,
                        onSelectCategory = { selectedCategoryId = it },
                        maxLegendItems = 6
                    )

                    if (byCat.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        byCat.forEachIndexed { idx, (cat, amt) ->
                            val fraction = if (total > 0) (amt / total).toFloat().coerceIn(0f, 1f) else 0f
                            val pct = roundedPcts.getOrElse(idx) { 0 }
                            val isSelected = selectedCategoryId == cat.id
                            val rowBg by animateColorAsState(
                                targetValue = if (isSelected) colors.card2 else Color.Transparent,
                                animationSpec = tween(if (reducedMotion) 0 else 160),
                                label = "spend_cat_bg_${cat.id}"
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(rowBg)
                                    .clickable {
                                        selectedCategoryId = if (isSelected) null else cat.id
                                    }
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CategoryIconBadge(
                                    category = cat,
                                    size = 38.dp,
                                    iconSize = 19.dp,
                                    highlighted = isSelected
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cat.name,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = colors.text
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(colors.border)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(cat.color)
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatInr(amt, hide),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = colors.text
                                    )
                                    Text(
                                        text = "$pct%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = colors.textMuted
                                    )
                                }
                            }
                            if (idx < byCat.lastIndex) {
                                HorizontalDivider(color = colors.border, thickness = 1.dp)
                            }
                        }
                    }
                    if (excludedCardPayments > 0.0) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(
                                R.string.spending_card_excluded,
                                formatInr(excludedCardPayments, hide)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    }
                }
                }
            }
        }

        val visibleTransactions = monthExpenses
            .filter { selectedCategoryId == null || it.categoryId == selectedCategoryId }
            .sortedWith(compareByDescending<ExpenseEntity> { it.date }.thenByDescending { it.id })
        if (visibleTransactions.isNotEmpty()) {
            item {
                StaggeredEntrance(index = 3, triggerKey = prefix) {
                    HisabCard(modifier = Modifier.testTag("spending_transactions_card")) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.spending_transactions),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.text
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        visibleTransactions.forEachIndexed { idx, exp ->
                            val cat = categoryById(exp.categoryId)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .testTag("expense_row_${exp.id}")
                                    .combinedClickable(
                                        onClick = { editingExpense = exp },
                                        onLongClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            editingExpense = exp
                                        }
                                    )
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CategoryIconBadge(
                                    category = cat,
                                    size = 38.dp,
                                    iconSize = 19.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = exp.note.ifBlank { cat.name },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.text,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${cat.name} · ${formatDisplayDate(exp.date)} · ${exp.method}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textMuted,
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = formatInr(exp.amount, hide),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colors.text
                                )
                                com.example.ui.components.EntryMoreButton(
                                    entryLabel = exp.note.ifBlank { cat.name },
                                    onClick = { editingExpense = exp }
                                )
                            }
                            if (idx < visibleTransactions.lastIndex) {
                                HorizontalDivider(color = colors.border, thickness = 1.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}
