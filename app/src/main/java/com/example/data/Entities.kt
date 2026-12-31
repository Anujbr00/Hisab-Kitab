package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.ui.theme.CatEmi
import com.example.ui.theme.CatFood
import com.example.ui.theme.CatGroceries
import com.example.ui.theme.CatOther
import com.example.ui.theme.CatRent
import com.example.ui.theme.CatShopping
import com.example.ui.theme.CatSubscriptions
import com.example.ui.theme.CatTransport
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

enum class AppThemeMode(val label: String) {
    AUTO("Auto"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class MainTab {
    HOME, BILLS, PEOPLE, SPENDING
}

enum class BillsTab {
    SUBS, EMIS
}

enum class PeopleFilter(val label: String) {
    ALL("All"),
    GET("Give"),
    OWE("Take"),
    GROUPS("Groups")
}

enum class GroupDetailTab(val label: String) {
    EXPENSES("Expenses"),
    SETTLE("Settle up"),
    TOTALS("Totals")
}

enum class AddMode(val label: String) {
    EXPENSE("Expense"),
    THEY_OWE("Give"),
    I_OWE("Take")
}

data class ExpenseCategory(
    val id: String,
    val name: String,
    val color: Color,
    val icon: ImageVector
)

val DefaultCategories: List<ExpenseCategory> = listOf(
    ExpenseCategory("food", "Food", CatFood, Icons.Outlined.Restaurant),
    ExpenseCategory("groceries", "Groceries", CatGroceries, Icons.Outlined.ShoppingCart),
    ExpenseCategory("transport", "Transport", CatTransport, Icons.Outlined.DirectionsCar),
    ExpenseCategory("rent", "Rent", CatRent, Icons.Outlined.Home),
    ExpenseCategory("subscriptions", "Subscriptions", CatSubscriptions, Icons.Outlined.Subscriptions),
    ExpenseCategory("emi", "EMI Loans", CatEmi, Icons.Outlined.CreditCard),
    ExpenseCategory("shopping", "Shopping", CatShopping, Icons.Outlined.ShoppingBag),
    ExpenseCategory("card_payment", "Credit card payment", CatOther, Icons.Outlined.CreditCard),
    ExpenseCategory("other", "Other", CatOther, Icons.Outlined.Category)
)

fun categoryById(id: String): ExpenseCategory =
    DefaultCategories.find { it.id == id } ?: DefaultCategories.last()

val GroupTypes = listOf(
    "Flatmates" to "🧾",
    "Friends" to "☕",
    "Trip" to "🎫",
    "Couple" to "🎟️"
)

val GroupCategories = listOf(
    "Food and drinks",
    "Transport",
    "Rent",
    "Shopping",
    "Settlement",
    "Other"
)

val PaymentMethods = listOf("UPI", "Cash", "Bank", "Card")

@Entity(tableName = "people")
data class PersonEntity(
    @PrimaryKey val id: String,
    val name: String,
    val verified: Boolean = false,
    /** Preset avatar id for non-app users (e.g., "male_01", "female_01"), or "" for initials */
    val avatarPreset: String = "",
    /** App-internal photo path picked by user for non-app users, or "" */
    val avatarPhotoPath: String = "",
    /** Synced profile picture / avatar preset key for verified app users */
    val profileAvatarKey: String = "",
    /** Unique shareable app user ID (e.g., HK-7X4M9P) for verified app users */
    val publicId: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_accounts")
data class LocalAccountEntity(
    /** Normalized lowercase email address */
    @PrimaryKey val email: String,
    val displayName: String,
    val passwordHash: String,
    val passwordSalt: String,
    val hashAlgorithm: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "debts")
data class DebtEntity(
    @PrimaryKey val id: String,
    val personId: String,
    /** "they_owe", "i_owe", "they_returned", "i_returned" */
    val dir: String,
    val amount: Double,
    /** ISO yyyy-MM-dd */
    val date: String,
    val note: String,
    val method: String = "UPI",
    /** "confirmed" or "pending" */
    val verifiedStatus: String = "confirmed",
    val createdAt: Long = System.currentTimeMillis(),
    @androidx.room.ColumnInfo(defaultValue = "''") val currencyCode: String = "",
    @androidx.room.ColumnInfo(defaultValue = "''") val paymentCurrency: String = "",
    @androidx.room.ColumnInfo(defaultValue = "0") val paymentAmount: Double = 0.0,
    @androidx.room.ColumnInfo(defaultValue = "''") val sharedPaymentId: String = "",
    @androidx.room.ColumnInfo(defaultValue = "''") val allocationJson: String = ""
)

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val amount: Double,
    /** ISO yyyy-MM-dd */
    val date: String,
    val categoryId: String,
    val note: String,
    val method: String = "UPI",
    val createdAt: Long = System.currentTimeMillis(),
    @androidx.room.ColumnInfo(defaultValue = "''") val currencyCode: String = "",
    @androidx.room.ColumnInfo(defaultValue = "0") val principalPaid: Double = 0.0
)

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val amount: Double,
    /** "monthly", "quarterly", "yearly" */
    val cycle: String,
    /** ISO yyyy-MM-dd */
    val nextDue: String,
    val paused: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    @androidx.room.ColumnInfo(defaultValue = "''") val currencyCode: String = "",
    @androidx.room.ColumnInfo(defaultValue = "0") val anchorDay: Int = 0
)

@Entity(tableName = "loans")
data class LoanEntity(
    @PrimaryKey val id: String,
    val name: String,
    val principal: Double,
    val rate: Double,
    val tenure: Int,
    /** ISO yyyy-MM-dd */
    val firstEmiDate: String,
    val paidCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    @androidx.room.ColumnInfo(defaultValue = "''") val currencyCode: String = "",
    @androidx.room.ColumnInfo(defaultValue = "''") val lenderSchedule: String = "",
    @androidx.room.ColumnInfo(defaultValue = "0") val installmentPaid: Double = 0.0
)

@Entity(tableName = "split_groups")
data class GroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val icon: String,
    /** Comma-delimited member names stored cleanly without requiring a converter */
    val membersCsv: String,
    val splitPreference: String = "Half each",
    val createdAt: Long = System.currentTimeMillis(),
    @androidx.room.ColumnInfo(defaultValue = "0") val simplify: Boolean = false,
    @androidx.room.ColumnInfo(defaultValue = "''") val inactiveMembersCsv: String = "",
    @androidx.room.ColumnInfo(defaultValue = "''") val contactLinks: String = ""
) {
    val members: List<String>
        get() = membersCsv.split("||").filter { it.isNotBlank() }
}

