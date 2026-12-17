package com.example.data.model

import com.example.data.local.AccountEntity
import com.example.data.local.LoanEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import com.example.localization.AppLanguage
import kotlin.math.abs

enum class LoanCategoryKind(val categoryId: String) {
    GIVE_LOAN(LoanCategoryCodec.GIVE_LOAN_CATEGORY_ID),
    TAKE_LOAN(LoanCategoryCodec.TAKE_LOAN_CATEGORY_ID),
    LOAN_RECEIVED(LoanCategoryCodec.LOAN_RECEIVED_CATEGORY_ID),
    LOAN_REPAID(LoanCategoryCodec.LOAN_REPAID_CATEGORY_ID);

    val createsOpenLoanRecord: Boolean
        get() = this == GIVE_LOAN || this == TAKE_LOAN

    fun targetLoanType(): LoanType? = when (this) {
        GIVE_LOAN -> LoanType.OWED_TO_ME
        TAKE_LOAN -> LoanType.I_OWE
        LOAN_RECEIVED, LOAN_REPAID -> null
    }
}

data class ResolvedTransactionCategory(
    val categoryId: String?,
    val categoryLabel: String,
    val subcategoryLabel: String,
    val combinedLabel: String,
    val managedCategory: ManagedCategoryItem?,
    val loanKind: LoanCategoryKind?,
    val subcategoryId: String? = null
)

/**
 * Single source of truth for the finalized lending, borrowing, loan return, and loan repayment
 * categories, metadata tag encoding/stripping, exact managed category resolution, and automatic
 * "দেনা-পাওনা" record construction & linking.
 *
 * Behavior contract:
 * - "ধার প্রদান" ("Give Loan", EXPENSE): deducts from source wallet and automatically creates an
 *   open "পাওনা" (Receivable / OWED_TO_ME) entry under "দেনা-পাওনা".
 * - "ধার গ্রহণ" ("Take Loan", INCOME): credits selected wallet and automatically creates an
 *   open "দেনা" (Payable / I_OWE) entry under "দেনা-পাওনা".
 * - "পাওনা ফেরত" ("Loan Received", INCOME) & "ধার শোধ" ("Loan Repaid", EXPENSE): update wallet
 *   balance cleanly without auto-deleting or auto-settling due records so users settle manually.
 */
object LoanCategoryCodec {
    const val GIVE_LOAN_CATEGORY_ID = "exp_give_loan"
    const val LOAN_REPAID_CATEGORY_ID = "exp_loan_repaid"
    const val TAKE_LOAN_CATEGORY_ID = "inc_take_loan"
    const val LOAN_RECEIVED_CATEGORY_ID = "inc_loan_received"

    private val allLoanCategoryIds = setOf(
        GIVE_LOAN_CATEGORY_ID,
        LOAN_REPAID_CATEGORY_ID,
        TAKE_LOAN_CATEGORY_ID,
        LOAN_RECEIVED_CATEGORY_ID
    )

    private val tagRegex = Regex("""\s*\[loan_cat:([a-zA-Z0-9_.-]+)]""")
    private val genericCatTagRegex = Regex("""\s*\[cat_id:([a-zA-Z0-9_.-]+)]""")
    private val subcatTagRegex = Regex("""\s*\[subcat_id:([a-zA-Z0-9_.-]+)]""")
    private val recipientLineRegex = Regex(
        """(?:^|[•|\n])\s*(?:প্রাপক|ঋণদাতা|প্রেরক|To|From|Recipient|Beneficiary|Lender|Borrower)\s*[:：\-]\s*([^•|\n]+)""",
        RegexOption.IGNORE_CASE
    )
    private val genericTitlePrefixRegex = Regex(
        """^(?:ধার প্রদান|ধার গ্রহণ|পাওনা ফেরত|ধার শোধ|give loan|take loan|loan received|loan repaid)\s*[:：\-•]\s*""",
        RegexOption.IGNORE_CASE
    )

    private val genericCategoryLabels = setOf(
        "ধার প্রদান",
        "give loan",
        "ধার গ্রহণ",
        "take loan",
        "পাওনা ফেরত",
        "loan received",
        "ধার শোধ",
        "loan repaid",
        "অন্যান্য",
        "অন্যান্য খরচ",
        "অন্যান্য আয়",
        "অন্যান্য আয়",
        "other",
        "other expense",
        "other income"
    )

    private val giveLoanSubcategoryTokens = setOf(
        "give loan",
        "ধার প্রদান",
        "cash help",
        "নগদ সহায়তা",
        "নগদ সহায়তা",
        "urgent loan",
        "জরুরি ধার",
        "give loan bank / card",
        "give loan mfs",
        "bank / card",
        "ব্যাংক / কার্ড",
        "mobile banking (mfs)",
        "মোবাইল ব্যাংকিং (mfs)"
    )

    private val takeLoanSubcategoryTokens = setOf(
        "take loan",
        "ধার গ্রহণ",
        "cash received",
        "নগদ গ্রহণ",
        "urgent need",
        "জরুরি প্রয়োজন",
        "জরুরি প্রয়োজন",
        "take loan bank / card",
        "take loan mfs",
        "bank / card",
        "ব্যাংক / কার্ড",
        "mobile banking (mfs)",
        "মোবাইল ব্যাংকিং (mfs)"
    )

