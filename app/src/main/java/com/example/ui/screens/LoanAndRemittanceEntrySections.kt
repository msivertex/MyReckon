package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AccountEntity
import com.example.data.market.MarketSnapshot
import com.example.data.model.AccountNameResolver
import com.example.data.model.AppCurrency
import com.example.data.model.LoanInstallmentPlanCodec
import com.example.data.model.RemittanceCalculationResult
import com.example.data.model.RemittanceChannel
import com.example.data.model.RemittanceIncentiveEngine
import com.example.data.model.RemittanceIncentiveMode
import com.example.data.model.SubcategoryOption
import com.example.data.model.TransferConversionCalculator
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.BdtFormatter
import com.example.ui.components.AppCurrencyPickerSheet
import com.example.ui.components.WalletSelectionPillGroup
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCrystalColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class LoanInstallmentPlanRequest(
    val lenderName: String,
    val amountReceived: Double,
    val totalPayable: Double,
    val monthlyInstallment: Double,
    val totalInstallments: Int,
    val dueDateMillis: Long?,
    val receivingWalletId: Long?,
    val directToSeller: Boolean,
    val currencyCode: String,
    val loanSubcategoryKey: String,
    val expenseSubcategoryKey: String,
    val userNote: String,
    val timestamp: Long
)

data class RemittanceTransferRequest(
    val fromAccountId: Long,
    val toAccountId: Long?,
    val principalAmount: Double,
    val conversionRate: Double?,
    val destCurrencyCode: String,
    val channel: RemittanceChannel,
    val subcategoryKey: String,
    val subcategoryLabel: String,
    val transferFeeSourceCurrency: Double,
    val incentiveActuallyReceived: Boolean,
    val manualOverride: com.example.data.model.RemittanceManualOverride?,
    val note: String,
    val timestamp: Long
)

class Batch3TransferState(
    initialDirectCurrencyCode: String,
    initialDueDateMillis: Long
) {
    var loanPlanDirectToSeller by mutableStateOf(false)
    var loanPlanDirectCurrencyCode by mutableStateOf(initialDirectCurrencyCode)
    var loanPlanLenderName by mutableStateOf("")
    var loanPlanTotalPayableText by mutableStateOf("")
    var loanPlanCountText by mutableStateOf("12")
    var loanPlanMonthlyText by mutableStateOf("")
    var loanPlanDueDateMillis by mutableStateOf<Long?>(initialDueDateMillis)
    var loanPlanExpenseSubKey by mutableStateOf("other")

    var remitIsOwnAccount by mutableStateOf(true)
    var remitExternalDestCurrencyCode by mutableStateOf(AppCurrency.BDT.code)
    var remitChannel by mutableStateOf(RemittanceChannel.BANK_TRANSFER)
    var remitOverrideMode by mutableStateOf<RemittanceIncentiveMode?>(null)
    var remitOverrideValueText by mutableStateOf("")
    var remitOverrideCapText by mutableStateOf("")
    var remitIncentiveReceivedNow by mutableStateOf(true)
    var remitTransferFeeText by mutableStateOf("")

    val parsedRemitFee: Double
        get() = remitTransferFeeText.toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() } ?: 0.0

    fun buildManualOverride(): com.example.data.model.RemittanceManualOverride? {
        val modeChoice = remitOverrideMode ?: return null
        val valNum = remitOverrideValueText.toDoubleOrNull()?.takeIf { it >= 0.0 && it.isFinite() }
        val capNum = remitOverrideCapText.toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }
        return when (modeChoice) {
            RemittanceIncentiveMode.NONE ->
                com.example.data.model.RemittanceManualOverride(mode = modeChoice)
            RemittanceIncentiveMode.PERCENTAGE ->
                com.example.data.model.RemittanceManualOverride(
                    mode = modeChoice,
                    ratePercent = valNum ?: TransferConversionCalculator.BANGLADESH_REMITTANCE_INCENTIVE_PERCENT,
                    maxIncentiveCap = capNum
                )
            RemittanceIncentiveMode.FIXED_AMOUNT ->
                com.example.data.model.RemittanceManualOverride(
                    mode = modeChoice,
                    fixedAmount = valNum ?: 0.0,
                    maxIncentiveCap = capNum
                )
            RemittanceIncentiveMode.REWARD_POINTS ->
                com.example.data.model.RemittanceManualOverride(
                    mode = modeChoice,
                    rewardPoints = valNum ?: 0.0
                )
        }
    }

    fun syncFromLoanSubcategory(subKey: String) {
        if (subKey.isNotBlank()) {
            loanPlanExpenseSubKey = LoanInstallmentPlanCodec.defaultExpenseSubcategoryKeyForLoanSub(subKey)
        }
    }

    fun syncFromRemittanceSubcategory(subKey: String) {
        when (subKey.trim().lowercase(Locale.ROOT)) {
            "own_account" -> remitIsOwnAccount = true
            "wife_s_account", "guardian_s_account", "send_to_relative" -> remitIsOwnAccount = false
            "mobile_banking" -> remitChannel = RemittanceChannel.MOBILE_BANKING
            "cash_pickup" -> remitChannel = RemittanceChannel.CASH_PICKUP_BANK
        }
    }

    fun computeRemittance(
        principalAmount: Double,
        sourceCurrencyCode: String,
        destCurrencyCode: String,
        customRateText: String,
        marketSnapshot: MarketSnapshot,
        timestampMillis: Long
    ): Pair<Double, RemittanceCalculationResult> {
        val marketRate = if (!sourceCurrencyCode.equals(destCurrencyCode, ignoreCase = true)) {
            marketSnapshot.convertCurrencyCode(1.0, sourceCurrencyCode, destCurrencyCode)
        } else {
            1.0
        }
        val effectiveRate = customRateText.toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }
            ?: marketRate
        val calc = RemittanceIncentiveEngine.evaluate(
            sourceAmount = principalAmount,
            sourceCurrencyCode = sourceCurrencyCode,
            destCurrencyCode = destCurrencyCode,
            exchangeRate = effectiveRate,
            channel = remitChannel,
            transactionTimestampMillis = timestampMillis,
            transferFeeSourceCurrency = parsedRemitFee,
            incentiveActuallyReceived = remitIncentiveReceivedNow,
            manualOverride = buildManualOverride(),
            marketSnapshot = marketSnapshot
        )
        return marketRate to calc
    }
}

