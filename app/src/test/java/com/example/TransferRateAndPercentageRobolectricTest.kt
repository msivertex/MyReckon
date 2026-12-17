package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AccountEntity
import com.example.data.local.AppDatabase
import com.example.data.model.AccountType
import com.example.data.model.TransactionType
import com.example.data.model.TransferConversionCalculator
import com.example.data.model.TransferNoteCodec
import com.example.data.repository.FinanceRepository
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.SmartTransactionModal
import com.example.ui.theme.AmarHisabTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TransferRateAndPercentageRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun defaultAdjustmentPercent_autofills2Point5ForBangladesh_andZeroForOtherCountriesOrSameCurrency() {
        assertEquals(2.5, TransferConversionCalculator.defaultAdjustmentPercent("KWD", "BDT", "KW"), 0.0001)
        assertEquals(2.5, TransferConversionCalculator.defaultAdjustmentPercent("SAR", "BDT", "BD"), 0.0001)
        assertEquals(2.5, TransferConversionCalculator.defaultAdjustmentPercent("USD", "BDT", "US"), 0.0001)

        // Countries/currencies without flat percentage cash incentive default to 0%
        assertEquals(0.0, TransferConversionCalculator.defaultAdjustmentPercent("KWD", "INR", "IN"), 0.0001)
        assertEquals(0.0, TransferConversionCalculator.defaultAdjustmentPercent("SAR", "PKR", "PK"), 0.0001)
        assertEquals(0.0, TransferConversionCalculator.defaultAdjustmentPercent("USD", "LKR", "LK"), 0.0001)
        assertEquals(0.0, TransferConversionCalculator.defaultAdjustmentPercent("AED", "NPR", "NP"), 0.0001)
        assertEquals(0.0, TransferConversionCalculator.defaultAdjustmentPercent("BDT", "KWD", "BD"), 0.0001)
        assertEquals(0.0, TransferConversionCalculator.defaultAdjustmentPercent("BDT", "BDT", "BD"), 0.0001)
    }

    @Test
    fun calculator_appliesExactExchangeRatePercentageAndFixedAdjustment() {
        // 100 KWD * 395.00 = 39,500.00 BDT; +2.5% = +987.50 -> 40,487.50 BDT
        val bdRemit = TransferConversionCalculator.calculate(
            sourceAmount = 100.0,
            sourceCurrencyCode = "KWD",
            destCurrencyCode = "BDT",
            exchangeRate = 395.0,
            adjustmentPercent = 2.5,
            fixedAdjustmentAmount = 0.0
        )
        assertEquals(39500.0, bdRemit.baseConvertedAmount, 0.001)
        assertEquals(987.5, bdRemit.percentAdjustmentAmount, 0.001)
        assertEquals(40487.5, bdRemit.finalCreditedAmount, 0.001)
        assertTrue(bdRemit.hasAdjustment)

        // Custom negative percentage (-1.5%) + fixed fee (-50 BDT)
        val deducted = TransferConversionCalculator.calculate(
            sourceAmount = 100.0,
            sourceCurrencyCode = "KWD",
            destCurrencyCode = "BDT",
            exchangeRate = 395.0,
            adjustmentPercent = -1.5,
            fixedAdjustmentAmount = -50.0
        )
        assertEquals(39500.0, deducted.baseConvertedAmount, 0.001)
        assertEquals(-592.5, deducted.percentAdjustmentAmount, 0.001)
        assertEquals(-50.0, deducted.fixedAdjustmentAmount, 0.001)
        assertEquals(38857.5, deducted.finalCreditedAmount, 0.001)
        assertTrue(deducted.hasAdjustment)

        // 0% and no fixed adjustment = exact Source * Rate
        val plain = TransferConversionCalculator.calculate(
            sourceAmount = 100.0,
            sourceCurrencyCode = "KWD",
            destCurrencyCode = "INR",
            exchangeRate = 272.5,
            adjustmentPercent = 0.0,
            fixedAdjustmentAmount = 0.0
        )
        assertEquals(27250.0, plain.baseConvertedAmount, 0.001)
        assertEquals(27250.0, plain.finalCreditedAmount, 0.001)
        assertFalse(plain.hasAdjustment)
    }

    @Test
    fun repositoryTransfer_creditsExactAdjustedFinalAmountToTargetAccount_andReversesAccuratelyOnEditAndDelete() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = FinanceRepository(db)

        runBlocking {
            val kwdBankId = repo.addAccount(
                AccountEntity(
                    name = "KFH Salary",
                    type = AccountType.DEBIT_BANK,
                    balance = 500.0,
                    bankOrProvider = "KFH",
                    colorArgb = 0xFF007E33L,
                    currencyCode = "KWD"
                )
            )
            val bdBankId = repo.addAccount(
                AccountEntity(
                    name = "Islami Bank BD",
                    type = AccountType.DEBIT_BANK,
                    balance = 10000.0,
                    bankOrProvider = "IBBL",
                    colorArgb = 0xFF0EA5E9L,
                    currencyCode = "BDT"
                )
            )

            // Transfer 100 KWD @ 395.00 with +2.5% incentive -> target receives 40,487.50 BDT (NOT 39,500)
            val ok = repo.transferFunds(
                fromAccountId = kwdBankId,
                toAccountId = bdBankId,
                amount = 100.0,
                note = "Monthly remittance",
                conversionRate = 395.0,
                adjustmentPercent = 2.5,
                fixedAdjustmentAmount = 0.0
            )
            assertTrue(ok)

            val afterFrom = db.accountDao().getAccountById(kwdBankId)!!
            val afterTo = db.accountDao().getAccountById(bdBankId)!!
            assertEquals(400.0, afterFrom.balance, 0.001)
            assertEquals(50487.5, afterTo.balance, 0.001)

            val savedTx = db.transactionDao().getAllTransactionsOnce().first { it.type == TransactionType.TRANSFER }
            val parsed = TransferNoteCodec.parse(savedTx, afterTo)
            assertNotNull(parsed)
            assertEquals(39500.0, parsed!!.baseConvertedAmount, 0.001)
            assertEquals(2.5, parsed.adjustmentPercent, 0.001)
            assertEquals(987.5, parsed.percentAdjustmentAmount, 0.001)
            assertEquals(40487.5, parsed.receivedAmount, 0.001)
            assertTrue(parsed.hasAdjustment)
            assertEquals("Monthly remittance", parsed.userNote)

            // Update transfer to 0% and +100 fixed adjustment -> 39,600.00 BDT credited instead of 40,487.50
            val updated = repo.updateTransferTransaction(
                transactionId = savedTx.id,
                fromAccountId = kwdBankId,
                toAccountId = bdBankId,
                amount = 100.0,
                note = "Adjusted remittance",
                timestamp = savedTx.timestamp,
                conversionRate = 395.0,
                adjustmentPercent = 0.0,
                fixedAdjustmentAmount = 100.0
            )
            assertTrue(updated)
            assertEquals(400.0, db.accountDao().getAccountById(kwdBankId)!!.balance, 0.001)
            assertEquals(49600.0, db.accountDao().getAccountById(bdBankId)!!.balance, 0.001)

            // Delete transfer -> restores exact original balances
            val refreshedTx = db.transactionDao().getAllTransactionsOnce().first { it.id == savedTx.id }
            repo.deleteTransaction(refreshedTx.id)
            assertEquals(500.0, db.accountDao().getAccountById(kwdBankId)!!.balance, 0.001)
            assertEquals(10000.0, db.accountDao().getAccountById(bdBankId)!!.balance, 0.001)
        }
        db.close()
    }

    @Test
    fun smartTransactionModal_autofills2Point5ForBdt_displaysExactTargetCardBalance_andAllowsManualEdit() {
        val kwdAcc = AccountEntity(
            id = 1L,
            name = "KFH Wallet",
            type = AccountType.DEBIT_BANK,
            balance = 500.0,
            bankOrProvider = "KFH",
            colorArgb = 0xFF007E33L,
            currencyCode = "KWD"
        )
        val bdtAcc = AccountEntity(
            id = 2L,
            name = "bKash BD",
            type = AccountType.MFS,
            balance = 10000.0,
            bankOrProvider = "bKash",
            colorArgb = 0xFFE91E79L,
            currencyCode = "BDT"
        )
        val inrAcc = AccountEntity(
            id = 3L,
            name = "HDFC India",
            type = AccountType.DEBIT_BANK,
            balance = 5000.0,
            bankOrProvider = "HDFC",
            colorArgb = 0xFF1D4ED8L,
            currencyCode = "INR"
        )

        var capturedAmount = 0.0
        var capturedRate: Double? = null
        var capturedPercent = -99.0
        var capturedFixed = -99.0

        composeRule.setContent {
            AmarHisabTheme {
                SmartTransactionModal(
                    accounts = listOf(kwdAcc, bdtAcc, inrAcc),
                    initialMode = TransactionType.TRANSFER,
                    defaultAccountId = kwdAcc.id,
                    autoOpenKeypad = false,
                    enableSubcategories = false,
                    hapticEnabled = false,
                    language = AppLanguage.EN,
                    strings = StringsProvider.english,
                    userCountryCode = "KW",
                    onDismiss = {},
                    onSaveExpenseOrIncome = { _, _, _, _, _, _, _, _ -> },
                    onExecuteTransfer = { _, _, _, _, _ -> },
                    onExecuteTransferWithAdjustment = { _, _, amount, _, _, rate, adjPct, fixedAdj ->
                        capturedAmount = amount
                        capturedRate = rate
                        capturedPercent = adjPct
                        capturedFixed = fixedAdj
                    }
                )
            }
        }

        // Default pair is KWD -> BDT so adjustment % should auto-fill to 2.5
        composeRule.onNodeWithTag("transfer_adjustment_percent_input").performScrollTo().assertTextContains("2.5", substring = true)
        composeRule.onNodeWithTag("transfer_adjustment_auto_badge").assertTextContains("+2.5%", substring = true)

        // Enter 100 KWD and custom rate 395
        composeRule.onNodeWithTag("calc_manual_amount_input").performScrollTo().performTextInput("100")
        composeRule.onNodeWithTag("transfer_rate_input").performScrollTo().performTextInput("395")

        // Verify live final credited amount (40,487.50) and projected target balance (50,487.50)
        composeRule.onNodeWithTag("transfer_final_credited_amount")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("40,487.50", substring = true)
        composeRule.onNodeWithTag("transfer_target_card_preview")
            .performScrollTo()
            .assertTextContains("50,487.50", substring = true)

        // Scroll back up to To Wallet chips and switch destination to INR -> auto-fill must default to 0%
        composeRule.onNodeWithTag("calc_manual_amount_input").performScrollTo()
        composeRule.onNodeWithTag("tx_to_account_${inrAcc.id}").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("transfer_adjustment_auto_badge").performScrollTo().assertTextContains("0%", substring = true)

        // Switch back to BDT -> 2.5% auto-fills again; re-enter rate 395, tap 0% chip, then enter custom 3% + 100 fixed
        composeRule.onNodeWithTag("calc_manual_amount_input").performScrollTo()
        composeRule.onNodeWithTag("tx_to_account_${bdtAcc.id}").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("transfer_rate_input").performScrollTo().performTextInput("395")
        composeRule.onNodeWithTag("transfer_percent_chip_0").performScrollTo().performClick()
        composeRule.onNodeWithTag("transfer_final_credited_amount")
            .performScrollTo()
            .assertTextContains("39,500", substring = true)

        composeRule.onNodeWithTag("transfer_adjustment_percent_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("transfer_adjustment_percent_input").performTextInput("3")
        composeRule.onNodeWithTag("transfer_fixed_adjustment_input").performScrollTo().performTextInput("100")

        // 39,500 + 3% (1,185) + 100 = 40,785 BDT
        composeRule.onNodeWithTag("transfer_final_credited_amount")
            .performScrollTo()
            .assertTextContains("40,785", substring = true)

        composeRule.onNodeWithTag("tx_save_button").performScrollTo().performClick()
        assertEquals(100.0, capturedAmount, 0.001)
        assertEquals(395.0, capturedRate!!, 0.001)
        assertEquals(3.0, capturedPercent, 0.001)
        assertEquals(100.0, capturedFixed, 0.001)
    }

    @Test
    fun smartTransactionModal_walletSelectionPills_showOnlyWalletNamesWithoutBalances_andWrapCleanly() {
        val wallets = listOf(
            AccountEntity(
                id = 11L,
                name = "Money Bag KW",
                type = AccountType.CASH,
                balance = 245.75,
                bankOrProvider = "Cash",
                colorArgb = 0xFF10B981L,
                currencyCode = "KWD"
            ),
            AccountEntity(
                id = 12L,
                name = "KFH Salary",
                type = AccountType.DEBIT_BANK,
                balance = 1480.50,
                bankOrProvider = "KFH",
                colorArgb = 0xFF007E33L,
                currencyCode = "KWD"
            ),
            AccountEntity(
                id = 13L,
                name = "TBL Salary",
                type = AccountType.DEBIT_BANK,
                balance = 52000.0,
                bankOrProvider = "TBL",
                colorArgb = 0xFF0EA5E9L,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 14L,
                name = "DBL Salary",
                type = AccountType.DEBIT_BANK,
                balance = 31500.0,
                bankOrProvider = "DBL",
                colorArgb = 0xFF6366F1L,
                currencyCode = "BDT"
            )
        )

        var savedAccountId = -1L
        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                SmartTransactionModal(
                    accounts = wallets,
                    initialMode = TransactionType.EXPENSE,
                    defaultAccountId = 11L,
                    autoOpenKeypad = false,
                    enableSubcategories = false,
                    hapticEnabled = false,
                    language = AppLanguage.BN,
                    strings = StringsProvider.bangla,
                    onDismiss = {},
                    onSaveExpenseOrIncome = { _, _, _, _, _, accId, _, _ ->
                        savedAccountId = accId
                    },
                    onExecuteTransfer = { _, _, _, _, _ -> }
                )
            }
        }

        // Each wallet pill shows ONLY the clean wallet name (no balance text inside pills)
        val expectedNames = mapOf(
            11L to "Money Bag KW",
            12L to "KFH Salary",
            13L to "TBL Salary",
            14L to "DBL Salary"
        )
        expectedNames.forEach { (id, exactName) ->
            composeRule.onNodeWithTag("tx_select_account_$id")
                .performScrollTo()
                .assertIsDisplayed()
                .assertTextContains(exactName, substring = false)
        }

        // Tapping a wrapped wallet pill selects it cleanly and submits with that wallet ID
        composeRule.onNodeWithTag("tx_select_account_14").performScrollTo().performClick()
        composeRule.onNodeWithTag("calc_manual_amount_input").performScrollTo().performTextInput("500")
        composeRule.onNodeWithTag("tx_save_button").performScrollTo().performClick()
        assertEquals(14L, savedAccountId)
    }

    @Test
    fun smartTransactionModal_selectWallet_formatsBankAndCardChipsWithShortCodeAndSubtype() {
        val holderName = "Md. Tanvir Ahmed"
        val wallets = listOf(
            AccountEntity(
                id = 101L,
                name = "Money Bag KW",
                type = AccountType.CASH,
                balance = 120.0,
                bankOrProvider = "Cash",
                colorArgb = 0xFF10B981L,
                currencyCode = "KWD"
            ),
            AccountEntity(
                id = 102L,
                name = holderName,
                type = AccountType.DEBIT_BANK,
                balance = 42000.0,
                bankOrProvider = "Dutch-Bangla Bank",
                accountSubtype = "Savings Account",
                colorArgb = 0xFF005B9AL,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 103L,
                name = holderName,
                type = AccountType.DEBIT_BANK,
                balance = 68000.0,
                bankOrProvider = "Dutch-Bangla Bank",
                accountSubtype = "Salary Account",
                colorArgb = 0xFF005B9AL,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 104L,
                name = holderName,
                type = AccountType.DEBIT_BANK,
                balance = 950.0,
                bankOrProvider = "Kuwait Finance House (KFH)",
                accountSubtype = "Salary Account",
                colorArgb = 0xFF007A3DL,
                currencyCode = "KWD"
            ),
            AccountEntity(
                id = 105L,
                name = holderName,
                type = AccountType.DEBIT_BANK,
                balance = 25000.0,
                bankOrProvider = "Trust Bank",
                accountSubtype = "Current Account",
                colorArgb = 0xFF1E5631L,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 106L,
                name = holderName,
                type = AccountType.CREDIT_CARD,
                balance = 12000.0,
                creditLimit = 100000.0,
                bankOrProvider = "Trust Bank",
                accountSubtype = "",
                colorArgb = 0xFF1E5631L,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 107L,
                name = holderName,
                type = AccountType.PREPAID_CARD,
                balance = 8000.0,
                bankOrProvider = "City Bank",
                accountSubtype = "",
                colorArgb = 0xFFC8102EL,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 108L,
                name = holderName,
                type = AccountType.DEBIT_BANK,
                balance = 50000.0,
                bankOrProvider = "BRAC Bank",
                accountSubtype = "DPS / Recurring Deposit",
                colorArgb = 0xFF0072BCL,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 109L,
                name = holderName,
                type = AccountType.DEBIT_BANK,
                balance = 33000.0,
                bankOrProvider = "Islami Bank",
                accountSubtype = "Savings Account",
                colorArgb = 0xFF0B6E4FL,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 110L,
                name = holderName,
                type = AccountType.DEBIT_BANK,
                balance = 700.0,
                bankOrProvider = "National Bank of Kuwait (NBK)",
                accountSubtype = "Salary Account",
                colorArgb = 0xFF003B73L,
                currencyCode = "KWD"
            ),
            AccountEntity(
                id = 111L,
                name = "bKash",
                type = AccountType.MFS,
                balance = 4500.0,
                bankOrProvider = "bKash",
                accountSubtype = "Personal",
                colorArgb = 0xFFE2136EL,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 112L,
                name = "Shop Capital",
                type = AccountType.BUSINESS,
                balance = 150000.0,
                bankOrProvider = "Retail Shop",
                colorArgb = 0xFFD97706L,
                currencyCode = "BDT"
            )
        )

        var savedAccountId = -1L
        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                SmartTransactionModal(
                    accounts = wallets,
                    initialMode = TransactionType.EXPENSE,
                    defaultAccountId = 101L,
                    autoOpenKeypad = false,
                    enableSubcategories = false,
                    hapticEnabled = false,
                    language = AppLanguage.EN,
                    strings = StringsProvider.english,
                    onDismiss = {},
                    onSaveExpenseOrIncome = { _, _, _, _, _, accId, _, _ ->
                        savedAccountId = accId
                    },
                    onExecuteTransfer = { _, _, _, _, _ -> }
                )
            }
        }

        val expectedChipLabels = mapOf(
            101L to "Money Bag KW",
            102L to "DBBL Savings",
            103L to "DBBL Salary",
            104L to "KFH Salary",
            105L to "TRUST Current",
            106L to "TRUST Credit Card",
            107L to "CITY Prepaid Card",
            108L to "BRAC DPS",
            109L to "IBBL Savings",
            110L to "NBK Salary",
            111L to "bKash",
            112L to "Shop Capital"
        )
        expectedChipLabels.forEach { (id, expectedLabel) ->
            composeRule.onNodeWithTag("tx_select_account_$id")
                .performScrollTo()
                .assertIsDisplayed()
                .assertTextContains(expectedLabel, substring = false)
        }

        // Selecting a formatted bank card wallet preserves exact account selection & save behavior
        composeRule.onNodeWithTag("tx_select_account_106").performScrollTo().performClick()
        composeRule.onNodeWithTag("calc_manual_amount_input").performScrollTo().performTextInput("1250")
        composeRule.onNodeWithTag("tx_save_button").performScrollTo().performClick()
        assertEquals(106L, savedAccountId)
    }

    @Test
    fun smartTransactionModal_selectWallet_bn_showsProviderOnlyMfsAndCleanCashLabels() {
        val holderName = "মোঃ তানভীর আহমেদ"
        val wallets = listOf(
            AccountEntity(
                id = 201L,
                name = "নগদ টাকা (BDT)",
                type = AccountType.CASH,
                balance = 3200.0,
                bankOrProvider = "নগদ টাকা",
                colorArgb = 0xFF10B981L,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 202L,
                name = holderName,
                type = AccountType.MFS,
                balance = 4500.0,
                bankOrProvider = "bKash",
                accountSubtype = "Personal",
                colorArgb = 0xFFE2136EL,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 203L,
                name = holderName,
                type = AccountType.MFS,
                balance = 2100.0,
                bankOrProvider = "Nagad",
                accountSubtype = "Personal",
                colorArgb = 0xFFEA580CL,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 204L,
                name = holderName,
                type = AccountType.MFS,
                balance = 1900.0,
                bankOrProvider = "Rocket",
                accountSubtype = "Personal",
                colorArgb = 0xFF8C3494L,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 205L,
                name = holderName,
                type = AccountType.MFS,
                balance = 950.0,
                bankOrProvider = "Tap",
                accountSubtype = "Personal",
                colorArgb = 0xFF006A4EL,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 206L,
                name = holderName,
                type = AccountType.DEBIT_BANK,
                balance = 50000.0,
                bankOrProvider = "Dutch-Bangla Bank",
                accountSubtype = "Savings Account",
                colorArgb = 0xFF005B9AL,
                currencyCode = "BDT"
            )
        )

        var savedAccountId = -1L
        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                SmartTransactionModal(
                    accounts = wallets,
                    initialMode = TransactionType.EXPENSE,
                    defaultAccountId = 201L,
                    autoOpenKeypad = false,
                    enableSubcategories = false,
                    hapticEnabled = false,
                    language = AppLanguage.BN,
                    strings = StringsProvider.bangla,
                    onDismiss = {},
                    onSaveExpenseOrIncome = { _, _, _, _, _, accId, _, _ ->
                        savedAccountId = accId
                    },
                    onExecuteTransfer = { _, _, _, _, _ -> }
                )
            }
        }

        val expectedBnChipLabels = mapOf(
            201L to "নগদ টাকা",
            202L to "বিকাশ",
            203L to "নগদ",
            204L to "রকেট",
            205L to "ট্যাপ",
            206L to "DBBL Savings"
        )
        expectedBnChipLabels.forEach { (id, expectedLabel) ->
            composeRule.onNodeWithTag("tx_select_account_$id")
                .performScrollTo()
                .assertIsDisplayed()
                .assertTextContains(expectedLabel, substring = false)
        }

        composeRule.onNodeWithTag("tx_select_account_202").performScrollTo().performClick()
        composeRule.onNodeWithTag("calc_manual_amount_input").performScrollTo().performTextInput("350")
        composeRule.onNodeWithTag("tx_save_button").performScrollTo().performClick()
        assertEquals(202L, savedAccountId)
    }
}
