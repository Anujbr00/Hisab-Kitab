package com.example.data

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

class LedgerConflict(val entry: String) : IOException("This device and another device edited $entry.")

class LedgerSync internal constructor(
    private val local: HisabDatabase,
    private val guest: HisabDatabase,
    private val prefs: UserPreferencesRepository,
    private val account: String,
    private val api: AccountClient = AccountApi
) {
    private val lock = Mutex()
    private val tables = listOf("people", "debts", "expenses", "subscriptions", "loans", "split_groups", "group_items")
    private val kind = "android_ledger_entry"

    private suspend fun <T> transaction(block: (SupportSQLiteDatabase) -> T): T = local.withTransaction {
        val db = local.openHelper.writableDatabase
        db.execSQL("CREATE TABLE IF NOT EXISTS mobile_sync (id TEXT PRIMARY KEY, revision INTEGER NOT NULL, row_json TEXT)")
        db.execSQL("CREATE TABLE IF NOT EXISTS mobile_sync_settings (id TEXT PRIMARY KEY, value TEXT NOT NULL)")
        block(db)
    }

    private fun setting(db: SupportSQLiteDatabase, id: String): String? =
        db.query("SELECT value FROM mobile_sync_settings WHERE id=?", arrayOf(id)).use {
            if (it.moveToFirst()) it.getString(0) else null
        }

    private fun set(db: SupportSQLiteDatabase, id: String, value: String) {
        db.execSQL("INSERT OR REPLACE INTO mobile_sync_settings VALUES (?,?)", arrayOf(id, value))
    }

    private fun rows(db: SupportSQLiteDatabase, table: String, id: String? = null): List<JSONObject> {
        require(table in tables)
        val cursor = if (id == null) db.query("SELECT * FROM $table")
            else db.query("SELECT * FROM $table WHERE id=?", arrayOf(id))
        return cursor.use {
            buildList {
                while (it.moveToNext()) {
                    val row = JSONObject()
                    for ((i, name) in it.columnNames.withIndex()) {
                        if (name == "avatarPhotoPath") continue
                        val value: Any = when (it.getType(i)) {
                            Cursor.FIELD_TYPE_INTEGER -> it.getLong(i)
                            Cursor.FIELD_TYPE_FLOAT -> it.getDouble(i)
                            else -> it.getString(i)
                        }
                        row.put(name, value)
                    }
                    add(row)
                }
            }
        }
    }

    private fun normalize(table: String, row: JSONObject?): JSONObject? = row?.apply {
        if (table == "subscriptions" && !has("anchorDay")) put("anchorDay", 0)
        if (table == "group_items" && !has("shareMinorCsv")) put("shareMinorCsv", "")
        if (table == "split_groups" && !has("simplify")) put("simplify", 0)
        if (table == "split_groups" && !has("inactiveMembersCsv")) put("inactiveMembersCsv", "")
        if (table == "split_groups" && !has("contactLinks")) put("contactLinks", "")
        if (table == "debts" && !has("paymentCurrency")) put("paymentCurrency", "")
        if (table == "debts" && !has("paymentAmount")) put("paymentAmount", 0.0)
        if (table == "debts" && !has("sharedPaymentId")) put("sharedPaymentId", "")
        if (table == "debts" && !has("allocationJson")) put("allocationJson", "")
        if (table == "people" && !has("publicId")) put("publicId", "")
        if (table in listOf("expenses", "debts", "subscriptions", "loans", "group_items") && !has("currencyCode"))
            put("currencyCode", "")
        if (table == "expenses" && !has("principalPaid")) put("principalPaid", 0)
        if (table == "loans" && !has("lenderSchedule")) put("lenderSchedule", "")
        if (table == "loans" && !has("installmentPaid")) put("installmentPaid", 0)
    }

    private fun canonical(row: JSONObject?): String? = row?.let {
        val ordered = JSONObject()
        for (key in it.keys().asSequence().sorted()) ordered.put(key, it.get(key))
        ordered.toString()
    }

    private fun write(db: SupportSQLiteDatabase, table: String, id: String, row: JSONObject?) {
        require(table in tables)
        if (row == null) {
            db.delete(table, "id=?", arrayOf(id))
            return
        }
        require(row.getString("id") == id)
        val values = ContentValues()
        db.query("SELECT * FROM $table LIMIT 0").use { schema ->
            for (name in schema.columnNames) {
                if (name == "avatarPhotoPath") {
                    val photo = db.query("SELECT avatarPhotoPath FROM people WHERE id=?", arrayOf(id)).use {
                        if (it.moveToFirst()) it.getString(0) else ""
                    }
                    values.put(name, photo)
                } else when (val v = row.get(name)) {
                    is String -> values.put(name, v)
                    is Number -> if (v is Double || v is Float) values.put(name, v.toDouble()) else values.put(name, v.toLong())
                    else -> throw IOException("Unsupported field in cloud ledger.")
                }
            }
        }
        db.insert(table, SQLiteDatabase.CONFLICT_REPLACE, values)
    }

    private data class Base(val revision: Long, val row: String?)
    private fun base(db: SupportSQLiteDatabase, id: String): Base =
        db.query("SELECT revision,row_json FROM mobile_sync WHERE id=?", arrayOf(id)).use {
            if (it.moveToFirst()) Base(it.getLong(0), canonical(normalize(id.substringBefore('/'), it.getString(1)?.let(::JSONObject)))) else Base(0, null)
        }

    private fun remember(db: SupportSQLiteDatabase, id: String, revision: Long, row: JSONObject?) {
        val values = ContentValues().apply {
            put("id", id)
            put("revision", revision)
            put("row_json", canonical(row))
        }
        db.insert("mobile_sync", SQLiteDatabase.CONFLICT_REPLACE, values)
    }

    suspend fun queueShare(path: String, payload: JSONObject) {
        require(path == "cloud/debts" || path == "cloud/settlements")
        transaction { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS share_queue (id TEXT PRIMARY KEY, path TEXT NOT NULL, payload TEXT NOT NULL)")
            db.execSQL("INSERT OR IGNORE INTO share_queue VALUES (?,?,?)",
                arrayOf(payload.getString("id"), path, payload.toString()))
        }
    }

    suspend fun sendQueued() = lock.withLock {
        val token = prefs.tokenFor(account) ?: return@withLock
        val requests = transaction { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS share_queue (id TEXT PRIMARY KEY, path TEXT NOT NULL, payload TEXT NOT NULL)")
            db.query("SELECT id,path,payload FROM share_queue ORDER BY rowid").use { cursor ->
                buildList { while (cursor.moveToNext()) add(Triple(cursor.getString(0), cursor.getString(1), cursor.getString(2))) }
            }
        }
        for ((id, path, body) in requests) {
            api.request(path, JSONObject(body), token)
            transaction { it.delete("share_queue", "id=?", arrayOf(id)) }
        }
    }

    suspend fun guestCounts(): String = guest.withTransaction {
        val db = guest.openHelper.readableDatabase
        tables.joinToString(", ") { table ->
            val size = db.query("SELECT COUNT(*) FROM $table").use { it.moveToFirst(); it.getInt(0) }
            "$size ${table.replace('_', ' ')}"
        }
    }

    suspend fun synchronize(resolve: String? = null, keepDevice: Boolean = false) = lock.withLock {
        val token = prefs.tokenFor(account) ?: throw IOException("Sign in to sync your ledger.")
        var cursor = transaction { setting(it, "cursor") ?: "0" }
        var resolution = resolve
        do {
            val page = api.request("cloud/sync/pull?cursor=$cursor&limit=100", token = token)
            val records = page.getJSONArray("records")
            for (i in 0 until records.length()) {
                val record = records.getJSONObject(i)
                transaction { db ->
                    if (record.getString("entity_type") == kind) {
                        val key = record.getString("id")
                        val table = key.substringBefore('/')
                        val id = key.substringAfter('/')
                        val old = base(db, key)
                        val revision = record.getLong("revision")
                        if (revision > old.revision) {
                            val remote = normalize(table, record.optJSONObject("payload")?.getJSONObject("row"))
                            val device = canonical(rows(db, table, id).firstOrNull())
                            val conflict = device != old.row && device != canonical(remote)
                            if (conflict && resolution != key) throw LedgerConflict(key)
                            if (!(conflict && keepDevice)) write(db, table, id, remote)
                            remember(db, key, revision, remote)
                            if (conflict) resolution = null
                        }
                    }
                    set(db, "cursor", record.getString("seq"))
                }
            }
            cursor = page.getString("next_cursor")
        } while (page.getBoolean("has_more"))

        val changes = transaction { db ->
            val pending = mutableListOf<JSONObject>()
            for (table in tables) {
                val current = rows(db, table).associateBy { it.getString("id") }
                val ids = current.keys.toMutableSet()
                db.query("SELECT id FROM mobile_sync WHERE row_json IS NOT NULL AND id LIKE ?", arrayOf("$table/%")).use {
                    while (it.moveToNext()) ids.add(it.getString(0).substringAfter('/'))
                }
                for (id in ids) {
                    val key = "$table/$id"
                    val old = base(db, key)
                    val row = current[id]
                    if (canonical(row) == old.row) continue
                    pending.add(JSONObject().put("entity_type", kind).put("id", key)
                        .put("base_revision", old.revision).put("deleted", row == null)
                        .put("payload", row?.let { JSONObject().put("id", key).put("table", table).put("row", it) }))
                }
            }
            pending
        }
        for (batch in changes.chunked(16)) {
            val response = api.request("cloud/sync/push", JSONObject().put("changes", JSONArray(batch)), token)
            val results = response.getJSONArray("results")
            for (i in 0 until results.length()) {
                val item = results.getJSONObject(i)
                when (item.getString("status")) {
                    "applied" -> {
                        val record = item.getJSONObject("record")
                        transaction { remember(it, record.getString("id"), record.getLong("revision"),
                            record.optJSONObject("payload")?.getJSONObject("row")) }
                    }
                    "conflict" -> throw IOException("Another device just synced. Sync again to compare changes.")
                    else -> throw IOException("Server rejected a ledger entry: " + item.optJSONObject("error")?.optString("message"))
                }
            }
        }
    }

    suspend fun importGuest(): Boolean = lock.withLock {
        check(prefs.tokenFor(account) != null)
        val source = guest.withTransaction {
            tables.associateWith { rows(guest.openHelper.readableDatabase, it) }
        }
        transaction { db ->
            if (setting(db, "imported") != null) return@transaction false
            val prefix = UUID.randomUUID().toString() + "-"
            for ((table, entries) in source) for (row in entries) {
                val originalId = row.getString("id")
                for (key in listOf("id", "personId", "groupId")) {
                    if (row.has(key)) row.put(key, prefix + row.getString(key))
                }
                if (table == "expenses") {
                    for ((kind, parents) in listOf("emi" to "loans", "sub" to "subscriptions")) {
                        if (source.getValue(parents).none { originalId.startsWith("${kind}_${it.getString("id")}_") }) continue
                        row.put("id", "${kind}_" + prefix + originalId.removePrefix("${kind}_"))
                    }
                }
                if (table == "debts") {
                    row.put("sharedPaymentId", "")
                    if (row.optString("allocationJson").isNotBlank()) {
                        val old = JSONObject(row.getString("allocationJson"))
                        val copied = JSONObject()
                        for (key in old.keys()) {
                            val parts = key.split('/')
                            val mapped = if (parts.size == 3 && parts.first() == "group")
                                "group/$prefix${parts[1]}/$prefix${parts[2]}" else prefix + key
                            copied.put(mapped, old.getLong(key))
                        }
                        row.put("allocationJson", copied.toString())
                    }
                }
                if (table == "split_groups" && row.optString("contactLinks").isNotBlank()) {
                    val links = JSONObject(row.getString("contactLinks"))
                    for (member in links.keys().asSequence().toList()) links.put(member, prefix + links.getString(member))
                    row.put("contactLinks", links.toString())
                }
                write(db, table, row.getString("id"), row)
            }
            set(db, "imported", "yes")
            true
        }
    }
}
