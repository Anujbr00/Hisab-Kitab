package com.example.data

import java.text.DecimalFormat
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

fun newUid(prefix: String = "hk"): String =
    "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(10)}"

fun todayIso(offsetDays: Int = 0): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, offsetDays)
    return "%04d-%02d-%02d".format(
        Locale.US,
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH)
    )
}

fun dateInCurrentMonth(day: Int): String {
    val cal = Calendar.getInstance()
    val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val clamped = day.coerceIn(1, maxDay)
    return "%04d-%02d-%02d".format(
        Locale.US,
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        clamped
    )
}

fun daysInMonth(year: Int, monthZeroBased: Int): Int {
    val cal = Calendar.getInstance()
    cal.clear()
    cal.set(Calendar.YEAR, year)
    cal.set(Calendar.MONTH, monthZeroBased)
    cal.set(Calendar.DAY_OF_MONTH, 1)
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
}

fun monthLabel(monthZeroBased: Int): String {
    val cal = Calendar.getInstance()
    cal.clear()
    cal.set(Calendar.YEAR, 2026)
    cal.set(Calendar.MONTH, monthZeroBased.coerceIn(0, 11))
    cal.set(Calendar.DAY_OF_MONTH, 1)
    return cal.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale.getDefault()) ?: "Month"
}

fun monthPrefix(year: Int, monthZeroBased: Int): String =
    "%04d-%02d-".format(Locale.US, year, monthZeroBased + 1)

fun addMonthsIso(isoDate: String, monthsToAdd: Int): String {
    val parts = isoDate.split("-").mapNotNull { it.toIntOrNull() }
    val cal = Calendar.getInstance()
    if (parts.size == 3) {
        cal.set(parts[0], parts[1] - 1, parts[2])
    }
    cal.add(Calendar.MONTH, monthsToAdd)
    return "%04d-%02d-%02d".format(
        Locale.US,
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH)
    )
}

fun daysUntilIso(isoDate: String): Int? {
    val parts = isoDate.split("-").mapNotNull { it.toIntOrNull() }
    if (parts.size != 3) return null
    val today = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val target = Calendar.getInstance().apply {
        clear()
        set(parts[0], parts[1] - 1, parts[2], 0, 0, 0)
    }
    val diffMs = target.timeInMillis - today.timeInMillis
    return kotlin.math.round(diffMs.toDouble() / 86_400_000.0).toInt()
}

fun formatDisplayDate(isoDate: String): String {
    val parts = isoDate.trim().split("-").mapNotNull { it.toIntOrNull() }
    if (parts.size != 3) return isoDate
    val cal = Calendar.getInstance().apply {
        clear()
        set(parts[0], (parts[1] - 1).coerceIn(0, 11), parts[2].coerceIn(1, 31))
    }
    val mon = cal.getDisplayName(Calendar.MONTH, Calendar.SHORT, Locale.getDefault()) ?: return isoDate
    return "${parts[2]} $mon ${parts[0]}"
}

fun isoToUtcMillis(iso: String): Long? {
    val parts = iso.trim().split("-").mapNotNull { it.toIntOrNull() }
    if (parts.size != 3) return null
    val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(parts[0], (parts[1] - 1).coerceIn(0, 11), parts[2].coerceIn(1, 31), 0, 0, 0)
    }
    return cal.timeInMillis
}

fun utcMillisToIso(millis: Long): String {
    val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = millis
    }
    return "%04d-%02d-%02d".format(
        Locale.US,
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH)
    )
}

fun formatDueLabel(isoDate: String): String {
    val days = daysUntilIso(isoDate) ?: return "Due ${formatDisplayDate(isoDate)}"
    return when {
        days < -1 -> "Overdue ${-days}d"
        days == -1 -> "Overdue 1d"
        days == 0 -> "Due today"
        days == 1 -> "Due tomorrow"
        days <= 14 -> "Due in ${days}d"
        else -> "Due ${formatDisplayDate(isoDate)}"
    }
}

object CurrencyConfig {
    @Volatile
    var current: AppCurrency = AppCurrency.INR

    val symbol: String
        get() = current.symbol

    val code: String
        get() = current.code
}

private val indianLocale = Locale.Builder().setLanguage("en").setRegion("IN").build()

