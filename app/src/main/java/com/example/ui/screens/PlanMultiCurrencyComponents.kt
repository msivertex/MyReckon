package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppCurrency
import com.example.data.model.CurrencyBudgetSummary
import com.example.data.model.CurrencyNetWorthSummary
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.BdtFormatter
import com.example.ui.components.CrystalCard
import com.example.ui.components.CurrencyAmountText
import com.example.ui.components.CurrencyStyledText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCrystalColors
import com.example.ui.theme.NumericDisplayFontFamily

/**
 * Dynamic Multi-Currency Net Worth, Assets & Liabilities header card for the Planning & Dues tab.
 * Displays each configured/active currency strictly in its own native currency without silent
 * single-currency conversion or distortion.
 */
@Composable
fun PlanMultiCurrencyNetWorthCard(
    summaries: List<CurrencyNetWorthSummary>,
    language: AppLanguage,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val crystal = LocalCrystalColors.current
    val effectiveSummaries = summaries.ifEmpty {
        listOf(CurrencyNetWorthSummary(currencyCode = AppCurrency.BDT.code))
    }
    val isMultiCurrency = effectiveSummaries.size > 1

    CrystalCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("plan_net_worth_card"),
        elevated = true
    ) {
        if (!isMultiCurrency) {
            val single = effectiveSummaries.first()
            val cur = remember(single.currencyCode) { AppCurrency.fromCode(single.currencyCode) }
            val animatedRatio by animateFloatAsState(
                targetValue = single.assetRatio,
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "planNetWorthRatio_${single.currencyCode}"
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("plan_net_worth_currency_block_${single.currencyCode}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.netWorth,
                        style = MaterialTheme.typography.labelMedium,
                        color = crystal.mutedText
                    )
                    PlanCurrencyCodePill(
                        currencyCode = cur.code,
                        accentColor = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                CurrencyAmountText(
                    amount = single.netWorth,
                    currencyCode = cur.code,
                    language = language,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    colorOverride = if (single.netWorth < -0.0005) crystal.liabilityRed else MaterialTheme.colorScheme.onSurface,
                    bdtFontScale = 0.84f,
                    minFontSize = 16.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("plan_net_worth_value_${single.currencyCode}")
                )
                Spacer(modifier = Modifier.height(12.dp))
                AssetLiabilityRatioBar(
                    ratio = animatedRatio,
                    hasLiabilities = single.liabilities > 0.0005,
                    heightDp = 10
                )
                Spacer(modifier = Modifier.height(12.dp))
                AssetsLiabilitiesPairRow(
                    assets = single.assets,
                    liabilities = single.liabilities,
                    currencyCode = cur.code,
                    language = language,
                    strings = strings
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.netWorth,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.22f else 0.12f),
                    shape = CircleShape
                ) {
                    Text(
                        text = effectiveSummaries.joinToString(" • ") { it.currencyCode },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                effectiveSummaries.forEachIndexed { index, item ->
                    val cur = remember(item.currencyCode) { AppCurrency.fromCode(item.currencyCode) }
                    val accent = when (index % 3) {
                        0 -> MaterialTheme.colorScheme.primary
                        1 -> MaterialTheme.colorScheme.secondary
                        else -> crystal.assetGreen
                    }
                    val animatedRatio by animateFloatAsState(
                        targetValue = item.assetRatio,
                        animationSpec = spring(stiffness = Spring.StiffnessLow),
                        label = "planNetWorthRatio_${item.currencyCode}"
                    )

                    Surface(
                        color = crystal.glassSurfaceElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (crystal.isDark) Color.White.copy(alpha = 0.10f) else crystal.glassBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("plan_net_worth_currency_block_${item.currencyCode}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PlanCurrencyCodePill(
                                        currencyCode = cur.code,
                                        accentColor = accent
                                    )
                                    Text(
                                        text = cur.currencyName(language),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = crystal.mutedText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                CurrencyStyledText(
                                    text = BdtFormatter.formatCurrency(item.netWorth, cur.code, language),
                                    language = language,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = NumericDisplayFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (item.netWorth < -0.0005) crystal.liabilityRed else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End,
                                    enforceLtrPairOrder = true,
                                    modifier = Modifier.testTag("plan_net_worth_value_${item.currencyCode}")
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            AssetLiabilityRatioBar(
                                ratio = animatedRatio,
                                hasLiabilities = item.liabilities > 0.0005,
                                heightDp = 7
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            AssetsLiabilitiesPairRow(
                                assets = item.assets,
                                liabilities = item.liabilities,
                                currencyCode = cur.code,
                                language = language,
                                strings = strings
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssetLiabilityRatioBar(
    ratio: Float,
    hasLiabilities: Boolean,
    heightDp: Int
) {
    val crystal = LocalCrystalColors.current
    val safeRatio = ratio.coerceIn(0f, 1f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(CircleShape)
            .background(
                if (hasLiabilities) crystal.liabilityRed.copy(alpha = 0.25f)
                else crystal.assetGreen.copy(alpha = 0.20f)
            )
    ) {
        if (safeRatio > 0f) {
            Box(
                modifier = Modifier
                    .weight(safeRatio.coerceAtLeast(0.02f))
                    .fillMaxHeight()
                    .background(crystal.assetGreen)
            )
        }
        val liabWeight = (1f - safeRatio)
        if (hasLiabilities && liabWeight > 0.005f) {
            Box(
                modifier = Modifier
                    .weight(liabWeight.coerceAtLeast(0.02f))
                    .fillMaxHeight()
                    .background(crystal.liabilityRed)
            )
        }
    }
}

@Composable
private fun AssetsLiabilitiesPairRow(
    assets: Double,
    liabilities: Double,
    currencyCode: String,
    language: AppLanguage,
    strings: AppStrings
) {
    val crystal = LocalCrystalColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = crystal.assetGreenBg,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                width = 1.dp,
                color = crystal.assetGreen.copy(alpha = if (crystal.isDark) 0.34f else 0.22f)
            ),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = strings.assetsLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = crystal.assetGreen,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                CurrencyStyledText(
                    text = BdtFormatter.formatCurrency(assets, currencyCode, language),
                    language = language,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = NumericDisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = crystal.assetGreen,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    enforceLtrPairOrder = true,
                    modifier = Modifier.testTag("plan_net_worth_assets_$currencyCode")
                )
            }
        }
        Surface(
            color = crystal.liabilityRedBg,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                width = 1.dp,
                color = crystal.liabilityRed.copy(alpha = if (crystal.isDark) 0.34f else 0.22f)
            ),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = strings.liabilitiesLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = crystal.liabilityRed,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                CurrencyStyledText(
                    text = BdtFormatter.formatCurrency(liabilities, currencyCode, language),
                    language = language,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = NumericDisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = crystal.liabilityRed,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    enforceLtrPairOrder = true,
                    modifier = Modifier.testTag("plan_net_worth_liabilities_$currencyCode")
                )
            }
        }
    }
}

/**
 * Dynamic Multi-Currency Monthly Budget Target card inside the Planning -> Budgets sub-tab.
 * Displays each configured/active currency's monthly budget target and spent progress separately.
 */
@Composable
fun PlanMultiCurrencyMonthlyBudgetCard(
    summaries: List<CurrencyBudgetSummary>,
    language: AppLanguage,
    strings: AppStrings,
    onEditBudget: () -> Unit,
    modifier: Modifier = Modifier
) {
    val crystal = LocalCrystalColors.current
    val effectiveSummaries = summaries.ifEmpty {
        listOf(CurrencyBudgetSummary(currencyCode = AppCurrency.BDT.code))
    }
    val isMultiCurrency = effectiveSummaries.size > 1

    CrystalCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("plan_monthly_budget_target_card")
    ) {
        if (!isMultiCurrency) {
            val single = effectiveSummaries.first()
            val singlePct = single.percentUsed
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.adjustBudget,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    PlanCurrencyCodePill(
                        currencyCode = single.currencyCode,
                        accentColor = MaterialTheme.colorScheme.primary
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CurrencyStyledText(
                        text = BdtFormatter.formatCurrency(single.monthlyBudget, single.currencyCode, language),
                        language = language,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        enforceLtrPairOrder = true,
                        modifier = Modifier.testTag("plan_budget_target_${single.currencyCode}")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CurrencyStyledText(
                            text = "${strings.spentLabel}: ${BdtFormatter.formatCurrency(single.spentThisMonth, single.currencyCode, language)}",
                            language = language,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = NumericDisplayFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            color = crystal.mutedText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .testTag("plan_budget_spent_${single.currencyCode}")
                        )
                        if (single.monthlyBudget > 0.0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = BdtFormatter.formatPercent(singlePct, language),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = NumericDisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (singlePct >= 100) crystal.liabilityRed else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (single.monthlyBudget > 0.0) {
                    val singleProgress = (single.spentThisMonth / single.monthlyBudget)
                        .toFloat()
                        .coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(singleProgress)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(
                                    if (singlePct >= 100) crystal.liabilityRed else MaterialTheme.colorScheme.primary
                                )
                        )
                    }
                }

                FilledTonalButton(
                    onClick = onEditBudget,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("plan_edit_monthly_budget_button")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = strings.monthlyBudget,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = strings.adjustBudget,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (language.isBangla) {
                            "প্রতিটি মুদ্রার মাসিক বাজেট আলাদাভাবে নির্ধারণ করুন"
                        } else {
                            "Independent monthly budget targets per active currency"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = crystal.mutedText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FilledTonalButton(
                    onClick = onEditBudget,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("plan_edit_monthly_budget_button")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = strings.monthlyBudget,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                effectiveSummaries.forEachIndexed { index, summary ->
                    val accent = when (index % 3) {
                        0 -> MaterialTheme.colorScheme.primary
                        1 -> MaterialTheme.colorScheme.secondary
                        else -> crystal.assetGreen
                    }
                    val pct = summary.percentUsed
                    Surface(
                        color = crystal.glassSurfaceElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (crystal.isDark) Color.White.copy(alpha = 0.10f) else crystal.glassBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("plan_budget_currency_row_${summary.currencyCode}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlanCurrencyCodePill(
                                    currencyCode = summary.currencyCode,
                                    accentColor = accent
                                )
                                CurrencyStyledText(
                                    text = BdtFormatter.formatCurrency(summary.monthlyBudget, summary.currencyCode, language),
                                    language = language,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    enforceLtrPairOrder = true,
                                    modifier = Modifier.testTag("plan_budget_target_${summary.currencyCode}")
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CurrencyStyledText(
                                    text = "${strings.spentLabel}: ${BdtFormatter.formatCurrency(summary.spentThisMonth, summary.currencyCode, language)}",
                                    language = language,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = NumericDisplayFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = crystal.mutedText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("plan_budget_spent_${summary.currencyCode}")
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = BdtFormatter.formatPercent(pct, language),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = NumericDisplayFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = when {
                                        !summary.hasBudget -> crystal.mutedText
                                        pct >= 85 -> crystal.liabilityRed
                                        else -> crystal.assetGreen
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.14f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(summary.progressRatio)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(
                                            Brush.horizontalGradient(
                                                if (summary.hasBudget && pct >= 90) {
                                                    listOf(crystal.warningAmber, crystal.liabilityRed)
                                                } else {
                                                    listOf(MaterialTheme.colorScheme.secondary, accent, crystal.assetGreen)
                                                }
                                            )
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PlanCurrencyCodePill(
    currencyCode: String,
    accentColor: Color
) {
    val crystal = LocalCrystalColors.current
    Surface(
        color = accentColor.copy(alpha = if (crystal.isDark) 0.22f else 0.12f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = currencyCode,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                lineHeight = 14.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.None
                )
            ),
            color = accentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
