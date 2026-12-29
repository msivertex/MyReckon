package com.example.data.model

import com.example.data.market.MarketSnapshot
import com.example.localization.AppLanguage
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

enum class RemittanceChannel(
    val key: String,
    val en: String,
    val bn: String,
    val isLegalChannel: Boolean
) {
    BANK_TRANSFER(
        key = "bank_transfer",
        en = "Bank Transfer",
        bn = "ব্যাংক ট্রান্সফার",
        isLegalChannel = true
    ),
    MOBILE_BANKING(
        key = "mobile_banking",
        en = "Mobile Banking (MFS)",
        bn = "মোবাইল ব্যাংকিং (MFS)",
        isLegalChannel = true
    ),
    EXCHANGE_HOUSE(
        key = "exchange_house",
        en = "Licensed Exchange House",
        bn = "অনুমোদিত এক্সচেঞ্জ হাউস",
        isLegalChannel = true
    ),
    CASH_PICKUP_BANK(
        key = "cash_pickup_bank",
        en = "Bank Cash Pickup",
        bn = "ব্যাংক ক্যাশ পিকআপ",
        isLegalChannel = true
    ),
    INFORMAL_NON_ELIGIBLE(
        key = "informal_non_eligible",
        en = "Informal / Non-Eligible",
        bn = "অনানুষ্ঠানিক / অযোগ্য মাধ্যম",
        isLegalChannel = false
    );

    fun label(language: AppLanguage): String = if (language.isBangla) bn else en

    companion object {
        fun fromKey(key: String?): RemittanceChannel {
            val norm = key?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return entries.firstOrNull { it.key == norm } ?: BANK_TRANSFER
        }

        fun defaultForSubcategoryKey(subKey: String?): RemittanceChannel {
            val norm = subKey?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return when {
                norm.contains("mobile_banking") -> MOBILE_BANKING
                norm.contains("cash_pickup") -> CASH_PICKUP_BANK
                else -> BANK_TRANSFER
            }
        }
    }
}

enum class RemittanceIncentiveMode(val en: String, val bn: String) {
    PERCENTAGE("Percentage (%)", "শতাংশ (%)"),
    FIXED_AMOUNT("Fixed Amount", "নির্দিষ্ট পরিমাণ"),
    REWARD_POINTS("Reward Points", "রিওয়ার্ড পয়েন্ট"),
    NONE("No Incentive", "প্রণোদনা নেই");

    fun label(language: AppLanguage): String = if (language.isBangla) bn else en
}

enum class RemittanceIneligibilityReason {
    NONE,
    SAME_CURRENCY,
    COUNTRY_NO_INCENTIVE,
    INELIGIBLE_CHANNEL,
    OUTSIDE_EFFECTIVE_DATE,
    BELOW_MINIMUM_AMOUNT,
    MANUAL_NONE
}

/**
 * Destination-country remittance incentive policy rule.
 */
data class RemittanceIncentiveRule(
    val countryCode: String,
    val destinationCurrencyCode: String,
    val mode: RemittanceIncentiveMode,
    val ratePercent: Double = 0.0,
    val fixedAmount: Double = 0.0,
    val pointsPerBaseUnit: Double = 0.0,
    val fixedPoints: Double = 0.0,
    val effectiveFromMillis: Long? = null,
    val effectiveUntilMillis: Long? = null,
    val minEligibleBaseAmount: Double? = null,
    val maxEligibleBaseAmount: Double? = null,
    val maxIncentiveCap: Double? = null,
    val eligibleChannels: Set<RemittanceChannel> = setOf(
        RemittanceChannel.BANK_TRANSFER,
        RemittanceChannel.MOBILE_BANKING,
        RemittanceChannel.EXCHANGE_HOUSE,
        RemittanceChannel.CASH_PICKUP_BANK
    )
)

/**
 * Optional manual override entered by the user during transaction entry.
 */
data class RemittanceManualOverride(
    val mode: RemittanceIncentiveMode? = null,
    val ratePercent: Double? = null,
    val fixedAmount: Double? = null,
    val rewardPoints: Double? = null,
    val maxIncentiveCap: Double? = null
) {
    val isActive: Boolean
        get() = mode != null || ratePercent != null || fixedAmount != null ||
            rewardPoints != null || maxIncentiveCap != null
}

