package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.UnifiedCategoryDetector
import com.example.data.local.AccountEntity
import com.example.data.local.AppDatabase
import com.example.data.model.AccountType
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.CategorySortMode
import com.example.data.model.ExpenseCategory
import com.example.data.model.LoanCategoryCodec
import com.example.data.model.LoanCategoryKind
import com.example.data.model.LoanType
import com.example.data.model.TransactionType
import com.example.data.repository.FinanceRepository
import com.example.localization.AppLanguage
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LoanCategoriesAndAutoDuesRobolectricTest {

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

    @Test
    fun localizedLoanCategoriesAndSubcategories_matchFinalizedBengaliAndEnglishCatalog() {
        val transfers = BuiltInCategoriesCatalog.defaultsFor(TransactionType.TRANSFER)

        val debtReceivables = transfers.firstOrNull { it.id == LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID }
        assertNotNull(debtReceivables)
        assertEquals("দেনা ও পাওনা", debtReceivables!!.label(AppLanguage.BN))
        assertEquals("Debt & Receivables", debtReceivables.label(AppLanguage.EN))
        assertEquals(
            listOf("ধার নেওয়া", "ধার পরিশোধ", "ধার দেওয়া", "পাওনা ফেরত"),
            debtReceivables.subcategories.map { it.label(AppLanguage.BN) }
        )
        assertEquals(
            listOf("Borrowed", "Debt Repaid", "Lent", "Loan Returned"),
            debtReceivables.subcategories.map { it.label(AppLanguage.EN) }
        )

        val loanReceived = transfers.firstOrNull { it.id == LoanCategoryCodec.LOAN_RECEIVED_TRANSFER_CATEGORY_ID }
        assertNotNull(loanReceived)
        assertEquals("ঋণ গ্রহণ", loanReceived!!.label(AppLanguage.BN))
        assertEquals("Loan Received", loanReceived.label(AppLanguage.EN))
        assertEquals(
            listOf("ব্যাংক ঋণ", "সমবায় ঋণ", "ব্যবসায়িক ঋণ", "ক্রেডিট কার্ড ঋণ", "অন্যান্য ঋণ"),
            loanReceived.subcategories.map { it.label(AppLanguage.BN) }
        )
        assertEquals(
            listOf("Bank Loan", "Cooperative Loan", "Business Loan", "Credit Card Loan", "Other Loan"),
            loanReceived.subcategories.map { it.label(AppLanguage.EN) }
        )

        // Verify Settings serial ordering places transfer debt/loan categories in user's exact custom sequence
        val customTransferOrder = listOf(
            LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID,
            LoanCategoryCodec.LOAN_RECEIVED_TRANSFER_CATEGORY_ID,
            "trf_wallet"
        )
        val orderedTransfers = BuiltInCategoriesCatalog.orderedMergedFor(
            type = TransactionType.TRANSFER,
            overrides = emptyList(),
            deletedIds = emptySet(),
            savedOrder = customTransferOrder,
            sortMode = CategorySortMode.CUSTOM
        )
        assertEquals(LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID, orderedTransfers[0].id)
        assertEquals(LoanCategoryCodec.LOAN_RECEIVED_TRANSFER_CATEGORY_ID, orderedTransfers[1].id)
        assertEquals("trf_wallet", orderedTransfers[2].id)
    }

    @Test
    fun giveLoanAndTakeLoan_updateWalletsAndAutoCreateOpenDues_whileRepaymentsStayManual() = runBlocking {
        val mfsWalletId = db.accountDao().insertAccount(
            AccountEntity(
                name = "bKash Personal",
                type = AccountType.MFS,
                balance = 15_000.0,
                bankOrProvider = "bKash",
                accountNumberLast4 = "8989",
                colorArgb = 0xFFE2136EL,
                currencyCode = "BDT"
            )
        )
        val kwdBankId = db.accountDao().insertAccount(
            AccountEntity(
                name = "KFH Salary",
                type = AccountType.DEBIT_BANK,
                balance = 500.0,
                bankOrProvider = "KFH",
                accountNumberLast4 = "4321",
                colorArgb = 0xFF16A34AL,
                currencyCode = "KWD"
            )
        )

        val lendTimestamp = 1_764_920_000_000L
        // 1. Give Loan ("ধার প্রদান") -> deducts source wallet & auto-creates open "পাওনা" (OWED_TO_ME)
        val giveSaved = repo.addTransaction(
            title = "রহিম ভাই (01992639898)",
            amount = 3_000.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.OTHER,
            subcategory = "মোবাইল ব্যাংকিং (MFS)",
            accountId = mfsWalletId,
            note = LoanCategoryCodec.encode("Ref: OWS100139171253", LoanCategoryCodec.GIVE_LOAN_CATEGORY_ID),
            timestamp = lendTimestamp
        )
        assertTrue(giveSaved)
        assertEquals(12_000.0, db.accountDao().getAccountById(mfsWalletId)!!.balance, 0.001)

        var loans = db.loanDao().getAllLoansOnce()
        assertEquals(1, loans.size)
        val receivable = loans.first()
        assertEquals(LoanType.OWED_TO_ME, receivable.loanType)
        assertEquals("রহিম ভাই (01992639898)", receivable.personName)
        assertEquals(3_000.0, receivable.totalAmount, 0.001)
        assertEquals(0.0, receivable.paidAmount, 0.001)
        assertFalse(receivable.isSettled)
        assertEquals("BDT", receivable.currencyCode)
        assertEquals(lendTimestamp, receivable.createdAt)
        assertTrue(receivable.note.contains("bKash Personal"))
        assertTrue(receivable.note.contains("8989"))
        assertTrue(receivable.note.contains("Ref: OWS100139171253"))
        assertFalse("Internal metadata tag must never leak into loan note", receivable.note.contains("[loan_cat:"))

        // 2. Take Loan ("ধার গ্রহণ") -> credits selected wallet & auto-creates open "দেনা" (I_OWE)
        val borrowTimestamp = 1_764_925_000_000L
        val takeSaved = repo.addTransaction(
            title = "Karim Vai",
            amount = 120.500,
            type = TransactionType.INCOME,
            category = ExpenseCategory.OTHER,
            subcategory = "Bank / Card",
            accountId = kwdBankId,
            note = LoanCategoryCodec.encode("Urgent medical need", LoanCategoryCodec.TAKE_LOAN_CATEGORY_ID),
            timestamp = borrowTimestamp
        )
        assertTrue(takeSaved)
        assertEquals(620.500, db.accountDao().getAccountById(kwdBankId)!!.balance, 0.001)

        loans = db.loanDao().getAllLoansOnce()
        assertEquals(2, loans.size)
        val payable = loans.first { it.loanType == LoanType.I_OWE }
        assertEquals("Karim Vai", payable.personName)
        assertEquals(120.500, payable.totalAmount, 0.001)
        assertEquals(0.0, payable.paidAmount, 0.001)
        assertFalse(payable.isSettled)
        assertEquals("KWD", payable.currencyCode)
        assertEquals(borrowTimestamp, payable.createdAt)
        assertTrue(payable.note.contains("KFH Salary"))
        assertTrue(payable.note.contains("Urgent medical need"))

        // 3. Loan Received ("পাওনা ফেরত") -> credits wallet cleanly WITHOUT auto-settling or deleting Receivable
        val returnSaved = repo.addTransaction(
            title = "রহিম ভাই",
            amount = 1_500.0,
            type = TransactionType.INCOME,
            category = ExpenseCategory.OTHER,
            subcategory = "MFS-এ ফেরত",
            accountId = mfsWalletId,
            note = LoanCategoryCodec.encode("Partial return via bKash", LoanCategoryCodec.LOAN_RECEIVED_CATEGORY_ID),
            timestamp = borrowTimestamp + 10_000L
        )
        assertTrue(returnSaved)
        assertEquals(13_500.0, db.accountDao().getAccountById(mfsWalletId)!!.balance, 0.001)

        // 4. Loan Repaid ("ধার শোধ") -> deducts wallet cleanly WITHOUT auto-settling or deleting Payable
        val repaidSaved = repo.addTransaction(
            title = "Karim Vai",
            amount = 50.000,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.OTHER,
            subcategory = "From Bank / Card",
            accountId = kwdBankId,
            note = LoanCategoryCodec.encode("First installment", LoanCategoryCodec.LOAN_REPAID_CATEGORY_ID),
            timestamp = borrowTimestamp + 20_000L
        )
        assertTrue(repaidSaved)
        assertEquals(570.500, db.accountDao().getAccountById(kwdBankId)!!.balance, 0.001)

        // Verify both original open Dues records remain untouched & unsettled for manual settlement
        val loansAfterRepayments = db.loanDao().getAllLoansOnce()
        assertEquals(2, loansAfterRepayments.size)
        val unchangedReceivable = loansAfterRepayments.first { it.id == receivable.id }
        val unchangedPayable = loansAfterRepayments.first { it.id == payable.id }
        assertEquals(0.0, unchangedReceivable.paidAmount, 0.001)
        assertFalse(unchangedReceivable.isSettled)
        assertEquals(0.0, unchangedPayable.paidAmount, 0.001)
        assertFalse(unchangedPayable.isSettled)
    }

    @Test
    fun unifiedCategoryDetector_detectsAllFourLoanCategoriesInBengaliAndEnglish() {
        assertEquals(
            TransactionType.EXPENSE,
            UnifiedCategoryDetector.detectTransactionType("রহিম ভাইকে ৫০০০ টাকা ধার প্রদান করেছি")
        )
        assertEquals(
            LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID,
            UnifiedCategoryDetector.detectCategory("রহিম ভাইকে ধার প্রদান", TransactionType.EXPENSE).managedCategory.id
        )
        assertEquals(
            TransactionType.INCOME,
            UnifiedCategoryDetector.detectTransactionType("করিমের কাছ থেকে ১০০০০ টাকা ধার গ্রহণ")
        )
        assertEquals(
            LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID,
            UnifiedCategoryDetector.detectCategory("Take Loan from Karim", TransactionType.INCOME).managedCategory.id
        )
        assertEquals(
            LoanCategoryCodec.LOAN_RECEIVED_TRANSFER_CATEGORY_ID,
            UnifiedCategoryDetector.detectCategory("Bank Loan received", TransactionType.TRANSFER).managedCategory.id
        )
        assertEquals(
            TransactionType.INCOME,
            UnifiedCategoryDetector.detectTransactionType("রহিমের কাছ থেকে পাওনা ফেরত পেলাম ৩০০০ টাকা")
        )
        assertEquals(
            LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID,
            UnifiedCategoryDetector.detectCategory("পাওনা ফেরত MFS-এ ফেরত", TransactionType.INCOME).managedCategory.id
        )
        assertEquals(
            TransactionType.EXPENSE,
            UnifiedCategoryDetector.detectTransactionType("করিমকে ৫০০০ টাকা ধার শোধ করলাম")
        )
        assertEquals(
            LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID,
            UnifiedCategoryDetector.detectCategory("Loan Repaid to Karim", TransactionType.EXPENSE).managedCategory.id
        )
        assertEquals(
            LoanCategoryKind.GIVE_LOAN,
            LoanCategoryCodec.resolveKind(
                type = TransactionType.EXPENSE,
                title = "Friend",
                subcategory = "ব্যাংক / কার্ড",
                note = LoanCategoryCodec.encode("Urgent", LoanCategoryCodec.GIVE_LOAN_CATEGORY_ID)
            )
        )
        assertEquals(
            LoanCategoryKind.GIVE_LOAN,
            LoanCategoryCodec.resolveKind(
                type = TransactionType.TRANSFER,
                title = "Friend",
                subcategory = "Lent",
                note = LoanCategoryCodec.encode("Urgent", LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID)
            )
        )
        assertEquals(
            LoanCategoryKind.TAKE_LOAN,
            LoanCategoryCodec.resolveKind(
                type = TransactionType.TRANSFER,
                title = "Bank",
                subcategory = "Bank Loan",
                note = LoanCategoryCodec.encode("Disbursed", LoanCategoryCodec.LOAN_RECEIVED_TRANSFER_CATEGORY_ID)
            )
        )
    }
}
