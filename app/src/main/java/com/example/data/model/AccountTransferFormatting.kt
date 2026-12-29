package com.example.data.model

import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.market.MarketSnapshot
import com.example.localization.AppLanguage
import com.example.localization.BdtFormatter
import java.util.Locale

data class TransferCalculationBreakdown(
    val sourceCurrencyCode: String,
    val destCurrencyCode: String,
    val sourceAmount: Double,
    val exchangeRate: Double,
    val baseConvertedAmount: Double,
    val adjustmentPercent: Double,
    val percentAdjustmentAmount: Double,
    val fixedAdjustmentAmount: Double,
    val finalCreditedAmount: Double,
    val isCrossCurrency: Boolean
) {
    val hasAdjustment: Boolean
        get() = kotlin.math.abs(adjustmentPercent) >= 0.0001 || kotlin.math.abs(fixedAdjustmentAmount) >= 0.0005
}

object TransferConversionCalculator {

    const val BANGLADESH_REMITTANCE_INCENTIVE_PERCENT: Double = 2.5

    /**
     * Smart country/currency auto-fill for transfer percentage adjustment:
     * - Foreign currency -> Bangladesh (BDT) destination: auto-fills 2.5% (manually editable/clearable).
     * - Countries/currencies without a flat percentage cash incentive (INR, PKR, LKR, NPR, USD, etc.)
     *   or same-currency transfers: defaults to 0%.
     */
    fun defaultAdjustmentPercent(
        sourceCurrencyCode: String,
        destCurrencyCode: String,
        userCountryCode: String = "BD"
    ): Double {
        val src = AppCurrency.fromCode(sourceCurrencyCode).code
        val dst = AppCurrency.fromCode(destCurrencyCode).code
        if (src.equals(dst, ignoreCase = true)) return 0.0
        val normalizedCountry = userCountryCode.trim().uppercase(Locale.US)
        val isBangladeshDestination = dst.equals("BDT", ignoreCase = true) ||
            (normalizedCountry == "BD" && dst.equals("BDT", ignoreCase = true))
        return if (isBangladeshDestination) BANGLADESH_REMITTANCE_INCENTIVE_PERCENT else 0.0
    }

    fun calculate(
        sourceAmount: Double,
        sourceCurrencyCode: String,
        destCurrencyCode: String,
        exchangeRate: Double,
        adjustmentPercent: Double = 0.0,
        fixedAdjustmentAmount: Double = 0.0
    ): TransferCalculationBreakdown {
        val src = AppCurrency.fromCode(sourceCurrencyCode).code
        val dst = AppCurrency.fromCode(destCurrencyCode).code
        val isCross = !src.equals(dst, ignoreCase = true)
        val safeSource = if (sourceAmount.isFinite() && sourceAmount > 0.0) sourceAmount else 0.0
        val safeRate = if (!isCross) {
            1.0
        } else {
            exchangeRate.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
        }
        val safePct = if (adjustmentPercent.isFinite()) {
            adjustmentPercent.coerceIn(-99.9, 500.0)
        } else {
            0.0
        }
        val safeFixed = if (fixedAdjustmentAmount.isFinite()) fixedAdjustmentAmount else 0.0

        val destDecimals = AppCurrency.fromCode(dst).decimalPlaces.coerceIn(2, 3)
        val baseConverted = roundCurrency(safeSource * safeRate, destDecimals)
        val pctAmount = if (kotlin.math.abs(safePct) < 0.0001) {
            0.0
        } else {
            roundCurrency(baseConverted * (safePct / 100.0), destDecimals)
        }
        val fixedRounded = if (kotlin.math.abs(safeFixed) < 0.0005) {
            0.0
        } else {
            roundCurrency(safeFixed, destDecimals)
        }
        val finalCredited = roundCurrency(
            (baseConverted + pctAmount + fixedRounded).coerceAtLeast(0.0),
            destDecimals
        )

        return TransferCalculationBreakdown(
            sourceCurrencyCode = src,
            destCurrencyCode = dst,
            sourceAmount = safeSource,
            exchangeRate = safeRate,
            baseConvertedAmount = baseConverted,
            adjustmentPercent = if (kotlin.math.abs(safePct) < 0.0001) 0.0 else safePct,
            percentAdjustmentAmount = pctAmount,
            fixedAdjustmentAmount = fixedRounded,
            finalCreditedAmount = finalCredited,
            isCrossCurrency = isCross
        )
    }

    fun formatPercentValue(percent: Double, includePlusSign: Boolean = true): String {
        val cleaned = if (kotlin.math.abs(percent) < 0.0001) 0.0 else percent
        val sign = when {
            cleaned < 0.0 -> "-"
            cleaned > 0.0 && includePlusSign -> "+"
            else -> ""
        }
        val absVal = kotlin.math.abs(cleaned)
        val formatted = String.format(Locale.US, "%.2f", absVal)
            .trimEnd('0')
            .trimEnd('.')
        return "$sign$formatted%"
    }

    fun formatLocalizedPercent(
        percent: Double,
        language: AppLanguage,
        includePlusSign: Boolean = true
    ): String {
        val ascii = formatPercentValue(percent, includePlusSign)
        return if (language.isBangla) BdtFormatter.toBanglaDigits(ascii) else ascii
    }

    fun formatEditableDecimal(value: Double): String {
        if (!value.isFinite() || kotlin.math.abs(value) < 0.0001) return ""
        return String.format(Locale.US, "%.2f", value)
            .trimEnd('0')
            .trimEnd('.')
    }

    fun sanitizeSignedDecimalInput(raw: String, maxLength: Int = 10): String {
        val sb = StringBuilder()
        var hasDot = false
        for ((index, ch) in raw.trim().withIndex()) {
            when {
                (ch == '+' || ch == '-') && index == 0 && sb.isEmpty() -> sb.append(ch)
                ch.isDigit() -> sb.append(ch)
                ch == '.' && !hasDot -> {
                    hasDot = true
                    sb.append(ch)
                }
            }
            if (sb.length >= maxLength) break
        }
        return sb.toString()
    }

    fun parseSignedDecimalOrZero(raw: String): Double {
        val cleaned = raw.trim()
        if (cleaned.isEmpty() || cleaned == "+" || cleaned == "-" || cleaned == "." || cleaned == "+." || cleaned == "-.") {
            return 0.0
        }
        return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
    }

    private fun roundCurrency(value: Double, decimals: Int): Double {
        if (!value.isFinite()) return 0.0
        val factor = when (decimals) {
            0 -> 1.0
            1 -> 10.0
            2 -> 100.0
            else -> 1000.0
        }
        return kotlin.math.round(value * factor) / factor
    }
}

data class ParsedTransferDetail(
    val sourceCurrencyCode: String,
    val destCurrencyCode: String,
    val sourceAmount: Double,
    val receivedAmount: Double,
    val exchangeRate: Double,
    val userNote: String,
    val isCrossCurrency: Boolean,
    val isRecordedRate: Boolean,
    val baseConvertedAmount: Double = receivedAmount,
    val adjustmentPercent: Double = 0.0,
    val percentAdjustmentAmount: Double = 0.0,
    val fixedAdjustmentAmount: Double = 0.0
) {
    val hasAdjustment: Boolean
        get() = kotlin.math.abs(adjustmentPercent) >= 0.0001 || kotlin.math.abs(fixedAdjustmentAmount) >= 0.0005
}

object AccountNameResolver {

    private val placeholderNames = setOf("-", "—", "–", "n/a", "none", "null")

    fun currencyShortLabel(currencyCode: String): String {
        return AppCurrency.fromCode(currencyCode).code
    }

