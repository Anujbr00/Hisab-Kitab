package com.example.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.InputStream
import java.text.DateFormat
import java.util.Date

const val BACKUP_APP_ID = "HisabKitab"
const val BACKUP_SCHEMA_VERSION = 2
const val MAX_BACKUP_BYTES = 5 * 1024 * 1024 // 5 MB safety limit

data class BackupPrefs(
    val username: String,
    val upiId: String,
    val avatarPreset: String,
    val hideAmounts: Boolean,
    val reducedMotion: Boolean,
    val monthStartDay: Int,
    val themeMode: AppThemeMode,
    val simplifyDebts: Boolean,
    val currency: AppCurrency,
    val language: AppLanguage,
    val reminders: Boolean
)

data class HisabBackup(
    val schemaVersion: Int,
    val exportedAt: Long,
    val prefs: BackupPrefs,
    val people: List<PersonEntity>,
    val debts: List<DebtEntity>,
    val expenses: List<ExpenseEntity>,
    val subscriptions: List<SubscriptionEntity>,
    val loans: List<LoanEntity>,
    val groups: List<GroupEntity>,
    val groupItems: List<GroupItemEntity>
) {
    fun summaryText(): String {
        val dateText = if (exportedAt > 0L) {
            DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(exportedAt))
        } else {
            "Unknown date"
        }
        return buildString {
            append("Backup from $dateText\n\n")
            append("• ${people.size} people\n")
            append("• ${debts.size} debt entries\n")
            append("• ${expenses.size} expenses\n")
            append("• ${subscriptions.size} subscriptions\n")
            append("• ${loans.size} EMI loans\n")
            append("• ${groups.size} groups (${groupItems.size} items)\n\n")
            append("Merge keeps existing entries when IDs match. Replace removes entries absent from this backup. Signed-in changes sync to your other devices.")
        }
    }
}

sealed class BackupParseResult {
    data class Success(val backup: HisabBackup) : BackupParseResult()
    data class Error(val message: String) : BackupParseResult()
}

object BackupManager {

    private val allowedDebtDirs = setOf("they_owe", "i_owe", "they_returned", "i_returned")
    private val allowedDebtStatuses = setOf("confirmed", "pending")
    private val allowedCycles = setOf("monthly", "quarterly", "yearly")
    private val allowedGroupModes = setOf("expense", "loan")

    fun suggestedFileName(): String = "hisabkitab-backup-${todayIso()}.json"

