package com.example.data.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.os.Build
import android.util.Log
import com.example.data.model.AppCurrency
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.ExpenseCategory
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.ReceiptDocumentKind
import com.example.data.model.ReceiptScanResult
import com.example.data.model.ReceiptTransferFlow
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "LocalReceiptParser"

/**
 * On-device ML Kit OCR + deterministic receipt/voucher text parser.
 * Focuses primarily on extracting the **Total Amount** and **Currency** (KWD/KD, BDT/৳, SAR,
 * EUR, AED, QAR, MYR, GBP, USD, INR), plus merchant name, direction (Money In vs Money Out),
 * wallet/bank provider, fee, TrxID, and date — ensuring Receipt Scan works reliably even when
 * cloud AI is unavailable or blocked.
 */
object LocalReceiptTextParser {

    private val totalLineKeywords = listOf(
        "grand total", "net total", "net payable", "total payable", "total paid", "amount paid",
        "total amount", "net amount", "amount due", "total due", "final total", "payable amount",
        "total", "amount", "paid", "payable", "sale", "sum", "সর্বমোট", "মোট প্রদেয়", "মোট টাকা", "মোট"
    )

    private val subtotalOrNonFinalAmountKeywords = listOf(
        "sub total", "subtotal", "sub-total", "item total", "items total", "merchandise total",
        "change", "change due", "cash tendered", "tendered", "cash given", "discount", "you saved",
        "saving", "savings", "rounding", "round off", "unit price", "rate", "সাবটোটাল", "ফেরত"
    )

    private val feeLineKeywords = listOf(
        "fee", "charge", "service charge", "vat", "tax", "commission", "delivery charge", "ফি", "চার্জ"
    )

    private val payoutOrDestinationAmountKeywords = listOf(
        "receive amount", "receiving amount", "payout amount", "pay out amount", "payout",
        "beneficiary receives", "recipient receives", "recipient gets", "destination amount",
        "converted amount", "foreign amount", "local amount", "credit amount", "প্রাপক পাবেন"
    )

    private val ignoredAmountLineKeywords = listOf(
        "balance", "avail", "available", "remaining", "limit", "trx", "ref", "auth",
        "account", "a/c", "card", "phone", "mobile", "tel", "invoice", "receipt", "order",
        "qty", "date", "time", "table", "guest", "exchange rate", "fx rate",
        "bkash number", "nagad number", "rocket number", "upay number", "mfs number",
        "wallet number", "account number", "account no", "reference no", "ref no",
        "ব্যালেন্স", "নম্বর"
    )

    /**
     * Runs on-device ML Kit Text Recognition on [bitmap] and parses the recognized text.
     * Reconstructs visual rows for 2-column digital receipts and retries with an upscaled
     * copy if small text fails on the first pass.
     */
    suspend fun scanBitmapLocally(
        bitmap: Bitmap,
        defaultCurrencyCode: String = "BDT",
        managedCategories: List<ManagedCategoryItem> = BuiltInCategoriesCatalog.all,
        language: AppLanguage = AppLanguage.BN
    ): ReceiptScanResult? {
        val safeBitmap = ensureSoftwareOpaqueBitmap(bitmap)
        val rawText = recognizeTextOnDevice(safeBitmap)
        val firstPass = rawText?.takeIf { it.isNotBlank() }?.let {
            parseRawReceiptText(
                rawText = it,
                defaultCurrencyCode = defaultCurrencyCode,
                managedCategories = managedCategories,
                language = language
            )
        }
        if (firstPass != null && firstPass.amountBdt > 0.0) {
            return firstPass
        }

        // Retry with gentle upscale for small/low-res digital receipts (< 1000px wide)
        val minSide = minOf(safeBitmap.width, safeBitmap.height)
        if (minSide in 120..950) {
            val scale = (1200f / minSide.toFloat()).coerceAtMost(2.0f)
            val upscaled = Bitmap.createScaledBitmap(
                safeBitmap,
                (safeBitmap.width * scale).roundToInt().coerceAtLeast(1),
                (safeBitmap.height * scale).roundToInt().coerceAtLeast(1),
                true
            )
            val retryText = recognizeTextOnDevice(upscaled)
            if (!retryText.isNullOrBlank()) {
                return parseRawReceiptText(
                    rawText = retryText,
                    defaultCurrencyCode = defaultCurrencyCode,
                    managedCategories = managedCategories,
                    language = language
                )
            }
        }
        return firstPass
    }

    private fun ensureSoftwareOpaqueBitmap(bitmap: Bitmap): Bitmap {
        val software = if ((Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) ||
            bitmap.config != Bitmap.Config.ARGB_8888
        ) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bitmap
        }
        return if (software.hasAlpha()) {
            val out = Bitmap.createBitmap(software.width, software.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawColor(AndroidColor.WHITE)
            canvas.drawBitmap(software, 0f, 0f, null)
            out
        } else {
            software
        }
    }

    private suspend fun recognizeTextOnDevice(bitmap: Bitmap): String? =
        suspendCancellableCoroutine { cont ->
            try {
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                val inputImage = InputImage.fromBitmap(bitmap, 0)
                recognizer.process(inputImage)
                    .addOnSuccessListener { visionText ->
                        runCatching { recognizer.close() }
                        val reconstructed = reconstructVisualRows(visionText)
                        val result = reconstructed.ifBlank { visionText.text }
                        if (cont.isActive) cont.resume(result)
                    }
                    .addOnFailureListener { e ->
                        runCatching { recognizer.close() }
                        Log.w(TAG, "On-device ML Kit OCR failed", e)
                        if (cont.isActive) cont.resume(null)
                    }
            } catch (e: Throwable) {
                Log.w(TAG, "ML Kit OCR unavailable in runtime environment", e)
                if (cont.isActive) cont.resume(null)
            }
        }

    /**
     * Groups ML Kit OCR text lines by visual Y-coordinate so 2-column digital receipts
     * (left column label + right column value) stay paired on the same logical line
     * instead of splitting into separate blocks.
     */
    private fun reconstructVisualRows(visionText: Text): String {
        val allLines = visionText.textBlocks.flatMap { it.lines }
            .filter { it.text.isNotBlank() }
        if (allLines.isEmpty()) return visionText.text

        data class PositionedLine(
            val text: String,
            val left: Int,
            val centerY: Int,
            val height: Int
        )

        val positioned = allLines.mapNotNull { line ->
            val box = line.boundingBox ?: return@mapNotNull null
            PositionedLine(
                text = line.text.trim(),
                left = box.left,
                centerY = (box.top + box.bottom) / 2,
                height = max(box.height(), 12)
            )
        }.sortedBy { it.centerY }

        if (positioned.isEmpty()) return visionText.text

        val rows = mutableListOf<MutableList<PositionedLine>>()
        for (item in positioned) {
            val matchingRow = rows.lastOrNull { row ->
                val avgY = row.map { it.centerY }.average()
                val avgH = row.map { it.height }.average()
                val tolerance = max(14.0, avgH * 0.65)
                abs(item.centerY - avgY) <= tolerance
            }
            if (matchingRow != null) {
                matchingRow.add(item)
            } else {
                rows.add(mutableListOf(item))
            }
        }

        return rows.joinToString("\n") { row ->
            row.sortedBy { it.left }.joinToString(" ") { it.text }
        }
    }

