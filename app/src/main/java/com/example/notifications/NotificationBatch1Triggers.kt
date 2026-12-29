package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.example.core.AppUpdateInfo
import com.example.data.local.CategoryBudgetEntity
import com.example.data.local.LoanEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import com.example.data.model.AppCurrency
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.CategoryBudgetKeyCodec
import com.example.data.model.LoanCategoryCodec
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.BdtFormatter
import com.example.localization.CustomLabelLocalizationEngine
import com.example.localization.NotificationBatch1Strings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

data class CategoryBudgetThresholdHit(
    val budgetKey: String,
    val categoryId: String,
    val categoryLabel: String,
    val currencyCode: String,
    val spent: Double,
    val limit: Double,
    val pct: Int,
    val tier: String
)

/**
 * Modular Batch 1 notification triggers and evaluators:
 * - Serial 1: App Update (deduped once per versionCode)
 * - Serial 5: Recurring bill/subscription reminder (1 day before due, deduped per bill + due date)
 * - Serial 7: Category budget alerts (80% & 100%, deduped per category + threshold + month)
 * - Serial 15: Sync problem (failure only, throttled/deduped, cleared on sync success)
 */
object NotificationBatch1Triggers {

    private const val PREFS_SCHEDULER = "amar_hisab_notif_scheduler_prefs"
    private const val KEY_DEDUP_PREFIX = "dedup_"
    private const val KEY_SCHEDULED_RECURRING_BILL_IDS = "scheduled_recurring_bill_ids"
    private const val KEY_SYNC_PROBLEM_LAST_AT = "sync_problem_last_notified_at"
    private const val KEY_SYNC_PROBLEM_LAST_DETAIL = "sync_problem_last_detail"

    const val ACTION_RECURRING_BILL_REMINDER = "com.example.action.RECURRING_BILL_REMINDER"
    const val EXTRA_RECURRING_BILL_ID = "extra_recurring_bill_id"

    private const val REQ_CODE_RECURRING_BILL_BASE = 49000
    internal const val NOTIF_ID_APP_UPDATE = 55001
    internal const val NOTIF_ID_SYNC_PROBLEM = 55002
    private const val NOTIF_ID_RECURRING_BILL_BASE = 56000
    private const val NOTIF_ID_CATEGORY_BUDGET_BASE = 57000

    const val SYNC_PROBLEM_THROTTLE_MILLIS: Long = 15L * 60L * 1000L

    /**
     * Serial 1: Posts ONE localized system notification per newly available [AppUpdateInfo.versionCode]
     * when the App Update notification toggle is enabled.
     */
    fun postAppUpdateNotificationIfNeeded(
        context: Context,
        prefs: UserPrefs,
        updateInfo: AppUpdateInfo,
        isForceUpdate: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
        deviceLocale: Locale = Locale.getDefault()
    ): NotificationLogItem? {
        if (!prefs.notifAppUpdateEnabled) return null
        if (updateInfo.versionCode <= 0) return null

        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        val dedupKey = "${KEY_DEDUP_PREFIX}app_update_v${updateInfo.versionCode}"
        if (store.getBoolean(dedupKey, false)) return null
        store.edit().putBoolean(dedupKey, true).apply()

        val resolvedLang = NotificationBatch1Strings.resolveLanguage(
            appLanguage = prefs.language,
            hasExplicitAppLanguage = prefs.hasExplicitLanguage,
            deviceLocale = deviceLocale
        )
        val b1 = NotificationBatch1Strings.forLanguage(resolvedLang)
        val title = b1.appUpdateNotifTitle
        val body = b1.formatAppUpdateBody(updateInfo.versionName)

        AmarHisabNotificationManager.ensureChannels(context, resolvedLang)
        AmarHisabNotificationManager.postSystemNotification(
            context = context,
            notificationId = NOTIF_ID_APP_UPDATE,
            channelId = AmarHisabNotificationManager.CHANNEL_APP_UPDATES,
            title = title,
            body = body,
            route = NotificationActionRoute.OPEN_APP_UPDATE,
            avatarUrl = prefs.effectiveAvatarUrl
        )
        return NotificationLogItem(
            id = "app_update_v${updateInfo.versionCode}",
            title = title,
            body = body,
            category = NotificationCategory.APP_UPDATE,
            route = NotificationActionRoute.OPEN_APP_UPDATE,
            timestampMillis = nowMillis,
            isWarning = isForceUpdate
        )
    }

