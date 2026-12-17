package com.example.data.model

import androidx.compose.ui.graphics.Color
import com.example.localization.AppLanguage
import com.example.ui.theme.BrandBkash
import com.example.ui.theme.BrandBracBank
import com.example.ui.theme.BrandCash
import com.example.ui.theme.BrandCityBank
import com.example.ui.theme.BrandDbbl
import com.example.ui.theme.BrandIslamiBank
import com.example.ui.theme.BrandNagad
import com.example.ui.theme.BrandRocket
import com.example.ui.theme.BrandSonaliBank
import com.example.ui.theme.BrandTrustBank
import com.example.ui.theme.BrandUpay
import com.example.ui.theme.CatEntertainment
import com.example.ui.theme.CatFood
import com.example.ui.theme.CatGroceries
import com.example.ui.theme.CatHealth
import com.example.ui.theme.CatIncome
import com.example.ui.theme.CatRent
import com.example.ui.theme.CatShopping
import com.example.ui.theme.CatTransfer
import com.example.ui.theme.CatTransport
import com.example.ui.theme.SlateOcean
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

enum class AppTab {
    HOME,
    ACTIVITY,
    PLAN,
    INSIGHTS
}

enum class AuthMode {
    GUEST,
    GOOGLE
}

enum class AccountType {
    CASH,
    DEBIT_BANK,
    CREDIT_CARD,
    PREPAID_CARD,
    MFS,
    DIGITAL_WALLET,
    INVESTMENT,
    BUSINESS;

    val isLiquid: Boolean
        get() = this == CASH ||
            this == DEBIT_BANK ||
            this == PREPAID_CARD ||
            this == MFS ||
            this == DIGITAL_WALLET

    val isAsset: Boolean
        get() = this != CREDIT_CARD

    val isBankOrCard: Boolean
        get() = this == DEBIT_BANK || this == CREDIT_CARD || this == PREPAID_CARD

    val isWallet: Boolean
        get() = this == MFS || this == DIGITAL_WALLET

    val isInvestmentOrBusiness: Boolean
        get() = this == INVESTMENT || this == BUSINESS

    val countsAsCard: Boolean
        get() = this == DEBIT_BANK ||
            this == CREDIT_CARD ||
            this == PREPAID_CARD ||
            this == MFS ||
            this == DIGITAL_WALLET
}

enum class BankSubtype(
    val en: String,
    val bn: String,
    val hi: String = en,
    val ar: String = en
) {
    SALARY(
        en = "Salary Account",
        bn = "স্যালারি অ্যাকাউন্ট",
        hi = "सैलरी अकाउंट",
        ar = "حساب راتب"
    ),
    SAVINGS(
        en = "Savings Account",
        bn = "সেভিংস অ্যাকাউন্ট",
        hi = "सेविंग्स अकाउंट",
        ar = "حساب توفير"
    ),
    CURRENT(
        en = "Current Account",
        bn = "কারেন্ট অ্যাকাউন্ট",
        hi = "करंट अकाउंट",
        ar = "حساب جاري"
    ),
    DPS(
        en = "DPS / Recurring Deposit",
        bn = "ডিপিএস / সঞ্চয়ী",
        hi = "डीपीएस / आवर्ती जमा",
        ar = "وديعة متكررة"
    ),
    FDR(
        en = "FDR / Fixed Deposit",
        bn = "এফডিআর / স্থায়ী আমানত",
        hi = "एफडीआर / सावधि जमा",
        ar = "وديعة ثابتة"
    ),
    ISLAMIC(
        en = "Islamic / Mudarabah",
        bn = "ইসলামিক / মুদারাবাহ",
        hi = "इस्लामिक / मुदारबा",
        ar = "حساب إسلامي / وكالة"
    ),
    FOREIGN_CURRENCY(
        en = "Foreign Currency",
        bn = "বৈদেশিক মুদ্রা অ্যাকাউন্ট",
        hi = "विदेशी मुद्रा अकाउंट",
        ar = "حساب عملة أجنبية"
    );

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.BN -> bn
        AppLanguage.HI -> hi
        AppLanguage.AR -> ar
        else -> en
    }

    companion object {
        fun fromStored(raw: String?): BankSubtype? {
            val cleaned = raw?.trim().orEmpty()
            if (cleaned.isBlank()) return null
            val lower = cleaned.lowercase(java.util.Locale.ROOT)
            return entries.firstOrNull { subtype ->
                subtype.name.equals(cleaned, ignoreCase = true) ||
                    subtype.en.equals(cleaned, ignoreCase = true) ||
                    subtype.bn.equals(cleaned, ignoreCase = true) ||
                    subtype.hi.equals(cleaned, ignoreCase = true) ||
                    subtype.ar.equals(cleaned, ignoreCase = true)
            } ?: when {
                lower.contains("salary") || lower.contains("স্যালারি") || lower.contains("বেতন") -> SALARY
                lower.contains("saving") || lower.contains("সেভিংস") -> SAVINGS
                lower.contains("current") || lower.contains("checking") || lower.contains("কারেন্ট") -> CURRENT
                lower.contains("dps") || lower.contains("recurring") || lower.contains("ডিপিএস") || lower.contains("সঞ্চয়ী") -> DPS
                lower.contains("fdr") || lower.contains("fixed deposit") || lower.contains("এফডিআর") || lower.contains("স্থায়ী") -> FDR
                lower.contains("islamic") || lower.contains("mudarabah") || lower.contains("wakala") || lower.contains("ইসলামিক") || lower.contains("মুদারাবাহ") -> ISLAMIC
                lower.contains("foreign") || lower.contains("forex") || lower.contains("rfcd") || lower.contains("বৈদেশিক") -> FOREIGN_CURRENCY
                else -> null
            }
        }
    }
}

enum class CardNetwork(val label: String) {
    VISA("Visa"),
    MASTERCARD("Mastercard"),
    AMEX("American Express")
}

enum class BankCategory(val en: String, val bn: String) {
    GOVERNMENT("Government Banks", "সরকারি ব্যাংক"),
    PRIVATE("Private Banks", "বেসরকারি ব্যাংক");

    fun label(lang: AppLanguage): String = if (lang.isBangla) bn else en
}

enum class BangladeshiBank(
    val en: String,
    val bn: String,
    val shortCode: String,
    val brandColor: Color,
    val category: BankCategory = BankCategory.PRIVATE
) {
    // Existing 6 Banks
    CITY_BANK("City Bank", "সিটি ব্যাংক", "CITY", BrandCityBank, BankCategory.PRIVATE),
    DBBL("Dutch-Bangla Bank", "ডাচ-বাংলা ব্যাংক", "DBBL", BrandDbbl, BankCategory.PRIVATE),
    TRUST_BANK("Trust Bank", "ট্রাস্ট ব্যাংক", "TRUST", BrandTrustBank, BankCategory.PRIVATE),
    ISLAMI_BANK("Islami Bank", "ইসলামী ব্যাংক", "IBBL", BrandIslamiBank, BankCategory.PRIVATE),
    SONALI_BANK("Sonali Bank", "সোনালী ব্যাংক", "SONALI", BrandSonaliBank, BankCategory.GOVERNMENT),
    BRAC_BANK("BRAC Bank", "ব্র্যাক ব্যাংক", "BRAC", BrandBracBank, BankCategory.PRIVATE),

    // Government Banks (Additional)
    JANATA_BANK("Janata Bank", "জনতা ব্যাংক", "JANATA", Color(0xFF0B5D3B), BankCategory.GOVERNMENT),
    AGRANI_BANK("Agrani Bank", "অগ্রণী ব্যাংক", "AGRANI", Color(0xFF15803D), BankCategory.GOVERNMENT),
    RUPALI_BANK("Rupali Bank", "রূপালী ব্যাংক", "RUPALI", Color(0xFF1D4ED8), BankCategory.GOVERNMENT),
    BKB("Bangladesh Krishi Bank", "বাংলাদেশ কৃষি ব্যাংক", "BKB", Color(0xFF166534), BankCategory.GOVERNMENT),

    // Private Banks (Additional)
    EBL("Eastern Bank", "ইস্টার্ন ব্যাংক", "EBL", Color(0xFF005DAA), BankCategory.PRIVATE),
    PRIME_BANK("Prime Bank", "প্রাইম ব্যাংক", "PRIME", Color(0xFF0F766E), BankCategory.PRIVATE),
    MTB("Mutual Trust Bank", "মিউচুয়াল ট্রাস্ট ব্যাংক", "MTB", Color(0xFF047857), BankCategory.PRIVATE),
    DHAKA_BANK("Dhaka Bank", "ঢাকা ব্যাংক", "DHAKA", Color(0xFF0369A1), BankCategory.PRIVATE),
    PUBALI_BANK("Pubali Bank", "পূবালী ব্যাংক", "PUBALI", Color(0xFF15803D), BankCategory.PRIVATE),
    BANK_ASIA("Bank Asia", "ব্যাংক এশিয়া", "BANKASIA", Color(0xFF1E40AF), BankCategory.PRIVATE),
    SEBL("Southeast Bank", "সাউথইস্ট ব্যাংক", "SEBL", Color(0xFF0E7490), BankCategory.PRIVATE),
    ONE_BANK("One Bank", "ওয়ান ব্যাংক", "ONE", Color(0xFFBE123C), BankCategory.PRIVATE),
    UTTARA_BANK("Uttara Bank", "উত্তরা ব্যাংক", "UTTARA", Color(0xFF0F4C81), BankCategory.PRIVATE),
    JAMUNA_BANK("Jamuna Bank", "যমুনা ব্যাংক", "JAMUNA", Color(0xFF1D4ED8), BankCategory.PRIVATE),
    UCB("United Commercial Bank", "ইউনাইটেড কমার্শিয়াল ব্যাংক", "UCB", Color(0xFFB91C1C), BankCategory.PRIVATE),
    MBL("Mercantile Bank", "মার্কেন্টাইল ব্যাংক", "MBL", Color(0xFF0D9488), BankCategory.PRIVATE);

    fun label(lang: AppLanguage): String = if (lang.isBangla) bn else en
}