    /**
     * Pure deterministic receipt/voucher text parser (unit-testable on JVM without ML Kit native libs).
     * Returns null only when no positive numeric total amount can be extracted.
     */
    fun parseRawReceiptText(
        rawText: String,
        defaultCurrencyCode: String = "BDT",
        managedCategories: List<ManagedCategoryItem> = BuiltInCategoriesCatalog.all,
        language: AppLanguage = AppLanguage.BN
    ): ReceiptScanResult? {
        val asciiText = ReceiptVoucherMatcher.toAsciiDigits(rawText)
        val lines = asciiText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return null

        val lowerAll = asciiText.lowercase(Locale.US)

        // 1. Detect Final Payable Total Amount first with its exact line context
        val totalMatch = extractTotalAmountWithContext(lines) ?: return null
        val totalAmount = totalMatch.amount

        // 2. Priority 1 currency: symbol/code printed directly next to the total amount
        //    (checking ৳/BDT before KWD; returns null if no currency is printed near the amount)
        val printedCurrencyNearAmount = detectPrintedCurrencyNearAmount(
            lines = lines,
            totalMatch = totalMatch
        )

        // 3. Detect separate fee/charge if present (excluding footer disclaimer boilerplate)
        val feeAmount = extractFeeAmount(lines, totalAmount)

        // 4. Detect Reference / TrxID, Card Last-4, Receiver & Sender Blocks across the entire slip
        val refInfo = ReceiptVoucherMatcher.extractReferenceInfo(asciiText)
        val refId = refInfo?.id.orEmpty()
        val last4 = extractCardLast4(asciiText)
        val receiverBlock = extractReceiverBlock(lines)
        val senderBlock = extractSenderBlock(lines)
        val excludedBlockIndices = (receiverBlock?.lineIndices.orEmpty() + senderBlock?.lineIndices.orEmpty())
        val destinationAccountHint = extractDestinationAccountHint(lines, receiverBlock)

        // 5. Detect source provider (excluding Receiver's Information block so receiver bank never overrides source bank)
        val nonReceiverLines = lines.filterIndexed { idx, _ -> idx !in receiverBlock?.lineIndices.orEmpty() }
        val nonReceiverText = nonReceiverLines.joinToString("\n")
        val nonReceiverLower = nonReceiverText.lowercase(Locale.US)
        val providerHint = detectProvider(
            lowerAll = nonReceiverLower.ifBlank { lowerAll },
            destinationAccountHint = destinationAccountHint
        )
        val refKind = refInfo?.kind ?: ReceiptVoucherMatcher.resolveReferenceKind(
            referenceId = refId,
            providerHint = providerHint,
            contextText = asciiText
        )
        val invoiceOrReceiptNo = extractInvoiceOrReceiptNo(asciiText, refId)
        val sourceAccountHint = extractSourceAccountHint(
            lines = lines,
            providerHint = providerHint,
            last4 = last4,
            senderBlock = senderBlock,
            receiverLineIndices = receiverBlock?.lineIndices.orEmpty()
        )

        // 5b. Finalize Currency with strict 3-tier priority:
        //     (1) Printed currency symbol/code next to the total amount (ALWAYS wins, even if bank country disagrees)
        //     (2) Identified source bank / MFS / payment provider mapped to its country's currency across ALL countries
        //     (3) User's default currency only when neither (1) nor (2) identifies the currency
        val nonReceiverHeader = nonReceiverLines.take(4).joinToString(" ")
        val currencyCode = printedCurrencyNearAmount
            ?: ReceiptVoucherMatcher.inferCurrencyFromProvider(
                providerHint = providerHint,
                sourceAccountHint = sourceAccountHint,
                merchantName = nonReceiverHeader,
                receiptText = nonReceiverText
            )
            ?: AppCurrency.fromCode(defaultCurrencyCode).code

        // 6. Detect transaction direction (Money In vs Money Out)
        val detectedKeyword = detectActionKeyword(lowerAll)
        val txType = ReceiptVoucherMatcher.classifyTransactionDirection(
            detectedKeyword = detectedKeyword,
            merchantName = lines.take(4).joinToString(" "),
            itemsSummary = asciiText.take(400)
        )

        // 7. Step-1 Receipt Archetype & Granular Flow Detection
        val remittanceInfo = ReceiptVoucherMatcher.extractCrossBorderRemittanceDetails(
            rawText = asciiText,
            sourceCurrencyCode = currencyCode
        )
        val rawDocumentKind = ReceiptVoucherMatcher.classifyReceiptDocumentKind(
            rawText = asciiText,
            transactionType = txType,
            providerHint = providerHint,
            referenceId = refId,
            sourceAccountHint = sourceAccountHint,
            destinationAccountHint = destinationAccountHint
        )
        val transferFlow = ReceiptVoucherMatcher.classifyTransferFlow(
            rawText = asciiText,
            documentKind = rawDocumentKind,
            transactionType = txType,
            providerHint = providerHint,
            sourceAccountHint = sourceAccountHint,
            destinationAccountHint = destinationAccountHint,
            sourceCurrencyCode = currencyCode,
            destinationCurrencyCode = remittanceInfo.destinationCurrencyCode,
            exchangeRate = remittanceInfo.exchangeRate
        )
        val documentKind = if (transferFlow.isBankOrTransferSlip) {
            ReceiptDocumentKind.BANK_TRANSFER_SLIP
        } else {
            rawDocumentKind
        }
        val paymentChannelLabel = detectPaymentChannelLabel(lowerAll, transferFlow)

        // 8. Extract type-aware merchant / store / buyer / recipient name
        val merchant = when (documentKind) {
            ReceiptDocumentKind.SALE_INCOME_RECEIPT ->
                extractBuyerOrCustomerName(lines).ifBlank {
                    extractMerchantName(lines, providerHint, destinationAccountHint)
                }
            ReceiptDocumentKind.BANK_TRANSFER_SLIP ->
                extractMerchantName(lines, providerHint, destinationAccountHint)
            ReceiptDocumentKind.RETAIL_DINING_EXPENSE ->
                extractMerchantName(lines, providerHint, destinationAccountHint)
        }

        val dateLabel = extractDateTimeLabel(lines, asciiText) ?: "Today"
        val parsedTimestamp = ReceiptVoucherMatcher.parseReceiptTimestamp(dateLabel)
        val narrationDetails = extractNarrationDetails(
            lines = lines,
            merchant = merchant,
            providerHint = providerHint,
            refId = refId,
            excludedLineIndices = excludedBlockIndices
        )
        val purchasedItemsSummary = if (documentKind != ReceiptDocumentKind.BANK_TRANSFER_SLIP) {
            extractConciseItemsSummary(lines, merchant)
        } else {
            ""
        }

        val categoryContextText = "$merchant $destinationAccountHint $narrationDetails $purchasedItemsSummary $paymentChannelLabel $rawText"
        val detectedCat = UnifiedCategoryDetector.detectCategory(
            text = categoryContextText,
            type = txType,
            managedCategories = managedCategories,
            language = language
        )
        val matchedSubcategory = ReceiptVoucherMatcher.matchSubcategory(
            category = detectedCat.managedCategory,
            suggestedSubcategory = "",
            contextText = categoryContextText,
            transferFlow = transferFlow,
            language = language
        )

        val finalSummary = buildSummary(
            documentKind = documentKind,
            merchant = merchant,
            providerHint = providerHint,
            refId = refId,
            refKind = refKind,
            narrationDetails = narrationDetails,
            invoiceOrReceiptNo = invoiceOrReceiptNo,
            purchasedItemsSummary = purchasedItemsSummary
        )

        return ReceiptScanResult(
            merchantName = merchant,
            amountBdt = totalAmount,
            category = detectedCat.legacyCategory,
            dateLabel = dateLabel,
            itemsSummary = finalSummary,
            transactionType = txType,
            feeAmount = feeAmount,
            currencyCode = currencyCode,
            providerHint = providerHint,
            accountLast4Hint = last4,
            referenceId = refId,
            referenceType = if (refId.isNotBlank()) refKind.name else "",
            timestampMillis = parsedTimestamp,
            detectedDirectionKeyword = detectedKeyword.ifBlank { paymentChannelLabel },
            isLocalFallback = true,
            managedCategoryId = detectedCat.managedCategory.id,
            managedCategoryLabel = detectedCat.managedCategory.label(language),
            documentKind = documentKind,
            sourceAccountHint = sourceAccountHint,
            destinationAccountHint = destinationAccountHint,
            narrationPurpose = narrationDetails,
            invoiceOrReceiptNo = invoiceOrReceiptNo,
            purchasedItemsSummary = purchasedItemsSummary,
            transferFlow = transferFlow,
            suggestedSubcategory = matchedSubcategory,
            sourceCountryCode = remittanceInfo.sourceCountryCode,
            destinationCountryCode = remittanceInfo.destinationCountryCode,
            destinationCurrencyCode = remittanceInfo.destinationCurrencyCode,
            destinationAmount = remittanceInfo.destinationAmount,
            exchangeRate = remittanceInfo.exchangeRate,
            recipientNameOrNumber = destinationAccountHint,
            paymentChannelLabel = paymentChannelLabel
        )
    }

    private fun detectPaymentChannelLabel(lowerAll: String, flow: ReceiptTransferFlow): String = when {
        lowerAll.contains("bangla qr") || lowerAll.contains("banglaqr") || lowerAll.contains("বাংলা qr") -> "Bangla QR"
        lowerAll.contains("npsb") -> "NPSB"
        lowerAll.contains("beftn") -> "BEFTN"
        lowerAll.contains("rtgs") -> "RTGS"
        lowerAll.contains("binimoy") -> "Binimoy"
        lowerAll.contains("swift") -> "SWIFT"
        flow == ReceiptTransferFlow.MFS_CASH_OUT -> "Cash Out"
        flow == ReceiptTransferFlow.MFS_CASH_IN -> "Cash In"
        flow == ReceiptTransferFlow.MFS_ADD_MONEY -> "Add Money"
        flow == ReceiptTransferFlow.MFS_PAY_BILL -> "Bill Pay"
        flow == ReceiptTransferFlow.BANK_TO_MFS -> "Bank → MFS"
        flow == ReceiptTransferFlow.INTERNATIONAL_REMITTANCE -> "Remittance"
        else -> ""
    }

