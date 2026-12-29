package com.example.data.model

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.CategoryBudgetEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPreferencesRepository
import kotlinx.coroutines.flow.first

data class MigratedCategoryPrefs(
    val managedCategoryOverrides: List<ManagedCategoryItem>,
    val deletedCategoryIds: Set<String>,
    val categoryOrderExpense: List<String>,
    val categoryOrderIncome: List<String>,
    val categoryOrderTransfer: List<String>,
    val changed: Boolean
)

/**
 * Idempotent migration engine for upgrading legacy default categories, category orders,
 * deleted IDs, category budgets, and historical transactions to the approved Batch 1
 * 45-category catalog (12 Income, 24 Expense, 9 Transfer) without duplicating old defaults,
 * deleting transaction history, breaking wallet reversal math, or touching custom categories.
 */
object CategorySystemMigrator {

    const val CURRENT_SCHEMA_VERSION: Int = 2

    val LEGACY_OBSOLETE_BUILTIN_IDS: Set<String> = setOf(
        "exp_utilities_bills",
        "exp_family_remittance",
        "exp_charity_gifts",
        LoanCategoryCodec.GIVE_LOAN_CATEGORY_ID,
        LoanCategoryCodec.LOAN_REPAID_CATEGORY_ID,
        "inc_bonus",
        LoanCategoryCodec.TAKE_LOAN_CATEGORY_ID,
        LoanCategoryCodec.LOAN_RECEIVED_CATEGORY_ID,
        "trf_bank",
        "trf_mfs"
    )

    private val obsoleteDefaultTargetId: Map<String, String> = mapOf(
        "exp_utilities_bills" to "exp_housing_rent",
        "exp_family_remittance" to "exp_family",
        "exp_charity_gifts" to "exp_donation_sadaqah",
        LoanCategoryCodec.GIVE_LOAN_CATEGORY_ID to LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID,
        LoanCategoryCodec.LOAN_REPAID_CATEGORY_ID to LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID,
        "inc_bonus" to "inc_salary",
        LoanCategoryCodec.TAKE_LOAN_CATEGORY_ID to LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID,
        LoanCategoryCodec.LOAN_RECEIVED_CATEGORY_ID to LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID,
        "trf_bank" to "trf_wallet",
        "trf_mfs" to "trf_wallet"
    )

    private data class LegacyBuiltInSnapshotMeta(
        val oldEnNames: Set<String>,
        val oldBnNames: Set<String>,
        val oldSubKeys: Set<String>
    )