enum class MfsProvider(
    val en: String,
    val bn: String,
    val brandColor: Color,
    val secondaryColor: Color,
    val parentBankEn: String = "",
    val parentBankBn: String = ""
) {
    BKASH("bKash", "বিকাশ", BrandBkash, Color(0xFFF43F5E)),
    NAGAD("Nagad", "নগদ", BrandNagad, Color(0xFFDC2626)),
    ROCKET("Rocket", "রকেট", BrandRocket, Color(0xFF6B21A8), "DBBL", "ডাচ-বাংলা ব্যাংক"),
    UPAY("Upay", "উপায়", BrandUpay, Color(0xFFEAB308), "UCB", "ইউসিবি"),
    TAP("Tap", "ট্যাপ", Color(0xFF006A4E), Color(0xFF10B981), "Trust Axiata Pay", "ট্রাস্ট আজিয়াটা পে"),
    OK_WALLET("OK Wallet", "ওকে ওয়ালেট", Color(0xFFDC2626), Color(0xFFF97316), "One Bank", "ওয়ান ব্যাংক"),
    MCASH("mCash", "এমক্যাশ", Color(0xFF047857), Color(0xFF10B981), "Islami Bank", "ইসলামী ব্যাংক"),
    SURECASH("SureCash", "শিওরক্যাশ", Color(0xFF0284C7), Color(0xFF38BDF8)),
    MYCASH("MyCash", "মাইক্যাশ", Color(0xFF0F766E), Color(0xFF14B8A6), "Mercantile Bank", "মার্কেন্টাইল ব্যাংক"),
    ISLAMIC_WALLET("Islamic Wallet", "ইসলামিক ওয়ালেট", Color(0xFF166534), Color(0xFF22C55E), "Islami Bank", "ইসলামী ব্যাংক");

    fun label(lang: AppLanguage): String = if (lang.isBangla) bn else en

    fun directoryLabel(lang: AppLanguage): String {
        val base = label(lang)
        val parent = if (lang.isBangla) parentBankBn else parentBankEn
        return if (parent.isNotBlank()) "$base ($parent)" else base
    }
}

enum class TransactionType {
    EXPENSE,
    INCOME,
    TRANSFER
}

data class SubcategoryOption(
    val key: String,
    val en: String,
    val bn: String,
    val originalLabel: String = "",
    val translations: Map<String, String> = emptyMap()
) {
    fun label(lang: AppLanguage): String =
        com.example.localization.CustomLabelLocalizationEngine.resolveLabel(
            en = en,
            bn = bn,
            targetLang = lang,
            originalLabel = originalLabel,
            translations = translations
        )
}

enum class ExpenseCategory(
    val en: String,
    val bn: String,
    val color: Color
) {
    FOOD_DINING("Food & Dining", "খাবার ও ডাইনিং", CatFood),
    GROCERIES("Groceries", "বাজার ও গ্রোসারি", CatGroceries),
    RENT_UTILITIES("Rent & Utilities", "বাসা ভাড়া ও বিল", CatRent),
    TRANSPORT("Transport", "যাতায়াত", CatTransport),
    SHOPPING("Shopping", "কেনাকাটা", CatShopping),
    HEALTH("Health & Meds", "স্বাস্থ্য ও ঔষধ", CatHealth),
    ENTERTAINMENT("Entertainment", "বিনোদন", CatEntertainment),
    SALARY_INCOME("Salary & Income", "বেতন ও আয়", CatIncome),
    TRANSFER("Wallet Transfer", "অ্যাকাউন্ট স্থানান্তর", CatTransfer),
    OTHER("Other", "অন্যান্য", SlateOcean);

    fun label(lang: AppLanguage): String = if (lang.isBangla) bn else en

    fun subcategories(): List<SubcategoryOption> = when (this) {
        FOOD_DINING -> listOf(
            SubcategoryOption("Restaurant", "Restaurant", "রেস্টুরেন্ট"),
            SubcategoryOption("Coffee & Tea", "Coffee & Tea", "চা ও কফি"),
            SubcategoryOption("Snacks", "Street Snacks", "নাস্তা")
        )
        GROCERIES -> listOf(
            SubcategoryOption("Super Shop", "Super Shop", "সুপার শপ"),
            SubcategoryOption("Kacha Bazar", "Kacha Bazar", "কাঁচাবাজার"),
            SubcategoryOption("Fish & Meat", "Fish & Meat", "মাছ ও মাংস")
        )
        RENT_UTILITIES -> listOf(
            SubcategoryOption("House Rent", "House Rent", "বাসা ভাড়া"),
            SubcategoryOption("Electricity", "Electricity Bill", "বিদ্যুৎ বিল"),
            SubcategoryOption("Internet & Gas", "Internet & Gas", "ইন্টারনেট ও গ্যাস")
        )
        TRANSPORT -> listOf(
            SubcategoryOption("Ride Share", "Ride Share", "রাইড শেয়ার"),
            SubcategoryOption("Metro & Bus", "Metro & Bus", "মেট্রো ও বাস"),
            SubcategoryOption("Fuel", "Fuel / CNG", "জ্বালানি")
        )
        SHOPPING -> listOf(
            SubcategoryOption("Clothing", "Clothing", "পোশাক"),
            SubcategoryOption("Electronics", "Electronics", "ইলেকট্রনিক্স"),
            SubcategoryOption("Home Care", "Home Care", "ঘরের সামগ্রী")
        )
        HEALTH -> listOf(
            SubcategoryOption("Medicine", "Medicine", "ঔষধ"),
            SubcategoryOption("Doctor", "Doctor Visit", "ডাক্তার ফি")
        )
        ENTERTAINMENT -> listOf(
            SubcategoryOption("Streaming", "Streaming & Apps", "সাবস্ক্রিপশন"),
            SubcategoryOption("Outing", "Outing & Cinema", "ভ্রমণ ও সিনেমা")
        )
        SALARY_INCOME -> listOf(
            SubcategoryOption("Monthly Salary", "Monthly Salary", "মাসিক বেতন"),
            SubcategoryOption("Freelance", "Freelance", "ফ্রিল্যান্সিং"),
            SubcategoryOption("Bonus", "Bonus / Gift", "বোনাস ও উপহার")
        )
        TRANSFER -> listOf(
            SubcategoryOption("Wallet Transfer", "Wallet Transfer", "ওয়ালেট স্থানান্তর")
        )
        OTHER -> listOf(
            SubcategoryOption("Debt Repayment", "Debt Repayment", "দেনা-পাওনা পরিশোধ"),
            SubcategoryOption("Miscellaneous", "Miscellaneous", "বিবিধ")
        )
    }
}

enum class CategorySortMode {
    DEFAULT,
    CUSTOM,
    MOST_USED
}

data class ManagedCategoryItem(
    val id: String,
    val type: TransactionType,
    val en: String,
    val bn: String,
    val accentColor: Color,
    val iconKey: String,
    val subcategories: List<SubcategoryOption>,
    val isBuiltIn: Boolean = true,
    val isActive: Boolean = true,
    val legacyCategory: ExpenseCategory? = null,
    val sortOrder: Int = Int.MAX_VALUE,
    val originalLabel: String = "",
    val translations: Map<String, String> = emptyMap()
) {
    fun label(lang: AppLanguage): String =
        com.example.localization.CustomLabelLocalizationEngine.resolveLabel(
            en = en,
            bn = bn,
            targetLang = lang,
            originalLabel = originalLabel,
            translations = translations
        )
}

object CategoryEditorCatalog {
    /**
     * Clean, ordered sequence of 10 distinct universal colors (zero repeats or near-duplicates).
     * Additional colors and custom HEX/spectrum shades are accessible via the custom color picker.
     */
    val colorSwatches: List<Color> = listOf(
        Color(0xFFDC2626), // Crimson Red
        Color(0xFFEA580C), // Sunset Orange
        Color(0xFFD97706), // Sovereign Amber
        Color(0xFF16A34A), // Emerald Green
        Color(0xFF0D9488), // Ocean Teal
        Color(0xFF0284C7), // Sky Sapphire
        Color(0xFF2563EB), // Royal Cobalt
        Color(0xFF7C3AED), // Amethyst Violet
        Color(0xFFDB2777), // Rose Magenta
        Color(0xFF475569)  // Slate Charcoal
    )

    /**
     * Curated set of 30 distinct everyday life & financial category icons (fits cleanly in 5 compact rows of 6).
     * Zero duplicate keys or duplicate vector glyphs; all legacy icon keys remain supported in [ManagedCategoryIcon].
     */
    val iconKeys: List<String> = listOf(
        // Food, Home & Utilities
        "restaurant",
        "groceries",
        "coffee",
        "home",
        "bolt",
        "wifi",
        // Transport, Shopping, Health & Family
        "transport",
        "local_gas_station",
        "shopping",
        "health",
        "fitness",
        "child_care",
        // Banking, Cards, MFS, Savings & Lending
        "bank",
        "credit_card",
        "mfs",
        "wallet",
        "savings",
        "handshake",
        // Income, Work, Bills & Govt/Legal
        "payments",
        "work",
        "business",
        "trending_up",
        "bills",
        "gavel",
        // Education, Travel, Lifestyle & Giving
        "education",
        "travel",
        "entertainment",
        "gift",
        "volunteer_activism",
        "other"
    )

