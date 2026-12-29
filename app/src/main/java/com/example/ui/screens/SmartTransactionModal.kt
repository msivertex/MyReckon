package com.example.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.CalculatorEngine
import com.example.core.DeviceHapticEngine
import com.example.core.HapticStyle
import com.example.core.LocalAppHaptics
import com.example.core.NoOpAppHapticController
import com.example.data.ai.UnifiedCategoryDetector
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.market.MarketSnapshot
import com.example.data.model.AppCurrency
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.CategorySortMode
import com.example.data.model.ExpenseCategory
import com.example.data.model.InvestmentReturnCodec
import com.example.data.model.LoanCategoryCodec
import com.example.data.model.LoanInstallmentPlanCodec
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.RemittanceIncentiveEngine
import com.example.data.model.TransactionType
import com.example.data.model.TransferConversionCalculator
import com.example.data.model.TransferNoteCodec
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.CustomLabelLocalizationEngine
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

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
    categorySortMode: CategorySortMode = CategorySortMode.DEFAULT,
    transactions: List<TransactionEntity> = emptyList(),
    onCreateLoanInstallmentPlan: ((LoanInstallmentPlanRequest) -> Unit)? = null,
    onExecuteRemittanceTransfer: ((RemittanceTransferRequest) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val appHaptics = LocalAppHaptics.current
    val hapticView = LocalView.current

    val isEditMode = editingTransaction != null
    val initialTxMode = editingTransaction?.type ?: initialMode
    val initialInvReturnRef = remember(editingTransaction) {
        editingTransaction?.let { InvestmentReturnCodec.parseRef(it.note) }
    }
    val initialTaggedCategoryId = remember(editingTransaction) {
        editingTransaction?.let { LoanCategoryCodec.parseAnyCategoryId(it.note) }
    }
    val initialTaggedSubcategoryId = remember(editingTransaction) {
        editingTransaction?.let { LoanCategoryCodec.parseSubcategoryId(it.note) }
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
            else -> LoanCategoryCodec.stripAllMetadataTags(editingTransaction.note)
        }
    }
    val initialCurrencyDecimals = remember(editingTransaction, defaultCurrencyCode) {
        AppCurrency.fromCode(editingTransaction?.currencyCode ?: defaultCurrencyCode).decimalPlaces.coerceIn(0, 3)
    }

    val formState = remember(editingTransaction?.id) {
        SmartTransactionFormState(
            editingTransaction = editingTransaction,
            initialMode = initialMode,
            initialTxMode = initialTxMode,
            initialCurrencyDecimals = initialCurrencyDecimals,
            autoOpenKeypad = autoOpenKeypad,
            initialCleanNote = initialCleanNote,
            initialManagedCatId = when (initialTxMode) {
                TransactionType.INCOME -> "inc_salary"
                TransactionType.TRANSFER -> "trf_wallet"
                TransactionType.EXPENSE -> "exp_food_dining"
            }
        )
    }

    val effectiveCategoryOverrides = remember(managedCategoryOverrides, formState.sessionCategoryRevision) {
        if (formState.sessionUpsertedCategories.isEmpty()) {
            managedCategoryOverrides
        } else {
            val merged = linkedMapOf<String, ManagedCategoryItem>()
            managedCategoryOverrides.forEach { merged[it.id] = it }
            formState.sessionUpsertedCategories.values.forEach { merged[it.id] = it }
            merged.values.toList()
        }
    }
    val handleUpsertCategory: ((ManagedCategoryItem) -> Unit)? = onAddCustomCategory?.let { persistCallback ->
        { upserted ->
            formState.sessionUpsertedCategories[upserted.id] = upserted
            formState.sessionCategoryRevision++
            persistCallback(upserted)
        }
    }

    val mergedExpenseCategories = remember(
        effectiveCategoryOverrides,
        deletedCategoryIds,
        categoryOrderExpense,
        categorySortMode,
        transactions
    ) {
        BuiltInCategoriesCatalog.orderedMergedFor(
            type = TransactionType.EXPENSE,
            overrides = effectiveCategoryOverrides,
            deletedIds = deletedCategoryIds,
            savedOrder = categoryOrderExpense,
            sortMode = categorySortMode,
            usageCountProvider = { item -> computeCategoryUsageCount(item, transactions) }
        )
    }
    val mergedIncomeCategories = remember(
        effectiveCategoryOverrides,
        deletedCategoryIds,
        categoryOrderIncome,
        categorySortMode,
        transactions
    ) {
        BuiltInCategoriesCatalog.orderedMergedFor(
            type = TransactionType.INCOME,
            overrides = effectiveCategoryOverrides,
            deletedIds = deletedCategoryIds,
            savedOrder = categoryOrderIncome,
            sortMode = categorySortMode,
            usageCountProvider = { item -> computeCategoryUsageCount(item, transactions) }
        )
    }
    val mergedTransferCategories = remember(
        effectiveCategoryOverrides,
        deletedCategoryIds,
        categoryOrderTransfer,
        categorySortMode,
        transactions
    ) {
        BuiltInCategoriesCatalog.orderedMergedFor(
            type = TransactionType.TRANSFER,
            overrides = effectiveCategoryOverrides,
            deletedIds = deletedCategoryIds,
            savedOrder = categoryOrderTransfer,
            sortMode = categorySortMode,
            usageCountProvider = { item -> computeCategoryUsageCount(item, transactions) }
        )
    }
    val mergedAllCategories = remember(mergedExpenseCategories, mergedIncomeCategories, mergedTransferCategories) {
        mergedExpenseCategories + mergedIncomeCategories + mergedTransferCategories
    }

    val initialManagedCatId = remember(
        editingTransaction,
        initialTxMode,
        initialInvReturnRef,
        initialTaggedCategoryId,
        initialTaggedSubcategoryId,
        mergedExpenseCategories,
        mergedIncomeCategories,
        mergedTransferCategories
    ) {
        resolveInitialManagedCategoryId(
            editingTransaction = editingTransaction,
            initialMode = initialMode,
            initialTxMode = initialTxMode,
            initialInvReturnRef = initialInvReturnRef,
            initialTaggedCategoryId = initialTaggedCategoryId,
            initialTaggedSubcategoryId = initialTaggedSubcategoryId,
            mergedExpenseCategories = mergedExpenseCategories,
            mergedIncomeCategories = mergedIncomeCategories,
            mergedTransferCategories = mergedTransferCategories
        )
    }
    remember(editingTransaction?.id) {
        formState.selectedManagedCategoryId = initialManagedCatId
        Unit
    }

    val activeManagedCategories = remember(formState.mode, mergedExpenseCategories, mergedIncomeCategories, mergedTransferCategories) {
        when (formState.mode) {
            TransactionType.INCOME -> mergedIncomeCategories
            TransactionType.EXPENSE -> mergedExpenseCategories
            TransactionType.TRANSFER -> mergedTransferCategories
        }
    }
    val selectedManagedCategory = remember(formState.selectedManagedCategoryId, activeManagedCategories) {
        activeManagedCategories.firstOrNull { it.id == formState.selectedManagedCategoryId && it.isActive }
            ?: activeManagedCategories.firstOrNull { it.id == formState.selectedManagedCategoryId }
            ?: activeManagedCategories.firstOrNull { it.isActive }
            ?: activeManagedCategories.firstOrNull()
    }
    remember(selectedManagedCategory?.id, editingTransaction?.id) {
        formState.syncSubcategoryForCategory(
            selectedManagedCategory = selectedManagedCategory,
            editingTransaction = editingTransaction,
            initialManagedCatId = initialManagedCatId,
            initialTaggedSubcategoryId = initialTaggedSubcategoryId,
            language = language
        )
        Unit
    }

    LaunchedEffect(selectedManagedCategory?.id, formState.pendingAutoSelectSubcategory) {
        val pending = formState.pendingAutoSelectSubcategory
        if (pending != null && pending.first == selectedManagedCategory?.id) {
            formState.selectedSubcategoryId = pending.second.key
            formState.selectedSubcategory = pending.second.label(language)
            formState.pendingAutoSelectSubcategory = null
        }
    }

    val localizationCacheRevision = CustomLabelLocalizationEngine.cacheRevision
    LaunchedEffect(selectedManagedCategory, formState.selectedSubcategoryId, language, localizationCacheRevision) {
        val subs = selectedManagedCategory?.subcategories.orEmpty()
        val matchedById = formState.selectedSubcategoryId?.let { id ->
            subs.firstOrNull { it.key.equals(id, ignoreCase = true) }
        }
        if (matchedById != null) {
            val localized = matchedById.label(language)
            if (localized.isNotBlank() && formState.selectedSubcategory != localized) {
                formState.selectedSubcategory = localized
            }
            return@LaunchedEffect
        }
        val currentText = formState.selectedSubcategory.trim()
        if (currentText.isNotBlank()) {
            val matchedByLabel = subs.firstOrNull { sub ->
                sub.key.equals(currentText, ignoreCase = true) ||
                    CustomLabelLocalizationEngine.matchesAnyLabel(
                        query = currentText,
                        en = sub.en,
                        bn = sub.bn,
                        originalLabel = sub.originalLabel,
                        translations = sub.translations
                    )
            }
            if (matchedByLabel != null) {
                formState.selectedSubcategoryId = matchedByLabel.key
                val localized = matchedByLabel.label(language)
                if (localized.isNotBlank() && formState.selectedSubcategory != localized) {
                    formState.selectedSubcategory = localized
                }
            } else {
                val resolved = CustomLabelLocalizationEngine.resolveRawText(currentText, language)
                if (resolved.isNotBlank() && resolved != formState.selectedSubcategory) {
                    formState.selectedSubcategory = resolved
                }
            }
        }
    }

    LaunchedEffect(formState.title, formState.note, mergedAllCategories) {
        val combined = "${formState.title} ${formState.note}".trim()
        if (combined.length < 2) {
            formState.isCategoryAutoDetected = false
            return@LaunchedEffect
        }
        val effectiveMode = if (!formState.hasManualTypeOverride) {
            val detectedType = UnifiedCategoryDetector.detectTransactionType(combined, formState.mode)
            if (detectedType != formState.mode) {
                formState.mode = detectedType
            }
            detectedType
        } else {
            formState.mode
        }
        if (!formState.hasManualCategoryOverride && effectiveMode != TransactionType.TRANSFER) {
            val detected = UnifiedCategoryDetector.detectCategory(
                text = combined,
                type = effectiveMode,
                managedCategories = mergedAllCategories,
                language = language
            )
            val isSpecificMatch = detected.isExactCustomMatch ||
                (detected.managedCategory.id != "exp_other" && detected.managedCategory.id != "inc_other")
            if (isSpecificMatch) {
                formState.selectedManagedCategoryId = detected.managedCategory.id
                formState.selectedCategory = detected.legacyCategory
                val matchedSub = detected.matchedSubcategory
                    ?: detected.managedCategory.subcategories.firstOrNull()
                if (matchedSub != null) {
                    formState.selectedSubcategoryId = matchedSub.key
                    formState.selectedSubcategory = matchedSub.label(language)
                }
                formState.isCategoryAutoDetected = true
            }
        }
    }

    val resolvedDefaultId = remember(accounts, defaultAccountId, editingTransaction?.id) {
        SmartTransactionFormState.resolveDefaultAccountId(accounts, defaultAccountId, editingTransaction)
    }
    remember(resolvedDefaultId, editingTransaction?.id) {
        formState.selectedAccountId = resolvedDefaultId
        Unit
    }
    remember(accounts, resolvedDefaultId, editingTransaction?.id) {
        formState.toAccountId = SmartTransactionFormState.resolveInitialToAccountId(accounts, resolvedDefaultId, editingTransaction)
        Unit
    }

    val investmentAccounts = remember(accounts) { accounts.filter { it.type.isInvestmentOrBusiness } }
    val liquidAccounts = remember(accounts) { accounts.filter { it.type.isLiquid } }
    val isInvestmentReturnSelected = formState.mode == TransactionType.INCOME &&
        formState.selectedManagedCategoryId == InvestmentReturnCodec.INVESTMENT_RETURN_CATEGORY_ID
    remember(investmentAccounts, editingTransaction?.id) {
        formState.selectedSourceInvestmentId = initialInvReturnRef?.accountId
            ?.takeIf { id -> investmentAccounts.any { it.id == id } }
            ?: investmentAccounts.firstOrNull()?.id
            ?: 0L
        Unit
    }
    LaunchedEffect(isInvestmentReturnSelected, accounts) {
        if (isInvestmentReturnSelected) {
            val currentAcc = accounts.firstOrNull { it.id == formState.selectedAccountId }
            if (currentAcc?.type?.isInvestmentOrBusiness == true && liquidAccounts.isNotEmpty()) {
                formState.selectedAccountId = liquidAccounts.first().id
            }
            if (formState.selectedSourceInvestmentId == 0L && investmentAccounts.isNotEmpty()) {
                formState.selectedSourceInvestmentId = investmentAccounts.first().id
            }
        }
    }

    val activeAccount = accounts.firstOrNull { it.id == formState.selectedAccountId }
    val destAccount = accounts.firstOrNull { it.id == formState.toAccountId }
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
    remember(formState.selectedAccountId, formState.toAccountId, editingTransaction?.id, userCountryCode) {
        formState.syncTransferRateAndAdjustments(
            editingTransaction = editingTransaction,
            initialParsedTransfer = initialParsedTransfer,
            autoDefaultAdjPercent = autoDefaultAdjPercent
        )
        Unit
    }

    val isDivisionByZero = remember(formState.expression) {
        CalculatorEngine.isDivisionByZero(formState.expression)
    }
    val evaluatedAmount = remember(formState.expression, currencyMaxDecimals) {
        val raw = CalculatorEngine.evaluate(formState.expression) ?: 0.0
        if (raw <= 0.0) 0.0 else CalculatorEngine.roundToCurrency(raw, currencyMaxDecimals)
    }
    val isCrossCurrencyTransfer = formState.mode == TransactionType.TRANSFER &&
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
    val effectiveTransferRate = formState.customRateText.toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }
        ?: marketTransferRate
    val parsedAdjustmentPercent = remember(formState.adjustmentPercentText) {
        TransferConversionCalculator.parseSignedDecimalOrZero(formState.adjustmentPercentText)
    }
    val parsedFixedAdjustment = remember(formState.fixedAdjustmentText) {
        TransferConversionCalculator.parseSignedDecimalOrZero(formState.fixedAdjustmentText)
    }
    val transferBreakdown = remember(
        formState.mode,
        evaluatedAmount,
        activeAccount?.currencyCode,
        destAccount?.currencyCode,
        effectiveTransferRate,
        parsedAdjustmentPercent,
        parsedFixedAdjustment
    ) {
        if (formState.mode == TransactionType.TRANSFER && activeAccount != null && destAccount != null) {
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

    val isLoanReceivedTransferMode = !isEditMode &&
        formState.mode == TransactionType.TRANSFER &&
        selectedManagedCategory?.id == LoanCategoryCodec.LOAN_RECEIVED_TRANSFER_CATEGORY_ID
    val isSendRemittanceMode = !isEditMode &&
        formState.mode == TransactionType.TRANSFER &&
        selectedManagedCategory?.id == RemittanceIncentiveEngine.TRANSFER_SEND_REMITTANCE_CATEGORY_ID

    val batch3State = rememberBatch3TransferState(
        editKey = editingTransaction?.id ?: 0L,
        initialCurrencyCode = activeCurrencyCode
    )
    LaunchedEffect(formState.selectedSubcategoryId, isLoanReceivedTransferMode, isSendRemittanceMode) {
        val subKey = formState.selectedSubcategoryId.orEmpty()
        if (isLoanReceivedTransferMode) {
            batch3State.syncFromLoanSubcategory(subKey)
        } else if (isSendRemittanceMode) {
            batch3State.syncFromRemittanceSubcategory(subKey)
        }
    }
    val expenseLoanSubcategories = mergedExpenseCategories
        .firstOrNull { it.id == LoanInstallmentPlanCodec.EXPENSE_LOAN_INSTALLMENTS_CATEGORY_ID }
        ?.subcategories
        .orEmpty()
    val remitDestCurrencyCode = if (batch3State.remitIsOwnAccount && destAccount != null) {
        destAccount.currencyCode
    } else {
        AppCurrency.fromCode(batch3State.remitExternalDestCurrencyCode).code
    }
    val (remitMarketRate, remittanceCalculation) = batch3State.computeRemittance(
        principalAmount = evaluatedAmount,
        sourceCurrencyCode = activeCurrencyCode,
        destCurrencyCode = remitDestCurrencyCode,
        customRateText = formState.customRateText,
        marketSnapshot = marketSnapshot,
        timestampMillis = formState.selectedTimestamp
    )

    val triggerHaptic: () -> Unit = {
        if (hapticEnabled) {
            if (appHaptics !== NoOpAppHapticController) {
                appHaptics.trigger(HapticStyle.LIGHT_TAP)
            } else {
                DeviceHapticEngine.vibrate(
                    context = context,
                    view = hapticView,
                    composeHaptic = haptic,
                    style = HapticStyle.LIGHT_TAP,
                    enabled = true
                )
            }
        }
    }

    val activeTzId = TimeZone.getDefault().id
    val is24Hour = DateFormat.is24HourFormat(context)
    val dateOnlyFormatter = remember(activeTzId, language) {
        SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag(language.localeTag)).apply {
            timeZone = TimeZone.getTimeZone(activeTzId)
        }
    }
    val timeOnlyFormatter = remember(activeTzId, language, is24Hour) {
        SimpleDateFormat(
            if (is24Hour) "HH:mm" else "hh:mm a",
            Locale.forLanguageTag(language.localeTag)
        ).apply {
            timeZone = TimeZone.getTimeZone(activeTzId)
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
                        selected = formState.mode == m,
                        onClick = {
                            triggerHaptic()
                            formState.switchMode(
                                newMode = m,
                                mergedExpenseCategories = mergedExpenseCategories,
                                mergedIncomeCategories = mergedIncomeCategories,
                                mergedTransferCategories = mergedTransferCategories
                            )
                        },
                        label = { Text(label) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tx_mode_${m.name}")
                    )
                }
            }

            SmartAmountCalculatorSection(
                mode = formState.mode,
                expression = formState.expression,
                lastResolvedExpression = formState.lastResolvedExpression,
                keypadVisible = formState.keypadVisible,
                isDivisionByZero = isDivisionByZero,
                evaluatedAmount = evaluatedAmount,
                activeCurrency = activeCurrency,
                activeCurrencyCode = activeCurrencyCode,
                currencyMaxDecimals = currencyMaxDecimals,
                activeAccount = activeAccount,
                destAccount = destAccount,
                accounts = accounts,
                transferBreakdown = transferBreakdown,
                isCrossCurrencyTransfer = isCrossCurrencyTransfer,
                effectiveTransferRate = effectiveTransferRate,
                language = language,
                strings = strings,
                onTriggerHaptic = triggerHaptic,
                onKeypadVisibleChange = { formState.keypadVisible = it },
                onKeypadPress = { key ->
                    triggerHaptic()
                    formState.applyKeypadPress(key, currencyMaxDecimals)
                },
                onManualExpressionChange = formState::applyManualExpression
            )

            if (formState.mode == TransactionType.TRANSFER) {
                TransferModeEntrySection(
                    isLoanReceivedTransferMode = isLoanReceivedTransferMode,
                    isSendRemittanceMode = isSendRemittanceMode,
                    evaluatedAmount = evaluatedAmount,
                    accounts = accounts,
                    batch3State = batch3State,
                    selectedAccountId = formState.selectedAccountId,
                    toAccountId = formState.toAccountId,
                    activeAccount = activeAccount,
                    destAccount = destAccount,
                    isCrossCurrencyTransfer = isCrossCurrencyTransfer,
                    marketTransferRate = marketTransferRate,
                    customRateText = formState.customRateText,
                    onCustomRateChange = { formState.customRateText = it },
                    autoDefaultAdjPercent = autoDefaultAdjPercent,
                    parsedAdjustmentPercent = parsedAdjustmentPercent,
                    adjustmentPercentText = formState.adjustmentPercentText,
                    onAdjustmentPercentChange = { formState.adjustmentPercentText = it },
                    fixedAdjustmentText = formState.fixedAdjustmentText,
                    onFixedAdjustmentChange = { formState.fixedAdjustmentText = it },
                    transferBreakdown = transferBreakdown,
                    editingTransaction = editingTransaction,
                    initialParsedTransfer = initialParsedTransfer,
                    expenseLoanSubcategories = expenseLoanSubcategories,
                    remitMarketRate = remitMarketRate,
                    remittanceCalculation = remittanceCalculation,
                    activeManagedCategories = activeManagedCategories,
                    selectedManagedCategory = selectedManagedCategory,
                    enableSubcategories = enableSubcategories,
                    selectedSubcategoryId = formState.selectedSubcategoryId,
                    selectedSubcategory = formState.selectedSubcategory,
                    language = language,
                    strings = strings,
                    marketSnapshot = marketSnapshot,
                    defaultCurrencyCode = defaultCurrencyCode,
                    onSelectFromAccount = { id ->
                        triggerHaptic()
                        formState.selectedAccountId = id
                    },
                    onSelectToAccount = { id ->
                        triggerHaptic()
                        formState.toAccountId = id
                    },
                    onSelectTransferCategory = { picked ->
                        triggerHaptic()
                        formState.hasManualCategoryOverride = true
                        formState.isCategoryAutoDetected = false
                        formState.selectedManagedCategoryId = picked.id
                        formState.selectedCategory = ExpenseCategory.TRANSFER
                    },
                    onSelectTransferSubcategory = { parent, sub ->
                        triggerHaptic()
                        formState.hasManualCategoryOverride = true
                        formState.isCategoryAutoDetected = false
                        formState.pendingAutoSelectSubcategory = parent.id to sub
                        formState.selectedManagedCategoryId = parent.id
                        formState.selectedCategory = ExpenseCategory.TRANSFER
                        if (selectedManagedCategory?.id == parent.id) {
                            formState.selectedSubcategoryId = sub.key
                            formState.selectedSubcategory = sub.label(language)
                        }
                    },
                    onSelectSubcategoryChip = { key, label ->
                        formState.selectedSubcategoryId = key
                        formState.selectedSubcategory = label
                    },
                    onAddCustomCategory = handleUpsertCategory,
                    onTriggerHaptic = triggerHaptic
                )
            } else {
                ExpenseIncomeEntrySection(
                    mode = formState.mode,
                    title = formState.title,
                    onTitleChange = { formState.title = it },
                    accounts = accounts,
                    liquidAccounts = liquidAccounts,
                    investmentAccounts = investmentAccounts,
                    selectedAccountId = formState.selectedAccountId,
                    onSelectAccountId = { id ->
                        triggerHaptic()
                        formState.selectedAccountId = id
                    },
                    activeAccount = activeAccount,
                    activeManagedCategories = activeManagedCategories,
                    selectedManagedCategory = selectedManagedCategory,
                    isCategoryAutoDetected = formState.isCategoryAutoDetected,
                    isInvestmentReturnSelected = isInvestmentReturnSelected,
                    selectedSourceInvestmentId = formState.selectedSourceInvestmentId,
                    onSelectSourceInvestmentId = { formState.selectedSourceInvestmentId = it },
                    isEditMode = isEditMode,
                    enableSubcategories = enableSubcategories,
                    selectedSubcategoryId = formState.selectedSubcategoryId,
                    selectedSubcategory = formState.selectedSubcategory,
                    onSelectManagedCategory = { picked ->
                        triggerHaptic()
                        formState.hasManualCategoryOverride = true
                        formState.isCategoryAutoDetected = false
                        formState.selectedManagedCategoryId = picked.id
                        formState.selectedCategory = picked.legacyCategory ?: if (formState.mode == TransactionType.INCOME) {
                            ExpenseCategory.SALARY_INCOME
                        } else {
                            ExpenseCategory.OTHER
                        }
                    },
                    onSelectManagedSubcategory = { parent, sub ->
                        triggerHaptic()
                        formState.hasManualCategoryOverride = true
                        formState.isCategoryAutoDetected = false
                        formState.pendingAutoSelectSubcategory = parent.id to sub
                        formState.selectedManagedCategoryId = parent.id
                        formState.selectedCategory = parent.legacyCategory ?: if (formState.mode == TransactionType.INCOME) {
                            ExpenseCategory.SALARY_INCOME
                        } else {
                            ExpenseCategory.OTHER
                        }
                        if (selectedManagedCategory?.id == parent.id) {
                            formState.selectedSubcategoryId = sub.key
                            formState.selectedSubcategory = sub.label(language)
                        }
                    },
                    onSelectSubcategoryChip = { key, label ->
                        formState.selectedSubcategoryId = key
                        formState.selectedSubcategory = label
                    },
                    onSubcategoryTextChange = { typed ->
                        formState.selectedSubcategory = typed
                        formState.selectedSubcategoryId = LoanCategoryCodec
                            .resolveSubcategoryOption(selectedManagedCategory, typed)
                            ?.key
                    },
                    onAddCustomCategory = handleUpsertCategory,
                    language = language,
                    strings = strings
                )
            }

            SmartTransactionDateAndNotesSection(
                mode = formState.mode,
                selectedTimestamp = formState.selectedTimestamp,
                onTimestampChange = { formState.selectedTimestamp = it },
                referenceId = formState.referenceId,
                onReferenceIdChange = { formState.referenceId = it },
                note = formState.note,
                onNoteChange = { formState.note = it },
                dateOnlyFormatter = dateOnlyFormatter,
                timeOnlyFormatter = timeOnlyFormatter,
                is24Hour = is24Hour,
                language = language,
                strings = strings
            )

            SmartTransactionSaveFooter(
                mode = formState.mode,
                isEditMode = isEditMode,
                isLoanReceivedTransferMode = isLoanReceivedTransferMode,
                isSendRemittanceMode = isSendRemittanceMode,
                isDivisionByZero = isDivisionByZero,
                evaluatedAmount = evaluatedAmount,
                expression = formState.expression,
                onExpressionResolved = { formState.expression = it },
                currencyMaxDecimals = currencyMaxDecimals,
                activeAccount = activeAccount,
                editingTransaction = editingTransaction,
                initialParsedTransfer = initialParsedTransfer,
                selectedAccountId = formState.selectedAccountId,
                toAccountId = formState.toAccountId,
                batch3State = batch3State,
                defaultCurrencyCode = defaultCurrencyCode,
                remitDestCurrencyCode = remitDestCurrencyCode,
                customRateText = formState.customRateText,
                parsedAdjustmentPercent = parsedAdjustmentPercent,
                parsedFixedAdjustment = parsedFixedAdjustment,
                selectedManagedCategory = selectedManagedCategory,
                selectedCategory = formState.selectedCategory,
                selectedSubcategory = formState.selectedSubcategory,
                selectedSubcategoryId = formState.selectedSubcategoryId,
                enableSubcategories = enableSubcategories,
                isInvestmentReturnSelected = isInvestmentReturnSelected,
                investmentAccounts = investmentAccounts,
                selectedSourceInvestmentId = formState.selectedSourceInvestmentId,
                title = formState.title,
                preservedRecipient = formState.preservedRecipient,
                referenceId = formState.referenceId,
                preservedFee = formState.preservedFee,
                note = formState.note,
                selectedTimestamp = formState.selectedTimestamp,
                language = language,
                strings = strings,
                onTriggerHaptic = triggerHaptic,
                onCreateLoanInstallmentPlan = onCreateLoanInstallmentPlan,
                onExecuteRemittanceTransfer = onExecuteRemittanceTransfer,
                onExecuteTransferWithAdjustment = onExecuteTransferWithAdjustment,
                onExecuteTransferWithRate = onExecuteTransferWithRate,
                onExecuteTransfer = onExecuteTransfer,
                onSaveExpenseOrIncome = onSaveExpenseOrIncome,
                onDismiss = onDismiss
            )
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
