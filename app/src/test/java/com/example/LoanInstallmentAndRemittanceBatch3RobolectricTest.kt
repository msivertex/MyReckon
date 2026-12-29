package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AccountEntity
import com.example.data.local.AppDatabase
import com.example.data.local.LoanEntity
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.ExpenseCategory
import com.example.data.model.LoanCategoryCodec
import com.example.data.model.LoanInstallmentPlan
import com.example.data.model.LoanInstallmentPlanCodec
import com.example.data.model.LoanType
import com.example.data.model.RemittanceChannel
import com.example.data.model.RemittanceIncentiveEngine
import com.example.data.model.RemittanceIncentiveMode
import com.example.data.model.RemittanceIncentiveRule
import com.example.data.model.RemittanceIneligibilityReason
import com.example.data.model.RemittanceManualOverride
import com.example.data.model.RemittanceNoteCodec
import com.example.data.model.TransactionType
import com.example.data.repository.FinanceRepository
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.LoanCurrencyEntryCard
import com.example.ui.screens.LoanSettlementDialog
import com.example.ui.screens.SmartTransactionModal
import com.example.ui.theme.AmarHisabTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LoanInstallmentAndRemittanceBatch3RobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: AppDatabase
    private lateinit var repo: FinanceRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = FinanceRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun testAccount(
        id: Long = 0L,
        name: String,
        type: AccountType = AccountType.DEBIT_BANK,
        balance: Double,
        currencyCode: String = "BDT"
    ): AccountEntity = AccountEntity(
        id = id,
        name = name,
        type = type,
        balance = balance,
        bankOrProvider = name,
        colorArgb = 0xFF0A4D68L,
        currencyCode = currencyCode
    )

    // -------------------------------------------------------------------------
    // 1. LOAN / INSTALLMENT PLAN CREATION & WALLET IMPACT
    // -------------------------------------------------------------------------

    @Test
    fun loanPlan_intoWallet_increasesWallet_createsPlan_andIsNeitherIncomeNorFullExpense() = runBlocking {
        val bdtWalletId = db.accountDao().insertAccount(
            testAccount(name = "Sample Bank", type = AccountType.DEBIT_BANK, balance = 10_000.0, currencyCode = "BDT")
        )
        val dueDate = Calendar.getInstance().apply { set(2026, Calendar.MAY, 10, 9, 0, 0) }.timeInMillis

        val loanId = repo.createLoanInstallmentPlan(
            lenderName = "Sample Finance Corp",
            amountReceived = 100_000.0,
            totalPayable = 120_000.0,
            monthlyInstallment = 10_000.0,
            totalInstallments = 12,
            dueDateMillis = dueDate,
            receivingWalletId = bdtWalletId,
            directToSeller = false,
            currencyCode = "BDT",
            loanSubcategoryKey = "bank_loan",
            expenseSubcategoryKey = "car",
            userNote = "Sample vehicle loan"
        )
        assertNotNull(loanId)

        // Wallet increased by amountReceived (100,000), NOT totalPayable
        val walletAfter = db.accountDao().getAccountById(bdtWalletId)!!
        assertEquals(110_000.0, walletAfter.balance, 0.001)

        // Loan / installment record persists all required fields
        val loan = db.loanDao().getAllLoansOnce().single()
        assertEquals(LoanType.I_OWE, loan.loanType)
        assertEquals("Sample Finance Corp", loan.personName)
        assertEquals(120_000.0, loan.totalAmount, 0.001)
        assertEquals(0.0, loan.paidAmount, 0.001)
        assertEquals(120_000.0, loan.remainingAmount, 0.001)
        assertEquals(dueDate, loan.dueDateMillis)
        assertEquals("BDT", loan.currencyCode)

        val plan = LoanInstallmentPlanCodec.parse(loan.note)!!
        assertEquals(100_000.0, plan.amountReceived, 0.001)
        assertEquals(120_000.0, plan.totalPayable, 0.001)
        assertEquals(10_000.0, plan.monthlyInstallment, 0.001)
        assertEquals(12, plan.totalInstallments)
        assertEquals(12, plan.remainingInstallments)
        assertEquals(bdtWalletId, plan.receivingWalletId)
        assertFalse(plan.directToSeller)
        assertEquals("bank_loan", plan.loanSubcategoryKey)
        assertEquals("car", plan.expenseSubcategoryKey)

        // Disbursement is TRANSFER only — NOT income, NOT full purchase price expense
        val txs = db.transactionDao().getAllTransactionsOnce()
        assertEquals(1, txs.size)
        val disbTx = txs.single()
        assertEquals(TransactionType.TRANSFER, disbTx.type)
        assertEquals(100_000.0, disbTx.amount, 0.001)
        assertTrue(LoanInstallmentPlanCodec.isLoanDisbursementTx(disbTx))

        val prefs = UserPrefs()
        assertFalse(LoanCategoryCodec.countsAsOrdinaryIncome(disbTx, prefs))
        assertFalse(LoanCategoryCodec.countsAsOrdinaryExpense(disbTx, prefs, listOf(loan)))

        // Deleting the disbursement tx cleanly reverses the wallet inflow
        repo.deleteTransaction(disbTx.id)
        val walletAfterDelete = db.accountDao().getAccountById(bdtWalletId)!!
        assertEquals(10_000.0, walletAfterDelete.balance, 0.001)
    }

    @Test
    fun loanPlan_directToSeller_doesNotChangeAnyWallet_supportsMultiCurrency_andIsNotExpense() = runBlocking {
        val kwdWalletId = db.accountDao().insertAccount(
            testAccount(name = "Sample KWD Wallet", type = AccountType.DEBIT_BANK, balance = 500.0, currencyCode = "KWD")
        )
        val dueDate = Calendar.getInstance().apply { set(2026, Calendar.JUNE, 1, 9, 0, 0) }.timeInMillis

        val loanId = repo.createLoanInstallmentPlan(
            lenderName = "Sample Appliance Dealer",
            amountReceived = 300.0,
            totalPayable = 360.0,
            monthlyInstallment = 60.0,
            totalInstallments = 6,
            dueDateMillis = dueDate,
            receivingWalletId = null,
            directToSeller = true,
            currencyCode = "KWD",
            loanSubcategoryKey = "credit_card_loan",
            expenseSubcategoryKey = "product",
            userNote = "Direct seller installment"
        )
        assertNotNull(loanId)

        // Zero wallet change and zero full-price expense transaction created
        val walletAfter = db.accountDao().getAccountById(kwdWalletId)!!
        assertEquals(500.0, walletAfter.balance, 0.001)
        assertTrue(db.transactionDao().getAllTransactionsOnce().isEmpty())

        val loan = db.loanDao().getAllLoansOnce().single()
        assertEquals("KWD", loan.currencyCode)
        assertEquals(360.0, loan.totalAmount, 0.001)
        val plan = LoanInstallmentPlanCodec.parse(loan.note)!!
        assertTrue(plan.directToSeller)
        assertNull(plan.receivingWalletId)
        assertEquals(6, plan.remainingInstallments)
        assertEquals("product", plan.expenseSubcategoryKey)
    }

    // -------------------------------------------------------------------------
    // 2. INSTALLMENT PAYMENTS: FULL, PARTIAL, OVERPAYMENT, FINAL, DELETE/EDIT,
    //    DOWN PAYMENT (ADVANCE PAYMENT), PENALTIES (PENALTY & EXTRA FEE), REGULAR DEBT
    // -------------------------------------------------------------------------

    @Test
    fun installmentPayment_countsInFullAsOrdinaryExpense_advancesDueDate_andHandlesPartialOverpaymentAndCompletion() = runBlocking {
        val walletId = db.accountDao().insertAccount(
            testAccount(name = "Main Cash", type = AccountType.CASH, balance = 200_000.0, currencyCode = "BDT")
        )
        val firstDue = Calendar.getInstance().apply { set(2026, Calendar.MARCH, 15, 10, 0, 0) }.timeInMillis
        repo.createLoanInstallmentPlan(
            lenderName = "Sample Co-op",
            amountReceived = 30_000.0,
            totalPayable = 36_000.0,
            monthlyInstallment = 12_000.0,
            totalInstallments = 3,
            dueDateMillis = firstDue,
            receivingWalletId = null,
            directToSeller = true,
            currencyCode = "BDT",
            loanSubcategoryKey = "cooperative_loan",
            expenseSubcategoryKey = "cooperative_loan"
        )
        var loan = db.loanDao().getAllLoansOnce().single()

        // 1) Partial payment (5,000 of 12,000 monthly): wallet decreases, paid increases, remaining count stays 3, due date stays
        assertTrue(repo.settleLoan(loan, 5_000.0, walletId))
        loan = db.loanDao().getAllLoansOnce().single()
        var plan = LoanInstallmentPlanCodec.parse(loan.note)!!
        assertEquals(195_000.0, db.accountDao().getAccountById(walletId)!!.balance, 0.001)
        assertEquals(5_000.0, loan.paidAmount, 0.001)
        assertEquals(31_000.0, loan.remainingAmount, 0.001)
        assertEquals(3, plan.remainingInstallments)
        assertEquals(5_000.0, plan.partialPaidTowardCurrent, 0.001)
        assertEquals(firstDue, loan.dueDateMillis)

        // 2) Second payment completing first installment + spilling into second (19,000 => 5,000 + 19,000 = 24,000 = 2 installments cleared!)
        assertTrue(repo.settleLoan(loan, 19_000.0, walletId))
        loan = db.loanDao().getAllLoansOnce().single()
        plan = LoanInstallmentPlanCodec.parse(loan.note)!!
        assertEquals(176_000.0, db.accountDao().getAccountById(walletId)!!.balance, 0.001)
        assertEquals(24_000.0, loan.paidAmount, 0.001)
        assertEquals(12_000.0, loan.remainingAmount, 0.001)
        assertEquals(1, plan.remainingInstallments)
        assertEquals(0.0, plan.partialPaidTowardCurrent, 0.001)
        val expectedDuePlus2 = LoanInstallmentPlanCodec.advanceMonths(firstDue, 2)
        assertEquals(expectedDuePlus2, loan.dueDateMillis)

        // 3) Overpayment on final installment (attempt 20,000 when only 12,000 remains -> capped at 12,000 & completes plan!)
        assertTrue(repo.settleLoan(loan, 20_000.0, walletId))
        loan = db.loanDao().getAllLoansOnce().single()
        plan = LoanInstallmentPlanCodec.parse(loan.note)!!
        assertEquals(164_000.0, db.accountDao().getAccountById(walletId)!!.balance, 0.001)
        assertEquals(36_000.0, loan.paidAmount, 0.001)
        assertEquals(0.0, loan.remainingAmount, 0.001)
        assertTrue(loan.isSettled)
        assertEquals(0, plan.remainingInstallments)

        // Verify ALL 3 installment payment transactions count IN FULL as ordinary monthly expenses under exp_loan_installments
        val prefs = UserPrefs()
        val expenseTxs = db.transactionDao().getAllTransactionsOnce().filter { it.type == TransactionType.EXPENSE }
        assertEquals(3, expenseTxs.size)
        expenseTxs.forEach { tx ->
            assertEquals("Cooperative Loan", tx.subcategory)
            assertEquals(LoanInstallmentPlanCodec.EXPENSE_LOAN_INSTALLMENTS_CATEGORY_ID, LoanCategoryCodec.parseAnyCategoryId(tx.note))
            assertEquals("cooperative_loan", LoanCategoryCodec.parseSubcategoryId(tx.note))
            assertTrue("Installment payment must count as ordinary expense", LoanCategoryCodec.countsAsOrdinaryExpense(tx, prefs, listOf(loan)))
        }
        // Total ordinary expense across the 3 payments equals exact total payable (36,000), zero double counting
        val totalOrdinaryExpense = expenseTxs.filter { LoanCategoryCodec.countsAsOrdinaryExpense(it, prefs, listOf(loan)) }.sumOf { it.amount }
        assertEquals(36_000.0, totalOrdinaryExpense, 0.001)
    }

    @Test
    fun downPaymentAsAdvancePayment_andPenaltyAsPenaltyAndExtraFee_countAsOrdinaryExpensesUnderLoanInstallments() = runBlocking {
        val walletId = db.accountDao().insertAccount(
            testAccount(name = "Main Bank", type = AccountType.DEBIT_BANK, balance = 100_000.0, currencyCode = "BDT")
        )
        val prefs = UserPrefs()

        // Verify exact EN/BN localization resolution for Advance Payment & Penalty & Extra Fee
        assertEquals("Advance Payment", LoanInstallmentPlanCodec.resolveExpenseSubcategoryLabel("advance_payment", AppLanguage.EN))
        assertEquals("অগ্রিম পরিশোধ", LoanInstallmentPlanCodec.resolveExpenseSubcategoryLabel("advance_payment", AppLanguage.BN))
        assertEquals("Penalty & Extra Fee", LoanInstallmentPlanCodec.resolveExpenseSubcategoryLabel("penalty_extra_fee", AppLanguage.EN))
        assertEquals("জরিমানা ও অতিরিক্ত ফি", LoanInstallmentPlanCodec.resolveExpenseSubcategoryLabel("penalty_extra_fee", AppLanguage.BN))

        // Record down payment under Expense > Loan & Installments > Advance Payment
        val downPaymentNote = LoanCategoryCodec.encodeCategoryAndSubcategoryTags(
            userNote = "Down payment for vehicle",
            categoryId = LoanInstallmentPlanCodec.EXPENSE_LOAN_INSTALLMENTS_CATEGORY_ID,
            subcategoryId = "advance_payment"
        )
        assertTrue(
            repo.addTransaction(
                title = "Car Down Payment",
                amount = 20_000.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.OTHER,
                accountId = walletId,
                subcategory = "Advance Payment",
                note = downPaymentNote
            )
        )

        // Record late penalty under Expense > Loan & Installments > Penalty & Extra Fee
        val penaltyNote = LoanCategoryCodec.encodeCategoryAndSubcategoryTags(
            userNote = "Late fee for installment",
            categoryId = LoanInstallmentPlanCodec.EXPENSE_LOAN_INSTALLMENTS_CATEGORY_ID,
            subcategoryId = "penalty_extra_fee"
        )
        assertTrue(
            repo.addTransaction(
                title = "Installment Late Penalty",
                amount = 1_500.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.OTHER,
                accountId = walletId,
                subcategory = "Penalty & Extra Fee",
                note = penaltyNote
            )
        )

        // Wallet deducted by 20,000 + 1,500 = 21,500
        assertEquals(78_500.0, db.accountDao().getAccountById(walletId)!!.balance, 0.001)

        val txs = db.transactionDao().getAllTransactionsOnce()
        assertEquals(2, txs.size)
        val loanCat = BuiltInCategoriesCatalog.defaultsFor(TransactionType.EXPENSE)
            .first { it.id == LoanInstallmentPlanCodec.EXPENSE_LOAN_INSTALLMENTS_CATEGORY_ID }

        txs.forEach { tx ->
            assertEquals(LoanInstallmentPlanCodec.EXPENSE_LOAN_INSTALLMENTS_CATEGORY_ID, LoanCategoryCodec.parseAnyCategoryId(tx.note))
            assertTrue("Down payment and penalty must count as ordinary expense", LoanCategoryCodec.countsAsOrdinaryExpense(tx, prefs))
            val resolvedSub = LoanCategoryCodec.resolveSubcategoryOption(
                category = loanCat,
                rawSub = tx.subcategory,
                taggedSubId = LoanCategoryCodec.parseSubcategoryId(tx.note)
            )
            assertNotNull(resolvedSub)
        }
        assertEquals(21_500.0, txs.filter { LoanCategoryCodec.countsAsOrdinaryExpense(it, prefs) }.sumOf { it.amount }, 0.001)
    }

    @Test
    fun installmentPayment_editAndDeleteUndo_restoreLoanBalanceInstallmentCountAndDueDateConsistently() = runBlocking {
        val walletId = db.accountDao().insertAccount(
            testAccount(name = "Main Wallet", type = AccountType.DEBIT_BANK, balance = 50_000.0, currencyCode = "BDT")
        )
        val firstDue = Calendar.getInstance().apply { set(2026, Calendar.APRIL, 10, 9, 0, 0) }.timeInMillis
        repo.createLoanInstallmentPlan(
            lenderName = "Sample Bank",
            amountReceived = 20_000.0,
            totalPayable = 24_000.0,
            monthlyInstallment = 6_000.0,
            totalInstallments = 4,
            dueDateMillis = firstDue,
            receivingWalletId = null,
            directToSeller = true,
            currencyCode = "BDT",
            loanSubcategoryKey = "bank_loan",
            expenseSubcategoryKey = "house"
        )
        var loan = db.loanDao().getAllLoansOnce().single()

        // Pay 1st installment (6,000)
        assertTrue(repo.payLoanInstallment(loan, 6_000.0, walletId))
        loan = db.loanDao().getAllLoansOnce().single()
        assertEquals(6_000.0, loan.paidAmount, 0.001)
        assertEquals(3, LoanInstallmentPlanCodec.parse(loan.note)!!.remainingInstallments)
        assertEquals(LoanInstallmentPlanCodec.advanceMonths(firstDue, 1), loan.dueDateMillis)

        // Edit that installment tx from 6,000 -> 12,000 (clears 2 installments instead of 1)
        val payTx = db.transactionDao().getAllTransactionsOnce().single()
        assertTrue(
            repo.updateTransaction(
                transactionId = payTx.id,
                title = payTx.title,
                amount = 12_000.0,
                type = TransactionType.EXPENSE,
                category = payTx.category,
                accountId = walletId,
                subcategory = payTx.subcategory,
                note = payTx.note,
                timestamp = payTx.timestamp,
                managedCategoryId = LoanInstallmentPlanCodec.EXPENSE_LOAN_INSTALLMENTS_CATEGORY_ID
            )
        )
        loan = db.loanDao().getAllLoansOnce().single()
        assertEquals(12_000.0, loan.paidAmount, 0.001)
        assertEquals(2, LoanInstallmentPlanCodec.parse(loan.note)!!.remainingInstallments)
        assertEquals(38_000.0, db.accountDao().getAccountById(walletId)!!.balance, 0.001)

        // Delete / Undo the installment tx -> restores loan paid=0, remainingInstallments=4, original due date, wallet=50,000
        val editedTx = db.transactionDao().getAllTransactionsOnce().single()
        repo.deleteTransaction(editedTx.id)
        loan = db.loanDao().getAllLoansOnce().single()
        assertEquals(0.0, loan.paidAmount, 0.001)
        assertEquals(24_000.0, loan.remainingAmount, 0.001)
        assertEquals(4, LoanInstallmentPlanCodec.parse(loan.note)!!.remainingInstallments)
        assertEquals(firstDue, loan.dueDateMillis)
        assertEquals(50_000.0, db.accountDao().getAccountById(walletId)!!.balance, 0.001)
    }

    @Test
    fun regularDebtRepayment_remainsExcludedFromOrdinaryExpense_whileInstallmentCountsInFull() = runBlocking {
        val walletId = db.accountDao().insertAccount(
            testAccount(name = "Wallet", type = AccountType.CASH, balance = 40_000.0, currencyCode = "BDT")
        )
        // Regular personal debt (NOT an installment plan)
        repo.addLoan(
            personName = "Sample Friend",
            loanType = LoanType.I_OWE,
            totalAmount = 5_000.0,
            note = "Personal borrow",
            dueDateMillis = null,
            currencyCode = "BDT"
        )
        val personalDebt = db.loanDao().getAllLoansOnce().single()
        assertTrue(repo.settleLoan(personalDebt, 5_000.0, walletId))

        val settlementTx = db.transactionDao().getAllTransactionsOnce().single()
        val prefs = UserPrefs()
        assertFalse(
            "Regular personal debt repayment must NOT count as ordinary expense",
            LoanCategoryCodec.countsAsOrdinaryExpense(settlementTx, prefs, listOf(personalDebt))
        )
    }

    // -------------------------------------------------------------------------
    // 3. REMITTANCE INCENTIVE ENGINE RULES
    // -------------------------------------------------------------------------

    @Test
    fun remittanceEngine_bangladeshLegalChannelsGet2Point5Percent_andInformalChannelGetsZero() {
        val now = Calendar.getInstance().apply { set(2026, Calendar.MARCH, 1, 12, 0, 0) }.timeInMillis

        // All 4 legal channels -> 2.5%
        listOf(
            RemittanceChannel.BANK_TRANSFER,
            RemittanceChannel.MOBILE_BANKING,
            RemittanceChannel.EXCHANGE_HOUSE,
            RemittanceChannel.CASH_PICKUP_BANK
        ).forEach { legalChannel ->
            val calc = RemittanceIncentiveEngine.evaluate(
                sourceAmount = 100.0,
                sourceCurrencyCode = "KWD",
                destCurrencyCode = "BDT",
                exchangeRate = 400.0,
                channel = legalChannel,
                transactionTimestampMillis = now
            )
            assertTrue("Channel $legalChannel must be eligible", calc.isEligible)
            assertEquals("BD", calc.destinationCountryCode)
            assertEquals(RemittanceIncentiveMode.PERCENTAGE, calc.appliedMode)
            assertEquals(2.5, calc.appliedRatePercent, 0.0001)
            assertEquals(40_000.0, calc.baseConvertedPrincipal, 0.001)
            assertEquals(1_000.0, calc.computedCashIncentive, 0.001)
            assertEquals(41_000.0, calc.totalCreditedToOwnDestWallet, 0.001)
        }

        // Informal / non-eligible channel -> 0%
        val informal = RemittanceIncentiveEngine.evaluate(
            sourceAmount = 100.0,
            sourceCurrencyCode = "KWD",
            destCurrencyCode = "BDT",
            exchangeRate = 400.0,
            channel = RemittanceChannel.INFORMAL_NON_ELIGIBLE,
            transactionTimestampMillis = now
        )
        assertFalse(informal.isEligible)
        assertEquals(RemittanceIneligibilityReason.INELIGIBLE_CHANNEL, informal.ineligibilityReason)
        assertEquals(0.0, informal.computedCashIncentive, 0.001)
        assertEquals(0.0, informal.effectiveRecordedIncomeIncentive, 0.001)
        assertEquals(40_000.0, informal.totalCreditedToOwnDestWallet, 0.001)
    }

    @Test
    fun remittanceEngine_supportsModesEffectiveDatesLimitsCapsManualOverrideAndRounding() {
        val jan2021 = Calendar.getInstance().apply { set(2021, Calendar.JANUARY, 15, 0, 0, 0) }.timeInMillis
        val jun2026 = Calendar.getInstance().apply { set(2026, Calendar.JUNE, 15, 0, 0, 0) }.timeInMillis
        val dec2027 = Calendar.getInstance().apply { set(2027, Calendar.DECEMBER, 15, 0, 0, 0) }.timeInMillis

        // 1) Before Bangladesh 2.5% effective date -> ineligible
        val beforeEffective = RemittanceIncentiveEngine.evaluate(
            sourceAmount = 100.0,
            sourceCurrencyCode = "USD",
            destCurrencyCode = "BDT",
            exchangeRate = 120.0,
            channel = RemittanceChannel.BANK_TRANSFER,
            transactionTimestampMillis = jan2021
        )
        assertFalse(beforeEffective.isEligible)
        assertEquals(RemittanceIneligibilityReason.OUTSIDE_EFFECTIVE_DATE, beforeEffective.ineligibilityReason)

        // 2) Custom rule with min/max eligible base, max cap, and effective window
        val cappedRule = RemittanceIncentiveRule(
            countryCode = "BD",
            destinationCurrencyCode = "BDT",
            mode = RemittanceIncentiveMode.PERCENTAGE,
            ratePercent = 2.5,
            effectiveFromMillis = RemittanceIncentiveEngine.BANGLADESH_2_5_EFFECTIVE_FROM_MILLIS,
            effectiveUntilMillis = Calendar.getInstance().apply { set(2027, Calendar.JANUARY, 1, 0, 0, 0) }.timeInMillis,
            minEligibleBaseAmount = 5_000.0,
            maxEligibleBaseAmount = 200_000.0,
            maxIncentiveCap = 3_000.0
        )
        // Below minimum (10 * 120 = 1,200 < 5,000)
        val belowMin = RemittanceIncentiveEngine.evaluate(
            sourceAmount = 10.0, sourceCurrencyCode = "USD", destCurrencyCode = "BDT",
            exchangeRate = 120.0, transactionTimestampMillis = jun2026, customRule = cappedRule
        )
        assertFalse(belowMin.isEligible)
        assertEquals(RemittanceIneligibilityReason.BELOW_MINIMUM_AMOUNT, belowMin.ineligibilityReason)

        // Above cap (2,000 * 120 = 240,000 -> eligibleBase capped to 200,000 -> 2.5% = 5,000 -> cash capped to 3,000)
        val capped = RemittanceIncentiveEngine.evaluate(
            sourceAmount = 2_000.0, sourceCurrencyCode = "USD", destCurrencyCode = "BDT",
            exchangeRate = 120.0, transactionTimestampMillis = jun2026, customRule = cappedRule
        )
        assertTrue(capped.isEligible)
        assertTrue(capped.wasCapped)
        assertEquals(3_000.0, capped.computedCashIncentive, 0.001)

        // After effectiveUntil -> ineligible
        val afterEffective = RemittanceIncentiveEngine.evaluate(
            sourceAmount = 500.0, sourceCurrencyCode = "USD", destCurrencyCode = "BDT",
            exchangeRate = 120.0, transactionTimestampMillis = dec2027, customRule = cappedRule
        )
        assertFalse(afterEffective.isEligible)
        assertEquals(RemittanceIneligibilityReason.OUTSIDE_EFFECTIVE_DATE, afterEffective.ineligibilityReason)

        // 3) FIXED_AMOUNT mode
        val fixedCalc = RemittanceIncentiveEngine.evaluate(
            sourceAmount = 500.0, sourceCurrencyCode = "USD", destCurrencyCode = "INR",
            exchangeRate = 84.0, transactionTimestampMillis = jun2026,
            manualOverride = RemittanceManualOverride(mode = RemittanceIncentiveMode.FIXED_AMOUNT, fixedAmount = 750.0)
        )
        assertTrue(fixedCalc.isEligible)
        assertTrue(fixedCalc.isManualOverride)
        assertEquals(750.0, fixedCalc.computedCashIncentive, 0.001)
        assertEquals(42_750.0, fixedCalc.totalCreditedToOwnDestWallet, 0.001)

        // 4) REWARD_POINTS mode -> never inflates cash income or destination wallet balance
        val pointsCalc = RemittanceIncentiveEngine.evaluate(
            sourceAmount = 100.0, sourceCurrencyCode = "USD", destCurrencyCode = "BDT",
            exchangeRate = 120.0, transactionTimestampMillis = jun2026,
            manualOverride = RemittanceManualOverride(mode = RemittanceIncentiveMode.REWARD_POINTS, rewardPoints = 250.0)
        )
        assertTrue(pointsCalc.isEligible)
        assertEquals(250.0, pointsCalc.rewardPointsEarned, 0.001)
        assertEquals(0.0, pointsCalc.computedCashIncentive, 0.001)
        assertEquals(0.0, pointsCalc.effectiveRecordedIncomeIncentive, 0.001)
        assertEquals(12_000.0, pointsCalc.totalCreditedToOwnDestWallet, 0.001)

        // 5) NONE override & currency rounding precision
        val noneCalc = RemittanceIncentiveEngine.evaluate(
            sourceAmount = 100.0, sourceCurrencyCode = "USD", destCurrencyCode = "BDT",
            exchangeRate = 120.0, transactionTimestampMillis = jun2026,
            manualOverride = RemittanceManualOverride(mode = RemittanceIncentiveMode.NONE)
        )
        assertFalse(noneCalc.isEligible)
        assertEquals(0.0, noneCalc.computedCashIncentive, 0.001)

        val roundedCalc = RemittanceIncentiveEngine.evaluate(
            sourceAmount = 33.33, sourceCurrencyCode = "USD", destCurrencyCode = "BDT",
            exchangeRate = 119.37, transactionTimestampMillis = jun2026
        )
        // 33.33 * 119.37 = 3978.6021 -> 3978.60; 2.5% = 99.465 -> 99.47
        assertEquals(3978.60, roundedCalc.baseConvertedPrincipal, 0.001)
        assertEquals(99.47, roundedCalc.computedCashIncentive, 0.001)
    }

    // -------------------------------------------------------------------------
    // 4. REMITTANCE REPOSITORY ACCOUNTING (OWN WALLET, FEE, INCOME INCENTIVE, EXTERNAL)
    // -------------------------------------------------------------------------

    @Test
    fun executeRemittanceTransfer_ownAccount_recordsPrincipalTransfer_separateIncentiveIncome_andSeparateFeeExpenseWithoutDoubleCounting() = runBlocking {
        val kwdWalletId = db.accountDao().insertAccount(
            testAccount(name = "KWD Bank", type = AccountType.DEBIT_BANK, balance = 1_000.0, currencyCode = "KWD")
        )
        val bdtWalletId = db.accountDao().insertAccount(
            testAccount(name = "BDT Bank", type = AccountType.DEBIT_BANK, balance = 10_000.0, currencyCode = "BDT")
        )

        val result = repo.executeRemittanceTransfer(
            fromAccountId = kwdWalletId,
            toAccountId = bdtWalletId,
            principalAmount = 100.0,
            conversionRate = 400.0,
            destCurrencyCode = "BDT",
            channel = RemittanceChannel.BANK_TRANSFER,
            subcategoryKey = "own_account",
            subcategoryLabel = "Own Account",
            transferFeeSourceCurrency = 2.5,
            incentiveActuallyReceived = true,
            note = "Monthly family remittance"
        )
        assertNotNull(result)
        assertEquals(40_000.0, result!!.baseConvertedPrincipal, 0.001)
        assertEquals(1_000.0, result.effectiveRecordedIncomeIncentive, 0.001)
        assertEquals(41_000.0, result.totalCreditedToOwnDestWallet, 0.001)

        // Source deducted exact principal + fee: 1,000 - 100 - 2.5 = 897.5 KWD
        assertEquals(897.5, db.accountDao().getAccountById(kwdWalletId)!!.balance, 0.001)
        // Destination credited exact principal + received incentive ONCE: 10,000 + 40,000 + 1,000 = 51,000 BDT
        assertEquals(51_000.0, db.accountDao().getAccountById(bdtWalletId)!!.balance, 0.001)

        val txs = db.transactionDao().getAllTransactionsOnce()
        assertEquals(3, txs.size)

        val transferTx = txs.single { it.type == TransactionType.TRANSFER }
        val incomeTx = txs.single { it.type == TransactionType.INCOME }
        val feeTx = txs.single { it.type == TransactionType.EXPENSE }

        // Principal is pure TRANSFER (NOT income, NOT expense)
        assertEquals(100.0, transferTx.amount, 0.001)
        assertEquals(bdtWalletId, transferTx.toAccountId)
        val prefs = UserPrefs()
        assertFalse(LoanCategoryCodec.countsAsOrdinaryIncome(transferTx, prefs))
        assertFalse(LoanCategoryCodec.countsAsOrdinaryExpense(transferTx, prefs))

        // Incentive is Income > Remittance & Family > Remittance Incentive (রেমিট্যান্স প্রণোদনা)
        assertEquals(1_000.0, incomeTx.amount, 0.001)
        assertEquals("BDT", incomeTx.currencyCode)
        assertEquals(RemittanceIncentiveEngine.INCOME_REMITTANCE_CATEGORY_ID, LoanCategoryCodec.parseAnyCategoryId(incomeTx.note))
        assertEquals(RemittanceIncentiveEngine.INCOME_REMITTANCE_INCENTIVE_SUBCAT_KEY, LoanCategoryCodec.parseSubcategoryId(incomeTx.note))
        assertTrue(LoanCategoryCodec.countsAsOrdinaryIncome(incomeTx, prefs))
        val remitIncomeCat = BuiltInCategoriesCatalog.defaultsFor(TransactionType.INCOME)
            .first { it.id == RemittanceIncentiveEngine.INCOME_REMITTANCE_CATEGORY_ID }
        val resolvedIncentiveSub = LoanCategoryCodec.resolveSubcategoryOption(
            category = remitIncomeCat,
            rawSub = incomeTx.subcategory,
            taggedSubId = LoanCategoryCodec.parseSubcategoryId(incomeTx.note)
        )
        assertNotNull(resolvedIncentiveSub)
        assertEquals("Remittance Incentive", resolvedIncentiveSub!!.label(AppLanguage.EN))
        assertEquals("রেমিট্যান্স প্রণোদনা", resolvedIncentiveSub.label(AppLanguage.BN))

        // Fee is separate Expense under exp_tax_fees_insurance
        assertEquals(2.5, feeTx.amount, 0.001)
        assertEquals("KWD", feeTx.currencyCode)
        assertEquals(RemittanceIncentiveEngine.EXPENSE_FEE_CATEGORY_ID, LoanCategoryCodec.parseAnyCategoryId(feeTx.note))
        assertTrue(LoanCategoryCodec.countsAsOrdinaryExpense(feeTx, prefs))
    }

    @Test
    fun executeRemittanceTransfer_whenIncentiveNotReceivedOrSentToOthers_neverRecordsPhantomIncome() = runBlocking {
        val kwdWalletId = db.accountDao().insertAccount(
            testAccount(name = "KWD Bank", type = AccountType.DEBIT_BANK, balance = 500.0, currencyCode = "KWD")
        )
        val bdtWalletId = db.accountDao().insertAccount(
            testAccount(name = "BDT Bank", type = AccountType.DEBIT_BANK, balance = 0.0, currencyCode = "BDT")
        )

        // Case A: Own account but incentiveActuallyReceived = false -> NO income tx, wallet gets principal only
        repo.executeRemittanceTransfer(
            fromAccountId = kwdWalletId,
            toAccountId = bdtWalletId,
            principalAmount = 50.0,
            conversionRate = 400.0,
            destCurrencyCode = "BDT",
            channel = RemittanceChannel.MOBILE_BANKING,
            incentiveActuallyReceived = false
        )
        assertEquals(20_000.0, db.accountDao().getAccountById(bdtWalletId)!!.balance, 0.001)
        assertTrue(db.transactionDao().getAllTransactionsOnce().none { it.type == TransactionType.INCOME })

        // Case B: External recipient (to others, toAccountId = null) with fee -> TRANSFER outflow + separate fee EXPENSE, NO income
        repo.executeRemittanceTransfer(
            fromAccountId = kwdWalletId,
            toAccountId = null,
            principalAmount = 100.0,
            conversionRate = 400.0,
            destCurrencyCode = "BDT",
            channel = RemittanceChannel.BANK_TRANSFER,
            subcategoryKey = "send_to_relative",
            subcategoryLabel = "Send to Relative",
            transferFeeSourceCurrency = 1.5,
            incentiveActuallyReceived = true
        )
        // KWD wallet: 500 - 50 - 100 - 1.5 = 348.5
        assertEquals(348.5, db.accountDao().getAccountById(kwdWalletId)!!.balance, 0.001)
        val extTx = db.transactionDao().getAllTransactionsOnce()
            .first { it.type == TransactionType.TRANSFER && it.toAccountId == null }
        assertTrue(RemittanceNoteCodec.isExternalRemittanceTransfer(extTx.note))
        val prefs = UserPrefs()
        assertFalse(LoanCategoryCodec.countsAsOrdinaryExpense(extTx, prefs))
        assertTrue(db.transactionDao().getAllTransactionsOnce().none { it.type == TransactionType.INCOME })
    }

    // -------------------------------------------------------------------------
    // 5. COMPOSE UI ROBOLECTRIC TESTS (EN & BN)
    // -------------------------------------------------------------------------

    @Test
    fun ui_smartTransactionModal_transferLoanReceived_createsDirectToSellerPlanCallback() {
        val accounts = listOf(
            testAccount(id = 1L, name = "Sample Cash", type = AccountType.CASH, balance = 5000.0, currencyCode = "BDT"),
            testAccount(id = 2L, name = "Sample Bank", type = AccountType.DEBIT_BANK, balance = 25000.0, currencyCode = "BDT")
        )
        var capturedLender = ""
        var capturedAmountReceived = 0.0
        var capturedTotalPayable = 0.0
        var capturedCount = 0
        var capturedDirect = false
        var capturedWalletId: Long? = -1L

        composeRule.setContent {
            AmarHisabTheme {
                SmartTransactionModal(
                    accounts = accounts,
                    initialMode = TransactionType.TRANSFER,
                    defaultAccountId = 1L,
                    autoOpenKeypad = false,
                    enableSubcategories = true,
                    hapticEnabled = false,
                    language = AppLanguage.EN,
                    strings = StringsProvider.get(AppLanguage.EN),
                    onDismiss = {},
                    onSaveExpenseOrIncome = { _, _, _, _, _, _, _, _ -> },
                    onExecuteTransfer = { _, _, _, _, _ -> },
                    onCreateLoanInstallmentPlan = { req ->
                        capturedLender = req.lenderName
                        capturedAmountReceived = req.amountReceived
                        capturedTotalPayable = req.totalPayable
                        capturedCount = req.totalInstallments
                        capturedDirect = req.directToSeller
                        capturedWalletId = req.receivingWalletId
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // Open Transfer category picker and select Loan Received (trf_loan_received)
        composeRule.onNodeWithTag("smart_tx_managed_cat_trf_loan_received").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("loan_plan_entry_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("loan_plan_accounting_notice").performScrollTo().assertIsDisplayed()

        // Enter amount received = 50000 via calculator keypad toggle & keypad
        composeRule.onNodeWithTag("calc_keypad_toggle_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        "50000".forEach { d ->
            composeRule.onNodeWithTag("calc_key_$d").performScrollTo().performClick()
        }
        composeRule.waitForIdle()

        // Choose Direct to Seller
        composeRule.onNodeWithTag("loan_plan_dest_seller").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("loan_plan_lender_input").performScrollTo().performTextInput("Sample Dealer")
        composeRule.onNodeWithTag("loan_plan_total_payable_input").performScrollTo().performTextInput("60000")
        composeRule.onNodeWithTag("loan_plan_count_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("loan_plan_count_input").performScrollTo().performTextInput("6")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tx_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("Sample Dealer", capturedLender)
        assertEquals(50_000.0, capturedAmountReceived, 0.001)
        assertEquals(60_000.0, capturedTotalPayable, 0.001)
        assertEquals(6, capturedCount)
        assertTrue(capturedDirect)
        assertNull(capturedWalletId)
    }

    @Test
    fun ui_smartTransactionModal_sendRemittance_livePreviewUpdatesForLegalVsInformalChannel_banglaLocalized() {
        val accounts = listOf(
            testAccount(id = 1L, name = "KWD Bank", type = AccountType.DEBIT_BANK, balance = 500.0, currencyCode = "KWD"),
            testAccount(id = 2L, name = "BDT Bank", type = AccountType.DEBIT_BANK, balance = 10_000.0, currencyCode = "BDT")
        )
        var capturedChannel: RemittanceChannel? = null
        var capturedFee = 0.0

        composeRule.setContent {
            AmarHisabTheme {
                SmartTransactionModal(
                    accounts = accounts,
                    initialMode = TransactionType.TRANSFER,
                    defaultAccountId = 1L,
                    autoOpenKeypad = false,
                    enableSubcategories = true,
                    hapticEnabled = false,
                    language = AppLanguage.BN,
                    strings = StringsProvider.get(AppLanguage.BN),
                    onDismiss = {},
                    onSaveExpenseOrIncome = { _, _, _, _, _, _, _, _ -> },
                    onExecuteTransfer = { _, _, _, _, _ -> },
                    onExecuteRemittanceTransfer = { req ->
                        capturedChannel = req.channel
                        capturedFee = req.transferFeeSourceCurrency
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // Select Transfer > Send Remittance
        composeRule.onNodeWithTag("smart_tx_managed_cat_trf_send_remittance").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("remittance_rules_section").assertIsDisplayed()

        // Enter principal 100 KWD & exchange rate 400
        composeRule.onNodeWithTag("calc_keypad_toggle_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        "100".forEach { d ->
            composeRule.onNodeWithTag("calc_key_$d").performScrollTo().performClick()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("transfer_rate_input").performScrollTo().performTextInput("400")
        composeRule.onNodeWithTag("remit_fee_input").performScrollTo().performTextInput("2")
        composeRule.waitForIdle()

        // Legal channel default shows BD 2.5% badge and incentive row
        composeRule.onNodeWithTag("remit_preview_rule_badge").performScrollTo().assertTextContains("BD", substring = true)
        composeRule.onNodeWithTag("remit_preview_incentive").performScrollTo().assertIsDisplayed()

        // Switching to Informal / Non-Eligible channel disables incentive and displays ineligibility reason
        composeRule.onNodeWithTag("remit_channel_informal_non_eligible").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("remit_preview_ineligible_reason").performScrollTo().assertIsDisplayed()

        // Switch back to Mobile Banking (MFS) legal channel and submit
        composeRule.onNodeWithTag("remit_channel_mobile_banking").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(RemittanceChannel.MOBILE_BANKING, capturedChannel)
        assertEquals(2.0, capturedFee, 0.001)
    }

    @Test
    fun ui_loanCardAndSettlementDialog_displayInstallmentPlanAndDefaultToOneInstallment() {
        val plan = LoanInstallmentPlan(
            amountReceived = 100_000.0,
            totalPayable = 120_000.0,
            monthlyInstallment = 10_000.0,
            totalInstallments = 12,
            remainingInstallments = 10,
            directToSeller = true,
            loanSubcategoryKey = "bank_loan",
            expenseSubcategoryKey = "car"
        )
        val loan = LoanEntity(
            id = 42L,
            personName = "Sample Auto EMI",
            loanType = LoanType.I_OWE,
            totalAmount = 120_000.0,
            paidAmount = 20_000.0,
            note = LoanInstallmentPlanCodec.encode("Car showroom EMI", plan),
            dueDateMillis = System.currentTimeMillis() + 86_400_000L * 15,
            currencyCode = "BDT"
        )
        val accounts = listOf(
            testAccount(id = 1L, name = "BDT Bank", type = AccountType.DEBIT_BANK, balance = 50_000.0, currencyCode = "BDT")
        )
        val fmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
        var settledAmount = 0.0
        val showDialog = androidx.compose.runtime.mutableStateOf(false)

        composeRule.setContent {
            AmarHisabTheme {
                LoanCurrencyEntryCard(
                    loan = loan,
                    language = AppLanguage.EN,
                    strings = StringsProvider.get(AppLanguage.EN),
                    dateFormatter = fmt,
                    onCardClick = {},
                    onSettle = { showDialog.value = true }
                )
                if (showDialog.value) {
                    LoanSettlementDialog(
                        loan = loan,
                        accounts = accounts,
                        marketSnapshot = com.example.data.market.MarketSnapshot.defaultReference(),
                        language = AppLanguage.EN,
                        strings = StringsProvider.get(AppLanguage.EN),
                        onConfirmSettle = { _, amt, _ -> settledAmount = amt },
                        onDismiss = { showDialog.value = false }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Card renders clean plan summary & Direct to Seller label (no raw [loan_plan:...] tags!)
        composeRule.onNodeWithTag("loan_card_installment_summary_42", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Car showroom EMI", useUnmergedTree = true).assertIsDisplayed()

        // Open settlement dialog and verify it shows installment expense notice & defaults to 1 installment (10,000), NOT full 100,000 remaining
        composeRule.runOnIdle { showDialog.value = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("loan_settle_installment_notice").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("loan_settle_one_installment_chip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("loan_settle_confirm_button").performClick()
        composeRule.waitForIdle()

        assertEquals(10_000.0, settledAmount, 0.001)
    }
}
