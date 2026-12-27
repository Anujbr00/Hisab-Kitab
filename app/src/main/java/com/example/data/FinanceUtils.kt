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

private val indianLocale = Locale.Builder().setLanguage("en").setRegion("IN").build()

fun formatInr(amount: Double, hide: Boolean = false, showSign: Boolean = false): String {
    if (hide) return "₹••••"
    val absVal = abs(amount)
    val nf = NumberFormat.getNumberInstance(indianLocale) as DecimalFormat
    nf.applyPattern("#,##,##0.##")
    val formatted = nf.format(absVal)
    val sign = when {
        amount < 0 -> "−"
        showSign && amount > 0 -> "+"
        else -> ""
    }
    return "${sign}₹$formatted"
}

fun formatInr(amount: Long, hide: Boolean = false, showSign: Boolean = false): String =
    formatInr(amount.toDouble(), hide, showSign)

fun formatCompactInr(amount: Double): String {
    val absVal = abs(amount)
    return when {
        absVal >= 100000 -> "₹%.1fL".format(Locale.US, absVal / 100000.0).replace(".0L", "L")
        absVal >= 1000 -> "₹%.1fk".format(Locale.US, absVal / 1000.0).replace(".0k", "k")
        else -> "₹${absVal.roundToLong()}"
    }
}

fun computePersonStats(personId: String, debts: List<DebtEntity>): PersonStats {
    var confirmed = 0.0
    var pending = 0.0
    for (d in debts) {
        if (d.personId != personId) continue
        val delta = if (d.dir == "they_owe" || d.dir == "i_returned") d.amount else -d.amount
        if (d.verifiedStatus == "pending") pending += delta else confirmed += delta
    }
    return PersonStats(confirmed = confirmed.roundToLong(), pending = pending.roundToLong())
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
            val share = amt / splitMembers.size.coerceAtLeast(1)
            if (item.paidBy == "You") {
                splitMembers.filter { it != "You" }.forEach { m ->
                    owes[m] = (owes[m] ?: 0.0) + share
                }
            } else if (splitMembers.contains("You")) {
                owes[item.paidBy] = (owes[item.paidBy] ?: 0.0) - share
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
                emi = rowEmi,
                principal = princ,
                interest = interest,
                balance = balance
            )
        )
    }
    return EmiSchedule(
        monthlyEmi = emi,
        rows = rows,
        payoffDate = rows.lastOrNull()?.date ?: firstDateIso
    )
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

fun buildExportCsv(
    people: List<PersonEntity>,
    debts: List<DebtEntity>,
    expenses: List<ExpenseEntity>,
    subscriptions: List<SubscriptionEntity>,
    loans: List<LoanEntity>,
    groups: List<GroupEntity>,
    groupItems: List<GroupItemEntity>
): String {
    val sb = StringBuilder()
    sb.appendLine("Type,Date,Title/Person,Category/Direction,Amount (INR),Method/Status,Notes")
    val peopleMap = people.associateBy { it.id }
    expenses.sortedByDescending { it.date }.forEach { e ->
        sb.appendLine("Expense,${e.date},\"${e.note.replace("\"", "'")}\",${categoryById(e.categoryId).name},${e.amount},${e.method},")
    }
    debts.sortedByDescending { it.date }.forEach { d ->
        val pName = peopleMap[d.personId]?.name ?: "Unknown"
        sb.appendLine("Debt,${d.date},\"${pName.replace("\"", "'")}\",${d.dir},${d.amount},${d.verifiedStatus},\"${d.note.replace("\"", "'")}\"")
    }
    subscriptions.forEach { s ->
        sb.appendLine("Subscription,${s.nextDue},\"${s.name.replace("\"", "'")}\",${s.cycle},${s.amount},${if (s.paused) "paused" else "active"},")
    }
    loans.forEach { l ->
        val sch = computeEmiSchedule(l.principal, l.rate, l.tenure, l.firstEmiDate)
        sb.appendLine("EMI Loan,${l.firstEmiDate},\"${l.name.replace("\"", "'")}\",${l.paidCount}/${l.tenure} paid,${sch.monthlyEmi},${l.rate}% p.a.,Principal ${l.principal}")
    }
    val groupMap = groups.associateBy { it.id }
    groupItems.forEach { gi ->
        val gName = groupMap[gi.groupId]?.name ?: "Group"
        sb.appendLine("Group ${gi.mode},${gi.dateLabel},\"$gName - ${gi.title.replace("\"", "'")}\",${gi.category},${gi.amount},Paid by ${gi.paidBy},Split with ${gi.splitWith.joinToString(" ")}")
    }
    return sb.toString()
}
