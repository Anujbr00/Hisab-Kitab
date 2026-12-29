package com.example.data

import java.math.BigDecimal
import java.math.RoundingMode

fun minorUnits(value: Double): Long =
    BigDecimal.valueOf(value).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()

/** Member order is persisted on the item, so the same members receive the extra pennies on every device. */
fun GroupItemEntity.shares(): Map<String, Long> {
    val members = splitWith.distinct()
    if (members.isEmpty()) return emptyMap()
    val total = minorUnits(amount)
    if (shareMinorCsv.isNotEmpty()) {
        val stored = shareMinorCsv.split(",").map(String::toLong)
        require(stored.size == members.size && stored.all { it >= 0 } && stored.sum() == total)
        return members.zip(stored).toMap()
    }
    return members.mapIndexed { i, name ->
        name to (total / members.size + if (i < total % members.size) 1 else 0)
    }.toMap()
}

fun GroupItemEntity.personalNet(): Double {
    val own = if (mode == "loan") {
        if ("You" in splitWith) amount else 0.0
    } else (shares()["You"] ?: 0L) / 100.0
    return (if (paidBy == "You") amount else 0.0) - own
}

fun ExpenseEntity.spending(): Double = if (categoryId == "card_payment") 0.0 else (minorUnits(amount) - minorUnits(principalPaid)) / 100.0

fun GroupItemEntity.isoDate(): String = if (dateLabel.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))) dateLabel
    else java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(createdAt))

fun allocateShares(total: Long, weights: List<Int>): List<Long> {
    require(total >= 0 && weights.isNotEmpty() && weights.all { it > 0 })
    val denominator = weights.sumOf { it.toLong() }.toBigInteger()
    val divisions = weights.map { (total.toBigInteger() * it.toBigInteger()).divideAndRemainder(denominator) }
    val shares = divisions.map { BigDecimal(it[0]).longValueExact() }.toMutableList()
    val leftover = (total - shares.sum()).toInt()
    divisions.indices.sortedByDescending { divisions[it][1] }.take(leftover).forEach { shares[it]++ }
    return shares
}

fun nextRenewal(sub: SubscriptionEntity, due: String = sub.nextDue): String {
    val months = when (sub.cycle) { "quarterly" -> 3; "yearly" -> 12; else -> 1 }
    val month = addMonthsIso(due, months).take(7)
    val anchor = sub.anchorDay.takeIf { it in 1..31 } ?: due.takeLast(2).toIntOrNull() ?: 1
    val calendar = java.util.GregorianCalendar(month.take(4).toInt(), month.takeLast(2).toInt() - 1, 1)
    val day = minOf(anchor, calendar.getActualMaximum(java.util.Calendar.DAY_OF_MONTH))
    return "$month-${day.toString().padStart(2, '0')}"
}

fun previousInstallment(loan: LoanEntity, payment: ExpenseEntity): LoanEntity? {
    val prefix = "emi_${loan.id}_"
    if (!payment.id.startsWith(prefix)) return null
    val parts = payment.id.removePrefix(prefix).split('_')
    if (parts.size != 2) return null
    val index = parts[0].toIntOrNull() ?: return null
    val paidBefore = parts[1].toLongOrNull() ?: return null
    val partial = loan.paidCount + 1 == index && minorUnits(loan.installmentPaid) == paidBefore + minorUnits(payment.amount)
    val schedule = loan.schedule()
    val finished = loan.paidCount == index && loan.installmentPaid == 0.0 &&
        schedule.rows.getOrNull(index - 1)?.emi?.let(::minorUnits) == paidBefore + minorUnits(payment.amount)
    if (!partial && !finished) return null
    return loan.copy(paidCount = index - 1, installmentPaid = paidBefore / 100.0)
}

fun latestInstallmentPayment(loan: LoanEntity, expenses: List<ExpenseEntity>): ExpenseEntity? =
    expenses.firstOrNull { previousInstallment(loan, it) != null }
