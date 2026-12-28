package com.example.ui.sheets

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.example.data.*

@Composable
fun LenderScheduleDialog(loan: LoanEntity, close: () -> Unit, save: (LoanEntity, Long, LoanEntity) -> Unit) {
    var amount by remember { mutableStateOf("") }
    var schedule by remember { mutableStateOf("") }
    val minor = runCatching { amount.toBigDecimal().movePointRight(2).longValueExact() }.getOrDefault(0L)
    val revised = remember(loan, amount, schedule) { runCatching { loan.withLenderSchedule(minor, schedule) }.getOrNull() }
    AlertDialog(onDismissRequest = close, title = { Text("Extra principal payment") }, text = {
        Column {
            Text("Remaining principal: ${loan.currencyCode} ${loan.principalRemaining() / 100.0}")
            OutlinedTextField(amount, { amount = it }, label = { Text("Principal paid") }, singleLine = true)
            Text("Enter the lender’s remaining installments, one per line: date, principal, interest. Leave blank for full payoff.")
            OutlinedTextField(schedule, { schedule = it }, placeholder = { Text("2027-01-15,4400,600") },
                label = { Text("Revised schedule") }, maxLines = 6)
            if (minor > 0 && revised == null) Text("The revised principal must total ${(loan.principalRemaining() - minor) / 100.0}.")
        }
    }, confirmButton = { TextButton(enabled = revised != null, onClick = { revised?.let { save(loan, minor, it) }; close() }) { Text("Record") } },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } })
}
