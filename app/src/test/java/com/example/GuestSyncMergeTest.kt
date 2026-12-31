package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AccountClient
import com.example.data.DebtEntity
import com.example.data.HisabDatabase
import com.example.data.HisabRepository
import com.example.data.KhatabookImportParser
import com.example.data.KhatabookMessage
import com.example.data.LedgerConflict
import com.example.data.LedgerSync
import com.example.data.UserPreferencesRepository
import com.example.data.computePersonStats
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GuestSyncMergeTest {

    private fun sampleKhatabookJson(): String = """
        {
          "type": "done",
          "books": [{
            "id": "b1",
            "name": "Main",
            "people": [{
              "id": "cust_1",
              "name": "Aarav",
              "entries": [
                {"id": "tx_1", "date": "2026-01-10", "amountPaise": 1500000, "direction": "gave", "raw": {"description": "Opening"}},
                {"id": "tx_2", "date": "2026-01-12", "amountPaise": 700000, "direction": "gave", "raw": {"description": "Second"}}
              ]
            }]
          }]
        }
    """.trimIndent()

    private class FakeCloudServer : AccountClient("http://localhost/") {
        val records = linkedMapOf<String, JSONObject>()
        var failNetwork = false
        var failPush = false
        val pushedIds = mutableListOf<String>()

        override suspend fun request(
            path: String,
            body: JSONObject?,
            token: String?,
            method: String
        ): JSONObject {
            if (failNetwork) throw IOException("Offline")
            if (path.startsWith("cloud/sync/pull?")) {
                val arr = JSONArray()
                val cursor = path.substringAfter("cursor=").substringBefore("&").toIntOrNull() ?: 0
                records.values.forEach { rec ->
                    if ((rec.optString("seq").toIntOrNull() ?: 0) > cursor) {
                        arr.put(rec)
                    }
                }
                return JSONObject()
                    .put("records", arr)
                    .put("next_cursor", records.size.toString())
                    .put("has_more", false)
            }
            if (path == "cloud/sync/push") {
                if (failPush) throw IOException("Push failed")
                val changes = body!!.getJSONArray("changes")
                val results = JSONArray()
                for (i in 0 until changes.length()) {
                    val ch = changes.getJSONObject(i)
                    val id = ch.getString("id")
                    pushedIds.add(id)
                    val rev = (records[id]?.optLong("revision") ?: 0L) + 1L
                    val rec = JSONObject()
                        .put("id", id)
                        .put("entity_type", ch.getString("entity_type"))
                        .put("revision", rev)
                        .put("seq", (records.size + 1).toString())
                        .put("payload", ch.optJSONObject("payload"))
                    records[id] = rec
                    results.put(JSONObject().put("status", "applied").put("record", rec))
                }
                return JSONObject().put("results", results)
            }
            error("Unexpected path: $path")
        }
    }

    @Test
    fun unchangedRowsAreSkippedAndDeletedIdsCanBeRecreated() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java).build()
        val prefs = UserPreferencesRepository(context)
        val server = FakeCloudServer()
        val person = com.example.data.PersonEntity("p/1", "Maya")
        try {
            prefs.setSignedInSession("a@example.test", "A", "tok-a", "acc-a")
            val sync = LedgerSync(db, db, prefs, "acc-a", server)
            db.dao().insertPerson(person)
            repeat(2) { sync.synchronize() }
            assertEquals(listOf("people/p/1"), server.pushedIds)
            db.dao().deletePerson(person.id)
            repeat(2) { sync.synchronize() }
            assertEquals(2, server.pushedIds.size)
            assertFalse(server.records.getValue("people/p/1").has("payload"))
            db.dao().insertPerson(person)
            sync.synchronize()
            assertEquals(3L, server.records.getValue("people/p/1").getLong("revision"))
        } finally {
            prefs.clearSignedInSession("tok-a")
            db.close()
        }
    }

    @Test
    fun emptyShareQueueWakesAfterEnqueueAndRetriesAfterFailure() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java).build()
        val prefs = UserPreferencesRepository(context)
        var attempts = 0
        val api = object : AccountClient("http://localhost/") {
            override suspend fun request(path: String, body: JSONObject?, token: String?, method: String): JSONObject {
                if (++attempts == 1) throw IOException("offline")
                return JSONObject()
            }
        }
        try {
            prefs.setSignedInSession("a@example.test", "A", "tok-a", "acc-a")
            val sync = LedgerSync(db, db, prefs, "acc-a", api)
            sync.sendQueued()
            sync.queueShare("cloud/debts", JSONObject().put("id", "debt"))
            assertTrue(runCatching { sync.sendQueued() }.exceptionOrNull() is IOException)
            repeat(2) { sync.sendQueued() }
            assertEquals(2, attempts)
        } finally {
            prefs.clearSignedInSession("tok-a")
            db.close()
        }
    }

    @Test
    fun loggedOutImportThenLoginPreservesIdsUploadsAndAvoidsDuplicatesOnReimport() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val guestDb = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java).build()
        val accountDb = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java).build()
        val prefs = UserPreferencesRepository(context)
        val server = FakeCloudServer()
        try {
            val preview = (KhatabookImportParser.parseMessage(sampleKhatabookJson()) as KhatabookMessage.Done).preview
            // 1. Logged-out Khatabook import into guest DB
            HisabRepository(guestDb.dao(), prefs, guestDb).importKhatabook(preview)
            assertEquals(22000.0, computePersonStats("kb_p_cust_1", guestDb.dao().observeDebts().first()).confirmed, 0.001)

            // 2. Login as account A and run guest merge + sync
            prefs.setSignedInSession("a@example.test", "A", "tok-a", "acc-a")
            val sync = LedgerSync(accountDb, guestDb, prefs, "acc-a", server)
            assertTrue(sync.importGuest())
            sync.synchronize()

            // Guest DB is cleared after committed migration
            assertTrue(guestDb.dao().observePeople().first().isEmpty())
            assertTrue(guestDb.dao().observeDebts().first().isEmpty())

            // Exact kb_p_/kb_d_ IDs preserved locally and on server (NO UUID prefix!)
            assertEquals(listOf("kb_p_cust_1"), accountDb.dao().observePeople().first().map { it.id })
            assertEquals(listOf("kb_d_tx_1", "kb_d_tx_2"), accountDb.dao().observeDebts().first().map { it.id }.sorted())
            assertTrue(server.pushedIds.containsAll(listOf("people/kb_p_cust_1", "debts/kb_d_tx_1", "debts/kb_d_tx_2")))
            assertFalse(server.pushedIds.any { it.contains("-kb_") })
            assertEquals(22000.0, computePersonStats("kb_p_cust_1", accountDb.dao().observeDebts().first()).confirmed, 0.001)

            // 3. Repeat Khatabook import while logged in -> zero duplicates, total stays 22,000
            val repeatResult = HisabRepository(accountDb.dao(), prefs, accountDb, sync).importKhatabook(preview)
            assertEquals(0, repeatResult.newPeopleCount)
            assertEquals(0, repeatResult.newDebtsCount)
            assertEquals(2, accountDb.dao().observeDebts().first().size)
            assertEquals(22000.0, computePersonStats("kb_p_cust_1", accountDb.dao().observeDebts().first()).confirmed, 0.001)
        } finally {
            prefs.clearSignedInSession()
            guestDb.close()
            accountDb.close()
        }
    }

    @Test
    fun loginWhileOfflineOrFailedPushKeepsAllLocalData() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val guestDb = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java).build()
        val accountDb = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java).build()
        val prefs = UserPreferencesRepository(context)
        val server = FakeCloudServer().apply { failNetwork = true }
        try {
            val preview = (KhatabookImportParser.parseMessage(sampleKhatabookJson()) as KhatabookMessage.Done).preview
            HisabRepository(guestDb.dao(), prefs, guestDb).importKhatabook(preview)

            prefs.setSignedInSession("a@example.test", "A", "tok-a", "acc-a")
            val sync = LedgerSync(accountDb, guestDb, prefs, "acc-a", server)
            assertTrue(sync.importGuest())
            try {
                sync.synchronize()
                fail("Expected IOException while offline")
            } catch (_: IOException) {
                // Expected offline failure
            }

            // All local data remains safely in account DB
            assertEquals(2, accountDb.dao().observeDebts().first().size)
            assertEquals(22000.0, computePersonStats("kb_p_cust_1", accountDb.dao().observeDebts().first()).confirmed, 0.001)

            // Even if pull succeeds and push fails partially, local data stays intact
            server.failNetwork = false
            server.failPush = true
            try {
                sync.synchronize()
                fail("Expected IOException on failed push")
            } catch (_: IOException) {
                // Expected
            }
            assertEquals(2, accountDb.dao().observeDebts().first().size)
            assertEquals(22000.0, computePersonStats("kb_p_cust_1", accountDb.dao().observeDebts().first()).confirmed, 0.001)
        } finally {
            prefs.clearSignedInSession()
            guestDb.close()
            accountDb.close()
        }
    }

    @Test
    fun loginWithExistingServerDataMergesByIdWithoutOverwritingOrDuplicating() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val guestDb = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java).build()
        val accountDb = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java).build()
        val prefs = UserPreferencesRepository(context)
        val server = FakeCloudServer()
        try {
            // Guest has tx_1 (older unedited) and tx_2 (brand new)
            val preview = (KhatabookImportParser.parseMessage(sampleKhatabookJson()) as KhatabookMessage.Done).preview
            HisabRepository(guestDb.dao(), prefs, guestDb).importKhatabook(preview)
            val guestPerson = guestDb.dao().observePeople().first().single()

            // Seed server with same existing account person + one edited Khatabook debt
            val serverPerson = JSONObject("""{"id":"kb_p_cust_1","name":"Aarav","verified":0,"avatarPreset":"","profileAvatarKey":"","publicId":"","createdAt":${guestPerson.createdAt}}""")
            val serverDebt = JSONObject("""{"id":"kb_d_tx_1","personId":"kb_p_cust_1","dir":"they_owe","amount":16000.0,"date":"2026-01-10","note":"Edited on server","method":"Khatabook","verifiedStatus":"confirmed","createdAt":1,"currencyCode":"INR","paymentCurrency":"","paymentAmount":0.0,"sharedPaymentId":"","allocationJson":""}""")
            server.records["people/kb_p_cust_1"] = JSONObject()
                .put("id", "people/kb_p_cust_1").put("entity_type", "android_ledger_entry")
                .put("revision", 2).put("seq", "1")
                .put("payload", JSONObject().put("row", serverPerson))
            server.records["debts/kb_d_tx_1"] = JSONObject()
                .put("id", "debts/kb_d_tx_1").put("entity_type", "android_ledger_entry")
                .put("revision", 2).put("seq", "2")
                .put("payload", JSONObject().put("row", serverDebt))

            prefs.setSignedInSession("a@example.test", "A", "tok-a", "acc-a")
            val sync = LedgerSync(accountDb, guestDb, prefs, "acc-a", server)
            sync.importGuest()

            // First sync detects genuine conflict on kb_d_tx_1 instead of silently overwriting
            try {
                sync.synchronize()
                fail("Expected LedgerConflict when guest tx_1 differs from server tx_1")
            } catch (c: LedgerConflict) {
                assertEquals("debts/kb_d_tx_1", c.entry)
            }

            // Resolving with server version keeps server edit (16,000) and pushes new tx_2 (7,000) -> 23,000, NO duplicate!
            sync.synchronize(resolve = "debts/kb_d_tx_1", keepDevice = false)
            val debts = accountDb.dao().observeDebts().first()
            assertEquals(2, debts.size)
            assertEquals(16000.0, debts.first { it.id == "kb_d_tx_1" }.amount, 0.001)
            assertEquals(7000.0, debts.first { it.id == "kb_d_tx_2" }.amount, 0.001)
            assertEquals(23000.0, computePersonStats("kb_p_cust_1", debts).confirmed, 0.001)
            assertTrue(server.records.containsKey("debts/kb_d_tx_2"))
        } finally {
            prefs.clearSignedInSession()
            guestDb.close()
            accountDb.close()
        }
    }

    @Test
    fun claimedGuestDataDoesNotMergeIntoSecondAccountAfterLogout() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val guestDb = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java).build()
        val accountADb = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java).build()
        val accountBDb = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java).build()
        val prefs = UserPreferencesRepository(context)
        val server = FakeCloudServer()
        try {
            val preview = (KhatabookImportParser.parseMessage(sampleKhatabookJson()) as KhatabookMessage.Done).preview
            HisabRepository(guestDb.dao(), prefs, guestDb).importKhatabook(preview)

            // Account A claims & merges guest data (guest DB gets cleared)
            prefs.setSignedInSession("a@example.test", "A", "tok-a", "acc-a")
            assertTrue(LedgerSync(accountADb, guestDb, prefs, "acc-a", server).importGuest())
            assertEquals(2, accountADb.dao().observeDebts().first().size)

            // Logout and login to Account B -> B gets 0 rows from A
            prefs.clearSignedInSession()
            prefs.setSignedInSession("b@example.test", "B", "tok-b", "acc-b")
            assertFalse(LedgerSync(accountBDb, guestDb, prefs, "acc-b", server).importGuest())
            assertTrue(accountBDb.dao().observeDebts().first().isEmpty())

            // Simulate crash leaving guest_owner = "acc-a" while rows are still in guest DB:
            guestDb.openHelper.writableDatabase.execSQL(
                "INSERT OR REPLACE INTO mobile_sync_settings VALUES ('guest_owner', 'acc-a')"
            )
            guestDb.dao().insertDebt(
                DebtEntity("kb_d_stale", "kb_p_cust_1", "they_owe", 500.0, "2026-01-15", "Stale", "Khatabook", "confirmed", 1L, "INR")
            )
            // Account B MUST refuse to import rows stamped as owned by Account A
            assertFalse(LedgerSync(accountBDb, guestDb, prefs, "acc-b", server).importGuest())
            assertTrue(accountBDb.dao().observeDebts().first().isEmpty())
        } finally {
            prefs.clearSignedInSession()
            guestDb.close()
            accountADb.close()
            accountBDb.close()
        }
    }
}
