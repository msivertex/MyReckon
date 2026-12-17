package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AccountEntity
import com.example.data.model.AccountNameResolver
import com.example.data.model.AccountType
import com.example.data.model.AppCurrency
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.BdtFormatter
import com.example.core.HapticStyle
import com.example.core.LocalAppHaptics
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NumericCardBalanceStyle
import com.example.ui.theme.NumericCompactCardBalanceStyle
import com.example.ui.theme.NumericPeekingBadgeStyle

/**
 * Builds a layered dark fintech surface palette infused with the chosen preset or custom color,
 * ensuring high-contrast white typography and modern obsidian depth regardless of hue brightness.
 */
internal fun resolveInvestmentCardPalette(colorArgb: Long): Triple<Color, Color, Color> {
    val rawAccent = if ((colorArgb and 0xFFFFFFFFL) == 0L) {
        Color(0xFF0EA5E9)
    } else {
        Color((colorArgb and 0xFFFFFFFFL).toInt())
    }
    val top = lerp(Color(0xFF0D1526), rawAccent, 0.36f)
    val mid = lerp(Color(0xFF09101E), rawAccent, 0.22f)
    val bottom = lerp(Color(0xFF060B15), rawAccent, 0.12f)
    return Triple(top, mid, bottom)
}

internal fun resolveInvestmentAccent(colorArgb: Long): Color {
    val rawAccent = if ((colorArgb and 0xFFFFFFFFL) == 0L) {
        Color(0xFF38BDF8)
    } else {
        Color((colorArgb and 0xFFFFFFFFL).toInt())
    }
    return lerp(rawAccent, Color.White, 0.22f)
}

@Composable
private fun InvestmentGrowthBackdropCanvas(
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // 1. Soft atmospheric radial glow behind the growth wave
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.26f),
                    accentColor.copy(alpha = 0.06f),
                    Color.Transparent
                ),
                center = Offset(w * 0.86f, h * 0.18f),
                radius = w * 0.56f
            ),
            radius = w * 0.56f,
            center = Offset(w * 0.86f, h * 0.18f)
        )

        // 2. Subtle architectural growth-grid lines in upper-right quadrant
        val gridStartX = w * 0.44f
        val gridCols = 6
        val gridRows = 4
        val colStep = (w - gridStartX) / gridCols
        val rowStep = (h * 0.72f) / gridRows
        for (c in 0..gridCols) {
            val x = gridStartX + c * colStep
            drawLine(
                color = Color.White.copy(alpha = 0.045f),
                start = Offset(x, 0f),
                end = Offset(x, h * 0.74f),
                strokeWidth = 1f
            )
        }
        for (r in 1..gridRows) {
            val y = r * rowStep
            drawLine(
                color = Color.White.copy(alpha = 0.045f),
                start = Offset(gridStartX, y),
                end = Offset(w, y),
                strokeWidth = 1f
            )
        }

        // 3. Rising fintech growth curve with soft gradient fill
        val p0 = Offset(w * 0.36f, h * 0.84f)
        val p1 = Offset(w * 0.54f, h * 0.66f)
        val p2 = Offset(w * 0.70f, h * 0.72f)
        val p3 = Offset(w * 0.96f, h * 0.26f)

        val curvePath = Path().apply {
            moveTo(p0.x, p0.y)
            cubicTo(
                w * 0.44f, h * 0.82f,
                w * 0.48f, h * 0.64f,
                p1.x, p1.y
            )
            cubicTo(
                w * 0.60f, h * 0.68f,
                w * 0.64f, h * 0.74f,
                p2.x, p2.y
            )
            cubicTo(
                w * 0.80f, h * 0.68f,
                w * 0.86f, h * 0.40f,
                p3.x, p3.y
            )
        }

        val fillPath = Path().apply {
            addPath(curvePath)
            lineTo(w, h)
            lineTo(p0.x, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.22f),
                    accentColor.copy(alpha = 0.04f),
                    Color.Transparent
                ),
                startY = h * 0.24f,
                endY = h
            )
        )

        drawPath(
            path = curvePath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.14f),
                    accentColor.copy(alpha = 0.68f),
                    Color(0xFF34D399).copy(alpha = 0.85f)
                ),
                startX = p0.x,
                endX = p3.x
            ),
            style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Glowing milestone nodes along the ascending curve
        listOf(p1 to 0.55f, p2 to 0.70f, p3 to 0.95f).forEach { (pt, alpha) ->
            drawCircle(
                color = accentColor.copy(alpha = alpha * 0.28f),
                radius = 9f,
                center = pt
            )
            drawCircle(
                color = Color.White.copy(alpha = alpha),
                radius = 3.2f,
                center = pt
            )
        }

        // Subtle diagonal glass highlight arc
        drawCircle(
            color = Color.White.copy(alpha = 0.05f),
            radius = h * 0.78f,
            center = Offset(w * 0.08f, -h * 0.18f)
        )
    }
}

