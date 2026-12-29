package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AccountEntity
import com.example.data.local.AppDatabase
import com.example.data.local.CategoryBudgetEntity
import com.example.data.local.LoanEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.AccountBalanceGuard
import com.example.data.model.AccountNameResolver
import com.example.data.model.AccountType
import com.example.data.model.ExpenseCategory
import com.example.data.model.LoanType
import com.example.data.model.TransactionType
import com.example.data.model.TransferConversionCalculator
import com.example.data.model.TransferNoteCodec
import kotlinx.coroutines.flow.Flow

class FinanceRepository(val db: AppDatabase) {
    private val accountDao = db.accountDao()
    private val transactionDao = db.transactionDao()
    private val goalDao = db.savingsGoalDao()
    private val loanDao = db.loanDao()
    private val categoryBudgetDao = db.categoryBudgetDao()

    val accounts: Flow<List<AccountEntity>> = accountDao.observeAllAccounts()
    val transactions: Flow<List<TransactionEntity>> = transactionDao.observeAllTransactions()
    val goals: Flow<List<SavingsGoalEntity>> = goalDao.observeAllGoals()
    val loans: Flow<List<LoanEntity>> = loanDao.observeAllLoans()
    val categoryBudgets: Flow<List<CategoryBudgetEntity>> = categoryBudgetDao.observeAllCategoryBudgets()

    suspend fun addAccount(account: AccountEntity): Long {
        val normalized = AccountNameResolver.normalizeAccountForSave(account)
        return accountDao.insertAccount(
            normalized.copy(balance = AccountBalanceGuard.clampNonNegative(normalized.balance))
        )
    }

    suspend fun updateAccount(account: AccountEntity) {
        val normalized = AccountNameResolver.normalizeAccountForSave(account)
        accountDao.updateAccount(
            normalized.copy(balance = AccountBalanceGuard.clampNonNegative(normalized.balance))
        )
    }

    suspend fun deleteAccount(accountId: Long) = accountDao.deleteAccountById(accountId)

    suspend fun addTransaction(
        title: String,
        amount: Double,
        type: TransactionType,
        category: ExpenseCategory,
        subcategory: String = "",
        accountId: Long,
        note: String = "",
        timestamp: Long = System.currentTimeMillis(),
        managedCategoryId: String? = null
    ): Boolean {
        if (amount <= 0.0 || !amount.isFinite()) return false
        return db.withTransaction {
            val account = accountDao.getAccountById(accountId) ?: return@withTransaction false
            if (type == TransactionType.EXPENSE &&
                AccountBalanceGuard.isInsufficientForDeduction(account, amount)
            ) {
                return@withTransaction false
            }
            val resolvedLoanKind = com.example.data.model.LoanCategoryCodec.resolveKind(
                type = type,
                title = title,
                subcategory = subcategory,
                note = note,
                managedCategoryId = managedCategoryId
            )
            val persistedNote = when {
                resolvedLoanKind != null ->
                    com.example.data.model.LoanCategoryCodec.encode(note, resolvedLoanKind.categoryId)
                !managedCategoryId.isNullOrBlank() ->
                    com.example.data.model.LoanCategoryCodec.encodeCategoryTag(note, managedCategoryId)
                else -> note.trim()
            }
            transactionDao.insertTransaction(
                TransactionEntity(
                    title = title.trim(),
                    amount = amount,
                    type = type,
                    category = category,
                    subcategory = subcategory.trim(),
                    accountId = accountId,
                    note = persistedNote,
                    timestamp = timestamp,
                    currencyCode = account.currencyCode
                )
            )
            val updatedBalance = when {
                account.type == AccountType.CREDIT_CARD && type == TransactionType.EXPENSE ->
                    AccountBalanceGuard.clampNonNegative(account.balance + amount)
                account.type == AccountType.CREDIT_CARD && type == TransactionType.INCOME ->
                    AccountBalanceGuard.deductOrZero(account.balance, amount)
                type == TransactionType.EXPENSE ->
                    AccountBalanceGuard.deductOrZero(account.balance, amount)
                type == TransactionType.INCOME ->
                    AccountBalanceGuard.clampNonNegative(AccountBalanceGuard.clampNonNegative(account.balance) + amount)
                else -> AccountBalanceGuard.clampNonNegative(account.balance)
            }
            accountDao.updateAccount(account.copy(balance = updatedBalance))

            // Automatically create an open "পাওনা" (Receivable) on Give Loan ("ধার প্রদান")
            // or open "দেনা" (Payable) on Take Loan ("ধার গ্রহণ").
            // Never auto-delete or auto-settle on Loan Received ("পাওনা ফেরত") or Loan Repaid ("ধার শোধ").
            if (resolvedLoanKind != null && resolvedLoanKind.createsOpenLoanRecord) {
                val autoLoan = com.example.data.model.LoanCategoryCodec.buildAutoLoanEntity(
                    kind = resolvedLoanKind,
                    title = title,
                    amount = amount,
                    subcategory = subcategory,
                    note = persistedNote,
                    account = account,
                    timestamp = timestamp
                )
                if (autoLoan != null) {
                    loanDao.insertLoan(autoLoan)
                }
            }
            true
        }
    }

