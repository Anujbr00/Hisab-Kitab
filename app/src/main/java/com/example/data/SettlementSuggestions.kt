package com.example.data

import java.util.UUID

fun sharedEntryId(account: String, entryId: String): String =
    UUID.nameUUIDFromBytes("$account/$entryId".toByteArray(Charsets.UTF_8)).toString()

data class SettlementSuggestion(val payer: String, val receiver: String, val minor: Long, val entries: List<String>)

fun settlementSuggestions(
    account: String, group: GroupEntity, items: List<GroupItemEntity>, confirmed: List<CloudDebt>,
    allDebts: List<DebtEntity>, currency: String
): List<SettlementSuggestion> {
    val remote = confirmed.filter { it.status == "confirmed" && it.currencyCode == currency }.associateBy { it.id }
    val members = group.links().entries.associate { (member, id) -> id to member }
    val edges = linkedGroupDebts(listOf(group), items.filter { it.currencyCode == currency })
        .filter { it.dir == "they_owe" || it.dir == "i_owe" }
    data class Leg(val member: String, val note: String, var remaining: Long)
    val payers = mutableListOf<Leg>()
    val receivers = mutableListOf<Leg>()
    for ((person, entries) in edges.groupBy { it.personId }) {
        val personDebts = allDebts.filter { it.personId == person && it.currencyCode == currency }
        for (received in listOf(true, false)) {
            val remaining = openObligations(personDebts, received).associate { it.entry.id to it.remaining }
            for (entry in entries.filter { (it.dir == "they_owe") == received }) {
                val shared = remote[sharedEntryId(account, entry.id)] ?: continue
                val open = remaining[entry.id] ?: continue
                val amount = minOf(open, (shared.amountMinor - (minorUnits(entry.amount) - open)).coerceAtLeast(0))
                if (amount > 0) (if (received) payers else receivers).add(Leg(members.getValue(person), entry.note, amount))
            }
        }
    }
    return buildList {
        for (payer in payers) for (receiver in receivers) {
            if (payer.member == receiver.member) continue
            val amount = minOf(payer.remaining, receiver.remaining)
            if (amount > 0) {
                add(SettlementSuggestion(payer.member, receiver.member, amount, listOf(payer.note, receiver.note)))
                payer.remaining -= amount
                receiver.remaining -= amount
            }
        }
    }
}
