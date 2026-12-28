package com.example.data

import org.json.JSONObject

data class OpenObligation(val entry: DebtEntity, val remaining: Long)

/** Apply older, unallocated returns in date order. Explicit allocations always take precedence. */
fun openObligations(entries: List<DebtEntity>, received: Boolean): List<OpenObligation> {
    val charges = entries.filter { it.dir == if (received) "they_owe" else "i_owe" }
        .sortedWith(compareBy({ it.date }, { it.createdAt }, { it.id }))
    val balances = charges.associate { it.id to minorUnits(it.amount) }.toMutableMap()
    var unapplied = 0L
    for (payment in entries.filter { it.dir == if (received) "they_returned" else "i_returned" }) {
        if (payment.allocationJson.isEmpty()) unapplied += minorUnits(payment.amount)
        else {
            val allocations = JSONObject(payment.allocationJson)
            for (id in allocations.keys()) if (id in balances) balances[id] = balances.getValue(id) - allocations.getLong(id)
        }
    }
    return charges.mapNotNull { charge ->
        val remaining = balances.getValue(charge.id).coerceAtLeast(0)
        val applied = minOf(unapplied, remaining)
        unapplied -= applied
        if (remaining == applied) null else OpenObligation(charge, remaining - applied)
    }
}

fun suggestAllocations(open: List<OpenObligation>, minor: Long): Map<String, Long> {
    var left = minor
    return buildMap {
        for ((entry, remaining) in open) {
            val apply = minOf(remaining, left)
            if (apply <= 0) break
            put(entry.id, apply)
            left -= apply
        }
    }
}
