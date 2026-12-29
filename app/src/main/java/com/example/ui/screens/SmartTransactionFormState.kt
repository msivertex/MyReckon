package com.example.ui.screens

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.core.CalculatorEngine
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.ExpenseCategory
import com.example.data.model.InvestmentReturnCodec
import com.example.data.model.LoanCategoryCodec
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.ParsedTransferDetail
import com.example.data.model.SubcategoryOption
import com.example.data.model.TransactionNoteCodec
import com.example.data.model.TransactionType
import com.example.data.model.TransferConversionCalculator
import com.example.localization.AppLanguage
import com.example.localization.CustomLabelLocalizationEngine

@Stable
internal class SmartTransactionFormState(
    editingTransaction: TransactionEntity?,
    initialMode: TransactionType,
    initialTxMode: TransactionType,
    initialCurrencyDecimals: Int,
    autoOpenKeypad: Boolean,
    initialCleanNote: String,
    initialManagedCatId: String
) {
    val sessionUpsertedCategories = mutableStateMapOf<String, ManagedCategoryItem>()
    var sessionCategoryRevision by mutableIntStateOf(0)

    private val initialNoteParts = TransactionNoteCodec.parse(initialCleanNote)

    var mode by mutableStateOf(initialTxMode)
    var expression by mutableStateOf(
        editingTransaction?.let { CalculatorEngine.formatResult(it.amount, initialCurrencyDecimals) }.orEmpty()
    )
    var lastResolvedExpression by mutableStateOf("")
    var keypadVisible by mutableStateOf(autoOpenKeypad)
    var title by mutableStateOf(
        if (editingTransaction != null && editingTransaction.type != TransactionType.TRANSFER) {
            editingTransaction.title
        } else {
            ""
        }
    )
    var preservedRecipient by mutableStateOf(initialNoteParts.recipient)
    var preservedFee by mutableStateOf(initialNoteParts.fee)
    var referenceId by mutableStateOf(initialNoteParts.referenceId)
    var note by mutableStateOf(initialNoteParts.userNote)
    var hasManualTypeOverride by mutableStateOf(editingTransaction != null)
    var hasManualCategoryOverride by mutableStateOf(editingTransaction != null)
    var isCategoryAutoDetected by mutableStateOf(false)

    var selectedManagedCategoryId by mutableStateOf(initialManagedCatId)
    var selectedCategory by mutableStateOf(
        editingTransaction?.category ?: defaultLegacyCategoryFor(initialMode)
    )
    var pendingAutoSelectSubcategory by mutableStateOf<Pair<String, SubcategoryOption>?>(null)
    var selectedSubcategoryId by mutableStateOf<String?>(null)
    var selectedSubcategory by mutableStateOf("")

    var selectedAccountId by mutableLongStateOf(0L)
    var toAccountId by mutableLongStateOf(0L)
    var selectedSourceInvestmentId by mutableLongStateOf(0L)
    var selectedTimestamp by mutableLongStateOf(editingTransaction?.timestamp ?: System.currentTimeMillis())

    var customRateText by mutableStateOf("")
    var adjustmentPercentText by mutableStateOf("")
    var fixedAdjustmentText by mutableStateOf("")

    fun syncSubcategoryForCategory(
        selectedManagedCategory: ManagedCategoryItem?,
        editingTransaction: TransactionEntity?,
        initialManagedCatId: String,
        initialTaggedSubcategoryId: String?,
        language: AppLanguage
    ) {
        val initialMatchedSubOpt = if (editingTransaction != null && selectedManagedCategory?.id == initialManagedCatId) {
            LoanCategoryCodec.resolveSubcategoryOption(
                category = selectedManagedCategory,
                rawSub = editingTransaction.subcategory,
                taggedSubId = initialTaggedSubcategoryId
            )
        } else {
            selectedManagedCategory?.subcategories?.firstOrNull { it.isActive }
        }
        val pendingSub = pendingAutoSelectSubcategory
            ?.takeIf { it.first == selectedManagedCategory?.id }
            ?.second
        selectedSubcategoryId = pendingSub?.key
            ?: initialMatchedSubOpt?.key
            ?: initialTaggedSubcategoryId?.takeIf { selectedManagedCategory?.id == initialManagedCatId }

        val preservedFromEdit = if (pendingSub == null && editingTransaction != null && selectedManagedCategory?.id == initialManagedCatId) {
            when {
                initialMatchedSubOpt != null -> initialMatchedSubOpt.label(language)
                else -> {
                    val raw = editingTransaction.subcategory.trim()
                    val duplicatesCat = selectedManagedCategory != null && (
                        raw.equals(selectedManagedCategory.en, ignoreCase = true) ||
                            raw.equals(selectedManagedCategory.bn, ignoreCase = true)
                        )
                    if (raw.isNotBlank() && !duplicatesCat) {
                        CustomLabelLocalizationEngine.resolveRawText(raw, language)
                    } else null
                }
            }
        } else {
            null
        }
        selectedSubcategory = pendingSub?.label(language)
            ?: preservedFromEdit
            ?: selectedManagedCategory?.subcategories?.firstOrNull { it.isActive }?.label(language).orEmpty()
    }

    fun syncTransferRateAndAdjustments(
        editingTransaction: TransactionEntity?,
        initialParsedTransfer: ParsedTransferDetail?,
        autoDefaultAdjPercent: Double
    ) {
        val isEditingSamePair = editingTransaction != null &&
            selectedAccountId == editingTransaction.accountId &&
            toAccountId == editingTransaction.toAccountId &&
            initialParsedTransfer != null &&
            initialParsedTransfer.isRecordedRate

        customRateText = if (isEditingSamePair && initialParsedTransfer.isCrossCurrency) {
            CalculatorEngine.formatResult(initialParsedTransfer.exchangeRate, 4)
        } else {
            ""
        }
        val initialPercent = if (isEditingSamePair) {
            initialParsedTransfer.adjustmentPercent
        } else {
            autoDefaultAdjPercent
        }
        adjustmentPercentText = TransferConversionCalculator.formatEditableDecimal(initialPercent)

        val initialFixed = if (isEditingSamePair) {
            initialParsedTransfer.fixedAdjustmentAmount
        } else {
            0.0
        }
        fixedAdjustmentText = TransferConversionCalculator.formatEditableDecimal(initialFixed)
    }

    fun applyKeypadPress(key: String, currencyMaxDecimals: Int) {
        when (key) {
            "C" -> {
                expression = ""
                lastResolvedExpression = ""
            }
            "=" -> {
                if (expression.isNotEmpty() && !CalculatorEngine.isDivisionByZero(expression)) {
                    val hasOp = CalculatorEngine.hasOperator(expression)
                    val formattedExpr = if (hasOp) {
                        "${CalculatorEngine.formatExpressionDisplay(expression)} ="
                    } else {
                        ""
                    }
                    CalculatorEngine.evaluate(expression)?.let { valRes ->
                        expression = CalculatorEngine.formatResult(valRes, currencyMaxDecimals)
                        lastResolvedExpression = formattedExpr
                        if (!hasOp && valRes > 0.0) {
                            keypadVisible = false
                        }
                    }
                }
            }
            else -> {
                lastResolvedExpression = ""
                expression = CalculatorEngine.applyKeypadInput(
                    currentExpression = expression,
                    key = key,
                    maxDecimals = currencyMaxDecimals
                )
            }
        }
    }

    fun applyManualExpression(raw: String) {
        lastResolvedExpression = ""
        expression = raw
            .replace("*", "×")
            .replace("/", "÷")
            .filter { c -> c.isDigit() || c == '.' || c in listOf('+', '-', '×', '÷', '%', '(', ')') }
            .take(32)
    }

    fun switchMode(
        newMode: TransactionType,
        mergedExpenseCategories: List<ManagedCategoryItem>,
        mergedIncomeCategories: List<ManagedCategoryItem>,
        mergedTransferCategories: List<ManagedCategoryItem>
    ) {
        hasManualTypeOverride = true
        hasManualCategoryOverride = false
        isCategoryAutoDetected = false
        mode = newMode
        val defaultManaged = when (newMode) {
            TransactionType.INCOME -> mergedIncomeCategories.firstOrNull { it.isActive }
                ?: mergedIncomeCategories.firstOrNull()
            TransactionType.TRANSFER -> mergedTransferCategories.firstOrNull { it.isActive }
                ?: mergedTransferCategories.firstOrNull()
            TransactionType.EXPENSE -> mergedExpenseCategories.firstOrNull { it.isActive }
                ?: mergedExpenseCategories.firstOrNull()
        }
        if (defaultManaged != null) {
            selectedManagedCategoryId = defaultManaged.id
            selectedCategory = defaultManaged.legacyCategory ?: defaultLegacyCategoryFor(newMode)
        } else {
            selectedCategory = defaultLegacyCategoryFor(newMode)
        }
    }

    companion object {
        fun defaultLegacyCategoryFor(type: TransactionType): ExpenseCategory = when (type) {
            TransactionType.INCOME -> ExpenseCategory.SALARY_INCOME
            TransactionType.TRANSFER -> ExpenseCategory.TRANSFER
            TransactionType.EXPENSE -> ExpenseCategory.FOOD_DINING
        }

        fun resolveDefaultAccountId(
            accounts: List<AccountEntity>,
            defaultAccountId: Long,
            editingTransaction: TransactionEntity?
        ): Long {
            return editingTransaction?.accountId?.takeIf { id -> accounts.any { it.id == id } }
                ?: accounts.firstOrNull { it.id == defaultAccountId }?.id
                ?: accounts.firstOrNull()?.id
                ?: 0L
        }

        fun resolveInitialToAccountId(
            accounts: List<AccountEntity>,
            resolvedDefaultId: Long,
            editingTransaction: TransactionEntity?
        ): Long {
            return editingTransaction?.toAccountId?.takeIf { id -> accounts.any { it.id == id } }
                ?: accounts.firstOrNull { it.id != resolvedDefaultId }?.id
                ?: resolvedDefaultId
        }
    }
}

