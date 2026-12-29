package com.example.data.firebase

import com.example.data.local.AccountEntity
import com.example.data.local.CategoryBudgetEntity
import com.example.data.local.LoanEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.AppCurrency
import com.example.data.model.ExpenseCategory
import com.example.data.model.LoanType
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.TransactionType
import com.example.localization.CustomLabelLocalizationEngine
import com.example.notifications.RecurringBillItem
import kotlin.math.abs

data class LocalCentralStoreSnapshot(
    val accounts: List<AccountEntity>,
    val transactions: List<TransactionEntity>,
    val goals: List<SavingsGoalEntity>,
    val loans: List<LoanEntity>,
    val categoryBudgets: List<CategoryBudgetEntity>,
    val prefs: UserPrefs
)

data class CloudCentralStoreSnapshot(
    val accounts: List<FirestoreAccountRecord>,
    val transactions: List<FirestoreTransactionRecord>,
    val goals: List<FirestoreSavingsGoalRecord>,
    val loans: List<FirestoreLoanRecord>,
    val categoryBudgets: List<FirestoreCategoryBudgetRecord>,
    val categories: List<FirestoreManagedCategoryRecord>,
    val profile: FirestoreUserProfile?
)

data class MergedCentralStoreResult(
    val accountsToInsert: List<AccountEntity>,
    val transactionsToInsert: List<TransactionEntity>,
    val goalsToInsert: List<SavingsGoalEntity>,
    val loansToInsert: List<LoanEntity>,
    val budgetsToInsert: List<CategoryBudgetEntity>,
    val mergedAccountOrder: List<Long>,
    val mergedManagedCategories: List<ManagedCategoryItem>,
    val mergedDeletedCategoryIds: Set<String>,
    val mergedMonthlyBudgetsByCurrency: Map<String, Double>,
    val mergedRecurringBills: List<RecurringBillItem> = emptyList(),
    val mergedCustomLabelTranslationsJson: String = "",
    val shouldHydrateFullProfile: Boolean,
    val importedCloudItemCount: Int
)

/**
 * Pure, deterministic merge engine for sign-in reconciliation.
 *
 * Guarantees:
 * - Never deletes or overwrites newer local entries (accounts, transactions, goals, loans,
 *   category budgets, custom categories, or currency budgets).
 * - Imports cloud-only records cleanly, remapping IDs on auto-increment collisions so neither
 *   the newer local entry nor the distinct cloud record is ever lost.
 * - Respects pending local deletions (`pendingDeleteKeys`) so items deleted locally while
 *   offline do not resurrect during reconcile.
 */
object FirestoreReconcileMerger {