    /**
     * Vibrant signature color for each category icon so the icon picker displays colorful,
     * visually scannable everyday & finance icons (paired with auto-contrast in Light/Dark modes).
     */
    fun iconAccentColor(iconKey: String): Color = when (iconKey) {
        "restaurant" -> Color(0xFFEA580C)         // Warm Coral Orange
        "groceries" -> Color(0xFF16A34A)          // Fresh Emerald
        "coffee" -> Color(0xFFB45309)             // Roasted Amber
        "home" -> Color(0xFF4F46E5)               // Royal Indigo
        "bolt" -> Color(0xFFD97706)               // Electric Gold
        "wifi" -> Color(0xFF0284C7)               // Sky Cyan
        "water_drop" -> Color(0xFF0EA5E9)         // Aqua Blue
        "transport" -> Color(0xFF2563EB)          // Cobalt Blue
        "local_gas_station" -> Color(0xFFDC2626)  // Crimson Red
        "directions_bus" -> Color(0xFF0369A1)     // Transit Blue
        "shopping" -> Color(0xFFDB2777)           // Vibrant Magenta
        "health" -> Color(0xFFE11D48)             // Medical Rose
        "fitness" -> Color(0xFF0D9488)            // Teal Pulse
        "child_care" -> Color(0xFF9333EA)         // Playful Purple
        "pets" -> Color(0xFFD97706)               // Warm Ochre
        "build" -> Color(0xFF475569)              // Steel Slate
        "bank" -> Color(0xFF0F766E)               // Sovereign Teal
        "credit_card" -> Color(0xFF1D4ED8)        // Card Cobalt
        "mfs" -> Color(0xFFE2136E)                // MFS Berry Pink
        "wallet" -> Color(0xFF15803D)             // Forest Green
        "savings" -> Color(0xFFCA8A04)            // Sovereign Gold
        "handshake" -> Color(0xFFEA580C)          // Lending Amber-Orange
        "payments" -> Color(0xFF059669)           // Cash Mint
        "work" -> Color(0xFF4338CA)               // Executive Indigo
        "business" -> Color(0xFF0E7490)           // Commerce Cyan
        "trending_up" -> Color(0xFF16A34A)        // Growth Green
        "bills" -> Color(0xFFEA580C)              // Bill Tangerine
        "gavel" -> Color(0xFF7C3AED)              // Sovereign Violet
        "education" -> Color(0xFF0284C7)          // Academic Azure
        "travel" -> Color(0xFF0891B2)             // Ocean Teal
        "entertainment" -> Color(0xFFC026D3)      // Cinema Fuchsia
        "gift" -> Color(0xFFE11D48)               // Festive Rose
        "volunteer_activism" -> Color(0xFFF43F5E) // Charity Coral
        "transfer" -> Color(0xFF0284C7)           // Transfer Sky
        "currency_exchange" -> Color(0xFF0D9488)  // FX Teal
        "request_quote" -> Color(0xFF7C3AED)      // Quote Violet
        "description", "receipt" -> Color(0xFF2563EB)
        "verified_user" -> Color(0xFF059669)
        "devices" -> Color(0xFF4F46E5)
        "book" -> Color(0xFF0369A1)
        "celebration" -> Color(0xFFDB2777)
        "apartment" -> Color(0xFF4338CA)
        else -> Color(0xFF6366F1)                 // Vivid Periwinkle
    }

    const val EMOJI_PREFIX = "emoji:"

    fun isCustomEmojiKey(iconKey: String): Boolean =
        iconKey.startsWith(EMOJI_PREFIX) && iconKey.removePrefix(EMOJI_PREFIX).isNotBlank()

    fun extractCustomEmoji(iconKey: String): String =
        iconKey.removePrefix(EMOJI_PREFIX).trim()

    fun encodeCustomEmoji(symbol: String): String =
        "$EMOJI_PREFIX${extractSingleEmojiOrSymbol(symbol)}"

    /**
     * Splits text into complete user-perceived Unicode grapheme clusters without breaking
     * surrogate pairs, variation selectors (🏛️), skin tones, flags (🇧🇩), or ZWJ emojis (👨‍👩‍👧‍👦).
     */
    fun splitGraphemeClusters(text: String): List<String> {
        if (text.isEmpty()) return emptyList()
        val iterator = java.text.BreakIterator.getCharacterInstance()
        iterator.setText(text)
        val clusters = mutableListOf<String>()
        var start = iterator.first()
        var end = iterator.next()
        while (end != java.text.BreakIterator.DONE) {
            clusters.add(text.substring(start, end))
            start = end
            end = iterator.next()
        }
        return clusters
    }

    private fun isNonAsciiCluster(cluster: String): Boolean =
        cluster.isNotEmpty() && (cluster.length > 1 || cluster[0].code > 127)

    /**
     * Extracts a single complete Unicode grapheme cluster (preserving multi-codepoint emojis
     * like 🏛️, 👨‍👩‍👧‍👦, 🇧🇩) or up to 2 short plain ASCII symbol characters without splitting surrogate pairs.
     */
    fun extractSingleEmojiOrSymbol(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val clusters = splitGraphemeClusters(trimmed)
        if (clusters.isEmpty()) return ""
        val firstCluster = clusters.first()
        if (isNonAsciiCluster(firstCluster)) {
            return firstCluster
        }
        return if (clusters.size >= 2 && !isNonAsciiCluster(clusters[1])) {
            firstCluster + clusters[1]
        } else {
            firstCluster
        }
    }

    /**
     * Normalizes live keyboard input for the custom single-emoji/symbol box:
     * - Prevents double emoji insertion (e.g., "💸 💸" -> "💸").
     * - Replaces an existing emoji cleanly when the user taps a new emoji on Google Keyboard.
     * - Clears a single multi-codepoint emoji (like 🏛️ or 👨‍👩‍👧‍👦) completely on a single backspace.
     * - Still allows 1–2 short ASCII symbol characters (e.g., "Tk", "A+", "$").
     */
    fun normalizeSingleEmojiInput(raw: String, previous: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""

        val prevTrimmed = previous.trim()
        val prevClusters = splitGraphemeClusters(prevTrimmed)

        // Pressing backspace on a single multi-codepoint/non-ASCII emoji clears it completely in one tap
        if (prevClusters.size == 1 && isNonAsciiCluster(prevClusters[0]) && raw.length < previous.length) {
            return ""
        }

        val clusters = splitGraphemeClusters(trimmed)
        if (clusters.isEmpty()) return ""

        val nonAsciiClusters = clusters.filter { isNonAsciiCluster(it) }
        if (nonAsciiClusters.isNotEmpty()) {
            if (prevClusters.size == 1 && nonAsciiClusters.size > 1) {
                val newlyTyped = nonAsciiClusters.lastOrNull { it != prevClusters[0] }
                if (newlyTyped != null) return newlyTyped
            }
            return nonAsciiClusters.last()
        }

        return if (clusters.size >= 2) {
            clusters.take(2).joinToString("")
        } else {
            clusters.first()
        }
    }
}

