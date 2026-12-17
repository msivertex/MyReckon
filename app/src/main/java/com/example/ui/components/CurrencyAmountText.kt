package com.example.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.example.data.model.AccountBalanceGuard
import com.example.data.model.AppCurrency
import com.example.localization.AppLanguage
import com.example.localization.BdtFormatter
import com.example.ui.theme.LocalCrystalColors
import kotlin.math.abs

/**
 * Global balance & card-number privacy flag toggled via the Eye icon next to Total Balance.
 * When `true`, all visible monetary balances and masked card/wallet numbers render as privacy dots.
 */
val LocalBalancesHidden = compositionLocalOf { false }

const val MASKED_BALANCE_TEXT = "••••••"

/**
 * Currency display policy helper.
 *
 * Across Amar Hisab, all currency amounts render in clean ISO code-only format
 * (`BDT 50,000`, `KWD 244.000`, `INR 25,000`, `LKR 10,000`) without currency symbols.
 */
object CurrencyGlyphSupport {
    private val rtlSymbolRegex = Regex("[\\u0600-\\u06FF\\u0750-\\u077F\\u08A0-\\u08FF\\uFB50-\\uFDFF\\uFE70-\\uFEFF]")

    fun containsArabicOrRtlScript(value: String?): Boolean =
        !value.isNullOrEmpty() && rtlSymbolRegex.containsMatchIn(value)

    fun canRenderSymbol(symbol: String): Boolean = false

    /**
     * Always returns null because currency display is standardized globally to clean
     * 3-letter ISO codes without symbols (`CODE AMOUNT`).
     */
    fun resolveDisplaySymbol(
        currency: AppCurrency,
        arabicSymbolSupportedOverride: Boolean? = null
    ): String? = null
}

/**
 * Centralized locale-aware currency code vs. numeric amount typography policy.
 *
 * - English (`en`): baseline `1.0x` scale for both ISO currency codes and numeric amounts.
 * - Non-English (`bn`, `hi`, `ar`, `ur`, etc.): ISO currency codes (`BDT`, `KWD`, `USD`, ...)
 *   remain at their unchanged `1.0x` baseline size while numeric amounts step up +1 level
 *   (`1.13x`) with proportional centered line-height (`1.26x` of the scaled digit size) so
 *   digits optically match the currency code height with equal top/bottom vertical spacing.
 */
object CurrencyAmountTypography {
    const val BASELINE_AMOUNT_SCALE: Float = 1.0f
    const val NON_ENGLISH_AMOUNT_SCALE: Float = 1.13f
    const val BALANCED_LINE_HEIGHT_MULTIPLIER: Float = 1.26f

