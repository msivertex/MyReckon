package com.example.data.model

import androidx.compose.ui.graphics.Color
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.market.MarketSnapshot
import com.example.localization.AppLanguage

data class BusinessSectorPreset(
    val id: String,
    val en: String,
    val bn: String,
    val accentColor: Color,
    val shortBadgeEn: String,
    val shortBadgeBn: String,
    val hi: String = en,
    val ar: String = en,
    val shortBadgeHi: String = hi,
    val shortBadgeAr: String = ar
) {
    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.BN -> bn
        AppLanguage.HI -> hi
        AppLanguage.AR -> ar
        else -> en
    }

    fun shortBadge(lang: AppLanguage): String = when (lang) {
        AppLanguage.BN -> shortBadgeBn
        AppLanguage.HI -> shortBadgeHi
        AppLanguage.AR -> shortBadgeAr
        else -> shortBadgeEn
    }
}

object BusinessSectorCatalog {
    val presets: List<BusinessSectorPreset> = listOf(
        BusinessSectorPreset(
            id = "ecommerce",
            en = "E-Commerce / Online Shop",
            bn = "ই-কমার্স / অনলাইন শপ",
            accentColor = Color(0xFF0EA5E9),
            shortBadgeEn = "E-COMMERCE",
            shortBadgeBn = "ই-কমার্স",
            hi = "ई-कॉमर्स / ऑनलाइन शॉप",
            ar = "التجارة الإلكترونية / متجر إلكتروني",
            shortBadgeHi = "ई-कॉमर्स",
            shortBadgeAr = "التجارة الإلكترونية"
        ),
        BusinessSectorPreset(
            id = "retail",
            en = "Retail Business",
            bn = "খুচরা ব্যবসা",
            accentColor = Color(0xFF8B5CF6),
            shortBadgeEn = "RETAIL",
            shortBadgeBn = "খুচরা ব্যবসা",
            hi = "रिटेल व्यापार",
            ar = "تجارة التجزئة",
            shortBadgeHi = "रिटेल",
            shortBadgeAr = "تجزئة"
        ),
        BusinessSectorPreset(
            id = "agriculture",
            en = "Agriculture & Farm",
            bn = "কৃষি ও খামার",
            accentColor = Color(0xFF10B981),
            shortBadgeEn = "AGRI & FARM",
            shortBadgeBn = "কৃষি ও খামার",
            hi = "कृषि और फार्म",
            ar = "الزراعة والمزرعة",
            shortBadgeHi = "कृषि और फार्म",
            shortBadgeAr = "الزراعة"
        ),
        BusinessSectorPreset(
            id = "trading",
            en = "Trading",
            bn = "ট্রেডিং",
            accentColor = Color(0xFFF59E0B),
            shortBadgeEn = "TRADING",
            shortBadgeBn = "ট্রেডিং",
            hi = "ट्रेडिंग",
            ar = "التجارة",
            shortBadgeHi = "ट्रेडिंग",
            shortBadgeAr = "التجارة"
        ),
        BusinessSectorPreset(
            id = "real_estate",
            en = "Real Estate",
            bn = "রিয়েল এস্টেট",
            accentColor = Color(0xFF6366F1),
            shortBadgeEn = "REAL ESTATE",
            shortBadgeBn = "রিয়েল এস্টেট",
            hi = "रियल एस्टेट",
            ar = "العقارات",
            shortBadgeHi = "रियल एस्टेट",
            shortBadgeAr = "العقارات"
        )
    )