    private data class ExtractedTotalAmount(
        val amount: Double,
        val labelLineIndex: Int,
        val valueLineIndex: Int,
        val rawToken: String
    )

    private val extraSafeIsoCurrencyRegex = Regex(
        """(?<![a-z])(omr|bhd|jod|pkr|npr|lkr|btn|mmk|mvr|sgd|krw|jpy|aud|nzd|cad|chf|cny|idr|php|thb|vnd|egp|brl|mxn|zar|ngn|kes|pln|sek|nok|dkk|czk|huf|uah|rub|ils)(?![a-z])"""
    )

    private fun detectCurrencyInSnippet(snippet: String): String? {
        if (snippet.isBlank()) return null
        val lower = snippet.lowercase(Locale.US)
        return when {
            snippet.contains("৳") ||
                Regex("(?<![a-z])(bdt|tk\\.?|taka)(?![a-z])").containsMatchIn(lower) ||
                snippet.contains("টাকা") -> "BDT"
            Regex("(?<![a-z])(kwd|kd)(?![a-z])").containsMatchIn(lower) ||
                lower.contains("kuwaiti dinar") || snippet.contains("د.ك") || snippet.contains("দিনার") -> "KWD"
            Regex("(?<![a-z])(sar|sr)(?![a-z])").containsMatchIn(lower) ||
                lower.contains("saudi riyal") || snippet.contains("ر.س") -> "SAR"
            Regex("(?<![a-z])(aed|dhs)(?![a-z])").containsMatchIn(lower) ||
                lower.contains("dirham") || snippet.contains("د.إ") -> "AED"
            Regex("(?<![a-z])(qar|qr)(?![a-z])").containsMatchIn(lower) ||
                lower.contains("qatari") -> "QAR"
            Regex("(?<![a-z])(myr|rm)(?![a-z])").containsMatchIn(lower) ||
                lower.contains("ringgit") -> "MYR"
            Regex("(?<![a-z])nz\\$").containsMatchIn(lower) -> "NZD"
            Regex("(?<![a-z])mx\\$").containsMatchIn(lower) -> "MXN"
            Regex("(?<![a-z])s\\$").containsMatchIn(lower) -> "SGD"
            Regex("(?<![a-z])a\\$").containsMatchIn(lower) -> "AUD"
            Regex("(?<![a-z])c\\$").containsMatchIn(lower) -> "CAD"
            Regex("(?<![a-z])r\\$").containsMatchIn(lower) -> "BRL"
            snippet.contains("€") || Regex("(?<![a-z])eur(?![a-z])").containsMatchIn(lower) -> "EUR"
            snippet.contains("£") || Regex("(?<![a-z])gbp(?![a-z])").containsMatchIn(lower) -> "GBP"
            snippet.contains("$") || Regex("(?<![a-z])usd(?![a-z])").containsMatchIn(lower) -> "USD"
            snippet.contains("₹") || Regex("(?<![a-z])inr(?![a-z])").containsMatchIn(lower) -> "INR"
            snippet.contains("₺") || Regex("(?<![A-Za-z])TRY(?![A-Za-z])").containsMatchIn(snippet) -> "TRY"
            snippet.contains("₱") -> "PHP"
            snippet.contains("฿") -> "THB"
            snippet.contains("₫") -> "VND"
            snippet.contains("₩") -> "KRW"
            snippet.contains("₪") -> "ILS"
            snippet.contains("₴") -> "UAH"
            snippet.contains("₽") -> "RUB"
            snippet.contains("zł", ignoreCase = true) -> "PLN"
            else -> extraSafeIsoCurrencyRegex.find(lower)?.groupValues?.getOrNull(1)
                ?.uppercase(Locale.US)
                ?.let { AppCurrency.fromCodeOrNull(it)?.code }
        }
    }

    /**
     * Priority 1 currency detection: detects a currency symbol or ISO code visibly printed next to
     * the extracted total amount (or on an explicit `Currency:` line). Returns null when no
     * currency symbol/code is printed near the amount so Priority 2 (bank/MFS provider) can run.
     */
    private fun detectPrintedCurrencyNearAmount(
        lines: List<String>,
        totalMatch: ExtractedTotalAmount
    ): String? {
        val valueLine = lines.getOrNull(totalMatch.valueLineIndex).orEmpty()
        // 1. Check the immediate prefix/suffix right next to the matched total amount token first
        if (totalMatch.rawToken.isNotBlank() && valueLine.isNotBlank()) {
            val tokenIdx = valueLine.lastIndexOf(totalMatch.rawToken)
            if (tokenIdx >= 0) {
                val start = (tokenIdx - 14).coerceAtLeast(0)
                val end = (tokenIdx + totalMatch.rawToken.length + 14).coerceAtMost(valueLine.length)
                detectCurrencyInSnippet(valueLine.substring(start, end))?.let { return it }
            }
        }
        // 2. Check anywhere on the value line itself (৳/BDT checked before KWD)
        detectCurrencyInSnippet(valueLine)?.let { return it }

        // 3. If amount was split across two lines (label line + value line), check the label line
        if (totalMatch.labelLineIndex != totalMatch.valueLineIndex) {
            lines.getOrNull(totalMatch.labelLineIndex)?.let { labelLine ->
                detectCurrencyInSnippet(labelLine)?.let { return it }
            }
        }

        // 4. Check immediately adjacent lines (±1) ONLY if they are not payout/fx/fee/account lines
        for (adjIdx in listOf(totalMatch.valueLineIndex - 1, totalMatch.valueLineIndex + 1)) {
            if (adjIdx == totalMatch.labelLineIndex) continue
            val adjLine = lines.getOrNull(adjIdx) ?: continue
            val adjLower = adjLine.lowercase(Locale.US)
            if (payoutOrDestinationAmountKeywords.any { adjLower.contains(it) } ||
                feeLineKeywords.any { adjLower.contains(it) } ||
                ignoredAmountLineKeywords.any { adjLower.contains(it) } ||
                ReceiptVoucherMatcher.isFooterOrDisclaimerBoilerplate(adjLine)
            ) {
                continue
            }
            // Only accept adjacent line if it's a short currency-only / currency-header line (no other amount)
            if (extractNumbersFromLine(adjLine).isEmpty()) {
                detectCurrencyInSnippet(adjLine)?.let { return it }
            }
        }

        // 5. Check for an explicit "Currency: XXX" line on the slip
        val explicitCurrencyRegex = Regex("""^(?:currency|curr\.?|মুদ্রা)\s*[:#-]\s*(.+)$""", RegexOption.IGNORE_CASE)
        for (line in lines) {
            val m = explicitCurrencyRegex.find(line)
            if (m != null) {
                detectCurrencyInSnippet(m.groupValues[1])?.let { return it }
            }
        }

        // No currency symbol/code printed near the amount -> caller proceeds to Priority 2 (bank/MFS) then Priority 3 (default)
        return null
    }

