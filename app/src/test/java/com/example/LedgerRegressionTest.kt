package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LedgerRegressionTest {
    @Test fun splitPreservesEveryPaisaAndExcludesNonparticipants() {
        val item = GroupItemEntity("x", "g", "expense", "Dinner", "Food", 100.0,
            "Maya", "Maya||Rahul||Ria", "2026-03-31")
        assertEquals(mapOf("Maya" to 3334L, "Rahul" to 3333L, "Ria" to 3333L), item.shares())
        assertEquals(0.0, item.personalNet(), 0.0)
        assertEquals(100.0, item.copy(paidBy = "You").personalNet(), 0.0)
    }

    @Test fun groupSpendAndCashUseDifferentAmountsAndCurrencyFollowsActualPayment() {
        val dinner = GroupItemEntity("dinner", "g", "expense", "Dinner", "Food and drinks", 900.0,
            "You", "You||Maya||Rahul", "2026-03-31", currencyCode = "INR")
        val repayment = DebtEntity("payment", "p", "i_returned", 800.0, "2026-03-31", "",
            currencyCode = "INR", paymentCurrency = "USD", paymentAmount = 10.0)
        val state = com.example.viewmodel.HisabUiState(groupItems = listOf(dinner), debts = listOf(repayment),
            viewYear = 2026, viewMonth = 2)
        val rupees = state.inCurrency("INR").periodReport()
        assertEquals(300.0, rupees.spending, 0.0)
        assertEquals(900.0, rupees.cashPaid, 0.0)
        assertEquals(600.0, dinner.personalNet(), 0.0)
        val dollars = state.inCurrency("USD").periodReport()
        assertEquals(0.0, dollars.spending, 0.0)
        assertEquals(10.0, dollars.cashPaid, 0.0)
    }

    @Test fun legacyCloudContactPullsTwiceWithoutAnOutgoingChange() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java).build()
        val prefs = UserPreferencesRepository(context)
        val account = "test-old-account"
        val api = object : AccountClient("http://localhost/") {
            override suspend fun request(path: String, body: org.json.JSONObject?, token: String?, method: String): org.json.JSONObject {
                assertTrue(path.startsWith("cloud/sync/pull?"))
                val records = org.json.JSONArray()
                if ("cursor=0&" in path) {
                    val row = org.json.JSONObject("""{"id":"p","name":"Maya","verified":0,"avatarPreset":"","profileAvatarKey":"","createdAt":1}""")
                    records.put(org.json.JSONObject().put("id", "people/p").put("revision", 1).put("seq", "1")
                        .put("entity_type", "android_ledger_entry").put("payload", org.json.JSONObject().put("row", row)))
                }
                return org.json.JSONObject().put("records", records).put("next_cursor", "1").put("has_more", false)
            }
        }
        try {
            prefs.setSignedInSession("maya@example.test", "Maya", "test-token", account)
            val sync = LedgerSync(db, db, prefs, account, api)
            repeat(2) { sync.synchronize() }
            val person = db.dao().observePeople().first().single()
            assertEquals("Maya", person.name)
            assertEquals("", person.publicId)
        } finally { prefs.clearSignedInSession("test-token"); db.close() }
    }

    @Test fun skippingShortFebruaryRetainsJanuaryBillingDay() {
        val sub = SubscriptionEntity("s", "Internet", 499.0, "monthly", "2027-01-31")
        assertEquals("2027-02-28", nextRenewal(sub))
        assertEquals("2027-03-31", nextRenewal(sub.copy(nextDue = "2027-02-28", anchorDay = 31)))
    }

    @Test fun protectedBackupRestoresEveryLedgerTableAndCurrencyBalance() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java).build()
        val person = PersonEntity("p", "Maya")
        val group = GroupEntity("g", "Dinner club", "Friends", "D", "You||Maya", contactLinks = """{"Maya":"p"}""")
        val dinner = GroupItemEntity("d", "g", "expense", "Dinner", "Food", 900.0, "You", "You||Maya",
            "2026-03-31", currencyCode = "INR", shareMinorCsv = "30000,60000")
        val repayment = DebtEntity("r", "p", "they_returned", 100.0, "2026-03-31", "Return",
            currencyCode = "INR", paymentCurrency = "USD", paymentAmount = 1.25,
            allocationJson = """{"group/d/p":10000}""")
        val loan = LoanEntity("l", "Bank", 4400.0, 0.0, 1, "2026-03-31", currencyCode = "INR",
            lenderSchedule = "2026-03-31,4400.00,600.00", installmentPaid = 500.0)
        val bill = SubscriptionEntity("s", "Broadband", 20.0, "monthly", "2026-04-30", currencyCode = "EUR", anchorDay = 31)
        val expense = ExpenseEntity("payment", 500.0, "2026-03-31", "emi", "Interest", currencyCode = "INR")
        try {
            val raw = BackupManager.encode(UserPrefs(), listOf(person), listOf(repayment), listOf(expense),
                listOf(bill), listOf(loan), listOf(group), listOf(dinner))
            val password = "backup-test".toCharArray()
            val decoded = PortableBackup.decrypt(PortableBackup.encrypt(raw, password), password)
            val backup = (BackupManager.parse(decoded) as BackupParseResult.Success).backup
            val dao = db.dao()
            HisabRepository(dao, UserPreferencesRepository(context), db).restoreBackup(backup, true)
            val groups = dao.observeGroups().first()
            val items = dao.observeGroupItems().first()
            val debts = dao.observeDebts().first()
            assertEquals(listOf(person), dao.observePeople().first())
            assertEquals(listOf(group), groups)
            assertEquals(listOf(dinner), items)
            assertEquals(listOf(repayment), debts)
            assertEquals(listOf(loan), dao.observeLoans().first())
            assertEquals(listOf(expense), dao.observeExpenses().first())
            assertEquals(listOf(bill), dao.observeSubscriptions().first())
            val obligations = openObligations(debts + linkedGroupDebts(groups, items), true)
            assertEquals(50000L, obligations.single().remaining)
            assertEquals(440000L, dao.observeLoans().first().single().principalRemaining())
        } finally { db.close() }
    }

    @Test fun smallDebtRemainsOutstanding() {
        val d = DebtEntity("d", "p", "they_owe", 0.49, "2026-03-31", "")
        assertEquals(0.49, computePersonStats("p", listOf(d)).confirmed, 0.0)
    }

    @Test fun duplicateInstallmentIsOnePaymentAndBackupMergePreservesNewerRecords() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HisabDatabase::class.java).build()
        try {
            val dao = db.dao()
            val repo = HisabRepository(dao, UserPreferencesRepository(context), db)
            val loan = LoanEntity("loan", "EMI", 4400.0, 0.0, 1, "2026-03-31", currencyCode = "INR")
            dao.insertLoan(loan)
            val payment = ExpenseEntity("emi_loan_1_0", 5000.0, "2026-04-01", "emi", "Paid",
                currencyCode = "INR", principalPaid = 4400.0)
            assertTrue(repo.payInstallment(loan, loan.copy(paidCount = 1), payment))
            assertFalse(repo.payInstallment(loan, loan.copy(paidCount = 1), payment))
            val paid = dao.observeExpenses().first().single()
            assertEquals(5000.0, paid.amount, 0.0)
            assertEquals(600.0, paid.spending(), 0.0)
            val raw = BackupManager.encode(UserPrefs(), emptyList(), emptyList(), listOf(paid), emptyList(),
                listOf(loan.copy(paidCount = 1)), emptyList(), emptyList())
            val backup = (BackupManager.parse(raw) as BackupParseResult.Success).backup
            dao.insertExpense(payment.copy(id = "later"))
            repo.restoreBackup(backup, replace = false)
            assertEquals(2, dao.observeExpenses().first().size)
            repo.restoreBackup(backup, replace = true)
            assertEquals(paid, dao.observeExpenses().first().single())
            assertTrue(BackupManager.parse("""{"app":"HisabKitab","schemaVersion":1}""") is BackupParseResult.Error)
        } finally { db.close() }
    }

    @Test fun installedVersionSixLedgerOpensOfflineAndPreservesUnassignedAmounts() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "upgrade-${java.util.UUID.randomUUID()}.db"
        val file = context.getDatabasePath(name)
        file.parentFile!!.mkdirs()
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            val sql = javaClass.getResource("/ledger-v6.sql")!!.readText()
            sql.split(';').map(String::trim).filter(String::isNotBlank).forEach(old::execSQL)
            old.execSQL("INSERT INTO expenses VALUES ('legacy',0.49,'2026-03-31','food','Tea','Cash',1)")
            old.version = 6
        }
        val db = Room.databaseBuilder(context, HisabDatabase::class.java, name)
            .addMigrations(HisabDatabase.MIGRATION_6_7).build()
        try {
            val expense = db.dao().observeExpenses().first().single()
            assertEquals("", expense.currencyCode)
            assertEquals(49L, minorUnits(expense.amount))
            val repo = HisabRepository(db.dao(), UserPreferencesRepository(context), db)
            repo.assignCurrency(listOf(UnassignedEntry("expenses", expense.id, "Tea", expense.amount)), AppCurrency.INR)
            assertEquals("INR", db.dao().observeExpenses().first().single().currencyCode)
        } finally { db.close(); context.deleteDatabase(name) }
        Unit
    }

    @Test fun protectedBackupRejectsWrongPasswordBeforeRestore() {
        val raw = """{"app":"HisabKitab"}"""
        val encrypted = PortableBackup.encrypt(raw, "local review passphrase".toCharArray())
        assertEquals(raw, PortableBackup.decrypt(encrypted, "local review passphrase".toCharArray()))
        assertTrue(runCatching { PortableBackup.decrypt(encrypted, "different passphrase".toCharArray()) }.isFailure)
    }
}
