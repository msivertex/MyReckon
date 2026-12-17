package com.example.data.model

import com.example.localization.AppLanguage
import java.util.Locale

/**
 * 15 serialized international-standard card background vector pattern themes selectable in
 * Add/Edit Account and rendered dynamically over any active card color across Home cards,
 * Accounts list, pattern thumbnails, and Live Preview.
 */
enum class CardPatternTheme(
    val serialNumber: Int,
    val id: String,
    val en: String,
    val bn: String,
    val subtitleEn: String,
    val subtitleBn: String
) {
    FACETED_LOW_POLY_MESH(
        serialNumber = 1,
        id = "FACETED_LOW_POLY_MESH",
        en = "Faceted Low-Poly Mesh",
        bn = "ফ্যাসেটেড লো-পলি মেশ",
        subtitleEn = "Crisp triangulated crystal facets",
        subtitleBn = "ত্রিভুজাকার ক্রিস্টাল মেশ টেক্সচার"
    ),
    DIAGONAL_LIGHT_RAYS(
        serialNumber = 2,
        id = "DIAGONAL_LIGHT_RAYS",
        en = "Diagonal Light Rays",
        bn = "ডায়াগোনাল লাইট রেজ",
        subtitleEn = "Sweeping angled luminance shafts",
        subtitleBn = "তির্যক আলোকরশ্মির মসৃণ প্রবাহ"
    ),
    CLASSIC_GUILLOCHE(
        serialNumber = 3,
        id = "CLASSIC_GUILLOCHE",
        en = "Classic Guilloche",
        bn = "ক্লাসিক গিলোশ",
        subtitleEn = "Fine banknote security wave lines",
        subtitleBn = "সূক্ষ্ম ব্যাংকনোট সিকিউরিটি ওয়েভ"
    ),
    MODERN_ABSTRACT_WAVES(
        serialNumber = 4,
        id = "MODERN_ABSTRACT_WAVES",
        en = "Abstract Waves",
        bn = "অ্যাবস্ট্র্যাক্ট ওয়েভস",
        subtitleEn = "Smooth layered fintech ribbons",
        subtitleBn = "মসৃণ ফিনটেক ওয়েভ রিবন"
    ),
    GEOMETRIC_POLY(
        serialNumber = 5,
        id = "GEOMETRIC_POLY",
        en = "Geometric Poly",
        bn = "জিওমেট্রিক পলি",
        subtitleEn = "Architectural polygonal facets",
        subtitleBn = "জ্যামিতিক পলিগন ক্রিস্টাল শেপ"
    ),
    MINIMAL_MATTE_GRADIENT(
        serialNumber = 6,
        id = "MINIMAL_MATTE_GRADIENT",
        en = "Minimal Matte",
        bn = "মিনিমাল ম্যাট",
        subtitleEn = "Clean soft satin matte finish",
        subtitleBn = "পরিচ্ছন্ন সফট ম্যাট ফিনিশ"
    ),
    DYNAMIC_TECH_GRID(
        serialNumber = 7,
        id = "DYNAMIC_TECH_GRID",
        en = "Tech Grid",
        bn = "টেক গ্রিড",
        subtitleEn = "Precision grid & circuit trace",
        subtitleBn = "প্রিসিশন গ্রিড ও সার্কিট লাইন"
    ),
    CONCENTRIC_WAVE_ARCS(
        serialNumber = 8,
        id = "CONCENTRIC_WAVE_ARCS",
        en = "Concentric Wave Arcs",
        bn = "কনসেন্ট্রিক ওয়েভ আর্কস",
        subtitleEn = "Radiating contactless arc rings",
        subtitleBn = "সমকেন্দ্রিক রেডিয়াল ওয়েভ রিং"
    ),
    TURQUOISE_WAVE_MESH(
        serialNumber = 9,
        id = "TURQUOISE_WAVE_MESH",
        en = "Turquoise Wave Mesh",
        bn = "টারকোয়েজ ওয়েভ মেশ",
        subtitleEn = "Woven luminous ribbon wave lattice",
        subtitleBn = "বোনা সিল্কি ওয়েভ মেশ প্যাটার্ন"
    ),
    FROSTED_GLASS_LAYERS(
        serialNumber = 10,
        id = "FROSTED_GLASS_LAYERS",
        en = "Frosted Glass Layers",
        bn = "ফ্রস্টেড গ্লাস লেয়ার্স",
        subtitleEn = "Layered translucent glass panels",
        subtitleBn = "স্বচ্ছ ফ্রস্টেড গ্লাস লেয়ার"
    ),
    TOPOGRAPHIC_CONTOUR_WAVES(
        serialNumber = 11,
        id = "TOPOGRAPHIC_CONTOUR_WAVES",
        en = "Topographic Contour Waves",
        bn = "টপোগ্রাফিক কন্ট্যুর ওয়েভস",
        subtitleEn = "Organic elevation contour isolines",
        subtitleBn = "টপোগ্রাফিক কন্ট্যুর লাইন প্যাটার্ন"
    ),
    PRISM_LIGHT_BEAMS(
        serialNumber = 12,
        id = "PRISM_LIGHT_BEAMS",
        en = "Prism Light Beams",
        bn = "প্রিজম লাইট বিমস",
        subtitleEn = "Refracted angular crystal beams",
        subtitleBn = "প্রিজম প্রতিফলিত আলোক বিম"
    ),
    AURORA_MESH_GRADIENT(
        serialNumber = 13,
        id = "AURORA_MESH_GRADIENT",
        en = "Aurora Mesh Gradient",
        bn = "অরোরা মেশ গ্রেডিয়েন্ট",
        subtitleEn = "Soft adaptive aurora light veils",
        subtitleBn = "কোমল অরোরা গ্রেডিয়েন্ট আভা"
    ),
    DOT_MATRIX_GRID(
        serialNumber = 14,
        id = "DOT_MATRIX_GRID",
        en = "Dot-Matrix Grid",
        bn = "ডট-ম্যাট্রিক্স গ্রিড",
        subtitleEn = "Tapered halftone precision dots",
        subtitleBn = "ডট-ম্যাট্রিক্স হাফটোন প্যাটার্ন"
    ),
    BRUSHED_METALLIC_SHEEN(
        serialNumber = 15,
        id = "BRUSHED_METALLIC_SHEEN",
        en = "Brushed Metallic Sheen",
        bn = "ব্রাশড মেটালিক শিন",
        subtitleEn = "Anodized brushed metal finish",
        subtitleBn = "ব্রাশড মেটালিক প্রিমিয়াম টেক্সচার"
    );

    val serialCode: String
        get() = String.format(Locale.US, "%02d", serialNumber)

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.BN -> bn
        else -> en
    }

    fun numberedLabel(lang: AppLanguage): String = when (lang) {
        AppLanguage.BN -> "$serialCode. $en"
        else -> "$serialCode. $en"
    }

    fun subtitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.BN -> subtitleBn
        else -> subtitleEn
    }

    companion object {
        fun fromStored(raw: String?, fallbackType: AccountType = AccountType.DEBIT_BANK): CardPatternTheme {
            val cleaned = raw?.trim().orEmpty()
            if (cleaned.isNotBlank()) {
                entries.firstOrNull {
                    it.id.equals(cleaned, ignoreCase = true) ||
                        it.name.equals(cleaned, ignoreCase = true) ||
                        it.en.equals(cleaned, ignoreCase = true) ||
                        it.numberedLabel(AppLanguage.EN).equals(cleaned, ignoreCase = true) ||
                        it.serialCode == cleaned
                }?.let { return it }
            }
            return defaultFor(fallbackType)
        }

        fun defaultFor(type: AccountType): CardPatternTheme = when (type) {
            AccountType.MFS, AccountType.DIGITAL_WALLET -> MODERN_ABSTRACT_WAVES
            AccountType.CREDIT_CARD, AccountType.PREPAID_CARD -> FACETED_LOW_POLY_MESH
            else -> CLASSIC_GUILLOCHE
        }
    }
}

