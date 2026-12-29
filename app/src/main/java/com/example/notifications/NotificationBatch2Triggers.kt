package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.local.AccountEntity
import com.example.data.local.LoanEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import com.example.data.market.MarketSnapshot
import com.example.data.model.AccountType
import com.example.data.model.AppCurrency
import com.example.data.model.LoanCategoryCodec
import com.example.data.model.StartOfWeek
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.BdtFormatter
import com.example.localization.NotificationBatch2Strings
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

data class UnusualSpendDetection(
    val transaction: TransactionEntity,
    val priorCount: Int,
    val medianAmount: Double,
    val ratioToMedian: Double
)

data class PeriodSummaryStats(
    val periodKey: String,
    val startMillis: Long,
    val endMillis: Long,
    val currencyCode: String,
    val totalIncome: Double,
    val totalExpense: Double,
    val netAmount: Double,
    val transactionCount: Int
)

/**
 * Modular Batch 2 notification triggers, evaluators, and local schedulers:
 * - Serial 10: Unusual spend (single expense >= 3x 30-day comparable median with >= 7 prior expenses;
 *   deduped per tx, capped at 1/day, suppressed if another spend alert already fired on the same tx)
 * - Serial 11: Low wallet balance (non-credit liquid/operating wallets; fires once on downward crossing
 *   to/below threshold; re-arms only after rising strictly above threshold)
 * - Serial 12: Savings goal progress (90% near-completion & 100% completion milestones; deduped per
 *   goal+milestone; re-arms only if progress drops back below that milestone)
 * - Serial 13: Weekly & monthly summary (one category/toggle; scheduled via AlarmManager using the
 *   Daily reminder preferred local time; 100% local Room calculation; deduped per period; skips empty periods)
 */
object NotificationBatch2Triggers {

    private const val PREFS_SCHEDULER = "amar_hisab_notif_scheduler_prefs"
    private const val KEY_DEDUP_PREFIX = "dedup_"
    private const val KEY_LOW_WALLET_SEEN_PREFIX = "low_wallet_seen_"
    private const val KEY_LOW_WALLET_IS_LOW_PREFIX = "low_wallet_is_low_"
    private const val KEY_GOAL_FIRED_90_PREFIX = "goal_fired_90_"
    private const val KEY_GOAL_FIRED_100_PREFIX = "goal_fired_100_"

    const val ACTION_WEEKLY_SUMMARY_REMINDER = "com.example.action.WEEKLY_SUMMARY_REMINDER"
    const val ACTION_MONTHLY_SUMMARY_REMINDER = "com.example.action.MONTHLY_SUMMARY_REMINDER"

    private const val REQ_CODE_WEEKLY_SUMMARY = 49501
    private const val REQ_CODE_MONTHLY_SUMMARY = 49502

    internal const val NOTIF_ID_UNUSUAL_SPEND = 58001
    internal const val NOTIF_ID_WEEKLY_SUMMARY = 58002
    internal const val NOTIF_ID_MONTHLY_SUMMARY = 58003
    private const val NOTIF_ID_LOW_WALLET_BASE = 58100
    private const val NOTIF_ID_SAVINGS_GOAL_BASE = 59000

    const val UNUSUAL_SPEND_LOOKBACK_DAYS = 30
    const val UNUSUAL_SPEND_MIN_PRIOR_EXPENSES = 7
    const val UNUSUAL_SPEND_MULTIPLIER = 3.0

    const val SAVINGS_GOAL_NEAR_PCT = 90.0
    const val SAVINGS_GOAL_COMPLETE_PCT = 100.0

    // ---------------------------------------------------------------------------------------------
    // Serial 10: Unusual Spend
    // ---------------------------------------------------------------------------------------------

