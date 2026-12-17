package com.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppCountry
import com.example.data.model.InternationalMfsProvider
import com.example.localization.AppLanguage
import com.example.ui.theme.LocalCrystalColors
import java.util.Locale

private val PARENTHETICAL_SUFFIX_REGEX = Regex("""\s*\([^)]*\)\s*$""")

/**
 * Resolves a clean, concise bank / company / status label for the right-side aligned column
 * inside New Account Wizard MFS selector & picker rows across all countries.
 * Never returns country flags or repeated country names.
 */
internal fun resolveMfsRightColumnLabel(
    provider: InternationalMfsProvider,
    language: AppLanguage
): String {
    val isBn = language.isBangla
    val id = provider.id.lowercase(Locale.ROOT)

    // Explicit concise labels for Bangladesh & known country-named entries across regions
    val explicit: Pair<String, String>? = when (id) {
        "bd_bkash" -> "Independent" to "স্বতন্ত্র"
        "bd_nagad" -> "Independent" to "স্বতন্ত্র"
        "bd_rocket" -> "DBBL" to "ডাচ-বাংলা ব্যাংক"
        "bd_upay" -> "UCB" to "ইউসিবি"
        "bd_tap" -> "TRUST" to "ট্রাস্ট ব্যাংক"
        "bd_ok_wallet" -> "One Bank" to "ওয়ান ব্যাংক"
        "bd_mcash" -> "Islami Bank" to "ইসলামী ব্যাংক"
        "bd_surecash" -> "Independent" to "স্বতন্ত্র"
        "bd_mycash" -> "Mercantile Bank" to "মার্কেন্টাইল ব্যাংক"
        "bd_islamic_wallet" -> "Islami Bank" to "ইসলামী ব্যাংক"
        "kw_knet" -> "National Switch" to "ন্যাশনাল সুইচ"
        "kw_tap" -> "Independent" to "স্বতন্ত্র"
        "sa_madapay" -> "National Payments" to "ন্যাশনাল পেমেন্টস"
        "ae_applepay" -> "Digital Cards" to "ডিজিটাল কার্ড"
        "qa_ooredoo" -> "Ooredoo" to "উরিদু"
        "qa_qpay" -> "Payment Network" to "পেমেন্ট নেটওয়ার্ক"
        "qa_ipay" -> "Vodafone" to "ভোডাফোন"
        "om_thawani" -> "Digital Wallet" to "ডিজিটাল ওয়ালেট"
        "bh_stcpay" -> "stc" to "এসটিসি"
        "sg_paynow" -> "ABS Network" to "এবিএস নেটওয়ার্ক"
        "us_zelle" -> "Bank Network" to "ব্যাংক নেটওয়ার্ক"
        "gb_applepay" -> "Digital Cards" to "ডিজিটাল কার্ড"
        "ca_interac" -> "Instant Transfer" to "ইনস্ট্যান্ট ট্রান্সফার"
        "au_payid" -> "NPP Network" to "এনপিপি নেটওয়ার্ক"
        "au_beem" -> "Digital Wallet" to "ডিজিটাল ওয়ালেট"
        "it_satispay" -> "Mobile Pay" to "মোবাইল পে"
        "it_bancomat" -> "Instant Pay" to "ইনস্ট্যান্ট পে"
        "cy_jccsmart" -> "Payments Network" to "পেমেন্ট নেটওয়ার্ক"
        "de_paypal" -> "Digital Wallet" to "ডিজিটাল ওয়ালেট"
        "fr_lydia" -> "Mobile Pay" to "মোবাইল পে"
        "fr_wero" -> "Bank Network" to "ব্যাংক নেটওয়ার্ক"
        "es_bizum" -> "Instant Pay" to "ইনস্ট্যান্ট পে"
        "pt_mbway" -> "SIBS" to "এসআইবিএস"
        "gr_iris" -> "DIAS" to "ডায়াস"
        "gr_viva" -> "Digital Wallet" to "ডিজিটাল ওয়ালেট"
        "th_promptpay" -> "Instant Pay" to "ইনস্ট্যান্ট পে"
        "vn_momo" -> "Digital Wallet" to "ডিজিটাল ওয়ালেট"
        "tr_troy" -> "BKM" to "বিকএম"
        "eg_vodafone" -> "Vodafone" to "ভোডাফোন"
        "ke_airtel" -> "Airtel" to "এয়ারটেল"
        "za_payshap" -> "Instant Pay" to "ইনস্ট্যান্ট পে"
        else -> null
    }
    if (explicit != null) {
        return if (isBn) explicit.second else explicit.first
    }

    val country = AppCountry.fromCode(provider.countryCode)
    val raw = (if (isBn) provider.parentBankBn else provider.parentBankEn).trim()
    if (raw.isBlank()) {
        return if (isBn) "স্বতন্ত্র" else "Independent"
    }

    // Strip any redundant country name so no individual row repeats the country label
    val countryNameEn = country.label(AppLanguage.EN).trim()
    val countryNameBn = country.label(AppLanguage.BN).trim()
    if (
        raw.equals(countryNameEn, ignoreCase = true) ||
        raw.equals(countryNameBn, ignoreCase = true) ||
        raw.equals(country.code, ignoreCase = true)
    ) {
        return if (isBn) "স্বতন্ত্র" else "Independent"
    }

    val stripped = raw
        .replace(Regex("""\b${Regex.escape(countryNameEn)}\b""", RegexOption.IGNORE_CASE), "")
        .replace(countryNameBn, "")
        .replace(Regex("""\s{2,}"""), " ")
        .trim(' ', '-', '•', '(', ')')

    return stripped.ifBlank { if (isBn) "স্বতন্ত্র" else "Independent" }
}