@Composable
fun rememberBatch3TransferState(
    editKey: Long,
    initialCurrencyCode: String
): Batch3TransferState = remember(editKey) {
    Batch3TransferState(
        initialDirectCurrencyCode = AppCurrency.fromCode(initialCurrencyCode).code,
        initialDueDateMillis = LoanInstallmentPlanCodec.advanceMonths(System.currentTimeMillis(), 1)
    )
}

/**
 * Specialized entry section shown inside SmartTransactionModal when the user selects
 * Transfer > Loan Received (`trf_loan_received`).
 *
 * Enforces Batch 3 accounting rules:
 * - Creates a structured remaining-loan / installment plan record.
 * - Explicit choice: Received into Wallet (increases wallet) vs Direct to Seller (no wallet change).
 * - Never records loan borrowing as income or full purchase price as expense.
 * - Maps monthly installments to Expense > Loan & Installments (+ chosen subcategory).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoanReceivedPlanEntrySection(
    amountReceived: Double,
    accounts: List<AccountEntity>,
    state: Batch3TransferState,
    receivingWalletId: Long,
    onReceivingWalletChange: (Long) -> Unit,
    expenseLoanSubcategories: List<SubcategoryOption>,
    language: AppLanguage,
    strings: AppStrings,
    marketSnapshot: MarketSnapshot,
    mainCurrencyCode: String,
    modifier: Modifier = Modifier
) {
    val directToSeller = state.loanPlanDirectToSeller
    val onDirectToSellerChange: (Boolean) -> Unit = { state.loanPlanDirectToSeller = it }
    val directCurrencyCode = state.loanPlanDirectCurrencyCode
    val onDirectCurrencyCodeChange: (String) -> Unit = { state.loanPlanDirectCurrencyCode = it }
    val lenderName = state.loanPlanLenderName
    val onLenderNameChange: (String) -> Unit = { state.loanPlanLenderName = it }
    val totalPayableText = state.loanPlanTotalPayableText
    val onTotalPayableTextChange: (String) -> Unit = { state.loanPlanTotalPayableText = it }
    val installmentCountText = state.loanPlanCountText
    val onInstallmentCountTextChange: (String) -> Unit = { state.loanPlanCountText = it }
    val monthlyInstallmentText = state.loanPlanMonthlyText
    val onMonthlyInstallmentTextChange: (String) -> Unit = { state.loanPlanMonthlyText = it }
    val expenseSubcategoryKey = state.loanPlanExpenseSubKey
    val onExpenseSubcategoryKeyChange: (String) -> Unit = { state.loanPlanExpenseSubKey = it }
    val dueDateMillis = state.loanPlanDueDateMillis
    val onDueDateMillisChange: (Long?) -> Unit = { state.loanPlanDueDateMillis = it }
    val crystal = LocalCrystalColors.current
    val context = LocalContext.current
    val isBn = language.isBangla
    val dateFormatter = remember(language) {
        SimpleDateFormat("dd MMM yyyy", if (isBn) Locale("bn", "BD") else Locale.ENGLISH)
    }

    val receivingWallet = accounts.firstOrNull { it.id == receivingWalletId }
    val activeCurrencyCode = if (directToSeller) {
        AppCurrency.fromCode(directCurrencyCode).code
    } else {
        receivingWallet?.currencyCode ?: AppCurrency.fromCode(mainCurrencyCode).code
    }
    val activeCurrency = AppCurrency.fromCode(activeCurrencyCode)
    var showCurrencyPicker by remember { mutableStateOf(false) }

    val quickCurrencies = remember(mainCurrencyCode, activeCurrencyCode, accounts) {
        linkedSetOf<AppCurrency>().apply {
            add(AppCurrency.fromCode(activeCurrencyCode))
            add(AppCurrency.fromCode(mainCurrencyCode))
            accounts.forEach { add(AppCurrency.fromCode(it.currencyCode)) }
        }.take(4)
    }

    if (showCurrencyPicker) {
        AppCurrencyPickerSheet(
            title = if (isBn) "ঋণ ও কিস্তির মুদ্রা বাছাই করুন" else "Select Loan Currency",
            subtitle = if (isBn) {
                "সরাসরি বিক্রেতাকে পরিশোধিত ঋণের মুদ্রা নির্বাচন করুন"
            } else {
                "Choose the currency for this direct-to-seller loan plan"
            },
            selectedCurrency = activeCurrency,
            language = language,
            referenceCurrency = AppCurrency.fromCode(mainCurrencyCode),
            marketSnapshot = marketSnapshot,
            allowClear = false,
            onSelect = { picked ->
                onDirectCurrencyCodeChange(picked.code)
                showCurrencyPicker = false
            },
            onDismiss = { showCurrencyPicker = false }
        )
    }

    val parsedTotalPayable = totalPayableText.toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }
        ?: amountReceived
    val parsedCount = installmentCountText.toIntOrNull()?.coerceIn(1, 600) ?: 1
    val derivedMonthly = if (parsedTotalPayable > 0.0) parsedTotalPayable / parsedCount.toDouble() else 0.0
    val parsedMonthly = monthlyInstallmentText.toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }
        ?: derivedMonthly

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("loan_plan_entry_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Explicit accounting guardrail banner
        Surface(
            color = if (crystal.isDark) Color(0xFF15243A) else Color(0xFFEFF6FF),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("loan_plan_accounting_notice")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(16.dp)
                )
                Text(
                    text = if (isBn) {
                        "ঋণ গ্রহণ আয় বা সম্পূর্ণ ক্রয় খরচ হিসেবে গণনা হবে না। প্রতি মাসের কিস্তি পরিশোধ করলে তা সম্পূর্ণভাবে খরচ > ঋণ ও কিস্তি হিসেবে যুক্ত হবে।"
                    } else {
                        "Loan received is not recorded as income or full purchase expense. Each installment will count in full under Expense > Loan & Installments when paid."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Disbursement destination: Into Wallet vs Direct to Seller
        Text(
            text = if (isBn) "ঋণের টাকা কোথায় গেছে?" else "Where did the loan funds go?",
            style = MaterialTheme.typography.labelLarge
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = { onDirectToSellerChange(false) },
                shape = RoundedCornerShape(14.dp),
                color = if (!directToSeller) {
                    MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.22f else 0.12f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                },
                border = BorderStroke(
                    width = if (!directToSeller) 1.3.dp else 0.8.dp,
                    color = if (!directToSeller) MaterialTheme.colorScheme.primary else crystal.glassBorder
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .testTag("loan_plan_dest_wallet")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalanceWallet,
                        contentDescription = null,
                        tint = if (!directToSeller) MaterialTheme.colorScheme.primary else crystal.mutedText,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = if (isBn) "ওয়ালেটে গ্রহণ" else "Into Wallet",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isBn) "ব্যালেন্স বাড়বে" else "Adds to balance",
                            style = MaterialTheme.typography.labelSmall,
                            color = crystal.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Surface(
                onClick = { onDirectToSellerChange(true) },
                shape = RoundedCornerShape(14.dp),
                color = if (directToSeller) {
                    MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.22f else 0.12f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                },
                border = BorderStroke(
                    width = if (directToSeller) 1.3.dp else 0.8.dp,
                    color = if (directToSeller) MaterialTheme.colorScheme.primary else crystal.glassBorder
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .testTag("loan_plan_dest_seller")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Storefront,
                        contentDescription = null,
                        tint = if (directToSeller) MaterialTheme.colorScheme.primary else crystal.mutedText,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = if (isBn) "সরাসরি বিক্রেতাকে" else "Direct to Seller",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isBn) "ওয়ালেট অপরিবর্তিত" else "Wallet unchanged",
                            style = MaterialTheme.typography.labelSmall,
                            color = crystal.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (!directToSeller) {
            Text(
                text = if (isBn) "গ্রহণকারী ওয়ালেট" else "Receiving Wallet",
                style = MaterialTheme.typography.labelLarge
            )
            WalletSelectionPillGroup(
                accounts = accounts,
                allAccounts = accounts,
                selectedAccountId = receivingWalletId,
                language = language,
                testTagPrefix = "loan_plan_wallet",
                onSelectAccount = { acc -> onReceivingWalletChange(acc.id) }
            )
        } else {
            Text(
                text = if (isBn) "ঋণের মুদ্রা" else "Loan Currency",
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                quickCurrencies.forEach { cur ->
                    FilterChip(
                        selected = activeCurrency == cur,
                        onClick = { onDirectCurrencyCodeChange(cur.code) },
                        label = {
                            Text(
                                text = cur.cleanBadgeLabel(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("loan_plan_currency_${cur.code}")
                    )
                }
                OutlinedButton(
                    onClick = { showCurrencyPicker = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("loan_plan_currency_picker_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CurrencyExchange,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isBn) "সব মুদ্রা" else "All Currencies")
                }
            }
        }

        // Lender / Source
        OutlinedTextField(
            value = lenderName,
            onValueChange = onLenderNameChange,
            label = {
                Text(if (isBn) "ঋণদাতা / ব্যাংক / প্রতিষ্ঠান" else "Lender / Bank / Source")
            },
            placeholder = {
                Text(if (isBn) "যেমন: সিটি ব্যাংক / শোরুম কিস্তি" else "e.g. City Bank / Showroom EMI")
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("loan_plan_lender_input")
        )

        // Total Payable + Installment Count
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = totalPayableText,
                onValueChange = { onTotalPayableTextChange(sanitizePositiveDecimal(it)) },
                label = {
                    Text(
                        if (isBn) "মোট পরিশোধযোগ্য (${activeCurrency.code})" else "Total Payable (${activeCurrency.code})",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                placeholder = {
                    if (amountReceived > 0.0) {
                        Text(formatCleanNumber(amountReceived))
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1.35f)
                    .testTag("loan_plan_total_payable_input")
            )
            OutlinedTextField(
                value = installmentCountText,
                onValueChange = { raw ->
                    onInstallmentCountTextChange(raw.filter { it.isDigit() }.take(3))
                },
                label = {
                    Text(
                        if (isBn) "মোট কিস্তি" else "Installments",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                placeholder = { Text("12") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(0.9f)
                    .testTag("loan_plan_count_input")
            )
        }

        // Monthly Installment + First Due Date
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = monthlyInstallmentText,
                onValueChange = { onMonthlyInstallmentTextChange(sanitizePositiveDecimal(it)) },
                label = {
                    Text(
                        if (isBn) "মাসিক কিস্তি (${activeCurrency.code})" else "Monthly Installment",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                placeholder = {
                    if (derivedMonthly > 0.0) {
                        Text(formatCleanNumber(derivedMonthly))
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1.1f)
                    .testTag("loan_plan_monthly_input")
            )
            OutlinedButton(
                onClick = {
                    val cal = Calendar.getInstance().apply {
                        dueDateMillis?.let { timeInMillis = it }
                    }
                    DatePickerDialog(
                        context,
                        { _, y, m, d ->
                            cal.set(y, m, d)
                            onDueDateMillisChange(cal.timeInMillis)
                        },
                        cal.get(Calendar.YEAR),
                        cal.get(Calendar.MONTH),
                        cal.get(Calendar.DAY_OF_MONTH)
                    ).show()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(0.95f)
                    .heightIn(min = 56.dp)
                    .testTag("loan_plan_due_date_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = dueDateMillis?.let { dateFormatter.format(Date(it)) }
                        ?: (if (isBn) "কিস্তির তারিখ" else "Due Date"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Expense > Loan & Installments subcategory mapping for monthly payments
        if (expenseLoanSubcategories.isNotEmpty()) {
            Text(
                text = if (isBn) {
                    "কিস্তি খরচের উপ-ক্যাটাগরি (খরচ > ঋণ ও কিস্তি)"
                } else {
                    "Installment Expense Subcategory (Expense > Loan & Installments)"
                },
                style = MaterialTheme.typography.labelLarge
            )
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("loan_plan_exp_sub_wrap"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                expenseLoanSubcategories.filter { it.isActive }.forEach { sub ->
                    val selected = expenseSubcategoryKey.equals(sub.key, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onExpenseSubcategoryKeyChange(sub.key) },
                        label = { Text(sub.label(language)) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("loan_plan_exp_sub_${sub.key}")
                    )
                }
            }
        }

        // Compact live plan summary preview
        if (amountReceived > 0.0 || parsedTotalPayable > 0.0) {
            Surface(
                color = if (crystal.isDark) Color(0xFF132033) else Color(0xFFF6F8FC),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(0.9.dp, crystal.glassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("loan_plan_summary_preview")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = if (isBn) "ঋণ ও কিস্তি পরিকল্পনার সারসংক্ষেপ" else "Loan / Installment Plan Summary",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = crystal.mutedText
                    )
                    PreviewMetricRow(
                        label = if (isBn) "গৃহীত পরিমাণ" else "Amount Received",
                        value = BdtFormatter.formatCurrency(amountReceived, activeCurrencyCode, language)
                    )
                    PreviewMetricRow(
                        label = if (isBn) "মোট পরিশোধযোগ্য" else "Total Payable",
                        value = BdtFormatter.formatCurrency(parsedTotalPayable, activeCurrencyCode, language)
                    )
                    PreviewMetricRow(
                        label = if (isBn) "মাসিক কিস্তি × সংখ্যা" else "Monthly × Count",
                        value = "${BdtFormatter.formatCurrency(parsedMonthly, activeCurrencyCode, language)} × $parsedCount"
                    )
                }
            }
        }
    }
}

/**
 * Specialized entry section shown inside SmartTransactionModal when the user selects
 * Transfer > Send Remittance (`trf_send_remittance`).
 *
 * Enforces Batch 3 remittance rules:
 * - Destination-country incentive rules (Bangladesh BD/BDT = 2.5% legal channels; informal = 0%).
 * - Supports PERCENTAGE, FIXED_AMOUNT, REWARD_POINTS, NONE, cap, and manual override.
 * - Live preview before save with exact currency rounding.
 * - Principal to own wallet = pure Transfer (NOT income/expense); received cash incentive = separate
 *   Income > Remittance & Family > Remittance Incentive; fee = separate Expense.
 * - Sending to others (external recipient) = pure Transfer without double counting.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SendRemittanceRulesSection(
    principalAmount: Double,
    accounts: List<AccountEntity>,
    state: Batch3TransferState,
    fromAccountId: Long,
    onFromAccountChange: (Long) -> Unit,
    toAccountId: Long,
    onToAccountChange: (Long) -> Unit,
    customRateText: String,
    onCustomRateTextChange: (String) -> Unit,
    marketTransferRate: Double,
    calculation: RemittanceCalculationResult,
    language: AppLanguage,
    strings: AppStrings,
    marketSnapshot: MarketSnapshot,
    mainCurrencyCode: String,
    modifier: Modifier = Modifier
) {
    val isOwnAccount = state.remitIsOwnAccount
    val onIsOwnAccountChange: (Boolean) -> Unit = { state.remitIsOwnAccount = it }
    val externalDestCurrencyCode = state.remitExternalDestCurrencyCode
    val onExternalDestCurrencyCodeChange: (String) -> Unit = { state.remitExternalDestCurrencyCode = it }
    val channel = state.remitChannel
    val onChannelChange: (RemittanceChannel) -> Unit = { state.remitChannel = it }
    val overrideMode = state.remitOverrideMode
    val onOverrideModeChange: (RemittanceIncentiveMode?) -> Unit = { nextMode ->
        state.remitOverrideMode = nextMode
        if (nextMode == null || nextMode == RemittanceIncentiveMode.NONE) {
            state.remitOverrideValueText = ""
            state.remitOverrideCapText = ""
        }
    }
    val overrideValueText = state.remitOverrideValueText
    val onOverrideValueTextChange: (String) -> Unit = { state.remitOverrideValueText = it }
    val overrideCapText = state.remitOverrideCapText
    val onOverrideCapTextChange: (String) -> Unit = { state.remitOverrideCapText = it }
    val incentiveReceivedNow = state.remitIncentiveReceivedNow
    val onIncentiveReceivedNowChange: (Boolean) -> Unit = { state.remitIncentiveReceivedNow = it }
    val transferFeeText = state.remitTransferFeeText
    val onTransferFeeTextChange: (String) -> Unit = { state.remitTransferFeeText = it }
    val crystal = LocalCrystalColors.current
    val isBn = language.isBangla
    val fromAcc = accounts.firstOrNull { it.id == fromAccountId }
    val destAcc = accounts.firstOrNull { it.id == toAccountId }
    val destCurrencyCode = if (isOwnAccount && destAcc != null) {
        destAcc.currencyCode
    } else {
        AppCurrency.fromCode(externalDestCurrencyCode).code
    }
    val destCurrency = AppCurrency.fromCode(destCurrencyCode)
    val srcCurrencyCode = fromAcc?.currencyCode ?: mainCurrencyCode
    val srcLabel = AccountNameResolver.currencyShortLabel(srcCurrencyCode)
    val dstLabel = AccountNameResolver.currencyShortLabel(destCurrencyCode)
    val isCrossCurrency = !srcCurrencyCode.equals(destCurrencyCode, ignoreCase = true)

    var showDestCurrencyPicker by remember { mutableStateOf(false) }

    if (showDestCurrencyPicker) {
        AppCurrencyPickerSheet(
            title = if (isBn) "গন্তব্য মুদ্রা বাছাই করুন" else "Select Destination Currency",
            subtitle = if (isBn) {
                "রেমিট্যান্সের গন্তব্য মুদ্রা (যেমন BDT, INR, PKR, PHP) নির্বাচন করুন"
            } else {
                "Pick the destination currency (e.g. BDT, INR, PKR, PHP)"
            },
            selectedCurrency = destCurrency,
            language = language,
            referenceCurrency = AppCurrency.fromCode(mainCurrencyCode),
            marketSnapshot = marketSnapshot,
            allowClear = false,
            onSelect = { picked ->
                onExternalDestCurrencyCodeChange(picked.code)
                showDestCurrencyPicker = false
            },
            onDismiss = { showDestCurrencyPicker = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("remittance_rules_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(text = strings.fromWalletLabel, style = MaterialTheme.typography.labelLarge)
        WalletSelectionPillGroup(
            accounts = accounts,
            allAccounts = accounts,
            selectedAccountId = fromAccountId,
            language = language,
            testTagPrefix = "tx_from_account",
            onSelectAccount = { acc -> onFromAccountChange(acc.id) }
        )

        // Recipient destination mode: Own Wallet vs Send to Others
        Text(
            text = if (isBn) "প্রাপকের ধরন" else "Remittance Recipient",
            style = MaterialTheme.typography.labelLarge
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = isOwnAccount,
                onClick = { onIsOwnAccountChange(true) },
                label = { Text(if (isBn) "নিজের ওয়ালেট" else "My Own Wallet") },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("remit_dest_own")
            )
            FilterChip(
                selected = !isOwnAccount,
                onClick = { onIsOwnAccountChange(false) },
                label = { Text(if (isBn) "অন্যকে পাঠানো" else "Send to Others") },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("remit_dest_external")
            )
        }

        if (isOwnAccount) {
            Text(text = strings.toWalletLabel, style = MaterialTheme.typography.labelLarge)
            WalletSelectionPillGroup(
                accounts = accounts,
                allAccounts = accounts,
                selectedAccountId = toAccountId,
                language = language,
                testTagPrefix = "tx_to_account",
                onSelectAccount = { acc -> onToAccountChange(acc.id) }
            )
        } else {
            Text(
                text = if (isBn) "গন্তব্য মুদ্রা" else "Destination Currency",
                style = MaterialTheme.typography.labelLarge
            )
            val quickDestCurrencies = remember(destCurrency, mainCurrencyCode) {
                linkedSetOf(
                    AppCurrency.BDT,
                    destCurrency,
                    AppCurrency.fromCode(mainCurrencyCode),
                    AppCurrency.USD
                ).toList()
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                quickDestCurrencies.forEach { cur ->
                    FilterChip(
                        selected = destCurrency == cur,
                        onClick = { onExternalDestCurrencyCodeChange(cur.code) },
                        label = {
                            Text(
                                text = cur.cleanBadgeLabel(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("remit_dest_cur_${cur.code}")
                    )
                }
                OutlinedButton(
                    onClick = { showDestCurrencyPicker = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("remit_dest_currency_picker_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CurrencyExchange,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(if (isBn) "সব মুদ্রা" else "All")
                }
            }
        }

        // Cross-currency Exchange Rate + Separate Transfer Fee
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isCrossCurrency) {
                OutlinedTextField(
                    value = customRateText,
                    onValueChange = { onCustomRateTextChange(sanitizePositiveDecimal(it)) },
                    label = {
                        Text(
                            if (isBn) "রেট (১ $srcLabel = ? $dstLabel)" else "Rate (1 $srcLabel = ? $dstLabel)",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    placeholder = { Text(String.format(Locale.US, "%.2f", marketTransferRate)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.1f)
                        .testTag("transfer_rate_input")
                )
            }
            OutlinedTextField(
                value = transferFeeText,
                onValueChange = { onTransferFeeTextChange(sanitizePositiveDecimal(it)) },
                label = {
                    Text(
                        if (isBn) "ট্রান্সফার ফি ($srcLabel)" else "Transfer Fee ($srcLabel)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                placeholder = { Text("0") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(0.95f)
                    .testTag("remit_fee_input")
            )
        }

        // Remittance Channel selector (legal channels vs informal non-eligible)
        Text(
            text = if (isBn) "রেমিট্যান্স মাধ্যম / চ্যানেল" else "Remittance Channel",
            style = MaterialTheme.typography.labelLarge
        )
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("remit_channel_wrap"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            RemittanceChannel.entries.forEach { ch ->
                val isSelected = channel == ch
                FilterChip(
                    selected = isSelected,
                    onClick = { onChannelChange(ch) },
                    label = { Text(ch.label(language)) },
                    colors = if (!ch.isLegalChannel) {
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = crystal.liabilityRedBg,
                            selectedLabelColor = crystal.liabilityRed
                        )
                    } else {
                        FilterChipDefaults.filterChipColors()
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("remit_channel_${ch.key}")
                )
            }
        }

        // Incentive Mode / Manual Override
        Text(
            text = if (isBn) "প্রণোদনা নিয়ম / ম্যানুয়াল ওভাররাইড" else "Incentive Rule / Manual Override",
            style = MaterialTheme.typography.labelLarge
        )
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("remit_mode_wrap"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterChip(
                selected = overrideMode == null,
                onClick = { onOverrideModeChange(null) },
                label = {
                    Text(
                        if (isBn) {
                            "স্বয়ংক্রিয় (${calculation.destinationCountryCode})"
                        } else {
                            "Auto (${calculation.destinationCountryCode})"
                        }
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("remit_mode_auto")
            )
            RemittanceIncentiveMode.entries.forEach { modeOpt ->
                FilterChip(
                    selected = overrideMode == modeOpt,
                    onClick = { onOverrideModeChange(modeOpt) },
                    label = { Text(modeOpt.label(language)) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("remit_mode_${modeOpt.name}")
                )
            }
        }

        if (overrideMode != null && overrideMode != RemittanceIncentiveMode.NONE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val valLabel = when (overrideMode) {
                    RemittanceIncentiveMode.PERCENTAGE -> if (isBn) "প্রণোদনা (%)" else "Rate (%)"
                    RemittanceIncentiveMode.FIXED_AMOUNT -> if (isBn) "নির্দিষ্ট ($dstLabel)" else "Fixed ($dstLabel)"
                    RemittanceIncentiveMode.REWARD_POINTS -> if (isBn) "রিওয়ার্ড পয়েন্ট" else "Reward Points"
                    RemittanceIncentiveMode.NONE -> ""
                }
                OutlinedTextField(
                    value = overrideValueText,
                    onValueChange = { onOverrideValueTextChange(sanitizePositiveDecimal(it)) },
                    label = { Text(valLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    placeholder = {
                        Text(
                            when (overrideMode) {
                                RemittanceIncentiveMode.PERCENTAGE -> "2.5"
                                RemittanceIncentiveMode.FIXED_AMOUNT -> "500"
                                RemittanceIncentiveMode.REWARD_POINTS -> "100"
                                RemittanceIncentiveMode.NONE -> "0"
                            }
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("remit_override_value_input")
                )
                if (overrideMode == RemittanceIncentiveMode.PERCENTAGE || overrideMode == RemittanceIncentiveMode.FIXED_AMOUNT) {
                    OutlinedTextField(
                        value = overrideCapText,
                        onValueChange = { onOverrideCapTextChange(sanitizePositiveDecimal(it)) },
                        label = {
                            Text(
                                if (isBn) "সর্বোচ্চ সীমা ($dstLabel)" else "Max Cap ($dstLabel)",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        placeholder = { Text(if (isBn) "ঐচ্ছিক" else "Optional") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("remit_override_cap_input")
                    )
                }
            }
        }

        // Toggle: record incentive as income only when eligible & actually received (for own wallet)
        if (isOwnAccount && calculation.isEligible && calculation.computedCashIncentive > 0.0) {
            Surface(
                color = if (incentiveReceivedNow) crystal.assetGreenBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    width = 0.9.dp,
                    color = if (incentiveReceivedNow) crystal.assetGreen.copy(alpha = 0.4f) else crystal.glassBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Checkbox) {
                        onIncentiveReceivedNowChange(!incentiveReceivedNow)
                    }
                    .testTag("remit_record_income_toggle")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(
                        checked = incentiveReceivedNow,
                        onCheckedChange = null
                    )
                    Text(
                        text = if (isBn) {
                            "প্রণোদনা পাওয়া গেছে — আয় > রেমিট্যান্স ও পরিবার > রেমিট্যান্স প্রণোদনা হিসেবে যুক্ত করুন"
                        } else {
                            "Incentive received — record as Income > Remittance & Family > Remittance Incentive"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Live Remittance Preview Card
        Surface(
            color = if (crystal.isDark) Color(0xFF132033) else Color(0xFFF1F8F5),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                width = 1.dp,
                color = if (calculation.isEligible) crystal.assetGreen.copy(alpha = 0.4f) else crystal.glassBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("remit_preview_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBn) "রেমিট্যান্স ও প্রণোদনা প্রিভিউ" else "Remittance & Incentive Preview",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = crystal.mutedText
                    )
                    val ruleBadgeText = when {
                        calculation.isEligible && calculation.appliedMode == RemittanceIncentiveMode.PERCENTAGE -> {
                            val pct = TransferConversionCalculator.formatPercentValue(
                                calculation.appliedRatePercent,
                                includePlusSign = false
                            )
                            "${calculation.destinationCountryCode} • $pct"
                        }
                        calculation.isEligible -> "${calculation.destinationCountryCode} • ${calculation.appliedMode.label(language)}"
                        else -> "${calculation.destinationCountryCode} • 0%"
                    }
                    Surface(
                        color = if (calculation.isEligible) crystal.assetGreenBg else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = ruleBadgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (calculation.isEligible) crystal.assetGreen else crystal.mutedText,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("remit_preview_rule_badge")
                        )
                    }
                }

                PreviewMetricRow(
                    label = if (isBn) "মূল রেমিট্যান্স (ট্রান্সফার)" else "Principal Converted (Transfer)",
                    value = BdtFormatter.formatCurrency(calculation.baseConvertedPrincipal, destCurrencyCode, language),
                    valueTag = "remit_preview_principal"
                )

                if (calculation.transferFeeSourceCurrency > 0.0) {
                    PreviewMetricRow(
                        label = if (isBn) "ট্রান্সফার ফি (আলাদা খরচ)" else "Transfer Fee (Separate Expense)",
                        value = "-${BdtFormatter.formatCurrency(calculation.transferFeeSourceCurrency, srcCurrencyCode, language)}",
                        valueColor = crystal.liabilityRed,
                        valueTag = "remit_preview_fee"
                    )
                }

                if (calculation.isEligible) {
                    when (calculation.appliedMode) {
                        RemittanceIncentiveMode.REWARD_POINTS -> {
                            PreviewMetricRow(
                                label = if (isBn) "অর্জিত রিওয়ার্ড পয়েন্ট" else "Reward Points Earned",
                                value = "${formatCleanNumber(calculation.rewardPointsEarned)} pts",
                                valueColor = MaterialTheme.colorScheme.primary,
                                valueTag = "remit_preview_points"
                            )
                        }
                        RemittanceIncentiveMode.PERCENTAGE, RemittanceIncentiveMode.FIXED_AMOUNT -> {
                            val incLabel = buildString {
                                append(if (isBn) "রেমিট্যান্স প্রণোদনা" else "Remittance Incentive")
                                if (calculation.wasCapped) {
                                    append(if (isBn) " (সীমাবদ্ধ)" else " (Capped)")
                                }
                                if (!isOwnAccount || !calculation.recordIncentiveAsIncome) {
                                    append(if (isBn) " • আয় যুক্ত নয়" else " • Not recorded as income")
                                }
                            }
                            PreviewMetricRow(
                                label = incLabel,
                                value = "+${BdtFormatter.formatCurrency(calculation.computedCashIncentive, destCurrencyCode, language)}",
                                valueColor = if (calculation.effectiveRecordedIncomeIncentive > 0.0 && isOwnAccount) {
                                    crystal.assetGreen
                                } else {
                                    crystal.mutedText
                                },
                                valueTag = "remit_preview_incentive"
                            )
                        }
                        RemittanceIncentiveMode.NONE -> Unit
                    }
                } else {
                    Text(
                        text = RemittanceIncentiveEngine.ineligibilityReasonLabel(
                            reason = calculation.ineligibilityReason,
                            language = language
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = crystal.mutedText,
                        modifier = Modifier.testTag("remit_preview_ineligible_reason")
                    )
                }

                HorizontalDivider(thickness = 0.7.dp, color = crystal.glassBorder)

                val totalDisplayed = if (isOwnAccount) {
                    calculation.totalCreditedToOwnDestWallet
                } else {
                    calculation.baseConvertedPrincipal
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isOwnAccount) {
                            if (isBn) "নিজের ওয়ালেটে মোট জমা" else "Total Credited to Own Wallet"
                        } else {
                            if (isBn) "প্রাপকের আনুমানিক প্রাপ্য" else "Recipient Estimated Principal"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = BdtFormatter.formatCurrency(totalDisplayed, destCurrencyCode, language),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = crystal.assetGreen,
                        modifier = Modifier.testTag("remit_preview_total_credit")
                    )
                }

                Text(
                    text = if (isOwnAccount) {
                        if (isBn) {
                            "মূল টাকা শুধু ট্রান্সফার হিসেবে থাকবে; প্রাপ্ত নগদ প্রণোদনা আলাদাভাবে আয় > রেমিট্যান্স ও পরিবার > রেমিট্যান্স প্রণোদনায় যুক্ত হবে (ডাবল কাউন্টিং নেই)।"
                        } else {
                            "Principal is recorded as a pure Transfer (not income/expense); received cash incentive is logged separately under Income > Remittance & Family > Remittance Incentive (no double counting)."
                        }
                    } else {
                        if (isBn) {
                            "অন্যকে পাঠানো রেমিট্যান্স ট্রান্সফার হিসেবে সংরক্ষিত হবে; ফি আলাদা খরচ হিসেবে কাটা হবে।"
                        } else {
                            "Remittance sent to others follows transfer rules without double counting; transfer fee is recorded as a separate expense."
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = crystal.mutedText
                )
            }
        }
    }
}

@Composable
private fun PreviewMetricRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    valueTag: String? = null
) {
    val crystal = LocalCrystalColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = crystal.mutedText,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = valueColor,
            modifier = if (valueTag != null) Modifier.testTag(valueTag) else Modifier
        )
    }
}

private fun sanitizePositiveDecimal(raw: String): String {
    val sb = StringBuilder()
    var hasDot = false
    for (ch in raw) {
        if (ch.isDigit()) {
            sb.append(ch)
        } else if (ch == '.' && !hasDot) {
            hasDot = true
            sb.append('.')
        }
    }
    return sb.toString().take(12)
}

private fun formatCleanNumber(value: Double): String {
    if (!value.isFinite() || value <= 0.0) return ""
    val whole = value.toLong()
    return if (kotlin.math.abs(value - whole.toDouble()) < 0.005) {
        whole.toString()
    } else {
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
}
