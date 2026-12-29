package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HisabDao {

    @Query("UPDATE people SET publicId = :publicId, verified = 1 WHERE id = :person AND NOT EXISTS (SELECT 1 FROM people WHERE publicId = :publicId AND id != :person)")
    suspend fun linkContact(person: String, publicId: String): Int

    // People
    @Query("SELECT * FROM people ORDER BY createdAt ASC")
    fun observePeople(): Flow<List<PersonEntity>>

    @Query("SELECT COUNT(*) FROM people")
    suspend fun countPeople(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPerson(person: PersonEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPeople(people: List<PersonEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun mergePeople(people: List<PersonEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPeopleIgnore(people: List<PersonEntity>): List<Long>

    @Query("UPDATE people SET avatarPreset = :preset, avatarPhotoPath = :photoPath WHERE id = :id")
    suspend fun updatePersonAvatar(id: String, preset: String, photoPath: String)

    @Query("DELETE FROM people WHERE id = :id")
    suspend fun deletePerson(id: String)

    @Query("DELETE FROM people")
    suspend fun clearPeople()

    // Debts
    @Query("SELECT * FROM debts ORDER BY date ASC, createdAt ASC")
    fun observeDebts(): Flow<List<DebtEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebt(debt: DebtEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebts(debts: List<DebtEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun mergeDebts(debts: List<DebtEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDebtsIgnore(debts: List<DebtEntity>): List<Long>

    @Query("UPDATE debts SET verifiedStatus = :status WHERE id = :id")
    suspend fun updateDebtStatus(id: String, status: String)

    @Query("DELETE FROM debts WHERE id = :id")
    suspend fun deleteDebt(id: String)

    @Query("DELETE FROM debts WHERE personId = :personId")
    suspend fun deleteDebtsForPerson(personId: String)

    @Query("DELETE FROM debts")
    suspend fun clearDebts()

    // Expenses
    @Query("SELECT * FROM expenses ORDER BY date DESC, createdAt DESC")
    fun observeExpenses(): Flow<List<ExpenseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(expenses: List<ExpenseEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun mergeExpenses(expenses: List<ExpenseEntity>)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpense(id: String)

    @Query("DELETE FROM expenses")
    suspend fun clearExpenses()

    @Query("UPDATE subscriptions SET anchorDay=CASE WHEN anchorDay=0 THEN CAST(substr(:expected,9,2) AS INTEGER) ELSE anchorDay END, nextDue=:next WHERE id=:id AND nextDue=:expected")
    suspend fun moveRenewal(id: String, expected: String, next: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(expense: ExpenseEntity)

    @Query("UPDATE subscriptions SET paused=:paused WHERE id=:id")
    suspend fun setPaused(id: String, paused: Boolean)

    // Subscriptions
    @Query("SELECT * FROM subscriptions ORDER BY nextDue ASC, createdAt ASC")
    fun observeSubscriptions(): Flow<List<SubscriptionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubscription(sub: SubscriptionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubscriptions(subs: List<SubscriptionEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun mergeSubscriptions(subs: List<SubscriptionEntity>)

    @Update
    suspend fun updateSubscription(sub: SubscriptionEntity)

    @Query("DELETE FROM subscriptions WHERE id = :id")
    suspend fun deleteSubscription(id: String)

    @Query("DELETE FROM subscriptions")
    suspend fun clearSubscriptions()

    @Query("SELECT * FROM loans WHERE id=:id")
    suspend fun loanById(id: String): LoanEntity?

    // EMI Loans
    @Query("SELECT * FROM loans ORDER BY createdAt ASC")
    fun observeLoans(): Flow<List<LoanEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoan(loan: LoanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoans(loans: List<LoanEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun mergeLoans(loans: List<LoanEntity>)

    @Update
    suspend fun updateLoan(loan: LoanEntity)

    @Query("DELETE FROM loans WHERE id = :id")
    suspend fun deleteLoan(id: String)

    @Query("DELETE FROM loans")
    suspend fun clearLoans()

    // Split Groups
    @Query("SELECT * FROM split_groups ORDER BY createdAt DESC")
    fun observeGroups(): Flow<List<GroupEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: GroupEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroups(groups: List<GroupEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun mergeGroups(groups: List<GroupEntity>)

    @Query("DELETE FROM split_groups WHERE id = :id")
    suspend fun deleteGroup(id: String)

    @Query("DELETE FROM split_groups")
    suspend fun clearGroups()

    // Group Items
    @Query("SELECT * FROM group_items ORDER BY createdAt DESC")
    fun observeGroupItems(): Flow<List<GroupItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroupItem(item: GroupItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroupItems(items: List<GroupItemEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun mergeGroupItems(items: List<GroupItemEntity>)

    @Query("DELETE FROM group_items WHERE id = :id")
    suspend fun deleteGroupItem(id: String)

    @Query("DELETE FROM group_items WHERE groupId = :groupId")
    suspend fun deleteItemsForGroup(groupId: String)

    @Query("DELETE FROM group_items")
    suspend fun clearGroupItems()

    // Local Email/Password Accounts
    @Query("SELECT * FROM local_accounts WHERE email = :email LIMIT 1")
    suspend fun findAccountByEmail(email: String): LocalAccountEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAccount(account: LocalAccountEntity)

    @Query("UPDATE local_accounts SET displayName = :displayName WHERE email = :email")
    suspend fun updateAccountDisplayName(email: String, displayName: String)

    @Query("DELETE FROM local_accounts WHERE email = :email")
    suspend fun deleteAccount(email: String)
}
