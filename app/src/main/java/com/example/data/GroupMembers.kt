package com.example.data

import org.json.JSONObject

fun GroupEntity.links(): Map<String, String> {
    if (contactLinks.isBlank()) return emptyMap()
    val json = JSONObject(contactLinks)
    return json.keys().asSequence().associateWith(json::getString)
}

fun linkedGroupDebts(groups: List<GroupEntity>, items: List<GroupItemEntity>): List<DebtEntity> = buildList {
    for (g in groups) {
        val links = g.links()
        if (links.isEmpty()) continue
        for (entry in items.filter { it.groupId == g.id }) {
            for ((member, value) in computeGroupNet(g, listOf(entry)).owes) {
                val personId = links[member] ?: continue
                if (minorUnits(value) == 0L) continue
                add(DebtEntity("group/${entry.id}/$personId", personId,
                    when {
                        entry.category == "Settlement" -> if (value > 0) "i_returned" else "they_returned"
                        value > 0 -> "they_owe"
                        else -> "i_owe"
                    }, kotlin.math.abs(value),
                    entry.isoDate(), "${g.name} · ${entry.title}", "Group", "confirmed",
                    entry.createdAt, entry.currencyCode))
            }
        }
    }
}

fun groupRepayments(groups: List<GroupEntity>, items: List<GroupItemEntity>, debts: List<DebtEntity>): List<GroupItemEntity> {
    val sources = items.associateBy { it.id }
    val groupMap = groups.associateBy { it.id }
    return buildList {
        for (repayment in debts.filter { it.allocationJson.isNotBlank() }) {
            val allocations = JSONObject(repayment.allocationJson)
            for (key in allocations.keys()) {
                if (!key.startsWith("group/")) continue
                val source = sources[key.removePrefix("group/").substringBefore('/')] ?: continue
                val member = groupMap[source.groupId]?.links()?.entries?.find { it.value == repayment.personId }?.key ?: continue
                val received = repayment.dir == "they_returned"
                add(GroupItemEntity("repayment/${repayment.id}/${source.id}", source.groupId, "loan",
                    repayment.note, "Settlement", allocations.getLong(key) / 100.0,
                    if (received) member else "You", if (received) "You" else member,
                    repayment.date, repayment.createdAt, repayment.currencyCode))
            }
        }
    }
}
