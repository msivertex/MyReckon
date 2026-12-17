package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.model.AccountType
import com.example.localization.AppLanguage
import java.util.Locale

/** Classic authentic VISA brand navy-blue used automatically on light/white/bright card surfaces. */
val VisaBrandBlue = Color(0xFF1A1F71)

// Official Bangladesh MFS brand inks for crisp contrast inside light/white brand pills
private val BkashInk = Color(0xFFE2136E)
private val NagadInk = Color(0xFFDC2626)
private val RocketInk = Color(0xFF8C3494)
private val TapInk = Color(0xFF006A4E)
private val UpayInk = Color(0xFF004A99)
private val McashInk = Color(0xFF047857)
private val CellFinBlueInk = Color(0xFF0F3D91)
private val CellFinGreenInk = Color(0xFF047857)
private val UcashInk = Color(0xFFC8102E)
private val IslamicWalletInk = Color(0xFF166534)
private val OkWalletInk = Color(0xFFDC2626)
private val SureCashInk = Color(0xFF0284C7)
private val MyCashInk = Color(0xFF0F766E)

/**
 * Automatically selects crisp White (#FFFFFF) on dark, rich, or medium-dark card backgrounds
 * and classic VISA Blue (#1A1F71) on light, white, or bright card backgrounds by inspecting
 * the card's resolved surface luminance.
 */
fun resolveVisaLogoTint(
    account: AccountEntity,
    isLightSurface: Boolean
): Color {
    if (isLightSurface) return VisaBrandBlue
    val gradient = resolveAccountCardGradient(account)
    if (gradient.isEmpty()) return Color.White
    val topLum = gradient.first().luminance()
    val midLum = gradient.getOrElse(1) { gradient.first() }.luminance()
    val surfaceLum = (topLum + midLum) * 0.5f
    return if (surfaceLum >= 0.46f) VisaBrandBlue else Color.White
}

private data class RegionalMfsVisualSpec(
    val id: String,
    val keywords: List<String>,
    val wordmark: String,
    val badgeMonogram: String,
    val primaryColor: Color,
    val accentColor: Color,
    val textOnBadge: Color = Color.White,
    val italicWordmark: Boolean = false
)

