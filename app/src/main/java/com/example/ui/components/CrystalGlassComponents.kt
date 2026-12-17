package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalGroceryStore
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import com.example.R
import com.example.core.GoogleAccountProfile
import com.example.core.GoogleAuthManager
import com.example.core.HapticStyle
import com.example.core.LocalAppHaptics
import com.example.core.ProfilePhotoUrlNormalizer
import com.example.data.local.AccountEntity
import com.example.data.model.AccountType
import com.example.ui.theme.ThemeContrastEngine
import com.example.data.model.AppCurrency
import com.example.data.model.AppTab
import com.example.data.model.AuthMode
import com.example.data.model.ExpenseCategory
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.BdtFormatter
import com.example.ui.theme.HindSiliguriFamily
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCrystalColors
import com.example.ui.theme.NumericCardBalanceStyle
import com.example.ui.theme.NumericDisplayFontFamily
import com.example.ui.theme.NumericPeekingBadgeStyle
import com.example.ui.theme.SkyCyanBright
import com.example.ui.theme.SkyCyanPrimary

@Composable
fun CrystalMeshBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val crystal = LocalCrystalColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            crystal.canvasTop,
                            crystal.canvasMid,
                            crystal.canvasBottom
                        )
                    )
                )
                if (!crystal.isDark) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(crystal.orbPrimary, Color.Transparent),
                            center = Offset(size.width * 0.85f, size.height * 0.10f),
                            radius = size.width * 0.65f
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.10f),
                        radius = size.width * 0.65f
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(crystal.orbSecondary, Color.Transparent),
                            center = Offset(size.width * 0.12f, size.height * 0.42f),
                            radius = size.width * 0.55f
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.42f),
                        radius = size.width * 0.55f
                    )
                }
            }
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            content()
        }
    }
}

@Composable
fun CrystalCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    elevated: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val crystal = LocalCrystalColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val baseColor = if (elevated) crystal.glassSurfaceElevated else crystal.glassSurface
    val cardGradient = if (crystal.isDark) {
        listOf(baseColor, baseColor)
    } else {
        listOf(
            baseColor,
            baseColor.copy(alpha = (baseColor.alpha - 0.08f).coerceAtLeast(0.5f))
        )
    }

    val haptics = LocalAppHaptics.current
    val cardModifier = modifier
        .shadow(
            elevation = if (crystal.isDark) 12.dp else 8.dp,
            shape = shape,
            ambientColor = if (crystal.isDark) Color.Black.copy(alpha = 0.65f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            spotColor = if (crystal.isDark) Color.Black.copy(alpha = 0.70f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        )
        .clip(shape)
        .background(brush = Brush.linearGradient(colors = cardGradient))
        .border(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    crystal.glassBorder,
                    crystal.glassHighlight
                )
            ),
            shape = shape
        )
        .let { m ->
            if (onClick != null) {
                m.clickable {
                    haptics.trigger(HapticStyle.LIGHT_TAP)
                    onClick()
                }
            } else {
                m
            }
        }

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Column(
            modifier = cardModifier.padding(contentPadding),
            content = content
        )
    }
}

/**
 * Generates a refined 3-stop metallic gradient from any user-chosen base color
 * (across dark obsidian, vibrant saturated, and bright pastel hues).
 */
fun buildCustomCardGradient(baseColor: Color): List<Color> {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(baseColor.toArgb(), hsv)
    val hue = hsv[0]
    val sat = hsv[1]
    val value = hsv[2]

    val topColor = if (value < 0.16f) {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, (value + 0.10f).coerceAtMost(1f))))
    } else {
        baseColor
    }
    val midHue = (hue + 6f) % 360f
    val midSat = (sat * 1.04f).coerceIn(0f, 1f)
    val midVal = (value * 0.84f).coerceIn(0.06f, 0.94f)
    val midColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(midHue, midSat, midVal)))

    val deepHue = (hue + 12f) % 360f
    val deepSat = (sat * 1.08f).coerceIn(0f, 1f)
    val deepVal = (value * 0.58f).coerceIn(0.04f, 0.80f)
    val deeperColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(deepHue, deepSat, deepVal)))

    return listOf(topColor, midColor, deeperColor)
}

