package com.example.data

import java.text.SimpleDateFormat
import java.util.Locale

/** Lender supplies one ISO date, principal, and interest per line. No implied refinance calculation. */
fun LoanEntity.schedule(): EmiSchedule {
    if (lenderSchedule.isBlank()) return computeEmiSchedule(principal, rate, tenure, firstEmiDate)
    val rows = parseSchedule(lenderSchedule)
    var remaining = rows.sumOf { minorUnits(it.principal) }
    val balanced = rows.map {
        remaining -= minorUnits(it.principal)
        it.copy(balance = remaining / 100.0)
    }
    return EmiSchedule(balanced.first().emi, balanced, balanced.last().date)
}

private fun parseSchedule(text: String): List<EmiRow> {
    val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    val lines = text.lines().filter { it.isNotBlank() }
    require(lines.size in 1..360)
    val rows = lines.mapIndexed { index, line ->
        val parts = line.split(',').map(String::trim)
        require(parts.size == 3 && parts[0].matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")) &&
            runCatching { dateFormat.parse(parts[0]) }.isSuccess)
        fun minor(raw: String): Long {
            require(raw.matches(Regex("[0-9]{1,12}(\\.[0-9]{1,2})?")))
            return raw.toBigDecimal().movePointRight(2).longValueExact()
        }
        val p = minor(parts[1])
        val i = minor(parts[2])
        require(p + i > 0)
        EmiRow(index + 1, parts[0], (p + i) / 100.0, p / 100.0, i / 100.0, 0.0)
    }
    require(rows.zipWithNext().all { (a, b) -> a.date < b.date })
    return rows
}

fun LoanEntity.principalRemaining(): Long {
    val remaining = schedule().rows.drop(paidCount)
    val paidPrincipal = (minorUnits(installmentPaid) - minorUnits(remaining.firstOrNull()?.interest ?: 0.0)).coerceAtLeast(0)
    return remaining.sumOf { minorUnits(it.principal) } - paidPrincipal
}

fun LoanEntity.withLenderSchedule(extra: Long, revised: String): LoanEntity {
    val balance = principalRemaining()
    require(extra in 1..balance)
    val next = if (extra == balance && revised.isBlank()) emptyList() else parseSchedule(revised)
    require(next.sumOf { minorUnits(it.principal) } == balance - extra)
    val history = schedule().rows.take(paidCount).toMutableList()
    if (installmentPaid > 0) {
        val partial = schedule().rows[paidCount]
        val interest = minOf(partial.interest, installmentPaid)
        history.add(partial.copy(emi = installmentPaid, principal = installmentPaid - interest, interest = interest))
    }
    require(history.isEmpty() || next.isEmpty() || history.last().date < next.first().date)
    if (history.isEmpty() && next.isEmpty()) return copy(paidCount = tenure, installmentPaid = 0.0)
    val all = history + next
    require(all.size <= 360)
    val csv = all.joinToString("\n") { row ->
        "${row.date},${java.math.BigDecimal.valueOf(row.principal).setScale(2, java.math.RoundingMode.HALF_UP)},${java.math.BigDecimal.valueOf(row.interest).setScale(2, java.math.RoundingMode.HALF_UP)}"
    }
    return copy(lenderSchedule = csv, tenure = all.size, paidCount = history.size, installmentPaid = 0.0)
}