fun formatInr(amount: Double, hide: Boolean = false, showSign: Boolean = false, cur: AppCurrency = CurrencyConfig.current): String {
    if (hide) return "${cur.symbol}••••"
    val absVal = abs(amount)
    val nf = if (cur == AppCurrency.INR) {
        (NumberFormat.getNumberInstance(indianLocale) as DecimalFormat).apply {
            applyPattern("#,##,##0.##")
        }
    } else {
        (NumberFormat.getNumberInstance(Locale.US) as DecimalFormat).apply {
            applyPattern("#,##0.##")
        }
    }
    val formatted = nf.format(absVal)
    val sign = when {
        amount < 0 -> "−"
        showSign && amount > 0 -> "+"
        else -> ""
    }
    return "${sign}${cur.symbol}$formatted"
}

fun formatInr(amount: Long, hide: Boolean = false, showSign: Boolean = false): String =
    formatInr(amount.toDouble(), hide, showSign)

fun formatCompactInr(amount: Double): String {
    val cur = CurrencyConfig.current
    val absVal = abs(amount)
    return if (cur == AppCurrency.INR) {
        when {
            absVal >= 100000 -> "${cur.symbol}%.1fL".format(Locale.US, absVal / 100000.0).replace(".0L", "L")
            absVal >= 1000 -> "${cur.symbol}%.1fk".format(Locale.US, absVal / 1000.0).replace(".0k", "k")
            else -> "${cur.symbol}${absVal.roundToLong()}"
        }
    } else {
        when {
            absVal >= 1_000_000 -> "${cur.symbol}%.1fM".format(Locale.US, absVal / 1_000_000.0).replace(".0M", "M")
            absVal >= 1000 -> "${cur.symbol}%.1fk".format(Locale.US, absVal / 1000.0).replace(".0k", "k")
            else -> "${cur.symbol}${absVal.roundToLong()}"
        }
    }
}

fun computePersonStats(personId: String, debts: List<DebtEntity>): PersonStats {
    var confirmed = 0L
    var pending = 0L
    for (d in debts) {
        if (d.personId != personId) continue
        val delta = if (d.dir == "they_owe" || d.dir == "i_returned") minorUnits(d.amount) else -minorUnits(d.amount)
        if (d.verifiedStatus == "pending") pending += delta else confirmed += delta
    }
    return PersonStats(confirmed = confirmed / 100.0, pending = pending / 100.0)
}

fun computeGroupNet(group: GroupEntity, items: List<GroupItemEntity>): GroupNetSummary {
    val owes = linkedMapOf<String, Double>()
    group.members.filter { it != "You" }.forEach { owes[it] = 0.0 }
    for (item in items) {
        if (item.groupId != group.id) continue
        val amt = item.amount
        val splitMembers = item.splitWith.ifEmpty { listOf("You") }
        if (item.mode == "loan") {
            if (item.paidBy == "You") {
                splitMembers.filter { it != "You" }.forEach { m ->
                    owes[m] = (owes[m] ?: 0.0) + amt
                }
            } else if (splitMembers.contains("You")) {
                owes[item.paidBy] = (owes[item.paidBy] ?: 0.0) - amt
            }
        } else {
            val shares = item.shares()
            if (item.paidBy == "You") {
                splitMembers.filter { it != "You" }.forEach { m ->
                    owes[m] = (owes[m] ?: 0.0) + (shares[m] ?: 0L) / 100.0
                }
            } else if (splitMembers.contains("You")) {
                owes[item.paidBy] = (owes[item.paidBy] ?: 0.0) - (shares["You"] ?: 0L) / 100.0
            }
        }
    }
    val total = ((owes.values.sum()) * 100.0).roundToLong() / 100.0
    return GroupNetSummary(owes = owes, total = total)
}

fun computeEmiSchedule(
    principal: Double,
    annualRate: Double,
    tenure: Int,
    firstDateIso: String
): EmiSchedule {
    val p = principal.coerceAtLeast(0.0)
    val n = tenure.coerceAtLeast(1)
    val r = (annualRate.coerceAtLeast(0.0) / 12.0) / 100.0
    val emi = if (r == 0.0) {
        (p / n).roundToLong()
    } else {
        val factor = (1.0 + r).pow(n)
        ((p * r * factor) / (factor - 1.0)).roundToLong()
    }
    var balance = p.roundToLong()
    val rows = mutableListOf<EmiRow>()
    for (i in 1..n) {
        val date = addMonthsIso(firstDateIso, i - 1)
        val interest = (balance * r).roundToLong()
        val princ = if (i == n) balance else (emi - interest).coerceAtLeast(0L)
        balance = if (i == n) 0L else (balance - princ).coerceAtLeast(0L)
        val rowEmi = if (i == n) princ + interest else emi
        rows.add(
            EmiRow(
                index = i,
                date = date,
                emi = rowEmi.toDouble(),
                principal = princ.toDouble(),
                interest = interest.toDouble(),
                balance = balance.toDouble()
            )
        )
    }
    return EmiSchedule(
        monthlyEmi = emi.toDouble(),
        rows = rows,
        payoffDate = rows.lastOrNull()?.date ?: firstDateIso
    )
}