    fun defaultAccountName(
        type: AccountType,
        bankOrProvider: String = "",
        accountSubtype: String = "",
        cardNetwork: String = "",
        currencyCode: String = AppCurrency.BDT.code,
        language: AppLanguage = AppLanguage.EN
    ): String {
        val rawProvider = bankOrProvider.trim().takeUnless { isPlaceholder(it) }.orEmpty()
        val provider = if (rawProvider.isNotBlank()) resolveProviderText(type, rawProvider, language) else ""
        val rawSubtype = accountSubtype.trim().takeUnless { isPlaceholder(it) }.orEmpty()
        val subtype = if (rawSubtype.isNotBlank()) resolveSubtypeText(rawSubtype, language) else ""
        val network = cardNetwork.trim().takeUnless { isPlaceholder(it) }.orEmpty()
        val curLabel = currencyShortLabel(currencyCode)

        return when (type) {
            AccountType.CASH -> {
                val cashWord = when (language) {
                    AppLanguage.BN -> "নগদ টাকা"
                    AppLanguage.HI -> "नकद"
                    AppLanguage.AR -> "نقدي"
                    else -> "Cash"
                }
                "$cashWord ($curLabel)"
            }
            AccountType.MFS, AccountType.DIGITAL_WALLET -> {
                val baseProvider = provider.ifBlank {
                    when (type) {
                        AccountType.DIGITAL_WALLET -> when (language) {
                            AppLanguage.BN -> "ডিজিটাল ওয়ালেট"
                            AppLanguage.HI -> "डिजिटल वॉलेट"
                            AppLanguage.AR -> "محفظة رقمية"
                            else -> "Digital Wallet"
                        }
                        else -> when (language) {
                            AppLanguage.BN -> "মোবাইল ওয়ালেট"
                            AppLanguage.HI -> "मोबाइल वॉलेट"
                            AppLanguage.AR -> "محفظة إلكترونية"
                            else -> "Mobile Wallet"
                        }
                    }
                }
                val suffix = when (language) {
                    AppLanguage.BN -> "ওয়ালেট"
                    AppLanguage.HI -> "वॉलेट"
                    AppLanguage.AR -> "محفظة"
                    else -> "Wallet"
                }
                if (baseProvider.contains("wallet", ignoreCase = true) ||
                    baseProvider.contains("ওয়ালেট") ||
                    baseProvider.contains("ওয়ালেট") ||
                    baseProvider.contains("वॉलेट") ||
                    baseProvider.contains("محفظة")
                ) {
                    baseProvider
                } else {
                    "$baseProvider $suffix"
                }
            }
            AccountType.CREDIT_CARD -> {
                val baseProvider = provider.ifBlank {
                    when (language) {
                        AppLanguage.BN -> "ব্যাংক"
                        AppLanguage.HI -> "बैंक"
                        AppLanguage.AR -> "بنك"
                        else -> "Bank"
                    }
                }
                val creditWord = when (language) {
                    AppLanguage.BN -> "ক্রেডিট কার্ড"
                    AppLanguage.HI -> "क्रेडिट कार्ड"
                    AppLanguage.AR -> "بطاقة ائتمان"
                    else -> "Credit Card"
                }
                val suffix = when {
                    subtype.isNotBlank() && !baseProvider.contains(subtype, ignoreCase = true) -> subtype
                    network.isNotBlank() && !baseProvider.contains(network, ignoreCase = true) ->
                        "$network $creditWord"
                    else -> creditWord
                }
                "$baseProvider $suffix".trim()
            }
            AccountType.PREPAID_CARD -> {
                val baseProvider = provider.ifBlank {
                    when (language) {
                        AppLanguage.BN -> "প্রিপেইড কার্ড"
                        AppLanguage.HI -> "प्रीपेड कार्ड"
                        AppLanguage.AR -> "بطاقة مسبقة الدفع"
                        else -> "Prepaid Card"
                    }
                }
                val prepaidWord = when (language) {
                    AppLanguage.BN -> "প্রিপেইড কার্ড"
                    AppLanguage.HI -> "प्रीपेड कार्ड"
                    AppLanguage.AR -> "بطاقة مسبقة الدفع"
                    else -> "Prepaid Card"
                }
                val suffix = when {
                    baseProvider.contains(prepaidWord, ignoreCase = true) -> ""
                    subtype.isNotBlank() && !baseProvider.contains(subtype, ignoreCase = true) -> subtype
                    network.isNotBlank() && !baseProvider.contains(network, ignoreCase = true) ->
                        "$network $prepaidWord"
                    else -> prepaidWord
                }
                if (suffix.isNotBlank()) "$baseProvider $suffix".trim() else baseProvider
            }
            AccountType.DEBIT_BANK -> {
                val baseProvider = provider.ifBlank {
                    when (language) {
                        AppLanguage.BN -> "ব্যাংক অ্যাকাউন্ট"
                        AppLanguage.HI -> "बैंक खाता"
                        AppLanguage.AR -> "حساب بنكي"
                        else -> "Bank Account"
                    }
                }
                val suffix = when {
                    subtype.isNotBlank() && !baseProvider.contains(subtype, ignoreCase = true) -> subtype
                    network.isNotBlank() && !baseProvider.contains(network, ignoreCase = true) -> network
                    else -> ""
                }
                if (suffix.isNotBlank()) "$baseProvider $suffix".trim() else baseProvider
            }
            AccountType.INVESTMENT -> {
                if (provider.isNotBlank()) {
                    provider
                } else {
                    val invWord = when (language) {
                        AppLanguage.BN -> "ইনভেস্টমেন্ট"
                        AppLanguage.HI -> "निवेश"
                        AppLanguage.AR -> "استثمار"
                        else -> "Investment"
                    }
                    "$invWord ($curLabel)"
                }
            }
            AccountType.BUSINESS -> {
                if (provider.isNotBlank()) {
                    provider
                } else {
                    val bizWord = when (language) {
                        AppLanguage.BN -> "বিজনেস"
                        AppLanguage.HI -> "व्यापार"
                        AppLanguage.AR -> "أعمال"
                        else -> "Business"
                    }
                    "$bizWord ($curLabel)"
                }
            }
        }
    }

    /**
     * Resolves an account's `bankOrProvider` (bank name, MFS wallet provider, or investment/custom
     * business sector) into [language], falling back safely to the saved text for proper names.
     */
    fun resolveBankOrProvider(
        account: AccountEntity,
        language: AppLanguage = AppLanguage.EN
    ): String {
        val raw = account.bankOrProvider.trim()
        if (raw.isBlank() || isPlaceholder(raw)) return ""
        return resolveProviderText(account.type, raw, language)
    }

    /**
     * Resolves an account's `accountSubtype` (e.g. Salary Account, Savings Account, Partnership note)
     * into [language], falling back safely to the saved text when untranslatable.
     */
    fun resolveAccountSubtype(
        account: AccountEntity,
        language: AppLanguage = AppLanguage.EN
    ): String {
        val raw = account.accountSubtype.trim()
        if (raw.isBlank() || isPlaceholder(raw)) return ""
        return resolveSubtypeText(raw, language)
    }

    private fun resolveProviderText(
        type: AccountType,
        rawProvider: String,
        language: AppLanguage
    ): String {
        val trimmed = rawProvider.trim()
        if (trimmed.isBlank()) return ""

        if (type.isInvestmentOrBusiness) {
            return BusinessSectorCatalog.resolveSectorLabel(trimmed, language)
        }

        val norm = com.example.localization.CustomLabelLocalizationEngine.normalizeKey(trimmed)
        if (type.isWallet) {
            InternationalMfsCatalog.allProviders().firstOrNull { p ->
                com.example.localization.CustomLabelLocalizationEngine.normalizeKey(p.en) == norm ||
                    com.example.localization.CustomLabelLocalizationEngine.normalizeKey(p.bn) == norm
            }?.let { return it.label(language) }
        }

        if (type.isBankOrCard) {
            InternationalBankCatalog.all.firstOrNull { b ->
                com.example.localization.CustomLabelLocalizationEngine.normalizeKey(b.en) == norm ||
                    com.example.localization.CustomLabelLocalizationEngine.normalizeKey(b.bn) == norm
            }?.let { return it.label(language) }
        }

        return com.example.localization.CustomLabelLocalizationEngine.resolveRawText(trimmed, language)
    }

    private fun resolveSubtypeText(rawSubtype: String, language: AppLanguage): String {
        val trimmed = rawSubtype.trim()
        if (trimmed.isBlank()) return ""
        BankSubtype.fromStored(trimmed)?.let { return it.label(language) }
        MfsSubtype.fromStored(trimmed)?.let { return it.label(language) }
        return com.example.localization.CustomLabelLocalizationEngine.resolveRawText(trimmed, language)
    }

    fun resolveAccountName(
        account: AccountEntity,
        language: AppLanguage = AppLanguage.EN
    ): String {
        val trimmed = account.name.trim()
        if (trimmed.isBlank() || isPlaceholder(trimmed)) {
            return defaultAccountName(
                type = account.type,
                bankOrProvider = account.bankOrProvider,
                accountSubtype = account.accountSubtype,
                cardNetwork = account.cardNetwork,
                currencyCode = account.currencyCode,
                language = language
            )
        }

        // Preserve protected proper/brand wallet names (e.g., "Money Bag KW") untouched
        if (com.example.localization.CustomLabelLocalizationEngine.isProtectedBrandLabel(trimmed)) {
            return trimmed
        }

        val norm = com.example.localization.CustomLabelLocalizationEngine.normalizeKey(trimmed)

        // 1. If the stored name matches an auto-generated default name in EN/BN/HI/AR,
        //    re-render it dynamically in the active app language.
        val generatedCandidates = listOf(AppLanguage.EN, AppLanguage.BN, AppLanguage.HI, AppLanguage.AR)
        if (generatedCandidates.any { candidateLang ->
                com.example.localization.CustomLabelLocalizationEngine.normalizeKey(
                    defaultAccountName(
                        type = account.type,
                        bankOrProvider = account.bankOrProvider,
                        accountSubtype = account.accountSubtype,
                        cardNetwork = account.cardNetwork,
                        currencyCode = account.currencyCode,
                        language = candidateLang
                    )
                ) == norm
            }
        ) {
            return defaultAccountName(
                type = account.type,
                bankOrProvider = account.bankOrProvider,
                accountSubtype = account.accountSubtype,
                cardNetwork = account.cardNetwork,
                currencyCode = account.currencyCode,
                language = language
            )
        }

        // 2. Built-in provider/sector exact name or "<KnownProvider> <TranslatableSuffix>"
        if (account.type.isInvestmentOrBusiness) {
            BusinessSectorCatalog.findMatchingSector(trimmed)?.let { return it.label(language) }
        }
        val rawProvider = account.bankOrProvider.trim()
        if (rawProvider.isNotBlank()) {
            val provEn = resolveProviderText(account.type, rawProvider, AppLanguage.EN)
            val provBn = resolveProviderText(account.type, rawProvider, AppLanguage.BN)
            val provTarget = resolveProviderText(account.type, rawProvider, language)
            val provForms = listOf(rawProvider, provEn, provBn).filter { it.isNotBlank() }.distinct()
            if (provForms.any {
                    com.example.localization.CustomLabelLocalizationEngine.normalizeKey(it) == norm
                }
            ) {
                return provTarget
            }
            for (form in provForms) {
                if (trimmed.length > form.length + 1 &&
                    trimmed.startsWith(form, ignoreCase = true) &&
                    trimmed[form.length] == ' '
                ) {
                    val suffixRaw = trimmed.substring(form.length + 1).trim()
                    if (isAccountTypeSuffix(suffixRaw)) {
                        val resolvedSuffix = com.example.localization.CustomLabelLocalizationEngine
                            .resolveRawText(suffixRaw, language)
                        if (!resolvedSuffix.equals(suffixRaw, ignoreCase = true) ||
                            !provTarget.equals(form, ignoreCase = true)
                        ) {
                            return "$provTarget $resolvedSuffix".trim()
                        }
                    }
                }
            }
        }

        // 3. Unified dictionary & persistent online translation cache (with safe fallback to `trimmed`)
        return com.example.localization.CustomLabelLocalizationEngine.resolveRawText(trimmed, language)
    }

