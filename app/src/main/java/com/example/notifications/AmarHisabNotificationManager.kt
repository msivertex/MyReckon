package com.example.notifications

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.core.AppUpdateInfo
import com.example.core.DevicePermissionsHelper
import com.example.core.RuntimeAudioAlertMode
import com.example.core.RuntimeEnvironmentInfo
import com.example.data.local.AccountEntity
import com.example.data.local.CategoryBudgetEntity
import com.example.data.local.LoanEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import com.example.data.market.MarketSnapshot
import com.example.data.model.AccountType
import com.example.data.model.LoanType
import com.example.localization.AppLanguage
import com.example.localization.BdtFormatter
import com.example.localization.NotificationBatch1Strings
import com.example.localization.NotificationBatch2Strings
import com.example.localization.NotificationBatch3Strings
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class PersistedVoiceAlertSchedule(
    val enabled: Boolean,
    val nextTriggerAtMillis: Long,
    val hour: Int,
    val minute: Int,
    val timeZoneId: String,
    val languageCode: String,
    val honorificCode: String
)

data class PendingVoiceAlert(
    val dayKey: String,
    val spokenText: String,
    val languageCode: String,
    val honorificCode: String,
    val hourOfDay: Int,
    val createdAtMillis: Long
)

data class ScheduledVoiceAlertOutcome(
    val logEntry: NotificationLogItem?,
    val spokenImmediately: Boolean,
    val deferredForUnlockOrReturn: Boolean
)

data class AdaptiveVoiceAlertPolicy(
    val audioMode: RuntimeAudioAlertMode,
    val useAlarmClockScheduler: Boolean,
    val useForegroundAlarmService: Boolean,
    val deferSpeechWhenBackgroundBlocked: Boolean,
    val deliveryHint: String
)

/**
 * Central Android notification manager and local-timezone scheduler for "আমার হিসাব" (Amar Hisab).
 *
 * Uses native Android AlarmManager (`setExactAndAllowWhileIdle` when permitted, seamlessly falling
 * back to Doze-safe `setAndAllowWhileIdle` without forcing extra permission screens) paired with
 * `TIMEZONE_CHANGED` / `TIME_SET` / `BOOT_COMPLETED` rescheduling and persisted local schedule state.
 */
object AmarHisabNotificationManager {

    private const val TAG = "AmarHisabNotifMgr"

    const val CHANNEL_VOICE_ALERTS = "amar_hisab_voice_alerts_alarm_v2"
    const val CHANNEL_DAILY_REMINDER = "amar_hisab_daily_reminder_high"
    const val CHANNEL_DUES_REMINDERS = "amar_hisab_dues_reminders"
    const val CHANNEL_THRESHOLD_ALERTS = "amar_hisab_threshold_alerts"
    const val CHANNEL_APP_UPDATES = "amar_hisab_app_updates_v1"
    const val CHANNEL_SYNC_ALERTS = "amar_hisab_sync_alerts_v1"
    const val CHANNEL_PERIODIC_SUMMARIES = "amar_hisab_periodic_summaries_v1"
    const val CHANNEL_BACKUP_ALERTS = "amar_hisab_backup_alerts_v1"

    const val ACTION_VOICE_ALERT_REMINDER = "com.example.action.VOICE_ALERT_REMINDER"
    const val ACTION_DAILY_LOGGING_REMINDER = "com.example.action.DAILY_LOGGING_REMINDER"
    const val ACTION_LOAN_DUE_REMINDER = "com.example.action.LOAN_DUE_REMINDER"
    const val ACTION_RECURRING_BILL_REMINDER = NotificationBatch1Triggers.ACTION_RECURRING_BILL_REMINDER
    const val ACTION_WEEKLY_SUMMARY_REMINDER = NotificationBatch2Triggers.ACTION_WEEKLY_SUMMARY_REMINDER
    const val ACTION_MONTHLY_SUMMARY_REMINDER = NotificationBatch2Triggers.ACTION_MONTHLY_SUMMARY_REMINDER
    const val ACTION_BACKUP_REMINDER = NotificationBatch3Triggers.ACTION_BACKUP_REMINDER

    const val EXTRA_NOTIFICATION_ROUTE = "extra_notification_route"
    const val EXTRA_LOAN_ID = "extra_loan_id"
    const val EXTRA_IS_DAY_BEFORE = "extra_is_day_before"
    const val EXTRA_SPEAK_PENDING_VOICE_ALERT = "extra_speak_pending_voice_alert"
    const val EXTRA_RECURRING_BILL_ID = NotificationBatch1Triggers.EXTRA_RECURRING_BILL_ID

    private const val REQ_CODE_DAILY_REMINDER = 41001
    private const val REQ_CODE_VOICE_ALERT_REMINDER = 41002
    private const val REQ_CODE_VOICE_ALARM_SHOW = 41003
    private const val REQ_CODE_LOAN_DUE_BASE = 42000
    private const val REQ_CODE_LOAN_DAY_BEFORE_BASE = 46000

    private const val NOTIF_ID_DAILY_REMINDER = 51001
    internal const val NOTIF_ID_VOICE_ALERT = 51002
    private const val NOTIF_ID_BUDGET_ALERT = 52001
    private const val NOTIF_ID_HIGH_SPEND = 52002
    private const val NOTIF_ID_CREDIT_BASE = 53000
    private const val NOTIF_ID_LOAN_BASE = 54000

    private val pendingVoiceDeliveryInFlight = java.util.concurrent.atomic.AtomicBoolean(false)

    private const val PREFS_SCHEDULER = "amar_hisab_notif_scheduler_prefs"
    private const val KEY_SCHEDULED_LOAN_IDS = "scheduled_loan_ids"
    private const val KEY_DEDUP_PREFIX = "dedup_"
    private const val KEY_VOICE_SPOKEN_DAY_PREFIX = "voice_alert_spoken_day_"

    private const val KEY_VOICE_SCHEDULE_ENABLED = "voice_schedule_enabled"
    private const val KEY_VOICE_SCHEDULE_NEXT_AT = "voice_schedule_next_at"
    private const val KEY_VOICE_SCHEDULE_HOUR = "voice_schedule_hour"
    private const val KEY_VOICE_SCHEDULE_MINUTE = "voice_schedule_minute"
    private const val KEY_VOICE_SCHEDULE_TZ = "voice_schedule_tz"
    private const val KEY_VOICE_SCHEDULE_LANG = "voice_schedule_lang"
    private const val KEY_VOICE_SCHEDULE_HONORIFIC = "voice_schedule_honorific"

    private const val KEY_PENDING_VOICE_DAY_KEY = "pending_voice_day_key"
    private const val KEY_PENDING_VOICE_TEXT = "pending_voice_text"
    private const val KEY_PENDING_VOICE_LANG = "pending_voice_lang"
    private const val KEY_PENDING_VOICE_HONORIFIC = "pending_voice_honorific"
    private const val KEY_PENDING_VOICE_HOUR = "pending_voice_hour"
    private const val KEY_PENDING_VOICE_CREATED_AT = "pending_voice_created_at"

    fun ensureChannels(context: Context, language: AppLanguage = AppLanguage.BN) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val batch1Strings = NotificationBatch1Strings.forLanguage(language)
        val batch2Strings = NotificationBatch2Strings.forLanguage(language)
        val batch3Strings = NotificationBatch3Strings.forLanguage(language)

