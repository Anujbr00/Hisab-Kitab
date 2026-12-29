package com.example

import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import com.example.data.SubscriptionEntity
import com.example.ui.screens.BillsScreen
import com.example.ui.theme.HisabKitabTheme
import com.example.viewmodel.HisabUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h568dp-mdpi")
class CompactBillsLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun subscriptionActionsWrapAtLargeTextSize() {
        val sub = SubscriptionEntity("test", "Subscription", 50.0, "monthly", "2027-01-01")
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1.8f)) {
                HisabKitabTheme {
                    BillsScreen(
                        state = HisabUiState(subscriptions = listOf(sub)),
                        onSelectBillsTab = {}, onAddClick = {}, onSkipSub = {}, onReverseSub = { _, _ -> },
                        onExtraPrincipal = { _, _, _ -> }, onReverseEmi = { _, _ -> }, onMarkSubPaid = {},
                        onToggleSubPaused = {}, onDeleteSub = {}, onMarkEmiPaid = { _, _ -> }, onDeleteLoan = {},
                        modifier = androidx.compose.ui.Modifier.width(320.dp)
                    )
                }
            }
        }
        val delete = compose.onNodeWithTag("del_sub_test")
        delete.performScrollTo().assertIsDisplayed()
        val first = compose.onNodeWithTag("pay_sub_test").fetchSemanticsNode().boundsInRoot
        val last = delete.fetchSemanticsNode().boundsInRoot
        assertTrue("Delete should wrap beneath Mark paid", last.top >= first.bottom)
    }
}