    private val balancedPlatformStyle = PlatformTextStyle(includeFontPadding = false)
    private val centeredLineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None
    )

    // Matches ISO 3-letter currency code followed by a space and localized/Western numeric digits.
    private val currencyPairRegex = Regex(
        """(?<![A-Za-z])([A-Z]{3})( )([+\-]?[\d\u09E6-\u09EF\u0966-\u096F\u0660-\u0669\u06F0-\u06F9]+(?:[,\u066C][\d\u09E6-\u09EF\u0966-\u096F\u0660-\u0669\u06F0-\u06F9]+)*(?:[.\u066B][\d\u09E6-\u09EF\u0966-\u096F\u0660-\u0669\u06F0-\u06F9]+)?)"""
    )

    fun numericScaleFor(language: AppLanguage): Float =
        if (language == AppLanguage.EN) BASELINE_AMOUNT_SCALE else NON_ENGLISH_AMOUNT_SCALE

    fun scaledNumericSize(baseSp: Float, language: AppLanguage): TextUnit =
        (baseSp * numericScaleFor(language)).sp

    fun balancedLineHeight(codeSp: Float, language: AppLanguage): TextUnit {
        val peakSp = maxOf(codeSp, codeSp * numericScaleFor(language))
        return (peakSp * BALANCED_LINE_HEIGHT_MULTIPLIER).sp
    }

    /**
     * Applies symmetric top/bottom vertical spacing (`includeFontPadding = false` + centered
     * `LineHeightStyle`) and scales `lineHeight` to comfortably hold stepped-up non-English digits.
     */
    fun balancedStyle(
        style: TextStyle,
        language: AppLanguage,
        baseFontSize: TextUnit? = null,
        enforceLtrPairOrder: Boolean = false,
        textAlign: TextAlign = TextAlign.Unspecified
    ): TextStyle {
        val codeSp = when {
            baseFontSize != null && baseFontSize.isSpecified -> baseFontSize.value
            style.fontSize.isSpecified -> style.fontSize.value
            else -> 14f
        }
        val computedLineHeight = balancedLineHeight(codeSp, language)
        val existingLineHeight = if (style.lineHeight.isSpecified) style.lineHeight.value else 0f
        val finalLineHeight = maxOf(computedLineHeight.value, existingLineHeight).sp

        val resolvedTextAlign = when {
            textAlign != TextAlign.Unspecified -> textAlign
            style.textAlign != TextAlign.Unspecified -> style.textAlign
            enforceLtrPairOrder -> if (language.isRtl) TextAlign.Right else TextAlign.Left
            else -> TextAlign.Unspecified
        }

        return style.copy(
            fontSize = codeSp.sp,
            lineHeight = finalLineHeight,
            platformStyle = balancedPlatformStyle,
            lineHeightStyle = centeredLineHeightStyle,
            textDirection = if (enforceLtrPairOrder) TextDirection.Ltr else style.textDirection,
            textAlign = resolvedTextAlign
        )
    }

    /**
     * Builds a single unified `AnnotatedString` for a currency-amount pair (`CODE AMOUNT` or
     * standalone `AMOUNT` beside a badge) so currency codes remain at `codeSp` (`1.0x`) while
     * non-English numeric digits step up +1 level (`1.13x`) on a clean baseline.
     */
    fun buildCurrencyPairAnnotatedString(
        prefix: String,
        currencyCode: String,
        numericPart: String,
        includeIsoCode: Boolean,
        codeSp: Float,
        language: AppLanguage,
        codeLetterSpacing: TextUnit = TextUnit.Unspecified,
        amountLetterSpacing: TextUnit = TextUnit.Unspecified
    ): AnnotatedString {
        val amountSp = codeSp * numericScaleFor(language)
        val effectiveAmountLetterSpacing = if (language != AppLanguage.EN) 0.sp else amountLetterSpacing

        return buildAnnotatedString {
            if (includeIsoCode) {
                if (prefix.isNotEmpty()) {
                    withStyle(SpanStyle(fontSize = codeSp.sp, letterSpacing = codeLetterSpacing)) {
                        append(prefix)
                    }
                }
                withStyle(
                    SpanStyle(
                        fontSize = codeSp.sp,
                        letterSpacing = codeLetterSpacing
                    )
                ) {
                    append(currencyCode)
                }
                withStyle(SpanStyle(fontSize = codeSp.sp)) {
                    append(' ')
                }
                withStyle(
                    SpanStyle(
                        fontSize = amountSp.sp,
                        letterSpacing = effectiveAmountLetterSpacing,
                        fontFeatureSettings = "tnum"
                    )
                ) {
                    append(numericPart)
                }
            } else {
                withStyle(
                    SpanStyle(
                        fontSize = amountSp.sp,
                        letterSpacing = effectiveAmountLetterSpacing,
                        fontFeatureSettings = "tnum"
                    )
                ) {
                    if (prefix.isNotEmpty()) append(prefix)
                    append(numericPart)
                }
            }
        }
    }

    /**
     * Applies baseline (`1.0x`) sizing to every ISO currency code and locale-aware scaling
     * (`1.0x` in English, `1.13x` in non-English languages) to every paired numeric amount
     * within an arbitrary formatted string (e.g., `"Spent: BDT ৫০,০০০"`,
     * `"BDT ১২,৫০০ / BDT ৫০,০০০"`, `"KWD ২৪৪.০০০"`).
     *
     * Plain `.text` content remains 100% character-for-character identical.
     */
    fun styleFormattedCurrencyText(
        rawText: String,
        baseFontSize: TextUnit,
        language: AppLanguage,
        amountFontFamily: FontFamily? = null,
        amountFontWeight: FontWeight? = null
    ): AnnotatedString {
        if (rawText.isEmpty()) return AnnotatedString("")
        val codeSp = if (baseFontSize.isSpecified) baseFontSize.value else 14f
        val amountSp = codeSp * numericScaleFor(language)
        val matches = currencyPairRegex.findAll(rawText).toList()
        if (matches.isEmpty()) return AnnotatedString(rawText)

        val codeSpan = SpanStyle(
            fontSize = codeSp.sp,
            fontFamily = amountFontFamily,
            fontWeight = amountFontWeight
        )
        val amountSpan = SpanStyle(
            fontSize = amountSp.sp,
            fontFamily = amountFontFamily,
            fontWeight = amountFontWeight,
            letterSpacing = if (language != AppLanguage.EN) 0.sp else TextUnit.Unspecified,
            fontFeatureSettings = "tnum"
        )

        return buildAnnotatedString {
            var cursor = 0
            for (match in matches) {
                val range = match.range
                if (range.first > cursor) {
                    append(rawText.substring(cursor, range.first))
                }
                val codeGroup = match.groupValues[1]
                val spaceGroup = match.groupValues[2]
                val numberGroup = match.groupValues[3]

                withStyle(codeSpan) {
                    append(codeGroup)
                }
                withStyle(SpanStyle(fontSize = codeSp.sp)) {
                    append(spaceGroup)
                }
                withStyle(amountSpan) {
                    append(numberGroup)
                }
                cursor = range.last + 1
            }
            if (cursor < rawText.length) {
                append(rawText.substring(cursor))
            }
        }
    }

    /**
     * Masks every `CODE AMOUNT` monetary pair inside an arbitrary formatted string when
     * global privacy mode is active while preserving surrounding labels.
     */
    fun maskFormattedCurrencyPairs(rawText: String): String {
        if (rawText.isEmpty()) return ""
        val matches = currencyPairRegex.findAll(rawText).toList()
        if (matches.isEmpty()) return MASKED_BALANCE_TEXT
        return currencyPairRegex.replace(rawText, MASKED_BALANCE_TEXT)
    }
}