    private val translatableAccountSuffixes = setOf(
        "wallet", "ওয়ালেট", "ওয়ালেট", "वॉलेट", "محفظة",
        "salary account", "স্যালারি অ্যাকাউন্ট", "স্যালারি একাউন্ট", "বেতন অ্যাকাউন্ট", "सैलरी अकाउंट", "حساب الراتب",
        "savings account", "saving account", "সেভিংস অ্যাকাউন্ট", "সেভিংস একাউন্ট", "সঞ্চয় অ্যাকাউন্ট", "সঞ্চয় অ্যাকাউন্ট", "बचत खाता", "حساب التوفير",
        "current account", "কারেন্ট অ্যাকাউন্ট", "কারেন্ট একাউন্ট", "চলতি হিসাব", "चालू खाता", "حساب جاري",
        "personal account", "পার্সোনাল অ্যাকাউন্ট", "ব্যক্তিগত অ্যাকাউন্ট", "व्यक्तिगत खाता", "حساب شخصي",
        "business account", "বিজনেস অ্যাকাউন্ট", "ব্যবসায়িক অ্যাকাউন্ট", "बिजनेस अकाउंट", "حساب تجاري",
        "joint account", "জয়েন্ট অ্যাকাউন্ট", "জয়েন্ট অ্যাকাউন্ট", "संयुक्त खाता", "حساب مشترك",
        "family account", "ফ্যামিলি অ্যাকাউন্ট", "पारिवारिक खाता", "حساب عائلي",
        "credit card", "ক্রেডিট কার্ড", "क्रेडिट कार्ड", "بطاقة ائتمان",
        "debit card", "ডেবিট কার্ড", "डेबिट कार्ड", "بطاقة خصم",
        "prepaid card", "প্রিপেইড কার্ড", "प्रीपेड कार्ड", "بطاقة مسبقة الدفع",
        "bank account", "ব্যাংক অ্যাকাউন্ট", "बैंक खाता", "حساب بنكي"
    ).map { com.example.localization.CustomLabelLocalizationEngine.normalizeKey(it) }.toSet()

    private fun isAccountTypeSuffix(suffix: String): Boolean {
        return com.example.localization.CustomLabelLocalizationEngine.normalizeKey(suffix) in translatableAccountSuffixes
    }

    fun normalizeAccountForSave(
        account: AccountEntity,
        language: AppLanguage = AppLanguage.EN
    ): AccountEntity {
        val normalizedCurrency = AppCurrency.fromCode(account.currencyCode).code
        val trimmedName = account.name.trim()
        val resolvedName = if (trimmedName.isNotBlank() && !isPlaceholder(trimmedName)) {
            trimmedName
        } else {
            defaultAccountName(
                type = account.type,
                bankOrProvider = account.bankOrProvider,
                accountSubtype = account.accountSubtype,
                cardNetwork = account.cardNetwork,
                currencyCode = normalizedCurrency,
                language = language
            )
        }
        val multiEnabled = account.isMultiCurrency && account.supportsMultiCurrency
        val normalizedSecondaryCurrency = if (multiEnabled) {
            val candidate = AppCurrency.fromCodeOrNull(account.secondaryCurrencyCode)?.code
                ?: if (normalizedCurrency != AppCurrency.USD.code) AppCurrency.USD.code else AppCurrency.EUR.code
            if (candidate.equals(normalizedCurrency, ignoreCase = true)) {
                if (normalizedCurrency != AppCurrency.USD.code) AppCurrency.USD.code else AppCurrency.EUR.code
            } else {
                candidate
            }
        } else {
            ""
        }
        val normalizedSecondaryBalance = if (multiEnabled && account.secondaryBalance.isFinite()) {
            account.secondaryBalance.coerceAtLeast(0.0)
        } else {
            0.0
        }
        val normalizedSecondaryLimit = if (multiEnabled && account.type == AccountType.CREDIT_CARD && account.secondaryCreditLimit.isFinite()) {
            account.secondaryCreditLimit.coerceAtLeast(0.0)
        } else {
            0.0
        }
        return account.copy(
            name = resolvedName,
            currencyCode = normalizedCurrency,
            bankOrProvider = account.bankOrProvider.trim(),
            accountSubtype = account.accountSubtype.trim(),
            cardNetwork = account.cardNetwork.trim(),
            accountNumberLast4 = account.accountNumberLast4.trim(),
            isMultiCurrency = multiEnabled,
            secondaryCurrencyCode = normalizedSecondaryCurrency,
            secondaryBalance = normalizedSecondaryBalance,
            secondaryCreditLimit = normalizedSecondaryLimit
        )
    }

    private val holderNamePrefixes = setOf(
        "md", "md.", "mohammad", "mohammed", "muhammad", "muhammed", "mohd", "mohd.",
        "mr", "mr.", "mrs", "mrs.", "ms", "ms.", "dr", "dr.", "engr", "engr.",
        "মোঃ", "মো:", "মো.", "মোহাম্মদ", "মুহাম্মদ", "জনাব"
    )