    /**
     * Pure local detector for a single unusual expense:
     * triggers iff [candidateExpense] is an expense > 0, there are at least 7 prior expenses
     * in the same currency within the preceding 30 days, and [candidateExpense.amount] >= 3x median.
     */
    fun detectUnusualSpend(
        candidateExpense: TransactionEntity,
        allTransactions: List<TransactionEntity>
    ): UnusualSpendDetection? {
        if (!com.example.data.model.LoanCategoryCodec.countsAsOrdinaryExpense(candidateExpense) ||
            candidateExpense.amount <= 0.0
        ) {
            return null
        }
        val candidateCurrency = AppCurrency.fromCode(candidateExpense.currencyCode).code
        val windowEnd = candidateExpense.timestamp
        val windowStart = windowEnd - (UNUSUAL_SPEND_LOOKBACK_DAYS.toLong() * 86_400_000L)

        val priorAmounts = allTransactions
            .asSequence()
            .filter { tx ->
                if (!com.example.data.model.LoanCategoryCodec.countsAsOrdinaryExpense(tx) || tx.amount <= 0.0) {
                    return@filter false
                }
                if (candidateExpense.id > 0L) {
                    if (tx.id == candidateExpense.id) return@filter false
                } else {
                    if (tx === candidateExpense) return@filter false
                }
                if (AppCurrency.fromCode(tx.currencyCode).code != candidateCurrency) return@filter false
                tx.timestamp in windowStart..windowEnd
            }
            .map { it.amount }
            .sorted()
            .toList()

        if (priorAmounts.size < UNUSUAL_SPEND_MIN_PRIOR_EXPENSES) return null

        val mid = priorAmounts.size / 2
        val median = if (priorAmounts.size % 2 == 1) {
            priorAmounts[mid]
        } else {
            (priorAmounts[mid - 1] + priorAmounts[mid]) / 2.0
        }
        if (median <= 0.0) return null

        val ratio = candidateExpense.amount / median
        if (ratio < UNUSUAL_SPEND_MULTIPLIER) return null

        return UnusualSpendDetection(
            transaction = candidateExpense,
            priorCount = priorAmounts.size,
            medianAmount = median,
            ratioToMedian = ratio
        )
    }

    /**
     * Evaluates and posts an Unusual Spend alert for [candidateExpense] when enabled, not
     * suppressed by another spend alert on the same transaction, not already notified for this
     * transaction, and within the 1-per-local-day cap.
     */
    fun evaluateUnusualSpendAlert(
        context: Context,
        prefs: UserPrefs,
        candidateExpense: TransactionEntity?,
        allTransactions: List<TransactionEntity>,
        loans: List<LoanEntity> = emptyList(),
        suppressedByOtherSpendAlert: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        deviceLocale: Locale = Locale.getDefault()
    ): NotificationLogItem? {
        if (!prefs.notifUnusualSpendEnabled || candidateExpense == null || suppressedByOtherSpendAlert) {
            return null
        }

        val detection = detectUnusualSpend(candidateExpense, allTransactions) ?: return null
        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        val dayKey = NotificationTimeCalculator.localDayKey(nowMillis, timeZone)
        val txKey = if (candidateExpense.id > 0L) {
            candidateExpense.id.toString()
        } else {
            "${candidateExpense.timestamp}_${candidateExpense.amount.toLong()}"
        }
        val txDedupKey = "${KEY_DEDUP_PREFIX}unusual_tx_$txKey"
        val dayDedupKey = "${KEY_DEDUP_PREFIX}unusual_day_$dayKey"
        if (store.getBoolean(txDedupKey, false) || store.getBoolean(dayDedupKey, false)) {
            return null
        }
        store.edit()
            .putBoolean(txDedupKey, true)
            .putBoolean(dayDedupKey, true)
            .apply()

        val resolvedLang = NotificationBatch2Strings.resolveLanguage(
            appLanguage = prefs.language,
            hasExplicitAppLanguage = prefs.hasExplicitLanguage,
            deviceLocale = deviceLocale
        )
        val b2 = NotificationBatch2Strings.forLanguage(resolvedLang)
        val amountLabel = BdtFormatter.formatCurrency(
            amount = detection.transaction.amount,
            currencyCode = detection.transaction.currencyCode,
            language = resolvedLang
        )
        val categoryLabel = LoanCategoryCodec.resolveDisplayCategory(
            tx = detection.transaction,
            prefs = prefs,
            language = resolvedLang,
            loans = loans
        ).categoryLabel.ifBlank { detection.transaction.title }

        val title = b2.unusualSpendNotifTitle
        val body = b2.formatUnusualSpendBody(
            amountLabel = amountLabel,
            categoryLabel = categoryLabel
        )

        AmarHisabNotificationManager.ensureChannels(context, resolvedLang)
        AmarHisabNotificationManager.postSystemNotification(
            context = context,
            notificationId = NOTIF_ID_UNUSUAL_SPEND,
            channelId = AmarHisabNotificationManager.CHANNEL_THRESHOLD_ALERTS,
            title = title,
            body = body,
            route = NotificationActionRoute.OPEN_ACTIVITY,
            avatarUrl = prefs.effectiveAvatarUrl
        )
        return NotificationLogItem(
            id = "unusual_spend_${txKey}_$dayKey",
            title = title,
            body = body,
            category = NotificationCategory.UNUSUAL_SPEND,
            route = NotificationActionRoute.OPEN_ACTIVITY,
            timestampMillis = nowMillis,
            isWarning = true
        )
    }