private val regionalMfsCatalog: List<RegionalMfsVisualSpec> = listOf(
    // India & South Asia
    RegionalMfsVisualSpec("paytm", listOf("paytm", "পেটিএম"), "Paytm", "Pt", Color(0xFF002E6E), Color(0xFF00BAF2)),
    RegionalMfsVisualSpec("phonepe", listOf("phonepe", "phone pe", "ফোনপে"), "PhonePe", "Pe", Color(0xFF5F259F), Color(0xFF7C3AED)),
    RegionalMfsVisualSpec("amazonpay", listOf("amazon pay", "amazonpay", "অ্যামাজন পে"), "Amazon Pay", "a", Color(0xFF1F2937), Color(0xFFF59E0B)),
    RegionalMfsVisualSpec("mobikwik", listOf("mobikwik", "মোবিকুইক"), "MobiKwik", "M", Color(0xFF0284C7), Color(0xFF0EA5E9)),
    RegionalMfsVisualSpec("jazzcash", listOf("jazzcash", "jazz cash", "জ্যাজক্যাশ"), "JazzCash", "JC", Color(0xFFB91C1C), Color(0xFFF59E0B)),
    RegionalMfsVisualSpec("easypaisa", listOf("easypaisa", "easy paisa", "ইজিপয়সা"), "easypaisa", "ep", Color(0xFF15803D), Color(0xFF22C55E)),
    RegionalMfsVisualSpec("sadapay", listOf("sadapay", "সাদাপে"), "SadaPay", "S", Color(0xFF0F766E), Color(0xFFFB7185)),
    RegionalMfsVisualSpec("nayapay", listOf("nayapay", "নয়াপে"), "NayaPay", "N", Color(0xFFEA580C), Color(0xFFFB923C)),
    RegionalMfsVisualSpec("raast", listOf("raast", "রাস্ত"), "Raast", "R", Color(0xFF047857), Color(0xFF10B981)),
    RegionalMfsVisualSpec("esewa", listOf("esewa", "e-sewa", "ই-সেবা"), "eSewa", "eS", Color(0xFF16A34A), Color(0xFF4ADE80)),
    RegionalMfsVisualSpec("khalti", listOf("khalti", "খালতি"), "Khalti", "K", Color(0xFF5B21B6), Color(0xFF8B5CF6)),
    RegionalMfsVisualSpec("imepay", listOf("ime pay", "imepay", "আইএমই পে"), "IME Pay", "IM", Color(0xFFDC2626), Color(0xFFEF4444)),
    RegionalMfsVisualSpec("frimi", listOf("frimi", "ফ্রিমি"), "FriMi", "FM", Color(0xFF009688), Color(0xFF26A69A)),
    RegionalMfsVisualSpec("ezcash", listOf("ez cash", "ezcash", "ই-জেড ক্যাশ"), "eZ Cash", "eZ", Color(0xFFDC2626), Color(0xFFF97316)),

    // Kuwait, Saudi Arabia, UAE, Qatar, Oman, Bahrain (GCC)
    RegionalMfsVisualSpec("urpay", listOf("urpay", "ইউআরপে"), "urpay", "ur", Color(0xFF0052A5), Color(0xFF0EA5E9)),
    RegionalMfsVisualSpec("madapay", listOf("mada pay", "madapay", "mada", "মাদা"), "mada Pay", "m", Color(0xFF006C35), Color(0xFF16A34A)),
    RegionalMfsVisualSpec("mobilypay", listOf("mobily pay", "mobilypay", "মোবাইলি পে"), "Mobily Pay", "M", Color(0xFF0284C7), Color(0xFF38BDF8)),
    RegionalMfsVisualSpec("weyay", listOf("weyay", "উইয়ে"), "Weyay", "W", Color(0xFF0F766E), Color(0xFF14B8A6)),
    RegionalMfsVisualSpec("myfatoorah", listOf("myfatoorah", "মাইফাতুরা"), "MyFatoorah", "MF", Color(0xFF0369A1), Color(0xFF38BDF8)),
    RegionalMfsVisualSpec("eand_money", listOf("e& money", "etisalat", "ই অ্যান্ড মানি"), "e& money", "e&", Color(0xFFE11D48), Color(0xFFFB7185)),
    RegionalMfsVisualSpec("payit", listOf("payit", "পে-ইট"), "Payit", "Pi", Color(0xFF00205B), Color(0xFF0284C7)),
    RegionalMfsVisualSpec("careem", listOf("careem pay", "careem", "করিম পে"), "Careem Pay", "C", Color(0xFF15803D), Color(0xFF4ADE80)),
    RegionalMfsVisualSpec("ooredoo", listOf("ooredoo", "উরিদু"), "Ooredoo", "O", Color(0xFFDC2626), Color(0xFFEF4444)),
    RegionalMfsVisualSpec("benefitpay", listOf("benefitpay", "benefit pay", "বেনিফিটপে"), "BenefitPay", "BP", Color(0xFFDC2626), Color(0xFFEF4444)),
    RegionalMfsVisualSpec("qpay", listOf("qpay", "কিউপে"), "QPay", "Q", Color(0xFF6B1D4A), Color(0xFF9D174D)),
    RegionalMfsVisualSpec("thawani", listOf("thawani", "থাওয়ানি"), "Thawani", "T", Color(0xFF0284C7), Color(0xFF38BDF8)),

    // Southeast & East Asia
    RegionalMfsVisualSpec("tng", listOf("touch 'n go", "touch n go", "tng", "টাচ এন গো"), "TNG eWallet", "TnG", Color(0xFF005EB8), Color(0xFFFACC15)),
    RegionalMfsVisualSpec("grabpay", listOf("grabpay", "grab pay", "গ্র্যাবপে"), "GrabPay", "G", Color(0xFF00B14F), Color(0xFF22C55E)),
    RegionalMfsVisualSpec("duitnow", listOf("duitnow", "ডুইটনাউ"), "DuitNow", "DN", Color(0xFFDB2777), Color(0xFFF472B6)),
    RegionalMfsVisualSpec("paynow", listOf("paynow", "পেনাউ"), "PayNow", "PN", Color(0xFF7C3AED), Color(0xFFA855F7)),
    RegionalMfsVisualSpec("gcash", listOf("gcash", "জিক্যাশ"), "GCash", "G", Color(0xFF007DFE), Color(0xFF2563EB)),
    RegionalMfsVisualSpec("shopeepay", listOf("shopeepay", "shopee pay", "শপিপে"), "ShopeePay", "S", Color(0xFFEA580C), Color(0xFFFB923C)),
    RegionalMfsVisualSpec("gopay", listOf("gopay", "গোপে"), "GoPay", "Go", Color(0xFF0284C7), Color(0xFF22C55E)),
    RegionalMfsVisualSpec("ovo", listOf("ovo", "ওভো"), "OVO", "O", Color(0xFF5B21B6), Color(0xFF8B5CF6)),
    RegionalMfsVisualSpec("dana", listOf("dana", "দানা"), "DANA", "D", Color(0xFF0284C7), Color(0xFF38BDF8)),
    RegionalMfsVisualSpec("momo", listOf("momo", "মোমো"), "MoMo", "M", Color(0xFFBE185D), Color(0xFFEC4899)),
    RegionalMfsVisualSpec("truemoney", listOf("truemoney", "true money", "ট্রুমানি"), "TrueMoney", "TM", Color(0xFFEA580C), Color(0xFFEF4444)),
    RegionalMfsVisualSpec("alipay", listOf("alipay", "আলিপে"), "Alipay", "支", Color(0xFF0284C7), Color(0xFF38BDF8)),
    RegionalMfsVisualSpec("wechatpay", listOf("wechat", "উইচ্যাট"), "WeChat Pay", "W", Color(0xFF16A34A), Color(0xFF22C55E)),
    RegionalMfsVisualSpec("paypay", listOf("paypay", "পে-পে"), "PayPay", "P", Color(0xFFDC2626), Color(0xFFEF4444)),
    RegionalMfsVisualSpec("kakaopay", listOf("kakaopay", "kakao pay", "কাকাও পে"), "KakaoPay", "K", Color(0xFFFACC15), Color(0xFFEAB308), Color(0xFF111827)),

    // Americas, Europe & Africa
    RegionalMfsVisualSpec("applepay", listOf("apple pay", "apple cash", "অ্যাপল পে", "অ্যাপল ক্যাশ"), "Apple Pay", "AP", Color(0xFF111827), Color(0xFF374151)),
    RegionalMfsVisualSpec("cashapp", listOf("cash app", "cashapp", "ক্যাশ অ্যাপ"), "Cash App", "$", Color(0xFF00D632), Color(0xFF16A34A)),
    RegionalMfsVisualSpec("zelle", listOf("zelle", "জেল"), "Zelle", "Z", Color(0xFF6D28D9), Color(0xFF8B5CF6)),
    RegionalMfsVisualSpec("venmo", listOf("venmo", "ভেনমো"), "Venmo", "V", Color(0xFF008CFF), Color(0xFF38BDF8), italicWordmark = true),
    RegionalMfsVisualSpec("wise", listOf("wise", "ওয়াইজ"), "Wise", "W", Color(0xFF9FE870), Color(0xFF16A34A), Color(0xFF163300)),
    RegionalMfsVisualSpec("revolut", listOf("revolut", "রেভোলুট"), "Revolut", "R", Color(0xFF111827), Color(0xFF334155)),
    RegionalMfsVisualSpec("mpesa", listOf("m-pesa", "mpesa", "এম-পেসা"), "M-Pesa", "M", Color(0xFF16A34A), Color(0xFFDC2626)),
    RegionalMfsVisualSpec("pix", listOf("pix", "পিক্স"), "Pix", "P", Color(0xFF0F766E), Color(0xFF14B8A6))
)

