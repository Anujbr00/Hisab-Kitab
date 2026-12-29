package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
    var note by remember { mutableStateOf("") }
    val open = remember(entries, received) {
        openObligations(entries.filter { it.personId == person.id }, received)
    }
    val settledMinor = settled.minorOrZero()
    val paidMinor = if (paidCurrency == currency) settledMinor else paid.minorOrZero()
    val suggested = suggestAllocations(open, settledMinor)
    val overrides = remember(settled, received, open) { mutableStateMapOf<String, String>() }
    fun allocated(entry: OpenObligation) = overrides[entry.entry.id]?.minorOrZero() ?: suggested[entry.entry.id] ?: 0L
    val valid = settledMinor > 0 && paidMinor > 0 &&
        open.all { allocated(it) in 0..it.remaining } &&
        open.sumOf { allocated(it) } == settledMinor

    AppBottomSheet(
        title = "Record repayment",
        onDismiss = onClose
    ) {
        SegmentedControl(
            options = listOf("Received from ${person.name}", "Paid to ${person.name}"),
            selectedIndex = if (received) 0 else 1,
            onSelect = { received = it == 0 },
            testTagPrefix = "repay_dir"
        )
        AppTextField(
            value = settled,
            onValueChange = { settled = it },
            label = "Debt settled (${currency.code})",
            placeholder = "0",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            testTag = "repay_settled"
        )
        HisabDropdown(
            label = "Payment currency",
            items = AppCurrency.entries.toList(),
            selectedItem = paidCurrency,
            onSelect = { paidCurrency = it }
        )
        if (paidCurrency != currency) {
            AppTextField(
                value = paid,
                onValueChange = { paid = it },
                label = "Actual payment (${paidCurrency.code})",
                placeholder = "0",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            if (paidMinor > 0 && settledMinor > 0) {
                Text(
                    text = "1 ${currency.code} = ${"%.4f".format(paidMinor.toDouble() / settledMinor)} ${paidCurrency.code}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
            }
        }
        if (open.isNotEmpty()) {
            Text(
                text = "Allocate payment",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textMuted
            )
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
                                ?: ((suggested[obligation.entry.id] ?: 0L) / 100.0).toString(),
                            onValueChange = { overrides[obligation.entry.id] = it },
                            label = obligation.entry.note.ifBlank { obligation.entry.date },
                            supportingText = "Outstanding ${formatInr(obligation.remaining / 100.0)}",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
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
                open.forEach { if (allocated(it) > 0) allocations.put(it.entry.id, allocated(it)) }
                onRecord(
                    DebtEntity(
                        id = newUid("return"),
                        personId = person.id,
                        dir = if (received) "they_returned" else "i_returned",
                        amount = settledMinor / 100.0,
                        date = todayIso(),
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
            onClick = onClose
        )
    }
}

private fun String.minorOrZero(): Long {
    if (!matches(Regex("[0-9]{1,12}(\\.[0-9]{1,2})?"))) return 0
    return toBigDecimal().movePointRight(2).longValueExact()
}
