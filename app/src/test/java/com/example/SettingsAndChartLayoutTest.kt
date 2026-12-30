package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.example.data.AppCurrency
import com.example.data.AppThemeMode
import com.example.data.ExpenseEntity
import com.example.data.UserPrefs
import com.example.data.todayIso
import com.example.ui.components.LocalReducedMotion
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.HisabKitabTheme
import com.example.viewmodel.HisabUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsAndChartLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun signedInState(theme: AppThemeMode) = HisabUiState(
        isReady = true,
        prefs = UserPrefs(
            username = "Aarav",
            signedInEmail = "aarav@example.com",
            publicId = "HK-4242",
            themeMode = theme,
            currency = AppCurrency.INR,
            reducedMotion = true
        )
    )

    private fun assertSettingsLayout(theme: AppThemeMode) {
        composeRule.setContent {
            HisabKitabTheme(
                themeMode = theme,
                appCurrency = AppCurrency.INR,
                reducedMotion = true
            ) {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    SettingsScreen(
                        onCheckUpdates = {},
                        state = signedInState(theme),
                        syncStatus = "Up to date",
                        conflict = null,
                        onSync = {},
                        onResolve = {},
                        onImportGuest = {},
                        guestCounts = { "" },
                        onBack = {},
                        onEditName = {},
                        onEditAvatar = {},
                        onOpenRecurring = {},
                        onOpenCategories = {},
                        onExportCsv = {},
                        onExportBackup = {},
                        onImportBackup = {},
                        onImportKhatabook = {},
                        onSelectMonthStart = {},
                        onSelectTheme = {},
                        onOpenUpiId = {},
                        onToggleHideAmounts = {},
                        onToggleReducedMotion = {},
                        onOpenAuth = {},
                        onSignOut = {}
                    )
                }
            }
        }

        val list = composeRule.onNode(hasScrollToIndexAction())

        // Round shortcut tiles removed
        assertEquals(0, composeRule.onAllNodesWithTag("settings_quick_recurring").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("settings_quick_categories").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("settings_quick_export").fetchSemanticsNodes().size)

        // Profile header shows name and does NOT show email (email appears only inside Account)
        composeRule.onNodeWithTag("settings_open_profile_row").assertIsDisplayed()
        assertEquals(
            0,
            composeRule.onAllNodes(
                hasText("aarav@example.com") and hasAnyAncestor(hasTestTag("settings_open_profile_row"))
            ).fetchSemanticsNodes().size
        )
        assertEquals(1, composeRule.onAllNodesWithText("aarav@example.com").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("settings_sync_now").assertExists()
        composeRule.onNodeWithTag("settings_sign_out").assertExists()

        // Scroll through all 6 categories in exact order (uppercase headers matching reference boxed look)
        list.performScrollToNode(hasText("ACCOUNT"))
        composeRule.onNodeWithText("ACCOUNT").assertIsDisplayed()

        list.performScrollToNode(hasText("PREFERENCES"))
        composeRule.onNodeWithText("PREFERENCES").assertIsDisplayed()

        list.performScrollToNode(hasText("PRIVACY & SECURITY"))
        composeRule.onNodeWithText("PRIVACY & SECURITY").assertIsDisplayed()

        list.performScrollToNode(hasText("MANAGE"))
        composeRule.onNodeWithText("MANAGE").assertIsDisplayed()

        list.performScrollToNode(hasText("YOUR DATA"))
        composeRule.onNodeWithText("YOUR DATA").assertIsDisplayed()
        // Exactly one Export CSV row exists
        assertEquals(1, composeRule.onAllNodesWithText("Export CSV").fetchSemanticsNodes().size)
        list.performScrollToNode(hasTestTag("settings_import_guest"))
        composeRule.onNodeWithTag("settings_import_guest").assertIsDisplayed()

        list.performScrollToNode(hasText("ABOUT"))
        composeRule.onNodeWithText("ABOUT").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_check_updates").assertIsDisplayed()
    }

    @Test
    fun settingsScreen_darkTheme_groupedCardsAndSingleExportCsv() {
        assertSettingsLayout(AppThemeMode.DARK)
    }

    @Test
    fun settingsScreen_lightTheme_groupedCardsAndSingleExportCsv() {
        assertSettingsLayout(AppThemeMode.LIGHT)
    }

    @Test
    fun homeDailyChart_withSpending_yAxisLeftEdgeMatchesTitleAndConfirmed() {
        val cal = Calendar.getInstance()
        val state = HisabUiState(
            isReady = true,
            viewYear = cal.get(Calendar.YEAR),
            viewMonth = cal.get(Calendar.MONTH),
            expenses = listOf(
                ExpenseEntity(
                    id = "exp_1",
                    amount = 10000.0,
                    categoryId = "food",
                    date = todayIso(),
                    method = "UPI",
                    note = "Dinner",
                    currencyCode = "INR"
                )
            ),
            prefs = UserPrefs(currency = AppCurrency.INR, reducedMotion = true)
        )

        composeRule.setContent {
            HisabKitabTheme(
                themeMode = AppThemeMode.DARK,
                appCurrency = AppCurrency.INR,
                reducedMotion = true
            ) {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    HomeScreen(
                        fullState = state,
                        reviewCount = 0,
                        onReviewShared = {},
                        onCurrency = {},
                        state = state,
                        onTogglePrivacy = {},
                        onOpenSettings = {},
                        onPrevMonth = {},
                        onNextMonth = {},
                        onOpenGroups = {},
                        onOpenPerson = {}
                    )
                }
            }
        }

        val list = composeRule.onNode(hasScrollToIndexAction())
        list.performScrollToNode(hasText("Daily spending"))
        val titleLeft = composeRule.onNodeWithText("Daily spending").getUnclippedBoundsInRoot().left

        list.performScrollToNode(hasTestTag("home_daily_chart_yaxis"))
        val yAxisLeft = composeRule.onNodeWithTag("home_daily_chart_yaxis").getUnclippedBoundsInRoot().left

        list.performScrollToNode(hasText("Confirmed"))
        val confirmedLeft = composeRule.onNodeWithText("Confirmed").getUnclippedBoundsInRoot().left

        assertTrue(
            "Expected Y-axis left ($yAxisLeft) to match Daily spending left ($titleLeft)",
            abs((yAxisLeft - titleLeft).value) <= 1f
        )
        assertTrue(
            "Expected Y-axis left ($yAxisLeft) to match Confirmed left ($confirmedLeft)",
            abs((yAxisLeft - confirmedLeft).value) <= 1f
        )
        // Inside the chart there is exactly one ₹0 label (at bottom of Y-axis) when spending exists
        assertEquals(
            1,
            composeRule.onAllNodes(
                hasText("₹0") and hasAnyAncestor(hasTestTag("home_daily_chart_yaxis"))
            ).fetchSemanticsNodes().size
        )
    }

    @Test
    fun homeDailyChart_noSpending_matchesMonthlyTrendBaselineAndScale() {
        val cal = Calendar.getInstance()
        val state = HisabUiState(
            isReady = true,
            viewYear = cal.get(Calendar.YEAR),
            viewMonth = cal.get(Calendar.MONTH),
            expenses = emptyList(),
            prefs = UserPrefs(currency = AppCurrency.INR, reducedMotion = true)
        )

        composeRule.setContent {
            HisabKitabTheme(
                themeMode = AppThemeMode.DARK,
                appCurrency = AppCurrency.INR,
                reducedMotion = true
            ) {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    HomeScreen(
                        fullState = state,
                        reviewCount = 0,
                        onReviewShared = {},
                        onCurrency = {},
                        state = state,
                        onTogglePrivacy = {},
                        onOpenSettings = {},
                        onPrevMonth = {},
                        onNextMonth = {},
                        onOpenGroups = {},
                        onOpenPerson = {}
                    )
                }
            }
        }

        val list = composeRule.onNode(hasScrollToIndexAction())
        list.performScrollToNode(hasText("Daily spending"))
        val titleLeft = composeRule.onNodeWithText("Daily spending").getUnclippedBoundsInRoot().left

        list.performScrollToNode(hasTestTag("home_daily_chart_baseline"))
        composeRule.onNodeWithTag("home_daily_chart_baseline").assertIsDisplayed()
        val yAxisLeft = composeRule.onNodeWithTag("home_daily_chart_yaxis").getUnclippedBoundsInRoot().left
        assertTrue(
            "Expected Y-axis left ($yAxisLeft) to match Daily spending left ($titleLeft)",
            abs((yAxisLeft - titleLeft).value) <= 1f
        )

        // Matches Monthly trend scale (₹100, ₹50, ₹0) instead of three ₹0 labels
        assertEquals(
            1,
            composeRule.onAllNodes(hasText("₹100") and hasAnyAncestor(hasTestTag("home_daily_chart_yaxis"))).fetchSemanticsNodes().size
        )
        assertEquals(
            1,
            composeRule.onAllNodes(hasText("₹50") and hasAnyAncestor(hasTestTag("home_daily_chart_yaxis"))).fetchSemanticsNodes().size
        )
        assertEquals(
            1,
            composeRule.onAllNodes(hasText("₹0") and hasAnyAncestor(hasTestTag("home_daily_chart_yaxis"))).fetchSemanticsNodes().size
        )
    }
}
