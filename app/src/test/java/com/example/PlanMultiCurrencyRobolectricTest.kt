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
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.DeviceTimeContext
import com.example.data.local.AccountEntity
import com.example.data.local.AppDatabase
import com.example.data.local.CategoryBudgetEntity
import com.example.data.local.LoanEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.CategoryBudgetKeyCodec
import com.example.data.model.ExpenseCategory
import com.example.data.model.LoanType
import com.example.data.model.MultiCurrencyBudgetStreakCalculator
import com.example.data.model.TransactionType
import com.example.data.repository.FinanceRepository
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.PlanScreen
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
class PlanMultiCurrencyRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun fixedTimeContext(dayOfMonth: Int = 12): DeviceTimeContext {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val cal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.NOVEMBER, dayOfMonth, 11, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return DeviceTimeContext(
            epochMillis = cal.timeInMillis,
            timeZoneId = tz.id,
            offsetMillis = tz.getOffset(cal.timeInMillis)
        )
    }

    @Test
    fun dynamicNetWorthSummaries_isolatesAssetsLiabilitiesAndOpenPayablesPerCurrency() {
        val timeCtx = fixedTimeContext()
        val prefs = UserPrefs(
            language = AppLanguage.EN,
            mainCurrencyCode = "SAR",
            secondaryCurrencyCode = "USD"
        )
        val accounts = listOf(
            AccountEntity(
                id = 1L,
                name = "Al Rajhi Bank",
                type = AccountType.DEBIT_BANK,
                bankOrProvider = "Al Rajhi",
                balance = 5000.0,
                colorArgb = 0xFF0284C7L,
                currencyCode = "SAR"
            ),
            AccountEntity(
                id = 2L,
                name = "Riyadh Visa",
                type = AccountType.CREDIT_CARD,
                bankOrProvider = "Al Rajhi",
                balance = 1200.0,
                creditLimit = 8000.0,
                colorArgb = 0xFFDC2626L,
                currencyCode = "SAR"
            ),
            AccountEntity(
                id = 3L,
                name = "Euro Savings",
                type = AccountType.INVESTMENT,
                bankOrProvider = "N26",
                balance = 900.0,
                colorArgb = 0xFF059669L,
                currencyCode = "EUR"
            )
        )
        val loans = listOf(
            LoanEntity(
                id = 10L,
                personName = "Tariq",
                loanType = LoanType.I_OWE,
                totalAmount = 500.0,
                paidAmount = 200.0, // remaining = 300 SAR
                currencyCode = "SAR"
            ),
            LoanEntity(
                id = 11L,
                personName = "Nadia",
                loanType = LoanType.OWED_TO_ME,
                totalAmount = 400.0,
                paidAmount = 0.0, // receivable in USD
                currencyCode = "USD"
            ),
            LoanEntity(
                id = 12L,
                personName = "Settled Friend",
                loanType = LoanType.I_OWE,
                totalAmount = 1000.0,
                paidAmount = 1000.0,
                currencyCode = "EUR"
            )
        )
        val goals = listOf(
            SavingsGoalEntity(
                id = 20L,
                name = "Hajj Fund",
                targetAmount = 15000.0,
                savedAmount = 3000.0,
                colorArgb = 0xFF0284C7L,
                currencyCode = "SAR"
            )
        )

        val activeCodes = MultiCurrencyBudgetStreakCalculator.resolvePlanActiveCurrencyCodes(
            prefs = prefs,
            accounts = accounts,
            transactions = emptyList(),
            loans = loans,
            goals = goals,
            timeContext = timeCtx
        )
        assertEquals(listOf("SAR", "USD", "EUR"), activeCodes)

        val summaries = MultiCurrencyBudgetStreakCalculator.computeNetWorthSummaries(
            activeCurrencyCodes = activeCodes,
            accounts = accounts,
            loans = loans
        )
        assertEquals(3, summaries.size)

        // SAR: assets 5000, liabilities = credit card 1200 + open payable 300 = 1500, netWorth = 3500
        val sar = summaries[0]
        assertEquals("SAR", sar.currencyCode)
        assertEquals(5000.0, sar.assets, 0.001)
        assertEquals(1200.0, sar.creditCardLiabilities, 0.001)
        assertEquals(300.0, sar.openPayables, 0.001)
        assertEquals(1500.0, sar.liabilities, 0.001)
        assertEquals(3500.0, sar.netWorth, 0.001)

        // USD: zero accounts & zero payables, receivable = 400 (no bleed from SAR/EUR)
        val usd = summaries[1]
        assertEquals("USD", usd.currencyCode)
        assertEquals(0.0, usd.assets, 0.001)
        assertEquals(0.0, usd.liabilities, 0.001)
        assertEquals(400.0, usd.openReceivables, 0.001)
        assertEquals(0.0, usd.netWorth, 0.001)

        // EUR: investment asset 900, settled loan ignored -> liabilities 0, netWorth 900
        val eur = summaries[2]
        assertEquals("EUR", eur.currencyCode)
        assertEquals(900.0, eur.assets, 0.001)
        assertEquals(0.0, eur.liabilities, 0.001)
        assertEquals(900.0, eur.netWorth, 0.001)
    }

    @Test
    fun categoryBudgetKeyCodec_storesAndResolvesPerCurrencyLimitsIndependently() {
        val budgets = listOf(
            // Legacy un-scoped key applies ONLY to mainCurrencyCode
            CategoryBudgetEntity(categoryName = ExpenseCategory.FOOD_DINING.name, limitAmount = 120.0),
            // Scoped key for BDT
            CategoryBudgetEntity(
                categoryName = CategoryBudgetKeyCodec.encode(ExpenseCategory.FOOD_DINING, "BDT"),
                limitAmount = 8500.0
            ),
            // Scoped key for KWD overrides legacy key if both exist
            CategoryBudgetEntity(
                categoryName = CategoryBudgetKeyCodec.encode(ExpenseCategory.GROCERIES, "KWD"),
                limitAmount = 65.5
            )
        )

        // Legacy fallback works for mainCurrencyCode (KWD)
        assertEquals(
            120.0,
            CategoryBudgetKeyCodec.resolveLimit(budgets, ExpenseCategory.FOOD_DINING, "KWD", "KWD"),
            0.001
        )
        // BDT resolves its own independent limit
        assertEquals(
            8500.0,
            CategoryBudgetKeyCodec.resolveLimit(budgets, ExpenseCategory.FOOD_DINING, "BDT", "KWD"),
            0.001
        )
        // SAR has no limit and does NOT inherit KWD's legacy key
        assertEquals(
            0.0,
            CategoryBudgetKeyCodec.resolveLimit(budgets, ExpenseCategory.FOOD_DINING, "SAR", "KWD"),
            0.001
        )
        // KWD scoped Groceries limit resolves cleanly without affecting BDT
        assertEquals(
            65.5,
            CategoryBudgetKeyCodec.resolveLimit(budgets, ExpenseCategory.GROCERIES, "KWD", "KWD"),
            0.001
        )
        assertEquals(
            0.0,
            CategoryBudgetKeyCodec.resolveLimit(budgets, ExpenseCategory.GROCERIES, "BDT", "KWD"),
            0.001
        )
    }

    @Test
    fun planScreen_budgetsTab_rendersMultiCurrencyNetWorthMonthlyTargetsAndSwitchesCategoryCurrency() {
        val timeCtx = fixedTimeContext()
        val prefs = UserPrefs(
            language = AppLanguage.EN,
            mainCurrencyCode = "KWD",
            secondaryCurrencyCode = "BDT",
            monthlyBudget = 250.0,
            monthlyBudgetsByCurrency = mapOf(
                "KWD" to 250.0,
                "BDT" to 30000.0
                // SAR intentionally has 0 target to verify zero-state rendering
            )
        )
        val accounts = listOf(
            AccountEntity(
                id = 1L,
                name = "NBK Salary",
                type = AccountType.DEBIT_BANK,
                bankOrProvider = "NBK",
                balance = 1200.0,
                colorArgb = 0xFF0284C7L,
                currencyCode = "KWD"
            ),
            AccountEntity(
                id = 2L,
                name = "City Bank",
                type = AccountType.DEBIT_BANK,
                bankOrProvider = "City Bank",
                balance = 50000.0,
                colorArgb = 0xFF059669L,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 3L,
                name = "Riyadh Wallet",
                type = AccountType.CASH,
                bankOrProvider = "Cash",
                balance = 1500.0,
                colorArgb = 0xFF7C3AEDL,
                currencyCode = "SAR"
            )
        )
        val transactions = listOf(
            TransactionEntity(
                id = 100L,
                title = "Lunch",
                amount = 15.25,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.FOOD_DINING,
                accountId = 1L,
                timestamp = timeCtx.epochMillis,
                currencyCode = "KWD"
            ),
            TransactionEntity(
                id = 101L,
                title = "Bazar",
                amount = 4200.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.GROCERIES,
                accountId = 2L,
                timestamp = timeCtx.epochMillis,
                currencyCode = "BDT"
            )
        )
        val categoryBudgets = listOf(
            CategoryBudgetEntity(
                categoryName = CategoryBudgetKeyCodec.encode(ExpenseCategory.FOOD_DINING, "KWD"),
                limitAmount = 60.0
            ),
            CategoryBudgetEntity(
                categoryName = CategoryBudgetKeyCodec.encode(ExpenseCategory.GROCERIES, "BDT"),
                limitAmount = 10000.0
            )
        )

        val activeCodes = MultiCurrencyBudgetStreakCalculator.resolvePlanActiveCurrencyCodes(
            prefs = prefs,
            accounts = accounts,
            transactions = transactions,
            loans = emptyList(),
            goals = emptyList(),
            timeContext = timeCtx
        )
        val state = MainUiState(
            isPrefsLoaded = true,
            prefs = prefs,
            accounts = accounts,
            transactions = transactions,
            categoryBudgets = categoryBudgets,
            activeCurrencyCodes = activeCodes,
            currencyNetWorthSummaries = MultiCurrencyBudgetStreakCalculator.computeNetWorthSummaries(
                activeCurrencyCodes = activeCodes,
                accounts = accounts,
                loans = emptyList()
            ),
            currencyBudgetSummaries = MultiCurrencyBudgetStreakCalculator.computeBudgetSummaries(
                activeCurrencyCodes = activeCodes,
                prefs = prefs,
                monthTransactions = transactions
            ),
            categorySpentByCurrency = MultiCurrencyBudgetStreakCalculator.computeCategorySpentByCurrency(transactions),
            deviceTimeContext = timeCtx
        )

        var savedCategory: ExpenseCategory? = null
        var savedLimit: Double? = null
        var savedCurrency: String? = null

        composeRule.setContent {
            AmarHisabTheme {
                PlanScreen(
                    state = state,
                    strings = StringsProvider.english,
                    onOpenAllAccounts = {},
                    onOpenAddWizard = {},
                    onEditBudget = {},
                    onUpsertCategoryBudget = { _, _ -> },
                    onAddGoal = { _, _, _, _ -> },
                    onFundGoalFromWallet = { _, _, _ -> },
                    onDeleteGoal = {},
                    onAddLoan = { _, _, _, _, _ -> },
                    onSettleLoan = { _, _, _ -> },
                    onDeleteLoan = {},
                    onUpsertCategoryBudgetWithCurrency = { cat, lim, cur ->
                        savedCategory = cat
                        savedLimit = lim
                        savedCurrency = cur
                    }
                )
            }
        }

        // 1. Multi-Currency Net Worth card displays KWD, BDT, and SAR separately in native currency
        composeRule.onNodeWithTag("plan_net_worth_card").assertIsDisplayed()
        composeRule.onNodeWithTag("plan_net_worth_value_KWD", useUnmergedTree = true)
            .assertTextContains("KWD 1,200.000", substring = true)
        composeRule.onNodeWithTag("plan_net_worth_value_BDT", useUnmergedTree = true)
            .assertTextContains("BDT 50,000", substring = true)
        composeRule.onNodeWithTag("plan_net_worth_value_SAR", useUnmergedTree = true)
            .assertTextContains("SAR 1,500", substring = true)

        // 2. Switch to Budgets top card and verify Monthly Budget Target native rows for all 3 active currencies
        composeRule.onNodeWithTag("plan_tab_budgets").performClick()
        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("plan_monthly_budget_target_card"))
        composeRule.onNodeWithTag("plan_budget_target_KWD", useUnmergedTree = true)
            .assertTextContains("KWD 250.000", substring = true)
        composeRule.onNodeWithTag("plan_budget_spent_KWD", useUnmergedTree = true)
            .assertTextContains("KWD 15.250", substring = true)
        composeRule.onNodeWithTag("plan_budget_target_BDT", useUnmergedTree = true)
            .assertTextContains("BDT 30,000", substring = true)
        composeRule.onNodeWithTag("plan_budget_spent_BDT", useUnmergedTree = true)
            .assertTextContains("BDT 4,200", substring = true)
        composeRule.onNodeWithTag("plan_budget_target_SAR", useUnmergedTree = true)
            .assertTextContains("SAR 0", substring = true)
        composeRule.onNodeWithTag("plan_budget_spent_SAR", useUnmergedTree = true)
            .assertTextContains("SAR 0", substring = true)

        // 3. Scroll to Category-Wise Monthly Budget and verify KWD default view
        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("plan_category_budget_card_FOOD_DINING"))
        composeRule.onNodeWithTag("plan_category_budget_amount_FOOD_DINING", useUnmergedTree = true)
            .assertTextContains("KWD 15.250 / KWD 60.000", substring = true)

        // 4. Switch to BDT currency chip and verify Groceries reflects BDT spend/limit & Food shows BDT 0
        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("plan_budget_currency_chip_BDT"))
        composeRule.onNodeWithTag("plan_budget_currency_chip_BDT").performClick()

        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("plan_category_budget_card_FOOD_DINING"))
        composeRule.onNodeWithTag("plan_category_budget_amount_FOOD_DINING", useUnmergedTree = true)
            .assertTextContains("BDT 0", substring = true)

        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("plan_category_budget_card_GROCERIES"))
        composeRule.onNodeWithTag("plan_category_budget_amount_GROCERIES", useUnmergedTree = true)
            .assertTextContains("BDT 4,200 / BDT 10,000", substring = true)

        // 5. Switch to SAR currency chip and save a per-currency category limit for FOOD_DINING
        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("plan_budget_currency_chip_SAR"))
        composeRule.onNodeWithTag("plan_budget_currency_chip_SAR").performClick()

        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("plan_category_set_limit_FOOD_DINING"))
        composeRule.onNodeWithTag("plan_category_set_limit_FOOD_DINING", useUnmergedTree = true).performClick()

        composeRule.onNodeWithTag("category_budget_limit_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("category_budget_limit_input").performTextClearance()
        composeRule.onNodeWithTag("category_budget_limit_input").performTextInput("450")
        composeRule.onNodeWithTag("category_budget_save_button").performClick()

        assertEquals(ExpenseCategory.FOOD_DINING, savedCategory)
        assertEquals(450.0, savedLimit ?: -1.0, 0.001)
        assertEquals("SAR", savedCurrency)
    }

    @Test
    fun planScreen_goalsAndDuesTabs_consistentlySupportAllActiveCurrencies() {
        val timeCtx = fixedTimeContext()
        val prefs = UserPrefs(
            language = AppLanguage.EN,
            mainCurrencyCode = "KWD",
            secondaryCurrencyCode = "BDT"
        )
        val accounts = listOf(
            AccountEntity(
                id = 1L,
                name = "SAR Wallet",
                type = AccountType.CASH,
                bankOrProvider = "Cash",
                balance = 2000.0,
                colorArgb = 0xFF0284C7L,
                currencyCode = "SAR"
            )
        )
        val goals = listOf(
            SavingsGoalEntity(
                id = 10L,
                name = "Emergency KWD",
                targetAmount = 500.0,
                savedAmount = 125.0,
                colorArgb = 0xFF0284C7L,
                currencyCode = "KWD"
            ),
            SavingsGoalEntity(
                id = 11L,
                name = "Home BDT",
                targetAmount = 200000.0,
                savedAmount = 50000.0,
                colorArgb = 0xFF059669L,
                currencyCode = "BDT"
            )
        )
        val loans = listOf(
            LoanEntity(
                id = 20L,
                personName = "Saiful Islam",
                loanType = LoanType.I_OWE,
                totalAmount = 40.0,
                paidAmount = 0.0,
                currencyCode = "KWD"
            )
        )
        val activeCodes = MultiCurrencyBudgetStreakCalculator.resolvePlanActiveCurrencyCodes(
            prefs = prefs,
            accounts = accounts,
            transactions = emptyList(),
            loans = loans,
            goals = goals,
            timeContext = timeCtx
        )
        val state = MainUiState(
            isPrefsLoaded = true,
            prefs = prefs,
            accounts = accounts,
            goals = goals,
            loans = loans,
            activeCurrencyCodes = activeCodes,
            currencyNetWorthSummaries = MultiCurrencyBudgetStreakCalculator.computeNetWorthSummaries(
                activeCurrencyCodes = activeCodes,
                accounts = accounts,
                loans = loans
            ),
            deviceTimeContext = timeCtx
        )

        var createdGoalName: String? = null
        var createdGoalTarget: Double? = null
        var createdGoalCurrency: String? = null

        composeRule.setContent {
            AmarHisabTheme {
                PlanScreen(
                    state = state,
                    strings = StringsProvider.english,
                    onOpenAllAccounts = {},
                    onOpenAddWizard = {},
                    onEditBudget = {},
                    onUpsertCategoryBudget = { _, _ -> },
                    onAddGoal = { _, _, _, _ -> },
                    onFundGoalFromWallet = { _, _, _ -> },
                    onDeleteGoal = {},
                    onAddLoan = { _, _, _, _, _ -> },
                    onSettleLoan = { _, _, _ -> },
                    onDeleteLoan = {},
                    onAddGoalWithCurrency = { name, target, _, _, cur ->
                        createdGoalName = name
                        createdGoalTarget = target
                        createdGoalCurrency = cur
                    }
                )
            }
        }

        // Switch to Savings Goals sub-tab
        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("plan_tab_goals"))
        composeRule.onNodeWithTag("plan_tab_goals").performClick()

        // Verify goals display in their own native currencies
        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("plan_goal_card_10"))
        composeRule.onNodeWithTag("plan_goal_progress_10", useUnmergedTree = true)
            .assertTextContains("KWD 125.000 / KWD 500.000", substring = true)

        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("plan_goal_card_11"))
        composeRule.onNodeWithTag("plan_goal_progress_11", useUnmergedTree = true)
            .assertTextContains("BDT 50,000 / BDT 2,00,000", substring = true)

        // Create a new goal in SAR via New Goal dialog
        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("plan_add_goal_button"))
        composeRule.onNodeWithTag("plan_add_goal_button").performClick()

        composeRule.onNodeWithTag("plan_new_goal_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("plan_goal_currency_chip_SAR").performClick()
        composeRule.onNodeWithTag("plan_goal_name_input").performTextInput("Umrah Trip")
        composeRule.onNodeWithTag("plan_goal_target_input").performTextInput("3500")
        composeRule.onNodeWithTag("plan_goal_save_button").performClick()

        assertEquals("Umrah Trip", createdGoalName)
        assertEquals(3500.0, createdGoalTarget ?: -1.0, 0.001)
        assertEquals("SAR", createdGoalCurrency)

        // Switch to Dues / Loans sub-tab and verify all 3 active currencies appear in filter & summary
        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("plan_tab_loans"))
        composeRule.onNodeWithTag("plan_tab_loans").performClick()

        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("loans_currency_filter_SAR"))
        composeRule.onNodeWithTag("loans_currency_filter_KWD").assertIsDisplayed()
        composeRule.onNodeWithTag("loans_currency_filter_BDT").assertIsDisplayed()
        composeRule.onNodeWithTag("loans_currency_filter_SAR").assertIsDisplayed()

        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("loan_card_20"))
        composeRule.onNodeWithTag("loan_card_amount_20", useUnmergedTree = true)
            .assertTextContains("40.000", substring = true)
    }

    @Test
    fun roomRepository_persistsMultiCurrencyGoalsAndCategoryBudgets() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        try {
            val repo = FinanceRepository(db)
            val walletId = repo.addAccount(
                AccountEntity(
                    name = "BDT Wallet",
                    type = AccountType.DEBIT_BANK,
                    bankOrProvider = "BRAC",
                    balance = 50000.0,
                    colorArgb = 0xFF0284C7L,
                    currencyCode = "BDT"
                )
            )

            // Persist a KWD savings goal and fund it from a BDT wallet with conversionRate = 400.0 (1 KWD = 400 BDT)
            repo.addSavingsGoal(
                name = "Kuwait Reserve",
                targetAmount = 100.0,
                dueDateMillis = null,
                colorArgb = 0xFF0284C7L,
                currencyCode = "KWD"
            )
            val createdGoal = repo.goals.first().single()
            assertEquals("KWD", createdGoal.currencyCode)
            assertEquals(0.0, createdGoal.savedAmount, 0.001)

            val funded = repo.fundGoalFromWallet(
                goal = createdGoal,
                amount = 10.0, // 10 KWD -> debits 4000 BDT from wallet
                walletId = walletId,
                conversionRate = 400.0
            )
            assertTrue(funded)

            val updatedGoal = repo.goals.first().single()
            val updatedWallet = db.accountDao().getAccountById(walletId)!!
            assertEquals(10.0, updatedGoal.savedAmount, 0.001)
            assertEquals(46000.0, updatedWallet.balance, 0.001)

            // Persist independent category budgets for KWD and BDT on the same category
            repo.upsertCategoryBudget(ExpenseCategory.FOOD_DINING, 55.0, "KWD")
            repo.upsertCategoryBudget(ExpenseCategory.FOOD_DINING, 9000.0, "BDT")

            val savedBudgets = repo.categoryBudgets.first()
            assertEquals(
                55.0,
                CategoryBudgetKeyCodec.resolveLimit(savedBudgets, ExpenseCategory.FOOD_DINING, "KWD", "KWD"),
                0.001
            )
            assertEquals(
                9000.0,
                CategoryBudgetKeyCodec.resolveLimit(savedBudgets, ExpenseCategory.FOOD_DINING, "BDT", "KWD"),
                0.001
            )
        } finally {
            db.close()
        }
    }
}
