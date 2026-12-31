package com.example.data

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.IOException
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
            val columns = it.columnNames
            buildList { while (it.moveToNext()) add(readRow(it, columns)) }
        }
    }

    private fun readRow(cursor: Cursor, columns: Array<String>): JSONObject {
        val row = JSONObject()
        for ((i, name) in columns.withIndex()) {
            if (name == "avatarPhotoPath") continue
            val value: Any = when (cursor.getType(i)) {
                Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(i)
                Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(i)
                else -> cursor.getString(i)
            }
            row.put(name, value)
        }
        return row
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

    private fun write(
        db: SupportSQLiteDatabase,
        table: String,
        id: String,
        row: JSONObject?,
        ignoreExisting: Boolean = false
    ): Boolean {
        require(table in tables)
        if (row == null) {
            db.delete(table, "id=?", arrayOf(id))
            return false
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
        val strategy = if (ignoreExisting) SQLiteDatabase.CONFLICT_IGNORE else SQLiteDatabase.CONFLICT_REPLACE
        return db.insert(table, strategy, values) != -1L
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

    private val queueMayHaveItems = java.util.concurrent.atomic.AtomicBoolean(true)

    suspend fun queueShare(path: String, payload: JSONObject) {
        require(path == "cloud/debts" || path == "cloud/settlements")
        transaction { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS share_queue (id TEXT PRIMARY KEY, path TEXT NOT NULL, payload TEXT NOT NULL)")
            db.execSQL("INSERT OR IGNORE INTO share_queue VALUES (?,?,?)",
                arrayOf(payload.getString("id"), path, payload.toString()))
        }
        queueMayHaveItems.set(true)
    }

    suspend fun sendQueued() = lock.withLock {
        if (!queueMayHaveItems.get()) return@withLock
        val token = prefs.tokenFor(account) ?: return@withLock
        if (!queueMayHaveItems.getAndSet(false)) return@withLock
        try {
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
        } catch (error: Throwable) {
            queueMayHaveItems.set(true)
            throw error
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
            if (records.length() > 0) transaction { db ->
                for (i in 0 until records.length()) {
                    val record = records.getJSONObject(i)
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
                            if (conflict && resolution != key) return@transaction LedgerConflict(key)
                            if (!(conflict && keepDevice)) write(db, table, id, remote)
                            remember(db, key, revision, remote)
                            if (conflict) resolution = null
                        }
                    }
                    set(db, "cursor", record.getString("seq"))
                }
                null
            }?.let { throw it }
            cursor = page.getString("next_cursor")
        } while (page.getBoolean("has_more"))

        val changes = transaction { db ->
            val pending = mutableListOf<JSONObject>()
            for (table in tables) {
                // Stream joined rows so unchanged records need neither a second query nor a retained map.
                db.query("SELECT t.*, m.revision, m.row_json FROM $table t LEFT JOIN mobile_sync m ON m.id = ? || t.id",
                    arrayOf("$table/")).use { cursor ->
                    val n = cursor.columnCount - 2
                    val columns = cursor.columnNames.copyOfRange(0, n)
                    while (cursor.moveToNext()) {
                        val row = readRow(cursor, columns)
                        val encoded = canonical(row)
                        val saved = cursor.getString(n + 1)
                        if (encoded == saved || (saved != null && encoded == canonical(normalize(table, JSONObject(saved))))) continue
                        val key = "$table/" + row.getString("id")
                        pending.add(JSONObject().put("entity_type", kind).put("id", key)
                            .put("base_revision", if (cursor.isNull(n)) 0L else cursor.getLong(n)).put("deleted", false)
                            .put("payload", JSONObject().put("id", key).put("table", table).put("row", row)))
                    }
                }
                db.query("SELECT m.id,m.revision FROM mobile_sync m WHERE m.id GLOB ? AND m.row_json IS NOT NULL " +
                    "AND NOT EXISTS (SELECT 1 FROM $table t WHERE t.id = substr(m.id, ?))",
                    arrayOf<Any>("$table/*", table.length + 2)).use { cursor ->
                    while (cursor.moveToNext()) {
                        pending.add(JSONObject().put("entity_type", kind).put("id", cursor.getString(0))
                            .put("base_revision", cursor.getLong(1)).put("deleted", true))
                    }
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

    private suspend fun <T> guestTransaction(block: (SupportSQLiteDatabase) -> T): T = guest.withTransaction {
        val db = guest.openHelper.writableDatabase
        db.execSQL("CREATE TABLE IF NOT EXISTS mobile_sync_settings (id TEXT PRIMARY KEY, value TEXT NOT NULL)")
        block(db)
    }

    /**
     * Merges logged-out guest rows into this account DB preserving original IDs (so kb_p_/kb_d_
     * deduplicate cleanly on repeat Khatabook imports and server sync).
     * Never overwrites existing/edited account rows, and never merges one account's claimed guest
     * rows into a different account after logout.
     */
    suspend fun importGuest(): Boolean = lock.withLock {
        if (guest === local) return@withLock false
        if (prefs.tokenFor(account) == null) return@withLock false

        // Phase 1: Claim unclaimed guest rows for this account and snapshot them.
        val source: Map<String, List<JSONObject>> = guestTransaction { db ->
            val owner = setting(db, "guest_owner")
            val snapshot = tables.associateWith { rows(db, it) }
            val hasRows = snapshot.values.any { it.isNotEmpty() }
            if (!hasRows) {
                if (owner != null) db.delete("mobile_sync_settings", "id=?", arrayOf("guest_owner"))
                return@guestTransaction emptyMap()
            }
            if (owner != null && owner != account) {
                // Guest rows belong to a different account — refuse cross-account merge.
                return@guestTransaction emptyMap()
            }
            set(db, "guest_owner", account)
            snapshot
        }
        if (source.isEmpty()) return@withLock false

        // Phase 2: Copy into account DB using original IDs with CONFLICT_IGNORE (single transaction).
        val insertedCount = transaction { db ->
            var added = 0
            for ((table, entries) in source) {
                for (rawRow in entries) {
                    val row = JSONObject(rawRow.toString())
                    if (table == "debts") row.put("sharedPaymentId", "")
                    if (write(db, table, row.getString("id"), row, ignoreExisting = true)) {
                        added++
                    }
                }
            }
            added
        }

        // Phase 3: Only after Phase 2 committed, remove the copied rows from the guest DB so
        // logging out starts clean and no other account can later import them.
        guestTransaction { db ->
            for ((table, entries) in source) {
                for (row in entries) {
                    db.delete(table, "id=?", arrayOf(row.getString("id")))
                }
            }
            val stillHasRows = tables.any { table ->
                db.query("SELECT COUNT(*) FROM $table").use { it.moveToFirst(); it.getInt(0) > 0 }
            }
            if (!stillHasRows) {
                db.delete("mobile_sync_settings", "id=?", arrayOf("guest_owner"))
            }
        }

        insertedCount > 0
    }
}
