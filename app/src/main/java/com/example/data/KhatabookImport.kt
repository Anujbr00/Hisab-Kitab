package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class KhatabookPersonSummary(
    val personId: String,
    val name: String,
    val entryCount: Int,
    /** Positive = they owe you (gave > got), negative = you owe them (got > gave). */
    val netPaise: Long
)

data class KhatabookImportPreview(
    val booksCount: Int,
    val people: List<PersonEntity>,
    val debts: List<DebtEntity>,
    val totalGivePaise: Long,
    val totalGetPaise: Long,
    val skippedZero: Int = 0,
    val orphans: Int = 0,
    val fallbackDates: Int = 0,
    val personSummaries: List<KhatabookPersonSummary> = emptyList(),
    /**
     * Sum of the positive person balances — what customers owe you. This is the same figure
     * Khatabook's home screen shows as "You will get", so it is what users can verify against.
     */
    val netGetPaise: Long = 0L,
    /** Sum of the |negative| person balances — what you owe customers ("You will give"). */
    val netGivePaise: Long = 0L
)

data class KhatabookImportResult(
    val newPeopleCount: Int,
    val newDebtsCount: Int,
    val skippedExistingPeople: Int,
    val skippedExistingDebts: Int
)

sealed interface KhatabookMessage {
    data class Progress(val book: String) : KhatabookMessage
    data class Done(val preview: KhatabookImportPreview) : KhatabookMessage
    data class Error(val message: String) : KhatabookMessage
}

object KhatabookImportParser {

    const val ENTRY_URL = "https://desktop.khatabook.com"
    const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    /**
     * Imported values are clamped to the limits the backend documents, so an imported row stays
     * valid if it is ever expressed as the typed sync entities instead of `android_ledger_entry`
     * (or shared through `cloud/debts`):
     * - `docs.md` §11.2 `person` payload: `display_name` ≤ 80.
     * - `docs.md` §22: cloud note length ≤ 1000 (`NOTE_TOO_LONG` / `INVALID_DEBT`), which also
     *   guarantees a single sync change stays far below the 64 KB `PAYLOAD_TOO_LARGE` limit.
     */
    private const val MAX_NAME_CHARS = 80
    private const val MAX_NOTE_CHARS = 1000