/**
 * Ensures every official MFS brand color remains vivid and highly legible on both dark and light cards.
 */
internal fun resolveLegibleMfsBrandInk(
    brandColor: Color,
    secondaryColor: Color,
    isDarkSurface: Boolean
): Color {
    val lum = brandColor.luminance()
    return if (isDarkSurface) {
        when {
            lum >= 0.22f -> brandColor
            // Near-black monochrome brands (Apple Pay, Revolut, CRED, Papara) -> crisp bright slate-white
            brandColor.red < 0.14f && brandColor.green < 0.16f && brandColor.blue < 0.22f -> Color(0xFFF1F5F9)
            secondaryColor.luminance() >= 0.26f && secondaryColor != brandColor ->
                lerp(brandColor, secondaryColor, 0.55f).let { mixed ->
                    if (mixed.luminance() < 0.24f) lerp(mixed, Color.White, 0.30f) else mixed
                }
            else -> lerp(brandColor, Color.White, 0.38f)
        }
    } else {
        when {
            // Very bright yellows/limes (KakaoPay, WavePay, Wise) -> rich readable brand shade on light card
            lum > 0.62f -> lerp(brandColor, Color(0xFF1F2937), 0.38f)
            else -> brandColor
        }
    }
}

private data class AuthenticMfsBrandSpec(
    val styledText: AnnotatedString,
    val fallbackColor: Color,
    val fontWeight: FontWeight = FontWeight.ExtraBold,
    val italic: Boolean = false,
    val letterSpacingSp: Float = -0.25f
)