    private val loanReceivedSubcategoryTokens = setOf(
        "loan received",
        "পাওনা ফেরত",
        "to bank / card",
        "ব্যাংক / কার্ডে ফেরত",
        "to mfs",
        "mfs-এ ফেরত",
        "cash return",
        "নগদ ফেরত",
        "partial return",
        "আংশিক ফেরত"
    )

    private val loanRepaidSubcategoryTokens = setOf(
        "loan repaid",
        "ধার শোধ",
        "from bank / card",
        "ব্যাংক / কার্ড থেকে",
        "from mfs",
        "mfs থেকে",
        "cash repaid",
        "নগদ পরিশোধ",
        "partial repaid",
        "আংশিক পরিশোধ"
    )

    fun isLoanCategoryId(categoryId: String?): Boolean =
        categoryId != null && categoryId in allLoanCategoryIds

    fun kindForCategoryId(categoryId: String?): LoanCategoryKind? = when (categoryId) {
        GIVE_LOAN_CATEGORY_ID -> LoanCategoryKind.GIVE_LOAN
        TAKE_LOAN_CATEGORY_ID -> LoanCategoryKind.TAKE_LOAN
        LOAN_RECEIVED_CATEGORY_ID -> LoanCategoryKind.LOAN_RECEIVED
        LOAN_REPAID_CATEGORY_ID -> LoanCategoryKind.LOAN_REPAID
        else -> null
    }

    fun encode(userNote: String, categoryId: String?): String {
        val existingSubcatId = parseSubcategoryId(userNote)
        val clean = stripTag(userNote)
        val catTag = if (isLoanCategoryId(categoryId)) "[loan_cat:$categoryId]" else null
        return appendTags(clean, catTag, existingSubcatId)
    }

    private val untaggedDefaultCategoryIds = setOf(
        "exp_other",
        "inc_other",
        "trf_wallet"
    )

    /**
     * Encodes any selected [ManagedCategoryItem.id] into the transaction note so both
     * lending/borrowing categories (`[loan_cat:<id>]`) and all other specific built-in/custom
     * categories (`[cat_id:<id>]`) resolve accurately without falling back to generic "অন্যান্য" / "Other".
     * Preserves any existing `[subcat_id:<key>]` tag already present on [userNote].
     */
    fun encodeCategoryTag(userNote: String, categoryId: String?): String {
        val existingSubcatId = parseSubcategoryId(userNote)
        return encodeCategoryAndSubcategoryTags(
            userNote = userNote,
            categoryId = categoryId,
            subcategoryId = existingSubcatId
        )
    }

    /**
     * Encodes both the exact [ManagedCategoryItem.id] and [SubcategoryOption.key] into the
     * transaction note using `[loan_cat:<id>]` / `[cat_id:<id>]` and `[subcat_id:<key>]`.
     * Works identically for built-in and manually created custom categories/subcategories.
     */
    fun encodeCategoryAndSubcategoryTags(
        userNote: String,
        categoryId: String?,
        subcategoryId: String?
    ): String {
        val clean = stripTag(userNote)
        val trimmedCatId = categoryId?.trim().orEmpty()
        val catTag = when {
            trimmedCatId.isBlank() || trimmedCatId in untaggedDefaultCategoryIds -> null
            isLoanCategoryId(trimmedCatId) -> "[loan_cat:$trimmedCatId]"
            else -> "[cat_id:$trimmedCatId]"
        }
        val cleanSubId = subcategoryId
            ?.trim()
            ?.takeIf { it.isNotBlank() && it.matches(Regex("""^[a-zA-Z0-9_.-]+$""")) }
        return appendTags(clean, catTag, cleanSubId)
    }

    private fun appendTags(cleanUserNote: String, catTag: String?, subcatId: String?): String {
        val parts = mutableListOf<String>()
        if (cleanUserNote.isNotBlank()) parts += cleanUserNote
        if (!catTag.isNullOrBlank()) parts += catTag
        if (!subcatId.isNullOrBlank()) parts += "[subcat_id:$subcatId]"
        return parts.joinToString(" ").trim()
    }

    fun parseCategoryId(note: String): String? {
        val id = tagRegex.find(note)?.groupValues?.getOrNull(1)?.trim()
        return id?.takeIf { it in allLoanCategoryIds }
    }