fun resolveAccountCardGradient(account: AccountEntity): List<Color> {
    val providerLower = account.bankOrProvider.lowercase()
    val argb = account.colorArgb and 0xFFFFFFFFL
    return when {
        account.type.isWallet && providerLower.contains("bkash") &&
            (argb == 0L || argb == 0xFFE2136EL || argb == 0xFFE91E79L) ->
            listOf(Color(0xFFE91E79), Color(0xFFBE185D), Color(0xFF6B0F3A))
        account.type.isWallet && providerLower.contains("nagad") &&
            (argb == 0L || argb == 0xFFEA580CL || argb == 0xFFFB923CL) ->
            listOf(Color(0xFFFB923C), Color(0xFFEA580C), Color(0xFF9A3412))
        account.type.isWallet && providerLower.contains("rocket") &&
            (argb == 0L || argb == 0xFF8C3494L || argb == 0xFFA855F7L) ->
            listOf(Color(0xFFA855F7), Color(0xFF7E22CE), Color(0xFF4C1D95))
        account.type.isWallet && providerLower.contains("upay") &&
            (argb == 0L || argb == 0xFF0072BCL || argb == 0xFFF59E0BL) ->
            listOf(Color(0xFFF59E0B), Color(0xFF0284C7), Color(0xFF0C4A6E))
        account.type == AccountType.CASH ->
            listOf(Color(0xFF10B981), Color(0xFF047857), Color(0xFF064E3B))
        (account.type == AccountType.DEBIT_BANK || account.type == AccountType.PREPAID_CARD) && providerLower.contains("trust") &&
            (argb == 0L || argb == 0xFF1E5631L || argb == 0xFF16A34AL) ->
            listOf(Color(0xFF16A34A), Color(0xFF1E5631), Color(0xFF0A2E18))
        (account.type == AccountType.DEBIT_BANK || account.type == AccountType.PREPAID_CARD) && providerLower.contains("islami") &&
            (argb == 0L || argb == 0xFF0B6E4FL || argb == 0xFF059669L) ->
            listOf(Color(0xFF059669), Color(0xFF065F46), Color(0xFF022C22))
        (account.type == AccountType.DEBIT_BANK || account.type == AccountType.PREPAID_CARD) && (providerLower.contains("city") || providerLower.contains("dbbl") || providerLower.contains("dutch")) &&
            (argb == 0L || argb == 0xFF005B9AL || argb == 0xFF2563EBL) ->
            listOf(Color(0xFF2563EB), Color(0xFF1E40AF), Color(0xFF0F172A))
        else -> buildCustomCardGradient(Color(argb.toInt()))
    }
}

/**
 * Single source of truth for real-world ISO/IEC 7810 ID-1 physical payment card geometry
 * (~85.60mm x 53.98mm => 1.586:1 landscape ratio) shared across all card surfaces in Amar Hisab:
 * - Balance Mode Home horizontal strip ("আমার ওয়ালেটসমূহ")
 * - Card Stack carousel on Home
 * - Accounts / Wallets list screen
 * - Add/Edit Live Card Preview & Custom Color Picker Live Card Preview
 */
object StandardCardMetrics {
    const val ASPECT_RATIO: Float = 1.586f
    const val UNIFORM_CARD_BALANCE_SCALE: Float = 0.85f
    val CORNER_RADIUS: Dp = 22.dp
    val MAX_CARD_WIDTH: Dp = 420.dp
    val MAX_COMPACT_CARD_WIDTH: Dp = 380.dp

    val MIN_HEIGHT_STANDARD: Dp = 176.dp
    val MAX_HEIGHT_STANDARD: Dp = 265.dp

    val MIN_HEIGHT_COMPACT: Dp = 160.dp
    val MAX_HEIGHT_COMPACT: Dp = 240.dp

    fun balanceFontSize(compact: Boolean): TextUnit = if (compact) 23.sp else 26.sp

    fun heightForWidth(cardWidth: Dp, compact: Boolean = false): Dp {
        val raw = cardWidth / ASPECT_RATIO
        return if (compact) {
            raw.coerceIn(MIN_HEIGHT_COMPACT, MAX_HEIGHT_COMPACT)
        } else {
            raw.coerceIn(MIN_HEIGHT_STANDARD, MAX_HEIGHT_STANDARD)
        }
    }
}