private fun buildAuthenticMfsBrandSpec(
    provider: InternationalMfsProvider,
    language: AppLanguage,
    isDarkSurface: Boolean
): AuthenticMfsBrandSpec {
    val isBn = language.isBangla
    val id = provider.id.lowercase(Locale.ROOT)
    val baseInk = resolveLegibleMfsBrandInk(provider.brandColor, provider.secondaryColor, isDarkSurface)

    if (isBn) {
        // Keep Bangla brand name clean (strip redundant parenthetical English repetition for international entries)
        val cleanBn = provider.bn.replace(PARENTHETICAL_SUFFIX_REGEX, "").trim().ifBlank { provider.en }
        val ink = when (id) {
            "bd_bkash" -> if (isDarkSurface) Color(0xFFFF3D8B) else Color(0xFFE2136E)
            "bd_nagad" -> if (isDarkSurface) Color(0xFFFF6338) else Color(0xFFE6391A)
            "bd_rocket" -> if (isDarkSurface) Color(0xFFD06CE0) else Color(0xFF8C3494)
            "bd_upay" -> if (isDarkSurface) Color(0xFF4DA6FF) else Color(0xFF0052A5)
            "bd_tap" -> if (isDarkSurface) Color(0xFF28D69B) else Color(0xFF006A4E)
            "bd_ok_wallet" -> if (isDarkSurface) Color(0xFFFF5959) else Color(0xFFDC2626)
            "bd_mcash" -> if (isDarkSurface) Color(0xFF34D399) else Color(0xFF047857)
            "bd_surecash" -> if (isDarkSurface) Color(0xFF38BDF8) else Color(0xFF0284C7)
            "bd_mycash" -> if (isDarkSurface) Color(0xFF2DD4BF) else Color(0xFF0F766E)
            "bd_islamic_wallet" -> if (isDarkSurface) Color(0xFF4ADE80) else Color(0xFF166534)
            else -> baseInk
        }
        val italic = id == "bd_rocket" || id == "us_venmo" || id.endsWith("_paypal")
        return AuthenticMfsBrandSpec(
            styledText = AnnotatedString(cleanBn),
            fallbackColor = ink,
            fontWeight = FontWeight.ExtraBold,
            italic = italic,
            letterSpacingSp = -0.15f
        )
    }

    return when (id) {
        "bd_bkash" -> {
            val ink = if (isDarkSurface) Color(0xFFFF3D8B) else Color(0xFFE2136E)
            AuthenticMfsBrandSpec(
                styledText = buildAnnotatedString {
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.SemiBold)) { append("b") }
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.ExtraBold)) { append("Kash") }
                },
                fallbackColor = ink,
                letterSpacingSp = -0.45f
            )
        }

        "bd_nagad" -> {
            val ink = if (isDarkSurface) Color(0xFFFF6338) else Color(0xFFE6391A)
            AuthenticMfsBrandSpec(
                styledText = AnnotatedString("Nagad"),
                fallbackColor = ink,
                fontWeight = FontWeight.ExtraBold,
                letterSpacingSp = -0.35f
            )
        }

        "bd_rocket" -> {
            val ink = if (isDarkSurface) Color(0xFFD06CE0) else Color(0xFF8C3494)
            AuthenticMfsBrandSpec(
                styledText = AnnotatedString("Rocket"),
                fallbackColor = ink,
                fontWeight = FontWeight.Black,
                italic = true,
                letterSpacingSp = -0.25f
            )
        }

        "bd_upay" -> {
            val ink = if (isDarkSurface) Color(0xFF4DA6FF) else Color(0xFF0052A5)
            AuthenticMfsBrandSpec(
                styledText = AnnotatedString("upay"),
                fallbackColor = ink,
                fontWeight = FontWeight.ExtraBold,
                letterSpacingSp = -0.3f
            )
        }

        "bd_tap" -> {
            val ink = if (isDarkSurface) Color(0xFF28D69B) else Color(0xFF006A4E)
            AuthenticMfsBrandSpec(
                styledText = AnnotatedString("tap"),
                fallbackColor = ink,
                fontWeight = FontWeight.Black,
                letterSpacingSp = 0.25f
            )
        }

        "bd_ok_wallet" -> {
            val okRed = if (isDarkSurface) Color(0xFFFF5959) else Color(0xFFDC2626)
            val walletOrange = if (isDarkSurface) Color(0xFFFF964F) else Color(0xFFEA580C)
            AuthenticMfsBrandSpec(
                styledText = buildAnnotatedString {
                    withStyle(SpanStyle(color = okRed, fontWeight = FontWeight.Black)) { append("OK") }
                    withStyle(SpanStyle(color = walletOrange, fontWeight = FontWeight.Bold)) { append(" Wallet") }
                },
                fallbackColor = okRed,
                letterSpacingSp = -0.2f
            )
        }

        "bd_mcash" -> {
            val ink = if (isDarkSurface) Color(0xFF34D399) else Color(0xFF047857)
            AuthenticMfsBrandSpec(
                styledText = buildAnnotatedString {
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.SemiBold)) { append("m") }
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.ExtraBold)) { append("Cash") }
                },
                fallbackColor = ink,
                letterSpacingSp = -0.35f
            )
        }

        "bd_surecash" -> {
            val ink = if (isDarkSurface) Color(0xFF38BDF8) else Color(0xFF0284C7)
            AuthenticMfsBrandSpec(
                styledText = buildAnnotatedString {
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Bold)) { append("Sure") }
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.ExtraBold)) { append("Cash") }
                },
                fallbackColor = ink,
                letterSpacingSp = -0.3f
            )
        }

        "bd_mycash" -> {
            val ink = if (isDarkSurface) Color(0xFF2DD4BF) else Color(0xFF0F766E)
            AuthenticMfsBrandSpec(
                styledText = buildAnnotatedString {
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Bold)) { append("My") }
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.ExtraBold)) { append("Cash") }
                },
                fallbackColor = ink,
                letterSpacingSp = -0.3f
            )
        }

        "bd_islamic_wallet" -> {
            val ink = if (isDarkSurface) Color(0xFF4ADE80) else Color(0xFF166534)
            AuthenticMfsBrandSpec(
                styledText = AnnotatedString("Islamic Wallet"),
                fallbackColor = ink,
                fontWeight = FontWeight.ExtraBold,
                letterSpacingSp = -0.25f
            )
        }

        "in_paytm" -> {
            val payBlue = if (isDarkSurface) Color(0xFF60A5FA) else Color(0xFF002E6E)
            val tmCyan = Color(0xFF00BAF2)
            AuthenticMfsBrandSpec(
                styledText = buildAnnotatedString {
                    withStyle(SpanStyle(color = payBlue, fontWeight = FontWeight.ExtraBold)) { append("Pay") }
                    withStyle(SpanStyle(color = tmCyan, fontWeight = FontWeight.ExtraBold)) { append("tm") }
                },
                fallbackColor = payBlue,
                letterSpacingSp = -0.3f
            )
        }

        "in_phonepe" -> {
            val ink = if (isDarkSurface) Color(0xFFB78BFF) else Color(0xFF5F259F)
            AuthenticMfsBrandSpec(
                styledText = AnnotatedString("PhonePe"),
                fallbackColor = ink,
                fontWeight = FontWeight.ExtraBold,
                letterSpacingSp = -0.3f
            )
        }

        "kw_knet" -> {
            val ink = if (isDarkSurface) Color(0xFF38BDF8) else Color(0xFF004B8D)
            AuthenticMfsBrandSpec(
                styledText = AnnotatedString("KNET"),
                fallbackColor = ink,
                fontWeight = FontWeight.Black,
                letterSpacingSp = 0.6f
            )
        }

        "us_venmo" -> {
            val ink = if (isDarkSurface) Color(0xFF38BDF8) else Color(0xFF008CFF)
            AuthenticMfsBrandSpec(
                styledText = AnnotatedString("venmo"),
                fallbackColor = ink,
                fontWeight = FontWeight.ExtraBold,
                italic = true,
                letterSpacingSp = -0.35f
            )
        }

        else -> {
            val lowerEn = provider.en.lowercase(Locale.ROOT)
            when {
                lowerEn.startsWith("paypal") -> {
                    val payBlue = if (isDarkSurface) Color(0xFF60A5FA) else Color(0xFF003087)
                    val palSky = if (isDarkSurface) Color(0xFF38BDF8) else Color(0xFF0079C1)
                    val suffix = provider.en.substringAfter("PayPal", "")
                    AuthenticMfsBrandSpec(
                        styledText = buildAnnotatedString {
                            withStyle(SpanStyle(color = payBlue, fontWeight = FontWeight.Black)) { append("Pay") }
                            withStyle(SpanStyle(color = palSky, fontWeight = FontWeight.Black)) { append("Pal") }
                            if (suffix.isNotEmpty()) {
                                withStyle(SpanStyle(color = palSky, fontWeight = FontWeight.Bold)) { append(suffix) }
                            }
                        },
                        fallbackColor = payBlue,
                        italic = true,
                        letterSpacingSp = -0.3f
                    )
                }

                lowerEn.contains("stc pay") -> {
                    val stcInk = if (isDarkSurface) Color(0xFFC084FC) else Color(0xFF4F008C)
                    val accentInk = Color(0xFFFF375E)
                    val suffix = provider.en.substringAfter("stc pay", "")
                    AuthenticMfsBrandSpec(
                        styledText = buildAnnotatedString {
                            withStyle(SpanStyle(color = stcInk, fontWeight = FontWeight.Black)) { append("stc ") }
                            withStyle(SpanStyle(color = accentInk, fontWeight = FontWeight.ExtraBold)) { append("pay") }
                            if (suffix.isNotEmpty()) {
                                withStyle(SpanStyle(color = stcInk, fontWeight = FontWeight.Bold)) { append(suffix) }
                            }
                        },
                        fallbackColor = stcInk,
                        letterSpacingSp = -0.25f
                    )
                }

                else -> AuthenticMfsBrandSpec(
                    styledText = AnnotatedString(provider.en),
                    fallbackColor = baseInk,
                    fontWeight = FontWeight.ExtraBold,
                    italic = false,
                    letterSpacingSp = -0.25f
                )
            }
        }
    }
}