    // ---------------------------------------------------------------------------------------------
    // Serial 11: Low Wallet Balance
    // ---------------------------------------------------------------------------------------------

    fun isLowBalanceEligibleWallet(account: AccountEntity): Boolean =
        account.type != AccountType.CREDIT_CARD && account.type != AccountType.INVESTMENT

    /**
     * Currency-aware sensible default threshold used when the user has not entered a custom
     * low-balance threshold (`prefs.notifLowWalletBalanceThreshold <= 0.0`).
     */
    fun defaultLowBalanceThreshold(currencyCode: String): Double =
        when (AppCurrency.fromCode(currencyCode).code) {
            "KWD", "BHD", "OMR", "JOD" -> 10.0
            "USD", "EUR", "GBP", "CHF", "CAD", "AUD", "NZD", "SGD", "BND" -> 20.0
            "SAR", "AED", "QAR", "MYR", "TRY", "CNY", "ZAR", "PLN", "SEK", "NOK", "DKK", "BRL", "MXN" -> 100.0
            "JPY", "KRW", "CLP", "HUF", "KZT" -> 3000.0
            "IDR", "VND", "UZS", "IRR", "MMK", "LAK", "KHR" -> 100000.0
            else -> 500.0 // BDT, INR, PKR, NPR, LKR, PHP, THB, EGP, etc.
        }

    /**
     * Effective low-wallet threshold for a wallet in [walletCurrencyCode].
     * Uses the user's configured threshold (converted from main currency if needed) when > 0,
     * otherwise falls back to [defaultLowBalanceThreshold].
     */
    fun effectiveLowBalanceThreshold(
        prefs: UserPrefs,
        walletCurrencyCode: String,
        marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference()
    ): Double {
        val normalizedWallet = AppCurrency.fromCode(walletCurrencyCode).code
        val configured = prefs.notifLowWalletBalanceThreshold
        if (configured > 0.0 && configured.isFinite()) {
            val mainCode = AppCurrency.fromCode(prefs.mainCurrencyCode).code
            return if (normalizedWallet == mainCode) {
                configured
            } else {
                marketSnapshot.convertCurrencyCode(configured, mainCode, normalizedWallet)
                    .takeIf { it.isFinite() && it > 0.0 }
                    ?: defaultLowBalanceThreshold(normalizedWallet)
            }
        }
        return defaultLowBalanceThreshold(normalizedWallet)
    }

