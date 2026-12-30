package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AccountClient
import com.example.data.AccountError
import com.example.data.CloudSocialApi
import com.example.data.HisabDatabase
import com.example.data.HisabRepository
import com.example.data.UserPreferencesRepository
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackendFeaturesTest {

    private class FakeAccountClient : AccountClient("https://example.test/api/v1") {
        val paths = mutableListOf<String>()
        var handler: suspend (String) -> JSONObject = { error("Unexpected path: $it") }

        override suspend fun request(
            path: String,
            body: JSONObject?,
            token: String?,
            method: String
        ): JSONObject {
            paths.add(path)
            return handler(path)
        }
    }

    @Test
    fun accountClient_formatsNonJson404And502ResponsesWithStatus() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        try {
            server.createContext("/api/v1/cloud/missing") { exchange ->
                exchange.sendResponseHeaders(404, 0)
                exchange.responseBody.close()
            }
            server.createContext("/api/v1/cloud/down") { exchange ->
                val body = "Bad Gateway".toByteArray()
                exchange.sendResponseHeaders(502, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            server.start()

            val port = server.address.port
            val client = AccountClient("http://127.0.0.1:$port/api/v1")

            try {
                client.request("cloud/missing")
                fail("Expected AccountError for 404")
            } catch (e: AccountError) {
                assertEquals(404, e.status)
                assertEquals("The account service returned HTTP 404 (not found).", e.message)
            }

            try {
                client.request("cloud/down")
                fail("Expected AccountError for 502")
            } catch (e: AccountError) {
                assertEquals(502, e.status)
                assertEquals("The account service returned HTTP 502 (server unavailable).", e.message)
            }
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun fetchAccountMe_fallsBackToAuthMeOn404AndRecoversPublicId() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = UserPreferencesRepository(context)
        val repo = HisabRepository(db.dao(), prefs, db, ledgerSync = null)
        val fake = FakeAccountClient()
        repo.authApi = fake

        try {
            fake.handler = { path ->
                when (path) {
                    "cloud/me" -> throw AccountError(404, "The account service returned HTTP 404 (not found).")
                    "auth/me" -> JSONObject()
                        .put("user_id", "usr_1")
                        .put("public_id", "HK-2QA5CU")
                        .put("display_name", "Anuj")
                    else -> error("Unexpected path: $path")
                }
            }

            val me = repo.fetchAccountMe("tok_123")
            assertEquals(listOf("cloud/me", "auth/me"), fake.paths)
            assertEquals("HK-2QA5CU", me.getString("public_id"))

            // Non-404 errors must surface without falling back.
            fake.paths.clear()
            fake.handler = {
                throw AccountError(401, "Unauthorized")
            }
            try {
                repo.fetchAccountMe("tok_expired")
                fail("Expected 401 AccountError")
            } catch (e: AccountError) {
                assertEquals(401, e.status)
                assertEquals(listOf("cloud/me"), fake.paths)
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun parseDebtAndSettlementJson_parsesDisputeAndProposals() {
        val proposals = JSONArray()
            .put(
                JSONObject()
                    .put("id", "prop_1")
                    .put("from", 50_000L)
                    .put("to", 45_000L)
                    .put("status", "pending")
                    .put("proposer", "me")
            )
            .put(
                JSONObject()
                    .put("id", "prop_2")
                    .put("from", 45_000L)
                    .put("to", 47_500L)
                    .put("status", "accepted")
                    .put("proposer", "peer")
            )
        val dispute = JSONObject()
            .put("reason_code", "amount_incorrect")
            .put("note", "  Paid half in cash  ")
            .put("suggested_amount_minor", 25_000L)

        val debtJson = JSONObject()
            .put("id", "debt_1")
            .put("creditor_user_id", "me")
            .put("debtor_user_id", "peer")
            .put("counterparty", JSONObject().put("display_name", "Riya"))
            .put("amount_minor", 50_000L)
            .put("currency_code", "INR")
            .put("note", "Dinner")
            .put("entry_date", "2026-12-29")
            .put("status", "disputed")
            .put("author_user_id", "me")
            .put("proposals", proposals)
            .put("disputed", dispute)
            .put("delivery", JSONObject().put("delivered_at", "2026-12-29T10:00:00Z").put("opened_at", JSONObject.NULL))

        val debt = CloudSocialApi.parseDebtJson(debtJson, "me")
        assertEquals("debt_1", debt.id)
        assertTrue(debt.createdByMe)
        assertTrue(debt.iAmCreditor)
        assertEquals("Delivered", debt.delivery.label)
        assertEquals(2, debt.corrections.size)
        assertTrue(debt.corrections[0].mine)
        assertFalse(debt.corrections[1].mine)
        assertEquals(47_500L, debt.corrections[1].to)
        assertEquals("amount_incorrect", debt.disputed?.reasonCode)
        assertEquals("Wrong amount", debt.disputed?.reasonLabel)
        assertEquals("Paid half in cash", debt.disputed?.note)
        assertEquals(25_000L, debt.disputed?.suggestedAmountMinor)

        val settlementJson = JSONObject()
            .put("id", "set_1")
            .put("payer_user_id", "peer")
            .put("receiver_user_id", "me")
            .put("counterparty_name", "Riya")
            .put("amount_minor", 20_000L)
            .put("currency_code", "INR")
            .put("note", "UPI ref 42")
            .put("paid_on", "2026-12-30")
            .put("status", "pending")
            .put("created_by_user_id", "peer")
            .put("proposals", proposals)
            .put("disputed", JSONObject.NULL)

        val settlement = CloudSocialApi.parseSettlementJson(settlementJson, "me")
        assertEquals("set_1", settlement.id)
        assertFalse(settlement.createdByMe)
        assertFalse(settlement.iAmPayer)
        assertEquals("UPI ref 42", settlement.note)
        assertEquals(2, settlement.corrections.size)
        assertNull(settlement.disputed)
        assertNull(CloudSocialApi.parseDispute(JSONObject().put("reason_code", "  ")))
        assertNull(
            CloudSocialApi.parseDispute(
                JSONObject().put("reason_code", "not_mine").put("suggested_amount_minor", 0L)
            )?.suggestedAmountMinor
        )
    }

    @Test
    fun buildActionBody_handlesProposalAndDisputePayloads() {
        val acceptBody = CloudSocialApi.buildActionBody(
            action = "proposal",
            reasonCode = "accept",
            note = "prop_99"
        )
        assertEquals("prop_99", acceptBody.getString("accept_id"))
        assertFalse(acceptBody.has("amount_minor"))

        val counterBody = CloudSocialApi.buildActionBody(
            action = "proposal",
            reasonCode = "other",
            note = "123.45"
        )
        assertEquals(12_345L, counterBody.getLong("amount_minor"))
        assertFalse(counterBody.has("accept_id"))

        val disputeBody = CloudSocialApi.buildActionBody(
            action = "dispute",
            reasonCode = "already_paid",
            note = "  Settled via cash  ",
            suggestedAmountMinor = 5_000L
        )
        assertEquals("already_paid", disputeBody.getString("reason_code"))
        assertEquals("Settled via cash", disputeBody.getString("note"))
        assertEquals(5_000L, disputeBody.getLong("suggested_amount_minor"))

        val minimalDisputeBody = CloudSocialApi.buildActionBody(
            action = "dispute",
            reasonCode = "not_mine",
            note = "   ",
            suggestedAmountMinor = 0L
        )
        assertEquals("not_mine", minimalDisputeBody.getString("reason_code"))
        assertFalse(minimalDisputeBody.has("note"))
        assertFalse(minimalDisputeBody.has("suggested_amount_minor"))
    }
}