data class RemittanceCalculationResult(
    val sourceCurrencyCode: String,
    val destCurrencyCode: String,
    val destinationCountryCode: String,
    val channel: RemittanceChannel,
    val sourcePrincipal: Double,
    val exchangeRate: Double,
    val baseConvertedPrincipal: Double,
    val transferFeeSourceCurrency: Double,
    val appliedMode: RemittanceIncentiveMode,
    val appliedRatePercent: Double,
    val computedCashIncentive: Double,
    val wasCapped: Boolean,
    val capAmount: Double?,
    val rewardPointsEarned: Double,
    val isEligible: Boolean,
    val ineligibilityReason: RemittanceIneligibilityReason,
    val recordIncentiveAsIncome: Boolean,
    val isManualOverride: Boolean
) {
    /**
     * Cash incentive that will actually be recorded as Income > Remittance & Family > Remittance Incentive
     * and credited to the user's own destination wallet.
     */
    val effectiveRecordedIncomeIncentive: Double
        get() = if (recordIncentiveAsIncome && isEligible && computedCashIncentive > 0.0) {
            computedCashIncentive
        } else {
            0.0
        }

    /**
     * Exact total credited to the user's own destination wallet:
     * Principal (via TRANSFER) + Received Incentive (via separate INCOME, if eligible & received).
     * Never double counts!
     */
    val totalCreditedToOwnDestWallet: Double
        get() {
            val decimals = AppCurrency.fromCode(destCurrencyCode).decimalPlaces.coerceIn(2, 3)
            return RemittanceIncentiveEngine.roundCurrency(
                baseConvertedPrincipal + effectiveRecordedIncomeIncentive,
                decimals
            )
        }
}

/**
 * Single source of truth for destination-country remittance incentive rules, eligibility checks
 * (channel, effective date, min/max base amount, cap), manual overrides, and rounding.
 *
 * Reuses [AppCurrency], [TransferConversionCalculator], and [MarketSnapshot].
 */
object RemittanceIncentiveEngine {

    const val INCOME_REMITTANCE_CATEGORY_ID = "inc_remittance_family"
    const val INCOME_REMITTANCE_INCENTIVE_SUBCAT_KEY = "remittance_incentive"
    const val EXPENSE_FEE_CATEGORY_ID = "exp_tax_fees_insurance"
    const val TRANSFER_SEND_REMITTANCE_CATEGORY_ID = LoanCategoryCodec.SEND_REMITTANCE_CATEGORY_ID
    const val OWN_ACCOUNT_SUBCAT_KEY = "own_account"

