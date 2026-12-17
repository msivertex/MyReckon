package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.data.ai.ReceiptVoucherMatcher
import com.example.data.local.AccountEntity
import com.example.data.local.LoanEntity
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.ExpenseCategory
import com.example.data.model.LoanType
import com.example.data.model.ReceiptDocumentKind
import com.example.data.model.ReceiptScanResult
import com.example.data.model.ReceiptTransferFlow
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.PlanScreen
import com.example.ui.screens.ReceiptScanSheet
import com.example.ui.screens.formatLoanAmountSummary
import com.example.ui.theme.AmarHisabTheme
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.ReceiptScanUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class DuesDisplayAndScannerSourceSelectionRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val bkashAccount = AccountEntity(
        id = 1L,
        name = "Bkash",
        type = AccountType.MFS,
        bankOrProvider = "bKash",
        balance = 4_500.0,
        accountNumberLast4 = "9898",
        colorArgb = 0xFFE2136EL,
        currencyCode = "BDT"
    )

    private val tblSalaryAccount = AccountEntity(
        id = 2L,
        name = "TBL Salary",
        type = AccountType.DEBIT_BANK,
        bankOrProvider = "Trust Bank",
        balance = 62_000.0,
        accountNumberLast4 = "4412",
        colorArgb = 0xFF0F766EL,
        currencyCode = "BDT"
    )

    private val cashAccount = AccountEntity(
        id = 3L,
        name = "Cash",
        type = AccountType.CASH,
        bankOrProvider = "Cash",
        balance = 2_000.0,
        colorArgb = 0xFF16A34AL,
        currencyCode = "BDT"
    )

    @Test
    fun unpaidDuesCards_displayAmountOnceWithoutSlashRepetition_andPartialShowsBothCleanly() {
        val unpaidKwdLoan = LoanEntity(
            id = 51L,
            personName = "রহিম (কুয়েত)",
            loanType = LoanType.OWED_TO_ME,
            totalAmount = 0.650,
            paidAmount = 0.0,
            currencyCode = "KWD",
            createdAt = 1_764_920_000_000L
        )
        val unpaidBdtLoan = LoanEntity(
            id = 52L,
            personName = "Esha Gazi",
            loanType = LoanType.OWED_TO_ME,
            totalAmount = 1_000.0,
            paidAmount = 0.0,
            currencyCode = "BDT",
            createdAt = 1_764_921_000_000L
        )
        val partialBdtLoan = LoanEntity(
            id = 53L,
            personName = "করিম",
            loanType = LoanType.I_OWE,
            totalAmount = 1_000.0,
            paidAmount = 400.0,
            currencyCode = "BDT",
            createdAt = 1_764_922_000_000L
        )

        // Direct formatter checks in Bengali & English
        val kwdTextBn = formatLoanAmountSummary(unpaidKwdLoan, "KWD", AppLanguage.BN, StringsProvider.bangla)
        assertFalse("Unpaid KWD loan must not contain slash repetition: $kwdTextBn", kwdTextBn.contains("/"))
        assertTrue(kwdTextBn.contains("বাকি আছে:"))
        assertTrue(kwdTextBn.contains("০.৬৫০"))

        val bdtTextBn = formatLoanAmountSummary(unpaidBdtLoan, "BDT", AppLanguage.BN, StringsProvider.bangla)
        assertFalse("Unpaid BDT loan must not contain slash repetition: $bdtTextBn", bdtTextBn.contains("/"))
        assertTrue(bdtTextBn.contains("বাকি আছে:"))
        assertTrue(bdtTextBn.contains("১,০০০"))

        val partialTextBn = formatLoanAmountSummary(partialBdtLoan, "BDT", AppLanguage.BN, StringsProvider.bangla)
        assertTrue(partialTextBn.contains("৬০০"))
        assertTrue(partialTextBn.contains("মোট"))
        assertTrue(partialTextBn.contains("১,০০০"))

        // Full UI render in PlanScreen -> "দেনা ও পাওনা হিসাব"
        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = true) {
                PlanScreen(
                    state = MainUiState(
                        isPrefsLoaded = true,
                        prefs = UserPrefs(language = AppLanguage.BN, mainCurrencyCode = "BDT"),
                        accounts = listOf(tblSalaryAccount),
                        loans = listOf(unpaidKwdLoan, unpaidBdtLoan, partialBdtLoan)
                    ),
                    strings = StringsProvider.bangla,
                    onOpenAllAccounts = {},
                    onOpenAddWizard = {},
                    onEditBudget = {},
                    onUpsertCategoryBudget = { _, _ -> },
                    onAddGoal = { _, _, _, _ -> },
                    onFundGoalFromWallet = { _, _, _ -> },
                    onDeleteGoal = {},
                    onAddLoan = { _, _, _, _, _ -> },
                    onSettleLoan = { _, _, _ -> },
                    onDeleteLoan = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("plan_tab_loans").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("loans_filter_owed_to_me"))
        composeRule.onNodeWithTag("loans_filter_owed_to_me").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("loans_currency_filter_KWD"))
        composeRule.onNodeWithTag("loans_currency_filter_KWD").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("plan_lazy_column").performScrollToNode(hasTestTag("loan_card_51"))
        composeRule.onNodeWithTag("loan_card_amount_51", useUnmergedTree = true)
            .assertTextEquals(kwdTextBn)

        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("loans_currency_filter_BDT"))
        composeRule.onNodeWithTag("loans_currency_filter_BDT").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("plan_lazy_column").performScrollToNode(hasTestTag("loan_card_52"))
        composeRule.onNodeWithTag("loan_card_amount_52", useUnmergedTree = true)
            .assertTextEquals(bdtTextBn)

        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("loans_filter_i_owe"))
        composeRule.onNodeWithTag("loans_filter_i_owe").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("plan_lazy_column").performScrollToNode(hasTestTag("loan_card_53"))
        composeRule.onNodeWithTag("loan_card_amount_53", useUnmergedTree = true)
            .assertTextContains("৬০০", substring = true)
            .assertTextContains("১,০০০", substring = true)
    }

    @Test
    fun bankToMfsTransfer_autoSelectsSourceBankAccountInsteadOfDestinationMfs() {
        // Put Bkash FIRST in account list to prove matching doesn't accidentally grab MFS first
        val accounts = listOf(bkashAccount, tblSalaryAccount, cashAccount)

        // Case 1: Model sets providerHint="bKash" (destination MFS!) and sourceAccountHint="Trust Bank"
        val matchWithBankHint = ReceiptVoucherMatcher.matchAccount(
            accounts = accounts,
            providerHint = "bKash",
            accountLast4Hint = "",
            currencyCode = "BDT",
            transferFlow = ReceiptTransferFlow.BANK_TO_MFS,
            sourceAccountHint = "TBL Account",
            destinationAccountHint = "bKash 01992639898"
        )
        assertEquals(tblSalaryAccount.id, matchWithBankHint.account?.id)
        assertTrue(matchWithBankHint.isAutoMatched)

        // Case 2: Model sets providerHint="bKash" and blank sourceAccountHint on a Bank -> MFS transfer
        val matchWithoutBankHint = ReceiptVoucherMatcher.matchAccount(
            accounts = accounts,
            providerHint = "bKash",
            accountLast4Hint = "9898",
            currencyCode = "BDT",
            transferFlow = ReceiptTransferFlow.BANK_TO_MFS,
            sourceAccountHint = "",
            destinationAccountHint = "bKash 01992639898"
        )
        assertEquals(tblSalaryAccount.id, matchWithoutBankHint.account?.id)

        // Case 3: MFS flow (MFS_TO_MFS) selects source MFS (Bkash), not Bank account
        val matchMfsFlow = ReceiptVoucherMatcher.matchAccount(
            accounts = listOf(tblSalaryAccount, bkashAccount, cashAccount),
            providerHint = "Trust Bank",
            accountLast4Hint = "",
            currencyCode = "BDT",
            transferFlow = ReceiptTransferFlow.MFS_TO_MFS,
            sourceAccountHint = "",
            destinationAccountHint = "bKash 01700001111"
        )
        assertEquals(bkashAccount.id, matchMfsFlow.account?.id)
    }

    @Test
    fun receiptScanSheet_autoSelectsBankOnBankToMfsAndClearsOldCheckmarkWhenSwitchingAccounts() {
        val accounts = listOf(bkashAccount, tblSalaryAccount, cashAccount)
        val bankToMfsScan = ReceiptScanResult(
            merchantName = "Esha Gazi",
            amountBdt = 1_000.0,
            category = ExpenseCategory.OTHER,
            itemsSummary = "Fund transfer to bKash",
            dateLabel = "06 Dec 2026",
            transactionType = TransactionType.EXPENSE,
            currencyCode = "BDT",
            providerHint = "bKash",
            referenceId = "OWS100139171253",
            referenceType = "REF",
            documentKind = ReceiptDocumentKind.BANK_TRANSFER_SLIP,
            transferFlow = ReceiptTransferFlow.BANK_TO_MFS,
            sourceAccountHint = "Trust Bank •••• 4412",
            destinationAccountHint = "bKash 01992639898"
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                ReceiptScanSheet(
                    receiptState = ReceiptScanUiState.Success(bankToMfsScan),
                    accounts = accounts,
                    language = AppLanguage.BN,
                    strings = StringsProvider.bangla,
                    onPickImageUri = {},
                    onSaveExpense = { _, _, _, _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Source Bank ("TBL Salary", id=2) MUST be auto-selected with exclusive checkmark
        composeRule.onNodeWithTag("receipt_wallet_chip_2").performScrollTo().assertIsSelected()
        composeRule.onNodeWithTag("receipt_wallet_chip_check_2", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("receipt_wallet_chip_1").assertIsNotSelected()
        composeRule.onNodeWithTag("receipt_wallet_chip_check_1", useUnmergedTree = true).assertDoesNotExist()

        // 2. Tap "Bkash" (id=1) -> immediately clears checkmark & active state from "TBL Salary" (id=2)
        composeRule.onNodeWithTag("receipt_wallet_chip_1").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("receipt_wallet_chip_1").assertIsSelected()
        composeRule.onNodeWithTag("receipt_wallet_chip_check_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("receipt_wallet_chip_2").assertIsNotSelected()
        composeRule.onNodeWithTag("receipt_wallet_chip_check_2", useUnmergedTree = true).assertDoesNotExist()

        // 3. Switch back to "TBL Salary" (id=2) -> immediately clears checkmark & active state from "Bkash" (id=1)
        composeRule.onNodeWithTag("receipt_wallet_chip_2").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("receipt_wallet_chip_2").assertIsSelected()
        composeRule.onNodeWithTag("receipt_wallet_chip_check_2", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("receipt_wallet_chip_1").assertIsNotSelected()
        composeRule.onNodeWithTag("receipt_wallet_chip_check_1", useUnmergedTree = true).assertDoesNotExist()
    }
}