    val investmentPresets: List<BusinessSectorPreset> = listOf(
        BusinessSectorPreset(
            id = "dps_fdr",
            en = "DPS / FDR",
            bn = "ডিপিএস / এফডিআর",
            accentColor = Color(0xFF0EA5E9),
            shortBadgeEn = "DPS / FDR",
            shortBadgeBn = "ডিপিএস / এফডিআর",
            hi = "डीपीएस / एफडीआर",
            ar = "ودائع ادخارية",
            shortBadgeHi = "डीपीएस / एफडीआर",
            shortBadgeAr = "ودائع"
        ),
        BusinessSectorPreset(
            id = "sanchaypatra_bonds",
            en = "Sanchaypatra / Bonds",
            bn = "সঞ্চয়পত্র / বন্ড",
            accentColor = Color(0xFF10B981),
            shortBadgeEn = "BONDS",
            shortBadgeBn = "সঞ্চয়পত্র",
            hi = "बॉन्ड / बचत प्रमाणपत्र",
            ar = "سندات ادخار",
            shortBadgeHi = "बॉन्ड",
            shortBadgeAr = "سندات"
        ),
        BusinessSectorPreset(
            id = "stocks_shares",
            en = "Stocks / Shares",
            bn = "শেয়ার বাজার",
            accentColor = Color(0xFF8B5CF6),
            shortBadgeEn = "STOCKS",
            shortBadgeBn = "শেয়ার বাজার",
            hi = "शेयर बाजार",
            ar = "الأسهم",
            shortBadgeHi = "शेयर",
            shortBadgeAr = "أسهم"
        ),
        BusinessSectorPreset(
            id = "gold_bullion",
            en = "Gold & Bullion",
            bn = "স্বর্ণ বিনিয়োগ",
            accentColor = Color(0xFFF59E0B),
            shortBadgeEn = "GOLD",
            shortBadgeBn = "স্বর্ণ",
            hi = "सोना निवेश",
            ar = "الذهب",
            shortBadgeHi = "सोना",
            shortBadgeAr = "ذهب"
        ),
        BusinessSectorPreset(
            id = "mutual_fund",
            en = "Mutual Fund",
            bn = "মিউচুয়াল ফান্ড",
            accentColor = Color(0xFF6366F1),
            shortBadgeEn = "MUTUAL FUND",
            shortBadgeBn = "মিউচুয়াল ফান্ড",
            hi = "म्यूचुअल फंड",
            ar = "صندوق استثماري",
            shortBadgeHi = "फंड",
            shortBadgeAr = "صندوق"
        ),
        BusinessSectorPreset(
            id = "inv_real_estate",
            en = "Real Estate",
            bn = "রিয়েল এস্টেট",
            accentColor = Color(0xFF14B8A6),
            shortBadgeEn = "REAL ESTATE",
            shortBadgeBn = "রিয়েল এস্টেট",
            hi = "रियल एस्टेट",
            ar = "العقارات",
            shortBadgeHi = "रियल एस्टेट",
            shortBadgeAr = "العقارات"
        )
    )

    fun presetsFor(type: AccountType): List<BusinessSectorPreset> =
        if (type == AccountType.BUSINESS) {
            presets
        } else {
            investmentPresets.filterNot { it.id == "inv_real_estate" } + presets
        }

    fun findMatchingSector(rawSector: String): BusinessSectorPreset? {
        val cleaned = rawSector.trim()
        if (cleaned.isBlank()) return null
        val norm = com.example.localization.CustomLabelLocalizationEngine.normalizeKey(cleaned)
        return (presets + investmentPresets).firstOrNull { preset ->
            preset.id.equals(cleaned, ignoreCase = true) ||
                com.example.localization.CustomLabelLocalizationEngine.normalizeKey(preset.en) == norm ||
                com.example.localization.CustomLabelLocalizationEngine.normalizeKey(preset.bn) == norm ||
                com.example.localization.CustomLabelLocalizationEngine.normalizeKey(preset.hi) == norm ||
                com.example.localization.CustomLabelLocalizationEngine.normalizeKey(preset.ar) == norm ||
                com.example.localization.CustomLabelLocalizationEngine.normalizeKey(preset.shortBadgeEn) == norm ||
                com.example.localization.CustomLabelLocalizationEngine.normalizeKey(preset.shortBadgeBn) == norm
        }
    }

    /**
     * Resolves a built-in OR manually entered custom business sector into [lang] using
     * preset matching + [CustomLabelLocalizationEngine.resolveRawText], with safe fallback.
     */
    fun resolveSectorLabel(rawSector: String, lang: AppLanguage): String {
        val cleaned = rawSector.trim()
        if (cleaned.isBlank()) return ""
        findMatchingSector(cleaned)?.let { return it.label(lang) }
        return com.example.localization.CustomLabelLocalizationEngine.resolveRawText(cleaned, lang)
    }
}

/**
 * Encodes & decodes an optional investment-venture reference tag inside a profit/return
 * transaction's note without requiring any Room or Firestore schema changes.
 */