@Composable
fun AccountVisualCard(
    account: AccountEntity,
    language: AppLanguage,
    strings: AppStrings,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    isPeekingBackground: Boolean = false,
    elevation: Dp = 18.dp,
    earnedProfit: Double = 0.0,
    enforceAspectRatio: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    if (account.type == AccountType.CASH) {
        CashWalletVisualCard(
            account = account,
            language = language,
            strings = strings,
            modifier = modifier,
            compact = compact,
            isPeekingBackground = isPeekingBackground,
            elevation = elevation,
            enforceAspectRatio = enforceAspectRatio,
            onClick = onClick
        )
        return
    }
    if (account.type.isInvestmentOrBusiness) {
        InvestmentBusinessVisualCard(
            account = account,
            language = language,
            strings = strings,
            earnedProfit = earnedProfit,
            modifier = modifier,
            compact = compact,
            isPeekingBackground = isPeekingBackground,
            elevation = elevation,
            enforceAspectRatio = enforceAspectRatio,
            onClick = onClick
        )
        return
    }

    val gradientColors = resolveAccountCardGradient(account)
    val shadowTint = gradientColors.first()
    val avgLuminance = (gradientColors.first().luminance() + gradientColors.getOrElse(1) { shadowTint }.luminance()) * 0.5f
    val isLightCardSurface = avgLuminance > 0.52f
    val cardForeground = if (isLightCardSurface) Color(0xFF0F172A) else Color.White
    val cardSubForeground = cardForeground.copy(alpha = if (isLightCardSurface) 0.78f else 0.86f)
    val cardMutedForeground = cardForeground.copy(alpha = if (isLightCardSurface) 0.72f else 0.78f)
    val badgeBg = if (isLightCardSurface) Color(0xFF0F172A).copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.24f)
    val badgeBorder = if (isLightCardSurface) Color(0xFF0F172A).copy(alpha = 0.22f) else Color.White.copy(alpha = 0.34f)
    val iconPillBg = if (isLightCardSurface) Color(0xFF0F172A).copy(alpha = 0.12f) else Color.White.copy(alpha = 0.22f)
    val iconPillBorder = if (isLightCardSurface) Color(0xFF0F172A).copy(alpha = 0.20f) else Color.White.copy(alpha = 0.38f)

    val cardHaptics = LocalAppHaptics.current
    val shape = RoundedCornerShape(StandardCardMetrics.CORNER_RADIUS)
    val accountCurrency = AppCurrency.fromCode(account.currencyCode)
    val cardTypeLabel = when (account.type) {
        AccountType.DEBIT_BANK -> strings.dashboard.cardTypeDebit
        AccountType.CREDIT_CARD -> strings.dashboard.cardTypeCredit
        AccountType.PREPAID_CARD -> strings.dashboard.cardTypePrepaid
        AccountType.MFS -> strings.dashboard.cardTypeMfs
        AccountType.DIGITAL_WALLET -> strings.dashboard.cardTypeDigitalWallet
        AccountType.CASH -> strings.dashboard.cardTypeCash
        AccountType.INVESTMENT -> strings.dashboard.cardTypeInvestment
        AccountType.BUSINESS -> strings.dashboard.cardTypeBusiness
    }

    val sizingModifier = if (enforceAspectRatio) {
        modifier
            .widthIn(max = if (compact) StandardCardMetrics.MAX_COMPACT_CARD_WIDTH else StandardCardMetrics.MAX_CARD_WIDTH)
            .fillMaxWidth()
            .aspectRatio(StandardCardMetrics.ASPECT_RATIO, matchHeightConstraintsFirst = false)
            .heightIn(
                min = if (compact) StandardCardMetrics.MIN_HEIGHT_COMPACT else StandardCardMetrics.MIN_HEIGHT_STANDARD,
                max = if (compact) StandardCardMetrics.MAX_HEIGHT_COMPACT else StandardCardMetrics.MAX_HEIGHT_STANDARD
            )
    } else {
        modifier
    }

    Box(
        modifier = sizingModifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = shadowTint.copy(alpha = 0.42f),
                spotColor = shadowTint.copy(alpha = 0.48f)
            )
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = gradientColors,
                    start = Offset(0f, 0f),
                    end = Offset(980f, 700f)
                )
            )
            .border(
                width = 1.25.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        if (isLightCardSurface) Color(0xFF0F172A).copy(alpha = 0.20f) else Color.White.copy(alpha = 0.62f),
                        if (isLightCardSurface) Color(0xFF0F172A).copy(alpha = 0.08f) else Color.White.copy(alpha = 0.16f)
                    )
                ),
                shape = shape
            )
            .let { m ->
                if (onClick != null) {
                    m.clickable {
                        cardHaptics.trigger(HapticStyle.LIGHT_TAP)
                        onClick()
                    }
                } else {
                    m
                }
            }
    ) {
        // International vector background pattern theme (subtle, crisp, high-contrast safe)
        val resolvedPattern = com.example.data.model.CardPatternTheme.fromStored(
            raw = account.cardPattern,
            fallbackType = account.type
        )
        CardPatternOverlay(
            pattern = resolvedPattern,
            isLightSurface = isLightCardSurface,
            baseCardColor = gradientColors.first(),
            modifier = Modifier.fillMaxSize()
        )

        val isPrivacyHidden = LocalBalancesHidden.current

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = if (isPeekingBackground) 16.dp else if (compact) 18.dp else 20.dp,
                    vertical = if (isPeekingBackground) 10.dp else if (compact) 14.dp else 17.dp
                ),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Row: Top-Left Provider Icon + Name/Sub-category | Top-Right Flag + ISO Code Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = iconPillBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.8.dp, iconPillBorder)
                    ) {
                        Icon(
                            imageVector = when (account.type) {
                                AccountType.DEBIT_BANK -> Icons.Filled.AccountBalance
                                AccountType.CREDIT_CARD -> Icons.Filled.CreditCard
                                AccountType.PREPAID_CARD -> Icons.Filled.CreditCard
                                AccountType.MFS -> Icons.Filled.PhoneAndroid
                                AccountType.DIGITAL_WALLET -> Icons.Filled.AccountBalanceWallet
                                AccountType.CASH -> Icons.Filled.Payments
                                AccountType.INVESTMENT -> Icons.Filled.AccountBalanceWallet
                                AccountType.BUSINESS -> Icons.Filled.AccountBalanceWallet
                            },
                            contentDescription = cardTypeLabel,
                            tint = cardForeground,
                            modifier = Modifier
                                .padding(if (isPeekingBackground) 6.dp else 7.dp)
                                .size(if (isPeekingBackground) 16.dp else 18.dp)
                        )
                    }
                    val resolvedCardName = com.example.data.model.AccountNameResolver.resolveAccountName(account, language)
                    val resolvedProvider = com.example.data.model.AccountNameResolver
                        .resolveBankOrProvider(account, language)
                    val resolvedSubtype = com.example.data.model.AccountNameResolver
                        .resolveAccountSubtype(account, language)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = resolvedCardName,
                            style = (if (isPeekingBackground) {
                                MaterialTheme.typography.titleSmall
                            } else {
                                MaterialTheme.typography.titleMedium
                            }).copy(fontWeight = FontWeight.Bold),
                            color = cardForeground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subLabel = when {
                            account.type == AccountType.CREDIT_CARD || account.type == AccountType.PREPAID_CARD -> {
                                when {
                                    resolvedProvider.isBlank() -> cardTypeLabel
                                    resolvedProvider.contains(cardTypeLabel, ignoreCase = true) -> resolvedProvider
                                    else -> "$resolvedProvider • $cardTypeLabel"
                                }
                            }
                            isPeekingBackground -> {
                                if (resolvedProvider.isNotBlank() &&
                                    !resolvedProvider.equals(resolvedCardName, ignoreCase = true)
                                ) {
                                    "$cardTypeLabel • $resolvedProvider"
                                } else {
                                    cardTypeLabel
                                }
                            }
                            account.type.isWallet -> {
                                // MFS / Digital Wallet subtype sits prominently in the mid-left badge; keep top-left crisp
                                resolvedProvider.ifBlank { cardTypeLabel }
                            }
                            else -> {
                                buildString {
                                    if (resolvedProvider.isNotBlank()) append(resolvedProvider)
                                    if (resolvedSubtype.isNotBlank()) {
                                        if (isNotEmpty()) append(" • ")
                                        append(resolvedSubtype)
                                    }
                                }.ifBlank { cardTypeLabel }
                            }
                        }
                        Text(
                            text = subLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = cardSubForeground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("card_subtitle_${account.id}")
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                if (isPeekingBackground) {
                    Surface(
                        color = badgeBg,
                        shape = CircleShape,
                        border = BorderStroke(0.7.dp, badgeBorder)
                    ) {
                        CurrencyAmountText(
                            amount = account.balance,
                            currencyCode = account.currencyCode,
                            language = language,
                            style = NumericPeekingBadgeStyle,
                            isBalance = true,
                            colorOverride = cardForeground.copy(alpha = 0.96f),
                            bdtFontScale = 0.90f,
                            minFontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    CardCurrencyFlagPill(
                        currency = accountCurrency,
                        isLightSurface = isLightCardSurface
                    )
                }
            }

            // Middle Row:
            // - Bank / Debit / Credit: Metallic EMV SIM chip + Contactless NFC waves | Masked Card Number
            // - MFS: Selected MFS account type badge (mid-left) | Masked Mobile/Wallet Number
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (account.type.isWallet) {
                    val mfsBadgeLabel = com.example.data.model.MfsSubtype.fromStored(account.accountSubtype)
                        ?.badgeLabel(language)
                        ?: com.example.data.model.AccountNameResolver.resolveAccountSubtype(account, language)
                            .ifBlank { com.example.data.model.MfsSubtype.PERSONAL.badgeLabel(language) }
                    MfsSubtypeCardBadge(
                        label = mfsBadgeLabel,
                        isLightSurface = isLightCardSurface
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        modifier = Modifier.testTag("bank_emv_nfc_row")
                    ) {
                        EmvCardChip(subtle = account.type == AccountType.CASH)
                        Icon(
                            imageVector = Icons.Filled.Wifi,
                            contentDescription = "Contactless Payment",
                            tint = cardForeground.copy(alpha = 0.84f),
                            modifier = Modifier
                                .size(18.dp)
                                .rotate(90f)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                val last4 = account.accountNumberLast4
                    .filter { it.isLetterOrDigit() }
                    .takeLast(4)
                    .ifBlank { account.accountNumberLast4.takeLast(4).ifBlank { "1947" } }
                val maskedDigits = when (account.type) {
                    AccountType.MFS, AccountType.DIGITAL_WALLET -> if (isPrivacyHidden) "••••  ••••" else "••••  $last4"
                    AccountType.CASH -> strings.typeCash
                    else -> if (isPrivacyHidden) "••••  ••••  ••••  ••••" else "••••  ••••  ••••  $last4"
                }
                Text(
                    text = maskedDigits,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = if (compact) 12.5.sp else 13.5.sp,
                        letterSpacing = if (compact) 0.75.sp else 1.05.sp
                    ),
                    color = cardForeground.copy(alpha = 0.94f),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.testTag("card_masked_number")
                )
            }

            // Bottom Row: Bottom-Left Balance Label, Single-Line Amount (+ optional Credit LIMIT:) | Bottom-Right Network Logo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (account.type == AccountType.CREDIT_CARD || account.type == AccountType.PREPAID_CARD) {
                            strings.outstandingBalanceLabel
                        } else {
                            strings.availableBalance
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = cardMutedForeground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("card_balance_label_${account.id}")
                    )

                    if (account.hasActiveMultiCurrency) {
                        val secondaryCode = account.effectiveSecondaryCurrencyCode
                        val combinedDisplay = remember(
                            account.balance,
                            account.currencyCode,
                            account.secondaryBalance,
                            secondaryCode,
                            language,
                            isPrivacyHidden
                        ) {
                            if (isPrivacyHidden) {
                                MASKED_BALANCE_TEXT
                            } else {
                                val primaryStr = BdtFormatter.formatBalance(
                                    account.balance,
                                    account.currencyCode,
                                    language
                                )
                                val secondaryStr = BdtFormatter.formatBalance(
                                    account.secondaryBalance,
                                    secondaryCode,
                                    language
                                )
                                "$primaryStr • $secondaryStr"
                            }
                        }
                        val baseSp = StandardCardMetrics.balanceFontSize(compact).value *
                            StandardCardMetrics.UNIFORM_CARD_BALANCE_SCALE
                        var fittedSp by remember(combinedDisplay, baseSp, language) {
                            mutableStateOf(baseSp)
                        }
                        val styledCombined = remember(combinedDisplay, fittedSp, language, isPrivacyHidden) {
                            if (isPrivacyHidden) {
                                androidx.compose.ui.text.AnnotatedString(combinedDisplay)
                            } else {
                                CurrencyAmountTypography.styleFormattedCurrencyText(
                                    rawText = combinedDisplay,
                                    baseFontSize = fittedSp.sp,
                                    language = language,
                                    amountFontFamily = NumericDisplayFontFamily,
                                    amountFontWeight = FontWeight.Bold
                                )
                            }
                        }
                        val fittedStyle = CurrencyAmountTypography.balancedStyle(
                            style = NumericCardBalanceStyle.copy(
                                fontSize = fittedSp.sp,
                                lineHeight = TextUnit.Unspecified,
                                letterSpacing = if (isPrivacyHidden) 1.5.sp else (-0.25).sp
                            ),
                            language = language,
                            baseFontSize = fittedSp.sp,
                            enforceLtrPairOrder = true
                        )
                        Text(
                            text = styledCombined,
                            style = fittedStyle,
                            color = cardForeground,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            onTextLayout = { result ->
                                if (result.didOverflowWidth && fittedSp > 11.5f) {
                                    fittedSp = (fittedSp * 0.90f).coerceAtLeast(11.5f)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("card_balance_amount_${account.id}")
                        )
                    } else {
                        CurrencyAmountText(
                            amount = account.balance,
                            currencyCode = account.currencyCode,
                            language = language,
                            style = NumericCardBalanceStyle.copy(
                                fontSize = StandardCardMetrics.balanceFontSize(compact),
                                lineHeight = TextUnit.Unspecified
                            ),
                            isBalance = true,
                            colorOverride = cardForeground,
                            bdtFontScale = StandardCardMetrics.UNIFORM_CARD_BALANCE_SCALE,
                            minFontSize = 12.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("card_balance_amount_${account.id}")
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (account.type != AccountType.CASH) {
                    CardBrandOrNetworkLogo(
                        account = account,
                        isLightSurface = isLightCardSurface,
                        language = language
                    )
                }
            }
        }
    }
}

@Composable
private fun EmvCardChip(subtle: Boolean = false) {
    Box(
        modifier = Modifier
            .size(width = 38.dp, height = 27.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(
                if (subtle) {
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.36f),
                            Color.White.copy(alpha = 0.16f)
                        )
                    )
                } else {
                    Brush.linearGradient(
                        colors = listOf(Color(0xFFFDE68A), Color(0xFFD97706))
                    )
                }
            )
            .border(0.9.dp, Color.White.copy(alpha = 0.58f), RoundedCornerShape(7.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val lineColor = if (subtle) {
                Color.White.copy(alpha = 0.40f)
            } else {
                Color(0xFF78350F).copy(alpha = 0.45f)
            }
            drawLine(lineColor, Offset(size.width * 0.35f, 0f), Offset(size.width * 0.35f, size.height), 1.4f)
            drawLine(lineColor, Offset(size.width * 0.65f, 0f), Offset(size.width * 0.65f, size.height), 1.4f)
            drawLine(lineColor, Offset(0f, size.height * 0.5f), Offset(size.width * 0.35f, size.height * 0.5f), 1.4f)
            drawLine(lineColor, Offset(size.width * 0.65f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), 1.4f)
        }
    }
}

@Composable
fun CardNetworkOrProviderBadge(account: AccountEntity) {
    val networkUpper = account.cardNetwork.uppercase()
    when {
        networkUpper.contains("MASTERCARD") -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(modifier = Modifier.size(width = 34.dp, height = 20.dp)) {
                    drawCircle(
                        color = Color(0xFFEF4444).copy(alpha = 0.95f),
                        radius = size.height * 0.46f,
                        center = Offset(size.width * 0.34f, size.height * 0.5f)
                    )
                    drawCircle(
                        color = Color(0xFFF59E0B).copy(alpha = 0.90f),
                        radius = size.height * 0.46f,
                        center = Offset(size.width * 0.66f, size.height * 0.5f)
                    )
                }
            }
        }

        account.cardNetwork.isNotBlank() -> {
            Surface(
                color = Color.White.copy(alpha = 0.22f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.35f))
            ) {
                Text(
                    text = if (networkUpper.contains("AMERICAN")) "AMEX" else networkUpper,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.9.sp
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        else -> {
            Surface(
                color = Color.White.copy(alpha = 0.20f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = account.bankOrProvider.take(6).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun CategoryIconBadge(
    category: ExpenseCategory,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp
) {
    val icon: ImageVector = when (category) {
        ExpenseCategory.FOOD_DINING -> Icons.Filled.Restaurant
        ExpenseCategory.GROCERIES -> Icons.Filled.LocalGroceryStore
        ExpenseCategory.RENT_UTILITIES -> Icons.Filled.Home
        ExpenseCategory.TRANSPORT -> Icons.Filled.DirectionsCar
        ExpenseCategory.SHOPPING -> Icons.Filled.ShoppingBag
        ExpenseCategory.HEALTH -> Icons.Filled.MedicalServices
        ExpenseCategory.ENTERTAINMENT -> Icons.Filled.Movie
        ExpenseCategory.SALARY_INCOME -> Icons.Filled.TrendingUp
        ExpenseCategory.TRANSFER -> Icons.AutoMirrored.Filled.CompareArrows
        ExpenseCategory.OTHER -> Icons.Filled.AccountBalanceWallet
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(category.color.copy(alpha = 0.16f))
            .border(1.dp, category.color.copy(alpha = 0.30f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = category.en,
            tint = category.color,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}

@Composable
fun FloatingCrystalBottomBar(
    selectedTab: AppTab,
    strings: AppStrings,
    onSelectTab: (AppTab) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val crystal = LocalCrystalColors.current
    val haptics = LocalAppHaptics.current
    val fabStart = MaterialTheme.colorScheme.primary
    val fabEnd = MaterialTheme.colorScheme.secondary
    val fabContentColor = ThemeContrastEngine.bestOnColor(fabStart)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left Frosted-Glass Pill Bar containing the 4 tabs
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .shadow(
                        elevation = 18.dp,
                        shape = RoundedCornerShape(28.dp),
                        ambientColor = if (crystal.isDark) Color.Black.copy(alpha = 0.55f) else fabStart.copy(alpha = 0.20f),
                        spotColor = if (crystal.isDark) Color.Black.copy(alpha = 0.60f) else fabStart.copy(alpha = 0.24f)
                    ),
                shape = RoundedCornerShape(28.dp),
                color = crystal.navBarBackground,
                border = BorderStroke(1.dp, crystal.glassBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NavTabItem(
                        label = strings.navHome,
                        selected = selectedTab == AppTab.HOME,
                        selectedIcon = Icons.Filled.Home,
                        unselectedIcon = Icons.Outlined.Home,
                        testTag = "nav_tab_home",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptics.trigger(HapticStyle.LIGHT_TAP)
                            onSelectTab(AppTab.HOME)
                        }
                    )
                    NavTabItem(
                        label = strings.navActivity,
                        selected = selectedTab == AppTab.ACTIVITY,
                        selectedIcon = Icons.Filled.ReceiptLong,
                        unselectedIcon = Icons.Outlined.ReceiptLong,
                        testTag = "nav_tab_activity",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptics.trigger(HapticStyle.LIGHT_TAP)
                            onSelectTab(AppTab.ACTIVITY)
                        }
                    )
                    NavTabItem(
                        label = strings.navPlan,
                        selected = selectedTab == AppTab.PLAN,
                        selectedIcon = Icons.Filled.EventNote,
                        unselectedIcon = Icons.Outlined.EventNote,
                        testTag = "nav_tab_plan",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptics.trigger(HapticStyle.LIGHT_TAP)
                            onSelectTab(AppTab.PLAN)
                        }
                    )
                    NavTabItem(
                        label = strings.navInsights,
                        selected = selectedTab == AppTab.INSIGHTS,
                        selectedIcon = Icons.Filled.Analytics,
                        unselectedIcon = Icons.Outlined.Analytics,
                        testTag = "nav_tab_insights",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptics.trigger(HapticStyle.LIGHT_TAP)
                            onSelectTab(AppTab.INSIGHTS)
                        }
                    )
                }
            }

            // Right Circular Floating + Action Button
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .shadow(
                        elevation = 14.dp,
                        shape = CircleShape,
                        ambientColor = fabStart,
                        spotColor = fabEnd
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(fabStart, fabEnd)
                        )
                    )
                    .border(1.5.dp, fabContentColor.copy(alpha = 0.35f), CircleShape)
                    .clickable {
                        haptics.trigger(HapticStyle.CONFIRM)
                        onAddClick()
                    }
                    .testTag("fab_add_transaction"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = strings.addTransactionTitle,
                    tint = fabContentColor,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
    }
}

@Composable
fun FloatingCrystalNavigationRail(
    selectedTab: AppTab,
    strings: AppStrings,
    onSelectTab: (AppTab) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val crystal = LocalCrystalColors.current
    val haptics = LocalAppHaptics.current
    val fabStart = MaterialTheme.colorScheme.primary
    val fabEnd = MaterialTheme.colorScheme.secondary
    val fabContentColor = ThemeContrastEngine.bestOnColor(fabStart)

    Box(
        modifier = modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 6.dp)
            .testTag("adaptive_navigation_rail"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .shadow(
                        elevation = 14.dp,
                        shape = CircleShape,
                        ambientColor = fabStart,
                        spotColor = fabEnd
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(fabStart, fabEnd)
                        )
                    )
                    .border(1.5.dp, fabContentColor.copy(alpha = 0.35f), CircleShape)
                    .clickable {
                        haptics.trigger(HapticStyle.CONFIRM)
                        onAddClick()
                    }
                    .testTag("fab_add_transaction"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = strings.addTransactionTitle,
                    tint = fabContentColor,
                    modifier = Modifier.size(28.dp)
                )
            }

            Surface(
                modifier = Modifier
                    .width(84.dp)
                    .shadow(
                        elevation = 18.dp,
                        shape = RoundedCornerShape(28.dp),
                        ambientColor = if (crystal.isDark) Color.Black.copy(alpha = 0.55f) else fabStart.copy(alpha = 0.20f),
                        spotColor = if (crystal.isDark) Color.Black.copy(alpha = 0.60f) else fabStart.copy(alpha = 0.24f)
                    ),
                shape = RoundedCornerShape(28.dp),
                color = crystal.navBarBackground,
                border = BorderStroke(1.dp, crystal.glassBorder)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NavTabItem(
                        label = strings.navHome,
                        selected = selectedTab == AppTab.HOME,
                        selectedIcon = Icons.Filled.Home,
                        unselectedIcon = Icons.Outlined.Home,
                        testTag = "nav_tab_home",
                        onClick = {
                            haptics.trigger(HapticStyle.LIGHT_TAP)
                            onSelectTab(AppTab.HOME)
                        }
                    )
                    NavTabItem(
                        label = strings.navActivity,
                        selected = selectedTab == AppTab.ACTIVITY,
                        selectedIcon = Icons.Filled.ReceiptLong,
                        unselectedIcon = Icons.Outlined.ReceiptLong,
                        testTag = "nav_tab_activity",
                        onClick = {
                            haptics.trigger(HapticStyle.LIGHT_TAP)
                            onSelectTab(AppTab.ACTIVITY)
                        }
                    )
                    NavTabItem(
                        label = strings.navPlan,
                        selected = selectedTab == AppTab.PLAN,
                        selectedIcon = Icons.Filled.EventNote,
                        unselectedIcon = Icons.Outlined.EventNote,
                        testTag = "nav_tab_plan",
                        onClick = {
                            haptics.trigger(HapticStyle.LIGHT_TAP)
                            onSelectTab(AppTab.PLAN)
                        }
                    )
                    NavTabItem(
                        label = strings.navInsights,
                        selected = selectedTab == AppTab.INSIGHTS,
                        selectedIcon = Icons.Filled.Analytics,
                        unselectedIcon = Icons.Outlined.Analytics,
                        testTag = "nav_tab_insights",
                        onClick = {
                            haptics.trigger(HapticStyle.LIGHT_TAP)
                            onSelectTab(AppTab.INSIGHTS)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NavTabItem(
    label: String,
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    val navBarOpaqueBg = ThemeContrastEngine.compositeOver(
        crystal.navBarBackground,
        MaterialTheme.colorScheme.background
    )
    val selectedAccent = ThemeContrastEngine.ensureReadableAccent(
        accent = MaterialTheme.colorScheme.primary,
        surface = navBarOpaqueBg,
        minRatio = 4.5
    )
    val pillWidth by animateDpAsState(
        targetValue = if (selected) 52.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "navPillWidth"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) selectedAccent else crystal.mutedText,
        label = "navItemColor"
    )

    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .width(if (selected) pillWidth else 38.dp)
                .height(29.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(
                    if (selected) selectedAccent.copy(alpha = if (crystal.isDark) 0.20f else 0.14f)
                    else Color.Transparent
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (selected) selectedIcon else unselectedIcon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Unified "আমার হিসাব" (Amar Hisab) brand logo badge.
 * Uses the exact same Bangladeshi Taka note & coin artwork (`R.drawable.img_amar_hisab_logo`)
 * configured in the adaptive launcher icon, framed with Crystal Liquid gloss and adaptive
 * elevation so the installed app icon and every in-app/splash logo placement match 100%.
 */
@Composable
fun AmarHisabLogoBadge(
    modifier: Modifier = Modifier,
    size: Dp = 116.dp
) {
    val crystal = LocalCrystalColors.current
    val cornerRadius = size * 0.26f
    val shape = RoundedCornerShape(cornerRadius)
    val glowPrimary = MaterialTheme.colorScheme.primary
    val glowSecondary = MaterialTheme.colorScheme.secondary

    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = if (crystal.isDark) 20.dp else 24.dp,
                shape = shape,
                ambientColor = glowPrimary.copy(alpha = if (crystal.isDark) 0.55f else 0.42f),
                spotColor = glowSecondary.copy(alpha = if (crystal.isDark) 0.60f else 0.46f)
            )
            .clip(shape)
            .background(MaterialTheme.colorScheme.primary)
            .border(
                width = 1.8.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (crystal.isDark) 0.72f else 0.92f),
                        Color.White.copy(alpha = if (crystal.isDark) 0.18f else 0.28f)
                    )
                ),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_amar_hisab_logo),
            contentDescription = "Amar Hisab Logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .testTag("unified_brand_logo_image")
        )

        // Subtle Crystal Liquid specular top-left glass reflection without obscuring the motif
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.20f), Color.Transparent),
                    center = Offset(w * 0.22f, h * 0.14f),
                    radius = w * 0.54f
                ),
                center = Offset(w * 0.22f, h * 0.14f),
                radius = w * 0.54f
            )
        }
    }
}

