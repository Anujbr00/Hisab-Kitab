package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.AppThemeMode
import com.example.data.CloudConnection
import com.example.data.DebtEntity
import com.example.data.PersonEntity
import com.example.data.UserPrefs
import com.example.ui.sheets.NotificationsSheet
import com.example.ui.sheets.countActiveNotifications
import com.example.ui.theme.HisabKitabTheme
import com.example.viewmodel.HisabUiState
import com.example.viewmodel.HisabViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-xxhdpi")
class NotificationsSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun countActiveNotifications_excludesDismissedIds() {
        val state = HisabUiState(
            people = listOf(PersonEntity(id = "p1", name = "Sanjay")),
            debts = listOf(
                DebtEntity(
                    id = "d1",
                    personId = "p1",
                    dir = "they_owe",
                    amount = 500.0,
                    date = "2026-12-30",
                    note = "Lunch",
                    verifiedStatus = "pending"
                )
            ),
            prefs = UserPrefs(dismissedNotificationIds = setOf("alert:debt_d1"))
        )
        val social = HisabViewModel.CloudSocialState(
            connections = listOf(
                CloudConnection(
                    id = "c1",
                    userId = "u1",
                    publicId = "HK-123456",
                    displayName = "Anuj",
                    status = "pending",
                    direction = "incoming"
                )
            )
        )

        assertEquals(1, countActiveNotifications(state, social))
    }

    @Test
    fun notificationsSheet_clearAllButton_sendsDismissKeysAndHidesWhenEmpty() {
        val state = HisabUiState(
            people = listOf(PersonEntity(id = "p1", name = "Sanjay")),
            debts = listOf(
                DebtEntity(
                    id = "d1",
                    personId = "p1",
                    dir = "they_owe",
                    amount = 500.0,
                    date = "2026-12-30",
                    note = "Lunch",
                    verifiedStatus = "pending"
                )
            )
        )
        var clearedIds: Set<String> = emptySet()

        composeRule.setContent {
            HisabKitabTheme(themeMode = AppThemeMode.DARK, reducedMotion = true) {
                NotificationsSheet(
                    state = state,
                    socialState = HisabViewModel.CloudSocialState(),
                    onDismiss = {},
                    onAction = {},
                    onClear = { clearedIds = it }
                )
            }
        }

        composeRule.onNodeWithTag("notifications_clear_btn").assertIsDisplayed().performClick()
        assertEquals(setOf("alert:debt_d1"), clearedIds)
    }

    @Test
    fun notificationsSheet_emptyState_hidesClearAllButton() {
        composeRule.setContent {
            HisabKitabTheme(themeMode = AppThemeMode.DARK, reducedMotion = true) {
                NotificationsSheet(
                    state = HisabUiState(),
                    socialState = HisabViewModel.CloudSocialState(),
                    onDismiss = {},
                    onAction = {},
                    onClear = {}
                )
            }
        }

        assertTrue(
            composeRule.onAllNodesWithTag("notifications_clear_btn", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )
    }
}
