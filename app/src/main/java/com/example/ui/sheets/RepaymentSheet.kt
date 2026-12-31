package com.example.ui.sheets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AppCurrency
import com.example.data.DebtEntity
import com.example.data.OpenObligation
import com.example.data.PersonEntity
import com.example.data.formatInr
import com.example.data.newUid
import com.example.data.openObligations
import com.example.data.suggestAllocations
import com.example.data.todayIso
import com.example.ui.components.AppBottomSheet
import com.example.ui.components.AppTextField
import com.example.ui.components.HisabDateField
import com.example.ui.components.HisabDropdown
import com.example.ui.components.PrimaryPillButton
import com.example.ui.components.SecondaryPillButton
import com.example.ui.components.SegmentedControl
import com.example.ui.theme.HisabTheme
import org.json.JSONObject

@Composable
fun RepaymentSheet(
    person: PersonEntity,
    entries: List<DebtEntity>,
    currency: AppCurrency,
    onClose: () -> Unit,
    onRecord: (DebtEntity) -> Unit
) {
    val colors = HisabTheme.colors
    var received by remember { mutableStateOf(true) }
    var paidCurrency by remember { mutableStateOf(currency) }
    var settled by remember { mutableStateOf("") }
    var paid by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(todayIso()) }
    var note by remember { mutableStateOf("") }
    var showSplitOverride by remember { mutableStateOf(false) }

    val open = remember(entries, received) {
        openObligations(entries.filter { it.personId == person.id }, received)
    }
    val totalOpenMinor = remember(open) { open.sumOf { it.remaining } }
    val settledMinor = settled.minorOrZero()
    val paidMinor = if (paidCurrency == currency) settledMinor else paid.minorOrZero()
    val suggested = remember(open, settledMinor) { suggestAllocations(open, settledMinor) }
    val overrides = remember(settled, received, open) { mutableStateMapOf<String, String>() }

    fun allocated(entry: OpenObligation): Long =
        if (showSplitOverride && open.size > 1) {
            overrides[entry.entry.id]?.minorOrZero() ?: suggested[entry.entry.id] ?: 0L
        } else {
            suggested[entry.entry.id] ?: 0L
        }

    val allocationSum = open.sumOf { allocated(it) }
    val exceedsOpen = settledMinor > 0 && open.isNotEmpty() && settledMinor > totalOpenMinor
    val valid = settledMinor > 0 && paidMinor > 0 &&
        open.isNotEmpty() &&
        open.all { allocated(it) in 0..it.remaining } &&
        allocationSum == settledMinor

    val amountHelper = when {
        open.isEmpty() -> "No open entries to settle in this direction."
        exceedsOpen -> "Max open balance is ${formatInr(totalOpenMinor / 100.0)}"
        else -> "Open balance: ${formatInr(totalOpenMinor / 100.0)}"
    }

    AppBottomSheet(
        title = "Record repayment",
        onDismiss = onClose
    ) {
        SegmentedControl(
            options = listOf("Received from ${person.name}", "Paid to ${person.name}"),
            selectedIndex = if (received) 0 else 1,
            onSelect = {
                received = it == 0
                showSplitOverride = false
            },
            testTagPrefix = "repay_dir"
        )
        AppTextField(
            value = settled,
            onValueChange = { settled = it },
            label = "Amount (${currency.code})",
            placeholder = "0",
            supportingText = amountHelper,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            testTag = "repay_settled"
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HisabDateField(
                label = "Date",
                dateIso = date,
                onDateSelected = { date = it },
                testTag = "repay_date_field",
                modifier = Modifier.weight(1f)
            )
            HisabDropdown(
                label = "Currency",
                items = AppCurrency.entries.toList(),
                selectedItem = paidCurrency,
                onSelect = { paidCurrency = it },
                modifier = Modifier.weight(1f)
            )
        }
        if (paidCurrency != currency) {
            AppTextField(
                value = paid,
                onValueChange = { paid = it },
                label = "Actual payment (${paidCurrency.code})",
                placeholder = "0",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                testTag = "repay_paid_amount"
            )
            if (paidMinor > 0 && settledMinor > 0) {
                Text(
                    text = "1 ${currency.code} = ${"%.4f".format(paidMinor.toDouble() / settledMinor)} ${paidCurrency.code}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
            }
        }
        if (open.size > 1) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.card,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .testTag("repay_split_toggle")
                    .clickable { showSplitOverride = !showSplitOverride }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Split across ${open.size} entries (auto oldest first)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textMuted,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (showSplitOverride) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = if (showSplitOverride) "Hide split" else "Customize split",
                        tint = colors.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            AnimatedVisibility(visible = showSplitOverride) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.card,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        open.forEach { obligation ->
                            AppTextField(
                                value = overrides[obligation.entry.id]
                                    ?: formatMinorInput(suggested[obligation.entry.id] ?: 0L),
                                onValueChange = { overrides[obligation.entry.id] = it },
                                label = obligation.entry.note.ifBlank { obligation.entry.date },
                                supportingText = "Outstanding ${formatInr(obligation.remaining / 100.0)}",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                            )
                        }
                        if (settledMinor > 0 && allocationSum != settledMinor) {
                            Text(
                                text = "Split total must equal ${formatInr(settledMinor / 100.0)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.red
                            )
                        }
                    }
                }
            }
        }
        AppTextField(
            value = note,
            onValueChange = { note = it },
            label = "Note (optional)",
            placeholder = "UPI, cash, bank transfer..."
        )
        Spacer(modifier = Modifier.height(6.dp))
        PrimaryPillButton(
            text = "Record payment",
            enabled = valid,
            testTag = "repay_submit",
            onClick = {
                val allocations = JSONObject()
                open.forEach {
                    val share = allocated(it)
                    if (share > 0) allocations.put(it.entry.id, share)
                }
                onRecord(
                    DebtEntity(
                        id = newUid("return"),
                        personId = person.id,
                        dir = if (received) "they_returned" else "i_returned",
                        amount = settledMinor / 100.0,
                        date = date,
                        note = note.ifBlank { "Repayment" },
                        currencyCode = currency.code,
                        paymentCurrency = paidCurrency.code,
                        paymentAmount = paidMinor / 100.0,
                        allocationJson = allocations.toString()
                    )
                )
                onClose()
            }
        )
        SecondaryPillButton(
            text = "Cancel",
            onClick = onClose,
            testTag = "repay_cancel"
        )
    }
}

private fun formatMinorInput(minor: Long): String {
    if (minor <= 0L) return "0"
    val whole = minor / 100
    val frac = minor % 100
    return if (frac == 0L) whole.toString() else "$whole.${frac.toString().padStart(2, '0').trimEnd('0')}"
}

private fun String.minorOrZero(): Long {
    if (!matches(Regex("[0-9]{1,12}(\\.[0-9]{1,2})?"))) return 0
    return toBigDecimal().movePointRight(2).longValueExact()
}