/**
 * Solves the reducing-balance annual interest rate (% p.a.) from principal, monthly EMI,
 * and tenure using monotonic binary search. Returns 0.0 when total payment <= principal.
 */
fun solveAnnualRateFromEmi(
    principal: Double,
    monthlyEmi: Double,
    tenure: Int
): Double {
    val p = principal.coerceAtLeast(0.0)
    val n = tenure.coerceAtLeast(1)
    if (p <= 0.0 || monthlyEmi <= 0.0) return 0.0
    val zeroInterestEmi = p / n
    if (monthlyEmi <= zeroInterestEmi + 1e-6) return 0.0

    fun emiAt(monthlyRate: Double): Double {
        if (monthlyRate <= 0.0) return zeroInterestEmi
        val factor = (1.0 + monthlyRate).pow(n)
        if (!factor.isFinite()) return p * monthlyRate
        return (p * monthlyRate * factor) / (factor - 1.0)
    }

    var lo = 0.0
    var hi = 0.01 // 12% p.a.
    while (emiAt(hi) < monthlyEmi && hi < 10.0) {
        hi *= 2.0
    }
    repeat(64) {
        val mid = (lo + hi) / 2.0
        if (emiAt(mid) < monthlyEmi) lo = mid else hi = mid
    }
    val annualPercent = ((lo + hi) / 2.0) * 12.0 * 100.0
    return (annualPercent * 100.0).roundToLong() / 100.0
}

/**
 * Counts how many scheduled EMIs fall on or before [asOfDateIso] (capped at [tenure]).
 */
fun countPaidEmisThroughDate(
    firstDateIso: String,
    tenure: Int,
    asOfDateIso: String = todayIso()
): Int {
    val n = tenure.coerceAtLeast(1)
    if (firstDateIso.isBlank()) return 0
    var count = 0
    for (i in 0 until n) {
        if (addMonthsIso(firstDateIso, i) <= asOfDateIso) count++ else break
    }
    return count
}

/** Safe arithmetic expression evaluator for keypad (+, −, -, ×, ÷, /, *) */
fun evalMathExpression(raw: String): Double {
    val clean = raw
        .replace('×', '*')
        .replace('÷', '/')
        .replace('−', '-')
        .filter { it.isDigit() || it in "+-*/." }
        .trimEnd('+', '-', '*', '/', '.')
    if (clean.isEmpty()) return 0.0
    return try {
        val tokens = mutableListOf<String>()
        var num = StringBuilder()
        for (i in clean.indices) {
            val ch = clean[i]
            if (ch.isDigit() || ch == '.') {
                num.append(ch)
            } else {
                if (num.isNotEmpty()) {
                    tokens.add(num.toString())
                    num = StringBuilder()
                }
                tokens.add(ch.toString())
            }
        }
        if (num.isNotEmpty()) tokens.add(num.toString())
        if (tokens.isEmpty()) return 0.0

        // First pass: * and /
        val pass1 = mutableListOf<String>()
        var idx = 0
        while (idx < tokens.size) {
            val t = tokens[idx]
            if ((t == "*" || t == "/") && pass1.isNotEmpty() && idx + 1 < tokens.size) {
                val left = pass1.removeAt(pass1.lastIndex).toDoubleOrNull() ?: 0.0
                val right = tokens[idx + 1].toDoubleOrNull() ?: 0.0
                val res = if (t == "*") left * right else if (right != 0.0) left / right else 0.0
                pass1.add(res.toString())
                idx += 2
            } else {
                pass1.add(t)
                idx++
            }
        }

        // Second pass: + and -
        var result = pass1.firstOrNull()?.toDoubleOrNull() ?: 0.0
        idx = 1
        while (idx + 1 < pass1.size) {
            val op = pass1[idx]
            val right = pass1[idx + 1].toDoubleOrNull() ?: 0.0
            result = if (op == "+") result + right else result - right
            idx += 2
        }
        if (result.isFinite() && result >= 0) {
            (result * 100.0).roundToLong() / 100.0
        } else 0.0
    } catch (_: Exception) {
        0.0
    }
}

fun hasOperator(expr: String): Boolean = expr.any { it in "+-−×÷" }

