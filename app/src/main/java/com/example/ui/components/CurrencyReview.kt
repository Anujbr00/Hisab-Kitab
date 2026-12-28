package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.*

@Composable
fun CurrencyReview(entries: List<UnassignedEntry>, default: AppCurrency, onDismiss: () -> Unit,
                   onAssign: (List<UnassignedEntry>, AppCurrency) -> Unit) {
    var currency by remember { mutableStateOf(default) }
    var selection by remember(entries) { mutableStateOf(entries.toSet()) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Assign currency") }, text = {
        Column {
            Text("Older entries have no saved currency. Choose which entries belong together.")
            Row { AppCurrency.entries.forEach { c ->
                TextButton(onClick = { currency = c }) { Text(if (currency == c) "✓ ${c.code}" else c.code) }
            } }
            TextButton(onClick = { selection = if (selection.isEmpty()) entries.toSet() else emptySet() }) {
                Text(if (selection.isEmpty()) "Select all" else "Clear selection")
            }
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                items(entries, key = { it.table + it.id }) { e ->
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(e in selection, { selection = if (it) selection + e else selection - e })
                        Text("${e.title} · ${e.amount}")
                    }
                }
            }
        }
    }, confirmButton = { TextButton(enabled = selection.isNotEmpty(), onClick = {
        onAssign(selection.toList(), currency); onDismiss()
    }) { Text("Assign ${currency.code} to ${selection.size}") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Later") } })
}