    /**
     * Evaluates non-credit liquid/operating wallets for downward threshold crossings.
     * - Fires ONCE when a wallet balance crosses DOWN to/below its threshold.
     * - Re-arms ONLY when the wallet balance rises strictly ABOVE its threshold.
     * - Never spams on initial setup of a brand-new low/zero wallet.
     */
    fun evaluateLowWalletBalanceAlerts(
        context: Context,
        prefs: UserPrefs,
        accounts: List<AccountEntity>,
        previousBalancesByAccountId: Map<Long, Double> = emptyMap(),
        marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference(),
        nowMillis: Long = System.currentTimeMillis(),
        deviceLocale: Locale = Locale.getDefault()
    ): List<NotificationLogItem> {
        if (accounts.isEmpty()) return emptyList()

        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        val editor = store.edit()
        val resolvedLang = NotificationBatch2Strings.resolveLanguage(
            appLanguage = prefs.language,
            hasExplicitAppLanguage = prefs.hasExplicitLanguage,
            deviceLocale = deviceLocale
        )
        val b2 = NotificationBatch2Strings.forLanguage(resolvedLang)
        val triggered = mutableListOf<NotificationLogItem>()

        for (account in accounts) {
            if (!isLowBalanceEligibleWallet(account) || account.id <= 0L) continue
            val threshold = effectiveLowBalanceThreshold(prefs, account.currencyCode, marketSnapshot)
            if (threshold <= 0.0) continue

            val seenKey = "$KEY_LOW_WALLET_SEEN_PREFIX${account.id}"
            val isLowKey = "$KEY_LOW_WALLET_IS_LOW_PREFIX${account.id}"
            val wasSeen = store.getBoolean(seenKey, false)
            val wasLow = store.getBoolean(isLowKey, false)
            val previousBalance = previousBalancesByAccountId[account.id]

            if (account.balance > threshold) {
                // Re-arm cleanly once balance rises strictly above threshold
                editor.putBoolean(seenKey, true)
                editor.putBoolean(isLowKey, false)
                continue
            }

            // Current balance is <= threshold
            val crossedDown = (previousBalance != null && previousBalance > threshold) ||
                (wasSeen && !wasLow)

            editor.putBoolean(seenKey, true)
            editor.putBoolean(isLowKey, true)

            if (crossedDown && prefs.notifLowWalletBalanceEnabled) {
                val balanceLabel = BdtFormatter.formatCurrency(
                    amount = account.balance,
                    currencyCode = account.currencyCode,
                    language = resolvedLang
                )
                val title = b2.lowWalletNotifTitle
                val body = b2.formatLowWalletBody(
                    walletName = account.name,
                    balanceLabel = balanceLabel
                )
                val notifId = NOTIF_ID_LOW_WALLET_BASE + (abs(account.id.hashCode()) % 800)
                AmarHisabNotificationManager.ensureChannels(context, resolvedLang)
                AmarHisabNotificationManager.postSystemNotification(
                    context = context,
                    notificationId = notifId,
                    channelId = AmarHisabNotificationManager.CHANNEL_THRESHOLD_ALERTS,
                    title = title,
                    body = body,
                    route = NotificationActionRoute.OPEN_ACCOUNTS,
                    avatarUrl = prefs.effectiveAvatarUrl
                )
                triggered += NotificationLogItem(
                    id = "low_wallet_${account.id}_$nowMillis",
                    title = title,
                    body = body,
                    category = NotificationCategory.LOW_WALLET_BALANCE,
                    route = NotificationActionRoute.OPEN_ACCOUNTS,
                    timestampMillis = nowMillis,
                    isWarning = true
                )
            }
        }

        editor.apply()
        return triggered
    }

    // ---------------------------------------------------------------------------------------------
    // Serial 12: Savings Goal Near (90%) / Complete (100%)
    // ---------------------------------------------------------------------------------------------