/**
 * Modern sleek fintech/capital card visual for Business Investment & Capital accounts (`AccountType.INVESTMENT`).
 * Renders in Real-Time Card Preview, Accounts Screen, and Stacked Wallet Carousel.
 */
@Composable
fun InvestmentBusinessVisualCard(
    account: AccountEntity,
    language: AppLanguage,
    strings: AppStrings,
    earnedProfit: Double = 0.0,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    isPeekingBackground: Boolean = false,
    elevation: Dp = 18.dp,
    enforceAspectRatio: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(StandardCardMetrics.CORNER_RADIUS)
    val (topBg, midBg, bottomBg) = resolveInvestmentCardPalette(account.colorArgb)
    val luminousAccent = resolveInvestmentAccent(account.colorArgb)
    val isBusinessAccount = account.type == AccountType.BUSINESS
    val typeDisplayLabel = if (isBusinessAccount) {
        strings.dashboard.cardTypeBusiness
    } else {
        strings.dashboard.cardTypeInvestment
    }
    val typeIcon = if (isBusinessAccount) {
        Icons.Filled.BusinessCenter
    } else {
        Icons.AutoMirrored.Filled.TrendingUp
    }
    val accountCurrency = AppCurrency.fromCode(account.currencyCode)
    val resolvedName = AccountNameResolver.resolveAccountName(account, language)
    val sectorText = AccountNameResolver.resolveBankOrProvider(account, language)
        .ifBlank { if (isBusinessAccount) strings.typeBusiness else strings.typeInvestment }
    val referenceNote = AccountNameResolver.resolveAccountSubtype(account, language)
    val profitEmerald = Color(0xFF34D399)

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
                ambientColor = luminousAccent.copy(alpha = 0.34f),
                spotColor = Color.Black.copy(alpha = 0.60f)
            )
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(topBg, midBg, bottomBg),
                    start = Offset(0f, 0f),
                    end = Offset(980f, 700f)
                )
            )
            .border(
                width = 1.25.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        luminousAccent.copy(alpha = 0.62f),
                        Color.White.copy(alpha = 0.16f),
                        luminousAccent.copy(alpha = 0.24f)
                    )
                ),
                shape = shape
            )
            .let { m ->
                if (onClick != null) {
                    val appHaptics = LocalAppHaptics.current
                    m.clickable {
                        appHaptics.trigger(HapticStyle.LIGHT_TAP)
                        onClick()
                    }
                } else {
                    m
                }
            }
            .testTag("investment_visual_card_${account.id}")
    ) {
        InvestmentGrowthBackdropCanvas(
            accentColor = luminousAccent,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = if (isPeekingBackground) 18.dp else if (compact) 18.dp else 20.dp,
                    vertical = if (isPeekingBackground) 10.dp else if (compact) 14.dp else 18.dp
                ),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Row: Business Icon + Venture Name + Sector Badge + Currency Badge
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
                        color = luminousAccent.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(0.9.dp, luminousAccent.copy(alpha = 0.50f))
                    ) {
                        Icon(
                            imageVector = typeIcon,
                            contentDescription = typeDisplayLabel,
                            tint = Color.White,
                            modifier = Modifier
                                .padding(if (isPeekingBackground) 6.dp else 8.dp)
                                .size(if (isPeekingBackground) 16.dp else 18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = resolvedName,
                            style = (if (isPeekingBackground) {
                                MaterialTheme.typography.titleSmall
                            } else {
                                MaterialTheme.typography.titleMedium
                            }).copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Surface(
                            color = luminousAccent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(0.6.dp, luminousAccent.copy(alpha = 0.34f))
                        ) {
                            Text(
                                text = sectorText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp
                                ),
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (isPeekingBackground) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.34f),
                        shape = CircleShape,
                        border = BorderStroke(0.8.dp, luminousAccent.copy(alpha = 0.42f))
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
                        color = Color.Black.copy(alpha = 0.34f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.8.dp, luminousAccent.copy(alpha = 0.45f)),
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

            // Middle Row: Investment Capital Pill + Optional Reference/Note
            if (!isPeekingBackground) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.09f),
                        shape = CircleShape,
                        border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.18f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                contentDescription = null,
                                tint = profitEmerald,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = typeDisplayLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.5.sp
                                ),
                                color = Color.White.copy(alpha = 0.90f),
                                maxLines = 1
                            )
                        }
                    }

                    if (referenceNote.isNotBlank()) {
                        Text(
                            text = referenceNote,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium
                            ),
                            color = Color.White.copy(alpha = 0.74f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(start = 10.dp)
                                .weight(1f, fill = false)
                        )
                    }
                }
            }

            // Bottom Row: Invested Capital + Earned Profit / Return Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.investedCapitalLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = Color.White.copy(alpha = 0.74f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    color = if (earnedProfit > 0.0) {
                        profitEmerald.copy(alpha = 0.18f)
                    } else {
                        Color.Black.copy(alpha = 0.30f)
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        width = 0.8.dp,
                        color = if (earnedProfit > 0.0) {
                            profitEmerald.copy(alpha = 0.48f)
                        } else {
                            Color.White.copy(alpha = 0.20f)
                        }
                    ),
                    modifier = Modifier.testTag("investment_profit_badge_${account.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = strings.earnedProfitLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = if (earnedProfit > 0.0) {
                                profitEmerald.copy(alpha = 0.92f)
                            } else {
                                Color.White.copy(alpha = 0.70f)
                            },
                            maxLines = 1
                        )
                        CurrencyStyledText(
                            text = (if (earnedProfit > 0.0) "+" else "") +
                                BdtFormatter.formatBalance(earnedProfit, account.currencyCode, language),
                            language = language,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp
                            ),
                            color = if (earnedProfit > 0.0) profitEmerald else Color.White.copy(alpha = 0.90f),
                            maxLines = 1,
                            enforceLtrPairOrder = true
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact Investment/Business card for Home Dashboard "আমার ওয়ালেটসমূহ" horizontal strip.
 */
