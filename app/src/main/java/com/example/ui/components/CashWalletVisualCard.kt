package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.model.AppCurrency
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.ui.theme.LocalCrystalColors
import com.example.core.HapticStyle
import com.example.core.LocalAppHaptics
import com.example.ui.theme.NumericCardBalanceStyle
import com.example.ui.theme.NumericCompactCardBalanceStyle
import com.example.ui.theme.NumericPeekingBadgeStyle

/**
 * Dedicated Crystal Liquid visual card exclusively for Cash / নগদ টাকা (`AccountType.CASH`).
 * Displays banknote (নোট) and coin (কয়েন) graphics with zero bank-card elements
 * (no EMV chip, no contactless waves, no 16-digit card number formatting).
 */
@Composable
fun CashWalletVisualCard(
    account: AccountEntity,
    language: AppLanguage,
    strings: AppStrings,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    isPeekingBackground: Boolean = false,
    elevation: Dp = 18.dp,
    enforceAspectRatio: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val crystal = LocalCrystalColors.current
    val appHaptics = LocalAppHaptics.current
    val shape = RoundedCornerShape(StandardCardMetrics.CORNER_RADIUS)
    val accountCurrency = AppCurrency.fromCode(account.currencyCode)
    val cardTypeLabel = strings.dashboard.cardTypeCash
    val shadowTint = Color(0xFF059669)
    val cashInHandLabel = com.example.data.model.AccountNameResolver
        .cashCurrencyLabel(account.currencyCode, language)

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
                ambientColor = shadowTint.copy(alpha = if (crystal.isDark) 0.36f else 0.44f),
                spotColor = shadowTint.copy(alpha = if (crystal.isDark) 0.42f else 0.50f)
            )
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF0D7C5F), Color(0xFF065F46), Color(0xFF043B2D)),
                    start = Offset(0f, 0f),
                    end = Offset(980f, 700f)
                )
            )
            .border(
                width = 1.3.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (crystal.isDark) 0.52f else 0.72f),
                        Color(0xFFFDE68A).copy(alpha = 0.34f),
                        Color.White.copy(alpha = 0.18f)
                    )
                ),
                shape = shape
            )
            .let { m ->
                if (onClick != null) {
                    m.clickable {
                        appHaptics.trigger(HapticStyle.LIGHT_TAP)
                        onClick()
                    }
                } else {
                    m
                }
            }
            .testTag("cash_wallet_visual_card_${account.id}")
    ) {
        // 1. Realistic wide open black leather wallet (empty card slots) with authentic banknotes & gold/silver coins
        // Centered vertically on the right side with seamless feathered edges so the bottom-left balance & top badges stay 100% clear
        Image(
            painter = painterResource(id = R.drawable.cash_open_wallet_wide_coins_1796584629085),
            contentDescription = cashInHandLabel,
            contentScale = ContentScale.Fit,
            alignment = Alignment.CenterEnd,
            alpha = if (isPeekingBackground) 0.72f else 1.0f,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxWidth(if (compact) 0.78f else 0.80f)
                .padding(end = 4.dp, bottom = if (compact) 12.dp else 18.dp)
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.0f to Color.Transparent,
                            0.28f to Color.Black,
                            0.96f to Color.Black,
                            1.0f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.20f to Color.Black,
                            0.92f to Color.Black,
                            1.0f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        )

        // 2. Smooth emerald frosted scrim on the left only so all balances & titles stay ultra-crisp while keeping the realistic open wallet sharp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.horizontalGradient(
                        0.0f to Color(0xFF043B2D).copy(alpha = 0.84f),
                        0.32f to Color(0xFF065F46).copy(alpha = 0.42f),
                        0.44f to Color.Transparent,
                        1.0f to Color.Transparent
                    )
                )
        )

        // 3. Subtle Crystal Liquid top diagonal sheen & bottom readability vignette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = 0.16f),
                        0.32f to Color.Transparent,
                        0.76f to Color.Black.copy(alpha = 0.14f),
                        1.0f to Color.Black.copy(alpha = 0.36f)
                    )
                )
        )

        // 4. Card Content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = if (isPeekingBackground) 18.dp else if (compact) 20.dp else 22.dp,
                    vertical = if (isPeekingBackground) 10.dp else if (compact) 15.dp else 19.dp
                ),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Row: Banknote & Coin Emblem + Cash Name + Currency Pill (or Peeking Balance)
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
                        color = Color(0xFF022C22).copy(alpha = 0.42f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.30f)),
                        modifier = Modifier.testTag("cash_wallet_emblem_${account.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalanceWallet,
                            contentDescription = cashInHandLabel,
                            tint = Color.White,
                            modifier = Modifier
                                .padding(if (isPeekingBackground) 6.dp else 7.dp)
                                .size(if (isPeekingBackground) 20.dp else 22.dp)
                        )
                    }
                    val resolvedCashName = com.example.data.model.AccountNameResolver
                        .resolveAccountName(account, language)
                        .ifBlank { cardTypeLabel }
                    val resolvedCashSubtype = com.example.data.model.AccountNameResolver
                        .resolveAccountSubtype(account, language)
                    Column {
                        Text(
                            text = resolvedCashName,
                            style = (if (isPeekingBackground) {
                                MaterialTheme.typography.titleSmall
                            } else {
                                MaterialTheme.typography.titleMedium
                            }).copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subLabel = if (resolvedCashSubtype.isNotBlank()) {
                            "$cardTypeLabel • $resolvedCashSubtype"
                        } else {
                            cashInHandLabel
                        }
                        Text(
                            text = subLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFD1FAE5).copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                if (isPeekingBackground) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.34f),
                        shape = CircleShape,
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.34f))
                    ) {
                        CurrencyAmountText(
                            amount = account.balance,
                            currencyCode = account.currencyCode,
                            language = language,
                            style = NumericPeekingBadgeStyle,
                            isBalance = true,
                            colorOverride = Color.White,
                            bdtFontScale = 0.90f,
                            minFontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Surface(
                        color = Color(0xFF022C22).copy(alpha = 0.62f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.9.dp, Color(0xFFFDE68A).copy(alpha = 0.50f)),
                        modifier = Modifier.testTag("card_currency_flag_pill")
                    ) {
                        Text(
                            text = accountCurrency.flag,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 16.sp,
                                lineHeight = 18.sp
                            ),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Bottom Row: Crystal Frosted Balance Display
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = strings.availableBalance,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = Color(0xFFD1FAE5).copy(alpha = 0.86f)
                )
                CurrencyAmountText(
                    amount = account.balance,
                    currencyCode = account.currencyCode,
                    language = language,
                    style = NumericCardBalanceStyle.copy(
                        fontSize = StandardCardMetrics.balanceFontSize(compact),
                        lineHeight = TextUnit.Unspecified
                    ),
                    isBalance = true,
                    colorOverride = Color.White,
                    bdtFontScale = StandardCardMetrics.UNIFORM_CARD_BALANCE_SCALE,
                    minFontSize = 12.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_balance_amount_${account.id}")
                )
            }
        }
    }
}

