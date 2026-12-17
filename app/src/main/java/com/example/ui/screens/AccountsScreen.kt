package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.core.BiometricCapabilityInfo
import com.example.core.HapticStyle
import com.example.core.LocalAppHaptics
import com.example.data.local.AccountEntity
import com.example.data.local.UserPrefs
import com.example.data.market.MarketSnapshot
import com.example.data.model.AccountNameResolver
import com.example.data.model.AccountType
import com.example.data.model.AppCurrency
import com.example.data.model.InvestmentMetricsCalculator
import com.example.data.model.NetWorthSummary
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.BdtFormatter
import com.example.ui.components.AccountVisualCard
import com.example.ui.components.CrystalCard
import com.example.ui.components.CurrencyAmountText
import com.example.ui.components.CurrencyStyledText
import com.example.ui.components.StandardCardMetrics
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCrystalColors

private const val ACCOUNT_REORDER_LONG_PRESS_MS = 1000L

@Composable
fun AccountsScreen(
    accounts: List<AccountEntity>,
    netWorth: NetWorthSummary,
    language: AppLanguage,
    strings: AppStrings,
    onBack: () -> Unit,
    onOpenAddWizard: () -> Unit,
    onDeleteAccount: (Long) -> Unit,
    onEditAccount: (AccountEntity) -> Unit = {},
    onReorderAccounts: (List<Long>) -> Unit = {},
    mainCurrencyCode: String = "BDT",
    secondaryCurrencyCode: String = "",
    marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference(),
    investmentProfitByAccountId: Map<Long, Double> = emptyMap(),
    totalInvestedCapital: Double = 0.0,
    investedBalancesByCurrency: Map<String, Double> = emptyMap(),
    prefs: UserPrefs = UserPrefs(),
    biometricCapabilityOverride: BiometricCapabilityInfo? = null,
    biometricAuthenticatorOverride: ((BiometricPromptRequest) -> Unit)? = null
) {
    BackHandler(onBack = onBack)
    val crystal = LocalCrystalColors.current
    val haptics = LocalAppHaptics.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val isBn = language == AppLanguage.BN

    var orderedAccounts by remember { mutableStateOf(accounts) }
    var draggedAccountId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragStartOrder by remember { mutableStateOf<List<Long>>(emptyList()) }
    val cardHeightsPx = remember { mutableStateMapOf<Long, Int>() }
    val cardSpacingPx = with(density) { 16.dp.toPx() }
    val defaultCardStepPx = with(density) { 224.dp.toPx() }

    LaunchedEffect(accounts, draggedAccountId) {
        if (draggedAccountId == null) {
            orderedAccounts = accounts
        }
    }

    var selectedAccountForAction by remember { mutableStateOf<AccountEntity?>(null) }
    var pendingAccountProtectedAction by remember {
        mutableStateOf<Pair<AccountEntity, ProtectedTransactionAction>?>(null)
    }

    fun handleDragStart(accountId: Long) {
        draggedAccountId = accountId
        dragOffsetY = 0f
        dragStartOrder = orderedAccounts.map { it.id }
        haptics.trigger(HapticStyle.LONG_PRESS)
    }

    fun handleDragDelta(accountId: Long, deltaY: Float) {
        if (draggedAccountId != accountId) return
        dragOffsetY += deltaY
        val measuredHeight = cardHeightsPx[accountId]?.toFloat()
            ?: cardHeightsPx.values.takeIf { it.isNotEmpty() }?.average()?.toFloat()
            ?: defaultCardStepPx
        val stepPx = ((measuredHeight + cardSpacingPx) * 0.58f).coerceAtLeast(110f)

        var currentIdx = orderedAccounts.indexOfFirst { it.id == accountId }
        if (currentIdx == -1) return

        while (dragOffsetY > stepPx && currentIdx < orderedAccounts.lastIndex) {
            val mutable = orderedAccounts.toMutableList()
            val moved = mutable.removeAt(currentIdx)
            mutable.add(currentIdx + 1, moved)
            orderedAccounts = mutable
            dragOffsetY -= stepPx
            currentIdx += 1
            haptics.trigger(HapticStyle.DRAG_STEP)
        }
        while (dragOffsetY < -stepPx && currentIdx > 0) {
            val mutable = orderedAccounts.toMutableList()
            val moved = mutable.removeAt(currentIdx)
            mutable.add(currentIdx - 1, moved)
            orderedAccounts = mutable
            dragOffsetY += stepPx
            currentIdx -= 1
            haptics.trigger(HapticStyle.DRAG_STEP)
        }
    }

    fun handleDragEnd() {
        val activeId = draggedAccountId
        if (activeId != null) {
            val finalIds = orderedAccounts.map { it.id }
            if (finalIds != dragStartOrder && finalIds.isNotEmpty()) {
                onReorderAccounts(finalIds)
                haptics.trigger(HapticStyle.CONFIRM)
            }
        }
        draggedAccountId = null
        dragOffsetY = 0f
        dragStartOrder = emptyList()
    }

    val effectiveInvestedByCurrency = remember(investedBalancesByCurrency, accounts, mainCurrencyCode, totalInvestedCapital) {
        val raw = if (investedBalancesByCurrency.isNotEmpty()) {
            investedBalancesByCurrency
        } else {
            InvestmentMetricsCalculator.investedBalancesByCurrency(accounts)
        }
        val entries = raw
            .filterValues { it > 0.0 }
            .entries
            .sortedByDescending { it.key.equals(mainCurrencyCode, ignoreCase = true) }
            .map { (code, amount) -> AppCurrency.fromCode(code) to amount }
        if (entries.isNotEmpty()) {
            entries
        } else if (totalInvestedCapital > 0.0) {
            listOf(AppCurrency.fromCode(mainCurrencyCode) to totalInvestedCapital)
        } else {
            emptyList()
        }
    }

    val currencyBreakdowns = remember(accounts, mainCurrencyCode) {
        accounts
            .groupBy { AppCurrency.fromCode(it.currencyCode) }
            .entries
            .map { (cur, list) ->
                val netInCur = list.sumOf { acc ->
                    if (acc.type == AccountType.CREDIT_CARD) -acc.balance else acc.balance
                }.coerceAtLeast(0.0)
                cur to netInCur
            }
            .sortedByDescending { it.first.code == mainCurrencyCode }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            userScrollEnabled = draggedAccountId == null,
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .testTag("accounts_lazy_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                val addAccountInteractionSource = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("accounts_header_row"),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = {
                                haptics.trigger(HapticStyle.LIGHT_TAP)
                                onBack()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("accounts_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = strings.close,
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Text(
                            text = strings.accountsTitle,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 18.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("accounts_header_title")
                        )
                    }

                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(
                                interactionSource = addAccountInteractionSource,
                                indication = null,
                                role = Role.Button,
                                onClick = {
                                    haptics.trigger(HapticStyle.LIGHT_TAP)
                                    onOpenAddWizard()
                                }
                            )
                            .testTag("add_account_wizard_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .height(32.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .indication(addAccountInteractionSource, LocalIndication.current)
                                .testTag("add_account_wizard_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = strings.addAccount,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        lineHeight = 14.sp,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Clip,
                                    modifier = Modifier.testTag("add_account_wizard_label")
                                )
                            }
                        }
                    }
                }
            }

            // Net Worth Header with Green (Assets) vs. Red (Liabilities) bar + Multi-Currency breakdown
            item {
                NetWorthHeaderCard(
                    netWorth = netWorth,
                    language = language,
                    strings = strings,
                    mainCurrencyCode = mainCurrencyCode,
                    secondaryCurrencyCode = secondaryCurrencyCode,
                    marketSnapshot = marketSnapshot,
                    currencyBreakdowns = currencyBreakdowns,
                    investedByCurrency = effectiveInvestedByCurrency
                )
            }

            if (orderedAccounts.isEmpty()) {
                item {
                    CrystalCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("accounts_empty_placeholder"),
                        elevated = true
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = if (isBn) {
                                    "এখনও কোনো ব্যাংক বা কার্ড যুক্ত করা হয়নি"
                                } else {
                                    "No Wallets or Cards Added Yet"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = if (isBn) {
                                    "বাংলাদেশ, সৌদি আরব, কাতার, কুয়েত, দুবাই, মালয়েশিয়া, ইতালি, ইউরোপ বা যুক্তরাজ্যের ব্যাংক, কার্ড বা মোবাইল ওয়ালেট যুক্ত করুন।"
                                } else {
                                    "Add banks, cards, cash, or MFS wallets across Bangladesh, Saudi Arabia, Qatar, Kuwait, UAE, Malaysia, Italy, Europe, or UK."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = crystal.mutedText,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    haptics.trigger(HapticStyle.LIGHT_TAP)
                                    onOpenAddWizard()
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("accounts_empty_add_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(strings.addAccount)
                            }
                        }
                    }
                }
            } else {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .testTag("accounts_interaction_hint"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DragIndicator,
                            contentDescription = null,
                            tint = crystal.mutedText.copy(alpha = 0.78f),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isBn) {
                                if (orderedAccounts.size > 1) {
                                    "ট্যাপ করে এডিট বা ডিলিট করুন • ১ সেকেন্ড চেপে ধরে টেনে সাজান"
                                } else {
                                    "ট্যাপ করে অ্যাকাউন্ট এডিট বা ডিলিট করুন"
                                }
                            } else {
                                if (orderedAccounts.size > 1) {
                                    "Tap a card to edit or delete • Hold 1s & drag to reorder"
                                } else {
                                    "Tap a card to edit or delete"
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = crystal.mutedText
                        )
                    }
                }
            }

            items(orderedAccounts, key = { it.id }) { account ->
                val isDragging = draggedAccountId == account.id
                DraggableInteractiveAccountCard(
                    account = account,
                    language = language,
                    strings = strings,
                    earnedProfit = investmentProfitByAccountId[account.id] ?: 0.0,
                    isDragging = isDragging,
                    dragOffsetY = if (isDragging) dragOffsetY else 0f,
                    canReorder = orderedAccounts.size > 1,
                    onMeasuredHeight = { heightPx -> cardHeightsPx[account.id] = heightPx },
                    onCardTap = {
                        haptics.trigger(HapticStyle.LIGHT_TAP)
                        selectedAccountForAction = account
                    },
                    onDragStart = { handleDragStart(account.id) },
                    onDragDelta = { dy -> handleDragDelta(account.id, dy) },
                    onDragEnd = { handleDragEnd() }
                )
            }
        }
    }

    // Account Action Menu Modal (opened on normal single click/tap of any account card)
    selectedAccountForAction?.let { account ->
        val resolvedName = AccountNameResolver.resolveAccountName(account, language)
        AlertDialog(
            onDismissRequest = { selectedAccountForAction = null },
            containerColor = if (crystal.isDark) Color(0xFF161C2B) else MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = resolvedName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val resolvedProvider = AccountNameResolver.resolveBankOrProvider(account, language)
                    Text(
                        text = buildString {
                            if (resolvedProvider.isNotBlank()) {
                                append(resolvedProvider)
                                append(" • ")
                            }
                            append(BdtFormatter.formatBalance(account.balance, account.currencyCode, language))
                            if (account.hasActiveMultiCurrency) {
                                append(" • ")
                                append(
                                    BdtFormatter.formatBalance(
                                        account.secondaryBalance,
                                        account.effectiveSecondaryCurrencyCode,
                                        language
                                    )
                                )
                            }
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = crystal.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_action_modal")
                ) {
                    Surface(
                        onClick = {
                            haptics.trigger(HapticStyle.LIGHT_TAP)
                            selectedAccountForAction = null
                            pendingAccountProtectedAction = account to ProtectedTransactionAction.EDIT
                        },
                        shape = RoundedCornerShape(13.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.16f else 0.08f),
                        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("account_action_edit_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.24f else 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = if (isBn) "সম্পাদনা করুন" else "Edit",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            haptics.trigger(HapticStyle.WARNING)
                            selectedAccountForAction = null
                            pendingAccountProtectedAction = account to ProtectedTransactionAction.DELETE
                        },
                        shape = RoundedCornerShape(13.dp),
                        color = Color(0xFFDC2626).copy(alpha = if (crystal.isDark) 0.15f else 0.07f),
                        border = BorderStroke(0.9.dp, Color(0xFFEF4444).copy(alpha = 0.32f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("account_action_delete_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFDC2626).copy(alpha = if (crystal.isDark) 0.24f else 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = null,
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = if (isBn) "মুছে ফেলুন" else "Delete",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFFEF4444)
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = {
                        haptics.trigger(HapticStyle.LIGHT_TAP)
                        selectedAccountForAction = null
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("account_action_cancel_button")
                ) {
                    Text(strings.cancel, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    // Security Verification (Fingerprint/Biometric or PIN) + 3-Second Circular Hold for Account Edit / Delete
    pendingAccountProtectedAction?.let { (account, protectedAction) ->
        val resolvedName = AccountNameResolver.resolveAccountName(account, language)
        val formattedBalance = BdtFormatter.formatBalance(account.balance, account.currencyCode, language)
        TransactionActionSecurityDialog(
            action = protectedAction,
            txSummaryTitle = resolvedName,
            txFormattedAmount = formattedBalance,
            prefs = prefs,
            language = language,
            strings = strings,
            entityType = ProtectedEntityType.ACCOUNT,
            biometricCapabilityOverride = biometricCapabilityOverride,
            biometricAuthenticatorOverride = biometricAuthenticatorOverride,
            onConfirmed = {
                pendingAccountProtectedAction = null
                when (protectedAction) {
                    ProtectedTransactionAction.EDIT -> onEditAccount(account)
                    ProtectedTransactionAction.DELETE -> onDeleteAccount(account.id)
                }
            },
            onDismiss = {
                pendingAccountProtectedAction = null
            }
        )
    }
}

@Composable
private fun DraggableInteractiveAccountCard(
    account: AccountEntity,
    language: AppLanguage,
    strings: AppStrings,
    earnedProfit: Double,
    isDragging: Boolean,
    dragOffsetY: Float,
    canReorder: Boolean,
    onMeasuredHeight: (Int) -> Unit,
    onCardTap: () -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val isBn = language == AppLanguage.BN
    val latestOnCardTap by rememberUpdatedState(onCardTap)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragDelta by rememberUpdatedState(onDragDelta)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestCanReorder by rememberUpdatedState(canReorder)

    val cardScale by animateFloatAsState(
        targetValue = if (isDragging) 1.025f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "accountDragScale"
    )
    val cardElevation by animateDpAsState(
        targetValue = if (isDragging) 26.dp else 18.dp,
        label = "accountDragElevation"
    )
    val dragBorderColor by animateColorAsState(
        targetValue = if (isDragging) primary else Color.Transparent,
        label = "accountDragBorder"
    )

    val cardShape = RoundedCornerShape(StandardCardMetrics.CORNER_RADIUS)

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
    Box(
        modifier = Modifier
            .widthIn(max = StandardCardMetrics.MAX_CARD_WIDTH)
            .fillMaxWidth()
            .zIndex(if (isDragging) 12f else 0f)
            .graphicsLayer {
                translationY = dragOffsetY
                scaleX = cardScale
                scaleY = cardScale
            }
            .onSizeChanged { onMeasuredHeight(it.height) }
            .semantics {
                onClick(label = if (isBn) "অ্যাকাউন্ট অপশন খুলুন" else "Open account options") {
                    latestOnCardTap()
                    true
                }
            }
            .pointerInput(account.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startUptime = down.uptimeMillis
                    var timedOutForReorder = false
                    var releasedAsTap = false
                    var pendingFirstDragDeltaY = 0f

                    while (true) {
                        val currentChange = currentEvent.changes.firstOrNull { it.id == down.id }
                        val elapsed = (currentChange?.uptimeMillis ?: startUptime) - startUptime
                        val remaining = ACCOUNT_REORDER_LONG_PRESS_MS - elapsed
                        if (remaining <= 0L) {
                            timedOutForReorder = true
                            break
                        }

                        val event = withTimeoutOrNull(remaining) {
                            awaitPointerEvent(PointerEventPass.Main)
                        }
                        if (event == null) {
                            timedOutForReorder = true
                            break
                        }

                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            if (change != null &&
                                !change.isConsumed &&
                                (change.position - down.position).getDistance() <= viewConfiguration.touchSlop
                            ) {
                                releasedAsTap = true
                            }
                            break
                        }

                        if (change.uptimeMillis - startUptime >= ACCOUNT_REORDER_LONG_PRESS_MS) {
                            timedOutForReorder = true
                            if (latestCanReorder) {
                                pendingFirstDragDeltaY = change.positionChange().y
                                change.consume()
                            }
                            break
                        }

                        if (change.isConsumed ||
                            (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                        ) {
                            // User is scrolling the list normally — yield immediately without conflict
                            break
                        }
                    }

                    if (releasedAsTap) {
                        latestOnCardTap()
                        return@awaitEachGesture
                    }

                    if (timedOutForReorder && latestCanReorder) {
                        latestOnDragStart()
                        if (pendingFirstDragDeltaY != 0f) {
                            latestOnDragDelta(pendingFirstDragDeltaY)
                        }
                        try {
                            while (true) {
                                val dragEvent = awaitPointerEvent(PointerEventPass.Main)
                                val change = dragEvent.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) {
                                    break
                                }
                                val deltaY = change.positionChange().y
                                change.consume()
                                if (deltaY != 0f) {
                                    latestOnDragDelta(deltaY)
                                }
                            }
                        } finally {
                            latestOnDragEnd()
                        }
                    }
                }
            }
            .border(
                width = if (isDragging) 2.dp else 0.dp,
                color = dragBorderColor,
                shape = cardShape
            )
            .testTag("account_card_${account.id}")
    ) {
        AccountVisualCard(
            account = account,
            language = language,
            strings = strings,
            elevation = cardElevation,
            earnedProfit = earnedProfit,
            onClick = null
        )

        AnimatedVisibility(
            visible = isDragging,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = CircleShape,
                border = BorderStroke(1.dp, primary.copy(alpha = 0.75f)),
                modifier = Modifier.testTag("account_card_dragging_badge_${account.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.DragIndicator,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isBn) "টেনে উপরে-নিচে সাজান" else "Drag up or down to reorder",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }
    }
    }
}

@Composable
fun NetWorthHeaderCard(
    netWorth: NetWorthSummary,
    language: AppLanguage,
    strings: AppStrings,
    mainCurrencyCode: String = "BDT",
    secondaryCurrencyCode: String = "",
    marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference(),
    currencyBreakdowns: List<Pair<AppCurrency, Double>> = emptyList(),
    investedByCurrency: List<Pair<AppCurrency, Double>> = emptyList()
) {
    val crystal = LocalCrystalColors.current
    val mainCur = AppCurrency.fromCode(mainCurrencyCode)
    val secCur = AppCurrency.fromCodeOrNull(secondaryCurrencyCode)?.takeIf { it != mainCur }
    val animatedAssetRatio by animateFloatAsState(
        targetValue = netWorth.assetRatio,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "netWorthRatio"
    )

    CrystalCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = true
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
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.22f else 0.12f),
                shape = RoundedCornerShape(99.dp)
            ) {
                Text(
                    text = mainCur.shortBadge(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        CurrencyAmountText(
            amount = netWorth.netWorth,
            currencyCode = mainCur.code,
            language = language,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold
            ),
            isBalance = true,
            bdtFontScale = 0.84f,
            minFontSize = 16.sp,
            modifier = Modifier.fillMaxWidth()
        )

        if (secCur != null) {
            Spacer(modifier = Modifier.height(6.dp))
            val secNetWorth = marketSnapshot.convertCurrencyCode(netWorth.netWorth, mainCur.code, secCur.code)
            Surface(
                color = if (crystal.isDark) crystal.glassSurface else crystal.glassSurfaceElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, crystal.glassBorder)
            ) {
                CurrencyAmountText(
                    amount = secNetWorth,
                    currencyCode = secCur.code,
                    language = language,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    isBalance = true,
                    prefix = "≈ ${secCur.flag} ",
                    colorOverride = if (secCur == AppCurrency.KWD) crystal.kwdNumericInk else MaterialTheme.colorScheme.primary,
                    bdtFontScale = 0.92f,
                    minFontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Visual Green (Assets) vs Red (Liabilities) Ratio Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(CircleShape)
                .background(crystal.liabilityRed.copy(alpha = 0.25f))
        ) {
            if (animatedAssetRatio > 0f) {
                Box(
                    modifier = Modifier
                        .weight(animatedAssetRatio.coerceAtLeast(0.02f))
                        .height(12.dp)
                        .background(crystal.assetGreen)
                )
            }
            val liabilityRatio = (1f - animatedAssetRatio)
            if (liabilityRatio > 0.01f) {
                Box(
                    modifier = Modifier
                        .weight(liabilityRatio.coerceAtLeast(0.02f))
                        .height(12.dp)
                        .background(crystal.liabilityRed)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(crystal.assetGreen)
                    )
                    Text(
                        text = strings.assetsLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = crystal.mutedText
                    )
                }
                CurrencyStyledText(
                    text = BdtFormatter.formatBalance(netWorth.totalAssets, mainCur.code, language),
                    language = language,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                    color = crystal.assetGreen,
                    enforceLtrPairOrder = true
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(crystal.liabilityRed)
                    )
                    Text(
                        text = strings.liabilitiesLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = crystal.mutedText
                    )
                }
                CurrencyStyledText(
                    text = BdtFormatter.formatBalance(netWorth.totalLiabilities, mainCur.code, language),
                    language = language,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                    color = crystal.liabilityRed,
                    enforceLtrPairOrder = true
                )
            }
        }

        if (investedByCurrency.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.16f else 0.09f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("accounts_invested_capital_chip")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BusinessCenter,
                            contentDescription = strings.investedCapitalLabel,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = strings.investedCapitalLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        investedByCurrency.forEach { (cur, ownAmount) ->
                            CurrencyStyledText(
                                text = BdtFormatter.formatBalance(ownAmount, cur.code, language),
                                language = language,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (cur == AppCurrency.KWD) crystal.kwdNumericInk else MaterialTheme.colorScheme.primary,
                                enforceLtrPairOrder = true,
                                modifier = Modifier.testTag("accounts_invested_capital_${cur.code}")
                            )
                        }
                    }
                }
            }
        }

        if (currencyBreakdowns.size > 1) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                currencyBreakdowns.forEach { (cur, totalInCur) ->
                    Surface(
                        color = if (crystal.isDark) crystal.glassSurface else crystal.glassSurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, crystal.glassBorder)
                    ) {
                        CurrencyStyledText(
                            text = "${cur.flag} ${BdtFormatter.formatCurrency(totalInCur, cur.code, language)}",
                            language = language,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            enforceLtrPairOrder = true,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}