    /**
     * Serial 5: Schedules (or cancels) 1-day-before AlarmManager reminders for all active
     * [RecurringBillItem] entries using the user's local timezone.
     */
    fun scheduleRecurringBillReminders(
        context: Context,
        alarmManager: AlarmManager,
        prefs: UserPrefs,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        scheduleAlarm: (AlarmManager, Long, PendingIntent) -> Unit
    ) {
        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        val previouslyScheduledIds = store.getStringSet(KEY_SCHEDULED_RECURRING_BILL_IDS, emptySet())
            .orEmpty()
            .toSet()

        val activeIds = mutableSetOf<String>()
        if (prefs.notifRecurringBillEnabled) {
            prefs.recurringBills.filter { it.isActive && it.nextDueDateMillis > 0L }.forEach { bill ->
                activeIds += bill.id
                val effectiveDue = bill.effectiveDueDateMillis(nowMillis, timeZone)
                val dayBeforeTrigger = NotificationTimeCalculator.computeDueDateReminderMillis(
                    dueDateMillis = effectiveDue,
                    daysBefore = 1,
                    timeZone = timeZone,
                    triggerHour = prefs.notifLoanReminderHour,
                    triggerMinute = prefs.notifLoanReminderMinute
                )
                val pi = buildRecurringBillPendingIntent(context, bill.id)
                if (dayBeforeTrigger > nowMillis) {
                    scheduleAlarm(alarmManager, dayBeforeTrigger, pi)
                } else {
                    alarmManager.cancel(pi)
                }
            }
        }

        val staleIds = previouslyScheduledIds - activeIds
        staleIds.forEach { oldId ->
            alarmManager.cancel(buildRecurringBillPendingIntent(context, oldId))
        }
        store.edit()
            .putStringSet(KEY_SCHEDULED_RECURRING_BILL_IDS, activeIds)
            .apply()
    }

    /**
     * Serial 5: Posts a localized 1-day-before reminder for a recurring bill or subscription,
     * strictly deduped per (bill.id, dueDayKey) so the same due occurrence never notifies twice.
     */
    fun postRecurringBillDueTomorrowIfNeeded(
        context: Context,
        prefs: UserPrefs,
        bill: RecurringBillItem,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        deviceLocale: Locale = Locale.getDefault()
    ): NotificationLogItem? {
        if (!prefs.notifRecurringBillEnabled || !bill.isActive || bill.nextDueDateMillis <= 0L) return null
        val effectiveDue = bill.effectiveDueDateMillis(nowMillis, timeZone)
        val daysUntil = NotificationTimeCalculator.localCalendarDaysUntil(effectiveDue, nowMillis, timeZone)
        if (daysUntil != 1) return null

        val dueDayKey = NotificationTimeCalculator.localDayKey(effectiveDue, timeZone)
        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        val dedupKey = "${KEY_DEDUP_PREFIX}recurring_bill_${bill.id}_$dueDayKey"
        if (store.getBoolean(dedupKey, false)) return null
        store.edit().putBoolean(dedupKey, true).apply()

        val resolvedLang = NotificationBatch1Strings.resolveLanguage(
            appLanguage = prefs.language,
            hasExplicitAppLanguage = prefs.hasExplicitLanguage,
            deviceLocale = deviceLocale
        )
        val b1 = NotificationBatch1Strings.forLanguage(resolvedLang)
        val dateLocale = Locale.forLanguageTag(resolvedLang.code)
        val dueDateLabel = SimpleDateFormat("d MMM", dateLocale).apply {
            this.timeZone = timeZone
        }.format(Date(effectiveDue))
        val amountLabel = if (bill.amount > 0.0) {
            BdtFormatter.formatCurrency(bill.amount, bill.currencyCode, resolvedLang)
        } else {
            null
        }
        val title = b1.recurringBillNotifTitle
        val body = b1.formatRecurringBillBody(
            name = bill.name,
            amountLabel = amountLabel,
            dueDateLabel = dueDateLabel
        )
        val notifId = NOTIF_ID_RECURRING_BILL_BASE + (abs(bill.id.hashCode()) % 900)
        AmarHisabNotificationManager.ensureChannels(context, resolvedLang)
        AmarHisabNotificationManager.postSystemNotification(
            context = context,
            notificationId = notifId,
            channelId = AmarHisabNotificationManager.CHANNEL_DUES_REMINDERS,
            title = title,
            body = body,
            route = NotificationActionRoute.OPEN_RECURRING_BILLS,
            avatarUrl = prefs.effectiveAvatarUrl
        )
        return NotificationLogItem(
            id = "recurring_bill_${bill.id}_$dueDayKey",
            title = title,
            body = body,
            category = NotificationCategory.RECURRING_BILL,
            route = NotificationActionRoute.OPEN_RECURRING_BILLS,
            timestampMillis = nowMillis,
            isWarning = false
        )
    }