/**
 * Unified, auto-fitting, symbol-free currency display composable for Home summaries, balances,
 * wallet cards, and transaction figures.
 *
 * - Code-only format: renders `CODE AMOUNT` (e.g. `BDT 50,000`, `KWD 244.000`, `BDT ৫০,০০০`,
 *   `KWD ২৪৪.০০০`) or `AMOUNT` when placed directly beside a leading ISO code badge pill.
 * - Locale-aware digit scaling: English (`en`) stays at `1.0x` baseline for both ISO code and
 *   digits; non-English languages keep the ISO code at `1.0x` and scale digits +1 level (`1.13x`)
 *   with centered symmetric vertical spacing across LTR and RTL layouts.
 * - BDT: uses a slightly reduced baseline font size & tighter spacing in regular black ink
 *   (`crystal.bdtNumericInk`) and auto-fits cleanly so full numbers display without `...` truncation.
 * - KWD: uses rich dark blue ink (`crystal.kwdNumericInk`) with fixed 3-decimal formatting.
 */
@Composable
fun CurrencyAmountText(
    amount: Double,
    currencyCode: String,
    language: AppLanguage,
    style: TextStyle,
    modifier: Modifier = Modifier,
    includeIsoCode: Boolean = true,
    isBalance: Boolean = true,
    prefix: String = "",
    colorOverride: Color? = null,
    bdtFontScale: Float = 0.85f,
    minFontSize: TextUnit = 10.5.sp,
    textAlign: TextAlign = TextAlign.Unspecified,
    respectPrivacyMode: Boolean = true,
    @Suppress("UNUSED_PARAMETER") arabicSymbolSupportedOverride: Boolean? = null
) {
    val crystal = LocalCrystalColors.current
    val isPrivacyHidden = respectPrivacyMode && LocalBalancesHidden.current
    val currency = remember(currencyCode) { AppCurrency.fromCode(currencyCode) }
    val isBdt = currency.code.equals("BDT", ignoreCase = true)
    val isKwd = currency.code.equals("KWD", ignoreCase = true)

    val safeAmount = if (isBalance) {
        AccountBalanceGuard.clampNonNegative(amount)
    } else {
        abs(if (amount.isFinite()) amount else 0.0)
    }
    val numericPart = remember(safeAmount, currency.code, language) {
        BdtFormatter.formatAmountOnly(safeAmount, currency.code, language, includeSign = false)
    }

    val resolvedColor = colorOverride ?: crystal.amountColorForCurrency(currency.code)
    val baseSp = if (style.fontSize.isSpecified) style.fontSize.value else 16f
    // Apply uniform scale across ALL currencies (BDT, KWD, USD, etc.) so every currency renders
    // with the exact same calm, balanced font size as BDT without enlarging shorter decimals.
    val initialSp = (baseSp * bdtFontScale).coerceAtLeast(minFontSize.value)
    val tightLetterSpacing = when {
        style.letterSpacing.isSpecified -> style.letterSpacing
        else -> (-0.35).sp
    }
    val codeLetterSpacing = if (language != AppLanguage.EN) (-0.2).sp else tightLetterSpacing

    var fittedSp by remember(prefix, includeIsoCode, currency.code, numericPart, initialSp, language) {
        mutableStateOf(initialSp)
    }

    val annotatedText = remember(
        prefix,
        includeIsoCode,
        currency.code,
        numericPart,
        fittedSp,
        language,
        codeLetterSpacing,
        tightLetterSpacing
    ) {
        CurrencyAmountTypography.buildCurrencyPairAnnotatedString(
            prefix = prefix,
            currencyCode = currency.code,
            numericPart = numericPart,
            includeIsoCode = includeIsoCode,
            codeSp = fittedSp,
            language = language,
            codeLetterSpacing = codeLetterSpacing,
            amountLetterSpacing = tightLetterSpacing
        )
    }

    val fittedStyle = CurrencyAmountTypography.balancedStyle(
        style = style.copy(letterSpacing = codeLetterSpacing),
        language = language,
        baseFontSize = fittedSp.sp,
        enforceLtrPairOrder = true,
        textAlign = textAlign
    )

    if (isPrivacyHidden) {
        Text(
            text = MASKED_BALANCE_TEXT,
            style = fittedStyle.copy(letterSpacing = 1.5.sp),
            color = resolvedColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = modifier
        )
        return
    }

    Text(
        text = annotatedText,
        style = fittedStyle,
        color = resolvedColor,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        onTextLayout = { result ->
            if (result.didOverflowWidth && fittedSp > minFontSize.value) {
                fittedSp = (fittedSp * 0.90f).coerceAtLeast(minFontSize.value)
            }
        },
        modifier = modifier
    )
}