    suspend fun transferFunds(
        fromAccountId: Long,
        toAccountId: Long,
        amount: Double,
        note: String,
        timestamp: Long = System.currentTimeMillis(),
        conversionRate: Double = 1.0,
        adjustmentPercent: Double = 0.0,
        fixedAdjustmentAmount: Double = 0.0
    ): Boolean {
        if (amount <= 0.0 || !amount.isFinite() || fromAccountId == toAccountId) return false
        return db.withTransaction {
            val fromAcc = accountDao.getAccountById(fromAccountId) ?: return@withTransaction false
            val toAcc = accountDao.getAccountById(toAccountId) ?: return@withTransaction false
            if (AccountBalanceGuard.isInsufficientForDeduction(fromAcc, amount)) {
                return@withTransaction false
            }
            val breakdown = TransferConversionCalculator.calculate(
                sourceAmount = amount,
                sourceCurrencyCode = fromAcc.currencyCode,
                destCurrencyCode = toAcc.currencyCode,
                exchangeRate = conversionRate,
                adjustmentPercent = adjustmentPercent,
                fixedAdjustmentAmount = fixedAdjustmentAmount
            )
            val creditedAmount = breakdown.finalCreditedAmount

            val updatedFromBalance = if (fromAcc.type == AccountType.CREDIT_CARD) {
                AccountBalanceGuard.clampNonNegative(fromAcc.balance + amount)
            } else {
                AccountBalanceGuard.deductOrZero(fromAcc.balance, amount)
            }

            val updatedToBalance = if (toAcc.type == AccountType.CREDIT_CARD) {
                AccountBalanceGuard.deductOrZero(toAcc.balance, creditedAmount)
            } else {
                AccountBalanceGuard.clampNonNegative(AccountBalanceGuard.clampNonNegative(toAcc.balance) + creditedAmount)
            }

            accountDao.updateAccount(fromAcc.copy(balance = updatedFromBalance))
            accountDao.updateAccount(toAcc.copy(balance = updatedToBalance))

            val allAccounts = accountDao.getAllAccountsOnce()
            val routeTitle = AccountNameResolver.formatTransferRouteTitle(
                fromAccount = fromAcc,
                toAccount = toAcc,
                allAccounts = allAccounts
            )
            val transferNote = TransferNoteCodec.encode(
                userNote = note,
                sourceCurrencyCode = fromAcc.currencyCode,
                destCurrencyCode = toAcc.currencyCode,
                exchangeRate = breakdown.exchangeRate,
                receivedAmount = breakdown.finalCreditedAmount,
                adjustmentPercent = breakdown.adjustmentPercent,
                fixedAdjustmentAmount = breakdown.fixedAdjustmentAmount
            )

            transactionDao.insertTransaction(
                TransactionEntity(
                    title = routeTitle,
                    amount = amount,
                    type = TransactionType.TRANSFER,
                    category = ExpenseCategory.TRANSFER,
                    subcategory = "Wallet Transfer",
                    accountId = fromAccountId,
                    toAccountId = toAccountId,
                    note = transferNote,
                    timestamp = timestamp,
                    currencyCode = fromAcc.currencyCode
                )
            )
            true
        }
    }

    suspend fun deleteTransaction(transactionId: Long) {
        db.withTransaction {
            val tx = transactionDao.getTransactionById(transactionId) ?: return@withTransaction
            val source = accountDao.getAccountById(tx.accountId)
            val isLoanDisbursement = com.example.data.model.LoanInstallmentPlanCodec.isLoanDisbursementTx(tx)
            if (source != null) {
                val restored = when {
                    isLoanDisbursement ->
                        if (source.type == AccountType.CREDIT_CARD) AccountBalanceGuard.clampNonNegative(source.balance + tx.amount)
                        else AccountBalanceGuard.deductOrZero(source.balance, tx.amount)
                    tx.type == TransactionType.EXPENSE ->
                        if (source.type == AccountType.CREDIT_CARD) AccountBalanceGuard.deductOrZero(source.balance, tx.amount)
                        else AccountBalanceGuard.clampNonNegative(AccountBalanceGuard.clampNonNegative(source.balance) + tx.amount)
                    tx.type == TransactionType.INCOME ->
                        if (source.type == AccountType.CREDIT_CARD) AccountBalanceGuard.clampNonNegative(source.balance + tx.amount)
                        else AccountBalanceGuard.deductOrZero(source.balance, tx.amount)
                    else ->
                        if (source.type == AccountType.CREDIT_CARD) AccountBalanceGuard.deductOrZero(source.balance, tx.amount)
                        else AccountBalanceGuard.clampNonNegative(AccountBalanceGuard.clampNonNegative(source.balance) + tx.amount)
                }
                accountDao.updateAccount(source.copy(balance = restored))
            }
            if (tx.type == TransactionType.TRANSFER && tx.toAccountId != null) {
                val dest = accountDao.getAccountById(tx.toAccountId)
                if (dest != null) {
                    val parsedTransfer = TransferNoteCodec.parse(tx, dest)
                    val destReversalAmount = if (parsedTransfer != null && parsedTransfer.isRecordedRate) {
                        parsedTransfer.receivedAmount
                    } else {
                        tx.amount
                    }
                    val restoredDest = if (dest.type == AccountType.CREDIT_CARD) {
                        AccountBalanceGuard.clampNonNegative(dest.balance + destReversalAmount)
                    } else {
                        AccountBalanceGuard.deductOrZero(dest.balance, destReversalAmount)
                    }
                    accountDao.updateAccount(dest.copy(balance = restoredDest))
                }
            }
            // If deleting an installment payment expense, atomically restore the linked loan/installment plan
            val installmentRef = com.example.data.model.LoanInstallmentPlanCodec.parseInstallmentPaymentRef(tx.note)
            if (installmentRef != null) {
                val linkedLoan = loanDao.getAllLoansOnce().firstOrNull { it.id == installmentRef.loanId }
                if (linkedLoan != null) {
                    val restoredLoan = com.example.data.model.LoanInstallmentPlanCodec.reverseInstallmentPayment(
                        loan = linkedLoan,
                        ref = installmentRef
                    )
                    if (restoredLoan != null) {
                        loanDao.updateLoan(restoredLoan)
                    }
                }
            }
            transactionDao.deleteTransactionById(transactionId)
        }
    }