    fun parseAnyCategoryId(note: String): String? {
        parseCategoryId(note)?.let { return it }
        return genericCatTagRegex.find(note)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    fun parseSubcategoryId(note: String): String? {
        return subcatTagRegex.find(note)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    fun stripTag(note: String): String =
        note.replace(tagRegex, "")
            .replace(genericCatTagRegex, "")
            .replace(subcatTagRegex, "")
            .trim()

    fun stripAllMetadataTags(note: String): String =
        stripTag(InvestmentReturnCodec.stripTag(note))

    /**
     * Resolves a [SubcategoryOption] on [category] using the exact persisted [taggedSubId] first,
     * then matching [rawSub] against `key`, `en`, or `bn`.
     */
    fun resolveSubcategoryOption(
        category: ManagedCategoryItem?,
        rawSub: String,
        taggedSubId: String? = null
    ): SubcategoryOption? {
        if (category == null || category.subcategories.isEmpty()) return null
        val cleanId = taggedSubId?.trim().orEmpty()
        if (cleanId.isNotBlank()) {
            category.subcategories.firstOrNull { it.key.equals(cleanId, ignoreCase = true) }?.let { return it }
        }
        val cleanSub = rawSub.trim()
        if (cleanSub.isBlank()) return null
        return category.subcategories.firstOrNull { opt ->
            opt.key.equals(cleanSub, ignoreCase = true) ||
                com.example.localization.CustomLabelLocalizationEngine.matchesAnyLabel(
                    query = cleanSub,
                    en = opt.en,
                    bn = opt.bn,
                    originalLabel = opt.originalLabel,
                    translations = opt.translations
                )
        }
    }

    fun resolveKind(
        type: TransactionType,
        title: String,
        subcategory: String,
        note: String,
        managedCategoryId: String? = null
    ): LoanCategoryKind? {
        val explicitId = managedCategoryId?.takeIf { isLoanCategoryId(it) } ?: parseCategoryId(note)
        val explicitKind = kindForCategoryId(explicitId)
        if (explicitKind != null) {
            return when {
                type == TransactionType.EXPENSE &&
                    (explicitKind == LoanCategoryKind.GIVE_LOAN || explicitKind == LoanCategoryKind.LOAN_REPAID) ->
                    explicitKind
                type == TransactionType.INCOME &&
                    (explicitKind == LoanCategoryKind.TAKE_LOAN || explicitKind == LoanCategoryKind.LOAN_RECEIVED) ->
                    explicitKind
                else -> null
            }
        }

        // If an explicit non-loan category tag exists, do not heuristically coerce into a loan category
        val explicitAnyId = managedCategoryId?.takeIf { it.isNotBlank() } ?: parseAnyCategoryId(note)
        if (explicitAnyId != null && !isLoanCategoryId(explicitAnyId)) {
            return null
        }

        val normSub = subcategory.trim().lowercase()
        val normTitle = title.trim().lowercase()

        return when (type) {
            TransactionType.EXPENSE -> when {
                normSub in giveLoanSubcategoryTokens ||
                    normTitle.contains("ধার প্রদান") ||
                    normTitle.contains("give loan") -> LoanCategoryKind.GIVE_LOAN
                normSub in loanRepaidSubcategoryTokens ||
                    normTitle.contains("ধার শোধ") ||
                    normTitle.contains("loan repaid") -> LoanCategoryKind.LOAN_REPAID
                else -> null
            }
            TransactionType.INCOME -> when {
                normSub in takeLoanSubcategoryTokens ||
                    normTitle.contains("ধার গ্রহণ") ||
                    normTitle.contains("take loan") -> LoanCategoryKind.TAKE_LOAN
                normSub in loanReceivedSubcategoryTokens ||
                    normTitle.contains("পাওনা ফেরত") ||
                    normTitle.contains("loan received") -> LoanCategoryKind.LOAN_RECEIVED
                else -> null
            }
            TransactionType.TRANSFER -> null
        }
    }

    /**
     * Builds an open [LoanEntity] when recording "ধার প্রদান" ("Give Loan") or "ধার গ্রহণ" ("Take Loan").
     * Returns null for "পাওনা ফেরত" ("Loan Received") and "ধার শোধ" ("Loan Repaid") so repayment
     * transactions only update wallet balances and never auto-delete or auto-settle due records.
     */
    fun buildAutoLoanEntity(
        kind: LoanCategoryKind,
        title: String,
        amount: Double,
        subcategory: String,
        note: String,
        account: AccountEntity,
        timestamp: Long
    ): LoanEntity? {
        val loanType = kind.targetLoanType() ?: return null
        if (amount <= 0.0 || !amount.isFinite()) return null

        val cleanUserNote = stripAllMetadataTags(note)
        val personName = resolveCounterpartyName(
            kind = kind,
            rawTitle = title,
            cleanNote = cleanUserNote,
            account = account
        )

        val accountDescriptor = buildString {
            append(account.name.trim())
            val last4 = account.accountNumberLast4.trim()
            if (last4.isNotBlank() && !account.name.contains(last4)) {
                append(" (•••• $last4)")
            }
        }.trim()

        val cleanSub = subcategory.trim()
        val noteParts = mutableListOf<String>()
        if (accountDescriptor.isNotBlank() &&
            !cleanUserNote.contains(account.name.trim(), ignoreCase = true)
        ) {
            noteParts += accountDescriptor
        }
        if (cleanSub.isNotBlank() &&
            cleanSub.lowercase() !in genericCategoryLabels &&
            !cleanSub.equals(personName, ignoreCase = true) &&
            !cleanUserNote.contains(cleanSub, ignoreCase = true)
        ) {
            noteParts += cleanSub
        }
        if (cleanUserNote.isNotBlank()) {
            noteParts += cleanUserNote
        }

        val normalizedCurrency = AppCurrency.fromCode(account.currencyCode).code
        return LoanEntity(
            personName = personName,
            loanType = loanType,
            totalAmount = amount,
            paidAmount = 0.0,
            note = noteParts.joinToString(" • "),
            dueDateMillis = null,
            createdAt = timestamp,
            currencyCode = normalizedCurrency
        )
    }

    private fun resolveCounterpartyName(
        kind: LoanCategoryKind,
        rawTitle: String,
        cleanNote: String,
        account: AccountEntity
    ): String {
        val strippedTitle = rawTitle.trim().replace(genericTitlePrefixRegex, "").trim()
        val isGenericTitle = strippedTitle.isBlank() || strippedTitle.lowercase() in genericCategoryLabels
        if (!isGenericTitle) {
            return strippedTitle
        }

        val extractedRecipient = recipientLineRegex.find(cleanNote)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        if (extractedRecipient != null) {
            return extractedRecipient
        }

        if (rawTitle.trim().isNotBlank()) {
            return rawTitle.trim()
        }
        return when (kind) {
            LoanCategoryKind.GIVE_LOAN -> "ধার প্রদান (${account.name.trim()})"
            LoanCategoryKind.TAKE_LOAN -> "ধার গ্রহণ (${account.name.trim()})"
            LoanCategoryKind.LOAN_RECEIVED -> "পাওনা ফেরত"
            LoanCategoryKind.LOAN_REPAID -> "ধার শোধ"
        }
    }

    fun helperNotice(kind: LoanCategoryKind, language: AppLanguage): String = when (kind) {
        LoanCategoryKind.GIVE_LOAN -> if (language.isBangla) {
            "দেনা-পাওনা সেকশনে স্বয়ংক্রিয়ভাবে একটি খোলা 'পাওনা' এন্ট্রি তৈরি হবে।"
        } else {
            "Automatically creates an open Receivable entry under Dues."
        }
        LoanCategoryKind.TAKE_LOAN -> if (language.isBangla) {
            "দেনা-পাওনা সেকশনে স্বয়ংক্রিয়ভাবে একটি খোলা 'দেনা' এন্ট্রি তৈরি হবে।"
        } else {
            "Automatically creates an open Payable entry under Dues."
        }
        LoanCategoryKind.LOAN_RECEIVED -> if (language.isBangla) {
            "শুধুমাত্র ওয়ালেট ব্যালেন্স আপডেট হবে; দেনা-পাওনা এন্ট্রি ম্যানুয়ালি সমন্বয় করতে পারবেন।"
        } else {
            "Updates wallet balance only; settle your Dues record manually."
        }
        LoanCategoryKind.LOAN_REPAID -> if (language.isBangla) {
            "শুধুমাত্র ওয়ালেট ব্যালেন্স আপডেট হবে; দেনা-পাওনা এন্ট্রি ম্যানুয়ালি সমন্বয় করতে পারবেন।"
        } else {
            "Updates wallet balance only; settle your Dues record manually."
        }
    }

    fun titleFieldLabel(kind: LoanCategoryKind, language: AppLanguage): String = when (kind) {
        LoanCategoryKind.GIVE_LOAN -> if (language.isBangla) {
            "প্রাপক / যাকে ধার দিচ্ছেন (নাম, অ্যাকাউন্ট বা MFS)"
        } else {
            "Recipient / Borrower (Name, Account, or MFS)"
        }
        LoanCategoryKind.TAKE_LOAN -> if (language.isBangla) {
            "ঋণদাতা / যার কাছ থেকে ধার নিচ্ছেন"
        } else {
            "Lender / Source (Name, Account, or MFS)"
        }
        LoanCategoryKind.LOAN_RECEIVED -> if (language.isBangla) {
            "যার কাছ থেকে পাওনা ফেরত পেলেন"
        } else {
            "Received From (Name / Reference)"
        }
        LoanCategoryKind.LOAN_REPAID -> if (language.isBangla) {
            "যাকে ধার শোধ করছেন"
        } else {
            "Repaid To (Name / Reference)"
        }
    }

    fun detailTitleLabel(kind: LoanCategoryKind?, language: AppLanguage): String = when (kind) {
        LoanCategoryKind.GIVE_LOAN -> if (language.isBangla) "প্রাপক / বিবরণ" else "Recipient / Description"
        LoanCategoryKind.TAKE_LOAN -> if (language.isBangla) "ঋণদাতা / বিবরণ" else "Lender / Description"
        LoanCategoryKind.LOAN_RECEIVED -> if (language.isBangla) "প্রেরক / বিবরণ" else "Received From / Description"
        LoanCategoryKind.LOAN_REPAID -> if (language.isBangla) "প্রাপক / বিবরণ" else "Repaid To / Description"
        null -> if (language.isBangla) "বিবরণ" else "Description"
    }

    fun flowClassificationLabel(
        type: TransactionType,
        loanKind: LoanCategoryKind?,
        language: AppLanguage
    ): String {
        val isBn = language.isBangla
        return when (loanKind) {
            LoanCategoryKind.GIVE_LOAN -> if (isBn) "ধার প্রদান • পাওনা তৈরি" else "Give Loan • Receivable"
            LoanCategoryKind.TAKE_LOAN -> if (isBn) "ধার গ্রহণ • দেনা তৈরি" else "Take Loan • Payable"
            LoanCategoryKind.LOAN_RECEIVED -> if (isBn) "পাওনা ফেরত • আয়" else "Loan Received • Inflow"
            LoanCategoryKind.LOAN_REPAID -> if (isBn) "ধার শোধ • পরিশোধ" else "Loan Repaid • Outflow"
            null -> when (type) {
                TransactionType.TRANSFER -> if (isBn) "পাঠানো পরিমাণ" else "Transferred Amount"
                TransactionType.INCOME -> if (isBn) "আয়" else "Income"
                TransactionType.EXPENSE -> if (isBn) "খরচ" else "Expense"
            }
        }
    }

    /**
     * Resolves the exact localized category & sub-category for any saved [TransactionEntity],
     * including lending/borrowing/due categories, expanded built-ins, renamed categories, and
     * user custom categories, so details screens and exports never falsely fall back to "অন্যান্য".
     */
    fun resolveDisplayCategory(
        tx: TransactionEntity,
        prefs: UserPrefs = UserPrefs(),
        language: AppLanguage,
        loans: List<LoanEntity> = emptyList()
    ): ResolvedTransactionCategory {
        if (tx.type == TransactionType.TRANSFER) {
            val transferLabel = if (language.isBangla) "ট্রান্সফার" else "Transfer"
            return ResolvedTransactionCategory(
                categoryId = "trf_wallet",
                categoryLabel = transferLabel,
                subcategoryLabel = "",
                combinedLabel = transferLabel,
                managedCategory = null,
                loanKind = null
            )
        }

        val activeMerged = BuiltInCategoriesCatalog.orderedMergedFor(
            type = tx.type,
            overrides = prefs.managedCategoryOverrides,
            deletedIds = prefs.deletedCategoryIds,
            savedOrder = prefs.categoryOrderFor(tx.type)
        )
        val defaultsForType = BuiltInCategoriesCatalog.defaultsFor(tx.type)
        val overridesForType = prefs.managedCategoryOverrides.filter { it.type == tx.type }

        // Build lookup preferring user's active/customized items over static defaults
        val byId = linkedMapOf<String, ManagedCategoryItem>()
        defaultsForType.forEach { byId[it.id] = it }
        overridesForType.forEach { byId[it.id] = it }
        activeMerged.forEach { byId[it.id] = it }

        val orderedPool = (activeMerged + overridesForType + defaultsForType).distinctBy { it.id }

        val taggedAnyId = parseAnyCategoryId(tx.note)
        val taggedSubcatId = parseSubcategoryId(tx.note)
        val rawSub = tx.subcategory.trim()

        var resolvedLoanKind = resolveKind(
            type = tx.type,
            title = tx.title,
            subcategory = rawSub,
            note = tx.note,
            managedCategoryId = taggedAnyId
        )

        // Legacy fallback: if untagged and stored under OTHER, check for an exact auto-created LoanEntity
        if (resolvedLoanKind == null && taggedAnyId == null && tx.category == ExpenseCategory.OTHER && loans.isNotEmpty()) {
            val expectedLoanType = when (tx.type) {
                TransactionType.EXPENSE -> LoanType.OWED_TO_ME
                TransactionType.INCOME -> LoanType.I_OWE
                TransactionType.TRANSFER -> null
            }
            if (expectedLoanType != null) {
                val exactLoan = loans.firstOrNull { loan ->
                    loan.loanType == expectedLoanType &&
                        loan.createdAt == tx.timestamp &&
                        abs(loan.totalAmount - tx.amount) < 0.01 &&
                        loan.currencyCode.equals(tx.currencyCode, ignoreCase = true)
                }
                if (exactLoan != null) {
                    resolvedLoanKind = if (tx.type == TransactionType.EXPENSE) {
                        LoanCategoryKind.GIVE_LOAN
                    } else {
                        LoanCategoryKind.TAKE_LOAN
                    }
                }
            }
        }

        val matchedCategory: ManagedCategoryItem? = run {
            // 1. Exact tagged managed category ID ([loan_cat:...] or [cat_id:...])
            taggedAnyId?.let { id -> byId[id] }?.let { return@run it }

            // 2. Investment return codec tag
            if (tx.type == TransactionType.INCOME && InvestmentReturnCodec.parseRef(tx.note) != null) {
                byId[InvestmentReturnCodec.INVESTMENT_RETURN_CATEGORY_ID]?.let { return@run it }
            }

            // 3. Resolved lending / borrowing / due kind
            resolvedLoanKind?.let { kind -> byId[kind.categoryId] }?.let { return@run it }

            // 4. Exact match of persisted subcategory ID ([subcat_id:...]) against any category's subcategories
            if (!taggedSubcatId.isNullOrBlank()) {
                orderedPool.firstOrNull { cat ->
                    cat.subcategories.any { opt -> opt.key.equals(taggedSubcatId, ignoreCase = true) }
                }?.let { return@run it }
            }

            // 5. Exact match of subcategory against a category's own en/bn/translated name (legacy single-level custom categories)
            if (rawSub.isNotBlank()) {
                orderedPool.firstOrNull { cat ->
                    com.example.localization.CustomLabelLocalizationEngine.matchesAnyLabel(
                        query = rawSub,
                        en = cat.en,
                        bn = cat.bn,
                        originalLabel = cat.originalLabel,
                        translations = cat.translations
                    )
                }?.let { return@run it }

                // 6. Exact match of subcategory against a category's SubcategoryOption entries
                val subMatches = orderedPool.filter { cat ->
                    cat.subcategories.any { opt ->
                        opt.key.equals(rawSub, ignoreCase = true) ||
                            com.example.localization.CustomLabelLocalizationEngine.matchesAnyLabel(
                                query = rawSub,
                                en = opt.en,
                                bn = opt.bn,
                                originalLabel = opt.originalLabel,
                                translations = opt.translations
                            )
                    }
                }
                subMatches.firstOrNull { it.legacyCategory == tx.category }?.let { return@run it }
                subMatches.firstOrNull()?.let { return@run it }
            }

            // 7. Match by non-OTHER legacy category
            if (tx.category != ExpenseCategory.OTHER) {
                orderedPool.firstOrNull { it.legacyCategory == tx.category }?.let { return@run it }
            }

            null
        }

        val finalLoanKind = resolvedLoanKind ?: kindForCategoryId(matchedCategory?.id)
        val categoryLabel = matchedCategory?.label(language)
            ?.takeIf { it.isNotBlank() }
            ?: tx.category.label(language)

        val matchedSubOption = resolveSubcategoryOption(
            category = matchedCategory,
            rawSub = rawSub,
            taggedSubId = taggedSubcatId
        )

        val localizedSub = when {
            matchedSubOption != null -> {
                val resolved = matchedSubOption.label(language)
                val duplicatesCategory = resolved.equals(categoryLabel, ignoreCase = true) ||
                    (matchedCategory != null && (
                        resolved.equals(matchedCategory.en, ignoreCase = true) ||
                            resolved.equals(matchedCategory.bn, ignoreCase = true)
                        ))
                if (duplicatesCategory && taggedSubcatId == null) "" else resolved
            }
            rawSub.isBlank() -> ""
            matchedCategory != null -> {
                val resolvedRawSub = com.example.localization.CustomLabelLocalizationEngine.resolveRawText(rawSub, language)
                val duplicatesCategory = rawSub.equals(categoryLabel, ignoreCase = true) ||
                    resolvedRawSub.equals(categoryLabel, ignoreCase = true) ||
                    com.example.localization.CustomLabelLocalizationEngine.matchesAnyLabel(
                        query = rawSub,
                        en = matchedCategory.en,
                        bn = matchedCategory.bn,
                        originalLabel = matchedCategory.originalLabel,
                        translations = matchedCategory.translations
                    )
                if (duplicatesCategory) "" else resolvedRawSub
            }
            else -> {
                val resolvedRawSub = com.example.localization.CustomLabelLocalizationEngine.resolveRawText(rawSub, language)
                if (resolvedRawSub.equals(categoryLabel, ignoreCase = true)) "" else resolvedRawSub
            }
        }

        val combined = listOf(categoryLabel, localizedSub)
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .joinToString(" • ")

        return ResolvedTransactionCategory(
            categoryId = matchedCategory?.id ?: taggedAnyId,
            categoryLabel = categoryLabel,
            subcategoryLabel = localizedSub,
            combinedLabel = combined.ifBlank { categoryLabel },
            managedCategory = matchedCategory,
            loanKind = finalLoanKind,
            subcategoryId = matchedSubOption?.key ?: taggedSubcatId
        )
    }

    /**
     * Finds the linked "দেনা-পাওনা" ([LoanEntity]) record associated with a lending/borrowing
     * transaction (`GIVE_LOAN` -> Receivable / `OWED_TO_ME`, `TAKE_LOAN` -> Payable / `I_OWE`).
     */
    fun findLinkedLoan(
        tx: TransactionEntity,
        loanKind: LoanCategoryKind?,
        loans: List<LoanEntity>
    ): LoanEntity? {
        if (loans.isEmpty()) return null
        val targetType = loanKind?.targetLoanType() ?: return null
        val candidates = loans.filter { loan ->
            loan.loanType == targetType &&
                abs(loan.totalAmount - tx.amount) < 0.01 &&
                loan.currencyCode.equals(tx.currencyCode, ignoreCase = true)
        }
        if (candidates.isEmpty()) return null

        // 1. Exact timestamp match (auto-created inside FinanceRepository.addTransaction)
        candidates.firstOrNull { it.createdAt == tx.timestamp }?.let { return it }

        // 2. Near-timestamp match within 60 seconds
        candidates.minByOrNull { abs(it.createdAt - tx.timestamp) }
            ?.takeIf { abs(it.createdAt - tx.timestamp) <= 60_000L }
            ?.let { return it }

        // 3. Counterparty name match against title or extracted recipient
        val cleanTitle = tx.title.trim().replace(genericTitlePrefixRegex, "").trim()
        val cleanNote = stripAllMetadataTags(tx.note)
        val extractedRecipient = recipientLineRegex.find(cleanNote)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            .orEmpty()

        return candidates.firstOrNull { loan ->
            val person = loan.personName.trim()
            person.isNotBlank() && (
                (cleanTitle.isNotBlank() && (person.equals(cleanTitle, true) || person.contains(cleanTitle, true) || cleanTitle.contains(person, true))) ||
                    (extractedRecipient.isNotBlank() && (person.equals(extractedRecipient, true) || person.contains(extractedRecipient, true) || extractedRecipient.contains(person, true)))
                )
        }
    }

    /**
     * Aggregates transactions into [CategorySpend] buckets keyed by resolved managed category ID
     * (falling back to [ExpenseCategory.name] for untagged built-ins) so custom and manually added
     * categories appear with their exact names, colors, and icons across Home, Insights, Budgets,
     * and PDF/CSV Reports instead of being lumped into generic "অন্যান্য" / "Other".
     */
    fun aggregateCategorySpend(
        transactions: List<TransactionEntity>,
        prefs: UserPrefs = UserPrefs(),
        loans: List<LoanEntity> = emptyList(),
        totalBase: Double? = null,
        amountSelector: (TransactionEntity) -> Double = { it.amount }
    ): List<CategorySpend> {
        if (transactions.isEmpty()) return emptyList()
        data class Bucket(
            val category: ExpenseCategory,
            val categoryId: String?,
            val displayEn: String?,
            val displayBn: String?,
            val accentColorArgb: Long?,
            val iconKey: String?,
            var amount: Double = 0.0
        )

        val buckets = linkedMapOf<String, Bucket>()
        var computedTotal = 0.0

        transactions.forEach { tx ->
            val amt = amountSelector(tx)
            if (amt <= 0.0 || !amt.isFinite()) return@forEach
            computedTotal += amt

            val resolvedBn = resolveDisplayCategory(
                tx = tx,
                prefs = prefs,
                language = AppLanguage.BN,
                loans = loans
            )
            val resolvedEn = resolveDisplayCategory(
                tx = tx,
                prefs = prefs,
                language = AppLanguage.EN,
                loans = loans
            )
            val managed = resolvedBn.managedCategory ?: resolvedEn.managedCategory
            val key = managed?.id ?: resolvedBn.categoryId ?: tx.category.name
            val bucket = buckets.getOrPut(key) {
                Bucket(
                    category = managed?.legacyCategory ?: tx.category,
                    categoryId = managed?.id ?: resolvedBn.categoryId,
                    displayEn = managed?.en?.takeIf { it.isNotBlank() } ?: resolvedEn.categoryLabel.takeIf { it.isNotBlank() },
                    displayBn = managed?.bn?.takeIf { it.isNotBlank() } ?: resolvedBn.categoryLabel.takeIf { it.isNotBlank() },
                    accentColorArgb = managed?.accentColor?.let { color ->
                        ((color.alpha * 255f).toInt().toLong() shl 24) or
                            ((color.red * 255f).toInt().toLong() shl 16) or
                            ((color.green * 255f).toInt().toLong() shl 8) or
                            (color.blue * 255f).toInt().toLong()
                    },
                    iconKey = managed?.iconKey
                )
            }
            bucket.amount += amt
        }

        val denom = (totalBase ?: computedTotal).takeIf { it > 0.0 } ?: computedTotal
        return buckets.values
            .sortedByDescending { it.amount }
            .map { b ->
                CategorySpend(
                    category = b.category,
                    amount = b.amount,
                    share = if (denom > 0.0) (b.amount / denom).toFloat() else 0f,
                    categoryId = b.categoryId,
                    displayLabelEn = b.displayEn,
                    displayLabelBn = b.displayBn,
                    accentColorArgb = b.accentColorArgb,
                    iconKey = b.iconKey
                )
            }
    }
}

/**
 * Structured representation of the human-readable fields stored inside a transaction note
 * after stripping internal metadata tags (`[cat_id:...]`, `[subcat_id:...]`, `[loan_cat:...]`, etc.).
 */
data class TransactionNoteParts(
    val recipient: String = "",
    val referenceId: String = "",
    val fee: String = "",
    val userNote: String = ""
) {
    val isEmpty: Boolean
        get() = recipient.isBlank() && referenceId.isBlank() && fee.isBlank() && userNote.isBlank()
}

/**
 * Shared parser and canonical composer for transaction notes across Manual Entry, Edit,
 * AI Receipt Scan, and Transaction Details ("লেনদেনের বিবরণ").
 *
 * Canonical ordering contract:
 * 1. Recipient / Destination Account/MFS FIRST
 * 2. Reference / TrxID SECOND (always after Recipient)
 * 3. Fee / Charge (optional)
 * 4. Description / Purpose / Note LAST
 */
object TransactionNoteCodec {
    private val segmentSplitRegex = Regex("""\s*(?:•|\||\n)\s*""")
    private val recipientPrefixRegex = Regex(
        """^(?:প্রাপক|গন্তব্য|প্রাপক\s*/\s*গন্তব্য|To|Recipient|Beneficiary|Destination)\s*[:：\-]\s*(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val pureRefPrefixRegex = Regex(
        """^(?:Ref(?:erence)?|রেফারেন্স)\s*[:：\-]\s*(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val trxIdPrefixRegex = Regex(
        """^(?:Trx\s*ID|Txn\s*ID|Tx\s*ID|Transaction\s*ID|UTR|RRN)\s*[:：\-]\s*(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val voucherIdPrefixRegex = Regex(
        """^(?:Invoice|Bill|Voucher|Receipt\s*No\.?|রসিদ\s*নং)\s*(?:[:：#\-]\s*|\s*#\s*)(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val explicitRefPrefixCheck = Regex(
        """^(?:Ref(?:erence)?|Trx\s*ID|Txn\s*ID|Tx\s*ID|Transaction\s*ID|UTR|RRN|Invoice|Bill|Voucher|Receipt|রেফারেন্স|রসিদ)\s*(?:[:：#\-]|#)""",
        RegexOption.IGNORE_CASE
    )
    private val feePrefixRegex = Regex(
        """^(?:ফি|চার্জ|Fee|Charge|Service\s*Charge)\s*[:：\-]\s*(.+)$""",
        RegexOption.IGNORE_CASE
    )

    fun parse(rawNote: String): TransactionNoteParts {
        val clean = LoanCategoryCodec.stripAllMetadataTags(rawNote).trim()
        if (clean.isBlank()) return TransactionNoteParts()

        val recipients = mutableListOf<String>()
        val references = mutableListOf<String>()
        val fees = mutableListOf<String>()
        val notes = mutableListOf<String>()

        clean.split(segmentSplitRegex)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { segment ->
                val recipientMatch = recipientPrefixRegex.matchEntire(segment)
                if (recipientMatch != null) {
                    val value = recipientMatch.groupValues[1].trim()
                    if (value.isNotBlank() && recipients.none { it.equals(value, ignoreCase = true) }) {
                        recipients += value
                    }
                    return@forEach
                }

                val pureRefMatch = pureRefPrefixRegex.matchEntire(segment)
                if (pureRefMatch != null) {
                    val value = pureRefMatch.groupValues[1].trim()
                    if (value.isNotBlank() && references.none { it.equals(value, ignoreCase = true) }) {
                        references += value
                    }
                    return@forEach
                }

                val trxMatch = trxIdPrefixRegex.matchEntire(segment)
                if (trxMatch != null) {
                    val value = trxMatch.groupValues[1].trim()
                    if (value.isNotBlank() && references.none { it.equals(value, ignoreCase = true) }) {
                        references += value
                    }
                    return@forEach
                }

                val voucherMatch = voucherIdPrefixRegex.matchEntire(segment)
                if (voucherMatch != null) {
                    val full = segment.trim()
                    if (full.isNotBlank() && references.none { it.equals(full, ignoreCase = true) }) {
                        references += full
                    }
                    return@forEach
                }

                val feeMatch = feePrefixRegex.matchEntire(segment)
                if (feeMatch != null) {
                    val value = feeMatch.groupValues[1].trim()
                    if (value.isNotBlank() && fees.none { it.equals(value, ignoreCase = true) }) {
                        fees += value
                    }
                    return@forEach
                }

                if (notes.none { it.equals(segment, ignoreCase = true) }) {
                    notes += segment
                }
            }

        return TransactionNoteParts(
            recipient = recipients.joinToString(" • "),
            referenceId = references.joinToString(" • "),
            fee = fees.joinToString(" • "),
            userNote = notes.joinToString(" • ")
        )
    }

    /**
     * Composes human-readable note fields in canonical order:
     * Recipient FIRST -> Reference / TrxID SECOND -> Fee -> User Note / Purpose.
     */
    fun compose(
        recipient: String = "",
        referenceId: String = "",
        fee: String = "",
        userNote: String = "",
        language: AppLanguage = AppLanguage.BN,
        preferTrxIdPrefix: Boolean = false
    ): String {
        val isBn = language.isBangla
        val parts = mutableListOf<String>()

        val cleanRecipient = recipient.trim()
            .replace(Regex("""^(?:প্রাপক|গন্তব্য|To|Recipient|Beneficiary)\s*[:：\-]\s*""", RegexOption.IGNORE_CASE), "")
            .trim()
        if (cleanRecipient.isNotBlank()) {
            parts += if (isBn) "প্রাপক: $cleanRecipient" else "To: $cleanRecipient"
        }

        val cleanRef = referenceId.trim()
        if (cleanRef.isNotBlank()) {
            val formattedRef = if (explicitRefPrefixCheck.containsMatchIn(cleanRef)) {
                cleanRef
            } else if (preferTrxIdPrefix) {
                "TrxID: $cleanRef"
            } else {
                "Ref: $cleanRef"
            }
            if (parts.none { it.contains(cleanRef, ignoreCase = true) }) {
                parts += formattedRef
            }
        }

        val cleanFee = fee.trim()
            .replace(Regex("""^(?:ফি|চার্জ|Fee|Charge)\s*[:：\-]\s*""", RegexOption.IGNORE_CASE), "")
            .trim()
        if (cleanFee.isNotBlank()) {
            parts += if (isBn) "ফি: $cleanFee" else "Fee: $cleanFee"
        }

        val cleanNote = userNote.trim()
        if (cleanNote.isNotBlank()) {
            val deduplicated = cleanNote.split(segmentSplitRegex)
                .map { it.trim() }
                .filter { seg ->
                    seg.isNotBlank() &&
                        (cleanRecipient.isBlank() || !seg.equals(cleanRecipient, ignoreCase = true)) &&
                        (cleanRef.isBlank() || !seg.equals(cleanRef, ignoreCase = true)) &&
                        parts.none { existing -> existing.equals(seg, ignoreCase = true) }
                }
                .joinToString(" • ")
            if (deduplicated.isNotBlank()) {
                parts += deduplicated
            }
        }

        return parts.joinToString(" • ")
    }
}

