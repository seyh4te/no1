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
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.printToString
import com.example.data.entity.BudgetEntity
import com.example.data.entity.SavingsGoalEntity
import com.example.data.entity.TransactionEntity
import com.example.domain.model.CurrencyCode
import com.example.domain.model.TransactionType
import com.example.utils.DateUtils
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NavigationAndLanguageUiTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    private fun pumpUi(millis: Long = 550L) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(millis, TimeUnit.MILLISECONDS)
        composeTestRule.mainClock.advanceTimeBy(millis)
        composeTestRule.waitForIdle()
    }

    private fun awaitCondition(timeoutMs: Long = 5_000L, description: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            pumpUi(120L)
            if (condition()) return
            Thread.sleep(25)
        }
        throw AssertionError("Timed out waiting for: $description\nTree:\n${composeTestRule.onRoot().printToString()}")
    }

    private fun waitForSplashToComplete() {
        awaitCondition(timeoutMs = 10_000L, description = "splash completion") {
            composeTestRule.onAllNodesWithTag("home_dashboard_list").fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithTag("onboarding_skip_button").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun ensureOnHome() {
        waitForSplashToComplete()
        if (composeTestRule.onAllNodesWithTag("onboarding_skip_button").fetchSemanticsNodes().isNotEmpty()) {
            composeTestRule.onNodeWithTag("onboarding_skip_button").performClick()
            awaitCondition(description = "home dashboard after skip") {
                composeTestRule.onAllNodesWithTag("home_dashboard_list").fetchSemanticsNodes().isNotEmpty()
            }
        }
        composeTestRule.onNodeWithTag("home_dashboard_list").assertIsDisplayed()
    }

    private fun seedRealisticData() {
        val app = composeTestRule.activity.application as MyMoneyApplication
        val repo = app.moneyRepository
        val now = System.currentTimeMillis()
        runBlocking {
            repo.ensureDefaultCategoriesSeeded()
            repo.saveTransaction(
                TransactionEntity(
                    title = "Lunch",
                    amountMinor = 1250L,
                    currencyCode = CurrencyCode.USD.name,
                    type = TransactionType.EXPENSE.name,
                    categoryId = 1L,
                    timestampMillis = now,
                    note = "Khmer noodle soup"
                )
            )
            repo.saveTransaction(
                TransactionEntity(
                    title = "Monthly Salary",
                    amountMinor = 150000L,
                    currencyCode = CurrencyCode.USD.name,
                    type = TransactionType.INCOME.name,
                    categoryId = 10L,
                    timestampMillis = now,
                    note = "Paycheck"
                )
            )
            repo.saveBudget(
                BudgetEntity(
                    categoryId = 1L,
                    limitMinor = 10000L,
                    currencyCode = CurrencyCode.USD.name,
                    monthKey = DateUtils.currentMonthKey(now)
                )
            )
            repo.saveSavingsGoal(
                SavingsGoalEntity(
                    name = "Emergency Fund",
                    targetAmountMinor = 50000L,
                    currentAmountMinor = 15000L,
                    currencyCode = CurrencyCode.USD.name,
                    iconKey = "savings",
                    colorHex = 0xFFE5E5E5,
                    note = "Rainy day"
                )
            )
        }
        pumpUi(450L)
    }

    @Test
    fun `clicking history, statistics, settings, and view all navigates without crash`() {
        ensureOnHome()
        seedRealisticData()

        composeTestRule.onNodeWithTag("nav_history_tab").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("history_search_input").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_statistics_tab").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("statistics_screen_list").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_settings_tab").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("settings_list").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_home_tab").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("home_dashboard_list").assertIsDisplayed()

        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_view_all_button"))
        pumpUi(250L)
        composeTestRule.onNodeWithTag("home_view_all_button").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("history_search_input").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_settings_tab").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_manage_savings_goals"))
        pumpUi(200L)
        composeTestRule.onNodeWithTag("settings_manage_savings_goals").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("add_savings_goal_fab").assertIsDisplayed()
        composeTestRule.activityRule.scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
        }
        pumpUi()
        composeTestRule.onNodeWithTag("settings_list").assertIsDisplayed()
    }

    @Test
    fun `changing language in settings updates UI live without black screen or crash and preserves navigation`() {
        ensureOnHome()
        seedRealisticData()

        composeTestRule.onNodeWithTag("nav_settings_tab").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("settings_list").assertIsDisplayed()

        // Switch to Khmer live: no Activity recreation / black screen, immediate Khmer labels
        composeTestRule.onNodeWithTag("settings_lang_KM").performClick()
        awaitCondition(description = "Khmer UI text 'ការកំណត់' after selecting KM") {
            composeTestRule.onAllNodesWithText("ការកំណត់").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("settings_list").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("ការកំណត់").onFirst().assertIsDisplayed()

        // Navigate across tabs and View All while in Khmer
        composeTestRule.onNodeWithTag("nav_statistics_tab").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("statistics_screen_list").assertIsDisplayed()
        composeTestRule.onNodeWithText("ស្ថិតិប្រចាំខែ").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_history_tab").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("history_search_input").assertIsDisplayed()
        composeTestRule.onNodeWithText("ប្រវត្តិប្រតិបត្តិការ").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_home_tab").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_view_all_button"))
        pumpUi(250L)
        composeTestRule.onNodeWithTag("home_view_all_button").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("history_search_input").assertIsDisplayed()

        // Switch back to English and then System
        composeTestRule.onNodeWithTag("nav_settings_tab").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("settings_lang_EN").performClick()
        awaitCondition(description = "English UI text 'Settings' after selecting EN") {
            composeTestRule.onAllNodesWithText("Settings").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("settings_list").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Settings").onFirst().assertIsDisplayed()

        composeTestRule.onNodeWithTag("settings_lang_SYSTEM").performClick()
        pumpUi()
        composeTestRule.onNodeWithTag("settings_list").assertIsDisplayed()
    }
}
