package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.daysInMonth
import com.example.data.filterExportData
import com.example.data.monthLabel
import com.example.data.todayIso
import com.example.ui.components.SegmentedControl
import com.example.ui.theme.HisabTheme
import com.example.viewmodel.HisabUiState
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

private enum class CsvRangeMode(val label: String) {
    ALL("All time"),
    MONTH("Month"),
    CUSTOM("Custom")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CsvExportFilterSheet(
    state: HisabUiState,
    onDismiss: () -> Unit,
    onExport: (startIso: String?, endIso: String?, rangeLabel: String) -> Unit
) {
    val colors = HisabTheme.colors
    var modeIdx by remember { mutableIntStateOf(0) }
    val mode = CsvRangeMode.entries[modeIdx]

    var selectedYear by remember { mutableIntStateOf(state.viewYear) }
    var selectedMonth by remember { mutableIntStateOf(state.viewMonth) }

    var customStartIso by remember { mutableStateOf(todayIso(-30)) }
    var customEndIso by remember { mutableStateOf(todayIso(0)) }
    var pickingStart by remember { mutableStateOf<Boolean?>(null) }

    val (startIso, endIso, rangeLabel) = remember(mode, selectedYear, selectedMonth, customStartIso, customEndIso) {
        when (mode) {
            CsvRangeMode.ALL -> Triple(null, null, "All time")
            CsvRangeMode.MONTH -> {
                val lastDay = daysInMonth(selectedYear, selectedMonth)
                val s = "%04d-%02d-01".format(Locale.US, selectedYear, selectedMonth + 1)
                val e = "%04d-%02d-%02d".format(Locale.US, selectedYear, selectedMonth + 1, lastDay)
                val label = "${monthLabel(selectedMonth)} $selectedYear"
                Triple(s, e, label)
            }
            CsvRangeMode.CUSTOM -> Triple(customStartIso, customEndIso, "$customStartIso to $customEndIso")
        }
    }

    val isInvalidRange = mode == CsvRangeMode.CUSTOM && customEndIso < customStartIso
    val preview = remember(state.debts, state.expenses, state.subscriptions, state.loans, state.groupItems, startIso, endIso, isInvalidRange) {
        if (isInvalidRange) null
        else filterExportData(
            debts = state.debts,
            expenses = state.expenses,
            subscriptions = state.subscriptions,
            loans = state.loans,
            groupItems = state.groupItems,
            startDateIso = startIso,
            endDateIso = endIso
        )
    }

    val canExport = !isInvalidRange && (preview?.totalCount ?: 0) > 0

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
        ) {
            Text(
                text = stringResource(R.string.csv_export_title),
                style = MaterialTheme.typography.titleLarge,
                color = colors.text
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.csv_export_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted
            )
            Spacer(modifier = Modifier.height(16.dp))

            SegmentedControl(
                options = CsvRangeMode.entries.map { it.label },
                selectedIndex = modeIdx,
                onSelect = { modeIdx = it },
                trackColor = colors.card,
                trackBorder = BorderStroke(1.dp, colors.border),
                testTagPrefix = "csv_range_mode"
            )

            Spacer(modifier = Modifier.height(16.dp))

            when (mode) {
                CsvRangeMode.ALL -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.card,
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Exports all recorded expenses, debts, subscriptions, EMI loans, and group items.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                CsvRangeMode.MONTH -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.card,
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = {
                                    if (selectedMonth == 0) {
                                        selectedMonth = 11
                                        selectedYear -= 1
                                    } else {
                                        selectedMonth -= 1
                                    }
                                },
                                modifier = Modifier.testTag("csv_prev_month_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = stringResource(R.string.action_prev_month),
                                    tint = colors.text
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${monthLabel(selectedMonth)} $selectedYear",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.text
                                )
                                Text(
                                    text = "$startIso to $endIso",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = colors.textMuted
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (selectedMonth == 11) {
                                        selectedMonth = 0
                                        selectedYear += 1
                                    } else {
                                        selectedMonth += 1
                                    }
                                },
                                modifier = Modifier.testTag("csv_next_month_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = stringResource(R.string.action_next_month),
                                    tint = colors.text
                                )
                            }
                        }
                    }
                }

                CsvRangeMode.CUSTOM -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DateFieldButton(
                            label = stringResource(R.string.csv_export_from),
                            dateIso = customStartIso,
                            onClick = { pickingStart = true },
                            testTag = "csv_from_date_btn",
                            modifier = Modifier.weight(1f)
                        )
                        DateFieldButton(
                            label = stringResource(R.string.csv_export_to),
                            dateIso = customEndIso,
                            onClick = { pickingStart = false },
                            testTag = "csv_to_date_btn",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (isInvalidRange) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.csv_export_invalid_range),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.red
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Live match summary
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.card2,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isInvalidRange) {
                        stringResource(R.string.csv_export_invalid_range)
                    } else {
                        preview?.summaryText() ?: ""
                    },
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (canExport) colors.text else colors.textMuted,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = {
                    onExport(startIso, endIso, rangeLabel)
                    onDismiss()
                },
                enabled = canExport,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primaryButtonBg,
                    contentColor = colors.primaryButtonFg,
                    disabledContainerColor = colors.primaryButtonBg.copy(alpha = 0.3f),
                    disabledContentColor = colors.primaryButtonFg.copy(alpha = 0.5f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("csv_export_confirm_btn")
            ) {
                Text(
                    text = stringResource(R.string.csv_export_action),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }

    pickingStart?.let { isStart ->
        val initialMillis = isoToUtcMillis(if (isStart) customStartIso else customEndIso)
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { pickingStart = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = pickerState.selectedDateMillis?.let { utcMillisToIso(it) }
                        if (picked != null) {
                            if (isStart) customStartIso = picked else customEndIso = picked
                        }
                        pickingStart = null
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { pickingStart = null }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun DateFieldButton(
    label: String,
    dateIso: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.card,
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.CalendarMonth,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
                Text(
                    text = dateIso,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colors.text
                )
            }
        }
    }
}

private fun isoToUtcMillis(iso: String): Long? {
    val parts = iso.split("-").mapNotNull { it.toIntOrNull() }
    if (parts.size != 3) return null
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(parts[0], parts[1] - 1, parts[2], 0, 0, 0)
    }
    return cal.timeInMillis
}

private fun utcMillisToIso(millis: Long): String {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = millis
    }
    return "%04d-%02d-%02d".format(
        Locale.US,
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH)
    )
}