    fun merge(
        local: LocalCentralStoreSnapshot,
        cloud: CloudCentralStoreSnapshot,
        pendingDeleteKeys: Set<String> = emptySet(),
        nowMillis: Long = System.currentTimeMillis()
    ): MergedCentralStoreResult {
        val localHasCustomNewerNotifPrefs = !local.prefs.notifAppUpdateEnabled ||
            !local.prefs.notifRecurringBillEnabled ||
            !local.prefs.notifCategoryBudgetEnabled ||
            !local.prefs.notifSyncProblemEnabled ||
            !local.prefs.notifUnusualSpendEnabled ||
            !local.prefs.notifLowWalletBalanceEnabled ||
            local.prefs.notifLowWalletBalanceThreshold > 0.0 ||
            !local.prefs.notifSavingsGoalEnabled ||
            !local.prefs.notifPeriodicSummaryEnabled ||
            !local.prefs.notifBackupEnabled

        val localHasData = local.accounts.isNotEmpty() ||
            local.transactions.isNotEmpty() ||
            local.goals.isNotEmpty() ||
            local.loans.isNotEmpty() ||
            local.categoryBudgets.isNotEmpty() ||
            local.prefs.recurringBills.isNotEmpty() ||
            local.prefs.customLabelTranslationsJson.isNotBlank() ||
            local.prefs.googleCustomAvatarUrl.isNotBlank() ||
            localHasCustomNewerNotifPrefs

        val cloudHasData = cloud.accounts.isNotEmpty() ||
            cloud.transactions.isNotEmpty() ||
            cloud.goals.isNotEmpty() ||
            cloud.loans.isNotEmpty() ||
            cloud.categoryBudgets.isNotEmpty() ||
            cloud.categories.isNotEmpty() ||
            FirestorePayloadMapper.hasCloudProfileCustomizations(cloud.profile)

        if (!cloudHasData) {
            return MergedCentralStoreResult(
                accountsToInsert = emptyList(),
                transactionsToInsert = emptyList(),
                goalsToInsert = emptyList(),
                loansToInsert = emptyList(),
                budgetsToInsert = emptyList(),
                mergedAccountOrder = local.prefs.accountOrder,
                mergedManagedCategories = local.prefs.managedCategoryOverrides,
                mergedDeletedCategoryIds = local.prefs.deletedCategoryIds,
                mergedMonthlyBudgetsByCurrency = local.prefs.monthlyBudgetsByCurrency,
                mergedRecurringBills = local.prefs.recurringBills,
                mergedCustomLabelTranslationsJson = local.prefs.customLabelTranslationsJson,
                shouldHydrateFullProfile = false,
                importedCloudItemCount = 0
            )
        }

        val clearAllPending = pendingDeleteKeys.contains(PENDING_CLEAR_ALL_KEY)
        if (clearAllPending) {
            return MergedCentralStoreResult(
                accountsToInsert = emptyList(),
                transactionsToInsert = emptyList(),
                goalsToInsert = emptyList(),
                loansToInsert = emptyList(),
                budgetsToInsert = emptyList(),
                mergedAccountOrder = local.prefs.accountOrder,
                mergedManagedCategories = local.prefs.managedCategoryOverrides,
                mergedDeletedCategoryIds = local.prefs.deletedCategoryIds,
                mergedMonthlyBudgetsByCurrency = local.prefs.monthlyBudgetsByCurrency,
                mergedRecurringBills = local.prefs.recurringBills,
                mergedCustomLabelTranslationsJson = local.prefs.customLabelTranslationsJson,
                shouldHydrateFullProfile = false,
                importedCloudItemCount = 0
            )
        }

        // 1. Accounts: preserve every local account untouched; import cloud-only or non-matching accounts.
        val localAccountsById = local.accounts.associateBy { it.id }
        val usedAccountIds = local.accounts.map { it.id }.toMutableSet()
        var nextAccountId = (usedAccountIds.maxOrNull() ?: 0L) + 1L
        val cloudAccountIdToLocalId = mutableMapOf<Long, Long>()
        val accountsToInsert = mutableListOf<AccountEntity>()

        val sortedCloudAccounts = cloud.accounts.sortedWith(
            compareBy<FirestoreAccountRecord> { it.sortOrder ?: Int.MAX_VALUE }.thenBy { it.localId }
        )
        for (rec in sortedCloudAccounts) {
            val docKey = "accounts/${FirestorePayloadMapper.accountDocId(rec.localId)}"
            if (docKey in pendingDeleteKeys) continue

            val recType = runCatching { AccountType.valueOf(rec.type) }.getOrDefault(AccountType.CASH)
            val recCurrency = rec.currencyCode.ifBlank { "BDT" }
            val existingSameId = localAccountsById[rec.localId]

            if (existingSameId != null) {
                val isSameAccount = isSameAccountIdentity(existingSameId, rec, recType, recCurrency)
                if (isSameAccount) {
                    // Preserve local account (especially newer local edits/balances) untouched.
                    cloudAccountIdToLocalId[rec.localId] = existingSameId.id
                    continue
                }
                // Distinct account collided on auto-increment ID: keep local at its ID, allocate new ID for cloud account.
                val semanticMatch = local.accounts.firstOrNull {
                    isSameAccountIdentity(it, rec, recType, recCurrency)
                }
                if (semanticMatch != null) {
                    cloudAccountIdToLocalId[rec.localId] = semanticMatch.id
                    continue
                }
                val allocatedId = allocateFreeId(nextAccountId, usedAccountIds)
                nextAccountId = allocatedId + 1L
                usedAccountIds.add(allocatedId)
                cloudAccountIdToLocalId[rec.localId] = allocatedId
                accountsToInsert += rec.toAccountEntity(allocatedId, recType, recCurrency, nowMillis)
            } else {
                val semanticMatch = local.accounts.firstOrNull {
                    isSameAccountIdentity(it, rec, recType, recCurrency)
                }
                if (semanticMatch != null) {
                    cloudAccountIdToLocalId[rec.localId] = semanticMatch.id
                    continue
                }
                val preferredId = rec.localId.coerceAtLeast(1L)
                val allocatedId = if (preferredId !in usedAccountIds) {
                    preferredId
                } else {
                    allocateFreeId(nextAccountId, usedAccountIds).also { nextAccountId = it + 1L }
                }
                usedAccountIds.add(allocatedId)
                if (allocatedId >= nextAccountId) nextAccountId = allocatedId + 1L
                cloudAccountIdToLocalId[rec.localId] = allocatedId
                accountsToInsert += rec.toAccountEntity(allocatedId, recType, recCurrency, nowMillis)
            }
        }

        // 2. Transactions: preserve every local transaction untouched; import non-duplicate cloud transactions.
        val localTxById = local.transactions.associateBy { it.id }
        val usedTxIds = local.transactions.map { it.id }.toMutableSet()
        var nextTxId = (usedTxIds.maxOrNull() ?: 0L) + 1L
        val transactionsToInsert = mutableListOf<TransactionEntity>()

        for (rec in cloud.transactions) {
            val docKey = "transactions/${FirestorePayloadMapper.transactionDocId(rec.localId)}"
            if (docKey in pendingDeleteKeys) continue

            val recType = runCatching { TransactionType.valueOf(rec.type) }.getOrDefault(TransactionType.EXPENSE)
            val recCat = runCatching { ExpenseCategory.valueOf(rec.category) }.getOrDefault(ExpenseCategory.OTHER)
            val mappedAccountId = cloudAccountIdToLocalId[rec.accountLocalId] ?: rec.accountLocalId.coerceAtLeast(1L)
            val mappedToAccountId = rec.toAccountLocalId?.let { cloudAccountIdToLocalId[it] ?: it }
            val recTimestamp = rec.timestampMillis.takeIf { it > 0L } ?: nowMillis
            val recCurrency = rec.currencyCode.ifBlank { "BDT" }

            val existingSameId = localTxById[rec.localId]
            if (existingSameId != null) {
                if (isSameOrNewerLocalTransaction(existingSameId, rec, recType, mappedAccountId, recTimestamp)) {
                    // Local entry is identical or a newer local edit -> never overwrite or delete it.
                    continue
                }
                // Different transaction that collided on auto-increment ID: keep local AND import cloud under a new ID.
                if (hasSemanticTransactionMatch(local.transactions, rec, recType, mappedAccountId, recTimestamp)) {
                    continue
                }
                val allocatedId = allocateFreeId(nextTxId, usedTxIds)
                nextTxId = allocatedId + 1L
                usedTxIds.add(allocatedId)
                transactionsToInsert += rec.toTransactionEntity(
                    assignedId = allocatedId,
                    resolvedType = recType,
                    resolvedCategory = recCat,
                    resolvedAccountId = mappedAccountId,
                    resolvedToAccountId = mappedToAccountId,
                    resolvedCurrency = recCurrency,
                    resolvedTimestamp = recTimestamp
                )
            } else {
                if (hasSemanticTransactionMatch(local.transactions, rec, recType, mappedAccountId, recTimestamp)) {
                    continue
                }
                val preferredId = rec.localId.coerceAtLeast(1L)
                val allocatedId = if (preferredId !in usedTxIds) {
                    preferredId
                } else {
                    allocateFreeId(nextTxId, usedTxIds).also { nextTxId = it + 1L }
                }
                usedTxIds.add(allocatedId)
                if (allocatedId >= nextTxId) nextTxId = allocatedId + 1L
                transactionsToInsert += rec.toTransactionEntity(
                    assignedId = allocatedId,
                    resolvedType = recType,
                    resolvedCategory = recCat,
                    resolvedAccountId = mappedAccountId,
                    resolvedToAccountId = mappedToAccountId,
                    resolvedCurrency = recCurrency,
                    resolvedTimestamp = recTimestamp
                )
            }
        }

        // 3. Savings Goals: preserve all local goals; import cloud-only goals without clobbering.
        val localGoalsById = local.goals.associateBy { it.id }
        val usedGoalIds = local.goals.map { it.id }.toMutableSet()
        var nextGoalId = (usedGoalIds.maxOrNull() ?: 0L) + 1L
        val goalsToInsert = mutableListOf<SavingsGoalEntity>()

        for (rec in cloud.goals) {
            val docKey = "goals/${FirestorePayloadMapper.goalDocId(rec.localId)}"
            if (docKey in pendingDeleteKeys) continue

            val recCurrency = AppCurrency.fromCode(rec.currencyCode).code
            val existingSameId = localGoalsById[rec.localId]
            if (existingSameId != null) {
                val isSameGoal = existingSameId.name.trim().equals(rec.name.trim(), ignoreCase = true)
                if (isSameGoal) continue
                if (local.goals.any {
                        it.name.trim().equals(rec.name.trim(), ignoreCase = true) &&
                            abs(it.targetAmount - rec.targetAmount) < 0.01 &&
                            it.currencyCode.equals(recCurrency, ignoreCase = true)
                    }
                ) {
                    continue
                }
                val allocatedId = allocateFreeId(nextGoalId, usedGoalIds)
                nextGoalId = allocatedId + 1L
                usedGoalIds.add(allocatedId)
                goalsToInsert += rec.toGoalEntity(allocatedId, recCurrency, nowMillis)
            } else {
                if (local.goals.any {
                        it.name.trim().equals(rec.name.trim(), ignoreCase = true) &&
                            abs(it.targetAmount - rec.targetAmount) < 0.01 &&
                            it.currencyCode.equals(recCurrency, ignoreCase = true)
                    }
                ) {
                    continue
                }
                val preferredId = rec.localId.coerceAtLeast(1L)
                val allocatedId = if (preferredId !in usedGoalIds) {
                    preferredId
                } else {
                    allocateFreeId(nextGoalId, usedGoalIds).also { nextGoalId = it + 1L }
                }
                usedGoalIds.add(allocatedId)
                if (allocatedId >= nextGoalId) nextGoalId = allocatedId + 1L
                goalsToInsert += rec.toGoalEntity(allocatedId, recCurrency, nowMillis)
            }
        }

        // 4. Loans: preserve all local loans; import cloud-only loans cleanly.
        val localLoansById = local.loans.associateBy { it.id }
        val usedLoanIds = local.loans.map { it.id }.toMutableSet()
        var nextLoanId = (usedLoanIds.maxOrNull() ?: 0L) + 1L
        val loansToInsert = mutableListOf<LoanEntity>()

        for (rec in cloud.loans) {
            val docKey = "loans/${FirestorePayloadMapper.loanDocId(rec.localId)}"
            if (docKey in pendingDeleteKeys) continue

            val recType = runCatching { LoanType.valueOf(rec.loanType) }.getOrDefault(LoanType.I_OWE)
            val recCurrency = rec.currencyCode.ifBlank { "BDT" }
            val existingSameId = localLoansById[rec.localId]
            if (existingSameId != null) {
                val isSameLoan = existingSameId.personName.trim().equals(rec.personName.trim(), ignoreCase = true) &&
                    existingSameId.loanType == recType
                if (isSameLoan) continue
                if (local.loans.any {
                        it.personName.trim().equals(rec.personName.trim(), ignoreCase = true) &&
                            it.loanType == recType &&
                            abs(it.totalAmount - rec.totalAmount) < 0.01 &&
                            it.currencyCode.equals(recCurrency, ignoreCase = true)
                    }
                ) {
                    continue
                }
                val allocatedId = allocateFreeId(nextLoanId, usedLoanIds)
                nextLoanId = allocatedId + 1L
                usedLoanIds.add(allocatedId)
                loansToInsert += rec.toLoanEntity(allocatedId, recType, recCurrency, nowMillis)
            } else {
                if (local.loans.any {
                        it.personName.trim().equals(rec.personName.trim(), ignoreCase = true) &&
                            it.loanType == recType &&
                            abs(it.totalAmount - rec.totalAmount) < 0.01 &&
                            it.currencyCode.equals(recCurrency, ignoreCase = true)
                    }
                ) {
                    continue
                }
                val preferredId = rec.localId.coerceAtLeast(1L)
                val allocatedId = if (preferredId !in usedLoanIds) {
                    preferredId
                } else {
                    allocateFreeId(nextLoanId, usedLoanIds).also { nextLoanId = it + 1L }
                }
                usedLoanIds.add(allocatedId)
                if (allocatedId >= nextLoanId) nextLoanId = allocatedId + 1L
                loansToInsert += rec.toLoanEntity(allocatedId, recType, recCurrency, nowMillis)
            }
        }

        // 5. Category Budgets: keep local limits intact, import cloud-only category budgets.
        val localBudgetKeys = local.categoryBudgets.map { it.categoryName }.toSet()
        val rawCloudBudgets = cloud.categoryBudgets
            .filter { it.categoryName.isNotBlank() && it.categoryName !in localBudgetKeys }
            .map { CategoryBudgetEntity(categoryName = it.categoryName, limitAmount = it.limitAmount) }
        val budgetsToInsert = com.example.data.model.CategorySystemMigrator
            .migrateCategoryBudgets(rawCloudBudgets)
            .filter { it.categoryName !in localBudgetKeys }

        // 6. Managed Categories: preserve local overrides, append cloud-only categories not deleted locally,
        //    and migrate any legacy default snapshots idempotently so old defaults are never duplicated.
        val localCatIds = local.prefs.managedCategoryOverrides.map { it.id }.toSet()
        val cloudOnlyCategories = cloud.categories
            .sortedBy { it.sortOrder }
            .mapNotNull { FirestorePayloadMapper.toManagedCategoryItem(it) }
            .filter { cat ->
                val docKey = "categories/${FirestorePayloadMapper.categoryDocId(cat.id)}"
                cat.id !in localCatIds &&
                    cat.id !in local.prefs.deletedCategoryIds &&
                    docKey !in pendingDeleteKeys
            }
        val rawMergedManagedCategories = local.prefs.managedCategoryOverrides + cloudOnlyCategories
        val rawActiveMergedCatIds = rawMergedManagedCategories.map { it.id }.toSet()
        val rawMergedDeletedCategoryIds = (local.prefs.deletedCategoryIds +
            cloud.profile?.deletedCategoryIds.orEmpty().filter { it.isNotBlank() })
            .filterNot { it in rawActiveMergedCatIds }
            .toSet()
        val migratedCats = com.example.data.model.CategorySystemMigrator.migrateCategoryPrefs(
            overrides = rawMergedManagedCategories,
            deletedIds = rawMergedDeletedCategoryIds,
            expenseOrder = local.prefs.categoryOrderExpense,
            incomeOrder = local.prefs.categoryOrderIncome,
            transferOrder = local.prefs.categoryOrderTransfer
        )
        val mergedManagedCategories = migratedCats.managedCategoryOverrides
        val mergedDeletedCategoryIds = migratedCats.deletedCategoryIds
        val customCatIds = mergedManagedCategories.filter { !it.isBuiltIn }.map { it.id }.toSet()
        val migratedTransactionsToInsert = transactionsToInsert.map { tx ->
            com.example.data.model.CategorySystemMigrator.migrateTransaction(tx, customCatIds)
        }
        transactionsToInsert.clear()
        transactionsToInsert.addAll(migratedTransactionsToInsert)

        // 7. Monthly Budgets by Currency: keep local values, fill cloud-only currencies.
        val cloudCurrencyBudgets = FirestorePayloadMapper.extractCurrencyBudgets(cloud.profile?.monthlyBudgetsByCurrency)
        val mergedCurrencyBudgets = linkedMapOf<String, Double>().apply {
            putAll(cloudCurrencyBudgets)
            local.prefs.monthlyBudgetsByCurrency.forEach { (code, value) ->
                if (value > 0.0 || code !in this) {
                    this[code] = value
                }
            }
        }

        // 8. Account Order: keep existing local order and append imported cloud accounts in their cloud order.
        val restoredCloudOrder = FirestorePayloadMapper.resolveRestoredAccountOrder(cloud.profile, cloud.accounts)
            .orEmpty()
            .mapNotNull { cloudId -> cloudAccountIdToLocalId[cloudId] }
        val mergedAccountOrder = buildList {
            if (local.prefs.accountOrder.isNotEmpty()) {
                addAll(local.prefs.accountOrder)
            } else {
                addAll(local.accounts.map { it.id })
            }
            restoredCloudOrder.forEach { id -> if (id !in this) add(id) }
            accountsToInsert.forEach { acc -> if (acc.id !in this) add(acc.id) }
        }.distinct()

        // 9. Recurring Bills: keep all local bills intact; append cloud-only bills by id.
        val localBillIds = local.prefs.recurringBills.map { it.id }.toSet()
        val cloudBills = FirestorePayloadMapper.mapsToRecurringBills(cloud.profile?.recurringBills)
        val cloudOnlyBills = cloudBills.filter { it.id !in localBillIds }
        val mergedRecurringBills = (local.prefs.recurringBills + cloudOnlyBills)
            .take(RecurringBillItem.MAX_STORED_BILLS)

        // 10. Custom Label Translations: preserve local entries and merge cloud-only translations safely.
        val localTranslations = local.prefs.customLabelTranslationsJson.trim()
        val cloudTranslations = cloud.profile?.customLabelTranslationsJson?.trim().orEmpty()
        val mergedCustomLabelTranslationsJson = when {
            localTranslations.isBlank() -> cloudTranslations
            cloudTranslations.isBlank() -> localTranslations
            localTranslations == cloudTranslations -> localTranslations
            else -> runCatching {
                CustomLabelLocalizationEngine.mergeSerializedTranslations(
                    localJson = localTranslations,
                    cloudJson = cloudTranslations
                )
            }.getOrElse { localTranslations }
        }

        val importedCount = accountsToInsert.size +
            transactionsToInsert.size +
            goalsToInsert.size +
            loansToInsert.size +
            budgetsToInsert.size +
            cloudOnlyCategories.size +
            cloudOnlyBills.size

        return MergedCentralStoreResult(
            accountsToInsert = accountsToInsert,
            transactionsToInsert = transactionsToInsert,
            goalsToInsert = goalsToInsert,
            loansToInsert = loansToInsert,
            budgetsToInsert = budgetsToInsert,
            mergedAccountOrder = mergedAccountOrder,
            mergedManagedCategories = mergedManagedCategories,
            mergedDeletedCategoryIds = mergedDeletedCategoryIds,
            mergedMonthlyBudgetsByCurrency = mergedCurrencyBudgets,
            mergedRecurringBills = mergedRecurringBills,
            mergedCustomLabelTranslationsJson = mergedCustomLabelTranslationsJson,
            shouldHydrateFullProfile = !localHasData,
            importedCloudItemCount = importedCount
        )
    }

