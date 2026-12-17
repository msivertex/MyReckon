package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.DeviceTimeContext
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.ExpenseCategory
import com.example.data.model.HomeSectionId
import com.example.data.model.MultiCurrencyBudgetStreakCalculator
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.EditProfileBudgetDialog
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.theme.AmarHisabTheme
import com.example.ui.viewmodel.MainUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class MultiCurrencyBudgetAndStreakRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun fixedTimeContext(dayOfMonth: Int = 10): DeviceTimeContext {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val cal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.NOVEMBER, dayOfMonth, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return DeviceTimeContext(
            epochMillis = cal.timeInMillis,
            timeZoneId = tz.id,
            offsetMillis = tz.getOffset(cal.timeInMillis)
        )
    }

    @Test
    fun dynamicMultiCurrencyCalculator_tracksArbitraryCurrenciesWithoutCrossConversion() {
        val timeCtx = fixedTimeContext(dayOfMonth = 10)
        val todayMs = timeCtx.epochMillis
        val twoDaysAgoMs = todayMs - (2L * 24L * 60L * 60L * 1000L)

        // Use non-KWD/BDT currencies (SAR main, USD secondary, EUR wallet) to prove zero hardcoding
        val prefs = UserPrefs(
            language = AppLanguage.EN,
            mainCurrencyCode = "SAR",
            secondaryCurrencyCode = "USD",
            monthlyBudget = 4000.0,
            monthlyBudgetsByCurrency = mapOf(
                "SAR" to 4000.0,
                "USD" to 500.0,
                "EUR" to 300.0
            )
        )
        val accounts = listOf(
            AccountEntity(
                id = 1L,
                name = "Riyadh Bank",
                type = AccountType.DEBIT_BANK,
                bankOrProvider = "Al Rajhi",
                balance = 9000.0,
                colorArgb = 0xFF0284C7L,
                currencyCode = "SAR"
            ),
            AccountEntity(
                id = 2L,
                name = "Euro Travel Card",
                type = AccountType.DEBIT_BANK,
                bankOrProvider = "N26",
                balance = 600.0,
                colorArgb = 0xFF059669L,
                currencyCode = "EUR"
            )
        )
        val transactions = listOf(
            // SAR expense today (200) + earlier in month (800) => month spent = 1000, dailyAvg = 100, today = 200
            TransactionEntity(
                id = 10L,
                title = "Groceries",
                amount = 200.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.GROCERIES,
                accountId = 1L,
                timestamp = todayMs,
                currencyCode = "SAR"
            ),
            TransactionEntity(
                id = 11L,
                title = "Rent",
                amount = 800.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.RENT_UTILITIES,
                accountId = 1L,
                timestamp = twoDaysAgoMs,
                currencyCode = "SAR"
            ),
            // EUR expense earlier in month (60), nothing today => month spent = 60, today = 0, dailyAvg = 6
            TransactionEntity(
                id = 12L,
                title = "Train Pass",
                amount = 60.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.TRANSPORT,
                accountId = 2L,
                timestamp = twoDaysAgoMs,
                currencyCode = "EUR"
            )
            // USD has NO expenses yet => must show 0 everywhere without SAR/EUR bleeding into it
        )

        val activeCodes = MultiCurrencyBudgetStreakCalculator.resolveActiveCurrencyCodes(
            prefs = prefs,
            accounts = accounts,
            transactions = transactions,
            timeContext = timeCtx
        )
        assertEquals(listOf("SAR", "USD", "EUR"), activeCodes)

        val budgets = MultiCurrencyBudgetStreakCalculator.computeBudgetSummaries(
            activeCurrencyCodes = activeCodes,
            prefs = prefs,
            monthTransactions = transactions
        )
        assertEquals(3, budgets.size)

        val sarBudget = budgets[0]
        assertEquals("SAR", sarBudget.currencyCode)
        assertEquals(1000.0, sarBudget.spentThisMonth, 0.001)
        assertEquals(4000.0, sarBudget.monthlyBudget, 0.001)
        assertEquals(25, sarBudget.percentUsed)
        assertEquals(2, sarBudget.topCategories.size)
        assertEquals(ExpenseCategory.RENT_UTILITIES, sarBudget.topCategories.first().category)

        val usdBudget = budgets[1]
        assertEquals("USD", usdBudget.currencyCode)
        assertEquals(0.0, usdBudget.spentThisMonth, 0.001)
        assertEquals(500.0, usdBudget.monthlyBudget, 0.001)
        assertEquals(0, usdBudget.percentUsed)
        assertTrue(usdBudget.topCategories.isEmpty())

        val eurBudget = budgets[2]
        assertEquals("EUR", eurBudget.currencyCode)
        assertEquals(60.0, eurBudget.spentThisMonth, 0.001)
        assertEquals(300.0, eurBudget.monthlyBudget, 0.001)
        assertEquals(20, eurBudget.percentUsed)
        assertEquals(listOf(ExpenseCategory.TRANSPORT), eurBudget.topCategories.map { it.category })

        val streaks = MultiCurrencyBudgetStreakCalculator.computeStreakSummaries(
            activeCurrencyCodes = activeCodes,
            prefs = prefs,
            allTransactions = transactions,
            monthTransactions = transactions,
            timeContext = timeCtx
        )
        assertEquals(3, streaks.size)

        // SAR today spend (200) exceeds dayCap (max(100*1.15, 4000/30) = 133.33) -> streak resets to 0
        val sarStreak = streaks[0]
        assertEquals("SAR", sarStreak.currencyCode)
        assertEquals(200.0, sarStreak.todaySpend, 0.001)
        assertEquals(100.0, sarStreak.dailyAverageSpend, 0.001)
        assertEquals(0, sarStreak.streakDays)

        // USD has no expense activity -> 0 today, 0 daily avg, 0 streak (completely unaffected by SAR/EUR)
        val usdStreak = streaks[1]
        assertEquals("USD", usdStreak.currencyCode)
        assertEquals(0.0, usdStreak.todaySpend, 0.001)
        assertEquals(0.0, usdStreak.dailyAverageSpend, 0.001)
        assertEquals(0, usdStreak.streakDays)

        // EUR has 0 today spend and dayCap = max(6*1.15, 300/30) = 10; 2 days ago spent 60 (>10) -> streak = 2 days (today + yesterday)
        val eurStreak = streaks[2]
        assertEquals("EUR", eurStreak.currencyCode)
        assertEquals(0.0, eurStreak.todaySpend, 0.001)
        assertEquals(6.0, eurStreak.dailyAverageSpend, 0.001)
        assertEquals(2, eurStreak.streakDays)
    }

    @Test
    fun homeDashboard_displaysSeparateNativeCurrencyBlocksForBudgetAndStreak() {
        val timeCtx = fixedTimeContext(dayOfMonth = 10)
        val todayMs = timeCtx.epochMillis
        val prefs = UserPrefs(
            language = AppLanguage.EN,
            mainCurrencyCode = "KWD",
            secondaryCurrencyCode = "BDT",
            monthlyBudget = 200.0,
            monthlyBudgetsByCurrency = mapOf("KWD" to 200.0, "BDT" to 25000.0),
            homeSectionOrder = listOf(HomeSectionId.BUDGET, HomeSectionId.STREAK)
        )
        val tx = listOf(
            TransactionEntity(
                id = 1L,
                title = "Kuwait Market",
                amount = 25.5,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.GROCERIES,
                accountId = 1L,
                timestamp = todayMs,
                currencyCode = "KWD"
            )
            // BDT intentionally has zero expenses
        )
        val activeCodes = MultiCurrencyBudgetStreakCalculator.resolveActiveCurrencyCodes(
            prefs = prefs,
            accounts = emptyList(),
            transactions = tx,
            timeContext = timeCtx
        )
        val budgetSummaries = MultiCurrencyBudgetStreakCalculator.computeBudgetSummaries(
            activeCurrencyCodes = activeCodes,
            prefs = prefs,
            monthTransactions = tx
        )
        val streakSummaries = MultiCurrencyBudgetStreakCalculator.computeStreakSummaries(
            activeCurrencyCodes = activeCodes,
            prefs = prefs,
            allTransactions = tx,
            monthTransactions = tx,
            timeContext = timeCtx
        )

        val state = MainUiState(
            isPrefsLoaded = true,
            prefs = prefs,
            transactions = tx,
            activeCurrencyCodes = activeCodes,
            currencyBudgetSummaries = budgetSummaries,
            currencyStreakSummaries = streakSummaries,
            deviceTimeContext = timeCtx
        )

        var editTriggered = false
        composeRule.setContent {
            AmarHisabTheme {
                HomeDashboardScreen(
                    state = state,
                    strings = StringsProvider.english,
                    onOpenSearch = {},
                    onOpenNotifications = {},
                    onOpenSettings = {},
                    onOpenProfileEdit = { editTriggered = true },
                    onOpenAllAccounts = {},
                    onOpenTransfer = {},
                    onOpenReceiptScan = {},
                    onOpenQuickExpense = {},
                    onOpenVoiceEntry = {},
                    onSeeAllActivity = {}
                )
            }
        }

        // Verify KWD native budget block shows real KWD spending & budget
        composeRule.onNodeWithTag("home_monthly_budget_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_budget_currency_block_KWD", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_budget_spent_KWD", useUnmergedTree = true).assertTextContains("KWD 25.500", substring = true)
        composeRule.onNodeWithTag("home_budget_target_KWD", useUnmergedTree = true).assertTextContains("KWD 200.000", substring = true)

        // Verify BDT native budget block clearly shows BDT 0 spent (not converted from KWD!)
        composeRule.onNodeWithTag("home_budget_currency_block_BDT", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_budget_spent_BDT", useUnmergedTree = true).assertTextContains("BDT 0", substring = true)
        composeRule.onNodeWithTag("home_budget_target_BDT", useUnmergedTree = true).assertTextContains("BDT 25,000", substring = true)

        // Scroll to Spending Control Streak card and verify native KWD vs BDT isolation
        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_spending_streak_card"))
        composeRule.onNodeWithTag("home_streak_currency_block_KWD", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_streak_amounts_KWD", useUnmergedTree = true).assertTextContains("KWD 25.500 / KWD 2.550", substring = true)
        composeRule.onNodeWithTag("home_streak_currency_block_BDT", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_streak_amounts_BDT", useUnmergedTree = true).assertTextContains("BDT 0 / BDT 0", substring = true)

        // Scroll back to budget card and click edit button
        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_monthly_budget_card"))
        composeRule.onNodeWithTag("home_budget_edit_button", useUnmergedTree = true).performClick()
        assertTrue(editTriggered)
    }

    @Test
    fun editProfileBudgetDialog_savesIndependentBudgetsForEachActiveCurrency() {
        var savedName: String? = null
        var savedBudgets: Map<String, Double>? = null

        composeRule.setContent {
            AmarHisabTheme {
                EditProfileBudgetDialog(
                    currentName = "Rahim",
                    activeCurrencyCodes = listOf("SAR", "BDT", "USD"),
                    currentBudgetsByCurrency = mapOf("SAR" to 1500.0, "BDT" to 20000.0, "USD" to 0.0),
                    strings = StringsProvider.english,
                    onDismiss = {},
                    onSave = { name, budgets ->
                        savedName = name
                        savedBudgets = budgets
                    }
                )
            }
        }

        composeRule.onNodeWithTag("edit_budget_input_SAR").assertIsDisplayed()
        composeRule.onNodeWithTag("edit_budget_input_BDT").assertIsDisplayed()
        composeRule.onNodeWithTag("edit_budget_input_USD").assertIsDisplayed()

        composeRule.onNodeWithTag("edit_budget_input_SAR").performTextClearance()
        composeRule.onNodeWithTag("edit_budget_input_SAR").performTextInput("2250.5")
        composeRule.onNodeWithTag("edit_budget_input_USD").performTextInput("650")

        composeRule.onNodeWithTag("edit_profile_budget_save_button").performClick()

        assertEquals("Rahim", savedName)
        assertEquals(2250.5, savedBudgets?.get("SAR") ?: -1.0, 0.001)
        assertEquals(20000.0, savedBudgets?.get("BDT") ?: -1.0, 0.001)
        assertEquals(650.0, savedBudgets?.get("USD") ?: -1.0, 0.001)
    }

    @Test
    fun userPreferencesRepository_persistsAndRestoresPerCurrencyBudgetsSafelyAcrossMainCurrencySwitch() = runBlocking {
        val repo = UserPreferencesRepository(ApplicationProvider.getApplicationContext())
        repo.setMainCurrency("KWD")
        repo.setSecondaryCurrency("BDT")
        repo.updateProfileAndCurrencyBudgets(
            userName = "Karim",
            budgetsByCurrency = mapOf("KWD" to 180.5, "BDT" to 32000.0, "SAR" to 1200.0)
        )

        val prefsAfterSave = repo.userPrefs.first()
        assertEquals(180.5, prefsAfterSave.monthlyBudgetFor("KWD"), 0.001)
        assertEquals(32000.0, prefsAfterSave.monthlyBudgetFor("BDT"), 0.001)
        assertEquals(1200.0, prefsAfterSave.monthlyBudgetFor("SAR"), 0.001)
        assertEquals(180.5, prefsAfterSave.monthlyBudget, 0.001)

        // Switching main currency to SAR should keep KWD & BDT budgets intact and sync legacy monthlyBudget to SAR's budget
        repo.setMainCurrency("SAR")
        val prefsAfterSwitch = repo.userPrefs.first()
        assertEquals("SAR", prefsAfterSwitch.mainCurrencyCode)
        assertEquals(1200.0, prefsAfterSwitch.monthlyBudget, 0.001)
        assertEquals(180.5, prefsAfterSwitch.monthlyBudgetFor("KWD"), 0.001)
        assertEquals(32000.0, prefsAfterSwitch.monthlyBudgetFor("BDT"), 0.001)
    }

    @Test
    fun homeDashboard_rendersExactReorderedSectionSequence() {
        val expectedEnumOrder = listOf(
            HomeSectionId.SUMMARY,
            HomeSectionId.WALLETS,
            HomeSectionId.SHORTCUTS,
            HomeSectionId.RECENT,
            HomeSectionId.BUDGET,
            HomeSectionId.STREAK,
            HomeSectionId.UPCOMING_BILLS,
            HomeSectionId.GOALS,
            HomeSectionId.FINANCIAL_HEALTH
        )
        assertEquals(expectedEnumOrder, HomeSectionId.entries)

        val defaultPrefs = UserPrefs(
            language = AppLanguage.BN,
            mainCurrencyCode = "KWD",
            secondaryCurrencyCode = "BDT"
        )
        assertEquals(expectedEnumOrder, defaultPrefs.homeSectionOrder)

        val state = MainUiState(
            isPrefsLoaded = true,
            prefs = defaultPrefs,
            deviceTimeContext = fixedTimeContext(dayOfMonth = 10)
        )

        composeRule.setContent {
            AmarHisabTheme {
                HomeDashboardScreen(
                    state = state,
                    strings = StringsProvider.bangla,
                    onOpenSearch = {},
                    onOpenNotifications = {},
                    onOpenSettings = {},
                    onOpenProfileEdit = {},
                    onOpenAllAccounts = {},
                    onOpenTransfer = {},
                    onOpenReceiptScan = {},
                    onOpenQuickExpense = {},
                    onOpenVoiceEntry = {},
                    onSeeAllActivity = {}
                )
            }
        }

        val orderedSectionTags = listOf(
            "home_section_HEADER",
            "home_section_SUMMARY",
            "home_section_WALLETS",
            "home_section_SHORTCUTS",
            "home_section_RECENT",
            "home_monthly_budget_card",
            "home_spending_streak_card",
            "home_section_UPCOMING_BILLS",
            "home_section_GOALS",
            "home_section_FINANCIAL_HEALTH",
            "home_section_LIVE_MARKET"
        )

        // Verify every single section renders and is reachable in exact top-to-bottom scroll sequence
        orderedSectionTags.forEach { tag ->
            composeRule.onNodeWithTag("home_dashboard_list")
                .performScrollToNode(hasTestTag(tag))
            composeRule.onNodeWithTag(tag, useUnmergedTree = true).assertIsDisplayed()
        }

        // Verify adjacent vertical layout order for top sections and middle reordered sections
        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_section_HEADER"))
        val headerTop = composeRule.onNodeWithTag("home_section_HEADER").fetchSemanticsNode().boundsInRoot.top
        val summaryTop = composeRule.onNodeWithTag("home_section_SUMMARY").fetchSemanticsNode().boundsInRoot.top
        val walletsTop = composeRule.onNodeWithTag("home_section_WALLETS").fetchSemanticsNode().boundsInRoot.top
        assertTrue(headerTop < summaryTop)
        assertTrue(summaryTop < walletsTop)

        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_section_RECENT"))
        val shortcutsTop = composeRule.onNodeWithTag("home_section_SHORTCUTS").fetchSemanticsNode().boundsInRoot.top
        val recentTop = composeRule.onNodeWithTag("home_section_RECENT").fetchSemanticsNode().boundsInRoot.top
        assertTrue(shortcutsTop < recentTop)

        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_section_LIVE_MARKET"))
        val healthTop = composeRule.onNodeWithTag("home_section_FINANCIAL_HEALTH").fetchSemanticsNode().boundsInRoot.top
        val liveMarketTop = composeRule.onNodeWithTag("home_section_LIVE_MARKET").fetchSemanticsNode().boundsInRoot.top
        assertTrue(healthTop < liveMarketTop)
    }
}