    /**
     * Effective date for Bangladesh's 2.5% legal-channel remittance cash incentive (Jan 1, 2022 UTC).
     */
    val BANGLADESH_2_5_EFFECTIVE_FROM_MILLIS: Long = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
        set(2022, Calendar.JANUARY, 1, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun resolveDestinationCountryCode(
        destCurrencyCode: String,
        explicitDestinationCountryCode: String? = null
    ): String {
        val explicit = explicitDestinationCountryCode?.trim()?.uppercase(Locale.US)
        if (!explicit.isNullOrBlank() && explicit.length == 2) return explicit
        return when (AppCurrency.fromCode(destCurrencyCode).code) {
            "BDT" -> "BD"
            "INR" -> "IN"
            "PKR" -> "PK"
            "PHP" -> "PH"
            "LKR" -> "LK"
            "NPR" -> "NP"
            "KWD" -> "KW"
            "SAR" -> "SA"
            "AED" -> "AE"
            "QAR" -> "QA"
            "OMR" -> "OM"
            "BHD" -> "BH"
            "MYR" -> "MY"
            "SGD" -> "SG"
            "USD" -> "US"
            "GBP" -> "GB"
            "EUR" -> "EU"
            "CAD" -> "CA"
            "AUD" -> "AU"
            else -> "INTL"
        }
    }

    /**
     * Destination-country default rule table.
     * Bangladesh (BD / BDT): 2.5% cash incentive on eligible legal channels (effective from Jan 1, 2022).
     * Other countries default to NONE unless a custom rule or manual override is applied.
     */
    fun defaultRuleForDestination(
        destCurrencyCode: String,
        destinationCountryCode: String? = null,
        marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference()
    ): RemittanceIncentiveRule {
        val dst = AppCurrency.fromCode(destCurrencyCode).code
        val country = resolveDestinationCountryCode(dst, destinationCountryCode)
        return when {
            country == "BD" || dst == "BDT" -> RemittanceIncentiveRule(
                countryCode = "BD",
                destinationCurrencyCode = "BDT",
                mode = RemittanceIncentiveMode.PERCENTAGE,
                ratePercent = marketSnapshot.remittanceIncentivePercent
                    .takeIf { it.isFinite() && it > 0.0 }
                    ?: TransferConversionCalculator.BANGLADESH_REMITTANCE_INCENTIVE_PERCENT,
                effectiveFromMillis = BANGLADESH_2_5_EFFECTIVE_FROM_MILLIS,
                eligibleChannels = setOf(
                    RemittanceChannel.BANK_TRANSFER,
                    RemittanceChannel.MOBILE_BANKING,
                    RemittanceChannel.EXCHANGE_HOUSE,
                    RemittanceChannel.CASH_PICKUP_BANK
                )
            )
            else -> RemittanceIncentiveRule(
                countryCode = country,
                destinationCurrencyCode = dst,
                mode = RemittanceIncentiveMode.NONE,
                ratePercent = 0.0
            )
        }
    }

    fun evaluate(
        sourceAmount: Double,
        sourceCurrencyCode: String,
        destCurrencyCode: String,
        exchangeRate: Double,
        channel: RemittanceChannel = RemittanceChannel.BANK_TRANSFER,
        transactionTimestampMillis: Long = System.currentTimeMillis(),
        destinationCountryCode: String? = null,
        transferFeeSourceCurrency: Double = 0.0,
        incentiveActuallyReceived: Boolean = true,
        customRule: RemittanceIncentiveRule? = null,
        manualOverride: RemittanceManualOverride? = null,
        marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference()
    ): RemittanceCalculationResult {
        val src = AppCurrency.fromCode(sourceCurrencyCode).code
        val dst = AppCurrency.fromCode(destCurrencyCode).code
        val safePrincipal = if (sourceAmount.isFinite() && sourceAmount > 0.0) sourceAmount else 0.0
        val isCross = !src.equals(dst, ignoreCase = true)
        val safeRate = if (!isCross) 1.0 else exchangeRate.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
        val srcDecimals = AppCurrency.fromCode(src).decimalPlaces.coerceIn(2, 3)
        val dstDecimals = AppCurrency.fromCode(dst).decimalPlaces.coerceIn(2, 3)

        val baseConverted = roundCurrency(safePrincipal * safeRate, dstDecimals)
        val safeFee = roundCurrency(
            transferFeeSourceCurrency.takeIf { it.isFinite() && it > 0.0 } ?: 0.0,
            srcDecimals
        )

        val baseRule = customRule ?: defaultRuleForDestination(
            destCurrencyCode = dst,
            destinationCountryCode = destinationCountryCode,
            marketSnapshot = marketSnapshot
        )
        val resolvedCountry = baseRule.countryCode

        val hasOverride = manualOverride?.isActive == true
        val effectiveMode = manualOverride?.mode ?: baseRule.mode
        val effectiveRate = manualOverride?.ratePercent ?: baseRule.ratePercent
        val effectiveFixed = manualOverride?.fixedAmount ?: baseRule.fixedAmount
        val effectiveCap = manualOverride?.maxIncentiveCap ?: baseRule.maxIncentiveCap

        // Check eligibility gates (manual override can explicitly force a mode/amount on cross-currency or same-currency,
        // except when manual mode is explicitly NONE or channel is explicitly informal/non-eligible without override).
        val ineligibilityReason = when {
            effectiveMode == RemittanceIncentiveMode.NONE ->
                if (hasOverride) RemittanceIneligibilityReason.MANUAL_NONE
                else RemittanceIneligibilityReason.COUNTRY_NO_INCENTIVE
            !isCross && !hasOverride ->
                RemittanceIneligibilityReason.SAME_CURRENCY
            !hasOverride && channel !in baseRule.eligibleChannels ->
                RemittanceIneligibilityReason.INELIGIBLE_CHANNEL
            !hasOverride && baseRule.effectiveFromMillis != null && transactionTimestampMillis < baseRule.effectiveFromMillis ->
                RemittanceIneligibilityReason.OUTSIDE_EFFECTIVE_DATE
            !hasOverride && baseRule.effectiveUntilMillis != null && transactionTimestampMillis > baseRule.effectiveUntilMillis ->
                RemittanceIneligibilityReason.OUTSIDE_EFFECTIVE_DATE
            !hasOverride && baseRule.minEligibleBaseAmount != null && baseConverted < baseRule.minEligibleBaseAmount - 0.0005 ->
                RemittanceIneligibilityReason.BELOW_MINIMUM_AMOUNT
            else -> RemittanceIneligibilityReason.NONE
        }

        if (ineligibilityReason != RemittanceIneligibilityReason.NONE || safePrincipal <= 0.0) {
            return RemittanceCalculationResult(
                sourceCurrencyCode = src,
                destCurrencyCode = dst,
                destinationCountryCode = resolvedCountry,
                channel = channel,
                sourcePrincipal = safePrincipal,
                exchangeRate = safeRate,
                baseConvertedPrincipal = baseConverted,
                transferFeeSourceCurrency = safeFee,
                appliedMode = if (ineligibilityReason == RemittanceIneligibilityReason.NONE) effectiveMode else RemittanceIncentiveMode.NONE,
                appliedRatePercent = 0.0,
                computedCashIncentive = 0.0,
                wasCapped = false,
                capAmount = effectiveCap,
                rewardPointsEarned = 0.0,
                isEligible = false,
                ineligibilityReason = ineligibilityReason,
                recordIncentiveAsIncome = false,
                isManualOverride = hasOverride
            )
        }

        // Apply optional max eligible base amount cap before percentage / points calculation
        val eligibleBase = if (!hasOverride && baseRule.maxEligibleBaseAmount != null && baseRule.maxEligibleBaseAmount > 0.0) {
            baseConverted.coerceAtMost(baseRule.maxEligibleBaseAmount)
        } else {
            baseConverted
        }

        var rawCash = 0.0
        var rewardPoints = 0.0
        var appliedRate = 0.0

        when (effectiveMode) {
            RemittanceIncentiveMode.PERCENTAGE -> {
                appliedRate = effectiveRate.coerceIn(0.0, 500.0)
                rawCash = java.math.BigDecimal.valueOf(eligibleBase)
                    .multiply(java.math.BigDecimal.valueOf(appliedRate))
                    .divide(java.math.BigDecimal.valueOf(100L))
                    .toDouble()
            }
            RemittanceIncentiveMode.FIXED_AMOUNT -> {
                rawCash = effectiveFixed.coerceAtLeast(0.0)
            }
            RemittanceIncentiveMode.REWARD_POINTS -> {
                rewardPoints = manualOverride?.rewardPoints?.coerceAtLeast(0.0)
                    ?: (baseRule.fixedPoints + eligibleBase * baseRule.pointsPerBaseUnit).coerceAtLeast(0.0)
                rewardPoints = roundCurrency(rewardPoints, 2)
            }
            RemittanceIncentiveMode.NONE -> Unit
        }

        var cappedCash = roundCurrency(rawCash, dstDecimals)
        var wasCapped = false
        if (effectiveCap != null && effectiveCap > 0.0 && cappedCash > effectiveCap + 0.0005) {
            cappedCash = roundCurrency(effectiveCap, dstDecimals)
            wasCapped = true
        }

        val recordAsIncome = incentiveActuallyReceived &&
            effectiveMode != RemittanceIncentiveMode.REWARD_POINTS &&
            cappedCash > 0.0

        return RemittanceCalculationResult(
            sourceCurrencyCode = src,
            destCurrencyCode = dst,
            destinationCountryCode = resolvedCountry,
            channel = channel,
            sourcePrincipal = safePrincipal,
            exchangeRate = safeRate,
            baseConvertedPrincipal = baseConverted,
            transferFeeSourceCurrency = safeFee,
            appliedMode = effectiveMode,
            appliedRatePercent = appliedRate,
            computedCashIncentive = cappedCash,
            wasCapped = wasCapped,
            capAmount = effectiveCap,
            rewardPointsEarned = rewardPoints,
            isEligible = true,
            ineligibilityReason = RemittanceIneligibilityReason.NONE,
            recordIncentiveAsIncome = recordAsIncome,
            isManualOverride = hasOverride
        )
    }

    fun ineligibilityReasonLabel(
        reason: RemittanceIneligibilityReason,
        language: AppLanguage
    ): String {
        val isBn = language.isBangla
        return when (reason) {
            RemittanceIneligibilityReason.NONE -> ""
            RemittanceIneligibilityReason.SAME_CURRENCY ->
                if (isBn) "একই মুদ্রায় প্রণোদনা প্রযোজ্য নয়" else "Not applicable for same-currency transfer"
            RemittanceIneligibilityReason.COUNTRY_NO_INCENTIVE ->
                if (isBn) "গন্তব্য দেশের জন্য সরকারি প্রণোদনা নেই" else "No automatic incentive rule for destination country"
            RemittanceIneligibilityReason.INELIGIBLE_CHANNEL ->
                if (isBn) "অযোগ্য মাধ্যম — বৈধ চ্যানেলে প্রণোদনা প্রযোজ্য" else "Ineligible channel — legal channel required for incentive"
            RemittanceIneligibilityReason.OUTSIDE_EFFECTIVE_DATE ->
                if (isBn) "কার্যকর তারিখের বাইরে" else "Outside policy effective date window"
            RemittanceIneligibilityReason.BELOW_MINIMUM_AMOUNT ->
                if (isBn) "ন্যূনতম যোগ্য পরিমাণের চেয়ে কম" else "Below minimum eligible amount"
            RemittanceIneligibilityReason.MANUAL_NONE ->
                if (isBn) "প্রণোদনা বন্ধ করা হয়েছে" else "Incentive set to None"
        }
    }

    internal fun roundCurrency(value: Double, decimals: Int): Double {
        if (!value.isFinite()) return 0.0
        val safeDecimals = decimals.coerceIn(0, 3)
        return java.math.BigDecimal.valueOf(value)
            .setScale(safeDecimals, java.math.RoundingMode.HALF_UP)
            .toDouble()
    }
}

object RemittanceNoteCodec {
    private val externalTagRegex = Regex("""\s*\[remit_ext:1]""")
    private val channelTagRegex = Regex("""\s*\[remit_ch:([a-zA-Z0-9_.-]+)]""")
    private val pointsTagRegex = Regex("""\s*\[remit_pts:([0-9]+(?:\.[0-9]+)?)]""")

