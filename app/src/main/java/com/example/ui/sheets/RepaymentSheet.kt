package com.example.ui.sheets

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.HisabDropdown

@Composable
fun RepaymentSheet(person: PersonEntity, entries: List<DebtEntity>, currency: AppCurrency, onClose: () -> Unit,
                   onRecord: (DebtEntity) -> Unit) {
    var received by remember { mutableStateOf(true) }
    var paidCurrency by remember { mutableStateOf(currency) }
    var settled by remember { mutableStateOf("") }
    var paid by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val open = remember(entries, received) { openObligations(entries.filter { it.personId == person.id }, received) }
    val settledMinor = settled.minorOrZero()
    val paidMinor = if (paidCurrency == currency) settledMinor else paid.minorOrZero()
    val suggested = suggestAllocations(open, settledMinor)
    val overrides = remember(settled, received, open) { mutableStateMapOf<String, String>() }
    fun allocated(entry: OpenObligation) = overrides[entry.entry.id]?.minorOrZero() ?: suggested[entry.entry.id] ?: 0L
    val valid = settledMinor > 0 && paidMinor > 0 && open.all { allocated(it) in 0..it.remaining } &&
        open.sumOf { allocated(it) } == settledMinor
    AlertDialog(onDismissRequest = onClose, title = { Text("Record repayment") }, text = {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                TextButton(onClick = { received = !received }) { Text(if (received) "Received from ${person.name} ⇄" else "Paid to ${person.name} ⇄") }
                OutlinedTextField(settled, { settled = it }, label = { Text("Debt settled (${currency.code})") }, singleLine = true)
                HisabDropdown("Payment currency", AppCurrency.entries.toList(), paidCurrency, { paidCurrency = it })
                if (paidCurrency != currency) {
                    OutlinedTextField(paid, { paid = it }, label = { Text("Actual payment (${paidCurrency.code})") }, singleLine = true)
                    if (paidMinor > 0 && settledMinor > 0) Text("1 ${currency.code} = ${"%.4f".format(paidMinor.toDouble() / settledMinor)} ${paidCurrency.code}")
                }
                Text("Allocate payment")
            }
            items(open, key = { it.entry.id }) { obligation ->
                OutlinedTextField(overrides[obligation.entry.id] ?: ((suggested[obligation.entry.id] ?: 0L) / 100.0).toString(),
                    { overrides[obligation.entry.id] = it }, singleLine = true,
                    label = { Text(obligation.entry.note.ifBlank { obligation.entry.date }) },
                    supportingText = { Text("Outstanding ${formatInr(obligation.remaining / 100.0)}") })
            }
            item { OutlinedTextField(note, { note = it }, label = { Text("Note") }) }
        }
    }, confirmButton = { TextButton(enabled = valid, onClick = {
        val allocations = org.json.JSONObject()
        open.forEach { if (allocated(it) > 0) allocations.put(it.entry.id, allocated(it)) }
        onRecord(DebtEntity(newUid("return"), person.id, if (received) "they_returned" else "i_returned",
            settledMinor / 100.0, todayIso(), note.ifBlank { "Repayment" }, currencyCode = currency.code,
            paymentCurrency = paidCurrency.code, paymentAmount = paidMinor / 100.0, allocationJson = allocations.toString()))
        onClose()
    }) { Text("Record payment") } }, dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } })
}

private fun String.minorOrZero(): Long {
    if (!matches(Regex("[0-9]{1,12}(\\.[0-9]{1,2})?"))) return 0
    return toBigDecimal().movePointRight(2).longValueExact()
}
