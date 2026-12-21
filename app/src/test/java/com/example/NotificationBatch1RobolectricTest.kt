package com.example

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.AppUpdateInfo
import com.example.data.local.CategoryBudgetEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import com.example.data.model.ExpenseCategory
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.AppUpdateStrings
import com.example.localization.NotificationBatch1Strings
import com.example.notifications.NotificationActionRoute
import com.example.notifications.NotificationBatch1Triggers
import com.example.notifications.NotificationCategory
import com.example.notifications.RecurringBillCycle
import com.example.notifications.RecurringBillItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotificationBatch1RobolectricTest {

    private lateinit var app: Application
    private lateinit var notifManager: NotificationManager

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notifManager.cancelAll()
        app.getSharedPreferences("amar_hisab_notif_scheduler_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun all40Languages_haveCompleteBatch1Localization_andZeroProviderNames() {
        val forbiddenTerms = listOf("firebase", "firestore", "vercel", "github")
        assertEquals(40, AppLanguage.entries.size)

        AppLanguage.entries.forEach { lang ->
            val s = NotificationBatch1Strings.forLanguage(lang)
            val allFields = listOf(
                s.appUpdateSettingTitle,
                s.appUpdateSettingSubtitle,
                s.appUpdateNotifTitle,
                s.appUpdateNotifBodyWithVersion,
                s.appUpdateNotifBodyGeneric,
                s.appUpdateChannelName,
                s.recurringBillSettingTitle,
                s.recurringBillSettingSubtitle,
                s.recurringBillNotifTitle,
                s.recurringBillNotifBodyWithAmount,
                s.recurringBillNotifBodyNoAmount,
                s.recurringBillsEmptyText,
                s.recurringBillsAddButton,
                s.recurringBillNameLabel,
                s.recurringBillAmountLabel,
                s.recurringBillDueDateLabel,
                s.recurringBillCycleMonthly,
                s.recurringBillCycleWeekly,
                s.recurringBillCycleYearly,
                s.recurringBillSaveButton,
                s.recurringBillCancelButton,
                s.recurringBillDeleteContentDesc,
                s.recurringBillCountTemplate,
                s.categoryBudgetSettingTitle,
                s.categoryBudgetSettingSubtitle,
                s.categoryBudgetWarnTitleTemplate,
                s.categoryBudgetExceededTitleTemplate,
                s.categoryBudgetBodyTemplate,
                s.syncProblemSettingTitle,
                s.syncProblemSettingSubtitle,
                s.syncProblemNotifTitle,
                s.syncProblemNotifBody,
                s.syncProblemChannelName,
                s.logoutSyncingTitle,
                s.logoutSyncingBody,
                s.logoutOfflineTitle,
                s.logoutOfflineBody,
                s.logoutSyncIncompleteTitle,
                s.logoutSyncIncompleteBody,
                s.logoutRetrySyncButton,
                s.logoutCancelButton,
                s.alertsActiveCountTemplate
            )
            allFields.forEach { text ->
                assertTrue("Blank Batch 1 string for $lang", text.isNotBlank())
                forbiddenTerms.forEach { forbidden ->
                    assertFalse(
                        "Forbidden provider term '$forbidden' leaked in $lang: $text",
                        text.contains(forbidden, ignoreCase = true)
                    )
                }
            }

            // Also verify AppUpdateStrings has zero provider names
            val u = AppUpdateStrings.forLanguage(lang)
            listOf(
                u.dialogTitle,
                u.newVersionPrefix,
                u.laterButton,
                u.updateNowButton,
                u.checkUpdatesTitle,
                u.checkingSubtitle,
                u.latestVersionTemplate,
                u.currentVersionTemplate
            ).forEach { text ->
                assertTrue("Blank update string for $lang", text.isNotBlank())
                forbiddenTerms.forEach { forbidden ->
                    assertFalse(
                        "Forbidden provider term '$forbidden' leaked in AppUpdateStrings ($lang): $text",
                        text.contains(forbidden, ignoreCase = true)
                    )
                }
            }
        }
    }

    @Test
    fun legacyBackgroundSyncWireName_decodesToSyncProblem() {
        assertEquals(
            NotificationCategory.SYNC_PROBLEM,
            NotificationCategory.fromWireName("BACKGROUND_SYNC")
        )
        assertEquals(
            NotificationCategory.SYNC_PROBLEM,
            NotificationCategory.fromWireName("SYNC_PROBLEM")
        )
    }

    @Test
    fun serial1_appUpdateNotification_postsOncePerVersionCode_andRespectsToggle() {
        val updateV2 = AppUpdateInfo(
            versionCode = 200,
            versionName = "2.0.0",
            apkUrl = "https://example.com/v2.apk",
            landingUrl = "https://example.com",
            minSupportedVersionCode = 1,
            notesBn = "নতুন ফিচার",
            notesEn = "New features"
        )
        val prefsDisabled = UserPrefs(
            language = AppLanguage.EN,
            hasExplicitLanguage = true,
            notifAppUpdateEnabled = false
        )
        assertNull(
            "Disabled App Update toggle must suppress notification",
            NotificationBatch1Triggers.postAppUpdateNotificationIfNeeded(
                context = app,
                prefs = prefsDisabled,
                updateInfo = updateV2,
                nowMillis = 1_700_000_000_000L
            )
        )

        val prefsEnabled = prefsDisabled.copy(notifAppUpdateEnabled = true)
        val firstItem = NotificationBatch1Triggers.postAppUpdateNotificationIfNeeded(
            context = app,
            prefs = prefsEnabled,
            updateInfo = updateV2,
            nowMillis = 1_700_000_000_000L
        )
        assertNotNull("First time seeing versionCode=200 must post notification", firstItem)
        assertEquals(NotificationCategory.APP_UPDATE, firstItem!!.category)
        assertEquals(NotificationActionRoute.OPEN_APP_UPDATE, firstItem.route)
        assertTrue(firstItem.body.contains("2.0.0"))

        val duplicateItem = NotificationBatch1Triggers.postAppUpdateNotificationIfNeeded(
            context = app,
            prefs = prefsEnabled,
            updateInfo = updateV2,
            nowMillis = 1_700_000_100_000L
        )
        assertNull("Second check for same versionCode=200 must be deduped", duplicateItem)

        // Newer versionCode=201 should notify again
        val updateV21 = updateV2.copy(versionCode = 201, versionName = "2.1.0")
        val nextItem = NotificationBatch1Triggers.postAppUpdateNotificationIfNeeded(
            context = app,
            prefs = prefsEnabled,
            updateInfo = updateV21,
            nowMillis = 1_700_000_200_000L
        )
        assertNotNull("Newer versionCode=201 must post once", nextItem)
        assertTrue(nextItem!!.body.contains("2.1.0"))
    }

    @Test
    fun serial5_recurringBillReminder_triggersOneDayBeforeDue_deduped_andRespectsToggle() {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val nowMillis = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JUNE, 10, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val tomorrowDueMillis = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JUNE, 11, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val inThreeDaysDueMillis = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JUNE, 13, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val billTomorrow = RecurringBillItem(
            id = "bill_netflix",
            name = "Netflix",
            amount = 1200.0,
            currencyCode = "BDT",
            nextDueDateMillis = tomorrowDueMillis,
            cycle = RecurringBillCycle.MONTHLY,
            isActive = true
        )
        val billLater = RecurringBillItem(
            id = "bill_wifi",
            name = "Home WiFi",
            amount = 1000.0,
            currencyCode = "BDT",
            nextDueDateMillis = inThreeDaysDueMillis,
            cycle = RecurringBillCycle.MONTHLY,
            isActive = true
        )

        // Verify JSON codec roundtrip
        val encoded = RecurringBillItem.encodeListToJson(listOf(billTomorrow, billLater))
        val decoded = RecurringBillItem.decodeListFromJson(encoded)
        assertEquals(2, decoded.size)
        assertEquals("Netflix", decoded[0].name)

        // Toggle OFF -> no notifications
        val disabledPrefs = UserPrefs(
            language = AppLanguage.EN,
            hasExplicitLanguage = true,
            notifRecurringBillEnabled = false,
            recurringBills = listOf(billTomorrow, billLater)
        )
        assertTrue(
            NotificationBatch1Triggers.evaluateDueTomorrowRecurringBills(
                context = app,
                prefs = disabledPrefs,
                nowMillis = nowMillis,
                timeZone = tz,
                deviceLocale = Locale.US
            ).isEmpty()
        )

        // Toggle ON -> triggers ONLY for bill due tomorrow, includes name + amount + date, routes to OPEN_RECURRING_BILLS
        val enabledPrefs = disabledPrefs.copy(notifRecurringBillEnabled = true)
        val firstBatch = NotificationBatch1Triggers.evaluateDueTomorrowRecurringBills(
            context = app,
            prefs = enabledPrefs,
            nowMillis = nowMillis,
            timeZone = tz,
            deviceLocale = Locale.US
        )
        assertEquals(1, firstBatch.size)
        assertEquals(NotificationCategory.RECURRING_BILL, firstBatch[0].category)
        assertEquals(NotificationActionRoute.OPEN_RECURRING_BILLS, firstBatch[0].route)
        assertTrue("Body must include bill name", firstBatch[0].body.contains("Netflix"))
        assertTrue(
            "Body must include amount",
            firstBatch[0].body.contains("1,200") || firstBatch[0].body.contains("1200")
        )

        // Second evaluation on same day must be deduped (0 new notifications)
        val secondBatch = NotificationBatch1Triggers.evaluateDueTomorrowRecurringBills(
            context = app,
            prefs = enabledPrefs,
            nowMillis = nowMillis,
            timeZone = tz,
            deviceLocale = Locale.US
        )
        assertTrue("Duplicate 1-day-before reminder must be suppressed", secondBatch.isEmpty())
    }

    @Test
    fun serial7_categoryBudgetAlerts_triggerAt80And100_dedupedPerMonth_andIndependentOfMonthlyBudgetToggle() {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val nowMillis = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JULY, 15, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Monthly budget toggle is OFF, Category budget toggle is ON -> must still trigger!
        val prefs = UserPrefs(
            language = AppLanguage.EN,
            hasExplicitLanguage = true,
            mainCurrencyCode = "BDT",
            notifBudgetAlerts = false,
            notifCategoryBudgetEnabled = true
        )
        val budgets = listOf(
            CategoryBudgetEntity(categoryName = ExpenseCategory.GROCERIES.name, limitAmount = 10_000.0)
        )

        // 1) Spend 8,200 (82%) -> triggers 80% warning once
        val tx82 = listOf(
            TransactionEntity(
                id = 1L,
                title = "Supermarket",
                amount = 8_200.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.GROCERIES,
                accountId = 1L,
                currencyCode = "BDT",
                timestamp = nowMillis
            )
        )
        val hits82 = NotificationBatch1Triggers.evaluateCategoryBudgetAlerts(
            context = app,
            prefs = prefs,
            transactions = tx82,
            categoryBudgets = budgets,
            loans = emptyList(),
            nowMillis = nowMillis,
            timeZone = tz,
            deviceLocale = Locale.US
        )
        assertEquals(1, hits82.size)
        assertEquals(NotificationCategory.CATEGORY_BUDGET, hits82[0].category)
        assertEquals(NotificationActionRoute.OPEN_PLAN_BUDGETS, hits82[0].route)
        assertTrue(hits82[0].title.contains("82%"))

        // 2) Spend 8,800 (88%) -> still in 80% tier, MUST be deduped!
        val tx88 = tx82 + TransactionEntity(
            id = 2L,
            title = "Vegetables",
            amount = 600.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.GROCERIES,
            accountId = 1L,
            currencyCode = "BDT",
            timestamp = nowMillis + 1_000L
        )
        val hits88 = NotificationBatch1Triggers.evaluateCategoryBudgetAlerts(
            context = app,
            prefs = prefs,
            transactions = tx88,
            categoryBudgets = budgets,
            loans = emptyList(),
            nowMillis = nowMillis,
            timeZone = tz,
            deviceLocale = Locale.US
        )
        assertTrue("80% tier must only trigger once per month", hits88.isEmpty())

        // 3) Spend 10,500 (105%) -> crosses 100% tier, triggers ONCE!
        val tx105 = tx88 + TransactionEntity(
            id = 3L,
            title = "Bulk Rice",
            amount = 1_700.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.GROCERIES,
            accountId = 1L,
            currencyCode = "BDT",
            timestamp = nowMillis + 2_000L
        )
        val hits105 = NotificationBatch1Triggers.evaluateCategoryBudgetAlerts(
            context = app,
            prefs = prefs,
            transactions = tx105,
            categoryBudgets = budgets,
            loans = emptyList(),
            nowMillis = nowMillis,
            timeZone = tz,
            deviceLocale = Locale.US
        )
        assertEquals("Crossing 100% must trigger exceeded notification once", 1, hits105.size)
        assertTrue(hits105[0].title.contains("105%"))

        // 4) Spend 11,500 (115%) -> still in 100% tier, MUST be deduped!
        val tx115 = tx105 + TransactionEntity(
            id = 4L,
            title = "Fruits",
            amount = 1_000.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.GROCERIES,
            accountId = 1L,
            currencyCode = "BDT",
            timestamp = nowMillis + 3_000L
        )
        val hits115 = NotificationBatch1Triggers.evaluateCategoryBudgetAlerts(
            context = app,
            prefs = prefs,
            transactions = tx115,
            categoryBudgets = budgets,
            loans = emptyList(),
            nowMillis = nowMillis,
            timeZone = tz,
            deviceLocale = Locale.US
        )
        assertTrue("100% tier must only trigger once per month", hits115.isEmpty())

        // 5) Toggle OFF -> suppresses new category alerts
        val disabledPrefs = prefs.copy(notifCategoryBudgetEnabled = false)
        val foodBudget = budgets + CategoryBudgetEntity(categoryName = ExpenseCategory.FOOD_DINING.name, limitAmount = 1_000.0)
        val txFood = tx115 + TransactionEntity(
            id = 5L,
            title = "Dinner",
            amount = 1_200.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.FOOD_DINING,
            accountId = 1L,
            currencyCode = "BDT",
            timestamp = nowMillis + 4_000L
        )
        val hitsDisabled = NotificationBatch1Triggers.evaluateCategoryBudgetAlerts(
            context = app,
            prefs = disabledPrefs,
            transactions = txFood,
            categoryBudgets = foodBudget,
            loans = emptyList(),
            nowMillis = nowMillis,
            timeZone = tz,
            deviceLocale = Locale.US
        )
        assertTrue("Disabled Category Budget toggle must suppress alert", hitsDisabled.isEmpty())
    }

    @Test
    fun serial15_syncProblemNotification_isThrottled_clearedOnSuccess_andRespectsToggle() {
        val prefsDisabled = UserPrefs(
            language = AppLanguage.EN,
            hasExplicitLanguage = true,
            notifSyncProblemEnabled = false
        )
        assertNull(
            "Disabled Sync Problem toggle must suppress notification",
            NotificationBatch1Triggers.postSyncProblemNotificationIfNeeded(
                context = app,
                prefs = prefsDisabled,
                nowMillis = 1_000_000L
            )
        )

        val prefsEnabled = prefsDisabled.copy(notifSyncProblemEnabled = true)
        val firstErrorDetail = "PERMISSION_DENIED on transactions/tx_7 (Lunch): Missing permissions"
        val firstFailure = NotificationBatch1Triggers.postSyncProblemNotificationIfNeeded(
            context = app,
            prefs = prefsEnabled,
            nowMillis = 1_000_000L,
            errorDetail = firstErrorDetail
        )
        assertNotNull("First sync failure must post notification with exact error detail", firstFailure)
        assertEquals(NotificationCategory.SYNC_PROBLEM, firstFailure!!.category)
        assertEquals(NotificationActionRoute.OPEN_SYNC_RETRY, firstFailure.route)
        assertFalse(firstFailure.title.contains("Firebase", ignoreCase = true))
        assertTrue(
            "Notification body must include exact error code and failing item",
            firstFailure.body.contains("PERMISSION_DENIED") && firstFailure.body.contains("transactions/tx_7")
        )

        val throttled = NotificationBatch1Triggers.postSyncProblemNotificationIfNeeded(
            context = app,
            prefs = prefsEnabled,
            nowMillis = 1_000_000L + 60_000L,
            errorDetail = firstErrorDetail
        )
        assertNull("Repeated identical sync failure within 15 min cooldown must be throttled", throttled)

        // A genuinely different error reason should immediately update the notification so user sees latest cause
        val updatedError = NotificationBatch1Triggers.postSyncProblemNotificationIfNeeded(
            context = app,
            prefs = prefsEnabled,
            nowMillis = 1_000_000L + 90_000L,
            errorDetail = "UNAUTHENTICATED on accounts/acc_1: Token expired"
        )
        assertNotNull("Distinct sync error detail should update notification immediately", updatedError)
        assertTrue(updatedError!!.body.contains("UNAUTHENTICATED"))

        // After sync succeeds, cooldown resets so a later genuine failure can notify again
        NotificationBatch1Triggers.clearSyncProblemState(app)
        val afterReset = NotificationBatch1Triggers.postSyncProblemNotificationIfNeeded(
            context = app,
            prefs = prefsEnabled,
            nowMillis = 1_000_000L + 120_000L,
            errorDetail = firstErrorDetail
        )
        assertNotNull("After clearSyncProblemState, a new genuine failure must notify again", afterReset)
    }
}