    private fun allocateFreeId(startFrom: Long, used: Set<Long>): Long {
        var candidate = startFrom.coerceAtLeast(1L)
        while (candidate in used) {
            candidate++
        }
        return candidate
    }

    private fun isSameAccountIdentity(
        local: AccountEntity,
        cloud: FirestoreAccountRecord,
        cloudType: AccountType,
        cloudCurrency: String
    ): Boolean {
        val sameName = local.name.trim().equals(cloud.name.trim(), ignoreCase = true)
        val sameType = local.type == cloudType
        val sameCurrency = local.currencyCode.equals(cloudCurrency, ignoreCase = true)
        if (sameName && sameType && sameCurrency) return true
        return local.createdAt > 0L &&
            cloud.localCreatedAtMillis > 0L &&
            local.createdAt == cloud.localCreatedAtMillis &&
            sameType
    }

    private fun isSameOrNewerLocalTransaction(
        local: TransactionEntity,
        cloud: FirestoreTransactionRecord,
        cloudType: TransactionType,
        mappedAccountId: Long,
        cloudTimestamp: Long
    ): Boolean {
        val sameTimestamp = abs(local.timestamp - cloudTimestamp) <= 1_000L
        val sameAmount = abs(local.amount - cloud.amount) < 0.001
        val sameTitle = local.title.trim().equals(cloud.title.trim(), ignoreCase = true)
        if (local.type == cloudType && sameTimestamp && sameAmount && sameTitle) {
            return true
        }
        val cloudUpdatedMillis = cloud.updatedAt?.toDate()?.time ?: cloudTimestamp
        // If timestamps are close or same title/type (same record edited locally) and local is newer, keep local.
        val likelySameEditedRecord = local.type == cloudType &&
            local.accountId == mappedAccountId &&
            (sameTitle || abs(local.timestamp - cloudTimestamp) <= 60_000L)
        return likelySameEditedRecord && local.timestamp >= cloudUpdatedMillis
    }