    suspend fun updateTransaction(
        transactionId: Long,
        title: String,
        amount: Double,
        type: TransactionType,
        category: ExpenseCategory,
        subcategory: String = "",
        accountId: Long,
        note: String = "",
        timestamp: Long = System.currentTimeMillis(),
        managedCategoryId: String? = null
    ): Boolean {
        if (amount <= 0.0 || !amount.isFinite() || type == TransactionType.TRANSFER) return false
        return db.withTransaction {
            val oldTx = transactionDao.getTransactionById(transactionId) ?: return@withTransaction false
            val workingAccounts = linkedMapOf<Long, AccountEntity>()

            suspend fun loadAccount(id: Long): AccountEntity? {
                return workingAccounts[id] ?: accountDao.getAccountById(id)?.also {
                    workingAccounts[id] = it
                }
            }

            // 1. Reverse previous transaction's balance effect in memory
            loadAccount(oldTx.accountId)?.let { oldSource ->
                val restored = when (oldTx.type) {
                    TransactionType.EXPENSE, TransactionType.TRANSFER ->
                        if (oldSource.type == AccountType.CREDIT_CARD) AccountBalanceGuard.deductOrZero(oldSource.balance, oldTx.amount)
                        else AccountBalanceGuard.clampNonNegative(AccountBalanceGuard.clampNonNegative(oldSource.balance) + oldTx.amount)
                    TransactionType.INCOME ->
                        if (oldSource.type == AccountType.CREDIT_CARD) AccountBalanceGuard.clampNonNegative(oldSource.balance + oldTx.amount)
                        else AccountBalanceGuard.deductOrZero(oldSource.balance, oldTx.amount)
                }
                workingAccounts[oldSource.id] = oldSource.copy(balance = restored)
            }
            if (oldTx.type == TransactionType.TRANSFER && oldTx.toAccountId != null) {
                loadAccount(oldTx.toAccountId)?.let { oldDest ->
                    val parsedOld = TransferNoteCodec.parse(oldTx, oldDest)
                    val destReversalAmount = if (parsedOld != null && parsedOld.isRecordedRate) {
                        parsedOld.receivedAmount
                    } else {
                        oldTx.amount
                    }
                    val restoredDest = if (oldDest.type == AccountType.CREDIT_CARD) {
                        AccountBalanceGuard.clampNonNegative(oldDest.balance + destReversalAmount)
                    } else {
                        AccountBalanceGuard.deductOrZero(oldDest.balance, destReversalAmount)
                    }
                    workingAccounts[oldDest.id] = oldDest.copy(balance = restoredDest)
                }
            }

            // 2. Validate & apply new transaction effect against restored balances
            val targetAcc = loadAccount(accountId) ?: return@withTransaction false
            if (type == TransactionType.EXPENSE &&
                AccountBalanceGuard.isInsufficientForDeduction(targetAcc, amount)
            ) {
                return@withTransaction false
            }

            val updatedBalance = when {
                targetAcc.type == AccountType.CREDIT_CARD && type == TransactionType.EXPENSE ->
                    AccountBalanceGuard.clampNonNegative(targetAcc.balance + amount)
                targetAcc.type == AccountType.CREDIT_CARD && type == TransactionType.INCOME ->
                    AccountBalanceGuard.deductOrZero(targetAcc.balance, amount)
                type == TransactionType.EXPENSE ->
                    AccountBalanceGuard.deductOrZero(targetAcc.balance, amount)
                type == TransactionType.INCOME ->
                    AccountBalanceGuard.clampNonNegative(AccountBalanceGuard.clampNonNegative(targetAcc.balance) + amount)
                else -> AccountBalanceGuard.clampNonNegative(targetAcc.balance)
            }
            workingAccounts[targetAcc.id] = targetAcc.copy(balance = updatedBalance)

            val resolvedLoanKind = com.example.data.model.LoanCategoryCodec.resolveKind(
                type = type,
                title = title,
                subcategory = subcategory,
                note = note,
                managedCategoryId = managedCategoryId
            )
            var persistedNote = when {
                resolvedLoanKind != null ->
                    com.example.data.model.LoanCategoryCodec.encode(note, resolvedLoanKind.categoryId)
                !managedCategoryId.isNullOrBlank() ->
                    com.example.data.model.LoanCategoryCodec.encodeCategoryTag(note, managedCategoryId)
                else -> note.trim()
            }

            // Maintain linked loan/installment consistency when editing an installment payment transaction
            val oldInstallmentRef = com.example.data.model.LoanInstallmentPlanCodec.parseInstallmentPaymentRef(oldTx.note)
            if (oldInstallmentRef != null) {
                val linkedLoan = loanDao.getAllLoansOnce().firstOrNull { it.id == oldInstallmentRef.loanId }
                if (linkedLoan != null) {
                    val reversedLoan = com.example.data.model.LoanInstallmentPlanCodec.reverseInstallmentPayment(
                        loan = linkedLoan,
                        ref = oldInstallmentRef
                    )
                    if (reversedLoan != null) {
                        val effectiveLoanDelta = if (oldTx.amount > 0.0005 && !targetAcc.currencyCode.equals(reversedLoan.currencyCode, ignoreCase = true)) {
                            amount * (oldInstallmentRef.appliedAmountLoanCurrency / oldTx.amount)
                        } else {
                            amount
                        }
                        val reapplied = com.example.data.model.LoanInstallmentPlanCodec.applyInstallmentPayment(
                            loan = reversedLoan,
                            paymentAmountLoanCurrency = effectiveLoanDelta
                        )
                        if (reapplied != null) {
                            loanDao.updateLoan(reapplied.updatedLoan)
                            persistedNote = com.example.data.model.LoanInstallmentPlanCodec.encodeInstallmentPaymentRef(
                                note = persistedNote,
                                ref = com.example.data.model.InstallmentPaymentTxRef(
                                    loanId = linkedLoan.id,
                                    appliedAmountLoanCurrency = reapplied.appliedAmountLoanCurrency,
                                    installmentsCleared = reapplied.installmentsCleared,
                                    previousDueDateMillis = reapplied.previousDueDateMillis,
                                    previousPartialPaid = reapplied.previousPartialPaid
                                )
                            )
                        } else {
                            loanDao.updateLoan(reversedLoan)
                        }
                    }
                }
            }

            // 3. Commit updated accounts and transaction row atomically
            workingAccounts.values.forEach { accountDao.updateAccount(it) }
            transactionDao.updateTransaction(
                oldTx.copy(
                    title = title.trim(),
                    amount = amount,
                    type = type,
                    category = category,
                    subcategory = subcategory.trim(),
                    accountId = accountId,
                    toAccountId = null,
                    note = persistedNote,
                    timestamp = timestamp,
                    currencyCode = targetAcc.currencyCode
                )
            )
            true
        }
    }

