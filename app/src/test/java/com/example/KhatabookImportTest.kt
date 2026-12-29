package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.DebtEntity
import com.example.data.HisabDatabase
import com.example.data.HisabRepository
import com.example.data.KhatabookImportParser
import com.example.data.KhatabookMessage
import com.example.data.UserPreferencesRepository
import com.example.data.computePersonStats
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
class KhatabookImportTest {

    @Test
    fun urlAllowlistPermitsOnlyKhatabookHttps() {
        assertTrue(KhatabookImportParser.isAllowedUrl("https://desktop.khatabook.com"))
        assertTrue(KhatabookImportParser.isAllowedUrl("https://desktop.khatabook.com/login"))
        assertTrue(KhatabookImportParser.isAllowedUrl("https://api.khatabook.com/v2/books/sync/"))
        assertTrue(KhatabookImportParser.isAllowedUrl("https://khatabook.com"))

        assertFalse(KhatabookImportParser.isAllowedUrl("http://desktop.khatabook.com"))
        assertFalse(KhatabookImportParser.isAllowedUrl("https://khatabook.com.evil.example"))
        assertFalse(KhatabookImportParser.isAllowedUrl("https://notkhatabook.com"))
        assertFalse(KhatabookImportParser.isAllowedUrl("https://google.com"))
        assertFalse(KhatabookImportParser.isAllowedUrl("javascript:alert(1)"))
        assertFalse(KhatabookImportParser.isAllowedUrl(""))
    }

    @Test
    fun parsesIdsDirectionsRepaymentAndDoesNotMergeByName() {
        val payload = """
            {
              "type": "done",
              "books": [{
                "id": "b1",
                "name": "Main Shop",
                "orphans": 1,
                "people": [
                  {
                    "id": "cust1",
                    "name": "Ravi",
                    "phone": "+919999999999",
                    "balancePaise": -40000,
                    "entries": [
                      {
                        "id": "tx1",
                        "date": "2025-02-10",
                        "amountPaise": 100000,
                        "direction": "gave",
                        "raw": { "description": "Stock advance" }
                      },
                      {
                        "id": "tx2",
                        "date": "2025-02-12T10:30:00Z",
                        "amountPaise": 60000,
                        "direction": "got",
                        "raw": { "description": "Part repayment" }
                      },
                      {
                        "id": "tx_zero",
                        "date": "2025-02-13",
                        "amountPaise": 0,
                        "direction": "gave",
                        "raw": { "description": "Zero skip" }
                      }
                    ]
                  },
                  {
                    "id": "cust2",
                    "name": "Ravi",
                    "phone": null,
                    "balancePaise": 25000,
                    "entries": [
                      {
                        "id": "tx3",
                        "date": "2025-02-14",
                        "amountPaise": 25000,
                        "direction": "got",
                        "raw": { "description": "Supplier credit" }
                      }
                    ]
                  }
                ]
              }]
            }
        """.trimIndent()

        val msg = KhatabookImportParser.parseMessage(payload) as KhatabookMessage.Done
        val preview = msg.preview

        // Never merges same-name customers
        assertEquals(2, preview.people.size)
        assertEquals(listOf("kb_p_cust1", "kb_p_cust2"), preview.people.map { it.id })
        assertEquals(3, preview.debts.size)
        assertEquals(1, preview.skippedZero)
        assertEquals(1, preview.orphans)
        assertEquals(100000L, preview.totalGivePaise)
        assertEquals(85000L, preview.totalGetPaise)

        val tx1 = preview.debts.first { it.id == "kb_d_tx1" }
        val tx2 = preview.debts.first { it.id == "kb_d_tx2" }
        val tx3 = preview.debts.first { it.id == "kb_d_tx3" }
        assertEquals("they_owe", tx1.dir)
        assertEquals(1000.0, tx1.amount, 0.001)
        assertEquals("Stock advance", tx1.note)
        assertEquals("2025-02-10", tx1.date)
        assertEquals("INR", tx1.currencyCode)
        assertEquals("i_owe", tx2.dir)
        assertEquals("2025-02-12", tx2.date)
        assertEquals("i_owe", tx3.dir)

        // Verify Person balance & Home totals (no inflation from repayment)
        var owedToYou = 0.0
        var youOwe = 0.0
        preview.people.forEach { p ->
            val stats = computePersonStats(p.id, preview.debts)
            if (stats.confirmed > 0) owedToYou += stats.confirmed
            if (stats.confirmed < 0) youOwe += abs(stats.confirmed)
        }
        assertEquals(400.0, computePersonStats("kb_p_cust1", preview.debts).confirmed, 0.001)
        assertEquals(-250.0, computePersonStats("kb_p_cust2", preview.debts).confirmed, 0.001)
        assertEquals(400.0, owedToYou, 0.001)
        assertEquals(250.0, youOwe, 0.001)

        // The review screen shows balances (what Khatabook's dashboard shows), not turnover:
        // netGet = sum of positive person balances, netGive = sum of |negative| ones.
        assertEquals(40000L, preview.netGetPaise)
        assertEquals(25000L, preview.netGivePaise)
        // Invariant: gross turnover and summed balances must describe the same net position.
        assertEquals(
            preview.totalGivePaise - preview.totalGetPaise,
            preview.netGetPaise - preview.netGivePaise
        )
    }

