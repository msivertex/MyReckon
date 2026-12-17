package com.example.data.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.os.Build
import android.util.Log
import com.example.data.model.AppCurrency
import com.example.data.model.ExpenseCategory
import com.example.data.model.GroundingSource
import com.example.data.model.ReceiptDocumentKind
import com.example.data.model.ReceiptScanResult
import com.example.data.model.ReceiptTransferFlow
import com.example.data.model.SearchGroundingResult
import com.example.data.model.TransactionType
import com.example.data.model.VoiceParsedTransaction
import com.example.data.support.CustomerSupportEngine
import com.example.data.support.SupportChatMessage
import com.example.data.support.SupportSender
import com.example.localization.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FirebaseAIException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "AiScanningService"

data class SupportAiReply(
    val replyText: String,
    val needsHumanEscalation: Boolean = false,
    val suggestedFollowUps: List<String> = emptyList()
)

data class TtsAudioPayload(
    val audioBytes: ByteArray,
    val mimeType: String
)

/**
 * Firebase AI Logic service powering Amar Hisab's smart receipt/voucher/screenshot scanner,
 * voice/text transaction parser, support assistant, and financial Q&A.
 *
 * Uses primary model `gemini-4-hydrogen` (`ThinkingLevel.LOW`) with transient-only failover
 * to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) and streaming collection (`generateContentStream`).
 */
class GeminiAiService {

    companion object {
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private const val MAX_OUTPUT_TOKENS = 4096
        private const val MAX_IMAGE_DIM = 2048
    }