    suspend fun updateTransferTransaction(
        transactionId: Long,
        fromAccountId: Long,
        toAccountId: Long,
        amount: Double,
        note: String,
        timestamp: Long = System.currentTimeMillis(),
        conversionRate: Double = 1.0,
        adjustmentPercent: Double = 0.0,
        fixedAdjustmentAmount: Double = 0.0
    ): Boolean {
        if (amount <= 0.0 || !amount.isFinite() || fromAccountId == toAccountId) return false
        return db.withTransaction {
            val oldTx = transactionDao.getTransactionById(transactionId) ?: return@withTransaction false
            val workingAccounts = linkedMapOf<Long, AccountEntity>()

            suspend fun loadAccount(id: Long): AccountEntity? {
                return workingAccounts[id] ?: accountDao.getAccountById(id)?.also {
                    workingAccounts[id] = it
                }
            }

            // 1. Reverse previous transaction's balance effect in memory
            loadAccount(oldTx.accountId)?.let { oldSource ->
                val restored = when (oldTx.type) {
                    TransactionType.EXPENSE, TransactionType.TRANSFER ->
                        if (oldSource.type == AccountType.CREDIT_CARD) AccountBalanceGuard.deductOrZero(oldSource.balance, oldTx.amount)
                        else AccountBalanceGuard.clampNonNegative(AccountBalanceGuard.clampNonNegative(oldSource.balance) + oldTx.amount)
                    TransactionType.INCOME ->
                        if (oldSource.type == AccountType.CREDIT_CARD) AccountBalanceGuard.clampNonNegative(oldSource.balance + oldTx.amount)
                        else AccountBalanceGuard.deductOrZero(oldSource.balance, oldTx.amount)
                }
                workingAccounts[oldSource.id] = oldSource.copy(balance = restored)
            }
            if (oldTx.type == TransactionType.TRANSFER && oldTx.toAccountId != null) {
                loadAccount(oldTx.toAccountId)?.let { oldDest ->
                    val parsedOld = TransferNoteCodec.parse(oldTx, oldDest)
                    val destReversalAmount = if (parsedOld != null && parsedOld.isRecordedRate) {
                        parsedOld.receivedAmount
                    } else {
                        oldTx.amount
                    }
                    val restoredDest = if (oldDest.type == AccountType.CREDIT_CARD) {
                        AccountBalanceGuard.clampNonNegative(oldDest.balance + destReversalAmount)
                    } else {
                        AccountBalanceGuard.deductOrZero(oldDest.balance, destReversalAmount)
                    }
                    workingAccounts[oldDest.id] = oldDest.copy(balance = restoredDest)
                }
            }

            // 2. Validate & apply updated transfer
            val fromAcc = loadAccount(fromAccountId) ?: return@withTransaction false
            val toAcc = loadAccount(toAccountId) ?: return@withTransaction false
            if (AccountBalanceGuard.isInsufficientForDeduction(fromAcc, amount)) {
                return@withTransaction false
            }

            val breakdown = TransferConversionCalculator.calculate(
                sourceAmount = amount,
                sourceCurrencyCode = fromAcc.currencyCode,
                destCurrencyCode = toAcc.currencyCode,
                exchangeRate = conversionRate,
                adjustmentPercent = adjustmentPercent,
                fixedAdjustmentAmount = fixedAdjustmentAmount
            )
            val creditedAmount = breakdown.finalCreditedAmount

            val updatedFromBalance = if (fromAcc.type == AccountType.CREDIT_CARD) {
                AccountBalanceGuard.clampNonNegative(fromAcc.balance + amount)
            } else {
                AccountBalanceGuard.deductOrZero(fromAcc.balance, amount)
            }
            val updatedToBalance = if (toAcc.type == AccountType.CREDIT_CARD) {
                AccountBalanceGuard.deductOrZero(toAcc.balance, creditedAmount)
            } else {
                AccountBalanceGuard.clampNonNegative(AccountBalanceGuard.clampNonNegative(toAcc.balance) + creditedAmount)
            }
            workingAccounts[fromAcc.id] = fromAcc.copy(balance = updatedFromBalance)
            workingAccounts[toAcc.id] = toAcc.copy(balance = updatedToBalance)

            val allAccounts = accountDao.getAllAccountsOnce()
            val routeTitle = AccountNameResolver.formatTransferRouteTitle(
                fromAccount = fromAcc,
                toAccount = toAcc,
                allAccounts = allAccounts
            )
            val transferNote = TransferNoteCodec.encode(
                userNote = note,
                sourceCurrencyCode = fromAcc.currencyCode,
                destCurrencyCode = toAcc.currencyCode,
                exchangeRate = breakdown.exchangeRate,
                receivedAmount = breakdown.finalCreditedAmount,
                adjustmentPercent = breakdown.adjustmentPercent,
                fixedAdjustmentAmount = breakdown.fixedAdjustmentAmount
            )

            // 3. Commit atomically
            workingAccounts.values.forEach { accountDao.updateAccount(it) }
            transactionDao.updateTransaction(
                oldTx.copy(
                    title = routeTitle,
                    amount = amount,
                    type = TransactionType.TRANSFER,
                    category = ExpenseCategory.TRANSFER,
                    subcategory = "Wallet Transfer",
                    accountId = fromAccountId,
                    toAccountId = toAccountId,
                    note = transferNote,
                    timestamp = timestamp,
                    currencyCode = fromAcc.currencyCode
                )
            )
            true
        }
    }

    suspend fun addSavingsGoal(
        name: String,
        targetAmount: Double,
        dueDateMillis: Long?,
        colorArgb: Long,
        currencyCode: String = "BDT"
    ) {
        if (name.isBlank() || targetAmount <= 0.0) return
        val normalizedCurrency = com.example.data.model.AppCurrency.fromCode(currencyCode).code
        goalDao.insertGoal(
            SavingsGoalEntity(
                name = name.trim(),
                targetAmount = targetAmount,
                savedAmount = 0.0,
                dueDateMillis = dueDateMillis,
                colorArgb = colorArgb,
                currencyCode = normalizedCurrency
            )
        )
    }

    suspend fun fundGoalFromWallet(
        goal: SavingsGoalEntity,
        amount: Double,
        walletId: Long,
        conversionRate: Double = 1.0
    ): Boolean {
        if (amount <= 0.0 || !amount.isFinite()) return false
        val safeRate = if (conversionRate.isFinite() && conversionRate > 0.0) conversionRate else 1.0
        val walletDebitAmount = amount * safeRate
        return db.withTransaction {
            val account = accountDao.getAccountById(walletId) ?: return@withTransaction false
            if (AccountBalanceGuard.isInsufficientForDeduction(account, walletDebitAmount)) {
                return@withTransaction false
            }
            val newSaved = (goal.savedAmount + amount).coerceAtMost(goal.targetAmount)
            goalDao.updateGoal(goal.copy(savedAmount = newSaved))

            val updatedBalance = if (account.type == AccountType.CREDIT_CARD) {
                AccountBalanceGuard.clampNonNegative(account.balance + walletDebitAmount)
            } else {
                AccountBalanceGuard.deductOrZero(account.balance, walletDebitAmount)
            }
            accountDao.updateAccount(account.copy(balance = updatedBalance))

            transactionDao.insertTransaction(
                TransactionEntity(
                    title = "Goal: ${goal.name}",
                    amount = walletDebitAmount,
                    type = TransactionType.EXPENSE,
                    category = ExpenseCategory.OTHER,
                    subcategory = "Savings Contribution",
                    accountId = walletId,
                    note = "Funded savings goal (${goal.currencyCode}) from ${account.name}",
                    currencyCode = account.currencyCode
                )
            )
            true
        }
    }

    suspend fun deleteGoal(goalId: Long) = goalDao.deleteGoalById(goalId)

