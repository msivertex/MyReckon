package com.example.data.model

import com.example.core.DeviceTimeContext
import com.example.data.local.AccountEntity
import com.example.data.local.CategoryBudgetEntity
import com.example.data.local.LoanEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import java.util.Calendar

/**
 * Native-currency monthly budget snapshot for a single configured/active currency.
 * Never mixes or silently converts amounts from other currencies.
 */
data class CurrencyBudgetSummary(
    val currencyCode: String,
    val spentThisMonth: Double = 0.0,
    val monthlyBudget: Double = 0.0,
    val topCategories: List<CategorySpend> = emptyList()
) {
    val hasBudget: Boolean
        get() = monthlyBudget > 0.0

    val progressRatio: Float
        get() = if (monthlyBudget > 0.0) {
            (spentThisMonth / monthlyBudget).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

    val percentUsed: Int
        get() = if (monthlyBudget > 0.0) {
            ((spentThisMonth / monthlyBudget) * 100.0).toInt().coerceAtLeast(0)
        } else {
            0
        }

    val remaining: Double
        get() = if (monthlyBudget > 0.0) monthlyBudget - spentThisMonth else 0.0
}

/**
 * Native-currency spending control streak snapshot for a single configured/active currency.
 * Today's spend, daily average, and streak days are computed strictly from expenses in [currencyCode].
 */
data class CurrencyStreakSummary(
    val currencyCode: String,
    val todaySpend: Double = 0.0,
    val dailyAverageSpend: Double = 0.0,
    val streakDays: Int = 0,
    val hasExpenseActivity: Boolean = false
) {
    val todayVsAvgRatio: Float
        get() = if (dailyAverageSpend > 0.0) {
            (todaySpend / dailyAverageSpend).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

    val isOverDailyAverage: Boolean
        get() = dailyAverageSpend > 0.0 && todaySpend > dailyAverageSpend
}

/**
 * Native-currency Net Worth, Assets, and Liabilities snapshot for a single active currency.
 * Computes assets (liquid + investment accounts in this currency) and liabilities (credit card
 * balances + unsettled payable dues in this currency) without silent cross-currency distortion.
 */
data class CurrencyNetWorthSummary(
    val currencyCode: String,
    val assets: Double = 0.0,
    val creditCardLiabilities: Double = 0.0,
    val openPayables: Double = 0.0,
    val openReceivables: Double = 0.0
) {
    val liabilities: Double
        get() = (creditCardLiabilities + openPayables).coerceAtLeast(0.0)

    val netWorth: Double
        get() = assets - liabilities

    val assetRatio: Float
        get() {
            val safeAssets = assets.coerceAtLeast(0.0)
            val safeLiabilities = liabilities.coerceAtLeast(0.0)
            val total = safeAssets + safeLiabilities
            return if (total <= 0.0) 1f else (safeAssets / total).toFloat().coerceIn(0f, 1f)
        }
}

/**
 * Encodes and resolves per-currency category budget limits using the existing
 * [CategoryBudgetEntity.categoryName] primary key (`CATEGORY::CURRENCY`) with seamless
 * backwards-compatible fallback to legacy `CATEGORY` rows for the main currency.
 */
object CategoryBudgetKeyCodec {
    private const val DELIMITER = "::"

    private val primaryBuiltInLegacyMap: Map<String, ExpenseCategory> = mapOf(
        "exp_food_dining" to ExpenseCategory.FOOD_DINING,
        "exp_groceries" to ExpenseCategory.GROCERIES,
        "exp_housing_rent" to ExpenseCategory.RENT_UTILITIES,
        "exp_transport" to ExpenseCategory.TRANSPORT,
        "exp_shopping" to ExpenseCategory.SHOPPING,
        "exp_health" to ExpenseCategory.HEALTH,
        "exp_subscriptions" to ExpenseCategory.ENTERTAINMENT,
        "exp_other" to ExpenseCategory.OTHER
    )

    fun primaryLegacyCategoryOrNull(managedCategoryId: String): ExpenseCategory? =
        primaryBuiltInLegacyMap[managedCategoryId]

    fun encode(category: ExpenseCategory, currencyCode: String): String =
        "${category.name}$DELIMITER${AppCurrency.fromCode(currencyCode).code}"

    fun encodeManaged(managedCategoryId: String, currencyCode: String): String {
        val primaryLegacy = primaryLegacyCategoryOrNull(managedCategoryId)
        val normCur = AppCurrency.fromCode(currencyCode).code
        return if (primaryLegacy != null) {
            "${primaryLegacy.name}$DELIMITER$normCur"
        } else {
            "${managedCategoryId.trim()}$DELIMITER$normCur"
        }
    }

    fun resolveLimit(
        categoryBudgets: List<CategoryBudgetEntity>,
        category: ExpenseCategory,
        currencyCode: String,
        mainCurrencyCode: String
    ): Double {
        val normCur = AppCurrency.fromCode(currencyCode).code
        val normMain = AppCurrency.fromCode(mainCurrencyCode).code
        val compositeKey = encode(category, normCur)
        val exact = categoryBudgets.firstOrNull { it.categoryName.equals(compositeKey, ignoreCase = true) }
        if (exact != null) return exact.limitAmount.coerceAtLeast(0.0)
        if (normCur == normMain) {
            val legacy = categoryBudgets.firstOrNull { it.categoryName.equals(category.name, ignoreCase = true) }
            if (legacy != null) return legacy.limitAmount.coerceAtLeast(0.0)
        }
        return 0.0
    }

    fun resolveManagedLimit(
        categoryBudgets: List<CategoryBudgetEntity>,
        managedCategory: ManagedCategoryItem,
        currencyCode: String,
        mainCurrencyCode: String
    ): Double {
        val primaryLegacy = primaryLegacyCategoryOrNull(managedCategory.id)
        if (primaryLegacy != null) {
            return resolveLimit(categoryBudgets, primaryLegacy, currencyCode, mainCurrencyCode)
        }
        val normCur = AppCurrency.fromCode(currencyCode).code
        val compositeKey = encodeManaged(managedCategory.id, normCur)
        val exact = categoryBudgets.firstOrNull { it.categoryName.equals(compositeKey, ignoreCase = true) }
        if (exact != null) return exact.limitAmount.coerceAtLeast(0.0)
        return 0.0
    }
}

/**
 * Dynamically derives active currencies from user settings, wallets/accounts, and recent expenses,
 * and computes per-currency native Monthly Budget & Spending Control Streak summaries with zero
 * cross-currency conversion.
 */
object MultiCurrencyBudgetStreakCalculator {

    private const val THIRTY_DAYS_MILLIS: Long = 30L * 24L * 60L * 60L * 1000L

    /**
     * Resolves all configured/active currencies dynamically in deterministic priority order:
     * 1. Main Currency from app settings
     * 2. Secondary Currency from app settings (if enabled and distinct from Main)
     * 3. Additional active wallet/account currencies (sorted alphabetically)
     * 4. Additional currencies present in current-month or last-30-day expense transactions
     */
    fun resolveActiveCurrencyCodes(
        prefs: UserPrefs,
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity> = emptyList(),
        timeContext: DeviceTimeContext = DeviceTimeContext.current()
    ): List<String> {
        val result = mutableListOf<String>()
        val seen = mutableSetOf<String>()

        val mainCode = AppCurrency.fromCode(prefs.mainCurrencyCode).code
        if (seen.add(mainCode)) {
            result += mainCode
        }

        val secondaryCode = prefs.secondaryCurrency?.code
        if (secondaryCode != null && seen.add(secondaryCode)) {
            result += secondaryCode
        }

        accounts
            .asSequence()
            .map { AppCurrency.fromCode(it.currencyCode).code }
            .filter { it !in seen }
            .distinct()
            .sorted()
            .forEach { code ->
                if (seen.add(code)) result += code
            }

        val activeTz = timeContext.timeZone
        val nowCal = Calendar.getInstance(activeTz).apply { timeInMillis = timeContext.epochMillis }
        val currentMonth = nowCal.get(Calendar.MONTH)
        val currentYear = nowCal.get(Calendar.YEAR)
        val windowStart = timeContext.epochMillis - THIRTY_DAYS_MILLIS

        transactions
            .asSequence()
            .filter { it.type == TransactionType.EXPENSE }
            .filter { tx ->
                if (tx.timestamp >= windowStart) return@filter true
                val txCal = Calendar.getInstance(activeTz).apply { timeInMillis = tx.timestamp }
                txCal.get(Calendar.MONTH) == currentMonth && txCal.get(Calendar.YEAR) == currentYear
            }
            .map { AppCurrency.fromCode(it.currencyCode).code }
            .filter { it !in seen }
            .distinct()
            .sorted()
            .forEach { code ->
                if (seen.add(code)) result += code
            }

        return result
    }

    /**
     * Computes native-currency Monthly Budget summaries for every currency in [activeCurrencyCodes].
     * Expenses in currency A are NEVER converted into currency B.
     */
    fun computeBudgetSummaries(
        activeCurrencyCodes: List<String>,
        prefs: UserPrefs,
        monthTransactions: List<TransactionEntity>,
        loans: List<LoanEntity> = emptyList()
    ): List<CurrencyBudgetSummary> {
        val expensesByCurrency = monthTransactions
            .filter { LoanCategoryCodec.countsAsOrdinaryExpense(it, prefs, loans) }
            .groupBy { AppCurrency.fromCode(it.currencyCode).code }

        return activeCurrencyCodes.map { rawCode ->
            val code = AppCurrency.fromCode(rawCode).code
            val curExpenses = expensesByCurrency[code].orEmpty()
            val spent = curExpenses.sumOf { it.amount.coerceAtLeast(0.0) }
            val budget = prefs.monthlyBudgetFor(code)

            val topCategories = LoanCategoryCodec.aggregateCategorySpend(
                transactions = curExpenses,
                prefs = prefs,
                loans = loans,
                totalBase = spent,
                amountSelector = { it.amount.coerceAtLeast(0.0) }
            ).take(3)

            CurrencyBudgetSummary(
                currencyCode = code,
                spentThisMonth = spent,
                monthlyBudget = budget,
                topCategories = topCategories
            )
        }
    }

    /**
     * Computes native-currency Spending Control Streak summaries for every currency in
     * [activeCurrencyCodes]. Today's spend, daily average, and 30-day streak are strictly isolated
     * per currency so activity in one currency never distorts another currency.
     */
    fun computeStreakSummaries(
        activeCurrencyCodes: List<String>,
        prefs: UserPrefs,
        allTransactions: List<TransactionEntity>,
        monthTransactions: List<TransactionEntity>,
        timeContext: DeviceTimeContext,
        loans: List<LoanEntity> = emptyList()
    ): List<CurrencyStreakSummary> {
        val activeTz = timeContext.timeZone
        val cal = Calendar.getInstance(activeTz).apply { timeInMillis = timeContext.epochMillis }
        val currentDay = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)

        val todayStartCal = Calendar.getInstance(activeTz).apply {
            timeInMillis = timeContext.epochMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayStart = todayStartCal.timeInMillis
        val tomorrowStart = (todayStartCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis

        val allExpensesByCurrency = allTransactions
            .filter { LoanCategoryCodec.countsAsOrdinaryExpense(it, prefs, loans) }
            .groupBy { AppCurrency.fromCode(it.currencyCode).code }

        val monthExpensesByCurrency = monthTransactions
            .filter { LoanCategoryCodec.countsAsOrdinaryExpense(it, prefs, loans) }
            .groupBy { AppCurrency.fromCode(it.currencyCode).code }

        return activeCurrencyCodes.map { rawCode ->
            val code = AppCurrency.fromCode(rawCode).code
            val curAllExpenses = allExpensesByCurrency[code].orEmpty()
            val curMonthExpenses = monthExpensesByCurrency[code].orEmpty()

            val monthSpent = curMonthExpenses.sumOf { it.amount.coerceAtLeast(0.0) }
            val dailyAverage = if (monthSpent > 0.0) monthSpent / currentDay else 0.0
            val todaySpend = curAllExpenses
                .filter { it.timestamp in todayStart until tomorrowStart }
                .sumOf { it.amount.coerceAtLeast(0.0) }

            val curBudget = prefs.monthlyBudgetFor(code)
            val streakDays = if (curAllExpenses.isEmpty()) {
                0
            } else {
                val dayCap = maxOf(dailyAverage * 1.15, curBudget / 30.0)
                var streak = 0
                for (offset in 0..29) {
                    val dayStartCal = Calendar.getInstance(activeTz).apply {
                        timeInMillis = timeContext.epochMillis
                        add(Calendar.DAY_OF_MONTH, -offset)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val dayStart = dayStartCal.timeInMillis
                    val nextDayStart = (dayStartCal.clone() as Calendar).apply {
                        add(Calendar.DAY_OF_MONTH, 1)
                    }.timeInMillis
                    val daySpent = curAllExpenses
                        .filter { it.timestamp in dayStart until nextDayStart }
                        .sumOf { it.amount.coerceAtLeast(0.0) }
                    if (daySpent <= dayCap) {
                        streak++
                    } else {
                        break
                    }
                }
                streak
            }

            CurrencyStreakSummary(
                currencyCode = code,
                todaySpend = todaySpend,
                dailyAverageSpend = dailyAverage,
                streakDays = streakDays,
                hasExpenseActivity = curAllExpenses.isNotEmpty()
            )
        }
    }

    /**
     * Resolves all active currencies for Planning & Dues (Main -> Secondary -> Wallets ->
     * Recent Expenses -> Loans -> Savings Goals) dynamically with zero hardcoding.
     */
    fun resolvePlanActiveCurrencyCodes(
        prefs: UserPrefs,
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity> = emptyList(),
        loans: List<LoanEntity> = emptyList(),
        goals: List<SavingsGoalEntity> = emptyList(),
        timeContext: DeviceTimeContext = DeviceTimeContext.current()
    ): List<String> {
        val base = resolveActiveCurrencyCodes(prefs, accounts, transactions, timeContext)
        val result = base.toMutableList()
        val seen = base.toMutableSet()

        (loans.map { AppCurrency.fromCode(it.currencyCode).code } +
            goals.map { AppCurrency.fromCode(it.currencyCode).code })
            .filter { it !in seen }
            .distinct()
            .sorted()
            .forEach { code ->
                if (seen.add(code)) result += code
            }

        return result
    }

    /**
     * Computes strictly native-currency Net Worth, Assets, and Liabilities summaries for each
     * active currency.
     */
    fun computeNetWorthSummaries(
        activeCurrencyCodes: List<String>,
        accounts: List<AccountEntity>,
        loans: List<LoanEntity>
    ): List<CurrencyNetWorthSummary> {
        val accountsByCurrency = accounts.groupBy { AppCurrency.fromCode(it.currencyCode).code }
        val loansByCurrency = loans.groupBy { AppCurrency.fromCode(it.currencyCode).code }

        return activeCurrencyCodes.map { rawCode ->
            val code = AppCurrency.fromCode(rawCode).code
            val curAccounts = accountsByCurrency[code].orEmpty()
            val curLoans = loansByCurrency[code].orEmpty()

            val assets = curAccounts
                .filter { it.type.isAsset }
                .sumOf { it.balance.coerceAtLeast(0.0) }
            val creditCards = curAccounts
                .filter { it.type == AccountType.CREDIT_CARD }
                .sumOf { it.balance.coerceAtLeast(0.0) }
            val openPayables = curLoans
                .filter { it.loanType == LoanType.I_OWE && !it.isSettled }
                .sumOf { it.remainingAmount }
            val openReceivables = curLoans
                .filter { it.loanType == LoanType.OWED_TO_ME && !it.isSettled }
                .sumOf { it.remainingAmount }

            CurrencyNetWorthSummary(
                currencyCode = code,
                assets = assets,
                creditCardLiabilities = creditCards,
                openPayables = openPayables,
                openReceivables = openReceivables
            )
        }
    }

    /**
     * Groups current-month expenses strictly by native currency code and ExpenseCategory
     * (zero cross-currency conversion).
     */
    fun computeCategorySpentByCurrency(
        monthTransactions: List<TransactionEntity>,
        prefs: UserPrefs = UserPrefs(),
        loans: List<LoanEntity> = emptyList()
    ): Map<String, Map<ExpenseCategory, Double>> {
        return monthTransactions
            .filter { LoanCategoryCodec.countsAsOrdinaryExpense(it, prefs, loans) }
            .groupBy { AppCurrency.fromCode(it.currencyCode).code }
            .mapValues { (_, curTx) ->
                curTx.groupBy { it.category }
                    .mapValues { (_, list) -> list.sumOf { it.amount.coerceAtLeast(0.0) } }
            }
    }
}