/**
 * Renders an MFS provider's authentic brand wordmark on the left side of wizard selector & picker rows
 * using its official brand color, distinct typography structure, and bold eye-catching scale.
 */
@Composable
internal fun MfsAuthenticBrandNameText(
    provider: InternationalMfsProvider,
    language: AppLanguage,
    isDarkSurface: Boolean,
    modifier: Modifier = Modifier
) {
    val spec = remember(provider.id, provider.en, provider.bn, language, isDarkSurface) {
        buildAuthenticMfsBrandSpec(provider, language, isDarkSurface)
    }
    var fittedSp by remember(spec.styledText.text) { mutableStateOf(17.5f) }

    Text(
        text = spec.styledText,
        style = MaterialTheme.typography.titleMedium.copy(
            fontSize = fittedSp.sp,
            lineHeight = (fittedSp + 3.5f).sp,
            fontWeight = spec.fontWeight,
            fontStyle = if (spec.italic) FontStyle.Italic else FontStyle.Normal,
            letterSpacing = spec.letterSpacingSp.sp,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        ),
        color = spec.fallbackColor,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layoutResult ->
            if (layoutResult.didOverflowWidth && fittedSp > 13.5f) {
                fittedSp = (fittedSp * 0.90f).coerceAtLeast(13.5f)
            }
        },
        modifier = modifier
    )
}

