package com.example.data

import java.net.URLEncoder
import java.util.UUID
import kotlin.math.roundToLong
import org.json.JSONArray
import org.json.JSONObject

data class CloudUserLookup(
    val userId: String,
    val publicId: String,
    val displayName: String
)

data class CloudConnection(
    val id: String,
    val userId: String,
    val publicId: String,
    val displayName: String,
    val status: String,     // accepted | pending | blocked
    val direction: String,   // incoming | outgoing
    val lastReminder: CloudDelivery? = null
)

data class CloudDelivery(
    val deliveredAt: String,
    val openedAt: String
) {
    val isDelivered: Boolean
        get() = deliveredAt.isNotBlank() || openedAt.isNotBlank()

    val label: String
        get() = when {
            openedAt.isNotBlank() -> "Opened"
            deliveredAt.isNotBlank() -> "Delivered"
            else -> "Sent"
        }
}

data class Correction(val id: String, val from: Long, val to: Long, val status: String, val mine: Boolean)

data class CloudDebt(
    val id: String,
    val creditorUserId: String,
    val debtorUserId: String,
    val counterpartyName: String,
    val amountMinor: Long,
    val currencyCode: String,
    val note: String,
    val entryDate: String,
    val status: String, // pending | confirmed | disputed | cancelled
    val createdByMe: Boolean,
    val iAmCreditor: Boolean,
    val corrections: List<Correction>,
    val delivery: CloudDelivery
) {
    val amountRupees: Double get() = amountMinor / 100.0
}

data class CloudSettlement(
    val id: String,
    val payerUserId: String,
    val receiverUserId: String,
    val counterpartyName: String,
    val amountMinor: Long,
    val currencyCode: String,
    val note: String,
    val paidOn: String,
    val status: String, // pending | confirmed | disputed | cancelled
    val createdByMe: Boolean,
    val iAmPayer: Boolean,
    val delivery: CloudDelivery
) {
    val amountRupees: Double get() = amountMinor / 100.0
}

data class CloudInboxItem(
    val id: String,
    val itemType: String,
    val state: String, // new | opened
    val title: String,
    val subtitle: String,
    val amountMinor: Long,
    val currencyCode: String,
    val subjectId: String,
    val subjectStatus: String,
    val createdAt: String,
    val delivery: CloudDelivery = CloudDelivery("", ""),
    val subjectType: String = ""
)

internal object CloudSocialApi {

    private fun enc(value: String): String = URLEncoder.encode(value.trim(), "UTF-8")

    private fun deliveryOf(obj: JSONObject?): CloudDelivery = CloudDelivery(
        deliveredAt = obj?.takeUnless { it.isNull("delivered_at") }?.getString("delivered_at").orEmpty(),
        openedAt = obj?.takeUnless { it.isNull("opened_at") }?.getString("opened_at").orEmpty()
    )

    suspend fun lookupUser(token: String, query: String): CloudUserLookup {
        val data = AccountApi.request("cloud/users/lookup?q=${enc(query)}", token = token)
        return CloudUserLookup(
            userId = data.getString("user_id"),
            publicId = data.optString("public_id"),
            displayName = data.optString("display_name")
        )
    }

