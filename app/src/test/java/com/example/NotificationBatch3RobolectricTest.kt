package com.example

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.core.APP_UPDATE_MANIFEST_URL
import com.example.core.DeviceTimeContext
import com.example.data.local.UserPrefs
import com.example.localization.AppLanguage
import com.example.localization.AppUpdateStrings
import com.example.localization.NotificationBatch1Strings
import com.example.localization.NotificationBatch2Strings
import com.example.localization.NotificationBatch3Strings
import com.example.localization.StringsProvider
import com.example.notifications.AmarHisabNotificationManager
import com.example.notifications.NotificationActionRoute
import com.example.notifications.NotificationBatch3Triggers
import com.example.notifications.NotificationCategory
import com.example.notifications.VoiceAlertScriptBuilder
import com.example.ui.screens.NotificationSettingsSection
import com.example.ui.theme.AmarHisabTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotificationBatch3RobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("amar_hisab_notif_scheduler_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancelAll()
    }

    @Test
    fun all40LanguagesHaveCompleteLocalizationAcrossAll15CategoriesAndZeroProviderNames() {
        assertEquals(40, AppLanguage.entries.size)
        val forbiddenTerms = listOf(
            "firebase",
            "firestore",
            "vercel",
            "github",
            "background sync",
            "high spend card",
            "due loan"
        )

        AppLanguage.entries.forEach { lang ->
            val b1 = NotificationBatch1Strings.forLanguage(lang)
            val b2 = NotificationBatch2Strings.forLanguage(lang)
            val b3 = NotificationBatch3Strings.forLanguage(lang)
            val upd = AppUpdateStrings.forLanguage(lang)
            val voiceTitle = VoiceAlertScriptBuilder.featureTitle(lang)

            val texts = listOf(
                // Batch 1 (Serial 1, 5, 7, 15)
                b1.appUpdateSettingTitle,
                b1.appUpdateSettingSubtitle,
                b1.appUpdateNotifTitle,
                b1.formatAppUpdateBody("2.5.0"),
                b1.appUpdateChannelName,
                b1.recurringBillSettingTitle,
                b1.recurringBillSettingSubtitle,
                b1.recurringBillNotifTitle,
                b1.formatRecurringBillBody("Internet", "৳1,000", "2026-05-01"),
                b1.categoryBudgetSettingTitle,
                b1.categoryBudgetSettingSubtitle,
                b1.syncProblemSettingTitle,
                b1.syncProblemSettingSubtitle,
                b1.syncProblemNotifTitle,
                b1.syncProblemNotifBody,
                b1.syncProblemChannelName,
                b1.logoutOfflineTitle,
                b1.logoutOfflineBody,
                b1.logoutSyncIncompleteTitle,
                b1.logoutSyncIncompleteBody,
                // Batch 2 (Serial 10, 11, 12, 13)
                b2.unusualSpendSettingTitle,
                b2.unusualSpendSettingSubtitle,
                b2.unusualSpendNotifTitle,
                b2.lowWalletSettingTitle,
                b2.lowWalletSettingSubtitle,
                b2.lowWalletNotifTitle,
                b2.savingsGoalSettingTitle,
                b2.savingsGoalSettingSubtitle,
                b2.periodicSummarySettingTitle,
                b2.periodicSummarySettingSubtitle,
                b2.periodicSummaryChannelName,
                b2.weeklySummaryNotifTitle,
                b2.monthlySummaryNotifTitle,
                // Batch 3 (Serial 14 + upgraded Serial 2, 3, 4, 6, 8, 9)
                b3.backupSettingTitle,
                b3.backupSettingSubtitle,
                b3.backupChannelName,
                b3.backupReminderTitle,
                b3.backupReminderBody,
                b3.backupSuccessTitle,
                b3.backupSuccessBody,
                b3.backupFailureTitle,
                b3.backupFailureBody,
                b3.dailySettingTitle,
                b3.formatDailySubtitleOn("9:00 PM"),
                b3.dailySettingSubtitleOff,
                b3.dailyChannelName,
                b3.dailyNotifTitle,
                b3.dailyNotifBody,
                b3.formatVoiceSubtitleOn("Sir", "9:00 PM"),
                b3.voiceSettingSubtitleOff,
                b3.duesSettingTitle,
                b3.formatDuesSubtitleOn("10:00 AM", true),
                b3.duesSettingSubtitleOff,
                b3.duesChannelName,
                b3.formatDuesTitle(b3.duesPayableLabel, "Rahim", 1),
                b3.formatDuesBody("৳5,000", true),
                b3.monthlyBudgetSettingTitle,
                b3.monthlyBudgetSettingSubtitle,
                b3.thresholdChannelName,
                b3.formatMonthlyBudgetTitle("85%", false),
                b3.formatMonthlyBudgetBody("৳8,500", "৳10,000"),
                b3.creditCardSettingTitle,
                b3.creditCardSettingSubtitle,
                b3.formatCreditCardTitle("Visa", "90%", false, false, true),
                b3.formatCreditCardBody("৳45,000", "৳50,000", false, false, true),
                b3.highDailySpendSettingTitle,
                b3.highDailySpendSettingSubtitle,
                b3.highDailySpendNotifTitle,
                b3.formatHighDailySpendBody("৳4,000", "৳2,000"),
                // AppUpdate + Voice
                upd.dialogTitle,
                upd.updateNowButton,
                upd.laterButton,
                voiceTitle
            )

            texts.forEach { text ->
                assertTrue("Blank string for $lang", text.isNotBlank())
                forbiddenTerms.forEach { term ->
                    assertFalse(
                        "Forbidden term '$term' found in $lang string: $text",
                        text.contains(term, ignoreCase = true)
                    )
                }
            }
        }

        // Spot-check non-EN/non-BN languages are genuinely localized (not falling back to EN)
        val enB3 = NotificationBatch3Strings.forLanguage(AppLanguage.EN)
        listOf(AppLanguage.BN, AppLanguage.AR, AppLanguage.HI, AppLanguage.JA, AppLanguage.ES, AppLanguage.FR).forEach { lang ->
            val localized = NotificationBatch3Strings.forLanguage(lang)
            assertNotEquals("Backup title should be localized for $lang", enB3.backupSettingTitle, localized.backupSettingTitle)
            assertNotEquals("Daily title should be localized for $lang", enB3.dailySettingTitle, localized.dailySettingTitle)
            assertNotEquals("Dues title should be localized for $lang", enB3.duesSettingTitle, localized.duesSettingTitle)
            assertNotEquals("Credit card title should be localized for $lang", enB3.creditCardSettingTitle, localized.creditCardSettingTitle)
        }
    }

    @Test
    fun backupReminderUsesFirstRunGraceBaselineFiresAfter30DaysThrottles7DaysAndResetsAfterBackup() {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val dayMillis = 24L * 60L * 60L * 1000L
        val day0 = Calendar.getInstance(tz).apply {
            set(2026, Calendar.APRIL, 1, 21, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val prefs = UserPrefs(
            language = AppLanguage.EN,
            hasExplicitLanguage = true,
            hasCompletedWelcome = true,
            notifBackupEnabled = true,
            lastUserBackupAtMillis = 0L
        )

        // Day 0: first run with no backup timestamp yet -> records baseline grace, does NOT fire
        val onDay0 = NotificationBatch3Triggers.postBackupReminderIfNeeded(
            context = app,
            prefs = prefs,
            nowMillis = day0,
            timeZone = tz,
            deviceLocale = Locale.US
        )
        assertNull("First run without timestamp must use baseline grace and not fire on day 0", onDay0)

        // Day 29: still under 30 days -> does not fire
        val onDay29 = NotificationBatch3Triggers.postBackupReminderIfNeeded(
            context = app,
            prefs = prefs,
            nowMillis = day0 + 29L * dayMillis,
            timeZone = tz,
            deviceLocale = Locale.US
        )
        assertNull("Should not fire before 30 days elapsed", onDay29)

        // Day 30: fires reminder routing to Settings -> Backup & Restore
        val day30 = day0 + 30L * dayMillis
        val onDay30 = NotificationBatch3Triggers.postBackupReminderIfNeeded(
            context = app,
            prefs = prefs,
            nowMillis = day30,
            timeZone = tz,
            deviceLocale = Locale.US
        )
        assertNotNull("Must fire when >= 30 days elapsed without user backup", onDay30)
        assertEquals(NotificationCategory.BACKUP_REMINDER, onDay30!!.category)
        assertEquals(NotificationActionRoute.OPEN_BACKUP_RESTORE, onDay30.route)
        assertFalse(onDay30.isWarning)

        // Day 33 (3 days after reminder): throttled by 7-day anti-spam window
        val onDay33 = NotificationBatch3Triggers.postBackupReminderIfNeeded(
            context = app,
            prefs = prefs,
            nowMillis = day30 + 3L * dayMillis,
            timeZone = tz,
            deviceLocale = Locale.US
        )
        assertNull("Must throttle reminder to at most once every 7 days", onDay33)

        // Day 37 (7 days after reminder): eligible again
        val day37 = day30 + 7L * dayMillis
        val onDay37 = NotificationBatch3Triggers.postBackupReminderIfNeeded(
            context = app,
            prefs = prefs,
            nowMillis = day37,
            timeZone = tz,
            deviceLocale = Locale.US
        )
        assertNotNull("Must fire again after 7-day throttle expires", onDay37)

        // User performs manual backup on day 37 -> resets 30-day counter
        val resultItem = NotificationBatch3Triggers.postUserBackupResultNotification(
            context = app,
            prefs = prefs,
            succeeded = true,
            nowMillis = day37,
            deviceLocale = Locale.US
        )
        assertNotNull(resultItem)
        val prefsAfterBackup = prefs.copy(lastUserBackupAtMillis = day37)

        // Day 50 (13 days after backup): suppressed
        val onDay50 = NotificationBatch3Triggers.postBackupReminderIfNeeded(
            context = app,
            prefs = prefsAfterBackup,
            nowMillis = day37 + 13L * dayMillis,
            timeZone = tz,
            deviceLocale = Locale.US
        )
        assertNull("Should not remind within 30 days after a successful user backup", onDay50)

        // Day 67 (30 days after backup): fires again
        val onDay67 = NotificationBatch3Triggers.postBackupReminderIfNeeded(
            context = app,
            prefs = prefsAfterBackup,
            nowMillis = day37 + 30L * dayMillis,
            timeZone = tz,
            deviceLocale = Locale.US
        )
        assertNotNull("Should remind again once 30 days pass after last user backup", onDay67)
    }

    @Test
    fun backupReminderSchedulesAtDailyPreferredTimeAndCancelsWhenToggleOff() {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val now = Calendar.getInstance(tz).apply {
            set(2026, Calendar.APRIL, 10, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val prefsOn = UserPrefs(
            language = AppLanguage.EN,
            hasExplicitLanguage = true,
            hasCompletedWelcome = true,
            notifDailyReminderEnabled = false,
            notifLoanReminders = false,
            notifRecurringBillEnabled = false,
            notifPeriodicSummaryEnabled = false,
            notifBackupEnabled = true,
            notifDailyReminderHour = 20,
            notifDailyReminderMinute = 35,
            lastUserBackupAtMillis = now
        )

        AmarHisabNotificationManager.scheduleAllReminders(
            context = app,
            prefs = prefsOn,
            loans = emptyList(),
            nowMillis = now,
            timeZone = tz
        )

        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarm = Shadows.shadowOf(alarmManager)
        val backupAlarm = shadowAlarm.scheduledAlarms.firstOrNull {
            Shadows.shadowOf(it.operation).savedIntent.action == AmarHisabNotificationManager.ACTION_BACKUP_REMINDER
        }
        assertNotNull("Backup reminder alarm must be scheduled when Serial 14 is ON", backupAlarm)

        val triggerCal = Calendar.getInstance(tz).apply { timeInMillis = backupAlarm!!.triggerAtTime }
        assertEquals(20, triggerCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(35, triggerCal.get(Calendar.MINUTE))
        assertTrue(
            "Scheduled trigger must be at least 30 days after last backup",
            backupAlarm!!.triggerAtTime >= now + NotificationBatch3Triggers.BACKUP_STALE_INTERVAL_MILLIS
        )

        // Turning Serial 14 OFF cancels the alarm
        AmarHisabNotificationManager.scheduleAllReminders(
            context = app,
            prefs = prefsOn.copy(notifBackupEnabled = false),
            loans = emptyList(),
            nowMillis = now,
            timeZone = tz
        )
        val remainingBackupAlarms = shadowAlarm.scheduledAlarms.filter {
            Shadows.shadowOf(it.operation).savedIntent.action == AmarHisabNotificationManager.ACTION_BACKUP_REMINDER
        }
        assertTrue("Backup reminder alarm must be cancelled when Serial 14 is OFF", remainingBackupAlarms.isEmpty())
    }

    @Test
    fun userBackupResultPostsSuccessAndFailureAndToggleOffStopsBothReminderAndResult() {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val dayMillis = 24L * 60L * 60L * 1000L
        val now = Calendar.getInstance(tz).apply {
            set(2026, Calendar.MAY, 15, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val prefsOn = UserPrefs(
            language = AppLanguage.BN,
            hasExplicitLanguage = true,
            hasCompletedWelcome = true,
            notifBackupEnabled = true,
            lastUserBackupAtMillis = now - 35L * dayMillis
        )

        val successItem = NotificationBatch3Triggers.postUserBackupResultNotification(
            context = app,
            prefs = prefsOn,
            succeeded = true,
            nowMillis = now,
            deviceLocale = Locale.US
        )
        assertNotNull(successItem)
        assertEquals(NotificationCategory.BACKUP_REMINDER, successItem!!.category)
        assertEquals(NotificationActionRoute.OPEN_BACKUP_RESTORE, successItem.route)
        assertFalse(successItem.isWarning)
        assertEquals(NotificationBatch3Strings.forLanguage(AppLanguage.BN).backupSuccessTitle, successItem.title)

        val failureItem = NotificationBatch3Triggers.postUserBackupResultNotification(
            context = app,
            prefs = prefsOn,
            succeeded = false,
            nowMillis = now + 1000L,
            deviceLocale = Locale.US
        )
        assertNotNull(failureItem)
        assertEquals(NotificationCategory.BACKUP_REMINDER, failureItem!!.category)
        assertEquals(NotificationActionRoute.OPEN_BACKUP_RESTORE, failureItem.route)
        assertTrue(failureItem.isWarning)
        assertEquals(NotificationBatch3Strings.forLanguage(AppLanguage.BN).backupFailureTitle, failureItem.title)

        // Toggle OFF stops BOTH reminder and user backup/export result notifications
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancelAll()
        val prefsOff = prefsOn.copy(notifBackupEnabled = false)

        val suppressedReminder = NotificationBatch3Triggers.postBackupReminderIfNeeded(
            context = app,
            prefs = prefsOff,
            nowMillis = now,
            timeZone = tz
        )
        val suppressedSuccess = NotificationBatch3Triggers.postUserBackupResultNotification(
            context = app,
            prefs = prefsOff,
            succeeded = true,
            nowMillis = now,
            deviceLocale = Locale.US
        )
        val suppressedFailure = NotificationBatch3Triggers.postUserBackupResultNotification(
            context = app,
            prefs = prefsOff,
            succeeded = false,
            nowMillis = now,
            deviceLocale = Locale.US
        )
        assertNull("Toggle OFF must stop backup reminder", suppressedReminder)
        assertNull("Toggle OFF must stop backup success notification", suppressedSuccess)
        assertNull("Toggle OFF must stop backup failure notification", suppressedFailure)
        assertEquals(0, Shadows.shadowOf(nm).allNotifications.size)
    }

    @Test
    fun appUpdateManifestUrlPointsToMyReckonRepository() {
        assertEquals(
            "https://msivertex.github.io/MyReckon/version.json",
            APP_UPDATE_MANIFEST_URL
        )
        assertFalse(APP_UPDATE_MANIFEST_URL.contains("AmarHisab"))
        assertFalse(APP_UPDATE_MANIFEST_URL.contains("Amar-hisab-"))
    }

    @Test
    fun settingsSectionRendersAll15CategoriesInExactSerialOrder1Through15AndSerial14ToggleWorks() {
        val prefs = UserPrefs(
            language = AppLanguage.EN,
            hasExplicitLanguage = true,
            mainCurrencyCode = "BDT"
        )
        var backupToggled: Boolean? = null

        composeRule.setContent {
            AmarHisabTheme {
                Box(modifier = Modifier.height(5000.dp)) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        NotificationSettingsSection(
                            prefs = prefs,
                            strings = StringsProvider.get(AppLanguage.EN),
                            deviceTimeContext = DeviceTimeContext.current(),
                            onSetNotifications = { _, _, _ -> },
                            onSetDailyReminder = { _, _, _ -> },
                            onSetLoanDayBefore = {},
                            onSetHighSpendAlert = {},
                            onSetBackupNotif = { backupToggled = it }
                        )
                    }
                }
            }
        }

        // Exact final 15-category serial order in Settings
        val orderedTags = listOf(
            "settings_toggle_app_update_alert",       // 1  App Update
            "settings_daily_reminder_card",           // 2  Daily
            "settings_voice_alert_card",              // 3  Voice
            "settings_loan_reminder_card",            // 4  Dues
            "settings_recurring_bill_card",           // 5  Recurring bill/subscription
            "settings_toggle_budget_alert",           // 6  Monthly budget
            "settings_toggle_category_budget_alert",  // 7  Category budget
            "settings_toggle_credit_alert",           // 8  Credit card
            "settings_toggle_high_spend_alert",       // 9  High daily spend
            "settings_toggle_unusual_spend_alert",    // 10 Unusual spend
            "settings_low_wallet_balance_card",       // 11 Low wallet balance
            "settings_toggle_savings_goal_alert",     // 12 Savings goal near/complete
            "settings_toggle_periodic_summary_alert", // 13 Weekly/monthly summary
            "settings_toggle_backup_alert",           // 14 Backup reminder + user backup/export result
            "settings_toggle_sync_problem_alert"      // 15 Sync problem (failure only)
        )
        assertEquals(15, orderedTags.size)

        val yPositions = orderedTags.map { tag ->
            composeRule.onNodeWithTag(tag).fetchSemanticsNode().positionInRoot.y
        }
        for (i in 0 until yPositions.lastIndex) {
            assertTrue(
                "Expected ${orderedTags[i]} (${yPositions[i]}) above ${orderedTags[i + 1]} (${yPositions[i + 1]})",
                yPositions[i] < yPositions[i + 1]
            )
        }

        // Verify Serial 14 toggle click callback
        composeRule.onNodeWithTag("settings_toggle_backup_alert").performScrollTo().performClick()
        assertEquals(false, backupToggled)
    }
}
