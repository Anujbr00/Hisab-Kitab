package com.example.data

import java.io.IOException
import org.json.JSONException
import org.json.JSONObject
import android.util.Patterns
import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.Flow
import java.util.Locale

sealed class AuthResult {
    data class Success(val email: String, val displayName: String) : AuthResult()
    data class Error(val message: String) : AuthResult()
}

class HisabRepository(
    private val dao: HisabDao,
    val prefs: UserPreferencesRepository,
    private val database: HisabDatabase? = null,
    val ledgerSync: LedgerSync? = null
) {
    val people: Flow<List<PersonEntity>> = dao.observePeople()
    val debts: Flow<List<DebtEntity>> = dao.observeDebts()
    val expenses: Flow<List<ExpenseEntity>> = dao.observeExpenses()
    val subscriptions: Flow<List<SubscriptionEntity>> = dao.observeSubscriptions()
    val loans: Flow<List<LoanEntity>> = dao.observeLoans()
    val groups: Flow<List<GroupEntity>> = dao.observeGroups()
    val groupItems: Flow<List<GroupItemEntity>> = dao.observeGroupItems()
    val userPrefs: Flow<UserPrefs> = prefs.prefsFlow

    suspend fun assignCurrency(entries: List<UnassignedEntry>, currency: AppCurrency) {
        val db = requireNotNull(database)
        db.withTransaction {
            for (entry in entries) {
                require(entry.table in setOf("debts", "expenses", "group_items", "loans", "subscriptions"))
                db.openHelper.writableDatabase.execSQL(
                    "UPDATE ${entry.table} SET currencyCode=? WHERE id=? AND currencyCode=''",
                    arrayOf(currency.code, entry.id))
            }
        }
    }

    suspend fun restoreBackup(backup: HisabBackup, replace: Boolean) {
        val applyTables: suspend () -> Unit = {
            if (replace) {
                dao.clearGroupItems()
                dao.clearGroups()
                dao.clearLoans()
                dao.clearSubscriptions()
                dao.clearExpenses()
                dao.clearDebts()
                dao.clearPeople()
            }
            dao.mergePeople(backup.people)
            dao.mergeDebts(backup.debts)
            dao.mergeExpenses(backup.expenses)
            dao.mergeSubscriptions(backup.subscriptions)
            dao.mergeLoans(backup.loans)
            dao.mergeGroups(backup.groups)
            dao.mergeGroupItems(backup.groupItems)
        }
        if (database != null) {
            database.withTransaction { applyTables() }
        } else {
            applyTables()
        }
        prefs.restorePrefsFromBackup(backup.prefs)
    }

    /** Inserts only new kb_p_/kb_d_ records in one transaction; existing/edited rows are untouched. */
    suspend fun importKhatabook(preview: KhatabookImportPreview): KhatabookImportResult {
        val db = requireNotNull(database)
        return db.withTransaction {
            val peopleIds = if (preview.people.isEmpty()) emptyList() else dao.insertPeopleIgnore(preview.people)
            val debtIds = if (preview.debts.isEmpty()) emptyList() else dao.insertDebtsIgnore(preview.debts)
            val newPeople = peopleIds.count { it != -1L }
            val newDebts = debtIds.count { it != -1L }
            KhatabookImportResult(
                newPeopleCount = newPeople,
                newDebtsCount = newDebts,
                skippedExistingPeople = preview.people.size - newPeople,
                skippedExistingDebts = preview.debts.size - newDebts
            )
        }
    }

    suspend fun linkContact(person: String, publicId: String) = dao.linkContact(person, publicId) == 1

    // People
    suspend fun addPerson(
        name: String,
        verified: Boolean,
        avatarPreset: String = "",
        avatarPhotoPath: String = "",
        profileAvatarKey: String = "",
        publicId: String = ""
    ): PersonEntity {
        val cleanName = name.trim()
        val person = PersonEntity(
            id = newUid("p"),
            name = cleanName,
            verified = verified,
            avatarPreset = if (verified) "" else avatarPreset,
            avatarPhotoPath = if (verified) "" else avatarPhotoPath,
            profileAvatarKey = if (verified) profileAvatarKey.ifBlank { profilePresetForName(cleanName) } else "",
            publicId = if (verified) publicId.trim().uppercase() else ""
        )
        dao.insertPerson(person)
        return person
    }

    suspend fun updatePersonAvatar(personId: String, avatarPreset: String, avatarPhotoPath: String) {
        dao.updatePersonAvatar(personId, avatarPreset, avatarPhotoPath)
    }

    suspend fun deletePerson(personId: String) {
        dao.deleteDebtsForPerson(personId)
        dao.deletePerson(personId)
    }

    suspend fun matchSettlement(s: CloudSettlement, person: PersonEntity, existingId: String?): Boolean =
        requireNotNull(database).withTransaction {
            val debts = dao.observeDebts().first()
            if (debts.any { it.sharedPaymentId == s.id }) return@withTransaction true
            val dir = if (s.iAmPayer) "i_returned" else "they_returned"
            val payment = if (existingId == null) {
                DebtEntity("shared_${s.id}", person.id, dir, s.amountMinor / 100.0, s.paidOn,
                    s.note.ifBlank { "Shared settlement" }, currencyCode = s.currencyCode)
            } else debts.find { it.id == existingId && it.personId == person.id && it.dir == dir &&
                it.sharedPaymentId.isBlank() && it.currencyCode == s.currencyCode && minorUnits(it.amount) == s.amountMinor }
                ?: return@withTransaction false
            dao.insertDebt(payment.copy(sharedPaymentId = s.id))
            true
        }

    suspend fun recordRepayment(payment: DebtEntity): Boolean {
        val db = requireNotNull(database)
        return db.withTransaction {
            val groups = dao.observeGroups().first()
            val items = dao.observeGroupItems().first().filter { it.currencyCode == payment.currencyCode }
            val entries = (dao.observeDebts().first().filter { it.currencyCode == payment.currencyCode } +
                linkedGroupDebts(groups, items)).filter { it.personId == payment.personId }
            val available = openObligations(entries, payment.dir == "they_returned").associate { it.entry.id to it.remaining }
            val allocations = JSONObject(payment.allocationJson)
            val ids = allocations.keys().asSequence().toList()
            if (ids.any { allocations.getLong(it) !in 1..(available[it] ?: 0L) } ||
                ids.sumOf { allocations.getLong(it) } != minorUnits(payment.amount)) return@withTransaction false
            dao.insertDebt(payment)
            true
        }
    }

    // Debts
    suspend fun addDebt(debt: DebtEntity) = dao.insertDebt(debt)
    suspend fun verifyDebt(debtId: String) = dao.updateDebtStatus(debtId, "confirmed")
    suspend fun deleteDebt(debtId: String) = dao.deleteDebt(debtId)

    // Expenses
    suspend fun addExpense(expense: ExpenseEntity) = dao.insertExpense(expense)
    suspend fun deleteExpense(expenseId: String) = dao.deleteExpense(expenseId)

    suspend fun paySubscription(sub: SubscriptionEntity, next: String, expense: ExpenseEntity): Boolean =
        requireNotNull(database).withTransaction {
            if (dao.moveRenewal(sub.id, sub.nextDue, next) == 0) return@withTransaction false
            dao.insertPayment(expense)
            true
        }

    suspend fun reverseSubscription(sub: SubscriptionEntity, expected: String, expenseId: String) =
        requireNotNull(database).withTransaction {
            if (dao.moveRenewal(sub.id, expected, sub.nextDue) == 1) dao.deleteExpense(expenseId)
        }

    suspend fun payInstallment(old: LoanEntity, next: LoanEntity, expense: ExpenseEntity): Boolean =
        requireNotNull(database).withTransaction {
            if (!moveInstallment(old, next)) return@withTransaction false
            dao.insertPayment(expense)
            true
        }

    suspend fun reverseInstallment(old: LoanEntity, next: LoanEntity, expenseId: String) =
        requireNotNull(database).withTransaction {
            if (moveInstallment(old, next)) dao.deleteExpense(expenseId)
        }

    private suspend fun moveInstallment(old: LoanEntity, next: LoanEntity): Boolean {
        if (dao.loanById(old.id) != old) return false
        dao.updateLoan(next)
        return true
    }

    suspend fun skipRenewal(sub: SubscriptionEntity) = dao.moveRenewal(sub.id, sub.nextDue, nextRenewal(sub))
    suspend fun pauseRenewal(id: String, paused: Boolean) = dao.setPaused(id, paused)

    // Subscriptions
    suspend fun addSubscription(sub: SubscriptionEntity) = dao.insertSubscription(sub)
    suspend fun updateSubscription(sub: SubscriptionEntity) = dao.updateSubscription(sub)
    suspend fun deleteSubscription(id: String) = dao.deleteSubscription(id)

    suspend fun payExtraPrincipal(old: LoanEntity, next: LoanEntity, expense: ExpenseEntity): Boolean =
        requireNotNull(database).withTransaction {
            if (dao.loanById(old.id) != old) return@withTransaction false
            dao.updateLoan(next)
            dao.insertPayment(expense)
            true
        }

    // Loans
    suspend fun addLoan(loan: LoanEntity) = dao.insertLoan(loan)
    suspend fun updateLoan(loan: LoanEntity) = dao.updateLoan(loan)
    suspend fun deleteLoan(id: String) = dao.deleteLoan(id)

    // Groups
    suspend fun addGroup(group: GroupEntity) = dao.insertGroup(group)
    suspend fun deleteGroup(groupId: String) {
        dao.deleteItemsForGroup(groupId)
        dao.deleteGroup(groupId)
    }

    // Group Items
    suspend fun addGroupItem(item: GroupItemEntity) = dao.insertGroupItem(item)
    suspend fun deleteGroupItem(itemId: String) = dao.deleteGroupItem(itemId)

    // HisabKitab account service
    suspend fun registerAccount(displayName: String, email: String, password: String): AuthResult {
        val cleanName = displayName.trim()
        val normalizedEmail = email.trim().lowercase(Locale.ROOT)
        if (cleanName.isEmpty()) {
            return AuthResult.Error("Please enter your name.")
        }
        if (cleanName.length > 60) {
            return AuthResult.Error("Name must be 60 characters or fewer.")
        }
        if (normalizedEmail.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(normalizedEmail).matches()) {
            return AuthResult.Error("Please enter a valid email address.")
        }
        if (password.length < 8) {
            return AuthResult.Error("Password must be at least 8 characters.")
        }

        return authenticate("register", normalizedEmail, password, cleanName)
    }

    suspend fun signIn(email: String, password: String): AuthResult {
        val normalizedEmail = email.trim().lowercase(Locale.ROOT)
        if (normalizedEmail.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(normalizedEmail).matches()) {
            return AuthResult.Error("Please enter a valid email address.")
        }
        if (password.isEmpty()) {
            return AuthResult.Error("Please enter your password.")
        }

        return authenticate("login", normalizedEmail, password)
    }

    private suspend fun authenticate(action: String, email: String, password: String, name: String? = null): AuthResult {
        return try {
            val body = JSONObject().put("email", email).put("password", password)
            if (name != null) body.put("display_name", name)
            val account = AccountApi.request("auth/$action", body)
            val displayName = account.getString("display_name")
            val token = account.getString("token")
            val userId = account.getString("user_id")
            var publicId = account.optString("public_id")
            if (publicId.isBlank()) {
                publicId = runCatching { AccountApi.request("cloud/me", token = token).optString("public_id") }
                    .getOrDefault("")
            }
            prefs.setSignedInSession(account.getString("email"), displayName, token, userId, publicId)
            AuthResult.Success(email, displayName)
        } catch (e: AccountError) {
            AuthResult.Error(e.message ?: "Sign-in failed.")
        } catch (_: IOException) {
            AuthResult.Error("Could not reach HisabKitab. Check your connection and try again.")
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: JSONException) {
            AuthResult.Error("The account service returned incomplete details.")
        } catch (e: Exception) {
            AuthResult.Error(e.message ?: "Sign-in failed.")
        }
    }

    suspend fun refreshSession() {
        val token = prefs.sessionToken() ?: return
        try {
            val me = AccountApi.request("cloud/me", token = token)
            val publicId = me.optString("public_id")
            if (publicId.isNotBlank()) prefs.setPublicId(publicId)
        } catch (e: AccountError) {
            if (e.status == 401) prefs.clearSignedInSession(token)
        } catch (_: IOException) {
            // The ledger remains available offline.
        }
    }

    suspend fun updateCloudLanguage(language: AppLanguage) {
        val token = prefs.sessionToken() ?: return
        runCatching {
            AccountApi.request("cloud/me", JSONObject().put("language", language.code), token, "PATCH")
        }
    }

    suspend fun signOut() {
        prefs.clearSignedInSession()
    }

    suspend fun updateProfileName(name: String): String? {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || cleanName.length > 60) return "Enter a name of 1 to 60 characters."
        val token = prefs.sessionToken()
        if (token != null) {
            try {
                AccountApi.request("cloud/me", JSONObject().put("display_name", cleanName), token, "PATCH")
            } catch (e: AccountError) {
                if (e.status == 401) prefs.clearSignedInSession(token)
                return e.message ?: "Could not update your account."
            } catch (_: IOException) {
                return "Could not reach HisabKitab. Try again when online."
            }
        }
        prefs.setUsername(cleanName)
        return null
    }
}