    suspend fun getConnections(token: String): List<CloudConnection> {
        val data = AccountApi.request("cloud/connections", token = token)
        val arr = data.optJSONArray("connections") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    CloudConnection(
                        id = o.optString("id").ifBlank { o.optString("connection_id") },
                        userId = o.optString("user_id"),
                        publicId = o.optString("public_id"),
                        displayName = o.optString("display_name"),
                        status = o.optString("status"),
                        direction = o.optString("direction"),
                        lastReminder = o.optJSONObject("last_reminder")?.let(::deliveryOf)
                    )
                )
            }
        }
    }

    suspend fun requestConnection(token: String, query: String) {
        val clean = query.trim()
        val body = if (clean.contains("@")) {
            JSONObject().put("email", clean.lowercase())
        } else {
            JSONObject().put("public_id", clean.uppercase())
        }
        AccountApi.request("cloud/connections/requests", body = body, token = token)
    }

    suspend fun actOnConnection(token: String, connectionId: String, action: String) {
        AccountApi.request("cloud/connections/${enc(connectionId)}/$action", body = JSONObject(), token = token)
    }

    suspend fun getDebts(token: String, myUserId: String): List<CloudDebt> {
        val data = AccountApi.request("cloud/debts?limit=200", token = token)
        val arr = data.optJSONArray("debts") ?: data.optJSONArray("items") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val cred = o.optString("creditor_user_id")
                val debt = o.optString("debtor_user_id")
                val author = o.optString("author_user_id", o.optString("created_by_user_id"))
                add(
                    CloudDebt(
                        id = o.getString("id"),
                        creditorUserId = cred,
                        debtorUserId = debt,
                        counterpartyName = o.optJSONObject("counterparty")?.optString("display_name").orEmpty().ifBlank { o.optString("counterparty_display_name") }
                            .ifBlank { o.optString("counterparty_name") },
                        amountMinor = o.optLong("amount_minor"),
                        currencyCode = o.optString("currency_code", "INR"),
                        note = o.optString("note"),
                        entryDate = o.optString("entry_date"),
                        status = o.optString("status", "pending"),
                        createdByMe = author == myUserId || o.optBoolean("created_by_me", false),
                        iAmCreditor = cred == myUserId,
                        corrections = o.optJSONArray("proposals")?.let { history ->
                            (0 until history.length()).map { n -> history.getJSONObject(n).let { p ->
                                Correction(p.getString("id"), p.getLong("from"), p.getLong("to"), p.getString("status"), p.getString("proposer") == myUserId)
                            } }
                        }.orEmpty(),
                        delivery = deliveryOf(o.optJSONObject("delivery"))
                    )
                )
            }
        }
    }

    suspend fun createDebt(
        token: String,
        counterpartyUserId: String,
        iAmCreditor: Boolean,
        amountRupees: Double,
        note: String,
        entryDate: String,
        currency: AppCurrency,
        requestId: String = UUID.randomUUID().toString()
    ) {
        val minor = (amountRupees * 100.0).roundToLong().coerceAtLeast(1L)
        val body = JSONObject()
            .put("id", requestId)
            .put("counterparty_user_id", counterpartyUserId)
            .put("i_am_creditor", iAmCreditor)
            .put("amount_minor", minor)
            .put("currency_code", currency.code)
            .put("entry_date", entryDate)
        if (note.isNotBlank()) body.put("note", note.trim())
        AccountApi.request("cloud/debts", body = body, token = token)
    }

    suspend fun actOnDebt(
        token: String,
        debtId: String,
        action: String,
        reasonCode: String = "other",
        note: String = ""
    ) {
        val body = JSONObject()
        if (action == "proposal") {
            if (reasonCode == "accept") body.put("accept_id", note)
            else body.put("amount_minor", minorUnits(note.toDouble()))
        }
        if (action == "dispute") {
            body.put("reason_code", reasonCode)
            if (note.isNotBlank()) body.put("note", note.trim())
        }
        AccountApi.request("cloud/debts/${enc(debtId)}/$action", body = body, token = token)
    }

    suspend fun getSettlements(token: String, myUserId: String): List<CloudSettlement> {
        val data = AccountApi.request("cloud/settlements?limit=200", token = token)
        val arr = data.optJSONArray("settlements") ?: data.optJSONArray("items") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val payer = o.optString("payer_user_id")
                val receiver = o.optString("receiver_user_id")
                val author = o.optString("author_user_id", o.optString("created_by_user_id"))
                add(
                    CloudSettlement(
                        id = o.getString("id"),
                        payerUserId = payer,
                        receiverUserId = receiver,
                        counterpartyName = o.optJSONObject("counterparty")?.optString("display_name").orEmpty().ifBlank { o.optString("counterparty_display_name") }
                            .ifBlank { o.optString("counterparty_name") },
                        amountMinor = o.optLong("amount_minor"),
                        currencyCode = o.optString("currency_code", "INR"),
                        note = o.optString("note"),
                        paidOn = o.optString("paid_on"),
                        status = o.optString("status", "pending"),
                        createdByMe = author == myUserId || o.optBoolean("created_by_me", false),
                        iAmPayer = payer == myUserId,
                        delivery = deliveryOf(o.optJSONObject("delivery"))
                    )
                )
            }
        }
    }

    suspend fun createSettlement(
        token: String,
        counterpartyUserId: String,
        iAmPayer: Boolean,
        amountRupees: Double,
        note: String,
        paidOn: String,
        currency: AppCurrency,
        requestId: String = UUID.randomUUID().toString()
    ) {
        val minor = (amountRupees * 100.0).roundToLong().coerceAtLeast(1L)
        val body = JSONObject()
            .put("id", requestId)
            .put("counterparty_user_id", counterpartyUserId)
            .put("i_am_payer", iAmPayer)
            .put("amount_minor", minor)
            .put("currency_code", currency.code)
            .put("paid_on", paidOn)
        if (note.isNotBlank()) body.put("note", note.trim())
        AccountApi.request("cloud/settlements", body = body, token = token)
    }

    suspend fun actOnSettlement(
        token: String,
        settlementId: String,
        action: String,
        reasonCode: String = "other",
        note: String = ""
    ) {
        val body = JSONObject()
        if (action == "dispute") {
            body.put("reason_code", reasonCode)
            if (note.isNotBlank()) body.put("note", note.trim())
        }
        AccountApi.request("cloud/settlements/${enc(settlementId)}/$action", body = body, token = token)
    }

    suspend fun getInbox(token: String, state: String = "all"): List<CloudInboxItem> {
        val data = AccountApi.request("cloud/inbox?state=${enc(state)}&limit=200", token = token)
        val arr = data.optJSONArray("items") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val subject = o.optJSONObject("subject")
                val itemType = o.optString("item_type").ifBlank { o.optString("kind") }
                val amountMinor = subject?.optLong("amount_minor") ?: 0L
                val title = o.optString("title").ifBlank {
                    when (itemType) {
                        "connection_request" -> "Connection request"
                        "payment_reminder" -> "Payment reminder"
                        "debt" -> "Shared debt"
                        "settlement" -> "Shared settlement"
                        else -> "Inbox update"
                    }
                }
                val subtitle = o.optString("subtitle").ifBlank {
                    subject?.optString("note").orEmpty()
                        .ifBlank { subject?.optString("display_name").orEmpty() }
                }
                add(
                    CloudInboxItem(
                        id = o.getString("id"),
                        itemType = itemType,
                        state = o.optString("state", "new"),
                        title = title,
                        subtitle = subtitle,
                        amountMinor = amountMinor,
                        currencyCode = subject?.optString("currency_code").orEmpty(),
                        subjectId = subject?.optString("id").orEmpty().ifBlank { o.optString("subject_id") },
                        subjectStatus = subject?.optString("status").orEmpty(),
                        createdAt = o.optString("created_at"),
                        // `delivered` does not change `state`; retain the receipt so the app does
                        // not POST the same acknowledgement on every refresh.
                        delivery = deliveryOf(o.optJSONObject("delivery") ?: o),
                        subjectType = o.optString("subject_type")
                    )
                )
            }
        }
    }

    suspend fun markDelivered(token: String, itemId: String) {
        AccountApi.request("cloud/inbox/${enc(itemId)}/delivered", body = JSONObject(), token = token)
    }

    suspend fun markOpened(token: String, itemId: String) {
        AccountApi.request("cloud/inbox/${enc(itemId)}/open", body = JSONObject(), token = token)
    }

    suspend fun registerPush(token: String, pushToken: String, platform: String = "ntfy") {
        AccountApi.request(
            "cloud/push/register",
            body = JSONObject().put("token", pushToken).put("platform", platform),
            token = token
        )
    }

    suspend fun unregisterPush(token: String, pushToken: String) {
        AccountApi.request(
            "cloud/push/unregister",
            body = JSONObject().put("token", pushToken),
            token = token
        )
    }
}
