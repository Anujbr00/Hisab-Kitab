package com.example.data

import com.example.viewmodel.HisabUiState
import java.util.Locale

data class PeriodReport(val start: String, val end: String, val entries: List<ExpenseEntity>, val cashPaid: Double) {
    val spending = entries.sumOf { minorUnits(it.amount) } / 100.0
}

fun HisabUiState.periodReport(): PeriodReport {
    val start = "%s%02d".format(Locale.US, monthPrefix(viewYear, viewMonth), prefs.monthStartDay)
    val end = addMonthsIso(start, 1)
    fun includes(date: String) = date >= start && date < end
    val charges = expenses.filter { includes(it.date) }
    val groupCharges = groupItems.filter { it.mode == "expense" && includes(it.isoDate()) }
    val entries = charges.map { it.copy(amount = it.spending()) } + groupCharges.mapNotNull { item ->
        val share = item.shares()["You"] ?: return@mapNotNull null
        val category = when (item.category) {
            "Food and drinks" -> "food"
            "Rent" -> "rent"
            "Shopping" -> "shopping"
            "Transport" -> "transport"
            else -> "other"
        }
        ExpenseEntity(item.id, share / 100.0, item.isoDate(), category, item.title, currencyCode = item.currencyCode)
    }
    val cash = charges.filter { it.method != "Card" }.sumOf { minorUnits(it.amount) } +
        groupItems.filter { it.paidBy == "You" && includes(it.isoDate()) && !it.id.startsWith("repayment/") }
            .sumOf { minorUnits(it.amount) } +
        outgoingCashPayments.filter { includes(it.date) && it.method != "Card" }
            .sumOf { minorUnits(if (it.paymentCurrency.isBlank()) it.amount else it.paymentAmount) }
    return PeriodReport(start, end, entries, cash / 100.0)
}