    private fun hasSemanticTransactionMatch(
        localTransactions: List<TransactionEntity>,
        cloud: FirestoreTransactionRecord,
        cloudType: TransactionType,
        mappedAccountId: Long,
        cloudTimestamp: Long
    ): Boolean = localTransactions.any { local ->
        local.type == cloudType &&
            local.accountId == mappedAccountId &&
            abs(local.amount - cloud.amount) < 0.001 &&
            abs(local.timestamp - cloudTimestamp) <= 1_000L &&
            local.title.trim().equals(cloud.title.trim(), ignoreCase = true)
    }

    private fun FirestoreAccountRecord.toAccountEntity(
        assignedId: Long,
        resolvedType: AccountType,
        resolvedCurrency: String,
        nowMillis: Long
    ): AccountEntity = AccountEntity(
        id = assignedId,
        name = name,
        type = resolvedType,
        balance = balance,
        creditLimit = creditLimit,
        bankOrProvider = bankOrProvider,
        accountSubtype = accountSubtype,
        cardNetwork = cardNetwork,
        accountNumberLast4 = accountNumberLast4,
        colorArgb = colorArgb,
        currencyCode = resolvedCurrency,
        createdAt = localCreatedAtMillis.takeIf { it > 0L } ?: nowMillis,
        cardPattern = cardPattern,
        isMultiCurrency = multiCurrency,
        secondaryCurrencyCode = secondaryCurrencyCode,
        secondaryBalance = secondaryBalance,
        secondaryCreditLimit = secondaryCreditLimit
    )