/**
 * Resolves a dedicated vector drawable emblem ID for any known Bangladesh or international MFS provider.
 */
@DrawableRes
fun resolveMfsVectorDrawableRes(rawProviderText: String): Int? {
    val raw = rawProviderText.lowercase(Locale.ROOT)
    return when {
        raw.contains("bkash") || raw.contains("বিকাশ") -> R.drawable.ic_mfs_bkash
        raw.contains("nagad") || raw.contains("নগদ") -> R.drawable.ic_mfs_nagad
        raw.contains("rocket") || raw.contains("রকেট") -> R.drawable.ic_mfs_rocket
        raw.contains("ucash") || raw.contains("u-cash") || raw.contains("ইউক্যাশ") -> R.drawable.ic_mfs_ucash
        raw.contains("cellfin") || raw.contains("সেলফিন") -> R.drawable.ic_mfs_cellfin
        raw.contains("mcash") || raw.contains("m-cash") || raw.contains("এমক্যাশ") -> R.drawable.ic_mfs_mcash
        raw.contains("islamic wallet") || raw.contains("ইসলামিক ওয়ালেট") ||
            raw.contains("islami bank") || raw.contains("ইসলামী ব্যাংক") -> R.drawable.ic_mfs_islamic_wallet
        raw.contains("upay") || raw.contains("উপায়") || raw.contains("উপায়") -> R.drawable.ic_mfs_upay
        raw.contains("tap") || raw.contains("ট্যাপ") || raw.contains("trust axiata") -> R.drawable.ic_mfs_tap
        raw.contains("ok wallet") || raw.contains("okwallet") || raw.contains("ওকে ওয়ালেট") -> R.drawable.ic_mfs_okwallet
        raw.contains("surecash") || raw.contains("sure cash") || raw.contains("শিওরক্যাশ") -> R.drawable.ic_mfs_surecash
        raw.contains("mycash") || raw.contains("my cash") || raw.contains("মাইক্যাশ") -> R.drawable.ic_mfs_mycash
        raw.contains("stc pay") || raw.contains("stcpay") || raw.contains("এসটিসি পে") -> R.drawable.ic_mfs_stcpay
        raw.contains("wamd") || raw.contains("ওয়ামদ") -> R.drawable.ic_mfs_wamd
        raw.contains("google pay") || raw.contains("gpay") || raw.contains("গুগল পে") -> R.drawable.ic_mfs_gpay
        raw.contains("paypal") || raw.contains("পেপাল") -> R.drawable.ic_mfs_paypal
        raw.contains("bhim") || raw.contains("ভিম") -> R.drawable.ic_mfs_upi
        else -> null
    }
}