object BuiltInCategoriesCatalog {
    val all: List<ManagedCategoryItem> = listOf(
        // Expense Categories (12)
        ManagedCategoryItem(
            id = "exp_food_dining",
            type = TransactionType.EXPENSE,
            en = "Food & Dining",
            bn = "খাবার ও ডাইনিং",
            accentColor = CatFood,
            iconKey = "restaurant",
            subcategories = listOf(
                SubcategoryOption("Restaurant", "Restaurant", "রেস্টুরেন্ট"),
                SubcategoryOption("Coffee & Tea", "Coffee & Tea", "চা ও কফি"),
                SubcategoryOption("Snacks", "Meals & Snacks", "নাস্তা ও খাবার")
            ),
            legacyCategory = ExpenseCategory.FOOD_DINING
        ),
        ManagedCategoryItem(
            id = "exp_groceries",
            type = TransactionType.EXPENSE,
            en = "Groceries",
            bn = "বাজার ও গ্রোসারি",
            accentColor = CatGroceries,
            iconKey = "groceries",
            subcategories = listOf(
                SubcategoryOption("Super Shop", "Super Shop", "সুপার শপ"),
                SubcategoryOption("Kacha Bazar", "Kacha Bazar", "কাঁচাবাজার"),
                SubcategoryOption("Fish & Meat", "Fish & Meat", "মাছ ও মাংস")
            ),
            legacyCategory = ExpenseCategory.GROCERIES
        ),
        ManagedCategoryItem(
            id = "exp_housing_rent",
            type = TransactionType.EXPENSE,
            en = "Housing & Rent",
            bn = "বাসা ভাড়া ও আবাসন",
            accentColor = CatRent,
            iconKey = "home",
            subcategories = listOf(
                SubcategoryOption("House Rent", "House Rent", "বাসা ভাড়া"),
                SubcategoryOption("Service Charge", "Service Charge", "সার্ভিস চার্জ"),
                SubcategoryOption("Maintenance", "Home Maintenance", "বাসা মেরামত")
            ),
            legacyCategory = ExpenseCategory.RENT_UTILITIES
        ),
        ManagedCategoryItem(
            id = "exp_utilities_bills",
            type = TransactionType.EXPENSE,
            en = "Utilities & Bills",
            bn = "ইউটিলিটি ও বিল",
            accentColor = Color(0xFF0284C7),
            iconKey = "bills",
            subcategories = listOf(
                SubcategoryOption("Electricity", "Electricity Bill", "বিদ্যুৎ বিল"),
                SubcategoryOption("Gas & Water", "Gas & Water", "গ্যাস ও পানি"),
                SubcategoryOption("Internet & Mobile", "Internet & Recharge", "ইন্টারনেট ও রিচার্জ")
            ),
            legacyCategory = ExpenseCategory.RENT_UTILITIES
        ),
        ManagedCategoryItem(
            id = "exp_transport",
            type = TransactionType.EXPENSE,
            en = "Transport & Commute",
            bn = "যাতায়াত ও পরিবহন",
            accentColor = CatTransport,
            iconKey = "transport",
            subcategories = listOf(
                SubcategoryOption("Ride Share", "Ride Share", "রাইড শেয়ার"),
                SubcategoryOption("Metro & Bus", "Metro & Bus", "মেট্রো ও বাস"),
                SubcategoryOption("Fuel", "Fuel / CNG", "জ্বালানি")
            ),
            legacyCategory = ExpenseCategory.TRANSPORT
        ),
        ManagedCategoryItem(
            id = "exp_family_remittance",
            type = TransactionType.EXPENSE,
            en = "Family & Remittance",
            bn = "পরিবার ও রেমিট্যান্স",
            accentColor = Color(0xFF0D9488),
            iconKey = "payments",
            subcategories = listOf(
                SubcategoryOption("Home Remittance", "Home Remittance", "দেশে টাকা পাঠানো"),
                SubcategoryOption("Parents & Family", "Parents & Family", "পরিবার খরচ"),
                SubcategoryOption("Education", "Family Education", "পড়াশোনা")
            ),
            legacyCategory = ExpenseCategory.OTHER
        ),
        ManagedCategoryItem(
            id = "exp_health",
            type = TransactionType.EXPENSE,
            en = "Health & Medical",
            bn = "স্বাস্থ্য ও চিকিৎসা",
            accentColor = CatHealth,
            iconKey = "health",
            subcategories = listOf(
                SubcategoryOption("Medicine", "Medicine", "ঔষধ"),
                SubcategoryOption("Doctor", "Doctor Visit", "ডাক্তার ফি"),
                SubcategoryOption("Lab & Test", "Hospital & Lab", "হাসপাতাল ও টেস্ট")
            ),
            legacyCategory = ExpenseCategory.HEALTH
        ),
        ManagedCategoryItem(
            id = "exp_shopping",
            type = TransactionType.EXPENSE,
            en = "Shopping & Apparel",
            bn = "কেনাকাটা ও পোশাক",
            accentColor = CatShopping,
            iconKey = "shopping",
            subcategories = listOf(
                SubcategoryOption("Clothing", "Clothing", "পোশাক"),
                SubcategoryOption("Electronics", "Electronics", "ইলেকট্রনিক্স"),
                SubcategoryOption("Home Care", "Home Care", "ঘরের সামগ্রী")
            ),
            legacyCategory = ExpenseCategory.SHOPPING
        ),
        ManagedCategoryItem(
            id = "exp_subscriptions",
            type = TransactionType.EXPENSE,
            en = "Subscriptions & Digital",
            bn = "সাবস্ক্রিপশন ও ডিজিটাল সেবা",
            accentColor = CatEntertainment,
            iconKey = "entertainment",
            subcategories = listOf(
                SubcategoryOption("Streaming", "Streaming & Apps", "স্ট্রিমিং ও অ্যাপ"),
                SubcategoryOption("Cloud & Software", "Cloud & Software", "ক্লাউড ও সফটওয়্যার"),
                SubcategoryOption("Gaming", "Games & Media", "গেমস ও মিডিয়া")
            ),
            legacyCategory = ExpenseCategory.ENTERTAINMENT
        ),
        ManagedCategoryItem(
            id = "exp_travel",
            type = TransactionType.EXPENSE,
            en = "Travel & Vacation",
            bn = "ভ্রমণ ও ছুটি",
            accentColor = Color(0xFF4F46E5),
            iconKey = "travel",
            subcategories = listOf(
                SubcategoryOption("Flights & Tickets", "Flights & Tickets", "ফ্লাইট ও টিকেট"),
                SubcategoryOption("Hotel & Stay", "Hotel & Resort", "হোটেল ও রিসোর্ট"),
                SubcategoryOption("Tour", "Tour & Outing", "ট্যুর ও ভ্রমণ")
            ),
            legacyCategory = ExpenseCategory.ENTERTAINMENT
        ),
        ManagedCategoryItem(
            id = "exp_charity_gifts",
            type = TransactionType.EXPENSE,
            en = "Charity & Gifts",
            bn = "দান ও উপহার",
            accentColor = Color(0xFFDB2777),
            iconKey = "gift",
            subcategories = listOf(
                SubcategoryOption("Charity & Zakat", "Charity & Zakat", "দান ও যাকাত"),
                SubcategoryOption("Gift", "Gifts & Events", "উপহার ও অনুষ্ঠান")
            ),
            legacyCategory = ExpenseCategory.OTHER
        ),
        ManagedCategoryItem(
            id = LoanCategoryCodec.GIVE_LOAN_CATEGORY_ID,
            type = TransactionType.EXPENSE,
            en = "Give Loan",
            bn = "ধার প্রদান",
            accentColor = Color(0xFFD97706),
            iconKey = "handshake",
            subcategories = listOf(
                SubcategoryOption("Give Loan Bank / Card", "Bank / Card", "ব্যাংক / কার্ড"),
                SubcategoryOption("Give Loan MFS", "Mobile Banking (MFS)", "মোবাইল ব্যাংকিং (MFS)"),
                SubcategoryOption("Cash Help", "Cash Help", "নগদ সহায়তা"),
                SubcategoryOption("Urgent Loan", "Urgent Loan", "জরুরি ধার")
            ),
            legacyCategory = ExpenseCategory.OTHER
        ),
        ManagedCategoryItem(
            id = LoanCategoryCodec.LOAN_REPAID_CATEGORY_ID,
            type = TransactionType.EXPENSE,
            en = "Loan Repaid",
            bn = "ধার শোধ",
            accentColor = Color(0xFFE11D48),
            iconKey = "handshake",
            subcategories = listOf(
                SubcategoryOption("From Bank / Card", "From Bank / Card", "ব্যাংক / কার্ড থেকে"),
                SubcategoryOption("From MFS", "From MFS", "MFS থেকে"),
                SubcategoryOption("Cash Repaid", "Cash Repaid", "নগদ পরিশোধ"),
                SubcategoryOption("Partial Repaid", "Partial Repaid", "আংশিক পরিশোধ")
            ),
            legacyCategory = ExpenseCategory.OTHER
        ),
        ManagedCategoryItem(
            id = "exp_other",
            type = TransactionType.EXPENSE,
            en = "Other Expense",
            bn = "অন্যান্য খরচ",
            accentColor = SlateOcean,
            iconKey = "other",
            subcategories = listOf(
                SubcategoryOption("Debt Repayment", "Debt Repayment", "দেনা পরিশোধ"),
                SubcategoryOption("Miscellaneous", "Miscellaneous", "বিবিধ খরচ")
            ),
            legacyCategory = ExpenseCategory.OTHER
        ),

        // Income Categories (8)
        ManagedCategoryItem(
            id = "inc_salary",
            type = TransactionType.INCOME,
            en = "Salary & Allowance",
            bn = "বেতন ও ভাতা",
            accentColor = CatIncome,
            iconKey = "payments",
            subcategories = listOf(
                SubcategoryOption("Monthly Salary", "Monthly Salary", "মাসিক বেতন"),
                SubcategoryOption("Allowance", "Allowance & Overtime", "ভাতা ও ওভারটাইম")
            ),
            legacyCategory = ExpenseCategory.SALARY_INCOME
        ),
        ManagedCategoryItem(
            id = "inc_bonus",
            type = TransactionType.INCOME,
            en = "Bonus & Incentives",
            bn = "বোনাস ও ইনসেনটিভ",
            accentColor = Color(0xFFD97706),
            iconKey = "gift",
            subcategories = listOf(
                SubcategoryOption("Festival Bonus", "Festival Bonus", "উৎসব বোনাস"),
                SubcategoryOption("Incentive", "Performance Incentive", "ইনসেনটিভ ও কমিশন")
            ),
            legacyCategory = ExpenseCategory.SALARY_INCOME
        ),
        ManagedCategoryItem(
            id = InvestmentReturnCodec.INVESTMENT_RETURN_CATEGORY_ID,
            type = TransactionType.INCOME,
            en = "Business Profit / Investment Return",
            bn = "ব্যবসায়িক লাভ / বিনিয়োগ রিটার্ন",
            accentColor = Color(0xFF10B981),
            iconKey = "trending_up",
            subcategories = listOf(
                SubcategoryOption(
                    InvestmentReturnCodec.SUBCATEGORY_KEY_MONTHLY,
                    "Monthly Profit Payout",
                    "মাসিক লভ্যাংশ"
                ),
                SubcategoryOption(
                    InvestmentReturnCodec.SUBCATEGORY_KEY_QUARTERLY,
                    "Quarterly Dividend",
                    "ত্রৈমাসিক রিটার্ন"
                ),
                SubcategoryOption(
                    InvestmentReturnCodec.SUBCATEGORY_KEY_PROFIT_SHARE,
                    "Business Profit Share",
                    "ব্যবসায়িক মুনাফা"
                )
            ),
            legacyCategory = ExpenseCategory.SALARY_INCOME
        ),
        ManagedCategoryItem(
            id = "inc_business",
            type = TransactionType.INCOME,
            en = "Business & Side Income",
            bn = "ব্যবসা ও সাইড ইনকাম",
            accentColor = Color(0xFF0D9488),
            iconKey = "business",
            subcategories = listOf(
                SubcategoryOption("Sales Profit", "Business Profit", "ব্যবসায়িক মুনাফা"),
                SubcategoryOption("Freelance", "Freelance & Side Gig", "ফ্রিল্যান্সিং ও সাইড ইনকাম")
            ),
            legacyCategory = ExpenseCategory.SALARY_INCOME
        ),
        ManagedCategoryItem(
            id = "inc_refund",
            type = TransactionType.INCOME,
            en = "Refund & Cashback",
            bn = "রিফান্ড ও ক্যাশব্যাক",
            accentColor = Color(0xFF0284C7),
            iconKey = "trending_up",
            subcategories = listOf(
                SubcategoryOption("Refund", "Order Refund", "রিফান্ড"),
                SubcategoryOption("Cashback", "Cashback & Reward", "ক্যাশব্যাক ও রিওয়ার্ড")
            ),
            legacyCategory = ExpenseCategory.SALARY_INCOME
        ),
        ManagedCategoryItem(
            id = LoanCategoryCodec.TAKE_LOAN_CATEGORY_ID,
            type = TransactionType.INCOME,
            en = "Take Loan",
            bn = "ধার গ্রহণ",
            accentColor = Color(0xFFF59E0B),
            iconKey = "handshake",
            subcategories = listOf(
                SubcategoryOption("Take Loan Bank / Card", "Bank / Card", "ব্যাংক / কার্ড"),
                SubcategoryOption("Take Loan MFS", "Mobile Banking (MFS)", "মোবাইল ব্যাংকিং (MFS)"),
                SubcategoryOption("Cash Received", "Cash Received", "নগদ গ্রহণ"),
                SubcategoryOption("Urgent Need", "Urgent Need", "জরুরি প্রয়োজন")
            ),
            legacyCategory = ExpenseCategory.OTHER
        ),
        ManagedCategoryItem(
            id = LoanCategoryCodec.LOAN_RECEIVED_CATEGORY_ID,
            type = TransactionType.INCOME,
            en = "Loan Received",
            bn = "পাওনা ফেরত",
            accentColor = Color(0xFF16A34A),
            iconKey = "handshake",
            subcategories = listOf(
                SubcategoryOption("To Bank / Card", "To Bank / Card", "ব্যাংক / কার্ডে ফেরত"),
                SubcategoryOption("To MFS", "To MFS", "MFS-এ ফেরত"),
                SubcategoryOption("Cash Return", "Cash Return", "নগদ ফেরত"),
                SubcategoryOption("Partial Return", "Partial Return", "আংশিক ফেরত")
            ),
            legacyCategory = ExpenseCategory.OTHER
        ),
        ManagedCategoryItem(
            id = "inc_other",
            type = TransactionType.INCOME,
            en = "Other Income",
            bn = "অন্যান্য আয়",
            accentColor = Color(0xFF7C3AED),
            iconKey = "other",
            subcategories = listOf(
                SubcategoryOption("Gift Received", "Cash Gift", "নগদ উপহার"),
                SubcategoryOption("Miscellaneous Income", "Other Income", "বিবিধ আয়")
            ),
            legacyCategory = ExpenseCategory.OTHER
        ),

        // Transfer Categories (3)
        ManagedCategoryItem(
            id = "trf_wallet",
            type = TransactionType.TRANSFER,
            en = "Wallet Transfer",
            bn = "ওয়ালেট ট্রান্সফার",
            accentColor = CatTransfer,
            iconKey = "transfer",
            subcategories = listOf(
                SubcategoryOption("Own Account", "Own Account", "নিজের অ্যাকাউন্ট")
            ),
            legacyCategory = ExpenseCategory.TRANSFER
        ),
        ManagedCategoryItem(
            id = "trf_bank",
            type = TransactionType.TRANSFER,
            en = "Bank Transfer",
            bn = "ব্যাংক ট্রান্সফার",
            accentColor = Color(0xFF1D4ED8),
            iconKey = "bank",
            subcategories = listOf(
                SubcategoryOption("BEFTN / NPSB", "BEFTN / NPSB", "বিইএফটিএন / এনপিএসবি"),
                SubcategoryOption("Card Payment", "Credit Card Bill", "ক্রেডিট কার্ড বিল")
            ),
            legacyCategory = ExpenseCategory.TRANSFER
        ),
        ManagedCategoryItem(
            id = "trf_mfs",
            type = TransactionType.TRANSFER,
            en = "MFS Cash In / Out",
            bn = "এমএফএস ক্যাশ ইন/আউট",
            accentColor = Color(0xFFE11D48),
            iconKey = "mfs",
            subcategories = listOf(
                SubcategoryOption("bKash / Nagad", "bKash / Nagad", "বিকাশ / নগদ"),
                SubcategoryOption("Agent Cash Out", "Agent Cash Out", "এজেন্ট ক্যাশ আউট")
            ),
            legacyCategory = ExpenseCategory.TRANSFER
        )
    )