    private val receiptResponseSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "documentKind" to Schema.enumeration(
                    values = listOf("BANK_TRANSFER_SLIP", "RETAIL_DINING_EXPENSE", "SALE_INCOME_RECEIPT"),
                    description = "High-level receipt archetype."
                ),
                "transferFlow" to Schema.enumeration(
                    values = listOf(
                        "BANK_TO_BANK",
                        "BANK_TO_MFS",
                        "MFS_TO_MFS",
                        "MFS_CASH_OUT",
                        "MFS_CASH_IN",
                        "MFS_BANGLA_QR",
                        "MFS_ADD_MONEY",
                        "MFS_PAY_BILL",
                        "INTERNATIONAL_REMITTANCE",
                        "RETAIL_DINING_BILL",
                        "SALE_INCOME_VOUCHER",
                        "GENERAL_SLIP"
                    ),
                    description = "Specific payment or transfer flow detected on the receipt/slip/screenshot."
                ),
                "transactionType" to Schema.enumeration(
                    values = listOf("EXPENSE", "INCOME", "TRANSFER"),
                    description = "Accounting direction for the user's ledger."
                ),
                "merchantName" to Schema.string("Store, restaurant, bank, MFS, beneficiary, recipient, or buyer/customer name."),
                "amount" to Schema.double("Final payable/transferred principal total amount in the source currency."),
                "feeAmount" to Schema.double("Separate fee, charge, commission, or VAT/service fee if listed separately; otherwise 0."),
                "currencyCode" to Schema.string("ISO-4217 currency code using strict priority: (1) currency symbol/code printed directly next to the total amount (always trust the printed symbol even if it disagrees with the bank's home country); (2) if no symbol/code is printed near the amount, infer from the source bank/MFS/payment provider when it clearly belongs to one country worldwide (e.g., DBBL/Sonali/Trust Bank/bKash/Nagad -> BDT, KFH/Gulf Bank/NBK -> KWD, Al Rajhi/stc pay -> SAR, ENBD -> AED, Maybank -> MYR, SBI/Paytm -> INR, Barclays/Monzo -> GBP, Chase/Zelle -> USD, etc.); (3) default user currency only when neither (1) nor (2) identifies the currency."),
                "currencyPrintedNextToAmount" to Schema.boolean("True ONLY when an explicit currency symbol or ISO code (e.g., ৳, Tk, BDT, KD, KWD, SAR, $, €, £, ₹, RM) is visibly printed directly next to the total/transfer amount; false when no currency symbol/code is printed near the amount."),
                "destinationCurrencyCode" to Schema.string("Payout currency for international remittance (e.g., BDT), or empty string if domestic."),
                "destinationAmount" to Schema.double("Payout amount in destination currency for cross-border remittance; otherwise 0."),
                "exchangeRate" to Schema.double("FX conversion rate printed on remittance slip; otherwise 0."),
                "sourceCountryCode" to Schema.string("2-letter ISO origin country code for remittance (e.g. KW, SA, US, AE), or empty."),
                "destinationCountryCode" to Schema.string("2-letter ISO destination country code for remittance (e.g. BD), or empty."),
                "providerHint" to Schema.string("Source bank, card issuer, MFS wallet, or remittance service (e.g., bKash, Nagad, Rocket, City Bank, DBBL, KFH, Al Rajhi, Wise, Western Union)."),
                "paymentChannelLabel" to Schema.string("Rail or channel label such as BEFTN, NPSB, RTGS, Bangla QR, Cash Out, Cash In, Send Money, SWIFT, POS Card, or empty."),
                "accountLast4Hint" to Schema.string("Last 4 digits of source card or account number if visible, else empty."),
                "sourceAccountHint" to Schema.string("Exact full UNMASKED source account, card, wallet, or mobile number as printed on the slip (never mask visible digits), or empty."),
                "destinationAccountHint" to Schema.string("Full UNMASKED receiver/beneficiary details from anywhere on the slip including Receiver's Information/Beneficiary/Recipient/To blocks (receiver name, bank, branch, and account/MFS number), or empty."),
                "recipientNameOrNumber" to Schema.string("Full unmasked receiver/beneficiary name, bank, branch, account/MFS number, or buyer/payer name from the Receiver/Beneficiary/To block."),
                "referenceId" to Schema.string("Exact Reference No or TrxID value WITHOUT label prefix, or empty."),
                "referenceType" to Schema.enumeration(
                    values = listOf("TRX_ID", "REF", "NONE"),
                    description = "Use TRX_ID for TrxID/Transaction ID, REF for Reference No/Approval Code, NONE if absent."
                ),
                "invoiceOrReceiptNo" to Schema.string("Invoice, Bill, Order, or Receipt number if present, else empty."),
                "detectedDirectionKeyword" to Schema.string("Exact short action phrase visible on slip (e.g., Cash Out, Bangla QR, Send Money, Bank to bKash, Remittance, Sales Invoice)."),
                "category" to Schema.enumeration(
                    values = listOf(
                        "FOOD_DINING",
                        "GROCERIES",
                        "RENT_UTILITIES",
                        "TRANSPORT",
                        "SHOPPING",
                        "HEALTH",
                        "ENTERTAINMENT",
                        "SALARY_INCOME",
                        "TRANSFER",
                        "OTHER"
                    ),
                    description = "Fallback standard category enum."
                ),
                "suggestedCategoryLabel" to Schema.string("Best matching category name from the user's provided category list (including custom categories) or empty."),
                "suggestedSubcategory" to Schema.string("Best matching subcategory name for this transaction, or empty."),
                "dateLabel" to Schema.string("Exact printed transaction date and time from Date/Time/Transaction lines in 'yyyy-MM-dd HH:mm:ss' or 'yyyy-MM-dd HH:mm' format; 'yyyy-MM-dd' if no time; 'Today' ONLY if no date is printed anywhere on the slip."),
                "narrationPurpose" to Schema.string("Real narration, purpose, remarks, billing period, or deduction note printed on the slip (e.g. '01 Nov - 30 Nov 2026, 10% Govt Ded'). Leave EMPTY '' if none is printed; NEVER copy footer disclaimers like '*Applicable fee will be deducted', terms, helpline, or electronically generated notices."),
                "purchasedItemsSummary" to Schema.string("Concise comma-separated items bought or sold on retail/restaurant/sales invoices, else empty."),
                "itemsSummary" to Schema.string("Clean concise note summary excluding any footer disclaimers, fee notices, terms, or helpline text; empty string if no real narration or items are printed.")
            ),
            optionalProperties = listOf(
                "feeAmount",
                "currencyPrintedNextToAmount",
                "destinationCurrencyCode",
                "destinationAmount",
                "exchangeRate",
                "sourceCountryCode",
                "destinationCountryCode",
                "providerHint",
                "paymentChannelLabel",
                "accountLast4Hint",
                "sourceAccountHint",
                "destinationAccountHint",
                "recipientNameOrNumber",
                "referenceId",
                "referenceType",
                "invoiceOrReceiptNo",
                "detectedDirectionKeyword",
                "suggestedCategoryLabel",
                "suggestedSubcategory",
                "narrationPurpose",
                "purchasedItemsSummary",
                "itemsSummary"
            )
        )
    }

    private val voiceResponseSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Short concise transaction title."),
                "amount" to Schema.double("Numeric transaction amount."),
                "currencyCode" to Schema.string("ISO currency code such as BDT, KWD, SAR, AED, QAR, MYR, USD, EUR, GBP, INR."),
                "type" to Schema.enumeration(listOf("EXPENSE", "INCOME", "TRANSFER")),
                "category" to Schema.enumeration(
                    listOf(
                        "FOOD_DINING", "GROCERIES", "RENT_UTILITIES", "TRANSPORT",
                        "SHOPPING", "HEALTH", "ENTERTAINMENT", "SALARY_INCOME", "TRANSFER", "OTHER"
                    )
                ),
                "accountHint" to Schema.string("Source or primary wallet/bank name, or empty."),
                "toAccountHint" to Schema.string("Destination wallet/bank name for transfers, or empty."),
                "note" to Schema.string("Short optional note, or empty.")
            ),
            optionalProperties = listOf("accountHint", "toAccountHint", "note")
        )
    }

    private val supportResponseSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "replyText" to Schema.string("Helpful, concise, step-by-step response in Bengali."),
                "needsHumanEscalation" to Schema.boolean("True ONLY if user reports a bug/account issue not solvable via guidance."),
                "suggestedFollowUps" to Schema.array(
                    items = Schema.string(),
                    description = "Up to 2 short suggested follow-up question labels."
                )
            ),
            optionalProperties = listOf("suggestedFollowUps")
        )
    }

    private val labelTranslationSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "items" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "id" to Schema.string("Exact input item ID."),
                            "hasClearMeaning" to Schema.boolean("True ONLY when the label has a clear, accurate standard meaning suitable for translation. False for personal names, proper nouns, shop/brand names, or ambiguous slang."),
                            "en" to Schema.string("Step 1: Concise, natural canonical English meaning (pivot). Empty if hasClearMeaning is false."),
                            "bn" to Schema.string("Step 2: Concise, natural Bengali (বাংলা) translation derived from the canonical English meaning, with no repeated words. Empty if hasClearMeaning is false."),
                            "hi" to Schema.string("Step 2: Concise, natural Hindi (हिन्दी) translation derived from the canonical English meaning, with no repeated or duplicated words. Empty if hasClearMeaning is false."),
                            "ar" to Schema.string("Step 2: Concise, natural Arabic (العربية) translation derived from the canonical English meaning, with no repeated words. Empty if hasClearMeaning is false."),
                            "ur" to Schema.string("Step 2: Concise, natural Urdu (اردو) translation derived from the canonical English meaning, with no repeated words. Empty if hasClearMeaning is false."),
                            "extraCode" to Schema.string("Active target language code if requested beyond en/bn/hi/ar/ur."),
                            "extraLabel" to Schema.string("Concise, natural translation for extraCode derived from the canonical English meaning, with no repeated words. Empty if not requested or hasClearMeaning is false.")
                        ),
                        optionalProperties = listOf("en", "bn", "hi", "ar", "ur", "extraCode", "extraLabel")
                    ),
                    description = "Resolved label meanings using an English-meaning-first canonical pivot pipeline."
                )
            )
        )
    }

    private fun buildJsonModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            temperature = 0.1f
            maxOutputTokens = MAX_OUTPUT_TOKENS
            responseMimeType = "application/json"
            responseSchema = schema
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun buildTextModel(
        modelName: String,
        level: ThinkingLevel
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            temperature = 0.2f
            maxOutputTokens = MAX_OUTPUT_TOKENS
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val receiptPrimaryModel: GenerativeModel by lazy {
        buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, receiptResponseSchema)
    }
    private val receiptFallbackModel: GenerativeModel by lazy {
        buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, receiptResponseSchema)
    }

    private val voicePrimaryModel: GenerativeModel by lazy {
        buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, voiceResponseSchema)
    }
    private val voiceFallbackModel: GenerativeModel by lazy {
        buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, voiceResponseSchema)
    }

    private val supportPrimaryModel: GenerativeModel by lazy {
        buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, supportResponseSchema)
    }
    private val supportFallbackModel: GenerativeModel by lazy {
        buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, supportResponseSchema)
    }

    private val searchPrimaryModel: GenerativeModel by lazy {
        buildTextModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }
    private val searchFallbackModel: GenerativeModel by lazy {
        buildTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val translationPrimaryModel: GenerativeModel by lazy {
        buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, labelTranslationSchema)
    }
    private val translationFallbackModel: GenerativeModel by lazy {
        buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, labelTranslationSchema)
    }

    private fun isTransientFailure(e: Throwable): Boolean {
        if (e is TimeoutCancellationException ||
            e is RequestTimeoutException ||
            e is QuotaExceededException
        ) {
            return true
        }
        val msg = buildString {
            append(e.message.orEmpty())
            append(' ')
            append(e.cause?.message.orEmpty())
        }.lowercase()
        // Never failover on App Check / auth / bad request / client errors
        if (msg.contains("400") || msg.contains("401") || msg.contains("403") ||
            msg.contains("app check") || msg.contains("appcheck") ||
            msg.contains("attestation") || msg.contains("invalid_argument") ||
            msg.contains("permission_denied")
        ) {
            return false
        }
        if (e is ServerException || e is FirebaseAIException) {
            return msg.contains("429") || msg.contains("500") || msg.contains("502") ||
                msg.contains("503") || msg.contains("504") ||
                msg.contains("unavailable") || msg.contains("overloaded") ||
                msg.contains("resource_exhausted") || msg.contains("timeout")
        }
        return false
    }

    private suspend fun collectStream(model: GenerativeModel, input: Content): String {
        val sb = StringBuilder()
        model.generateContentStream(input).collect { chunk ->
            chunk.text?.let { sb.append(it) }
        }
        return sb.toString().trim()
    }

    private suspend fun generateWithFailover(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        input: Content
    ): String {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                collectStream(primary, input)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; switching to fallback model", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                throw e
            }
            Log.w(TAG, "Transient failure on primary model (${e.javaClass.simpleName}); switching to fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            collectStream(fallback, input)
        }
    }

    /**
     * Multimodal AI receipt/slip/voucher/screenshot analysis via Firebase AI Logic.
     * Accurately identifies Bank-to-Bank, Bank-to-MFS, MFS-to-MFS (Cash Out, Cash In, Send Money,
     * Bangla QR, Add Money, Pay Bill), International/Cross-Border Remittance from any country,
     * Retail/Shopping/Dining bills, and Sales/Income vouchers.
     */
    suspend fun analyzeReceiptImage(
        bitmap: Bitmap,
        language: AppLanguage,
        customCategoryHints: List<String> = emptyList(),
        availableAccountsSummary: List<String> = emptyList(),
        allCategoriesSummary: List<String> = emptyList(),
        defaultCurrencyCode: String = "BDT"
    ): ReceiptScanResult = withContext(Dispatchers.IO) {
        val scaledBitmap = scaleBitmapForVision(bitmap)

        val customCatBlock = if (customCategoryHints.isNotEmpty()) {
            "User's custom categories (match these with highest priority when applicable): ${customCategoryHints.joinToString(", ")}"
        } else {
            ""
        }
        val allCategoriesBlock = if (allCategoriesSummary.isNotEmpty()) {
            "User's active categories & subcategories: ${allCategoriesSummary.take(28).joinToString(" | ")}"
        } else {
            ""
        }
        val accountsBlock = if (availableAccountsSummary.isNotEmpty()) {
            "User's saved wallets/banks/cards: ${availableAccountsSummary.take(14).joinToString(", ")}"
        } else {
            ""
        }

        val prompt = """
            You are an expert multilingual financial document, receipt, bank/MFS transfer slip, remittance voucher, and screenshot analyzer.
            Read EVERY visible detail in the image (English, Bangla, Arabic, or mixed text, printed receipts, POS slips, mobile banking screenshots, bank app screenshots, QR receipts, exchange house remittance receipts, or sales invoices).

            $accountsBlock
            $customCatBlock
            $allCategoriesBlock
            Default user currency if none printed: $defaultCurrencyCode.

            STEP 1 — CLASSIFY EXACT FLOW (`transferFlow`), ARCHETYPE (`documentKind`), AND DIRECTION (`transactionType`):
            - `BANK_TO_BANK`: Interbank or own-bank transfer (BEFTN, NPSB, RTGS, EFT, SWIFT domestic, bank-to-bank wire/account transfer, credit card bill from bank, govt deduction bank debit advice). `documentKind` = BANK_TRANSFER_SLIP.
            - `BANK_TO_MFS`: Transfer from any bank app/card to bKash, Nagad, Rocket, Upay, Tap, OK Wallet, mCash, etc., or MFS Add Money from Bank/Card. `documentKind` = BANK_TRANSFER_SLIP.
            - `MFS_TO_MFS`: Send Money / wallet-to-wallet transfer between MFS accounts (bKash, Nagad, Rocket, Upay, Binimoy, etc.). `documentKind` = BANK_TRANSFER_SLIP.
            - `MFS_CASH_OUT`: bKash/Nagad/Rocket/Upay Cash Out (Agent or ATM). `transactionType` = EXPENSE (or TRANSFER if clearly own cash withdrawal), `documentKind` = BANK_TRANSFER_SLIP.
            - `MFS_CASH_IN`: bKash/Nagad/Rocket/Upay Cash In / Received Money. `transactionType` = INCOME, `documentKind` = BANK_TRANSFER_SLIP.
            - `MFS_BANGLA_QR`: Bangla QR / Merchant QR payment via MFS or Bank app. `transactionType` = EXPENSE, `documentKind` = BANK_TRANSFER_SLIP.
            - `MFS_ADD_MONEY`: Add Money into MFS wallet. `transactionType` = INCOME (or TRANSFER if both user bank & MFS are in user's wallets), `documentKind` = BANK_TRANSFER_SLIP.
            - `MFS_PAY_BILL`: Utility bill payment (DESCO, DPDC, WASA, Titas, internet, mobile recharge) via MFS/Bank. `transactionType` = EXPENSE, `documentKind` = BANK_TRANSFER_SLIP.
            - `INTERNATIONAL_REMITTANCE`: Cross-border / international money transfer from ANY country (e.g., Kuwait KWD, Saudi SAR, UAE AED, Qatar QAR, Malaysia MYR, USA USD, UK GBP, Europe EUR, Singapore SGD, etc., via Al Muzaini, Al Ansari, Western Union, MoneyGram, Wise, Remitly, TapTap Send, stc pay, KFH, NBK, Al Rajhi, ENBD, BEC, NEC, SWIFT, etc.). Extract source currency & principal `amount`, `feeAmount`, `destinationCurrencyCode`, `destinationAmount`, `exchangeRate`, `sourceCountryCode`, `destinationCountryCode`. `documentKind` = BANK_TRANSFER_SLIP.
            - `RETAIL_DINING_BILL`: Restaurant, cafe, supermarket, grocery, pharmacy, retail shop, POS card receipt. `transactionType` = EXPENSE, `documentKind` = RETAIL_DINING_EXPENSE.
            - `SALE_INCOME_VOUCHER`: Sales invoice issued to a buyer/customer ("Sold To", "Buyer", "Payment Received", "বিক্রয় রসিদ", salary slip, payslip, freelance invoice paid). `transactionType` = INCOME, `documentKind` = SALE_INCOME_RECEIPT.
            - If BOTH source account AND destination account clearly match two DIFFERENT accounts from the user's saved wallets/banks list above (own-account transfer), set `transactionType` = TRANSFER.

            STEP 2 — ACCURATE CURRENCY & TOTAL CALCULATION:
            - Extract the FINAL PAYABLE / TRANSFERRED PRINCIPAL `amount` in `currencyCode` (NEVER subtotal, discount, tendered cash, change due, or remaining account balance).
            - If a separate charge/fee/commission is printed (e.g. bKash Cash Out charge ৳18.50, remittance fee KD 1.500), put principal in `amount` and fee in `feeAmount` (do NOT double-count fee inside `amount`). If only one grand total is printed with tax/VAT already included, put that grand total in `amount` and `0` in `feeAmount`.
            - CURRENCY DETECTION PRIORITY ORDER (STRICT — APPLY IN THIS EXACT ORDER):
              1. PRINTED SYMBOL/CODE NEXT TO THE TOTAL AMOUNT (HIGHEST PRIORITY): First detect `currencyCode` from the currency symbol or ISO code printed directly next to the total/transfer amount (`BDT` for ৳/Tk/Taka/BDT/টাকা, `KWD` for KD/KWD/د.ك/দিনার, `SAR` for SR/ر.س, `AED` for Dhs/د.إ, `QAR`, `OMR`, `BHD`, `MYR` for RM, `SGD` for S$, `USD` for $, `EUR` for €, `GBP` for £, `INR` for ₹, or any other ISO-4217 code/symbol). Check `৳`/BDT BEFORE KWD. When a currency symbol/code is printed next to the amount, set `currencyPrintedNextToAmount` = true and ALWAYS trust that printed symbol — NEVER let a KWD/KD mention elsewhere on the slip, the bank's home country, the user's saved accounts, or the default currency override a printed currency symbol next to the amount.
              2. BANK / MFS / PAYMENT PROVIDER NAME (WHEN NO SYMBOL IS PRINTED NEXT TO THE AMOUNT): Only when NO currency symbol or code is printed near the total amount, set `currencyPrintedNextToAmount` = false and infer `currencyCode` from the source bank, MFS, or payment provider identified on the receipt mapped to that country's currency — for ANY supported country/currency worldwide whenever the provider clearly belongs to one country (e.g., Dutch-Bangla/DBBL/NexusPay/Sonali/Trust Bank/BRAC/Islami Bank/bKash/Nagad/Rocket/Upay -> BDT; Kuwait Finance House/KFH/Gulf Bank/NBK/Boubyan/KNET -> KWD; Al Rajhi/SNB/stc pay/mada -> SAR; Emirates NBD/FAB/ADCB -> AED; QNB/Doha Bank -> QAR; Bank Muscat -> OMR; BenefitPay -> BHD; Maybank/CIMB/Touch 'n Go/DuitNow -> MYR; DBS/OCBC/PayNow -> SGD; SBI/HDFC/ICICI/Paytm/PhonePe/UPI -> INR; Barclays/Monzo/Lloyds -> GBP; Chase/Bank of America/Zelle/Venmo -> USD; TD Canada Trust/Interac -> CAD; CommBank/Westpac -> AUD; Deutsche Bank/BNP Paribas/Intesa Sanpaolo -> EUR; and likewise for every other single-country bank/MFS worldwide). Do NOT force a single country's currency for multi-country/global providers (e.g., PayPal, Wise, Revolut, HSBC, Western Union, Apple Pay, Google Pay).
              3. USER DEFAULT CURRENCY (LAST RESORT): Use `$defaultCurrencyCode` ONLY when neither (1) a printed currency symbol/code next to the amount nor (2) a single-country bank/MFS/payment provider identifies the currency.

            STEP 3 — COMPLETE FIELD EXTRACTION & CATEGORY/SUBCATEGORY MATCHING:
            - Scan the ENTIRE slip from top to bottom (including lower sections) for `Receiver's Information`, `Beneficiary`, `Recipient`, `Credit Account`, or `To` blocks. Extract receiver name, receiver bank, branch, and full UNMASKED account/MFS number into `recipientNameOrNumber` and `destinationAccountHint` (e.g. `"Md. Rahim Uddin • Sonali Bank • Motijheel Branch • 0100234567891"`).
            - Extract `providerHint` (source bank/MFS/exchange name), `paymentChannelLabel` (e.g., BEFTN, NPSB, Bangla QR, Cash Out, Send Money, Bank to bKash, SWIFT, POS), `accountLast4Hint`, and `sourceAccountHint`. Always preserve the FULL UNMASKED source/destination account or MFS mobile number exactly as printed (e.g. `bKash 01992639898` or full A/C number; never hide visible digits with stars).
            - Extract `referenceId` WITHOUT prefix ("OWS100139031117", "BKA9X42Q1M") and set `referenceType` strictly to `REF` (for Reference No / Ref / Approval Code) or `TRX_ID` (for TrxID / Transaction ID) or `NONE`.
            - Extract exact printed transaction date & time (prioritizing values next to `Date`, `Time`, `Date & Time`, `Transaction Date`, `তারিখ`, `সময়` labels, including formats like `15-Dec-2026 07:35 AM`, `15 Dec 2026 at 07:35 AM`, or Bengali digits) into `dateLabel` in `yyyy-MM-dd HH:mm:ss` or `yyyy-MM-dd HH:mm` format; preserve exact hour & minute. Return `Today` ONLY if no date is printed anywhere on the slip.
            - Extract `narrationPurpose` ONLY for real printed narration, purpose, remarks, billing period, or explicit deduction note (e.g. "01 Nov - 30 Nov 2026, 10% Govt Ded", "Family Support"), and `purchasedItemsSummary` for retail/dining/sales bills. NEVER put footer boilerplate or disclaimers (such as "*Applicable fee will be deducted", terms & conditions, helpline numbers, "electronically generated", "no signature required", or thank-you messages) into `narrationPurpose` or `itemsSummary`; if no real narration/purpose is printed, leave `narrationPurpose` and `itemsSummary` empty `""`.
            - Pick `suggestedCategoryLabel` and `suggestedSubcategory` from the user's active categories/custom categories whenever there is a semantic match (e.g., "Govt Ded" -> "সরকারি কর্তন।", restaurant -> Food & Dining / Restaurant, remittance -> Family & Remittance / Home Remittance).
            - Output text fields cleanly in ${if (language == AppLanguage.BN) "Bangla where natural while preserving printed English names, Ref/TrxID, and numbers verbatim" else "English while preserving printed names, Ref/TrxID, and numbers verbatim"}.
        """.trimIndent()

        val input = content {
            image(scaledBitmap)
            text(prompt)
        }

        val rawJson = generateWithFailover(
            primary = receiptPrimaryModel,
            fallback = receiptFallbackModel,
            input = input
        )
        if (rawJson.isBlank()) {
            throw IllegalStateException("AI scanning returned an empty response.")
        }

        parseReceiptJson(rawJson, defaultCurrencyCode)
    }

    internal fun parseReceiptJson(rawJson: String, defaultCurrencyCode: String): ReceiptScanResult {
        val json = JSONObject(extractJsonObject(rawJson))

        val amount = optFlexibleDouble(json, "amount")
        val feeAmount = optFlexibleDouble(json, "feeAmount")
        val destinationCurrencyRaw = json.optString("destinationCurrencyCode").trim()
        val destinationCurrencyCode = if (destinationCurrencyRaw.isNotBlank()) {
            ReceiptVoucherMatcher.normalizeCurrencyCode(destinationCurrencyRaw, "BDT")
        } else {
            ""
        }
        val destinationAmount = optFlexibleDouble(json, "destinationAmount")
        val exchangeRate = optFlexibleDouble(json, "exchangeRate")
        val sourceCountryCode = json.optString("sourceCountryCode").trim().uppercase().take(3)
        val destinationCountryCode = json.optString("destinationCountryCode").trim().uppercase().take(3)

        val providerHintRaw = json.optString("providerHint").trim()
        val destinationAccountHintRaw = json.optString("destinationAccountHint").trim()
        val recipientNameOrNumberRaw = json.optString("recipientNameOrNumber").trim()
        val combinedDestination = ReceiptVoucherMatcher.combineRecipientAndDestination(
            recipientNameOrNumber = recipientNameOrNumberRaw,
            destinationAccountHint = destinationAccountHintRaw
        )
        val merchant = json.optString("merchantName").trim()
            .ifBlank { recipientNameOrNumberRaw }
            .ifBlank { destinationAccountHintRaw }
            .ifBlank { providerHintRaw }
            .ifBlank { "Receipt" }

        val providerHint = providerHintRaw
        val paymentChannelLabel = json.optString("paymentChannelLabel").trim()
        val accountLast4Hint = json.optString("accountLast4Hint").trim()
        val sourceAccountHint = json.optString("sourceAccountHint").trim()

        // Currency priority:
        // (1) Currency symbol/code printed next to the total amount (always wins, even if bank country disagrees)
        // (2) Source bank / MFS / payment provider mapped to its country's currency across all supported countries
        // (3) User's default currency only when neither (1) nor (2) identifies the currency
        val rawCurrency = json.optString("currencyCode").trim()
        val currencyPrintedNextToAmount = if (json.has("currencyPrintedNextToAmount")) {
            json.optBoolean("currencyPrintedNextToAmount", true)
        } else {
            rawCurrency.isNotBlank()
        }
        val normalizedExplicitCurrency = ReceiptVoucherMatcher.normalizeCurrencyCodeOrNull(rawCurrency)
        val providerInferredCurrency = ReceiptVoucherMatcher.inferCurrencyFromProvider(
            providerHint = providerHint,
            sourceAccountHint = sourceAccountHint,
            merchantName = merchant
        )
        val isGlobalMultiCountry = ReceiptVoucherMatcher.isKnownGlobalMultiCountryProvider(
            providerHint,
            sourceAccountHint,
            merchant
        )
        val currencyCode = when {
            currencyPrintedNextToAmount && normalizedExplicitCurrency != null -> normalizedExplicitCurrency
            providerInferredCurrency != null -> providerInferredCurrency
            !isGlobalMultiCountry && normalizedExplicitCurrency != null -> normalizedExplicitCurrency
            else -> AppCurrency.fromCode(defaultCurrencyCode).code
        }

        val destinationAccountHint = combinedDestination
        val recipientNameOrNumber = recipientNameOrNumberRaw.ifBlank { destinationAccountHint }
        val narrationPurpose = ReceiptVoucherMatcher.sanitizeReceiptNoteText(
            json.optString("narrationPurpose").trim()
        )
        val invoiceOrReceiptNo = json.optString("invoiceOrReceiptNo").trim()
        val purchasedItemsSummary = ReceiptVoucherMatcher.sanitizeReceiptNoteText(
            json.optString("purchasedItemsSummary").trim()
        )
        val detectedKeyword = json.optString("detectedDirectionKeyword").trim()
        val suggestedCategoryLabel = json.optString("suggestedCategoryLabel").trim()
        val suggestedSubcategory = json.optString("suggestedSubcategory").trim()
        val itemsSummaryRaw = ReceiptVoucherMatcher.sanitizeReceiptNoteText(
            json.optString("itemsSummary").trim()
        )
        val modelTypeRaw = json.optString("transactionType").trim()
        val modelKindRaw = json.optString("documentKind").trim()
        val modelFlowRaw = json.optString("transferFlow").trim()

        val rawRefId = ReceiptVoucherMatcher.stripReferencePrefix(json.optString("referenceId").trim())
        val rawRefType = json.optString("referenceType").trim().takeUnless { it.equals("NONE", ignoreCase = true) }.orEmpty()
        val fallbackExtractedRef = if (rawRefId.isBlank()) {
            ReceiptVoucherMatcher.extractReferenceInfo("$itemsSummaryRaw $narrationPurpose $merchant")
        } else {
            null
        }
        val effectiveRefId = rawRefId.ifBlank { fallbackExtractedRef?.id.orEmpty() }
        val resolvedRefKind = ReceiptVoucherMatcher.resolveReferenceKind(
            referenceId = effectiveRefId,
            explicitType = rawRefType.ifBlank { fallbackExtractedRef?.kind?.name.orEmpty() },
            providerHint = providerHint,
            contextText = "$itemsSummaryRaw $narrationPurpose $paymentChannelLabel"
        )
        val effectiveRefType = if (effectiveRefId.isNotBlank()) resolvedRefKind.name else ""

        val txType = if (modelTypeRaw.equals("TRANSFER", ignoreCase = true)) {
            TransactionType.TRANSFER
        } else {
            ReceiptVoucherMatcher.classifyTransactionDirection(
                detectedKeyword = "$detectedKeyword $paymentChannelLabel",
                merchantName = merchant,
                itemsSummary = "$itemsSummaryRaw $narrationPurpose $purchasedItemsSummary $invoiceOrReceiptNo",
                modelTypeRaw = modelTypeRaw
            )
        }

        val documentKind = ReceiptVoucherMatcher.classifyReceiptDocumentKind(
            rawText = "$merchant $itemsSummaryRaw $narrationPurpose $purchasedItemsSummary $detectedKeyword $paymentChannelLabel $invoiceOrReceiptNo",
            transactionType = txType,
            providerHint = providerHint,
            referenceId = effectiveRefId,
            sourceAccountHint = sourceAccountHint,
            destinationAccountHint = destinationAccountHint,
            modelKindRaw = modelKindRaw
        )

        val transferFlow = ReceiptVoucherMatcher.classifyTransferFlow(
            rawText = "$merchant $itemsSummaryRaw $narrationPurpose $detectedKeyword $paymentChannelLabel $invoiceOrReceiptNo",
            documentKind = documentKind,
            transactionType = txType,
            providerHint = providerHint,
            sourceAccountHint = sourceAccountHint,
            destinationAccountHint = destinationAccountHint.ifBlank { recipientNameOrNumber },
            sourceCurrencyCode = currencyCode,
            destinationCurrencyCode = destinationCurrencyCode,
            exchangeRate = exchangeRate,
            modelFlowRaw = modelFlowRaw
        )

        val finalDocumentKind = if (transferFlow.isBankOrTransferSlip) {
            ReceiptDocumentKind.BANK_TRANSFER_SLIP
        } else {
            documentKind
        }

        val catName = json.optString("category", "OTHER")
        val fallbackCategory = when (txType) {
            TransactionType.INCOME -> ExpenseCategory.SALARY_INCOME
            TransactionType.TRANSFER -> ExpenseCategory.TRANSFER
            TransactionType.EXPENSE -> ExpenseCategory.OTHER
        }
        val category = runCatching { ExpenseCategory.valueOf(catName) }.getOrDefault(fallbackCategory)

        val dateLabel = json.optString("dateLabel", "Today").ifBlank { "Today" }
        val timestampMillis = ReceiptVoucherMatcher.parseReceiptTimestamp(dateLabel)

        val enrichedSummary = buildString {
            if (effectiveRefId.isNotBlank()) {
                val tag = ReceiptVoucherMatcher.formatReferenceTag(effectiveRefId, resolvedRefKind)
                if (tag.isNotBlank() && !itemsSummaryRaw.contains(effectiveRefId, ignoreCase = true)) {
                    append(tag)
                }
            }
            if (invoiceOrReceiptNo.isNotBlank() &&
                !contains(invoiceOrReceiptNo, ignoreCase = true) &&
                !itemsSummaryRaw.contains(invoiceOrReceiptNo, ignoreCase = true)
            ) {
                if (isNotEmpty()) append(" • ")
                append(invoiceOrReceiptNo)
            }
            if (narrationPurpose.isNotBlank() &&
                !contains(narrationPurpose, ignoreCase = true) &&
                !itemsSummaryRaw.contains(narrationPurpose, ignoreCase = true)
            ) {
                if (isNotEmpty()) append(" • ")
                append(narrationPurpose)
            }
            if (itemsSummaryRaw.isNotBlank()) {
                if (isNotEmpty()) append(" • ")
                append(itemsSummaryRaw)
            } else if (purchasedItemsSummary.isNotBlank() &&
                !contains(purchasedItemsSummary, ignoreCase = true)
            ) {
                if (isNotEmpty()) append(" • ")
                append(purchasedItemsSummary)
            }
            if (destinationCurrencyCode.isNotBlank() && destinationAmount > 0.0 &&
                !contains(destinationCurrencyCode, ignoreCase = true)
            ) {
                if (isNotEmpty()) append(" • ")
                append("$destinationCurrencyCode ${"%.2f".format(destinationAmount)}")
                if (exchangeRate > 0.0) {
                    append(" (@${"%.2f".format(exchangeRate)})")
                }
            }
        }

        return ReceiptScanResult(
            merchantName = merchant,
            amountBdt = amount,
            category = category,
            dateLabel = dateLabel,
            itemsSummary = enrichedSummary,
            transactionType = txType,
            feeAmount = feeAmount,
            currencyCode = currencyCode,
            providerHint = providerHint,
            accountLast4Hint = accountLast4Hint,
            referenceId = effectiveRefId,
            referenceType = effectiveRefType,
            timestampMillis = timestampMillis,
            detectedDirectionKeyword = detectedKeyword.ifBlank { paymentChannelLabel },
            isLocalFallback = false,
            managedCategoryLabel = suggestedCategoryLabel,
            documentKind = finalDocumentKind,
            sourceAccountHint = sourceAccountHint,
            destinationAccountHint = destinationAccountHint.ifBlank { recipientNameOrNumber },
            narrationPurpose = narrationPurpose,
            invoiceOrReceiptNo = invoiceOrReceiptNo,
            purchasedItemsSummary = purchasedItemsSummary,
            transferFlow = transferFlow,
            suggestedSubcategory = suggestedSubcategory,
            sourceCountryCode = sourceCountryCode,
            destinationCountryCode = destinationCountryCode,
            destinationCurrencyCode = destinationCurrencyCode,
            destinationAmount = destinationAmount,
            exchangeRate = exchangeRate,
            recipientNameOrNumber = recipientNameOrNumber,
            paymentChannelLabel = paymentChannelLabel
        )
    }

    /**
     * Parses a spoken or typed Bangla/English/Banglish transaction utterance via Firebase AI Logic.
     */
    suspend fun parseVoiceOrTextEntry(
        utterance: String,
        language: AppLanguage,
        availableAccountNames: List<String> = emptyList(),
        defaultCurrencyCode: String = "BDT"
    ): VoiceParsedTransaction = withContext(Dispatchers.IO) {
        val accountsContext = if (availableAccountNames.isNotEmpty()) {
            "User's existing wallets/banks: ${availableAccountNames.joinToString(", ")}."
        } else {
            ""
        }
        val prompt = """
            You are a personal finance transaction parser for Bangladeshi & expat users (Bangla, English, and Banglish).
            Parse this transaction utterance: "$utterance"
            $accountsContext
            Default currency if none stated: $defaultCurrencyCode.

            Rules:
            - Transfer phrases ("ট্রান্সফার", "পাঠিয়েছি", "সরালাম", "from X to Y", "X থেকে Y তে") => type = TRANSFER, accountHint = source wallet, toAccountHint = destination wallet.
            - Income phrases ("বেতন", "পেয়েছি", "ঢুকেছে", "আয়", "ক্যাশ ইন", "salary", "received", "bonus", "refund") => type = INCOME.
            - Expense phrases ("খরচ", "কিনেছি", "দিয়েছি", "খেয়েছি", "বিল", "spent", "paid", "bought", "cash out") => type = EXPENSE.
            - Detect ISO currencyCode (BDT, KWD, SAR, AED, QAR, MYR, USD, EUR, GBP, INR).
            - Keep title short and natural in ${if (language == AppLanguage.BN) "Bangla" else "English"}.
        """.trimIndent()

        val rawJson = generateWithFailover(
            primary = voicePrimaryModel,
            fallback = voiceFallbackModel,
            input = content { text(prompt) }
        )
        if (rawJson.isBlank()) {
            throw IllegalStateException("AI voice parser returned an empty response.")
        }

        val json = JSONObject(extractJsonObject(rawJson))
        val title = json.optString("title", utterance.take(40)).ifBlank { utterance.take(40) }
        val amount = json.optDouble("amount", 0.0).coerceAtLeast(0.0)
        val currencyCode = ReceiptVoucherMatcher.normalizeCurrencyCode(
            json.optString("currencyCode"),
            defaultCurrencyCode
        )
        val type = runCatching {
            TransactionType.valueOf(json.optString("type", "EXPENSE"))
        }.getOrDefault(TransactionType.EXPENSE)
        val category = runCatching {
            ExpenseCategory.valueOf(json.optString("category", "OTHER"))
        }.getOrDefault(
            when (type) {
                TransactionType.INCOME -> ExpenseCategory.SALARY_INCOME
                TransactionType.TRANSFER -> ExpenseCategory.TRANSFER
                TransactionType.EXPENSE -> ExpenseCategory.OTHER
            }
        )
        val accountHint = json.optString("accountHint", "")
        val toAccountHint = json.optString("toAccountHint", "")
        val note = json.optString("note", "")

        VoiceParsedTransaction(
            title = title,
            amountBdt = amount,
            type = type,
            category = category,
            accountHint = accountHint,
            currencyCode = currencyCode,
            toAccountHint = toAccountHint,
            note = note,
            isLocalFallback = false
        )
    }

    /**
     * AI-powered Customer Support assistant grounded in Amar Hisab's feature set.
     */
    suspend fun askCustomerSupport(
        userMessage: String,
        recentHistory: List<SupportChatMessage>,
        hasAttemptedTroubleshooting: Boolean
    ): SupportAiReply = withContext(Dispatchers.IO) {
        val conversationSummary = recentHistory.takeLast(6).joinToString("\n") { msg ->
            val role = if (msg.sender == SupportSender.USER) "User" else "Assistant"
            "$role: ${msg.text.take(220)}"
        }

        val prompt = """
            ${CustomerSupportEngine.AMAR_HISAB_SYSTEM_KNOWLEDGE}

            Previous troubleshooting attempted: $hasAttemptedTroubleshooting
            Recent chat context:
            ${conversationSummary.ifBlank { "(New conversation)" }}

            User question: "$userMessage"
            Answer in clear, polite, concise Bengali (বাংলা) using short numbered steps when giving instructions.
            Set needsHumanEscalation = true ONLY if the user explicitly reports a broken bug, data loss, or requests live human support after troubleshooting.
        """.trimIndent()

        val rawJson = generateWithFailover(
            primary = supportPrimaryModel,
            fallback = supportFallbackModel,
            input = content { text(prompt) }
        )
        if (rawJson.isBlank()) {
            throw IllegalStateException("Support AI returned an empty response.")
        }
        val json = JSONObject(extractJsonObject(rawJson))
        val replyText = json.optString("replyText").ifBlank { json.optString("answer") }.trim()
            .ifBlank { throw IllegalStateException("Support AI answer was blank.") }
        val needsEscalation = json.optBoolean("needsHumanEscalation", false)
        val followUpsJson = json.optJSONArray("suggestedFollowUps")
        val followUps = buildList {
            if (followUpsJson != null) {
                for (i in 0 until followUpsJson.length()) {
                    val item = followUpsJson.optString(i).trim()
                    if (item.isNotBlank()) add(item)
                }
            }
        }.take(2)
        SupportAiReply(
            replyText = replyText,
            needsHumanEscalation = needsEscalation,
            suggestedFollowUps = followUps
        )
    }

    /**
     * Financial market & rates guidance assistant via Firebase AI Logic.
     */
    suspend fun askFinancialSearch(
        query: String,
        language: AppLanguage
    ): SearchGroundingResult = withContext(Dispatchers.IO) {
        val langInstruction = if (language == AppLanguage.BN) {
            "Answer concisely and clearly in Bengali (বাংলা) using BDT (৳) where relevant. Keep it practical for Bangladesh & expat personal finance."
        } else {
            "Answer concisely and clearly in English using BDT (৳) where relevant. Keep it practical for Bangladesh & expat personal finance."
        }

        val prompt = """
            $langInstruction
            User question: $query
        """.trimIndent()

        val answer = generateWithFailover(
            primary = searchPrimaryModel,
            fallback = searchFallbackModel,
            input = content { text(prompt) }
        ).ifBlank {
            if (language == AppLanguage.BN) {
                "এই মুহূর্তে তথ্য পাওয়া যায়নি।"
            } else {
                "No market details available right now."
            }
        }

        SearchGroundingResult(
            answer = answer,
            searchQueries = emptyList(),
            sources = emptyList<GroundingSource>()
        )
    }

    /**
     * Background online meaning detection and English-pivot translation for user-created
     * categories, sub-categories, and custom finance labels.
     *
     * Never forces inaccurate translations: if a label is a proper noun, personal name, or has
     * no clear standard equivalent, returns `hasClearMeaning = false` so the caller safely keeps
     * the user's original saved text.
     */
    suspend fun translateCustomFinanceLabels(
        items: List<Pair<String, String>>,
        activeLanguage: AppLanguage
    ): Map<String, com.example.localization.OnlineLabelTranslation> = withContext(Dispatchers.IO) {
        val cleanItems = items
            .map { (id, text) -> id.trim() to text.trim() }
            .filter { (id, text) -> id.isNotBlank() && text.length >= 2 }
            .take(12)
        if (cleanItems.isEmpty()) return@withContext emptyMap()

        val activeCode = activeLanguage.code.lowercase(java.util.Locale.ROOT)
        val extraTargetLine = if (activeCode !in setOf("en", "bn", "hi", "ar", "ur")) {
            "Also populate extraCode=\"$activeCode\" and extraLabel in ${activeLanguage.englishName} (${activeLanguage.nativeName}) derived strictly from the canonical English meaning when hasClearMeaning is true."
        } else {
            "Leave extraCode and extraLabel empty."
        }

        val itemsBlock = cleanItems.joinToString("\n") { (id, text) ->
            "- id=\"$id\" | label=\"${text.replace("\"", "'")}\""
        }

        val prompt = """
            You localize user-entered personal finance labels — including main categories, sub-categories (উপ-খাত), investment/business sectors, wallet/account names, savings goals, and manual finance entries.
            Follow a strict TWO-STEP ENGLISH-MEANING-FIRST pipeline for each input item (whether typed in Bengali, English, Hindi, Arabic, Urdu, or regional phrasing):
            STEP 1 (Canonical English Meaning First):
               - Decide if the label has a clear, accurate financial, business, or everyday concept meaning.
               - Set hasClearMeaning=true ONLY if an accurate, natural meaning exists (e.g., "সরকারি কর্তন" -> "Government deductions", "১০% সরকারি কর্তন" -> "10% Government deductions", "পোল্ট্রি খামার" -> "Poultry Farm", "জরুরি সঞ্চয়" -> "Emergency Savings", "হজ ফান্ড" -> "Hajj Fund", "দোকানের ক্যাশ" -> "Shop Cash").
               - Set hasClearMeaning=false for personal names (e.g. "Tahmid", "রহিম ভাই"), specific shop/brand/bank names (e.g. "Money Bag", "Rahim Store", "রহিম স্টোর"), random codes/abbreviations with unclear meaning, or anything where translation would be forced or inaccurate.
               - Fix the single most accurate, concise canonical English meaning in "en" FIRST.
            STEP 2 (Target Languages From Canonical English):
               - Using that exact canonical English meaning in "en" as the sole source, produce clean, idiomatic, concise translations in Bengali ("bn"), Hindi ("hi"), Arabic ("ar"), and Urdu ("ur").
               - CRITICAL QUALITY CHECK: NEVER repeat or duplicate any word or phrase in any output (e.g. NEVER output "सरकारी कटौती कटौती" or "बचत बचत" or "भत्ता (भत्ता)"). Each label must read naturally in a single clean script.
               - Preserve any numeric, percentage, or 3-letter currency code modifiers cleanly (e.g. "(BDT)", "(KWD)", "10%"), using ASCII digits for English/Hindi/Arabic/Urdu and Bengali digits for Bengali.
               - Keep every label concise (1-4 words) like a clean finance app label.
               - $extraTargetLine

            Input items:
            $itemsBlock
        """.trimIndent()

        return@withContext try {
            val raw = generateWithFailover(
                primary = translationPrimaryModel,
                fallback = translationFallbackModel,
                input = content { text(prompt) }
            )
            parseLabelTranslationJson(raw)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Log.d("GeminiAiService", "Background custom label translation skipped: ${e.message}")
            emptyMap()
        }
    }

    internal fun parseLabelTranslationJson(
        raw: String
    ): Map<String, com.example.localization.OnlineLabelTranslation> {
        val jsonStr = extractJsonObject(raw)
        if (jsonStr.isBlank()) return emptyMap()
        val root = runCatching { JSONObject(jsonStr) }.getOrNull() ?: return emptyMap()
        val arr = root.optJSONArray("items") ?: return emptyMap()
        val out = linkedMapOf<String, com.example.localization.OnlineLabelTranslation>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isBlank()) continue
            val clear = obj.optBoolean("hasClearMeaning", false)
            if (!clear) {
                out[id] = com.example.localization.OnlineLabelTranslation(
                    id = id,
                    hasClearMeaning = false
                )
                continue
            }
            val en = com.example.localization.CustomLabelLocalizationEngine.sanitizeTranslatedLabel(obj.optString("en"))
            val bn = com.example.localization.CustomLabelLocalizationEngine.sanitizeTranslatedLabel(obj.optString("bn"))
            val hi = com.example.localization.CustomLabelLocalizationEngine.sanitizeTranslatedLabel(obj.optString("hi"))
            val ar = com.example.localization.CustomLabelLocalizationEngine.sanitizeTranslatedLabel(obj.optString("ar"))
            val ur = com.example.localization.CustomLabelLocalizationEngine.sanitizeTranslatedLabel(obj.optString("ur"))
            val extraCode = obj.optString("extraCode").trim().lowercase(java.util.Locale.ROOT)
            val extraLabel = com.example.localization.CustomLabelLocalizationEngine.sanitizeTranslatedLabel(obj.optString("extraLabel"))
            if (en.isBlank()) {
                out[id] = com.example.localization.OnlineLabelTranslation(
                    id = id,
                    hasClearMeaning = false
                )
                continue
            }
            val map = linkedMapOf<String, String>()
            map["en"] = en
            if (bn.isNotBlank()) map["bn"] = bn
            if (hi.isNotBlank()) map["hi"] = hi
            if (ar.isNotBlank()) map["ar"] = ar
            if (ur.isNotBlank()) map["ur"] = ur
            if (extraCode.isNotBlank() && extraLabel.isNotBlank()) {
                map[extraCode] = extraLabel
            }
            out[id] = com.example.localization.OnlineLabelTranslation(
                id = id,
                hasClearMeaning = true,
                canonicalEnglish = en,
                translations = map
            )
        }
        return out
    }

    /**
     * Built-in cloud TTS hook kept compatible with [VoiceSummarySpeechEngine] fallback driver.
     * Android's native on-device TextToSpeech engine handles voice playback cleanly in all languages.
     */
    suspend fun generateBriefingTts(
        @Suppress("UNUSED_PARAMETER") summaryScript: String
    ): TtsAudioPayload = withContext(Dispatchers.IO) {
        throw IllegalStateException("On-device native voice playback is active.")
    }

    private fun optFlexibleDouble(json: JSONObject, key: String): Double {
        val raw = json.opt(key) ?: return 0.0
        val parsed = when (raw) {
            is Number -> raw.toDouble()
            is String -> {
                val cleaned = ReceiptVoucherMatcher.toAsciiDigits(raw)
                    .replace(",", "")
                    .replace(Regex("[^0-9.]"), "")
                cleaned.toDoubleOrNull() ?: 0.0
            }
            else -> 0.0
        }
        return if (parsed.isFinite() && parsed > 0.0) parsed else 0.0
    }

    private fun scaleBitmapForVision(bitmap: Bitmap): Bitmap {
        // Ensure software ARGB_8888 bitmap (never HARDWARE) so SDK JPEG compression never fails
        val software = if ((Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) ||
            bitmap.config != Bitmap.Config.ARGB_8888
        ) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bitmap
        }
        val opaque = if (software.hasAlpha()) {
            val out = Bitmap.createBitmap(software.width, software.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawColor(AndroidColor.WHITE)
            canvas.drawBitmap(software, 0f, 0f, null)
            out
        } else {
            software
        }
        val maxSide = max(opaque.width, opaque.height)
        if (maxSide <= MAX_IMAGE_DIM) return opaque
        val ratio = MAX_IMAGE_DIM.toFloat() / maxSide.toFloat()
        val targetW = (opaque.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (opaque.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(opaque, targetW, targetH, true)
    }

    private fun extractJsonObject(raw: String): String {
        val cleaned = raw
            .replace("```json", "", ignoreCase = true)
            .replace("```", "")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        return if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
    }
}