/**
 * Multi-color Google 'G' vector emblem drawn cleanly on Canvas.
 */
@Composable
fun GoogleGLogo(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val strokeWidth = this.size.minDimension * 0.20f
        val inset = strokeWidth / 2f
        val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
        val topLeft = Offset(inset, inset)

        // Red arc (top)
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -145f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Yellow arc (left)
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 145f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Green arc (bottom)
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 45f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Blue arc (right + bottom-right)
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -5f,
            sweepAngle = 52f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Horizontal crossbar of 'G'
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(this.size.width * 0.50f, this.size.height * 0.50f),
            end = Offset(this.size.width - inset, this.size.height * 0.50f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )
    }
}

data class PresetAvatarOption(
    val id: String,
    val labelEn: String,
    val labelBn: String,
    val gradient: List<Color>,
    val icon: ImageVector? = null,
    val glyphText: String? = null
)

object BuiltInPresetAvatars {
    val all: List<PresetAvatarOption> = listOf(
        PresetAvatarOption(
            id = "preset:sky_vault",
            labelEn = "Sky Vault",
            labelBn = "স্কাই ভল্ট",
            gradient = listOf(Color(0xFF06B6D4), Color(0xFF1D4ED8)),
            icon = Icons.Filled.AccountBalanceWallet
        ),
        PresetAvatarOption(
            id = "preset:taka_emblem",
            labelEn = "Taka Crest",
            labelBn = "টাকা প্রতীক",
            gradient = listOf(Color(0xFF10B981), Color(0xFF0E7490)),
            glyphText = "BDT"
        ),
        PresetAvatarOption(
            id = "preset:emerald_saver",
            labelEn = "Saver",
            labelBn = "সেভার",
            gradient = listOf(Color(0xFF059669), Color(0xFF047857)),
            icon = Icons.Filled.Savings
        ),
        PresetAvatarOption(
            id = "preset:golden_crown",
            labelEn = "Premier",
            labelBn = "প্রিমিয়ার",
            gradient = listOf(Color(0xFFF59E0B), Color(0xFFEA580C)),
            icon = Icons.Filled.WorkspacePremium
        ),
        PresetAvatarOption(
            id = "preset:orchid_aura",
            labelEn = "Aura",
            labelBn = "অরা",
            gradient = listOf(Color(0xFFEC4899), Color(0xFF7C3AED)),
            icon = Icons.Filled.AutoAwesome
        ),
        PresetAvatarOption(
            id = "preset:vault_shield",
            labelEn = "Guardian",
            labelBn = "গার্ডিয়ান",
            gradient = listOf(Color(0xFF3B82F6), Color(0xFF1E293B)),
            icon = Icons.Filled.Shield
        ),
        PresetAvatarOption(
            id = "preset:growth_wave",
            labelEn = "Growth",
            labelBn = "প্রবৃদ্ধি",
            gradient = listOf(Color(0xFF0EA5E9), Color(0xFF0369A1)),
            icon = Icons.Filled.TrendingUp
        ),
        PresetAvatarOption(
            id = "preset:crimson_spark",
            labelEn = "Crimson",
            labelBn = "ক্রিমসন",
            gradient = listOf(Color(0xFFF43F5E), Color(0xFFBE123C)),
            icon = Icons.Filled.Favorite
        )
    )