    suspend fun addLoan(
        personName: String,
        loanType: LoanType,
        totalAmount: Double,
        note: String,
        dueDateMillis: Long?,
        currencyCode: String = "BDT"
    ) {
        if (personName.isBlank() || totalAmount <= 0.0) return
        val normalizedCurrency = com.example.data.model.AppCurrency.fromCode(currencyCode).code
        loanDao.insertLoan(
            LoanEntity(
                personName = personName.trim(),
                loanType = loanType,
                totalAmount = totalAmount,
                paidAmount = 0.0,
                note = note.trim(),
                dueDateMillis = dueDateMillis,
                currencyCode = normalizedCurrency
            )
        )
    }

    suspend fun updateLoan(loan: LoanEntity) {
        if (loan.personName.isBlank() || loan.totalAmount <= 0.0) return
        val normalizedCurrency = com.example.data.model.AppCurrency.fromCode(loan.currencyCode).code
        val clampedPaid = loan.paidAmount.coerceIn(0.0, loan.totalAmount)
        loanDao.updateLoan(
            loan.copy(
                personName = loan.personName.trim(),
                note = loan.note.trim(),
                paidAmount = clampedPaid,
                currencyCode = normalizedCurrency
            )
        )
    }

    /**
     * Creates a remaining-loan / installment plan record under Dues (Payable / I_OWE).
     *
     * Rules:
     * - If [directToSeller] is true, creates ONLY the remaining-loan/installment plan WITHOUT
     *   increasing any wallet balance and WITHOUT recording income or full-purchase-price expense.
     * - If [directToSeller] is false and [receivingWalletId] is provided, increases that wallet's
     *   balance by [amountReceived] and logs a Transfer > Loan Received record (NEVER income,
     *   NEVER expense).
     */
    suspend fun createLoanInstallmentPlan(
        lenderName: String,
        amountReceived: Double,
        totalPayable: Double,
        monthlyInstallment: Double,
        totalInstallments: Int,
        dueDateMillis: Long?,
        receivingWalletId: Long?,
        directToSeller: Boolean,
        currencyCode: String,
        loanSubcategoryKey: String = "bank_loan",
        expenseSubcategoryKey: String = com.example.data.model.LoanInstallmentPlanCodec.defaultExpenseSubcategoryKeyForLoanSub(loanSubcategoryKey),
        userNote: String = "",
        timestamp: Long = System.currentTimeMillis()
    ): Long? {
        val cleanLender = lenderName.trim()
        if (cleanLender.isBlank()) return null
        if (!amountReceived.isFinite() || amountReceived <= 0.0) return null
        val safeTotalPayable = if (totalPayable.isFinite() && totalPayable > 0.0) totalPayable else amountReceived
        val safeCount = totalInstallments.coerceAtLeast(1)
        val safeMonthly = if (monthlyInstallment.isFinite() && monthlyInstallment > 0.0) {
            monthlyInstallment
        } else {
            safeTotalPayable / safeCount.toDouble()
        }

        return db.withTransaction {
            val receivingWallet = if (!directToSeller && receivingWalletId != null && receivingWalletId > 0L) {
                accountDao.getAccountById(receivingWalletId)
            } else {
                null
            }
            if (!directToSeller && receivingWallet == null) return@withTransaction null

            val resolvedCurrency = com.example.data.model.AppCurrency
                .fromCode(receivingWallet?.currencyCode ?: currencyCode)
                .code

            val plan = com.example.data.model.LoanInstallmentPlan(
                amountReceived = amountReceived,
                totalPayable = safeTotalPayable,
                monthlyInstallment = safeMonthly,
                totalInstallments = safeCount,
                remainingInstallments = safeCount,
                partialPaidTowardCurrent = 0.0,
                receivingWalletId = receivingWallet?.id,
                directToSeller = directToSeller,
                loanSubcategoryKey = loanSubcategoryKey,
                expenseSubcategoryKey = expenseSubcategoryKey
            )
            val encodedLoanNote = com.example.data.model.LoanInstallmentPlanCodec.encode(
                userNote = userNote.trim(),
                plan = plan
            )
            val loanId = loanDao.insertLoan(
                LoanEntity(
                    personName = cleanLender,
                    loanType = LoanType.I_OWE,
                    totalAmount = safeTotalPayable,
                    paidAmount = 0.0,
                    note = encodedLoanNote,
                    dueDateMillis = dueDateMillis,
                    createdAt = timestamp,
                    currencyCode = resolvedCurrency
                )
            )

            if (!directToSeller && receivingWallet != null) {
                val updatedBalance = if (receivingWallet.type == AccountType.CREDIT_CARD) {
                    AccountBalanceGuard.deductOrZero(receivingWallet.balance, amountReceived)
                } else {
                    AccountBalanceGuard.clampNonNegative(
                        AccountBalanceGuard.clampNonNegative(receivingWallet.balance) + amountReceived
                    )
                }
                accountDao.updateAccount(receivingWallet.copy(balance = updatedBalance))

                val loanSubLabel = com.example.data.model.LoanInstallmentPlanCodec.resolveLoanSourceSubcategoryLabel(
                    loanSubcategoryKey = loanSubcategoryKey,
                    language = com.example.localization.AppLanguage.EN
                )
                val txNoteWithCat = com.example.data.model.LoanCategoryCodec.encodeCategoryAndSubcategoryTags(
                    userNote = userNote.trim(),
                    categoryId = com.example.data.model.LoanCategoryCodec.LOAN_RECEIVED_TRANSFER_CATEGORY_ID,
                    subcategoryId = loanSubcategoryKey
                )
                val finalDisbNote = com.example.data.model.LoanInstallmentPlanCodec.encodeDisbursementTag(
                    note = txNoteWithCat,
                    loanId = loanId
                )
                transactionDao.insertTransaction(
                    TransactionEntity(
                        title = cleanLender,
                        amount = amountReceived,
                        type = TransactionType.TRANSFER,
                        category = ExpenseCategory.TRANSFER,
                        subcategory = loanSubLabel,
                        accountId = receivingWallet.id,
                        toAccountId = null,
                        note = finalDisbNote,
                        currencyCode = receivingWallet.currencyCode,
                        timestamp = timestamp
                    )
                )
            }
            loanId
        }
    }

