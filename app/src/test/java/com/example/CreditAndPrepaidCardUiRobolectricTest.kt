package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.room.Room
import com.example.data.local.AccountEntity
import com.example.data.local.AppDatabase
import com.example.data.model.AccountBalanceGuard
import com.example.data.model.AccountNameResolver
import com.example.data.model.AccountType
import com.example.data.model.CreditLimitStatus
import com.example.data.model.ExpenseCategory
import com.example.data.model.TransactionType
import com.example.data.repository.FinanceRepository
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.components.AccountVisualCard
import com.example.ui.screens.AddAccountWizardSheet
import com.example.ui.screens.SmartTransactionModal
import com.example.ui.theme.AmarHisabTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class CreditAndPrepaidCardUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun creditCardFaceUsesOutstandingDueRemovesHealthyBadgeAndHidesVisibleLimitLine() {
        val creditCard = AccountEntity(
            id = 501L,
            name = "Trust Visa Platinum",
            type = AccountType.CREDIT_CARD,
            balance = 4000.0,
            creditLimit = 100000.0,
            bankOrProvider = "Trust Bank",
            cardNetwork = "Visa",
            accountNumberLast4 = "4829",
            colorArgb = 0xFF1E3A8AL,
            currencyCode = "BDT",
            isMultiCurrency = false
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                AccountVisualCard(
                    account = creditCard,
                    language = AppLanguage.EN,
                    strings = StringsProvider.english
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Standardized "[Bank Name] • Credit Card" subtitle
        composeRule.onNodeWithTag("card_subtitle_501")
            .assertIsDisplayed()
            .assertTextEquals("Trust Bank • Credit Card")

        // 2. "Outstanding Due" label (replaces "Outstanding Balance") and visible due figure
        composeRule.onNodeWithTag("card_balance_label_501")
            .assertIsDisplayed()
            .assertTextEquals("Outstanding Due")
        composeRule.onNodeWithTag("card_balance_amount_501")
            .assertIsDisplayed()
            .assertTextContains("BDT 4,000")
        composeRule.onNodeWithText("Outstanding Balance", substring = true).assertDoesNotExist()

        // 3. "4% • Healthy" badge completely removed from Credit Card face
        composeRule.onNodeWithText("Healthy", substring = true).assertDoesNotExist()

        // 4. Visible "LIMIT: ..." line is removed from Credit Card face while creditLimit remains stored
        composeRule.onNodeWithTag("card_credit_limit_501").assertDoesNotExist()
        composeRule.onNodeWithText("LIMIT:", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Spent", substring = true).assertDoesNotExist()
        assertEquals(100000.0, creditCard.creditLimit, 0.001)

        // 5. Bottom-right VISA logo clean and secondary currency hidden when Multi-Currency is OFF
        composeRule.onNodeWithTag("card_network_logo_visa").assertIsDisplayed()
        composeRule.onNodeWithText("USD", substring = true).assertDoesNotExist()
    }

    @Test
    fun creditCardMultiCurrencyShowsSingleLineDueAmountWithoutLimitLineAndPreservesLogoAlignment() {
        val debitSalaryCard = AccountEntity(
            id = 500L,
            name = "Trust Salary",
            type = AccountType.DEBIT_BANK,
            balance = 47080.0,
            bankOrProvider = "Trust Bank",
            accountSubtype = "Salary Account",
            cardNetwork = "Visa",
            accountNumberLast4 = "1122",
            colorArgb = 0xFF16A34AL,
            currencyCode = "BDT"
        )
        val multiCredit = AccountEntity(
            id = 502L,
            name = "BRAC Dual Platinum",
            type = AccountType.CREDIT_CARD,
            balance = 0.0,
            creditLimit = 100000.0,
            bankOrProvider = "BRAC Bank",
            cardNetwork = "Visa",
            accountNumberLast4 = "9912",
            colorArgb = 0xFF0F766EL,
            currencyCode = "BDT",
            isMultiCurrency = true,
            secondaryCurrencyCode = "USD",
            secondaryBalance = 20.0,
            secondaryCreditLimit = 1000.0
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                Column {
                    AccountVisualCard(
                        account = debitSalaryCard,
                        language = AppLanguage.EN,
                        strings = StringsProvider.english,
                        compact = true,
                        modifier = Modifier
                            .width(340.dp)
                            .testTag("salary_ref_card")
                    )
                    AccountVisualCard(
                        account = multiCredit,
                        language = AppLanguage.EN,
                        strings = StringsProvider.english,
                        compact = true,
                        modifier = Modifier
                            .width(340.dp)
                            .testTag("credit_multi_card")
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("card_subtitle_502")
            .assertIsDisplayed()
            .assertTextEquals("BRAC Bank • Credit Card")
        composeRule.onNodeWithTag("card_balance_label_502")
            .assertIsDisplayed()
            .assertTextEquals("Outstanding Due")
        // Multi-currency due values rendered on a SINGLE horizontal line
        composeRule.onNodeWithTag("card_balance_amount_502")
            .assertIsDisplayed()
            .assertTextEquals("BDT 0 • USD 20")
        // Visible "LIMIT: ..." line is removed from Credit Card face
        composeRule.onNodeWithTag("card_credit_limit_502").assertDoesNotExist()
        composeRule.onNodeWithText("LIMIT:", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Healthy", substring = true).assertDoesNotExist()

        // Bottom-right VISA logo sits at the exact same bottom padding inset as the Salary card
        val salaryCardBottom = composeRule.onNodeWithTag("salary_ref_card").getUnclippedBoundsInRoot().bottom.value
        val creditCardBottom = composeRule.onNodeWithTag("credit_multi_card").getUnclippedBoundsInRoot().bottom.value
        val visaLogos = composeRule.onAllNodesWithTag("card_network_logo_visa")
        val salaryBottomInset = salaryCardBottom - visaLogos[0].getUnclippedBoundsInRoot().bottom.value
        val creditBottomInset = creditCardBottom - visaLogos[1].getUnclippedBoundsInRoot().bottom.value
        assertTrue(
            "Expected Credit Card VISA bottom inset ($creditBottomInset) to match Salary card VISA bottom inset ($salaryBottomInset)",
            abs(salaryBottomInset - creditBottomInset) <= 1.5f
        )
    }

    @Test
    fun prepaidCardUsesOutstandingDueStandardSubtitleExactValuesAndHidesSecondaryWhenOff() {
        val prepaidSingleZero = AccountEntity(
            id = 601L,
            name = "DBBL Prepaid",
            type = AccountType.PREPAID_CARD,
            balance = 0.0,
            bankOrProvider = "Dutch-Bangla Bank",
            cardNetwork = "Mastercard",
            accountNumberLast4 = "7741",
            colorArgb = 0xFF2563EBL,
            currencyCode = "BDT",
            isMultiCurrency = false,
            secondaryCurrencyCode = "USD",
            secondaryBalance = 50.0 // Must remain hidden when isMultiCurrency = false
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = false) {
                AccountVisualCard(
                    account = prepaidSingleZero,
                    language = AppLanguage.EN,
                    strings = StringsProvider.english
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("card_subtitle_601")
            .assertIsDisplayed()
            .assertTextEquals("Dutch-Bangla Bank • Prepaid Card")
        composeRule.onNodeWithTag("card_balance_label_601")
            .assertIsDisplayed()
            .assertTextEquals("Outstanding Due")
        composeRule.onNodeWithTag("card_balance_amount_601")
            .assertIsDisplayed()
            .assertTextContains("BDT 0")
        composeRule.onNodeWithTag("card_credit_limit_601").assertDoesNotExist()
        composeRule.onNodeWithText("USD", substring = true).assertDoesNotExist()
    }

    @Test
    fun prepaidCardMultiCurrencyShowsSingleLineExactAmounts() {
        val prepaidMulti = AccountEntity(
            id = 602L,
            name = "Trust Multi Prepaid",
            type = AccountType.PREPAID_CARD,
            balance = 1500.0,
            bankOrProvider = "Trust Bank",
            cardNetwork = "Visa",
            accountNumberLast4 = "3310",
            colorArgb = 0xFF16A34AL,
            currencyCode = "BDT",
            isMultiCurrency = true,
            secondaryCurrencyCode = "USD",
            secondaryBalance = 700.0
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                Column {
                    AccountVisualCard(
                        account = prepaidMulti,
                        language = AppLanguage.EN,
                        strings = StringsProvider.english
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("card_subtitle_602")
            .assertIsDisplayed()
            .assertTextEquals("Trust Bank • Prepaid Card")
        composeRule.onNodeWithTag("card_balance_label_602")
            .assertIsDisplayed()
            .assertTextEquals("Outstanding Due")
        composeRule.onNodeWithTag("card_balance_amount_602")
            .assertIsDisplayed()
            .assertTextEquals("BDT 1,500 • USD 700")
        composeRule.onNodeWithTag("card_credit_limit_602").assertDoesNotExist()
    }

    @Test
    fun wizardMultiCurrencyToggleControlsSecondaryFieldsForCreditAndPrepaidCards() {
        var savedAccount: AccountEntity? = null

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                AddAccountWizardSheet(
                    language = AppLanguage.EN,
                    strings = StringsProvider.english,
                    onDismiss = {},
                    onSaveAccount = { savedAccount = it },
                    defaultCurrencyCode = "BDT",
                    userCountryCode = "BD"
                )
            }
        }
        composeRule.waitForIdle()

        // Default Debit/Bank should NOT show Multi-Currency toggle
        composeRule.onNodeWithTag("wizard_multi_currency_switch").assertDoesNotExist()

        // Switch to Credit Card -> Multi-Currency switch appears (OFF by default), secondary fields hidden
        composeRule.onNodeWithTag("wizard_type_CREDIT_CARD").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_multi_currency_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wizard_secondary_credit_limit_input").assertDoesNotExist()
        composeRule.onNodeWithTag("wizard_secondary_balance_input").assertDoesNotExist()

        // Turn Multi-Currency ON -> USD Credit Limit & Outstanding Due inputs appear
        composeRule.onNodeWithTag("wizard_multi_currency_switch").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_secondary_credit_limit_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wizard_secondary_balance_input").performScrollTo().assertIsDisplayed()

        // Switch to Prepaid Card -> Multi-Currency remains toggleable and shows USD Top-Up/Balance input
        composeRule.onNodeWithTag("wizard_type_PREPAID_CARD").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_multi_currency_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wizard_secondary_credit_limit_input").assertDoesNotExist()
        composeRule.onNodeWithTag("wizard_balance_input").performScrollTo().performTextReplacement("700")
        composeRule.onNodeWithTag("wizard_secondary_balance_input").performScrollTo().performTextReplacement("1500")
        composeRule.waitForIdle()

        // Save Prepaid Card with Multi-Currency ON
        composeRule.onNodeWithTag("wizard_save_account_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        val saved = savedAccount
        assertNotNull(saved)
        assertEquals(AccountType.PREPAID_CARD, saved!!.type)
        assertTrue(saved.isMultiCurrency)
        assertEquals("USD", saved.secondaryCurrencyCode)
        assertEquals(700.0, saved.balance, 0.001)
        assertEquals(1500.0, saved.secondaryBalance, 0.001)
        assertEquals(0.0, saved.secondaryCreditLimit, 0.001)

        // Normalization strips secondary fields when isMultiCurrency is turned OFF
        val disabledNormalized = AccountNameResolver.normalizeAccountForSave(
            saved.copy(isMultiCurrency = false),
            AppLanguage.EN
        )
        assertFalse(disabledNormalized.isMultiCurrency)
        assertEquals("", disabledNormalized.secondaryCurrencyCode)
        assertEquals(0.0, disabledNormalized.secondaryBalance, 0.001)
    }

    @Test
    fun wizardRequiresCreditLimitForCreditCardsAndStoresItWithoutShowingLimitOnPreviewCard() {
        var savedAccount: AccountEntity? = null

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                AddAccountWizardSheet(
                    language = AppLanguage.EN,
                    strings = StringsProvider.english,
                    onDismiss = {},
                    onSaveAccount = { savedAccount = it },
                    defaultCurrencyCode = "BDT",
                    userCountryCode = "BD"
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wizard_type_CREDIT_CARD").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Clearing Credit Limit (or entering 0) blocks saving and displays required error
        composeRule.onNodeWithTag("wizard_credit_limit_input").performScrollTo().performTextReplacement("")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_save_account_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertNull(savedAccount)
        composeRule.onNodeWithTag("wizard_credit_limit_error").performScrollTo().assertIsDisplayed()

        // Enter a valid Credit Limit -> error clears, preview card does NOT show "LIMIT:", and save stores limit
        composeRule.onNodeWithTag("wizard_credit_limit_input").performScrollTo().performTextReplacement("50000")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_credit_limit_error").assertDoesNotExist()
        composeRule.onNodeWithText("LIMIT:", substring = true).assertDoesNotExist()

        composeRule.onNodeWithTag("wizard_save_account_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        val saved = savedAccount
        assertNotNull(saved)
        assertEquals(AccountType.CREDIT_CARD, saved!!.type)
        assertEquals(50000.0, saved.creditLimit, 0.001)
    }

    @Test
    fun backgroundCreditLimitRulesEnforceApproachingReachedAndExceededStatesInGuardModalAndRepo() {
        val creditCard = AccountEntity(
            id = 701L,
            name = "Trust Visa Credit",
            bankOrProvider = "Trust Bank",
            type = AccountType.CREDIT_CARD,
            balance = 800.0,
            creditLimit = 1000.0,
            cardNetwork = "Visa",
            colorArgb = 0xFF1E3A8AL,
            currencyCode = "BDT"
        )

        // 1. AccountEntity & AccountBalanceGuard background limit evaluations
        assertEquals(200.0, creditCard.availableCredit, 0.001)
        assertTrue(creditCard.isApproachingCreditLimit)
        assertFalse(creditCard.isAtCreditLimit)
        assertFalse(creditCard.isOverCreditLimit)
        assertEquals(CreditLimitStatus.APPROACHING, AccountBalanceGuard.creditLimitStatus(creditCard, 50.0))
        assertEquals(CreditLimitStatus.REACHED, AccountBalanceGuard.creditLimitStatus(creditCard, 200.0))
        assertEquals(CreditLimitStatus.EXCEEDED, AccountBalanceGuard.creditLimitStatus(creditCard, 250.0))
        assertFalse(AccountBalanceGuard.isInsufficientForDeduction(creditCard, 200.0))
        assertTrue(AccountBalanceGuard.isInsufficientForDeduction(creditCard, 250.0))
        assertTrue(
            AccountBalanceGuard.insufficientBalanceMessage(creditCard, 250.0, AppLanguage.EN)
                .contains("Credit limit exceeded", ignoreCase = true)
        )

        // 2. SmartTransactionModal warns when approaching/reaching limit and blocks when exceeding limit
        var submitted = false
        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = false) {
                SmartTransactionModal(
                    accounts = listOf(creditCard),
                    initialMode = TransactionType.EXPENSE,
                    defaultAccountId = 701L,
                    autoOpenKeypad = true,
                    enableSubcategories = false,
                    hapticEnabled = false,
                    language = AppLanguage.EN,
                    strings = StringsProvider.english,
                    defaultCurrencyCode = "BDT",
                    onDismiss = {},
                    onSaveExpenseOrIncome = { _, _, _, _, _, _, _, _ -> submitted = true },
                    onExecuteTransfer = { _, _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        // Enter 250 (800 + 250 = 1050 > 1000 limit) -> blocked with Credit Limit Exceeded error
        composeRule.onNodeWithTag("calc_key_2").performScrollTo().performClick()
        composeRule.onNodeWithTag("calc_key_5").performScrollTo().performClick()
        composeRule.onNodeWithTag("calc_key_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_insufficient_balance_error").assertExists()
        composeRule.onNodeWithText("Credit limit exceeded", substring = true).assertExists()
        composeRule.onNodeWithTag("tx_save_button").assertIsNotEnabled()
        assertFalse(submitted)

        // Clear and enter 200 (800 + 200 = 1000 == limit) -> allowed with limit-reached amber warning
        composeRule.onNodeWithTag("calc_key_C").performScrollTo().performClick()
        composeRule.onNodeWithTag("calc_key_2").performScrollTo().performClick()
        composeRule.onNodeWithTag("calc_key_0").performScrollTo().performClick()
        composeRule.onNodeWithTag("calc_key_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_insufficient_balance_error").assertDoesNotExist()
        composeRule.onNodeWithTag("tx_credit_limit_warning").assertExists()
        composeRule.onNodeWithTag("tx_save_button").assertIsEnabled()

        // 3. Repository atomic enforcement blocks over-limit expenses and transfers while allowing within-limit spend
        val context = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = FinanceRepository(db)
            runBlocking {
                val ccId = db.accountDao().insertAccount(creditCard.copy(id = 0L))
                val bankId = db.accountDao().insertAccount(
                    AccountEntity(
                        name = "Trust Bank Savings",
                        bankOrProvider = "Trust Bank",
                        type = AccountType.DEBIT_BANK,
                        balance = 5000.0,
                        colorArgb = 0xFF16A34AL,
                        currencyCode = "BDT"
                    )
                )

                // Over-limit expense (800 + 250 > 1000) is rejected
                val rejectedExpense = repo.addTransaction(
                    title = "Over-Limit Purchase",
                    amount = 250.0,
                    type = TransactionType.EXPENSE,
                    category = ExpenseCategory.SHOPPING,
                    accountId = ccId
                )
                assertFalse(rejectedExpense)
                assertEquals(800.0, db.accountDao().getAccountById(ccId)!!.balance, 0.001)

                // Over-limit transfer out of Credit Card is rejected
                val rejectedTransfer = repo.transferFunds(
                    fromAccountId = ccId,
                    toAccountId = bankId,
                    amount = 250.0,
                    note = "Over-Limit Cash Advance"
                )
                assertFalse(rejectedTransfer)
                assertEquals(800.0, db.accountDao().getAccountById(ccId)!!.balance, 0.001)

                // Exact-limit expense (800 + 200 == 1000) succeeds and brings due to 1000
                val exactLimitExpense = repo.addTransaction(
                    title = "Within-Limit Purchase",
                    amount = 200.0,
                    type = TransactionType.EXPENSE,
                    category = ExpenseCategory.SHOPPING,
                    accountId = ccId
                )
                assertTrue(exactLimitExpense)
                val updatedCc = db.accountDao().getAccountById(ccId)!!
                assertEquals(1000.0, updatedCc.balance, 0.001)
                assertTrue(updatedCc.isAtCreditLimit)

                // Any further expense once at 100% limit is rejected
                val rejectedAtFullLimit = repo.addTransaction(
                    title = "Blocked At Limit",
                    amount = 1.0,
                    type = TransactionType.EXPENSE,
                    category = ExpenseCategory.FOOD_DINING,
                    accountId = ccId
                )
                assertFalse(rejectedAtFullLimit)
                assertEquals(1000.0, db.accountDao().getAccountById(ccId)!!.balance, 0.001)
            }
        } finally {
            db.close()
        }
    }
}