    private val legacyBuiltInMetaById: Map<String, LegacyBuiltInSnapshotMeta> = mapOf(
        "exp_food_dining" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Food & Dining"),
            oldBnNames = setOf("খাবার ও ডাইনিং"),
            oldSubKeys = setOf("Lunch / Dinner", "Tea & Snacks", "Food Delivery", "Cafe & Coffee", "Snacks", "দুপুরের/রাতের খাবার", "চা ও নাস্তা", "ফুড ডেলিভারি", "ক্যাফে ও কফি")
        ),
        "exp_groceries" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Groceries", "Groceries & Market"),
            oldBnNames = setOf("বাজার ও গ্রোসারি", "কাঁচাবাজার ও গ্রোসারি"),
            oldSubKeys = setOf("Vegetables & Fruits", "Meat & Fish", "Super Shop", "Daily Essentials", "শাকসবজি ও ফল", "মাছ ও মাংস", "সুপার শপ", "নিত্যপ্রয়োজনীয়")
        ),
        "exp_housing_rent" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Housing & Rent", "Rent & Housing"),
            oldBnNames = setOf("বাসা ভাড়া", "বাসা ভাড়া", "আবাসন ও ভাড়া"),
            oldSubKeys = setOf("House Rent", "Room / Mess Rent", "Service Charge", "Maintenance", "বাসা ভাড়া", "রুম / মেস ভাড়া", "সার্ভিস চার্জ", "মেরামত")
        ),
        "exp_utilities_bills" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Utilities & Bills"),
            oldBnNames = setOf("ইউটিলিটি ও বিল"),
            oldSubKeys = setOf("Electricity", "Gas & Water", "Wi-Fi & Internet", "Mobile Recharge", "বিদ্যুৎ বিল", "গ্যাস ও পানি", "ওয়াইফাই ও ইন্টারনেট", "মোবাইল রিচার্জ")
        ),
        "exp_transport" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Transport", "Transport & Commute"),
            oldBnNames = setOf("যাতায়াত", "যাতায়াত", "যাতায়াত ও পরিবহন"),
            oldSubKeys = setOf("Rickshaw / CNG", "Bus / Metro / Train", "Ride Share", "Fuel & Parking", "রিকশা / সিএনজি", "বাস / মেট্রো / ট্রেন", "রাইড শেয়ার", "জ্বালানি ও পার্কিং")
        ),
        "exp_family_remittance" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Family & Remittance"),
            oldBnNames = setOf("পরিবার ও রেমিট্যান্স"),
            oldSubKeys = setOf("Parents & Family", "Send Home", "Education & Tuition", "Household Support", "মা-বাবা ও পরিবার", "দেশে পাঠানো", "পড়াশোনা ও টিউশন", "পারিবারিক সহায়তা")
        ),
        "exp_health" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Health & Medical"),
            oldBnNames = setOf("স্বাস্থ্য ও চিকিৎসা"),
            oldSubKeys = setOf("Medicine", "Doctor Visit", "Lab & Tests", "Hospital / Clinic", "ঔষধ", "ডাক্তার ভিজিট", "ল্যাব ও টেস্ট", "হাসপাতাল / ক্লিনিক")
        ),
        "exp_shopping" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Shopping", "Shopping & Apparel"),
            oldBnNames = setOf("কেনাকাটা", "কেনাকাটা ও পোশাক"),
            oldSubKeys = setOf("Clothes & Fashion", "Electronics & Gadgets", "Shoes & Accessories", "Home & Decor", "পোশাক ও ফ্যাশন", "ইলেকট্রনিক্স ও গ্যাজেট", "জুতা ও এক্সেসরিজ", "ঘর সাজানো")
        ),
        "exp_subscriptions" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Subscriptions & Digital", "Subscriptions", "Entertainment"),
            oldBnNames = setOf("সাবস্ক্রিপশন ও ডিজিটাল", "সাবস্ক্রিপশন", "বিনোদন"),
            oldSubKeys = setOf("Streaming & OTT", "Cloud & Apps", "Software & AI", "Games & Entertainment", "স্ট্রিমিং ও OTT", "ক্লাউড ও অ্যাপ", "সফটওয়্যার ও AI", "গেম ও বিনোদন")
        ),
        "exp_travel" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Travel & Vacation", "Travel"),
            oldBnNames = setOf("ভ্রমণ ও ছুটি", "ভ্রমণ"),
            oldSubKeys = setOf("Flight & Tickets", "Hotel & Resort", "Tour & Outing", "Visa & Passport", "ফ্লাইট ও টিকেট", "হোটেল ও রিসোর্ট", "ট্যুর ও আউটিং", "ভিসা ও পাসপোর্ট")
        ),
        "exp_charity_gifts" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Charity & Gifts"),
            oldBnNames = setOf("দান ও উপহার"),
            oldSubKeys = setOf("Donation & Zakat", "Sadaqah & Fitra", "Gifts & Salami", "Helping Others", "দান ও যাকাত", "সদকা ও ফিতরা", "উপহার ও সালামি", "সহযোগিতা")
        ),
        LoanCategoryCodec.GIVE_LOAN_CATEGORY_ID to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Give Loan"),
            oldBnNames = setOf("ধার প্রদান"),
            oldSubKeys = setOf("Bank / Card", "Mobile Banking (MFS)", "Cash Help", "Urgent Loan", "ব্যাংক / কার্ড", "মোবাইল ব্যাংকিং (MFS)", "নগদ সহায়তা", "জরুরি ধার")
        ),
        LoanCategoryCodec.LOAN_REPAID_CATEGORY_ID to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Loan Repaid"),
            oldBnNames = setOf("ধার শোধ"),
            oldSubKeys = setOf("From Bank / Card", "From MFS", "Cash Repaid", "Partial Repaid", "ব্যাংক / কার্ড থেকে", "MFS থেকে", "নগদ পরিশোধ", "আংশিক পরিশোধ")
        ),
        "exp_other" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Other", "Other Expense", "Other Expenses"),
            oldBnNames = setOf("অন্যান্য", "অন্যান্য খরচ"),
            oldSubKeys = setOf("Miscellaneous", "Bank Fees", "Other", "বিবিধ", "ব্যাংক ফি", "অন্যান্য")
        ),
        "inc_salary" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Salary", "Salary & Allowances"),
            oldBnNames = setOf("বেতন", "বেতন ও ভাতা"),
            oldSubKeys = setOf("Monthly Salary", "Allowance", "Overtime", "মাসিক বেতন", "ভাতা", "ওভারটাইম")
        ),
        "inc_bonus" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Bonus & Incentives"),
            oldBnNames = setOf("বোনাস ও ইনসেনটিভ"),
            oldSubKeys = setOf("Festival Bonus", "Performance Bonus", "Commission", "উৎসব বোনাস", "পারফরম্যান্স বোনাস", "কমিশন")
        ),
        "inc_business" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Business & Side Income", "Business"),
            oldBnNames = setOf("ব্যবসা ও সাইড ইনকাম", "ব্যবসা"),
            oldSubKeys = setOf("Sales & Revenue", "Freelance Project", "Consulting", "Shop Income", "বিক্রি ও আয়", "ফ্রিল্যান্স প্রজেক্ট", "কনসাল্টিং", "দোকান আয়")
        ),
        InvestmentReturnCodec.INVESTMENT_RETURN_CATEGORY_ID to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Investment Return", "Investment Income"),
            oldBnNames = setOf("বিনিয়োগ রিটার্ন", "বিনিয়োগ রিটার্ন", "বিনিয়োগ থেকে আয়"),
            oldSubKeys = setOf("Business Profit", "Dividend", "Profit Share", "Quarterly / Monthly Return", "ব্যবসায়িক লাভ", "লভ্যাংশ", "মুনাফার অংশ", "মাসিক/ত্রৈমাসিক রিটার্ন")
        ),
        "inc_refund" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Refund & Cashback", "Sales, Refunds & Rewards"),
            oldBnNames = setOf("রিফান্ড ও ক্যাশব্যাক", "বিক্রয়, রিফান্ড ও পুরস্কার"),
            oldSubKeys = setOf("Cashback", "Refund", "Reimbursement", "Discount / Rebate", "ক্যাশব্যাক", "রিফান্ড", "রিইম্বার্সমেন্ট", "ডিসকাউন্ট / রিবেট")
        ),
        LoanCategoryCodec.TAKE_LOAN_CATEGORY_ID to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Take Loan"),
            oldBnNames = setOf("ধার গ্রহণ"),
            oldSubKeys = setOf("Bank / Card", "Mobile Banking (MFS)", "Cash Received", "Urgent Need", "ব্যাংক / কার্ড", "মোবাইল ব্যাংকিং (MFS)", "নগদ গ্রহণ", "জরুরি প্রয়োজন")
        ),
        LoanCategoryCodec.LOAN_RECEIVED_CATEGORY_ID to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Loan Received"),
            oldBnNames = setOf("পাওনা ফেরত"),
            oldSubKeys = setOf("To Bank / Card", "To MFS", "Cash Return", "Partial Return", "ব্যাংক / কার্ডে ফেরত", "MFS-এ ফেরত", "নগদ ফেরত", "আংশিক ফেরত")
        ),
        "inc_other" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Other Income", "Other"),
            oldBnNames = setOf("অন্যান্য আয়", "অন্যান্য আয়", "অন্যান্য"),
            oldSubKeys = setOf("Gift Received", "Rental / Dividend", "Other", "উপহার প্রাপ্তি", "ভাড়া / লভ্যাংশ", "অন্যান্য")
        ),
        "trf_wallet" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Wallet Transfer", "Own Account Transfer"),
            oldBnNames = setOf("ওয়ালেট ট্রান্সফার", "ওয়ালেট ট্রান্সফার", "নিজের অ্যাকাউন্টে ট্রান্সফার"),
            oldSubKeys = setOf("Wallet Transfer", "ওয়ালেট ট্রান্সফার")
        ),
        "trf_bank" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("Bank Transfer"),
            oldBnNames = setOf("ব্যাংক ট্রান্সফার"),
            oldSubKeys = setOf("Bank Transfer", "ব্যাংক ট্রান্সফার")
        ),
        "trf_mfs" to LegacyBuiltInSnapshotMeta(
            oldEnNames = setOf("MFS Transfer"),
            oldBnNames = setOf("MFS ট্রান্সফার"),
            oldSubKeys = setOf("MFS Transfer", "MFS ট্রান্সফার")
        )
    )

    private fun isCustomCategoryItem(item: ManagedCategoryItem): Boolean {
        if (item.id in LEGACY_OBSOLETE_BUILTIN_IDS) return false
        if (BuiltInCategoriesCatalog.byId(item.id) != null) return false
        return !item.isBuiltIn || item.id.startsWith("custom_")
    }

    private fun extractUserAddedSubcategories(
        override: ManagedCategoryItem,
        knownLegacySubKeys: Set<String>,
        newBuiltIn: ManagedCategoryItem?
    ): List<SubcategoryOption> {
        val knownNormalized = buildSet {
            knownLegacySubKeys.forEach { add(it.trim().lowercase()) }
            newBuiltIn?.subcategories?.forEach { sub ->
                add(sub.key.trim().lowercase())
                add(sub.en.trim().lowercase())
                add(sub.bn.trim().lowercase())
            }
        }
        return override.subcategories.filter { sub ->
            val keyNorm = sub.key.trim().lowercase()
            val enNorm = sub.en.trim().lowercase()
            val bnNorm = sub.bn.trim().lowercase()
            keyNorm.isNotBlank() &&
                keyNorm !in knownNormalized &&
                enNorm !in knownNormalized &&
                bnNorm !in knownNormalized
        }
    }

    /**
     * Migrates stored category overrides, deleted IDs, and custom orders idempotently.
     * - Preserves every custom category untouched.
     * - Strips obsolete old default built-ins so they never duplicate new defaults.
     * - Carries over any user-added custom subcategories from obsolete built-ins onto their mapped new built-in.
     * - Drops unmodified stale snapshots of retained built-ins so users immediately get the new names/subcategories.
     */
    fun migrateCategoryPrefs(
        overrides: List<ManagedCategoryItem>,
        deletedIds: Set<String>,
        expenseOrder: List<String>,
        incomeOrder: List<String>,
        transferOrder: List<String>
    ): MigratedCategoryPrefs {
        val currentBuiltInsById = BuiltInCategoriesCatalog.all.associateBy { it.id }
        val carryOverSubcategories = linkedMapOf<String, MutableList<SubcategoryOption>>()
        val migratedOverrides = linkedMapOf<String, ManagedCategoryItem>()

        // Pass 1: separate custom items, obsolete built-ins, and retained built-in overrides
        for (item in overrides) {
            if (isCustomCategoryItem(item)) {
                migratedOverrides[item.id] = item
                continue
            }

            if (item.id in LEGACY_OBSOLETE_BUILTIN_IDS) {
                val targetId = obsoleteDefaultTargetId[item.id]
                val targetBuiltIn = targetId?.let { currentBuiltInsById[it] }
                val oldMeta = legacyBuiltInMetaById[item.id]
                if (targetBuiltIn != null) {
                    val userSubs = extractUserAddedSubcategories(
                        override = item,
                        knownLegacySubKeys = oldMeta?.oldSubKeys.orEmpty(),
                        newBuiltIn = targetBuiltIn
                    )
                    if (userSubs.isNotEmpty()) {
                        val bucket = carryOverSubcategories.getOrPut(targetBuiltIn.id) { mutableListOf() }
                        userSubs.forEach { sub ->
                            if (bucket.none { it.key.equals(sub.key, ignoreCase = true) }) {
                                bucket += sub
                            }
                        }
                    }
                }
                continue
            }

            val currentBuiltIn = currentBuiltInsById[item.id] ?: continue
            val oldMeta = legacyBuiltInMetaById[item.id]
            val userAddedSubs = extractUserAddedSubcategories(
                override = item,
                knownLegacySubKeys = oldMeta?.oldSubKeys.orEmpty(),
                newBuiltIn = currentBuiltIn
            )

            val matchesOldOrCurrentEn = item.en.trim().equals(currentBuiltIn.en, ignoreCase = true) ||
                oldMeta?.oldEnNames?.any { it.equals(item.en.trim(), ignoreCase = true) } == true
            val matchesOldOrCurrentBn = item.bn.trim().equals(currentBuiltIn.bn, ignoreCase = true) ||
                oldMeta?.oldBnNames?.any { it.equals(item.bn.trim(), ignoreCase = true) } == true

            val hasCustomRename = !matchesOldOrCurrentEn || !matchesOldOrCurrentBn
            val hasCustomTranslations = item.translations.isNotEmpty()
            val hasCustomActiveToggle = !item.isActive

            if (!hasCustomRename && !hasCustomTranslations && !hasCustomActiveToggle && userAddedSubs.isEmpty()) {
                // Unmodified stale snapshot of old default: drop it so the new catalog default takes effect cleanly.
                continue
            }

            // Preserve user's explicit customization while merging the new default subcategories + custom subcategories.
            val mergedSubs = buildList {
                addAll(currentBuiltIn.subcategories)
                userAddedSubs.forEach { customSub ->
                    if (none { it.key.equals(customSub.key, ignoreCase = true) }) {
                        add(customSub)
                    }
                }
            }
            migratedOverrides[item.id] = currentBuiltIn.copy(
                en = if (!matchesOldOrCurrentEn) item.en else currentBuiltIn.en,
                bn = if (!matchesOldOrCurrentBn) item.bn else currentBuiltIn.bn,
                accentColor = item.accentColor,
                iconKey = item.iconKey.ifBlank { currentBuiltIn.iconKey },
                subcategories = mergedSubs,
                isActive = item.isActive,
                originalLabel = item.originalLabel,
                translations = item.translations
            )
        }

        // Pass 2: attach any carried-over custom subcategories from obsolete built-ins onto their new built-in targets
        for ((targetId, extraSubs) in carryOverSubcategories) {
            val base = migratedOverrides[targetId] ?: currentBuiltInsById[targetId] ?: continue
            val mergedSubs = buildList {
                addAll(base.subcategories)
                extraSubs.forEach { customSub ->
                    if (none { it.key.equals(customSub.key, ignoreCase = true) }) {
                        add(customSub)
                    }
                }
            }
            if (mergedSubs != base.subcategories) {
                migratedOverrides[targetId] = base.copy(subcategories = mergedSubs)
            }
        }

        val finalOverrides = migratedOverrides.values.toList()
        val customIdsByType = finalOverrides
            .filter { isCustomCategoryItem(it) }
            .groupBy { it.type }
            .mapValues { (_, list) -> list.map { it.id }.toSet() }

        val finalDeletedIds = deletedIds
            .filter { it.isNotBlank() && it !in LEGACY_OBSOLETE_BUILTIN_IDS }
            .toSet()

        fun migrateOrder(rawOrder: List<String>, type: TransactionType): List<String> {
            if (rawOrder.isEmpty()) return emptyList()
            val validBuiltInIdsForType = BuiltInCategoriesCatalog.defaultsFor(type).map { it.id }.toSet()
            val validCustomIdsForType = customIdsByType[type].orEmpty()
            val validIds = validBuiltInIdsForType + validCustomIdsForType
            val out = mutableListOf<String>()
            for (rawId in rawOrder) {
                val id = rawId.trim()
                if (id.isBlank()) continue
                val mapped = if (id in LEGACY_OBSOLETE_BUILTIN_IDS) {
                    obsoleteDefaultTargetId[id]
                } else {
                    id
                }
                if (mapped != null && (mapped in validIds || mapped.startsWith("custom_")) && mapped !in out) {
                    out += mapped
                }
            }
            return out
        }

        val finalExpenseOrder = migrateOrder(expenseOrder, TransactionType.EXPENSE)
        val finalIncomeOrder = migrateOrder(incomeOrder, TransactionType.INCOME)
        val finalTransferOrder = migrateOrder(transferOrder, TransactionType.TRANSFER)

        val changed = finalOverrides != overrides ||
            finalDeletedIds != deletedIds ||
            finalExpenseOrder != expenseOrder ||
            finalIncomeOrder != incomeOrder ||
            finalTransferOrder != transferOrder

        return MigratedCategoryPrefs(
            managedCategoryOverrides = finalOverrides,
            deletedCategoryIds = finalDeletedIds,
            categoryOrderExpense = finalExpenseOrder,
            categoryOrderIncome = finalIncomeOrder,
            categoryOrderTransfer = finalTransferOrder,
            changed = changed
        )
    }

    /**
     * Migrates a single [TransactionEntity] from legacy default category IDs/subcategories to
     * the closest approved Batch 1 category ID & subcategory.
     *
     * Guarantees:
     * - Custom-tagged transactions are returned untouched.
     * - Transaction `type`, `amount`, `accountId`, `toAccountId`, `timestamp`, `currencyCode`,
     *   `title`, `[inv_ref:...]`, and user notes are strictly preserved so wallet balance math
     *   and transaction history never break.
     * - 100% idempotent: `migrateTransaction(migrateTransaction(tx)) == migrateTransaction(tx)`.
     */
    fun migrateTransaction(
        tx: TransactionEntity,
        customCategoryIds: Set<String> = emptySet()
    ): TransactionEntity {
        val taggedAnyId = LoanCategoryCodec.parseAnyCategoryId(tx.note)
        val taggedSubId = LoanCategoryCodec.parseSubcategoryId(tx.note)

        // Never touch custom-category transactions
        if (taggedAnyId != null && (taggedAnyId in customCategoryIds || taggedAnyId.startsWith("custom_"))) {
            return tx
        }

        val rawSub = tx.subcategory.trim()
        val normSub = rawSub.lowercase()
        val normTitle = tx.title.trim().lowercase()
        val combinedText = "$normSub $normTitle"

        // Preserve any [inv_ref:...] tag while rewriting [cat_id:...] / [loan_cat:...]
        val invRef = InvestmentReturnCodec.parseRef(tx.note)
        val cleanUserNote = InvestmentReturnCodec.stripTag(LoanCategoryCodec.stripAllMetadataTags(tx.note))

        fun rebuildNote(targetCatId: String?, targetSubKey: String?): String {
            var noteWithCat = LoanCategoryCodec.encodeCategoryAndSubcategoryTags(
                userNote = cleanUserNote,
                categoryId = targetCatId,
                subcategoryId = targetSubKey
            )
            if (invRef != null) {
                val safeName = invRef.ventureName.replace("[", "").replace("]", "").replace("|", "").trim().take(48)
                val invTag = "[inv_ref:${invRef.accountId}|$safeName]"
                noteWithCat = if (noteWithCat.isBlank()) invTag else "$noteWithCat $invTag"
            }
            return noteWithCat
        }

        // Case 1: Obsolete built-in category IDs
        when (taggedAnyId) {
            "exp_utilities_bills" -> {
                val isMobileOrInternet = listOf(
                    "wi-fi", "wifi", "internet", "broadband", "mobile", "recharge", "sim", "roaming",
                    "ওয়াইফাই", "ওয়াইফাই", "ইন্টারনেট", "মোবাইল", "রিচার্জ"
                ).any { combinedText.contains(it) }
                return if (isMobileOrInternet) {
                    val mappedSub = when {
                        normSub.contains("wi-fi") || normSub.contains("wifi") || normSub.contains("internet") ||
                            normSub.contains("ওয়াইফাই") || normSub.contains("ওয়াইফাই") || normSub.contains("ইন্টারনেট") -> "Wi-Fi Bill"
                        normSub.contains("mobile") || normSub.contains("recharge") || normSub.contains("মোবাইল") || normSub.contains("রিচার্জ") -> "Mobile Recharge"
                        else -> "Other"
                    }
                    tx.copy(
                        category = ExpenseCategory.RENT_UTILITIES,
                        subcategory = mappedSub,
                        note = rebuildNote("exp_mobile_internet", null)
                    )
                } else {
                    val mappedSub = when {
                        normSub.contains("electric") || normSub.contains("বিদ্যুৎ") -> "Electricity Bill"
                        normSub.contains("gas") || normSub.contains("গ্যাস") -> "Gas Bill"
                        normSub.contains("water") || normSub.contains("পানি") -> "Water Bill"
                        else -> "Other"
                    }
                    tx.copy(
                        category = ExpenseCategory.RENT_UTILITIES,
                        subcategory = mappedSub,
                        note = rebuildNote("exp_housing_rent", null)
                    )
                }
            }

            "exp_family_remittance" -> {
                return when {
                    listOf("send home", "remittance", "দেশে পাঠানো", "রেমিট্যান্স").any { combinedText.contains(it) } -> {
                        tx.copy(
                            category = ExpenseCategory.OTHER,
                            subcategory = "Send to Relative",
                            note = rebuildNote(LoanCategoryCodec.SEND_REMITTANCE_CATEGORY_ID, null)
                        )
                    }
                    listOf("education", "tuition", "school", "college", "পড়াশোনা", "পড়াশোনা", "টিউশন", "শিক্ষা").any { combinedText.contains(it) } -> {
                        tx.copy(
                            category = ExpenseCategory.OTHER,
                            subcategory = "School & College Fees",
                            note = rebuildNote("exp_education", null)
                        )
                    }
                    else -> {
                        val mappedSub = when {
                            normSub.contains("parent") || normSub.contains("মা-বাবা") -> "Parents"
                            normSub.contains("support") || normSub.contains("সহায়তা") || normSub.contains("সহায়তা") -> "Family Support"
                            else -> "Other"
                        }
                        tx.copy(
                            category = ExpenseCategory.OTHER,
                            subcategory = mappedSub,
                            note = rebuildNote("exp_family", null)
                        )
                    }
                }
            }

            "exp_charity_gifts" -> {
                val isGift = listOf("gift", "salami", "wedding", "birthday", "উপহার", "সালামি", "গিফট")
                    .any { combinedText.contains(it) }
                return if (isGift) {
                    val mappedSub = when {
                        combinedText.contains("wedding") || combinedText.contains("বিয়ে") || combinedText.contains("বিয়ে") -> "Wedding Gift"
                        combinedText.contains("birthday") || combinedText.contains("জন্মদিন") -> "Birthday Gift"
                        combinedText.contains("salami") || combinedText.contains("eid") || combinedText.contains("সালামি") || combinedText.contains("ঈদ") -> "Eid & Festival Gift"
                        else -> "Family Gift"
                    }
                    tx.copy(
                        category = ExpenseCategory.OTHER,
                        subcategory = mappedSub,
                        note = rebuildNote("exp_gifts", null)
                    )
                } else {
                    val mappedSub = when {
                        combinedText.contains("zakat") || combinedText.contains("যাকাত") || combinedText.contains("জাকাত") -> "Zakat"
                        combinedText.contains("fitra") || combinedText.contains("ফিতরা") -> "Fitra"
                        combinedText.contains("sadaqah") || combinedText.contains("সদকা") -> "Sadaqah"
                        combinedText.contains("mosque") || combinedText.contains("madrasa") || combinedText.contains("মসজিদ") || combinedText.contains("মাদ্রাসা") -> "Mosque or Madrasa Donation"
                        combinedText.contains("help") || combinedText.contains("সহযোগিতা") || combinedText.contains("অসহায়") -> "Help for Needy People"
                        else -> "Sadaqah"
                    }
                    tx.copy(
                        category = ExpenseCategory.OTHER,
                        subcategory = mappedSub,
                        note = rebuildNote("exp_donation_sadaqah", null)
                    )
                }
            }

            LoanCategoryCodec.GIVE_LOAN_CATEGORY_ID -> {
                return tx.copy(
                    category = ExpenseCategory.OTHER,
                    subcategory = "Lent",
                    note = rebuildNote(LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID, null)
                )
            }

            LoanCategoryCodec.LOAN_REPAID_CATEGORY_ID -> {
                return tx.copy(
                    category = ExpenseCategory.OTHER,
                    subcategory = "Debt Repaid",
                    note = rebuildNote(LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID, null)
                )
            }

            "inc_bonus" -> {
                val mappedSub = when {
                    combinedText.contains("commission") || combinedText.contains("কমিশন") -> "Commission"
                    else -> "Bonus"
                }
                return tx.copy(
                    category = ExpenseCategory.SALARY_INCOME,
                    subcategory = mappedSub,
                    note = rebuildNote("inc_salary", null)
                )
            }

            LoanCategoryCodec.TAKE_LOAN_CATEGORY_ID -> {
                return tx.copy(
                    category = ExpenseCategory.OTHER,
                    subcategory = "Borrowed",
                    note = rebuildNote(LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID, null)
                )
            }

            LoanCategoryCodec.LOAN_RECEIVED_CATEGORY_ID -> {
                return tx.copy(
                    category = ExpenseCategory.OTHER,
                    subcategory = "Loan Returned",
                    note = rebuildNote(LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID, null)
                )
            }

            "trf_bank" -> {
                return tx.copy(
                    category = ExpenseCategory.TRANSFER,
                    subcategory = "Bank to Bank",
                    note = rebuildNote("trf_wallet", null)
                )
            }

            "trf_mfs" -> {
                return tx.copy(
                    category = ExpenseCategory.TRANSFER,
                    subcategory = "Bank to Wallet",
                    note = rebuildNote("trf_wallet", null)
                )
            }
        }

        // Case 2: Untagged legacy loan transactions (saved without [loan_cat:...])
        if (taggedAnyId == null && tx.type != TransactionType.TRANSFER) {
            val legacyKind = LoanCategoryCodec.resolveKind(
                type = tx.type,
                title = tx.title,
                subcategory = rawSub,
                note = tx.note,
                managedCategoryId = null
            )
            if (legacyKind != null) {
                val targetSub = when (legacyKind) {
                    LoanCategoryKind.GIVE_LOAN -> "Lent"
                    LoanCategoryKind.LOAN_REPAID -> "Debt Repaid"
                    LoanCategoryKind.TAKE_LOAN -> "Borrowed"
                    LoanCategoryKind.LOAN_RECEIVED -> "Loan Returned"
                }
                return tx.copy(
                    category = ExpenseCategory.OTHER,
                    subcategory = targetSub,
                    note = rebuildNote(LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID, null)
                )
            }
        }

        // Case 3: Retained built-in categories with renamed legacy subcategories
        if (rawSub.isNotBlank() && taggedSubId == null) {
            val effectiveCatId = taggedAnyId ?: inferRetainedBuiltInId(tx)
            val remapped = remapLegacySubcategory(effectiveCatId, normSub)
            if (remapped != null) {
                val (newCatId, newSub) = remapped
                val targetBuiltIn = BuiltInCategoriesCatalog.byId(newCatId)
                val targetLegacyCat = targetBuiltIn?.legacyCategory ?: tx.category
                val updatedNote = if (newCatId != taggedAnyId && newCatId !in setOf("exp_other", "inc_other", "trf_wallet")) {
                    rebuildNote(newCatId, null)
                } else {
                    tx.note
                }
                if (newSub != rawSub || targetLegacyCat != tx.category || updatedNote != tx.note) {
                    return tx.copy(
                        category = targetLegacyCat,
                        subcategory = newSub,
                        note = updatedNote
                    )
                }
            }
        }

        return tx
    }

    private fun inferRetainedBuiltInId(tx: TransactionEntity): String? = when (tx.type) {
        TransactionType.TRANSFER -> "trf_wallet"
        TransactionType.INCOME -> when (tx.category) {
            ExpenseCategory.SALARY_INCOME -> "inc_salary"
            else -> "inc_other"
        }
        TransactionType.EXPENSE -> when (tx.category) {
            ExpenseCategory.FOOD_DINING -> "exp_food_dining"
            ExpenseCategory.GROCERIES -> "exp_groceries"
            ExpenseCategory.RENT_UTILITIES -> "exp_housing_rent"
            ExpenseCategory.TRANSPORT -> "exp_transport"
            ExpenseCategory.SHOPPING -> "exp_shopping"
            ExpenseCategory.HEALTH -> "exp_health"
            ExpenseCategory.ENTERTAINMENT -> "exp_subscriptions"
            ExpenseCategory.OTHER -> "exp_other"
            else -> null
        }
    }

    private fun remapLegacySubcategory(catId: String?, normSub: String): Pair<String, String>? {
        return when (catId) {
            "exp_food_dining" -> when (normSub) {
                "lunch / dinner", "দুপুরের/রাতের খাবার" -> "exp_food_dining" to "Restaurant"
                "tea & snacks", "snacks", "চা ও নাস্তা", "cafe & coffee", "ক্যাফে ও কফি" -> "exp_food_dining" to "Tea & Coffee"
                "food delivery", "ফুড ডেলিভারি" -> "exp_food_dining" to "Online Food"
                else -> null
            }
            "exp_groceries" -> when (normSub) {
                "vegetables & fruits", "শাকসবজি ও ফল" -> "exp_groceries" to "Vegetables"
                "meat & fish", "মাছ ও মাংস" -> "exp_groceries" to "Fish & Meat"
                "super shop", "সুপার শপ" -> "exp_groceries" to "Household Supplies"
                "daily essentials", "নিত্যপ্রয়োজনীয়", "নিত্যপ্রয়োজনীয়" -> "exp_groceries" to "Rice & Lentils"
                else -> null
            }
            "exp_housing_rent" -> when (normSub) {
                "room / mess rent", "রুম / মেস ভাড়া", "রুম / মেস ভাড়া" -> "exp_housing_rent" to "House Rent"
                "maintenance", "মেরামত" -> "exp_housing_rent" to "Repair & Service"
                else -> null
            }
            "exp_transport" -> when (normSub) {
                "rickshaw / cng", "রিকশা / সিএনজি" -> "exp_transport" to "Rickshaw"
                "bus / metro / train", "বাস / মেট্রো / ট্রেন" -> "exp_transport" to "Bus"
                "ride share", "রাইড শেয়ার", "রাইড শেয়ার" -> "exp_transport" to "Ride Sharing"
                "fuel & parking", "জ্বালানি ও পার্কিং" -> "exp_vehicle" to "Fuel"
                else -> null
            }
            "exp_shopping" -> when (normSub) {
                "clothes & fashion", "পোশাক ও ফ্যাশন" -> "exp_shopping" to "Clothing"
                "electronics & gadgets", "ইলেকট্রনিক্স ও গ্যাজেট" -> "exp_shopping" to "Mobile & Gadgets"
                "shoes & accessories", "জুতা ও এক্সেসরিজ" -> "exp_shopping" to "Shoes"
                "home & decor", "ঘর সাজানো" -> "exp_shopping" to "Household Products"
                else -> null
            }
            "exp_health" -> when (normSub) {
                "doctor visit", "ডাক্তার ভিজিট" -> "exp_health" to "Doctor"
                "lab & tests", "ল্যাব ও টেস্ট" -> "exp_health" to "Tests"
                "hospital / clinic", "হাসপাতাল / ক্লিনিক" -> "exp_health" to "Hospital"
                else -> null
            }
            "exp_subscriptions" -> when (normSub) {
                "streaming & ott", "স্ট্রিমিং ও ott" -> "exp_subscriptions" to "TV & Video Subscription"
                "cloud & apps", "ক্লাউড ও অ্যাপ" -> "exp_subscriptions" to "Cloud Storage"
                "software & ai", "সফটওয়্যার ও ai", "সফটওয়্যার ও ai" -> "exp_subscriptions" to "AI Premium Subscription"
                "games & entertainment", "গেম ও বিনোদন" -> "exp_subscriptions" to "Gaming Subscription"
                else -> null
            }
            "exp_travel" -> when (normSub) {
                "flight & tickets", "ফ্লাইট ও টিকেট" -> "exp_transport" to "Flight Ticket"
                "hotel & resort", "হোটেল ও রিসোর্ট" -> "exp_travel" to "Hotel Booking"
                "tour & outing", "ট্যুর ও আউটিং" -> "exp_travel" to "Tour Package"
                else -> null
            }
            "inc_salary" -> when (normSub) {
                "allowance", "ভাতা" -> "inc_salary" to "Monthly Allowance"
                else -> null
            }
            "inc_business" -> when (normSub) {
                "sales & revenue", "বিক্রি ও আয়", "বিক্রি ও আয়" -> "inc_business" to "Product Sales"
                "freelance project", "ফ্রিল্যান্স প্রজেক্ট" -> "inc_freelancing" to "Project Income"
                "consulting", "কনসাল্টিং" -> "inc_service_professional" to "Consulting"
                "shop income", "দোকান আয়", "দোকান আয়" -> "inc_business" to "Business Profit"
                else -> null
            }
            InvestmentReturnCodec.INVESTMENT_RETURN_CATEGORY_ID -> when (normSub) {
                "business profit", "ব্যবসায়িক লাভ", "ব্যবসায়িক লাভ", "profit share", "মুনাফার অংশ" ->
                    InvestmentReturnCodec.INVESTMENT_RETURN_CATEGORY_ID to "Bank Profit"
                "dividend", "লভ্যাংশ" ->
                    InvestmentReturnCodec.INVESTMENT_RETURN_CATEGORY_ID to "Share Dividend"
                "quarterly / monthly return", "মাসিক/ত্রৈমাসিক রিটার্ন" ->
                    InvestmentReturnCodec.INVESTMENT_RETURN_CATEGORY_ID to "Other"
                else -> null
            }
            "inc_refund" -> when (normSub) {
                "reimbursement", "রিইম্বার্সমেন্ট" -> "inc_refund" to "Product Refund"
                "discount / rebate", "ডিসকাউন্ট / রিবেট" -> "inc_refund" to "Prize"
                else -> null
            }
            else -> null
        }
    }

    /**
     * Remaps obsolete managed category budget keys (e.g., `exp_utilities_bills::BDT` -> `RENT_UTILITIES::BDT`,
     * `exp_family_remittance::BDT` -> `exp_family::BDT`, `exp_charity_gifts::BDT` -> `exp_donation_sadaqah::BDT`)
     * without overwriting any already-configured target budget key.
     */
    fun migrateCategoryBudgets(budgets: List<CategoryBudgetEntity>): List<CategoryBudgetEntity> {
        if (budgets.isEmpty()) return emptyList()
        val resultByKey = linkedMapOf<String, CategoryBudgetEntity>()

        // First keep all non-obsolete keys intact so they take precedence over remapped keys
        val obsoleteEntries = mutableListOf<CategoryBudgetEntity>()
        for (budget in budgets) {
            val rawPrefix = budget.categoryName.substringBefore("::").trim()
            if (rawPrefix in LEGACY_OBSOLETE_BUILTIN_IDS) {
                obsoleteEntries += budget
            } else {
                resultByKey[budget.categoryName] = budget
            }
        }

        for (budget in obsoleteEntries) {
            val rawPrefix = budget.categoryName.substringBefore("::").trim()
            val currencySuffix = budget.categoryName.substringAfter("::", "").trim()
            val targetId = obsoleteDefaultTargetId[rawPrefix] ?: continue
            // Only keep budgets whose target is an Expense category (drop obsolete loan/income/transfer budgets)
            val targetBuiltIn = BuiltInCategoriesCatalog.byId(targetId)
            if (targetBuiltIn?.type != TransactionType.EXPENSE) continue

            val newKey = if (currencySuffix.isNotBlank()) {
                CategoryBudgetKeyCodec.encodeManaged(targetId, currencySuffix)
            } else {
                CategoryBudgetKeyCodec.primaryLegacyCategoryOrNull(targetId)?.name ?: targetId
            }
            if (resultByKey.keys.none { it.equals(newKey, ignoreCase = true) }) {
                resultByKey[newKey] = budget.copy(categoryName = newKey)
            }
        }

        return resultByKey.values.toList()
    }

    /**
     * Runs the complete idempotent migration across Room (`transactions`, `category_budgets`)
     * and DataStore (`managedCategoryOverrides`, `deletedCategoryIds`, category orders, and
     * `categoryCatalogSchemaVersion`).
     *
     * Returns `true` if any data or schema version was updated, `false` if already up-to-date.
     */
    suspend fun migrateDatabaseAndPrefs(
        db: AppDatabase,
        prefsRepo: UserPreferencesRepository,
        force: Boolean = false
    ): Boolean {
        val prefs = prefsRepo.userPrefs.first()
        val needsPrefsUpgrade = prefs.categoryCatalogSchemaVersion < CURRENT_SCHEMA_VERSION

        val migratedPrefs = migrateCategoryPrefs(
            overrides = prefs.managedCategoryOverrides,
            deletedIds = prefs.deletedCategoryIds,
            expenseOrder = prefs.categoryOrderExpense,
            incomeOrder = prefs.categoryOrderIncome,
            transferOrder = prefs.categoryOrderTransfer
        )

        if (!force && !needsPrefsUpgrade && !migratedPrefs.changed) {
            return false
        }

        val customIds = migratedPrefs.managedCategoryOverrides
            .filter { isCustomCategoryItem(it) }
            .map { it.id }
            .toSet()

        var dbChanged = false
        db.withTransaction {
            val existingTx = db.transactionDao().getAllTransactionsOnce()
            val updatedTx = existingTx.mapNotNull { tx ->
                val migrated = migrateTransaction(tx, customIds)
                if (migrated != tx) migrated else null
            }
            if (updatedTx.isNotEmpty()) {
                db.transactionDao().insertTransactions(updatedTx)
                dbChanged = true
            }

            val existingBudgets = db.categoryBudgetDao().getAllCategoryBudgetsOnce()
            val migratedBudgets = migrateCategoryBudgets(existingBudgets)
            if (migratedBudgets != existingBudgets) {
                db.categoryBudgetDao().deleteAllCategoryBudgets()
                if (migratedBudgets.isNotEmpty()) {
                    db.categoryBudgetDao().insertCategoryBudgets(migratedBudgets)
                }
                dbChanged = true
            }
        }

        if (migratedPrefs.changed || needsPrefsUpgrade) {
            prefsRepo.applyCategoryCatalogMigration(
                overrides = migratedPrefs.managedCategoryOverrides,
                deletedIds = migratedPrefs.deletedCategoryIds,
                expenseOrder = migratedPrefs.categoryOrderExpense,
                incomeOrder = migratedPrefs.categoryOrderIncome,
                transferOrder = migratedPrefs.categoryOrderTransfer,
                schemaVersion = CURRENT_SCHEMA_VERSION
            )
        }

        return dbChanged || migratedPrefs.changed || needsPrefsUpgrade
    }
}
