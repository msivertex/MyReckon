package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AccountEntity
import com.example.data.local.AppDatabase
import com.example.data.local.UserPrefs
import com.example.data.market.MarketSnapshot
import com.example.data.market.MarketSyncUiState
import com.example.data.model.AccountType
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.ExpenseCategory
import com.example.data.model.HomeLayoutStyle
import com.example.data.model.InvestmentMetricsCalculator
import com.example.data.model.InvestmentReturnCodec
import com.example.data.model.NetWorthSummary
import com.example.data.model.TransactionType
import com.example.data.repository.FinanceRepository
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.AddAccountWizardSheet
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.SmartTransactionModal
import com.example.ui.theme.AmarHisabTheme
import com.example.ui.viewmodel.AnalyticsSnapshot
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.SearchAiUiState
import com.example.ui.viewmodel.TtsUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class BusinessInvestmentRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: AppDatabase
    private lateinit var repo: FinanceRepository

    @Before
    fun setupDb() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        repo = FinanceRepository(db)
    }

    @After
    fun tearDownDb() {
        db.close()
    }

    @Test
    fun `add account wizard creates business investment card with preset and custom sector`() {
        var savedAccount: AccountEntity? = null

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                AddAccountWizardSheet(
                    language = AppLanguage.BN,
                    strings = StringsProvider.bangla,
                    defaultCurrencyCode = "BDT",
                    secondaryCurrencyCode = "KWD",
                    onDismiss = {},
                    onSaveAccount = { savedAccount = it }
                )
            }
        }

        // Select Business / Investment type
        composeRule.onNodeWithTag("wizard_type_INVESTMENT")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        // Verify live Investment Business visual card preview renders
        composeRule.onNodeWithTag("wizard_live_card_preview")
            .performScrollTo()
            .assertIsDisplayed()

        // Verify preset sector chips and custom sector option appear
        composeRule.onNodeWithTag("wizard_sector_ecommerce").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wizard_sector_custom").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Enter custom business sector
        composeRule.onNodeWithTag("wizard_custom_sector_input")
            .performScrollTo()
            .performTextInput("পোল্ট্রি ও ডেইরি")

        // Enter Business / Venture Name
        composeRule.onNodeWithTag("wizard_name_input")
            .performScrollTo()
            .performTextClearance()
        composeRule.onNodeWithTag("wizard_name_input")
            .performTextInput("নুর ডেইরি ফার্ম")

        // Enter optional Reference / Note
        composeRule.onNodeWithTag("wizard_investment_note_input")
            .performScrollTo()
            .performTextInput("পার্টনারশিপ ৫০%")

        // Enter Initial Invested Capital
        composeRule.onNodeWithTag("wizard_balance_input")
            .performScrollTo()
            .performTextClearance()
        composeRule.onNodeWithTag("wizard_balance_input")
            .performTextInput("250000")

        // Save card
        composeRule.onNodeWithTag("wizard_save_account_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        val saved = savedAccount
        assertNotNull("Investment account should be saved", saved)
        assertEquals(AccountType.INVESTMENT, saved!!.type)
        assertEquals("নুর ডেইরি ফার্ম", saved.name)
        assertEquals("পোল্ট্রি ও ডেইরি", saved.bankOrProvider)
        assertEquals("পার্টনারশিপ ৫০%", saved.accountSubtype)
        assertEquals(250000.0, saved.balance, 0.001)
        assertEquals("BDT", saved.currencyCode)
    }

    @Test
    fun `capital allocation return profit and business expense follow exact accounting rules`() = runBlocking {
        val market = MarketSnapshot.defaultReference()

        // Create Liquid Bank (BDT) and Business Investment (BDT)
        val bankId = repo.addAccount(
            AccountEntity(
                name = "BRAC Bank",
                type = AccountType.DEBIT_BANK,
                balance = 100_000.0,
                bankOrProvider = "BRAC Bank",
                colorArgb = 0xFF0284C7L,
                currencyCode = "BDT"
            )
        )
        val invId = repo.addAccount(
            AccountEntity(
                name = "Dhaka Online Shop",
                type = AccountType.INVESTMENT,
                balance = 200_000.0,
                bankOrProvider = "ই-কমার্স / অনলাইন শপ",
                accountSubtype = "Owner 100%",
                colorArgb = 0xFF10B981L,
                currencyCode = "BDT"
            )
        )

        // 1. Capital Allocation (TRANSFER: Liquid Bank -> Investment)
        repo.transferFunds(
            fromAccountId = bankId,
            toAccountId = invId,
            amount = 50_000.0,
            note = "New stock capital"
        )
        var accounts = repo.accounts.first()
        var bank = accounts.first { it.id == bankId }
        var inv = accounts.first { it.id == invId }
        assertEquals(50_000.0, bank.balance, 0.001)
        assertEquals(250_000.0, inv.balance, 0.001)

        // 2. Capital Return (TRANSFER: Investment -> Liquid Bank)
        repo.transferFunds(
            fromAccountId = invId,
            toAccountId = bankId,
            amount = 20_000.0,
            note = "Capital withdrawal"
        )
        accounts = repo.accounts.first()
        bank = accounts.first { it.id == bankId }
        inv = accounts.first { it.id == invId }
        assertEquals(70_000.0, bank.balance, 0.001)
        assertEquals(230_000.0, inv.balance, 0.001)

        // 3. Investment Profit / Return (INCOME credited to Liquid Bank; principal capital unchanged!)
        val encodedProfitNote = InvestmentReturnCodec.encode("May dividend", inv)
        repo.addTransaction(
            title = "ব্যবসায়িক লাভ / বিনিয়োগ রিটার্ন",
            amount = 18_500.0,
            type = TransactionType.INCOME,
            category = ExpenseCategory.SALARY_INCOME,
            accountId = bankId,
            subcategory = "মাসিক লভ্যাংশ",
            note = encodedProfitNote
        )
        accounts = repo.accounts.first()
        bank = accounts.first { it.id == bankId }
        inv = accounts.first { it.id == invId }
        assertEquals(88_500.0, bank.balance, 0.001)
        assertEquals(230_000.0, inv.balance, 0.001) // Principal untouched!

        // 4. Expense directly from Business Investment card deducts capital & logs Expense
        repo.addTransaction(
            title = "Facebook Ad Boost",
            amount = 5_000.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.SHOPPING,
            accountId = invId,
            note = "Ad spend"
        )
        accounts = repo.accounts.first()
        inv = accounts.first { it.id == invId }
        assertEquals(225_000.0, inv.balance, 0.001)

        // Verify metrics & accounting separation
        val txs = repo.transactions.first()
        val accountsById = accounts.associateBy { it.id }

        // Capital transfers excluded from daily expenses
        val totalExpense = txs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        assertEquals(5_000.0, totalExpense, 0.001)

        // Business profit counts as income & tracks earned profit per investment account
        val totalIncome = txs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        assertEquals(18_500.0, totalIncome, 0.001)
        val profitMap = InvestmentMetricsCalculator.earnedProfitByAccountId(accounts, txs, market)
        assertEquals(18_500.0, profitMap[invId] ?: 0.0, 0.001)
        assertEquals(50_000.0, InvestmentMetricsCalculator.capitalAllocatedInMain(txs, accountsById, "BDT", market), 0.001)
        assertEquals("May dividend", InvestmentReturnCodec.stripTag(encodedProfitNote))
        assertEquals(invId, InvestmentReturnCodec.parseRef(encodedProfitNote)?.accountId)
    }

    @Test
    fun `smart transaction modal supports business profit source selector and business expense hint`() {
        val bank = AccountEntity(
            id = 1L,
            name = "City Bank",
            type = AccountType.DEBIT_BANK,
            balance = 40_000.0,
            bankOrProvider = "City Bank",
            colorArgb = 0xFF0284C7L,
            currencyCode = "BDT"
        )
        val inv = AccountEntity(
            id = 2L,
            name = "Agro Venture",
            type = AccountType.INVESTMENT,
            balance = 150_000.0,
            bankOrProvider = "কৃষি ও খামার",
            colorArgb = 0xFF10B981L,
            currencyCode = "BDT"
        )

        var savedType: TransactionType? = null
        var savedAccountId: Long? = null
        var savedNote: String? = null

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                SmartTransactionModal(
                    accounts = listOf(bank, inv),
                    initialMode = TransactionType.INCOME,
                    defaultAccountId = bank.id,
                    autoOpenKeypad = false,
                    enableSubcategories = true,
                    hapticEnabled = false,
                    language = AppLanguage.BN,
                    strings = StringsProvider.bangla,
                    onDismiss = {},
                    onSaveExpenseOrIncome = { _, _, type, _, _, accId, note, _ ->
                        savedType = type
                        savedAccountId = accId
                        savedNote = note
                    },
                    onExecuteTransfer = { _, _, _, _, _ -> }
                )
            }
        }

        // Verify built-in Business Profit / Investment Return category exists
        assertTrue(BuiltInCategoriesCatalog.all.any { it.id == InvestmentReturnCodec.INVESTMENT_RETURN_CATEGORY_ID })

        // Enter amount 12000 via manual amount input (autoOpenKeypad = false)
        composeRule.onNodeWithTag("calc_manual_amount_input")
            .performScrollTo()
            .performTextInput("12000")

        // Select Business Profit / Investment Return category chip
        composeRule.onNodeWithText("ব্যবসায়িক লাভ / বিনিয়োগ রিটার্ন", substring = true)
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        // Source Investment selector and profit hint should appear
        composeRule.onNodeWithTag("tx_investment_profit_hint").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("tx_investment_source_selector").performScrollTo().assertIsDisplayed()

        // Also check Expense mode business card hint before switching back to Income to save
        composeRule.onNodeWithTag("tx_mode_EXPENSE").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_select_account_${inv.id}").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_business_expense_hint").performScrollTo().assertIsDisplayed()

        // Switch to Transfer mode and check investment transfer hint
        composeRule.onNodeWithTag("tx_mode_TRANSFER").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_from_account_${bank.id}").performScrollTo().performClick()
        composeRule.onNodeWithTag("tx_to_account_${inv.id}").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("transfer_investment_rule_hint").performScrollTo().assertIsDisplayed()

        // Switch back to Income mode and save Business Profit transaction
        composeRule.onNodeWithTag("tx_mode_INCOME").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ব্যবসায়িক লাভ / বিনিয়োগ রিটার্ন", substring = true)
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_source_investment_${inv.id}").performScrollTo().performClick()
        composeRule.onNodeWithTag("tx_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(TransactionType.INCOME, savedType)
        assertEquals(bank.id, savedAccountId)
        assertNotNull(savedNote)
        assertEquals(inv.id, InvestmentReturnCodec.parseRef(savedNote!!)?.accountId)
    }

    @Test
    fun `home balance card keeps liquid balance clean and includes multi currency investment capital in net worth`() {
        val market = MarketSnapshot.defaultReference()
        val accounts = listOf(
            AccountEntity(
                id = 1L,
                name = "BRAC Bank",
                type = AccountType.DEBIT_BANK,
                balance = 100_000.0,
                bankOrProvider = "BRAC Bank",
                colorArgb = 0xFF0284C7L,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 2L,
                name = "KFH Liquid",
                type = AccountType.DEBIT_BANK,
                balance = 50.0,
                bankOrProvider = "Kuwait Finance House",
                colorArgb = 0xFF059669L,
                currencyCode = "KWD"
            ),
            AccountEntity(
                id = 3L,
                name = "Riyadh Trading Co",
                type = AccountType.INVESTMENT,
                balance = 10_000.0,
                bankOrProvider = "ট্রেডিং",
                accountSubtype = "SAR Capital",
                colorArgb = 0xFFF59E0BL,
                currencyCode = "SAR"
            )
        )

        val investedInBdt = InvestmentMetricsCalculator.totalInvestedCapitalInMain(accounts, "BDT", market)
        val liquidInBdt = 100_000.0 + market.convertCurrencyCode(50.0, "KWD", "BDT")
        val totalAssetsInBdt = liquidInBdt + investedInBdt
        assertTrue("Invested SAR capital should convert positively into BDT", investedInBdt > 100_000.0)

        val state = MainUiState(
            isPrefsLoaded = true,
            prefs = UserPrefs(
                language = AppLanguage.BN,
                mainCurrencyCode = "BDT",
                secondaryCurrencyCode = "KWD",
                homeLayoutStyle = HomeLayoutStyle.BALANCE_CARD
            ),
            accounts = accounts,
            totalLiquidBalance = liquidInBdt,
            liquidBalancesByCurrency = mapOf("BDT" to 100_000.0, "KWD" to 50.0),
            totalInvestedCapital = investedInBdt,
            investedBalancesByCurrency = mapOf("SAR" to 10_000.0),
            investmentProfitByAccountId = mapOf(3L to 1_250.0),
            totalInvestmentProfit = market.convertCurrencyCode(1_250.0, "SAR", "BDT"),
            netWorth = NetWorthSummary(totalAssets = totalAssetsInBdt, totalLiabilities = 0.0),
            analytics = AnalyticsSnapshot(
                periodLabel = "নভেম্বর ২০২৬",
                totalIncome = 40_000.0,
                totalExpense = 12_000.0,
                netFlow = 28_000.0,
                investmentProfitInPeriod = 40_000.0,
                totalInvestedCapital = investedInBdt,
                cumulativeInvestmentProfit = 40_000.0
            )
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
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
                    onSeeAllActivity = {},
                    marketSyncState = MarketSyncUiState(snapshot = market)
                )
            }
        }

        val insideHero = hasAnyAncestor(hasTestTag("hero_balance_card"))
        composeRule.onNodeWithTag("hero_balance_card").assertIsDisplayed()
        // Liquid balance strictly excludes SAR Investment card
        composeRule.onNodeWithTag("hero_balance_currency_BDT", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("hero_balance_currency_KWD", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("hero_balance_currency_SAR", useUnmergedTree = true).assertDoesNotExist()
        // Invested capital block is removed from Home balance card while Net Worth remains accurate
        composeRule.onNodeWithTag("hero_invested_capital_row", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNode(insideHero and hasText("বিনিয়োগকৃত মূলধন", substring = true), useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNode(insideHero and hasText("KWD KWD", substring = true), useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNode(insideHero and hasText("≈", substring = true), useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNode(insideHero and hasText("🇰🇼", substring = true), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `accounts screen renders invested capital strictly in own currency without duplicate codes`() {
        val market = MarketSnapshot.defaultReference()
        val kwdInvestment = AccountEntity(
            id = 9L,
            name = "Kuwait Logistics",
            type = AccountType.INVESTMENT,
            balance = 500.0,
            bankOrProvider = "ট্রেডিং",
            colorArgb = 0xFF6366F1L,
            currencyCode = "KWD"
        )
        val bdtBank = AccountEntity(
            id = 8L,
            name = "Sonali Bank",
            type = AccountType.DEBIT_BANK,
            balance = 100_000.0,
            bankOrProvider = "Sonali Bank",
            colorArgb = 0xFF0284C7L,
            currencyCode = "BDT"
        )
        val totalAssetsInBdt = 100_000.0 + market.convertCurrencyCode(500.0, "KWD", "BDT")

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                AccountsScreen(
                    accounts = listOf(kwdInvestment, bdtBank),
                    netWorth = NetWorthSummary(totalAssets = totalAssetsInBdt, totalLiabilities = 0.0),
                    language = AppLanguage.BN,
                    strings = StringsProvider.bangla,
                    onBack = {},
                    onOpenAddWizard = {},
                    onDeleteAccount = {},
                    mainCurrencyCode = "BDT",
                    secondaryCurrencyCode = "KWD",
                    marketSnapshot = market,
                    investmentProfitByAccountId = mapOf(9L to 45.0),
                    totalInvestedCapital = market.convertCurrencyCode(500.0, "KWD", "BDT"),
                    investedBalancesByCurrency = mapOf("KWD" to 500.0)
                )
            }
        }

        val insideInvestedChip = hasAnyAncestor(hasTestTag("accounts_invested_capital_chip"))
        composeRule.onNodeWithTag("accounts_invested_capital_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("accounts_invested_capital_KWD", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("accounts_invested_capital_BDT", useUnmergedTree = true).assertDoesNotExist()
        // Own currency KWD only, single KWD code (never "KWD KWD")
        composeRule.onNode(insideInvestedChip and hasText("KWD ৫০০.০০০"), useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNode(insideInvestedChip and hasText("KWD KWD", substring = true), useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNode(insideInvestedChip and hasText("BDT", substring = true), useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("investment_visual_card_9").assertIsDisplayed()
        composeRule.onNodeWithTag("investment_profit_badge_9", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Kuwait Logistics").assertIsDisplayed()
    }

    @Test
    fun `insights screen matches business profit currency strictly to KWD investment without BDT or duplicate codes`() {
        val market = MarketSnapshot.defaultReference()
        val kwdInvestment = AccountEntity(
            id = 9L,
            name = "Kuwait Logistics",
            type = AccountType.INVESTMENT,
            balance = 250.0,
            bankOrProvider = "ট্রেডিং",
            colorArgb = 0xFF6366F1L,
            currencyCode = "KWD"
        )
        val investedInMain = market.convertCurrencyCode(250.0, "KWD", "BDT")
        val profitInMain = market.convertCurrencyCode(45.5, "KWD", "BDT")
        val state = MainUiState(
            isPrefsLoaded = true,
            prefs = UserPrefs(language = AppLanguage.BN, mainCurrencyCode = "BDT", secondaryCurrencyCode = "KWD"),
            accounts = listOf(kwdInvestment),
            totalInvestedCapital = investedInMain,
            investedBalancesByCurrency = mapOf("KWD" to 250.0),
            investmentProfitByAccountId = mapOf(9L to 45.5),
            analytics = AnalyticsSnapshot(
                periodLabel = "নভেম্বর ২০২৬",
                totalIncome = profitInMain,
                totalExpense = 5_000.0,
                netFlow = (profitInMain - 5_000.0).coerceAtLeast(0.0),
                investmentProfitInPeriod = profitInMain,
                investmentProfitByCurrencyInPeriod = mapOf("KWD" to 45.5),
                totalInvestedCapital = investedInMain,
                cumulativeInvestmentProfit = profitInMain,
                cumulativeInvestmentProfitByCurrency = mapOf("KWD" to 45.5)
            )
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                InsightsScreen(
                    state = state,
                    ttsState = TtsUiState.Idle,
                    searchAiState = SearchAiUiState.Idle,
                    strings = StringsProvider.bangla,
                    onSelectFilter = {},
                    onShiftMonth = {},
                    onPlayBriefingTts = {},
                    onStopTts = {},
                    onSearchMarket = {},
                    marketSyncState = MarketSyncUiState(snapshot = market)
                )
            }
        }

        val insideOverviewCard = hasAnyAncestor(hasTestTag("insights_investment_overview_card"))
        composeRule.onNodeWithTag("insights_list")
            .performScrollToNode(hasTestTag("insights_investment_overview_card"))
        composeRule.onNodeWithTag("insights_investment_overview_card").assertIsDisplayed()
        // KWD investment stays strictly KWD ২৫০.০০০ and profit stays strictly KWD ৪৫.৫০০
        composeRule.onNode(
            hasTestTag("insights_invested_capital_primary") and hasText("KWD ২৫০.০০০"),
            useUnmergedTree = true
        ).assertIsDisplayed()
        composeRule.onNode(
            hasTestTag("insights_investment_profit_primary") and hasText("KWD ৪৫.৫০০"),
            useUnmergedTree = true
        ).assertIsDisplayed()
        composeRule.onNode(
            hasTestTag("insights_investment_cumulative_profit") and hasText("KWD ৪৫.৫০০", substring = true),
            useUnmergedTree = true
        ).assertIsDisplayed()
        // Zero duplicate "KWD KWD" and zero unmatched "BDT" anywhere inside the investment overview card
        composeRule.onNode(insideOverviewCard and hasText("KWD KWD", substring = true), useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNode(insideOverviewCard and hasText("BDT", substring = true), useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("insights_invested_capital_BDT", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("insights_investment_profit_BDT", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `insights screen hides unrelated KWD secondary currency under business profit when investment is BDT only`() {
        val market = MarketSnapshot.defaultReference()
        val bdtInvestment = AccountEntity(
            id = 11L,
            name = "Dhaka Mart",
            type = AccountType.INVESTMENT,
            balance = 200_000.0,
            bankOrProvider = "খুচরা ব্যবসা",
            colorArgb = 0xFF10B981L,
            currencyCode = "BDT"
        )
        val state = MainUiState(
            isPrefsLoaded = true,
            prefs = UserPrefs(language = AppLanguage.BN, mainCurrencyCode = "BDT", secondaryCurrencyCode = "KWD"),
            accounts = listOf(bdtInvestment),
            totalInvestedCapital = 200_000.0,
            investedBalancesByCurrency = mapOf("BDT" to 200_000.0),
            analytics = AnalyticsSnapshot(
                periodLabel = "নভেম্বর ২০২৬",
                totalIncome = 0.0,
                totalExpense = 0.0,
                netFlow = 0.0,
                investmentProfitInPeriod = 0.0,
                investmentProfitByCurrencyInPeriod = emptyMap(),
                totalInvestedCapital = 200_000.0,
                cumulativeInvestmentProfit = 0.0,
                cumulativeInvestmentProfitByCurrency = emptyMap()
            )
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                InsightsScreen(
                    state = state,
                    ttsState = TtsUiState.Idle,
                    searchAiState = SearchAiUiState.Idle,
                    strings = StringsProvider.bangla,
                    onSelectFilter = {},
                    onShiftMonth = {},
                    onPlayBriefingTts = {},
                    onStopTts = {},
                    onSearchMarket = {},
                    marketSyncState = MarketSyncUiState(snapshot = market)
                )
            }
        }

        val insideOverviewCard = hasAnyAncestor(hasTestTag("insights_investment_overview_card"))
        composeRule.onNodeWithTag("insights_list")
            .performScrollToNode(hasTestTag("insights_investment_overview_card"))
        composeRule.onNodeWithTag("insights_investment_overview_card").assertIsDisplayed()
        // Both capital and profit strictly show BDT only
        composeRule.onNode(
            hasTestTag("insights_invested_capital_primary") and hasText("BDT ২,০০,০০০"),
            useUnmergedTree = true
        ).assertIsDisplayed()
        composeRule.onNode(
            hasTestTag("insights_investment_profit_primary") and hasText("BDT ০"),
            useUnmergedTree = true
        ).assertIsDisplayed()
        // No unrelated secondary currency like "KWD ০.০০০" anywhere inside the card
        composeRule.onNode(insideOverviewCard and hasText("KWD", substring = true), useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("insights_investment_profit_KWD", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `insights screen and calculator align multi currency investment profits strictly by investment currency`() = runBlocking {
        val market = MarketSnapshot.defaultReference()
        val bankBdtId = repo.addAccount(
            AccountEntity(
                name = "BRAC Bank",
                type = AccountType.DEBIT_BANK,
                balance = 50_000.0,
                bankOrProvider = "BRAC Bank",
                colorArgb = 0xFF0284C7L,
                currencyCode = "BDT"
            )
        )
        val bankKwdId = repo.addAccount(
            AccountEntity(
                name = "NBK Liquid",
                type = AccountType.DEBIT_BANK,
                balance = 100.0,
                bankOrProvider = "NBK",
                colorArgb = 0xFF0EA5E9L,
                currencyCode = "KWD"
            )
        )
        val invBdtId = repo.addAccount(
            AccountEntity(
                name = "Dhaka Mart",
                type = AccountType.INVESTMENT,
                balance = 150_000.0,
                bankOrProvider = "খুচরা ব্যবসা",
                colorArgb = 0xFF10B981L,
                currencyCode = "BDT"
            )
        )
        val invKwdId = repo.addAccount(
            AccountEntity(
                name = "Kuwait Logistics",
                type = AccountType.INVESTMENT,
                balance = 300.0,
                bankOrProvider = "ট্রেডিং",
                colorArgb = 0xFF6366F1L,
                currencyCode = "KWD"
            )
        )
        val accounts = repo.accounts.first()
        val invBdt = accounts.first { it.id == invBdtId }
        val invKwd = accounts.first { it.id == invKwdId }

        repo.addTransaction(
            title = "ব্যবসায়িক লাভ / বিনিয়োগ রিটার্ন",
            amount = 12_500.0,
            type = TransactionType.INCOME,
            category = ExpenseCategory.SALARY_INCOME,
            accountId = bankBdtId,
            subcategory = "মাসিক লভ্যাংশ",
            note = InvestmentReturnCodec.encode("BDT profit", invBdt)
        )
        repo.addTransaction(
            title = "ব্যবসায়িক লাভ / বিনিয়োগ রিটার্ন",
            amount = 28.75,
            type = TransactionType.INCOME,
            category = ExpenseCategory.SALARY_INCOME,
            accountId = bankKwdId,
            subcategory = "মাসিক লভ্যাংশ",
            note = InvestmentReturnCodec.encode("KWD profit", invKwd)
        )

        val txs = repo.transactions.first()
        val profitByCurrency = InvestmentMetricsCalculator.investmentProfitByCurrency(accounts, txs, market)
        assertEquals(2, profitByCurrency.size)
        assertEquals(12_500.0, profitByCurrency["BDT"] ?: 0.0, 0.001)
        assertEquals(28.75, profitByCurrency["KWD"] ?: 0.0, 0.001)

        val investedInMain = InvestmentMetricsCalculator.totalInvestedCapitalInMain(accounts, "BDT", market)
        val profitInMain = InvestmentMetricsCalculator.totalInvestmentProfitInMain(txs, "BDT", market)
        val state = MainUiState(
            isPrefsLoaded = true,
            prefs = UserPrefs(language = AppLanguage.BN, mainCurrencyCode = "BDT", secondaryCurrencyCode = "SAR"),
            accounts = accounts,
            totalInvestedCapital = investedInMain,
            investedBalancesByCurrency = InvestmentMetricsCalculator.investedBalancesByCurrency(accounts),
            analytics = AnalyticsSnapshot(
                periodLabel = "নভেম্বর ২০২৬",
                investmentProfitInPeriod = profitInMain,
                investmentProfitByCurrencyInPeriod = profitByCurrency,
                totalInvestedCapital = investedInMain,
                cumulativeInvestmentProfit = profitInMain,
                cumulativeInvestmentProfitByCurrency = profitByCurrency
            )
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                InsightsScreen(
                    state = state,
                    ttsState = TtsUiState.Idle,
                    searchAiState = SearchAiUiState.Idle,
                    strings = StringsProvider.bangla,
                    onSelectFilter = {},
                    onShiftMonth = {},
                    onPlayBriefingTts = {},
                    onStopTts = {},
                    onSearchMarket = {},
                    marketSyncState = MarketSyncUiState(snapshot = market)
                )
            }
        }

        val insideOverviewCard = hasAnyAncestor(hasTestTag("insights_investment_overview_card"))
        composeRule.onNodeWithTag("insights_list")
            .performScrollToNode(hasTestTag("insights_investment_overview_card"))
        composeRule.onNode(
            hasTestTag("insights_invested_capital_primary") and hasText("BDT ১,৫০,০০০"),
            useUnmergedTree = true
        ).assertIsDisplayed()
        composeRule.onNode(
            hasTestTag("insights_invested_capital_KWD") and hasText("KWD ৩০০.০০০"),
            useUnmergedTree = true
        ).assertIsDisplayed()
        composeRule.onNode(
            hasTestTag("insights_investment_profit_primary") and hasText("BDT ১২,৫০০"),
            useUnmergedTree = true
        ).assertIsDisplayed()
        composeRule.onNode(
            hasTestTag("insights_investment_profit_KWD") and hasText("KWD ২৮.৭৫০"),
            useUnmergedTree = true
        ).assertIsDisplayed()
        // Unrelated secondary currency SAR must NOT appear in the investment overview card
        composeRule.onNode(insideOverviewCard and hasText("SAR", substring = true), useUnmergedTree = true).assertDoesNotExist()
    }
}