    private val isoDateRegex = Regex("""^(\d{4}-\d{2}-\d{2})""")
    private val validDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        isLenient = false
        timeZone = TimeZone.getTimeZone("UTC")
    }

    /** Strictly permits only HTTPS URLs on khatabook.com or its subdomains. */
    fun isAllowedUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        if (!"https".equals(uri.scheme, ignoreCase = true)) return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        return host == "khatabook.com" || host.endsWith(".khatabook.com")
    }

    /** Parses a JSON bridge message without ever logging its payload or tokens. */
    fun parseMessage(rawJson: String): KhatabookMessage {
        if (rawJson.isBlank()) {
            return KhatabookMessage.Error("Received an empty response from Khatabook.")
        }
        return try {
            val root = JSONObject(rawJson)
            when (root.optString("type")) {
                "progress" -> KhatabookMessage.Progress(
                    book = root.optString("book").trim().ifBlank { "Business" }
                )
                "error" -> KhatabookMessage.Error(
                    root.optString("message").trim().ifBlank { "Khatabook import failed." }
                )
                "done" -> KhatabookMessage.Done(parseBooks(root.optJSONArray("books") ?: JSONArray()))
                else -> KhatabookMessage.Error("Unexpected message from Khatabook.")
            }
        } catch (_: Exception) {
            KhatabookMessage.Error("Could not read the data returned by Khatabook.")
        }
    }

    private fun parseBooks(books: JSONArray): KhatabookImportPreview {
        val peopleById = LinkedHashMap<String, PersonEntity>()
        val debtsById = LinkedHashMap<String, DebtEntity>()
        val entryCountByPerson = mutableMapOf<String, Int>()
        val netPaiseByPerson = mutableMapOf<String, Long>()
        var totalGivePaise = 0L
        var totalGetPaise = 0L
        var skippedZero = 0
        var orphans = 0
        var fallbackDates = 0
        val now = System.currentTimeMillis()
        val fallbackToday = todayIso()

        for (bIdx in 0 until books.length()) {
            val book = books.optJSONObject(bIdx) ?: continue
            orphans += book.optInt("orphans", 0).coerceAtLeast(0)
            val people = book.optJSONArray("people") ?: continue

            for (pIdx in 0 until people.length()) {
                val pObj = people.optJSONObject(pIdx) ?: continue
                val rawPersonId = pObj.optString("id").trim()
                if (rawPersonId.isEmpty()) continue

                // Deterministic ID avoids duplicates on re-import and never merges by name.
                val personId = "kb_p_$rawPersonId"
                val name = pObj.optString("name").trim().ifBlank { "Customer" }.take(MAX_NAME_CHARS)

                if (!peopleById.containsKey(personId)) {
                    peopleById[personId] = PersonEntity(
                        id = personId,
                        name = name,
                        verified = false,
                        avatarPreset = "",
                        avatarPhotoPath = "",
                        profileAvatarKey = "",
                        publicId = "",
                        createdAt = now
                    )
                }

                val entries = pObj.optJSONArray("entries") ?: continue
                for (eIdx in 0 until entries.length()) {
                    val eObj = entries.optJSONObject(eIdx) ?: continue
                    val rawEntryId = eObj.optString("id").trim()
                    if (rawEntryId.isEmpty()) continue

                    val debtId = "kb_d_$rawEntryId"
                    if (debtsById.containsKey(debtId)) continue

                    val amountPaise = readAmountPaise(eObj)
                    if (amountPaise <= 0L) {
                        skippedZero++
                        continue
                    }

                    val dir = when (eObj.optString("direction").trim().lowercase(Locale.ROOT)) {
                        "gave" -> "they_owe"
                        "got" -> "i_owe"
                        else -> continue
                    }

                    val rawObj = eObj.optJSONObject("raw")
                    val note = rawObj?.optString("description")?.takeUnless {
                        it.equals("null", ignoreCase = true)
                    }?.trim()?.take(MAX_NOTE_CHARS).orEmpty()

                    val (normalizedDate, usedFallback) = normalizeDate(
                        eObj.opt("date"),
                        fallbackToday
                    )
                    if (usedFallback) fallbackDates++

                    val entryTs = isoToUtcMillis(normalizedDate) ?: now
                    debtsById[debtId] = DebtEntity(
                        id = debtId,
                        personId = personId,
                        dir = dir,
                        amount = amountPaise / 100.0,
                        date = normalizedDate,
                        note = note,
                        method = "Khatabook",
                        verifiedStatus = "confirmed",
                        createdAt = entryTs,
                        currencyCode = "INR"
                    )

                    entryCountByPerson[personId] = (entryCountByPerson[personId] ?: 0) + 1
                    if (dir == "they_owe") {
                        totalGivePaise += amountPaise
                        netPaiseByPerson[personId] = (netPaiseByPerson[personId] ?: 0L) + amountPaise
                    } else {
                        totalGetPaise += amountPaise
                        netPaiseByPerson[personId] = (netPaiseByPerson[personId] ?: 0L) - amountPaise
                    }
                }
            }
        }

        val summaries = peopleById.values.map { person ->
            KhatabookPersonSummary(
                personId = person.id,
                name = person.name,
                entryCount = entryCountByPerson[person.id] ?: 0,
                netPaise = netPaiseByPerson[person.id] ?: 0L
            )
        }.sortedWith(compareByDescending<KhatabookPersonSummary> { kotlin.math.abs(it.netPaise) }.thenBy { it.name })

        // Per-person balances, split the same way Khatabook's dashboard splits them. Only people
        // with accepted entries contribute, so empty contacts can never inflate these totals.
        var netGetPaise = 0L
        var netGivePaise = 0L
        for (netPaise in netPaiseByPerson.values) {
            if (netPaise > 0L) netGetPaise += netPaise else netGivePaise -= netPaise
        }

        return KhatabookImportPreview(
            booksCount = books.length(),
            people = peopleById.values.toList(),
            debts = debtsById.values.toList(),
            totalGivePaise = totalGivePaise,
            totalGetPaise = totalGetPaise,
            skippedZero = skippedZero,
            orphans = orphans,
            fallbackDates = fallbackDates,
            personSummaries = summaries,
            netGetPaise = netGetPaise,
            netGivePaise = netGivePaise
        )
    }

    private fun readAmountPaise(entry: JSONObject): Long {
        if (!entry.has("amountPaise") || entry.isNull("amountPaise")) return 0L
        val raw = entry.opt("amountPaise")
        return when (raw) {
            is Long -> kotlin.math.abs(raw)
            is Int -> kotlin.math.abs(raw.toLong())
            is Number -> kotlin.math.abs(kotlin.math.round(raw.toDouble()).toLong())
            is String -> raw.trim().toDoubleOrNull()?.let { kotlin.math.abs(kotlin.math.round(it).toLong()) } ?: 0L
            else -> 0L
        }
    }

    private fun normalizeDate(value: Any?, fallback: String): Pair<String, Boolean> {
        if (value == null || value === JSONObject.NULL) return fallback to true
        when (value) {
            is Number -> {
                val epoch = value.toLong()
                if (epoch > 0L) {
                    val millis = if (epoch < 10_000_000_000L) epoch * 1000L else epoch
                    synchronized(validDateFormat) {
                        return validDateFormat.format(Date(millis)) to false
                    }
                }
            }
            is String -> {
                val trimmed = value.trim()
                if (trimmed.isEmpty()) return fallback to true
                val match = isoDateRegex.find(trimmed)?.groupValues?.get(1)
                if (match != null && isValidIsoDate(match)) {
                    return match to false
                }
                trimmed.toLongOrNull()?.takeIf { it > 0L }?.let { epoch ->
                    val millis = if (epoch < 10_000_000_000L) epoch * 1000L else epoch
                    synchronized(validDateFormat) {
                        return validDateFormat.format(Date(millis)) to false
                    }
                }
            }
        }
        return fallback to true
    }

    private fun isValidIsoDate(candidate: String): Boolean = synchronized(validDateFormat) {
        runCatching { validDateFormat.parse(candidate) != null }.getOrDefault(false)
    }
}