/**
 * Shared two-column row layout for both the selected MFS provider card and every MFS picker list item:
 * - Left column (58%): Bold authentic brand typography (no logo, no country flag)
 * - Right column (42%, left-aligned along a uniform vertical line shifted slightly right of center):
 *   Bank / company / status label extending naturally toward the right without clipping or overlap
 * - Fixed trailing slot (22.dp): Checkmark (when selected) or chevron, guaranteeing identical vertical
 *   alignment across every row regardless of selection state.
 */
@Composable
internal fun MfsTwoColumnRowContent(
    leftBrandContent: @Composable () -> Unit,
    rightOrgLabel: String,
    rightOrgTag: String,
    trailingContent: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val crystal = LocalCrystalColors.current
    var fittedRightSp by remember(rightOrgLabel) { mutableStateOf(13f) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 13.dp, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.weight(0.58f),
            contentAlignment = Alignment.CenterStart
        ) {
            leftBrandContent()
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            modifier = Modifier.weight(0.42f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (rightOrgLabel.isNotBlank()) {
                Text(
                    text = rightOrgLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = fittedRightSp.sp,
                        lineHeight = (fittedRightSp + 3f).sp,
                        fontWeight = FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = crystal.mutedText,
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { result ->
                        if (result.didOverflowWidth && fittedRightSp > 10.5f) {
                            fittedRightSp = (fittedRightSp * 0.91f).coerceAtLeast(10.5f)
                        }
                    },
                    modifier = Modifier.testTag(rightOrgTag)
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        Box(
            modifier = Modifier.width(22.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            trailingContent()
        }
    }
}