    @Test
    fun clampsNameAndNoteToBackendDocumentedLimits() {
        val longName = "N".repeat(200)
        val longNote = "d".repeat(5000)
        val payload = """
            {"type":"done","books":[{"id":"b1","name":"Shop","people":[
              {"id":"c1","name":"$longName","entries":[
                {"id":"e1","date":"2025-01-10","amountPaise":50000,"direction":"gave","raw":{"description":"$longNote"}}
              ]}
            ]}]}
        """.trimIndent()

        val preview = (KhatabookImportParser.parseMessage(payload) as KhatabookMessage.Done).preview
        // docs.md §11.2: person display_name ≤ 80; docs.md §22: cloud note ≤ 1000 chars.
        assertEquals(80, preview.people.single().name.length)
        assertEquals(1000, preview.debts.single().note.length)
        // Clamping must not disturb the money.
        assertEquals(500.0, preview.debts.single().amount, 0.001)
    }

    @Test
    fun reimportInsertsOnlyNewIdsPreservesEditsAndRestoresDeleted() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = UserPreferencesRepository(context)
            val repo = HisabRepository(db.dao(), prefs, db)

            val firstPayload = """
                {"type":"done","books":[{"id":"b1","name":"Shop","people":[
                  {"id":"c1","name":"Asha","entries":[
                    {"id":"e1","date":"2025-01-10","amountPaise":50000,"direction":"gave","raw":{"description":"Original"}}
                  ]}
                ]}]}
            """.trimIndent()
            val first = (KhatabookImportParser.parseMessage(firstPayload) as KhatabookMessage.Done).preview

            val res1 = repo.importKhatabook(first)
            assertEquals(1, res1.newPeopleCount)
            assertEquals(1, res1.newDebtsCount)

            // Simulate user editing kb_d_e1
            db.dao().insertDebt(
                DebtEntity("kb_d_e1", "kb_p_c1", "they_owe", 750.0, "2025-01-10", "Edited note", "Khatabook", "confirmed", 1L, "INR")
            )

            // Re-import with original e1 plus new e2
            val secondPayload = """
                {"type":"done","books":[{"id":"b1","name":"Shop","people":[
                  {"id":"c1","name":"Asha","entries":[
                    {"id":"e1","date":"2025-01-10","amountPaise":50000,"direction":"gave","raw":{"description":"Original"}},
                    {"id":"e2","date":"2025-01-11","amountPaise":20000,"direction":"got","raw":{"description":"New"}}
                  ]}
                ]}]}
            """.trimIndent()
            val second = (KhatabookImportParser.parseMessage(secondPayload) as KhatabookMessage.Done).preview

            val res2 = repo.importKhatabook(second)
            assertEquals(0, res2.newPeopleCount)
            assertEquals(1, res2.newDebtsCount)
            assertEquals(1, res2.skippedExistingPeople)
            assertEquals(1, res2.skippedExistingDebts)

            val afterEditReimport = db.dao().observeDebts().first()
            val editedRow = afterEditReimport.first { it.id == "kb_d_e1" }
            assertEquals(750.0, editedRow.amount, 0.001)
            assertEquals("Edited note", editedRow.note)

            // Confirm behavior when a user deletes an imported entry and re-imports:
            db.dao().deleteDebt("kb_d_e2")
            val res3 = repo.importKhatabook(second)
            assertEquals(1, res3.newDebtsCount)
            assertTrue(db.dao().observeDebts().first().any { it.id == "kb_d_e2" })
        } finally {
            db.close()
        }
    }
}