/**
 * High-contrast, authentic MFS / mobile wallet emblem badge used across MFS selectors,
 * searchable wallet pickers, and provider directories so every provider displays its real
 * vector emblem instead of a generic wallet or 1-letter circle placeholder.
 */
@Composable
fun MfsProviderEmblemBadge(
    providerName: String,
    brandColor: Color,
    modifier: Modifier = Modifier,
    secondaryColor: Color = brandColor,
    size: Dp = 36.dp,
    shape: Shape = RoundedCornerShape(11.dp)
) {
    val raw = providerName.lowercase(Locale.ROOT)
    val dedicatedDrawable = resolveMfsVectorDrawableRes(raw)
    if (dedicatedDrawable != null) {
        Surface(
            color = Color.White,
            shape = shape,
            border = BorderStroke(1.dp, brandColor.copy(alpha = 0.28f)),
            modifier = modifier
                .size(size)
                .testTag("mfs_selector_emblem_${providerName.trim().lowercase(Locale.ROOT).take(16)}")
        ) {
            Box(
                modifier = Modifier.padding(if (size >= 36.dp) 5.dp else 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = dedicatedDrawable),
                    contentDescription = providerName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(size - if (size >= 36.dp) 10.dp else 8.dp)
                )
            }
        }
        return
    }

    val matchedRegional = regionalMfsCatalog.firstOrNull { spec ->
        spec.keywords.any { raw.contains(it) }
    }
    if (matchedRegional != null) {
        val badgeFontSp = with(LocalDensity.current) {
            val scale = size.value / 36f
            (if (matchedRegional.badgeMonogram.length >= 3) 9.5f else if (matchedRegional.badgeMonogram.length == 2) 11.5f else 14f)
                .let { (it * scale).dp.toSp() }
        }
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Brush.linearGradient(listOf(matchedRegional.primaryColor, matchedRegional.accentColor)))
                .border(1.2.dp, Color.White.copy(alpha = 0.85f), shape)
                .testTag("mfs_selector_emblem_${matchedRegional.id}"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = matchedRegional.badgeMonogram,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = badgeFontSp,
                    lineHeight = badgeFontSp,
                    letterSpacing = (-0.3).sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = matchedRegional.textOnBadge,
                maxLines = 1,
                softWrap = false
            )
        }
        return
    }

    if (raw.contains("upi") || raw.contains("ইউপিআই")) {
        Surface(
            color = Color.White,
            shape = shape,
            border = BorderStroke(1.dp, brandColor.copy(alpha = 0.28f)),
            modifier = modifier.size(size)
        ) {
            Box(
                modifier = Modifier.padding(5.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_mfs_upi),
                    contentDescription = providerName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(size - 10.dp)
                )
            }
        }
        return
    }

    // Fallback for custom user-entered wallet names
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(listOf(brandColor, secondaryColor)))
            .border(1.1.dp, Color.White.copy(alpha = 0.72f), shape),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_mfs_wallet_generic),
            contentDescription = providerName,
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(Color.White),
            modifier = Modifier.size(size * 0.56f)
        )
    }
}