    private fun extractTotalAmountWithContext(lines: List<String>): ExtractedTotalAmount? {
        // Priority 1: Explicit final total lines (Grand Total / Net Payable / Total Paid strictly outrank Subtotal & item lines)
        var bestTotalScore = -1
        var bestMatch: ExtractedTotalAmount? = null

        lines.forEachIndexed { idx, line ->
            if (ReceiptVoucherMatcher.isFooterOrDisclaimerBoilerplate(line)) {
                return@forEachIndexed
            }
            val lower = line.lowercase(Locale.US)
            val isSubtotalOrNonFinal = subtotalOrNonFinalAmountKeywords.any { lower.contains(it) }
            if (isSubtotalOrNonFinal) {
                return@forEachIndexed
            }
            if (payoutOrDestinationAmountKeywords.any { lower.contains(it) }) {
                return@forEachIndexed
            }
            if (ignoredAmountLineKeywords.any { lower.contains(it) } &&
                !totalLineKeywords.any { lower.contains(it) }
            ) {
                return@forEachIndexed
            }

            val tokensOnLine = extractNumberTokensFromLine(line)
            val matchedPair: Pair<Int, Pair<String, Double>>? = when {
                tokensOnLine.isNotEmpty() -> idx to tokensOnLine.last()
                totalLineKeywords.any { lower.contains(it) } -> {
                    val nextLine = lines.getOrNull(idx + 1)
                    if (nextLine != null && !ReceiptVoucherMatcher.isFooterOrDisclaimerBoilerplate(nextLine)) {
                        extractNumberTokensFromLine(nextLine).firstOrNull()?.let { (idx + 1) to it }
                    } else {
                        null
                    }
                }
                else -> null
            }

            if (matchedPair != null && matchedPair.second.second > 0.0) {
                val (valIdx, tokenAndAmount) = matchedPair
                val (rawToken, candidateValue) = tokenAndAmount
                val baseScore = when {
                    lower.contains("grand total") || lower.contains("net total") ||
                        lower.contains("net payable") || lower.contains("total payable") ||
                        lower.contains("total paid") || lower.contains("final total") ||
                        lower.contains("payable amount") || lower.contains("amount due") ||
                        lower.contains("সর্বমোট") || lower.contains("মোট প্রদেয়") -> 140 + idx
                    lower.contains("total amount") || lower.contains("net amount") ||
                        lower.contains("total due") || lower.contains("মোট টাকা") -> 115 + idx
                    lower.contains("total") || lower.contains("মোট") -> 95 + idx
                    lower.contains("send amount") || lower.contains("transfer amount") ||
                        lower.contains("transaction amount") || lower.contains("txn amount") ||
                        lower.contains("principal amount") -> 92 + idx
                    lower.contains("amount") || lower.contains("paid") || lower.contains("sale") -> 65 + idx
                    hasCurrencySymbolOrCode(line) && !feeLineKeywords.any { lower.contains(it) } -> 40 + idx
                    else -> -1
                }
                if (baseScore >= 0) {
                    val valueLineText = lines.getOrNull(valIdx).orEmpty()
                    val hasCurrencyBeside = detectCurrencyInSnippet(valueLineText) != null ||
                        detectCurrencyInSnippet(line) != null
                    val score = baseScore + if (hasCurrencyBeside) 15 else 0
                    if (score > bestTotalScore) {
                        bestTotalScore = score
                        bestMatch = ExtractedTotalAmount(
                            amount = candidateValue,
                            labelLineIndex = idx,
                            valueLineIndex = valIdx,
                            rawToken = rawToken
                        )
                    }
                }
            }
        }

        if (bestMatch != null) return bestMatch

        // Priority 2: Largest plausible non-phone/non-date decimal or numeric value
        var fallbackBest: ExtractedTotalAmount? = null
        lines.forEachIndexed { idx, line ->
            if (ReceiptVoucherMatcher.isFooterOrDisclaimerBoilerplate(line)) return@forEachIndexed
            val l = line.lowercase(Locale.US)
            if (ignoredAmountLineKeywords.any { l.contains(it) } ||
                feeLineKeywords.any { l.contains(it) } ||
                subtotalOrNonFinalAmountKeywords.any { l.contains(it) } ||
                payoutOrDestinationAmountKeywords.any { l.contains(it) }
            ) {
                return@forEachIndexed
            }
            extractNumberTokensFromLine(line)
                .filter { (_, v) -> v in 0.05..50_000_000.0 }
                .forEach { (tok, v) ->
                    if (fallbackBest == null || v > fallbackBest!!.amount) {
                        fallbackBest = ExtractedTotalAmount(
                            amount = v,
                            labelLineIndex = idx,
                            valueLineIndex = idx,
                            rawToken = tok
                        )
                    }
                }
        }
        return fallbackBest
    }

    private fun extractFeeAmount(lines: List<String>, totalAmount: Double): Double {
        for (line in lines) {
            if (ReceiptVoucherMatcher.isFooterOrDisclaimerBoilerplate(line)) continue
            val lower = line.lowercase(Locale.US)
            if (feeLineKeywords.any { lower.contains(it) } && !lower.contains("total")) {
                val fee = extractNumbersFromLine(line).lastOrNull()
                if (fee != null && fee > 0.0 && fee < totalAmount) {
                    return fee
                }
            }
        }
        return 0.0
    }

    private fun extractNumbersFromLine(line: String): List<Double> =
        extractNumberTokensFromLine(line).map { it.second }