object InvestmentReturnCodec {
    const val INVESTMENT_RETURN_CATEGORY_ID = "inc_investment_return"
    const val SUBCATEGORY_KEY_MONTHLY = "Investment Return - Monthly"
    const val SUBCATEGORY_KEY_QUARTERLY = "Investment Return - Quarterly"
    const val SUBCATEGORY_KEY_PROFIT_SHARE = "Investment Return - Profit Share"

    private val tagRegex = Regex("""\s*\[inv_ref:(\d+)(?:\|([^]]*))?]""")

    data class ParsedInvestmentRef(
        val accountId: Long,
        val ventureName: String
    )

    fun encode(userNote: String, investmentAccount: AccountEntity?): String {
        val clean = stripTag(userNote)
        if (investmentAccount == null || investmentAccount.id <= 0L) return clean
        val safeName = investmentAccount.name
            .replace("[", "")
            .replace("]", "")
            .replace("|", "")
            .trim()
            .take(48)
        val tag = "[inv_ref:${investmentAccount.id}|$safeName]"
        return if (clean.isBlank()) tag else "$clean $tag"
    }

    fun parseRef(note: String): ParsedInvestmentRef? {
        val match = tagRegex.find(note) ?: return null
        val id = match.groupValues[1].toLongOrNull() ?: return null
        val name = match.groupValues.getOrNull(2).orEmpty().trim()
        return ParsedInvestmentRef(accountId = id, ventureName = name)
    }

    fun stripTag(note: String): String {
        return note.replace(tagRegex, "").trim()
    }
}

/**
 * Centralized financial metrics calculator for Business Investment & Capital accounts.
 * Ensures:
 * - Liquid balance excludes INVESTMENT & CREDIT_CARD accounts
 * - Total Assets & Net Worth include INVESTMENT capital across all currencies via exchange rates
 * - Business Profit / Investment Return counts as Income and never modifies principal capital
 * - Capital allocation/return transfers never count as daily expenses
 */
object InvestmentMetricsCalculator {

    private val profitSubcategoryTokens = listOf(
        "investment return",
        "business profit",
        "ব্যবসায়িক লাভ",
        "ব্যবসায়িক লাভ",
        "বিনিয়োগ রিটার্ন",
        "বিনিয়োগ রিটার্ন",
        "মাসিক লভ্যাংশ",
        "ত্রৈমাসিক রিটার্ন",
        "ব্যবসায়িক মুনাফা",
        "লভ্যাংশ",
        "dividend"
    )

    fun isInvestmentReturnTransaction(tx: TransactionEntity): Boolean {
        if (tx.type != TransactionType.INCOME) return false
        if (InvestmentReturnCodec.parseRef(tx.note) != null) return true
        val combined = "${tx.subcategory} ${tx.title}".lowercase()
        return profitSubcategoryTokens.any { token -> combined.contains(token) }
    }

    fun isCapitalTransferTransaction(
        tx: TransactionEntity,
        accountsById: Map<Long, AccountEntity>
    ): Boolean {
        if (tx.type != TransactionType.TRANSFER) return false
        val fromAcc = accountsById[tx.accountId]
        val toAcc = tx.toAccountId?.let { accountsById[it] }
        return fromAcc?.type?.isInvestmentOrBusiness == true || toAcc?.type?.isInvestmentOrBusiness == true
    }

    private fun resolveTargetInvestmentAccount(
        tx: TransactionEntity,
        investmentAccounts: List<AccountEntity>,
        invById: Map<Long, AccountEntity>
    ): AccountEntity? {
        if (investmentAccounts.isEmpty()) return null
        val parsedRef = InvestmentReturnCodec.parseRef(tx.note)
        return when {
            parsedRef != null && invById.containsKey(parsedRef.accountId) -> invById[parsedRef.accountId]
            parsedRef != null && parsedRef.ventureName.isNotBlank() ->
                investmentAccounts.firstOrNull { it.name.equals(parsedRef.ventureName, ignoreCase = true) }
            else -> {
                val lowerCombined = "${tx.title} ${tx.note}".lowercase()
                investmentAccounts.firstOrNull { acc ->
                    acc.name.length >= 2 && lowerCombined.contains(acc.name.lowercase())
                } ?: if (investmentAccounts.size == 1) investmentAccounts.first() else null
            }
        }
    }