    /**
     * Pays an installment against a loan/installment plan:
     * - Decreases selected wallet balance (multi-currency aware).
     * - Increases loan paidAmount, decreases remainingAmount, updates remainingInstallments & advances dueDateMillis.
     * - Records the FULL installment (including interest, no principal/interest split) as that month's
     *   ordinary expense under Expense > Loan & Installments with the plan's subcategory.
     * - Encodes an atomic link tag so deleting/editing/undoing the expense restores the loan cleanly.
     */
    suspend fun payLoanInstallment(
        loan: LoanEntity,
        paymentAmountLoanCurrency: Double,
        walletId: Long?,
        conversionRate: Double = 1.0,
        timestamp: Long = System.currentTimeMillis(),
        expenseSubcategoryKeyOverride: String? = null,
        userNote: String = ""
    ): Boolean {
        if (!paymentAmountLoanCurrency.isFinite() || paymentAmountLoanCurrency <= 0.0) return false
        val application = com.example.data.model.LoanInstallmentPlanCodec.applyInstallmentPayment(
            loan = loan,
            paymentAmountLoanCurrency = paymentAmountLoanCurrency
        ) ?: return false

        return db.withTransaction {
            val targetWalletId = walletId?.takeIf { it > 0L }
            val account = targetWalletId?.let { accountDao.getAccountById(it) }
            val sameCurrency = account == null || account.currencyCode.equals(loan.currencyCode, ignoreCase = true)
            val effectiveRate = if (sameCurrency) 1.0 else conversionRate.takeIf { it > 0.0 && it.isFinite() } ?: 1.0
            val walletImpactAmount = application.appliedAmountLoanCurrency * effectiveRate

            if (account != null && AccountBalanceGuard.isInsufficientForDeduction(account, walletImpactAmount)) {
                return@withTransaction false
            }

            loanDao.updateLoan(application.updatedLoan)

            if (targetWalletId == null || account == null) {
                return@withTransaction true
            }

            val updatedBalance = if (account.type == AccountType.CREDIT_CARD) {
                AccountBalanceGuard.clampNonNegative(account.balance + walletImpactAmount)
            } else {
                AccountBalanceGuard.deductOrZero(account.balance, walletImpactAmount)
            }
            accountDao.updateAccount(account.copy(balance = updatedBalance))

            val expSubKey = expenseSubcategoryKeyOverride?.takeIf { it.isNotBlank() }
                ?: application.updatedPlan.expenseSubcategoryKey
            val expSubLabel = com.example.data.model.LoanInstallmentPlanCodec.resolveExpenseSubcategoryLabel(
                expenseSubcategoryKey = expSubKey,
                language = com.example.localization.AppLanguage.EN
            )
            val cleanUserNote = userNote.trim().ifBlank {
                com.example.data.model.LoanInstallmentPlanCodec.stripAllTags(loan.note)
            }
            val baseNote = buildString {
                if (cleanUserNote.isNotBlank()) append(cleanUserNote)
                if (!sameCurrency) {
                    if (isNotEmpty()) append(" • ")
                    append("${loan.currencyCode} → ${account.currencyCode}")
                }
            }
            val noteWithCat = com.example.data.model.LoanCategoryCodec.encodeCategoryAndSubcategoryTags(
                userNote = baseNote,
                categoryId = com.example.data.model.LoanInstallmentPlanCodec.EXPENSE_LOAN_INSTALLMENTS_CATEGORY_ID,
                subcategoryId = expSubKey
            )
            val finalNote = com.example.data.model.LoanInstallmentPlanCodec.encodeInstallmentPaymentRef(
                note = noteWithCat,
                ref = com.example.data.model.InstallmentPaymentTxRef(
                    loanId = loan.id,
                    appliedAmountLoanCurrency = application.appliedAmountLoanCurrency,
                    installmentsCleared = application.installmentsCleared,
                    previousDueDateMillis = application.previousDueDateMillis,
                    previousPartialPaid = application.previousPartialPaid
                )
            )
            transactionDao.insertTransaction(
                TransactionEntity(
                    title = "Installment: ${loan.personName}",
                    amount = walletImpactAmount,
                    type = TransactionType.EXPENSE,
                    category = ExpenseCategory.OTHER,
                    subcategory = expSubLabel,
                    accountId = targetWalletId,
                    note = finalNote,
                    currencyCode = account.currencyCode,
                    timestamp = timestamp
                )
            )
            true
        }
    }