        val dailyChannel = NotificationChannel(
            CHANNEL_DAILY_REMINDER,
            batch3Strings.dailyChannelName,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = batch3Strings.dailyNotifBody
            enableVibration(true)
            enableLights(true)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        val duesChannel = NotificationChannel(
            CHANNEL_DUES_REMINDERS,
            batch3Strings.duesChannelName,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = batch3Strings.duesSettingTitle
            enableVibration(true)
            enableLights(true)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        val thresholdChannel = NotificationChannel(
            CHANNEL_THRESHOLD_ALERTS,
            batch3Strings.thresholdChannelName,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = batch3Strings.monthlyBudgetSettingSubtitle
            enableVibration(true)
            enableLights(true)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        val voiceChannel = NotificationChannel(
            CHANNEL_VOICE_ALERTS,
            VoiceAlertScriptBuilder.featureTitle(language),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = batch3Strings.voiceSettingSubtitleOff
            // Keep channel chime silent so the spoken Voice Alert plays clearly without overlapping tones
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 260L, 140L, 260L)
            enableLights(true)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        val appUpdatesChannel = NotificationChannel(
            CHANNEL_APP_UPDATES,
            batch1Strings.appUpdateChannelName,
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = batch1Strings.appUpdateSettingSubtitle
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        val syncAlertsChannel = NotificationChannel(
            CHANNEL_SYNC_ALERTS,
            batch1Strings.syncProblemChannelName,
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = batch1Strings.syncProblemSettingSubtitle
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        val periodicSummaryChannel = NotificationChannel(
            CHANNEL_PERIODIC_SUMMARIES,
            batch2Strings.periodicSummaryChannelName,
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = batch2Strings.periodicSummarySettingSubtitle
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        val backupAlertsChannel = NotificationChannel(
            CHANNEL_BACKUP_ALERTS,
            batch3Strings.backupChannelName,
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = batch3Strings.backupSettingSubtitle
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        nm.createNotificationChannels(
            listOf(
                voiceChannel,
                dailyChannel,
                duesChannel,
                thresholdChannel,
                appUpdatesChannel,
                syncAlertsChannel,
                periodicSummaryChannel,
                backupAlertsChannel
            )
        )
    }

    /**
     * Schedules (or cancels) all local-timezone recurring & due-date alarms using [timeZone].
     * Safe to invoke repeatedly whenever preferences, loans, or device timezone change.
     */
    fun scheduleAllReminders(
        context: Context,
        prefs: UserPrefs,
        loans: List<LoanEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ) {
        ensureChannels(context, prefs.language)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        // 0. Time-based Voice Alert Reminder (uses native AlarmManager + local schedule persistence)
        syncVoiceAlertSchedule(
            context = context,
            prefs = prefs,
            nowMillis = nowMillis,
            timeZone = timeZone
        )

        // 1. Daily Expense & Income Logging Reminder (default 9:00 PM / custom user local time)
        if (prefs.notifDailyReminderEnabled) {
            val triggerAt = NotificationTimeCalculator.computeNextDailyReminderMillis(
                nowMillis = nowMillis,
                hour = prefs.notifDailyReminderHour,
                minute = prefs.notifDailyReminderMinute,
                timeZone = timeZone
            )
            val pi = buildDailyReminderPendingIntent(context)
            scheduleDozeSafeAlarm(alarmManager, triggerAt, pi)
        } else {
            alarmManager.cancel(buildDailyReminderPendingIntent(context))
        }

        // 2. Dues, Loans & Planned Bills Reminders (10:00 AM local time on due date + optional 1 day before)
        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        val previouslyScheduledIds = store.getStringSet(KEY_SCHEDULED_LOAN_IDS, emptySet())
            .orEmpty()
            .mapNotNull { it.toLongOrNull() }
            .toSet()

        val activeLoanIds = mutableSetOf<Long>()
        if (prefs.notifLoanReminders) {
            loans.filter { !it.isSettled && it.dueDateMillis != null }.forEach { loan ->
                val dueMillis = loan.dueDateMillis ?: return@forEach
                activeLoanIds += loan.id

            val dueDayTrigger = NotificationTimeCalculator.computeDueDateReminderMillis(
                    dueDateMillis = dueMillis,
                    daysBefore = 0,
                    timeZone = timeZone,
                    triggerHour = prefs.notifLoanReminderHour,
                    triggerMinute = prefs.notifLoanReminderMinute
                )
                val dueDayPi = buildLoanReminderPendingIntent(context, loan.id, isDayBefore = false)
                if (dueDayTrigger > nowMillis) {
                    scheduleDozeSafeAlarm(alarmManager, triggerAtMillis = dueDayTrigger, pendingIntent = dueDayPi)
                } else {
                    alarmManager.cancel(dueDayPi)
                }

                val dayBeforePi = buildLoanReminderPendingIntent(context, loan.id, isDayBefore = true)
                if (prefs.notifLoanDayBeforeEnabled) {
                    val dayBeforeTrigger = NotificationTimeCalculator.computeDueDateReminderMillis(
                        dueDateMillis = dueMillis,
                        daysBefore = 1,
                        timeZone = timeZone,
                        triggerHour = prefs.notifLoanReminderHour,
                        triggerMinute = prefs.notifLoanReminderMinute
                    )
                    if (dayBeforeTrigger > nowMillis) {
                        scheduleDozeSafeAlarm(alarmManager, triggerAtMillis = dayBeforeTrigger, pendingIntent = dayBeforePi)
                    } else {
                        alarmManager.cancel(dayBeforePi)
                    }
                } else {
                    alarmManager.cancel(dayBeforePi)
                }
            }
        }

        // Cancel stale alarms for settled, deleted, or disabled loans
        val staleIds = previouslyScheduledIds - activeLoanIds
        staleIds.forEach { oldId ->
            alarmManager.cancel(buildLoanReminderPendingIntent(context, oldId, isDayBefore = false))
            alarmManager.cancel(buildLoanReminderPendingIntent(context, oldId, isDayBefore = true))
        }
        store.edit()
            .putStringSet(KEY_SCHEDULED_LOAN_IDS, activeLoanIds.map { it.toString() }.toSet())
            .apply()

        // 3. Recurring bills & subscriptions (1 day before due date in local timezone)
        NotificationBatch1Triggers.scheduleRecurringBillReminders(
            context = context,
            alarmManager = alarmManager,
            prefs = prefs,
            nowMillis = nowMillis,
            timeZone = timeZone,
            scheduleAlarm = ::scheduleDozeSafeAlarm
        )

        // 4. Weekly & monthly periodic summaries (using Daily reminder preferred local time)
        NotificationBatch2Triggers.schedulePeriodicSummaryReminders(
            context = context,
            alarmManager = alarmManager,
            prefs = prefs,
            nowMillis = nowMillis,
            timeZone = timeZone,
            scheduleAlarm = ::scheduleDozeSafeAlarm
        )

        // 5. Stale backup reminder (Serial 14 — >= 30 days without user backup, throttled to once per 7 days)
        NotificationBatch3Triggers.scheduleBackupReminder(
            context = context,
            alarmManager = alarmManager,
            prefs = prefs,
            nowMillis = nowMillis,
            timeZone = timeZone,
            scheduleAlarm = ::scheduleDozeSafeAlarm
        )
    }

    /**
     * Evaluates immediate threshold conditions (budget limit, credit card utilization, high daily spend)
     * after real transactions are recorded. Strictly enforces zero-state discipline — never fires when
     * no real transactions exist. Returns newly triggered [NotificationLogItem]s for in-app history.
     */
    fun evaluateAndTriggerImmediateThresholdAlerts(
        context: Context,
        prefs: UserPrefs,
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        spentThisMonth: Double,
        todaySpend: Double,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        categoryBudgets: List<CategoryBudgetEntity> = emptyList(),
        loans: List<LoanEntity> = emptyList(),
        deviceLocale: Locale = Locale.getDefault(),
        newestExpenseTransaction: TransactionEntity? = null,
        previousBalancesByAccountId: Map<Long, Double> = emptyMap(),
        goals: List<SavingsGoalEntity> = emptyList(),
        marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference()
    ): List<NotificationLogItem> {
        // Zero-state discipline: never emit threshold alerts when there is no real activity
        if (transactions.isEmpty() && accounts.isEmpty() && goals.isEmpty()) return emptyList()

        val resolvedLang = NotificationBatch3Strings.resolveLanguage(
            appLanguage = prefs.language,
            hasExplicitAppLanguage = prefs.hasExplicitLanguage,
            deviceLocale = deviceLocale
        )
        val batch3Strings = NotificationBatch3Strings.forLanguage(resolvedLang)
        ensureChannels(context, resolvedLang)
        val isBn = resolvedLang == AppLanguage.BN
        val mainCurrency = prefs.mainCurrencyCode
        val dayKey = NotificationTimeCalculator.localDayKey(nowMillis, timeZone)
        val monthKey = NotificationTimeCalculator.localMonthKey(nowMillis, timeZone)
        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        val newlyTriggered = mutableListOf<NotificationLogItem>()

        // 1. Monthly Budget Limit Threshold Alert (80% warning & 100% exceeded)
        if (prefs.notifBudgetAlerts && prefs.monthlyBudget > 0.0 && spentThisMonth > 0.0) {
            val pct = ((spentThisMonth / prefs.monthlyBudget) * 100.0).toInt()
            val tier = when {
                pct >= 100 -> "100"
                pct >= 80 -> "80"
                else -> null
            }
            if (tier != null) {
                val dedupKey = "${KEY_DEDUP_PREFIX}budget_${monthKey}_$tier"
                if (!store.getBoolean(dedupKey, false)) {
                    store.edit().putBoolean(dedupKey, true).apply()
                    val spentStr = BdtFormatter.formatCurrency(spentThisMonth, mainCurrency, resolvedLang)
                    val budgetStr = BdtFormatter.formatCurrency(prefs.monthlyBudget, mainCurrency, resolvedLang)
                    val pctLabel = if (isBn) BdtFormatter.toBanglaDigits("$pct%") else "$pct%"
                    val title = batch3Strings.formatMonthlyBudgetTitle(pctLabel = pctLabel, exceeded = pct >= 100)
                    val body = batch3Strings.formatMonthlyBudgetBody(spentLabel = spentStr, limitLabel = budgetStr)
                    postSystemNotification(
                        context = context,
                        notificationId = NOTIF_ID_BUDGET_ALERT,
                        channelId = CHANNEL_THRESHOLD_ALERTS,
                        title = title,
                        body = body,
                        route = NotificationActionRoute.OPEN_INSIGHTS_BUDGET,
                        avatarUrl = prefs.effectiveAvatarUrl
                    )
                    newlyTriggered += NotificationLogItem(
                        id = "threshold_budget_${monthKey}_$tier",
                        title = title,
                        body = body,
                        category = NotificationCategory.BUDGET_THRESHOLD,
                        route = NotificationActionRoute.OPEN_INSIGHTS_BUDGET,
                        timestampMillis = nowMillis,
                        isWarning = true
                    )
                }
            }
        }

        // 2. Credit Card Utilization & Limit Enforcement Alert (> 30% / >= 80% / 100% / Over Limit)
        if (prefs.notifCreditAlerts) {
            accounts.filter { it.type == AccountType.CREDIT_CARD && it.creditLimit > 0.0 }.forEach { cc ->
                val util = cc.utilizationPercent
                if (cc.isOverCreditLimit || cc.isAtCreditLimit || util > 30) {
                    val tierKey = when {
                        cc.isOverCreditLimit -> "over"
                        cc.isAtCreditLimit -> "reached"
                        cc.isApproachingCreditLimit -> "near"
                        else -> "util"
                    }
                    val dedupKey = "${KEY_DEDUP_PREFIX}cc_${cc.id}_${tierKey}_$dayKey"
                    if (!store.getBoolean(dedupKey, false)) {
                        store.edit().putBoolean(dedupKey, true).apply()
                        val utilLabel = if (isBn) BdtFormatter.toBanglaDigits("$util%") else "$util%"
                        val balStr = BdtFormatter.formatCurrency(cc.balance, cc.currencyCode, resolvedLang)
                        val limitStr = BdtFormatter.formatCurrency(cc.creditLimit, cc.currencyCode, resolvedLang)
                        val title = batch3Strings.formatCreditCardTitle(
                            cardName = cc.name,
                            utilLabel = utilLabel,
                            isOver = cc.isOverCreditLimit,
                            isAtLimit = cc.isAtCreditLimit,
                            isNear = cc.isApproachingCreditLimit
                        )
                        val body = batch3Strings.formatCreditCardBody(
                            dueLabel = balStr,
                            limitLabel = limitStr,
                            isOver = cc.isOverCreditLimit,
                            isAtLimit = cc.isAtCreditLimit,
                            isNear = cc.isApproachingCreditLimit
                        )
                        postSystemNotification(
                            context = context,
                            notificationId = NOTIF_ID_CREDIT_BASE + (cc.id % 900).toInt(),
                            channelId = CHANNEL_THRESHOLD_ALERTS,
                            title = title,
                            body = body,
                            route = NotificationActionRoute.OPEN_ACCOUNTS,
                            avatarUrl = prefs.effectiveAvatarUrl
                        )
                        newlyTriggered += NotificationLogItem(
                            id = "threshold_cc_${cc.id}_${tierKey}_$dayKey",
                            title = title,
                            body = body,
                            category = NotificationCategory.HIGH_SPEND_CARD,
                            route = NotificationActionRoute.OPEN_ACCOUNTS,
                            timestampMillis = nowMillis,
                            isWarning = true
                        )
                    }
                }
            }
        }

        // 3. High Daily Spend Alert (triggers immediately when today's spend crosses configured daily limit
        //    or 1.5x daily pace of the user's configured monthly budget)
        if (prefs.notifHighSpendAlertEnabled && todaySpend > 0.0) {
            val daysInMonth = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
                .getActualMaximum(Calendar.DAY_OF_MONTH)
                .coerceAtLeast(28)
            val effectiveDailyLimit = when {
                prefs.notifDailySpendLimit > 0.0 -> prefs.notifDailySpendLimit
                prefs.monthlyBudget > 0.0 -> (prefs.monthlyBudget / daysInMonth) * 1.5
                else -> 0.0
            }
            if (effectiveDailyLimit > 0.0 && todaySpend >= effectiveDailyLimit) {
                val dedupKey = "${KEY_DEDUP_PREFIX}high_daily_$dayKey"
                if (!store.getBoolean(dedupKey, false)) {
                    store.edit().putBoolean(dedupKey, true).apply()
                    val spentStr = BdtFormatter.formatCurrency(todaySpend, mainCurrency, resolvedLang)
                    val limitStr = BdtFormatter.formatCurrency(effectiveDailyLimit, mainCurrency, resolvedLang)
                    val title = batch3Strings.highDailySpendNotifTitle
                    val body = batch3Strings.formatHighDailySpendBody(spentLabel = spentStr, limitLabel = limitStr)
                    postSystemNotification(
                        context = context,
                        notificationId = NOTIF_ID_HIGH_SPEND,
                        channelId = CHANNEL_THRESHOLD_ALERTS,
                        title = title,
                        body = body,
                        route = NotificationActionRoute.OPEN_INSIGHTS_BUDGET,
                        avatarUrl = prefs.effectiveAvatarUrl
                    )
                    newlyTriggered += NotificationLogItem(
                        id = "threshold_daily_$dayKey",
                        title = title,
                        body = body,
                        category = NotificationCategory.HIGH_SPEND_CARD,
                        route = NotificationActionRoute.OPEN_INSIGHTS_BUDGET,
                        timestampMillis = nowMillis,
                        isWarning = true
                    )
                }
            }
        }

        // 4. Category Budget Limit Threshold Alert (80% warning & 100% exceeded, distinct from Monthly Budget)
        if (prefs.notifCategoryBudgetEnabled && categoryBudgets.isNotEmpty() && transactions.isNotEmpty()) {
            newlyTriggered += NotificationBatch1Triggers.evaluateCategoryBudgetAlerts(
                context = context,
                prefs = prefs,
                transactions = transactions,
                categoryBudgets = categoryBudgets,
                loans = loans,
                nowMillis = nowMillis,
                timeZone = timeZone,
                deviceLocale = deviceLocale
            )
        }

        // 5. Unusual Spend Alert (Serial 10 — single expense >= 3x 30-day comparable median with >= 7 prior expenses;
        //    suppressed if another spend alert already fired on this exact transaction evaluation pass)
        val otherSpendAlertFired = newlyTriggered.any {
            it.category == NotificationCategory.BUDGET_THRESHOLD ||
                it.category == NotificationCategory.CATEGORY_BUDGET ||
                it.category == NotificationCategory.HIGH_SPEND_CARD
        }
        if (newestExpenseTransaction != null) {
            NotificationBatch2Triggers.evaluateUnusualSpendAlert(
                context = context,
                prefs = prefs,
                candidateExpense = newestExpenseTransaction,
                allTransactions = transactions,
                loans = loans,
                suppressedByOtherSpendAlert = otherSpendAlertFired,
                nowMillis = nowMillis,
                timeZone = timeZone,
                deviceLocale = deviceLocale
            )?.let { newlyTriggered += it }
        }

        // 6. Low Wallet Balance Alert (Serial 11 — non-credit wallets crossing down to/below threshold)
        if (accounts.isNotEmpty()) {
            newlyTriggered += NotificationBatch2Triggers.evaluateLowWalletBalanceAlerts(
                context = context,
                prefs = prefs,
                accounts = accounts,
                previousBalancesByAccountId = previousBalancesByAccountId,
                marketSnapshot = marketSnapshot,
                nowMillis = nowMillis,
                deviceLocale = deviceLocale
            )
        }

        // 7. Savings Goal Progress Alerts (Serial 12 — 90% near-completion & 100% completion)
        if (goals.isNotEmpty()) {
            newlyTriggered += NotificationBatch2Triggers.evaluateSavingsGoalAlerts(
                context = context,
                prefs = prefs,
                goals = goals,
                nowMillis = nowMillis,
                deviceLocale = deviceLocale
            )
        }

        return newlyTriggered
    }

    fun postAppUpdateNotificationIfNeeded(
        context: Context,
        prefs: UserPrefs,
        updateInfo: AppUpdateInfo,
        isForceUpdate: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
        deviceLocale: Locale = Locale.getDefault()
    ): NotificationLogItem? = NotificationBatch1Triggers.postAppUpdateNotificationIfNeeded(
        context = context,
        prefs = prefs,
        updateInfo = updateInfo,
        isForceUpdate = isForceUpdate,
        nowMillis = nowMillis,
        deviceLocale = deviceLocale
    )

    fun postRecurringBillDueTomorrowIfNeeded(
        context: Context,
        prefs: UserPrefs,
        bill: RecurringBillItem,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        deviceLocale: Locale = Locale.getDefault()
    ): NotificationLogItem? = NotificationBatch1Triggers.postRecurringBillDueTomorrowIfNeeded(
        context = context,
        prefs = prefs,
        bill = bill,
        nowMillis = nowMillis,
        timeZone = timeZone,
        deviceLocale = deviceLocale
    )

    fun evaluateDueTomorrowRecurringBills(
        context: Context,
        prefs: UserPrefs,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        deviceLocale: Locale = Locale.getDefault()
    ): List<NotificationLogItem> = NotificationBatch1Triggers.evaluateDueTomorrowRecurringBills(
        context = context,
        prefs = prefs,
        nowMillis = nowMillis,
        timeZone = timeZone,
        deviceLocale = deviceLocale
    )

    fun postSyncProblemNotificationIfNeeded(
        context: Context,
        prefs: UserPrefs,
        nowMillis: Long = System.currentTimeMillis(),
        deviceLocale: Locale = Locale.getDefault(),
        throttleMillis: Long = NotificationBatch1Triggers.SYNC_PROBLEM_THROTTLE_MILLIS,
        errorDetail: String? = null
    ): NotificationLogItem? = NotificationBatch1Triggers.postSyncProblemNotificationIfNeeded(
        context = context,
        prefs = prefs,
        nowMillis = nowMillis,
        deviceLocale = deviceLocale,
        throttleMillis = throttleMillis,
        errorDetail = errorDetail
    )

    fun clearSyncProblemState(context: Context) {
        NotificationBatch1Triggers.clearSyncProblemState(context)
    }

    fun evaluateLowWalletBalanceAlerts(
        context: Context,
        prefs: UserPrefs,
        accounts: List<AccountEntity>,
        previousBalancesByAccountId: Map<Long, Double> = emptyMap(),
        marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference(),
        nowMillis: Long = System.currentTimeMillis(),
        deviceLocale: Locale = Locale.getDefault()
    ): List<NotificationLogItem> = NotificationBatch2Triggers.evaluateLowWalletBalanceAlerts(
        context = context,
        prefs = prefs,
        accounts = accounts,
        previousBalancesByAccountId = previousBalancesByAccountId,
        marketSnapshot = marketSnapshot,
        nowMillis = nowMillis,
        deviceLocale = deviceLocale
    )

    fun evaluateSavingsGoalAlerts(
        context: Context,
        prefs: UserPrefs,
        goals: List<SavingsGoalEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        deviceLocale: Locale = Locale.getDefault()
    ): List<NotificationLogItem> = NotificationBatch2Triggers.evaluateSavingsGoalAlerts(
        context = context,
        prefs = prefs,
        goals = goals,
        nowMillis = nowMillis,
        deviceLocale = deviceLocale
    )

    fun postWeeklySummaryIfNeeded(
        context: Context,
        prefs: UserPrefs,
        transactions: List<TransactionEntity>,
        marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference(),
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        deviceLocale: Locale = Locale.getDefault()
    ): NotificationLogItem? = NotificationBatch2Triggers.postWeeklySummaryIfNeeded(
        context = context,
        prefs = prefs,
        transactions = transactions,
        marketSnapshot = marketSnapshot,
        nowMillis = nowMillis,
        timeZone = timeZone,
        deviceLocale = deviceLocale
    )

    fun postMonthlySummaryIfNeeded(
        context: Context,
        prefs: UserPrefs,
        transactions: List<TransactionEntity>,
        marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference(),
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        deviceLocale: Locale = Locale.getDefault()
    ): NotificationLogItem? = NotificationBatch2Triggers.postMonthlySummaryIfNeeded(
        context = context,
        prefs = prefs,
        transactions = transactions,
        marketSnapshot = marketSnapshot,
        nowMillis = nowMillis,
        timeZone = timeZone,
        deviceLocale = deviceLocale
    )

    fun evaluateDuePeriodicSummariesIfNeeded(
        context: Context,
        prefs: UserPrefs,
        transactions: List<TransactionEntity>,
        marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference(),
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        deviceLocale: Locale = Locale.getDefault()
    ): List<NotificationLogItem> = NotificationBatch2Triggers.evaluateDuePeriodicSummariesIfNeeded(
        context = context,
        prefs = prefs,
        transactions = transactions,
        marketSnapshot = marketSnapshot,
        nowMillis = nowMillis,
        timeZone = timeZone,
        deviceLocale = deviceLocale
    )

    fun postBackupReminderIfNeeded(
        context: Context,
        prefs: UserPrefs,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        deviceLocale: Locale = Locale.getDefault()
    ): NotificationLogItem? = NotificationBatch3Triggers.postBackupReminderIfNeeded(
        context = context,
        prefs = prefs,
        nowMillis = nowMillis,
        timeZone = timeZone,
        deviceLocale = deviceLocale
    )

    fun postUserBackupResultNotification(
        context: Context,
        prefs: UserPrefs,
        succeeded: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
        deviceLocale: Locale = Locale.getDefault()
    ): NotificationLogItem? = NotificationBatch3Triggers.postUserBackupResultNotification(
        context = context,
        prefs = prefs,
        succeeded = succeeded,
        nowMillis = nowMillis,
        deviceLocale = deviceLocale
    )

    /**
     * Builds and delivers the Daily Expense & Income Logging Reminder when no transaction
     * has been logged for today in the user's local timezone.
     */
    fun postDailyLoggingReminder(
        context: Context,
        prefs: UserPrefs,
        nowMillis: Long = System.currentTimeMillis(),
        deviceLocale: Locale = Locale.getDefault()
    ): NotificationLogItem {
        val resolvedLang = NotificationBatch3Strings.resolveLanguage(
            appLanguage = prefs.language,
            hasExplicitAppLanguage = prefs.hasExplicitLanguage,
            deviceLocale = deviceLocale
        )
        val batch3Strings = NotificationBatch3Strings.forLanguage(resolvedLang)
        ensureChannels(context, resolvedLang)
        val title = batch3Strings.dailyNotifTitle
        val body = batch3Strings.dailyNotifBody
        postSystemNotification(
            context = context,
            notificationId = NOTIF_ID_DAILY_REMINDER,
            channelId = CHANNEL_DAILY_REMINDER,
            title = title,
            body = body,
            route = NotificationActionRoute.QUICK_ADD_TX,
            avatarUrl = prefs.effectiveAvatarUrl,
            allowNetworkAvatarFetch = true
        )
        val dayKey = NotificationTimeCalculator.localDayKey(nowMillis, TimeZone.getDefault())
        return NotificationLogItem(
            id = "daily_log_$dayKey",
            title = title,
            body = body,
            category = NotificationCategory.DAILY_REMINDER,
            route = NotificationActionRoute.QUICK_ADD_TX,
            timestampMillis = nowMillis,
            isWarning = false
        )
    }

    /**
     * Activates or cancels the native Android AlarmManager Voice Alert schedule and persists
     * schedule metadata locally so it survives app reloads, backgrounding, and device restarts.
     */
    fun syncVoiceAlertSchedule(
        context: Context,
        prefs: UserPrefs,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): PersistedVoiceAlertSchedule? {
        ensureChannels(context, prefs.language)
        if (!prefs.voiceAlertEnabled) {
            cancelVoiceAlertSchedule(context)
            return null
        }

        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        val prevEnabled = store.getBoolean(KEY_VOICE_SCHEDULE_ENABLED, false)
        val prevHour = store.getInt(KEY_VOICE_SCHEDULE_HOUR, -1)
        val prevMinute = store.getInt(KEY_VOICE_SCHEDULE_MINUTE, -1)
        val scheduleTimeChanged = !prevEnabled ||
            prevHour != prefs.notifDailyReminderHour ||
            prevMinute != prefs.notifDailyReminderMinute

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val voiceTriggerAt = NotificationTimeCalculator.computeNextDailyReminderMillis(
            nowMillis = nowMillis,
            hour = prefs.notifDailyReminderHour,
            minute = prefs.notifDailyReminderMinute,
            timeZone = timeZone
        )
        if (alarmManager != null) {
            val voicePi = buildVoiceAlertPendingIntent(context)
            scheduleAlarmClockOrDozeSafe(context, alarmManager, voiceTriggerAt, voicePi)
        }

        val schedule = PersistedVoiceAlertSchedule(
            enabled = true,
            nextTriggerAtMillis = voiceTriggerAt,
            hour = prefs.notifDailyReminderHour,
            minute = prefs.notifDailyReminderMinute,
            timeZoneId = timeZone.id,
            languageCode = prefs.language.code,
            honorificCode = prefs.voiceAlertHonorific.code
        )
        val editor = store.edit()
            .putBoolean(KEY_VOICE_SCHEDULE_ENABLED, true)
            .putLong(KEY_VOICE_SCHEDULE_NEXT_AT, schedule.nextTriggerAtMillis)
            .putInt(KEY_VOICE_SCHEDULE_HOUR, schedule.hour)
            .putInt(KEY_VOICE_SCHEDULE_MINUTE, schedule.minute)
            .putString(KEY_VOICE_SCHEDULE_TZ, schedule.timeZoneId)
            .putString(KEY_VOICE_SCHEDULE_LANG, schedule.languageCode)
            .putString(KEY_VOICE_SCHEDULE_HONORIFIC, schedule.honorificCode)

        // If user just enabled Voice Alert or changed the alarm time, clear today's spoken lock
        // so the newly configured alarm time fires reliably today.
        if (scheduleTimeChanged) {
            val todayKey = NotificationTimeCalculator.localDayKey(nowMillis, timeZone)
            editor.remove("$KEY_VOICE_SPOKEN_DAY_PREFIX$todayKey")
        }
        editor.apply()
        return schedule
    }

    /**
     * Cleanly cancels the scheduled Voice Alert alarm, clears persisted schedule and deferred
     * queue, stops any running Voice Alert service/speech, and dismisses any active notification.
     */
    fun cancelVoiceAlertSchedule(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        alarmManager?.cancel(buildVoiceAlertPendingIntent(context))
        context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE).edit()
            .remove(KEY_VOICE_SCHEDULE_ENABLED)
            .remove(KEY_VOICE_SCHEDULE_NEXT_AT)
            .remove(KEY_VOICE_SCHEDULE_HOUR)
            .remove(KEY_VOICE_SCHEDULE_MINUTE)
            .remove(KEY_VOICE_SCHEDULE_TZ)
            .remove(KEY_VOICE_SCHEDULE_LANG)
            .remove(KEY_VOICE_SCHEDULE_HONORIFIC)
            .apply()
        clearPendingVoiceAlert(context)
        VoiceAlertAlarmService.stopIfRunning(context)
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIF_ID_VOICE_ALERT) }
        VoiceAlertSpeaker.stopSpeaking()
    }

    fun getPersistedVoiceAlertSchedule(context: Context): PersistedVoiceAlertSchedule? {
        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        if (!store.getBoolean(KEY_VOICE_SCHEDULE_ENABLED, false)) return null
        val nextAt = store.getLong(KEY_VOICE_SCHEDULE_NEXT_AT, 0L)
        if (nextAt <= 0L) return null
        return PersistedVoiceAlertSchedule(
            enabled = true,
            nextTriggerAtMillis = nextAt,
            hour = store.getInt(KEY_VOICE_SCHEDULE_HOUR, 21),
            minute = store.getInt(KEY_VOICE_SCHEDULE_MINUTE, 0),
            timeZoneId = store.getString(KEY_VOICE_SCHEDULE_TZ, TimeZone.getDefault().id)
                ?: TimeZone.getDefault().id,
            languageCode = store.getString(KEY_VOICE_SCHEDULE_LANG, AppLanguage.BN.code)
                ?: AppLanguage.BN.code,
            honorificCode = store.getString(KEY_VOICE_SCHEDULE_HONORIFIC, VoiceAlertHonorific.SIR.code)
                ?: VoiceAlertHonorific.SIR.code
        )
    }

    fun savePendingVoiceAlert(context: Context, pending: PendingVoiceAlert) {
        context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE).edit()
            .putString(KEY_PENDING_VOICE_DAY_KEY, pending.dayKey)
            .putString(KEY_PENDING_VOICE_TEXT, pending.spokenText)
            .putString(KEY_PENDING_VOICE_LANG, pending.languageCode)
            .putString(KEY_PENDING_VOICE_HONORIFIC, pending.honorificCode)
            .putInt(KEY_PENDING_VOICE_HOUR, pending.hourOfDay)
            .putLong(KEY_PENDING_VOICE_CREATED_AT, pending.createdAtMillis)
            .apply()
    }

    fun getPendingVoiceAlert(context: Context): PendingVoiceAlert? {
        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        val dayKey = store.getString(KEY_PENDING_VOICE_DAY_KEY, null) ?: return null
        val spokenText = store.getString(KEY_PENDING_VOICE_TEXT, null) ?: return null
        return PendingVoiceAlert(
            dayKey = dayKey,
            spokenText = spokenText,
            languageCode = store.getString(KEY_PENDING_VOICE_LANG, AppLanguage.BN.code)
                ?: AppLanguage.BN.code,
            honorificCode = store.getString(KEY_PENDING_VOICE_HONORIFIC, VoiceAlertHonorific.SIR.code)
                ?: VoiceAlertHonorific.SIR.code,
            hourOfDay = store.getInt(KEY_PENDING_VOICE_HOUR, 21),
            createdAtMillis = store.getLong(KEY_PENDING_VOICE_CREATED_AT, 0L)
        )
    }

    fun clearPendingVoiceAlert(context: Context) {
        context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE).edit()
            .remove(KEY_PENDING_VOICE_DAY_KEY)
            .remove(KEY_PENDING_VOICE_TEXT)
            .remove(KEY_PENDING_VOICE_LANG)
            .remove(KEY_PENDING_VOICE_HONORIFIC)
            .remove(KEY_PENDING_VOICE_HOUR)
            .remove(KEY_PENDING_VOICE_CREATED_AT)
            .apply()
    }

    /**
     * Handles a scheduled AlarmManager Voice Alert trigger like an alarm across locked screens
     * and other-app usage (e.g., YouTube / Facebook):
     * - Always posts a high-priority, lockscreen-visible alarm notification when notifications are permitted.
     * - Immediately speaks in the active app language using the selected Sir/Madam voice on the
     *   alarm audio stream (`USAGE_ALARM`) with transient audio focus — even while the screen is
     *   locked or another media app is active.
     * - If the OS, an active call, or audio focus restriction blocks immediate speech, keeps the
     *   notification visible and queues a [PendingVoiceAlert] without marking the day as spoken so
     *   it speaks automatically upon unlock, notification tap, or returning to the app, then clears.
     */
    suspend fun handleScheduledVoiceAlertTrigger(
        context: Context,
        prefs: UserPrefs,
        loggedToday: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): ScheduledVoiceAlertOutcome {
        if (!prefs.voiceAlertEnabled || !prefs.hasCompletedWelcome) {
            return ScheduledVoiceAlertOutcome(
                logEntry = null,
                spokenImmediately = false,
                deferredForUnlockOrReturn = false
            )
        }
        val dayKey = NotificationTimeCalculator.localDayKey(nowMillis, timeZone)
        if (loggedToday || wasVoiceAlertSpokenForDay(context, dayKey)) {
            return ScheduledVoiceAlertOutcome(
                logEntry = null,
                spokenImmediately = false,
                deferredForUnlockOrReturn = false
            )
        }

        val (voiceMessage, logEntry) = postVoiceAlertReminder(
            context = context,
            prefs = prefs,
            nowMillis = nowMillis,
            timeZone = timeZone
        )

        val audioAllowed = VoiceAlertSpeaker.canDeliverImmediateAudio(context)
        val spoken = if (audioAllowed) {
            VoiceAlertSpeaker.speakOnce(
                context = context,
                text = voiceMessage.spokenText,
                language = prefs.language,
                honorific = prefs.voiceAlertHonorific,
                alarmPriority = true
            )
        } else {
            false
        }

        return if (spoken) {
            markVoiceAlertSpokenForDay(context, dayKey)
            clearPendingVoiceAlert(context)
            ScheduledVoiceAlertOutcome(
                logEntry = logEntry,
                spokenImmediately = true,
                deferredForUnlockOrReturn = false
            )
        } else {
            val hourOfDay = Calendar.getInstance(timeZone).apply {
                timeInMillis = nowMillis
            }.get(Calendar.HOUR_OF_DAY)
            savePendingVoiceAlert(
                context = context,
                pending = PendingVoiceAlert(
                    dayKey = dayKey,
                    spokenText = voiceMessage.spokenText,
                    languageCode = prefs.language.code,
                    honorificCode = prefs.voiceAlertHonorific.code,
                    hourOfDay = hourOfDay,
                    createdAtMillis = nowMillis
                )
            )
            ScheduledVoiceAlertOutcome(
                logEntry = logEntry,
                spokenImmediately = false,
                deferredForUnlockOrReturn = true
            )
        }
    }

    /**
     * Speaks any queued deferred [PendingVoiceAlert] (or a missed due scheduled alert whose
     * persisted trigger time has already passed) once the device is unlocked, the notification
     * is tapped, or the user returns to the app — then clears the queue and marks the day spoken
     * so it never repeats endlessly.
     */
    suspend fun deliverPendingVoiceAlertIfReady(
        context: Context,
        prefs: UserPrefs,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        if (!prefs.voiceAlertEnabled || !prefs.hasCompletedWelcome) {
            clearPendingVoiceAlert(context)
            return false
        }
        if (VoiceAlertSpeaker.isDeviceLocked(context)) return false
        if (!pendingVoiceDeliveryInFlight.compareAndSet(false, true)) return false

        return try {
            val todayKey = NotificationTimeCalculator.localDayKey(nowMillis, timeZone)
            val pending = getPendingVoiceAlert(context)
            if (pending != null) {
                val isStale = pending.createdAtMillis > 0L && (nowMillis - pending.createdAtMillis) > 86_400_000L
                if (isStale || wasVoiceAlertSpokenForDay(context, pending.dayKey)) {
                    clearPendingVoiceAlert(context)
                    return false
                }
                val hourOfDay = Calendar.getInstance(timeZone).apply {
                    timeInMillis = nowMillis
                }.get(Calendar.HOUR_OF_DAY)
                val freshMessage = VoiceAlertScriptBuilder.buildReminder(
                    language = prefs.language,
                    honorific = prefs.voiceAlertHonorific,
                    hourOfDay = hourOfDay
                )
                val spoken = VoiceAlertSpeaker.speakOnce(
                    context = context,
                    text = freshMessage.spokenText,
                    language = prefs.language,
                    honorific = prefs.voiceAlertHonorific,
                    alarmPriority = true
                )
                if (spoken) {
                    markVoiceAlertSpokenForDay(context, pending.dayKey)
                    clearPendingVoiceAlert(context)
                }
                return spoken
            }

            // Missed-alarm safety net: if the OS delayed/dropped the alarm while backgrounded
            // and the persisted schedule trigger time has already passed today without being spoken,
            // deliver notification + voice once now and advance the schedule.
            val persisted = getPersistedVoiceAlertSchedule(context)
            if (persisted != null && persisted.enabled && nowMillis >= persisted.nextTriggerAtMillis) {
                val dueDayKey = NotificationTimeCalculator.localDayKey(persisted.nextTriggerAtMillis, timeZone)
                if (dueDayKey == todayKey && !wasVoiceAlertSpokenForDay(context, dueDayKey)) {
                    val outcome = handleScheduledVoiceAlertTrigger(
                        context = context,
                        prefs = prefs,
                        loggedToday = false,
                        nowMillis = nowMillis,
                        timeZone = timeZone
                    )
                    syncVoiceAlertSchedule(
                        context = context,
                        prefs = prefs,
                        nowMillis = nowMillis + 60_000L,
                        timeZone = timeZone
                    )
                    return outcome.spokenImmediately
                }
            }
            false
        } finally {
            pendingVoiceDeliveryInFlight.set(false)
        }
    }

    /**
     * Builds the high-priority, lockscreen-visible alarm notification used for both
     * [VoiceAlertAlarmService.startForeground] and direct notification posting.
     */
    fun buildVoiceAlertNotification(
        context: Context,
        prefs: UserPrefs,
        message: VoiceAlertMessage
    ): android.app.Notification {
        ensureChannels(context, prefs.language)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIFICATION_ROUTE, NotificationActionRoute.QUICK_ADD_TX.name)
            putExtra(EXTRA_SPEAK_PENDING_VOICE_ALERT, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            NOTIF_ID_VOICE_ALERT,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val largeIconBitmap = NotificationVisualProvider.resolveNotificationLargeIcon(
            context = context,
            rawAvatarUrl = prefs.effectiveAvatarUrl,
            allowNetworkFetch = false
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_VOICE_ALERTS)
            .setSmallIcon(R.drawable.ic_notif_amar_hisab)
            .setColor(NotificationVisualProvider.BRAND_ACCENT_COLOR)
            .setContentTitle(message.title)
            .setContentText(message.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message.body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setSound(null)
            .setVibrate(longArrayOf(0L, 260L, 140L, 260L))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)

        if (largeIconBitmap != null) {
            builder.setLargeIcon(largeIconBitmap)
        }
        return builder.build()
    }

    /**
     * Synchronously builds a lightweight localized foreground notification from persisted schedule
     * metadata so [VoiceAlertAlarmService] promotes to foreground immediately inside [onStartCommand].
     */
    fun buildQuickForegroundVoiceAlertNotification(context: Context): android.app.Notification {
        val persisted = getPersistedVoiceAlertSchedule(context)
        val lang = AppLanguage.fromCode(persisted?.languageCode)
        val honorific = VoiceAlertHonorific.fromCode(persisted?.honorificCode)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val message = VoiceAlertScriptBuilder.buildReminder(
            language = lang,
            honorific = honorific,
            hourOfDay = hour
        )
        return buildVoiceAlertNotification(
            context = context,
            prefs = UserPrefs(language = lang, voiceAlertHonorific = honorific),
            message = message
        )
    }

    /**
     * Builds and delivers a privacy-safe, app-language time-of-day Voice Alert notification.
     * Never exposes balances or sensitive financial data, so it is safe on lock screens while
     * keeping App Lock completely enforced upon tap.
     */
    @SuppressLint("MissingPermission")
    fun postVoiceAlertReminder(
        context: Context,
        prefs: UserPrefs,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Pair<VoiceAlertMessage, NotificationLogItem> {
        ensureChannels(context, prefs.language)
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val hourOfDay = cal.get(Calendar.HOUR_OF_DAY)
        val message = VoiceAlertScriptBuilder.buildReminder(
            language = prefs.language,
            honorific = prefs.voiceAlertHonorific,
            hourOfDay = hourOfDay
        )
        if (DevicePermissionsHelper.isNotificationGranted(context)) {
            val notification = buildVoiceAlertNotification(
                context = context,
                prefs = prefs,
                message = message
            )
            runCatching {
                NotificationManagerCompat.from(context).notify(NOTIF_ID_VOICE_ALERT, notification)
            }.onFailure { e ->
                Log.w(TAG, "Unable to post voice alert notification", e)
            }
        }
        val dayKey = NotificationTimeCalculator.localDayKey(nowMillis, timeZone)
        val logItem = NotificationLogItem(
            id = "voice_alert_${dayKey}_${message.dayPart.name}",
            title = message.title,
            body = message.body,
            category = NotificationCategory.VOICE_ALERT,
            route = NotificationActionRoute.QUICK_ADD_TX,
            timestampMillis = nowMillis,
            isWarning = false
        )
        return message to logItem
    }

    fun wasVoiceAlertSpokenForDay(context: Context, dayKey: String): Boolean {
        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        return store.getBoolean("$KEY_VOICE_SPOKEN_DAY_PREFIX$dayKey", false)
    }

    fun markVoiceAlertSpokenForDay(context: Context, dayKey: String) {
        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        store.edit().putBoolean("$KEY_VOICE_SPOKEN_DAY_PREFIX$dayKey", true).apply()
    }

    /**
     * Builds and delivers a Due-Date or 1-Day-Before reminder for an unsettled loan/due
     * in its exact currency (`BDT`, `KD`, `SAR`, `AED`, etc.).
     */
    fun postLoanDueReminder(
        context: Context,
        prefs: UserPrefs,
        loan: LoanEntity,
        isDayBefore: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
        deviceLocale: Locale = Locale.getDefault()
    ): NotificationLogItem {
        val resolvedLang = NotificationBatch3Strings.resolveLanguage(
            appLanguage = prefs.language,
            hasExplicitAppLanguage = prefs.hasExplicitLanguage,
            deviceLocale = deviceLocale
        )
        val batch3Strings = NotificationBatch3Strings.forLanguage(resolvedLang)
        ensureChannels(context, resolvedLang)
        val formattedRemaining = BdtFormatter.formatCurrency(
            amount = loan.remainingAmount,
            currencyCode = loan.currencyCode,
            language = resolvedLang
        )
        val typeLabel = when (loan.loanType) {
            LoanType.I_OWE -> batch3Strings.duesPayableLabel
            LoanType.OWED_TO_ME -> batch3Strings.duesReceivableLabel
        }
        val title = batch3Strings.formatDuesTitle(
            typeLabel = typeLabel,
            personName = loan.personName,
            daysUntil = if (isDayBefore) 1 else 0
        )
        val body = batch3Strings.formatDuesBody(
            amountLabel = formattedRemaining,
            isDayBefore = isDayBefore
        )
        val notifId = NOTIF_ID_LOAN_BASE + ((loan.id * 2 + if (isDayBefore) 1 else 0) % 5000).toInt()
        postSystemNotification(
            context = context,
            notificationId = notifId,
            channelId = CHANNEL_DUES_REMINDERS,
            title = title,
            body = body,
            route = NotificationActionRoute.OPEN_PLAN_LOANS,
            avatarUrl = prefs.effectiveAvatarUrl,
            allowNetworkAvatarFetch = true
        )
        return NotificationLogItem(
            id = "loan_${loan.id}_${if (isDayBefore) "day_before" else "due_day"}",
            title = title,
            body = body,
            category = NotificationCategory.DUE_LOAN,
            route = NotificationActionRoute.OPEN_PLAN_LOANS,
            timestampMillis = nowMillis,
            isWarning = !isDayBefore
        )
    }

    @SuppressLint("MissingPermission")
    fun postSystemNotification(
        context: Context,
        notificationId: Int,
        channelId: String,
        title: String,
        body: String,
        route: NotificationActionRoute,
        avatarUrl: String? = null,
        allowNetworkAvatarFetch: Boolean = false,
        speakPendingVoiceAlert: Boolean = false
    ): Boolean {
        ensureChannels(context)
        if (!DevicePermissionsHelper.isNotificationGranted(context)) {
            return false
        }
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIFICATION_ROUTE, route.name)
            if (speakPendingVoiceAlert) {
                putExtra(EXTRA_SPEAK_PENDING_VOICE_ALERT, true)
            }
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val largeIconBitmap = NotificationVisualProvider.resolveNotificationLargeIcon(
            context = context,
            rawAvatarUrl = avatarUrl,
            allowNetworkFetch = allowNetworkAvatarFetch
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notif_amar_hisab)
            .setColor(NotificationVisualProvider.BRAND_ACCENT_COLOR)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)

        if (largeIconBitmap != null) {
            builder.setLargeIcon(largeIconBitmap)
        }

        val notification = builder.build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        }.onFailure { e ->
            Log.w(TAG, "Unable to post system notification", e)
        }.getOrDefault(false)
    }

    fun clearDedupStateForTesting(context: Context) {
        context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE).edit().clear().apply()
    }

    /**
     * Schedules Voice Alerts using [AlarmManager.setAlarmClock] whenever exact alarms are permitted
     * so Android treats the trigger like a real alarm (waking Doze & locked screens reliably and
     * permitting foreground audio delivery over other apps like YouTube/Facebook). Gracefully falls
     * back to [AlarmManager.setAndAllowWhileIdle] without forcing separate permission screens.
     */
    @SuppressLint("ScheduleExactAlarm")
    private fun scheduleAlarmClockOrDozeSafe(
        context: Context,
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)
        } else {
            true
        }
        if (canExact) {
            val scheduledAsAlarmClock = runCatching {
                val showIntent = PendingIntent.getActivity(
                    context,
                    REQ_CODE_VOICE_ALARM_SHOW,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(EXTRA_NOTIFICATION_ROUTE, NotificationActionRoute.QUICK_ADD_TX.name)
                        putExtra(EXTRA_SPEAK_PENDING_VOICE_ALERT, true)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent),
                    pendingIntent
                )
                true
            }.onFailure { e ->
                Log.w(TAG, "setAlarmClock unavailable; falling back to Doze-safe alarm", e)
            }.getOrDefault(false)
            if (scheduledAsAlarmClock) return
        }
        scheduleDozeSafeAlarm(alarmManager, triggerAtMillis, pendingIntent)
    }

    @SuppressLint("ScheduleExactAlarm")
    private fun scheduleDozeSafeAlarm(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                    if (alarmManager.canScheduleExactAlarms()) {
                        alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            triggerAtMillis,
                            pendingIntent
                        )
                    } else {
                        alarmManager.setAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            triggerAtMillis,
                            pendingIntent
                        )
                    }
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                }
                else -> {
                    alarmManager.setExact(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                }
            }
        }.onFailure { e ->
            Log.w(TAG, "Exact alarm failed; falling back to Doze-safe alarm at $triggerAtMillis", e)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                }
            }
        }
    }

    private fun buildVoiceAlertPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, AmarHisabNotificationReceiver::class.java).apply {
            action = ACTION_VOICE_ALERT_REMINDER
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_CODE_VOICE_ALERT_REMINDER,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildDailyReminderPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, AmarHisabNotificationReceiver::class.java).apply {
            action = ACTION_DAILY_LOGGING_REMINDER
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_CODE_DAILY_REMINDER,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun resolveAdaptiveVoiceAlertPolicy(
        runtimeEnv: RuntimeEnvironmentInfo,
        language: AppLanguage = AppLanguage.BN
    ): AdaptiveVoiceAlertPolicy {
        return when (runtimeEnv.audioAlertMode) {
            RuntimeAudioAlertMode.NATIVE_ALARM_SERVICE -> AdaptiveVoiceAlertPolicy(
                audioMode = RuntimeAudioAlertMode.NATIVE_ALARM_SERVICE,
                useAlarmClockScheduler = true,
                useForegroundAlarmService = true,
                deferSpeechWhenBackgroundBlocked = true,
                deliveryHint = runtimeEnv.voiceDeliveryHint(language)
            )
            RuntimeAudioAlertMode.TV_ALERT_BANNER -> AdaptiveVoiceAlertPolicy(
                audioMode = RuntimeAudioAlertMode.TV_ALERT_BANNER,
                useAlarmClockScheduler = false,
                useForegroundAlarmService = false,
                deferSpeechWhenBackgroundBlocked = true,
                deliveryHint = runtimeEnv.voiceDeliveryHint(language)
            )
            RuntimeAudioAlertMode.DESKTOP_NOTIFICATION_AUDIO -> AdaptiveVoiceAlertPolicy(
                audioMode = RuntimeAudioAlertMode.DESKTOP_NOTIFICATION_AUDIO,
                useAlarmClockScheduler = true,
                useForegroundAlarmService = true,
                deferSpeechWhenBackgroundBlocked = true,
                deliveryHint = runtimeEnv.voiceDeliveryHint(language)
            )
            RuntimeAudioAlertMode.BROWSER_AUDIO_QUEUE -> AdaptiveVoiceAlertPolicy(
                audioMode = RuntimeAudioAlertMode.BROWSER_AUDIO_QUEUE,
                useAlarmClockScheduler = false,
                useForegroundAlarmService = false,
                deferSpeechWhenBackgroundBlocked = true,
                deliveryHint = runtimeEnv.voiceDeliveryHint(language)
            )
        }
    }

    private fun buildLoanReminderPendingIntent(
        context: Context,
        loanId: Long,
        isDayBefore: Boolean
    ): PendingIntent {
        val intent = Intent(context, AmarHisabNotificationReceiver::class.java).apply {
            action = ACTION_LOAN_DUE_REMINDER
            putExtra(EXTRA_LOAN_ID, loanId)
            putExtra(EXTRA_IS_DAY_BEFORE, isDayBefore)
        }
        val base = if (isDayBefore) REQ_CODE_LOAN_DAY_BEFORE_BASE else REQ_CODE_LOAN_DUE_BASE
        val reqCode = base + (loanId % 3500).toInt()
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
