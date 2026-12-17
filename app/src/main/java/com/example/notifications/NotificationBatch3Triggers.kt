package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.local.UserPrefs
import com.example.localization.NotificationBatch3Strings
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Batch 3 notification triggers (Serial 14 — Backup reminder + user backup/export result):
 *
 * 1) Periodic Backup Reminder:
 *    - Tracks the last successful user-initiated backup/export timestamp locally
 *      ([UserPrefs.lastUserBackupAtMillis]).
 *    - First-run grace baseline: if no user backup timestamp exists yet (`0L`), records the
 *      current local time as a baseline so existing or newly updated users are NOT immediately
 *      spammed on day 0.
 *    - Reminds when >= 30 days have elapsed since the last successful user backup (or baseline),
 *      throttled to at most once every 7 days.
 *    - Scheduled at the user's Daily reminder preferred local time/timezone via AlarmManager.
 *
 * 2) User-initiated Backup/Export Result:
 *    - Fires on manual user backup/export actions ONLY (both success and failure), in simple
 *      localized language with zero internal provider names or error codes.
 *    - Routine automatic cloud sync/save success remains completely silent.
 *
 * 3) Single Toggle (Serial 14):
 *    - Turning [UserPrefs.notifBackupEnabled] OFF cancels the reminder alarm and stops both
 *      the reminder and user backup/export result notifications without blocking backup actions.
 */
object NotificationBatch3Triggers {

    private const val PREFS_SCHEDULER = "amar_hisab_notif_scheduler_prefs"

    const val ACTION_BACKUP_REMINDER = "com.example.action.BACKUP_REMINDER"
    private const val REQ_CODE_BACKUP_REMINDER = 49601

    private const val NOTIF_ID_BACKUP_REMINDER = 59501
    private const val NOTIF_ID_BACKUP_RESULT = 59502

    const val BACKUP_STALE_INTERVAL_MILLIS = 30L * 24L * 60L * 60L * 1000L
    const val BACKUP_REMINDER_THROTTLE_MILLIS = 7L * 24L * 60L * 60L * 1000L

    private const val KEY_BACKUP_BASELINE_AT = "b3_backup_reminder_baseline_at"
    private const val KEY_BACKUP_LAST_REMINDED_AT = "b3_backup_last_reminded_at"

    /**
     * Resolves the reference timestamp used to decide whether 30 days have passed since the last
     * successful user backup/export. When no user backup has ever been recorded (`0L`), stores
     * `nowMillis` once as a sensible first-run baseline so the reminder starts counting from the
     * update/install date rather than firing immediately on first launch.
     */
    fun resolveEffectiveLastBackupMillis(
        context: Context,
        prefs: UserPrefs,
        nowMillis: Long
    ): Long {
        if (prefs.lastUserBackupAtMillis > 0L) {
            return prefs.lastUserBackupAtMillis
        }
        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        val storedBaseline = store.getLong(KEY_BACKUP_BASELINE_AT, 0L)
        if (storedBaseline > 0L) {
            return storedBaseline
        }
        store.edit().putLong(KEY_BACKUP_BASELINE_AT, nowMillis).apply()
        return nowMillis
    }

    /**
     * Schedules the next backup reminder alarm at the user's preferred Daily reminder local time
     * (hour/minute/timezone), or cancels it cleanly when Serial 14 is OFF.
     */
    fun scheduleBackupReminder(
        context: Context,
        alarmManager: AlarmManager,
        prefs: UserPrefs,
        nowMillis: Long,
        timeZone: TimeZone,
        scheduleAlarm: (AlarmManager, Long, PendingIntent) -> Unit
    ): Long? {
        val pi = buildBackupReminderPendingIntent(context)
        if (!prefs.notifBackupEnabled) {
            alarmManager.cancel(pi)
            return null
        }

        val referenceBackupAt = resolveEffectiveLastBackupMillis(context, prefs, nowMillis)
        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        val lastRemindedAt = store.getLong(KEY_BACKUP_LAST_REMINDED_AT, 0L)

        val staleTargetAt = referenceBackupAt + BACKUP_STALE_INTERVAL_MILLIS
        val throttleTargetAt = if (lastRemindedAt > 0L) {
            lastRemindedAt + BACKUP_REMINDER_THROTTLE_MILLIS
        } else {
            0L
        }
        val earliestEligibleAt = maxOf(staleTargetAt, throttleTargetAt, nowMillis + 60_000L)
        val triggerAt = computePreferredTimeOnOrAfter(
            earliestMillis = earliestEligibleAt,
            hour = prefs.notifDailyReminderHour,
            minute = prefs.notifDailyReminderMinute,
            timeZone = timeZone
        )
        scheduleAlarm(alarmManager, triggerAt, pi)
        return triggerAt
    }

