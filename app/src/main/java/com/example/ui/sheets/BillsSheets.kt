package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.computeEmiSchedule
import com.example.data.formatDisplayDate
import com.example.data.formatInr
import com.example.data.todayIso
import com.example.ui.components.HisabCard
import com.example.ui.components.HisabDateField
import com.example.ui.components.HisabLabeledField
import com.example.ui.components.PopularSubscriptions
import com.example.ui.components.SegmentedControl
import com.example.ui.components.SubscriptionLogoBadge
import com.example.ui.components.matchSubscriptionId
import com.example.ui.theme.HisabTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewSubscriptionSheet(
    onDismiss: () -> Unit,
    onSave: (name: String, amount: Double, cycle: String, nextDue: String) -> Unit
) {
    val colors = HisabTheme.colors
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var cycleIdx by remember { mutableStateOf(0) }
    val cycles = listOf("monthly", "quarterly", "yearly")
    var nextDue by remember { mutableStateOf(todayIso(30)) }
    val matchedPresetId = remember(name) { matchSubscriptionId(name) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.elevated
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text("Add subscription", style = MaterialTheme.typography.titleLarge, color = colors.text)
            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.sub_quick_select_label),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textMuted
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PopularSubscriptions.forEach { preset ->
                    val selected = matchedPresetId == preset.id
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) colors.card2 else colors.card,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) colors.primaryButtonBg else colors.border
                        ),
                        modifier = Modifier
                            .width(86.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .testTag("sub_preset_${preset.id}")
                            .clickable {
                                name = preset.name
                                amount = if (preset.defaultAmount % 1.0 == 0.0) {
                                    preset.defaultAmount.toInt().toString()
                                } else {
                                    preset.defaultAmount.toString()
                                }
                                cycleIdx = cycles.indexOf(preset.cycle).coerceAtLeast(0)
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            SubscriptionLogoBadge(
                                name = preset.name,
                                presetId = preset.id,
                                size = 38.dp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = preset.shortName,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "${formatInr(preset.defaultAmount)}${preset.cycleSuffix}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.textMuted,
                                maxLines = 1,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HisabLabeledField(
                label = "Name",
                value = name,
                onValueChange = { name = it },
                placeholder = "Netflix",
                leadingIcon = if (name.isNotBlank()) {
                    {
                        SubscriptionLogoBadge(
                            name = name,
                            presetId = matchedPresetId,
                            size = 28.dp
                        )
                    }
                } else null,
                inputTestTag = "sub_name_input"
            )
            Spacer(modifier = Modifier.height(12.dp))
            HisabLabeledField(
                label = "Amount (${com.example.ui.theme.LocalAppCurrency.current.symbol})",
                value = amount,
                onValueChange = { amount = it },
                placeholder = "199",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                inputTestTag = "sub_amount_input"
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Cycle",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            SegmentedControl(
                options = listOf("Monthly", "Quarterly", "Yearly"),
                selectedIndex = cycleIdx,
                onSelect = { cycleIdx = it }
            )
            Spacer(modifier = Modifier.height(12.dp))
            HisabDateField(
                label = "Next due date",
                dateIso = nextDue,
                onDateSelected = { nextDue = it },
                testTag = "sub_due_date_field"
            )
            Spacer(modifier = Modifier.height(18.dp))
            val parsedAmt = amount.toDoubleOrNull() ?: 0.0
            Button(
                onClick = { onSave(name, parsedAmt, cycles[cycleIdx], nextDue); onDismiss() },
                enabled = name.isNotBlank() && parsedAmt > 0.0,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primaryButtonBg,
                    contentColor = colors.primaryButtonFg,
                    disabledContainerColor = colors.card3,
                    disabledContentColor = colors.text.copy(alpha = 0.65f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sub_save_btn")
            ) {
                Text("Save subscription", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewEmiLoanSheet(
    onDismiss: () -> Unit,
    onSave: (name: String, principal: Double, rate: Double, tenure: Int, firstDate: String, paidCount: Int) -> Unit,
    asOfDateIso: String = todayIso()
) {
    val colors = HisabTheme.colors
    val currencySymbol = com.example.ui.theme.LocalAppCurrency.current.symbol
    var name by remember { mutableStateOf("") }
    var principal by remember { mutableStateOf("80000") }
    var monthlyEmi by remember { mutableStateOf("7052") }
    var tenure by remember { mutableStateOf("12") }
    var firstDate by remember { mutableStateOf(todayIso(7)) }

    val pVal = principal.toDoubleOrNull() ?: 0.0
    val emiVal = monthlyEmi.toDoubleOrNull() ?: 0.0
    val tVal = (tenure.toIntOrNull() ?: 0).coerceIn(0, 360)
    val safeTenure = tVal.coerceAtLeast(1)
    val minEmi = if (pVal > 0.0 && tVal >= 1) kotlin.math.ceil(pVal / safeTenure) else 0.0
    val totalPayable = emiVal * safeTenure
    val emiTooLow = pVal > 0.0 && tVal >= 1 && emiVal > 0.0 && totalPayable < pVal - 0.01
    val impliedRate = remember(pVal, emiVal, safeTenure, emiTooLow) {
        if (pVal > 0.0 && emiVal > 0.0 && !emiTooLow) {
            com.example.data.solveAnnualRateFromEmi(pVal, emiVal, safeTenure)
        } else {
            0.0
        }
    }
    val totalInterest = if (pVal > 0.0 && emiVal > 0.0 && !emiTooLow) {
        (totalPayable - pVal).coerceAtLeast(0.0)
    } else {
        0.0
    }
    val preview = remember(pVal, impliedRate, safeTenure, firstDate) {
        computeEmiSchedule(pVal, impliedRate, safeTenure, firstDate)
    }
    val autoPaidCount = remember(firstDate, safeTenure, asOfDateIso) {
        com.example.data.countPaidEmisThroughDate(firstDate, safeTenure, asOfDateIso)
    }
    val upcomingRows = remember(preview, autoPaidCount) {
        val remaining = preview.rows.drop(autoPaidCount)
        if (remaining.isNotEmpty()) remaining.take(3) else preview.rows.takeLast(3)
    }
    val rateLabel = remember(impliedRate) {
        val rounded = if (impliedRate % 1.0 == 0.0) {
            impliedRate.toInt().toString()
        } else {
            "%.2f".format(java.util.Locale.US, impliedRate).trimEnd('0').trimEnd('.')
        }
        "$rounded% p.a."
    }
    val canSave = name.isNotBlank() && pVal > 0.0 && emiVal > 0.0 && tVal >= 1 && !emiTooLow

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.elevated
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text("Add EMI loan", style = MaterialTheme.typography.titleLarge, color = colors.text)
            Spacer(modifier = Modifier.height(14.dp))
            HisabLabeledField(
                label = "Loan name",
                value = name,
                onValueChange = { name = it },
                placeholder = "Bike loan",
                inputTestTag = "emi_name_input"
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HisabLabeledField(
                    label = "Principal ($currencySymbol)",
                    value = principal,
                    onValueChange = { principal = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    inputTestTag = "emi_principal_input",
                    modifier = Modifier.weight(1f)
                )
                HisabLabeledField(
                    label = "Monthly EMI ($currencySymbol)",
                    value = monthlyEmi,
                    onValueChange = { monthlyEmi = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    inputTestTag = "emi_amount_input",
                    modifier = Modifier.weight(1f)
                )
            }
            if (emiTooLow) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "EMI must be at least ${formatInr(minEmi)} for $safeTenure months",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.red,
                    modifier = Modifier.testTag("emi_error_text")
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HisabLabeledField(
                    label = "Tenure (months)",
                    value = tenure,
                    onValueChange = { tenure = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    inputTestTag = "emi_tenure_input",
                    modifier = Modifier.weight(1f)
                )
                HisabDateField(
                    label = "First EMI date",
                    dateIso = firstDate,
                    onDateSelected = { firstDate = it },
                    testTag = "emi_first_date_field",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            HisabCard(padding = 14.dp, cornerRadius = 18.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Interest rate", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                        Text(
                            text = if (pVal > 0.0 && emiVal > 0.0 && !emiTooLow) rateLabel else "—",
                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                            color = colors.text,
                            modifier = Modifier.testTag("emi_calculated_rate")
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Total interest", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                        Text(
                            text = if (pVal > 0.0 && emiVal > 0.0 && !emiTooLow) formatInr(totalInterest) else "—",
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = colors.amber,
                            modifier = Modifier.testTag("emi_total_interest")
                        )
                    }
                }
                if (autoPaidCount > 0 && tVal >= 1) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (autoPaidCount >= safeTenure) {
                            "All $safeTenure EMIs will be marked paid"
                        } else {
                            "$autoPaidCount of $safeTenure EMIs will be marked paid"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.green,
                        modifier = Modifier.testTag("emi_auto_paid_text")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = colors.border)
                Spacer(modifier = Modifier.height(6.dp))
                upcomingRows.forEach { r ->
                    val statusSuffix = if (r.index <= autoPaidCount) " · Paid" else ""
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "#${r.index} · ${formatDisplayDate(r.date)}$statusSuffix",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (r.index <= autoPaidCount) colors.green else colors.textMuted
                        )
                        Text(
                            "Bal ${formatInr(r.balance)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.text
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = { onSave(name, pVal, impliedRate, safeTenure, firstDate, autoPaidCount); onDismiss() },
                enabled = canSave,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primaryButtonBg,
                    contentColor = colors.primaryButtonFg,
                    disabledContainerColor = colors.card3,
                    disabledContentColor = colors.text.copy(alpha = 0.65f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("emi_save_btn")
            ) {
                Text("Save EMI loan", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}
