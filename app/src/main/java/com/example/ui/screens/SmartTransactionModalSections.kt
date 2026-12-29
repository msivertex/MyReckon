package com.example.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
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
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.market.MarketSnapshot
import com.example.data.model.AccountBalanceGuard
import com.example.data.model.AccountNameResolver
import com.example.data.model.AccountType
import com.example.data.model.AppCurrency
import com.example.data.model.ExpenseCategory
import com.example.data.model.InvestmentReturnCodec
import com.example.data.model.LoanCategoryCodec
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.ParsedTransferDetail
import com.example.data.model.RemittanceCalculationResult
import com.example.data.model.SubcategoryOption
import com.example.data.model.TransactionNoteCodec
import com.example.data.model.TransactionType
import com.example.data.model.TransferCalculationBreakdown
import com.example.data.model.TransferConversionCalculator
import com.example.data.model.TransferNoteCodec
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.BdtFormatter
import com.example.localization.CustomLabelLocalizationEngine
import com.example.ui.components.CurrencyStyledText
import com.example.ui.components.UnifiedCategoryPickerSection
import com.example.ui.components.WalletSelectionPillGroup
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCrystalColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
internal fun SmartCalculatorKeypad(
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

@Composable
internal fun StandardTransferEntrySection(
    accounts: List<AccountEntity>,
    selectedAccountId: Long,
    toAccountId: Long,
    activeAccount: AccountEntity?,
    destAccount: AccountEntity?,
    isCrossCurrencyTransfer: Boolean,
    marketTransferRate: Double,
    customRateText: String,
    onCustomRateChange: (String) -> Unit,
    autoDefaultAdjPercent: Double,
    parsedAdjustmentPercent: Double,
    adjustmentPercentText: String,
    onAdjustmentPercentChange: (String) -> Unit,
    fixedAdjustmentText: String,
    onFixedAdjustmentChange: (String) -> Unit,
    transferBreakdown: TransferCalculationBreakdown?,
    evaluatedAmount: Double,
    editingTransaction: TransactionEntity?,
    initialParsedTransfer: ParsedTransferDetail?,
    language: AppLanguage,
    strings: AppStrings,
    onSelectFromAccount: (Long) -> Unit,
    onSelectToAccount: (Long) -> Unit,
    onTriggerHaptic: () -> Unit
) {
    val crystal = LocalCrystalColors.current

    Text(text = strings.fromWalletLabel, style = MaterialTheme.typography.labelLarge)
    WalletSelectionPillGroup(
        accounts = accounts,
        allAccounts = accounts,
        selectedAccountId = selectedAccountId,
        language = language,
        testTagPrefix = "tx_from_account",
        onSelectAccount = { acc -> onSelectFromAccount(acc.id) }
    )

    Text(text = strings.toWalletLabel, style = MaterialTheme.typography.labelLarge)
    WalletSelectionPillGroup(
        accounts = accounts,
        allAccounts = accounts,
        selectedAccountId = toAccountId,
        language = language,
        testTagPrefix = "tx_to_account",
        onSelectAccount = { acc -> onSelectToAccount(acc.id) }
    )

    if (isCrossCurrencyTransfer && activeAccount != null && destAccount != null) {
        val srcLabel = AccountNameResolver.currencyShortLabel(activeAccount.currencyCode)
        val dstLabel = AccountNameResolver.currencyShortLabel(destAccount.currencyCode)
        val rateHint = String.format(Locale.US, "%.2f", marketTransferRate)
        OutlinedTextField(
            value = customRateText,
            onValueChange = { input ->
                onCustomRateChange(input.filter { ch -> ch.isDigit() || ch == '.' })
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
                        onTriggerHaptic()
                        onAdjustmentPercentChange(
                            TransferConversionCalculator.formatEditableDecimal(
                                TransferConversionCalculator.BANGLADESH_REMITTANCE_INCENTIVE_PERCENT
                            )
                        )
                    },
                    label = { Text(if (isBn) "+২.৫%" else "+2.5%") },
                    modifier = Modifier.testTag("transfer_percent_chip_bd_2_5")
                )
            }
            val isZeroSelected = kotlin.math.abs(parsedAdjustmentPercent) < 0.001
            FilterChip(
                selected = isZeroSelected,
                onClick = {
                    onTriggerHaptic()
                    onAdjustmentPercentChange("")
                },
                label = { Text(if (isBn) "০%" else "0%") },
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
                    onAdjustmentPercentChange(TransferConversionCalculator.sanitizeSignedDecimalInput(raw, maxLength = 8))
                },
                label = { Text(if (isBn) "সমন্বয় (%)" else "Adjustment (%)") },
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
                    onFixedAdjustmentChange(TransferConversionCalculator.sanitizeSignedDecimalInput(raw, maxLength = 12))
                },
                label = { Text(if (isBn) "নির্দিষ্ট ($dstLabel)" else "Fixed ($dstLabel)") },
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExpenseIncomeEntrySection(
    mode: TransactionType,
    title: String,
    onTitleChange: (String) -> Unit,
    accounts: List<AccountEntity>,
    liquidAccounts: List<AccountEntity>,
    investmentAccounts: List<AccountEntity>,
    selectedAccountId: Long,
    onSelectAccountId: (Long) -> Unit,
    activeAccount: AccountEntity?,
    activeManagedCategories: List<ManagedCategoryItem>,
    selectedManagedCategory: ManagedCategoryItem?,
    isCategoryAutoDetected: Boolean,
    isInvestmentReturnSelected: Boolean,
    selectedSourceInvestmentId: Long,
    onSelectSourceInvestmentId: (Long) -> Unit,
    isEditMode: Boolean,
    enableSubcategories: Boolean,
    selectedSubcategoryId: String?,
    selectedSubcategory: String,
    onSelectManagedCategory: (ManagedCategoryItem) -> Unit,
    onSelectManagedSubcategory: (ManagedCategoryItem, SubcategoryOption) -> Unit,
    onSelectSubcategoryChip: (String, String) -> Unit,
    onSubcategoryTextChange: (String) -> Unit,
    onAddCustomCategory: ((ManagedCategoryItem) -> Unit)?,
    language: AppLanguage,
    strings: AppStrings
) {
    val crystal = LocalCrystalColors.current
    val selectedLoanKind = LoanCategoryCodec.kindForCategoryId(selectedManagedCategory?.id)
    val dynamicTitleLabel = when {
        selectedLoanKind != null -> LoanCategoryCodec.titleFieldLabel(selectedLoanKind, language)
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
        onValueChange = onTitleChange,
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
        onSelectAccount = { acc -> onSelectAccountId(acc.id) }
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
        strings = strings,
        onSelectCategory = onSelectManagedCategory,
        onSelectSubcategory = onSelectManagedSubcategory,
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
                        onClick = { onSelectSourceInvestmentId(invAcc.id) },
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
                text = LoanCategoryCodec.helperNotice(selectedLoanKind, language),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = loanNoticeAccent,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }

    if (enableSubcategories) {
        val subs = selectedManagedCategory?.subcategories.orEmpty().filter { it.isActive }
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
                        CustomLabelLocalizationEngine.matchesAnyLabel(
                            query = selectedSubcategory,
                            en = sub.en,
                            bn = sub.bn,
                            originalLabel = sub.originalLabel,
                            translations = sub.translations
                        )
                    val subAccent = sub.accentColorOr(selectedManagedCategory?.accentColor ?: MaterialTheme.colorScheme.primary)
                    FilterChip(
                        selected = isSubSelected,
                        onClick = { onSelectSubcategoryChip(sub.key, subLabel) },
                        leadingIcon = if (sub.iconKey.isNotBlank()) {
                            {
                                ManagedCategoryIcon(
                                    iconKey = sub.iconKey,
                                    contentDescription = null,
                                    tint = if (isSubSelected) MaterialTheme.colorScheme.primary else subAccent,
                                    size = 15.dp
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = subAccent.copy(alpha = if (crystal.isDark) 0.24f else 0.16f),
                            selectedLabelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        label = { Text(subLabel) },
                        modifier = Modifier.testTag("tx_subcat_${sub.key}")
                    )
                }
            }
        }
        OutlinedTextField(
            value = selectedSubcategory,
            onValueChange = onSubcategoryTextChange,
            label = { Text(strings.subcategoryLabel) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tx_subcategory_input")
        )
    }
}

@Composable
internal fun SmartTransactionDateAndNotesSection(
    mode: TransactionType,
    selectedTimestamp: Long,
    onTimestampChange: (Long) -> Unit,
    referenceId: String,
    onReferenceIdChange: (String) -> Unit,
    note: String,
    onNoteChange: (String) -> Unit,
    dateOnlyFormatter: SimpleDateFormat,
    timeOnlyFormatter: SimpleDateFormat,
    is24Hour: Boolean,
    language: AppLanguage,
    strings: AppStrings
) {
    val context = LocalContext.current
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
                onTimestampChange(
                    ReceiptVoucherMatcher.mergeLocalDatePreservingTime(
                        year = todayCal.get(Calendar.YEAR),
                        monthZeroBased = todayCal.get(Calendar.MONTH),
                        dayOfMonth = todayCal.get(Calendar.DAY_OF_MONTH),
                        existingTimestampMillis = selectedTimestamp
                    )
                )
            },
            label = { Text(strings.todayLabel) },
            modifier = Modifier.testTag("tx_date_today")
        )
        FilterChip(
            selected = isSelectedYesterday,
            onClick = {
                val yCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, -1) }
                onTimestampChange(
                    ReceiptVoucherMatcher.mergeLocalDatePreservingTime(
                        year = yCal.get(Calendar.YEAR),
                        monthZeroBased = yCal.get(Calendar.MONTH),
                        dayOfMonth = yCal.get(Calendar.DAY_OF_MONTH),
                        existingTimestampMillis = selectedTimestamp
                    )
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
                        onTimestampChange(
                            ReceiptVoucherMatcher.mergeLocalDatePreservingTime(
                                year = y,
                                monthZeroBased = m,
                                dayOfMonth = d,
                                existingTimestampMillis = selectedTimestamp
                            )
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
                        onTimestampChange(
                            ReceiptVoucherMatcher.mergeLocalTimePreservingDate(
                                hourOfDay = hr,
                                minute = min,
                                existingTimestampMillis = selectedTimestamp
                            )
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
        onValueChange = onReferenceIdChange,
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
        onValueChange = onNoteChange,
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
}

@Composable
internal fun SmartTransactionSaveFooter(
    mode: TransactionType,
    isEditMode: Boolean,
    isLoanReceivedTransferMode: Boolean,
    isSendRemittanceMode: Boolean,
    isDivisionByZero: Boolean,
    evaluatedAmount: Double,
    expression: String,
    onExpressionResolved: (String) -> Unit,
    currencyMaxDecimals: Int,
    activeAccount: AccountEntity?,
    editingTransaction: TransactionEntity?,
    initialParsedTransfer: ParsedTransferDetail?,
    selectedAccountId: Long,
    toAccountId: Long,
    batch3State: Batch3TransferState,
    defaultCurrencyCode: String,
    remitDestCurrencyCode: String,
    customRateText: String,
    parsedAdjustmentPercent: Double,
    parsedFixedAdjustment: Double,
    selectedManagedCategory: ManagedCategoryItem?,
    selectedCategory: ExpenseCategory,
    selectedSubcategory: String,
    selectedSubcategoryId: String?,
    enableSubcategories: Boolean,
    isInvestmentReturnSelected: Boolean,
    investmentAccounts: List<AccountEntity>,
    selectedSourceInvestmentId: Long,
    title: String,
    preservedRecipient: String,
    referenceId: String,
    preservedFee: String,
    note: String,
    selectedTimestamp: Long,
    language: AppLanguage,
    strings: AppStrings,
    onTriggerHaptic: () -> Unit,
    onCreateLoanInstallmentPlan: ((LoanInstallmentPlanRequest) -> Unit)?,
    onExecuteRemittanceTransfer: ((RemittanceTransferRequest) -> Unit)?,
    onExecuteTransferWithAdjustment: ((Long, Long, Double, String, Long, Double?, Double, Double) -> Unit)?,
    onExecuteTransferWithRate: ((Long, Long, Double, String, Long, Double?) -> Unit)?,
    onExecuteTransfer: (Long, Long, Double, String, Long) -> Unit,
    onSaveExpenseOrIncome: (String, Double, TransactionType, ExpenseCategory, String, Long, String, Long) -> Unit,
    onDismiss: () -> Unit
) {
    val crystal = LocalCrystalColors.current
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

    val isOutgoingMode = (mode == TransactionType.EXPENSE || mode == TransactionType.TRANSFER) &&
        !isLoanReceivedTransferMode
    val requiredOutgoingAmount = if (isSendRemittanceMode) {
        evaluatedAmount + batch3State.parsedRemitFee
    } else {
        evaluatedAmount
    }
    val isInsufficientBalance = isOutgoingMode &&
        AccountBalanceGuard.isInsufficientForDeduction(effectiveAccountForGuard, requiredOutgoingAmount)
    val creditLimitWarningText = if (isOutgoingMode && !isInsufficientBalance && requiredOutgoingAmount > 0.0) {
        AccountBalanceGuard.creditLimitWarningMessage(
            account = effectiveAccountForGuard,
            projectedOutgoingAmount = requiredOutgoingAmount,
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
                text = AccountBalanceGuard.insufficientBalanceMessage(effectiveAccountForGuard, requiredOutgoingAmount, language),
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

    val canSave = when {
        isDivisionByZero || evaluatedAmount <= 0.0 -> false
        isLoanReceivedTransferMode ->
            batch3State.loanPlanLenderName.isNotBlank() && (batch3State.loanPlanDirectToSeller || selectedAccountId > 0L)
        isSendRemittanceMode ->
            selectedAccountId > 0L && !isInsufficientBalance &&
                (!batch3State.remitIsOwnAccount || (toAccountId > 0L && toAccountId != selectedAccountId))
        mode == TransactionType.TRANSFER ->
            selectedAccountId > 0L && !isInsufficientBalance && toAccountId > 0L && toAccountId != selectedAccountId
        else ->
            selectedAccountId > 0L && !isInsufficientBalance
    }

    Button(
        onClick = {
            if (isInsufficientBalance || isDivisionByZero) return@Button
            val resolvedFinalAmount = CalculatorEngine.evaluate(expression)
                ?.takeIf { it > 0.0 && it.isFinite() }
                ?.let { CalculatorEngine.roundToCurrency(it, currencyMaxDecimals) }
                ?: return@Button
            onExpressionResolved(CalculatorEngine.formatResult(resolvedFinalAmount, currencyMaxDecimals))
            onTriggerHaptic()
            val composedUserNote = TransactionNoteCodec.compose(
                recipient = preservedRecipient,
                referenceId = referenceId,
                fee = preservedFee,
                userNote = note,
                language = language
            )
            if (isLoanReceivedTransferMode && onCreateLoanInstallmentPlan != null) {
                val trimmedSub = selectedSubcategory.trim()
                val matchedSubOpt = if (enableSubcategories && trimmedSub.isNotBlank()) {
                    LoanCategoryCodec.resolveSubcategoryOption(
                        category = selectedManagedCategory,
                        rawSub = trimmedSub,
                        taggedSubId = selectedSubcategoryId
                    )
                } else null
                val loanSubKey = matchedSubOpt?.key ?: selectedSubcategoryId ?: "bank_loan"
                val safeTotalPayable = batch3State.loanPlanTotalPayableText.toDoubleOrNull()
                    ?.takeIf { it > 0.0 && it.isFinite() }
                    ?: resolvedFinalAmount
                val safeCount = batch3State.loanPlanCountText.toIntOrNull()?.coerceIn(1, 600) ?: 1
                val safeMonthly = batch3State.loanPlanMonthlyText.toDoubleOrNull()
                    ?.takeIf { it > 0.0 && it.isFinite() }
                    ?: (safeTotalPayable / safeCount.toDouble())
                val resolvedCurrency = if (batch3State.loanPlanDirectToSeller) {
                    AppCurrency.fromCode(batch3State.loanPlanDirectCurrencyCode).code
                } else {
                    activeAccount?.currencyCode ?: defaultCurrencyCode
                }
                onCreateLoanInstallmentPlan(
                    LoanInstallmentPlanRequest(
                        lenderName = batch3State.loanPlanLenderName.trim(),
                        amountReceived = resolvedFinalAmount,
                        totalPayable = safeTotalPayable,
                        monthlyInstallment = safeMonthly,
                        totalInstallments = safeCount,
                        dueDateMillis = batch3State.loanPlanDueDateMillis,
                        receivingWalletId = if (batch3State.loanPlanDirectToSeller) null else selectedAccountId,
                        directToSeller = batch3State.loanPlanDirectToSeller,
                        currencyCode = resolvedCurrency,
                        loanSubcategoryKey = loanSubKey,
                        expenseSubcategoryKey = batch3State.loanPlanExpenseSubKey,
                        userNote = composedUserNote,
                        timestamp = selectedTimestamp
                    )
                )
            } else if (isSendRemittanceMode && onExecuteRemittanceTransfer != null) {
                val trimmedSub = selectedSubcategory.trim()
                val matchedSubOpt = if (enableSubcategories && trimmedSub.isNotBlank()) {
                    LoanCategoryCodec.resolveSubcategoryOption(
                        category = selectedManagedCategory,
                        rawSub = trimmedSub,
                        taggedSubId = selectedSubcategoryId
                    )
                } else null
                val subKey = matchedSubOpt?.key ?: selectedSubcategoryId
                    ?: if (batch3State.remitIsOwnAccount) "own_account" else "send_to_relative"
                val subLabel = matchedSubOpt?.en ?: trimmedSub.ifBlank {
                    if (batch3State.remitIsOwnAccount) "Own Account" else "Send to Relative"
                }
                val parsedCustomRate = customRateText.toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }
                onExecuteRemittanceTransfer(
                    RemittanceTransferRequest(
                        fromAccountId = selectedAccountId,
                        toAccountId = if (batch3State.remitIsOwnAccount) toAccountId else null,
                        principalAmount = resolvedFinalAmount,
                        conversionRate = parsedCustomRate,
                        destCurrencyCode = remitDestCurrencyCode,
                        channel = batch3State.remitChannel,
                        subcategoryKey = subKey,
                        subcategoryLabel = subLabel,
                        transferFeeSourceCurrency = batch3State.parsedRemitFee,
                        incentiveActuallyReceived = batch3State.remitIncentiveReceivedNow,
                        manualOverride = batch3State.buildManualOverride(),
                        note = composedUserNote,
                        timestamp = selectedTimestamp
                    )
                )
            } else if (mode == TransactionType.TRANSFER) {
                val trimmedSub = selectedSubcategory.trim()
                val matchedSubOpt = if (enableSubcategories && trimmedSub.isNotBlank()) {
                    LoanCategoryCodec.resolveSubcategoryOption(
                        category = selectedManagedCategory,
                        rawSub = trimmedSub,
                        taggedSubId = selectedSubcategoryId
                    )
                } else null
                val transferEncodedNote = LoanCategoryCodec.encodeCategoryAndSubcategoryTags(
                    userNote = composedUserNote,
                    categoryId = selectedManagedCategory?.id,
                    subcategoryId = matchedSubOpt?.key
                )
                val parsedCustomRate = customRateText.toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }
                if (onExecuteTransferWithAdjustment != null) {
                    onExecuteTransferWithAdjustment(
                        selectedAccountId,
                        toAccountId,
                        resolvedFinalAmount,
                        transferEncodedNote,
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
                        transferEncodedNote,
                        selectedTimestamp,
                        parsedCustomRate
                    )
                } else {
                    onExecuteTransfer(selectedAccountId, toAccountId, resolvedFinalAmount, transferEncodedNote, selectedTimestamp)
                }
            } else {
                val managedLabel = selectedManagedCategory?.label(language).orEmpty()
                val linkedInvestmentAccount = if (isInvestmentReturnSelected) {
                    investmentAccounts.firstOrNull { it.id == selectedSourceInvestmentId }
                } else null
                val trimmedSub = selectedSubcategory.trim()
                val matchedSubOpt = if (enableSubcategories && trimmedSub.isNotBlank()) {
                    LoanCategoryCodec.resolveSubcategoryOption(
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
                val encodedNote = LoanCategoryCodec.encodeCategoryAndSubcategoryTags(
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
                isLoanReceivedTransferMode -> if (language.isBangla) "ঋণ ও কিস্তি সংরক্ষণ করুন" else "Save Loan / Installment Plan"
                isSendRemittanceMode -> if (language.isBangla) "রেমিট্যান্স সম্পন্ন করুন" else "Send Remittance"
                mode == TransactionType.TRANSFER -> strings.executeTransfer
                else -> strings.saveTransaction
            }
        )
    }
}

@Composable
internal fun SmartAmountCalculatorSection(
    mode: TransactionType,
    expression: String,
    lastResolvedExpression: String,
    keypadVisible: Boolean,
    isDivisionByZero: Boolean,
    evaluatedAmount: Double,
    activeCurrency: AppCurrency,
    activeCurrencyCode: String,
    currencyMaxDecimals: Int,
    activeAccount: AccountEntity?,
    destAccount: AccountEntity?,
    accounts: List<AccountEntity>,
    transferBreakdown: TransferCalculationBreakdown?,
    isCrossCurrencyTransfer: Boolean,
    effectiveTransferRate: Double,
    language: AppLanguage,
    strings: AppStrings,
    onTriggerHaptic: () -> Unit,
    onKeypadVisibleChange: (Boolean) -> Unit,
    onKeypadPress: (String) -> Unit,
    onManualExpressionChange: (String) -> Unit
) {
    val crystal = LocalCrystalColors.current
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
                                onTriggerHaptic()
                                onKeypadVisibleChange(true)
                            }
                        }
                    }
                    .testTag("calc_amount_card")
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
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
                                Text(text = activeCurrency.flag, fontSize = 13.sp)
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
                                    onTriggerHaptic()
                                    onKeypadVisibleChange(false)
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
                    onKeyPress = onKeypadPress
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
                onValueChange = onManualExpressionChange,
                label = { Text(if (language.isBangla) "পরিমাণ" else "Amount") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calc_manual_amount_input")
            )
            Surface(
                onClick = {
                    onTriggerHaptic()
                    onKeypadVisibleChange(true)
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TransferModeEntrySection(
    isLoanReceivedTransferMode: Boolean,
    isSendRemittanceMode: Boolean,
    evaluatedAmount: Double,
    accounts: List<AccountEntity>,
    batch3State: Batch3TransferState,
    selectedAccountId: Long,
    toAccountId: Long,
    activeAccount: AccountEntity?,
    destAccount: AccountEntity?,
    isCrossCurrencyTransfer: Boolean,
    marketTransferRate: Double,
    customRateText: String,
    onCustomRateChange: (String) -> Unit,
    autoDefaultAdjPercent: Double,
    parsedAdjustmentPercent: Double,
    adjustmentPercentText: String,
    onAdjustmentPercentChange: (String) -> Unit,
    fixedAdjustmentText: String,
    onFixedAdjustmentChange: (String) -> Unit,
    transferBreakdown: TransferCalculationBreakdown?,
    editingTransaction: TransactionEntity?,
    initialParsedTransfer: ParsedTransferDetail?,
    expenseLoanSubcategories: List<SubcategoryOption>,
    remitMarketRate: Double,
    remittanceCalculation: RemittanceCalculationResult,
    activeManagedCategories: List<ManagedCategoryItem>,
    selectedManagedCategory: ManagedCategoryItem?,
    enableSubcategories: Boolean,
    selectedSubcategoryId: String?,
    selectedSubcategory: String,
    language: AppLanguage,
    strings: AppStrings,
    marketSnapshot: MarketSnapshot,
    defaultCurrencyCode: String,
    onSelectFromAccount: (Long) -> Unit,
    onSelectToAccount: (Long) -> Unit,
    onSelectTransferCategory: (ManagedCategoryItem) -> Unit,
    onSelectTransferSubcategory: (ManagedCategoryItem, SubcategoryOption) -> Unit,
    onSelectSubcategoryChip: (String, String) -> Unit,
    onAddCustomCategory: ((ManagedCategoryItem) -> Unit)?,
    onTriggerHaptic: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    if (isLoanReceivedTransferMode) {
        LoanReceivedPlanEntrySection(
            amountReceived = evaluatedAmount,
            accounts = accounts,
            state = batch3State,
            receivingWalletId = selectedAccountId,
            onReceivingWalletChange = onSelectFromAccount,
            expenseLoanSubcategories = expenseLoanSubcategories,
            language = language,
            strings = strings,
            marketSnapshot = marketSnapshot,
            mainCurrencyCode = defaultCurrencyCode
        )
    } else if (isSendRemittanceMode) {
        SendRemittanceRulesSection(
            principalAmount = evaluatedAmount,
            accounts = accounts,
            state = batch3State,
            fromAccountId = selectedAccountId,
            onFromAccountChange = onSelectFromAccount,
            toAccountId = toAccountId,
            onToAccountChange = onSelectToAccount,
            customRateText = customRateText,
            onCustomRateTextChange = onCustomRateChange,
            marketTransferRate = remitMarketRate,
            calculation = remittanceCalculation,
            language = language,
            strings = strings,
            marketSnapshot = marketSnapshot,
            mainCurrencyCode = defaultCurrencyCode
        )
    } else {
        StandardTransferEntrySection(
            accounts = accounts,
            selectedAccountId = selectedAccountId,
            toAccountId = toAccountId,
            activeAccount = activeAccount,
            destAccount = destAccount,
            isCrossCurrencyTransfer = isCrossCurrencyTransfer,
            marketTransferRate = marketTransferRate,
            customRateText = customRateText,
            onCustomRateChange = onCustomRateChange,
            autoDefaultAdjPercent = autoDefaultAdjPercent,
            parsedAdjustmentPercent = parsedAdjustmentPercent,
            adjustmentPercentText = adjustmentPercentText,
            onAdjustmentPercentChange = onAdjustmentPercentChange,
            fixedAdjustmentText = fixedAdjustmentText,
            onFixedAdjustmentChange = onFixedAdjustmentChange,
            transferBreakdown = transferBreakdown,
            evaluatedAmount = evaluatedAmount,
            editingTransaction = editingTransaction,
            initialParsedTransfer = initialParsedTransfer,
            language = language,
            strings = strings,
            onSelectFromAccount = onSelectFromAccount,
            onSelectToAccount = onSelectToAccount,
            onTriggerHaptic = onTriggerHaptic
        )
    }

    UnifiedCategoryPickerSection(
        transactionType = TransactionType.TRANSFER,
        categories = activeManagedCategories,
        selectedCategoryId = selectedManagedCategory?.id.orEmpty(),
        language = language,
        label = strings.categoryLabel,
        testTagPrefix = "smart_tx",
        strings = strings,
        onSelectCategory = onSelectTransferCategory,
        onSelectSubcategory = onSelectTransferSubcategory,
        onAddCustomCategory = onAddCustomCategory
    )

    if (enableSubcategories) {
        val activeTransferSubs = selectedManagedCategory?.subcategories.orEmpty().filter { it.isActive }
        if (activeTransferSubs.isNotEmpty()) {
            Text(text = strings.subcategoryLabel, style = MaterialTheme.typography.labelLarge)
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_subcategory_chips_wrap"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                activeTransferSubs.forEach { sub ->
                    val subLabel = sub.label(language)
                    val isSubSelected = selectedSubcategoryId.equals(sub.key, ignoreCase = true) ||
                        selectedSubcategory.equals(sub.key, ignoreCase = true) ||
                        selectedSubcategory.equals(subLabel, ignoreCase = true) ||
                        CustomLabelLocalizationEngine.matchesAnyLabel(
                            query = selectedSubcategory,
                            en = sub.en,
                            bn = sub.bn,
                            originalLabel = sub.originalLabel,
                            translations = sub.translations
                        )
                    val subAccent = sub.accentColorOr(selectedManagedCategory?.accentColor ?: MaterialTheme.colorScheme.primary)
                    FilterChip(
                        selected = isSubSelected,
                        onClick = { onSelectSubcategoryChip(sub.key, subLabel) },
                        leadingIcon = if (sub.iconKey.isNotBlank()) {
                            {
                                ManagedCategoryIcon(
                                    iconKey = sub.iconKey,
                                    contentDescription = null,
                                    tint = if (isSubSelected) MaterialTheme.colorScheme.primary else subAccent,
                                    size = 15.dp
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = subAccent.copy(alpha = if (crystal.isDark) 0.24f else 0.16f),
                            selectedLabelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        label = { Text(subLabel) },
                        modifier = Modifier.testTag("tx_subcat_${sub.key}")
                    )
                }
            }
        }
    }
}
