package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AccountEntity
import com.example.data.model.AccountNameResolver
import com.example.data.model.AccountType
import com.example.localization.AppLanguage
import com.example.ui.theme.LocalCrystalColors

/**
 * Clean, naturally wrapping wallet selection pill tabs showing ONLY the wallet name
 * (no currency balance clutter inside pills), with distinct active fill/border and subtle
 * account-type icon + color accent matching the app's dark Crystal Glass Material 3 theme.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WalletSelectionPillGroup(
    accounts: List<AccountEntity>,
    allAccounts: List<AccountEntity>,
    selectedAccountId: Long,
    language: AppLanguage,
    testTagPrefix: String,
    onSelectAccount: (AccountEntity) -> Unit,
    modifier: Modifier = Modifier,
    autoMatchedAccountId: Long? = null
) {
    val crystal = LocalCrystalColors.current
    val fallbackPrimary = MaterialTheme.colorScheme.primary

    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_group"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        accounts.forEach { acc ->
            val isSelected = selectedAccountId == acc.id
            val walletName = AccountNameResolver.formatWalletSelectorChipLabel(acc, allAccounts, language)
            val accentColor = resolveWalletChipAccentColor(
                rawArgb = acc.colorArgb,
                isDark = crystal.isDark,
                fallback = fallbackPrimary
            )
            val iconVector = if (isSelected) {
                Icons.Filled.CheckCircle
            } else {
                resolveWalletChipIcon(acc.type)
            }

            FilterChip(
                selected = isSelected,
                onClick = { onSelectAccount(acc) },
                shape = RoundedCornerShape(12.dp),
                leadingIcon = {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = if (isSelected) accentColor else accentColor.copy(alpha = 0.72f),
                        modifier = Modifier
                            .size(16.dp)
                            .then(
                                if (isSelected) Modifier.testTag("${testTagPrefix}_check_${acc.id}")
                                else Modifier
                            )
                    )
                },
                label = {
                    Text(
                        text = walletName,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = if (crystal.isDark) {
                        Color.White.copy(alpha = 0.045f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    },
                    labelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                    selectedContainerColor = accentColor.copy(alpha = if (crystal.isDark) 0.24f else 0.15f),
                    selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                    selectedLeadingIconColor = accentColor
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = crystal.glassBorder,
                    selectedBorderColor = accentColor.copy(alpha = if (crystal.isDark) 0.90f else 0.78f),
                    borderWidth = 1.dp,
                    selectedBorderWidth = 1.5.dp
                ),
                modifier = Modifier.testTag("${testTagPrefix}_${acc.id}")
            )
        }
    }
}

private fun resolveWalletChipIcon(type: AccountType): ImageVector = when (type) {
    AccountType.CASH -> Icons.Filled.AccountBalanceWallet
    AccountType.DEBIT_BANK -> Icons.Filled.AccountBalance
    AccountType.CREDIT_CARD -> Icons.Filled.CreditCard
    AccountType.PREPAID_CARD -> Icons.Filled.CreditCard
    AccountType.MFS -> Icons.Filled.PhoneAndroid
    AccountType.DIGITAL_WALLET -> Icons.Filled.AccountBalanceWallet
    AccountType.INVESTMENT -> Icons.AutoMirrored.Filled.TrendingUp
    AccountType.BUSINESS -> Icons.AutoMirrored.Filled.TrendingUp
}

private fun resolveWalletChipAccentColor(
    rawArgb: Long,
    isDark: Boolean,
    fallback: Color
): Color {
    val parsed = runCatching { Color(rawArgb) }.getOrNull() ?: return fallback
    val lum = parsed.luminance()
    return when {
        isDark && lum < 0.14f -> fallback
        !isDark && lum > 0.84f -> fallback
        else -> parsed
    }
}