    fun defaultsFor(type: TransactionType): List<ManagedCategoryItem> =
        all.filter { it.type == type }

    /**
     * Merges built-in defaults with user overrides (edited built-ins + new custom categories),
     * filters out deleted built-ins, and returns all items belonging to [type].
     */
    fun mergedFor(
        type: TransactionType,
        overrides: List<ManagedCategoryItem>,
        deletedIds: Set<String>
    ): List<ManagedCategoryItem> {
        val overrideMap = overrides.associateBy { it.id }
        val builtInMerged = all
            .filterNot { it.id in deletedIds }
            .map { builtIn -> overrideMap[builtIn.id] ?: builtIn }
            .filter { it.type == type }
        val builtInIds = all.map { it.id }.toSet()
        val customAdded = overrides.filter { it.id !in builtInIds && it.id !in deletedIds && it.type == type }
        return builtInMerged + customAdded
    }

    fun mergedAll(
        overrides: List<ManagedCategoryItem>,
        deletedIds: Set<String>
    ): List<ManagedCategoryItem> =
        mergedFor(TransactionType.EXPENSE, overrides, deletedIds) +
            mergedFor(TransactionType.INCOME, overrides, deletedIds) +
            mergedFor(TransactionType.TRANSFER, overrides, deletedIds)

    fun resolveForLegacy(
        type: TransactionType,
        legacyCategory: ExpenseCategory,
        mergedItems: List<ManagedCategoryItem>
    ): ManagedCategoryItem? {
        val typed = mergedItems.filter { it.type == type && it.isActive }
        if (typed.isEmpty()) return null
        if (legacyCategory == ExpenseCategory.OTHER) {
            val genericId = if (type == TransactionType.INCOME) "inc_other" else "exp_other"
            typed.firstOrNull { it.id == genericId }?.let { return it }
        }
        return typed.firstOrNull { it.legacyCategory == legacyCategory }
            ?: typed.firstOrNull { it.id == if (type == TransactionType.INCOME) "inc_other" else "exp_other" }
            ?: typed.first()
    }

    fun createCustomCategory(
        type: TransactionType,
        name: String,
        accentColor: Color = CategoryEditorCatalog.colorSwatches.first(),
        iconKey: String = if (type == TransactionType.INCOME) "payments" else "other"
    ): ManagedCategoryItem {
        val clean = name.trim()
        val slug = clean
            .lowercase()
            .replace(Regex("[^a-z0-9\\u0980-\\u09FF]+"), "_")
            .trim('_')
            .take(24)
            .ifBlank { System.currentTimeMillis().toString() }
        val id = "custom_${type.name.lowercase()}_${slug}_${System.currentTimeMillis() % 10000}"
        val fallbackLegacy = when (type) {
            TransactionType.INCOME -> ExpenseCategory.SALARY_INCOME
            TransactionType.TRANSFER -> ExpenseCategory.TRANSFER
            TransactionType.EXPENSE -> ExpenseCategory.OTHER
        }
        val rawItem = ManagedCategoryItem(
            id = id,
            type = type,
            en = clean,
            bn = clean,
            accentColor = accentColor,
            iconKey = iconKey,
            subcategories = emptyList(),
            isBuiltIn = false,
            isActive = true,
            legacyCategory = fallbackLegacy,
            originalLabel = clean
        )
        return com.example.localization.CustomLabelLocalizationEngine.enrichCategoryLocally(rawItem)
    }

    fun orderedFor(type: TransactionType, savedOrder: List<String>): List<ManagedCategoryItem> =
        applyCustomOrder(defaultsFor(type), savedOrder)

    fun applyCustomOrder(
        items: List<ManagedCategoryItem>,
        savedOrder: List<String>
    ): List<ManagedCategoryItem> {
        if (savedOrder.isEmpty()) {
            val hasExplicitSort = items.any { it.sortOrder in 0 until Int.MAX_VALUE }
            if (!hasExplicitSort) return items
            return items.withIndex()
                .sortedWith(compareBy<IndexedValue<ManagedCategoryItem>> { it.value.sortOrder }.thenBy { it.index })
                .map { it.value }
        }
        val byId = items.associateBy { it.id }
        val ordered = savedOrder.distinct().mapNotNull { byId[it] }
        val orderedIds = ordered.map { it.id }.toSet()
        val remaining = items
            .filterNot { it.id in orderedIds }
            .withIndex()
            .sortedWith(compareBy<IndexedValue<ManagedCategoryItem>> { it.value.sortOrder }.thenBy { it.index })
            .map { it.value }
        return ordered + remaining
    }