    fun isExternalRemittanceTransfer(note: String): Boolean = externalTagRegex.containsMatchIn(note)

    fun parseChannel(note: String): RemittanceChannel? =
        channelTagRegex.find(note)?.groupValues?.getOrNull(1)?.let { RemittanceChannel.fromKey(it) }

    fun parseRewardPoints(note: String): Double =
        pointsTagRegex.find(note)?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 0.0

    fun encodeMetadata(
        note: String,
        isExternal: Boolean = false,
        channel: RemittanceChannel? = null,
        rewardPoints: Double = 0.0
    ): String {
        val clean = stripAllTags(note)
        val tags = buildList {
            if (isExternal) add("[remit_ext:1]")
            if (channel != null) add("[remit_ch:${channel.key}]")
            if (rewardPoints > 0.005) {
                val whole = rewardPoints.toLong()
                val formatted = if (abs(rewardPoints - whole.toDouble()) < 0.005) {
                    whole.toString()
                } else {
                    String.format(Locale.US, "%.2f", rewardPoints).trimEnd('0').trimEnd('.')
                }
                add("[remit_pts:$formatted]")
            }
        }
        return (listOf(clean).filter { it.isNotBlank() } + tags).joinToString(" ").trim()
    }

    fun stripAllTags(note: String): String =
        note.replace(externalTagRegex, "")
            .replace(channelTagRegex, "")
            .replace(pointsTagRegex, "")
            .trim()
}
