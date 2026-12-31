package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.AddMode
import com.example.data.AppCurrency
import com.example.data.AppThemeMode
import com.example.data.CloudConnection
import com.example.data.DebtEntity
import com.example.data.PeopleFilter
import com.example.data.PersonEntity
import com.example.data.todayIso
import com.example.ui.sheets.PersonDetailSheet
import com.example.ui.sheets.RepaymentSheet
import com.example.ui.theme.HisabKitabTheme
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-xxhdpi")
class PersonAndRepaymentTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun filtersAndAddModes_useGiveAndTakeLabels() {
        assertEquals("Give", PeopleFilter.GET.label)
        assertEquals("Take", PeopleFilter.OWE.label)
        assertEquals("Give", AddMode.THEY_OWE.label)
        assertEquals("Take", AddMode.I_OWE.label)
    }

    @Test
    fun personDetailSheet_hidesLinkExistingAccount_andShowsGetGiveButtons() {
        val person = PersonEntity(id = "p1", name = "sanjay")
        val debts = listOf(
            DebtEntity(
                id = "d1",
                personId = "p1",
                dir = "they_owe",
                amount = 500.0,
                date = "2026-12-30",
                note = "UPI"
            )
        )
        val connections = listOf(
            CloudConnection(
                id = "c1",
                userId = "u1",
                publicId = "HK-123456",
                displayName = "Anuj Kumar",
                status = "accepted",
                direction = "outgoing"
            )
        )

        composeRule.setContent {
            HisabKitabTheme(themeMode = AppThemeMode.DARK, reducedMotion = true) {
                PersonDetailSheet(
                    person = person,
                    debts = debts,
                    connections = connections,
                    agreedMinor = null,
                    onLink = {},
                    onShare = {},
                    linked = false,
                    hideAmounts = false,
                    onClose = {},
                    onAvatarClick = {},
                    onDeletePerson = {},
                    onVerifyDebt = {},
                    onDeleteDebt = {},
                    onRecordReturn = {},
                    onAddEntry = {}
                )
            }
        }

        assertTrue(
            composeRule.onAllNodesWithText("Link existing account", substring = true)
                .fetchSemanticsNodes().isEmpty()
        )
        composeRule.onNodeWithTag("pd_record_return").assertIsDisplayed().assertTextContains("Got")
        composeRule.onNodeWithTag("pd_add_entry").assertIsDisplayed().assertTextContains("Give")
    }

    @Test
    fun repaymentSheet_singleOpenEntry_autoAllocatesAndSupportsBackDate() {
        val person = PersonEntity(id = "p1", name = "sanjay")
        val debts = listOf(
            DebtEntity(
                id = "d1",
                personId = "p1",
                dir = "they_owe",
                amount = 500.0,
                date = "2026-12-20",
                note = "Lunch",
                currencyCode = "INR"
            )
        )
        var recorded: DebtEntity? = null

        composeRule.setContent {
            HisabKitabTheme(themeMode = AppThemeMode.DARK, reducedMotion = true) {
                RepaymentSheet(
                    person = person,
                    entries = debts,
                    currency = AppCurrency.INR,
                    onClose = {},
                    onRecord = { recorded = it }
                )
            }
        }

        // Duplicate allocation UI should be absent for a single open entry
        assertTrue(
            composeRule.onAllNodesWithText("Allocate payment", substring = true)
                .fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            composeRule.onAllNodesWithTag("repay_split_toggle", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )

        // Pick Yesterday (back-dated entry) via the DatePickerDialog
        composeRule.onNodeWithTag("repay_date_field").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Yesterday").assertIsDisplayed().performClick()

        // Enter repayment amount once
        composeRule.onNodeWithTag("repay_settled").performTextInput("200")
        composeRule.onNodeWithTag("repay_submit").assertIsEnabled().performClick()

        val saved = recorded
        assertNotNull(saved)
        assertEquals(todayIso(-1), saved!!.date)
        assertEquals(200.0, saved.amount, 0.001)
        assertEquals("they_returned", saved.dir)
        val alloc = JSONObject(saved.allocationJson)
        assertEquals(20000L, alloc.getLong("d1"))
    }

    @Test
    fun repaymentSheet_multipleOpenEntries_autoAllocatesFifoWithOptionalSplitToggle() {
        val person = PersonEntity(id = "p1", name = "sanjay")
        val debts = listOf(
            DebtEntity(
                id = "d1",
                personId = "p1",
                dir = "they_owe",
                amount = 300.0,
                date = "2026-12-10",
                note = "First",
                currencyCode = "INR"
            ),
            DebtEntity(
                id = "d2",
                personId = "p1",
                dir = "they_owe",
                amount = 200.0,
                date = "2026-12-15",
                note = "Second",
                currencyCode = "INR"
            )
        )
        var recorded: DebtEntity? = null

        composeRule.setContent {
            HisabKitabTheme(themeMode = AppThemeMode.DARK, reducedMotion = true) {
                RepaymentSheet(
                    person = person,
                    entries = debts,
                    currency = AppCurrency.INR,
                    onClose = {},
                    onRecord = { recorded = it }
                )
            }
        }

        // Optional split toggle appears for 2+ entries, collapsed by default
        composeRule.onNodeWithTag("repay_split_toggle").assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText("Outstanding", substring = true)
                .fetchSemanticsNodes().isEmpty()
        )

        composeRule.onNodeWithTag("repay_settled").performTextInput("400")
        composeRule.onNodeWithTag("repay_submit").assertIsEnabled().performClick()

        val saved = recorded
        assertNotNull(saved)
        val alloc = JSONObject(saved!!.allocationJson)
        assertEquals(30000L, alloc.getLong("d1"))
        assertEquals(10000L, alloc.getLong("d2"))
    }
}