    fun encode(
        prefs: UserPrefs,
        people: List<PersonEntity>,
        debts: List<DebtEntity>,
        expenses: List<ExpenseEntity>,
        subscriptions: List<SubscriptionEntity>,
        loans: List<LoanEntity>,
        groups: List<GroupEntity>,
        groupItems: List<GroupItemEntity>
    ): String {
        val root = JSONObject()
        root.put("app", BACKUP_APP_ID)
        root.put("schemaVersion", BACKUP_SCHEMA_VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        // Local credentials & device-specific image paths are intentionally excluded.
        root.put(
            "prefs",
            JSONObject().apply {
                put("username", prefs.username)
                put("upiId", prefs.upiId)
                put("avatarPreset", normalizeAvatarPreset(prefs.avatarPreset))
                put("hideAmounts", prefs.hideAmounts)
                put("reducedMotion", prefs.reducedMotion)
                put("monthStartDay", prefs.monthStartDay.coerceIn(1, 28))
                put("themeMode", prefs.themeMode.name)
                put("simplifyDebts", prefs.simplifyDebts)
                put("currency", prefs.currency.name)
                put("language", prefs.appLanguage.name)
                put("reminders", prefs.autoBillReminders)
            }
        )

        root.put("people", JSONArray().apply {
            people.forEach { p ->
                put(
                    JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("publicId", p.publicId)
                        put("verified", p.verified)
                        put("avatarPreset", p.avatarPreset)
                        put("profileAvatarKey", p.profileAvatarKey)
                        put("createdAt", p.createdAt)
                    }
                )
            }
        })

        root.put("debts", JSONArray().apply {
            debts.forEach { d ->
                put(
                    JSONObject().apply {
                        put("currencyCode", d.currencyCode)
                        put("paymentCurrency", d.paymentCurrency)
                        put("paymentAmount", d.paymentAmount)
                        put("sharedPaymentId", d.sharedPaymentId)
                        put("allocationJson", d.allocationJson)
                        put("id", d.id)
                        put("personId", d.personId)
                        put("dir", d.dir)
                        put("amount", d.amount)
                        put("date", d.date)
                        put("note", d.note)
                        put("method", d.method)
                        put("verifiedStatus", d.verifiedStatus)
                        put("createdAt", d.createdAt)
                    }
                )
            }
        })

        root.put("expenses", JSONArray().apply {
            expenses.forEach { e ->
                put(
                    JSONObject().apply {
                        put("currencyCode", e.currencyCode)
                        put("principalPaid", e.principalPaid)
                        put("id", e.id)
                        put("amount", e.amount)
                        put("date", e.date)
                        put("categoryId", e.categoryId)
                        put("note", e.note)
                        put("method", e.method)
                        put("createdAt", e.createdAt)
                    }
                )
            }
        })

        root.put("subscriptions", JSONArray().apply {
            subscriptions.forEach { s ->
                put(
                    JSONObject().apply {
                        put("currencyCode", s.currencyCode)
                        put("id", s.id)
                        put("name", s.name)
                        put("amount", s.amount)
                        put("cycle", s.cycle)
                        put("nextDue", s.nextDue)
                        put("anchorDay", s.anchorDay)
                        put("paused", s.paused)
                        put("createdAt", s.createdAt)
                    }
                )
            }
        })

        root.put("loans", JSONArray().apply {
            loans.forEach { l ->
                put(
                    JSONObject().apply {
                        put("currencyCode", l.currencyCode)
                        put("lenderSchedule", l.lenderSchedule)
                        put("installmentPaid", l.installmentPaid)
                        put("id", l.id)
                        put("name", l.name)
                        put("principal", l.principal)
                        put("rate", l.rate)
                        put("tenure", l.tenure)
                        put("firstEmiDate", l.firstEmiDate)
                        put("paidCount", l.paidCount)
                        put("createdAt", l.createdAt)
                    }
                )
            }
        })

        root.put("groups", JSONArray().apply {
            groups.forEach { g ->
                put(
                    JSONObject().apply {
                        put("simplify", g.simplify)
                        put("inactiveMembersCsv", g.inactiveMembersCsv)
                        put("contactLinks", g.contactLinks)
                        put("id", g.id)
                        put("name", g.name)
                        put("type", g.type)
                        put("icon", g.icon)
                        put("membersCsv", g.membersCsv)
                        put("splitPreference", g.splitPreference)
                        put("createdAt", g.createdAt)
                    }
                )
            }
        })

        root.put("groupItems", JSONArray().apply {
            groupItems.forEach { gi ->
                put(
                    JSONObject().apply {
                        put("currencyCode", gi.currencyCode)
                        put("shareMinorCsv", gi.shareMinorCsv)
                        put("id", gi.id)
                        put("groupId", gi.groupId)
                        put("mode", gi.mode)
                        put("title", gi.title)
                        put("category", gi.category)
                        put("amount", gi.amount)
                        put("paidBy", gi.paidBy)
                        put("splitWithCsv", gi.splitWithCsv)
                        put("dateLabel", gi.dateLabel)
                        put("createdAt", gi.createdAt)
                    }
                )
            }
        })

        return root.toString(2)
    }