    /**
     * Evaluates and posts the 30-day stale backup reminder (throttled to at most once per 7 days).
     * Safe to invoke both from the AlarmManager receiver and as a missed-alarm check on resume.
     */
    fun postBackupReminderIfNeeded(
        context: Context,
        prefs: UserPrefs,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        deviceLocale: Locale = Locale.getDefault()
    ): NotificationLogItem? {
        if (!prefs.notifBackupEnabled || !prefs.hasCompletedWelcome) return null

        val referenceBackupAt = resolveEffectiveLastBackupMillis(context, prefs, nowMillis)
        if ((nowMillis - referenceBackupAt) < BACKUP_STALE_INTERVAL_MILLIS) return null

        val store = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        val lastRemindedAt = store.getLong(KEY_BACKUP_LAST_REMINDED_AT, 0L)
        if (lastRemindedAt > 0L && (nowMillis - lastRemindedAt) < BACKUP_REMINDER_THROTTLE_MILLIS) {
            return null
        }

        val lang = NotificationBatch3Strings.resolveLanguage(
            appLanguage = prefs.language,
            hasExplicitAppLanguage = prefs.hasExplicitLanguage,
            deviceLocale = deviceLocale
        )
        val strings = NotificationBatch3Strings.forLanguage(lang)
        AmarHisabNotificationManager.ensureChannels(context, lang)

        store.edit().putLong(KEY_BACKUP_LAST_REMINDED_AT, nowMillis).apply()

        AmarHisabNotificationManager.postSystemNotification(
            context = context,
            notificationId = NOTIF_ID_BACKUP_REMINDER,
            channelId = AmarHisabNotificationManager.CHANNEL_BACKUP_ALERTS,
            title = strings.backupReminderTitle,
            body = strings.backupReminderBody,
            route = NotificationActionRoute.OPEN_BACKUP_RESTORE,
            avatarUrl = prefs.effectiveAvatarUrl
        )

        val dayKey = NotificationTimeCalculator.localDayKey(nowMillis, timeZone)
        return NotificationLogItem(
            id = "backup_reminder_$dayKey",
            title = strings.backupReminderTitle,
            body = strings.backupReminderBody,
            category = NotificationCategory.BACKUP_REMINDER,
            route = NotificationActionRoute.OPEN_BACKUP_RESTORE,
            timestampMillis = nowMillis,
            isWarning = false
        )
    }

    /**
     * Posts a localized result notification for a USER-initiated backup/export (both success and
     * failure). Always updates the local reminder baseline on success; suppresses the notification
     * cleanly when Serial 14 is toggled OFF.
     */
    fun postUserBackupResultNotification(
        context: Context,
        prefs: UserPrefs,
        succeeded: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
        deviceLocale: Locale = Locale.getDefault()
    ): NotificationLogItem? {
        if (succeeded) {
            context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE).edit()
                .putLong(KEY_BACKUP_BASELINE_AT, nowMillis)
                .remove(KEY_BACKUP_LAST_REMINDED_AT)
                .apply()
        }

        if (!prefs.notifBackupEnabled) return null

        val lang = NotificationBatch3Strings.resolveLanguage(
            appLanguage = prefs.language,
            hasExplicitAppLanguage = prefs.hasExplicitLanguage,
            deviceLocale = deviceLocale
        )
        val strings = NotificationBatch3Strings.forLanguage(lang)
        AmarHisabNotificationManager.ensureChannels(context, lang)

        val title = if (succeeded) strings.backupSuccessTitle else strings.backupFailureTitle
        val body = if (succeeded) strings.backupSuccessBody else strings.backupFailureBody

        AmarHisabNotificationManager.postSystemNotification(
            context = context,
            notificationId = NOTIF_ID_BACKUP_RESULT,
            channelId = AmarHisabNotificationManager.CHANNEL_BACKUP_ALERTS,
            title = title,
            body = body,
            route = NotificationActionRoute.OPEN_BACKUP_RESTORE,
            avatarUrl = prefs.effectiveAvatarUrl
        )

        return NotificationLogItem(
            id = "backup_result_${if (succeeded) "ok" else "err"}_$nowMillis",
            title = title,
            body = body,
            category = NotificationCategory.BACKUP_REMINDER,
            route = NotificationActionRoute.OPEN_BACKUP_RESTORE,
            timestampMillis = nowMillis,
            isWarning = !succeeded
        )
    }

    fun clearBackupReminderState(context: Context) {
        context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE).edit()
            .remove(KEY_BACKUP_BASELINE_AT)
            .remove(KEY_BACKUP_LAST_REMINDED_AT)
            .apply()
    }

    private fun computePreferredTimeOnOrAfter(
        earliestMillis: Long,
        hour: Int,
        minute: Int,
        timeZone: TimeZone
    ): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = earliestMillis
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis < earliestMillis) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    private fun buildBackupReminderPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, AmarHisabNotificationReceiver::class.java).apply {
            action = ACTION_BACKUP_REMINDER
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_CODE_BACKUP_REMINDER,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