    /**
     * Executes a Remittance transfer honoring destination-country incentive rules:
     * - Principal sent to user's own destination account is a pure TRANSFER (credits baseConvertedPrincipal only;
     *   NOT income, NOT expense).
     * - Cash remittance incentive is recorded as a SEPARATE INCOME transaction under
     *   Income > Remittance & Family > Remittance Incentive ONLY when eligible & actually received,
     *   avoiding any double counting of wallet balance or income totals.
     * - Transfer fee (if > 0) is recorded as a SEPARATE EXPENSE transaction deducted from the source wallet.
     * - Sending remittance to an external recipient (toAccountId == null) deducts principal as a TRANSFER
     *   without counting it as ordinary expense or income.
     */
    suspend fun executeRemittanceTransfer(
        fromAccountId: Long,
        toAccountId: Long?,
        principalAmount: Double,
        conversionRate: Double,
        destCurrencyCode: String,
        channel: com.example.data.model.RemittanceChannel = com.example.data.model.RemittanceChannel.BANK_TRANSFER,
        subcategoryKey: String = com.example.data.model.RemittanceIncentiveEngine.OWN_ACCOUNT_SUBCAT_KEY,
        subcategoryLabel: String = "Own Account",
        transferFeeSourceCurrency: Double = 0.0,
        incentiveActuallyReceived: Boolean = true,
        destinationCountryCode: String? = null,
        customRule: com.example.data.model.RemittanceIncentiveRule? = null,
        manualOverride: com.example.data.model.RemittanceManualOverride? = null,
        note: String = "",
        timestamp: Long = System.currentTimeMillis(),
        marketSnapshot: com.example.data.market.MarketSnapshot = com.example.data.market.MarketSnapshot.defaultReference()
    ): com.example.data.model.RemittanceCalculationResult? {
        if (!principalAmount.isFinite() || principalAmount <= 0.0) return null
        val safeFee = if (transferFeeSourceCurrency.isFinite() && transferFeeSourceCurrency > 0.0) {
            transferFeeSourceCurrency
        } else {
            0.0
        }
        return db.withTransaction {
            val fromAcc = accountDao.getAccountById(fromAccountId) ?: return@withTransaction null
            val toAcc = toAccountId?.takeIf { it > 0L && it != fromAccountId }?.let { accountDao.getAccountById(it) }
            if (AccountBalanceGuard.isInsufficientForDeduction(fromAcc, principalAmount + safeFee)) {
                return@withTransaction null
            }
            val resolvedDestCurrency = com.example.data.model.AppCurrency
                .fromCode(toAcc?.currencyCode ?: destCurrencyCode)
                .code

            val calc = com.example.data.model.RemittanceIncentiveEngine.evaluate(
                sourceAmount = principalAmount,
                sourceCurrencyCode = fromAcc.currencyCode,
                destCurrencyCode = resolvedDestCurrency,
                exchangeRate = conversionRate,
                channel = channel,
                transactionTimestampMillis = timestamp,
                destinationCountryCode = destinationCountryCode,
                transferFeeSourceCurrency = safeFee,
                incentiveActuallyReceived = incentiveActuallyReceived,
                customRule = customRule,
                manualOverride = manualOverride,
                marketSnapshot = marketSnapshot
            )

            // 1. Deduct principal from source account
            var workingFromBalance = if (fromAcc.type == AccountType.CREDIT_CARD) {
                AccountBalanceGuard.clampNonNegative(fromAcc.balance + calc.sourcePrincipal)
            } else {
                AccountBalanceGuard.deductOrZero(fromAcc.balance, calc.sourcePrincipal)
            }

            val baseMetaNote = com.example.data.model.RemittanceNoteCodec.encodeMetadata(
                note = note.trim(),
                isExternal = (toAcc == null),
                channel = channel,
                rewardPoints = calc.rewardPointsEarned
            )
            val taggedTransferNote = com.example.data.model.LoanCategoryCodec.encodeCategoryAndSubcategoryTags(
                userNote = baseMetaNote,
                categoryId = com.example.data.model.RemittanceIncentiveEngine.TRANSFER_SEND_REMITTANCE_CATEGORY_ID,
                subcategoryId = subcategoryKey
            )

            if (toAcc != null) {
                // Own/tracked destination wallet receives ONLY principal from the TRANSFER tx
                var workingToBalance = if (toAcc.type == AccountType.CREDIT_CARD) {
                    AccountBalanceGuard.deductOrZero(toAcc.balance, calc.baseConvertedPrincipal)
                } else {
                    AccountBalanceGuard.clampNonNegative(
                        AccountBalanceGuard.clampNonNegative(toAcc.balance) + calc.baseConvertedPrincipal
                    )
                }

                val allAccounts = accountDao.getAllAccountsOnce()
                val routeTitle = AccountNameResolver.formatTransferRouteTitle(
                    fromAccount = fromAcc,
                    toAccount = toAcc,
                    allAccounts = allAccounts
                )
                val transferNote = TransferNoteCodec.encode(
                    userNote = taggedTransferNote,
                    sourceCurrencyCode = fromAcc.currencyCode,
                    destCurrencyCode = toAcc.currencyCode,
                    exchangeRate = calc.exchangeRate,
                    receivedAmount = calc.baseConvertedPrincipal,
                    adjustmentPercent = 0.0,
                    fixedAdjustmentAmount = 0.0
                )
                transactionDao.insertTransaction(
                    TransactionEntity(
                        title = routeTitle,
                        amount = calc.sourcePrincipal,
                        type = TransactionType.TRANSFER,
                        category = ExpenseCategory.TRANSFER,
                        subcategory = subcategoryLabel.ifBlank { "Own Account" },
                        accountId = fromAcc.id,
                        toAccountId = toAcc.id,
                        note = transferNote,
                        timestamp = timestamp,
                        currencyCode = fromAcc.currencyCode
                    )
                )

                // 2. Record Remittance Incentive as separate INCOME ONLY when eligible & actually received
                if (calc.effectiveRecordedIncomeIncentive > 0.0) {
                    workingToBalance = if (toAcc.type == AccountType.CREDIT_CARD) {
                        AccountBalanceGuard.deductOrZero(workingToBalance, calc.effectiveRecordedIncomeIncentive)
                    } else {
                        AccountBalanceGuard.clampNonNegative(
                            AccountBalanceGuard.clampNonNegative(workingToBalance) + calc.effectiveRecordedIncomeIncentive
                        )
                    }
                    val incentiveNote = com.example.data.model.LoanCategoryCodec.encodeCategoryAndSubcategoryTags(
                        userNote = buildString {
                            append("Remittance incentive (${channel.en})")
                            if (calc.appliedMode == com.example.data.model.RemittanceIncentiveMode.PERCENTAGE && calc.appliedRatePercent > 0.0) {
                                append(" • ${TransferConversionCalculator.formatPercentValue(calc.appliedRatePercent, includePlusSign = false)}")
                            }
                            if (calc.wasCapped) append(" • Capped")
                        },
                        categoryId = com.example.data.model.RemittanceIncentiveEngine.INCOME_REMITTANCE_CATEGORY_ID,
                        subcategoryId = com.example.data.model.RemittanceIncentiveEngine.INCOME_REMITTANCE_INCENTIVE_SUBCAT_KEY
                    )
                    transactionDao.insertTransaction(
                        TransactionEntity(
                            title = "Remittance Incentive",
                            amount = calc.effectiveRecordedIncomeIncentive,
                            type = TransactionType.INCOME,
                            category = ExpenseCategory.SALARY_INCOME,
                            subcategory = "Remittance Incentive",
                            accountId = toAcc.id,
                            note = incentiveNote,
                            timestamp = timestamp,
                            currencyCode = toAcc.currencyCode
                        )
                    )
                }
                accountDao.updateAccount(toAcc.copy(balance = workingToBalance))
            } else {
                // External recipient remittance (to others): pure TRANSFER outflow without double counting
                val transferNote = TransferNoteCodec.encode(
                    userNote = taggedTransferNote,
                    sourceCurrencyCode = fromAcc.currencyCode,
                    destCurrencyCode = resolvedDestCurrency,
                    exchangeRate = calc.exchangeRate,
                    receivedAmount = calc.baseConvertedPrincipal,
                    adjustmentPercent = 0.0,
                    fixedAdjustmentAmount = 0.0
                )
                transactionDao.insertTransaction(
                    TransactionEntity(
                        title = "Remittance: ${subcategoryLabel.ifBlank { "Send Remittance" }}",
                        amount = calc.sourcePrincipal,
                        type = TransactionType.TRANSFER,
                        category = ExpenseCategory.TRANSFER,
                        subcategory = subcategoryLabel.ifBlank { "Send to Relative" },
                        accountId = fromAcc.id,
                        toAccountId = null,
                        note = transferNote,
                        timestamp = timestamp,
                        currencyCode = fromAcc.currencyCode
                    )
                )
            }

            // 3. Separate Transfer Fee expense (when > 0)
            if (calc.transferFeeSourceCurrency > 0.0) {
                workingFromBalance = if (fromAcc.type == AccountType.CREDIT_CARD) {
                    AccountBalanceGuard.clampNonNegative(workingFromBalance + calc.transferFeeSourceCurrency)
                } else {
                    AccountBalanceGuard.deductOrZero(workingFromBalance, calc.transferFeeSourceCurrency)
                }
                val feeNote = com.example.data.model.LoanCategoryCodec.encodeCategoryAndSubcategoryTags(
                    userNote = "Remittance transfer fee (${channel.en})",
                    categoryId = com.example.data.model.RemittanceIncentiveEngine.EXPENSE_FEE_CATEGORY_ID,
                    subcategoryId = "other"
                )
                transactionDao.insertTransaction(
                    TransactionEntity(
                        title = "Remittance Transfer Fee",
                        amount = calc.transferFeeSourceCurrency,
                        type = TransactionType.EXPENSE,
                        category = ExpenseCategory.OTHER,
                        subcategory = "Transaction Fee",
                        accountId = fromAcc.id,
                        note = feeNote,
                        timestamp = timestamp,
                        currencyCode = fromAcc.currencyCode
                    )
                )
            }

            accountDao.updateAccount(fromAcc.copy(balance = workingFromBalance))
            calc
        }
    }