    fun readBoundedUtf8(stream: InputStream): String? {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read == -1) break
            total += read
            if (total > MAX_BACKUP_BYTES) return null
            out.write(buffer, 0, read)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    fun parse(rawJson: String): BackupParseResult {
        if (rawJson.isBlank()) {
            return BackupParseResult.Error("The selected backup file is empty.")
        }
        return try {
            val root = JSONObject(rawJson)
            if (root.optString("app") != BACKUP_APP_ID) {
                return BackupParseResult.Error("This file is not a valid HisabKitab backup.")
            }
            val version = root.optInt("schemaVersion", -1)
            if (version !in 1..BACKUP_SCHEMA_VERSION) {
                return BackupParseResult.Error("Unsupported backup version ($version).")
            }

            val exportedAt = root.optLong("exportedAt", 0L).coerceAtLeast(0L)
            val prefsObj = root.optJSONObject("prefs")
            val themeRaw = prefsObj?.optString("themeMode", AppThemeMode.AUTO.name) ?: AppThemeMode.AUTO.name
            val themeMode = AppThemeMode.entries.firstOrNull { it.name == themeRaw } ?: AppThemeMode.AUTO
            val prefs = BackupPrefs(
                username = (prefsObj?.optString("username", "You") ?: "You").trim().take(60).ifEmpty { "You" },
                upiId = (prefsObj?.optString("upiId", "") ?: "").trim().take(120),
                avatarPreset = normalizeAvatarPreset(prefsObj?.optString("avatarPreset", "male_01") ?: "male_01"),
                hideAmounts = prefsObj?.optBoolean("hideAmounts", false) ?: false,
                reducedMotion = prefsObj?.optBoolean("reducedMotion", false) ?: false,
                monthStartDay = (prefsObj?.optInt("monthStartDay", 1) ?: 1).coerceIn(1, 28),
                themeMode = themeMode,
                simplifyDebts = prefsObj?.optBoolean("simplifyDebts", true) ?: true,
                currency = AppCurrency.entries.find { it.name == prefsObj?.optString("currency") } ?: AppCurrency.INR,
                language = AppLanguage.entries.find { it.name == prefsObj?.optString("language") } ?: AppLanguage.ENGLISH,
                reminders = prefsObj?.optBoolean("reminders", false) ?: false
            )

            val people = parsePeople(root.getJSONArray("people"))
            val debts = parseDebts(root.getJSONArray("debts"))
            val expenses = parseExpenses(root.getJSONArray("expenses"))
            val subscriptions = parseSubscriptions(root.getJSONArray("subscriptions"))
            val loans = parseLoans(root.getJSONArray("loans"))
            val groups = parseGroups(root.getJSONArray("groups"))
            val groupItems = parseGroupItems(root.getJSONArray("groupItems"))

            require(people.map { it.id }.distinct().size == root.getJSONArray("people").length())
            require(debts.map { it.id }.distinct().size == root.getJSONArray("debts").length())
            require(expenses.map { it.id }.distinct().size == root.getJSONArray("expenses").length())
            require(subscriptions.map { it.id }.distinct().size == root.getJSONArray("subscriptions").length())
            require(loans.map { it.id }.distinct().size == root.getJSONArray("loans").length())
            require(groups.map { it.id }.distinct().size == root.getJSONArray("groups").length())
            require(groupItems.map { it.id }.distinct().size == root.getJSONArray("groupItems").length())
            val personIds = people.map { it.id }.toSet()
            val groupIds = groups.map { it.id }.toSet()
            require(debts.all { it.personId in personIds } && groupItems.all { it.groupId in groupIds })
            require(expenses.all { it.principalPaid.isFinite() && it.principalPaid in 0.0..it.amount })
            require(loans.all { it.tenure in 1..360 && it.installmentPaid.isFinite() && it.installmentPaid >= 0 })
            val allowedCurrencies = AppCurrency.entries.map { it.code }.toSet() + ""
            require((debts.map { it.currencyCode } + expenses.map { it.currencyCode } + subscriptions.map { it.currencyCode } +
                loans.map { it.currencyCode } + groupItems.map { it.currencyCode }).all { it in allowedCurrencies })
            for (group in groups) {
                val links = group.links()
                require(links.keys.all { it in group.members } && links.values.distinct().size == links.size)
            }
            for (entry in groupItems) {
                minorUnits(entry.amount)
                if (entry.shareMinorCsv.isNotEmpty()) entry.shares()
            }
            for (debt in debts) {
                minorUnits(debt.amount)
                require(debt.paymentCurrency in allowedCurrencies && debt.paymentAmount.isFinite() && debt.paymentAmount >= 0)
                if (debt.allocationJson.isNotEmpty()) {
                    val parts = JSONObject(debt.allocationJson)
                    val amounts = parts.keys().asSequence().map { parts.getLong(it) }.toList()
                    require(amounts.all { it > 0 } && amounts.fold(0L, Math::addExact) == minorUnits(debt.amount))
                }
            }
            loans.filter { it.lenderSchedule.isNotBlank() }.forEach { require(it.schedule().rows.size == it.tenure) }
            BackupParseResult.Success(
                HisabBackup(
                    schemaVersion = version,
                    exportedAt = exportedAt,
                    prefs = prefs,
                    people = people,
                    debts = debts,
                    expenses = expenses,
                    subscriptions = subscriptions,
                    loans = loans,
                    groups = groups,
                    groupItems = groupItems
                )
            )
        } catch (_: JSONException) {
            BackupParseResult.Error("Could not read backup file. Make sure it is valid JSON.")
        } catch (_: ArithmeticException) {
            BackupParseResult.Error("Amount outside the supported range.")
        } catch (_: IllegalArgumentException) {
            BackupParseResult.Error("Backup file contains invalid entries.")
        }
    }