    fun find(id: String): PresetAvatarOption? = all.firstOrNull { it.id == id }
}

/**
 * Shared high-DPI circular profile avatar supporting upgraded high-resolution Google `photoURL`,
 * local photo URI, built-in curated preset emblems, Google initials, or local fallback avatar.
 *
 * Uses `ProfilePhotoUrlNormalizer` + explicit high-DPI `ImageRequest` sizing + `FilterQuality.High`
 * + `ContentScale.Crop` (`object-cover`) so Profile Details and Settings never stretch tiny thumbnails.
 */
@Composable
fun UserProfileAvatar(
    userName: String,
    avatarUrl: String,
    authMode: AuthMode,
    size: Dp,
    contentDescription: String,
    modifier: Modifier = Modifier,
    showBorder: Boolean = true
) {
    val resolvedAvatarUrl = remember(avatarUrl) {
        ProfilePhotoUrlNormalizer.toHighResUrl(avatarUrl)
    }

    val presetOption = if (resolvedAvatarUrl.startsWith("preset:")) {
        BuiltInPresetAvatars.find(resolvedAvatarUrl) ?: BuiltInPresetAvatars.all.first()
    } else null

    val borderColor = if (authMode == AuthMode.GOOGLE) {
        Color(0xFF2563EB).copy(alpha = 0.75f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    }

    val backgroundBrush = if (presetOption != null) {
        Brush.linearGradient(presetOption.gradient)
    } else {
        Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF1D4ED8)))
    }

    Box(
        modifier = modifier
            .size(size)
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(backgroundBrush),
        contentAlignment = Alignment.Center
    ) {
        if (presetOption != null) {
            if (presetOption.glyphText != null) {
                Text(
                    text = presetOption.glyphText,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = (size.value * 0.42f).sp
                    ),
                    color = Color.White
                )
            } else if (presetOption.icon != null) {
                Icon(
                    imageVector = presetOption.icon,
                    contentDescription = contentDescription,
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.48f)
                )
            }
        } else if (resolvedAvatarUrl.isNotBlank()) {
            val context = LocalContext.current
            val density = LocalDensity.current
            val targetPx = remember(size, density.density) {
                // Decode at >= 2x physical pixels (minimum 400px) so Coil never serves a tiny
                // cached thumbnail or low-DPI bitmap when rendering Settings/Profile avatars.
                (with(density) { size.roundToPx() } * 2).coerceIn(
                    ProfilePhotoUrlNormalizer.DEFAULT_HIGH_RES_PX,
                    1024
                )
            }
            val imageRequest = remember(context, resolvedAvatarUrl, targetPx) {
                ImageRequest.Builder(context)
                    .data(resolvedAvatarUrl)
                    .size(targetPx, targetPx)
                    .scale(Scale.FILL)
                    .precision(Precision.EXACT)
                    .allowHardware(true)
                    .crossfade(false)
                    .build()
            }

            Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.90f),
                modifier = Modifier.size(size * 0.52f)
            )
            AsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High,
                modifier = Modifier
                    .fillMaxSize()
                    .aspectRatio(1f)
                    .clip(CircleShape)
            )
        } else if (authMode == AuthMode.GOOGLE && userName.isNotBlank()) {
            val initials = userName
                .trim()
                .split(Regex("\\s+"))
                .take(2)
                .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                .joinToString("")
                .ifBlank { "G" }
            Text(
                text = initials,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.36f).sp
                ),
                color = Color.White
            )
        } else {
            Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier
                    .size(size * 0.54f)
                    .testTag("default_guest_avatar_icon")
            )
        }

        if (showBorder) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(2.dp, borderColor, CircleShape)
            )
        }
    }
}
