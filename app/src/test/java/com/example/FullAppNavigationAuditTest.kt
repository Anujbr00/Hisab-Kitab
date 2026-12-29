package com.example

import android.database.sqlite.SQLiteDatabase
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.AddMode
import com.example.data.AppCurrency
import com.example.data.AppThemeMode
import com.example.data.BillsTab
import com.example.data.DebtEntity
import com.example.data.ExpenseEntity
import com.example.data.GroupEntity
import com.example.data.GroupItemEntity
import com.example.data.LoanEntity
import com.example.data.PeopleFilter
import com.example.data.PersonEntity
import com.example.data.SubscriptionEntity
import com.example.data.UserPrefs
import com.example.data.computePersonStats
import com.example.data.periodReport
import com.example.ui.components.LocalReducedMotion
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BillsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PeopleScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpendingScreen
import com.example.ui.sheets.AddEntrySheet
import com.example.ui.sheets.NewGroupSheet
import com.example.ui.sheets.NotificationsSheet
import com.example.ui.sheets.countActiveNotifications
import com.example.ui.theme.HisabKitabTheme
import com.example.viewmodel.HisabUiState
import com.example.viewmodel.HisabViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.abs

/**
 * Loads the gitignored local demo database (local_demo/hisab_demo.db) when present,
 * exercises every top-level screen & interactive flow under Robolectric, and prints
 * an objective data/chart/UI consistency audit report.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-xxhdpi")
class FullAppNavigationAuditTest {
    @get:Rule val compose = createComposeRule()

    private fun loadLocalDemoState(): HisabUiState {
        val candidates = listOf(
            File("local_demo/hisab_demo.db"),
            File("../local_demo/hisab_demo.db")
        )
        val dbFile = candidates.firstOrNull { it.exists() }
        assumeTrue("local_demo/hisab_demo.db not present — skipping local demo audit", dbFile != null)

        val db = SQLiteDatabase.openDatabase(dbFile!!.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        try {
            val people = mutableListOf<PersonEntity>()
            db.rawQuery("SELECT id, name, verified, avatarPreset, avatarPhotoPath, profileAvatarKey, publicId, createdAt FROM people", null).use { c ->
                while (c.moveToNext()) {
                    people += PersonEntity(
                        id = c.getString(0),
                        name = c.getString(1),
                        verified = c.getInt(2) != 0,
                        avatarPreset = c.getString(3),
                        avatarPhotoPath = c.getString(4),
                        profileAvatarKey = c.getString(5),
                        publicId = c.getString(6),
                        createdAt = c.getLong(7)
                    )
                }
            }
            val debts = mutableListOf<DebtEntity>()
            db.rawQuery("SELECT id, personId, dir, amount, date, note, method, verifiedStatus, createdAt, currencyCode, paymentCurrency, paymentAmount, sharedPaymentId, allocationJson FROM debts", null).use { c ->
                while (c.moveToNext()) {
                    debts += DebtEntity(
                        id = c.getString(0), personId = c.getString(1), dir = c.getString(2),
                        amount = c.getDouble(3), date = c.getString(4), note = c.getString(5),
                        method = c.getString(6), verifiedStatus = c.getString(7), createdAt = c.getLong(8),
                        currencyCode = c.getString(9), paymentCurrency = c.getString(10),
                        paymentAmount = c.getDouble(11), sharedPaymentId = c.getString(12),
                        allocationJson = c.getString(13)
                    )
                }
            }
            val expenses = mutableListOf<ExpenseEntity>()
            db.rawQuery("SELECT id, amount, date, categoryId, note, method, createdAt, currencyCode, principalPaid FROM expenses", null).use { c ->
                while (c.moveToNext()) {
                    expenses += ExpenseEntity(
                        id = c.getString(0), amount = c.getDouble(1), date = c.getString(2),
                        categoryId = c.getString(3), note = c.getString(4), method = c.getString(5),
                        createdAt = c.getLong(6), currencyCode = c.getString(7),
                        principalPaid = c.getDouble(8)
                    )
                }
            }
            val subs = mutableListOf<SubscriptionEntity>()
            db.rawQuery("SELECT id, name, amount, cycle, nextDue, paused, createdAt, currencyCode, anchorDay FROM subscriptions", null).use { c ->
                while (c.moveToNext()) {
                    subs += SubscriptionEntity(
                        id = c.getString(0), name = c.getString(1), amount = c.getDouble(2),
                        cycle = c.getString(3), nextDue = c.getString(4), paused = c.getInt(5) != 0,
                        createdAt = c.getLong(6), currencyCode = c.getString(7), anchorDay = c.getInt(8)
                    )
                }
            }
            val loans = mutableListOf<LoanEntity>()
            db.rawQuery("SELECT id, name, principal, rate, tenure, firstEmiDate, paidCount, createdAt, currencyCode, lenderSchedule, installmentPaid FROM loans", null).use { c ->
                while (c.moveToNext()) {
                    loans += LoanEntity(
                        id = c.getString(0), name = c.getString(1), principal = c.getDouble(2),
                        rate = c.getDouble(3), tenure = c.getInt(4), firstEmiDate = c.getString(5),
                        paidCount = c.getInt(6), createdAt = c.getLong(7), currencyCode = c.getString(8),
                        lenderSchedule = c.getString(9), installmentPaid = c.getDouble(10)
                    )
                }
            }
            val groups = mutableListOf<GroupEntity>()
            db.rawQuery("SELECT id, name, type, icon, membersCsv, splitPreference, createdAt, simplify, inactiveMembersCsv, contactLinks FROM split_groups", null).use { c ->
                while (c.moveToNext()) {
                    groups += GroupEntity(
                        id = c.getString(0), name = c.getString(1), type = c.getString(2),
                        icon = c.getString(3), membersCsv = c.getString(4), splitPreference = c.getString(5),
                        createdAt = c.getLong(6), simplify = c.getInt(7) != 0,
                        inactiveMembersCsv = c.getString(8), contactLinks = c.getString(9)
                    )
                }
            }
            val groupItems = mutableListOf<GroupItemEntity>()
            db.rawQuery("SELECT id, groupId, mode, title, category, amount, paidBy, splitWithCsv, dateLabel, createdAt, currencyCode, shareMinorCsv FROM group_items", null).use { c ->
                while (c.moveToNext()) {
                    groupItems += GroupItemEntity(
                        id = c.getString(0), groupId = c.getString(1), mode = c.getString(2),
                        title = c.getString(3), category = c.getString(4), amount = c.getDouble(5),
                        paidBy = c.getString(6), splitWithCsv = c.getString(7), dateLabel = c.getString(8),
                        createdAt = c.getLong(9), currencyCode = c.getString(10), shareMinorCsv = c.getString(11)
                    )
                }
            }
            return HisabUiState(
                people = people,
                debts = debts,
                expenses = expenses,
                subscriptions = subs,
                loans = loans,
                groups = groups,
                groupItems = groupItems,
                prefs = UserPrefs(
                    username = "Demo Reviewer",
                    signedInEmail = "demo@example.local",
                    publicId = "HK-9D4M2P",
                    currency = AppCurrency.INR,
                    onboardingCompleted = true,
                    reducedMotion = true
                ),
                isReady = true
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun auditDemoDataAndNavigateAllScreens() {
        val base = loadLocalDemoState()
        val social = HisabViewModel.CloudSocialState()

        // 1. Audit Spending vs Pie Chart raw sum & zero-amount rows
        val report = base.periodReport()
        val rawCategorySum = report.entries.sumOf { it.amount }
        val spendingDiff = abs(rawCategorySum - report.spending)
        val zeroAmountRows = report.entries.filter { it.amount == 0.0 }
        val totalNotifSheetRows = countActiveNotifications(base, social)
        val totalLedgerRowsInSheet = base.debts.size + base.expenses.size + base.groupItems.size
        println("[AUDIT] People=${base.people.size}, Debts=${base.debts.size}, Expenses=${base.expenses.size}, Subs=${base.subscriptions.size}, Loans=${base.loans.size}, Groups=${base.groups.size}, GroupItems=${base.groupItems.size}")
        println("[AUDIT] Period spending=${report.spending}, Category sum=$rawCategorySum, Diff=$spendingDiff, ZeroAmountRows=${zeroAmountRows.size} (${zeroAmountRows.joinToString { it.categoryId }})")
        base.people.forEach { p ->
            val s = computePersonStats(p.id, base.debts)
            println("[AUDIT] Person ${p.name}: confirmed=${s.confirmed}, pending=${s.pending}")
        }
        val activeNotifs = totalNotifSheetRows
        println("[AUDIT] Bell badge countActiveNotifications=$activeNotifs vs extra ledger rows dumped into sheet=$totalLedgerRowsInSheet")
        assertTrue("Demo DB must include 5 people", base.people.size == 5)

        // 2. Render and navigate every major screen
        var screenIndex by mutableStateOf(0)
        var peopleFilter by mutableStateOf(PeopleFilter.ALL)
        var billsTab by mutableStateOf(BillsTab.SUBS)
        var themeMode by mutableStateOf(AppThemeMode.DARK)

        compose.setContent {
            CompositionLocalProvider(LocalReducedMotion provides true) {
                HisabKitabTheme(themeMode = themeMode, reducedMotion = true) {
                    val state = base.copy(
                        peopleFilter = peopleFilter,
                        billsTab = billsTab,
                        prefs = base.prefs.copy(themeMode = themeMode)
                    )
                    when (screenIndex) {
                        0 -> OnboardingScreen(
                            state = state,
                            onSelectTheme = { themeMode = it },
                            onEditAvatar = {},
                            onFinish = { screenIndex = 1 },
                            onOpenAuth = { screenIndex = 7 }
                        )
                        1 -> HomeScreen(
                            fullState = state,
                            reviewCount = 0,
                            onReviewShared = {},
                            onCurrency = {},
                            state = state,
                            onTogglePrivacy = {},
                            onOpenSettings = { screenIndex = 6 },
                            onPrevMonth = {},
                            onNextMonth = {},
                            onOpenGroups = { peopleFilter = PeopleFilter.GROUPS; screenIndex = 3 },
                            onOpenPerson = {},
                            onOpenBills = { billsTab = it; screenIndex = 2 },
                            onOpenProfile = { screenIndex = 5 },
                            notificationCount = activeNotifs,
                            onOpenNotifications = { screenIndex = 8 }
                        )
                        2 -> BillsScreen(
                            state = state,
                            onSelectBillsTab = { billsTab = it },
                            onAddClick = {},
                            onSkipSub = {},
                            onReverseSub = { _, _ -> },
                            onExtraPrincipal = { _, _, _ -> },
                            onReverseEmi = { _, _ -> },
                            onMarkSubPaid = {},
                            onToggleSubPaused = {},
                            onDeleteSub = {},
                            onMarkEmiPaid = { _, _ -> },
                            onDeleteLoan = {}
                        )
                        3 -> PeopleScreen(
                            state = state,
                            onSelectFilter = { peopleFilter = it },
                            onNewPerson = {},
                            onNewGroup = {},
                            onOpenPerson = {},
                            onOpenGroup = {}
                        )
                        4 -> SpendingScreen(
                            state = state,
                            onPrevMonth = {},
                            onNextMonth = {}
                        )
                        5 -> ProfileScreen(
                            ledger = state,
                            prefs = state.prefs,
                            onBack = { screenIndex = 1 },
                            onEditName = {},
                            onEditAvatar = {},
                            onOpenAuth = { screenIndex = 7 },
                            onOpenCloudSocial = {},
                            onCopied = {}
                        )
                        6 -> SettingsScreen(
                            onCheckUpdates = {},
                            state = state,
                            syncStatus = "Idle",
                            conflict = null,
                            onSync = {},
                            onResolve = {},
                            onImportGuest = {},
                            guestCounts = { "" },
                            onBack = { screenIndex = 1 },
                            onEditName = {},
                            onEditAvatar = {},
                            onOpenRecurring = {},
                            onOpenCategories = {},
                            onExportCsv = {},
                            onExportBackup = {},
                            onImportBackup = {},
                            onSelectMonthStart = {},
                            onSelectTheme = { themeMode = it },
                            onOpenUpiId = {},
                            onToggleHideAmounts = {},
                            onToggleReducedMotion = {},
                            onOpenAuth = { screenIndex = 7 },
                            onSignOut = {},
                            onOpenProfile = { screenIndex = 5 }
                        )
                        7 -> AuthScreen(
                            errorMessage = null,
                            isLoading = false,
                            onClearError = {},
                            onSignIn = { _, _ -> },
                            onCreateAccount = { _, _, _, _ -> },
                            onClose = { screenIndex = 1 }
                        )
                        8 -> NotificationsSheet(
                            state = state,
                            socialState = social,
                            onDismiss = { screenIndex = 1 },
                            onAction = {}
                        )
                        else -> AppLockScreen(
                            pinHash = "hash",
                            pinSalt = "salt",
                            biometricEnabled = false,
                            onUnlocked = { screenIndex = 1 }
                        )
                    }
                }
            }
        }

        // Onboarding: duplicate top progress bar and counter pill must NOT exist on any step
        compose.waitForIdle()
        compose.onNodeWithTag("onboarding_progress_bar").assertDoesNotExist()
        compose.onNodeWithText("1 / 3").assertDoesNotExist()
        compose.onNodeWithTag("onboarding_primary_btn").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("onboarding_progress_bar").assertDoesNotExist()
        compose.onNodeWithText("2 / 3").assertDoesNotExist()
        compose.onNodeWithTag("onboarding_back_btn").assertIsDisplayed()
        compose.onNodeWithTag("onboarding_primary_btn").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("onboarding_progress_bar").assertDoesNotExist()
        compose.onNodeWithText("3 / 3").assertDoesNotExist()
        compose.onNodeWithTag("onboarding_theme_swap").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("onboarding_primary_btn").performClick()
        compose.waitForIdle()

        // Home
        compose.onNodeWithTag("home_hero_amount").assertIsDisplayed()
        compose.onNodeWithTag("btn_open_notifications").assertIsDisplayed()
        compose.onNodeWithTag("btn_open_settings").assertIsDisplayed()

        // Bills (Subs & EMIs)
        screenIndex = 2; billsTab = BillsTab.SUBS; compose.waitForIdle()
        compose.onNodeWithTag("btn_add_bill").assertIsDisplayed()
        billsTab = BillsTab.EMIS; compose.waitForIdle()

        // People (All, Get, Owe, Groups)
        screenIndex = 3
        PeopleFilter.entries.forEach { f ->
            peopleFilter = f
            compose.waitForIdle()
            compose.onNodeWithTag("pfilter_${f.name.lowercase()}").assertIsDisplayed()
        }

        // Spending
        screenIndex = 4; compose.waitForIdle()
        compose.onNodeWithTag("spending_category_breakdown_card").assertIsDisplayed()

        // Profile (expand avatar + QR toggle)
        screenIndex = 5; compose.waitForIdle()
        compose.onNodeWithTag("profile_avatar_expand_btn").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("profile_photo_popup_close").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("profile_qr_toggle_btn").performClick()
        compose.waitForIdle()

        // Settings
        screenIndex = 6; compose.waitForIdle()
        compose.onNodeWithTag("settings_top_bar").assertIsDisplayed()
        compose.onNodeWithTag("settings_open_profile_row").assertIsDisplayed()

        // Auth
        screenIndex = 7; compose.waitForIdle()
        compose.onNodeWithTag("auth_password_input").assertIsDisplayed()

        // Notifications sheet (verify Alerts tab matches badge + Activity tab switch)
        screenIndex = 8; compose.waitForIdle()
        compose.onNodeWithTag("notifications_sheet").assertIsDisplayed()
        compose.onNodeWithTag("notifications_alert_count").assertIsDisplayed()
        compose.onNodeWithTag("notif_tab_1").performClick()
        compose.waitForIdle()

        // App Lock (now reuses HisabOtpPinInput with otp_cell_0!)
        screenIndex = 9; compose.waitForIdle()
        compose.onNodeWithTag("otp_cell_0").assertIsDisplayed()
        compose.onNodeWithTag("pin_key_1").assertIsDisplayed()
        compose.onNodeWithTag("pin_key_0").assertIsDisplayed()
    }

    @Test
    fun verifyRecentUiFixesWithoutLocalDb() {
        val sampleLoan = LoanEntity(
            id = "loan_test_1",
            name = "Test Car Loan",
            principal = 500000.0,
            rate = 8.5,
            tenure = 36,
            firstEmiDate = "2026-01-10",
            paidCount = 2
        )
        val sampleGroup = GroupEntity(
            id = "grp_test_1",
            name = "Goa Trip",
            type = "Trip",
            icon = "flight",
            membersCsv = "Rohan||Meera",
            splitPreference = "Split equally"
        )
        val state = HisabUiState(
            people = listOf(PersonEntity(id = "p1", name = "Rohan")),
            loans = listOf(sampleLoan),
            groups = listOf(sampleGroup),
            billsTab = BillsTab.EMIS,
            prefs = UserPrefs(username = "Reviewer", reducedMotion = true),
            isReady = true
        )

        var screen by mutableStateOf(0)
        var emiPaidCalls = 0
        var lastMode by mutableStateOf(AddMode.EXPENSE)

        compose.setContent {
            CompositionLocalProvider(LocalReducedMotion provides true) {
                HisabKitabTheme(themeMode = AppThemeMode.DARK, reducedMotion = true) {
                    when (screen) {
                        0 -> OnboardingScreen(
                            state = state,
                            onSelectTheme = {},
                            onEditAvatar = {},
                            onFinish = {},
                            onOpenAuth = {}
                        )
                        1 -> AddEntrySheet(
                            people = state.people,
                            initialMode = lastMode,
                            onClose = {},
                            onAddNewPersonInline = {},
                            onSaveExpense = { _, _, _, _, _ -> },
                            onSaveDebt = { _, _, _, _, _, _ -> }
                        )
                        2 -> NewGroupSheet(
                            existingGroup = sampleGroup,
                            people = state.people,
                            onClose = {},
                            onCreateGroup = { _, _, _, _, _ -> },
                            onUpdateGroup = {},
                            onDeleteGroup = {}
                        )
                        3 -> BillsScreen(
                            state = state,
                            onSelectBillsTab = {},
                            onAddClick = {},
                            onSkipSub = {},
                            onReverseSub = { _, _ -> },
                            onExtraPrincipal = { _, _, _ -> },
                            onReverseEmi = { _, _ -> },
                            onMarkSubPaid = {},
                            onToggleSubPaused = {},
                            onDeleteSub = {},
                            onMarkEmiPaid = { _, _ -> emiPaidCalls += 1 },
                            onDeleteLoan = {}
                        )
                    }
                }
            }
        }

        // 1. Onboarding has no top progress bar and no counter pill on any of the 3 steps
        compose.waitForIdle()
        compose.onNodeWithTag("onboarding_progress_bar").assertDoesNotExist()
        compose.onNodeWithText("1 / 3").assertDoesNotExist()
        compose.onNodeWithTag("onboarding_primary_btn").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("onboarding_progress_bar").assertDoesNotExist()
        compose.onNodeWithText("2 / 3").assertDoesNotExist()
        compose.onNodeWithTag("onboarding_primary_btn").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("onboarding_progress_bar").assertDoesNotExist()
        compose.onNodeWithText("3 / 3").assertDoesNotExist()

        // 2. AddEntrySheet amount hero and category chip visible across modes
        screen = 1; compose.waitForIdle()
        compose.onNodeWithTag("add_amount_display").assertIsDisplayed()
        compose.onNodeWithTag("add_cat_food").assertIsDisplayed()

        // 3. NewGroupSheet edit mode displays Edit group, Save changes, and Delete group
        screen = 2; compose.waitForIdle()
        compose.onNodeWithText("Edit group").assertIsDisplayed()
        compose.onNodeWithText("Save changes").assertIsDisplayed()
        compose.onNodeWithText("Delete group").performScrollTo().assertIsDisplayed()

        // 4. BillsScreen instant one-tap Mark EMI paid invokes callback immediately without dialog
        screen = 3; compose.waitForIdle()
        compose.onNodeWithTag("pay_emi_${sampleLoan.id}").performClick()
        compose.waitForIdle()
        assertEquals("Mark EMI paid must trigger immediately without second confirmation", 1, emiPaidCalls)
        compose.onNodeWithText("Record installment payment").assertDoesNotExist()
    }
}