    private fun parsePeople(arr: JSONArray?): List<PersonEntity> {
        if (arr == null) return emptyList()
        val result = ArrayList<PersonEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            val name = obj.optString("name").trim().take(80)
            if (id.isEmpty() || name.isEmpty()) continue
            val verified = obj.optBoolean("verified", false)
            result.add(
                PersonEntity(
                    id = id,
                    name = name,
                    verified = verified,
                    publicId = obj.optString("publicId"),
                    avatarPreset = if (verified) "" else obj.optString("avatarPreset", "").trim(),
                    avatarPhotoPath = "",
                    profileAvatarKey = if (verified) obj.optString("profileAvatarKey", "").trim() else "",
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()).coerceAtLeast(0L)
                )
            )
        }
        return result
    }

    private fun parseDebts(arr: JSONArray?): List<DebtEntity> {
        if (arr == null) return emptyList()
        val result = ArrayList<DebtEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            val personId = obj.optString("personId").trim()
            val amount = obj.optDouble("amount", Double.NaN)
            val dir = obj.optString("dir").trim()
            if (id.isEmpty() || personId.isEmpty() || !amount.isFinite() || amount < 0.0 || dir !in allowedDebtDirs) continue
            val status = obj.optString("verifiedStatus", "confirmed").trim().let {
                if (it in allowedDebtStatuses) it else "confirmed"
            }
            result.add(
                DebtEntity(
                    currencyCode = obj.optString("currencyCode", ""),
                    paymentCurrency = obj.optString("paymentCurrency", ""),
                    paymentAmount = obj.optDouble("paymentAmount", 0.0),
                    sharedPaymentId = obj.optString("sharedPaymentId"),
                    allocationJson = obj.optString("allocationJson", ""),
                    id = id,
                    personId = personId,
                    dir = dir,
                    amount = amount,
                    date = obj.optString("date", todayIso()).trim().ifEmpty { todayIso() },
                    note = obj.optString("note", "").trim().take(200),
                    method = obj.optString("method", "UPI").trim().ifEmpty { "UPI" }.take(30),
                    verifiedStatus = status,
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()).coerceAtLeast(0L)
                )
            )
        }
        return result
    }

    private fun parseExpenses(arr: JSONArray?): List<ExpenseEntity> {
        if (arr == null) return emptyList()
        val result = ArrayList<ExpenseEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            val amount = obj.optDouble("amount", Double.NaN)
            if (id.isEmpty() || !amount.isFinite() || amount < 0.0) continue
            result.add(
                ExpenseEntity(
                    currencyCode = obj.optString("currencyCode", ""),
                    principalPaid = obj.optDouble("principalPaid", 0.0),
                    id = id,
                    amount = amount,
                    date = obj.optString("date", todayIso()).trim().ifEmpty { todayIso() },
                    categoryId = obj.optString("categoryId", "other").trim().ifEmpty { "other" },
                    note = obj.optString("note", "").trim().take(200),
                    method = obj.optString("method", "UPI").trim().ifEmpty { "UPI" }.take(30),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()).coerceAtLeast(0L)
                )
            )
        }
        return result
    }

    private fun parseSubscriptions(arr: JSONArray?): List<SubscriptionEntity> {
        if (arr == null) return emptyList()
        val result = ArrayList<SubscriptionEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            val name = obj.optString("name").trim().take(100)
            val amount = obj.optDouble("amount", Double.NaN)
            if (id.isEmpty() || name.isEmpty() || !amount.isFinite() || amount < 0.0) continue
            val cycle = obj.optString("cycle", "monthly").trim().let {
                if (it in allowedCycles) it else "monthly"
            }
            result.add(
                SubscriptionEntity(
                    currencyCode = obj.optString("currencyCode", ""),
                    id = id,
                    name = name,
                    amount = amount,
                    cycle = cycle,
                    anchorDay = obj.optInt("anchorDay", 0).also { require(it in 0..31) },
                    nextDue = obj.optString("nextDue", todayIso(30)).trim().ifEmpty { todayIso(30) },
                    paused = obj.optBoolean("paused", false),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()).coerceAtLeast(0L)
                )
            )
        }
        return result
    }

    private fun parseLoans(arr: JSONArray?): List<LoanEntity> {
        if (arr == null) return emptyList()
        val result = ArrayList<LoanEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            val name = obj.optString("name").trim().take(100)
            val principal = obj.optDouble("principal", Double.NaN)
            val rate = obj.optDouble("rate", Double.NaN)
            if (id.isEmpty() || name.isEmpty() || !principal.isFinite() || principal < 0.0 || !rate.isFinite() || rate < 0.0) continue
            val tenure = obj.optInt("tenure", 1).coerceAtLeast(1)
            val paidCount = obj.optInt("paidCount", 0).coerceIn(0, tenure)
            result.add(
                LoanEntity(
                    currencyCode = obj.optString("currencyCode", ""),
                    lenderSchedule = obj.optString("lenderSchedule"),
                    installmentPaid = obj.optDouble("installmentPaid", 0.0),
                    id = id,
                    name = name,
                    principal = principal,
                    rate = rate,
                    tenure = tenure,
                    firstEmiDate = obj.optString("firstEmiDate", todayIso(7)).trim().ifEmpty { todayIso(7) },
                    paidCount = paidCount,
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()).coerceAtLeast(0L)
                )
            )
        }
        return result
    }

    private fun parseGroups(arr: JSONArray?): List<GroupEntity> {
        if (arr == null) return emptyList()
        val result = ArrayList<GroupEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            val name = obj.optString("name").trim().take(80)
            if (id.isEmpty() || name.isEmpty()) continue
            result.add(
                GroupEntity(
                    simplify = obj.optBoolean("simplify"),
                    inactiveMembersCsv = obj.optString("inactiveMembersCsv", ""),
                    contactLinks = obj.optString("contactLinks", ""),
                    id = id,
                    name = name,
                    type = obj.optString("type", "Friends").trim().ifEmpty { "Friends" }.take(30),
                    icon = obj.optString("icon", "☕").trim().ifEmpty { "☕" }.take(12),
                    membersCsv = obj.optString("membersCsv", "You").trim().ifEmpty { "You" },
                    splitPreference = obj.optString("splitPreference", "Half each").trim().ifEmpty { "Half each" }.take(40),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()).coerceAtLeast(0L)
                )
            )
        }
        return result
    }

    private fun parseGroupItems(arr: JSONArray?): List<GroupItemEntity> {
        if (arr == null) return emptyList()
        val result = ArrayList<GroupItemEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            val groupId = obj.optString("groupId").trim()
            val amount = obj.optDouble("amount", Double.NaN)
            if (id.isEmpty() || groupId.isEmpty() || !amount.isFinite() || amount < 0.0) continue
            val mode = obj.optString("mode", "expense").trim().let {
                if (it in allowedGroupModes) it else "expense"
            }
            result.add(
                GroupItemEntity(
                    currencyCode = obj.optString("currencyCode", ""),
                    shareMinorCsv = obj.optString("shareMinorCsv", ""),
                    id = id,
                    groupId = groupId,
                    mode = mode,
                    title = obj.optString("title", "Expense").trim().take(120),
                    category = obj.optString("category", "Other").trim().take(60),
                    amount = amount,
                    paidBy = obj.optString("paidBy", "You").trim().ifEmpty { "You" }.take(60),
                    splitWithCsv = obj.optString("splitWithCsv", "You").trim().ifEmpty { "You" },
                    dateLabel = obj.optString("dateLabel", "Today").trim().ifEmpty { "Today" }.take(40),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()).coerceAtLeast(0L)
                )
            )
        }
        return result
    }
}