    private fun extractNumberTokensFromLine(line: String): List<Pair<String, Double>> {
        // Normalize OCR-spaced commas (e.g. "1, 000.00" -> "1,000.00") and strip dates, times,
        // phone/MFS numbers, card masks, alphanumeric Ref/TrxIDs, and long account IDs.
        val cleaned = line
            .replace(Regex("(?<=\\d),\\s+(?=\\d{2,3}\\b)"), ",")
            .replace(Regex("\\b\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4}\\b"), " ")
            .replace(Regex("\\b\\d{4}[/-]\\d{1,2}[/-]\\d{1,2}\\b"), " ")
            .replace(Regex("\\b\\d{1,2}[-/\\s]+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*[-/\\s,]+\\d{2,4}\\b", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\b\\d{1,2}:\\d{2}(?::\\d{2})?\\b"), " ")
            .replace(Regex("[*xX•]{2,}\\s*\\d{4}"), " ")
            .replace(Regex("\\b[A-Za-z]{2,}[0-9][A-Za-z0-9_-]{3,}\\b"), " ")
            .replace(Regex("\\b[0-9]{3,}[A-Za-z]{2,}[A-Za-z0-9_-]*\\b"), " ")
            .replace(Regex("(?:\\+?880|0)1[3-9]\\d[\\s-]?\\d{3,4}[\\s-]?\\d{3,4}\\b"), " ")
            .replace(Regex("\\+\\d{1,3}[\\s-]?\\d{6,12}\\b"), " ")
            .replace(Regex("\\b\\d{8,}\\b"), " ")

        val regex = Regex("(\\d{1,3}(?:,\\d{2,3})+(?:\\.\\d{1,3})?|\\d+(?:\\.\\d{1,3})?)")
        return regex.findAll(cleaned)
            .mapNotNull { m ->
                val rawTok = m.value
                rawTok.replace(",", "").toDoubleOrNull()
                    ?.takeIf { it > 0.0 && it < 100_000_000.0 }
                    ?.let { rawTok to it }
            }
            .toList()
    }

    private fun hasCurrencySymbolOrCode(line: String): Boolean {
        val lower = line.lowercase(Locale.US)
        return line.contains("৳") || line.contains("টাকা") ||
            line.contains("$") || line.contains("€") ||
            line.contains("£") || line.contains("₹") ||
            line.contains("د.ك") || line.contains("ر.س") || line.contains("د.إ") ||
            Regex("(?<![a-z])(bdt|tk\\.?|taka|kd|kwd|sar|aed|qar|myr|eur|gbp|usd|inr)(?![a-z])").containsMatchIn(lower)
    }

    private fun matchesProviderAlias(lowerText: String, alias: String): Boolean {
        val isPureAscii = alias.all { it.code < 128 }
        return if (isPureAscii && alias.length <= 4) {
            Regex("(?<![a-z0-9])${Regex.escape(alias)}(?![a-z0-9])").containsMatchIn(lowerText)
        } else {
            lowerText.contains(alias)
        }
    }

    private fun detectProvider(lowerAll: String, destinationAccountHint: String = ""): String {
        val mfsProviders = listOf(
            "bKash" to listOf("bkash", "b-kash", "বিকাশ"),
            "Nagad" to listOf("nagad", "নগদ"),
            "Rocket" to listOf("rocket", "রকেট"),
            "Upay" to listOf("upay", "উপায়", "উপায়"),
            "stc pay Bahrain" to listOf("stc pay bahrain", "stcpay bahrain"),
            "stc pay" to listOf("stc pay", "stcpay")
        )
        val bankProviders = listOf(
            "Dutch-Bangla Bank" to listOf("dutch-bangla", "dutch bangla", "dbbl", "nexuspay"),
            "Trust Bank Singapore" to listOf("trust bank singapore"),
            "Trust Bank" to listOf("trust bank", "trust axiata pay", "tap wallet", "ট্যাপ"),
            "City Bank" to listOf("city bank", "citytouch"),
            "BRAC Bank" to listOf("brac bank", "astha"),
            "Islami Bank" to listOf("islami bank", "ibbl", "cellfin"),
            "Eastern Bank" to listOf("eastern bank", "skybanking"),
            "Prime Bank" to listOf("prime bank", "myprime"),
            "Pubali Bank" to listOf("pubali bank", "pi banking"),
            "Sonali Bank" to listOf("sonali bank"),
            "UCB" to listOf("united commercial bank", "ucb"),
            "Mutual Trust Bank" to listOf("mutual trust bank", "mtb"),
            "Bank Asia" to listOf("bank asia"),
            "Dhaka Bank" to listOf("dhaka bank"),
            "KFH" to listOf("kfh", "kuwait finance house"),
            "NBK" to listOf("nbk", "national bank of kuwait"),
            "ABK" to listOf("abk", "al ahli bank of kuwait"),
            "Gulf Bank" to listOf("gulf bank"),
            "Boubyan" to listOf("boubyan"),
            "Al Rajhi" to listOf("al rajhi", "alrajhi"),
            "ENBD" to listOf("enbd", "emirates nbd"),
            "QNB Alahli" to listOf("qnb alahli"),
            "QNB" to listOf("qnb", "qatar national bank")
        )
        val lowerDest = destinationAccountHint.lowercase(Locale.US)
        val destMentionsMfs = mfsProviders.any { (_, aliases) -> aliases.any { matchesProviderAlias(lowerDest, it) } }
        val matchedBank = bankProviders.firstOrNull { (_, aliases) -> aliases.any { matchesProviderAlias(lowerAll, it) } }?.first
        val matchedMfs = mfsProviders.firstOrNull { (_, aliases) -> aliases.any { matchesProviderAlias(lowerAll, it) } }?.first

        return when {
            destMentionsMfs && matchedBank != null -> matchedBank
            matchedBank != null && matchedMfs == null -> matchedBank
            matchedMfs != null -> matchedMfs
            matchedBank != null -> matchedBank
            else -> ReceiptVoucherMatcher.detectCatalogProviderName(lowerAll)
        }
    }

    private fun detectActionKeyword(lowerAll: String): String {
        val orderedKeywords = listOf(
            "sales invoice", "sale invoice", "payment received", "sold to",
            "cash in", "received money", "add money", "remittance", "deposit",
            "send money", "cash out", "pay bill", "mobile recharge", "payment",
            "wire transfer", "fund transfer", "bank transfer", "transfer",
            "govt ded", "deduction", "sale",
            "বিক্রয় রসিদ", "বিক্রয় রসিদ", "ক্যাশ ইন", "সেন্ড মানি", "ক্যাশ আউট", "পেমেন্ট", "কর্তন"
        )
        return orderedKeywords.firstOrNull { lowerAll.contains(it) }.orEmpty()
    }

    private fun extractMerchantName(
        lines: List<String>,
        providerHint: String,
        destinationAccountHint: String = ""
    ): String {
        val candidate = lines.take(6).firstOrNull { line ->
            val lower = line.lowercase(Locale.US)
            line.length in 3..52 &&
                !Regex("^[\\d\\s.,:/-]+$").matches(line) &&
                !lower.startsWith("receipt") &&
                !lower.startsWith("tax invoice") &&
                !lower.startsWith("sales invoice") &&
                !lower.startsWith("invoice") &&
                !lower.startsWith("cash memo") &&
                !lower.startsWith("welcome") &&
                !lower.startsWith("date") &&
                !lower.startsWith("time") &&
                !lower.startsWith("transaction date") &&
                !lower.startsWith("tel") &&
                !lower.startsWith("phone") &&
                !lower.startsWith("trx") &&
                !lower.startsWith("ref") &&
                !lower.startsWith("total") &&
                !lower.startsWith("amount") &&
                !lower.startsWith("fee") &&
                !lower.startsWith("charge") &&
                !lower.startsWith("narration") &&
                !lower.startsWith("remarks") &&
                !lower.startsWith("from ") &&
                !lower.startsWith("from:") &&
                !lower.startsWith("to ") &&
                !lower.startsWith("to:") &&
                !lower.startsWith("bkash number") &&
                !lower.startsWith("nagad number") &&
                !lower.startsWith("rocket number") &&
                !lower.startsWith("upay number") &&
                !lower.startsWith("mfs number") &&
                !lower.startsWith("wallet number") &&
                !lower.startsWith("account number")
        }
        return candidate
            ?: destinationAccountHint.ifBlank { providerHint.ifBlank { "Receipt Transaction" } }
    }

    private val sourceAccountLabelRegex = Regex(
        """^(?:from(?:\s+account|\s+a/c|\s+card|\s+wallet)?|source(?:\s+account)?|debit\s*(?:account|a/c)|sender(?:\s+account|\s+a/c)?|paid\s+from|হতে|প্রেরক\s*অ্যাকাউন্ট)\s*(?:[:#-]\s*|\s+)(.+)$""",
        RegexOption.IGNORE_CASE
    )

    private val destinationAccountLabelRegex = Regex(
        """^(?:to(?:\s+account|\s+a/c|\s+card|\s+wallet)?|beneficiary(?:\s+name|\s+account|\s+a/c|\s+number)?|recipient(?:\s+name|\s+account|\s+number)?|receiver(?:\s+name|\s+account|\s+number|\s+mobile)?|credit\s*(?:account|a/c)|paid\s+to|destination(?:\s+account|\s+number)?|wallet\s*(?:no\.?|number)|mfs\s*(?:no\.?|number)|mobile\s*(?:no\.?|number)|প্রাপক(?:\s+অ্যাকাউন্ট|\s+নম্বর)?|গন্তব্য)\s*(?:[:#-]\s*|\s+)(.+)$""",
        RegexOption.IGNORE_CASE
    )

    private val mfsLabeledNumberRegex = Regex(
        """^(b-?kash|nagad|rocket|upay|tap|ok\s*wallet|mcash|surecash|বিকাশ|নগদ|রকেট|উপায়|উপায়)\s+(?:number|no\.?|account|a/c|wallet|mobile|নম্বর)\s*[:#-]?\s*(.+)$""",
        RegexOption.IGNORE_CASE
    )

    private val buyerCustomerLabelRegex = Regex(
        """^(?:buyer(?:\s+name)?|customer(?:\s+name)?|bill\s+to|sold\s+to|client(?:\s+name)?|received\s+from|payer|ক্রেতা(?:\s+নাম)?|গ্রাহক)\s*(?:[:#-]\s*|\s+)(.+)$""",
        RegexOption.IGNORE_CASE
    )

    private val invoiceNoExtractRegex = Regex(
        """(?:invoice\s*(?:no\.?|number|#)|inv\.?\s*(?:no\.?|#)|receipt\s*(?:no\.?|number|#)|bill\s*(?:no\.?|number|#)|order\s*(?:no\.?|#)|check\s*(?:no\.?|#)|memo\s*(?:no\.?|#)|ইনভয়েস\s*(?:নং|নম্বর)?|বিল\s*(?:নং|নম্বর)?|রসিদ\s*(?:নং|নম্বর)?)\s*[:#.-]?\s*([A-Za-z0-9][A-Za-z0-9/_-]{2,28})""",
        RegexOption.IGNORE_CASE
    )

    private val sourceAccountLabelOnlyRegex = Regex(
        """^(?:from(?:\s+account|\s+a/c|\s+card|\s+wallet)?|source(?:\s+account)?|debit\s*(?:account|a/c)|sender(?:\s+account|\s+a/c)?|paid\s+from|হতে|প্রেরক\s*অ্যাকাউন্ট)\s*[:#-]?$""",
        RegexOption.IGNORE_CASE
    )

    private data class ExtractedPartyBlock(
        val name: String = "",
        val bank: String = "",
        val branch: String = "",
        val accountNumber: String = "",
        val lineIndices: Set<Int> = emptySet()
    ) {
        val isEmpty: Boolean
            get() = name.isBlank() && bank.isBlank() && branch.isBlank() && accountNumber.isBlank()

        fun formattedSummary(): String {
            val parts = mutableListOf<String>()
            fun addUnique(v: String) {
                val clean = v.trim()
                if (clean.isNotBlank() && parts.none { it.equals(clean, ignoreCase = true) || it.contains(clean, ignoreCase = true) }) {
                    parts.add(clean)
                }
            }
            addUnique(name)
            addUnique(bank)
            addUnique(branch)
            addUnique(accountNumber)
            return parts.joinToString(" • ").take(180)
        }
    }

    private val receiverSectionHeaderRegex = Regex(
        """^(?:receiver(?:'s|’s|s)?\s*(?:information|info|details?|account(?:\s*details?)?)|beneficiary(?:'s|’s|s)?\s*(?:information|info|details?|account(?:\s*details?)?)|recipient(?:'s|’s|s)?\s*(?:information|info|details?|account(?:\s*details?)?)|credit\s*(?:account|party)\s*(?:information|details?)?|to\s*(?:account|beneficiary|receiver)\s*(?:information|details?)?|প্রাপকের\s*তথ্য)\s*[:#-]?$""",
        RegexOption.IGNORE_CASE
    )

    private val senderSectionHeaderRegex = Regex(
        """^(?:sender(?:'s|’s|s)?\s*(?:information|info|details?|account(?:\s*details?)?)|remitter(?:'s|’s|s)?\s*(?:information|info|details?)|debit\s*(?:account|party)\s*(?:information|details?)?|from\s*account\s*(?:information|details?)|প্রেরকের\s*তথ্য)\s*[:#-]?$""",
        RegexOption.IGNORE_CASE
    )

    private val sectionTerminatorRegex = Regex(
        """^(?:transaction\s*(?:information|info|details?|summary)|transfer\s*(?:information|info|details?|summary)|payment\s*(?:information|info|details?|summary)|amount\s*(?:details?|summary)|fee\s*details?|charges?)\s*[:#-]?$""",
        RegexOption.IGNORE_CASE
    )

    private val blockNameLabelRegex = Regex(
        """^(?:(?:receiver|beneficiary|recipient|sender)(?:'s|’s|s)?\s*name|account\s*(?:holder\s*)?name|a/c\s*(?:holder\s*)?name|holder\s*name|name|title|নাম|প্রাপকের\s*নাম)\s*[:#-]?\s*(.*)$""",
        RegexOption.IGNORE_CASE
    )

    private val blockBankLabelRegex = Regex(
        """^(?:(?:receiver|beneficiary|recipient|sender)(?:'s|’s|s)?\s*bank(?:\s*name)?|bank\s*name|bank|ব্যাংক(?:\s*নাম)?)\s*[:#-]?\s*(.*)$""",
        RegexOption.IGNORE_CASE
    )

    private val blockBranchLabelRegex = Regex(
        """^(?:(?:receiver|beneficiary|recipient|sender)(?:'s|’s|s)?\s*branch(?:\s*name)?|branch\s*name|branch|শাখা(?:\s*নাম)?)\s*[:#-]?\s*(.*)$""",
        RegexOption.IGNORE_CASE
    )

    private val blockAccountLabelRegex = Regex(
        """^(?:(?:receiver|beneficiary|recipient|sender)(?:'s|’s|s)?\s*(?:account|a/c)(?:\s*no\.?|\s*number)?|account\s*(?:no\.?|number|#)?|a/c\s*(?:no\.?|number|#)?|card\s*(?:no\.?|number)?|mobile\s*(?:no\.?|number)?|wallet\s*(?:no\.?|number)?|অ্যাকাউন্ট(?:\s*নম্বর|\s*নং)?)\s*[:#-]?\s*(.*)$""",
        RegexOption.IGNORE_CASE
    )

    private fun isPartyBlockFieldLabel(line: String): Boolean =
        blockNameLabelRegex.matches(line) ||
            blockBankLabelRegex.matches(line) ||
            blockBranchLabelRegex.matches(line) ||
            blockAccountLabelRegex.matches(line)

    private fun isKnownBankLine(line: String): Boolean {
        val lower = line.lowercase(Locale.US)
        return lower.contains("bank") || lower.contains("ব্যাংক") ||
            lower.contains("dbbl") || lower.contains("ibbl") || lower.contains("ucb") ||
            lower.contains("mtb") || lower.contains("ebl") || lower.contains("kfh") ||
            lower.contains("nbk") || lower.contains("bkash") || lower.contains("nagad") ||
            lower.contains("rocket") || lower.contains("upay")
    }

    private fun isLikelyAccountOrMaskValue(line: String): Boolean {
        val clean = line.trim()
        if (clean.length < 4) return false
        val digits = clean.count { it.isDigit() }
        val nonSpace = clean.count { !it.isWhitespace() }
        return digits >= 4 && (digits.toDouble() / nonSpace.coerceAtLeast(1) >= 0.5 ||
            Regex("""^[A-Za-z0-9*xX•/\-\s]{6,32}$""").matches(clean) && digits >= 6)
    }

    private fun parsePartyBlockStartingAt(
        lines: List<String>,
        headerIdx: Int,
        stopRegex: Regex
    ): ExtractedPartyBlock {
        var name = ""
        var bank = ""
        var branch = ""
        var accountNumber = ""
        val indices = mutableSetOf(headerIdx)

        var i = headerIdx + 1
        var linesScanned = 0
        while (i < lines.size && linesScanned < 12) {
            val line = lines[i].trim()
            if (line.isBlank()) {
                i++
                continue
            }
            if (stopRegex.matches(line) ||
                sectionTerminatorRegex.matches(line) ||
                ReceiptVoucherMatcher.isFooterOrDisclaimerBoilerplate(line)
            ) {
                break
            }
            val lower = line.lowercase(Locale.US)
            if (lower.startsWith("amount") || lower.startsWith("total") ||
                lower.startsWith("transaction date") || lower.startsWith("date & time") ||
                lower.startsWith("date:") || lower.startsWith("trx id") ||
                lower.startsWith("trxid") || lower.startsWith("transaction id") ||
                lower.startsWith("reference") || lower.startsWith("ref ") ||
                lower.startsWith("ref:") || lower.startsWith("narration") ||
                lower.startsWith("purpose") || lower.startsWith("remarks")
            ) {
                break
            }

            fun takeValue(captured: String): Pair<String, Boolean> {
                val inline = captured.trim(' ', ':', '-', '#')
                if (inline.isNotBlank()) return inline to false
                val next = lines.getOrNull(i + 1)?.trim().orEmpty()
                if (next.isNotBlank() &&
                    !stopRegex.matches(next) &&
                    !sectionTerminatorRegex.matches(next) &&
                    !isPartyBlockFieldLabel(next) &&
                    !ReceiptVoucherMatcher.isFooterOrDisclaimerBoilerplate(next)
                ) {
                    return next to true
                }
                return "" to false
            }

            val nameMatch = blockNameLabelRegex.find(line)
            val bankMatch = blockBankLabelRegex.find(line)
            val branchMatch = blockBranchLabelRegex.find(line)
            val accMatch = blockAccountLabelRegex.find(line)

            var consumedNext = false
            when {
                nameMatch != null && !lower.startsWith("bank name") && !lower.startsWith("branch name") -> {
                    val (v, usedNext) = takeValue(nameMatch.groupValues[1])
                    if (v.isNotBlank() && name.isBlank()) name = v
                    consumedNext = usedNext
                }
                bankMatch != null -> {
                    val (v, usedNext) = takeValue(bankMatch.groupValues[1])
                    if (v.isNotBlank() && bank.isBlank()) bank = v
                    consumedNext = usedNext
                }
                branchMatch != null -> {
                    val (v, usedNext) = takeValue(branchMatch.groupValues[1])
                    if (v.isNotBlank() && branch.isBlank()) branch = v
                    consumedNext = usedNext
                }
                accMatch != null -> {
                    val (v, usedNext) = takeValue(accMatch.groupValues[1])
                    if (v.isNotBlank() && accountNumber.isBlank()) accountNumber = v
                    consumedNext = usedNext
                }
                else -> {
                    when {
                        isKnownBankLine(line) && bank.isBlank() -> bank = line
                        (lower.contains("branch") || line.contains("শাখা")) && branch.isBlank() -> branch = line
                        isLikelyAccountOrMaskValue(line) && accountNumber.isBlank() -> accountNumber = line
                        name.isBlank() && line.length in 3..64 && !hasCurrencySymbolOrCode(line) -> name = line
                    }
                }
            }

            indices.add(i)
            if (consumedNext) {
                indices.add(i + 1)
                i += 2
                linesScanned += 2
            } else {
                i++
                linesScanned++
            }
        }

        return ExtractedPartyBlock(
            name = name,
            bank = bank,
            branch = branch,
            accountNumber = accountNumber,
            lineIndices = indices
        )
    }

    private fun extractReceiverBlock(lines: List<String>): ExtractedPartyBlock? {
        val headerIdx = lines.indexOfFirst { receiverSectionHeaderRegex.matches(it) }
        if (headerIdx < 0) return null
        val block = parsePartyBlockStartingAt(
            lines = lines,
            headerIdx = headerIdx,
            stopRegex = senderSectionHeaderRegex
        )
        return block.takeUnless { it.isEmpty }
    }

    private fun extractSenderBlock(lines: List<String>): ExtractedPartyBlock? {
        val headerIdx = lines.indexOfFirst { senderSectionHeaderRegex.matches(it) }
        if (headerIdx < 0) return null
        val block = parsePartyBlockStartingAt(
            lines = lines,
            headerIdx = headerIdx,
            stopRegex = receiverSectionHeaderRegex
        )
        return block.takeUnless { it.isEmpty }
    }

    private val destinationAccountLabelOnlyRegex = Regex(
        """^(?:to(?:\s+account|\s+a/c|\s+card|\s+wallet)?|beneficiary(?:\s+name|\s+account|\s+a/c|\s+number)?|recipient(?:\s+name|\s+account|\s+number)?|receiver(?:\s+name|\s+account|\s+number|\s+mobile)?|credit\s*(?:account|a/c)|paid\s+to|destination(?:\s+account|\s+number)?|প্রাপক(?:\s+অ্যাকাউন্ট|\s+নম্বর)?|গন্তব্য)\s*[:#-]?$""",
        RegexOption.IGNORE_CASE
    )

    private fun extractSourceAccountHint(
        lines: List<String>,
        providerHint: String,
        last4: String,
        senderBlock: ExtractedPartyBlock? = null,
        receiverLineIndices: Set<Int> = emptySet()
    ): String {
        lines.forEachIndexed { idx, line ->
            if (idx in receiverLineIndices) return@forEachIndexed
            val m = sourceAccountLabelRegex.find(line)
            if (m != null) {
                val value = m.groupValues[1].trim()
                if (value.isNotBlank()) return value.take(64)
            }
            if (sourceAccountLabelOnlyRegex.matches(line)) {
                val nextLine = lines.getOrNull(idx + 1)?.trim().orEmpty()
                if (nextLine.isNotBlank()) return nextLine.take(64)
            }
        }
        if (senderBlock != null && senderBlock.accountNumber.isNotBlank()) {
            return if (providerHint.isNotBlank() && !senderBlock.accountNumber.contains(providerHint, ignoreCase = true)) {
                "$providerHint ${senderBlock.accountNumber}".take(64)
            } else {
                senderBlock.accountNumber.take(64)
            }
        }
        return when {
            providerHint.isNotBlank() && last4.isNotBlank() -> "$providerHint •••• $last4"
            last4.isNotBlank() -> "•••• $last4"
            else -> ""
        }
    }

    private val mfsLabelOnlyRegex = Regex(
        """^(b-?kash|nagad|rocket|upay|tap|ok\s*wallet|mcash|surecash|বিকাশ|নগদ|রকেট|উপায়|উপায়)\s+(?:number|no\.?|account|a/c|wallet|mobile|নম্বর)\s*[:#-]?$""",
        RegexOption.IGNORE_CASE
    )

    private fun extractDestinationAccountHint(
        lines: List<String>,
        receiverBlock: ExtractedPartyBlock? = null
    ): String {
        if (receiverBlock != null && !receiverBlock.isEmpty) {
            return receiverBlock.formattedSummary()
        }
        val parts = mutableListOf<String>()
        lines.forEachIndexed { idx, line ->
            if (ReceiptVoucherMatcher.isFooterOrDisclaimerBoilerplate(line)) return@forEachIndexed
            val mfsMatch = mfsLabeledNumberRegex.find(line)
            if (mfsMatch != null) {
                val wallet = mfsMatch.groupValues[1].trim()
                val num = mfsMatch.groupValues[2].trim()
                if (num.isNotBlank()) {
                    val formatted = "$wallet $num"
                    if (parts.none { it.equals(formatted, ignoreCase = true) }) {
                        parts.add(formatted)
                    }
                    return@forEachIndexed
                }
            }
            val mfsOnlyMatch = mfsLabelOnlyRegex.find(line)
            if (mfsOnlyMatch != null) {
                val nextLine = lines.getOrNull(idx + 1)?.trim().orEmpty()
                if (nextLine.isNotBlank() && nextLine.any { it.isDigit() }) {
                    val formatted = "${mfsOnlyMatch.groupValues[1].trim()} $nextLine"
                    if (parts.none { it.equals(formatted, ignoreCase = true) }) {
                        parts.add(formatted)
                    }
                    return@forEachIndexed
                }
            }
            val m = destinationAccountLabelRegex.find(line)
            if (m != null) {
                val value = m.groupValues[1].trim()
                if (value.isNotBlank() &&
                    !value.equals("information", ignoreCase = true) &&
                    !value.equals("details", ignoreCase = true) &&
                    parts.none { it.equals(value, ignoreCase = true) }
                ) {
                    parts.add(value)
                }
                return@forEachIndexed
            }
            if (destinationAccountLabelOnlyRegex.matches(line)) {
                val nextLine = lines.getOrNull(idx + 1)?.trim().orEmpty()
                if (nextLine.isNotBlank() &&
                    !ReceiptVoucherMatcher.isFooterOrDisclaimerBoilerplate(nextLine) &&
                    parts.none { it.equals(nextLine, ignoreCase = true) }
                ) {
                    parts.add(nextLine)
                }
            }
        }
        return parts.take(4).joinToString(" • ").take(180)
    }

    private fun extractBuyerOrCustomerName(lines: List<String>): String {
        for (line in lines) {
            val m = buyerCustomerLabelRegex.find(line)
            if (m != null) {
                val value = m.groupValues[1].trim()
                if (value.length >= 2) return value.take(56)
            }
        }
        return ""
    }

    private fun extractInvoiceOrReceiptNo(asciiText: String, refId: String): String {
        val match = invoiceNoExtractRegex.findAll(asciiText).firstOrNull { m ->
            val token = m.groupValues.getOrNull(1).orEmpty().trim()
            token.any { it.isDigit() } && !token.equals(refId, ignoreCase = true)
        } ?: return ""
        val rawPrefix = match.value.substringBefore(match.groupValues[1]).lowercase(Locale.US)
        val token = match.groupValues[1].trim()
        return when {
            rawPrefix.contains("inv") || rawPrefix.contains("ইনভ") -> "Invoice #$token"
            rawPrefix.contains("bill") || rawPrefix.contains("বিল") -> "Bill #$token"
            rawPrefix.contains("order") -> "Order #$token"
            else -> "Receipt #$token"
        }
    }

    private val retailItemLineRegex = Regex(
        """^(?:(\d{1,2})\s*[xX×*]\s*)?([A-Za-z\u0980-\u09FF][A-Za-z0-9\u0980-\u09FF\s&'/().,-]{2,34}?)\s+(?:(?:BDT|KWD|KD|SAR|AED|USD|Tk|৳|\$)?\s*)(\d{1,6}(?:,\d{3})*(?:\.\d{1,3})?)\s*$"""
    )

    private fun extractConciseItemsSummary(lines: List<String>, merchant: String): String {
        val items = mutableListOf<String>()
        val skipWords = listOf(
            "total", "subtotal", "sub-total", "sub total", "vat", "tax", "service charge",
            "discount", "change", "cash", "card", "visa", "mastercard", "knet", "paid",
            "amount", "balance", "rounding", "tendered", "due", "payable", "fee", "charge",
            "date", "time", "invoice", "receipt", "bill", "order", "table", "qty", "item",
            "price", "description", "phone", "tel", "mobile", "thank", "welcome",
            "সর্বমোট", "মোট", "ভ্যাট", "ডিসকাউন্ট", "ফেরত"
        )
        for (line in lines) {
            if (items.size >= 4) break
            val lower = line.lowercase(Locale.US)
            if (lower == merchant.lowercase(Locale.US)) continue
            if (skipWords.any { lower.contains(it) }) continue
            val m = retailItemLineRegex.find(line) ?: continue
            val qty = m.groupValues[1].trim()
            val name = m.groupValues[2].trim().trimEnd('-', ':', '.', ',')
            if (name.length < 2 || Regex("^[\\d\\s.,/-]+$").matches(name)) continue
            val formatted = if (qty.isNotBlank()) "${qty}x $name" else name
            if (items.none { it.equals(formatted, ignoreCase = true) }) {
                items.add(formatted)
            }
        }
        return items.joinToString(", ").take(110)
    }

    private fun extractCardLast4(asciiText: String): String {
        val match = Regex("(?:[*xX•]{2,}|ending\\s+in|card\\s*#?)\\s*(\\d{4})\\b", RegexOption.IGNORE_CASE)
            .find(asciiText)
        return match?.groupValues?.getOrNull(1).orEmpty()
    }

    private val dateTimeLabelRegex = Regex(
        """(?i)(?:\b(?:transaction\s*(?:date|time)|txn\s*(?:date|time)|transfer\s*(?:date|time)|payment\s*(?:date|time)|value\s*date|date\s*(?:&|and|/)\s*time|date|time)\b|তারিখ|সময়|সময়)"""
    )

    private fun extractDateTimeLabel(lines: List<String>, rawText: String): String? {
        val asciiText = ReceiptVoucherMatcher.toAsciiDigits(rawText)
        val asciiLines = lines.map { ReceiptVoucherMatcher.toAsciiDigits(it) }
        val monthPattern = "(?:Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|Jul(?:y)?|Aug(?:ust)?|Sep(?:t(?:ember)?)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)"
        val datePatterns = listOf(
            Regex("\\b\\d{4}[-/.]\\d{1,2}[-/.]\\d{1,2}\\b"),
            Regex("\\b\\d{1,2}[-/]${monthPattern}[-/]\\d{2,4}\\b", RegexOption.IGNORE_CASE),
            Regex("\\b\\d{1,2}\\s+${monthPattern},?\\s+\\d{2,4}\\b", RegexOption.IGNORE_CASE),
            Regex("\\b${monthPattern}[\\s-]+\\d{1,2},?[\\s-]+\\d{2,4}\\b", RegexOption.IGNORE_CASE),
            Regex("\\b\\d{1,2}[-/.]\\d{1,2}[-/.]\\d{2,4}\\b")
        )
        val timePattern = Regex(
            "\\b(?:[01]?\\d|2[0-3]):[0-5]\\d(?::[0-5]\\d)?(?:\\s*[AP]\\.?M\\.?)?\\b",
            RegexOption.IGNORE_CASE
        )

        fun findDateIn(text: String): String? =
            datePatterns.firstNotNullOfOrNull { it.find(text)?.value?.trim()?.replace(Regex("\\s+"), " ") }

        fun findTimeIn(text: String): String? =
            timePattern.find(text)?.value?.trim()
                ?.replace(Regex("\\bA\\.?M\\.?\\b", RegexOption.IGNORE_CASE), "AM")
                ?.replace(Regex("\\bP\\.?M\\.?\\b", RegexOption.IGNORE_CASE), "PM")
                ?.replace(Regex("(\\d{1,2}:\\d{2}(?::\\d{2})?)(AM|PM)\\b", RegexOption.IGNORE_CASE), "$1 $2")
                ?.replace(Regex("\\s+"), " ")

        var bestDate: String? = null
        var bestTime: String? = null

        // Pass 1: Prefer date/time near explicit Date / Time / Transaction labels (same line or immediate next line)
        asciiLines.forEachIndexed { idx, line ->
            if (dateRangePattern.containsMatchIn(line)) return@forEachIndexed
            if (!dateTimeLabelRegex.containsMatchIn(line)) return@forEachIndexed

            val dSame = findDateIn(line)
            val tSame = findTimeIn(line)
            if (dSame != null && tSame != null) {
                return "$dSame $tSame"
            }
            if (dSame != null && bestDate == null) bestDate = dSame
            if (tSame != null && bestTime == null) bestTime = tSame

            val nextLine = asciiLines.getOrNull(idx + 1)
            if (nextLine != null && !dateRangePattern.containsMatchIn(nextLine)) {
                val dNext = if (dSame == null) findDateIn(nextLine) else null
                val tNext = if (tSame == null) findTimeIn(nextLine) else null
                if (dSame == null && tSame == null && dNext != null && tNext != null) {
                    return "$dNext $tNext"
                }
                if (dNext != null && bestDate == null) bestDate = dNext
                if (tNext != null && bestTime == null) bestTime = tNext
            }
        }

        if (bestDate != null && bestTime != null) {
            return "$bestDate $bestTime"
        }

        // Pass 2: Any line with both date & time together (skipping billing-period date ranges & boilerplate)
        for (line in asciiLines) {
            if (dateRangePattern.containsMatchIn(line) || ReceiptVoucherMatcher.isFooterOrDisclaimerBoilerplate(line)) {
                continue
            }
            val d = findDateIn(line)
            val t = findTimeIn(line)
            if (d != null && t != null) {
                return "$d $t"
            }
            if (bestDate == null && d != null) bestDate = d
            if (bestTime == null && t != null) bestTime = t
        }

        // Pass 3: Fallback over full text if still incomplete
        if (bestDate == null && !dateRangePattern.containsMatchIn(asciiText)) {
            bestDate = findDateIn(asciiText)
        }
        if (bestTime == null) {
            bestTime = findTimeIn(asciiText)
        }

        return when {
            bestDate != null && bestTime != null -> "$bestDate $bestTime"
            bestDate != null -> bestDate
            bestTime != null -> bestTime
            else -> null
        }
    }

    private val narrationPrefixRegex = Regex(
        """^(?:narration|remarks?|description|details?|purpose|particulars|memo|note|reason|period|comment|বিবরণ|মন্তব্য)\s*[:#-]*\s*""",
        RegexOption.IGNORE_CASE
    )

    private val dateRangePattern = Regex(
        """\b\d{1,2}\s*(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\s*[-–to]+\s*\d{1,2}\s*(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*(?:\s+\d{4})?\b""",
        RegexOption.IGNORE_CASE
    )

    private val narrationKeywordRegex = Regex(
        """(?i)(?:govt\.?\s*ded|gov\.?\s*ded|deduction|withholding|salary|allowance|bonus|rent|bill|installment|emi|insurance|tax|vat|duty|tuition|refund|cashback|%\s*[a-z]+|সরকারি\s*কর্তন|বেতন|ভাড়া|ভাড়া|বিল)"""
    )

    private val headerOrNoiseLineRegex = Regex(
        """^(?:date|time|amount|total|grand total|net total|balance|available balance|status|successful|completed|success|from|to|account|a/c|card|iban|swift|branch|ref(?:erence)?(?:\s*no\.?)?|trx\s*id|txn\s*id|transaction\s*(?:id|no\.?|date|time)|receipt|invoice|voucher)\b""",
        RegexOption.IGNORE_CASE
    )

    private fun extractNarrationDetails(
        lines: List<String>,
        merchant: String,
        providerHint: String,
        refId: String,
        excludedLineIndices: Set<Int> = emptySet()
    ): String {
        val collected = mutableListOf<String>()
        val seenLower = mutableSetOf<String>()

        fun addCandidate(raw: String) {
            if (ReceiptVoucherMatcher.isFooterOrDisclaimerBoilerplate(raw)) return
            val cleaned = ReceiptVoucherMatcher.sanitizeReceiptNoteText(
                raw.replace(narrationPrefixRegex, "")
                    .replace(Regex("\\s+"), " ")
                    .trim(' ', '-', ':', '|', '•', ',')
            )
            if (cleaned.length < 3 || cleaned.length > 120) return
            if (ReceiptVoucherMatcher.isFooterOrDisclaimerBoilerplate(cleaned)) return
            val lower = cleaned.lowercase(Locale.US)
            if (lower == merchant.lowercase(Locale.US)) return
            if (providerHint.isNotBlank() && lower == providerHint.lowercase(Locale.US)) return
            if (refId.isNotBlank() && lower == refId.lowercase(Locale.US)) return
            if (Regex("^[\\d\\s.,:/+-]+$").matches(cleaned)) return
            if (seenLower.add(lower)) {
                collected.add(cleaned)
            }
        }

        // Pass 1: Explicit Narration / Remarks / Description / Particulars lines (same line or immediate next line)
        lines.forEachIndexed { idx, line ->
            if (idx in excludedLineIndices) return@forEachIndexed
            if (ReceiptVoucherMatcher.isFooterOrDisclaimerBoilerplate(line)) return@forEachIndexed
            val match = narrationPrefixRegex.find(line)
            if (match != null) {
                val remainder = line.substring(match.range.last + 1).trim()
                if (remainder.isNotBlank()) {
                    addCandidate(remainder)
                } else {
                    val nextLine = lines.getOrNull(idx + 1)?.trim().orEmpty()
                    if (nextLine.isNotBlank() &&
                        (idx + 1) !in excludedLineIndices &&
                        !headerOrNoiseLineRegex.containsMatchIn(nextLine) &&
                        !ReceiptVoucherMatcher.isFooterOrDisclaimerBoilerplate(nextLine)
                    ) {
                        addCandidate(nextLine)
                    }
                }
            }
        }

        // Pass 2: Unlabeled period/date-range or deduction/purpose narration lines (e.g., "01 Nov - 30 Nov 2026, 10% Govt Ded")
        if (collected.size < 2) {
            lines.forEachIndexed { idx, line ->
                if (collected.size >= 2) return@forEachIndexed
                if (idx in excludedLineIndices) return@forEachIndexed
                if (ReceiptVoucherMatcher.isFooterOrDisclaimerBoilerplate(line)) return@forEachIndexed
                if (headerOrNoiseLineRegex.containsMatchIn(line)) return@forEachIndexed
                if (dateRangePattern.containsMatchIn(line) || narrationKeywordRegex.containsMatchIn(line)) {
                    addCandidate(line)
                }
            }
        }

        return collected.take(2).joinToString(", ")
    }

    private fun buildSummary(
        documentKind: ReceiptDocumentKind,
        merchant: String,
        providerHint: String,
        refId: String,
        refKind: ReferenceIdKind,
        narrationDetails: String = "",
        invoiceOrReceiptNo: String = "",
        purchasedItemsSummary: String = ""
    ): String = buildString {
        if (refId.isNotBlank()) {
            val formattedTag = ReceiptVoucherMatcher.formatReferenceTag(refId, refKind)
            if (formattedTag.isNotBlank()) {
                append(formattedTag)
            }
        }
        if (invoiceOrReceiptNo.isNotBlank() && !contains(invoiceOrReceiptNo, ignoreCase = true)) {
            if (isNotEmpty()) append(" • ")
            append(invoiceOrReceiptNo)
        }
        val cleanNarration = ReceiptVoucherMatcher.sanitizeReceiptNoteText(narrationDetails)
        if (cleanNarration.isNotBlank()) {
            if (isNotEmpty()) append(" • ")
            append(cleanNarration)
        }
        val cleanItems = ReceiptVoucherMatcher.sanitizeReceiptNoteText(purchasedItemsSummary)
        if (cleanItems.isNotBlank() &&
            !cleanNarration.contains(cleanItems, ignoreCase = true)
        ) {
            if (isNotEmpty()) append(" • ")
            append(cleanItems)
        }
    }
}