/**
 * Authentic, crisp, contrast-aware brand or payment network logo rendered in the bottom-right
 * corner of Bank/Debit/Credit cards (VISA, Mastercard, AMEX, KNET, UnionPay) and MFS / mobile
 * wallet cards (bKash, Nagad, Rocket, Tap, Upay, mCash, CellFin, uCash, Islamic Wallet,
 * OK Wallet, SureCash, MyCash, and regional international wallets).
 */
@Composable
fun CardBrandOrNetworkLogo(
    account: AccountEntity,
    isLightSurface: Boolean,
    modifier: Modifier = Modifier,
    language: AppLanguage = AppLanguage.EN
) {
    val primaryFg = if (isLightSurface) Color(0xFF0F172A) else Color.White

    if (account.type.isWallet) {
        MfsBrandLogo(
            account = account,
            isLightSurface = isLightSurface,
            primaryFg = primaryFg,
            language = language,
            modifier = modifier
        )
        return
    }

    // Bank / Debit / Credit payment network logos
    val net = "${account.cardNetwork} ${account.name} ${account.bankOrProvider}".lowercase(Locale.ROOT)
    val explicitNetwork = account.cardNetwork.trim().lowercase(Locale.ROOT)
    when {
        net.contains("master") -> {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.5.dp),
                modifier = modifier.testTag("card_network_logo_mastercard")
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_card_network_mastercard),
                    contentDescription = "Mastercard",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(width = 40.dp, height = 26.dp)
                )
                Text(
                    text = "Mastercard",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 7.8.sp,
                        lineHeight = 9.2.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.12.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = primaryFg.copy(alpha = 0.94f),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        net.contains("amex") || net.contains("american express") -> {
            Image(
                painter = painterResource(id = R.drawable.ic_card_network_amex),
                contentDescription = "American Express",
                contentScale = ContentScale.Fit,
                modifier = modifier
                    .size(width = 38.dp, height = 35.dp)
                    .testTag("card_network_logo_amex")
            )
        }

        net.contains("visa") -> {
            val visaTint = resolveVisaLogoTint(account = account, isLightSurface = isLightSurface)
            Image(
                painter = painterResource(id = R.drawable.ic_card_network_visa),
                contentDescription = "VISA",
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(visaTint),
                modifier = modifier
                    .size(width = 60.dp, height = 19.2.dp)
                    .testTag("card_network_logo_visa")
            )
        }

        net.contains("knet") -> {
            KnetLogoBadge(modifier = modifier.testTag("card_network_logo_knet"))
        }

        net.contains("unionpay") -> {
            Surface(
                color = Color(0xFF007B84),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.85f)),
                modifier = modifier.testTag("card_network_logo_unionpay")
            ) {
                Text(
                    text = "UnionPay",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }

        // If user created an Islami Bank CellFin / mCash / uCash digital wallet under Bank with no card network
        explicitNetwork.isBlank() && (
            net.contains("cellfin") || net.contains("সেলফিন") ||
                net.contains("mcash") || net.contains("এমক্যাশ") ||
                net.contains("ucash") || net.contains("ইউক্যাশ")
            ) -> {
            MfsBrandLogo(
                account = account,
                isLightSurface = isLightSurface,
                primaryFg = primaryFg,
                language = language,
                modifier = modifier
            )
        }

        else -> {
            // Contrast-aware VISA vector default on Credit Cards or clean DEBIT emblem when unspecified
            if (account.type == AccountType.CREDIT_CARD) {
                val visaTint = resolveVisaLogoTint(account = account, isLightSurface = isLightSurface)
                Image(
                    painter = painterResource(id = R.drawable.ic_card_network_visa),
                    contentDescription = "VISA",
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(visaTint),
                    modifier = modifier
                        .size(width = 60.dp, height = 19.2.dp)
                        .testTag("card_network_logo_visa")
                )
            } else {
                Surface(
                    color = if (isLightSurface) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(7.dp),
                    border = BorderStroke(
                        0.8.dp,
                        if (isLightSurface) Color.Black.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = modifier.testTag("card_network_logo_debit")
                ) {
                    Text(
                        text = if (account.type == AccountType.PREPAID_CARD) "PREPAID" else "DEBIT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                            fontSize = 10.sp
                        ),
                        color = primaryFg.copy(alpha = 0.92f),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MfsBrandLogo(
    account: AccountEntity,
    isLightSurface: Boolean,
    primaryFg: Color,
    @Suppress("UNUSED_PARAMETER") language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val raw = "${account.bankOrProvider} ${account.name}".lowercase(Locale.ROOT)
    when {
        // --- Bangladesh MFS & Islami Bank Mobile Wallets (Clean direct English brand typography only) ---
        raw.contains("bkash") || raw.contains("বিকাশ") -> {
            val ink = if (isLightSurface) BkashInk else Color.White
            val styled = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = ink)) {
                    append("b")
                }
                withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = ink)) {
                    append("Kash")
                }
            }
            MfsDirectWordmark(
                text = styled,
                baseColor = ink,
                isLightSurface = isLightSurface,
                fontSizeSp = 19.5f,
                letterSpacingSp = -0.5f,
                modifier = modifier.testTag("card_brand_logo_bkash")
            )
        }

        raw.contains("nagad") || raw.contains("নগদ") -> {
            val ink = if (isLightSurface) NagadInk else Color.White
            MfsDirectWordmark(
                text = AnnotatedString("Nagad"),
                baseColor = ink,
                isLightSurface = isLightSurface,
                fontSizeSp = 19.0f,
                fontWeight = FontWeight.ExtraBold,
                letterSpacingSp = -0.35f,
                modifier = modifier.testTag("card_brand_logo_nagad")
            )
        }

        raw.contains("rocket") || raw.contains("রকেট") -> {
            val ink = if (isLightSurface) RocketInk else Color.White
            MfsDirectWordmark(
                text = AnnotatedString("Rocket"),
                baseColor = ink,
                isLightSurface = isLightSurface,
                fontSizeSp = 19.0f,
                fontWeight = FontWeight.Black,
                letterSpacingSp = -0.2f,
                italic = true,
                modifier = modifier.testTag("card_brand_logo_rocket")
            )
        }

        raw.contains("tap") || raw.contains("ট্যাপ") || raw.contains("trust axiata") -> {
            val isKuwaitTap = raw.contains("tap payments") || raw.contains("ট্যাপ পেমেন্টস")
            val ink = if (isLightSurface) TapInk else Color.White
            MfsDirectWordmark(
                text = AnnotatedString(if (isKuwaitTap) "Tap" else "tap"),
                baseColor = ink,
                isLightSurface = isLightSurface,
                fontSizeSp = 20.0f,
                fontWeight = FontWeight.Black,
                letterSpacingSp = 0.25f,
                modifier = modifier.testTag("card_brand_logo_tap")
            )
        }

        raw.contains("upay") || raw.contains("উপায়") || raw.contains("উপায়") -> {
            val ink = if (isLightSurface) UpayInk else Color.White
            MfsDirectWordmark(
                text = AnnotatedString("upay"),
                baseColor = ink,
                isLightSurface = isLightSurface,
                fontSizeSp = 19.5f,
                fontWeight = FontWeight.ExtraBold,
                letterSpacingSp = -0.25f,
                modifier = modifier.testTag("card_brand_logo_upay")
            )
        }

        raw.contains("mcash") || raw.contains("m-cash") || raw.contains("এমক্যাশ") -> {
            val ink = if (isLightSurface) McashInk else Color.White
            val styled = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = ink)) {
                    append("m")
                }
                withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = ink)) {
                    append("Cash")
                }
            }
            MfsDirectWordmark(
                text = styled,
                baseColor = ink,
                isLightSurface = isLightSurface,
                fontSizeSp = 19.0f,
                letterSpacingSp = -0.4f,
                modifier = modifier.testTag("card_brand_logo_mcash")
            )
        }

        raw.contains("cellfin") || raw.contains("সেলফিন") -> {
            val cellColor = if (isLightSurface) CellFinBlueInk else Color.White
            val finColor = if (isLightSurface) CellFinGreenInk else Color.White.copy(alpha = 0.92f)
            val styled = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = cellColor)) {
                    append("Cell")
                }
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = finColor)) {
                    append("Fin")
                }
            }
            MfsDirectWordmark(
                text = styled,
                baseColor = cellColor,
                isLightSurface = isLightSurface,
                fontSizeSp = 18.8f,
                letterSpacingSp = -0.3f,
                modifier = modifier.testTag("card_brand_logo_cellfin")
            )
        }

        raw.contains("ucash") || raw.contains("u-cash") || raw.contains("ইউক্যাশ") -> {
            val ink = if (isLightSurface) UcashInk else Color.White
            val styled = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = ink)) {
                    append("u")
                }
                withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = ink)) {
                    append("Cash")
                }
            }
            MfsDirectWordmark(
                text = styled,
                baseColor = ink,
                isLightSurface = isLightSurface,
                fontSizeSp = 19.0f,
                letterSpacingSp = -0.35f,
                modifier = modifier.testTag("card_brand_logo_ucash")
            )
        }

        raw.contains("islamic wallet") || raw.contains("ইসলামিক ওয়ালেট") ||
            raw.contains("islami bank") || raw.contains("ইসলামী ব্যাংক") -> {
            val ink = if (isLightSurface) IslamicWalletInk else Color.White
            MfsDirectWordmark(
                text = AnnotatedString(
                    if (raw.contains("islami bank") && !raw.contains("wallet")) "IslamiPay" else "Islamic Wallet"
                ),
                baseColor = ink,
                isLightSurface = isLightSurface,
                fontSizeSp = 15.5f,
                fontWeight = FontWeight.ExtraBold,
                letterSpacingSp = -0.25f,
                modifier = modifier.testTag("card_brand_logo_islamic_wallet")
            )
        }

        raw.contains("ok wallet") || raw.contains("okwallet") || raw.contains("ওকে ওয়ালেট") -> {
            val ink = if (isLightSurface) OkWalletInk else Color.White
            val styled = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Black, color = ink)) {
                    append("OK")
                }
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = ink.copy(alpha = 0.94f))) {
                    append(" Wallet")
                }
            }
            MfsDirectWordmark(
                text = styled,
                baseColor = ink,
                isLightSurface = isLightSurface,
                fontSizeSp = 16.8f,
                letterSpacingSp = -0.2f,
                modifier = modifier.testTag("card_brand_logo_okwallet")
            )
        }

        raw.contains("surecash") || raw.contains("sure cash") || raw.contains("শিওরক্যাশ") -> {
            val ink = if (isLightSurface) SureCashInk else Color.White
            val styled = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = ink)) {
                    append("Sure")
                }
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = ink.copy(alpha = 0.94f))) {
                    append("Cash")
                }
            }
            MfsDirectWordmark(
                text = styled,
                baseColor = ink,
                isLightSurface = isLightSurface,
                fontSizeSp = 17.5f,
                letterSpacingSp = -0.25f,
                modifier = modifier.testTag("card_brand_logo_surecash")
            )
        }

        raw.contains("mycash") || raw.contains("my cash") || raw.contains("মাইক্যাশ") -> {
            val ink = if (isLightSurface) MyCashInk else Color.White
            val styled = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = ink)) {
                    append("My")
                }
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = ink.copy(alpha = 0.94f))) {
                    append("Cash")
                }
            }
            MfsDirectWordmark(
                text = styled,
                baseColor = ink,
                isLightSurface = isLightSurface,
                fontSizeSp = 18.0f,
                letterSpacingSp = -0.25f,
                modifier = modifier.testTag("card_brand_logo_mycash")
            )
        }

        // --- GCC & International Mobile Wallets (Clean direct English brand typography only) ---
        raw.contains("stc pay") || raw.contains("stcpay") || raw.contains("এসটিসি পে") -> {
            val ink = if (isLightSurface) Color(0xFF4F008C) else Color.White
            MfsDirectWordmark(
                text = AnnotatedString("stc pay"),
                baseColor = ink,
                isLightSurface = isLightSurface,
                fontSizeSp = 18.0f,
                fontWeight = FontWeight.ExtraBold,
                letterSpacingSp = -0.2f,
                modifier = modifier.testTag("card_brand_logo_stcpay")
            )
        }

        raw.contains("wamd") || raw.contains("ওয়ামদ") -> {
            val ink = if (isLightSurface) Color(0xFF4F46E5) else Color.White
            MfsDirectWordmark(
                text = AnnotatedString("WAMD"),
                baseColor = ink,
                isLightSurface = isLightSurface,
                fontSizeSp = 17.5f,
                fontWeight = FontWeight.Black,
                letterSpacingSp = 0.5f,
                modifier = modifier.testTag("card_brand_logo_wamd")
            )
        }

        raw.contains("knet") || raw.contains("কেনেট") -> {
            val ink = if (isLightSurface) Color(0xFF005DAA) else Color.White
            MfsDirectWordmark(
                text = AnnotatedString("KNET"),
                baseColor = ink,
                isLightSurface = isLightSurface,
                fontSizeSp = 17.5f,
                fontWeight = FontWeight.Black,
                letterSpacingSp = 0.6f,
                modifier = modifier.testTag("card_brand_logo_knet")
            )
        }

        raw.contains("google pay") || raw.contains("gpay") || raw.contains("গুগল পে") -> {
            val ink = if (isLightSurface) Color(0xFF1A73E8) else Color.White
            MfsDirectWordmark(
                text = AnnotatedString("GPay"),
                baseColor = ink,
                isLightSurface = isLightSurface,
                fontSizeSp = 18.5f,
                fontWeight = FontWeight.ExtraBold,
                letterSpacingSp = -0.2f,
                modifier = modifier.testTag("card_brand_logo_gpay")
            )
        }

        raw.contains("paypal") || raw.contains("পেপাল") -> {
            val ink = if (isLightSurface) Color(0xFF003087) else Color.White
            MfsDirectWordmark(
                text = AnnotatedString("PayPal"),
                baseColor = ink,
                isLightSurface = isLightSurface,
                fontSizeSp = 18.5f,
                fontWeight = FontWeight.Black,
                letterSpacingSp = -0.25f,
                italic = true,
                modifier = modifier.testTag("card_brand_logo_paypal")
            )
        }

        raw.contains("bhim") || raw.contains("ভিম") -> {
            val ink = if (isLightSurface) Color(0xFF0F766E) else Color.White
            MfsDirectWordmark(
                text = AnnotatedString("BHIM UPI"),
                baseColor = ink,
                isLightSurface = isLightSurface,
                fontSizeSp = 16.5f,
                fontWeight = FontWeight.ExtraBold,
                letterSpacingSp = 0.1f,
                modifier = modifier.testTag("card_brand_logo_upi")
            )
        }

        else -> {
            val matchedRegional = regionalMfsCatalog.firstOrNull { spec ->
                spec.keywords.any { raw.contains(it) }
            }
            when {
                matchedRegional != null -> {
                    val ink = if (isLightSurface) {
                        if (matchedRegional.primaryColor.luminance() > 0.55f) Color(0xFF0F172A)
                        else matchedRegional.primaryColor
                    } else {
                        Color.White
                    }
                    MfsDirectWordmark(
                        text = AnnotatedString(matchedRegional.wordmark),
                        baseColor = ink,
                        isLightSurface = isLightSurface,
                        fontSizeSp = 17.5f,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacingSp = -0.2f,
                        italic = matchedRegional.italicWordmark,
                        modifier = modifier.testTag("card_brand_logo_${matchedRegional.id}")
                    )
                }

                raw.contains("upi") || raw.contains("ইউপিআই") -> {
                    val ink = if (isLightSurface) Color(0xFF0F766E) else Color.White
                    MfsDirectWordmark(
                        text = AnnotatedString("UPI"),
                        baseColor = ink,
                        isLightSurface = isLightSurface,
                        fontSizeSp = 18.0f,
                        fontWeight = FontWeight.Black,
                        letterSpacingSp = 0.5f,
                        modifier = modifier.testTag("card_brand_logo_upi")
                    )
                }

                else -> {
                    val displayWord = account.bankOrProvider.trim()
                        .ifBlank { account.name.trim().ifBlank { "MFS" } }
                        .take(12)
                    MfsDirectWordmark(
                        text = AnnotatedString(displayWord),
                        baseColor = primaryFg,
                        isLightSurface = isLightSurface,
                        fontSizeSp = 17.0f,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacingSp = -0.15f,
                        modifier = modifier.testTag("card_brand_logo_mfs_generic")
                    )
                }
            }
        }
    }
}

