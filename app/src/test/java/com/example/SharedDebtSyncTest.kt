package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.CloudConnection
import com.example.data.CloudDebt
import com.example.data.CloudDelivery
import com.example.data.DebtEntity
import com.example.data.HisabDatabase
import com.example.data.HisabRepository
import com.example.data.PersonEntity
import com.example.data.UserPreferencesRepository
import com.example.data.sharedEntryId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SharedDebtSyncTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun connection(
        userId: String = "user-a",
        publicId: String = "HK-A",
        status: String = "accepted"
    ) = CloudConnection(
        id = "connection-$userId",
        userId = userId,
        publicId = publicId,
        displayName = "Aarav",
        status = status,
        direction = "outgoing"
    )

    private fun cloudDebt(
        id: String = "cloud-debt-1",
        creditor: String = "user-a",
        debtor: String = "user-b",
        createdByMe: Boolean = false,
        iAmCreditor: Boolean = false,
        status: String = "pending"
    ) = CloudDebt(
        id = id,
        creditorUserId = creditor,
        debtorUserId = debtor,
        counterpartyName = "Aarav",
        amountMinor = 12_500L,
        currencyCode = "INR",
        note = "Dinner",
        entryDate = "2026-12-29",
        status = status,
        createdByMe = createdByMe,
        iAmCreditor = iAmCreditor,
        corrections = emptyList(),
        delivery = CloudDelivery("", "")
    )

    @Test
    fun incomingSharedDebtAppearsInPersonLedgerWithoutDuplicates() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java).build()
        try {
            val repo = HisabRepository(db.dao(), UserPreferencesRepository(context), db)
            val cloud = cloudDebt()
            val accepted = connection()

            // A pending connection must not import another user's entry.
            val skipped = repo.syncSharedDebts(
                listOf(cloud), listOf(accepted.copy(status = "pending")), "user-b", "account-b"
            )
            assertTrue(skipped.isEmpty())
            assertTrue(db.dao().observeDebts().first().isEmpty())

            val applied = repo.syncSharedDebts(listOf(cloud), listOf(accepted), "user-b", "account-b")
            assertEquals(setOf(cloud.id), applied)
            repo.syncSharedDebts(listOf(cloud), listOf(accepted), "user-b", "account-b")

            val people = db.dao().observePeople().first()
            val debts = db.dao().observeDebts().first()
            assertEquals(1, people.size)
            assertEquals("HK-A", people.single().publicId)
            assertEquals(1, debts.size)
            assertEquals("i_owe", debts.single().dir)
            assertEquals(125.0, debts.single().amount, 0.001)
            assertEquals("pending", debts.single().verifiedStatus)
            assertEquals(cloud.id, debts.single().sharedPaymentId)

            // A cancellation updates the same row rather than leaving a stale entry behind.
            repo.syncSharedDebts(listOf(cloud.copy(status = "cancelled")), listOf(accepted), "user-b", "account-b")
            assertTrue(db.dao().observeDebts().first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun creatorRefreshUpdatesOriginalRowInsteadOfAddingACopy() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java).build()
        try {
            val dao = db.dao()
            dao.insertPerson(PersonEntity("person-b", "Bina", verified = true, publicId = "HK-B"))
            val original = DebtEntity(
                id = "debt-1",
                personId = "person-b",
                dir = "they_owe",
                amount = 100.0,
                date = "2026-12-28",
                note = "Lunch",
                verifiedStatus = "pending",
                currencyCode = "INR"
            )
            dao.insertDebt(original)
            val cloudId = sharedEntryId("account-a", original.id)
            val cloud = cloudDebt(
                id = cloudId,
                creditor = "user-a",
                debtor = "user-b",
                createdByMe = true,
                iAmCreditor = true,
                status = "confirmed"
            )
            val repo = HisabRepository(dao, UserPreferencesRepository(context), db)

            repo.syncSharedDebts(listOf(cloud), listOf(connection("user-b", "HK-B")), "user-a", "account-a")

            val debts = dao.observeDebts().first()
            assertEquals(1, debts.size)
            assertEquals(original.id, debts.single().id)
            assertEquals("confirmed", debts.single().verifiedStatus)
            assertEquals(cloudId, debts.single().sharedPaymentId)
            assertEquals(125.0, debts.single().amount, 0.001)
        } finally {
            db.close()
        }
    }
}