    /**
     * Evaluates savings goal progress against 90% (near) and 100% (complete) milestones.
     * - Fires once per goal per milestone.
     * - Re-arms a milestone only if progress drops back strictly below that milestone.
     * - Jumping straight from <90% to >=100% fires only Complete (100%) without double-alerting 90%.
     */
    fun evaluateSavingsGoalAlerts(
        context: Context,
        prefs: UserPrefs,
        goals: List<SavingsGoalEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        deviceLocale: Locale = Locale.getDefault()
    ): List<NotificationLogItem> {
        if (goals.isEmpty()) return emptyList()

        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        val editor = store.edit()
        val resolvedLang = NotificationBatch2Strings.resolveLanguage(
            appLanguage = prefs.language,
            hasExplicitAppLanguage = prefs.hasExplicitLanguage,
            deviceLocale = deviceLocale
        )
        val b2 = NotificationBatch2Strings.forLanguage(resolvedLang)
        val triggered = mutableListOf<NotificationLogItem>()

        for (goal in goals) {
            if (goal.id <= 0L || goal.targetAmount <= 0.0) continue
            val pctExact = (goal.savedAmount / goal.targetAmount) * 100.0
            val pctInt = pctExact.toInt().coerceAtLeast(0)

            val key90 = "$KEY_GOAL_FIRED_90_PREFIX${goal.id}"
            val key100 = "$KEY_GOAL_FIRED_100_PREFIX${goal.id}"
            val fired90 = store.getBoolean(key90, false)
            val fired100 = store.getBoolean(key100, false)

            // Re-arm rules when progress drops below milestone
            if (pctExact < SAVINGS_GOAL_NEAR_PCT) {
                if (fired90) editor.putBoolean(key90, false)
                if (fired100) editor.putBoolean(key100, false)
                continue
            }
            if (pctExact < SAVINGS_GOAL_COMPLETE_PCT && fired100) {
                editor.putBoolean(key100, false)
            }

            val hitComplete = pctExact >= SAVINGS_GOAL_COMPLETE_PCT && !fired100
            val hitNear = pctExact >= SAVINGS_GOAL_NEAR_PCT && pctExact < SAVINGS_GOAL_COMPLETE_PCT && !fired90

            if (hitComplete) {
                editor.putBoolean(key100, true)
                editor.putBoolean(key90, true)
                if (prefs.notifSavingsGoalEnabled) {
                    val displayPct = pctInt.coerceAtLeast(100)
                    val pctLabel = if (resolvedLang == AppLanguage.BN) {
                        BdtFormatter.toBanglaDigits("$displayPct%")
                    } else {
                        "$displayPct%"
                    }
                    val savedLabel = BdtFormatter.formatCurrency(goal.savedAmount, goal.currencyCode, resolvedLang)
                    val targetLabel = BdtFormatter.formatCurrency(goal.targetAmount, goal.currencyCode, resolvedLang)
                    val title = b2.formatSavingsGoalTitle(goal.name, pctLabel, complete = true)
                    val body = b2.formatSavingsGoalBody(savedLabel, targetLabel, complete = true)
                    val notifId = NOTIF_ID_SAVINGS_GOAL_BASE + (abs(goal.id.hashCode()) % 800)
                    AmarHisabNotificationManager.ensureChannels(context, resolvedLang)
                    AmarHisabNotificationManager.postSystemNotification(
                        context = context,
                        notificationId = notifId,
                        channelId = AmarHisabNotificationManager.CHANNEL_THRESHOLD_ALERTS,
                        title = title,
                        body = body,
                        route = NotificationActionRoute.OPEN_PLAN_GOALS,
                        avatarUrl = prefs.effectiveAvatarUrl
                    )
                    triggered += NotificationLogItem(
                        id = "savings_goal_${goal.id}_100_$nowMillis",
                        title = title,
                        body = body,
                        category = NotificationCategory.SAVINGS_GOAL,
                        route = NotificationActionRoute.OPEN_PLAN_GOALS,
                        timestampMillis = nowMillis,
                        isWarning = false
                    )
                }
            } else if (hitNear) {
                editor.putBoolean(key90, true)
                if (prefs.notifSavingsGoalEnabled) {
                    val displayPct = pctInt.coerceIn(90, 99)
                    val pctLabel = if (resolvedLang == AppLanguage.BN) {
                        BdtFormatter.toBanglaDigits("$displayPct%")
                    } else {
                        "$displayPct%"
                    }
                    val savedLabel = BdtFormatter.formatCurrency(goal.savedAmount, goal.currencyCode, resolvedLang)
                    val targetLabel = BdtFormatter.formatCurrency(goal.targetAmount, goal.currencyCode, resolvedLang)
                    val title = b2.formatSavingsGoalTitle(goal.name, pctLabel, complete = false)
                    val body = b2.formatSavingsGoalBody(savedLabel, targetLabel, complete = false)
                    val notifId = NOTIF_ID_SAVINGS_GOAL_BASE + (abs(goal.id.hashCode()) % 800)
                    AmarHisabNotificationManager.ensureChannels(context, resolvedLang)
                    AmarHisabNotificationManager.postSystemNotification(
                        context = context,
                        notificationId = notifId,
                        channelId = AmarHisabNotificationManager.CHANNEL_THRESHOLD_ALERTS,
                        title = title,
                        body = body,
                        route = NotificationActionRoute.OPEN_PLAN_GOALS,
                        avatarUrl = prefs.effectiveAvatarUrl
                    )
                    triggered += NotificationLogItem(
                        id = "savings_goal_${goal.id}_90_$nowMillis",
                        title = title,
                        body = body,
                        category = NotificationCategory.SAVINGS_GOAL,
                        route = NotificationActionRoute.OPEN_PLAN_GOALS,
                        timestampMillis = nowMillis,
                        isWarning = false
                    )
                }
            }
        }

        editor.apply()
        return triggered
    }

    // ---------------------------------------------------------------------------------------------
    // Serial 13: Weekly & Monthly Summary (One Toggle, Local Scheduling & Computation)
    // ---------------------------------------------------------------------------------------------

    /**
     * Computes the next weekly summary alarm trigger timestamp on [startOfWeek] at [hour]:[minute]
     * in [timeZone] strictly after [nowMillis].
     */
    fun computeNextWeeklySummaryTriggerMillis(
        nowMillis: Long,
        startOfWeek: StartOfWeek,
        hour: Int,
        minute: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val currentDow = cal.get(Calendar.DAY_OF_WEEK)
        var daysUntil = (startOfWeek.calendarDay - currentDow + 7) % 7
        if (daysUntil == 0 && cal.timeInMillis <= nowMillis) {
            daysUntil = 7
        }
        if (daysUntil > 0) {
            cal.add(Calendar.DAY_OF_MONTH, daysUntil)
        }
        return cal.timeInMillis
    }

