package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.data.AppThemeMode
import com.example.data.computeEmiSchedule
import com.example.data.countPaidEmisThroughDate
import com.example.data.solveAnnualRateFromEmi
import com.example.ui.sheets.NewEmiLoanSheet
import com.example.ui.theme.HisabKitabTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-xxhdpi")
class EmiLoanLogicTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun solveAnnualRateFromEmi_recoversExpectedRateAndSchedule() {
        val solvedRate = solveAnnualRateFromEmi(
            principal = 80000.0,
            monthlyEmi = 7052.0,
            tenure = 12
        )
        assertEquals(10.5, solvedRate, 0.05)

        val schedule = computeEmiSchedule(80000.0, solvedRate, 12, "2026-01-02")
        assertEquals(7052.0, schedule.monthlyEmi, 1.0)
    }

    @Test
    fun solveAnnualRateFromEmi_zeroInterestReturnsZero() {
        assertEquals(0.0, solveAnnualRateFromEmi(12000.0, 1000.0, 12), 0.001)
    }

    @Test
    fun countPaidEmisThroughDate_matchesJan2ToJune5Example() {
        assertEquals(6, countPaidEmisThroughDate("2026-01-02", 12, "2026-06-05"))
        assertEquals(0, countPaidEmisThroughDate("2026-01-02", 12, "2026-01-01"))
        assertEquals(1, countPaidEmisThroughDate("2026-01-02", 12, "2026-01-02"))
        assertEquals(12, countPaidEmisThroughDate("2025-01-02", 12, "2026-06-05"))
    }

    @Test
    fun newEmiLoanSheet_takesEmiInsteadOfRate_andValidatesMinimumEmi() {
        var savedRate: Double? = null
        var savedPaidCount: Int? = null

        composeRule.setContent {
            HisabKitabTheme(themeMode = AppThemeMode.DARK, reducedMotion = true) {
                NewEmiLoanSheet(
                    onDismiss = {},
                    onSave = { _, _, rate, _, _, paidCount ->
                        savedRate = rate
                        savedPaidCount = paidCount
                    },
                    asOfDateIso = "2026-06-05"
                )
            }
        }

        // Rate input is gone; Monthly EMI input is shown
        assertTrue(
            composeRule.onAllNodesWithTag("emi_rate_input", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )
        composeRule.onNodeWithTag("emi_amount_input").assertIsDisplayed()
        composeRule.onNodeWithTag("emi_calculated_rate").assertIsDisplayed()
        composeRule.onNodeWithTag("emi_total_interest").assertIsDisplayed()

        // Enter name and verify Save enables for valid default EMI (7052 for 80k / 12m)
        composeRule.onNodeWithTag("emi_name_input").performTextInput("Bike loan")
        composeRule.onNodeWithTag("emi_save_btn").assertIsEnabled()

        // EMI below principal / tenure shows inline error and disables Save
        composeRule.onNodeWithTag("emi_amount_input").performTextClearance()
        composeRule.onNodeWithTag("emi_amount_input").performTextInput("5000")
        composeRule.onNodeWithTag("emi_error_text").assertIsDisplayed()
        composeRule.onNodeWithTag("emi_save_btn").assertIsNotEnabled()

        // Restore valid EMI and save
        composeRule.onNodeWithTag("emi_amount_input").performTextClearance()
        composeRule.onNodeWithTag("emi_amount_input").performTextInput("7052")
        composeRule.onNodeWithTag("emi_save_btn").assertIsEnabled().performClick()

        assertEquals(10.5, savedRate!!, 0.05)
        assertEquals(0, savedPaidCount)
    }
}