/**
 * Country-aware Mobile Financial Services (MFS) sub-categories shown in Add/Edit Account
 * and rendered as the mid-left badge on real-world MFS cards.
 */
enum class MfsSubtype(
    val id: String,
    val en: String,
    val bn: String,
    val hi: String,
    val ar: String,
    val badgeEn: String,
    val badgeBn: String
) {
    PERSONAL(
        id = "PERSONAL",
        en = "Personal",
        bn = "পার্সোনাল",
        hi = "पर्सनल",
        ar = "شخصي",
        badgeEn = "Personal",
        badgeBn = "পার্সোনাল"
    ),
    AGENT(
        id = "AGENT",
        en = "Agent",
        bn = "এজেন্ট",
        hi = "एजेंट",
        ar = "وكيل",
        badgeEn = "Agent",
        badgeBn = "এজেন্ট"
    ),
    MERCHANT(
        id = "MERCHANT",
        en = "Merchant",
        bn = "মার্চেন্ট",
        hi = "मर्चेंट",
        ar = "تاجر",
        badgeEn = "Merchant",
        badgeBn = "মার্চেন্ট"
    ),
    SAVINGS_DPS(
        id = "SAVINGS_DPS",
        en = "Savings / DPS",
        bn = "সেভিংস / ডিপিএস",
        hi = "सेविंग्स / डीपीएस",
        ar = "ادخار / وديعة",
        badgeEn = "Savings / DPS",
        badgeBn = "সেভিংস / ডিপিএস"
    ),
    ISLAMIC_SHARIAH(
        id = "ISLAMIC_SHARIAH",
        en = "Islamic / Shariah",
        bn = "ইসলামিক / শরীয়াহ",
        hi = "इस्लामिक / शरिया",
        ar = "إسلامي / شرعي",
        badgeEn = "Islamic",
        badgeBn = "ইসলামিক"
    );

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.BN -> bn
        AppLanguage.HI -> hi
        AppLanguage.AR -> ar
        else -> en
    }

    fun badgeLabel(lang: AppLanguage): String = when (lang) {
        AppLanguage.BN -> badgeBn
        AppLanguage.HI -> hi
        AppLanguage.AR -> ar
        else -> badgeEn
    }

    companion object {
        fun fromStored(raw: String?): MfsSubtype? {
            val cleaned = raw?.trim().orEmpty()
            if (cleaned.isBlank()) return null
            val lower = cleaned.lowercase(Locale.ROOT)
            return entries.firstOrNull { subtype ->
                subtype.id.equals(cleaned, ignoreCase = true) ||
                    subtype.en.equals(cleaned, ignoreCase = true) ||
                    subtype.bn.equals(cleaned, ignoreCase = true) ||
                    subtype.hi.equals(cleaned, ignoreCase = true) ||
                    subtype.ar.equals(cleaned, ignoreCase = true) ||
                    subtype.badgeEn.equals(cleaned, ignoreCase = true) ||
                    subtype.badgeBn.equals(cleaned, ignoreCase = true)
            } ?: when {
                lower.contains("agent") || lower.contains("এজেন্ট") -> AGENT
                lower.contains("merchant") || lower.contains("মার্চেন্ট") || lower.contains("business") -> MERCHANT
                lower.contains("dps") || lower.contains("saving") || lower.contains("ডিপিএস") || lower.contains("সেভিংস") -> SAVINGS_DPS
                lower.contains("islamic") || lower.contains("shariah") || lower.contains("sharia") || lower.contains("ইসলামিক") || lower.contains("শরীয়াহ") -> ISLAMIC_SHARIAH
                lower.contains("personal") || lower.contains("পার্সোনাল") || lower.contains("individual") -> PERSONAL
                else -> null
            }
        }

        /**
         * Adapts the ordered list of relevant MFS account sub-categories based on selected country.
         */
        fun optionsForCountry(country: AppCountry): List<MfsSubtype> = when (country.code.uppercase(Locale.ROOT)) {
            "BD" -> listOf(PERSONAL, AGENT, MERCHANT, SAVINGS_DPS, ISLAMIC_SHARIAH)
            "KW", "SA", "AE", "QA", "OM", "BH" -> listOf(PERSONAL, MERCHANT, ISLAMIC_SHARIAH, SAVINGS_DPS, AGENT)
            "PK", "MY", "ID" -> listOf(PERSONAL, MERCHANT, AGENT, ISLAMIC_SHARIAH, SAVINGS_DPS)
            "IN", "NP", "LK" -> listOf(PERSONAL, MERCHANT, AGENT, SAVINGS_DPS)
            else -> listOf(PERSONAL, MERCHANT, SAVINGS_DPS, AGENT, ISLAMIC_SHARIAH)
        }
    }
}

