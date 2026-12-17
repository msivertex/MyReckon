package com.example.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CalculatorEngine
import com.example.data.ai.ReceiptVoucherMatcher
import com.example.data.ai.UnifiedCategoryDetector
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.market.MarketSnapshot
import com.example.data.model.AccountBalanceGuard
import com.example.data.model.AccountNameResolver
import com.example.data.model.AccountType
import com.example.data.model.AppCurrency
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.ExpenseCategory
import com.example.data.model.InvestmentReturnCodec
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.TransactionType
import com.example.data.model.TransferConversionCalculator
import com.example.data.model.TransferNoteCodec
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.BdtFormatter
import com.example.ui.components.CurrencyStyledText
import com.example.ui.components.UnifiedCategoryPickerSection
import com.example.ui.components.WalletSelectionPillGroup
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCrystalColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SmartTransactionModal(
    accounts: List<AccountEntity>,
    initialMode: TransactionType = TransactionType.EXPENSE,
    defaultAccountId: Long = 0L,
    autoOpenKeypad: Boolean = true,
    enableSubcategories: Boolean,
    hapticEnabled: Boolean,
    language: AppLanguage,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSaveExpenseOrIncome: (
        title: String,
        amount: Double,
        type: TransactionType,
        category: ExpenseCategory,
        subcategory: String,
        accountId: Long,
        note: String,
        timestamp: Long
    ) -> Unit,
    onExecuteTransfer: (
        fromId: Long,
        toId: Long,
        amount: Double,
        note: String,
        timestamp: Long
    ) -> Unit,
    defaultCurrencyCode: String = "BDT",
    marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference(),
    onExecuteTransferWithRate: ((
        fromId: Long,
        toId: Long,
        amount: Double,
        note: String,
        timestamp: Long,
        customConversionRate: Double?
    ) -> Unit)? = null,
    managedCategoryOverrides: List<ManagedCategoryItem> = emptyList(),
    deletedCategoryIds: Set<String> = emptySet(),
    onAddCustomCategory: ((ManagedCategoryItem) -> Unit)? = null,
    editingTransaction: TransactionEntity? = null,
    userCountryCode: String = "BD",
    onExecuteTransferWithAdjustment: ((
        fromId: Long,
        toId: Long,
        amount: Double,
        note: String,
        timestamp: Long,
        customConversionRate: Double?,
        adjustmentPercent: Double,
        fixedAdjustmentAmount: Double
    ) -> Unit)? = null,
    categoryOrderExpense: List<String> = emptyList(),
    categoryOrderIncome: List<String> = emptyList(),
    categoryOrderTransfer: List<String> = emptyList(),
    categorySortMode: com.example.data.model.CategorySortMode = com.example.data.model.CategorySortMode.DEFAULT,
    transactions: List<TransactionEntity> = emptyList()
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val crystal = LocalCrystalColors.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val mergedExpenseCategories = remember(
        managedCategoryOverrides,
        deletedCategoryIds,
        categoryOrderExpense,
        categorySortMode,
        transactions
    ) {
        BuiltInCategoriesCatalog.orderedMergedFor(
            type = TransactionType.EXPENSE,
            overrides = managedCategoryOverrides,
            deletedIds = deletedCategoryIds,
            savedOrder = categoryOrderExpense,
            sortMode = categorySortMode,
            usageCountProvider = { item -> computeCategoryUsageCount(item, transactions) }
        )
    }
    val mergedIncomeCategories = remember(
        managedCategoryOverrides,
        deletedCategoryIds,
        categoryOrderIncome,
        categorySortMode,
        transactions
    ) {
        BuiltInCategoriesCatalog.orderedMergedFor(
            type = TransactionType.INCOME,
            overrides = managedCategoryOverrides,
            deletedIds = deletedCategoryIds,
            savedOrder = categoryOrderIncome,
            sortMode = categorySortMode,
            usageCountProvider = { item -> computeCategoryUsageCount(item, transactions) }
        )
    }
    val mergedTransferCategories = remember(
        managedCategoryOverrides,
        deletedCategoryIds,
        categoryOrderTransfer,
        categorySortMode,
        transactions
    ) {
        BuiltInCategoriesCatalog.orderedMergedFor(
            type = TransactionType.TRANSFER,
            overrides = managedCategoryOverrides,
            deletedIds = deletedCategoryIds,
            savedOrder = categoryOrderTransfer,
            sortMode = categorySortMode,
            usageCountProvider = { item -> computeCategoryUsageCount(item, transactions) }
        )
    }
    val mergedAllCategories = remember(mergedExpenseCategories, mergedIncomeCategories, mergedTransferCategories) {
        mergedExpenseCategories + mergedIncomeCategories + mergedTransferCategories
    }

    val isEditMode = editingTransaction != null
    val initialTxMode = editingTransaction?.type ?: initialMode
    val initialInvReturnRef = remember(editingTransaction) {
        editingTransaction?.let { InvestmentReturnCodec.parseRef(it.note) }
    }
    val initialTaggedCategoryId = remember(editingTransaction) {
        editingTransaction?.let { com.example.data.model.LoanCategoryCodec.parseAnyCategoryId(it.note) }
    }
    val initialTaggedSubcategoryId = remember(editingTransaction) {
        editingTransaction?.let { com.example.data.model.LoanCategoryCodec.parseSubcategoryId(it.note) }
    }
    val initialParsedTransfer = remember(editingTransaction, accounts, marketSnapshot) {
        editingTransaction?.takeIf { it.type == TransactionType.TRANSFER }?.let { tx ->
            TransferNoteCodec.parse(tx, tx.toAccountId?.let { destId -> accounts.firstOrNull { a -> a.id == destId } }, marketSnapshot)
        }
    }
    val initialCleanNote = remember(editingTransaction) {
        when {
            editingTransaction == null -> ""
            editingTransaction.type == TransactionType.TRANSFER -> TransferNoteCodec.stripEncodedSegment(editingTransaction.note)
            else -> com.example.data.model.LoanCategoryCodec.stripAllMetadataTags(editingTransaction.note)
        }
    }
    val initialCurrencyDecimals = remember(editingTransaction, defaultCurrencyCode) {
        AppCurrency.fromCode(editingTransaction?.currencyCode ?: defaultCurrencyCode).decimalPlaces.coerceIn(0, 3)
    }
    val initialManagedCatId = remember(editingTransaction, initialTxMode, initialInvReturnRef, initialTaggedCategoryId, mergedExpenseCategories, mergedIncomeCategories) {
        if (editingTransaction != null) {
            val pool = when (initialTxMode) {
                TransactionType.INCOME -> mergedIncomeCategories
                TransactionType.EXPENSE -> mergedExpenseCategories
                TransactionType.TRANSFER -> mergedTransferCategories
            }
            if (initialTaggedCategoryId != null && pool.any { it.id == initialTaggedCategoryId }) {
                initialTaggedCategoryId
            } else if (initialInvReturnRef != null && initialTxMode == TransactionType.INCOME) {
                InvestmentReturnCodec.INVESTMENT_RETURN_CATEGORY_ID
            } else {
                val resolvedKind = com.example.data.model.LoanCategoryCodec.resolveKind(
                    type = initialTxMode,
                    title = editingTransaction.title,
                    subcategory = editingTransaction.subcategory,
                    note = editingTransaction.note
                )
                resolvedKind?.categoryId?.takeIf { id -> pool.any { it.id == id } }
                    ?: initialTaggedSubcategoryId?.let { subId ->
                        pool.firstOrNull { cat -> cat.subcategories.any { it.key.equals(subId, true) } }?.id
                    }
                    ?: pool.firstOrNull { it.en.equals(editingTransaction.subcategory, true) || it.bn.equals(editingTransaction.subcategory, true) }?.id
                    ?: pool.firstOrNull { cat ->
                        cat.subcategories.any { opt ->
                            opt.key.equals(editingTransaction.subcategory, true) ||
                                opt.en.equals(editingTransaction.subcategory, true) ||
                                opt.bn.equals(editingTransaction.subcategory, true)
                        }
                    }?.id
                    ?: if (editingTransaction.category == ExpenseCategory.OTHER) {
                        pool.firstOrNull { it.id == "exp_other" || it.id == "inc_other" }?.id
                    } else {
                        null
                    }
                    ?: pool.firstOrNull { it.legacyCategory == editingTransaction.category }?.id
                    ?: pool.firstOrNull()?.id
                    ?: when (initialTxMode) {
                        TransactionType.INCOME -> "inc_salary"
                        TransactionType.TRANSFER -> "trf_wallet"
                        TransactionType.EXPENSE -> "exp_food_dining"
                    }
            }
        } else {
            when (initialMode) {
                TransactionType.INCOME -> mergedIncomeCategories.firstOrNull()?.id ?: "inc_salary"
                TransactionType.TRANSFER -> "trf_wallet"
                TransactionType.EXPENSE -> mergedExpenseCategories.firstOrNull()?.id ?: "exp_food_dining"
            }
        }
    }

    var mode by remember(editingTransaction?.id) { mutableStateOf(initialTxMode) }
    var expression by remember(editingTransaction?.id) {
        mutableStateOf(
            editingTransaction?.let { CalculatorEngine.formatResult(it.amount, initialCurrencyDecimals) }.orEmpty()
        )
    }
    var lastResolvedExpression by remember(editingTransaction?.id) { mutableStateOf("") }
    var keypadVisible by remember(editingTransaction?.id) { mutableStateOf(autoOpenKeypad) }
    var title by remember(editingTransaction?.id) {
        mutableStateOf(
            if (editingTransaction != null && editingTransaction.type != TransactionType.TRANSFER) editingTransaction.title else ""
        )
    }
    val initialNoteParts = remember(initialCleanNote) {
        com.example.data.model.TransactionNoteCodec.parse(initialCleanNote)
    }
    var preservedRecipient by remember(editingTransaction?.id) { mutableStateOf(initialNoteParts.recipient) }
    var preservedFee by remember(editingTransaction?.id) { mutableStateOf(initialNoteParts.fee) }
    var referenceId by remember(editingTransaction?.id) { mutableStateOf(initialNoteParts.referenceId) }
    var note by remember(editingTransaction?.id) { mutableStateOf(initialNoteParts.userNote) }
    var hasManualTypeOverride by remember(editingTransaction?.id) { mutableStateOf(isEditMode) }
    var hasManualCategoryOverride by remember(editingTransaction?.id) { mutableStateOf(isEditMode) }
    var isCategoryAutoDetected by remember(editingTransaction?.id) { mutableStateOf(false) }

    var selectedManagedCategoryId by remember(editingTransaction?.id) {
        mutableStateOf(initialManagedCatId)
    }
    var selectedCategory by remember(editingTransaction?.id) {
        mutableStateOf(
            editingTransaction?.category ?: when (initialMode) {
                TransactionType.INCOME -> ExpenseCategory.SALARY_INCOME
                TransactionType.TRANSFER -> ExpenseCategory.TRANSFER
                TransactionType.EXPENSE -> ExpenseCategory.FOOD_DINING
            }
        )
    }
    val activeManagedCategories = remember(mode, mergedExpenseCategories, mergedIncomeCategories, mergedTransferCategories) {
        when (mode) {
            TransactionType.INCOME -> mergedIncomeCategories
            TransactionType.EXPENSE -> mergedExpenseCategories
            TransactionType.TRANSFER -> mergedTransferCategories
        }
    }
    val selectedManagedCategory = remember(selectedManagedCategoryId, activeManagedCategories) {
        activeManagedCategories.firstOrNull { it.id == selectedManagedCategoryId }
            ?: activeManagedCategories.firstOrNull()
    }
    val initialMatchedSubOpt = remember(selectedManagedCategory?.id, editingTransaction?.id, initialTaggedSubcategoryId) {
        if (editingTransaction != null && selectedManagedCategory?.id == initialManagedCatId) {
            com.example.data.model.LoanCategoryCodec.resolveSubcategoryOption(
                category = selectedManagedCategory,
                rawSub = editingTransaction.subcategory,
                taggedSubId = initialTaggedSubcategoryId
            )
        } else {
            selectedManagedCategory?.subcategories?.firstOrNull()
        }
    }
    var selectedSubcategoryId by remember(selectedManagedCategory?.id, editingTransaction?.id) {
        mutableStateOf(
            initialMatchedSubOpt?.key
                ?: initialTaggedSubcategoryId?.takeIf { selectedManagedCategory?.id == initialManagedCatId }
        )
    }
    var selectedSubcategory by remember(selectedManagedCategory?.id, editingTransaction?.id) {
        val preservedFromEdit = if (editingTransaction != null && selectedManagedCategory?.id == initialManagedCatId) {
            when {
                initialMatchedSubOpt != null -> initialMatchedSubOpt.label(language)
                else -> {
                    val raw = editingTransaction.subcategory.trim()
                    val duplicatesCat = selectedManagedCategory != null && (
                        raw.equals(selectedManagedCategory.en, ignoreCase = true) ||
                            raw.equals(selectedManagedCategory.bn, ignoreCase = true)
                        )
                    if (raw.isNotBlank() && !duplicatesCat) {
                        com.example.localization.CustomLabelLocalizationEngine.resolveRawText(raw, language)
                    } else null
                }
            }
        } else {
            null
        }
        val initialSub = preservedFromEdit
            ?: selectedManagedCategory?.subcategories?.firstOrNull()?.label(language).orEmpty()
        mutableStateOf(initialSub)
    }

    // Keep the selected subcategory display/input box dynamically localized whenever language,
    // category translations, or background online translation cache updates arrive.
    val localizationCacheRevision = com.example.localization.CustomLabelLocalizationEngine.cacheRevision
    LaunchedEffect(selectedManagedCategory, selectedSubcategoryId, language, localizationCacheRevision) {
        val subs = selectedManagedCategory?.subcategories.orEmpty()
        val matchedById = selectedSubcategoryId?.let { id ->
            subs.firstOrNull { it.key.equals(id, ignoreCase = true) }
        }
        if (matchedById != null) {
            val localized = matchedById.label(language)
            if (localized.isNotBlank() && selectedSubcategory != localized) {
                selectedSubcategory = localized
            }
            return@LaunchedEffect
        }
        val currentText = selectedSubcategory.trim()
        if (currentText.isNotBlank()) {
            val matchedByLabel = subs.firstOrNull { sub ->
                sub.key.equals(currentText, ignoreCase = true) ||
                    com.example.localization.CustomLabelLocalizationEngine.matchesAnyLabel(
                        query = currentText,
                        en = sub.en,
                        bn = sub.bn,
                        originalLabel = sub.originalLabel,
                        translations = sub.translations
                    )
            }
            if (matchedByLabel != null) {
                selectedSubcategoryId = matchedByLabel.key
                val localized = matchedByLabel.label(language)
                if (localized.isNotBlank() && selectedSubcategory != localized) {
                    selectedSubcategory = localized
                }
            } else {
                val resolved = com.example.localization.CustomLabelLocalizationEngine.resolveRawText(currentText, language)
                if (resolved.isNotBlank() && resolved != selectedSubcategory) {
                    selectedSubcategory = resolved
                }
            }
        }
    }

    // Unified live category & type detection as user types title/note (unless manually overridden)
    LaunchedEffect(title, note, mergedAllCategories) {
        val combined = "$title $note".trim()
        if (combined.length < 2) {
            isCategoryAutoDetected = false
            return@LaunchedEffect
        }
        val effectiveMode = if (!hasManualTypeOverride) {
            val detectedType = UnifiedCategoryDetector.detectTransactionType(combined, mode)
            if (detectedType != mode) {
                mode = detectedType
            }
            detectedType
        } else {
            mode
        }
        if (!hasManualCategoryOverride && effectiveMode != TransactionType.TRANSFER) {
            val detected = UnifiedCategoryDetector.detectCategory(
                text = combined,
                type = effectiveMode,
                managedCategories = mergedAllCategories,
                language = language
            )
            val isSpecificMatch = detected.isExactCustomMatch ||
                (detected.managedCategory.id != "exp_other" && detected.managedCategory.id != "inc_other")
            if (isSpecificMatch) {
                selectedManagedCategoryId = detected.managedCategory.id
                selectedCategory = detected.legacyCategory
                val matchedSub = detected.matchedSubcategory
                    ?: detected.managedCategory.subcategories.firstOrNull()
                if (matchedSub != null) {
                    selectedSubcategoryId = matchedSub.key
                    selectedSubcategory = matchedSub.label(language)
                }
                isCategoryAutoDetected = true
            }
        }
    }

    val resolvedDefaultId = remember(accounts, defaultAccountId, editingTransaction?.id) {
        editingTransaction?.accountId?.takeIf { id -> accounts.any { it.id == id } }
            ?: accounts.firstOrNull { it.id == defaultAccountId }?.id
            ?: accounts.firstOrNull()?.id
            ?: 0L
    }
    var selectedAccountId by remember(resolvedDefaultId, editingTransaction?.id) { mutableLongStateOf(resolvedDefaultId) }
    var toAccountId by remember(accounts, resolvedDefaultId, editingTransaction?.id) {
        mutableLongStateOf(
            editingTransaction?.toAccountId?.takeIf { id -> accounts.any { it.id == id } }
                ?: accounts.firstOrNull { it.id != resolvedDefaultId }?.id
                ?: resolvedDefaultId
        )
    }
    val investmentAccounts = remember(accounts) {
        accounts.filter { it.type.isInvestmentOrBusiness }
    }
    val liquidAccounts = remember(accounts) {
        accounts.filter { it.type.isLiquid }
    }
    val isInvestmentReturnSelected = mode == TransactionType.INCOME &&
        selectedManagedCategoryId == InvestmentReturnCodec.INVESTMENT_RETURN_CATEGORY_ID
    var selectedSourceInvestmentId by remember(investmentAccounts, editingTransaction?.id) {
        mutableLongStateOf(
            initialInvReturnRef?.accountId?.takeIf { id -> investmentAccounts.any { it.id == id } }
                ?: investmentAccounts.firstOrNull()?.id
                ?: 0L
        )
    }
    LaunchedEffect(isInvestmentReturnSelected, accounts) {
        if (isInvestmentReturnSelected) {
            val currentAcc = accounts.firstOrNull { it.id == selectedAccountId }
            if (currentAcc?.type?.isInvestmentOrBusiness == true && liquidAccounts.isNotEmpty()) {
                selectedAccountId = liquidAccounts.first().id
            }
            if (selectedSourceInvestmentId == 0L && investmentAccounts.isNotEmpty()) {
                selectedSourceInvestmentId = investmentAccounts.first().id
            }
        }
    }
    var selectedTimestamp by remember(editingTransaction?.id) {
        mutableLongStateOf(editingTransaction?.timestamp ?: System.currentTimeMillis())
    }
    var customRateText by remember(selectedAccountId, toAccountId, editingTransaction?.id) {
        mutableStateOf(
            if (editingTransaction != null &&
                selectedAccountId == editingTransaction.accountId &&
                toAccountId == editingTransaction.toAccountId &&
                initialParsedTransfer != null &&
                initialParsedTransfer.isCrossCurrency &&
                initialParsedTransfer.isRecordedRate
            ) {
                CalculatorEngine.formatResult(initialParsedTransfer.exchangeRate, 4)
            } else {
                ""
            }
        )
    }

    val activeAccount = accounts.firstOrNull { it.id == selectedAccountId }
    val destAccount = accounts.firstOrNull { it.id == toAccountId }
    val activeCurrencyCode = activeAccount?.currencyCode ?: defaultCurrencyCode
    val activeCurrency = AppCurrency.fromCode(activeCurrencyCode)
    val currencyMaxDecimals = activeCurrency.decimalPlaces.coerceIn(0, 3)

    val autoDefaultAdjPercent = remember(activeAccount?.currencyCode, destAccount?.currencyCode, userCountryCode) {
        if (activeAccount != null && destAccount != null) {
            TransferConversionCalculator.defaultAdjustmentPercent(
                sourceCurrencyCode = activeAccount.currencyCode,
                destCurrencyCode = destAccount.currencyCode,
                userCountryCode = userCountryCode
            )
        } else {
            0.0
        }
    }
    var adjustmentPercentText by remember(selectedAccountId, toAccountId, editingTransaction?.id, userCountryCode) {
        val isEditingSamePair = editingTransaction != null &&
            selectedAccountId == editingTransaction.accountId &&
            toAccountId == editingTransaction.toAccountId &&
            initialParsedTransfer != null &&
            initialParsedTransfer.isRecordedRate
        val initialPercent = if (isEditingSamePair) {
            initialParsedTransfer.adjustmentPercent
        } else {
            autoDefaultAdjPercent
        }
        mutableStateOf(TransferConversionCalculator.formatEditableDecimal(initialPercent))
    }
    var fixedAdjustmentText by remember(selectedAccountId, toAccountId, editingTransaction?.id) {
        val isEditingSamePair = editingTransaction != null &&
            selectedAccountId == editingTransaction.accountId &&
            toAccountId == editingTransaction.toAccountId &&
            initialParsedTransfer != null &&
            initialParsedTransfer.isRecordedRate
        val initialFixed = if (isEditingSamePair) {
            initialParsedTransfer.fixedAdjustmentAmount
        } else {
            0.0
        }
        mutableStateOf(TransferConversionCalculator.formatEditableDecimal(initialFixed))
    }

    val isDivisionByZero = remember(expression) {
        CalculatorEngine.isDivisionByZero(expression)
    }
    val evaluatedAmount = remember(expression, currencyMaxDecimals) {
        val raw = CalculatorEngine.evaluate(expression) ?: 0.0
        if (raw <= 0.0) 0.0 else CalculatorEngine.roundToCurrency(raw, currencyMaxDecimals)
    }
    val isCrossCurrencyTransfer = mode == TransactionType.TRANSFER &&
        activeAccount != null &&
        destAccount != null &&
        !activeAccount.currencyCode.equals(destAccount.currencyCode, ignoreCase = true)
    val marketTransferRate = remember(activeAccount?.currencyCode, destAccount?.currencyCode, marketSnapshot) {
        if (activeAccount != null && destAccount != null &&
            !activeAccount.currencyCode.equals(destAccount.currencyCode, ignoreCase = true)
        ) {
            marketSnapshot.convertCurrencyCode(1.0, activeAccount.currencyCode, destAccount.currencyCode)
        } else {
            1.0
        }
    }
    val effectiveTransferRate = customRateText.toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }
        ?: marketTransferRate
    val parsedAdjustmentPercent = remember(adjustmentPercentText) {
        TransferConversionCalculator.parseSignedDecimalOrZero(adjustmentPercentText)
    }
    val parsedFixedAdjustment = remember(fixedAdjustmentText) {
        TransferConversionCalculator.parseSignedDecimalOrZero(fixedAdjustmentText)
    }
    val transferBreakdown = remember(
        mode,
        evaluatedAmount,
        activeAccount?.currencyCode,
        destAccount?.currencyCode,
        effectiveTransferRate,
        parsedAdjustmentPercent,
        parsedFixedAdjustment
    ) {
        if (mode == TransactionType.TRANSFER && activeAccount != null && destAccount != null) {
            TransferConversionCalculator.calculate(
                sourceAmount = evaluatedAmount,
                sourceCurrencyCode = activeAccount.currencyCode,
                destCurrencyCode = destAccount.currencyCode,
                exchangeRate = effectiveTransferRate,
                adjustmentPercent = parsedAdjustmentPercent,
                fixedAdjustmentAmount = parsedFixedAdjustment
            )
        } else {
            null
        }
    }

    val appHaptics = com.example.core.LocalAppHaptics.current
    val hapticContext = androidx.compose.ui.platform.LocalContext.current
    val hapticView = androidx.compose.ui.platform.LocalView.current
    fun triggerHaptic() {
        if (!hapticEnabled) return
        if (appHaptics !== com.example.core.NoOpAppHapticController) {
            appHaptics.trigger(com.example.core.HapticStyle.LIGHT_TAP)
        } else {
            com.example.core.DeviceHapticEngine.vibrate(
                context = hapticContext,
                view = hapticView,
                composeHaptic = haptic,
                style = com.example.core.HapticStyle.LIGHT_TAP,
                enabled = true
            )
        }
    }

    fun onKeypadPress(key: String) {
        triggerHaptic()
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

    val activeTzId = java.util.TimeZone.getDefault().id
    val is24Hour = DateFormat.is24HourFormat(context)
    val dateOnlyFormatter = remember(activeTzId, language) {
        SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag(language.localeTag)).apply {
            timeZone = java.util.TimeZone.getTimeZone(activeTzId)
        }
    }
    val timeOnlyFormatter = remember(activeTzId, language, is24Hour) {
        SimpleDateFormat(
            if (is24Hour) "HH:mm" else "hh:mm a",
            Locale.forLanguageTag(language.localeTag)
        ).apply {
            timeZone = java.util.TimeZone.getTimeZone(activeTzId)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (isEditMode) {
                    if (language == AppLanguage.BN) "লেনদেন এডিট করুন" else "Edit Transaction"
                } else {
                    strings.addTransactionTitle
                },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("smart_tx_modal_title")
            )

            // 3 Transaction Modes: Expense, Income, Transfer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    TransactionType.EXPENSE to strings.expenseLabel,
                    TransactionType.INCOME to strings.incomeLabel,
                    TransactionType.TRANSFER to strings.transferLabel
                ).forEach { (m, label) ->
                    FilterChip(
                        selected = mode == m,
                        onClick = {
                            triggerHaptic()
                            hasManualTypeOverride = true
                            hasManualCategoryOverride = false
                            isCategoryAutoDetected = false
                            mode = m
                            val defaultManaged = when (m) {
                                TransactionType.INCOME -> mergedIncomeCategories.firstOrNull()
                                TransactionType.TRANSFER -> mergedTransferCategories.firstOrNull()
                                TransactionType.EXPENSE -> mergedExpenseCategories.firstOrNull()
                            }
                            if (defaultManaged != null) {
                                selectedManagedCategoryId = defaultManaged.id
                                selectedCategory = defaultManaged.legacyCategory ?: when (m) {
                                    TransactionType.INCOME -> ExpenseCategory.SALARY_INCOME
                                    TransactionType.TRANSFER -> ExpenseCategory.TRANSFER
                                    TransactionType.EXPENSE -> ExpenseCategory.FOOD_DINING
                                }
                            } else {
                                selectedCategory = when (m) {
                                    TransactionType.INCOME -> ExpenseCategory.SALARY_INCOME
                                    TransactionType.TRANSFER -> ExpenseCategory.TRANSFER
                                    TransactionType.EXPENSE -> ExpenseCategory.FOOD_DINING
                                }
                            }
                        },
                        label = { Text(label) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tx_mode_${m.name}")
                    )
                }
            }

            // Clean Amount & Live Financial Calculator Display Box
            val amountHeaderTitle = if (language == AppLanguage.BN) {
                "পরিমাণ (${activeCurrency.code})"
            } else {
                "Amount (${activeCurrency.code})"
            }
            val liveExpressionLine = remember(expression, lastResolvedExpression) {
                when {
                    CalculatorEngine.hasOperator(expression) ->
                        CalculatorEngine.formatExpressionDisplay(expression)
                    lastResolvedExpression.isNotBlank() ->
                        lastResolvedExpression
                    expression.contains(".") ->
                        expression
                    else -> ""
                }
            }

            Surface(
                color = if (crystal.isDark) Color(0xFF101929) else MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isDivisionByZero) {
                        crystal.liabilityRed.copy(alpha = 0.65f)
                    } else {
                        crystal.glassBorder
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(keypadVisible) {
                                detectTapGestures {
                                    if (!keypadVisible) {
                                        triggerHaptic()
                                        keypadVisible = true
                                    }
                                }
                            }
                            .testTag("calc_amount_card")
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        // Concise Header: "পরিমাণ (BDT)" + Currency Flag/Code Badge + Collapse Chevron ("⌄")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Calculate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = amountHeaderTitle,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = crystal.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("calc_amount_header_title")
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(
                                        alpha = if (crystal.isDark) 0.18f else 0.12f
                                    ),
                                    border = BorderStroke(
                                        width = 0.8.dp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
                                    ),
                                    modifier = Modifier.testTag("calc_currency_badge")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = activeCurrency.flag,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = activeCurrency.code,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                if (keypadVisible) {
                                    Surface(
                                        onClick = {
                                            triggerHaptic()
                                            keypadVisible = false
                                        },
                                        shape = CircleShape,
                                        color = if (crystal.isDark) {
                                            Color(0xFF1B273C)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                        border = BorderStroke(
                                            width = 0.9.dp,
                                            color = if (crystal.isDark) {
                                                crystal.glassBorder
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
                                            }
                                        ),
                                        modifier = Modifier
                                            .size(30.dp)
                                            .testTag("calc_keypad_collapse_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.KeyboardArrowDown,
                                                contentDescription = strings.hideKeypadBtn,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Live Calculation Expression Preview Line directly above the main amount
                        if (liveExpressionLine.isNotEmpty() || isDivisionByZero) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isDivisionByZero) {
                                    Text(
                                        text = if (language == AppLanguage.BN) {
                                            "০ দিয়ে ভাগ করা যাবে না"
                                        } else {
                                            "Cannot divide by 0"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = crystal.liabilityRed,
                                        modifier = Modifier.testTag("calc_div_zero_error")
                                    )
                                } else {
                                    Spacer(modifier = Modifier.size(1.dp))
                                }
                                if (liveExpressionLine.isNotEmpty()) {
                                    Text(
                                        text = liveExpressionLine,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Medium,
                                            letterSpacing = 0.4.sp
                                        ),
                                        color = if (CalculatorEngine.hasOperator(expression)) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.92f)
                                        } else {
                                            crystal.mutedText
                                        },
                                        textAlign = TextAlign.End,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .testTag("calc_expression_preview")
                                    )
                                }
                            }
                        }

                        CurrencyStyledText(
                            text = BdtFormatter.formatCurrency(evaluatedAmount, activeCurrencyCode, language),
                            language = language,
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 32.sp
                            ),
                            color = when (mode) {
                                TransactionType.EXPENSE -> crystal.liabilityRed
                                TransactionType.INCOME -> crystal.assetGreen
                                TransactionType.TRANSFER -> MaterialTheme.colorScheme.primary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            enforceLtrPairOrder = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calc_display_amount")
                        )

                        if (mode == TransactionType.TRANSFER && activeAccount != null && destAccount != null) {
                            val routePreview = AccountNameResolver.formatTransferRouteTitle(
                                fromAccount = activeAccount,
                                toAccount = destAccount,
                                allAccounts = accounts,
                                language = language
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = routePreview,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                modifier = Modifier.testTag("transfer_route_preview")
                            )
                            if (activeAccount.type.isInvestmentOrBusiness || destAccount.type.isInvestmentOrBusiness) {
                                Spacer(modifier = Modifier.height(4.dp))
                                val investmentTransferHint = when {
                                    destAccount.type.isInvestmentOrBusiness -> if (language == AppLanguage.BN) {
                                        "মূলধন বিনিয়োগ • দৈনিক খরচ হিসেবে গণ্য হবে না"
                                    } else {
                                        "Capital Allocation • Not counted as a daily expense"
                                    }
                                    else -> if (language == AppLanguage.BN) {
                                        "মূলধন ফেরত • বিনিয়োগকৃত মূলধন কমে ওয়ালেটে যোগ হবে"
                                    } else {
                                        "Capital Return • Reduces invested capital & credits wallet"
                                    }
                                }
                                Text(
                                    text = investmentTransferHint,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = crystal.assetGreen,
                                    modifier = Modifier.testTag("transfer_investment_rule_hint")
                                )
                            }
                            if (transferBreakdown != null && (isCrossCurrencyTransfer || transferBreakdown.hasAdjustment)) {
                                val srcLabel = AccountNameResolver.currencyShortLabel(activeAccount.currencyCode)
                                val dstCur = AppCurrency.fromCode(destAccount.currencyCode)
                                val rateFormatted = BdtFormatter.formatCurrency(effectiveTransferRate, dstCur.code, language)
                                val oneDigit = if (language == AppLanguage.BN) "১" else "1"
                                val adjBadge = TransferNoteCodec.formatAdjustmentBadge(
                                    adjustmentPercent = transferBreakdown.adjustmentPercent,
                                    fixedAdjustmentAmount = transferBreakdown.fixedAdjustmentAmount,
                                    destCurrencyCode = dstCur.code,
                                    language = language
                                )
                                val adjSuffix = if (adjBadge.isNotBlank()) " ($adjBadge)" else ""
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = when {
                                        evaluatedAmount > 0.0 && isCrossCurrencyTransfer ->
                                            "${BdtFormatter.formatCurrency(evaluatedAmount, activeAccount.currencyCode, language)} → ${BdtFormatter.formatCurrency(transferBreakdown.finalCreditedAmount, dstCur.code, language)} • $oneDigit $srcLabel = $rateFormatted$adjSuffix"
                                        evaluatedAmount > 0.0 ->
                                            "${BdtFormatter.formatCurrency(evaluatedAmount, activeAccount.currencyCode, language)} → ${BdtFormatter.formatCurrency(transferBreakdown.finalCreditedAmount, dstCur.code, language)}$adjSuffix"
                                        else ->
                                            "$oneDigit $srcLabel = $rateFormatted$adjSuffix"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = crystal.assetGreen,
                                    modifier = Modifier.testTag("transfer_conversion_preview")
                                )
                            }
                        }
                    }

                    if (keypadVisible) {
                        HorizontalDivider(
                            thickness = 0.8.dp,
                            color = crystal.glassBorder.copy(alpha = if (crystal.isDark) 0.72f else 0.55f)
                        )
                        SmartCalculatorKeypad(
                            decimalEnabled = currencyMaxDecimals > 0,
                            language = language,
                            onKeyPress = ::onKeypadPress
                        )
                    }
                }
            }

            if (!keypadVisible) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = expression,
                        onValueChange = { raw ->
                            lastResolvedExpression = ""
                            expression = raw
                                .replace("*", "×")
                                .replace("/", "÷")
                                .filter { c -> c.isDigit() || c == '.' || c in listOf('+', '-', '×', '÷', '%', '(', ')') }
                                .take(32)
                        },
                        label = { Text(if (language.isBangla) "পরিমাণ" else "Amount") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calc_manual_amount_input")
                    )
                    Surface(
                        onClick = {
                            triggerHaptic()
                            keypadVisible = true
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.16f else 0.10f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.34f else 0.24f)
                        ),
                        modifier = Modifier
                            .align(Alignment.End)
                            .testTag("calc_keypad_toggle_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Calculate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = strings.showKeypadBtn,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Account / Wallet Selectors
            if (mode == TransactionType.TRANSFER) {
                Text(text = strings.fromWalletLabel, style = MaterialTheme.typography.labelLarge)
                WalletSelectionPillGroup(
                    accounts = accounts,
                    allAccounts = accounts,
                    selectedAccountId = selectedAccountId,
                    language = language,
                    testTagPrefix = "tx_from_account",
                    onSelectAccount = { acc ->
                        triggerHaptic()
                        selectedAccountId = acc.id
                    }
                )

                Text(text = strings.toWalletLabel, style = MaterialTheme.typography.labelLarge)
                WalletSelectionPillGroup(
                    accounts = accounts,
                    allAccounts = accounts,
                    selectedAccountId = toAccountId,
                    language = language,
                    testTagPrefix = "tx_to_account",
                    onSelectAccount = { acc ->
                        triggerHaptic()
                        toAccountId = acc.id
                    }
                )

                if (isCrossCurrencyTransfer && activeAccount != null && destAccount != null) {
                    val srcLabel = AccountNameResolver.currencyShortLabel(activeAccount.currencyCode)
                    val dstLabel = AccountNameResolver.currencyShortLabel(destAccount.currencyCode)
                    val rateHint = String.format(Locale.US, "%.2f", marketTransferRate)
                    OutlinedTextField(
                        value = customRateText,
                        onValueChange = { input ->
                            customRateText = input.filter { ch -> ch.isDigit() || ch == '.' }
                        },
                        label = {
                            Text(
                                if (language == AppLanguage.BN) {
                                    "এক্সচেঞ্জ রেট (১ $srcLabel = ? $dstLabel)"
                                } else {
                                    "Exchange Rate (1 $srcLabel = ? $dstLabel)"
                                }
                            )
                        },
                        placeholder = { Text(rateHint) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("transfer_rate_input")
                    )
                }

                if (activeAccount != null && destAccount != null && activeAccount.id != destAccount.id) {
                    val dstCur = AppCurrency.fromCode(destAccount.currencyCode)
                    val dstLabel = AccountNameResolver.currencyShortLabel(destAccount.currencyCode)
                    val isBn = language == AppLanguage.BN

                    // Smart auto-fill badge + quick adjustment chips
                    Surface(
                        color = if (autoDefaultAdjPercent > 0.0) {
                            crystal.assetGreenBg
                        } else if (crystal.isDark) {
                            Color.White.copy(alpha = 0.05f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = 0.8.dp,
                            color = if (autoDefaultAdjPercent > 0.0) {
                                crystal.assetGreen.copy(alpha = 0.36f)
                            } else {
                                crystal.glassBorder
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (autoDefaultAdjPercent > 0.0) {
                                if (isBn) {
                                    "বাংলাদেশ রেমিট্যান্স প্রণোদনা (+২.৫% স্বয়ংক্রিয় • পরিবর্তনযোগ্য)"
                                } else {
                                    "Bangladesh remittance incentive (+2.5% auto • editable)"
                                }
                            } else {
                                if (isBn) {
                                    "সমন্বয় ডিফল্ট ০% • ম্যানুয়ালি % বা নির্দিষ্ট পরিমাণ দিন"
                                } else {
                                    "Default 0% • Enter custom % or fixed adjustment"
                                }
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (autoDefaultAdjPercent > 0.0) crystal.assetGreen else crystal.mutedText,
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("transfer_adjustment_auto_badge")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (autoDefaultAdjPercent > 0.0) {
                            val is25Selected = kotlin.math.abs(parsedAdjustmentPercent - TransferConversionCalculator.BANGLADESH_REMITTANCE_INCENTIVE_PERCENT) < 0.001
                            FilterChip(
                                selected = is25Selected,
                                onClick = {
                                    triggerHaptic()
                                    adjustmentPercentText = TransferConversionCalculator.formatEditableDecimal(
                                        TransferConversionCalculator.BANGLADESH_REMITTANCE_INCENTIVE_PERCENT
                                    )
                                },
                                label = {
                                    Text(if (isBn) "+২.৫%" else "+2.5%")
                                },
                                modifier = Modifier.testTag("transfer_percent_chip_bd_2_5")
                            )
                        }
                        val isZeroSelected = kotlin.math.abs(parsedAdjustmentPercent) < 0.001
                        FilterChip(
                            selected = isZeroSelected,
                            onClick = {
                                triggerHaptic()
                                adjustmentPercentText = ""
                            },
                            label = {
                                Text(if (isBn) "০%" else "0%")
                            },
                            modifier = Modifier.testTag("transfer_percent_chip_0")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = adjustmentPercentText,
                            onValueChange = { raw ->
                                adjustmentPercentText = TransferConversionCalculator.sanitizeSignedDecimalInput(raw, maxLength = 8)
                            },
                            label = {
                                Text(if (isBn) "সমন্বয় (%)" else "Adjustment (%)")
                            },
                            placeholder = { Text(if (isBn) "০" else "0") },
                            suffix = { Text("%") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("transfer_adjustment_percent_input")
                        )
                        OutlinedTextField(
                            value = fixedAdjustmentText,
                            onValueChange = { raw ->
                                fixedAdjustmentText = TransferConversionCalculator.sanitizeSignedDecimalInput(raw, maxLength = 12)
                            },
                            label = {
                                Text(if (isBn) "নির্দিষ্ট ($dstLabel)" else "Fixed ($dstLabel)")
                            },
                            placeholder = { Text(if (isBn) "০" else "0") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("transfer_fixed_adjustment_input")
                        )
                    }

                    if (transferBreakdown != null && (evaluatedAmount > 0.0 || isCrossCurrencyTransfer || transferBreakdown.hasAdjustment)) {
                        val destBaseBalance = remember(destAccount, editingTransaction, initialParsedTransfer) {
                            var bal = destAccount.balance
                            val oldTx = editingTransaction
                            if (oldTx != null && oldTx.type == TransactionType.TRANSFER) {
                                if (oldTx.toAccountId == destAccount.id) {
                                    val revAmt = if (initialParsedTransfer != null && initialParsedTransfer.isRecordedRate) {
                                        initialParsedTransfer.receivedAmount
                                    } else {
                                        oldTx.amount
                                    }
                                    bal = if (destAccount.type == AccountType.CREDIT_CARD) {
                                        AccountBalanceGuard.clampNonNegative(bal + revAmt)
                                    } else {
                                        AccountBalanceGuard.deductOrZero(bal, revAmt)
                                    }
                                }
                                if (oldTx.accountId == destAccount.id) {
                                    bal = if (destAccount.type == AccountType.CREDIT_CARD) {
                                        AccountBalanceGuard.deductOrZero(bal, oldTx.amount)
                                    } else {
                                        AccountBalanceGuard.clampNonNegative(AccountBalanceGuard.clampNonNegative(bal) + oldTx.amount)
                                    }
                                }
                            }
                            bal
                        }
                        val projectedTargetBalance = if (destAccount.type == AccountType.CREDIT_CARD) {
                            AccountBalanceGuard.deductOrZero(destBaseBalance, transferBreakdown.finalCreditedAmount)
                        } else {
                            AccountBalanceGuard.clampNonNegative(
                                AccountBalanceGuard.clampNonNegative(destBaseBalance) + transferBreakdown.finalCreditedAmount
                            )
                        }
                        val targetDisplayName = AccountNameResolver.formatTransferEndpoint(destAccount, accounts, language)
                        val deltaSign = if (destAccount.type == AccountType.CREDIT_CARD) "-" else "+"

                        Surface(
                            color = if (crystal.isDark) Color(0xFF132033) else Color(0xFFF1F8F5),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, crystal.assetGreen.copy(alpha = if (crystal.isDark) 0.42f else 0.32f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("transfer_final_summary_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isBn) {
                                        "চূড়ান্ত স্থানান্তর ও প্রাপক অ্যাকাউন্ট প্রিভিউ"
                                    } else {
                                        "Final Transfer & Target Account Preview"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = crystal.mutedText
                                )

                                if (transferBreakdown.isCrossCurrency) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("transfer_base_converted_row"),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isBn) "মূল রূপান্তর" else "Base Converted",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = crystal.mutedText
                                        )
                                        Text(
                                            text = BdtFormatter.formatCurrency(transferBreakdown.baseConvertedAmount, dstCur.code, language),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                if (kotlin.math.abs(transferBreakdown.adjustmentPercent) >= 0.0001) {
                                    val pctLabel = TransferConversionCalculator.formatLocalizedPercent(
                                        transferBreakdown.adjustmentPercent,
                                        language
                                    )
                                    val pctSign = if (transferBreakdown.percentAdjustmentAmount >= 0.0) "+" else "-"
                                    val pctAmountFmt = BdtFormatter.formatCurrency(
                                        kotlin.math.abs(transferBreakdown.percentAdjustmentAmount),
                                        dstCur.code,
                                        language
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("transfer_percent_adjustment_row"),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isBn) "সমন্বয় ($pctLabel)" else "Adjustment ($pctLabel)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = crystal.mutedText
                                        )
                                        Text(
                                            text = "$pctSign$pctAmountFmt",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = if (transferBreakdown.percentAdjustmentAmount >= 0.0) {
                                                crystal.assetGreen
                                            } else {
                                                crystal.liabilityRed
                                            }
                                        )
                                    }
                                }

                                if (kotlin.math.abs(transferBreakdown.fixedAdjustmentAmount) >= 0.0005) {
                                    val fixSign = if (transferBreakdown.fixedAdjustmentAmount >= 0.0) "+" else "-"
                                    val fixAmountFmt = BdtFormatter.formatCurrency(
                                        kotlin.math.abs(transferBreakdown.fixedAdjustmentAmount),
                                        dstCur.code,
                                        language
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("transfer_fixed_adjustment_row"),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isBn) "নির্দিষ্ট সমন্বয়" else "Fixed Adjustment",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = crystal.mutedText
                                        )
                                        Text(
                                            text = "$fixSign$fixAmountFmt",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = if (transferBreakdown.fixedAdjustmentAmount >= 0.0) {
                                                crystal.assetGreen
                                            } else {
                                                crystal.liabilityRed
                                            }
                                        )
                                    }
                                }

                                HorizontalDivider(thickness = 0.7.dp, color = crystal.glassBorder)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isBn) "চূড়ান্ত প্রাপ্য পরিমাণ" else "Final Credited Amount",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = BdtFormatter.formatCurrency(transferBreakdown.finalCreditedAmount, dstCur.code, language),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = crystal.assetGreen,
                                        modifier = Modifier.testTag("transfer_final_credited_amount")
                                    )
                                }

                                Surface(
                                    color = if (crystal.isDark) Color.White.copy(alpha = 0.05f) else Color.White,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(0.7.dp, crystal.glassBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .semantics(mergeDescendants = true) {}
                                        .testTag("transfer_target_card_preview")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 11.dp, vertical = 9.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = targetDisplayName,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (transferBreakdown.finalCreditedAmount > 0.0) {
                                                Text(
                                                    text = "$deltaSign${BdtFormatter.formatCurrency(transferBreakdown.finalCreditedAmount, dstCur.code, language)}",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = crystal.assetGreen
                                                )
                                            }
                                        }
                                        val curBalStr = BdtFormatter.formatBalance(destBaseBalance, dstCur.code, language)
                                        val nextBalStr = BdtFormatter.formatBalance(projectedTargetBalance, dstCur.code, language)
                                        Text(
                                            text = if (isBn) {
                                                "নতুন ব্যালেন্স: $curBalStr → $nextBalStr"
                                            } else {
                                                "New Balance: $curBalStr → $nextBalStr"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = crystal.mutedText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val selectedLoanKind = com.example.data.model.LoanCategoryCodec.kindForCategoryId(selectedManagedCategory?.id)
                val dynamicTitleLabel = when {
                    selectedLoanKind != null -> com.example.data.model.LoanCategoryCodec.titleFieldLabel(selectedLoanKind, language)
                    mode == TransactionType.INCOME -> if (language.isBangla) {
                        "ক্রেতা / গ্রাহক / আয়ের উৎস"
                    } else {
                        "Buyer / Customer / Income Source"
                    }
                    else -> if (language.isBangla) {
                        "দোকান / রেস্টুরেন্ট / খরচের বিবরণ"
                    } else {
                        "Store / Merchant / Expense Title"
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(dynamicTitleLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_title_input")
                )

                val selectableAccounts = if (isInvestmentReturnSelected && liquidAccounts.isNotEmpty()) {
                    liquidAccounts
                } else {
                    accounts
                }
                val walletSelectorTitle = when {
                    isInvestmentReturnSelected -> if (language.isBangla) {
                        "লাভ গ্রহণের ওয়ালেট (ব্যাংক / এমএফএস / ক্যাশ)"
                    } else {
                        "Receiving Wallet (Bank / MFS / Cash)"
                    }
                    mode == TransactionType.INCOME -> if (language.isBangla) {
                        "জমা হওয়ার ওয়ালেট / অ্যাকাউন্ট"
                    } else {
                        "Receiving Wallet / Account"
                    }
                    else -> if (language.isBangla) {
                        "পেমেন্ট ওয়ালেট / কার্ড"
                    } else {
                        strings.selectWalletLabel
                    }
                }
                Text(text = walletSelectorTitle, style = MaterialTheme.typography.labelLarge)
                WalletSelectionPillGroup(
                    accounts = selectableAccounts,
                    allAccounts = accounts,
                    selectedAccountId = selectedAccountId,
                    language = language,
                    testTagPrefix = "tx_select_account",
                    onSelectAccount = { acc ->
                        triggerHaptic()
                        selectedAccountId = acc.id
                    }
                )

                if (mode == TransactionType.EXPENSE && activeAccount?.type?.isInvestmentOrBusiness == true) {
                    Surface(
                        color = crystal.warningAmberBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.8.dp, crystal.warningAmber.copy(alpha = 0.40f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tx_business_expense_hint")
                    ) {
                        Text(
                            text = if (language == AppLanguage.BN) {
                                "ব্যবসায়িক খরচ • এই খরচ নির্বাচিত ব্যবসার মূলধন থেকে কাটা হবে এবং খরচে যুক্ত থাকবে।"
                            } else {
                                "Business Expense • Deducts from this business card's capital and logs as an expense."
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = crystal.warningAmber,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                UnifiedCategoryPickerSection(
                    transactionType = mode,
                    categories = activeManagedCategories,
                    selectedCategoryId = selectedManagedCategory?.id.orEmpty(),
                    language = language,
                    label = strings.categoryLabel,
                    testTagPrefix = "smart_tx",
                    autoDetectedBadge = isCategoryAutoDetected,
                    onSelectCategory = { picked ->
                        triggerHaptic()
                        hasManualCategoryOverride = true
                        isCategoryAutoDetected = false
                        selectedManagedCategoryId = picked.id
                        selectedCategory = picked.legacyCategory ?: if (mode == TransactionType.INCOME) {
                            ExpenseCategory.SALARY_INCOME
                        } else {
                            ExpenseCategory.OTHER
                        }
                    },
                    onAddCustomCategory = onAddCustomCategory
                )

                if (isInvestmentReturnSelected) {
                    Surface(
                        color = crystal.assetGreenBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.8.dp, crystal.assetGreen.copy(alpha = 0.36f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tx_investment_profit_hint")
                    ) {
                        Text(
                            text = if (language == AppLanguage.BN) {
                                "মূলধন অপরিবর্তিত রেখে নির্বাচিত ওয়ালেটে ব্যবসায়িক লাভ জমা হবে এবং অর্জিত লাভে যুক্ত হবে।"
                            } else {
                                "Credits profit to the selected wallet while keeping invested capital intact and tracking cumulative return."
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = crystal.assetGreen,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }

                    if (investmentAccounts.isNotEmpty()) {
                        Text(
                            text = if (language == AppLanguage.BN) {
                                "উৎস ব্যবসা / বিনিয়োগ"
                            } else {
                                "Source Business / Investment"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .testTag("tx_investment_source_selector"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            investmentAccounts.forEach { invAcc ->
                                FilterChip(
                                    selected = selectedSourceInvestmentId == invAcc.id,
                                    onClick = { selectedSourceInvestmentId = invAcc.id },
                                    label = { Text(AccountNameResolver.resolveAccountName(invAcc, language)) },
                                    modifier = Modifier.testTag("tx_source_investment_${invAcc.id}")
                                )
                            }
                        }
                    }
                }

                if (selectedLoanKind != null && !isEditMode) {
                    val loanNoticeAccent = if (selectedLoanKind.createsOpenLoanRecord) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        crystal.assetGreen
                    }
                    Surface(
                        color = loanNoticeAccent.copy(alpha = if (crystal.isDark) 0.16f else 0.10f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.8.dp, loanNoticeAccent.copy(alpha = 0.36f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tx_loan_sync_hint")
                    ) {
                        Text(
                            text = com.example.data.model.LoanCategoryCodec.helperNotice(selectedLoanKind, language),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = loanNoticeAccent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (enableSubcategories) {
                    val subs = selectedManagedCategory?.subcategories.orEmpty()
                    Text(text = strings.subcategoryLabel, style = MaterialTheme.typography.labelLarge)
                    if (subs.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tx_subcategory_chips_wrap"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            subs.forEach { sub ->
                                val subLabel = sub.label(language)
                                val isSubSelected = selectedSubcategoryId.equals(sub.key, ignoreCase = true) ||
                                    selectedSubcategory.equals(sub.key, ignoreCase = true) ||
                                    selectedSubcategory.equals(subLabel, ignoreCase = true) ||
                                    com.example.localization.CustomLabelLocalizationEngine.matchesAnyLabel(
                                        query = selectedSubcategory,
                                        en = sub.en,
                                        bn = sub.bn,
                                        originalLabel = sub.originalLabel,
                                        translations = sub.translations
                                    )
                                FilterChip(
                                    selected = isSubSelected,
                                    onClick = {
                                        selectedSubcategoryId = sub.key
                                        selectedSubcategory = subLabel
                                    },
                                    label = { Text(subLabel) },
                                    modifier = Modifier.testTag("tx_subcat_${sub.key}")
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = selectedSubcategory,
                        onValueChange = { typed ->
                            selectedSubcategory = typed
                            selectedSubcategoryId = com.example.data.model.LoanCategoryCodec
                                .resolveSubcategoryOption(selectedManagedCategory, typed)
                                ?.key
                        },
                        label = { Text(strings.subcategoryLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tx_subcategory_input")
                    )
                }
            }

            // Date & Time Selector (separate Date & Time chips preserving local time accurately)
            val nowMillis = System.currentTimeMillis()
            val yesterdayMillis = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, -1) }.timeInMillis
            val isSelectedToday = ReceiptVoucherMatcher.isSameLocalDay(selectedTimestamp, nowMillis)
            val isSelectedYesterday = ReceiptVoucherMatcher.isSameLocalDay(selectedTimestamp, yesterdayMillis)

            Text(text = strings.dateTimeLabel, style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("tx_date_time_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = isSelectedToday,
                    onClick = {
                        val todayCal = Calendar.getInstance()
                        selectedTimestamp = ReceiptVoucherMatcher.mergeLocalDatePreservingTime(
                            year = todayCal.get(Calendar.YEAR),
                            monthZeroBased = todayCal.get(Calendar.MONTH),
                            dayOfMonth = todayCal.get(Calendar.DAY_OF_MONTH),
                            existingTimestampMillis = selectedTimestamp
                        )
                    },
                    label = { Text(strings.todayLabel) },
                    modifier = Modifier.testTag("tx_date_today")
                )
                FilterChip(
                    selected = isSelectedYesterday,
                    onClick = {
                        val yCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, -1) }
                        selectedTimestamp = ReceiptVoucherMatcher.mergeLocalDatePreservingTime(
                            year = yCal.get(Calendar.YEAR),
                            monthZeroBased = yCal.get(Calendar.MONTH),
                            dayOfMonth = yCal.get(Calendar.DAY_OF_MONTH),
                            existingTimestampMillis = selectedTimestamp
                        )
                    },
                    label = { Text(strings.yesterdayLabel) },
                    modifier = Modifier.testTag("tx_date_yesterday")
                )
                FilterChip(
                    selected = !isSelectedToday && !isSelectedYesterday,
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = selectedTimestamp }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                selectedTimestamp = ReceiptVoucherMatcher.mergeLocalDatePreservingTime(
                                    year = y,
                                    monthZeroBased = m,
                                    dayOfMonth = d,
                                    existingTimestampMillis = selectedTimestamp
                                )
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(dateOnlyFormatter.format(Date(selectedTimestamp))) },
                    modifier = Modifier.testTag("tx_date_picker_chip")
                )
                FilterChip(
                    selected = true,
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = selectedTimestamp }
                        TimePickerDialog(
                            context,
                            { _, hr, min ->
                                selectedTimestamp = ReceiptVoucherMatcher.mergeLocalTimePreservingDate(
                                    hourOfDay = hr,
                                    minute = min,
                                    existingTimestampMillis = selectedTimestamp
                                )
                            },
                            cal.get(Calendar.HOUR_OF_DAY),
                            cal.get(Calendar.MINUTE),
                            is24Hour
                        ).show()
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(timeOnlyFormatter.format(Date(selectedTimestamp))) },
                    modifier = Modifier.testTag("tx_time_picker_chip")
                )
            }

            val referenceFieldLabel = if (language.isBangla) {
                "রেফারেন্স / TrxID"
            } else {
                "Reference / TrxID"
            }
            val referenceFieldPlaceholder = if (language.isBangla) {
                "Ref / TrxID / ভাউচার নম্বর (ঐচ্ছিক)"
            } else {
                "Ref / TrxID / Voucher ID (Optional)"
            }
            OutlinedTextField(
                value = referenceId,
                onValueChange = { referenceId = it },
                label = { Text(referenceFieldLabel) },
                placeholder = {
                    Text(
                        text = referenceFieldPlaceholder,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_reference_input")
            )

            val noteFieldLabel = if (language.isBangla) {
                "বিবরণ / উদ্দেশ্য / নোট"
            } else {
                "Description / Purpose / Note"
            }
            val noteFieldPlaceholder = when (mode) {
                TransactionType.TRANSFER -> if (language.isBangla) {
                    "ট্রান্সফারের উদ্দেশ্য বা সংক্ষিপ্ত নোট (ঐচ্ছিক)"
                } else {
                    "Transfer purpose or short note (Optional)"
                }
                TransactionType.INCOME -> if (language.isBangla) {
                    "আয়ের বিবরণ বা উদ্দেশ্য লিখুন (ঐচ্ছিক)"
                } else {
                    "Income details or purpose (Optional)"
                }
                TransactionType.EXPENSE -> if (language.isBangla) {
                    "খরচের উদ্দেশ্য বা সংক্ষিপ্ত নোট (ঐচ্ছিক)"
                } else {
                    "Expense purpose or short note (Optional)"
                }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(noteFieldLabel) },
                placeholder = {
                    Text(
                        text = noteFieldPlaceholder,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_note_input")
            )

            val effectiveAccountForGuard = remember(activeAccount, editingTransaction, initialParsedTransfer) {
                val acc = activeAccount ?: return@remember null
                val oldTx = editingTransaction ?: return@remember acc
                var adjustedBalance = acc.balance
                if (oldTx.accountId == acc.id) {
                    adjustedBalance = when (oldTx.type) {
                        TransactionType.EXPENSE, TransactionType.TRANSFER ->
                            if (acc.type == AccountType.CREDIT_CARD) AccountBalanceGuard.deductOrZero(adjustedBalance, oldTx.amount)
                            else AccountBalanceGuard.clampNonNegative(AccountBalanceGuard.clampNonNegative(adjustedBalance) + oldTx.amount)
                        TransactionType.INCOME ->
                            if (acc.type == AccountType.CREDIT_CARD) AccountBalanceGuard.clampNonNegative(adjustedBalance + oldTx.amount)
                            else AccountBalanceGuard.deductOrZero(adjustedBalance, oldTx.amount)
                    }
                }
                if (oldTx.type == TransactionType.TRANSFER && oldTx.toAccountId == acc.id) {
                    val revAmt = if (initialParsedTransfer != null && initialParsedTransfer.isRecordedRate) {
                        initialParsedTransfer.receivedAmount
                    } else {
                        oldTx.amount
                    }
                    adjustedBalance = if (acc.type == AccountType.CREDIT_CARD) {
                        AccountBalanceGuard.clampNonNegative(adjustedBalance + revAmt)
                    } else {
                        AccountBalanceGuard.deductOrZero(adjustedBalance, revAmt)
                    }
                }
                acc.copy(balance = adjustedBalance)
            }

            val isOutgoingMode = mode == TransactionType.EXPENSE || mode == TransactionType.TRANSFER
            val isInsufficientBalance = isOutgoingMode &&
                AccountBalanceGuard.isInsufficientForDeduction(effectiveAccountForGuard, evaluatedAmount)
            val creditLimitWarningText = if (isOutgoingMode && !isInsufficientBalance && evaluatedAmount > 0.0) {
                AccountBalanceGuard.creditLimitWarningMessage(
                    account = effectiveAccountForGuard,
                    projectedOutgoingAmount = evaluatedAmount,
                    language = language
                )
            } else {
                null
            }

            if (isInsufficientBalance && effectiveAccountForGuard != null) {
                Surface(
                    color = crystal.liabilityRedBg,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, crystal.liabilityRed.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .testTag("tx_insufficient_balance_error")
                ) {
                    Text(
                        text = AccountBalanceGuard.insufficientBalanceMessage(effectiveAccountForGuard, evaluatedAmount, language),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = crystal.liabilityRed,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            } else if (!creditLimitWarningText.isNullOrBlank()) {
                Surface(
                    color = crystal.warningAmberBg,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, crystal.warningAmber.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .testTag("tx_credit_limit_warning")
                ) {
                    Text(
                        text = creditLimitWarningText,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = crystal.warningAmber,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            val canSave = !isDivisionByZero && evaluatedAmount > 0.0 && selectedAccountId > 0L && !isInsufficientBalance &&
                (mode != TransactionType.TRANSFER || (toAccountId > 0L && toAccountId != selectedAccountId))

            Button(
                onClick = {
                    if (isInsufficientBalance || isDivisionByZero) return@Button
                    val resolvedFinalAmount = CalculatorEngine.evaluate(expression)
                        ?.takeIf { it > 0.0 && it.isFinite() }
                        ?.let { CalculatorEngine.roundToCurrency(it, currencyMaxDecimals) }
                        ?: return@Button
                    // Resolve any pending calculation cleanly before saving
                    expression = CalculatorEngine.formatResult(resolvedFinalAmount, currencyMaxDecimals)
                    triggerHaptic()
                    val composedUserNote = com.example.data.model.TransactionNoteCodec.compose(
                        recipient = preservedRecipient,
                        referenceId = referenceId,
                        fee = preservedFee,
                        userNote = note,
                        language = language
                    )
                    if (mode == TransactionType.TRANSFER) {
                        val parsedCustomRate = customRateText.toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }
                        if (onExecuteTransferWithAdjustment != null) {
                            onExecuteTransferWithAdjustment(
                                selectedAccountId,
                                toAccountId,
                                resolvedFinalAmount,
                                composedUserNote,
                                selectedTimestamp,
                                parsedCustomRate,
                                parsedAdjustmentPercent,
                                parsedFixedAdjustment
                            )
                        } else if (onExecuteTransferWithRate != null) {
                            onExecuteTransferWithRate(
                                selectedAccountId,
                                toAccountId,
                                resolvedFinalAmount,
                                composedUserNote,
                                selectedTimestamp,
                                parsedCustomRate
                            )
                        } else {
                            onExecuteTransfer(selectedAccountId, toAccountId, resolvedFinalAmount, composedUserNote, selectedTimestamp)
                        }
                    } else {
                        val managedLabel = selectedManagedCategory?.label(language).orEmpty()
                        val linkedInvestmentAccount = if (isInvestmentReturnSelected) {
                            investmentAccounts.firstOrNull { it.id == selectedSourceInvestmentId }
                        } else null
                        val trimmedSub = selectedSubcategory.trim()
                        val matchedSubOpt = if (enableSubcategories && trimmedSub.isNotBlank()) {
                            com.example.data.model.LoanCategoryCodec.resolveSubcategoryOption(
                                category = selectedManagedCategory,
                                rawSub = trimmedSub,
                                taggedSubId = selectedSubcategoryId
                            )
                        } else null
                        val finalSubcat = when {
                            isInvestmentReturnSelected -> {
                                if (enableSubcategories && trimmedSub.isNotBlank()) trimmedSub
                                else InvestmentReturnCodec.SUBCATEGORY_KEY_MONTHLY
                            }
                            enableSubcategories && trimmedSub.isNotBlank() -> trimmedSub
                            else -> managedLabel
                        }
                        val finalSubcatId = when {
                            isInvestmentReturnSelected -> matchedSubOpt?.key ?: InvestmentReturnCodec.SUBCATEGORY_KEY_MONTHLY
                            enableSubcategories && trimmedSub.isNotBlank() -> matchedSubOpt?.key
                            else -> null
                        }
                        val finalTitle = title.ifBlank {
                            if (isInvestmentReturnSelected && linkedInvestmentAccount != null) {
                                val ventureName = AccountNameResolver.resolveAccountName(linkedInvestmentAccount, language)
                                if (language == AppLanguage.BN) "$ventureName • লাভ" else "$ventureName • Profit"
                            } else if (managedLabel.isNotBlank()) managedLabel
                            else if (enableSubcategories && trimmedSub.isNotBlank()) trimmedSub
                            else selectedCategory.label(language)
                        }
                        val baseNote = if (isInvestmentReturnSelected && linkedInvestmentAccount != null) {
                            InvestmentReturnCodec.encode(composedUserNote, linkedInvestmentAccount)
                        } else {
                            composedUserNote
                        }
                        val encodedNote = com.example.data.model.LoanCategoryCodec.encodeCategoryAndSubcategoryTags(
                            userNote = baseNote,
                            categoryId = selectedManagedCategory?.id,
                            subcategoryId = finalSubcatId
                        )
                        onSaveExpenseOrIncome(
                            finalTitle,
                            resolvedFinalAmount,
                            mode,
                            selectedCategory,
                            finalSubcat,
                            selectedAccountId,
                            encodedNote,
                            selectedTimestamp
                        )
                    }
                    onDismiss()
                },
                enabled = canSave,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("tx_save_button")
            ) {
                Text(
                    when {
                        isEditMode -> if (language == AppLanguage.BN) "পরিবর্তন সংরক্ষণ করুন" else "Save Changes"
                        mode == TransactionType.TRANSFER -> strings.executeTransfer
                        else -> strings.saveTransaction
                    }
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun SmartCalculatorKeypad(
    decimalEnabled: Boolean,
    language: AppLanguage,
    onKeyPress: (String) -> Unit
) {
    val crystal = LocalCrystalColors.current
    val rows = remember {
        listOf(
            listOf("C", "()", "%", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "-"),
            listOf("1", "2", "3", "+"),
            listOf(".", "0", "⌫", "=")
        )
    }

    val integratedTrayBg = if (crystal.isDark) {
        Color(0xFF0D1524)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.78f)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(integratedTrayBg)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag("smart_calculator_keypad")
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                row.forEach { key ->
                    CalculatorKeyButton(
                        key = key,
                        enabled = key != "." || decimalEnabled,
                        language = language,
                        onClick = { onKeyPress(key) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CalculatorKeyButton(
    key: String,
    enabled: Boolean,
    language: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val crystal = LocalCrystalColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "calc_key_scale"
    )

    val isEquals = key == "="
    val isOperator = key in setOf("+", "-", "×", "÷", "%", "()")
    val isClear = key == "C"
    val isBackspace = key == "⌫"

    val bgColor = when {
        isEquals -> MaterialTheme.colorScheme.primary
        isClear -> if (crystal.isDark) crystal.liabilityRedBg else crystal.liabilityRed.copy(alpha = 0.12f)
        isOperator -> MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.18f else 0.11f)
        isBackspace -> if (crystal.isDark) Color(0xFF1F2B40) else MaterialTheme.colorScheme.surfaceContainerHigh
        else -> if (crystal.isDark) Color(0xFF182336) else MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderColor = when {
        isEquals -> MaterialTheme.colorScheme.primary
        isClear -> crystal.liabilityRed.copy(alpha = if (crystal.isDark) 0.38f else 0.28f)
        isOperator -> MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.34f else 0.24f)
        else -> if (crystal.isDark) crystal.glassBorder else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    }
    val contentColor = when {
        !enabled -> crystal.mutedText.copy(alpha = 0.38f)
        isEquals -> MaterialTheme.colorScheme.onPrimary
        isClear -> crystal.liabilityRed
        isOperator -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(15.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (isEquals) 4.dp else 0.dp,
        modifier = modifier
            .height(48.dp)
            .scale(pressScale)
            .testTag("calc_key_$key")
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isBackspace) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = if (language == AppLanguage.BN) "মুছুন" else "Backspace",
                    tint = contentColor,
                    modifier = Modifier.size(21.dp)
                )
            } else {
                Text(
                    text = key,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = if (isEquals || isOperator || isClear) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = when {
                            isEquals -> 24.sp
                            key == "()" -> 18.sp
                            isOperator -> 21.sp
                            isClear -> 19.sp
                            else -> 20.sp
                        }
                    ),
                    color = contentColor
                )
            }
        }
    }
}
