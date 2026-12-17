package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.example.data.local.AccountEntity
import com.example.data.local.UserPrefs
import com.example.data.model.AccountNameResolver
import com.example.data.model.AccountType
import com.example.data.model.AppCountry
import com.example.data.model.BankSubtype
import com.example.data.model.CardPatternTheme
import com.example.data.model.CountryBankingSubtypes
import com.example.data.model.HomeLayoutStyle
import com.example.data.model.MfsSubtype
import com.example.data.model.NetWorthSummary
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.components.AccountVisualCard
import com.example.ui.components.CurrencyAmountTypography
import com.example.ui.components.LocalBalancesHidden
import com.example.ui.components.MASKED_BALANCE_TEXT
import com.example.ui.components.StandardCardMetrics
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.AddAccountWizardSheet
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.theme.AmarHisabTheme
import com.example.ui.viewmodel.MainUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CardLayoutPrivacyAndPatternsRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeCardCounterCountsOnlyBankCreditAndMfsExcludingCashAndInvestment() {
        val accounts = listOf(
            AccountEntity(
                id = 1L,
                name = "হাতে নগদ",
                type = AccountType.CASH,
                balance = 12000.0,
                bankOrProvider = "নগদ টাকা",
                colorArgb = 0xFF10B981L,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 2L,
                name = "City Bank Salary",
                type = AccountType.DEBIT_BANK,
                balance = 85000.0,
                bankOrProvider = "City Bank",
                accountSubtype = "Salary",
                cardNetwork = "VISA",
                accountNumberLast4 = "4829",
                colorArgb = 0xFF2563EBL,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 3L,
                name = "bKash Personal",
                type = AccountType.MFS,
                balance = 15500.0,
                bankOrProvider = "bKash",
                accountSubtype = "Personal",
                accountNumberLast4 = "01711-223344",
                colorArgb = 0xFFE2136EL,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 4L,
                name = "EBL Credit",
                type = AccountType.CREDIT_CARD,
                balance = 10000.0,
                creditLimit = 100000.0,
                bankOrProvider = "EBL",
                cardNetwork = "Mastercard",
                accountNumberLast4 = "9012",
                colorArgb = 0xFF1E3A8AL,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 5L,
                name = "Textile Venture",
                type = AccountType.INVESTMENT,
                balance = 250000.0,
                bankOrProvider = "Garments",
                colorArgb = 0xFF0F766EL,
                currencyCode = "BDT"
            )
        )

        val state = MainUiState(
            accounts = accounts,
            totalLiquidBalance = 112500.0,
            prefs = UserPrefs(language = AppLanguage.BN, mainCurrencyCode = "BDT")
        )

        composeRule.setContent {
            AmarHisabTheme(isBangla = true) {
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
        composeRule.waitForIdle()

        // Only Bank (1) + MFS (1) + Credit Card (1) = 3 cards ("৩টি কার্ড"), strictly excluding Cash & Investment
        composeRule.onNodeWithTag("more_wallets_badge")
            .assertIsDisplayed()
            .assertTextContains("৩টি কার্ড", substring = true)

        // All accounts CTA stays clean without extra layout toggle buttons
        composeRule.onNodeWithTag("all_accounts_button", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun privacyEyeToggleMasksAndRestoresHomeBalancesAndCardNumbers() {
        val accounts = listOf(
            AccountEntity(
                id = 10L,
                name = "City Bank Visa",
                type = AccountType.DEBIT_BANK,
                balance = 54321.0,
                bankOrProvider = "City Bank",
                accountSubtype = "Salary",
                cardNetwork = "VISA",
                accountNumberLast4 = "4829",
                colorArgb = 0xFF2563EBL,
                currencyCode = "BDT"
            )
        )
        val state = MainUiState(
            accounts = accounts,
            totalLiquidBalance = 54321.0,
            prefs = UserPrefs(language = AppLanguage.EN, mainCurrencyCode = "BDT", hideBalances = false)
        )

        composeRule.setContent {
            AmarHisabTheme(isBangla = false) {
                HomeDashboardScreen(
                    state = state,
                    strings = StringsProvider.english,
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
        composeRule.waitForIdle()

        // Initially visible: no masked dots
        composeRule.onAllNodesWithText(MASKED_BALANCE_TEXT, substring = true, useUnmergedTree = true)
            .assertCountEquals(0)

        // First tap hides balances & card numbers globally
        composeRule.onNodeWithTag("privacy_eye_toggle", useUnmergedTree = true)
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertTrue(
            composeRule.onAllNodesWithText(MASKED_BALANCE_TEXT, substring = true, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        )

        // Second tap restores readable balances cleanly
        composeRule.onNodeWithTag("privacy_eye_toggle", useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText(MASKED_BALANCE_TEXT, substring = true, useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun standardizedBankAndMfsCardsRenderFlagIsoSubtypeBadgeAndBrandLogos() {
        val bankAccount = AccountEntity(
            id = 20L,
            name = "NBK Kuwait",
            type = AccountType.DEBIT_BANK,
            balance = 420.5,
            bankOrProvider = "NBK",
            accountSubtype = "Islamic / Mudarabah",
            cardNetwork = "VISA",
            accountNumberLast4 = "8891",
            colorArgb = 0xFF1D4ED8L,
            currencyCode = "KWD",
            cardPattern = CardPatternTheme.CLASSIC_GUILLOCHE.id
        )
        val mfsAccount = AccountEntity(
            id = 21L,
            name = "bKash Agent",
            type = AccountType.MFS,
            balance = 18900.0,
            bankOrProvider = "bKash",
            accountSubtype = "Agent",
            accountNumberLast4 = "01711-998877",
            colorArgb = 0xFFE2136EL,
            currencyCode = "BDT",
            cardPattern = CardPatternTheme.MODERN_ABSTRACT_WAVES.id
        )
        val strings = StringsProvider.english

        composeRule.setContent {
            AmarHisabTheme(isBangla = false) {
                CompositionLocalProvider(LocalBalancesHidden provides false) {
                    Column {
                        AccountVisualCard(
                            account = bankAccount,
                            language = AppLanguage.EN,
                            strings = strings,
                            compact = true
                        )
                        AccountVisualCard(
                            account = mfsAccount,
                            language = AppLanguage.EN,
                            strings = strings,
                            compact = true
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        // Top-right country flag badges only (no ISO currency codes in the top-right slot)
        composeRule.onNodeWithText("🇰🇼", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("🇧🇩", useUnmergedTree = true).assertIsDisplayed()

        // Bank card bottom-right VISA logo & MFS card mid-left Agent badge + bottom-right bKash logo
        composeRule.onNodeWithTag("card_network_logo_visa", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("mfs_subtype_card_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Agent", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("card_brand_logo_bkash", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun countryAwareBankAndMfsSubtypesAndPatternThemesResolveProperly() {
        val bdCountry = AppCountry.fromCode("BD")
        val kwCountry = AppCountry.fromCode("KW")
        val bdBankOptions = CountryBankingSubtypes.optionsForCountry(bdCountry)
        val kwBankOptions = CountryBankingSubtypes.optionsForCountry(kwCountry)

        assertTrue(
            bdBankOptions.containsAll(
                listOf(
                    BankSubtype.SALARY,
                    BankSubtype.SAVINGS,
                    BankSubtype.CURRENT,
                    BankSubtype.DPS,
                    BankSubtype.FDR,
                    BankSubtype.ISLAMIC,
                    BankSubtype.FOREIGN_CURRENCY
                )
            )
        )
        assertTrue(BankSubtype.ISLAMIC in kwBankOptions)
        assertTrue(CountryBankingSubtypes.localizedLabel(BankSubtype.ISLAMIC, AppLanguage.EN, kwCountry).contains("Wakala"))

        val bdMfsOptions = MfsSubtype.optionsForCountry(bdCountry)
        assertTrue(
            bdMfsOptions.containsAll(
                listOf(
                    MfsSubtype.PERSONAL,
                    MfsSubtype.AGENT,
                    MfsSubtype.MERCHANT,
                    MfsSubtype.SAVINGS_DPS,
                    MfsSubtype.ISLAMIC_SHARIAH
                )
            )
        )

        val mfsMerchantAccount = AccountEntity(
            name = "bKash",
            type = AccountType.MFS,
            balance = 5000.0,
            bankOrProvider = "bKash",
            accountSubtype = "Merchant",
            colorArgb = 0xFFE2136EL
        )
        assertEquals("মার্চেন্ট", AccountNameResolver.resolveAccountSubtype(mfsMerchantAccount, AppLanguage.BN))
        assertEquals("Merchant", AccountNameResolver.resolveAccountSubtype(mfsMerchantAccount, AppLanguage.EN))

        // All 15 serialized card patterns exist in strict order (01 to 15) and round-trip cleanly
        val expectedOrderedLabels = listOf(
            "01. Faceted Low-Poly Mesh",
            "02. Diagonal Light Rays",
            "03. Classic Guilloche",
            "04. Abstract Waves",
            "05. Geometric Poly",
            "06. Minimal Matte",
            "07. Tech Grid",
            "08. Concentric Wave Arcs",
            "09. Turquoise Wave Mesh",
            "10. Frosted Glass Layers",
            "11. Topographic Contour Waves",
            "12. Prism Light Beams",
            "13. Aurora Mesh Gradient",
            "14. Dot-Matrix Grid",
            "15. Brushed Metallic Sheen"
        )
        assertEquals(15, CardPatternTheme.entries.size)
        assertEquals(
            expectedOrderedLabels,
            CardPatternTheme.entries.map { it.numberedLabel(AppLanguage.EN) }
        )
        CardPatternTheme.entries.forEachIndexed { idx, pattern ->
            assertEquals(idx + 1, pattern.serialNumber)
            assertEquals(pattern, CardPatternTheme.fromStored(pattern.id, AccountType.DEBIT_BANK))
            assertEquals(pattern, CardPatternTheme.fromStored(pattern.serialCode, AccountType.DEBIT_BANK))
        }

        // Strict preservation of currency-code vs. numeric amount typography scaling ratio
        assertEquals(1.0f, CurrencyAmountTypography.numericScaleFor(AppLanguage.EN), 0.0001f)
        assertEquals(1.13f, CurrencyAmountTypography.numericScaleFor(AppLanguage.BN), 0.0001f)
    }

    @Test
    fun wizardSelectsCardPatternAndPersistsOnSavedAccount() {
        var savedAccount: AccountEntity? = null

        composeRule.setContent {
            AmarHisabTheme(isBangla = false) {
                AddAccountWizardSheet(
                    language = AppLanguage.EN,
                    strings = StringsProvider.english,
                    onDismiss = {},
                    onSaveAccount = { savedAccount = it },
                    userCountryCode = "BD"
                )
            }
        }
        composeRule.waitForIdle()

        // Verify renamed "Card Pattern" heading & arrow selector row
        composeRule.onNodeWithTag("wizard_card_pattern_heading", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Card Pattern")

        // Tap Card Pattern arrow selector row to open the 15-pattern picker sheet
        composeRule.onNodeWithTag("wizard_card_pattern_selector_card")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wizard_card_pattern_picker_sheet").assertIsDisplayed()

        // Scroll picker list to 05. Geometric Poly and select it
        composeRule.onNodeWithTag("wizard_card_pattern_picker_list")
            .performScrollToNode(hasTestTag("wizard_card_pattern_${CardPatternTheme.GEOMETRIC_POLY.id}"))
        composeRule.onNodeWithTag("wizard_card_pattern_${CardPatternTheme.GEOMETRIC_POLY.id}")
            .performClick()
        composeRule.waitForIdle()

        // Selected pattern serial + name updates immediately in the arrow row
        composeRule.onNodeWithTag("wizard_card_pattern_selected_label", useUnmergedTree = true)
            .assertTextContains("05. Geometric Poly")

        // Changing Card Color afterward must NOT override or break the chosen Card Pattern
        composeRule.onNodeWithTag("wizard_card_color_selector_card")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_card_color_4")
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wizard_card_pattern_selected_label", useUnmergedTree = true)
            .assertTextContains("05. Geometric Poly")

        // Select DPS bank sub-category
        composeRule.onNodeWithTag("wizard_bank_subtype_${BankSubtype.DPS.name}")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        // Save account
        composeRule.onNodeWithTag("wizard_save_account_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        val saved = requireNotNull(savedAccount)
        assertEquals(CardPatternTheme.GEOMETRIC_POLY.id, saved.cardPattern)
        assertEquals(BankSubtype.DPS, BankSubtype.fromStored(saved.accountSubtype))
    }

    @Test
    fun dualSummaryCardsShowFullBanglaTitleWithoutTruncationAndEqualCompactHeight() {
        val accounts = listOf(
            AccountEntity(
                id = 31L,
                name = "City Bank",
                type = AccountType.DEBIT_BANK,
                balance = 45000.0,
                bankOrProvider = "City Bank",
                colorArgb = 0xFF2563EBL,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 32L,
                name = "NBK Kuwait",
                type = AccountType.DEBIT_BANK,
                balance = 244.0,
                bankOrProvider = "NBK",
                colorArgb = 0xFF1D4ED8L,
                currencyCode = "KWD"
            )
        )
        val state = MainUiState(
            accounts = accounts,
            totalLiquidBalance = 45000.0,
            spentThisMonth = 8500.0,
            dailyAverageSpend = 850.0,
            prefs = UserPrefs(
                language = AppLanguage.BN,
                mainCurrencyCode = "BDT",
                secondaryCurrencyCode = "KWD",
                homeLayoutStyle = HomeLayoutStyle.WALLET_STACK,
                hideBalances = false
            )
        )

        composeRule.setContent {
            AmarHisabTheme(isBangla = true) {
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
        composeRule.waitForIdle()

        // Full Bangla titles displayed on single line with comfortable width
        val balanceTitleNode = composeRule.onNodeWithTag("dual_balance_title", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("মোট ব্যালেন্স")
        composeRule.onNodeWithTag("dual_spent_title", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("এই মাসের খরচ")

        val titleBounds = balanceTitleNode.getUnclippedBoundsInRoot()
        assertTrue("Expected allocated title width >= 64dp, got ${titleBounds.width}", titleBounds.width >= 64.dp)

        // Both top summary cards share equal, compact height with tight vertical padding & zero bottom void
        val balanceBounds = composeRule.onNodeWithTag("summary_dual_balance_card").getUnclippedBoundsInRoot()
        val spentBounds = composeRule.onNodeWithTag("summary_dual_spent_card").getUnclippedBoundsInRoot()
        val balPrimaryBounds = composeRule.onNodeWithTag("home_total_balance_primary_amount", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val balKwdBounds = composeRule.onNodeWithTag("dual_balance_currency_KWD", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val dailyAvgBounds = composeRule.onNodeWithTag("home_daily_avg_text", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(balanceBounds.height.value, spentBounds.height.value, 1.5f)
        assertTrue(
            "Expected compact top padding + header + gap <= 34dp, got ${balPrimaryBounds.top - balanceBounds.top}",
            (balPrimaryBounds.top - balanceBounds.top) <= 34.dp
        )
        assertTrue(
            "Expected compact bottom padding <= 10dp in balance card, got ${balanceBounds.bottom - balKwdBounds.bottom}",
            (balanceBounds.bottom - balKwdBounds.bottom) <= 10.dp
        )
        assertTrue(
            "Expected compact bottom padding <= 10dp in spent card, got ${spentBounds.bottom - dailyAvgBounds.bottom}",
            (spentBounds.bottom - dailyAvgBounds.bottom) <= 10.dp
        )
        assertTrue("Expected compact card height <= 118dp, got ${balanceBounds.height}", balanceBounds.height <= 118.dp)

        // Privacy eye toggle still works cleanly inside the compact dual balance card
        composeRule.onNodeWithTag("privacy_eye_toggle", useUnmergedTree = true)
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(
            composeRule.onAllNodesWithText(MASKED_BALANCE_TEXT, substring = true, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
    }

    @Test
    fun balanceModeCompactWalletStripHasUniformRealWorldAspectRatioAndEqualHeightAcrossAllAccountTypes() {
        val accounts = listOf(
            AccountEntity(
                id = 51L,
                name = "নগদ টাকা",
                type = AccountType.CASH,
                balance = 14000.0,
                bankOrProvider = "Cash",
                colorArgb = 0xFF10B981L,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 52L,
                name = "City Bank Visa",
                type = AccountType.DEBIT_BANK,
                balance = 85000.0,
                bankOrProvider = "City Bank",
                accountSubtype = "Salary",
                cardNetwork = "VISA",
                accountNumberLast4 = "4829",
                colorArgb = 0xFF2563EBL,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 53L,
                name = "bKash Personal",
                type = AccountType.MFS,
                balance = 16200.0,
                bankOrProvider = "bKash",
                accountSubtype = "Personal",
                accountNumberLast4 = "8899",
                colorArgb = 0xFFE2136EL,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 54L,
                name = "Agro Venture",
                type = AccountType.INVESTMENT,
                balance = 220000.0,
                bankOrProvider = "Agriculture",
                colorArgb = 0xFF0F766EL,
                currencyCode = "BDT"
            )
        )
        val state = MainUiState(
            accounts = accounts,
            totalLiquidBalance = 115200.0,
            prefs = UserPrefs(
                language = AppLanguage.BN,
                mainCurrencyCode = "BDT",
                homeLayoutStyle = HomeLayoutStyle.BALANCE_CARD
            )
        )

        composeRule.setContent {
            AmarHisabTheme(isBangla = true) {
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
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("compact_wallet_strip"))
        composeRule.waitForIdle()

        val measuredHeights = mutableListOf<Float>()
        val measuredWidths = mutableListOf<Float>()
        accounts.forEach { acc ->
            composeRule.onNodeWithTag("compact_wallet_strip")
                .performScrollToNode(hasTestTag("compact_wallet_card_${acc.id}"))
            composeRule.waitForIdle()
            val bounds = composeRule.onNodeWithTag("compact_wallet_card_${acc.id}").getUnclippedBoundsInRoot()
            val ratio = bounds.width.value / bounds.height.value
            assertTrue(
                "Expected real-world payment card ratio ~1.586:1 for ${acc.type}, got $ratio (${bounds.width} x ${bounds.height})",
                ratio in 1.50f..1.65f
            )
            measuredWidths += bounds.width.value
            measuredHeights += bounds.height.value
        }

        // All cards in Balance Mode strip (Cash, Bank, MFS, Investment) must share identical height and width
        val minH = measuredHeights.min()
        val maxH = measuredHeights.max()
        val minW = measuredWidths.min()
        val maxW = measuredWidths.max()
        assertEquals("All Balance Mode cards must share identical height", minH, maxH, 1.0f)
        assertEquals("All Balance Mode cards must share identical width", minW, maxW, 1.0f)
    }

    @Test
    fun cardStackAccountsListAndLivePreviewShareUnifiedRealWorldCardAspectRatio() {
        val accounts = listOf(
            AccountEntity(
                id = 61L,
                name = "City Bank",
                type = AccountType.DEBIT_BANK,
                balance = 92000.0,
                bankOrProvider = "City Bank",
                cardNetwork = "VISA",
                accountNumberLast4 = "4829",
                colorArgb = 0xFF2563EBL,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 62L,
                name = "Cash Wallet",
                type = AccountType.CASH,
                balance = 12500.0,
                bankOrProvider = "Cash",
                colorArgb = 0xFF10B981L,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 63L,
                name = "Textile Business",
                type = AccountType.INVESTMENT,
                balance = 180000.0,
                bankOrProvider = "Textile",
                colorArgb = 0xFF0F766EL,
                currencyCode = "BDT"
            )
        )

        // Verify AccountsScreen renders Bank, Cash, and Investment at identical height & ~1.586:1 ratio
        composeRule.setContent {
            AmarHisabTheme(isBangla = false) {
                AccountsScreen(
                    accounts = accounts,
                    netWorth = NetWorthSummary(
                        totalAssets = 104500.0,
                        totalLiabilities = 0.0
                    ),
                    language = AppLanguage.EN,
                    strings = StringsProvider.english,
                    onBack = {},
                    onOpenAddWizard = {},
                    onDeleteAccount = {}
                )
            }
        }
        composeRule.waitForIdle()

        val accountCardHeights = accounts.map { acc ->
            composeRule.onNodeWithTag("accounts_lazy_list")
                .performScrollToNode(hasTestTag("account_card_${acc.id}"))
            composeRule.waitForIdle()
            val bounds = composeRule.onNodeWithTag("account_card_${acc.id}").getUnclippedBoundsInRoot()
            val ratio = bounds.width.value / bounds.height.value
            assertTrue(
                "Expected AccountsScreen card ratio ~1.586:1 for ${acc.type}, got $ratio (${bounds.width} x ${bounds.height})",
                ratio in 1.50f..1.65f
            )
            bounds.height.value
        }
        assertEquals(
            "All account types in AccountsScreen must have uniform height",
            accountCardHeights.min(),
            accountCardHeights.max(),
            1.5f
        )

        // Verify StandardCardMetrics single source of truth enforces ~1.586:1 across standard & compact widths
        val w300 = 300.dp
        val compactH = StandardCardMetrics.heightForWidth(w300, compact = true)
        val standardH = StandardCardMetrics.heightForWidth(w300, compact = false)
        assertEquals(w300.value / StandardCardMetrics.ASPECT_RATIO, compactH.value, 0.5f)
        assertEquals(w300.value / StandardCardMetrics.ASPECT_RATIO, standardH.value, 0.5f)
    }

    @Test
    fun uniformBalanceFontSizeAcrossBdtKwdAndUsdCardsWithoutDynamicEnlargement() {
        val bdtAccount = AccountEntity(
            id = 71L,
            name = "City Bank BDT",
            type = AccountType.DEBIT_BANK,
            balance = 47080.0,
            bankOrProvider = "City Bank",
            cardNetwork = "VISA",
            accountNumberLast4 = "4829",
            colorArgb = 0xFF2563EBL,
            currencyCode = "BDT"
        )
        val kwdAccount = AccountEntity(
            id = 72L,
            name = "NBK Kuwait",
            type = AccountType.DEBIT_BANK,
            balance = 15.943,
            bankOrProvider = "NBK",
            cardNetwork = "VISA",
            accountNumberLast4 = "8891",
            colorArgb = 0xFF1D4ED8L,
            currencyCode = "KWD"
        )
        val usdAccount = AccountEntity(
            id = 73L,
            name = "Wise USD",
            type = AccountType.DEBIT_BANK,
            balance = 20.51,
            bankOrProvider = "Wise",
            cardNetwork = "Mastercard",
            accountNumberLast4 = "3321",
            colorArgb = 0xFF0F766EL,
            currencyCode = "USD"
        )

        composeRule.setContent {
            AmarHisabTheme(isBangla = true) {
                CompositionLocalProvider(LocalBalancesHidden provides false) {
                    Column {
                        AccountVisualCard(
                            account = bdtAccount,
                            language = AppLanguage.BN,
                            strings = StringsProvider.bangla,
                            compact = true
                        )
                        AccountVisualCard(
                            account = kwdAccount,
                            language = AppLanguage.BN,
                            strings = StringsProvider.bangla,
                            compact = true
                        )
                        AccountVisualCard(
                            account = usdAccount,
                            language = AppLanguage.BN,
                            strings = StringsProvider.bangla,
                            compact = true
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        fun resolvedBalanceCodeSp(accountId: Long): Float {
            val layouts = mutableListOf<TextLayoutResult>()
            composeRule.onNodeWithTag("card_balance_amount_$accountId", useUnmergedTree = true)
                .fetchSemanticsNode()
                .config[SemanticsActions.GetTextLayoutResult]
                .action?.invoke(layouts)
            assertTrue("Expected text layout for account $accountId", layouts.isNotEmpty())
            return layouts.first().layoutInput.style.fontSize.value
        }

        val bdtSp = resolvedBalanceCodeSp(71L)
        val kwdSp = resolvedBalanceCodeSp(72L)
        val usdSp = resolvedBalanceCodeSp(73L)

        // KWD ("KWD ১৫.৯৪৩") and USD ("USD ২০.৫১") must match BDT ("BDT ৪৭,০৮০") font size identically
        assertEquals("KWD card balance font size must match BDT", bdtSp, kwdSp, 0.01f)
        assertEquals("USD card balance font size must match BDT", bdtSp, usdSp, 0.01f)
    }

    @Test
    fun authenticVectorCardNetworkAndMfsLogosRenderCleanly() {
        val visaAcc = AccountEntity(
            id = 81L,
            name = "City Bank Visa",
            type = AccountType.DEBIT_BANK,
            balance = 45000.0,
            bankOrProvider = "City Bank",
            cardNetwork = "VISA",
            accountNumberLast4 = "4829",
            colorArgb = 0xFF1E3A8AL,
            currencyCode = "BDT"
        )
        val masterAcc = AccountEntity(
            id = 82L,
            name = "EBL Mastercard",
            type = AccountType.CREDIT_CARD,
            balance = 12000.0,
            bankOrProvider = "EBL",
            cardNetwork = "Mastercard",
            accountNumberLast4 = "9012",
            colorArgb = 0xFF111827L,
            currencyCode = "BDT"
        )
        val amexAcc = AccountEntity(
            id = 83L,
            name = "City Amex Gold",
            type = AccountType.CREDIT_CARD,
            balance = 32000.0,
            bankOrProvider = "City Bank",
            cardNetwork = "AMEX",
            accountNumberLast4 = "1004",
            colorArgb = 0xFFB45309L,
            currencyCode = "BDT"
        )
        val bkashAcc = AccountEntity(
            id = 84L,
            name = "bKash Personal",
            type = AccountType.MFS,
            balance = 8500.0,
            bankOrProvider = "bKash",
            accountSubtype = "Personal",
            accountNumberLast4 = "1234",
            colorArgb = 0xFFE2136EL,
            currencyCode = "BDT"
        )
        val nagadAcc = AccountEntity(
            id = 85L,
            name = "Nagad Personal",
            type = AccountType.MFS,
            balance = 5200.0,
            bankOrProvider = "Nagad",
            accountSubtype = "Personal",
            accountNumberLast4 = "5678",
            colorArgb = 0xFFEA580CL,
            currencyCode = "BDT"
        )

        composeRule.setContent {
            AmarHisabTheme(isBangla = false) {
                Column {
                    com.example.ui.components.CardBrandOrNetworkLogo(account = visaAcc, isLightSurface = false)
                    com.example.ui.components.CardBrandOrNetworkLogo(account = masterAcc, isLightSurface = false)
                    com.example.ui.components.CardBrandOrNetworkLogo(account = amexAcc, isLightSurface = false)
                    com.example.ui.components.CardBrandOrNetworkLogo(account = bkashAcc, isLightSurface = false)
                    com.example.ui.components.CardBrandOrNetworkLogo(account = nagadAcc, isLightSurface = false)
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("card_network_logo_visa", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("card_network_logo_mastercard", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Mastercard", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("card_network_logo_amex", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("American Express", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("card_brand_logo_bkash", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("bKash", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("card_brand_logo_nagad", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Nagad", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun visaSmartContrastTintAndPriorityBangladeshGlobalMfsLogosRenderCleanly() {
        val darkVisa = AccountEntity(
            id = 90L,
            name = "Dark Visa",
            type = AccountType.DEBIT_BANK,
            balance = 25000.0,
            bankOrProvider = "City Bank",
            cardNetwork = "VISA",
            colorArgb = 0xFF1E3A8AL,
            currencyCode = "BDT"
        )
        val lightWhiteVisa = AccountEntity(
            id = 91L,
            name = "Pearl White Visa",
            type = AccountType.CREDIT_CARD,
            balance = 15000.0,
            bankOrProvider = "Standard Chartered",
            cardNetwork = "VISA",
            colorArgb = 0xFFF8FAFC,
            currencyCode = "USD"
        )
        val brightGoldVisa = AccountEntity(
            id = 92L,
            name = "Cream Gold Visa",
            type = AccountType.DEBIT_BANK,
            balance = 800.0,
            bankOrProvider = "NBK",
            cardNetwork = "VISA",
            colorArgb = 0xFFFEF3C7,
            currencyCode = "KWD"
        )

        assertEquals(
            "Dark/rich card must render VISA in crisp White",
            androidx.compose.ui.graphics.Color.White,
            com.example.ui.components.resolveVisaLogoTint(darkVisa, isLightSurface = false)
        )
        assertEquals(
            "Light/white card must render VISA in classic VISA Blue (#1A1F71)",
            com.example.ui.components.VisaBrandBlue,
            com.example.ui.components.resolveVisaLogoTint(lightWhiteVisa, isLightSurface = true)
        )
        assertEquals(
            "Bright cream/gold card must auto-detect VISA Blue (#1A1F71) even when isLightSurface=false",
            com.example.ui.components.VisaBrandBlue,
            com.example.ui.components.resolveVisaLogoTint(brightGoldVisa, isLightSurface = false)
        )

        val tapAcc = AccountEntity(id = 93L, name = "Tap Wallet", type = AccountType.MFS, balance = 1200.0, bankOrProvider = "Tap", colorArgb = 0xFF006A4EL)
        val ucashAcc = AccountEntity(id = 94L, name = "uCash Personal", type = AccountType.MFS, balance = 2400.0, bankOrProvider = "uCash", colorArgb = 0xFFC8102EL)
        val cellfinAcc = AccountEntity(id = 95L, name = "CellFin", type = AccountType.MFS, balance = 9500.0, bankOrProvider = "Islami Bank CellFin", colorArgb = 0xFF047857L)
        val mcashAcc = AccountEntity(id = 96L, name = "mCash Wallet", type = AccountType.MFS, balance = 3100.0, bankOrProvider = "mCash", colorArgb = 0xFF065F46L)
        val islamicWalletAcc = AccountEntity(id = 97L, name = "Islamic Wallet", type = AccountType.MFS, balance = 4100.0, bankOrProvider = "Islamic Wallet", colorArgb = 0xFF166534L)
        val stcPayAcc = AccountEntity(id = 98L, name = "stc pay", type = AccountType.MFS, balance = 420.0, bankOrProvider = "stc pay", colorArgb = 0xFF4F008CL, currencyCode = "SAR")
        val wamdAcc = AccountEntity(id = 99L, name = "WAMD", type = AccountType.MFS, balance = 120.0, bankOrProvider = "WAMD", colorArgb = 0xFF4F46E5L, currencyCode = "KWD")
        val paytmAcc = AccountEntity(id = 100L, name = "Paytm UPI", type = AccountType.MFS, balance = 1800.0, bankOrProvider = "Paytm", colorArgb = 0xFF002E6EL, currencyCode = "INR")

        composeRule.setContent {
            AmarHisabTheme(isBangla = false) {
                Column {
                    com.example.ui.components.CardBrandOrNetworkLogo(account = tapAcc, isLightSurface = false)
                    com.example.ui.components.CardBrandOrNetworkLogo(account = ucashAcc, isLightSurface = false)
                    com.example.ui.components.CardBrandOrNetworkLogo(account = cellfinAcc, isLightSurface = false)
                    com.example.ui.components.CardBrandOrNetworkLogo(account = mcashAcc, isLightSurface = false)
                    com.example.ui.components.CardBrandOrNetworkLogo(account = islamicWalletAcc, isLightSurface = false)
                    com.example.ui.components.CardBrandOrNetworkLogo(account = stcPayAcc, isLightSurface = false)
                    com.example.ui.components.CardBrandOrNetworkLogo(account = wamdAcc, isLightSurface = false)
                    com.example.ui.components.CardBrandOrNetworkLogo(account = paytmAcc, isLightSurface = false)
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("card_brand_logo_tap", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("card_brand_logo_ucash", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("uCash", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("card_brand_logo_cellfin", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("CellFin", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("card_brand_logo_mcash", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("mCash", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("card_brand_logo_islamic_wallet", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("card_brand_logo_stcpay", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("card_brand_logo_wamd", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("card_brand_logo_paytm", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun bangladeshMfsCardLogosRenderCleanDirectEnglishWordmarksWithoutIcons() {
        val bkash = AccountEntity(id = 110L, name = "বিকাশ", type = AccountType.MFS, balance = 1000.0, bankOrProvider = "bKash", colorArgb = 0xFFE2136EL)
        val nagad = AccountEntity(id = 111L, name = "নগদ", type = AccountType.MFS, balance = 1000.0, bankOrProvider = "Nagad", colorArgb = 0xFFEA580CL)
        val rocket = AccountEntity(id = 112L, name = "রকেট", type = AccountType.MFS, balance = 1000.0, bankOrProvider = "Rocket", colorArgb = 0xFF8C3494L)
        val tap = AccountEntity(id = 113L, name = "ট্যাপ", type = AccountType.MFS, balance = 1000.0, bankOrProvider = "Tap", colorArgb = 0xFF006A4EL)
        val upay = AccountEntity(id = 114L, name = "উপায়", type = AccountType.MFS, balance = 1000.0, bankOrProvider = "Upay", colorArgb = 0xFF004A99L)
        val mcash = AccountEntity(id = 115L, name = "এমক্যাশ", type = AccountType.MFS, balance = 1000.0, bankOrProvider = "mCash", colorArgb = 0xFF047857L)
        val cellfin = AccountEntity(id = 116L, name = "CellFin", type = AccountType.MFS, balance = 1000.0, bankOrProvider = "CellFin", colorArgb = 0xFF0F3D91L)

        composeRule.setContent {
            AmarHisabTheme(isBangla = true) {
                Column {
                    listOf(bkash, nagad, rocket, tap, upay, mcash, cellfin).forEach { acc ->
                        com.example.ui.components.CardBrandOrNetworkLogo(
                            account = acc,
                            isLightSurface = false,
                            language = AppLanguage.BN
                        )
                    }
                    com.example.ui.components.MfsProviderEmblemBadge(
                        providerName = "bKash",
                        brandColor = androidx.compose.ui.graphics.Color(0xFFE2136E)
                    )
                    com.example.ui.components.MfsProviderEmblemBadge(
                        providerName = "CellFin",
                        brandColor = androidx.compose.ui.graphics.Color(0xFF0F3D91)
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // MFS bottom-right card slots must render clean English typography only (no Bengali fallback, no icon/box)
        composeRule.onNodeWithTag("card_brand_logo_bkash", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("bKash", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Nagad", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Rocket", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("tap", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("upay", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("mCash", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("CellFin", useUnmergedTree = true).assertIsDisplayed()
        // Verify bottom-right MFS logo node is a pure Text leaf (no side icon/symbol children)
        val bkashCardNode = composeRule.onNodeWithTag("card_brand_logo_bkash", useUnmergedTree = true).fetchSemanticsNode()
        assertEquals("MFS card brand must be typography-only with zero child icon nodes", 0, bkashCardNode.children.size)

        // Selectors still retain their emblem badges untouched
        composeRule.onNodeWithTag("mfs_selector_emblem_bkash", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("mfs_selector_emblem_cellfin", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun topRightCardFlagBadgeRendersCountryFlagOnlyWithoutCurrencyCodeAcrossAllCardTypes() {
        val bankBd = AccountEntity(id = 201L, name = "Trust Bank", type = AccountType.DEBIT_BANK, balance = 12000.0, bankOrProvider = "Trust Bank", currencyCode = "BDT", cardNetwork = "VISA", colorArgb = 0xFF1E5631L)
        val prepaidKw = AccountEntity(id = 202L, name = "NBK Prepaid", type = AccountType.PREPAID_CARD, balance = 45.25, bankOrProvider = "NBK", currencyCode = "KWD", cardNetwork = "Mastercard", colorArgb = 0xFF0B3D91L)
        val digitalUs = AccountEntity(id = 203L, name = "PayPal", type = AccountType.DIGITAL_WALLET, balance = 120.5, bankOrProvider = "PayPal", currencyCode = "USD", colorArgb = 0xFF003087L)
        val cashBd = AccountEntity(id = 204L, name = "My Cash", type = AccountType.CASH, balance = 5000.0, bankOrProvider = "Physical Cash", currencyCode = "BDT", colorArgb = 0xFF10B981L)
        val invBd = AccountEntity(id = 205L, name = "DPS Portfolio", type = AccountType.INVESTMENT, balance = 100000.0, bankOrProvider = "DPS / FDR", currencyCode = "BDT", colorArgb = 0xFF0EA5E9L)
        val bizKw = AccountEntity(id = 206L, name = "Kuwait Trading", type = AccountType.BUSINESS, balance = 1500.0, bankOrProvider = "Trading", currencyCode = "KWD", colorArgb = 0xFFF59E0BL)

        composeRule.setContent {
            AmarHisabTheme(isBangla = true) {
                Column {
                    listOf(bankBd, prepaidKw, digitalUs, cashBd, invBd, bizKw).forEach { acc ->
                        AccountVisualCard(
                            account = acc,
                            language = AppLanguage.BN,
                            strings = StringsProvider.bangla,
                            compact = true
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val flagPills = composeRule.onAllNodesWithTag("card_currency_flag_pill", useUnmergedTree = true)
            .fetchSemanticsNodes()
        assertEquals("Every card type should render the top-right country flag badge", 6, flagPills.size)

        flagPills.forEach { pillNode ->
            val texts = mutableListOf<String>()
            fun collect(node: androidx.compose.ui.semantics.SemanticsNode) {
                node.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)
                    ?.forEach { texts.add(it.text) }
                node.children.forEach { collect(it) }
            }
            collect(pillNode)
            val combined = texts.joinToString(" ").trim()
            assertTrue("Expected a country flag in top-right badge, got '$combined'", combined in setOf("🇧🇩", "🇰🇼", "🇺🇸"))
            org.junit.Assert.assertFalse("Top-right flag badge must NOT contain BDT", combined.contains("BDT"))
            org.junit.Assert.assertFalse("Top-right flag badge must NOT contain KWD", combined.contains("KWD"))
            org.junit.Assert.assertFalse("Top-right flag badge must NOT contain USD", combined.contains("USD"))
        }
    }

    @Test
    fun eightAccountTypesHaveExactLabelsOrderAndFinancialRules() {
        assertEquals(
            listOf(
                AccountType.CASH,
                AccountType.DEBIT_BANK,
                AccountType.CREDIT_CARD,
                AccountType.PREPAID_CARD,
                AccountType.MFS,
                AccountType.DIGITAL_WALLET,
                AccountType.INVESTMENT,
                AccountType.BUSINESS
            ),
            AccountType.entries
        )

        val en = StringsProvider.english
        assertEquals("Cash", en.typeCash)
        assertEquals("Bank / Debit", en.typeDebitBank)
        assertEquals("Credit Card", en.typeCreditCard)
        assertEquals("Prepaid Card", en.typePrepaidCard)
        assertEquals("MFS Wallet", en.typeMfs)
        assertEquals("Digital Wallet", en.typeDigitalWallet)
        assertEquals("Investment", en.typeInvestment)
        assertEquals("Business", en.typeBusiness)

        val bn = StringsProvider.bangla
        assertEquals("ক্যাশ", bn.typeCash)
        assertEquals("ব্যাংক / ডেবিট", bn.typeDebitBank)
        assertEquals("ক্রেডিট কার্ড", bn.typeCreditCard)
        assertEquals("প্রিপেইড কার্ড", bn.typePrepaidCard)
        assertEquals("এমএফএস ওয়ালেট", bn.typeMfs)
        assertEquals("ডিজিটাল ওয়ালেট", bn.typeDigitalWallet)
        assertEquals("ইনভেস্টমেন্ট", bn.typeInvestment)
        assertEquals("বিজনেস", bn.typeBusiness)

        // Liquid, Asset, Card-Counter, and Investment/Business formulas
        assertTrue(AccountType.PREPAID_CARD.isLiquid)
        assertTrue(AccountType.PREPAID_CARD.isAsset)
        assertTrue(AccountType.PREPAID_CARD.countsAsCard)
        assertTrue(AccountType.DIGITAL_WALLET.isLiquid)
        assertTrue(AccountType.DIGITAL_WALLET.isAsset)
        assertTrue(AccountType.DIGITAL_WALLET.countsAsCard)
        org.junit.Assert.assertFalse(AccountType.INVESTMENT.isLiquid)
        assertTrue(AccountType.INVESTMENT.isAsset)
        org.junit.Assert.assertFalse(AccountType.INVESTMENT.countsAsCard)
        org.junit.Assert.assertFalse(AccountType.BUSINESS.isLiquid)
        assertTrue(AccountType.BUSINESS.isAsset)
        org.junit.Assert.assertFalse(AccountType.BUSINESS.countsAsCard)

        val invAcc = AccountEntity(id = 301L, name = "DPS", type = AccountType.INVESTMENT, balance = 50000.0, bankOrProvider = "DPS / FDR", currencyCode = "BDT", colorArgb = 0xFF0EA5E9L)
        val bizAcc = AccountEntity(id = 302L, name = "Shop", type = AccountType.BUSINESS, balance = 120000.0, bankOrProvider = "Retail Business", currencyCode = "BDT", colorArgb = 0xFF8B5CF6L)
        val invested = com.example.data.model.InvestmentMetricsCalculator.investedBalancesByCurrency(listOf(invAcc, bizAcc))
        assertEquals(170000.0, invested["BDT"] ?: 0.0, 0.001)
    }
}