    /**
     * Computes cumulative earned profit per Investment Account ID in each investment account's own currency.
     */
    fun earnedProfitByAccountId(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        marketSnapshot: MarketSnapshot
    ): Map<Long, Double> {
        val investmentAccounts = accounts.filter { it.type.isInvestmentOrBusiness }
        if (investmentAccounts.isEmpty()) return emptyMap()
        val invById = investmentAccounts.associateBy { it.id }
        val totals = mutableMapOf<Long, Double>()

        transactions.forEach { tx ->
            if (!isInvestmentReturnTransaction(tx)) return@forEach
            val targetAccount = resolveTargetInvestmentAccount(tx, investmentAccounts, invById)
                ?: return@forEach

            val convertedAmount = marketSnapshot.convertCurrencyCode(
                amount = tx.amount.coerceAtLeast(0.0),
                fromCode = tx.currencyCode,
                toCode = targetAccount.currencyCode
            )
            totals[targetAccount.id] = (totals[targetAccount.id] ?: 0.0) + convertedAmount
        }
        return totals
    }

    /**
     * Computes business profit / investment return totals grouped strictly by each corresponding
     * investment account's own currency (no unrelated secondary currencies added).
     */
    fun investmentProfitByCurrency(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        marketSnapshot: MarketSnapshot
    ): Map<String, Double> {
        val investmentAccounts = accounts.filter { it.type.isInvestmentOrBusiness }
        val invById = investmentAccounts.associateBy { it.id }
        val singleInvestmentCurrency = investmentAccounts
            .map { AppCurrency.fromCode(it.currencyCode).code }
            .distinct()
            .singleOrNull()
        val totals = mutableMapOf<String, Double>()

        transactions.forEach { tx ->
            if (!isInvestmentReturnTransaction(tx)) return@forEach
            val targetAccount = resolveTargetInvestmentAccount(tx, investmentAccounts, invById)
            val targetCurrency = when {
                targetAccount != null -> AppCurrency.fromCode(targetAccount.currencyCode).code
                singleInvestmentCurrency != null -> singleInvestmentCurrency
                else -> AppCurrency.fromCode(tx.currencyCode).code
            }
            val convertedAmount = marketSnapshot.convertCurrencyCode(
                amount = tx.amount.coerceAtLeast(0.0),
                fromCode = tx.currencyCode,
                toCode = targetCurrency
            )
            totals[targetCurrency] = (totals[targetCurrency] ?: 0.0) + convertedAmount
        }
        return totals
    }

    fun investedBalancesByCurrency(accounts: List<AccountEntity>): Map<String, Double> {
        return accounts
            .filter { it.type.isInvestmentOrBusiness }
            .groupBy { AppCurrency.fromCode(it.currencyCode).code }
            .mapValues { (_, list) -> list.sumOf { it.balance.coerceAtLeast(0.0) } }
    }

    fun totalInvestedCapitalInMain(
        accounts: List<AccountEntity>,
        mainCurrencyCode: String,
        marketSnapshot: MarketSnapshot
    ): Double {
        return accounts
            .filter { it.type.isInvestmentOrBusiness }
            .sumOf { acc ->
                marketSnapshot.convertCurrencyCode(
                    amount = acc.balance.coerceAtLeast(0.0),
                    fromCode = acc.currencyCode,
                    toCode = mainCurrencyCode
                )
            }
    }

    fun totalInvestmentProfitInMain(
        transactions: List<TransactionEntity>,
        mainCurrencyCode: String,
        marketSnapshot: MarketSnapshot
    ): Double {
        return transactions
            .filter { isInvestmentReturnTransaction(it) }
            .sumOf { tx ->
                marketSnapshot.convertCurrencyCode(
                    amount = tx.amount.coerceAtLeast(0.0),
                    fromCode = tx.currencyCode,
                    toCode = mainCurrencyCode
                )
            }
    }

    fun capitalAllocatedInMain(
        transactions: List<TransactionEntity>,
        accountsById: Map<Long, AccountEntity>,
        mainCurrencyCode: String,
        marketSnapshot: MarketSnapshot
    ): Double {
        return transactions
            .filter { tx ->
                tx.type == TransactionType.TRANSFER &&
                    tx.toAccountId?.let { accountsById[it]?.type?.isInvestmentOrBusiness == true } == true
            }
            .sumOf { tx ->
                marketSnapshot.convertCurrencyCode(
                    amount = tx.amount.coerceAtLeast(0.0),
                    fromCode = tx.currencyCode,
                    toCode = mainCurrencyCode
                )
            }
    }
}