    /**
     * Computes the next monthly summary alarm trigger timestamp on day 1 of the month at
     * [hour]:[minute] in [timeZone] strictly after [nowMillis].
     */
    fun computeNextMonthlySummaryTriggerMillis(
        nowMillis: Long,
        hour: Int,
        minute: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= nowMillis) {
            cal.add(Calendar.MONTH, 1)
            cal.set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.timeInMillis
    }

    /**
     * Schedules (or cancels) both Weekly and Monthly summary alarms using the user's configured
     * Daily notification preferred time (`prefs.notifDailyReminderHour`:`prefs.notifDailyReminderMinute`)
     * in the local timezone.
     */
    fun schedulePeriodicSummaryReminders(
        context: Context,
        alarmManager: AlarmManager,
        prefs: UserPrefs,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        scheduleAlarm: (AlarmManager, Long, PendingIntent) -> Unit
    ) {
        val weeklyPi = buildWeeklySummaryPendingIntent(context)
        val monthlyPi = buildMonthlySummaryPendingIntent(context)

        if (!prefs.notifPeriodicSummaryEnabled) {
            alarmManager.cancel(weeklyPi)
            alarmManager.cancel(monthlyPi)
            return
        }

        val weeklyTrigger = computeNextWeeklySummaryTriggerMillis(
            nowMillis = nowMillis,
            startOfWeek = prefs.startOfWeek,
            hour = prefs.notifDailyReminderHour,
            minute = prefs.notifDailyReminderMinute,
            timeZone = timeZone
        )
        scheduleAlarm(alarmManager, weeklyTrigger, weeklyPi)

        val monthlyTrigger = computeNextMonthlySummaryTriggerMillis(
            nowMillis = nowMillis,
            hour = prefs.notifDailyReminderHour,
            minute = prefs.notifDailyReminderMinute,
            timeZone = timeZone
        )
        scheduleAlarm(alarmManager, monthlyTrigger, monthlyPi)
    }