/**
 * Compact horizontal-strip Cash card used on the Home dashboard when Compact Cards layout is active.
 */
@Composable
fun CashWalletCompactCard(
    account: AccountEntity,
    cardWidth: Dp,
    language: AppLanguage,
    strings: AppStrings,
    cardHeight: Dp = StandardCardMetrics.heightForWidth(cardWidth, compact = true),
    onClick: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    val cardShape = RoundedCornerShape(StandardCardMetrics.CORNER_RADIUS)
    val accCur = AppCurrency.fromCode(account.currencyCode)
    val cardTypeLabel = strings.dashboard.cardTypeCash
    val cashInHandLabel = com.example.data.model.AccountNameResolver
        .cashCurrencyLabel(account.currencyCode, language)

    Box(
        modifier = Modifier
            .width(cardWidth)
            .height(cardHeight)
            .shadow(
                elevation = 12.dp,
                shape = cardShape,
                ambientColor = Color(0xFF059669).copy(alpha = 0.40f),
                spotColor = Color(0xFF059669).copy(alpha = 0.46f)
            )
            .clip(cardShape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF0D7C5F), Color(0xFF065F46), Color(0xFF043B2D)),
                    start = Offset(0f, 0f),
                    end = Offset(860f, 520f)
                )
            )
            .border(
                width = 1.25.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (crystal.isDark) 0.52f else 0.70f),
                        Color(0xFFFDE68A).copy(alpha = 0.34f),
                        Color.White.copy(alpha = 0.16f)
                    )
                ),
                shape = cardShape
            )
            .clickable(onClick = onClick)
            .testTag("compact_wallet_card_${account.id}")
    ) {
        Image(
            painter = painterResource(id = R.drawable.cash_open_wallet_wide_coins_1796584629085),
            contentDescription = cashInHandLabel,
            contentScale = ContentScale.Fit,
            alignment = Alignment.CenterEnd,
            alpha = 1.0f,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxWidth(0.76f)
                .padding(end = 4.dp, bottom = 10.dp)
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.0f to Color.Transparent,
                            0.28f to Color.Black,
                            0.96f to Color.Black,
                            1.0f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.20f to Color.Black,
                            0.92f to Color.Black,
                            1.0f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.horizontalGradient(
                        0.0f to Color(0xFF043B2D).copy(alpha = 0.84f),
                        0.32f to Color(0xFF065F46).copy(alpha = 0.42f),
                        0.44f to Color.Transparent,
                        1.0f to Color.Transparent
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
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
                        color = Color(0xFF022C22).copy(alpha = 0.42f),
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.30f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalanceWallet,
                            contentDescription = cashInHandLabel,
                            tint = Color.White,
                            modifier = Modifier
                                .padding(7.dp)
                                .size(21.dp)
                        )
                    }
                    Column {
                        Text(
                            text = com.example.data.model.AccountNameResolver
                                .resolveAccountName(account, language)
                                .ifBlank { cardTypeLabel },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = cashInHandLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFD1FAE5).copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    color = Color(0xFF022C22).copy(alpha = 0.62f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.8.dp, Color(0xFFFDE68A).copy(alpha = 0.50f)),
                    modifier = Modifier.testTag("card_currency_flag_pill")
                ) {
                    Text(
                        text = accCur.flag,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 16.sp,
                            lineHeight = 18.sp
                        ),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = strings.availableBalance,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = Color(0xFFD1FAE5).copy(alpha = 0.86f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                CurrencyAmountText(
                    amount = account.balance,
                    currencyCode = account.currencyCode,
                    language = language,
                    style = NumericCardBalanceStyle.copy(
                        fontSize = StandardCardMetrics.balanceFontSize(compact = true),
                        lineHeight = TextUnit.Unspecified
                    ),
                    isBalance = true,
                    colorOverride = Color.White,
                    bdtFontScale = StandardCardMetrics.UNIFORM_CARD_BALANCE_SCALE,
                    minFontSize = 12.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_balance_amount_${account.id}")
                )
            }
        }
    }
}