@Entity(tableName = "group_items")
data class GroupItemEntity(
    @PrimaryKey val id: String,
    val groupId: String,
    /** "expense" or "loan" */
    val mode: String,
    val title: String,
    val category: String,
    val amount: Double,
    val paidBy: String,
    /** "||"-delimited member names */
    val splitWithCsv: String,
    val dateLabel: String,
    val createdAt: Long = System.currentTimeMillis(),
    @androidx.room.ColumnInfo(defaultValue = "''") val currencyCode: String = "",
    @androidx.room.ColumnInfo(defaultValue = "''") val shareMinorCsv: String = ""
) {
    val splitWith: List<String>
        get() = splitWithCsv.split("||").filter { it.isNotBlank() }
}

enum class AppLanguage(val code: String, val nativeLabel: String) {
    ENGLISH("en", "English"),
    HINDI("hi", "हिंदी")
}

enum class AppCurrency(val code: String, val symbol: String, val label: String) {
    INR("INR", "₹", "INR (₹)"),
    USD("USD", "$", "USD ($)"),
    EUR("EUR", "€", "EUR (€)"),
    GBP("GBP", "£", "GBP (£)")
}

data class UserPrefs(
    val username: String = "You",
    val signedInEmail: String = "",
    val publicId: String = "",
    val upiId: String = "",
    val avatarPreset: String = "male_01",
    val avatarPhotoPath: String = "",
    val avatarUrl: String = "",
    val hideAmounts: Boolean = false,
    val reducedMotion: Boolean = false,
    val monthStartDay: Int = 1,
    val themeMode: AppThemeMode = AppThemeMode.AUTO,
    val simplifyDebts: Boolean = true,
    val onboardingCompleted: Boolean = true,
    val appLockEnabled: Boolean = false,
    val appLockBiometric: Boolean = false,
    val appLockPinHash: String = "",
    val appLockPinSalt: String = "",
    val appLanguage: AppLanguage = AppLanguage.ENGLISH,
    val autoBillReminders: Boolean = false,
    val currency: AppCurrency = AppCurrency.INR,
    val notificationPermissionAsked: Boolean = false,
    val pushTopicUrl: String = "",
    val dismissedNotificationIds: Set<String> = emptySet()
)

data class PersonStats(
    val confirmed: Double,
    val pending: Double
)

data class GroupNetSummary(
    val owes: Map<String, Double>,
    val total: Double
)

data class EmiRow(
    val index: Int,
    val date: String,
    val emi: Double,
    val principal: Double,
    val interest: Double,
    val balance: Double
)

data class EmiSchedule(
    val monthlyEmi: Double,
    val rows: List<EmiRow>,
    val payoffDate: String
)