    /**
     * Single source of truth for resolving categories in the exact Settings serial order across
     * Settings, Income/Expense entry, Budget/Limit views, Receipt Scanner, and Voice Entry.
     */
    fun orderedMergedFor(
        type: TransactionType,
        overrides: List<ManagedCategoryItem>,
        deletedIds: Set<String>,
        savedOrder: List<String> = emptyList(),
        sortMode: CategorySortMode = CategorySortMode.DEFAULT,
        usageCountProvider: ((ManagedCategoryItem) -> Int)? = null
    ): List<ManagedCategoryItem> {
        val merged = mergedFor(type, overrides, deletedIds)
        return when (sortMode) {
            CategorySortMode.CUSTOM -> applyCustomOrder(merged, savedOrder)
            CategorySortMode.MOST_USED -> {
                if (usageCountProvider == null) {
                    applyCustomOrder(merged, savedOrder)
                } else {
                    val baseOrdered = if (savedOrder.isNotEmpty()) applyCustomOrder(merged, savedOrder) else merged
                    baseOrdered.withIndex()
                        .sortedWith(
                            compareByDescending<IndexedValue<ManagedCategoryItem>> { usageCountProvider(it.value) }
                                .thenBy { it.index }
                        )
                        .map { it.value }
                }
            }
            CategorySortMode.DEFAULT -> {
                if (savedOrder.isNotEmpty()) {
                    applyCustomOrder(merged, savedOrder)
                } else {
                    merged
                }
            }
        }
    }

    fun orderedMergedAll(
        overrides: List<ManagedCategoryItem>,
        deletedIds: Set<String>,
        expenseOrder: List<String> = emptyList(),
        incomeOrder: List<String> = emptyList(),
        transferOrder: List<String> = emptyList(),
        sortMode: CategorySortMode = CategorySortMode.DEFAULT,
        usageCountProvider: ((ManagedCategoryItem) -> Int)? = null
    ): List<ManagedCategoryItem> =
        orderedMergedFor(TransactionType.EXPENSE, overrides, deletedIds, expenseOrder, sortMode, usageCountProvider) +
            orderedMergedFor(TransactionType.INCOME, overrides, deletedIds, incomeOrder, sortMode, usageCountProvider) +
            orderedMergedFor(TransactionType.TRANSFER, overrides, deletedIds, transferOrder, sortMode, usageCountProvider)