    suspend fun settleLoan(
        loan: LoanEntity,
        settlementAmount: Double,
        walletId: Long?,
        conversionRate: Double = 1.0
    ): Boolean {
        // If this loan is an installment plan, route through installment payment logic so
        // remaining installments, due-date advance, completion state, and Expense > Loan & Installments
        // accounting stay 100% consistent.
        if (com.example.data.model.LoanInstallmentPlanCodec.isInstallmentPlan(loan)) {
            return payLoanInstallment(
                loan = loan,
                paymentAmountLoanCurrency = settlementAmount,
                walletId = walletId,
                conversionRate = conversionRate
            )
        }

        if (settlementAmount <= 0.0 || !settlementAmount.isFinite()) return false
        val effectiveAmount = settlementAmount.coerceAtMost(loan.remainingAmount)
        if (effectiveAmount <= 0.0) return false

        return db.withTransaction {
            val targetWalletId = walletId?.takeIf { it > 0L }
            val account = targetWalletId?.let { accountDao.getAccountById(it) }
            val sameCurrency = account == null || account.currencyCode.equals(loan.currencyCode, ignoreCase = true)
            val effectiveRate = if (sameCurrency) 1.0 else conversionRate.takeIf { it > 0.0 } ?: 1.0
            val walletImpactAmount = effectiveAmount * effectiveRate

            val txType = if (loan.loanType == LoanType.I_OWE) {
                TransactionType.EXPENSE
            } else {
                TransactionType.INCOME
            }
            if (account != null && txType == TransactionType.EXPENSE &&
                AccountBalanceGuard.isInsufficientForDeduction(account, walletImpactAmount)
            ) {
                return@withTransaction false
            }

            val newPaid = (loan.paidAmount + effectiveAmount).coerceAtMost(loan.totalAmount)
            loanDao.updateLoan(loan.copy(paidAmount = newPaid))

            // Allow recording partial/full settlement even without linking a wallet
            if (targetWalletId == null || account == null) return@withTransaction true

            val updatedBalance = when {
                account.type == AccountType.CREDIT_CARD && txType == TransactionType.EXPENSE ->
                    AccountBalanceGuard.clampNonNegative(account.balance + walletImpactAmount)
                account.type == AccountType.CREDIT_CARD && txType == TransactionType.INCOME ->
                    AccountBalanceGuard.deductOrZero(account.balance, walletImpactAmount)
                txType == TransactionType.EXPENSE ->
                    AccountBalanceGuard.deductOrZero(account.balance, walletImpactAmount)
                else ->
                    AccountBalanceGuard.clampNonNegative(AccountBalanceGuard.clampNonNegative(account.balance) + walletImpactAmount)
            }
            accountDao.updateAccount(account.copy(balance = updatedBalance))

            val labelPrefix = if (loan.loanType == LoanType.I_OWE) "Debt Paid:" else "Loan Collected:"
            val settlementNoteBase = buildString {
                append(loan.note.ifBlank { "Loan settlement" })
                if (!sameCurrency) {
                    append(" (${loan.currencyCode} → ${account.currencyCode})")
                }
            }
            val debtTagCatId = if (loan.loanType == LoanType.I_OWE) {
                com.example.data.model.LoanCategoryCodec.LOAN_REPAID_CATEGORY_ID
            } else {
                com.example.data.model.LoanCategoryCodec.LOAN_RECEIVED_CATEGORY_ID
            }
            val taggedSettlementNote = com.example.data.model.LoanCategoryCodec.encode(
                userNote = settlementNoteBase,
                categoryId = debtTagCatId
            )
            transactionDao.insertTransaction(
                TransactionEntity(
                    title = "$labelPrefix ${loan.personName}",
                    amount = walletImpactAmount,
                    type = txType,
                    category = ExpenseCategory.OTHER,
                    subcategory = if (loan.loanType == LoanType.I_OWE) "Debt Repayment" else "Loan Collected",
                    accountId = targetWalletId,
                    note = taggedSettlementNote,
                    currencyCode = account.currencyCode
                )
            )
            true
        }
    }

    suspend fun deleteLoan(loanId: Long) = loanDao.deleteLoanById(loanId)

    suspend fun upsertCategoryBudget(
        category: ExpenseCategory,
        limitAmount: Double,
        currencyCode: String? = null
    ) {
        if (!limitAmount.isFinite() || limitAmount < 0.0) return
        val key = if (currencyCode.isNullOrBlank()) {
            category.name
        } else {
            com.example.data.model.CategoryBudgetKeyCodec.encode(category, currencyCode)
        }
        categoryBudgetDao.upsertCategoryBudget(
            CategoryBudgetEntity(
                categoryName = key,
                limitAmount = limitAmount.coerceAtLeast(0.0)
            )
        )
    }

    suspend fun upsertManagedCategoryBudget(
        managedCategory: com.example.data.model.ManagedCategoryItem,
        limitAmount: Double,
        currencyCode: String
    ) {
        if (!limitAmount.isFinite() || limitAmount < 0.0) return
        val key = com.example.data.model.CategoryBudgetKeyCodec.encodeManaged(
            managedCategoryId = managedCategory.id,
            currencyCode = currencyCode
        )
        categoryBudgetDao.upsertCategoryBudget(
            CategoryBudgetEntity(
                categoryName = key,
                limitAmount = limitAmount.coerceAtLeast(0.0)
            )
        )
    }
}