/**
 * Country-aware ordering and contextual labeling for Banking sub-categories.
 */
object CountryBankingSubtypes {
    private val gccCodes = setOf("KW", "SA", "AE", "QA", "OM", "BH")
    private val northAmericaCodes = setOf("US", "CA")

    fun optionsForCountry(country: AppCountry): List<BankSubtype> = when (country.code.uppercase(Locale.ROOT)) {
        "BD" -> listOf(
            BankSubtype.SALARY,
            BankSubtype.SAVINGS,
            BankSubtype.CURRENT,
            BankSubtype.DPS,
            BankSubtype.FDR,
            BankSubtype.ISLAMIC,
            BankSubtype.FOREIGN_CURRENCY
        )
        in gccCodes -> listOf(
            BankSubtype.SALARY,
            BankSubtype.SAVINGS,
            BankSubtype.CURRENT,
            BankSubtype.ISLAMIC,
            BankSubtype.FDR,
            BankSubtype.FOREIGN_CURRENCY,
            BankSubtype.DPS
        )
        "PK", "MY", "ID" -> listOf(
            BankSubtype.SALARY,
            BankSubtype.SAVINGS,
            BankSubtype.CURRENT,
            BankSubtype.ISLAMIC,
            BankSubtype.FDR,
            BankSubtype.DPS,
            BankSubtype.FOREIGN_CURRENCY
        )
        in northAmericaCodes -> listOf(
            BankSubtype.CURRENT,
            BankSubtype.SAVINGS,
            BankSubtype.SALARY,
            BankSubtype.FDR,
            BankSubtype.DPS,
            BankSubtype.FOREIGN_CURRENCY,
            BankSubtype.ISLAMIC
        )
        else -> listOf(
            BankSubtype.SALARY,
            BankSubtype.SAVINGS,
            BankSubtype.CURRENT,
            BankSubtype.FDR,
            BankSubtype.DPS,
            BankSubtype.FOREIGN_CURRENCY,
            BankSubtype.ISLAMIC
        )
    }

    fun localizedLabel(
        subtype: BankSubtype,
        language: AppLanguage,
        country: AppCountry? = null
    ): String {
        val code = country?.code?.uppercase(Locale.ROOT).orEmpty()
        if (language == AppLanguage.EN) {
            if (subtype == BankSubtype.ISLAMIC && code in gccCodes) return "Islamic / Wakala"
            if (subtype == BankSubtype.CURRENT && code in northAmericaCodes) return "Checking Account"
            if (subtype == BankSubtype.DPS && code !in setOf("BD")) return "Recurring Deposit"
            if (subtype == BankSubtype.FDR && code !in setOf("BD", "IN", "PK")) return "Fixed Deposit"
        }
        return subtype.label(language)
    }
}
