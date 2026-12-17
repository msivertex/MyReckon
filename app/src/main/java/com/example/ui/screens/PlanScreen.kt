package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.core.BiometricCapabilityInfo
import com.example.data.local.LoanEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.market.MarketSnapshot
import com.example.data.model.AppCurrency
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.CategoryBudgetKeyCodec
import com.example.data.model.ExpenseCategory
import com.example.data.model.LoanType
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.MultiCurrencyBudgetStreakCalculator
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.BdtFormatter
import com.example.ui.components.CrystalCard
import com.example.ui.components.CurrencyStyledText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCrystalColors
import com.example.ui.theme.NumericDisplayFontFamily
import com.example.ui.theme.SkyCyanPrimary
import com.example.ui.theme.ThemeContrastEngine
import com.example.ui.viewmodel.MainUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun PlanScreen(
    state: MainUiState,
    strings: AppStrings,
    onOpenAllAccounts: () -> Unit,
    onOpenAddWizard: () -> Unit,
    onEditBudget: () -> Unit,
    onUpsertCategoryBudget: (ExpenseCategory, Double) -> Unit,
    onAddGoal: (String, Double, Long?, Long) -> Unit,
    onFundGoalFromWallet: (SavingsGoalEntity, Double, Long) -> Unit,
    onDeleteGoal: (Long) -> Unit,
    onAddLoan: (String, LoanType, Double, String, Long?) -> Unit,
    onSettleLoan: (LoanEntity, Double, Long) -> Unit,
    onDeleteLoan: (Long) -> Unit,
    onUpsertCategoryBudgetWithCurrency: ((ExpenseCategory, Double, String) -> Unit)? = null,
    onAddGoalWithCurrency: ((String, Double, Long?, Long, String) -> Unit)? = null,
    onAddLoanWithCurrency: ((String, LoanType, Double, String, Long?, String) -> Unit)? = null,
    onUpdateLoan: ((LoanEntity) -> Unit)? = null,
    onSettleLoanOptionalWallet: ((LoanEntity, Double, Long?) -> Unit)? = null,
    marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference(),
    requestedTab: Int? = null,
    onConsumeRequestedTab: () -> Unit = {},
    biometricCapabilityOverride: BiometricCapabilityInfo? = null,
    biometricAuthenticatorOverride: ((BiometricPromptRequest) -> Unit)? = null,
    onUpsertManagedCategoryBudget: ((ManagedCategoryItem, Double, String) -> Unit)? = null
) {
    val crystal = LocalCrystalColors.current
    val lang = state.prefs.language
    val isBn = lang == AppLanguage.BN
    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    val activeCurrencies = remember(
        state.activeCurrencyCodes,
        state.prefs,
        state.accounts,
        state.transactions,
        state.loans,
        state.goals,
        state.deviceTimeContext
    ) {
        if (state.activeCurrencyCodes.isNotEmpty()) {
            state.activeCurrencyCodes
        } else {
            MultiCurrencyBudgetStreakCalculator.resolvePlanActiveCurrencyCodes(
                prefs = state.prefs,
                accounts = state.accounts,
                transactions = state.transactions,
                loans = state.loans,
                goals = state.goals,
                timeContext = state.deviceTimeContext
            )
        }
    }

    val resolvedNetWorthSummaries = remember(
        state.currencyNetWorthSummaries,
        activeCurrencies,
        state.accounts,
        state.loans
    ) {
        if (state.currencyNetWorthSummaries.isNotEmpty()) {
            state.currencyNetWorthSummaries
        } else {
            MultiCurrencyBudgetStreakCalculator.computeNetWorthSummaries(
                activeCurrencyCodes = activeCurrencies,
                accounts = state.accounts,
                loans = state.loans
            )
        }
    }

    val resolvedMonthTransactions = remember(state.transactions, state.deviceTimeContext) {
        val tz = state.deviceTimeContext.timeZone
        val nowCal = Calendar.getInstance(tz).apply { timeInMillis = state.deviceTimeContext.epochMillis }
        val curMonth = nowCal.get(Calendar.MONTH)
        val curYear = nowCal.get(Calendar.YEAR)
        state.transactions.filter { tx ->
            val txCal = Calendar.getInstance(tz).apply { timeInMillis = tx.timestamp }
            txCal.get(Calendar.MONTH) == curMonth && txCal.get(Calendar.YEAR) == curYear
        }
    }

    val resolvedBudgetSummaries = remember(
        state.currencyBudgetSummaries,
        activeCurrencies,
        state.prefs,
        resolvedMonthTransactions
    ) {
        if (state.currencyBudgetSummaries.isNotEmpty()) {
            // Ensure every active currency in Planning is also represented
            val byCode = state.currencyBudgetSummaries.associateBy { it.currencyCode }
            activeCurrencies.map { code ->
                byCode[code] ?: MultiCurrencyBudgetStreakCalculator.computeBudgetSummaries(
                    activeCurrencyCodes = listOf(code),
                    prefs = state.prefs,
                    monthTransactions = resolvedMonthTransactions
                ).first()
            }
        } else {
            MultiCurrencyBudgetStreakCalculator.computeBudgetSummaries(
                activeCurrencyCodes = activeCurrencies,
                prefs = state.prefs,
                monthTransactions = resolvedMonthTransactions
            )
        }
    }

    val resolvedCategorySpentByCurrency = remember(
        state.categorySpentByCurrency,
        resolvedMonthTransactions
    ) {
        if (state.categorySpentByCurrency.isNotEmpty()) {
            state.categorySpentByCurrency
        } else {
            MultiCurrencyBudgetStreakCalculator.computeCategorySpentByCurrency(resolvedMonthTransactions)
        }
    }

    // 3: Net Worth (নিট সম্পদ), 0: Budgets (বাজেট), 1: Savings Goals (সেভিংস লক্ষ্য), 2: Loans & Dues (দেনা-পাওনা)
    var activePlanTab by remember { mutableIntStateOf(requestedTab?.coerceIn(0, 3) ?: 3) }
    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            activePlanTab = requestedTab.coerceIn(0, 3)
            onConsumeRequestedTab()
        }
    }

    // Selected currency for Category-Wise Monthly Budget view (defaults to Main Currency)
    var selectedBudgetCurrency by remember(activeCurrencies) {
        mutableStateOf(activeCurrencies.firstOrNull() ?: state.prefs.mainCurrency.code)
    }
    LaunchedEffect(activeCurrencies) {
        if (selectedBudgetCurrency !in activeCurrencies && activeCurrencies.isNotEmpty()) {
            selectedBudgetCurrency = activeCurrencies.first()
        }
    }

    var selectedGoalCurrencyFilter by remember { mutableStateOf<String?>(null) }
    var showNewGoalDialog by remember { mutableStateOf(false) }
    var fundingGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var pendingGoalDelete by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var editingCatBudget by remember { mutableStateOf<Pair<ManagedCategoryItem, String>?>(null) }
    var pendingProtectedBudgetAction by remember { mutableStateOf<ProtectedBudgetEditRequest?>(null) }
    var showNewLoanDialog by remember { mutableStateOf(false) }
    var editingLoan by remember { mutableStateOf<LoanEntity?>(null) }
    var settlingLoan by remember { mutableStateOf<LoanEntity?>(null) }
    var selectedLoanForAction by remember { mutableStateOf<LoanEntity?>(null) }
    var pendingLoanProtectedAction by remember {
        mutableStateOf<Pair<LoanEntity, ProtectedTransactionAction>?>(null)
    }
    var loanFilterType by remember { mutableStateOf(LoanType.I_OWE) }
    var selectedLoanCurrencyFilter by remember { mutableStateOf<String?>(null) }

    val budgetCategories = remember(
        state.prefs.managedCategoryOverrides,
        state.prefs.deletedCategoryIds,
        state.prefs.categoryOrderExpense,
        state.prefs.categorySortMode,
        state.transactions
    ) {
        BuiltInCategoriesCatalog.orderedMergedFor(
            type = TransactionType.EXPENSE,
            overrides = state.prefs.managedCategoryOverrides,
            deletedIds = state.prefs.deletedCategoryIds,
            savedOrder = state.prefs.categoryOrderExpense,
            sortMode = state.prefs.categorySortMode,
            usageCountProvider = { item -> computeCategoryUsageCount(item, state.transactions) }
        ).filter { it.isActive }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .testTag("plan_lazy_column"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = strings.planTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Top 4-Card Option Switcher: নিট সম্পদ | বাজেট | সেভিংস লক্ষ্য | দেনা-পাওনা
            item {
                val primaryNetWorth = resolvedNetWorthSummaries.firstOrNull()
                val netWorthSubtitle = primaryNetWorth?.let {
                    BdtFormatter.formatCurrency(it.netWorth, it.currencyCode, lang)
                } ?: BdtFormatter.formatCurrency(0.0, state.prefs.mainCurrency.code, lang)

                val primaryBudget = resolvedBudgetSummaries.firstOrNull()
                val budgetSubtitle = primaryBudget?.let {
                    if (it.monthlyBudget > 0.0) {
                        BdtFormatter.formatCurrency(it.monthlyBudget, it.currencyCode, lang)
                    } else if (isBn) {
                        "লক্ষ্য নির্ধারণ করুন"
                    } else {
                        "Set target"
                    }
                } ?: if (isBn) "বাজেট দেখুন" else "View budget"

                val goalsSubtitle = if (isBn) {
                    "${BdtFormatter.formatNumber(state.goals.size, lang)}টি লক্ষ্য"
                } else {
                    "${state.goals.size} goals"
                }
                val openLoansCount = state.loans.count { !it.isSettled }
                val loansSubtitle = if (isBn) {
                    "${BdtFormatter.formatNumber(openLoansCount, lang)}টি বাকি"
                } else {
                    "$openLoansCount open"
                }

                PlanTopOptionCardsGrid(
                    activeTab = activePlanTab,
                    strings = strings,
                    netWorthCaption = netWorthSubtitle,
                    budgetCaption = budgetSubtitle,
                    goalsCaption = goalsSubtitle,
                    loansCaption = loansSubtitle,
                    onSelectTab = { activePlanTab = it }
                )
            }

            when (activePlanTab) {
                3 -> {
                    item {
                        PlanMultiCurrencyNetWorthCard(
                            summaries = resolvedNetWorthSummaries,
                            language = lang,
                            strings = strings
                        )
                    }
                }

                0 -> {
                    item {
                        PlanMultiCurrencyMonthlyBudgetCard(
                            summaries = resolvedBudgetSummaries,
                            language = lang,
                            strings = strings,
                            onEditBudget = {
                                val existingSummary = resolvedBudgetSummaries.firstOrNull { it.monthlyBudget > 0.0 }
                                if (existingSummary != null) {
                                    pendingProtectedBudgetAction = ProtectedBudgetEditRequest(
                                        title = strings.monthlyBudget,
                                        formattedAmount = BdtFormatter.formatCurrency(
                                            existingSummary.monthlyBudget,
                                            existingSummary.currencyCode,
                                            lang
                                        ),
                                        onVerified = onEditBudget
                                    )
                                } else {
                                    onEditBudget()
                                }
                            }
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = strings.categoryBudgetsTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (activeCurrencies.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    activeCurrencies.forEach { code ->
                                        FilterChip(
                                            selected = selectedBudgetCurrency == code,
                                            onClick = { selectedBudgetCurrency = code },
                                            label = {
                                                Text(
                                                    text = code,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                )
                                            },
                                            modifier = Modifier.testTag("plan_budget_currency_chip_$code")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(budgetCategories, key = { "${it.id}_$selectedBudgetCurrency" }) { cat ->
                        val primaryLegacy = CategoryBudgetKeyCodec.primaryLegacyCategoryOrNull(cat.id)
                        val tagKey = primaryLegacy?.name ?: cat.id
                        val accentColor = cat.accentColor
                        val limit = CategoryBudgetKeyCodec.resolveManagedLimit(
                            categoryBudgets = state.categoryBudgets,
                            managedCategory = cat,
                            currencyCode = selectedBudgetCurrency,
                            mainCurrencyCode = state.prefs.mainCurrencyCode
                        )
                        val spent = resolvedMonthTransactions
                            .filter { tx ->
                                if (tx.type != TransactionType.EXPENSE) return@filter false
                                if (AppCurrency.fromCode(tx.currencyCode).code != selectedBudgetCurrency) return@filter false
                                val resolved = com.example.data.model.LoanCategoryCodec.resolveDisplayCategory(
                                    tx = tx,
                                    prefs = state.prefs,
                                    language = lang,
                                    loans = state.loans
                                )
                                when {
                                    resolved.categoryId != null -> resolved.categoryId == cat.id
                                    primaryLegacy != null -> tx.category == primaryLegacy
                                    else -> com.example.localization.CustomLabelLocalizationEngine.matchesAnyLabel(
                                        query = tx.subcategory,
                                        en = cat.en,
                                        bn = cat.bn,
                                        originalLabel = cat.originalLabel,
                                        translations = cat.translations
                                    ) ||
                                        (cat.en.isNotBlank() && tx.title.contains(cat.en, ignoreCase = true)) ||
                                        (cat.bn.isNotBlank() && tx.title.contains(cat.bn, ignoreCase = true)) ||
                                        cat.subcategories.any { sub ->
                                            com.example.localization.CustomLabelLocalizationEngine.matchesAnyLabel(
                                                query = tx.subcategory,
                                                en = sub.en,
                                                bn = sub.bn,
                                                originalLabel = sub.originalLabel,
                                                translations = sub.translations
                                            )
                                        }
                                }
                            }
                            .sumOf { it.amount }
                        val ratio = if (limit > 0.0) (spent / limit).toFloat().coerceIn(0f, 1f) else 0f

                        val triggerCategoryBudgetAction = {
                            if (limit > 0.0) {
                                pendingProtectedBudgetAction = ProtectedBudgetEditRequest(
                                    title = cat.label(lang),
                                    formattedAmount = BdtFormatter.formatCurrency(limit, selectedBudgetCurrency, lang),
                                    onVerified = { editingCatBudget = cat to selectedBudgetCurrency }
                                )
                            } else {
                                editingCatBudget = cat to selectedBudgetCurrency
                            }
                        }

                        CrystalCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("plan_category_budget_card_$tagKey"),
                            onClick = triggerCategoryBudgetAction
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
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(accentColor.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ManagedCategoryIcon(
                                            iconKey = cat.iconKey,
                                            contentDescription = cat.label(lang),
                                            tint = accentColor,
                                            size = 20.dp
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = cat.label(lang),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        CurrencyStyledText(
                                            text = if (limit > 0.0) {
                                                "${BdtFormatter.formatCurrency(spent, selectedBudgetCurrency, lang)} / ${BdtFormatter.formatCurrency(limit, selectedBudgetCurrency, lang)}"
                                            } else {
                                                "${strings.spentLabel}: ${BdtFormatter.formatCurrency(spent, selectedBudgetCurrency, lang)}"
                                            },
                                            language = lang,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = NumericDisplayFontFamily,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = crystal.mutedText,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.testTag("plan_category_budget_amount_$tagKey")
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                TextButton(
                                    onClick = triggerCategoryBudgetAction,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("plan_category_set_limit_$tagKey")
                                ) {
                                    Text(
                                        text = strings.setCategoryBudget,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            if (limit > 0.0) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .background(accentColor.copy(alpha = 0.16f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(ratio)
                                            .height(8.dp)
                                            .clip(CircleShape)
                                            .background(if (spent > limit) crystal.liabilityRed else accentColor)
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    val goalCurrencies = (activeCurrencies + state.goals.map { AppCurrency.fromCode(it.currencyCode).code })
                        .distinct()
                    val filteredGoals = state.goals.filter { goal ->
                        selectedGoalCurrencyFilter == null ||
                            AppCurrency.fromCode(goal.currencyCode).code == selectedGoalCurrencyFilter
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.savingsGoals,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Button(
                                onClick = { showNewGoalDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("plan_add_goal_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(strings.addGoal)
                            }
                        }
                    }

                    if (goalCurrencies.size > 1) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = selectedGoalCurrencyFilter == null,
                                    onClick = { selectedGoalCurrencyFilter = null },
                                    label = { Text(if (isBn) "সব মুদ্রা" else "All Currencies") },
                                    modifier = Modifier.testTag("goals_currency_filter_ALL")
                                )
                                goalCurrencies.forEach { code ->
                                    FilterChip(
                                        selected = selectedGoalCurrencyFilter == code,
                                        onClick = { selectedGoalCurrencyFilter = code },
                                        label = {
                                            Text(
                                                text = code,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        },
                                        modifier = Modifier.testTag("goals_currency_filter_$code")
                                    )
                                }
                            }
                        }
                    }

                    items(filteredGoals, key = { it.id }) { goal ->
                        val goalCurCode = AppCurrency.fromCode(goal.currencyCode).code
                        val ratio = if (goal.targetAmount > 0) {
                            (goal.savedAmount / goal.targetAmount).toFloat().coerceIn(0f, 1f)
                        } else 0f
                        val pct = (ratio * 100).toInt()
                        val animatedRatio by animateFloatAsState(
                            targetValue = ratio,
                            animationSpec = spring(),
                            label = "goalProgress${goal.id}"
                        )
                        val goalColor = Color(goal.colorArgb)

                        CrystalCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("plan_goal_card_${goal.id}")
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
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(goalColor.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.Savings, contentDescription = null, tint = goalColor)
                                    }
                                    Column {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = com.example.localization.CustomLabelLocalizationEngine
                                                    .resolveRawText(goal.name, lang),
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            PlanCurrencyCodePill(
                                                currencyCode = goalCurCode,
                                                accentColor = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        CurrencyStyledText(
                                            text = "${BdtFormatter.formatCurrency(goal.savedAmount, goalCurCode, lang)} / ${BdtFormatter.formatCurrency(goal.targetAmount, goalCurCode, lang)} (${BdtFormatter.formatPercent(pct, lang)})",
                                            language = lang,
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                            color = crystal.mutedText,
                                            modifier = Modifier.testTag("plan_goal_progress_${goal.id}")
                                        )
                                        if (goal.dueDateMillis != null) {
                                            Text(
                                                text = "${strings.dueDateLabel}: ${dateFmt.format(Date(goal.dueDateMillis))}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = crystal.mutedText
                                            )
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = { pendingGoalDelete = goal },
                                    modifier = Modifier.testTag("delete_goal_${goal.id}")
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = strings.deleteAccount, tint = crystal.mutedText)
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(CircleShape)
                                    .background(goalColor.copy(alpha = 0.16f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animatedRatio)
                                        .height(10.dp)
                                        .clip(CircleShape)
                                        .background(goalColor)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            FilledTonalButton(
                                onClick = { fundingGoal = goal },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(strings.fundFromWallet)
                            }
                        }
                    }
                }

                2 -> {
                    val loanSummaries = LoanCurrencyAggregator.computeSummaries(
                        loans = state.loans,
                        mainCurrencyCode = state.prefs.mainCurrencyCode,
                        secondaryCurrencyCode = state.prefs.secondaryCurrencyCode,
                        extraActiveCurrencyCodes = activeCurrencies
                    )
                    val filterCurrencies = (activeCurrencies + state.loans.map { AppCurrency.fromCode(it.currencyCode).code })
                        .distinct()
                        .map { AppCurrency.fromCode(it) }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.loansTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Button(
                                onClick = {
                                    editingLoan = null
                                    showNewLoanDialog = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("add_loan_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(strings.addLoan)
                            }
                        }
                    }

                    // Per-Currency Summary Card (dynamically separates all active currencies with zero-state)
                    item {
                        LoansMultiCurrencySummaryCard(
                            summaries = loanSummaries,
                            hasAnyLoans = state.loans.isNotEmpty(),
                            language = lang,
                            strings = strings
                        )
                    }

                    // Payable / Receivable Filter Chips
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = loanFilterType == LoanType.I_OWE,
                                onClick = { loanFilterType = LoanType.I_OWE },
                                label = { Text(strings.moneyIOwe) },
                                modifier = Modifier.testTag("loans_filter_i_owe")
                            )
                            FilterChip(
                                selected = loanFilterType == LoanType.OWED_TO_ME,
                                onClick = { loanFilterType = LoanType.OWED_TO_ME },
                                label = { Text(strings.moneyOwedToMe) },
                                modifier = Modifier.testTag("loans_filter_owed_to_me")
                            )
                        }
                    }

                    // Currency Filter Chips across all active currencies when 2+ currencies are configured
                    if (filterCurrencies.size > 1) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = selectedLoanCurrencyFilter == null,
                                    onClick = { selectedLoanCurrencyFilter = null },
                                    label = { Text(if (isBn) "সব মুদ্রা" else "All Currencies") },
                                    modifier = Modifier.testTag("loans_currency_filter_ALL")
                                )
                                filterCurrencies.forEach { cur ->
                                    FilterChip(
                                        selected = selectedLoanCurrencyFilter == cur.code,
                                        onClick = { selectedLoanCurrencyFilter = cur.code },
                                        label = {
                                            Text(
                                                text = cur.cleanBadgeLabel(),
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        },
                                        modifier = Modifier.testTag("loans_currency_filter_${cur.code}")
                                    )
                                }
                            }
                        }
                    }

                    val filteredLoans = state.loans.filter { loan ->
                        loan.loanType == loanFilterType &&
                            (selectedLoanCurrencyFilter == null ||
                                loan.currencyCode.equals(selectedLoanCurrencyFilter, ignoreCase = true))
                    }
                    items(filteredLoans, key = { it.id }) { loan ->
                        LoanCurrencyEntryCard(
                            loan = loan,
                            language = lang,
                            strings = strings,
                            dateFormatter = dateFmt,
                            onCardClick = { selectedLoanForAction = loan },
                            onSettle = { settlingLoan = loan }
                        )
                    }
                }
            }
        }
    }

    // Dialog: New Multi-Currency Savings Goal with Due Date
    if (showNewGoalDialog) {
        var goalName by remember { mutableStateOf("") }
        var targetText by remember { mutableStateOf("") }
        var dueMillis by remember { mutableStateOf<Long?>(null) }
        var chosenGoalCurrency by remember(activeCurrencies) {
            mutableStateOf(
                selectedGoalCurrencyFilter?.takeIf { it in activeCurrencies }
                    ?: activeCurrencies.firstOrNull()
                    ?: state.prefs.mainCurrency.code
            )
        }

        AlertDialog(
            onDismissRequest = { showNewGoalDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 420.dp)
                .testTag("plan_new_goal_dialog"),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text(strings.addGoal) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (activeCurrencies.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            activeCurrencies.forEach { code ->
                                FilterChip(
                                    selected = chosenGoalCurrency == code,
                                    onClick = { chosenGoalCurrency = code },
                                    label = {
                                        Text(
                                            text = code,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    },
                                    modifier = Modifier.testTag("plan_goal_currency_chip_$code")
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = goalName,
                        onValueChange = { goalName = it },
                        label = { Text(strings.goalNameHint) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("plan_goal_name_input")
                    )
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = sanitizeDecimalText(it) },
                        label = { Text("${strings.targetAmountHint} ($chosenGoalCurrency)") },
                        prefix = {
                            Text(
                                text = "$chosenGoalCurrency ",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("plan_goal_target_input")
                    )
                    OutlinedButton(
                        onClick = {
                            val cal = Calendar.getInstance()
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    cal.set(y, m, d)
                                    dueMillis = cal.timeInMillis
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            dueMillis?.let { "${strings.dueDateLabel}: ${dateFmt.format(Date(it))}" }
                                ?: "${strings.dueDateLabel} (${strings.pickDateLabel})"
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = targetText.toDoubleOrNull() ?: 0.0
                        if (goalName.isNotBlank() && target > 0.0) {
                            val colorArgb = SkyCyanPrimary.toArgb().toLong() and 0xFFFFFFFFL
                            if (onAddGoalWithCurrency != null) {
                                onAddGoalWithCurrency(goalName, target, dueMillis, colorArgb, chosenGoalCurrency)
                            } else {
                                onAddGoal(goalName, target, dueMillis, colorArgb)
                            }
                            showNewGoalDialog = false
                        }
                    },
                    modifier = Modifier.testTag("plan_goal_save_button")
                ) {
                    Text(strings.saveChanges)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewGoalDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    // Dialog: Fund Savings Goal from Wallet (currency-aware)
    fundingGoal?.let { goal ->
        val goalCurCode = AppCurrency.fromCode(goal.currencyCode).code
        val prioritizedWallets = remember(state.accounts, goalCurCode) {
            state.accounts.sortedByDescending {
                AppCurrency.fromCode(it.currencyCode).code == goalCurCode
            }
        }
        var amountText by remember(goal.id) { mutableStateOf("") }
        var chosenWalletId by remember(prioritizedWallets, goal.id) {
            mutableLongStateOf(prioritizedWallets.firstOrNull()?.id ?: 0L)
        }
        val amt = amountText.toDoubleOrNull() ?: 0.0
        val selectedWallet = prioritizedWallets.firstOrNull { it.id == chosenWalletId }
        val walletCurCode = selectedWallet?.let { AppCurrency.fromCode(it.currencyCode).code } ?: goalCurCode
        val walletDebitAmount = if (selectedWallet != null && walletCurCode != goalCurCode && amt > 0.0) {
            marketSnapshot.convertCurrencyCode(amt, goalCurCode, walletCurCode)
        } else {
            amt
        }
        val isInsufficientGoalBalance = com.example.data.model.AccountBalanceGuard.isInsufficientForDeduction(
            selectedWallet,
            walletDebitAmount
        )

        AlertDialog(
            onDismissRequest = { fundingGoal = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 420.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            title = {
                val localizedGoalName = com.example.localization.CustomLabelLocalizationEngine
                    .resolveRawText(goal.name, lang)
                Text("${strings.fundGoalTitle}: $localizedGoalName")
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = sanitizeDecimalText(it) },
                        label = { Text("${strings.amountLabel} ($goalCurCode)") },
                        prefix = {
                            Text(
                                text = "$goalCurCode ",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(strings.selectWalletLabel, style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        prioritizedWallets.forEach { acc ->
                            val walletLabel = com.example.data.model.AccountNameResolver.resolveWalletDisplayLabel(
                                account = acc,
                                allAccounts = state.accounts,
                                language = lang,
                                profileUserName = state.prefs.userName
                            )
                            FilterChip(
                                selected = chosenWalletId == acc.id,
                                onClick = { chosenWalletId = acc.id },
                                label = { Text("$walletLabel (${BdtFormatter.formatBalance(acc.balance, acc.currencyCode, lang)})") }
                            )
                        }
                    }
                    if (selectedWallet != null && walletCurCode != goalCurCode && amt > 0.0) {
                        Text(
                            text = if (isBn) {
                                "ওয়ালেট থেকে কাটা হবে: ≈ ${BdtFormatter.formatCurrency(walletDebitAmount, walletCurCode, lang)}"
                            } else {
                                "Wallet debit: ≈ ${BdtFormatter.formatCurrency(walletDebitAmount, walletCurCode, lang)}"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (isInsufficientGoalBalance && selectedWallet != null) {
                        Surface(
                            color = crystal.liabilityRedBg,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, crystal.liabilityRed.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("goal_fund_insufficient_balance_error")
                        ) {
                            Text(
                                text = com.example.data.model.AccountBalanceGuard.insufficientBalanceMessage(
                                    account = selectedWallet,
                                    requestedAmount = walletDebitAmount,
                                    language = lang
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = crystal.liabilityRed,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (amt > 0.0 && chosenWalletId > 0L && !isInsufficientGoalBalance) {
                            onFundGoalFromWallet(goal, amt, chosenWalletId)
                            fundingGoal = null
                        }
                    },
                    enabled = amt > 0.0 && chosenWalletId > 0L && !isInsufficientGoalBalance
                ) { Text(strings.saveChanges) }
            },
            dismissButton = {
                TextButton(onClick = { fundingGoal = null }) { Text(strings.cancel) }
            }
        )
    }

    // Dialog: Set Category-Wise Budget for Selected Active Currency
    editingCatBudget?.let { (cat, currencyCode) ->
        val primaryLegacy = CategoryBudgetKeyCodec.primaryLegacyCategoryOrNull(cat.id)
        val existingLimit = CategoryBudgetKeyCodec.resolveManagedLimit(
            categoryBudgets = state.categoryBudgets,
            managedCategory = cat,
            currencyCode = currencyCode,
            mainCurrencyCode = state.prefs.mainCurrencyCode
        )
        var limitText by remember(cat.id, currencyCode, existingLimit) {
            mutableStateOf(formatCategoryLimitInput(existingLimit, currencyCode))
        }
        val cur = remember(currencyCode) { AppCurrency.fromCode(currencyCode) }

        AlertDialog(
            onDismissRequest = { editingCatBudget = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 420.dp)
                .testTag("category_budget_limit_dialog"),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = cat.label(lang),
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    PlanCurrencyCodePill(
                        currencyCode = cur.code,
                        accentColor = MaterialTheme.colorScheme.primary
                    )
                }
            },
            text = {
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = sanitizeDecimalText(it) },
                    label = { Text("${strings.monthlyBudget} (${cur.code})") },
                    placeholder = {
                        Text(
                            text = if (cur.code.equals("KWD", ignoreCase = true)) "0.000" else "0",
                            color = crystal.mutedText.copy(alpha = 0.7f)
                        )
                    },
                    prefix = {
                        Text(
                            text = "${cur.code} ",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_budget_limit_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = limitText.trim()
                        val lim = if (trimmed.isEmpty()) 0.0 else (trimmed.toDoubleOrNull()?.coerceAtLeast(0.0) ?: -1.0)
                        if (lim >= 0.0) {
                            when {
                                onUpsertManagedCategoryBudget != null ->
                                    onUpsertManagedCategoryBudget(cat, lim, cur.code)
                                primaryLegacy != null && onUpsertCategoryBudgetWithCurrency != null ->
                                    onUpsertCategoryBudgetWithCurrency(primaryLegacy, lim, cur.code)
                                primaryLegacy != null ->
                                    onUpsertCategoryBudget(primaryLegacy, lim)
                                else -> {
                                    val fallbackCat = cat.legacyCategory ?: ExpenseCategory.OTHER
                                    if (onUpsertCategoryBudgetWithCurrency != null) {
                                        onUpsertCategoryBudgetWithCurrency(fallbackCat, lim, cur.code)
                                    } else {
                                        onUpsertCategoryBudget(fallbackCat, lim)
                                    }
                                }
                            }
                            editingCatBudget = null
                        }
                    },
                    modifier = Modifier.testTag("category_budget_save_button")
                ) { Text(strings.saveChanges) }
            },
            dismissButton = {
                TextButton(onClick = { editingCatBudget = null }) { Text(strings.cancel) }
            }
        )
    }

    // Dialog: Add or Edit Multi-Currency Loan / Due Entry
    if (showNewLoanDialog) {
        LoanEditorDialog(
            existingLoan = editingLoan,
            initialType = loanFilterType,
            mainCurrencyCode = state.prefs.mainCurrencyCode,
            secondaryCurrencyCode = state.prefs.secondaryCurrencyCode,
            marketSnapshot = marketSnapshot,
            language = lang,
            strings = strings,
            dateFormatter = dateFmt,
            onSaveNew = { person, type, amt, note, dueMillis, currencyCode ->
                if (onAddLoanWithCurrency != null) {
                    onAddLoanWithCurrency(person, type, amt, note, dueMillis, currencyCode)
                } else {
                    onAddLoan(person, type, amt, note, dueMillis)
                }
                loanFilterType = type
                showNewLoanDialog = false
                editingLoan = null
            },
            onSaveEdit = { updated ->
                onUpdateLoan?.invoke(updated)
                loanFilterType = updated.loanType
                showNewLoanDialog = false
                editingLoan = null
            },
            onDismiss = {
                showNewLoanDialog = false
                editingLoan = null
            }
        )
    }

    // Dialog: Multi-Currency Partial or Full Loan Settlement
    settlingLoan?.let { loan ->
        LoanSettlementDialog(
            loan = loan,
            accounts = state.accounts,
            marketSnapshot = marketSnapshot,
            language = lang,
            strings = strings,
            onConfirmSettle = { targetLoan, amt, walletId ->
                if (onSettleLoanOptionalWallet != null) {
                    onSettleLoanOptionalWallet(targetLoan, amt, walletId)
                } else if (walletId != null && walletId > 0L) {
                    onSettleLoan(targetLoan, amt, walletId)
                }
                settlingLoan = null
            },
            onDismiss = { settlingLoan = null }
        )
    }

    // Dialog: Clean compact Edit / Delete action sheet on Dues card tap
    selectedLoanForAction?.let { loan ->
        LoanEntryActionDialog(
            loan = loan,
            language = lang,
            strings = strings,
            dateFormatter = dateFmt,
            onEditClick = {
                selectedLoanForAction = null
                pendingLoanProtectedAction = loan to ProtectedTransactionAction.EDIT
            },
            onDeleteClick = {
                selectedLoanForAction = null
                pendingLoanProtectedAction = loan to ProtectedTransactionAction.DELETE
            },
            onDismiss = { selectedLoanForAction = null }
        )
    }

    // Security Verification (Device Security or App PIN/Password) + 3-Second Circular Hold for Dues Edit / Delete
    pendingLoanProtectedAction?.let { (loan, protectedAction) ->
        val loanCurrency = AppCurrency.fromCode(loan.currencyCode)
        val formattedAmt = formatLoanCurrencyAmount(loan.remainingAmount, loanCurrency.code, lang)
        TransactionActionSecurityDialog(
            action = protectedAction,
            txSummaryTitle = loan.personName,
            txFormattedAmount = formattedAmt,
            prefs = state.prefs,
            language = lang,
            strings = strings,
            entityType = ProtectedEntityType.DUE_ENTRY,
            biometricCapabilityOverride = biometricCapabilityOverride,
            biometricAuthenticatorOverride = biometricAuthenticatorOverride,
            onConfirmed = {
                pendingLoanProtectedAction = null
                when (protectedAction) {
                    ProtectedTransactionAction.EDIT -> {
                        editingLoan = loan
                        showNewLoanDialog = true
                    }
                    ProtectedTransactionAction.DELETE -> {
                        onDeleteLoan(loan.id)
                    }
                }
            },
            onDismiss = {
                pendingLoanProtectedAction = null
            }
        )
    }

    // Security Verification + 3-Second Circular Hold for Savings Goal Deletion
    pendingGoalDelete?.let { goal ->
        val goalCurCode = AppCurrency.fromCode(goal.currencyCode).code
        val formattedTarget = BdtFormatter.formatCurrency(goal.targetAmount, goalCurCode, lang)
        TransactionActionSecurityDialog(
            action = ProtectedTransactionAction.DELETE,
            txSummaryTitle = com.example.localization.CustomLabelLocalizationEngine
                .resolveRawText(goal.name, lang),
            txFormattedAmount = formattedTarget,
            prefs = state.prefs,
            language = lang,
            strings = strings,
            entityType = ProtectedEntityType.SAVINGS_GOAL,
            biometricCapabilityOverride = biometricCapabilityOverride,
            biometricAuthenticatorOverride = biometricAuthenticatorOverride,
            onConfirmed = {
                pendingGoalDelete = null
                onDeleteGoal(goal.id)
            },
            onDismiss = {
                pendingGoalDelete = null
            }
        )
    }

    // Security Verification + 3-Second Circular Hold for Existing Budget Edits
    pendingProtectedBudgetAction?.let { req ->
        TransactionActionSecurityDialog(
            action = ProtectedTransactionAction.EDIT,
            txSummaryTitle = req.title,
            txFormattedAmount = req.formattedAmount,
            prefs = state.prefs,
            language = lang,
            strings = strings,
            entityType = ProtectedEntityType.BUDGET,
            biometricCapabilityOverride = biometricCapabilityOverride,
            biometricAuthenticatorOverride = biometricAuthenticatorOverride,
            onConfirmed = {
                val callback = req.onVerified
                pendingProtectedBudgetAction = null
                callback()
            },
            onDismiss = {
                pendingProtectedBudgetAction = null
            }
        )
    }
}

private data class ProtectedBudgetEditRequest(
    val title: String,
    val formattedAmount: String,
    val onVerified: () -> Unit
)

private data class PlanOptionCardSpec(
    val index: Int,
    val label: String,
    val caption: String,
    val icon: ImageVector,
    val accentTint: Color,
    val testTag: String
)

@Composable
private fun PlanTopOptionCardsGrid(
    activeTab: Int,
    strings: AppStrings,
    netWorthCaption: String,
    budgetCaption: String,
    goalsCaption: String,
    loansCaption: String,
    onSelectTab: (Int) -> Unit
) {
    val crystal = LocalCrystalColors.current
    val primary = MaterialTheme.colorScheme.primary

    val topRow = listOf(
        PlanOptionCardSpec(
            index = 3,
            label = strings.netWorth,
            caption = netWorthCaption,
            icon = Icons.Filled.AccountBalance,
            accentTint = crystal.assetGreen,
            testTag = "plan_tab_net_worth"
        ),
        PlanOptionCardSpec(
            index = 0,
            label = strings.planTabBudgets,
            caption = budgetCaption,
            icon = Icons.Filled.AccountBalanceWallet,
            accentTint = primary,
            testTag = "plan_tab_budgets"
        )
    )
    val bottomRow = listOf(
        PlanOptionCardSpec(
            index = 1,
            label = strings.planTabGoals,
            caption = goalsCaption,
            icon = Icons.Filled.Savings,
            accentTint = MaterialTheme.colorScheme.secondary,
            testTag = "plan_tab_goals"
        ),
        PlanOptionCardSpec(
            index = 2,
            label = strings.planTabLoans,
            caption = loansCaption,
            icon = Icons.AutoMirrored.Filled.CompareArrows,
            accentTint = crystal.warningAmber,
            testTag = "plan_tab_loans"
        )
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("plan_segmented_switch_bar"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        listOf(topRow, bottomRow).forEach { rowSpecs ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                rowSpecs.forEach { spec ->
                    PlanTopOptionCard(
                        spec = spec,
                        selected = activeTab == spec.index,
                        onClick = { onSelectTab(spec.index) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanTopOptionCard(
    spec: PlanOptionCardSpec,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val crystal = LocalCrystalColors.current
    val primary = MaterialTheme.colorScheme.primary
    val activeContentColor = ThemeContrastEngine.bestOnColor(primary)
    val inactiveSurface = if (crystal.isDark) Color(0xFF141B29) else crystal.glassSurfaceElevated

    val containerColor by animateColorAsState(
        targetValue = if (selected) primary else inactiveSurface,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "planOptionBg_${spec.index}"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            primary
        } else if (crystal.isDark) {
            Color.White.copy(alpha = 0.12f)
        } else {
            crystal.glassBorder
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "planOptionBorder_${spec.index}"
    )
    val elevation by animateDpAsState(
        targetValue = if (selected) 8.dp else 2.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "planOptionElev_${spec.index}"
    )

    val titleColor = if (selected) activeContentColor else MaterialTheme.colorScheme.onSurface
    val captionColor = if (selected) activeContentColor.copy(alpha = 0.86f) else crystal.mutedText
    val iconBadgeBg = if (selected) {
        activeContentColor.copy(alpha = 0.18f)
    } else {
        spec.accentTint.copy(alpha = if (crystal.isDark) 0.22f else 0.14f)
    }
    val iconTint = if (selected) {
        activeContentColor
    } else {
        ThemeContrastEngine.ensureReadableAccent(spec.accentTint, inactiveSurface, minRatio = 3.5)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        shadowElevation = elevation,
        modifier = modifier
            .heightIn(min = 86.dp)
            .clip(RoundedCornerShape(20.dp))
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab
            )
            .testTag(spec.testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(iconBadgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = spec.icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(19.dp)
                    )
                }
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(activeContentColor)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = spec.label,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    ),
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = spec.caption,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = captionColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun sanitizeDecimalText(raw: String): String {
    val sb = StringBuilder()
    var hasDot = false
    for (ch in raw) {
        if (ch.isDigit()) {
            sb.append(ch)
        } else if (ch == '.' && !hasDot) {
            hasDot = true
            sb.append(ch)
        }
    }
    return sb.toString()
}

private fun formatCategoryLimitInput(amount: Double, currencyCode: String): String {
    if (!amount.isFinite() || amount <= 0.0) return ""
    val whole = amount.toLong()
    val hasFrac = kotlin.math.abs(amount - whole.toDouble()) >= 0.0005
    if (!hasFrac) return whole.toString()
    val decimals = if (AppCurrency.fromCode(currencyCode).decimalPlaces == 3) 3 else 2
    return String.format(Locale.US, "%.${decimals}f", amount)
        .trimEnd('0')
        .trimEnd('.')
}
