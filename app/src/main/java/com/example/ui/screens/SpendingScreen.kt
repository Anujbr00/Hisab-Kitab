package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.categoryById
import com.example.data.formatInr
import com.example.data.monthLabel
import com.example.data.monthPrefix
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.HisabCard
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.WeeklyTrendChart
import com.example.ui.theme.HisabTheme
import com.example.viewmodel.HisabUiState

@Composable
fun SpendingScreen(
    state: HisabUiState,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    val hide = state.prefs.hideAmounts
    val prefix = monthPrefix(state.viewYear, state.viewMonth)
    val monthExpenses = state.expenses.filter { it.date.startsWith(prefix) }
    val total = monthExpenses.sumOf { it.amount }

    val weeklyTotals = MutableList(4) { 0.0 }
    monthExpenses.forEach { e ->
        val day = e.date.split("-").getOrNull(2)?.toIntOrNull() ?: 1
        val bucket = when {
            day <= 7 -> 0
            day <= 14 -> 1
            day <= 21 -> 2
            else -> 3
        }
        weeklyTotals[bucket] += e.amount
    }

    val byCat = monthExpenses
        .groupBy { it.categoryId }
        .map { (catId, list) -> categoryById(catId) to list.sumOf { it.amount } }
        .sortedByDescending { it.second }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Spent in ${monthLabel(state.viewMonth)}",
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
                text = "${monthExpenses.size} ${if (monthExpenses.size == 1) "entry" else "entries"}",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted
            )
        }

        item {
            StaggeredEntrance(index = 1, triggerKey = prefix) {
                HisabCard {
                    Text(
                        text = "Monthly trend",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.text
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    WeeklyTrendChart(weeklyTotals = weeklyTotals, animationKey = prefix)
                }
            }
        }

        item {
            StaggeredEntrance(index = 2, triggerKey = prefix) {
                HisabCard {
                    Text(
                        text = "By category",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.text
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    CategoryDonutChart(items = byCat, total = total, animationKey = prefix)

                if (byCat.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    byCat.forEachIndexed { idx, (cat, amt) ->
                        val pct = if (total > 0) ((amt / total) * 100.0).toInt() else 0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(cat.color)
                                )
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.text
                                )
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
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                            }
                        }
                        if (idx < byCat.lastIndex) {
                            HorizontalDivider(color = colors.border, thickness = 1.dp)
                        }
                    }
                }
            }
            }
        }
    }
}