    private fun FirestoreTransactionRecord.toTransactionEntity(
        assignedId: Long,
        resolvedType: TransactionType,
        resolvedCategory: ExpenseCategory,
        resolvedAccountId: Long,
        resolvedToAccountId: Long?,
        resolvedCurrency: String,
        resolvedTimestamp: Long
    ): TransactionEntity = TransactionEntity(
        id = assignedId,
        title = title,
        amount = amount,
        type = resolvedType,
        category = resolvedCategory,
        subcategory = subcategory,
        accountId = resolvedAccountId,
        toAccountId = resolvedToAccountId,
        note = note,
        currencyCode = resolvedCurrency,
        timestamp = resolvedTimestamp
    )

    private fun FirestoreSavingsGoalRecord.toGoalEntity(
        assignedId: Long,
        resolvedCurrency: String,
        nowMillis: Long
    ): SavingsGoalEntity = SavingsGoalEntity(
        id = assignedId,
        name = name,
        targetAmount = targetAmount,
        savedAmount = savedAmount,
        dueDateMillis = dueDateMillis,
        colorArgb = colorArgb,
        createdAt = localCreatedAtMillis.takeIf { it > 0L } ?: nowMillis,
        currencyCode = resolvedCurrency
    )

    private fun FirestoreLoanRecord.toLoanEntity(
        assignedId: Long,
        resolvedType: LoanType,
        resolvedCurrency: String,
        nowMillis: Long
    ): LoanEntity = LoanEntity(
        id = assignedId,
        personName = personName,
        loanType = resolvedType,
        totalAmount = totalAmount,
        paidAmount = paidAmount,
        note = note,
        dueDateMillis = dueDateMillis,
        createdAt = localCreatedAtMillis.takeIf { it > 0L } ?: nowMillis,
        currencyCode = resolvedCurrency
    )

    const val PENDING_CLEAR_ALL_KEY = "__CLEAR_ALL__"
}