data class ExportFilterResult(
    val expenses: List<ExpenseEntity>,
    val debts: List<DebtEntity>,
    val subscriptions: List<SubscriptionEntity>,
    val loans: List<LoanEntity>,
    val groupItems: List<GroupItemEntity>
) {
    val totalCount: Int
        get() = expenses.size + debts.size + subscriptions.size + loans.size + groupItems.size

    fun summaryText(): String {
        if (totalCount == 0) return "No transactions in this range"
        val parts = buildList {
            if (expenses.isNotEmpty()) add("${expenses.size} ${if (expenses.size == 1) "expense" else "expenses"}")
            if (debts.isNotEmpty()) add("${debts.size} ${if (debts.size == 1) "debt" else "debts"}")
            if (subscriptions.isNotEmpty()) add("${subscriptions.size} ${if (subscriptions.size == 1) "sub" else "subs"}")
            if (loans.isNotEmpty()) add("${loans.size} ${if (loans.size == 1) "loan" else "loans"}")
            if (groupItems.isNotEmpty()) add("${groupItems.size} group")
        }
        return parts.joinToString(" · ")
    }
}

private val isoDateRegex = Regex("""^\d{4}-\d{2}-\d{2}$""")

private fun inIsoDateRange(date: String, startIso: String?, endIso: String?): Boolean {
    if (startIso == null && endIso == null) return true
    if (!isoDateRegex.matches(date)) return false
    if (startIso != null && date < startIso) return false
    if (endIso != null && date > endIso) return false
    return true
}

fun filterExportData(
    debts: List<DebtEntity>,
    expenses: List<ExpenseEntity>,
    subscriptions: List<SubscriptionEntity>,
    loans: List<LoanEntity>,
    groupItems: List<GroupItemEntity>,
    startDateIso: String? = null,
    endDateIso: String? = null
): ExportFilterResult {
    return ExportFilterResult(
        expenses = expenses.filter { inIsoDateRange(it.date, startDateIso, endDateIso) },
        debts = debts.filter { inIsoDateRange(it.date, startDateIso, endDateIso) },
        subscriptions = subscriptions.filter { inIsoDateRange(it.nextDue, startDateIso, endDateIso) },
        loans = loans.filter { inIsoDateRange(it.firstEmiDate, startDateIso, endDateIso) },
        groupItems = groupItems.filter { inIsoDateRange(it.isoDate(), startDateIso, endDateIso) }
    )
}

fun buildExportCsv(
    people: List<PersonEntity>,
    debts: List<DebtEntity>,
    expenses: List<ExpenseEntity>,
    subscriptions: List<SubscriptionEntity>,
    loans: List<LoanEntity>,
    groups: List<GroupEntity>,
    groupItems: List<GroupItemEntity>,
    startDateIso: String? = null,
    endDateIso: String? = null
): String {
    val filtered = filterExportData(debts, expenses, subscriptions, loans, groupItems, startDateIso, endDateIso)
    val sb = StringBuilder()
    fun row(vararg fields: Any) {
        sb.appendLine(fields.joinToString(",") { field ->
            val value = field.toString()
            "\"" + value.replace("\"", "\"\"") + "\""
        })
    }
    row("Type", "Date", "Title/Person", "Category/Direction", "Amount", "Currency", "Method/Status", "Notes", "Spending", "Payment amount", "Payment currency")
    val names = people.associate { it.id to it.name }
    filtered.expenses.forEach { e -> row("Expense", e.date, e.note, e.categoryId, e.amount, e.currencyCode, e.method, "", e.spending(), "", "") }
    filtered.debts.forEach { d -> row("Debt", d.date, names[d.personId].orEmpty(), d.dir, d.amount, d.currencyCode, d.verifiedStatus, d.note, "", d.paymentAmount, d.paymentCurrency) }
    filtered.subscriptions.forEach { s -> row("Subscription", s.nextDue, s.name, s.cycle, s.amount, s.currencyCode, if (s.paused) "Paused" else "Active", "", "", "", "") }
    filtered.loans.forEach { l -> row("Loan", l.firstEmiDate, l.name, "EMI", l.principal, l.currencyCode, "${l.paidCount}/${l.tenure}", "${l.rate}% p.a.", "", "", "") }
    val groupNames = groups.associate { it.id to it.name }
    filtered.groupItems.forEach { i -> row("Group ${i.mode}", i.isoDate(), "${groupNames[i.groupId]} · ${i.title}", i.category, i.amount, i.currencyCode, i.paidBy, i.splitWith.joinToString(), "", "", "") }
    return sb.toString()
}