    private fun normalizePersonTokens(raw: String): List<String> {
        return raw.trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("""[.,:;]+"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.isNotBlank() && it !in holderNamePrefixes }
    }

    internal fun isHolderOrProfileName(
        rawName: String,
        profileUserName: String = "",
        allAccounts: List<AccountEntity> = emptyList(),
        currentAccountId: Long = -1L
    ): Boolean {
        val trimmed = rawName.trim()
        if (trimmed.isBlank()) return false
        val nameTokens = normalizePersonTokens(trimmed)
        if (nameTokens.isEmpty()) return false

        if (profileUserName.isNotBlank()) {
            val profileTokens = normalizePersonTokens(profileUserName)
            if (profileTokens.isNotEmpty() && (
                    nameTokens == profileTokens ||
                        (nameTokens.size >= 2 && profileTokens.size >= 2 &&
                            (profileTokens.containsAll(nameTokens) || nameTokens.containsAll(profileTokens)))
                    )
            ) {
                return true
            }
        }

        return allAccounts.any { peer ->
            peer.id != currentAccountId &&
                peer.type != AccountType.CASH &&
                peer.name.isNotBlank() &&
                normalizePersonTokens(peer.name).let { peerTokens ->
                    peerTokens.isNotEmpty() && (
                        peerTokens == nameTokens ||
                            (nameTokens.size >= 2 && peerTokens.size >= 2 &&
                                (peerTokens.containsAll(nameTokens) || nameTokens.containsAll(peerTokens)))
                        )
                }
        }
    }

    /**
     * Unified payment account / card / MFS / cash wallet display label used consistently across
     * Activity List, Transaction Details, Transfers, PDF/CSV Reports, Vouchers, Search, and
     * Wallet Selectors — always showing the specific account/card/wallet identity instead of the
     * account holder's or user profile's name.
     */
    fun resolveWalletDisplayLabel(
        account: AccountEntity,
        allAccounts: List<AccountEntity> = emptyList(),
        language: AppLanguage = AppLanguage.EN,
        profileUserName: String = ""
    ): String = formatWalletSelectorChipLabel(
        account = account,
        allAccounts = allAccounts,
        language = language,
        profileUserName = profileUserName
    )

    fun formatTransferEndpoint(
        account: AccountEntity,
        allAccounts: List<AccountEntity>,
        language: AppLanguage = AppLanguage.EN,
        forceDisambiguate: Boolean = false,
        profileUserName: String = ""
    ): String {
        val baseLabel = resolveWalletDisplayLabel(
            account = account,
            allAccounts = allAccounts,
            language = language,
            profileUserName = profileUserName
        )
        if (!forceDisambiguate) {
            return baseLabel
        }
        val digits = account.accountNumberLast4.filter { it.isDigit() }.takeLast(4)
        if (digits.length == 4 && !baseLabel.contains(digits)) {
            return "$baseLabel •$digits"
        }
        val curLabel = currencyShortLabel(account.currencyCode)
        if (!baseLabel.contains(curLabel, ignoreCase = true)) {
            return "$baseLabel ($curLabel)"
        }
        return baseLabel
    }

    private fun formatFallbackNonBankLabel(
        account: AccountEntity,
        allAccounts: List<AccountEntity>,
        language: AppLanguage,
        profileUserName: String
    ): String {
        val rawName = account.name.trim()
        val isHolder = isHolderOrProfileName(
            rawName = rawName,
            profileUserName = profileUserName,
            allAccounts = allAccounts,
            currentAccountId = account.id
        )
        val baseName = if (rawName.isBlank() || isPlaceholder(rawName) || isHolder) {
            defaultAccountName(
                type = account.type,
                bankOrProvider = account.bankOrProvider,
                accountSubtype = account.accountSubtype,
                cardNetwork = account.cardNetwork,
                currencyCode = account.currencyCode,
                language = language
            )
        } else {
            resolveAccountName(account, language)
        }
        val hasSameNamePeer = allAccounts.any { peer ->
            peer.id != account.id &&
                resolveAccountName(peer, language).equals(baseName, ignoreCase = true)
        }
        if (!hasSameNamePeer) {
            return baseName
        }
        val curLabel = currencyShortLabel(account.currencyCode)
        val provider = resolveBankOrProvider(account, language)
            .takeUnless { isPlaceholder(it) || baseName.contains(it, ignoreCase = true) }
            .orEmpty()
        val tagParts = buildList {
            if (provider.isNotBlank()) add(provider)
            if (!baseName.contains(curLabel, ignoreCase = true)) add(curLabel)
        }
        return if (tagParts.isNotEmpty()) {
            "$baseName (${tagParts.joinToString(" • ")})"
        } else {
            baseName
        }
    }

    /**
     * Clean currency-aware cash label used on Cash / Money Bag card subtitles and default Cash
     * selector chips (e.g., BN: "নগদ টাকা", "নগদ দিনার", "নগদ রুপি"; EN: "Cash Taka",
     * "Cash Dinar", "Cash Rupee").
     */
    fun cashCurrencyLabel(
        currencyCode: String,
        language: AppLanguage = AppLanguage.EN
    ): String {
        val code = AppCurrency.fromCode(currencyCode).code.uppercase(Locale.ROOT)
        return when (language) {
            AppLanguage.BN -> when (code) {
                "BDT" -> "নগদ টাকা"
                "KWD", "BHD", "JOD", "IQD", "TND", "DZD", "LYD", "RSD" -> "নগদ দিনার"
                "INR", "PKR", "NPR", "LKR", "MUR", "SCR" -> "নগদ রুপি"
                "USD", "CAD", "AUD", "SGD", "NZD", "HKD", "TWD", "BND" -> "নগদ ডলার"
                "SAR", "QAR", "OMR", "YER", "IRR" -> "নগদ রিয়াল"
                "AED", "MAD" -> "নগদ দিরহাম"
                "EUR" -> "নগদ ইউরো"
                "GBP", "EGP", "LBP", "SYP", "SDG" -> "নগদ পাউন্ড"
                "MYR" -> "নগদ রিঙ্গিত"
                "JPY" -> "নগদ ইয়েন"
                "CNY" -> "নগদ ইউয়ান"
                "KRW" -> "নগদ ওন"
                "TRY" -> "নগদ লিরা"
                "THB" -> "নগদ বাত"
                "IDR" -> "নগদ রুপিয়া"
                "PHP" -> "নগদ পেসো"
                "BRL" -> "নগদ রিয়াল"
                "CHF" -> "নগদ ফ্রাঁ"
                else -> "নগদ টাকা"
            }
            AppLanguage.HI -> when (code) {
                "BDT" -> "नकद टका"
                "KWD", "BHD", "JOD", "IQD" -> "नकद दीनार"
                "INR", "PKR", "NPR", "LKR" -> "नकद रुपया"
                "USD", "CAD", "AUD", "SGD" -> "नकद डॉलर"
                "SAR", "QAR", "OMR" -> "नकद रियाल"
                "AED" -> "नकद दिरहम"
                "EUR" -> "नकद यूरो"
                "GBP" -> "नकद पाउंड"
                else -> "नकद"
            }
            AppLanguage.AR -> when (code) {
                "BDT" -> "نقد تاكا"
                "KWD", "BHD", "JOD", "IQD" -> "نقد دينار"
                "INR", "PKR", "NPR", "LKR" -> "نقد روبية"
                "USD", "CAD", "AUD", "SGD" -> "نقد دولار"
                "SAR", "QAR", "OMR" -> "نقد ريال"
                "AED" -> "نقد درهم"
                "EUR" -> "نقد يورو"
                "GBP" -> "نقد جنيه"
                else -> "نقدي"
            }
            else -> when (code) {
                "BDT" -> "Cash Taka"
                "KWD", "BHD", "JOD", "IQD", "TND", "DZD", "LYD", "RSD" -> "Cash Dinar"
                "INR", "PKR", "NPR", "LKR", "MUR", "SCR" -> "Cash Rupee"
                "USD", "CAD", "AUD", "SGD", "NZD", "HKD", "TWD", "BND" -> "Cash Dollar"
                "SAR", "QAR", "OMR", "YER", "IRR" -> "Cash Riyal"
                "AED", "MAD" -> "Cash Dirham"
                "EUR" -> "Cash Euro"
                "GBP", "EGP", "LBP", "SYP", "SDG" -> "Cash Pound"
                "MYR" -> "Cash Ringgit"
                "JPY" -> "Cash Yen"
                "CNY" -> "Cash Yuan"
                "KRW" -> "Cash Won"
                "TRY" -> "Cash Lira"
                "THB" -> "Cash Baht"
                "IDR" -> "Cash Rupiah"
                "PHP" -> "Cash Peso"
                "BRL" -> "Cash Real"
                "CHF" -> "Cash Franc"
                else -> "Cash"
            }
        }
    }

    /**
     * Compact wallet selector chip label for the transaction/expense "Select Wallet" selector.
     * - Bank & card wallets (`DEBIT_BANK`, `CREDIT_CARD`, `PREPAID_CARD`):
     *   `"[Bank Short Code] [Account/Card Subtype]"` (e.g., `"DBBL Savings"`, `"KFH Salary"`,
     *   `"TRUST Credit Card"`).
     * - MFS wallets (`MFS`): provider name ONLY (e.g., `"বিকাশ"`, `"নগদ"`, `"রকেট"`, `"ট্যাপ"` in BN;
     *   `"bKash"`, `"Nagad"`, `"Rocket"`, `"Tap"` in EN) with no holder name or currency tags.
     * - Cash wallets (`CASH`): clean cash currency label (e.g., `"নগদ টাকা"` in BN, `"Cash Taka"` in EN)
     *   replacing `"নগদ টাকা (BDT)"` or repeated holder names, while keeping distinct custom titles
     *   like `"Money Bag"` / `"Money Bag KW"` intact.
     * - Other wallets (`DIGITAL_WALLET`, `INVESTMENT`, `BUSINESS`): existing formatting intact.
     */
    fun formatWalletSelectorChipLabel(
        account: AccountEntity,
        allAccounts: List<AccountEntity>,
        language: AppLanguage = AppLanguage.EN,
        profileUserName: String = ""
    ): String {
        if (account.type.isWallet) {
            return formatMfsSelectorChipLabel(account, allAccounts, language, profileUserName)
        }
        if (account.type == AccountType.CASH) {
            return formatCashSelectorChipLabel(account, allAccounts, language, profileUserName)
        }
        if (!account.type.isBankOrCard) {
            return formatFallbackNonBankLabel(account, allAccounts, language, profileUserName)
        }
        val compactBase = buildCompactBankCardChipLabel(account)
            ?: return formatFallbackNonBankLabel(account, allAccounts, language, profileUserName)

        val collidingPeers = allAccounts.filter { peer ->
            peer.id != account.id &&
                peer.type.isBankOrCard &&
                buildCompactBankCardChipLabel(peer).equals(compactBase, ignoreCase = true)
        }
        if (collidingPeers.isEmpty()) {
            return compactBase
        }

        val network = account.cardNetwork.trim()
        if (network.isNotBlank() && collidingPeers.none { it.cardNetwork.trim().equals(network, ignoreCase = true) }) {
            return "$compactBase ($network)"
        }
        val digits = account.accountNumberLast4.filter { it.isDigit() }.takeLast(4)
        if (digits.length == 4 && collidingPeers.none { it.accountNumberLast4.filter { ch -> ch.isDigit() }.takeLast(4) == digits }) {
            return "$compactBase •$digits"
        }
        val curLabel = currencyShortLabel(account.currencyCode)
        if (collidingPeers.none { currencyShortLabel(it.currencyCode).equals(curLabel, ignoreCase = true) }) {
            return "$compactBase ($curLabel)"
        }
        return compactBase
    }

    private fun formatMfsSelectorChipLabel(
        account: AccountEntity,
        allAccounts: List<AccountEntity>,
        language: AppLanguage,
        profileUserName: String = ""
    ): String {
        val providerLabel = resolveMfsProviderChipLabel(account, language).ifBlank {
            val rawName = account.name.trim()
            if (rawName.isBlank() || isPlaceholder(rawName) || isHolderOrProfileName(rawName, profileUserName, allAccounts, account.id)) {
                defaultAccountName(
                    type = account.type,
                    bankOrProvider = account.bankOrProvider,
                    accountSubtype = account.accountSubtype,
                    cardNetwork = account.cardNetwork,
                    currencyCode = account.currencyCode,
                    language = language
                )
            } else {
                resolveAccountName(account, language)
            }
        }

        val collidingPeers = allAccounts.filter { peer ->
            peer.id != account.id &&
                peer.type.isWallet &&
                resolveMfsProviderChipLabel(peer, language)
                    .ifBlank { resolveAccountName(peer, language) }
                    .equals(providerLabel, ignoreCase = true)
        }
        if (collidingPeers.isEmpty()) {
            return providerLabel
        }

        val mySubtype = MfsSubtype.fromStored(account.accountSubtype)?.badgeLabel(language).orEmpty()
        if (mySubtype.isNotBlank() &&
            collidingPeers.none {
                MfsSubtype.fromStored(it.accountSubtype)?.badgeLabel(language)
                    .equals(mySubtype, ignoreCase = true)
            }
        ) {
            return "$providerLabel $mySubtype"
        }
        val digits = account.accountNumberLast4.filter { it.isDigit() }.takeLast(4)
        if (digits.length == 4 && collidingPeers.none { it.accountNumberLast4.filter { ch -> ch.isDigit() }.takeLast(4) == digits }) {
            return "$providerLabel •$digits"
        }
        return providerLabel
    }

    private fun resolveMfsProviderChipLabel(
        account: AccountEntity,
        language: AppLanguage
    ): String {
        val rawProvider = account.bankOrProvider.trim()
            .takeUnless { it.isBlank() || isPlaceholder(it) }
            .orEmpty()
        if (rawProvider.isNotBlank()) {
            matchCatalogMfsLabel(rawProvider, language)?.let { return it }
            val resolved = resolveProviderText(account.type, rawProvider, language)
                .substringBefore("(")
                .trim()
            if (resolved.isNotBlank()) return resolved
        }
        val rawName = account.name.trim()
            .takeUnless { it.isBlank() || isPlaceholder(it) }
            .orEmpty()
        if (rawName.isNotBlank()) {
            matchCatalogMfsLabel(rawName, language)?.let { return it }
        }
        return ""
    }

    private fun matchCatalogMfsLabel(raw: String, language: AppLanguage): String? {
        val normalizedUnicode = raw
            .replace("\u09AF\u09BC", "\u09DF") // য় -> য়
            .replace("\u09A1\u09BC", "\u09DC") // ড় -> ড়
            .replace("\u09A2\u09BC", "\u09DD") // ঢ় -> ঢ়
            .trim()
        val norm = com.example.localization.CustomLabelLocalizationEngine.normalizeKey(normalizedUnicode)
        if (norm.isBlank()) return null

        InternationalMfsCatalog.allProviders().firstOrNull { provider ->
            val enNorm = com.example.localization.CustomLabelLocalizationEngine.normalizeKey(provider.en)
            val bnNorm = com.example.localization.CustomLabelLocalizationEngine.normalizeKey(provider.bn)
            val bnBase = com.example.localization.CustomLabelLocalizationEngine.normalizeKey(
                provider.bn.substringBefore("(").trim()
            )
            norm == enNorm || norm == bnNorm || norm == bnBase
        }?.let { return it.label(language).substringBefore("(").trim() }

        val lower = normalizedUnicode.lowercase(Locale.ROOT)
        val isBn = language.isBangla
        return when {
            lower.contains("bkash") || lower.contains("বিকাশ") -> if (isBn) "বিকাশ" else "bKash"
            lower.contains("nagad") || lower.contains("নগদ") -> if (isBn) "নগদ" else "Nagad"
            lower.contains("rocket") || lower.contains("রকেট") -> if (isBn) "রকেট" else "Rocket"
            lower.contains("upay") || lower.contains("উপায়") -> if (isBn) "উপায়" else "Upay"
            lower.contains("mcash") || lower.contains("এমক্যাশ") -> if (isBn) "এমক্যাশ" else "mCash"
            lower.contains("mycash") || lower.contains("মাইক্যাশ") -> if (isBn) "মাইক্যাশ" else "MyCash"
            lower.contains("surecash") || lower.contains("শিওরক্যাশ") -> if (isBn) "শিওরক্যাশ" else "SureCash"
            lower.contains("cellfin") || lower.contains("সেলফিন") -> if (isBn) "সেলফিন" else "CellFin"
            lower.contains("ok wallet") || lower.contains("ওকে ওয়ালেট") -> if (isBn) "ওকে ওয়ালেট" else "OK Wallet"
            lower.contains("islamic wallet") || lower.contains("ইসলামিক ওয়ালেট") -> if (isBn) "ইসলামিক ওয়ালেট" else "Islamic Wallet"
            Regex("""(^|[\s\-/(])tap($|[\s\-/)])""").containsMatchIn(lower) || lower.contains("ট্যাপ") -> if (isBn) "ট্যাপ" else "Tap"
            else -> null
        }
    }

    private fun formatCashSelectorChipLabel(
        account: AccountEntity,
        allAccounts: List<AccountEntity>,
        language: AppLanguage,
        profileUserName: String = ""
    ): String {
        val rawName = account.name.trim()
        val resolvedName = resolveAccountName(account, language)
        val hasSameNamePeer = allAccounts.any { peer ->
            peer.id != account.id &&
                resolveAccountName(peer, language).equals(resolvedName, ignoreCase = true)
        }
        val isDefaultOrGenericCashName = rawName.isBlank() ||
            isPlaceholder(rawName) ||
            isGenericCashWalletName(rawName, account.currencyCode) ||
            isHolderOrProfileName(rawName, profileUserName, allAccounts, account.id)

        if (isDefaultOrGenericCashName || hasSameNamePeer) {
            return cashCurrencyLabel(account.currencyCode, language)
        }
        return resolvedName
    }

    private fun isGenericCashWalletName(rawName: String, currencyCode: String): Boolean {
        val trimmed = rawName.trim()
        if (trimmed.isBlank()) return true
        val norm = com.example.localization.CustomLabelLocalizationEngine.normalizeKey(trimmed)
        val generatedCandidates = listOf(AppLanguage.EN, AppLanguage.BN, AppLanguage.HI, AppLanguage.AR)
        if (generatedCandidates.any { lang ->
                com.example.localization.CustomLabelLocalizationEngine.normalizeKey(
                    defaultAccountName(
                        type = AccountType.CASH,
                        currencyCode = currencyCode,
                        language = lang
                    )
                ) == norm ||
                    com.example.localization.CustomLabelLocalizationEngine.normalizeKey(
                        cashCurrencyLabel(currencyCode, lang)
                    ) == norm
            }
        ) {
            return true
        }
        val strippedCurrencyParen = trimmed.replace(Regex("""\s*\([A-Za-z]{3}\)\s*$"""), "").trim()
        val strippedNorm = com.example.localization.CustomLabelLocalizationEngine.normalizeKey(strippedCurrencyParen)
        return strippedNorm in setOf(
            "cash",
            "physical cash",
            "cash in hand",
            "নগদ",
            "নগদ টাকা",
            "ক্যাশ",
            "নগদ দিনার",
            "নগদ রুপি",
            "cash taka",
            "cash dinar",
            "cash rupee",
            "नकद",
            "نقدي"
        )
    }

    private fun buildCompactBankCardChipLabel(account: AccountEntity): String? {
        val shortCode = resolveBankShortCode(account)
        if (shortCode.isBlank()) return null
        val subtype = resolveCompactBankCardSubtype(account)
        return if (subtype.isNotBlank()) "$shortCode $subtype" else shortCode
    }

    fun resolveBankShortCode(account: AccountEntity): String {
        val rawProvider = account.bankOrProvider.trim()
            .takeUnless { it.isBlank() || isPlaceholder(it) }
            .orEmpty()
        if (rawProvider.isNotBlank()) {
            matchCatalogBankShortCode(rawProvider)?.let { return it }
            extractShortCodeFromCustomBankName(rawProvider)?.let { return it }
        }
        val rawName = account.name.trim()
            .takeUnless { it.isBlank() || isPlaceholder(it) }
            .orEmpty()
        if (rawName.isNotBlank()) {
            matchCatalogBankShortCode(rawName)?.let { return it }
        }
        return ""
    }

    private fun matchCatalogBankShortCode(raw: String): String? {
        val normalizedUnicode = raw
            .replace("\u09AF\u09BC", "\u09DF") // য় -> য়
            .replace("\u09A1\u09BC", "\u09DC") // ড় -> ড়
            .replace("\u09A2\u09BC", "\u09DD") // ঢ় -> ঢ়
            .trim()
        val norm = com.example.localization.CustomLabelLocalizationEngine.normalizeKey(normalizedUnicode)
        if (norm.isBlank()) return null

        // 1. Direct match on English name, Bangla name, shortCode, or parenthetical-stripped catalog name
        InternationalBankCatalog.all.firstOrNull { bank ->
            val enNorm = com.example.localization.CustomLabelLocalizationEngine.normalizeKey(bank.en)
            val bnNorm = com.example.localization.CustomLabelLocalizationEngine.normalizeKey(bank.bn)
            val codeNorm = com.example.localization.CustomLabelLocalizationEngine.normalizeKey(bank.shortCode)
            val enBase = com.example.localization.CustomLabelLocalizationEngine.normalizeKey(
                bank.en.substringBefore("(").trim()
            )
            val bnBase = com.example.localization.CustomLabelLocalizationEngine.normalizeKey(
                bank.bn.substringBefore("(").trim()
            )
            norm == enNorm || norm == bnNorm || norm == codeNorm || norm == enBase || norm == bnBase
        }?.let { return it.shortCode }

        // 2. Leading token matching a known catalog shortCode (e.g., legacy account named "DBBL Savings" or "KFH Salary")
        val firstToken = normalizedUnicode.split(Regex("""[\s\-/()]+""")).firstOrNull().orEmpty()
        if (firstToken.length in 2..8) {
            val tokenNorm = com.example.localization.CustomLabelLocalizationEngine.normalizeKey(firstToken)
            InternationalBankCatalog.all.firstOrNull { bank ->
                com.example.localization.CustomLabelLocalizationEngine.normalizeKey(bank.shortCode) == tokenNorm
            }?.let { return it.shortCode }
        }

        // 3. Common real-world bank name aliases & Bangla/English spelling variants
        val lower = normalizedUnicode.lowercase(Locale.ROOT)
        return when {
            lower.contains("dutch-bangla") || lower.contains("dutch bangla") || lower.contains("ডাচ-বাংলা") || lower.contains("ডাচ বাংলা") -> "DBBL"
            lower.contains("kuwait finance house") || lower.contains("কুয়েত ফিন্যান্স") || lower.contains("কুয়েত ফাইন্যান্স") -> "KFH"
            lower.contains("national bank of kuwait") || lower.contains("ন্যাশনাল ব্যাংক অফ কুয়েত") -> "NBK"
            lower.contains("mutual trust bank") || lower.contains("মিউচুয়াল ট্রাস্ট") -> "MTB"
            lower.contains("trust bank") || lower.contains("ট্রাস্ট ব্যাংক") -> "TRUST"
            lower.contains("city bank") || lower.contains("সিটি ব্যাংক") -> "CITY"
            lower.contains("brac bank") || lower.contains("ব্র্যাক ব্যাংক") -> "BRAC"
            lower.contains("islami bank") || lower.contains("ইসলামী ব্যাংক") || lower.contains("ইসলামি ব্যাংক") -> "IBBL"
            lower.contains("eastern bank") || lower.contains("ইস্টার্ন ব্যাংক") -> "EBL"
            lower.contains("prime bank") || lower.contains("প্রাইম ব্যাংক") -> "PRIME"
            lower.contains("sonali bank") || lower.contains("সোনালী ব্যাংক") -> "SONALI"
            lower.contains("united commercial") || lower.contains("ইউনাইটেড কমার্শিয়াল") -> "UCB"
            lower.contains("mercantile bank") || lower.contains("মার্কেন্টাইল ব্যাংক") -> "MBL"
            lower.contains("southeast bank") || lower.contains("সাউথইস্ট ব্যাংক") -> "SEBL"
            lower.contains("standard chartered") || lower.contains("স্ট্যান্ডার্ড চার্টার্ড") -> "SCB"
            else -> null
        }
    }

    private fun extractShortCodeFromCustomBankName(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null

        // Parenthetical acronym e.g. "My Local Bank (MLB)" -> "MLB"
        val parenMatch = Regex("""\(([A-Za-z0-9]{2,8})\)""").find(trimmed)
        if (parenMatch != null) {
            return parenMatch.groupValues[1].uppercase(Locale.ROOT)
        }

        // Already a compact single-token code (e.g. "TBL", "DBL", "HSBC", "ANZ")
        if (!trimmed.contains(' ') && trimmed.length in 2..8 && trimmed.all { it.isLetterOrDigit() }) {
            return trimmed.uppercase(Locale.ROOT)
        }

        val noiseWords = setOf("bank", "limited", "ltd", "ltd.", "plc", "p.l.c.", "inc", "inc.", "of", "the", "ব্যাংক", "লিমিটেড")
        val tokens = trimmed.split(Regex("""[\s\-/]+""")).filter { it.isNotBlank() }
        val meaningful = tokens.filterNot { it.lowercase(Locale.ROOT) in noiseWords }
        if (meaningful.size == 1 && meaningful.first().all { it.isLetterOrDigit() } && meaningful.first().length <= 8) {
            return meaningful.first().uppercase(Locale.ROOT)
        }
        val latinWords = tokens.filter { w ->
            w.lowercase(Locale.ROOT) !in setOf("limited", "ltd", "ltd.", "plc", "p.l.c.", "inc", "inc.", "of", "the") &&
                w.firstOrNull()?.let { it in 'A'..'Z' || it in 'a'..'z' } == true
        }
        if (latinWords.size >= 2) {
            val acronym = latinWords.map { it.first().uppercaseChar() }.joinToString("").take(6)
            if (acronym.length >= 2) return acronym
        }
        return meaningful.firstOrNull()?.take(8)?.uppercase(Locale.ROOT)
            ?: trimmed.take(8).uppercase(Locale.ROOT)
    }

    private fun resolveCompactBankCardSubtype(account: AccountEntity): String = when (account.type) {
        AccountType.CREDIT_CARD -> "Credit Card"
        AccountType.PREPAID_CARD -> "Prepaid Card"
        AccountType.DEBIT_BANK -> {
            val matchedSubtype = BankSubtype.fromStored(account.accountSubtype)
                ?: BankSubtype.fromStored(account.name)
            when (matchedSubtype) {
                BankSubtype.SALARY -> "Salary"
                BankSubtype.SAVINGS -> "Savings"
                BankSubtype.CURRENT -> "Current"
                BankSubtype.DPS -> "DPS"
                BankSubtype.FDR -> "FDR"
                BankSubtype.ISLAMIC -> "Islamic"
                BankSubtype.FOREIGN_CURRENCY -> "FC"
                null -> {
                    val customSub = account.accountSubtype.trim()
                        .replace(Regex("""\s+(account|a/c|অ্যাকাউন্ট|একাউন্ট)$""", RegexOption.IGNORE_CASE), "")
                        .trim()
                    when {
                        customSub.isNotBlank() && !isPlaceholder(customSub) -> customSub
                        else -> "Debit"
                    }
                }
            }
        }
        else -> ""
    }

    fun formatTransferRouteTitle(
        fromAccount: AccountEntity,
        toAccount: AccountEntity,
        allAccounts: List<AccountEntity> = listOf(fromAccount, toAccount),
        language: AppLanguage = AppLanguage.EN,
        profileUserName: String = ""
    ): String {
        val fromBase = resolveWalletDisplayLabel(fromAccount, allAccounts, language, profileUserName)
        val toBase = resolveWalletDisplayLabel(toAccount, allAccounts, language, profileUserName)
        val sameBaseName = fromBase.equals(toBase, ignoreCase = true)
        val fromLabel = formatTransferEndpoint(
            account = fromAccount,
            allAccounts = allAccounts,
            language = language,
            forceDisambiguate = sameBaseName,
            profileUserName = profileUserName
        )
        val toLabel = formatTransferEndpoint(
            account = toAccount,
            allAccounts = allAccounts,
            language = language,
            forceDisambiguate = sameBaseName,
            profileUserName = profileUserName
        )
        return "$fromLabel → $toLabel"
    }

    fun resolveTransferEndpoints(
        tx: TransactionEntity,
        accountsById: Map<Long, AccountEntity>,
        language: AppLanguage = AppLanguage.EN,
        profileUserName: String = ""
    ): Pair<String, String> {
        val allAccounts = accountsById.values.toList()
        val fromAcc = accountsById[tx.accountId]
        val toAcc = tx.toAccountId?.let { accountsById[it] }
        val sameBaseName = fromAcc != null && toAcc != null &&
            resolveWalletDisplayLabel(fromAcc, allAccounts, language, profileUserName)
                .equals(resolveWalletDisplayLabel(toAcc, allAccounts, language, profileUserName), ignoreCase = true)

        val titleParts = tx.title
            .split("→", "->")
            .map { it.trim() }
            .filter { it.isNotBlank() && !isPlaceholder(it) }

        val parsedTransfer = TransferNoteCodec.parse(tx, toAcc)
        val fromFallback = sanitizeLegacyEndpointFallback(
            rawFallback = titleParts.getOrNull(0),
            currencyCode = tx.currencyCode,
            language = language,
            profileUserName = profileUserName,
            allAccounts = allAccounts
        )
        val toFallback = sanitizeLegacyEndpointFallback(
            rawFallback = titleParts.getOrNull(1),
            currencyCode = parsedTransfer?.destCurrencyCode ?: tx.currencyCode,
            language = language,
            profileUserName = profileUserName,
            allAccounts = allAccounts
        )

        val fromLabel = if (fromAcc != null) {
            formatTransferEndpoint(
                account = fromAcc,
                allAccounts = allAccounts,
                language = language,
                forceDisambiguate = sameBaseName,
                profileUserName = profileUserName
            )
        } else {
            fromFallback
        }

        val toLabel = if (toAcc != null) {
            formatTransferEndpoint(
                account = toAcc,
                allAccounts = allAccounts,
                language = language,
                forceDisambiguate = sameBaseName,
                profileUserName = profileUserName
            )
        } else {
            toFallback
        }

        return fromLabel to toLabel
    }

    private fun sanitizeLegacyEndpointFallback(
        rawFallback: String?,
        currencyCode: String,
        language: AppLanguage,
        profileUserName: String,
        allAccounts: List<AccountEntity>
    ): String {
        val cleaned = rawFallback?.trim().orEmpty()
        if (cleaned.isBlank() || isPlaceholder(cleaned)) {
            return defaultWalletFallback(currencyCode, language)
        }
        // Clean legacy "Holder Name (KFH • KWD)" fallback if the original account was deleted
        val parenMatch = Regex("""^(.+?)\s*\(([^)]+)\)$""").matchEntire(cleaned)
        if (parenMatch != null) {
            val outer = parenMatch.groupValues[1].trim()
            val inner = parenMatch.groupValues[2].trim()
            if (isHolderOrProfileName(outer, profileUserName, allAccounts)) {
                val primaryHint = inner.split("•", "|", "-").firstOrNull()?.trim().orEmpty()
                if (primaryHint.isNotBlank()) {
                    matchCatalogMfsLabel(primaryHint, language)?.let { return it }
                    matchCatalogBankShortCode(primaryHint)?.let { return it }
                    return primaryHint
                }
            }
        }
        if (isHolderOrProfileName(cleaned, profileUserName, allAccounts)) {
            return defaultWalletFallback(currencyCode, language)
        }
        return cleaned
    }

    fun resolveTransactionWalletDisplay(
        tx: TransactionEntity,
        accountsById: Map<Long, AccountEntity>,
        language: AppLanguage = AppLanguage.EN,
        profileUserName: String = ""
    ): String {
        if (tx.type == TransactionType.TRANSFER) {
            val (fromLabel, toLabel) = resolveTransferEndpoints(tx, accountsById, language, profileUserName)
            return "$fromLabel → $toLabel"
        }
        val account = accountsById[tx.accountId]
        if (account != null) {
            return resolveWalletDisplayLabel(
                account = account,
                allAccounts = accountsById.values.toList(),
                language = language,
                profileUserName = profileUserName
            )
        }
        return defaultWalletFallback(tx.currencyCode, language)
    }

    /**
     * Single-source primary wallet label for PDF "ওয়ালেট" column and single-wallet labels:
     * - Transfer: ONLY the source/host account from which funds go out (never a paired "A → B" string).
     * - Expense: The account/card/wallet from which the expense is paid.
     * - Income: The account/wallet into which the income is received.
     */
    fun resolvePrimaryWalletLabel(
        tx: TransactionEntity,
        accountsById: Map<Long, AccountEntity>,
        language: AppLanguage = AppLanguage.EN,
        profileUserName: String = ""
    ): String {
        if (tx.type == TransactionType.TRANSFER) {
            val (fromLabel, _) = resolveTransferEndpoints(tx, accountsById, language, profileUserName)
            return fromLabel
        }
        return resolveTransactionWalletDisplay(tx, accountsById, language, profileUserName)
    }

    fun defaultWalletFallback(currencyCode: String, language: AppLanguage): String {
        val curLabel = currencyShortLabel(currencyCode)
        return if (language.isBangla) {
            "ওয়ালেট ($curLabel)"
        } else {
            "$curLabel Wallet"
        }
    }

    private fun isPlaceholder(value: String): Boolean {
        return value.trim().lowercase(Locale.US) in placeholderNames
    }
}

object TransferNoteCodec {

    private val recordedRateRegex = Regex(
        pattern = """Rate:\s*1\s+([A-Z]{3})\s*=\s*([0-9]+(?:\.[0-9]+)?)\s+([A-Z]{3})(?:\s*[•|]\s*Adj:\s*([^•|]+?))?\s*[•|]\s*Received:\s*([0-9]+(?:\.[0-9]+)?)\s+([A-Z]{3})""",
        option = RegexOption.IGNORE_CASE
    )

    private val legacyPairRegex = Regex(
        pattern = """^([A-Z]{3})\s*(?:→|->)\s*([A-Z]{3})$""",
        option = RegexOption.IGNORE_CASE
    )

    fun encode(
        userNote: String,
        sourceCurrencyCode: String,
        destCurrencyCode: String,
        exchangeRate: Double,
        receivedAmount: Double,
        adjustmentPercent: Double = 0.0,
        fixedAdjustmentAmount: Double = 0.0
    ): String {
        val cleanUserNote = stripRateSegmentOnly(userNote)
        val src = AppCurrency.fromCode(sourceCurrencyCode).code
        val dst = AppCurrency.fromCode(destCurrencyCode).code
        val hasPct = adjustmentPercent.isFinite() && kotlin.math.abs(adjustmentPercent) >= 0.0001
        val hasFixed = fixedAdjustmentAmount.isFinite() && kotlin.math.abs(fixedAdjustmentAmount) >= 0.0005
        val hasAdjustment = hasPct || hasFixed
        if (src.equals(dst, ignoreCase = true) && !hasAdjustment) {
            return cleanUserNote.ifBlank { "Internal wallet transfer" }
        }
        val safeRate = if (exchangeRate > 0.0 && exchangeRate.isFinite()) exchangeRate else 1.0
        val safeReceived = if (receivedAmount > 0.0 && receivedAmount.isFinite()) receivedAmount else 0.0
        val rateStr = String.format(Locale.US, "%.4f", safeRate)
            .trimEnd('0')
            .trimEnd('.')
            .let { if (!it.contains('.')) "$it.00" else it }
        val recvDecimals = AppCurrency.fromCode(dst).decimalPlaces.coerceIn(2, 3)
        val recvStr = String.format(Locale.US, "%.${recvDecimals}f", safeReceived)
        val adjParts = buildList {
            if (hasPct) {
                add(TransferConversionCalculator.formatPercentValue(adjustmentPercent, includePlusSign = true))
            }
            if (hasFixed) {
                val sign = if (fixedAdjustmentAmount > 0.0) "+" else "-"
                val absFixed = String.format(Locale.US, "%.${recvDecimals}f", kotlin.math.abs(fixedAdjustmentAmount))
                add("$sign$absFixed $dst")
            }
        }
        val adjSegment = if (adjParts.isNotEmpty()) " • Adj: ${adjParts.joinToString(", ")}" else ""
        val metaSegment = "Rate: 1 $src = $rateStr $dst$adjSegment • Received: $recvStr $dst"
        return if (cleanUserNote.isNotBlank()) {
            "$cleanUserNote • $metaSegment"
        } else {
            metaSegment
        }
    }

    private fun stripRateSegmentOnly(note: String): String {
        val trimmed = note.trim()
        if (trimmed.isBlank()) return ""
        val match = recordedRateRegex.find(trimmed) ?: return trimmed
        val before = trimmed.substring(0, match.range.first).trim().trimEnd('•', '|', '-', ' ')
        val after = trimmed.substring(match.range.last + 1).trim().trimStart('•', '|', '-', ' ')
        return listOf(before, after).filter { it.isNotBlank() }.joinToString(" • ")
    }

    fun stripEncodedSegment(note: String): String {
        return LoanCategoryCodec.stripAllMetadataTags(stripRateSegmentOnly(note))
    }

    fun parse(
        tx: TransactionEntity,
        toAccount: AccountEntity? = null,
        marketSnapshot: MarketSnapshot? = null
    ): ParsedTransferDetail? {
        if (tx.type != TransactionType.TRANSFER) return null

        val srcCode = AppCurrency.fromCode(tx.currencyCode).code
        val rawNote = tx.note.trim()

        val match = recordedRateRegex.find(rawNote)
        if (match != null) {
            val matchedSrc = AppCurrency.fromCode(match.groupValues[1]).code
            val rate = match.groupValues[2].toDoubleOrNull() ?: 1.0
            val matchedDst = AppCurrency.fromCode(match.groupValues[3]).code
            val rawAdjSegment = match.groupValues[4].trim()
            val received = match.groupValues[5].toDoubleOrNull() ?: (tx.amount * rate)
            val cleanUserNote = stripEncodedSegment(rawNote)

            var parsedPct = 0.0
            var parsedFixed = 0.0
            if (rawAdjSegment.isNotBlank()) {
                rawAdjSegment.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach { token ->
                    if (token.endsWith("%")) {
                        parsedPct = token.removeSuffix("%").trim().toDoubleOrNull() ?: parsedPct
                    } else {
                        val numericToken = token.substringBefore(" ").trim()
                        parsedFixed = numericToken.toDoubleOrNull() ?: parsedFixed
                    }
                }
            }
            val breakdown = TransferConversionCalculator.calculate(
                sourceAmount = tx.amount,
                sourceCurrencyCode = matchedSrc,
                destCurrencyCode = matchedDst,
                exchangeRate = rate,
                adjustmentPercent = parsedPct,
                fixedAdjustmentAmount = parsedFixed
            )
            return ParsedTransferDetail(
                sourceCurrencyCode = matchedSrc,
                destCurrencyCode = matchedDst,
                sourceAmount = tx.amount,
                receivedAmount = received,
                exchangeRate = rate,
                userNote = cleanUserNote,
                isCrossCurrency = !matchedSrc.equals(matchedDst, ignoreCase = true),
                isRecordedRate = true,
                baseConvertedAmount = breakdown.baseConvertedAmount,
                adjustmentPercent = breakdown.adjustmentPercent,
                percentAdjustmentAmount = breakdown.percentAdjustmentAmount,
                fixedAdjustmentAmount = breakdown.fixedAdjustmentAmount
            )
        }

        val legacyMatch = legacyPairRegex.matchEntire(rawNote)
        val inferredDst = when {
            toAccount != null -> AppCurrency.fromCode(toAccount.currencyCode).code
            legacyMatch != null -> AppCurrency.fromCode(legacyMatch.groupValues[2]).code
            else -> srcCode
        }
        val isCross = !srcCode.equals(inferredDst, ignoreCase = true)
        val cleanUserNote = if (legacyMatch != null) "" else LoanCategoryCodec.stripAllMetadataTags(rawNote)

        if (!isCross) {
            return ParsedTransferDetail(
                sourceCurrencyCode = srcCode,
                destCurrencyCode = inferredDst,
                sourceAmount = tx.amount,
                receivedAmount = tx.amount,
                exchangeRate = 1.0,
                userNote = cleanUserNote,
                isCrossCurrency = false,
                isRecordedRate = false
            )
        }

        val snapshot = marketSnapshot ?: MarketSnapshot.defaultReference()
        val rate = snapshot.convertCurrencyCode(1.0, srcCode, inferredDst)
        val estimatedReceived = tx.amount * rate
        return ParsedTransferDetail(
            sourceCurrencyCode = srcCode,
            destCurrencyCode = inferredDst,
            sourceAmount = tx.amount,
            receivedAmount = estimatedReceived,
            exchangeRate = rate,
            userNote = cleanUserNote,
            isCrossCurrency = true,
            isRecordedRate = false
        )
    }

    fun formatAdjustmentBadge(
        adjustmentPercent: Double,
        fixedAdjustmentAmount: Double,
        destCurrencyCode: String,
        language: AppLanguage
    ): String {
        val parts = buildList {
            if (kotlin.math.abs(adjustmentPercent) >= 0.0001) {
                add(TransferConversionCalculator.formatLocalizedPercent(adjustmentPercent, language))
            }
            if (kotlin.math.abs(fixedAdjustmentAmount) >= 0.0005) {
                val sign = if (fixedAdjustmentAmount > 0.0) "+" else "-"
                val fmt = BdtFormatter.formatCurrency(kotlin.math.abs(fixedAdjustmentAmount), destCurrencyCode, language)
                add("$sign$fmt")
            }
        }
        return parts.joinToString(", ")
    }

    fun formatConversionSummary(
        detail: ParsedTransferDetail,
        language: AppLanguage
    ): String {
        if (!detail.isCrossCurrency && !detail.hasAdjustment) return ""
        val receivedFormatted = BdtFormatter.formatCurrency(
            detail.receivedAmount,
            detail.destCurrencyCode,
            language
        )
        val adjBadge = formatAdjustmentBadge(
            adjustmentPercent = detail.adjustmentPercent,
            fixedAdjustmentAmount = detail.fixedAdjustmentAmount,
            destCurrencyCode = detail.destCurrencyCode,
            language = language
        )
        val adjSuffix = if (adjBadge.isNotBlank()) " ($adjBadge)" else ""
        val approxPrefix = if (detail.isRecordedRate) "" else "≈ "
        if (!detail.isCrossCurrency) {
            return "→ $approxPrefix$receivedFormatted$adjSuffix"
        }
        val srcLabel = AccountNameResolver.currencyShortLabel(detail.sourceCurrencyCode)
        val rateFormatted = BdtFormatter.formatCurrency(
            detail.exchangeRate,
            detail.destCurrencyCode,
            language
        )
        val oneDigit = if (language.isBangla) "১" else "1"
        return "→ $approxPrefix$receivedFormatted • $oneDigit $srcLabel = $rateFormatted$adjSuffix"
    }

    fun formatConversionAsciiSummary(detail: ParsedTransferDetail): String {
        if (!detail.isCrossCurrency && !detail.hasAdjustment) return ""
        val srcLabel = AccountNameResolver.currencyShortLabel(detail.sourceCurrencyCode)
        val dstLabel = AccountNameResolver.currencyShortLabel(detail.destCurrencyCode)
        val rateStr = String.format(Locale.US, "%.2f", detail.exchangeRate)
        val recvStr = String.format(Locale.US, "%.2f", detail.receivedAmount)
        val approxPrefix = if (detail.isRecordedRate) "" else "~"
        val adjBadge = formatAdjustmentBadge(
            adjustmentPercent = detail.adjustmentPercent,
            fixedAdjustmentAmount = detail.fixedAdjustmentAmount,
            destCurrencyCode = detail.destCurrencyCode,
            language = AppLanguage.EN
        )
        val adjSuffix = if (adjBadge.isNotBlank()) " ($adjBadge)" else ""
        return "-> ${approxPrefix}$dstLabel $recvStr @ 1 $srcLabel = $dstLabel $rateStr$adjSuffix"
    }
}

/**
 * Background credit limit status for Credit Card enforcement and threshold warnings.
 */
enum class CreditLimitStatus {
    NONE,
    HEALTHY,
    APPROACHING,
    REACHED,
    EXCEEDED
}

/**
 * Shared balance & credit-limit protection guard ensuring outgoing expenses, transfers,
 * goal contributions, and debt repayments never exceed available balance (stopping at 0)
 * or a Credit Card's configured credit limit in background checks.
 */
object AccountBalanceGuard {
    const val EPSILON: Double = 0.0005
    const val CREDIT_APPROACHING_RATIO: Double = 0.80

    fun clampNonNegative(value: Double): Double {
        if (!value.isFinite() || value <= EPSILON) return 0.0
        return value
    }

    fun availableBalance(account: AccountEntity): Double = clampNonNegative(account.balance)

    fun availableCredit(account: AccountEntity): Double {
        if (account.type != AccountType.CREDIT_CARD || account.creditLimit <= EPSILON) return 0.0
        return clampNonNegative(account.creditLimit - clampNonNegative(account.balance))
    }

    fun isCreditLimitExceeded(account: AccountEntity?, requestedAmount: Double): Boolean {
        if (account == null || account.type != AccountType.CREDIT_CARD) return false
        if (requestedAmount <= 0.0 || !requestedAmount.isFinite()) return false
        if (account.creditLimit <= EPSILON) return false
        val projectedDue = clampNonNegative(account.balance) + requestedAmount
        return projectedDue > account.creditLimit + EPSILON
    }

    fun creditLimitStatus(
        account: AccountEntity?,
        additionalOutgoingAmount: Double = 0.0
    ): CreditLimitStatus {
        if (account == null || account.type != AccountType.CREDIT_CARD || account.creditLimit <= EPSILON) {
            return CreditLimitStatus.NONE
        }
        val safeAdditional = if (additionalOutgoingAmount.isFinite() && additionalOutgoingAmount > 0.0) {
            additionalOutgoingAmount
        } else 0.0
        val projectedDue = clampNonNegative(account.balance) + safeAdditional
        return when {
            projectedDue > account.creditLimit + EPSILON -> CreditLimitStatus.EXCEEDED
            projectedDue >= account.creditLimit - EPSILON -> CreditLimitStatus.REACHED
            (projectedDue / account.creditLimit) >= CREDIT_APPROACHING_RATIO -> CreditLimitStatus.APPROACHING
            else -> CreditLimitStatus.HEALTHY
        }
    }

    fun isInsufficientForDeduction(account: AccountEntity?, requestedAmount: Double): Boolean {
        if (account == null || requestedAmount <= 0.0 || !requestedAmount.isFinite()) return false
        if (account.type == AccountType.CREDIT_CARD) {
            return isCreditLimitExceeded(account, requestedAmount)
        }
        return requestedAmount > availableBalance(account) + EPSILON
    }

    fun deductOrZero(currentBalance: Double, amount: Double): Double {
        val available = clampNonNegative(currentBalance)
        return clampNonNegative(available - amount.coerceAtLeast(0.0))
    }

    fun creditLimitWarningMessage(
        account: AccountEntity?,
        projectedOutgoingAmount: Double,
        language: AppLanguage
    ): String? {
        if (account == null || account.type != AccountType.CREDIT_CARD || account.creditLimit <= EPSILON) {
            return null
        }
        val status = creditLimitStatus(account, projectedOutgoingAmount)
        if (status != CreditLimitStatus.APPROACHING && status != CreditLimitStatus.REACHED) {
            return null
        }
        val projectedDue = clampNonNegative(account.balance) +
            projectedOutgoingAmount.takeIf { it.isFinite() && it > 0.0 }.let { it ?: 0.0 }
        val remainingAfter = clampNonNegative(account.creditLimit - projectedDue)
        val pct = ((projectedDue / account.creditLimit) * 100.0).toInt().coerceIn(0, 100)
        val pctLabel = BdtFormatter.formatPercent(pct, language)
        val accountLabel = AccountNameResolver.resolveWalletDisplayLabel(account, emptyList(), language)
        val remFormatted = BdtFormatter.formatBalance(remainingAfter, account.currencyCode, language)
        val limitFormatted = BdtFormatter.formatBalance(account.creditLimit, account.currencyCode, language)

        return if (status == CreditLimitStatus.REACHED) {
            when (language) {
                AppLanguage.BN ->
                    "$accountLabel-এর ক্রেডিট লিমিট পূর্ণ হয়ে যাবে ($pctLabel / লিমিট $limitFormatted)।"
                AppLanguage.AR ->
                    "سيتم الوصول إلى الحد الائتماني الكامل لبطاقة $accountLabel ($pctLabel / الحد $limitFormatted)."
                AppLanguage.HI ->
                    "$accountLabel की क्रेडिट लिमिट पूरी हो जाएगी ($pctLabel / लिमिट $limitFormatted)।"
                AppLanguage.UR ->
                    "$accountLabel کی کریڈٹ لمٹ مکمل ہو جائے گی ($pctLabel / لمٹ $limitFormatted)۔"
                else ->
                    "$accountLabel will reach 100% of its credit limit ($limitFormatted)."
            }
        } else {
            when (language) {
                AppLanguage.BN ->
                    "$accountLabel ক্রেডিট লিমিটের কাছাকাছি ($pctLabel) — লেনদেনের পর অবশিষ্ট লিমিট $remFormatted।"
                AppLanguage.AR ->
                    "تقترب بطاقة $accountLabel من الحد الائتماني ($pctLabel) — المتبقي بعد المعاملة: $remFormatted."
                AppLanguage.HI ->
                    "$accountLabel क्रेडिट लिमिट के करीब है ($pctLabel) — इस लेनदेन के बाद शेष लिमिट: $remFormatted।"
                AppLanguage.UR ->
                    "$accountLabel کریڈٹ لمٹ کے قریب ہے ($pctLabel) — اس لین دین کے بعد بقیہ لمٹ: $remFormatted۔"
                else ->
                    "$accountLabel is approaching its credit limit ($pctLabel) — remaining credit after this transaction: $remFormatted."
            }
        }
    }

    fun insufficientBalanceMessage(
        account: AccountEntity,
        requestedAmount: Double,
        language: AppLanguage
    ): String {
        val accountLabel = AccountNameResolver.resolveWalletDisplayLabel(account, emptyList(), language)
        val reqFormatted = BdtFormatter.formatBalance(requestedAmount, account.currencyCode, language)
        if (account.type == AccountType.CREDIT_CARD && account.creditLimit > EPSILON) {
            val availCreditFormatted = BdtFormatter.formatBalance(availableCredit(account), account.currencyCode, language)
            val limitFormatted = BdtFormatter.formatBalance(account.creditLimit, account.currencyCode, language)
            return when (language) {
                AppLanguage.BN ->
                    "ক্রেডিট লিমিট অতিক্রম করেছে! $accountLabel-এ অবশিষ্ট লিমিট $availCreditFormatted (অনুরোধকৃত: $reqFormatted, লিমিট: $limitFormatted)।"
                AppLanguage.AR ->
                    "تم تجاوز الحد الائتماني! الرصيد الائتماني المتاح في $accountLabel هو $availCreditFormatted (المطلوب: $reqFormatted، الحد: $limitFormatted)."
                AppLanguage.HI ->
                    "क्रेडिट लिमिट पार हो गई! $accountLabel में उपलब्ध क्रेडिट $availCreditFormatted है (अनुरोधित: $reqFormatted, लिमिट: $limitFormatted)।"
                AppLanguage.UR ->
                    "کریڈٹ لمٹ سے تجاوز! $accountLabel میں دستیاب کریڈٹ $availCreditFormatted ہے (درخواست کردہ: $reqFormatted، لمٹ: $limitFormatted)۔"
                else ->
                    "Credit limit exceeded! Available credit on $accountLabel: $availCreditFormatted (requested: $reqFormatted, limit: $limitFormatted)."
            }
        }
        val availFormatted = BdtFormatter.formatBalance(account.balance, account.currencyCode, language)
        return when (language) {
            AppLanguage.BN ->
                "পর্যাপ্ত ব্যালেন্স নেই! $accountLabel-এ বর্তমান ব্যালেন্স $availFormatted (অনুরোধকৃত: $reqFormatted)।"
            AppLanguage.AR ->
                "الرصيد غير كافٍ! الرصيد المتاح في $accountLabel هو $availFormatted (المطلوب: $reqFormatted)."
            AppLanguage.HI ->
                "पर्याप्त बैलेंस नहीं है! $accountLabel में उपलब्ध बैलेंस $availFormatted है (अनुरोधित: $reqFormatted)।"
            AppLanguage.UR ->
                "ناکافی بیلنس! $accountLabel میں دستیاب بیلنس $availFormatted ہے (درخواست کردہ: $reqFormatted)۔"
            else ->
                "Insufficient balance! Available in $accountLabel: $availFormatted (requested: $reqFormatted)."
        }
    }
}