    fun evaluateDueTomorrowRecurringBills(
        context: Context,
        prefs: UserPrefs,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        deviceLocale: Locale = Locale.getDefault()
    ): List<NotificationLogItem> {
        if (!prefs.notifRecurringBillEnabled || prefs.recurringBills.isEmpty()) return emptyList()
        return prefs.recurringBills.mapNotNull { bill ->
            postRecurringBillDueTomorrowIfNeeded(
                context = context,
                prefs = prefs,
                bill = bill,
                nowMillis = nowMillis,
                timeZone = timeZone,
                deviceLocale = deviceLocale
            )
        }
    }

    /**
     * Serial 7: Pure evaluator computing active category budget hits (>= 80% warning or >= 100% exceeded)
     * across all configured categories and currencies, using the exact same matching logic as PlanScreen.
     */
    fun computeCategoryBudgetHits(
        prefs: UserPrefs,
        transactions: List<TransactionEntity>,
        categoryBudgets: List<CategoryBudgetEntity>,
        loans: List<LoanEntity> = emptyList(),
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        displayLanguage: AppLanguage = prefs.language
    ): List<CategoryBudgetThresholdHit> {
        if (categoryBudgets.isEmpty() || transactions.isEmpty()) return emptyList()

        val nowCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val currentMonth = nowCal.get(Calendar.MONTH)
        val currentYear = nowCal.get(Calendar.YEAR)

        val monthExpenses = transactions.filter { tx ->
            if (!LoanCategoryCodec.countsAsOrdinaryExpense(tx, prefs, loans)) return@filter false
            val txCal = Calendar.getInstance(timeZone).apply { timeInMillis = tx.timestamp }
            txCal.get(Calendar.MONTH) == currentMonth && txCal.get(Calendar.YEAR) == currentYear
        }
        if (monthExpenses.isEmpty()) return emptyList()

        val budgetCurrencies = linkedSetOf<String>()
        budgetCurrencies += AppCurrency.fromCode(prefs.mainCurrencyCode).code
        categoryBudgets.forEach { entity ->
            if (entity.limitAmount > 0.0) {
                val parts = entity.categoryName.split("::")
                if (parts.size == 2 && parts[1].isNotBlank()) {
                    budgetCurrencies += AppCurrency.fromCode(parts[1]).code
                }
            }
        }

        val activeExpenseCategories = BuiltInCategoriesCatalog.orderedMergedFor(
            type = TransactionType.EXPENSE,
            overrides = prefs.managedCategoryOverrides,
            deletedIds = prefs.deletedCategoryIds,
            savedOrder = prefs.categoryOrderExpense,
            sortMode = prefs.categorySortMode
        ).filter { it.isActive }

        val hits = mutableListOf<CategoryBudgetThresholdHit>()
        for (currencyCode in budgetCurrencies) {
            for (cat in activeExpenseCategories) {
                val limit = CategoryBudgetKeyCodec.resolveManagedLimit(
                    categoryBudgets = categoryBudgets,
                    managedCategory = cat,
                    currencyCode = currencyCode,
                    mainCurrencyCode = prefs.mainCurrencyCode
                )
                if (limit <= 0.0) continue

                val primaryLegacy = CategoryBudgetKeyCodec.primaryLegacyCategoryOrNull(cat.id)
                val spent = monthExpenses
                    .filter { tx ->
                        if (AppCurrency.fromCode(tx.currencyCode).code != currencyCode) return@filter false
                        val resolved = LoanCategoryCodec.resolveDisplayCategory(
                            tx = tx,
                            prefs = prefs,
                            language = displayLanguage,
                            loans = loans
                        )
                        when {
                            resolved.categoryId != null -> resolved.categoryId == cat.id
                            primaryLegacy != null -> tx.category == primaryLegacy
                            else -> CustomLabelLocalizationEngine.matchesAnyLabel(
                                query = tx.subcategory,
                                en = cat.en,
                                bn = cat.bn,
                                originalLabel = cat.originalLabel,
                                translations = cat.translations
                            ) ||
                                (cat.en.isNotBlank() && tx.title.contains(cat.en, ignoreCase = true)) ||
                                (cat.bn.isNotBlank() && tx.title.contains(cat.bn, ignoreCase = true)) ||
                                cat.subcategories.any { sub ->
                                    CustomLabelLocalizationEngine.matchesAnyLabel(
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

                if (spent <= 0.0) continue
                val pct = ((spent / limit) * 100.0).toInt()
                if (pct >= 80) {
                    val tier = if (pct >= 100) "100" else "80"
                    val budgetKey = CategoryBudgetKeyCodec.encodeManaged(cat.id, currencyCode)
                    hits += CategoryBudgetThresholdHit(
                        budgetKey = budgetKey,
                        categoryId = cat.id,
                        categoryLabel = cat.label(displayLanguage),
                        currencyCode = currencyCode,
                        spent = spent,
                        limit = limit,
                        pct = pct,
                        tier = tier
                    )
                }
            }
        }
        return hits
    }

    /**
     * Serial 7: Evaluates Category Budgets at 80% and 100% and posts deduped localized notifications
     * (once per category per threshold per month), distinct from Monthly Budget alerts.
     */
    fun evaluateCategoryBudgetAlerts(
        context: Context,
        prefs: UserPrefs,
        transactions: List<TransactionEntity>,
        categoryBudgets: List<CategoryBudgetEntity>,
        loans: List<LoanEntity> = emptyList(),
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        deviceLocale: Locale = Locale.getDefault()
    ): List<NotificationLogItem> {
        if (!prefs.notifCategoryBudgetEnabled || categoryBudgets.isEmpty() || transactions.isEmpty()) {
            return emptyList()
        }

        val resolvedLang = NotificationBatch1Strings.resolveLanguage(
            appLanguage = prefs.language,
            hasExplicitAppLanguage = prefs.hasExplicitLanguage,
            deviceLocale = deviceLocale
        )
        val b1 = NotificationBatch1Strings.forLanguage(resolvedLang)
        val monthKey = NotificationTimeCalculator.localMonthKey(nowMillis, timeZone)
        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        val hits = computeCategoryBudgetHits(
            prefs = prefs,
            transactions = transactions,
            categoryBudgets = categoryBudgets,
            loans = loans,
            nowMillis = nowMillis,
            timeZone = timeZone,
            displayLanguage = resolvedLang
        )

        val triggered = mutableListOf<NotificationLogItem>()
        for (hit in hits) {
            val dedupKey = "${KEY_DEDUP_PREFIX}cat_budget_${hit.budgetKey}_${monthKey}_${hit.tier}"
            if (store.getBoolean(dedupKey, false)) continue
            store.edit().putBoolean(dedupKey, true).apply()

            val pctLabel = if (resolvedLang == AppLanguage.BN) {
                BdtFormatter.toBanglaDigits("${hit.pct}%")
            } else {
                "${hit.pct}%"
            }
            val spentLabel = BdtFormatter.formatCurrency(hit.spent, hit.currencyCode, resolvedLang)
            val limitLabel = BdtFormatter.formatCurrency(hit.limit, hit.currencyCode, resolvedLang)
            val title = b1.formatCategoryBudgetTitle(
                categoryName = hit.categoryLabel,
                pctLabel = pctLabel,
                exceeded = hit.pct >= 100
            )
            val body = b1.formatCategoryBudgetBody(
                spentLabel = spentLabel,
                limitLabel = limitLabel
            )
            val notifId = NOTIF_ID_CATEGORY_BUDGET_BASE + (abs(hit.budgetKey.hashCode()) % 2000)
            AmarHisabNotificationManager.ensureChannels(context, resolvedLang)
            AmarHisabNotificationManager.postSystemNotification(
                context = context,
                notificationId = notifId,
                channelId = AmarHisabNotificationManager.CHANNEL_THRESHOLD_ALERTS,
                title = title,
                body = body,
                route = NotificationActionRoute.OPEN_PLAN_BUDGETS,
                avatarUrl = prefs.effectiveAvatarUrl
            )
            triggered += NotificationLogItem(
                id = "cat_budget_${hit.budgetKey}_${monthKey}_${hit.tier}",
                title = title,
                body = body,
                category = NotificationCategory.CATEGORY_BUDGET,
                route = NotificationActionRoute.OPEN_PLAN_BUDGETS,
                timestampMillis = nowMillis,
                isWarning = true
            )
        }
        return triggered
    }

    /**
     * Serial 15: Posts a localized Sync Problem notification ONLY on genuine sync failure,
     * including the exact error code/reason (and failing collection/item when known) so users
     * can see why sync failed, throttled sensibly for identical errors so retries never spam.
     */
    fun postSyncProblemNotificationIfNeeded(
        context: Context,
        prefs: UserPrefs,
        nowMillis: Long = System.currentTimeMillis(),
        deviceLocale: Locale = Locale.getDefault(),
        throttleMillis: Long = SYNC_PROBLEM_THROTTLE_MILLIS,
        errorDetail: String? = null
    ): NotificationLogItem? {
        if (!prefs.notifSyncProblemEnabled) return null

        val cleanDetail = errorDetail?.trim().orEmpty().take(240)
        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        val lastNotifiedAt = store.getLong(KEY_SYNC_PROBLEM_LAST_AT, 0L)
        val lastDetail = store.getString(KEY_SYNC_PROBLEM_LAST_DETAIL, "").orEmpty()
        val detailChanged = cleanDetail.isNotBlank() && cleanDetail != lastDetail
        if (!detailChanged &&
            lastNotifiedAt > 0L &&
            nowMillis >= lastNotifiedAt &&
            (nowMillis - lastNotifiedAt) < throttleMillis
        ) {
            return null
        }
        store.edit()
            .putLong(KEY_SYNC_PROBLEM_LAST_AT, nowMillis)
            .putString(KEY_SYNC_PROBLEM_LAST_DETAIL, cleanDetail)
            .apply()

        val resolvedLang = NotificationBatch1Strings.resolveLanguage(
            appLanguage = prefs.language,
            hasExplicitAppLanguage = prefs.hasExplicitLanguage,
            deviceLocale = deviceLocale
        )
        val b1 = NotificationBatch1Strings.forLanguage(resolvedLang)
        val body = if (cleanDetail.isNotBlank()) {
            "${b1.syncProblemNotifBody}\n$cleanDetail"
        } else {
            b1.syncProblemNotifBody
        }
        AmarHisabNotificationManager.ensureChannels(context, resolvedLang)
        AmarHisabNotificationManager.postSystemNotification(
            context = context,
            notificationId = NOTIF_ID_SYNC_PROBLEM,
            channelId = AmarHisabNotificationManager.CHANNEL_SYNC_ALERTS,
            title = b1.syncProblemNotifTitle,
            body = body,
            route = NotificationActionRoute.OPEN_SYNC_RETRY,
            avatarUrl = prefs.effectiveAvatarUrl
        )
        return NotificationLogItem(
            id = "sync_problem_alert",
            title = b1.syncProblemNotifTitle,
            body = body,
            category = NotificationCategory.SYNC_PROBLEM,
            route = NotificationActionRoute.OPEN_SYNC_RETRY,
            timestampMillis = nowMillis,
            isWarning = true
        )
    }

    /**
     * Clears any active Sync Problem notification and resets the failure throttle cleanly
     * when sync recovers silently.
     */
    fun clearSyncProblemState(context: Context) {
        context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SYNC_PROBLEM_LAST_AT)
            .remove(KEY_SYNC_PROBLEM_LAST_DETAIL)
            .apply()
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIF_ID_SYNC_PROBLEM) }
    }

    internal fun buildRecurringBillPendingIntent(
        context: Context,
        billId: String
    ): PendingIntent {
        val intent = Intent(context, AmarHisabNotificationReceiver::class.java).apply {
            action = ACTION_RECURRING_BILL_REMINDER
            putExtra(EXTRA_RECURRING_BILL_ID, billId)
        }
        val reqCode = REQ_CODE_RECURRING_BILL_BASE + (abs(billId.hashCode()) % 1500)
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