    /**
     * Computes local income, expense, and net totals for the completed previous 7-day week
     * ending at the start of the current [startOfWeek] week in [timeZone].
     */
    fun computeCompletedPreviousWeekSummary(
        transactions: List<TransactionEntity>,
        mainCurrencyCode: String,
        startOfWeek: StartOfWeek,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference()
    ): PeriodSummaryStats {
        val currentWeekStart = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            val daysSinceStart = (get(Calendar.DAY_OF_WEEK) - startOfWeek.calendarDay + 7) % 7
            add(Calendar.DAY_OF_MONTH, -daysSinceStart)
        }
        val endMillis = currentWeekStart.timeInMillis
        val prevWeekStart = (currentWeekStart.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, -7)
        }
        val startMillis = prevWeekStart.timeInMillis
        val periodKey = NotificationTimeCalculator.localDayKey(startMillis, timeZone)
        return computePeriodSummary(
            transactions = transactions,
            periodKey = periodKey,
            startMillis = startMillis,
            endMillis = endMillis,
            mainCurrencyCode = mainCurrencyCode,
            marketSnapshot = marketSnapshot
        )
    }

    /**
     * Computes local income, expense, and net totals for the completed previous calendar month
     * in [timeZone].
     */
    fun computeCompletedPreviousMonthSummary(
        transactions: List<TransactionEntity>,
        mainCurrencyCode: String,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference()
    ): PeriodSummaryStats {
        val currentMonthStart = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endMillis = currentMonthStart.timeInMillis
        val prevMonthStart = (currentMonthStart.clone() as Calendar).apply {
            add(Calendar.MONTH, -1)
        }
        val startMillis = prevMonthStart.timeInMillis
        val periodKey = NotificationTimeCalculator.localMonthKey(startMillis, timeZone)
        return computePeriodSummary(
            transactions = transactions,
            periodKey = periodKey,
            startMillis = startMillis,
            endMillis = endMillis,
            mainCurrencyCode = mainCurrencyCode,
            marketSnapshot = marketSnapshot
        )
    }

    fun computePeriodSummary(
        transactions: List<TransactionEntity>,
        periodKey: String,
        startMillis: Long,
        endMillis: Long,
        mainCurrencyCode: String,
        marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference()
    ): PeriodSummaryStats {
        val targetCurrency = AppCurrency.fromCode(mainCurrencyCode).code
        var income = 0.0
        var expense = 0.0
        var count = 0

        for (tx in transactions) {
            if (tx.timestamp !in startMillis until endMillis) continue
            if (tx.amount <= 0.0) continue
            when (tx.type) {
                TransactionType.INCOME -> {
                    if (com.example.data.model.LoanCategoryCodec.countsAsOrdinaryIncome(tx)) {
                        income += marketSnapshot.convertCurrencyCode(tx.amount, tx.currencyCode, targetCurrency)
                        count++
                    }
                }
                TransactionType.EXPENSE -> {
                    if (com.example.data.model.LoanCategoryCodec.countsAsOrdinaryExpense(tx)) {
                        expense += marketSnapshot.convertCurrencyCode(tx.amount, tx.currencyCode, targetCurrency)
                        count++
                    }
                }
                TransactionType.TRANSFER -> Unit
            }
        }

        return PeriodSummaryStats(
            periodKey = periodKey,
            startMillis = startMillis,
            endMillis = endMillis,
            currencyCode = targetCurrency,
            totalIncome = income,
            totalExpense = expense,
            netAmount = income - expense,
            transactionCount = count
        )
    }

    fun postWeeklySummaryIfNeeded(
        context: Context,
        prefs: UserPrefs,
        transactions: List<TransactionEntity>,
        marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference(),
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        deviceLocale: Locale = Locale.getDefault()
    ): NotificationLogItem? {
        if (!prefs.notifPeriodicSummaryEnabled || !prefs.hasCompletedWelcome) return null

        val stats = computeCompletedPreviousWeekSummary(
            transactions = transactions,
            mainCurrencyCode = prefs.mainCurrencyCode,
            startOfWeek = prefs.startOfWeek,
            nowMillis = nowMillis,
            timeZone = timeZone,
            marketSnapshot = marketSnapshot
        )
        if (stats.transactionCount <= 0) return null

        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        val dedupKey = "${KEY_DEDUP_PREFIX}weekly_summary_${stats.periodKey}"
        if (store.getBoolean(dedupKey, false)) return null
        store.edit().putBoolean(dedupKey, true).apply()

        val resolvedLang = NotificationBatch2Strings.resolveLanguage(
            appLanguage = prefs.language,
            hasExplicitAppLanguage = prefs.hasExplicitLanguage,
            deviceLocale = deviceLocale
        )
        val b2 = NotificationBatch2Strings.forLanguage(resolvedLang)
        val incomeLabel = BdtFormatter.formatCurrency(stats.totalIncome, stats.currencyCode, resolvedLang)
        val expenseLabel = BdtFormatter.formatCurrency(stats.totalExpense, stats.currencyCode, resolvedLang)
        val netLabel = BdtFormatter.formatCurrency(stats.netAmount, stats.currencyCode, resolvedLang)
        val title = b2.weeklySummaryNotifTitle
        val body = b2.formatSummaryBody(incomeLabel, expenseLabel, netLabel)

        AmarHisabNotificationManager.ensureChannels(context, resolvedLang)
        AmarHisabNotificationManager.postSystemNotification(
            context = context,
            notificationId = NOTIF_ID_WEEKLY_SUMMARY,
            channelId = AmarHisabNotificationManager.CHANNEL_PERIODIC_SUMMARIES,
            title = title,
            body = body,
            route = NotificationActionRoute.OPEN_INSIGHTS_SUMMARY,
            avatarUrl = prefs.effectiveAvatarUrl
        )
        return NotificationLogItem(
            id = "weekly_summary_${stats.periodKey}",
            title = title,
            body = body,
            category = NotificationCategory.PERIODIC_SUMMARY,
            route = NotificationActionRoute.OPEN_INSIGHTS_SUMMARY,
            timestampMillis = nowMillis,
            isWarning = false
        )
    }

    fun postMonthlySummaryIfNeeded(
        context: Context,
        prefs: UserPrefs,
        transactions: List<TransactionEntity>,
        marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference(),
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        deviceLocale: Locale = Locale.getDefault()
    ): NotificationLogItem? {
        if (!prefs.notifPeriodicSummaryEnabled || !prefs.hasCompletedWelcome) return null

        val stats = computeCompletedPreviousMonthSummary(
            transactions = transactions,
            mainCurrencyCode = prefs.mainCurrencyCode,
            nowMillis = nowMillis,
            timeZone = timeZone,
            marketSnapshot = marketSnapshot
        )
        if (stats.transactionCount <= 0) return null

        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        val dedupKey = "${KEY_DEDUP_PREFIX}monthly_summary_${stats.periodKey}"
        if (store.getBoolean(dedupKey, false)) return null
        store.edit().putBoolean(dedupKey, true).apply()

        val resolvedLang = NotificationBatch2Strings.resolveLanguage(
            appLanguage = prefs.language,
            hasExplicitAppLanguage = prefs.hasExplicitLanguage,
            deviceLocale = deviceLocale
        )
        val b2 = NotificationBatch2Strings.forLanguage(resolvedLang)
        val incomeLabel = BdtFormatter.formatCurrency(stats.totalIncome, stats.currencyCode, resolvedLang)
        val expenseLabel = BdtFormatter.formatCurrency(stats.totalExpense, stats.currencyCode, resolvedLang)
        val netLabel = BdtFormatter.formatCurrency(stats.netAmount, stats.currencyCode, resolvedLang)
        val title = b2.monthlySummaryNotifTitle
        val body = b2.formatSummaryBody(incomeLabel, expenseLabel, netLabel)

        AmarHisabNotificationManager.ensureChannels(context, resolvedLang)
        AmarHisabNotificationManager.postSystemNotification(
            context = context,
            notificationId = NOTIF_ID_MONTHLY_SUMMARY,
            channelId = AmarHisabNotificationManager.CHANNEL_PERIODIC_SUMMARIES,
            title = title,
            body = body,
            route = NotificationActionRoute.OPEN_INSIGHTS_SUMMARY,
            avatarUrl = prefs.effectiveAvatarUrl
        )
        return NotificationLogItem(
            id = "monthly_summary_${stats.periodKey}",
            title = title,
            body = body,
            category = NotificationCategory.PERIODIC_SUMMARY,
            route = NotificationActionRoute.OPEN_INSIGHTS_SUMMARY,
            timestampMillis = nowMillis,
            isWarning = false
        )
    }

    /**
     * Missed-alarm catch-up safe for `onAppResumed`: if today is the scheduled start-of-week day
     * or 1st of the month and the daily preferred time has passed, delivers any unsent period
     * summary once (strictly deduped against AlarmManager delivery by identical period keys).
     */
    fun evaluateDuePeriodicSummariesIfNeeded(
        context: Context,
        prefs: UserPrefs,
        transactions: List<TransactionEntity>,
        marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference(),
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        deviceLocale: Locale = Locale.getDefault()
    ): List<NotificationLogItem> {
        if (!prefs.notifPeriodicSummaryEnabled || !prefs.hasCompletedWelcome || transactions.isEmpty()) {
            return emptyList()
        }
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val currentMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val targetMinutes = prefs.notifDailyReminderHour.coerceIn(0, 23) * 60 +
            prefs.notifDailyReminderMinute.coerceIn(0, 59)
        if (currentMinutes < targetMinutes) return emptyList()

        val triggered = mutableListOf<NotificationLogItem>()
        if (cal.get(Calendar.DAY_OF_WEEK) == prefs.startOfWeek.calendarDay) {
            postWeeklySummaryIfNeeded(
                context = context,
                prefs = prefs,
                transactions = transactions,
                marketSnapshot = marketSnapshot,
                nowMillis = nowMillis,
                timeZone = timeZone,
                deviceLocale = deviceLocale
            )?.let { triggered += it }
        }
        if (cal.get(Calendar.DAY_OF_MONTH) == 1) {
            postMonthlySummaryIfNeeded(
                context = context,
                prefs = prefs,
                transactions = transactions,
                marketSnapshot = marketSnapshot,
                nowMillis = nowMillis,
                timeZone = timeZone,
                deviceLocale = deviceLocale
            )?.let { triggered += it }
        }
        return triggered
    }

    internal fun buildWeeklySummaryPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, AmarHisabNotificationReceiver::class.java).apply {
            action = ACTION_WEEKLY_SUMMARY_REMINDER
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_CODE_WEEKLY_SUMMARY,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun buildMonthlySummaryPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, AmarHisabNotificationReceiver::class.java).apply {
            action = ACTION_MONTHLY_SUMMARY_REMINDER
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_CODE_MONTHLY_SUMMARY,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