/**
 * Reusable text composable for inline or standalone formatted currency strings
 * (budgets, net worth rows, assets/liabilities, goals, daily deltas, streaks, calculator display)
 * that keeps ISO currency codes at baseline size while stepping up non-English numeric digits
 * by +1 level (`1.13x`) with symmetric vertical spacing and clean LTR/RTL alignment.
 */
@Composable
fun CurrencyStyledText(
    text: String,
    language: AppLanguage,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = true,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign = TextAlign.Unspecified,
    amountFontFamily: FontFamily? = null,
    amountFontWeight: FontWeight? = null,
    enforceLtrPairOrder: Boolean = false,
    respectPrivacyMode: Boolean = true
) {
    val isPrivacyHidden = respectPrivacyMode && LocalBalancesHidden.current
    val effectiveText = remember(text, isPrivacyHidden) {
        if (isPrivacyHidden) CurrencyAmountTypography.maskFormattedCurrencyPairs(text) else text
    }
    val baseFontSize = if (style.fontSize.isSpecified) style.fontSize else 14.sp
    val styledText = remember(effectiveText, baseFontSize, language, amountFontFamily, amountFontWeight, isPrivacyHidden) {
        if (isPrivacyHidden) {
            AnnotatedString(effectiveText)
        } else {
            CurrencyAmountTypography.styleFormattedCurrencyText(
                rawText = effectiveText,
                baseFontSize = baseFontSize,
                language = language,
                amountFontFamily = amountFontFamily,
                amountFontWeight = amountFontWeight
            )
        }
    }
    val resolvedStyle = CurrencyAmountTypography.balancedStyle(
        style = style,
        language = language,
        baseFontSize = baseFontSize,
        enforceLtrPairOrder = enforceLtrPairOrder,
        textAlign = textAlign
    )
    Text(
        text = styledText,
        style = resolvedStyle,
        color = color,
        maxLines = maxLines,
        softWrap = softWrap,
        overflow = overflow,
        modifier = modifier
    )
}