/**
 * Clean, background-free English brand wordmark rendered directly on the MFS card surface
 * (no white box/pill, no separate icon/symbol), with subtle crisp contrast shadow on colored/dark cards.
 */
@Composable
private fun MfsDirectWordmark(
    text: AnnotatedString,
    baseColor: Color,
    isLightSurface: Boolean,
    modifier: Modifier = Modifier,
    fontSizeSp: Float = 18.5f,
    fontWeight: FontWeight = FontWeight.ExtraBold,
    letterSpacingSp: Float = -0.25f,
    italic: Boolean = false
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium.copy(
            fontWeight = fontWeight,
            fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp + 2.5f).sp,
            letterSpacing = letterSpacingSp.sp,
            shadow = if (isLightSurface) null else androidx.compose.ui.graphics.Shadow(
                color = Color.Black.copy(alpha = 0.22f),
                offset = androidx.compose.ui.geometry.Offset(0f, 1.5f),
                blurRadius = 3.5f
            ),
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        ),
        color = baseColor,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
private fun KnetLogoBadge(modifier: Modifier = Modifier) {
    Surface(
        color = Color(0xFF005DAA),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.92f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFACC15))
            )
            Text(
                text = "KNET",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.8.sp,
                    fontSize = 11.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = Color.White,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