    fun encodeOverridesToJson(items: List<ManagedCategoryItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("type", item.type.name)
                put("en", item.en)
                put("bn", item.bn)
                put("colorArgb", item.accentColor.value.toLong())
                put("iconKey", item.iconKey)
                put("isBuiltIn", item.isBuiltIn)
                put("isActive", item.isActive)
                if (item.sortOrder in 0 until Int.MAX_VALUE) {
                    put("sortOrder", item.sortOrder)
                }
                if (item.legacyCategory != null) {
                    put("legacyCategory", item.legacyCategory.name)
                }
                if (item.originalLabel.isNotBlank()) {
                    put("originalLabel", item.originalLabel)
                }
                if (item.translations.isNotEmpty()) {
                    val trObj = JSONObject()
                    item.translations.forEach { (k, v) ->
                        if (k.isNotBlank() && v.isNotBlank()) trObj.put(k, v)
                    }
                    if (trObj.length() > 0) put("translations", trObj)
                }
                val subs = JSONArray()
                item.subcategories.forEach { sub ->
                    subs.put(
                        JSONObject().apply {
                            put("key", sub.key)
                            put("en", sub.en)
                            put("bn", sub.bn)
                            if (sub.originalLabel.isNotBlank()) {
                                put("originalLabel", sub.originalLabel)
                            }
                            if (sub.translations.isNotEmpty()) {
                                val subTrObj = JSONObject()
                                sub.translations.forEach { (k, v) ->
                                    if (k.isNotBlank() && v.isNotBlank()) subTrObj.put(k, v)
                                }
                                if (subTrObj.length() > 0) put("translations", subTrObj)
                            }
                        }
                    )
                }
                put("subcategories", subs)
            }
            array.put(obj)
        }
        return array.toString()
    }

    fun decodeOverridesFromJson(raw: String): List<ManagedCategoryItem> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val type = runCatching { TransactionType.valueOf(obj.optString("type")) }
                        .getOrNull() ?: TransactionType.EXPENSE
                    val colorLong = obj.optLong("colorArgb", 0L)
                    val color = if (colorLong != 0L) Color(colorLong.toULong()) else CatFood
                    val legacy = obj.optString("legacyCategory").takeIf { it.isNotBlank() }?.let {
                        runCatching { ExpenseCategory.valueOf(it) }.getOrNull()
                    }
                    val sortOrder = if (obj.has("sortOrder")) {
                        obj.optInt("sortOrder", Int.MAX_VALUE).coerceAtLeast(0)
                    } else {
                        Int.MAX_VALUE
                    }
                    val catTranslations = buildMap {
                        val trObj = obj.optJSONObject("translations")
                        if (trObj != null) {
                            val keys = trObj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                val v = trObj.optString(k).trim()
                                if (k.isNotBlank() && v.isNotBlank()) put(k, v)
                            }
                        }
                    }
                    val subsArr = obj.optJSONArray("subcategories")
                    val subs = buildList {
                        if (subsArr != null) {
                            for (j in 0 until subsArr.length()) {
                                val s = subsArr.optJSONObject(j) ?: continue
                                val k = s.optString("key")
                                val enVal = s.optString("en", k)
                                val bnVal = s.optString("bn", enVal)
                                val subOrig = s.optString("originalLabel", "")
                                val subTranslations = buildMap {
                                    val subTrObj = s.optJSONObject("translations")
                                    if (subTrObj != null) {
                                        val keys = subTrObj.keys()
                                        while (keys.hasNext()) {
                                            val tk = keys.next()
                                            val tv = subTrObj.optString(tk).trim()
                                            if (tk.isNotBlank() && tv.isNotBlank()) put(tk, tv)
                                        }
                                    }
                                }
                                if (enVal.isNotBlank() || bnVal.isNotBlank()) {
                                    add(
                                        SubcategoryOption(
                                            key = k.ifBlank { enVal },
                                            en = enVal,
                                            bn = bnVal,
                                            originalLabel = subOrig,
                                            translations = subTranslations
                                        )
                                    )
                                }
                            }
                        }
                    }
                    add(
                        ManagedCategoryItem(
                            id = id,
                            type = type,
                            en = obj.optString("en"),
                            bn = obj.optString("bn"),
                            accentColor = color,
                            iconKey = obj.optString("iconKey", "other"),
                            subcategories = subs,
                            isBuiltIn = obj.optBoolean("isBuiltIn", false),
                            isActive = obj.optBoolean("isActive", true),
                            legacyCategory = legacy,
                            sortOrder = sortOrder,
                            originalLabel = obj.optString("originalLabel", ""),
                            translations = catTranslations
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

enum class LoanType {
    I_OWE,      // দেনা (Money I Owe)
    OWED_TO_ME  // পাওনা (Money Owed to Me)
}

enum class InsightTimeFilter(val en: String, val bn: String) {
    DAILY("Daily", "দৈনিক"),
    THIS_WEEK("This Week", "এই সপ্তাহ"),
    THIS_MONTH("This Month", "এই মাস"),
    LAST_MONTH("Last Month", "গত মাস");

    fun label(lang: AppLanguage): String = if (lang.isBangla) bn else en
}

enum class TransactionSortOption(val en: String, val bn: String) {
    NEWEST("Newest", "নতুন আগে"),
    OLDEST("Oldest", "পুরাতন আগে"),
    HIGHEST("Highest Amount", "বেশি পরিমাণ"),
    LOWEST("Lowest Amount", "কম পরিমাণ");

    fun label(lang: AppLanguage): String = if (lang.isBangla) bn else en
}

enum class StartOfWeek(val calendarDay: Int, val en: String, val bn: String) {
    SATURDAY(Calendar.SATURDAY, "Saturday", "শনিবার"),
    SUNDAY(Calendar.SUNDAY, "Sunday", "রবিবার"),
    MONDAY(Calendar.MONDAY, "Monday", "সোমবার"),
    TUESDAY(Calendar.TUESDAY, "Tuesday", "মঙ্গলবার"),
    WEDNESDAY(Calendar.WEDNESDAY, "Wednesday", "বুধবার"),
    THURSDAY(Calendar.THURSDAY, "Thursday", "বৃহস্পতিবার"),
    FRIDAY(Calendar.FRIDAY, "Friday", "শুক্রবার");

    fun label(lang: AppLanguage): String = if (lang.isBangla) bn else en
}

enum class AppThemeMode(val en: String, val bn: String) {
    AUTO("Auto", "অটো"),
    LIGHT("Light", "লাইট"),
    DARK("Dark", "ডার্ক");

    fun label(lang: AppLanguage): String = if (lang.isBangla) bn else en
}

enum class AppColourTheme(
    val en: String,
    val bn: String,
    val subtitleEn: String,
    val subtitleBn: String,
    val lightPrimary: Color,
    val lightSecondary: Color,
    val lightCanvasTint: Color,
    val darkPrimary: Color,
    val darkSecondary: Color,
    val previewGradient: List<Color>,
    val accentRedDot: Color? = null
) {
    SKY_CYAN(
        en = "Sky Cyan",
        bn = "Sky Cyan",
        subtitleEn = "Crystal Liquid signature",
        subtitleBn = "ক্রিস্টাল লিকুইড ডিফল্ট",
        lightPrimary = Color(0xFF0284C7),
        lightSecondary = Color(0xFF38BDF8),
        lightCanvasTint = Color(0xFFE0F4FF),
        darkPrimary = Color(0xFF06B6D4),
        darkSecondary = Color(0xFF22D3EE),
        previewGradient = listOf(Color(0xFF0284C7), Color(0xFF06B6D4), Color(0xFF38BDF8))
    ),
    INDIGO(
        en = "Indigo",
        bn = "Indigo",
        subtitleEn = "The Hisab Pati brand",
        subtitleBn = "দ্য হিসাব পাতি ব্র্যান্ড",
        lightPrimary = Color(0xFF4F46E5),
        lightSecondary = Color(0xFF818CF8),
        lightCanvasTint = Color(0xFFEEF2FF),
        darkPrimary = Color(0xFF6366F1),
        darkSecondary = Color(0xFFA5B4FC),
        previewGradient = listOf(Color(0xFF3730A3), Color(0xFF4F46E5), Color(0xFF818CF8))
    ),
    BANGLA_GREEN(
        en = "Bangla Green",
        bn = "Bangla Green",
        subtitleEn = "Deep green & crimson accent",
        subtitleBn = "গাঢ় সবুজ ও লাল আভা",
        lightPrimary = Color(0xFF006A4E),
        lightSecondary = Color(0xFFF42A41),
        lightCanvasTint = Color(0xFFECFDF5),
        darkPrimary = Color(0xFF10B981),
        darkSecondary = Color(0xFFFB7185),
        previewGradient = listOf(Color(0xFF064E3B), Color(0xFF006A4E), Color(0xFF10B981)),
        accentRedDot = Color(0xFFF42A41)
    ),
    ROYAL_VIOLET(
        en = "Royal Violet",
        bn = "Royal Violet",
        subtitleEn = "Amethyst frost vault",
        subtitleBn = "উজ্জ্বল অ্যামেথিস্ট থিম",
        lightPrimary = Color(0xFF7C3AED),
        lightSecondary = Color(0xFFC084FC),
        lightCanvasTint = Color(0xFFF5F3FF),
        darkPrimary = Color(0xFFA855F7),
        darkSecondary = Color(0xFFD8B4FE),
        previewGradient = listOf(Color(0xFF5B21B6), Color(0xFF7C3AED), Color(0xFFC084FC))
    ),
    CRIMSON_CORAL(
        en = "Crimson Coral",
        bn = "Crimson Coral",
        subtitleEn = "Warm ruby & sunset glow",
        subtitleBn = "উষ্ণ রুবি ও সানসেট আভা",
        lightPrimary = Color(0xFFE11D48),
        lightSecondary = Color(0xFFF97316),
        lightCanvasTint = Color(0xFFFFF1F2),
        darkPrimary = Color(0xFFFB7185),
        darkSecondary = Color(0xFFFB923C),
        previewGradient = listOf(Color(0xFF9F1239), Color(0xFFE11D48), Color(0xFFF97316))
    ),
    NORDIC_TEAL(
        en = "Nordic Teal",
        bn = "নর্ডিক টিল",
        subtitleEn = "Scandinavian fjord teal & ice mint",
        subtitleBn = "স্ক্যান্ডিনেভিয়ান টিল ও সতেজ মিন্ট",
        lightPrimary = Color(0xFF0F766E),
        lightSecondary = Color(0xFF14B8A6),
        lightCanvasTint = Color(0xFFECFDF5),
        darkPrimary = Color(0xFF2DD4BF),
        darkSecondary = Color(0xFF5EEAD4),
        previewGradient = listOf(Color(0xFF115E59), Color(0xFF0F766E), Color(0xFF2DD4BF))
    ),
    AEGEAN_COBALT(
        en = "Aegean Cobalt",
        bn = "এজিয়ান কোবাল্ট",
        subtitleEn = "Private-banking midnight navy & azure",
        subtitleBn = "ইন্টারন্যাশনাল ব্যাংকিং নেভি ও অ্যাজুর",
        lightPrimary = Color(0xFF1E3A8A),
        lightSecondary = Color(0xFF2563EB),
        lightCanvasTint = Color(0xFFEFF6FF),
        darkPrimary = Color(0xFF60A5FA),
        darkSecondary = Color(0xFF93C5FD),
        previewGradient = listOf(Color(0xFF172554), Color(0xFF1E3A8A), Color(0xFF3B82F6))
    ),
    SOVEREIGN_GOLD(
        en = "Sovereign Gold",
        bn = "রয়্যাল গোল্ড",
        subtitleEn = "Warm amber gold & refined bronze",
        subtitleBn = "উষ্ণ সোনালি অ্যাম্বার ও ব্রোঞ্জ আভা",
        lightPrimary = Color(0xFFB45309),
        lightSecondary = Color(0xFFD97706),
        lightCanvasTint = Color(0xFFFFFBEB),
        darkPrimary = Color(0xFFFBBF24),
        darkSecondary = Color(0xFFFCD34D),
        previewGradient = listOf(Color(0xFF78350F), Color(0xFFB45309), Color(0xFFF59E0B))
    ),
    TOKYO_SAKURA(
        en = "Tokyo Sakura",
        bn = "টোকিও সাকুরা",
        subtitleEn = "Modern rose blossom & berry plum",
        subtitleBn = "আধুনিক সাকুরা গোলাপি ও প্লাম আভা",
        lightPrimary = Color(0xFFBE185D),
        lightSecondary = Color(0xFFEC4899),
        lightCanvasTint = Color(0xFFFDF2F8),
        darkPrimary = Color(0xFFF472B6),
        darkSecondary = Color(0xFFF9A8D4),
        previewGradient = listOf(Color(0xFF831843), Color(0xFFBE185D), Color(0xFFF472B6))
    ),
    SWISS_GRAPHITE(
        en = "Swiss Graphite",
        bn = "সুইস গ্রাফাইট",
        subtitleEn = "Minimal charcoal slate & steel blue",
        subtitleBn = "মিনিমাল গ্রাফাইট স্লেট ও স্টিল ব্লু",
        lightPrimary = Color(0xFF334155),
        lightSecondary = Color(0xFF0284C7),
        lightCanvasTint = Color(0xFFF1F5F9),
        darkPrimary = Color(0xFF94A3B8),
        darkSecondary = Color(0xFF38BDF8),
        previewGradient = listOf(Color(0xFF0F172A), Color(0xFF334155), Color(0xFF64748B))
    ),
    KYOTO_JADE(
        en = "Kyoto Jade",
        bn = "কিয়োটো জেড",
        subtitleEn = "Calm botanical emerald & olive leaf",
        subtitleBn = "প্রশান্ত বোটানিক্যাল জেড ও সবুজ আভা",
        lightPrimary = Color(0xFF15803D),
        lightSecondary = Color(0xFF10B981),
        lightCanvasTint = Color(0xFFF0FDF4),
        darkPrimary = Color(0xFF4ADE80),
        darkSecondary = Color(0xFF34D399),
        previewGradient = listOf(Color(0xFF14532D), Color(0xFF15803D), Color(0xFF4ADE80))
    ),
    CUSTOM(
        en = "Custom Theme",
        bn = "কাস্টম থিম",
        subtitleEn = "Personalized color with auto-contrast",
        subtitleBn = "নিজস্ব রঙ ও অটো-কনট্রাস্ট",
        lightPrimary = Color(0xFF0284C7),
        lightSecondary = Color(0xFF38BDF8),
        lightCanvasTint = Color(0xFFE0F4FF),
        darkPrimary = Color(0xFF38BDF8),
        darkSecondary = Color(0xFF7DD3FC),
        previewGradient = listOf(Color(0xFF0284C7), Color(0xFF7C3AED), Color(0xFFE11D48))
    );

    fun label(lang: AppLanguage): String = if (lang.isBangla) bn else en
    fun subtitle(lang: AppLanguage): String = if (lang.isBangla) subtitleBn else subtitleEn
}

enum class HomeLayoutStyle {
    BALANCE_CARD,
    WALLET_STACK
}

enum class HomeSectionId(val en: String, val bn: String) {
    SUMMARY("Balance Card", "ব্যালেন্স কার্ড"),
    WALLETS("Wallet Carousel", "ওয়ালেট ক্যারোসেল"),
    SHORTCUTS("Quick Shortcuts", "দ্রুত শর্টকাট"),
    RECENT("Recent Activity", "সাম্প্রতিক কার্যকলাপ"),
    BUDGET("Monthly Budget", "মাসিক বাজেট"),
    STREAK("Spending Streak", "ব্যয় নিয়ন্ত্রণ স্ট্রিক"),
    UPCOMING_BILLS("Upcoming Bills", "আসন্ন বিলসমূহ"),
    GOALS("Savings Goals", "সঞ্চয় লক্ষ্য"),
    FINANCIAL_HEALTH("Financial Health", "আর্থিক স্বাস্থ্য");

    fun label(lang: AppLanguage): String = if (lang.isBangla) bn else en

    companion object {
        val LEGACY_DEFAULT_ORDER: List<HomeSectionId> = listOf(
            SUMMARY,
            WALLETS,
            BUDGET,
            STREAK,
            SHORTCUTS,
            RECENT,
            UPCOMING_BILLS,
            GOALS,
            FINANCIAL_HEALTH
        )
    }
}

data class DailyTrendPoint(
    val dayLabel: String,
    val amount: Double,
    val isPeak: Boolean = false
)

data class NetWorthSummary(
    val totalAssets: Double = 0.0,
    val totalLiabilities: Double = 0.0
) {
    val netWorth: Double get() = (totalAssets - totalLiabilities).coerceAtLeast(0.0)
    val assetRatio: Float
        get() {
            val total = totalAssets + totalLiabilities
            return if (total <= 0.0) 1f else (totalAssets / total).toFloat().coerceIn(0f, 1f)
        }
}

data class CategorySpend(
    val category: ExpenseCategory,
    val amount: Double,
    val share: Float,
    val categoryId: String? = null,
    val displayLabelEn: String? = null,
    val displayLabelBn: String? = null,
    val accentColorArgb: Long? = null,
    val iconKey: String? = null
) {
    fun label(language: AppLanguage): String = when {
        language.isBangla && !displayLabelBn.isNullOrBlank() -> displayLabelBn
        !language.isBangla && !displayLabelEn.isNullOrBlank() -> displayLabelEn
        !displayLabelBn.isNullOrBlank() -> displayLabelBn
        !displayLabelEn.isNullOrBlank() -> displayLabelEn
        else -> category.label(language)
    }

    val displayColor: Color
        get() = accentColorArgb?.let { Color(it) } ?: category.color

    val stableKey: String
        get() = categoryId?.takeIf { it.isNotBlank() } ?: category.name
}

data class SmartAlert(
    val id: String,
    val title: String,
    val subtitle: String,
    val isWarning: Boolean,
    val actionRoute: com.example.notifications.NotificationActionRoute = com.example.notifications.NotificationActionRoute.OPEN_HOME,
    val category: com.example.notifications.NotificationCategory = com.example.notifications.NotificationCategory.BUDGET_THRESHOLD,
    val timestampMillis: Long? = null
)

enum class ReceiptDocumentKind {
    BANK_TRANSFER_SLIP,
    RETAIL_DINING_EXPENSE,
    SALE_INCOME_RECEIPT;

    fun badgeLabel(language: AppLanguage): String = when (this) {
        BANK_TRANSFER_SLIP -> if (language.isBangla) "ব্যাংক / ট্রান্সফার স্লিপ" else "Bank / Transfer Slip"
        RETAIL_DINING_EXPENSE -> if (language.isBangla) "রেস্টুরেন্ট / কেনাকাটা রসিদ" else "Dining / Retail Receipt"
        SALE_INCOME_RECEIPT -> if (language.isBangla) "বিক্রয় / আয় রসিদ" else "Sale / Income Invoice"
    }

    fun shortTabLabel(language: AppLanguage): String = when (this) {
        BANK_TRANSFER_SLIP -> if (language.isBangla) "ব্যাংক / ট্রান্সফার" else "Bank / Transfer"
        RETAIL_DINING_EXPENSE -> if (language.isBangla) "কেনাকাটা / ডাইনিং" else "Retail / Dining"
        SALE_INCOME_RECEIPT -> if (language.isBangla) "বিক্রয় / আয়" else "Sale / Income"
    }
}

enum class ReceiptTransferFlow {
    BANK_TO_BANK,
    BANK_TO_MFS,
    MFS_TO_MFS,
    MFS_CASH_OUT,
    MFS_CASH_IN,
    MFS_BANGLA_QR,
    MFS_ADD_MONEY,
    MFS_PAY_BILL,
    INTERNATIONAL_REMITTANCE,
    RETAIL_DINING_BILL,
    SALE_INCOME_VOUCHER,
    GENERAL_SLIP;

    val isBankOrTransferSlip: Boolean
        get() = this in setOf(
            BANK_TO_BANK,
            BANK_TO_MFS,
            MFS_TO_MFS,
            MFS_CASH_OUT,
            MFS_CASH_IN,
            MFS_BANGLA_QR,
            MFS_ADD_MONEY,
            MFS_PAY_BILL,
            INTERNATIONAL_REMITTANCE
        )

    val isMfsFlow: Boolean
        get() = this in setOf(
            BANK_TO_MFS,
            MFS_TO_MFS,
            MFS_CASH_OUT,
            MFS_CASH_IN,
            MFS_BANGLA_QR,
            MFS_ADD_MONEY,
            MFS_PAY_BILL
        )

    fun label(language: AppLanguage): String = when (this) {
        BANK_TO_BANK -> if (language.isBangla) "ব্যাংক → ব্যাংক ট্রান্সফার" else "Bank-to-Bank Transfer"
        BANK_TO_MFS -> if (language.isBangla) "ব্যাংক → MFS ট্রান্সফার" else "Bank-to-MFS Transfer"
        MFS_TO_MFS -> if (language.isBangla) "MFS → MFS ট্রান্সফার" else "MFS-to-MFS Transfer"
        MFS_CASH_OUT -> if (language.isBangla) "MFS ক্যাশ আউট" else "MFS Cash Out"
        MFS_CASH_IN -> if (language.isBangla) "MFS ক্যাশ ইন" else "MFS Cash In"
        MFS_BANGLA_QR -> if (language.isBangla) "বাংলা QR পেমেন্ট" else "Bangla QR Payment"
        MFS_ADD_MONEY -> if (language.isBangla) "MFS অ্যাড মানি" else "MFS Add Money"
        MFS_PAY_BILL -> if (language.isBangla) "MFS বিল পে / রিচার্জ" else "MFS Bill Pay / Recharge"
        INTERNATIONAL_REMITTANCE -> if (language.isBangla) "আন্তর্জাতিক রেমিট্যান্স" else "International Remittance"
        RETAIL_DINING_BILL -> if (language.isBangla) "কেনাকাটা / ডাইনিং বিল" else "Retail / Dining Bill"
        SALE_INCOME_VOUCHER -> if (language.isBangla) "বিক্রয় / আয় ভাউচার" else "Sale / Income Voucher"
        GENERAL_SLIP -> if (language.isBangla) "সাধারণ রসিদ" else "General Receipt"
    }

    companion object {
        fun fromWireName(raw: String?): ReceiptTransferFlow? {
            val cleaned = raw?.trim()?.uppercase()?.replace('-', '_')?.replace(' ', '_') ?: return null
            if (cleaned.isBlank()) return null
            entries.firstOrNull { it.name == cleaned }?.let { return it }
            return when {
                cleaned.contains("REMIT") || cleaned.contains("CROSS_BORDER") || cleaned.contains("INTERNATIONAL") ->
                    INTERNATIONAL_REMITTANCE
                cleaned.contains("BANGLA_QR") || cleaned == "QR" || cleaned.contains("QR_PAY") ->
                    MFS_BANGLA_QR
                cleaned.contains("CASH_OUT") || cleaned.contains("CASHOUT") ->
                    MFS_CASH_OUT
                cleaned.contains("CASH_IN") || cleaned.contains("CASHIN") ->
                    MFS_CASH_IN
                cleaned.contains("ADD_MONEY") ->
                    MFS_ADD_MONEY
                cleaned.contains("PAY_BILL") || cleaned.contains("BILL_PAY") || cleaned.contains("RECHARGE") ->
                    MFS_PAY_BILL
                cleaned.contains("BANK_TO_MFS") || cleaned.contains("BANK_MFS") ->
                    BANK_TO_MFS
                cleaned.contains("MFS_TO_MFS") || cleaned.contains("SEND_MONEY") ->
                    MFS_TO_MFS
                cleaned.contains("BANK_TO_BANK") || cleaned.contains("BEFTN") || cleaned.contains("NPSB") || cleaned.contains("RTGS") ->
                    BANK_TO_BANK
                cleaned.contains("SALE") || cleaned.contains("INCOME") ->
                    SALE_INCOME_VOUCHER
                cleaned.contains("RETAIL") || cleaned.contains("DINING") || cleaned.contains("SHOP") || cleaned.contains("RESTAURANT") ->
                    RETAIL_DINING_BILL
                else -> null
            }
        }
    }
}

data class ReceiptScanResult(
    val merchantName: String,
    val amountBdt: Double,
    val category: ExpenseCategory,
    val dateLabel: String,
    val itemsSummary: String,
    val transactionType: TransactionType = TransactionType.EXPENSE,
    val feeAmount: Double = 0.0,
    val currencyCode: String = "BDT",
    val providerHint: String = "",
    val accountLast4Hint: String = "",
    val referenceId: String = "",
    val referenceType: String = "",
    val timestampMillis: Long? = null,
    val detectedDirectionKeyword: String = "",
    val isLocalFallback: Boolean = false,
    val managedCategoryId: String = "",
    val managedCategoryLabel: String = "",
    val documentKind: ReceiptDocumentKind = ReceiptDocumentKind.RETAIL_DINING_EXPENSE,
    val sourceAccountHint: String = "",
    val destinationAccountHint: String = "",
    val narrationPurpose: String = "",
    val invoiceOrReceiptNo: String = "",
    val purchasedItemsSummary: String = "",
    val transferFlow: ReceiptTransferFlow = ReceiptTransferFlow.GENERAL_SLIP,
    val suggestedSubcategory: String = "",
    val sourceCountryCode: String = "",
    val destinationCountryCode: String = "",
    val destinationCurrencyCode: String = "",
    val destinationAmount: Double = 0.0,
    val exchangeRate: Double = 0.0,
    val recipientNameOrNumber: String = "",
    val paymentChannelLabel: String = ""
)

data class GroundingSource(
    val title: String,
    val uri: String
)

data class SearchGroundingResult(
    val answer: String,
    val searchQueries: List<String>,
    val sources: List<GroundingSource>
)

data class VoiceParsedTransaction(
    val title: String,
    val amountBdt: Double,
    val type: TransactionType,
    val category: ExpenseCategory,
    val accountHint: String,
    val currencyCode: String = "BDT",
    val toAccountHint: String = "",
    val note: String = "",
    val isLocalFallback: Boolean = false,
    val managedCategoryId: String = "",
    val managedCategoryLabel: String = ""
)

fun defaultColorForCash(): Color = BrandCash
