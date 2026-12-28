package com.example.data

import com.example.viewmodel.HisabUiState

data class UnassignedEntry(val table: String, val id: String, val title: String, val amount: Double)

fun HisabUiState.unassignedEntries(): List<UnassignedEntry> = buildList {
    debts.filter { it.currencyCode.isEmpty() }.forEach { add(UnassignedEntry("debts", it.id, it.note.ifBlank { it.date }, it.amount)) }
    expenses.filter { it.currencyCode.isEmpty() }.forEach { add(UnassignedEntry("expenses", it.id, it.note.ifBlank { it.date }, it.amount)) }
    loans.filter { it.currencyCode.isEmpty() }.forEach { add(UnassignedEntry("loans", it.id, it.name, it.principal)) }
    subscriptions.filter { it.currencyCode.isEmpty() }.forEach { add(UnassignedEntry("subscriptions", it.id, it.name, it.amount)) }
    groupItems.filter { it.currencyCode.isEmpty() }.forEach { add(UnassignedEntry("group_items", it.id, it.title, it.amount)) }
}

fun HisabUiState.inCurrency(code: String): HisabUiState = copy(
    outgoingCashPayments = debts.filter {
        it.dir in setOf("they_owe", "i_returned") && it.paymentCurrency.ifBlank { it.currencyCode } == code
    },
    debts = debts.filter { it.currencyCode == code } + linkedGroupDebts(groups, groupItems.filter { it.currencyCode == code }),
    expenses = expenses.filter { it.currencyCode == code },
    loans = loans.filter { it.currencyCode == code },
    subscriptions = subscriptions.filter { it.currencyCode == code },
    groupItems = (groupItems + groupRepayments(groups, groupItems, debts)).filter { it.currencyCode == code }
)

fun HisabUiState.restorePreview(backup: HisabBackup): String {
    var additions = 0
    var removals = 0
    val conflicts = mutableListOf<String>()
    fun <T> compare(label: String, live: List<T>, incoming: List<T>, id: (T) -> String) {
        val existing = live.associateBy(id)
        val provided = incoming.associateBy(id)
        additions += (provided.keys - existing.keys).size
        removals += (existing.keys - provided.keys).size
        for ((key, value) in provided) if (key in existing && existing[key] != value) conflicts.add("$label $key")
    }
    compare("Person", people, backup.people) { it.id }
    compare("Debt", debts, backup.debts) { it.id }
    compare("Expense", expenses, backup.expenses) { it.id }
    compare("Subscription", subscriptions, backup.subscriptions) { it.id }
    compare("Loan", loans, backup.loans) { it.id }
    compare("Group", groups, backup.groups) { it.id }
    compare("Group item", groupItems, backup.groupItems) { it.id }
    return buildString {
        appendLine("Target: ${prefs.signedInEmail.ifBlank { "Guest ledger on this device" }}")
        appendLine("Merge adds $additions entries and keeps ${conflicts.size} differing local entries.")
        if (conflicts.isNotEmpty()) appendLine(conflicts.joinToString(", ", limit = 5))
        appendLine("Replace also removes $removals entries and applies the backup copies of conflicts.")
        append(backup.summaryText())
    }
}
