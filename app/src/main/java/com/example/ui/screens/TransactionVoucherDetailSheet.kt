package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.BiometricCapabilityInfo
import com.example.core.HapticStyle
import com.example.core.LocalAppHaptics
import com.example.data.export.MonthlyReportExporter
import com.example.data.export.QrCodeBitmapGenerator
import com.example.data.export.ReportLocalizedStrings
import com.example.data.local.AccountEntity
import com.example.data.local.LoanEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import com.example.data.market.MarketSnapshot
import com.example.data.model.AccountNameResolver
import com.example.data.model.InvestmentReturnCodec
import com.example.data.model.LoanCategoryCodec
import com.example.data.model.LoanCategoryKind
import com.example.data.model.LoanType
import com.example.data.model.TransactionNoteCodec
import com.example.data.model.TransactionType
import com.example.data.model.TransferNoteCodec
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.BdtFormatter
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.CurrencyStyledText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCrystalColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionVoucherDetailSheet(
    tx: TransactionEntity,
    accountsById: Map<Long, AccountEntity>,
    language: AppLanguage,
    strings: AppStrings,
    marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference(),
    prefs: UserPrefs = UserPrefs(),
    loans: List<LoanEntity> = emptyList(),
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    biometricCapabilityOverride: BiometricCapabilityInfo? = null,
    biometricAuthenticatorOverride: ((BiometricPromptRequest) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val crystal = LocalCrystalColors.current
    val haptics = LocalAppHaptics.current
    val isBn = language.isBangla
    var pendingProtectedAction by remember { mutableStateOf<ProtectedTransactionAction?>(null) }
    val reportCopy = ReportLocalizedStrings.forLanguage(language)
    val context = androidx.compose.ui.platform.LocalContext.current
    val activeTz = java.util.TimeZone.getDefault()
    val is24Hour = android.text.format.DateFormat.is24HourFormat(context)
    val dateStr = remember(tx.timestamp, activeTz.id, language, is24Hour) {
        val pattern = if (is24Hour) "dd MMM yyyy, HH:mm" else "dd MMM yyyy, hh:mm a"
        SimpleDateFormat(pattern, Locale.forLanguageTag(language.localeTag)).apply {
            timeZone = activeTz
        }.format(Date(tx.timestamp))
    }

    val isTransfer = tx.type == TransactionType.TRANSFER
    val transferEndpoints = remember(tx, accountsById, language, prefs.userName) {
        if (isTransfer) {
            AccountNameResolver.resolveTransferEndpoints(
                tx = tx,
                accountsById = accountsById,
                language = language,
                profileUserName = prefs.userName
            )
        } else null
    }
    val parsedTransfer = remember(tx, accountsById, marketSnapshot) {
        if (isTransfer) TransferNoteCodec.parse(tx, tx.toAccountId?.let { accountsById[it] }, marketSnapshot) else null
    }
    val resolvedWallet = remember(tx, accountsById, language, prefs.userName) {
        AccountNameResolver.resolveTransactionWalletDisplay(
            tx = tx,
            accountsById = accountsById,
            language = language,
            profileUserName = prefs.userName
        )
    }
    val resolvedCategory = remember(tx, prefs, language, loans) {
        LoanCategoryCodec.resolveDisplayCategory(
            tx = tx,
            prefs = prefs,
            language = language,
            loans = loans
        )
    }
    val loanKind = resolvedCategory.loanKind
    val linkedLoan = remember(tx, loanKind, loans) {
        LoanCategoryCodec.findLinkedLoan(
            tx = tx,
            loanKind = loanKind,
            loans = loans
        )
    }
    val invReturnRef = remember(tx.note) {
        InvestmentReturnCodec.parseRef(tx.note)
    }
    val cleanNote = remember(tx.note, isTransfer) {
        if (isTransfer) TransferNoteCodec.stripEncodedSegment(tx.note)
        else LoanCategoryCodec.stripAllMetadataTags(tx.note)
    }
    val parsedNoteParts = remember(cleanNote) {
        TransactionNoteCodec.parse(cleanNote)
    }
    val voucherQrPayload = remember(tx, resolvedWallet, language, resolvedCategory.combinedLabel) {
        MonthlyReportExporter.buildTransactionVoucherQrPayload(
            tx = tx,
            walletLabel = resolvedWallet,
            language = language,
            resolvedCategoryLabel = resolvedCategory.combinedLabel
        )
    }
    val voucherQrBitmap = remember(voucherQrPayload) {
        QrCodeBitmapGenerator.generateQrBitmap(
            content = voucherQrPayload,
            sizePx = 280
        ).asImageBitmap()
    }

    val headerTitle = when {
        isTransfer && isBn -> "ট্রান্সফার ভাউচার"
        isTransfer -> "${reportCopy.transferShortLabel} • ${reportCopy.brandTitle}"
        isBn -> "লেনদেনের বিবরণ"
        else -> reportCopy.dailyReportTitle
    }

    val primaryAmount = BdtFormatter.formatCurrency(tx.amount, tx.currencyCode, language)
    val signedAmount = when (tx.type) {
        TransactionType.INCOME -> "+$primaryAmount"
        TransactionType.EXPENSE -> "-$primaryAmount"
        TransactionType.TRANSFER -> primaryAmount
    }
    val accentColor = when (tx.type) {
        TransactionType.INCOME -> crystal.assetGreen
        TransactionType.EXPENSE -> crystal.liabilityRed
        TransactionType.TRANSFER -> MaterialTheme.colorScheme.primary
    }
    val flowLabel = remember(tx.type, loanKind, language) {
        LoanCategoryCodec.flowClassificationLabel(tx.type, loanKind, language)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (crystal.isDark) Color(0xFF101726) else Color(0xFFFBFDFF),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 4.dp)
                .testTag("activity_voucher_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val managedCat = resolvedCategory.managedCategory
                    if (isTransfer) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(accentColor.copy(alpha = if (crystal.isDark) 0.22f else 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = headerTitle,
                                tint = accentColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    } else if (managedCat != null) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(managedCat.accentColor.copy(alpha = if (crystal.isDark) 0.22f else 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            ManagedCategoryIcon(
                                iconKey = managedCat.iconKey,
                                contentDescription = resolvedCategory.categoryLabel,
                                tint = managedCat.accentColor,
                                size = 22.dp
                            )
                        }
                    } else {
                        CategoryIconBadge(category = tx.category)
                    }
                    Column {
                        Text(
                            text = headerTitle,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = dateStr,
                            style = MaterialTheme.typography.bodySmall,
                            color = crystal.mutedText
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("voucher_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = strings.close,
                        tint = crystal.mutedText
                    )
                }
            }

            // Hero Amount Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (crystal.isDark) Color(0xFF162134) else Color(0xFFF2F7FE),
                border = BorderStroke(1.dp, accentColor.copy(alpha = if (crystal.isDark) 0.36f else 0.24f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = flowLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (loanKind != null) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (loanKind != null) {
                                resolvedCategory.managedCategory?.accentColor ?: crystal.mutedText
                            } else {
                                crystal.mutedText
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voucher_flow_classification")
                        )
                        Surface(
                            shape = CircleShape,
                            color = accentColor.copy(alpha = if (crystal.isDark) 0.22f else 0.12f)
                        ) {
                            Text(
                                text = AccountNameResolver.currencyShortLabel(tx.currencyCode),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }

                    CurrencyStyledText(
                        text = signedAmount,
                        language = language,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accentColor,
                        enforceLtrPairOrder = true,
                        modifier = Modifier.testTag("voucher_primary_amount")
                    )

                    if (parsedTransfer != null && (parsedTransfer.isCrossCurrency || parsedTransfer.hasAdjustment)) {
                        val approxPrefix = if (parsedTransfer.isRecordedRate) "" else "≈ "
                        val receivedStr = BdtFormatter.formatCurrency(
                            parsedTransfer.receivedAmount,
                            parsedTransfer.destCurrencyCode,
                            language
                        )
                        val srcCurLabel = AccountNameResolver.currencyShortLabel(parsedTransfer.sourceCurrencyCode)
                        val rateStr = BdtFormatter.formatCurrency(
                            parsedTransfer.exchangeRate,
                            parsedTransfer.destCurrencyCode,
                            language
                        )
                        val oneDigit = if (isBn) "১" else "1"
                        HorizontalDivider(thickness = 0.7.dp, color = crystal.glassBorder)
                        if (parsedTransfer.hasAdjustment && parsedTransfer.isCrossCurrency) {
                            val baseStr = BdtFormatter.formatCurrency(
                                parsedTransfer.baseConvertedAmount,
                                parsedTransfer.destCurrencyCode,
                                language
                            )
                            Text(
                                text = if (isBn) {
                                    "মূল রূপান্তর: $baseStr"
                                } else {
                                    "Base Converted: $baseStr"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = crystal.mutedText,
                                modifier = Modifier.testTag("voucher_base_converted_amount")
                            )
                        }
                        if (parsedTransfer.hasAdjustment) {
                            val adjBadge = TransferNoteCodec.formatAdjustmentBadge(
                                adjustmentPercent = parsedTransfer.adjustmentPercent,
                                fixedAdjustmentAmount = parsedTransfer.fixedAdjustmentAmount,
                                destCurrencyCode = parsedTransfer.destCurrencyCode,
                                language = language
                            )
                            val netAdjAmount = parsedTransfer.percentAdjustmentAmount + parsedTransfer.fixedAdjustmentAmount
                            val netAdjSign = if (netAdjAmount >= 0.0) "+" else "-"
                            val netAdjStr = BdtFormatter.formatCurrency(
                                kotlin.math.abs(netAdjAmount),
                                parsedTransfer.destCurrencyCode,
                                language
                            )
                            Text(
                                text = if (isBn) {
                                    "সমন্বয় ($adjBadge): $netAdjSign$netAdjStr"
                                } else {
                                    "Adjustment ($adjBadge): $netAdjSign$netAdjStr"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = if (netAdjAmount >= 0.0) crystal.assetGreen else crystal.liabilityRed,
                                modifier = Modifier.testTag("voucher_adjustment_amount")
                            )
                        }
                        Text(
                            text = if (isBn) {
                                "চূড়ান্ত প্রাপ্ত পরিমাণ: $approxPrefix$receivedStr"
                            } else {
                                "Final Received Amount: $approxPrefix$receivedStr"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = crystal.assetGreen,
                            modifier = Modifier.testTag("voucher_received_amount")
                        )
                        if (parsedTransfer.isCrossCurrency) {
                            Text(
                                text = if (isBn) {
                                    "এক্সচেঞ্জ রেট: $oneDigit $srcCurLabel = $rateStr"
                                } else {
                                    "Exchange Rate: $oneDigit $srcCurLabel = $rateStr"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = crystal.mutedText,
                                modifier = Modifier.testTag("voucher_exchange_rate")
                            )
                        }
                    }
                }
            }

            // Details Breakdown Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (crystal.isDark) Color.White.copy(alpha = 0.04f) else Color.White,
                border = BorderStroke(1.dp, crystal.glassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isTransfer && transferEndpoints != null) {
                        VoucherDetailRow(
                            label = if (isBn) "প্রেরক ওয়ালেট (From)" else "From Wallet",
                            value = transferEndpoints.first,
                            testTagName = "voucher_from_wallet"
                        )
                        HorizontalDivider(thickness = 0.6.dp, color = crystal.glassBorder)
                        VoucherDetailRow(
                            label = if (isBn) "প্রাপক ওয়ালেট (To)" else "To Wallet",
                            value = transferEndpoints.second,
                            testTagName = "voucher_to_wallet"
                        )
                    } else {
                        val localizedTitle = if (tx.title.isNotBlank()) {
                            com.example.localization.CustomLabelLocalizationEngine.resolveRawText(tx.title, language)
                        } else {
                            resolvedCategory.categoryLabel
                        }
                        VoucherDetailRow(
                            label = LoanCategoryCodec.detailTitleLabel(loanKind, language),
                            value = localizedTitle,
                            testTagName = "voucher_title_value"
                        )
                        HorizontalDivider(thickness = 0.6.dp, color = crystal.glassBorder)
                        VoucherDetailRow(
                            label = if (isBn) "ওয়ালেট / অ্যাকাউন্ট" else "Wallet / Account",
                            value = resolvedWallet,
                            testTagName = "voucher_wallet_name"
                        )
                        HorizontalDivider(thickness = 0.6.dp, color = crystal.glassBorder)
                        VoucherDetailRow(
                            label = strings.categoryLabel,
                            value = resolvedCategory.combinedLabel,
                            testTagName = "voucher_category_value"
                        )
                        if (linkedLoan != null || loanKind != null) {
                            HorizontalDivider(thickness = 0.6.dp, color = crystal.glassBorder)
                            VoucherDuesStatusRow(
                                loanKind = loanKind,
                                linkedLoan = linkedLoan,
                                language = language
                            )
                        }
                        if (invReturnRef != null && invReturnRef.ventureName.isNotBlank()) {
                            HorizontalDivider(thickness = 0.6.dp, color = crystal.glassBorder)
                            val linkedVentureAcc = accountsById[invReturnRef.accountId]
                            val localizedVentureName = if (linkedVentureAcc != null) {
                                AccountNameResolver.resolveWalletDisplayLabel(
                                    account = linkedVentureAcc,
                                    allAccounts = accountsById.values.toList(),
                                    language = language,
                                    profileUserName = prefs.userName
                                )
                            } else {
                                com.example.localization.CustomLabelLocalizationEngine
                                    .resolveRawText(invReturnRef.ventureName, language)
                            }
                            VoucherDetailRow(
                                label = if (isBn) "ব্যবসা / বিনিয়োগ উৎস" else "Business / Investment Source",
                                value = localizedVentureName,
                                testTagName = "voucher_investment_source"
                            )
                        }
                    }

                    // 1. Recipient / Destination Account or MFS ALWAYS FIRST
                    if (parsedNoteParts.recipient.isNotBlank()) {
                        HorizontalDivider(thickness = 0.6.dp, color = crystal.glassBorder)
                        VoucherDetailRow(
                            label = if (isBn) "প্রাপক / গন্তব্য অ্যাকাউন্ট" else "Recipient / Destination",
                            value = parsedNoteParts.recipient,
                            testTagName = "voucher_recipient_value",
                            rowTestTagName = "voucher_recipient_row"
                        )
                    }

                    // 2. Reference / TrxID ALWAYS AFTER Recipient / Destination
                    if (parsedNoteParts.referenceId.isNotBlank()) {
                        HorizontalDivider(thickness = 0.6.dp, color = crystal.glassBorder)
                        VoucherDetailRow(
                            label = if (isBn) "রেফারেন্স / TrxID" else "Reference / TrxID",
                            value = parsedNoteParts.referenceId,
                            testTagName = "voucher_reference_value",
                            rowTestTagName = "voucher_reference_row",
                            useMonospace = true
                        )
                    }

                    // 3. Optional Fee / Charge (if recorded)
                    if (parsedNoteParts.fee.isNotBlank()) {
                        HorizontalDivider(thickness = 0.6.dp, color = crystal.glassBorder)
                        VoucherDetailRow(
                            label = if (isBn) "ফি / চার্জ" else "Fee / Charge",
                            value = parsedNoteParts.fee,
                            testTagName = "voucher_fee_value",
                            useMonospace = true
                        )
                    }

                    // 4. Written Note / Purpose integrated cleanly within the same card
                    if (parsedNoteParts.userNote.isNotBlank()) {
                        HorizontalDivider(thickness = 0.6.dp, color = crystal.glassBorder)
                        VoucherDetailRow(
                            label = if (isBn) "বিবরণ / উদ্দেশ্য / নোট" else "Description / Purpose / Note",
                            value = parsedNoteParts.userNote,
                            testTagName = "voucher_note_value",
                            rowTestTagName = "voucher_note_row"
                        )
                    }
                }
            }

            // Language-Aware Scannable Verification QR Code Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (crystal.isDark) Color(0xFF152033) else Color.White,
                border = BorderStroke(1.dp, accentColor.copy(alpha = if (crystal.isDark) 0.34f else 0.22f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voucher_qr_code")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.size(76.dp)
                    ) {
                        Image(
                            bitmap = voucherQrBitmap,
                            contentDescription = reportCopy.voucherQrTitle,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(76.dp)
                                .padding(4.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = reportCopy.voucherQrTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = reportCopy.voucherQrSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = crystal.mutedText
                        )
                        Surface(
                            shape = CircleShape,
                            color = accentColor.copy(alpha = if (crystal.isDark) 0.22f else 0.12f)
                        ) {
                            Text(
                                text = "${reportCopy.brandTitle} • ${language.nativeName}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp
                                ),
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            if (onEdit != null || onDelete != null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onEdit != null) {
                        OutlinedButton(
                            onClick = {
                                haptics.trigger(HapticStyle.LIGHT_TAP)
                                pendingProtectedAction = ProtectedTransactionAction.EDIT
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("voucher_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = if (isBn) "লেনদেন এডিট করুন" else "Edit Transaction",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (onDelete != null) {
                        OutlinedButton(
                            onClick = {
                                haptics.trigger(HapticStyle.LIGHT_TAP)
                                pendingProtectedAction = ProtectedTransactionAction.DELETE
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, crystal.liabilityRed.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("voucher_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                tint = crystal.liabilityRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = if (isBn) "লেনদেন মুছুন" else "Delete Transaction",
                                color = crystal.liabilityRed,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }

    pendingProtectedAction?.let { protectedAction ->
        TransactionActionSecurityDialog(
            action = protectedAction,
            txSummaryTitle = if (tx.title.isNotBlank()) {
                com.example.localization.CustomLabelLocalizationEngine.resolveRawText(tx.title, language)
            } else {
                resolvedCategory.categoryLabel
            },
            txFormattedAmount = signedAmount,
            prefs = prefs,
            language = language,
            strings = strings,
            biometricCapabilityOverride = biometricCapabilityOverride,
            biometricAuthenticatorOverride = biometricAuthenticatorOverride,
            onConfirmed = {
                pendingProtectedAction = null
                when (protectedAction) {
                    ProtectedTransactionAction.EDIT -> onEdit?.invoke()
                    ProtectedTransactionAction.DELETE -> onDelete?.invoke()
                }
                onDismiss()
            },
            onDismiss = {
                pendingProtectedAction = null
            }
        )
    }
}

@Composable
private fun VoucherDuesStatusRow(
    loanKind: LoanCategoryKind?,
    linkedLoan: LoanEntity?,
    language: AppLanguage
) {
    val crystal = LocalCrystalColors.current
    val isBn = language.isBangla
    val amberTint = Color(0xFFD97706)
    val tealTint = Color(0xFF0D9488)

    val statusText: String
    val badgeText: String
    val badgeColor: Color

    if (linkedLoan != null) {
        val typeLabel = when (linkedLoan.loanType) {
            LoanType.OWED_TO_ME -> if (isBn) "পাওনা" else "Receivable"
            LoanType.I_OWE -> if (isBn) "দেনা" else "Payable"
        }
        when {
            linkedLoan.isSettled -> {
                badgeText = if (isBn) "পরিশোধিত" else "Settled"
                badgeColor = crystal.assetGreen
                val totalStr = BdtFormatter.formatCurrency(linkedLoan.totalAmount, linkedLoan.currencyCode, language)
                statusText = if (isBn) "$typeLabel • পরিশোধিত ($totalStr)" else "$typeLabel • Settled ($totalStr)"
            }
            linkedLoan.paidAmount > 0.001 -> {
                badgeText = if (isBn) "আংশিক পরিশোধিত" else "Partially Settled"
                badgeColor = amberTint
                val remainingStr = BdtFormatter.formatCurrency(linkedLoan.remainingAmount, linkedLoan.currencyCode, language)
                statusText = if (isBn) "$typeLabel • বকেয়া $remainingStr" else "$typeLabel • Remaining $remainingStr"
            }
            else -> {
                badgeText = if (isBn) "বকেয়া" else "Open Due"
                badgeColor = amberTint
                val remainingStr = BdtFormatter.formatCurrency(linkedLoan.remainingAmount, linkedLoan.currencyCode, language)
                statusText = if (isBn) "$typeLabel • বকেয়া ($remainingStr)" else "$typeLabel • Open ($remainingStr)"
            }
        }
    } else {
        when (loanKind) {
            LoanCategoryKind.GIVE_LOAN -> {
                badgeText = if (isBn) "বকেয়া" else "Open Due"
                badgeColor = amberTint
                statusText = if (isBn) "পাওনা • দেনা-পাওনায় যুক্ত" else "Receivable • Tracked in Dues"
            }
            LoanCategoryKind.TAKE_LOAN -> {
                badgeText = if (isBn) "বকেয়া" else "Open Due"
                badgeColor = amberTint
                statusText = if (isBn) "দেনা • দেনা-পাওনায় যুক্ত" else "Payable • Tracked in Dues"
            }
            LoanCategoryKind.LOAN_RECEIVED, LoanCategoryKind.LOAN_REPAID -> {
                badgeText = if (isBn) "ম্যানুয়াল সমন্বয়" else "Manual Settlement"
                badgeColor = tealTint
                statusText = if (isBn) {
                    "ওয়ালেট আপডেট হয়েছে • দেনা-পাওনা ম্যানুয়ালি সমন্বয়যোগ্য"
                } else {
                    "Wallet updated • Settle Dues manually"
                }
            }
            null -> return
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .testTag("voucher_dues_status"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = if (isBn) "দেনা-পাওনা স্ট্যাটাস" else "Dues Status",
            style = MaterialTheme.typography.labelSmall,
            color = crystal.mutedText
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.size(8.dp))
            Surface(
                shape = CircleShape,
                color = badgeColor.copy(alpha = if (crystal.isDark) 0.22f else 0.13f)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun VoucherDetailRow(
    label: String,
    value: String,
    testTagName: String? = null,
    rowTestTagName: String? = null,
    useMonospace: Boolean = false
) {
    val crystal = LocalCrystalColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (rowTestTagName != null) Modifier.testTag(rowTestTagName) else Modifier),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = crystal.mutedText
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFamily = if (useMonospace) JetBrainsMonoFamily else MaterialTheme.typography.bodyMedium.fontFamily
            ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = if (testTagName != null) Modifier.testTag(testTagName) else Modifier
        )
    }
}
