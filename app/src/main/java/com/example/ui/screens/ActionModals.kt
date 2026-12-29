package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.core.DevicePermissionsHelper
import com.example.data.ai.LocalVoiceTransactionParser
import com.example.data.ai.MatchedAccountResult
import com.example.data.ai.ReceiptVoucherMatcher
import com.example.data.ai.TempReceiptImageCleaner
import com.example.data.ai.UnifiedCategoryDetector
import com.example.data.local.AccountEntity
import com.example.data.model.AccountNameResolver
import com.example.data.local.TransactionEntity
import com.example.data.model.AppCurrency
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.ExpenseCategory
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.ReceiptDocumentKind
import com.example.data.model.ReceiptTransferFlow
import com.example.data.model.SmartAlert
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.BdtFormatter
import com.example.ui.components.UnifiedCategoryPickerSection
import com.example.ui.components.WalletSelectionPillGroup
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCrystalColors
import com.example.ui.viewmodel.ReceiptScanUiState
import com.example.ui.viewmodel.TtsUiState
import com.example.ui.viewmodel.VoiceParseUiState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReceiptScanSheet(
    accounts: List<AccountEntity>,
    receiptState: ReceiptScanUiState,
    language: AppLanguage,
    strings: AppStrings,
    onPickImageUri: (Uri) -> Unit,
    onSaveExpense: (title: String, amount: Double, category: ExpenseCategory, accountId: Long, note: String) -> Unit,
    onDismiss: () -> Unit,
    defaultCurrencyCode: String = "BDT",
    onSaveExpenseWithDate: ((title: String, amount: Double, category: ExpenseCategory, accountId: Long, note: String, timestamp: Long) -> Unit)? = null,
    onAddAccount: (() -> Unit)? = null,
    onSaveVoucherTransaction: ((title: String, amount: Double, type: TransactionType, category: ExpenseCategory, accountId: Long, note: String, timestamp: Long) -> Unit)? = null,
    managedCategoryOverrides: List<ManagedCategoryItem> = emptyList(),
    deletedCategoryIds: Set<String> = emptySet(),
    onAddCustomCategory: ((ManagedCategoryItem) -> Unit)? = null,
    onSaveVoucherWithSubcategory: ((title: String, amount: Double, type: TransactionType, category: ExpenseCategory, subcategory: String, accountId: Long, note: String, timestamp: Long) -> Unit)? = null,
    onExecuteTransfer: ((fromAccountId: Long, toAccountId: Long, amount: Double, note: String, timestamp: Long) -> Unit)? = null,
    categoryOrderExpense: List<String> = emptyList(),
    categoryOrderIncome: List<String> = emptyList(),
    categoryOrderTransfer: List<String> = emptyList(),
    categorySortMode: com.example.data.model.CategorySortMode = com.example.data.model.CategorySortMode.DEFAULT,
    transactions: List<com.example.data.local.TransactionEntity> = emptyList()
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val crystal = LocalCrystalColors.current
    val context = LocalContext.current
    val isBn = language.isBangla
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var activeTempCaptureFile by remember { mutableStateOf<File?>(null) }
    var cameraNotice by remember { mutableStateOf<String?>(null) }
    var isManualFallbackOpen by remember { mutableStateOf(false) }

    val sessionUpsertedCategories = remember { mutableStateMapOf<String, ManagedCategoryItem>() }
    var sessionCategoryRevision by remember { mutableIntStateOf(0) }
    val effectiveCategoryOverrides = remember(managedCategoryOverrides, sessionCategoryRevision) {
        if (sessionUpsertedCategories.isEmpty()) {
            managedCategoryOverrides
        } else {
            val merged = linkedMapOf<String, ManagedCategoryItem>()
            managedCategoryOverrides.forEach { merged[it.id] = it }
            sessionUpsertedCategories.values.forEach { merged[it.id] = it }
            merged.values.toList()
        }
    }
    val handleUpsertCategory: ((ManagedCategoryItem) -> Unit)? = onAddCustomCategory?.let { persistCallback ->
        { upserted ->
            sessionUpsertedCategories[upserted.id] = upserted
            sessionCategoryRevision++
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

    var editableMerchant by remember { mutableStateOf("") }
    var editableAmount by remember { mutableStateOf("") }
    var editableFee by remember { mutableStateOf("") }
    var includeFeeInTotal by remember { mutableStateOf(true) }
    var editableTransactionType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var editableDocumentKind by remember { mutableStateOf(ReceiptDocumentKind.RETAIL_DINING_EXPENSE) }
    var detectedTransferFlow by remember { mutableStateOf(ReceiptTransferFlow.GENERAL_SLIP) }
    var detectedPaymentChannel by remember { mutableStateOf("") }
    var detectedDestCurrency by remember { mutableStateOf("") }
    var detectedDestAmount by remember { mutableStateOf(0.0) }
    var detectedExchangeRate by remember { mutableStateOf(0.0) }
    var detectedSourceCountry by remember { mutableStateOf("") }
    var detectedDestCountry by remember { mutableStateOf("") }
    var editableSourceAccountHint by remember { mutableStateOf("") }
    var editableDestinationAccountHint by remember { mutableStateOf("") }
    var editableInvoiceNo by remember { mutableStateOf("") }
    var editableSubcategory by remember { mutableStateOf("") }
    var showFeeField by remember { mutableStateOf(false) }
    var editableCategory by remember { mutableStateOf(ExpenseCategory.OTHER) }
    var selectedManagedCategoryId by remember { mutableStateOf("exp_other") }
    var hasManualCategoryOverride by remember { mutableStateOf(false) }
    var isCategoryAutoDetected by remember { mutableStateOf(false) }
    var editableReferenceId by remember { mutableStateOf("") }
    var editableSummary by remember { mutableStateOf("") }
    var selectedAccountId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id ?: 0L) }
    var selectedToAccountId by remember(accounts) {
        mutableStateOf(accounts.getOrNull(1)?.id ?: accounts.firstOrNull()?.id ?: 0L)
    }
    var matchedAccountResult by remember { mutableStateOf<MatchedAccountResult?>(null) }
    var detectedCurrencyCode by remember { mutableStateOf<String?>(null) }
    var detectedProviderHint by remember { mutableStateOf("") }
    var detectedDirectionKeyword by remember { mutableStateOf("") }
    var detectedReferenceId by remember { mutableStateOf("") }
    var detectedReferenceType by remember { mutableStateOf("") }
    var selectedDateOption by remember { mutableStateOf(0) } // 0 = Today, 1 = Yesterday, 2 = Custom
    var selectedTimestamp by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val activeManagedCategories = remember(editableTransactionType, mergedExpenseCategories, mergedIncomeCategories, mergedTransferCategories) {
        when (editableTransactionType) {
            TransactionType.INCOME -> mergedIncomeCategories
            TransactionType.EXPENSE -> mergedExpenseCategories
            TransactionType.TRANSFER -> mergedTransferCategories
        }
    }
    val selectedManagedCategory = remember(selectedManagedCategoryId, activeManagedCategories) {
        activeManagedCategories.firstOrNull { it.id == selectedManagedCategoryId }
            ?: activeManagedCategories.firstOrNull()
    }

    val selectedAccount = accounts.firstOrNull { it.id == selectedAccountId }
    val selectedToAccount = accounts.firstOrNull { it.id == selectedToAccountId }
    val activeCurrency = AppCurrency.fromCode(
        detectedCurrencyCode?.takeIf { it.isNotBlank() }
            ?: selectedAccount?.currencyCode
            ?: defaultCurrencyCode
    )
    val manualEntryButtonLabel = if (isBn) "ম্যানুয়ালি হিসাব যোগ করুন" else "Add Transaction Manually"
    val retryScanLabel = if (isBn) "আবার স্ক্যান করুন" else strings.retry
    val manualSectionTitle = if (isBn) "ম্যানুয়াল রসিদ / ভাউচার এন্ট্রি" else "Manual Receipt / Voucher Entry"
    val activeTz = java.util.TimeZone.getDefault()
    val is24Hour = DateFormat.is24HourFormat(context)
    val dateFormatter = remember(language, activeTz.id) {
        SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag(language.localeTag)).apply {
            timeZone = activeTz
        }
    }
    val timeFormatter = remember(language, activeTz.id, is24Hour) {
        SimpleDateFormat(
            if (is24Hour) "HH:mm" else "hh:mm a",
            Locale.forLanguageTag(language.localeTag)
        ).apply {
            timeZone = activeTz
        }
    }

    fun cleanupTempCaptures() {
        TempReceiptImageCleaner.deleteFileQuietly(activeTempCaptureFile)
        activeTempCaptureFile = null
        pendingCameraUriString?.let { uriStr ->
            runCatching { TempReceiptImageCleaner.deleteTempUriIfOwned(context, Uri.parse(uriStr)) }
        }
        pendingCameraUriString = null
        pickedUri?.let { uri ->
            TempReceiptImageCleaner.deleteTempUriIfOwned(context, uri)
        }
        pickedUri = null
        TempReceiptImageCleaner.cleanupAllTempReceipts(context)
    }

    fun handleDismiss() {
        cleanupTempCaptures()
        onDismiss()
    }

    // Ensure zero leftover temp camera files when sheet opens or disposes
    DisposableEffect(Unit) {
        TempReceiptImageCleaner.cleanupAllTempReceipts(context)
        onDispose {
            TempReceiptImageCleaner.deleteFileQuietly(activeTempCaptureFile)
            TempReceiptImageCleaner.cleanupAllTempReceipts(context)
        }
    }

    LaunchedEffect(receiptState, accounts, mergedAllCategories) {
        if (receiptState is ReceiptScanUiState.Success) {
            val res = receiptState.result
            isManualFallbackOpen = false
            hasManualCategoryOverride = false
            editableMerchant = res.merchantName
            editableAmount = formatEditableDecimal(res.amountBdt)
            editableFee = if (res.feeAmount > 0.0) formatEditableDecimal(res.feeAmount) else ""
            includeFeeInTotal = res.feeAmount > 0.0 && res.transactionType == TransactionType.EXPENSE
            editableTransactionType = res.transactionType
            val embeddedRef = if (res.referenceId.isBlank()) {
                ReceiptVoucherMatcher.extractReferenceInfo(
                    "${res.itemsSummary} ${res.narrationPurpose} ${res.merchantName}"
                )
            } else {
                null
            }
            val effectiveRefId = res.referenceId.ifBlank { embeddedRef?.id.orEmpty() }
            val effectiveRefType = res.referenceType.ifBlank { embeddedRef?.kind?.name.orEmpty() }
            detectedCurrencyCode = ReceiptVoucherMatcher.normalizeCurrencyCode(res.currencyCode, defaultCurrencyCode)
            detectedProviderHint = res.providerHint
            detectedDirectionKeyword = res.detectedDirectionKeyword
            detectedReferenceId = effectiveRefId
            detectedReferenceType = effectiveRefType

            val resolvedSourceHint = res.sourceAccountHint.ifBlank {
                when {
                    res.providerHint.isNotBlank() && res.accountLast4Hint.isNotBlank() ->
                        "${res.providerHint} •••• ${res.accountLast4Hint}"
                    res.accountLast4Hint.isNotBlank() -> "•••• ${res.accountLast4Hint}"
                    else -> ""
                }
            }
            editableSourceAccountHint = resolvedSourceHint
            editableDestinationAccountHint = ReceiptVoucherMatcher.combineRecipientAndDestination(
                recipientNameOrNumber = res.recipientNameOrNumber,
                destinationAccountHint = res.destinationAccountHint
            )
            editableInvoiceNo = res.invoiceOrReceiptNo
            detectedPaymentChannel = res.paymentChannelLabel
            detectedDestCurrency = res.destinationCurrencyCode
            detectedDestAmount = res.destinationAmount
            detectedExchangeRate = res.exchangeRate
            detectedSourceCountry = res.sourceCountryCode
            detectedDestCountry = res.destinationCountryCode

            val effectiveDocumentKind = ReceiptVoucherMatcher.classifyReceiptDocumentKind(
                rawText = "${res.merchantName} ${res.itemsSummary} ${res.narrationPurpose} ${res.purchasedItemsSummary} ${res.detectedDirectionKeyword} ${res.paymentChannelLabel} ${res.invoiceOrReceiptNo}",
                transactionType = res.transactionType,
                providerHint = res.providerHint,
                referenceId = effectiveRefId,
                sourceAccountHint = resolvedSourceHint,
                destinationAccountHint = editableDestinationAccountHint,
                modelKindRaw = res.documentKind.name
            )
            val resolvedFlow = if (res.transferFlow != ReceiptTransferFlow.GENERAL_SLIP) {
                res.transferFlow
            } else {
                ReceiptVoucherMatcher.classifyTransferFlow(
                    rawText = "${res.merchantName} ${res.itemsSummary} ${res.narrationPurpose} ${res.detectedDirectionKeyword} ${res.paymentChannelLabel}",
                    documentKind = effectiveDocumentKind,
                    transactionType = res.transactionType,
                    providerHint = res.providerHint,
                    sourceAccountHint = resolvedSourceHint,
                    destinationAccountHint = editableDestinationAccountHint,
                    sourceCurrencyCode = detectedCurrencyCode ?: defaultCurrencyCode,
                    destinationCurrencyCode = res.destinationCurrencyCode,
                    exchangeRate = res.exchangeRate
                )
            }
            detectedTransferFlow = resolvedFlow
            editableDocumentKind = if (resolvedFlow.isBankOrTransferSlip) {
                ReceiptDocumentKind.BANK_TRANSFER_SLIP
            } else {
                effectiveDocumentKind
            }
            showFeeField = res.feeAmount > 0.0 || editableDocumentKind == ReceiptDocumentKind.BANK_TRANSFER_SLIP

            val refKind = ReceiptVoucherMatcher.resolveReferenceKind(
                referenceId = effectiveRefId,
                explicitType = effectiveRefType,
                providerHint = res.providerHint,
                contextText = "${res.itemsSummary} ${res.narrationPurpose} ${res.paymentChannelLabel}"
            )
            val cleanRefId = ReceiptVoucherMatcher.stripReferencePrefix(effectiveRefId)
            val cleanSummaryBody = res.itemsSummary.trim()
            val cleanNarration = ReceiptVoucherMatcher.sanitizeReceiptNoteText(res.narrationPurpose)
            val cleanInvoice = res.invoiceOrReceiptNo.trim()
            val cleanPurchasedItems = ReceiptVoucherMatcher.sanitizeReceiptNoteText(res.purchasedItemsSummary)

            // Keep Reference / TrxID strictly dedicated to Ref, TrxID, and Voucher/Invoice IDs
            editableReferenceId = buildString {
                if (cleanRefId.isNotBlank()) {
                    append(cleanRefId)
                }
                if (cleanInvoice.isNotBlank() && !contains(cleanInvoice, ignoreCase = true)) {
                    if (isNotEmpty()) append(" • ")
                    append(cleanInvoice)
                }
            }

            // Keep Description / Purpose / Note strictly for narration, items, and purpose (no duplicated Ref/TrxID, Recipient, or footer boilerplate)
            val parsedSummaryBody = com.example.data.model.TransactionNoteCodec.parse(cleanSummaryBody)
            if (editableReferenceId.isBlank() && parsedSummaryBody.referenceId.isNotBlank()) {
                editableReferenceId = parsedSummaryBody.referenceId
            }
            val cleanedBodyNote = ReceiptVoucherMatcher.sanitizeReceiptNoteText(parsedSummaryBody.userNote)
            editableSummary = buildString {
                if (cleanedBodyNote.isNotBlank()) {
                    append(cleanedBodyNote)
                } else {
                    if (cleanNarration.isNotBlank() && !contains(cleanNarration, ignoreCase = true)) {
                        append(cleanNarration)
                    }
                    if (cleanPurchasedItems.isNotBlank() && !contains(cleanPurchasedItems, ignoreCase = true)) {
                        if (isNotEmpty()) append(" • ")
                        append(cleanPurchasedItems)
                    }
                }
            }

            val combinedCategoryText = listOf(
                res.managedCategoryLabel,
                res.suggestedSubcategory,
                res.merchantName,
                editableDestinationAccountHint,
                res.narrationPurpose,
                res.purchasedItemsSummary,
                res.itemsSummary,
                editableSummary,
                res.detectedDirectionKeyword,
                res.paymentChannelLabel,
                resolvedFlow.label(language)
            ).filter { it.isNotBlank() }.joinToString(" ")

            val unifiedCat = UnifiedCategoryDetector.detectCategory(
                text = combinedCategoryText,
                type = res.transactionType,
                managedCategories = mergedAllCategories,
                language = language
            )
            val explicitManaged = mergedAllCategories.firstOrNull {
                it.id == res.managedCategoryId &&
                    it.type == res.transactionType &&
                    it.isActive &&
                    it.id != "exp_other" &&
                    it.id != "inc_other"
            }
            val resolvedManaged = when {
                unifiedCat.isExactCustomMatch -> unifiedCat.managedCategory
                explicitManaged != null -> explicitManaged
                unifiedCat.managedCategory.id != "exp_other" && unifiedCat.managedCategory.id != "inc_other" ->
                    unifiedCat.managedCategory
                else ->
                    BuiltInCategoriesCatalog.resolveForLegacy(res.transactionType, res.category, mergedAllCategories)
                        ?: unifiedCat.managedCategory
            }
            selectedManagedCategoryId = resolvedManaged.id
            editableCategory = resolvedManaged.legacyCategory ?: res.category
            editableSubcategory = ReceiptVoucherMatcher.matchSubcategory(
                category = resolvedManaged,
                suggestedSubcategory = res.suggestedSubcategory,
                contextText = combinedCategoryText,
                transferFlow = resolvedFlow,
                language = language
            )
            isCategoryAutoDetected = unifiedCat.isExactCustomMatch ||
                (resolvedManaged.id != "exp_other" && resolvedManaged.id != "inc_other")

            // Auto-match true source wallet/bank/card aligned with transfer direction (e.g., Bank->MFS selects source Bank)
            val match = ReceiptVoucherMatcher.matchAccount(
                accounts = accounts,
                providerHint = res.providerHint,
                accountLast4Hint = res.accountLast4Hint,
                currencyCode = detectedCurrencyCode ?: defaultCurrencyCode,
                transferFlow = resolvedFlow,
                sourceAccountHint = resolvedSourceHint,
                destinationAccountHint = editableDestinationAccountHint,
                merchantOrTitleHint = res.merchantName
            )
            matchedAccountResult = match
            val matchedSourceId = match.account?.id ?: selectedAccountId
            match.account?.let { matchedAcc ->
                selectedAccountId = matchedAcc.id
            }

            // Auto-match destination account on Bank/MFS transfer slips when destination matches another user wallet
            if (editableDestinationAccountHint.isNotBlank()) {
                val destMatch = ReceiptVoucherMatcher.matchDestinationAccount(
                    accounts = accounts,
                    destinationHint = editableDestinationAccountHint,
                    excludeAccountId = matchedSourceId
                )
                if (destMatch != null) {
                    selectedToAccountId = destMatch.id
                }
            }

            // Apply detected receipt date & time if parsed (preserving time instead of 12:00 AM)
            val parsedFromLabel = if (ReceiptVoucherMatcher.hasExplicitPrintedDate(res.dateLabel)) {
                ReceiptVoucherMatcher.parseReceiptTimestamp(
                    dateLabel = res.dateLabel,
                    fallbackMillis = selectedTimestamp
                )
            } else {
                null
            }
            val parsedMillis = res.timestampMillis
                ?: parsedFromLabel
                ?: ReceiptVoucherMatcher.parseReceiptTimestamp(
                    dateLabel = res.dateLabel,
                    fallbackMillis = selectedTimestamp
                )
            if (parsedMillis != null) {
                selectedTimestamp = parsedMillis
                val nowCal = Calendar.getInstance()
                val parsedCal = Calendar.getInstance().apply { timeInMillis = parsedMillis }
                val sameDay = nowCal.get(Calendar.YEAR) == parsedCal.get(Calendar.YEAR) &&
                    nowCal.get(Calendar.DAY_OF_YEAR) == parsedCal.get(Calendar.DAY_OF_YEAR)
                val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, -1) }
                val isYesterday = yesterdayCal.get(Calendar.YEAR) == parsedCal.get(Calendar.YEAR) &&
                    yesterdayCal.get(Calendar.DAY_OF_YEAR) == parsedCal.get(Calendar.DAY_OF_YEAR)
                selectedDateOption = when {
                    sameDay -> 0
                    isYesterday -> 1
                    else -> 2
                }
            }
        }
    }

    // Live unified category auto-detection when merchant/details/destination are edited manually
    LaunchedEffect(editableMerchant, editableSummary, editableDestinationAccountHint, editableTransactionType, mergedAllCategories) {
        if (hasManualCategoryOverride || editableTransactionType == TransactionType.TRANSFER) return@LaunchedEffect
        val combined = "$editableMerchant $editableDestinationAccountHint $editableSummary".trim()
        if (combined.length < 2) return@LaunchedEffect
        val detected = UnifiedCategoryDetector.detectCategory(
            text = combined,
            type = editableTransactionType,
            managedCategories = mergedAllCategories,
            language = language
        )
        val isSpecific = detected.isExactCustomMatch ||
            (detected.managedCategory.id != "exp_other" && detected.managedCategory.id != "inc_other")
        if (isSpecific) {
            selectedManagedCategoryId = detected.managedCategory.id
            editableCategory = detected.legacyCategory
            isCategoryAutoDetected = true
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                // Delete any prior temporary camera capture when user switches to gallery pick
                TempReceiptImageCleaner.deleteFileQuietly(activeTempCaptureFile)
                activeTempCaptureFile = null
                TempReceiptImageCleaner.cleanupAllTempReceipts(context)
                cameraNotice = null
                isManualFallbackOpen = false
                pickedUri = uri
                onPickImageUri(uri)
            }
        }
    )

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
        onResult = { success ->
            val captured = pendingCameraUriString?.let(Uri::parse)
            if (success && captured != null) {
                cameraNotice = null
                isManualFallbackOpen = false
                pickedUri = captured
                onPickImageUri(captured)
            } else {
                // User cancelled camera — immediately remove empty temp capture file
                TempReceiptImageCleaner.deleteFileQuietly(activeTempCaptureFile)
                activeTempCaptureFile = null
                pendingCameraUriString = null
            }
        }
    )

    fun launchCameraCapture() {
        // Delete any previous temp camera capture before creating a new one
        TempReceiptImageCleaner.deleteFileQuietly(activeTempCaptureFile)
        activeTempCaptureFile = null
        val created = runCatching { TempReceiptImageCleaner.createTempCaptureFileAndUri(context) }.getOrNull()
        if (created == null) {
            cameraNotice = strings.cameraUnavailableNotice
        } else {
            val (tempFile, outputUri) = created
            activeTempCaptureFile = tempFile
            pendingCameraUriString = outputUri.toString()
            val launched = runCatching { cameraLauncher.launch(outputUri) }.isSuccess
            if (!launched) {
                TempReceiptImageCleaner.deleteFileQuietly(tempFile)
                activeTempCaptureFile = null
                pendingCameraUriString = null
                cameraNotice = strings.cameraUnavailableNotice
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                cameraNotice = null
                launchCameraCapture()
            } else {
                cameraNotice = strings.dateTimePermissions.cameraDeniedNotice
            }
        }
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = selectedTimestamp)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            selectedTimestamp = ReceiptVoucherMatcher.mergeUtcPickerDatePreservingLocalTime(
                                utcPickerDateMillis = millis,
                                existingLocalTimestampMillis = selectedTimestamp
                            )
                            selectedDateOption = 2
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(strings.saveChanges)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(strings.cancel)
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    ModalBottomSheet(
        onDismissRequest = { handleDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Modern AI Scanning Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.34f else 0.20f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = if (crystal.isDark) 0.24f else 0.14f)
                                )
                            )
                        )
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            RoundedCornerShape(15.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.DocumentScanner,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = strings.receiptScanTitle,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.testTag("ai_scanning_sheet_title")
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.22f else 0.12f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.38f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = if (isBn) "স্মার্ট" else "SMART",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    Text(
                        text = strings.receiptScanSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = crystal.mutedText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Dual Scan Options: Live Camera Capture + Zero-Permission Gallery / Screenshot Upload
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ReceiptSourceActionTile(
                    label = strings.scanWithCamera,
                    icon = Icons.Filled.PhotoCamera,
                    highlighted = true,
                    testTag = "scan_receipt_camera_button",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (DevicePermissionsHelper.isCameraGranted(context)) {
                            launchCameraCapture()
                        } else {
                            cameraNotice = strings.dateTimePermissions.cameraRationale
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    }
                )

                ReceiptSourceActionTile(
                    label = strings.pickReceiptPhoto,
                    icon = Icons.Filled.PhotoLibrary,
                    highlighted = false,
                    testTag = "pick_receipt_photo_button",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            }

            if (cameraNotice != null) {
                Surface(
                    color = crystal.warningAmberBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = cameraNotice!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (crystal.isDark) Color.White else crystal.warningAmber,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Live Photo Preview + Sweeping Scanning Overlay when a receipt photo is selected
            if (pickedUri != null) {
                AiScanningPhotoFrame(
                    uri = pickedUri!!,
                    isScanning = receiptState is ReceiptScanUiState.Loading,
                    scanningLabel = strings.analyzingReceipt,
                    language = language
                )
            }

            when (receiptState) {
                is ReceiptScanUiState.Idle -> {
                    if (!isManualFallbackOpen) {
                        OutlinedButton(
                            onClick = { isManualFallbackOpen = true },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("receipt_idle_manual_entry_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = manualEntryButtonLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }

                is ReceiptScanUiState.Loading -> {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.16f else 0.09f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_scanning_progress_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.6.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = strings.analyzingReceipt,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isBn) {
                                        "লেনদেনের ধরন, মুদ্রা, মোট পরিমাণ ও খাত স্বয়ংক্রিয়ভাবে শনাক্ত করা হচ্ছে..."
                                    } else {
                                        "Detecting transaction flow, currency, total amount & category..."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = crystal.mutedText
                                )
                            }
                        }
                    }
                }

                is ReceiptScanUiState.Error -> {
                    val guidanceText = receiptState.guidance.ifBlank {
                        if (isBn) {
                            "রসিদের ছবিটি দেখে নিচের বাটন থেকে এখনই ম্যানুয়ালি হিসাব যোগ করুন অথবা পুনরায় চেষ্টা করুন।"
                        } else {
                            "Retry scanning or tap below to record this receipt manually without losing progress."
                        }
                    }
                    Surface(
                        color = if (crystal.isDark) {
                            crystal.warningAmberBg.copy(alpha = 0.85f)
                        } else {
                            crystal.liabilityRedBg
                        },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            1.dp,
                            crystal.liabilityRed.copy(alpha = if (crystal.isDark) 0.42f else 0.30f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("receipt_error_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WarningAmber,
                                    contentDescription = null,
                                    tint = if (crystal.isDark) crystal.warningAmber else crystal.liabilityRed,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(20.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = receiptState.message,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = guidanceText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = crystal.mutedText
                                    )
                                }
                            }

                            if (!isManualFallbackOpen) {
                                Button(
                                    onClick = { isManualFallbackOpen = true },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("receipt_manual_entry_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = manualEntryButtonLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }

                            if (pickedUri != null) {
                                OutlinedButton(
                                    onClick = {
                                        isManualFallbackOpen = false
                                        onPickImageUri(pickedUri!!)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("receipt_retry_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(retryScanLabel)
                                }
                            }
                        }
                    }
                }

                is ReceiptScanUiState.Success -> Unit
            }

            // Editable Voucher / Expense Confirmation Form (AI Vision success OR one-tap Manual Fallback)
            val showExpenseForm = receiptState is ReceiptScanUiState.Success || isManualFallbackOpen
            if (showExpenseForm) {
                val primaryAmountVal = editableAmount.toDoubleOrNull() ?: 0.0
                val feeVal = editableFee.toDoubleOrNull() ?: 0.0
                val effectiveTotalVal = when {
                    feeVal > 0.0 && includeFeeInTotal && editableTransactionType == TransactionType.EXPENSE ->
                        primaryAmountVal + feeVal
                    feeVal > 0.0 && includeFeeInTotal && editableTransactionType == TransactionType.INCOME ->
                        (primaryAmountVal - feeVal).coerceAtLeast(0.0)
                    else -> primaryAmountVal
                }

                if (isManualFallbackOpen && receiptState !is ReceiptScanUiState.Success) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.18f else 0.10f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("receipt_manual_form_header")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = manualSectionTitle,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (receiptState is ReceiptScanUiState.Success) {
                    val isLocalOcr = receiptState.result.isLocalFallback
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.16f else 0.10f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("receipt_detection_source_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = when {
                                        isLocalOcr && isBn -> "এআই স্ক্যানিং (অফলাইন) • ${detectedTransferFlow.label(language)}"
                                        isLocalOcr -> "AI Scanning (Offline) • ${detectedTransferFlow.label(language)}"
                                        isBn -> "এআই স্ক্যানিং • ${detectedTransferFlow.label(language)}"
                                        else -> "AI Scanning • ${detectedTransferFlow.label(language)}"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = activeCurrency.cleanBadgeLabel(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Smart Confirmation Preview Card: Flow + Document Type + Money In/Out/Transfer + Auto-Matched Card
                ReceiptVoucherPreviewCard(
                    transactionType = editableTransactionType,
                    onSelectTransactionType = { newType ->
                        editableTransactionType = newType
                        hasManualCategoryOverride = false
                        if (newType == TransactionType.TRANSFER) {
                            editableDocumentKind = ReceiptDocumentKind.BANK_TRANSFER_SLIP
                            showFeeField = true
                            editableCategory = ExpenseCategory.TRANSFER
                            selectedManagedCategoryId = "trf_wallet"
                            if (selectedToAccountId == selectedAccountId) {
                                accounts.firstOrNull { it.id != selectedAccountId }?.let {
                                    selectedToAccountId = it.id
                                }
                            }
                        } else {
                            if (newType == TransactionType.INCOME &&
                                editableDocumentKind == ReceiptDocumentKind.RETAIL_DINING_EXPENSE
                            ) {
                                editableDocumentKind = ReceiptDocumentKind.SALE_INCOME_RECEIPT
                            } else if (newType == TransactionType.EXPENSE &&
                                editableDocumentKind == ReceiptDocumentKind.SALE_INCOME_RECEIPT
                            ) {
                                editableDocumentKind = ReceiptDocumentKind.RETAIL_DINING_EXPENSE
                            }
                            val detected = UnifiedCategoryDetector.detectCategory(
                                text = "$editableMerchant $editableDestinationAccountHint $editableSummary",
                                type = newType,
                                managedCategories = mergedAllCategories,
                                language = language
                            )
                            selectedManagedCategoryId = detected.managedCategory.id
                            editableCategory = detected.legacyCategory
                            editableSubcategory = ReceiptVoucherMatcher.matchSubcategory(
                                category = detected.managedCategory,
                                suggestedSubcategory = "",
                                contextText = "$editableMerchant $editableDestinationAccountHint $editableSummary",
                                transferFlow = detectedTransferFlow,
                                language = language
                            )
                            isCategoryAutoDetected = detected.isExactCustomMatch ||
                                (detected.managedCategory.id != "exp_other" && detected.managedCategory.id != "inc_other")
                        }
                    },
                    primaryAmount = primaryAmountVal,
                    feeAmount = feeVal,
                    includeFeeInTotal = includeFeeInTotal,
                    effectiveTotalAmount = effectiveTotalVal,
                    currency = activeCurrency,
                    selectedAccount = selectedAccount,
                    matchedAccountResult = matchedAccountResult,
                    detectedDirectionKeyword = detectedDirectionKeyword,
                    detectedProviderHint = detectedProviderHint,
                    referenceId = detectedReferenceId,
                    referenceType = detectedReferenceType,
                    isAiDetected = receiptState is ReceiptScanUiState.Success,
                    language = language,
                    showTransferOption = onExecuteTransfer != null,
                    documentKind = editableDocumentKind,
                    onSelectDocumentKind = { pickedKind ->
                        editableDocumentKind = pickedKind
                        hasManualCategoryOverride = false
                        when (pickedKind) {
                            ReceiptDocumentKind.RETAIL_DINING_EXPENSE -> {
                                editableTransactionType = TransactionType.EXPENSE
                                detectedTransferFlow = ReceiptTransferFlow.RETAIL_DINING_BILL
                                showFeeField = feeVal > 0.0
                            }
                            ReceiptDocumentKind.SALE_INCOME_RECEIPT -> {
                                editableTransactionType = TransactionType.INCOME
                                detectedTransferFlow = ReceiptTransferFlow.SALE_INCOME_VOUCHER
                                showFeeField = feeVal > 0.0
                            }
                            ReceiptDocumentKind.BANK_TRANSFER_SLIP -> {
                                showFeeField = true
                            }
                        }
                        if (editableTransactionType != TransactionType.TRANSFER) {
                            val detected = UnifiedCategoryDetector.detectCategory(
                                text = "$editableMerchant $editableDestinationAccountHint $editableSummary",
                                type = editableTransactionType,
                                managedCategories = mergedAllCategories,
                                language = language
                            )
                            selectedManagedCategoryId = detected.managedCategory.id
                            editableCategory = detected.legacyCategory
                            editableSubcategory = ReceiptVoucherMatcher.matchSubcategory(
                                category = detected.managedCategory,
                                suggestedSubcategory = "",
                                contextText = "$editableMerchant $editableDestinationAccountHint $editableSummary",
                                transferFlow = detectedTransferFlow,
                                language = language
                            )
                            isCategoryAutoDetected = detected.isExactCustomMatch ||
                                (detected.managedCategory.id != "exp_other" && detected.managedCategory.id != "inc_other")
                        }
                    },
                    invoiceOrReceiptNo = editableInvoiceNo,
                    transferFlow = detectedTransferFlow,
                    paymentChannelLabel = detectedPaymentChannel,
                    destinationCurrencyCode = detectedDestCurrency,
                    destinationAmount = detectedDestAmount,
                    exchangeRate = detectedExchangeRate,
                    sourceCountryCode = detectedSourceCountry,
                    destinationCountryCode = detectedDestCountry
                )

                val isBankSlipMode = editableDocumentKind == ReceiptDocumentKind.BANK_TRANSFER_SLIP ||
                    editableTransactionType == TransactionType.TRANSFER
                val isSaleIncomeMode = !isBankSlipMode &&
                    editableDocumentKind == ReceiptDocumentKind.SALE_INCOME_RECEIPT &&
                    editableTransactionType == TransactionType.INCOME

                // Type-aware labels & hints (dynamically localized in active app language)
                val walletSectionTitle = when {
                    editableTransactionType == TransactionType.TRANSFER ->
                        if (isBn) "উৎস ওয়ালেট / অ্যাকাউন্ট (From)" else "From Account / Source Wallet"
                    editableTransactionType == TransactionType.INCOME ->
                        if (isBn) "জমা হওয়ার ওয়ালেট / অ্যাকাউন্ট" else "Receiving Wallet / Account"
                    isBankSlipMode ->
                        if (isBn) "উৎস ওয়ালেট / অ্যাকাউন্ট" else "Source Wallet / Account"
                    else ->
                        if (isBn) "পেমেন্ট ওয়ালেট / কার্ড" else strings.selectWalletLabel
                }
                val amountFieldLabel = when {
                    isSaleIncomeMode ->
                        if (isBn) "মোট প্রাপ্ত পরিমাণ" else "Total Received Amount"
                    !isBankSlipMode ->
                        if (isBn) "সর্বমোট বিল / প্রদেয় পরিমাণ" else "Final Payable Total"
                    else ->
                        if (isBn) "মোট পরিমাণ" else strings.detectedAmount
                }
                val merchantFieldLabel = when {
                    isSaleIncomeMode ->
                        if (isBn) "ক্রেতা / গ্রাহক / প্রেরকের নাম" else "Buyer / Customer / Source"
                    editableTransactionType == TransactionType.INCOME ->
                        if (isBn) "প্রেরক / উৎস" else "Sender / Source"
                    isBankSlipMode ->
                        if (isBn) "ব্যাংক / প্রাপক / মাধ্যম" else "Bank / Recipient / Merchant"
                    else ->
                        if (isBn) "দোকান / রেস্টুরেন্টের নাম" else "Store / Restaurant Name"
                }
                val detailsFieldLabel = if (isBn) {
                    "বিবরণ / উদ্দেশ্য / নোট"
                } else {
                    "Description / Purpose / Note"
                }
                val detailsFieldPlaceholder = when {
                    isSaleIncomeMode ->
                        if (isBn) "বিক্রিত পণ্যের সংক্ষিপ্ত বিবরণ বা উদ্দেশ্য" else "Sold items summary or purpose"
                    !isBankSlipMode ->
                        if (isBn) "খরচের উদ্দেশ্য বা পণ্যের বিবরণ (ঐচ্ছিক)" else "Expense purpose or items (Optional)"
                    else ->
                        if (isBn) "লেনদেনের উদ্দেশ্য বা সংক্ষিপ্ত নোট (ঐচ্ছিক)" else "Transaction purpose or short note (Optional)"
                }

                // Step-2 Adaptive Field Group A: For Retail/Dining & Sale/Income, prioritize Merchant/Store or Buyer first
                if (!isBankSlipMode) {
                    OutlinedTextField(
                        value = editableMerchant,
                        onValueChange = { editableMerchant = it },
                        label = { Text(merchantFieldLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("receipt_merchant_input")
                    )
                }

                // Wallet / Bank Card Selector
                Text(
                    text = walletSectionTitle,
                    style = MaterialTheme.typography.labelLarge
                )
                if (accounts.isEmpty()) {
                    Surface(
                        color = crystal.warningAmberBg,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isBn) {
                                    "হিসাব সংরক্ষণের আগে অন্তত একটি ওয়ালেট বা ব্যাংক কার্ড যোগ করুন।"
                                } else {
                                    "Add at least one wallet or bank card first to update its balance."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (onAddAccount != null) {
                                OutlinedButton(
                                    onClick = {
                                        cleanupTempCaptures()
                                        onAddAccount()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.addAccount)
                                }
                            }
                        }
                    }
                } else {
                    WalletSelectionPillGroup(
                        accounts = accounts,
                        allAccounts = accounts,
                        selectedAccountId = selectedAccountId,
                        language = language,
                        testTagPrefix = "receipt_wallet_chip",
                        autoMatchedAccountId = matchedAccountResult
                            ?.takeIf { it.isAutoMatched && it.account?.id == selectedAccountId }
                            ?.account?.id,
                        onSelectAccount = { acc ->
                            selectedAccountId = acc.id
                            if (matchedAccountResult?.account?.id != acc.id) {
                                matchedAccountResult = null
                            }
                        }
                    )
                }

                // Bank / Mobile Banking / Fund Transfer specific account & recipient fields (hidden on retail/dining/sales receipts)
                if (isBankSlipMode) {
                    if (editableSourceAccountHint.isNotBlank() || editableTransactionType == TransactionType.TRANSFER) {
                        OutlinedTextField(
                            value = editableSourceAccountHint,
                            onValueChange = { editableSourceAccountHint = it },
                            label = {
                                Text(
                                    if (isBn) "উৎস অ্যাকাউন্ট / কার্ড / নম্বর" else "Source Account / Card / Number"
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("receipt_source_account_input")
                        )
                    }

                    if (editableTransactionType == TransactionType.TRANSFER) {
                        Text(
                            text = if (isBn) "কোন অ্যাকাউন্টে (গন্তব্য / To)" else "To Account / Card",
                            style = MaterialTheme.typography.labelLarge
                        )
                        val destOptions = accounts.filter { it.id != selectedAccountId }
                        if (destOptions.isEmpty()) {
                            Text(
                                text = if (isBn) {
                                    "ট্রান্সফার করতে অন্তত ২টি অ্যাকাউন্ট প্রয়োজন।"
                                } else {
                                    "At least 2 accounts are needed for a transfer."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = crystal.warningAmber
                            )
                        } else {
                            WalletSelectionPillGroup(
                                accounts = destOptions,
                                allAccounts = accounts,
                                selectedAccountId = selectedToAccountId,
                                language = language,
                                testTagPrefix = "receipt_to_account",
                                onSelectAccount = { acc -> selectedToAccountId = acc.id }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = editableDestinationAccountHint,
                        onValueChange = { editableDestinationAccountHint = it },
                        label = {
                            Text(
                                if (isBn) {
                                    "প্রাপক / গন্তব্য অ্যাকাউন্ট বা মোবাইল নম্বর (ঐচ্ছিক)"
                                } else {
                                    "Recipient / Destination Account or Number (Optional)"
                                }
                            )
                        },
                        placeholder = {
                            Text(
                                text = if (isBn) "ব্যাংক অ্যাকাউন্ট / বিকাশ / প্রাপকের নাম" else "Bank A/C, MFS number, or beneficiary",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("receipt_destination_input")
                    )
                }

                OutlinedTextField(
                    value = editableAmount,
                    onValueChange = { input -> editableAmount = sanitizeDecimalInput(input) },
                    label = { Text(amountFieldLabel) },
                    prefix = {
                        Text(
                            text = "${activeCurrency.code} ",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("receipt_amount_input")
                )

                // Fee / Charge field: automatically shown on Bank/MFS slips or when a fee is detected; optional toggle on retail/sales
                if (showFeeField || feeVal > 0.0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = editableFee,
                            onValueChange = { input -> editableFee = sanitizeDecimalInput(input) },
                            label = {
                                Text(
                                    if (isBn) "ফি / চার্জ (যদি থাকে)" else "Fee / Charge (optional)"
                                )
                            },
                            prefix = {
                                Text(
                                    text = "${activeCurrency.code} ",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = crystal.mutedText
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("receipt_fee_input")
                        )

                        if (feeVal > 0.0) {
                            FilterChip(
                                selected = includeFeeInTotal,
                                onClick = { includeFeeInTotal = !includeFeeInTotal },
                                label = {
                                    Text(
                                        if (isBn) "ফি যোগ" else "Add Fee",
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag("receipt_include_fee_toggle")
                            )
                        }
                    }
                } else {
                    FilterChip(
                        selected = false,
                        onClick = { showFeeField = true },
                        leadingIcon = {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(if (isBn) "ফি / সার্ভিস চার্জ যোগ করুন" else "Add Fee / Service Charge")
                        },
                        modifier = Modifier.testTag("receipt_add_fee_toggle")
                    )
                }

                if (isBankSlipMode) {
                    OutlinedTextField(
                        value = editableMerchant,
                        onValueChange = { editableMerchant = it },
                        label = { Text(merchantFieldLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("receipt_merchant_input")
                    )
                }

                OutlinedTextField(
                    value = editableReferenceId,
                    onValueChange = { editableReferenceId = it },
                    label = {
                        Text(if (isBn) "রেফারেন্স / TrxID" else "Reference / TrxID")
                    },
                    placeholder = {
                        Text(
                            text = if (isBn) "Ref / TrxID / ভাউচার নম্বর (ঐচ্ছিক)" else "Ref / TrxID / Voucher ID (Optional)",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("receipt_reference_input")
                )

                OutlinedTextField(
                    value = editableSummary,
                    onValueChange = { editableSummary = it },
                    label = { Text(detailsFieldLabel) },
                    placeholder = {
                        Text(
                            text = detailsFieldPlaceholder,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("receipt_note_input")
                )

                // Date & Time Picker Chips (Today / Yesterday / Pick Date / Pick Time)
                Text(text = strings.dateTimeLabel, style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("receipt_date_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedDateOption == 0,
                        onClick = {
                            selectedDateOption = 0
                            val todayCal = Calendar.getInstance()
                            selectedTimestamp = ReceiptVoucherMatcher.mergeLocalDatePreservingTime(
                                year = todayCal.get(Calendar.YEAR),
                                monthZeroBased = todayCal.get(Calendar.MONTH),
                                dayOfMonth = todayCal.get(Calendar.DAY_OF_MONTH),
                                existingTimestampMillis = selectedTimestamp
                            )
                        },
                        label = { Text(strings.todayLabel) },
                        modifier = Modifier.testTag("receipt_date_today")
                    )
                    FilterChip(
                        selected = selectedDateOption == 1,
                        onClick = {
                            selectedDateOption = 1
                            val yesterdayCal = Calendar.getInstance().apply {
                                add(Calendar.DAY_OF_MONTH, -1)
                            }
                            selectedTimestamp = ReceiptVoucherMatcher.mergeLocalDatePreservingTime(
                                year = yesterdayCal.get(Calendar.YEAR),
                                monthZeroBased = yesterdayCal.get(Calendar.MONTH),
                                dayOfMonth = yesterdayCal.get(Calendar.DAY_OF_MONTH),
                                existingTimestampMillis = selectedTimestamp
                            )
                        },
                        label = { Text(strings.yesterdayLabel) },
                        modifier = Modifier.testTag("receipt_date_yesterday")
                    )
                    FilterChip(
                        selected = selectedDateOption == 2,
                        onClick = { showDatePicker = true },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                if (selectedDateOption == 2) {
                                    dateFormatter.format(Date(selectedTimestamp))
                                } else {
                                    strings.pickDateLabel
                                }
                            )
                        },
                        modifier = Modifier.testTag("receipt_date_custom")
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
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(timeFormatter.format(Date(selectedTimestamp))) },
                        modifier = Modifier.testTag("receipt_time_custom")
                    )
                }

                if (editableTransactionType != TransactionType.TRANSFER) {
                    UnifiedCategoryPickerSection(
                        transactionType = editableTransactionType,
                        categories = activeManagedCategories,
                        selectedCategoryId = selectedManagedCategory?.id.orEmpty(),
                        language = language,
                        label = strings.detectedCategory,
                        testTagPrefix = "receipt",
                        autoDetectedBadge = isCategoryAutoDetected,
                        strings = strings,
                        onSelectCategory = { picked ->
                            hasManualCategoryOverride = true
                            isCategoryAutoDetected = false
                            selectedManagedCategoryId = picked.id
                            editableCategory = picked.legacyCategory ?: if (editableTransactionType == TransactionType.INCOME) {
                                ExpenseCategory.SALARY_INCOME
                            } else {
                                ExpenseCategory.OTHER
                            }
                            editableSubcategory = picked.subcategories.firstOrNull { it.isActive }?.label(language).orEmpty()
                        },
                        onSelectSubcategory = { parent, sub ->
                            hasManualCategoryOverride = true
                            isCategoryAutoDetected = false
                            selectedManagedCategoryId = parent.id
                            editableCategory = parent.legacyCategory ?: if (editableTransactionType == TransactionType.INCOME) {
                                ExpenseCategory.SALARY_INCOME
                            } else {
                                ExpenseCategory.OTHER
                            }
                            editableSubcategory = sub.label(language)
                        },
                        onAddCustomCategory = handleUpsertCategory
                    )

                    val activeReceiptSubs = selectedManagedCategory?.subcategories.orEmpty().filter { it.isActive }
                    if (selectedManagedCategory != null && activeReceiptSubs.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = strings.subcategoryLabel,
                                style = MaterialTheme.typography.labelLarge
                            )
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("receipt_subcategory_chips"),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                activeReceiptSubs.forEach { sub ->
                                    val subLabel = sub.label(language)
                                    val isSelectedSub = editableSubcategory.equals(sub.key, ignoreCase = true) ||
                                        editableSubcategory.equals(subLabel, ignoreCase = true) ||
                                        com.example.localization.CustomLabelLocalizationEngine.matchesAnyLabel(
                                            query = editableSubcategory,
                                            en = sub.en,
                                            bn = sub.bn,
                                            originalLabel = sub.originalLabel,
                                            translations = sub.translations
                                        )
                                    val subAccent = sub.accentColorOr(selectedManagedCategory.accentColor)
                                    FilterChip(
                                        selected = isSelectedSub,
                                        onClick = { editableSubcategory = subLabel },
                                        leadingIcon = if (sub.iconKey.isNotBlank()) {
                                            {
                                                ManagedCategoryIcon(
                                                    iconKey = sub.iconKey,
                                                    contentDescription = null,
                                                    tint = if (isSelectedSub) MaterialTheme.colorScheme.primary else subAccent,
                                                    size = 15.dp
                                                )
                                            }
                                        } else null,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = subAccent.copy(alpha = if (crystal.isDark) 0.24f else 0.16f),
                                            selectedLabelColor = MaterialTheme.colorScheme.onSurface
                                        ),
                                        label = { Text(subLabel) },
                                        modifier = Modifier.testTag("receipt_subcat_${sub.key}")
                                    )
                                }
                            }
                        }
                    }

                    val receiptLoanKind = com.example.data.model.LoanCategoryCodec.kindForCategoryId(selectedManagedCategory?.id)
                    if (receiptLoanKind != null) {
                        val loanAccent = if (receiptLoanKind.createsOpenLoanRecord) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            crystal.assetGreen
                        }
                        Surface(
                            color = loanAccent.copy(alpha = if (crystal.isDark) 0.16f else 0.10f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.8.dp, loanAccent.copy(alpha = 0.36f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("receipt_loan_sync_hint")
                        ) {
                            Text(
                                text = com.example.data.model.LoanCategoryCodec.helperNotice(receiptLoanKind, language),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = loanAccent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                val isTransferReceipt = editableTransactionType == TransactionType.TRANSFER
                val isReceiptOutgoing = editableTransactionType == TransactionType.EXPENSE || isTransferReceipt
                val isReceiptInsufficient = isReceiptOutgoing &&
                    com.example.data.model.AccountBalanceGuard.isInsufficientForDeduction(selectedAccount, effectiveTotalVal)

                if (isReceiptInsufficient && selectedAccount != null) {
                    Surface(
                        color = crystal.liabilityRedBg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, crystal.liabilityRed.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("receipt_insufficient_balance_error")
                    ) {
                        Text(
                            text = com.example.data.model.AccountBalanceGuard.insufficientBalanceMessage(
                                account = selectedAccount,
                                requestedAmount = effectiveTotalVal,
                                language = language
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = crystal.liabilityRed,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }

                val canSaveReceiptTransfer = isTransferReceipt &&
                    effectiveTotalVal > 0.0 &&
                    !isReceiptInsufficient &&
                    selectedAccount != null &&
                    selectedToAccount != null &&
                    selectedAccount.id != selectedToAccount.id &&
                    onExecuteTransfer != null
                val canSaveReceiptStandard = !isTransferReceipt &&
                    effectiveTotalVal > 0.0 &&
                    !isReceiptInsufficient &&
                    selectedAccountId > 0L

                val saveButtonText = when (editableTransactionType) {
                    TransactionType.INCOME -> if (isBn) "নিশ্চিত করুন ও কার্ডে যোগ করুন (+)" else "Confirm & Add to Card (+)"
                    TransactionType.TRANSFER -> if (isBn) "ট্রান্সফার নিশ্চিত করুন" else "Confirm Transfer"
                    TransactionType.EXPENSE -> if (isBn) "নিশ্চিত করুন ও ব্যালেন্স আপডেট করুন" else strings.saveScannedExpense
                }

                Button(
                    onClick = {
                        if (isReceiptInsufficient) return@Button
                        val managedLabel = selectedManagedCategory?.label(language).orEmpty()
                        val trimmedReceiptSub = editableSubcategory.trim()
                        val matchedReceiptSubOpt = if (trimmedReceiptSub.isNotBlank()) {
                            com.example.data.model.LoanCategoryCodec.resolveSubcategoryOption(
                                category = selectedManagedCategory,
                                rawSub = trimmedReceiptSub
                            )
                        } else null
                        val finalSubcategoryLabel = when {
                            trimmedReceiptSub.isNotBlank() -> trimmedReceiptSub
                            else -> managedLabel
                        }
                        val finalTitle = editableMerchant.ifBlank {
                            managedLabel.ifBlank { editableCategory.label(language) }
                        }
                        val cleanDest = editableDestinationAccountHint.trim()
                        val effectiveRecipient = if (isBankSlipMode && cleanDest.isNotBlank() &&
                            !finalTitle.contains(cleanDest, ignoreCase = true)
                        ) {
                            cleanDest
                        } else {
                            ""
                        }
                        val feeFormatted = if (feeVal > 0.0) {
                            formatVoucherAmount(feeVal, activeCurrency.code, language)
                        } else {
                            ""
                        }
                        val preferTrxId = detectedReferenceType.equals("TRX_ID", ignoreCase = true) ||
                            detectedReferenceType.equals("TRXID", ignoreCase = true)
                        val finalNote = com.example.data.model.TransactionNoteCodec.compose(
                            recipient = effectiveRecipient,
                            referenceId = editableReferenceId,
                            fee = feeFormatted,
                            userNote = editableSummary,
                            language = language,
                            preferTrxIdPrefix = preferTrxId
                        )
                        val encodedReceiptNote = com.example.data.model.LoanCategoryCodec.encodeCategoryAndSubcategoryTags(
                            userNote = finalNote,
                            categoryId = selectedManagedCategory?.id,
                            subcategoryId = matchedReceiptSubOpt?.key
                        )
                        when {
                            canSaveReceiptTransfer && selectedAccount != null && selectedToAccount != null -> {
                                onExecuteTransfer?.invoke(
                                    selectedAccount.id,
                                    selectedToAccount.id,
                                    effectiveTotalVal,
                                    finalNote.ifBlank { finalTitle },
                                    selectedTimestamp
                                )
                            }
                            onSaveVoucherWithSubcategory != null -> {
                                onSaveVoucherWithSubcategory(
                                    finalTitle,
                                    effectiveTotalVal,
                                    editableTransactionType,
                                    editableCategory,
                                    finalSubcategoryLabel,
                                    selectedAccountId,
                                    encodedReceiptNote,
                                    selectedTimestamp
                                )
                            }
                            onSaveVoucherTransaction != null -> {
                                onSaveVoucherTransaction(
                                    finalTitle,
                                    effectiveTotalVal,
                                    editableTransactionType,
                                    editableCategory,
                                    selectedAccountId,
                                    encodedReceiptNote,
                                    selectedTimestamp
                                )
                            }
                            onSaveExpenseWithDate != null -> {
                                onSaveExpenseWithDate(
                                    finalTitle,
                                    effectiveTotalVal,
                                    editableCategory,
                                    selectedAccountId,
                                    encodedReceiptNote,
                                    selectedTimestamp
                                )
                            }
                            else -> {
                                onSaveExpense(
                                    finalTitle,
                                    effectiveTotalVal,
                                    editableCategory,
                                    selectedAccountId,
                                    finalNote
                                )
                            }
                        }
                        handleDismiss()
                    },
                    enabled = canSaveReceiptTransfer || canSaveReceiptStandard,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("receipt_save_expense_button")
                ) {
                    Text(saveButtonText)
                }
            }

            // Always visible storage privacy note: temporary scan photos are never saved permanently
            ReceiptTempStorageNoticeBanner(language = language)
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ReceiptSourceActionTile(
    label: String,
    icon: ImageVector,
    highlighted: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    val shape = RoundedCornerShape(18.dp)
    val bgBrush = when {
        highlighted && crystal.isDark -> Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.surfaceVariant
            )
        )
        highlighted -> Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                crystal.glassSurfaceElevated
            )
        )
        else -> Brush.linearGradient(
            listOf(crystal.glassSurfaceElevated, crystal.glassSurface)
        )
    }
    val borderColor = if (highlighted) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
    } else {
        crystal.glassBorder
    }

    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 96.dp)
            .clip(shape)
            .background(bgBrush)
            .border(1.2.dp, borderColor, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.22f else 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}


@Composable
private fun AiScanningPhotoFrame(
    uri: Uri,
    isScanning: Boolean,
    scanningLabel: String,
    language: AppLanguage
) {
    val crystal = LocalCrystalColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val infiniteTransition = rememberInfiniteTransition(label = "aiScanActiveLaser")
    val laserProgress by infiniteTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "activeLaserY"
    )
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(196.dp)
            .clip(shape)
            .border(
                width = if (isScanning) 1.6.dp else 1.dp,
                color = if (isScanning) primaryColor.copy(alpha = 0.78f) else crystal.glassBorder,
                shape = shape
            )
            .testTag("ai_scanning_photo_frame")
    ) {
        AsyncImage(
            model = uri,
            contentDescription = if (language.isBangla) "এআই স্ক্যানিং ছবি" else "AI Scanning Image",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        if (isScanning) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.34f))
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val inset = 12.dp.toPx()
                val bracketLen = 24.dp.toPx()
                val strokeW = 3.dp.toPx()
                val glowColor = primaryColor
                // Glowing viewfinder corners
                drawLine(glowColor, Offset(inset, inset), Offset(inset + bracketLen, inset), strokeW, StrokeCap.Round)
                drawLine(glowColor, Offset(inset, inset), Offset(inset, inset + bracketLen), strokeW, StrokeCap.Round)
                drawLine(glowColor, Offset(size.width - inset, inset), Offset(size.width - inset - bracketLen, inset), strokeW, StrokeCap.Round)
                drawLine(glowColor, Offset(size.width - inset, inset), Offset(size.width - inset, inset + bracketLen), strokeW, StrokeCap.Round)
                drawLine(glowColor, Offset(inset, size.height - inset), Offset(inset + bracketLen, size.height - inset), strokeW, StrokeCap.Round)
                drawLine(glowColor, Offset(inset, size.height - inset), Offset(inset, size.height - inset - bracketLen), strokeW, StrokeCap.Round)
                drawLine(glowColor, Offset(size.width - inset, size.height - inset), Offset(size.width - inset - bracketLen, size.height - inset), strokeW, StrokeCap.Round)
                drawLine(glowColor, Offset(size.width - inset, size.height - inset), Offset(size.width - inset, size.height - inset - bracketLen), strokeW, StrokeCap.Round)

                // Active laser scan beam
                val y = size.height * laserProgress
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, glowColor, Color.White, glowColor, Color.Transparent)
                    ),
                    start = Offset(inset, y),
                    end = Offset(size.width - inset, y),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.75f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = scanningLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }
    }
}

private fun formatEditableDecimal(amount: Double): String = when {
    amount <= 0.0 -> ""
    abs(amount - amount.roundToLong()) < 0.005 -> amount.roundToLong().toString()
    abs(amount * 100.0 - (amount * 100.0).roundToLong()) >= 0.05 -> String.format(Locale.US, "%.3f", amount)
    else -> String.format(Locale.US, "%.2f", amount)
}

private fun sanitizeDecimalInput(input: String): String {
    val ascii = ReceiptVoucherMatcher.toAsciiDigits(input)
    var dotSeen = false
    return buildString {
        for (c in ascii) {
            if (c.isDigit()) {
                append(c)
            } else if (c == '.' && !dotSeen) {
                dotSeen = true
                append(c)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceEntrySheet(
    accounts: List<AccountEntity>,
    voiceState: VoiceParseUiState,
    ttsState: TtsUiState,
    language: AppLanguage,
    strings: AppStrings,
    onParseUtterance: (String) -> Unit,
    onPlayBriefingTts: () -> Unit,
    onStopTts: () -> Unit,
    onSaveParsedTransaction: (title: String, amount: Double, type: TransactionType, category: ExpenseCategory, accountId: Long) -> Unit,
    onDismiss: () -> Unit,
    defaultCurrencyCode: String = "BDT",
    onExecuteTransfer: ((fromAccountId: Long, toAccountId: Long, amount: Double, note: String) -> Unit)? = null,
    managedCategoryOverrides: List<ManagedCategoryItem> = emptyList(),
    deletedCategoryIds: Set<String> = emptySet(),
    onAddCustomCategory: ((ManagedCategoryItem) -> Unit)? = null,
    onSaveParsedTransactionWithSubcategory: ((title: String, amount: Double, type: TransactionType, category: ExpenseCategory, subcategory: String, accountId: Long, note: String) -> Unit)? = null,
    categoryOrderExpense: List<String> = emptyList(),
    categoryOrderIncome: List<String> = emptyList(),
    categoryOrderTransfer: List<String> = emptyList(),
    categorySortMode: com.example.data.model.CategorySortMode = com.example.data.model.CategorySortMode.DEFAULT,
    transactions: List<com.example.data.local.TransactionEntity> = emptyList()
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val crystal = LocalCrystalColors.current
    val context = LocalContext.current
    val isBn = language.isBangla
    var utterance by remember { mutableStateOf("") }
    var micNotice by remember { mutableStateOf<String?>(null) }
    var isManualEntryOpen by remember { mutableStateOf(false) }

    val sessionUpsertedCategories = remember { mutableStateMapOf<String, ManagedCategoryItem>() }
    var sessionCategoryRevision by remember { mutableIntStateOf(0) }
    val effectiveCategoryOverrides = remember(managedCategoryOverrides, sessionCategoryRevision) {
        if (sessionUpsertedCategories.isEmpty()) {
            managedCategoryOverrides
        } else {
            val merged = linkedMapOf<String, ManagedCategoryItem>()
            managedCategoryOverrides.forEach { merged[it.id] = it }
            sessionUpsertedCategories.values.forEach { merged[it.id] = it }
            merged.values.toList()
        }
    }
    val handleUpsertCategory: ((ManagedCategoryItem) -> Unit)? = onAddCustomCategory?.let { persistCallback ->
        { upserted ->
            sessionUpsertedCategories[upserted.id] = upserted
            sessionCategoryRevision++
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

    // Editable parsed transaction state (supports Expense, Income & Account-to-Account Transfer)
    var editableTitle by remember { mutableStateOf("") }
    var editableAmount by remember { mutableStateOf("") }
    var editableType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var editableCategory by remember { mutableStateOf(ExpenseCategory.OTHER) }
    var selectedManagedCategoryId by remember { mutableStateOf("exp_food_dining") }
    var editableSubcategory by remember { mutableStateOf("") }
    var editableSubcategoryId by remember { mutableStateOf<String?>(null) }
    var hasManualCategoryOverride by remember { mutableStateOf(false) }
    var isCategoryAutoDetected by remember { mutableStateOf(false) }
    var editableCurrencyCode by remember { mutableStateOf(defaultCurrencyCode) }
    var editableNote by remember { mutableStateOf("") }
    var selectedFromAccountId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id ?: 0L) }
    var selectedToAccountId by remember(accounts) {
        mutableStateOf(accounts.getOrNull(1)?.id ?: accounts.firstOrNull()?.id ?: 0L)
    }

    val activeManagedCategories = remember(editableType, mergedExpenseCategories, mergedIncomeCategories, mergedTransferCategories) {
        when (editableType) {
            TransactionType.INCOME -> mergedIncomeCategories
            TransactionType.EXPENSE -> mergedExpenseCategories
            TransactionType.TRANSFER -> mergedTransferCategories
        }
    }
    val selectedManagedCategory = remember(selectedManagedCategoryId, activeManagedCategories) {
        activeManagedCategories.firstOrNull { it.id == selectedManagedCategoryId }
            ?: activeManagedCategories.firstOrNull()
    }

    LaunchedEffect(voiceState, accounts, mergedAllCategories) {
        if (voiceState is VoiceParseUiState.Success) {
            val parsed = voiceState.result
            isManualEntryOpen = false
            hasManualCategoryOverride = false
            editableTitle = parsed.title
            editableAmount = formatEditableDecimal(parsed.amountBdt)
            editableType = parsed.type
            val unifiedCat = UnifiedCategoryDetector.detectCategory(
                text = "$utterance ${parsed.title} ${parsed.note}",
                type = parsed.type,
                managedCategories = mergedAllCategories,
                language = language
            )
            val resolvedManaged = mergedAllCategories.firstOrNull {
                it.id == parsed.managedCategoryId && it.type == parsed.type
            } ?: if (unifiedCat.isExactCustomMatch ||
                (unifiedCat.managedCategory.id != "exp_other" && unifiedCat.managedCategory.id != "inc_other")
            ) {
                unifiedCat.managedCategory
            } else {
                BuiltInCategoriesCatalog.resolveForLegacy(parsed.type, parsed.category, mergedAllCategories)
                    ?: unifiedCat.managedCategory
            }
            selectedManagedCategoryId = resolvedManaged.id
            editableCategory = resolvedManaged.legacyCategory ?: parsed.category
            val matchedVoiceSub = UnifiedCategoryDetector.findBestSubcategory(
                rawText = "$utterance ${parsed.title} ${parsed.note}",
                category = resolvedManaged
            ) ?: resolvedManaged.subcategories.firstOrNull()
            editableSubcategoryId = matchedVoiceSub?.key
            editableSubcategory = matchedVoiceSub?.label(language).orEmpty()
            isCategoryAutoDetected = true
            editableCurrencyCode = parsed.currencyCode.ifBlank { defaultCurrencyCode }
            editableNote = parsed.note

            if (parsed.type == TransactionType.TRANSFER) {
                val initialTo = LocalVoiceTransactionParser.matchAccountByHint(
                    accounts = accounts,
                    hint = parsed.toAccountHint,
                    preferredCurrency = null
                )
                val matchedFrom = LocalVoiceTransactionParser.matchAccountByHint(
                    accounts = accounts,
                    hint = parsed.accountHint,
                    preferredCurrency = editableCurrencyCode,
                    excludeAccountId = initialTo?.id
                ) ?: accounts.firstOrNull {
                    it.id != initialTo?.id && it.currencyCode.equals(editableCurrencyCode, ignoreCase = true)
                } ?: accounts.firstOrNull { it.id != initialTo?.id }
                    ?: accounts.firstOrNull()

                val matchedTo = initialTo?.takeIf { it.id != matchedFrom?.id }
                    ?: LocalVoiceTransactionParser.matchAccountByHint(
                        accounts = accounts,
                        hint = parsed.toAccountHint,
                        preferredCurrency = null,
                        excludeAccountId = matchedFrom?.id
                    ) ?: accounts.firstOrNull { it.id != matchedFrom?.id }

                if (matchedFrom != null) {
                    selectedFromAccountId = matchedFrom.id
                }
                if (matchedTo != null) {
                    selectedToAccountId = matchedTo.id
                }
            } else {
                val matchedFrom = LocalVoiceTransactionParser.matchAccountByHint(
                    accounts = accounts,
                    hint = parsed.accountHint,
                    preferredCurrency = editableCurrencyCode
                ) ?: accounts.firstOrNull {
                    it.currencyCode.equals(editableCurrencyCode, ignoreCase = true)
                } ?: accounts.firstOrNull()

                if (matchedFrom != null) {
                    selectedFromAccountId = matchedFrom.id
                }
            }
        }
    }

    // Live unified category detection when title is edited manually inside Voice Entry
    LaunchedEffect(editableTitle, editableType, mergedAllCategories, isManualEntryOpen) {
        if (!isManualEntryOpen || hasManualCategoryOverride || editableType == TransactionType.TRANSFER) return@LaunchedEffect
        val text = editableTitle.trim()
        if (text.length < 2) return@LaunchedEffect
        val detected = UnifiedCategoryDetector.detectCategory(
            text = text,
            type = editableType,
            managedCategories = mergedAllCategories,
            language = language
        )
        val isSpecific = detected.isExactCustomMatch ||
            (detected.managedCategory.id != "exp_other" && detected.managedCategory.id != "inc_other")
        if (isSpecific) {
            selectedManagedCategoryId = detected.managedCategory.id
            editableCategory = detected.legacyCategory
            val matchedSub = detected.matchedSubcategory ?: detected.managedCategory.subcategories.firstOrNull()
            editableSubcategoryId = matchedSub?.key
            editableSubcategory = matchedSub?.label(language).orEmpty()
            isCategoryAutoDetected = true
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                utterance = spoken
                onParseUtterance(spoken)
            }
        }
    }

    fun launchSpeechRecognizer() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                language.localeTag
            )
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: Exception) {
            micNotice = if (isBn) {
                "ভয়েস ইনপুট পাওয়া যায়নি—নিচে টাইপ করে AI স্মার্ট বিশ্লেষণ ব্যবহার করুন।"
            } else {
                "Device speech recognizer unavailable — type naturally below for AI parsing."
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                micNotice = null
                launchSpeechRecognizer()
            } else {
                micNotice = strings.dateTimePermissions.microphoneDeniedNotice
            }
        }
    )

    val fromAccount = accounts.firstOrNull { it.id == selectedFromAccountId }
    val toAccount = accounts.firstOrNull { it.id == selectedToAccountId }
    val activeCurrency = AppCurrency.fromCode(
        editableCurrencyCode.ifBlank { fromAccount?.currencyCode ?: defaultCurrencyCode }
    )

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
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
                Column {
                    Text(text = strings.voiceEntryTitle, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = strings.voiceEntrySubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = crystal.mutedText
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (DevicePermissionsHelper.isMicrophoneGranted(context)) {
                            launchSpeechRecognizer()
                        } else {
                            micNotice = strings.dateTimePermissions.microphoneRationale
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("voice_entry_mic_button")
                ) {
                    Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(strings.tapMicToSpeak, maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        if (ttsState is TtsUiState.Playing) onStopTts() else onPlayBriefingTts()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        if (ttsState is TtsUiState.Playing) strings.stopAudio else strings.listenBriefingTts,
                        maxLines = 1
                    )
                }
            }

            if (micNotice != null) {
                Text(
                    text = micNotice!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = crystal.warningAmber
                )
            }

            OutlinedTextField(
                value = utterance,
                onValueChange = { utterance = it },
                placeholder = { Text(strings.voiceInputHint) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_entry_input")
            )

            // Quick natural-language hint examples (expense & bank-to-bank transfer)
            val quickExamples = remember(isBn) {
                if (isBn) {
                    listOf(
                        "বিকাশ থেকে বাজার খরচ ১৫০০ টাকা",
                        "Trust থেকে Dutch-Bangla তে ৫০০০ টাকা পাঠিয়েছি"
                    )
                } else {
                    listOf(
                        "bKash groceries 1500 BDT",
                        "Transfer 5000 BDT from Trust to Dutch-Bangla"
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickExamples.forEach { sample ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            utterance = sample
                            onParseUtterance(sample)
                        },
                        label = {
                            Text(
                                text = sample,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            Button(
                onClick = { onParseUtterance(utterance) },
                enabled = utterance.isNotBlank() && voiceState !is VoiceParseUiState.Loading,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("voice_parse_button")
            ) {
                if (voiceState is VoiceParseUiState.Loading) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.parseEntryBtn)
                }
            }

            if (voiceState !is VoiceParseUiState.Success && !isManualEntryOpen) {
                OutlinedButton(
                    onClick = { isManualEntryOpen = true },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("voice_manual_entry_button")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isBn) "ম্যানুয়ালি হিসাব যোগ করুন" else "Add Entry Manually",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }

            if (voiceState is VoiceParseUiState.Error) {
                Surface(
                    color = crystal.warningAmberBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_error_card")
                ) {
                    Text(
                        text = voiceState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (voiceState is VoiceParseUiState.Success || isManualEntryOpen) {
                val parsed = (voiceState as? VoiceParseUiState.Success)?.result
                val parsedAmount = editableAmount.toDoubleOrNull() ?: 0.0
                val isTransfer = editableType == TransactionType.TRANSFER
                val canSaveTransfer = isTransfer &&
                    parsedAmount > 0.0 &&
                    fromAccount != null &&
                    toAccount != null &&
                    fromAccount.id != toAccount.id &&
                    onExecuteTransfer != null
                val canSaveStandard = !isTransfer && parsedAmount > 0.0 && fromAccount != null

                Surface(
                    color = crystal.glassSurfaceElevated,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_parsed_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // AI vs On-Device Parser vs Manual Entry Badge + Currency Pill
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (parsed != null) Icons.Filled.AutoAwesome else Icons.Filled.Edit,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = when {
                                        parsed == null && isBn -> "ম্যানুয়াল ভয়েস / দ্রুত এন্ট্রি"
                                        parsed == null -> "Manual Quick Entry"
                                        parsed.isLocalFallback && isBn -> "স্মার্ট লোকাল বিশ্লেষণ"
                                        parsed.isLocalFallback -> "Smart Local Parse"
                                        isBn -> "AI স্মার্ট বিশ্লেষণ"
                                        else -> "AI Smart Parse"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = activeCurrency.cleanBadgeLabel(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        // Transaction Type Switcher (Expense / Income / Transfer)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                TransactionType.EXPENSE to (if (isBn) "খরচ" else "Expense"),
                                TransactionType.INCOME to (if (isBn) "আয়" else "Income"),
                                TransactionType.TRANSFER to (if (isBn) "ট্রান্সফার" else "Transfer")
                            ).forEach { (txType, label) ->
                                FilterChip(
                                    selected = editableType == txType,
                                    onClick = {
                                        editableType = txType
                                        hasManualCategoryOverride = false
                                        if (txType == TransactionType.TRANSFER) {
                                            editableCategory = ExpenseCategory.TRANSFER
                                            selectedManagedCategoryId = "trf_wallet"
                                            if (selectedToAccountId == selectedFromAccountId) {
                                                accounts.firstOrNull { it.id != selectedFromAccountId }?.let {
                                                    selectedToAccountId = it.id
                                                }
                                            }
                                        } else {
                                            val detected = UnifiedCategoryDetector.detectCategory(
                                                text = "$utterance $editableTitle",
                                                type = txType,
                                                managedCategories = mergedAllCategories,
                                                language = language
                                            )
                                            selectedManagedCategoryId = detected.managedCategory.id
                                            editableCategory = detected.legacyCategory
                                            val matchedSub = detected.matchedSubcategory
                                                ?: detected.managedCategory.subcategories.firstOrNull()
                                            editableSubcategoryId = matchedSub?.key
                                            editableSubcategory = matchedSub?.label(language).orEmpty()
                                        }
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("voice_type_${txType.name}")
                                )
                            }
                        }

                            // Editable Amount & Title
                            OutlinedTextField(
                                value = editableAmount,
                                onValueChange = { editableAmount = sanitizeDecimalInput(it) },
                                label = {
                                    Text(
                                        if (isBn) {
                                            "টাকার পরিমাণ (${activeCurrency.cleanBadgeLabel()})"
                                        } else {
                                            "Amount (${activeCurrency.cleanBadgeLabel()})"
                                        }
                                    )
                                },
                                prefix = {
                                    Text(
                                        text = "${activeCurrency.code} ",
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("voice_amount_input")
                            )

                            OutlinedTextField(
                                value = editableTitle,
                                onValueChange = { editableTitle = it },
                                label = { Text(if (isBn) "বিবরণ / শিরোনাম" else "Title / Description") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("voice_title_input")
                            )

                            // Source Account / Card selector
                            Text(
                                text = if (isTransfer) {
                                    if (isBn) "কোন অ্যাকাউন্ট থেকে (From)" else "From Account / Card"
                                } else {
                                    strings.selectWalletLabel
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                            if (accounts.isEmpty()) {
                                Text(
                                    text = if (isBn) {
                                        "প্রথমে অন্তত একটি অ্যাকাউন্ট বা ওয়ালেট যোগ করুন।"
                                    } else {
                                        "Add at least one account or wallet first."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = crystal.warningAmber
                                )
                            } else {
                                WalletSelectionPillGroup(
                                    accounts = accounts,
                                    allAccounts = accounts,
                                    selectedAccountId = selectedFromAccountId,
                                    language = language,
                                    testTagPrefix = "voice_from_account",
                                    onSelectAccount = { acc ->
                                        selectedFromAccountId = acc.id
                                        editableCurrencyCode = acc.currencyCode
                                        if (isTransfer && selectedToAccountId == acc.id) {
                                            accounts.firstOrNull { it.id != acc.id }?.let {
                                                selectedToAccountId = it.id
                                            }
                                        }
                                    }
                                )
                            }

                            // Destination Account selector when TRANSFER
                            if (isTransfer) {
                                Text(
                                    text = if (isBn) "কোন অ্যাকাউন্টে (To)" else "To Account / Card",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                val destinationOptions = accounts.filter { it.id != selectedFromAccountId }
                                if (destinationOptions.isEmpty()) {
                                    Text(
                                        text = if (isBn) {
                                            "ট্রান্সফার করতে অন্তত ২টি অ্যাকাউন্ট প্রয়োজন।"
                                        } else {
                                            "At least 2 accounts are needed for a transfer."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = crystal.warningAmber
                                    )
                                } else {
                                    WalletSelectionPillGroup(
                                        accounts = destinationOptions,
                                        allAccounts = accounts,
                                        selectedAccountId = selectedToAccountId,
                                        language = language,
                                        testTagPrefix = "voice_to_account",
                                        onSelectAccount = { acc -> selectedToAccountId = acc.id }
                                    )

                                    if (fromAccount != null && toAccount != null && fromAccount.id != toAccount.id) {
                                        Surface(
                                            color = crystal.assetGreenBg,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.SwapHoriz,
                                                    contentDescription = null,
                                                    tint = crystal.assetGreen,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = AccountNameResolver.formatTransferRouteTitle(
                                                        fromAccount = fromAccount,
                                                        toAccount = toAccount,
                                                        allAccounts = accounts,
                                                        language = language
                                                    ),
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                // Unified synchronized Category Picker (+ New Category / New Subcategory)
                                UnifiedCategoryPickerSection(
                                    transactionType = editableType,
                                    categories = activeManagedCategories,
                                    selectedCategoryId = selectedManagedCategory?.id.orEmpty(),
                                    language = language,
                                    label = strings.detectedCategory,
                                    testTagPrefix = "voice",
                                    autoDetectedBadge = isCategoryAutoDetected,
                                    strings = strings,
                                    onSelectCategory = { picked ->
                                        hasManualCategoryOverride = true
                                        isCategoryAutoDetected = false
                                        selectedManagedCategoryId = picked.id
                                        editableCategory = picked.legacyCategory ?: if (editableType == TransactionType.INCOME) {
                                            ExpenseCategory.SALARY_INCOME
                                        } else {
                                            ExpenseCategory.OTHER
                                        }
                                        val firstSub = picked.subcategories.firstOrNull { it.isActive }
                                        editableSubcategoryId = firstSub?.key
                                        editableSubcategory = firstSub?.label(language).orEmpty()
                                    },
                                    onSelectSubcategory = { parent, sub ->
                                        hasManualCategoryOverride = true
                                        isCategoryAutoDetected = false
                                        selectedManagedCategoryId = parent.id
                                        editableCategory = parent.legacyCategory ?: if (editableType == TransactionType.INCOME) {
                                            ExpenseCategory.SALARY_INCOME
                                        } else {
                                            ExpenseCategory.OTHER
                                        }
                                        editableSubcategoryId = sub.key
                                        editableSubcategory = sub.label(language)
                                    },
                                    onAddCustomCategory = handleUpsertCategory
                                )

                                val activeVoiceSubs = selectedManagedCategory?.subcategories.orEmpty().filter { it.isActive }
                                if (selectedManagedCategory != null && activeVoiceSubs.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = strings.subcategoryLabel,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        FlowRow(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("voice_subcategory_chips"),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            activeVoiceSubs.forEach { sub ->
                                                val subLabel = sub.label(language)
                                                val isSelectedSub = editableSubcategoryId.equals(sub.key, ignoreCase = true) ||
                                                    editableSubcategory.equals(subLabel, ignoreCase = true) ||
                                                    com.example.localization.CustomLabelLocalizationEngine.matchesAnyLabel(
                                                        query = editableSubcategory,
                                                        en = sub.en,
                                                        bn = sub.bn,
                                                        originalLabel = sub.originalLabel,
                                                        translations = sub.translations
                                                    )
                                                val subAccent = sub.accentColorOr(selectedManagedCategory.accentColor)
                                                FilterChip(
                                                    selected = isSelectedSub,
                                                    onClick = {
                                                        editableSubcategoryId = sub.key
                                                        editableSubcategory = subLabel
                                                    },
                                                    leadingIcon = if (sub.iconKey.isNotBlank()) {
                                                        {
                                                            ManagedCategoryIcon(
                                                                iconKey = sub.iconKey,
                                                                contentDescription = null,
                                                                tint = if (isSelectedSub) MaterialTheme.colorScheme.primary else subAccent,
                                                                size = 15.dp
                                                            )
                                                        }
                                                    } else null,
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = subAccent.copy(alpha = if (crystal.isDark) 0.24f else 0.16f),
                                                        selectedLabelColor = MaterialTheme.colorScheme.onSurface
                                                    ),
                                                    label = { Text(subLabel) },
                                                    modifier = Modifier.testTag("voice_subcat_${sub.key}")
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            val isVoiceOutgoing = editableType == TransactionType.EXPENSE || editableType == TransactionType.TRANSFER
                            val isVoiceInsufficient = isVoiceOutgoing &&
                                com.example.data.model.AccountBalanceGuard.isInsufficientForDeduction(fromAccount, parsedAmount)

                            if (isVoiceInsufficient && fromAccount != null) {
                                Surface(
                                    color = crystal.liabilityRedBg,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, crystal.liabilityRed.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("voice_insufficient_balance_error")
                                ) {
                                    Text(
                                        text = com.example.data.model.AccountBalanceGuard.insufficientBalanceMessage(
                                            account = fromAccount,
                                            requestedAmount = parsedAmount,
                                            language = language
                                        ),
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = crystal.liabilityRed,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    if (isVoiceInsufficient) return@Button
                                    if (canSaveTransfer && fromAccount != null && toAccount != null) {
                                        val finalNote = editableNote.ifBlank { editableTitle.ifBlank { utterance.trim() } }
                                        onExecuteTransfer?.invoke(
                                            fromAccount.id,
                                            toAccount.id,
                                            parsedAmount,
                                            finalNote
                                        )
                                        onDismiss()
                                    } else if (canSaveStandard && fromAccount != null) {
                                        val managedLabel = selectedManagedCategory?.label(language).orEmpty()
                                        val trimmedVoiceSub = editableSubcategory.trim()
                                        val matchedVoiceSubOpt = if (trimmedVoiceSub.isNotBlank()) {
                                            com.example.data.model.LoanCategoryCodec.resolveSubcategoryOption(
                                                category = selectedManagedCategory,
                                                rawSub = trimmedVoiceSub,
                                                taggedSubId = editableSubcategoryId
                                            )
                                        } else null
                                        val finalSubcat = trimmedVoiceSub.ifBlank { managedLabel }
                                        val finalTitle = editableTitle.ifBlank {
                                            managedLabel.ifBlank { editableCategory.label(language) }
                                        }
                                        val encodedVoiceNote = com.example.data.model.LoanCategoryCodec.encodeCategoryAndSubcategoryTags(
                                            userNote = editableNote,
                                            categoryId = selectedManagedCategory?.id,
                                            subcategoryId = matchedVoiceSubOpt?.key
                                        )
                                        if (onSaveParsedTransactionWithSubcategory != null) {
                                            onSaveParsedTransactionWithSubcategory(
                                                finalTitle,
                                                parsedAmount,
                                                editableType,
                                                editableCategory,
                                                finalSubcat,
                                                fromAccount.id,
                                                encodedVoiceNote
                                            )
                                        } else {
                                            onSaveParsedTransaction(
                                                finalTitle,
                                                parsedAmount,
                                                editableType,
                                                editableCategory,
                                                fromAccount.id
                                            )
                                        }
                                        onDismiss()
                                    }
                                },
                                enabled = !isVoiceInsufficient && (canSaveTransfer || canSaveStandard),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("voice_save_button")
                            ) {
                                Text(
                                    text = if (isTransfer) {
                                        if (isBn) "ট্রান্সফার নিশ্চিত করুন" else "Confirm Transfer"
                                    } else {
                                        strings.saveTransaction
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchSheet(
    accounts: List<AccountEntity>,
    transactions: List<TransactionEntity>,
    language: AppLanguage,
    strings: AppStrings,
    onOpenAccountList: () -> Unit,
    onDismiss: () -> Unit,
    prefs: com.example.data.local.UserPrefs = com.example.data.local.UserPrefs(),
    loans: List<com.example.data.local.LoanEntity> = emptyList()
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }

    val matchingAccounts = remember(accounts, query, language, prefs.userName) {
        if (query.isBlank()) accounts.take(3)
        else accounts.filter {
            val walletLabel = AccountNameResolver.resolveWalletDisplayLabel(it, accounts, language, prefs.userName)
            val resolvedName = AccountNameResolver.resolveAccountName(it, language)
            val resolvedProvider = AccountNameResolver.resolveBankOrProvider(it, language)
            val resolvedSubtype = AccountNameResolver.resolveAccountSubtype(it, language)
            walletLabel.contains(query, true) ||
                it.name.contains(query, true) ||
                it.bankOrProvider.contains(query, true) ||
                resolvedName.contains(query, true) ||
                resolvedProvider.contains(query, true) ||
                resolvedSubtype.contains(query, true)
        }
    }
    val matchingTx = remember(transactions, query, prefs, loans, language) {
        if (query.isBlank()) transactions.take(5)
        else transactions.filter { tx ->
            val resolvedCat = com.example.data.model.LoanCategoryCodec.resolveDisplayCategory(
                tx = tx,
                prefs = prefs,
                language = language,
                loans = loans
            )
            val cleanNote = com.example.data.model.LoanCategoryCodec.stripAllMetadataTags(tx.note)
            val resolvedTitle = com.example.localization.CustomLabelLocalizationEngine.resolveRawText(tx.title, language)
            val resolvedSub = com.example.localization.CustomLabelLocalizationEngine.resolveRawText(tx.subcategory, language)
            tx.title.contains(query, true) ||
                resolvedTitle.contains(query, true) ||
                cleanNote.contains(query, true) ||
                tx.subcategory.contains(query, true) ||
                resolvedSub.contains(query, true) ||
                tx.category.en.contains(query, true) ||
                tx.category.bn.contains(query, true) ||
                resolvedCat.categoryLabel.contains(query, true) ||
                resolvedCat.subcategoryLabel.contains(query, true) ||
                resolvedCat.combinedLabel.contains(query, true)
        }
    }

    val crystal = LocalCrystalColors.current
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
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = strings.globalSearchTitle, style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(strings.searchTransactionsHint) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (matchingAccounts.isNotEmpty()) {
                Text(text = strings.myWallets, style = MaterialTheme.typography.labelLarge)
                matchingAccounts.forEach { acc ->
                    Surface(
                        color = if (crystal.isDark) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onOpenAccountList()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = AccountNameResolver.resolveWalletDisplayLabel(acc, accounts, language, prefs.userName),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = BdtFormatter.formatBalance(acc.balance, acc.currencyCode, language),
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily)
                            )
                        }
                    }
                }
            }

            if (matchingTx.isNotEmpty()) {
                val accountsById = remember(accounts) { accounts.associateBy { it.id } }
                Text(text = strings.recentTransactions, style = MaterialTheme.typography.labelLarge)
                matchingTx.take(8).forEach { tx ->
                    TransactionRowItem(
                        tx = tx,
                        accountName = accountsById[tx.accountId]?.let {
                            AccountNameResolver.resolveWalletDisplayLabel(it, accounts, language, prefs.userName)
                        }.orEmpty(),
                        language = language,
                        accountsById = accountsById,
                        prefs = prefs,
                        loans = loans
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsSheet(
    alerts: List<SmartAlert>,
    strings: AppStrings,
    onDismiss: () -> Unit,
    language: AppLanguage = AppLanguage.EN,
    onSelectActionRoute: ((com.example.notifications.NotificationActionRoute) -> Unit)? = null,
    onClearHistory: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val crystal = LocalCrystalColors.current
    val isBn = language == AppLanguage.BN
    val timeFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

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
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("notifications_inbox_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = strings.notificationsTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (alerts.isNotEmpty() && onClearHistory != null) {
                    TextButton(
                        onClick = onClearHistory,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("notifications_clear_all")
                    ) {
                        Text(
                            text = if (isBn) "সব মুছুন" else "Clear All",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.testTag("notifications_clear_all_label")
                        )
                    }
                }
            }

            if (alerts.isEmpty()) {
                Surface(
                    color = crystal.glassSurfaceElevated,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, crystal.glassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notifications_empty_state")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsNone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (isBn) "কোনো নতুন নোটিফিকেশন নেই" else "You're All Caught Up",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isBn) {
                                "দৈনিক হিসাবের রিমাইন্ডার, দেনা-পাওনা ও বাজেট সতর্কতা এখানে দেখা যাবে।"
                            } else {
                                "Triggered daily reminders, spending warnings, and due alerts will appear here."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = crystal.mutedText,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                alerts.forEach { alert ->
                    val containerColor = if (alert.isWarning) crystal.warningAmberBg else crystal.glassSurfaceElevated
                    val accentColor = if (alert.isWarning) crystal.warningAmber else MaterialTheme.colorScheme.primary
                    val iconVector = when (alert.category) {
                        com.example.notifications.NotificationCategory.APP_UPDATE -> Icons.Filled.SystemUpdate
                        com.example.notifications.NotificationCategory.VOICE_ALERT -> Icons.Filled.RecordVoiceOver
                        com.example.notifications.NotificationCategory.DAILY_REMINDER -> Icons.Filled.Alarm
                        com.example.notifications.NotificationCategory.DUE_LOAN -> Icons.AutoMirrored.Filled.EventNote
                        com.example.notifications.NotificationCategory.RECURRING_BILL -> Icons.Filled.Repeat
                        com.example.notifications.NotificationCategory.BUDGET_THRESHOLD -> Icons.Filled.WarningAmber
                        com.example.notifications.NotificationCategory.CATEGORY_BUDGET -> Icons.Filled.Category
                        com.example.notifications.NotificationCategory.HIGH_SPEND_CARD -> Icons.Filled.CreditCard
                        com.example.notifications.NotificationCategory.UNUSUAL_SPEND -> Icons.Filled.TrendingUp
                        com.example.notifications.NotificationCategory.LOW_WALLET_BALANCE -> Icons.Filled.AccountBalanceWallet
                        com.example.notifications.NotificationCategory.SAVINGS_GOAL -> Icons.Filled.Flag
                        com.example.notifications.NotificationCategory.PERIODIC_SUMMARY -> Icons.Filled.BarChart
                        com.example.notifications.NotificationCategory.BACKUP_REMINDER -> Icons.Filled.Backup
                        com.example.notifications.NotificationCategory.SYNC_PROBLEM -> Icons.Filled.CloudOff
                    }
                    Surface(
                        color = containerColor,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(
                            1.dp,
                            if (alert.isWarning) crystal.warningAmber.copy(alpha = 0.35f) else crystal.glassBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                onDismiss()
                                onSelectActionRoute?.invoke(alert.actionRoute)
                            }
                            .testTag("notification_item_${alert.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = accentColor.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = iconVector,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.padding(9.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = alert.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = alert.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = crystal.mutedText
                                )
                                if (alert.timestampMillis != null) {
                                    Text(
                                        text = timeFmt.format(Date(alert.timestampMillis)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = crystal.mutedText.copy(alpha = 0.85f)
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = if (isBn) "খুলুন" else "Open",
                                tint = crystal.mutedText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
fun EditProfileBudgetDialog(
    currentName: String,
    activeCurrencyCodes: List<String>,
    currentBudgetsByCurrency: Map<String, Double>,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (String, Map<String, Double>) -> Unit
) {
    val crystal = LocalCrystalColors.current
    val resolvedCurrencies = remember(activeCurrencyCodes) {
        activeCurrencyCodes
            .map { AppCurrency.fromCode(it).code }
            .distinct()
            .ifEmpty { listOf(AppCurrency.BDT.code) }
    }
    var name by remember { mutableStateOf(currentName) }
    var budgetInputs by remember(resolvedCurrencies, currentBudgetsByCurrency) {
        mutableStateOf(
            resolvedCurrencies.associateWith { code ->
                val amount = currentBudgetsByCurrency[code] ?: 0.0
                formatBudgetInputValue(amount, code)
            }
        )
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = if (crystal.isDark) Color.White.copy(alpha = 0.24f) else crystal.glassBorder,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = crystal.mutedText,
        cursorColor = MaterialTheme.colorScheme.primary,
        focusedContainerColor = crystal.glassSurfaceElevated,
        unfocusedContainerColor = crystal.glassSurfaceElevated
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .widthIn(max = 420.dp)
            .testTag("edit_profile_budget_dialog"),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Text(
                text = strings.editProfileBudget,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.yourNameLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_name_input")
                )
                resolvedCurrencies.forEach { code ->
                    val currency = AppCurrency.fromCode(code)
                    val rawValue = budgetInputs[code].orEmpty()
                    OutlinedTextField(
                        value = rawValue,
                        onValueChange = { incoming ->
                            val sanitized = sanitizeBudgetDecimalInput(incoming)
                            budgetInputs = budgetInputs.toMutableMap().apply { put(code, sanitized) }
                        },
                        label = { Text("${strings.monthlyBudget} (${currency.code})") },
                        placeholder = {
                            Text(
                                text = if (currency.code.equals("KWD", ignoreCase = true)) "0.000" else "0",
                                color = crystal.mutedText.copy(alpha = 0.7f)
                            )
                        },
                        prefix = {
                            Text(
                                text = "${currency.code} ",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_budget_input_$code")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedBudgets = resolvedCurrencies.associateWith { code ->
                        val text = budgetInputs[code].orEmpty().trim()
                        if (text.isEmpty()) {
                            0.0
                        } else {
                            text.toDoubleOrNull()?.coerceAtLeast(0.0)
                                ?: (currentBudgetsByCurrency[code] ?: 0.0)
                        }
                    }
                    onSave(name, parsedBudgets)
                    onDismiss()
                },
                modifier = Modifier.testTag("edit_profile_budget_save_button")
            ) {
                Text(strings.saveChanges)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("edit_profile_budget_cancel_button")
            ) {
                Text(strings.cancel)
            }
        }
    )
}

private fun sanitizeBudgetDecimalInput(raw: String): String {
    val sb = StringBuilder()
    var hasDot = false
    for (ch in raw) {
        if (ch.isDigit()) {
            sb.append(ch)
        } else if (ch == '.' && !hasDot) {
            hasDot = true
            sb.append(ch)
        }
    }
    return sb.toString()
}

private fun formatBudgetInputValue(amount: Double, currencyCode: String): String {
    if (!amount.isFinite() || amount <= 0.0) return ""
    val roundedLong = amount.toLong()
    val hasFraction = kotlin.math.abs(amount - roundedLong.toDouble()) >= 0.0005
    if (!hasFraction) return roundedLong.toString()
    val decimals = if (AppCurrency.fromCode(currencyCode).decimalPlaces == 3) 3 else 2
    return String.format(java.util.Locale.US, "%.${decimals}f", amount)
        .trimEnd('0')
        .trimEnd('.')
}
