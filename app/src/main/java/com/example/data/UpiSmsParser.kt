package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class UpiSmsCandidate(
    val id: String,
    val amount: Double,
    val merchant: String,
    val date: String,
    val reference: String,
    val direction: String,
    val body: String
) {
    val dedupeKey: String
        get() = if (reference.isNotBlank()) {
            "ref:$reference"
        } else {
            "key:$date|${"%.2f".format(Locale.US, amount)}|${merchant.lowercase(Locale.ROOT)}"
        }
}

/** Best-effort, on-device parser for common Indian UPI SMS formats. Never auto-saves anything. */
object UpiSmsParser {
    private val amountRegex = Regex(
        "(?:Rs\\.?|₹|INR)\\s*([0-9][0-9,]*(?:\\.\\d{1,2})?)",
        RegexOption.IGNORE_CASE
    )
    private val referenceRegex = Regex(
        "(?:UPI/|Ref(?:erence)?[:#\\s-]*|Txn(?:n)?[:#\\s-]*|UTR[:#\\s-]*)([A-Za-z0-9]{6,})",
        RegexOption.IGNORE_CASE
    )
    private val toPattern = Regex(
        "(?:\\bto\\s+)([A-Za-z0-9][A-Za-z0-9 .&'_-]{1,46}?)(?:\\s+(?:via|using|on|through|for|Ref|UPI|at|A/c|Account)\\b|[,.]|$)",
        RegexOption.IGNORE_CASE
    )
    private val fromPattern = Regex(
        "(?:\\bfrom\\s+)([A-Za-z0-9][A-Za-z0-9 .&'_-]{1,46}?)(?:\\s+(?:via|using|on|through|for|Ref|UPI|at|A/c|Account)\\b|[,.]|$)",
        RegexOption.IGNORE_CASE
    )
    private val debitWords = listOf("debited", "paid", "sent", "spent", "transferred to")
    private val creditWords = listOf("credited", "received", "money added")

    fun parse(body: String, dateMillis: Long): UpiSmsCandidate? {
        val clean = body.trim()
        if (clean.isEmpty() || clean.length > 1200) return null
        val lower = clean.lowercase(Locale.ROOT)
        if (!lower.contains("upi") && !clean.contains("₹") && !lower.contains("rs.")) return null
        val amountMatch = amountRegex.find(clean) ?: return null
        val amount = amountMatch.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        if (amount <= 0.0 || amount > 10_000_000.0) return null

        val hasDebit = debitWords.any { lower.contains(it) }
        val hasCredit = creditWords.any { lower.contains(it) }
        if (!hasDebit && !hasCredit) return null
        val isCredit = hasCredit && !hasDebit
        val direction = if (isCredit) "credit" else "debit"
        val reference = referenceRegex.find(clean)?.groupValues?.get(1).orEmpty()
        val merchant = cleanMerchant(extractMerchant(clean, isCredit))
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(dateMillis))
        return UpiSmsCandidate(
            id = "${date}_${reference.ifBlank { amount.toString() }}_${merchant.hashCode()}",
            amount = amount,
            merchant = merchant.ifBlank { "UPI payment" },
            date = date,
            reference = reference,
            direction = direction,
            body = clean
        )
    }

    private fun extractMerchant(body: String, isCredit: Boolean): String {
        val primary = if (isCredit) fromPattern.find(body) else toPattern.find(body)
        val match = primary ?: if (isCredit) toPattern.find(body) else fromPattern.find(body)
        return match?.groupValues?.get(1).orEmpty()
    }

    private fun cleanMerchant(raw: String): String = raw
        .replace(Regex("\\bA/c\\b.*", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\b(?:on|at|dated)\\s+\\d.*", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\*+[0-9]+"), "")
        .replace(Regex("\\s+"), " ")
        .trim(' ', ',', '.', '-', ':')

    fun isDuplicate(
        candidate: UpiSmsCandidate,
        expenses: List<ExpenseEntity>,
        debts: List<DebtEntity>
    ): Boolean {
        if (candidate.reference.isNotBlank()) {
            val ref = candidate.reference
            if (expenses.any { ref in it.note } || debts.any { ref in it.note }) return true
        }
        val noteMatches = { note: String ->
            note.contains(candidate.merchant, ignoreCase = true) ||
                (candidate.merchant.length >= 4 && candidate.merchant.split(" ").firstOrNull()
                    ?.let { note.contains(it, ignoreCase = true) } == true)
        }
        val sameDay = { date: String -> date == candidate.date }
        if (expenses.any {
                sameDay(it.date) && kotlin.math.abs(it.amount - candidate.amount) < 0.01 && noteMatches(it.note)
            }) return true
        return debts.any {
            sameDay(it.date) && kotlin.math.abs(it.amount - candidate.amount) < 0.01 && noteMatches(it.note)
        }
    }
}