internal fun resolveInitialManagedCategoryId(
    editingTransaction: TransactionEntity?,
    initialMode: TransactionType,
    initialTxMode: TransactionType,
    initialInvReturnRef: InvestmentReturnCodec.ParsedInvestmentRef?,
    initialTaggedCategoryId: String?,
    initialTaggedSubcategoryId: String?,
    mergedExpenseCategories: List<ManagedCategoryItem>,
    mergedIncomeCategories: List<ManagedCategoryItem>,
    mergedTransferCategories: List<ManagedCategoryItem>
): String {
    if (editingTransaction == null) {
        val pool = when (initialMode) {
            TransactionType.INCOME -> mergedIncomeCategories
            TransactionType.TRANSFER -> mergedTransferCategories
            TransactionType.EXPENSE -> mergedExpenseCategories
        }
        val fallback = when (initialMode) {
            TransactionType.INCOME -> "inc_salary"
            TransactionType.TRANSFER -> "trf_wallet"
            TransactionType.EXPENSE -> "exp_food_dining"
        }
        return pool.firstOrNull { it.isActive }?.id ?: pool.firstOrNull()?.id ?: fallback
    }
    val pool = when (initialTxMode) {
        TransactionType.INCOME -> mergedIncomeCategories
        TransactionType.EXPENSE -> mergedExpenseCategories
        TransactionType.TRANSFER -> mergedTransferCategories
    }
    if (initialTaggedCategoryId != null && pool.any { it.id == initialTaggedCategoryId }) {
        return initialTaggedCategoryId
    }
    if (initialInvReturnRef != null && initialTxMode == TransactionType.INCOME) {
        return InvestmentReturnCodec.INVESTMENT_RETURN_CATEGORY_ID
    }
    val resolvedKind = LoanCategoryCodec.resolveKind(
        type = initialTxMode,
        title = editingTransaction.title,
        subcategory = editingTransaction.subcategory,
        note = editingTransaction.note
    )
    resolvedKind?.categoryId?.takeIf { id -> pool.any { it.id == id } }?.let { return it }
    if (initialTaggedSubcategoryId != null) {
        pool.firstOrNull { cat -> cat.subcategories.any { it.key.equals(initialTaggedSubcategoryId, true) } }
            ?.id?.let { return it }
    }
    pool.firstOrNull {
        it.en.equals(editingTransaction.subcategory, true) || it.bn.equals(editingTransaction.subcategory, true)
    }?.id?.let { return it }
    pool.firstOrNull { cat ->
        cat.subcategories.any { opt ->
            opt.key.equals(editingTransaction.subcategory, true) ||
                opt.en.equals(editingTransaction.subcategory, true) ||
                opt.bn.equals(editingTransaction.subcategory, true)
        }
    }?.id?.let { return it }
    if (editingTransaction.category == ExpenseCategory.OTHER) {
        pool.firstOrNull { it.id == "exp_other" || it.id == "inc_other" }?.id?.let { return it }
    }
    pool.firstOrNull { it.legacyCategory == editingTransaction.category }?.id?.let { return it }
    pool.firstOrNull()?.id?.let { return it }
    return when (initialTxMode) {
        TransactionType.INCOME -> "inc_salary"
        TransactionType.TRANSFER -> "trf_wallet"
        TransactionType.EXPENSE -> "exp_food_dining"
    }
}
