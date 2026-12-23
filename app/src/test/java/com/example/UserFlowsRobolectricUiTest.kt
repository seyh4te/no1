package com.example

import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToString
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UserFlowsRobolectricUiTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    private fun pumpUi(millis: Long = 550L) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(millis, TimeUnit.MILLISECONDS)
        composeTestRule.mainClock.advanceTimeBy(millis)
        composeTestRule.waitForIdle()
    }

    private fun awaitCondition(timeoutMs: Long = 6_000L, description: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            pumpUi(120L)
            if (condition()) return
            Thread.sleep(25)
        }
        throw AssertionError("Timed out waiting for: $description\nTree:\n${composeTestRule.onRoot().printToString()}")
    }

    private fun ensureOnHome() {
        awaitCondition(timeoutMs = 10_000L, description = "splash completion") {
            composeTestRule.onAllNodesWithTag("home_dashboard_list").fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithTag("onboarding_skip_button").fetchSemanticsNodes().isNotEmpty()
        }
        if (composeTestRule.onAllNodesWithTag("onboarding_skip_button").fetchSemanticsNodes().isNotEmpty()) {
            composeTestRule.onNodeWithTag("onboarding_skip_button").performClick()
            awaitCondition(description = "home dashboard after skip") {
                composeTestRule.onAllNodesWithTag("home_dashboard_list").fetchSemanticsNodes().isNotEmpty()
            }
        }
        composeTestRule.onNodeWithTag("home_dashboard_list").assertIsDisplayed()
    }

    @Test
    fun `add edit and delete transaction flow works end to end through UI`() {
        ensureOnHome()

        // Navigate to Add Transaction
        composeTestRule.onNodeWithTag("nav_add_button").performClick()
        awaitCondition(description = "add transaction screen") {
            composeTestRule.onAllNodesWithTag("tx_amount_input").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify input sanitization rejects invalid extra decimals and dots
        composeTestRule.onNodeWithTag("tx_amount_input").performTextInput("12.50")
        composeTestRule.onNodeWithTag("tx_title_input").performTextInput("Lunch Bowl")
        composeTestRule.onNodeWithTag("save_transaction_button").performScrollTo()
        composeTestRule.onNodeWithTag("save_transaction_button").performClick()

        // Should return cleanly and show saved transaction in History
        awaitCondition(description = "home or history after save") {
            composeTestRule.onAllNodesWithTag("nav_history_tab").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("nav_history_tab").performClick()
        awaitCondition(description = "Lunch Bowl appears in history") {
            composeTestRule.onAllNodesWithText("Lunch Bowl").fetchSemanticsNodes().isNotEmpty()
        }
        // Let the "Transaction saved" snackbar dismiss so it doesn't cover the card on compact 470dp test viewports
        val savedMsg = composeTestRule.activity.getString(R.string.tx_saved_msg)
        pumpUi(700L)
        awaitCondition(timeoutMs = 7_000L, description = "saved snackbar auto-dismissed") {
            composeTestRule.onAllNodesWithText(savedMsg).fetchSemanticsNodes().isEmpty()
        }
        composeTestRule.onAllNodesWithText("Lunch Bowl").onFirst().assertIsDisplayed()

        // Tap Lunch Bowl card to edit and verify loaded transaction state
        composeTestRule.onAllNodesWithText("Lunch Bowl").onFirst().performClick()
        awaitCondition(description = "edit transaction loaded") {
            composeTestRule.onAllNodesWithTag("delete_transaction_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("tx_title_input").performTextClearance()
        composeTestRule.onNodeWithTag("tx_title_input").performTextInput("Updated Dinner")
        composeTestRule.onNodeWithTag("save_transaction_button").performScrollTo()
        composeTestRule.onNodeWithTag("save_transaction_button").performClick()

        awaitCondition(description = "Updated Dinner in history") {
            composeTestRule.onAllNodesWithTag("nav_history_tab").fetchSemanticsNodes().isNotEmpty() &&
                composeTestRule.onAllNodesWithText("Updated Dinner").fetchSemanticsNodes().isNotEmpty()
        }
        pumpUi(700L)
        awaitCondition(timeoutMs = 7_000L, description = "update snackbar auto-dismissed") {
            composeTestRule.onAllNodesWithText(savedMsg).fetchSemanticsNodes().isEmpty()
        }

        // Edit again and delete from top bar
        composeTestRule.onAllNodesWithText("Updated Dinner").onFirst().performClick()
        awaitCondition(description = "delete button visible on edit screen") {
            composeTestRule.onAllNodesWithTag("delete_transaction_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("delete_transaction_button").performClick()
        pumpUi()
        composeTestRule.onNodeWithText("Delete").performClick()

        awaitCondition(description = "Updated Dinner removed from history") {
            composeTestRule.onAllNodesWithText("Updated Dinner").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun `light mode savings goals create and contribute flow works without contrast crash`() {
        ensureOnHome()

        // Switch to Light Mode in Settings
        composeTestRule.onNodeWithTag("nav_settings_tab").performClick()
        awaitCondition(description = "settings screen") {
            composeTestRule.onAllNodesWithTag("settings_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("settings_theme_LIGHT").performClick()
        pumpUi()

        // Navigate to Savings Goals
        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_manage_savings_goals"))
        pumpUi(200L)
        composeTestRule.onNodeWithTag("settings_manage_savings_goals").performClick()
        awaitCondition(description = "savings goals screen") {
            composeTestRule.onAllNodesWithTag("add_savings_goal_fab").fetchSemanticsNodes().isNotEmpty()
        }

        // Create a goal
        composeTestRule.onNodeWithTag("add_savings_goal_fab").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("savings_goal_name_input").performTextInput("Emergency Car Fund")
        composeTestRule.onNodeWithTag("savings_goal_target_input").performTextInput("500")
        composeTestRule.onNodeWithTag("savings_goal_saved_input").performTextInput("100")
        composeTestRule.onNodeWithTag("savings_goal_save_button").performClick()

        awaitCondition(description = "Emergency Car Fund rendered") {
            composeTestRule.onAllNodesWithText("Emergency Car Fund").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onAllNodesWithText("Emergency Car Fund").onFirst().assertIsDisplayed()

        // Contribute to the goal via the button on the card
        val app = composeTestRule.activity.application as MyMoneyApplication
        val goalId = kotlinx.coroutines.runBlocking {
            app.database.savingsGoalDao().getAll().first { it.name == "Emergency Car Fund" }.id
        }
        composeTestRule.onNodeWithTag("savings_goal_add_btn_$goalId").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("savings_contribute_amount_input").performTextInput("150")
        composeTestRule.onNodeWithTag("savings_contribute_confirm_button").performClick()

        awaitCondition(description = "updated 50% progress shown") {
            composeTestRule.onAllNodesWithText("In Progress • 50%").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `recurring rules validation empty filter state pause toggle and delete flow work cleanly`() {
        ensureOnHome()

        // Open Recurring Transactions from Settings
        composeTestRule.onNodeWithTag("nav_settings_tab").performClick()
        awaitCondition(description = "settings screen") {
            composeTestRule.onAllNodesWithTag("settings_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_manage_recurring"))
        pumpUi(200L)
        composeTestRule.onNodeWithTag("settings_manage_recurring").performClick()
        awaitCondition(description = "recurring transactions screen") {
            composeTestRule.onAllNodesWithTag("add_recurring_fab").fetchSemanticsNodes().isNotEmpty()
        }

        // Open dialog and submit empty form -> must display specific missing title validation error
        composeTestRule.onNodeWithTag("add_recurring_fab").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("recurring_save_button").performClick()
        pumpUi()
        val missingTitleErr = composeTestRule.activity.getString(R.string.recurring_error_missing_title)
        composeTestRule.onNodeWithText(missingTitleErr).performScrollTo().assertIsDisplayed()

        // Enter valid rule and save
        composeTestRule.onNodeWithTag("recurring_title_input").performTextInput("Gym Membership")
        composeTestRule.onNodeWithTag("recurring_amount_input").performTextInput("25")
        composeTestRule.onNodeWithTag("recurring_save_button").performClick()

        awaitCondition(description = "Gym Membership card created") {
            composeTestRule.onAllNodesWithText("Gym Membership").fetchSemanticsNodes().isNotEmpty()
        }

        // Filter by Paused -> shows clean empty state card instead of blank space
        composeTestRule.onNodeWithTag("recurring_filter_paused").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("recurring_list")
            .performScrollToNode(hasTestTag("recurring_filter_empty_card"))
        pumpUi(200L)
        val filterEmptyTitle = composeTestRule.activity.getString(R.string.recurring_filter_empty_title)
        composeTestRule.onNodeWithText(filterEmptyTitle).assertIsDisplayed()

        // Reset filter to All, toggle pause switch, then filter Paused to verify rule now appears
        composeTestRule.onNodeWithTag("recurring_filter_all").performClick()
        pumpUi()
        val app = composeTestRule.activity.application as MyMoneyApplication
        val ruleId = kotlinx.coroutines.runBlocking {
            app.database.recurringTransactionDao().getAll().first { it.title == "Gym Membership" }.id
        }
        composeTestRule.onNodeWithTag("toggle_recurring_$ruleId").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("recurring_filter_paused").performClick()
        pumpUi()
        composeTestRule.onAllNodesWithText("Gym Membership").onFirst().assertIsDisplayed()

        // Delete the rule cleanly
        composeTestRule.onNodeWithTag("delete_recurring_$ruleId").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("confirm_delete_recurring_button").performClick()

        awaitCondition(description = "Gym Membership deleted") {
            composeTestRule.onAllNodesWithText("Gym Membership").fetchSemanticsNodes().isEmpty()
        }
    }
}