@Composable
fun InvestmentBusinessCompactCard(
    account: AccountEntity,
    cardWidth: Dp,
    language: AppLanguage,
    strings: AppStrings,
    earnedProfit: Double = 0.0,
    cardHeight: Dp = StandardCardMetrics.heightForWidth(cardWidth, compact = true),
    onClick: () -> Unit
) {
    val cardShape = RoundedCornerShape(StandardCardMetrics.CORNER_RADIUS)
    val (topBg, midBg, bottomBg) = resolveInvestmentCardPalette(account.colorArgb)
    val luminousAccent = resolveInvestmentAccent(account.colorArgb)
    val isBusinessAccount = account.type == AccountType.BUSINESS
    val typeDisplayLabel = if (isBusinessAccount) {
        strings.dashboard.cardTypeBusiness
    } else {
        strings.dashboard.cardTypeInvestment
    }
    val typeIcon = if (isBusinessAccount) {
        Icons.Filled.BusinessCenter
    } else {
        Icons.AutoMirrored.Filled.TrendingUp
    }
    val accCur = AppCurrency.fromCode(account.currencyCode)
    val resolvedName = AccountNameResolver.resolveAccountName(account, language)
    val sectorText = AccountNameResolver.resolveBankOrProvider(account, language)
        .ifBlank { typeDisplayLabel }
    val profitEmerald = Color(0xFF34D399)

    Box(
        modifier = Modifier
            .width(cardWidth)
            .height(cardHeight)
            .shadow(
                elevation = 12.dp,
                shape = cardShape,
                ambientColor = luminousAccent.copy(alpha = 0.34f),
                spotColor = Color.Black.copy(alpha = 0.56f)
            )
            .clip(cardShape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(topBg, midBg, bottomBg),
                    start = Offset(0f, 0f),
                    end = Offset(860f, 520f)
                )
            )
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        luminousAccent.copy(alpha = 0.58f),
                        Color.White.copy(alpha = 0.16f)
                    )
                ),
                shape = cardShape
            )
            .clickable(onClick = onClick)
            .testTag("compact_wallet_card_${account.id}")
    ) {
        InvestmentGrowthBackdropCanvas(
            accentColor = luminousAccent,
            modifier = Modifier.fillMaxSize()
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
                        color = luminousAccent.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(0.8.dp, luminousAccent.copy(alpha = 0.48f))
                    ) {
                        Icon(
                            imageVector = typeIcon,
                            contentDescription = typeDisplayLabel,
                            tint = Color.White,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = resolvedName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$typeDisplayLabel • $sectorText",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.84f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    color = Color.Black.copy(alpha = 0.30f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.7.dp, luminousAccent.copy(alpha = 0.40f)),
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.investedCapitalLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.76f),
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

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    color = if (earnedProfit > 0.0) {
                        profitEmerald.copy(alpha = 0.18f)
                    } else {
                        Color.Black.copy(alpha = 0.28f)
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        width = 0.7.dp,
                        color = if (earnedProfit > 0.0) {
                            profitEmerald.copy(alpha = 0.46f)
                        } else {
                            Color.White.copy(alpha = 0.22f)
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = strings.earnedProfitLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = if (earnedProfit > 0.0) profitEmerald else Color.White.copy(alpha = 0.72f),
                            maxLines = 1
                        )
                        CurrencyStyledText(
                            text = (if (earnedProfit > 0.0) "+" else "") +
                                BdtFormatter.formatBalance(earnedProfit, account.currencyCode, language),
                            language = language,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp
                            ),
                            color = if (earnedProfit > 0.0) profitEmerald else Color.White.copy(alpha = 0.90f),
                            maxLines = 1,
                            enforceLtrPairOrder = true
                        )
                    }
                }
            }
        }
    }
}
