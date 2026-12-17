package com.example

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.DeviceTimeContext
import com.example.data.local.AccountEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.ExpenseCategory
import com.example.data.model.StartOfWeek
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.NotificationBatch2Strings
import com.example.localization.StringsProvider
import com.example.notifications.AmarHisabNotificationManager
import com.example.notifications.NotificationActionRoute
import com.example.notifications.NotificationBatch2Triggers
import com.example.notifications.NotificationCategory
import com.example.ui.screens.NotificationSettingsSection
import com.example.ui.theme.AmarHisabTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class NotificationBatch2RobolectricTest {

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
    }

    @Test
    fun all40LanguagesHaveCompleteBatch2StringsWithoutInternalProviderNames() {
        val forbiddenTerms = listOf("firebase", "firestore", "vercel", "github")
        AppLanguage.entries.forEach { lang ->
            val s = NotificationBatch2Strings.forLanguage(lang)
            val allTexts = listOf(
                s.unusualSpendSettingTitle,
                s.unusualSpendSettingSubtitle,
                s.unusualSpendNotifTitle,
                s.formatUnusualSpendBody("৳3,500", "Food"),
                s.lowWalletSettingTitle,
                s.lowWalletSettingSubtitle,
                s.formatLowWalletThresholdLabel("BDT"),
                s.lowWalletThresholdSaveButton,
                s.lowWalletNotifTitle,
                s.formatLowWalletBody("bKash", "৳400"),
                s.savingsGoalSettingTitle,
                s.savingsGoalSettingSubtitle,
                s.formatSavingsGoalTitle("Emergency Fund", "90%", complete = false),
                s.formatSavingsGoalBody("৳9,000", "৳10,000", complete = false),
                s.formatSavingsGoalTitle("Emergency Fund", "100%", complete = true),
                s.formatSavingsGoalBody("৳10,000", "৳10,000", complete = true),
                s.periodicSummarySettingTitle,
                s.periodicSummarySettingSubtitle,
                s.periodicSummaryChannelName,
                s.weeklySummaryNotifTitle,
                s.monthlySummaryNotifTitle,
                s.formatSummaryBody("৳50,000", "৳20,000", "৳30,000")
            )
            allTexts.forEach { text ->
                assertTrue("Blank Batch 2 string for $lang", text.isNotBlank())
                forbiddenTerms.forEach { term ->
                    assertFalse(
                        "Forbidden provider term '$term' found in $lang string: $text",
                        text.contains(term, ignoreCase = true)
                    )
                }
            }
        }
    }

    @Test
    fun unusualSpendRequiresBaseline7PriorExpensesAnd3xMedianDedupesDailyAndRespectsSuppressionAndToggle() {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val dayMillis = 86_400_000L
        val now = Calendar.getInstance(tz).apply {
            set(2026, Calendar.APRIL, 15, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val prefs = UserPrefs(
            language = AppLanguage.EN,
            hasExplicitLanguage = true,
            mainCurrencyCode = "BDT",
            notifUnusualSpendEnabled = true
        )

        // 1. Only 6 prior expenses -> must NOT trigger even for huge expense
        val sixPriors = (1..6).map { i ->
            TransactionEntity(
                id = i.toLong(),
                title = "Lunch $i",
                amount = 200.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.FOOD_DINING,
                accountId = 1L,
                currencyCode = "BDT",
                timestamp = now - i * dayMillis
            )
        }
        val hugeTx = TransactionEntity(
            id = 99L,
            title = "Electronics",
            amount = 2000.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.SHOPPING,
            accountId = 1L,
            currencyCode = "BDT",
            timestamp = now
        )
        assertNull(
            "Must require at least 7 prior expenses",
            NotificationBatch2Triggers.detectUnusualSpend(hugeTx, sixPriors + hugeTx)
        )

        // 2. 7 prior expenses with median 200 -> 599 (< 3x) does NOT trigger; 600 (>= 3x) triggers
        val sevenPriors = sixPriors + TransactionEntity(
            id = 7L,
            title = "Coffee",
            amount = 200.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.FOOD_DINING,
            accountId = 1L,
            currencyCode = "BDT",
            timestamp = now - 7 * dayMillis
        )
        val below3x = hugeTx.copy(id = 98L, amount = 599.0)
        assertNull(
            "Expense below 3x median must not trigger",
            NotificationBatch2Triggers.detectUnusualSpend(below3x, sevenPriors + below3x)
        )

        val at3x = hugeTx.copy(id = 100L, amount = 600.0)
        val detection = NotificationBatch2Triggers.detectUnusualSpend(at3x, sevenPriors + at3x)
        assertNotNull("Expense >= 3x median with >=7 priors must detect", detection)
        assertEquals(7, detection!!.priorCount)
        assertEquals(200.0, detection.medianAmount, 0.01)

        // 3. Toggle OFF must suppress
        assertNull(
            NotificationBatch2Triggers.evaluateUnusualSpendAlert(
                context = app,
                prefs = prefs.copy(notifUnusualSpendEnabled = false),
                candidateExpense = at3x,
                allTransactions = sevenPriors + at3x,
                nowMillis = now,
                timeZone = tz
            )
        )

        // 4. Suppressed if another spend alert already fired on the same transaction pass
        assertNull(
            NotificationBatch2Triggers.evaluateUnusualSpendAlert(
                context = app,
                prefs = prefs,
                candidateExpense = at3x,
                allTransactions = sevenPriors + at3x,
                suppressedByOtherSpendAlert = true,
                nowMillis = now,
                timeZone = tz
            )
        )

        // 5. First genuine unusual spend fires once and routes to OPEN_ACTIVITY
        val fired = NotificationBatch2Triggers.evaluateUnusualSpendAlert(
            context = app,
            prefs = prefs,
            candidateExpense = at3x,
            allTransactions = sevenPriors + at3x,
            nowMillis = now,
            timeZone = tz
        )
        assertNotNull("First unusual spend must fire", fired)
        assertEquals(NotificationCategory.UNUSUAL_SPEND, fired!!.category)
        assertEquals(NotificationActionRoute.OPEN_ACTIVITY, fired.route)

        // 6. Same transaction re-evaluated -> deduped
        assertNull(
            NotificationBatch2Triggers.evaluateUnusualSpendAlert(
                context = app,
                prefs = prefs,
                candidateExpense = at3x,
                allTransactions = sevenPriors + at3x,
                nowMillis = now + 60_000L,
                timeZone = tz
            )
        )

        // 7. Second distinct unusual expense on the SAME local day -> capped at 1/day
        val secondSameDay = hugeTx.copy(id = 101L, amount = 1500.0, timestamp = now + 3_600_000L)
        assertNull(
            "Max 1 unusual spend alert per local day",
            NotificationBatch2Triggers.evaluateUnusualSpendAlert(
                context = app,
                prefs = prefs,
                candidateExpense = secondSameDay,
                allTransactions = sevenPriors + at3x + secondSameDay,
                nowMillis = now + 3_600_000L,
                timeZone = tz
            )
        )
    }

    @Test
    fun unusualSpendIsSuppressedWhenHighDailySpendAlreadyFiresForSameTransaction() {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val dayMillis = 86_400_000L
        val now = Calendar.getInstance(tz).apply {
            set(2026, Calendar.APRIL, 16, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val prefs = UserPrefs(
            language = AppLanguage.EN,
            hasExplicitLanguage = true,
            mainCurrencyCode = "BDT",
            notifHighSpendAlertEnabled = true,
            notifDailySpendLimit = 1000.0,
            notifUnusualSpendEnabled = true
        )
        val priors = (1..7).map { i ->
            TransactionEntity(
                id = i.toLong(),
                title = "Meal $i",
                amount = 200.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.FOOD_DINING,
                accountId = 1L,
                currencyCode = "BDT",
                timestamp = now - i * dayMillis
            )
        }
        val spike = TransactionEntity(
            id = 50L,
            title = "Big Purchase",
            amount = 1500.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.SHOPPING,
            accountId = 1L,
            currencyCode = "BDT",
            timestamp = now
        )
        val triggered = AmarHisabNotificationManager.evaluateAndTriggerImmediateThresholdAlerts(
            context = app,
            prefs = prefs,
            accounts = listOf(
                AccountEntity(
                    id = 1L,
                    name = "Cash",
                    bankOrProvider = "Cash",
                    type = AccountType.CASH,
                    balance = 5000.0,
                    colorArgb = 0xFF0284C7L,
                    currencyCode = "BDT"
                )
            ),
            transactions = priors + spike,
            spentThisMonth = 2900.0,
            todaySpend = 1500.0,
            nowMillis = now,
            timeZone = tz,
            newestExpenseTransaction = spike
        )
        assertTrue(
            "High daily spend should fire",
            triggered.any { it.category == NotificationCategory.HIGH_SPEND_CARD }
        )
        assertFalse(
            "Unusual spend must be suppressed when High Daily Spend already fired on the same transaction",
            triggered.any { it.category == NotificationCategory.UNUSUAL_SPEND }
        )
    }

    @Test
    fun lowWalletBalanceFiresOnceOnDownwardCrossingRearmsAboveThresholdRespectsCustomThresholdAndIgnoresCreditCard() {
        val prefs = UserPrefs(
            language = AppLanguage.EN,
            hasExplicitLanguage = true,
            mainCurrencyCode = "BDT",
            notifLowWalletBalanceEnabled = true,
            notifLowWalletBalanceThreshold = 0.0 // uses BDT default 500.0
        )
        assertEquals(500.0, NotificationBatch2Triggers.defaultLowBalanceThreshold("BDT"), 0.01)
        assertEquals(20.0, NotificationBatch2Triggers.defaultLowBalanceThreshold("USD"), 0.01)

        // 1. Initial seed with a brand-new 0-balance wallet + credit card must NOT spam
        val initialAccounts = listOf(
            AccountEntity(id = 1L, name = "Cash", bankOrProvider = "Cash", type = AccountType.CASH, balance = 1200.0, colorArgb = 0xFF0284C7L, currencyCode = "BDT"),
            AccountEntity(id = 2L, name = "Empty New Wallet", bankOrProvider = "bKash", type = AccountType.MFS, balance = 0.0, colorArgb = 0xFFE11D48L, currencyCode = "BDT"),
            AccountEntity(id = 3L, name = "Visa Card", bankOrProvider = "Bank", type = AccountType.CREDIT_CARD, balance = 100.0, creditLimit = 50000.0, colorArgb = 0xFF1E293BL, currencyCode = "BDT")
        )
        val initialAlerts = NotificationBatch2Triggers.evaluateLowWalletBalanceAlerts(
            context = app,
            prefs = prefs,
            accounts = initialAccounts,
            nowMillis = 1_000L
        )
        assertTrue("Initial setup should not spam alerts", initialAlerts.isEmpty())

        // 2. Cash crosses DOWN from 1200 -> 450 (<= 500) -> fires ONCE
        val cashLow = AccountEntity(id = 1L, name = "Cash", bankOrProvider = "Cash", type = AccountType.CASH, balance = 450.0, colorArgb = 0xFF0284C7L, currencyCode = "BDT")
        val firstLow = NotificationBatch2Triggers.evaluateLowWalletBalanceAlerts(
            context = app,
            prefs = prefs,
            accounts = listOf(cashLow),
            previousBalancesByAccountId = mapOf(1L to 1200.0),
            nowMillis = 2_000L
        )
        assertEquals(1, firstLow.size)
        assertEquals(NotificationCategory.LOW_WALLET_BALANCE, firstLow[0].category)
        assertEquals(NotificationActionRoute.OPEN_ACCOUNTS, firstLow[0].route)
        assertTrue(firstLow[0].body.contains("Cash"))

        // 3. Stays low (450 -> 200) -> must NOT re-fire
        val stillLow = NotificationBatch2Triggers.evaluateLowWalletBalanceAlerts(
            context = app,
            prefs = prefs,
            accounts = listOf(cashLow.copy(balance = 200.0)),
            previousBalancesByAccountId = mapOf(1L to 450.0),
            nowMillis = 3_000L
        )
        assertTrue("Staying below threshold must not repeat alert", stillLow.isEmpty())

        // 4. Rises strictly above threshold (200 -> 800) -> re-arms silently
        val rearmed = NotificationBatch2Triggers.evaluateLowWalletBalanceAlerts(
            context = app,
            prefs = prefs,
            accounts = listOf(cashLow.copy(balance = 800.0)),
            previousBalancesByAccountId = mapOf(1L to 200.0),
            nowMillis = 4_000L
        )
        assertTrue("Rising above threshold should only re-arm", rearmed.isEmpty())

        // 5. Crosses DOWN again (800 -> 500, exact threshold) -> fires again
        val secondLow = NotificationBatch2Triggers.evaluateLowWalletBalanceAlerts(
            context = app,
            prefs = prefs,
            accounts = listOf(cashLow.copy(balance = 500.0)),
            previousBalancesByAccountId = mapOf(1L to 800.0),
            nowMillis = 5_000L
        )
        assertEquals(1, secondLow.size)

        // 6. Custom threshold overrides default (e.g. 1500 BDT)
        val prefsCustom = prefs.copy(notifLowWalletBalanceThreshold = 1500.0)
        NotificationBatch2Triggers.evaluateLowWalletBalanceAlerts(
            context = app,
            prefs = prefsCustom,
            accounts = listOf(cashLow.copy(balance = 2000.0)),
            nowMillis = 6_000L
        )
        val customTriggered = NotificationBatch2Triggers.evaluateLowWalletBalanceAlerts(
            context = app,
            prefs = prefsCustom,
            accounts = listOf(cashLow.copy(balance = 1400.0)),
            previousBalancesByAccountId = mapOf(1L to 2000.0),
            nowMillis = 7_000L
        )
        assertEquals("Custom 1500 threshold must fire at 1400", 1, customTriggered.size)

        // 7. Toggle OFF suppresses notification
        val prefsOff = prefsCustom.copy(notifLowWalletBalanceEnabled = false)
        NotificationBatch2Triggers.evaluateLowWalletBalanceAlerts(
            context = app,
            prefs = prefsOff,
            accounts = listOf(cashLow.copy(balance = 2000.0)),
            nowMillis = 8_000L
        )
        val suppressedOff = NotificationBatch2Triggers.evaluateLowWalletBalanceAlerts(
            context = app,
            prefs = prefsOff,
            accounts = listOf(cashLow.copy(balance = 1000.0)),
            previousBalancesByAccountId = mapOf(1L to 2000.0),
            nowMillis = 9_000L
        )
        assertTrue("Toggle OFF must prevent Low Wallet alert", suppressedOff.isEmpty())
    }

    @Test
    fun savingsGoalFiresAt90And100DedupesRearmsOnDropAndRoutesToPlanGoals() {
        val prefs = UserPrefs(
            language = AppLanguage.EN,
            hasExplicitLanguage = true,
            mainCurrencyCode = "BDT",
            notifSavingsGoalEnabled = true
        )
        val baseGoal = SavingsGoalEntity(
            id = 11L,
            name = "Emergency Fund",
            targetAmount = 10_000.0,
            savedAmount = 8_500.0,
            colorArgb = 0xFF10B981L,
            currencyCode = "BDT"
        )

        // 1. 85% -> no alert
        assertTrue(
            NotificationBatch2Triggers.evaluateSavingsGoalAlerts(app, prefs, listOf(baseGoal), nowMillis = 1_000L).isEmpty()
        )

        // 2. 90% -> fires near-completion ONCE
        val near = NotificationBatch2Triggers.evaluateSavingsGoalAlerts(
            app, prefs, listOf(baseGoal.copy(savedAmount = 9_000.0)), nowMillis = 2_000L
        )
        assertEquals(1, near.size)
        assertEquals(NotificationCategory.SAVINGS_GOAL, near[0].category)
        assertEquals(NotificationActionRoute.OPEN_PLAN_GOALS, near[0].route)
        assertTrue(near[0].title.contains("Emergency Fund"))
        assertTrue(near[0].title.contains("90%"))

        // 3. 95% -> deduped
        assertTrue(
            NotificationBatch2Triggers.evaluateSavingsGoalAlerts(
                app, prefs, listOf(baseGoal.copy(savedAmount = 9_500.0)), nowMillis = 3_000L
            ).isEmpty()
        )

        // 4. 100% -> fires complete ONCE
        val complete = NotificationBatch2Triggers.evaluateSavingsGoalAlerts(
            app, prefs, listOf(baseGoal.copy(savedAmount = 10_000.0)), nowMillis = 4_000L
        )
        assertEquals(1, complete.size)
        assertTrue(complete[0].title.contains("100%"))

        // 5. 105% -> deduped
        assertTrue(
            NotificationBatch2Triggers.evaluateSavingsGoalAlerts(
                app, prefs, listOf(baseGoal.copy(savedAmount = 10_500.0)), nowMillis = 5_000L
            ).isEmpty()
        )

        // 6. Drop to 92% (<100%, >=90%) -> re-arms 100% ONLY (does NOT re-fire 90%)
        assertTrue(
            NotificationBatch2Triggers.evaluateSavingsGoalAlerts(
                app, prefs, listOf(baseGoal.copy(savedAmount = 9_200.0)), nowMillis = 6_000L
            ).isEmpty()
        )
        val reComplete = NotificationBatch2Triggers.evaluateSavingsGoalAlerts(
            app, prefs, listOf(baseGoal.copy(savedAmount = 10_000.0)), nowMillis = 7_000L
        )
        assertEquals("Dropping below 100% must re-arm 100% milestone", 1, reComplete.size)

        // 7. Drop to 70% (<90%) -> re-arms both 90% and 100%
        assertTrue(
            NotificationBatch2Triggers.evaluateSavingsGoalAlerts(
                app, prefs, listOf(baseGoal.copy(savedAmount = 7_000.0)), nowMillis = 8_000L
            ).isEmpty()
        )
        val reNear = NotificationBatch2Triggers.evaluateSavingsGoalAlerts(
            app, prefs, listOf(baseGoal.copy(savedAmount = 9_100.0)), nowMillis = 9_000L
        )
        assertEquals("Dropping below 90% must re-arm 90% milestone", 1, reNear.size)

        // 8. Jumping straight from 0% to 100% on a new goal fires ONLY 100% (1 notification, not 2)
        val jumpGoal = baseGoal.copy(id = 12L, name = "Laptop", savedAmount = 10_000.0)
        val jumpResult = NotificationBatch2Triggers.evaluateSavingsGoalAlerts(
            app, prefs, listOf(jumpGoal), nowMillis = 10_000L
        )
        assertEquals(1, jumpResult.size)
        assertTrue(jumpResult[0].title.contains("100%"))

        // 9. Toggle OFF suppresses notification
        val offGoal = baseGoal.copy(id = 13L, name = "Trip", savedAmount = 9_500.0)
        assertTrue(
            NotificationBatch2Triggers.evaluateSavingsGoalAlerts(
                app,
                prefs.copy(notifSavingsGoalEnabled = false),
                listOf(offGoal),
                nowMillis = 11_000L
            ).isEmpty()
        )
    }

    @Test
    fun weeklyAndMonthlySummariesComputeLocallyDedupeSkipZeroActivityAndScheduleCancelAlarms() {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        // Saturday, May 2, 2026 at 21:05 local time (start of week = SATURDAY)
        val triggerTime = Calendar.getInstance(tz).apply {
            set(2026, Calendar.MAY, 2, 21, 5, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Previous week: Sat Apr 25 .. Fri May 1
        val prevWeekTxTime = Calendar.getInstance(tz).apply {
            set(2026, Calendar.APRIL, 27, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        // Earlier in April (inside previous month, outside previous week)
        val earlyAprilTxTime = Calendar.getInstance(tz).apply {
            set(2026, Calendar.APRIL, 5, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val txs = listOf(
            TransactionEntity(
                id = 1L, title = "Salary", amount = 50_000.0, type = TransactionType.INCOME,
                category = ExpenseCategory.SALARY_INCOME, accountId = 1L, currencyCode = "BDT", timestamp = earlyAprilTxTime
            ),
            TransactionEntity(
                id = 2L, title = "Freelance", amount = 10_000.0, type = TransactionType.INCOME,
                category = ExpenseCategory.SALARY_INCOME, accountId = 1L, currencyCode = "BDT", timestamp = prevWeekTxTime
            ),
            TransactionEntity(
                id = 3L, title = "Groceries", amount = 3_000.0, type = TransactionType.EXPENSE,
                category = ExpenseCategory.FOOD_DINING, accountId = 1L, currencyCode = "BDT", timestamp = prevWeekTxTime
            ),
            TransactionEntity(
                id = 4L, title = "Transfer", amount = 5_000.0, type = TransactionType.TRANSFER,
                category = ExpenseCategory.TRANSFER, accountId = 1L, currencyCode = "BDT", timestamp = prevWeekTxTime
            )
        )

        val prefs = UserPrefs(
            language = AppLanguage.EN,
            hasExplicitLanguage = true,
            hasCompletedWelcome = true,
            mainCurrencyCode = "BDT",
            startOfWeek = StartOfWeek.SATURDAY,
            notifDailyReminderHour = 21,
            notifDailyReminderMinute = 0,
            notifPeriodicSummaryEnabled = true
        )

        // Verify pure calculations
        val weekStats = NotificationBatch2Triggers.computeCompletedPreviousWeekSummary(
            transactions = txs,
            mainCurrencyCode = "BDT",
            startOfWeek = StartOfWeek.SATURDAY,
            nowMillis = triggerTime,
            timeZone = tz
        )
        assertEquals(10_000.0, weekStats.totalIncome, 0.01)
        assertEquals(3_000.0, weekStats.totalExpense, 0.01)
        assertEquals(7_000.0, weekStats.netAmount, 0.01)
        assertEquals(2, weekStats.transactionCount)

        val monthStats = NotificationBatch2Triggers.computeCompletedPreviousMonthSummary(
            transactions = txs,
            mainCurrencyCode = "BDT",
            nowMillis = triggerTime,
            timeZone = tz
        )
        assertEquals(60_000.0, monthStats.totalIncome, 0.01)
        assertEquals(3_000.0, monthStats.totalExpense, 0.01)
        assertEquals(57_000.0, monthStats.netAmount, 0.01)
        assertEquals(3, monthStats.transactionCount)

        // Zero-activity skip
        assertNull(
            NotificationBatch2Triggers.postWeeklySummaryIfNeeded(
                context = app, prefs = prefs, transactions = emptyList(), nowMillis = triggerTime, timeZone = tz
            )
        )
        assertNull(
            NotificationBatch2Triggers.postMonthlySummaryIfNeeded(
                context = app, prefs = prefs, transactions = emptyList(), nowMillis = triggerTime, timeZone = tz
            )
        )

        // Toggle OFF skips both
        val prefsOff = prefs.copy(notifPeriodicSummaryEnabled = false)
        assertNull(
            NotificationBatch2Triggers.postWeeklySummaryIfNeeded(
                context = app, prefs = prefsOff, transactions = txs, nowMillis = triggerTime, timeZone = tz
            )
        )
        assertNull(
            NotificationBatch2Triggers.postMonthlySummaryIfNeeded(
                context = app, prefs = prefsOff, transactions = txs, nowMillis = triggerTime, timeZone = tz
            )
        )

        // Weekly fires once and dedupes
        val weekly = NotificationBatch2Triggers.postWeeklySummaryIfNeeded(
            context = app, prefs = prefs, transactions = txs, nowMillis = triggerTime, timeZone = tz
        )
        assertNotNull(weekly)
        assertEquals(NotificationCategory.PERIODIC_SUMMARY, weekly!!.category)
        assertEquals(NotificationActionRoute.OPEN_INSIGHTS_SUMMARY, weekly.route)
        assertNull(
            "Duplicate weekly summary in same week must be suppressed",
            NotificationBatch2Triggers.postWeeklySummaryIfNeeded(
                context = app, prefs = prefs, transactions = txs, nowMillis = triggerTime + 60_000L, timeZone = tz
            )
        )

        // Monthly fires once and dedupes
        val monthly = NotificationBatch2Triggers.postMonthlySummaryIfNeeded(
            context = app, prefs = prefs, transactions = txs, nowMillis = triggerTime, timeZone = tz
        )
        assertNotNull(monthly)
        assertEquals(NotificationCategory.PERIODIC_SUMMARY, monthly!!.category)
        assertEquals(NotificationActionRoute.OPEN_INSIGHTS_SUMMARY, monthly.route)
        assertNull(
            "Duplicate monthly summary in same month must be suppressed",
            NotificationBatch2Triggers.postMonthlySummaryIfNeeded(
                context = app, prefs = prefs, transactions = txs, nowMillis = triggerTime + 60_000L, timeZone = tz
            )
        )

        // Verify AlarmManager scheduling and cancellation via scheduleAllReminders
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarm = Shadows.shadowOf(alarmManager)

        AmarHisabNotificationManager.scheduleAllReminders(
            context = app,
            prefs = prefs.copy(
                notifDailyReminderEnabled = false,
                voiceAlertEnabled = false,
                notifLoanReminders = false,
                notifRecurringBillEnabled = false,
                notifPeriodicSummaryEnabled = true
            ),
            loans = emptyList(),
            nowMillis = triggerTime,
            timeZone = tz
        )
        val scheduledActionsOn = shadowAlarm.scheduledAlarms.mapNotNull {
            Shadows.shadowOf(it.operation).savedIntent.action
        }
        assertTrue(
            "Weekly summary alarm must be scheduled",
            AmarHisabNotificationManager.ACTION_WEEKLY_SUMMARY_REMINDER in scheduledActionsOn
        )
        assertTrue(
            "Monthly summary alarm must be scheduled",
            AmarHisabNotificationManager.ACTION_MONTHLY_SUMMARY_REMINDER in scheduledActionsOn
        )

        AmarHisabNotificationManager.scheduleAllReminders(
            context = app,
            prefs = prefs.copy(
                notifDailyReminderEnabled = false,
                voiceAlertEnabled = false,
                notifLoanReminders = false,
                notifRecurringBillEnabled = false,
                notifPeriodicSummaryEnabled = false
            ),
            loans = emptyList(),
            nowMillis = triggerTime,
            timeZone = tz
        )
        val scheduledActionsOff = shadowAlarm.scheduledAlarms.mapNotNull {
            Shadows.shadowOf(it.operation).savedIntent.action
        }
        assertFalse(
            "Weekly summary alarm must cancel when toggled OFF",
            AmarHisabNotificationManager.ACTION_WEEKLY_SUMMARY_REMINDER in scheduledActionsOff
        )
        assertFalse(
            "Monthly summary alarm must cancel when toggled OFF",
            AmarHisabNotificationManager.ACTION_MONTHLY_SUMMARY_REMINDER in scheduledActionsOff
        )
    }

    @Test
    fun settingsSectionRendersExactSerialOrder1To13Then15WithEditableLowWalletThreshold() {
        val prefs = UserPrefs(
            language = AppLanguage.EN,
            hasExplicitLanguage = true,
            mainCurrencyCode = "BDT"
        )
        var unusualSpendToggled: Boolean? = null
        var lowWalletToggled: Boolean? = null
        var savedLowThreshold: Double? = null
        var savingsGoalToggled: Boolean? = null
        var periodicSummaryToggled: Boolean? = null

        composeRule.setContent {
            AmarHisabTheme {
                Box(modifier = Modifier.height(4000.dp)) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        NotificationSettingsSection(
                            prefs = prefs,
                            strings = StringsProvider.get(AppLanguage.EN),
                            deviceTimeContext = DeviceTimeContext.current(),
                            onSetNotifications = { _, _, _ -> },
                            onSetDailyReminder = { _, _, _ -> },
                            onSetLoanDayBefore = {},
                            onSetHighSpendAlert = {},
                            onSetUnusualSpendNotif = { unusualSpendToggled = it },
                            onSetLowWalletBalanceNotif = { lowWalletToggled = it },
                            onSetLowWalletBalanceThreshold = { savedLowThreshold = it },
                            onSetSavingsGoalNotif = { savingsGoalToggled = it },
                            onSetPeriodicSummaryNotif = { periodicSummaryToggled = it }
                        )
                    }
                }
            }
        }

        // Verify strict top-to-bottom serial order: 1..13, 15 (no placeholder for 14)
        val orderedTags = listOf(
            "settings_toggle_app_update_alert",          // 1
            "settings_daily_reminder_card",              // 2
            "settings_voice_alert_card",                 // 3
            "settings_loan_reminder_card",               // 4
            "settings_recurring_bill_card",              // 5
            "settings_toggle_budget_alert",              // 6
            "settings_toggle_category_budget_alert",     // 7
            "settings_toggle_credit_alert",              // 8
            "settings_toggle_high_spend_alert",          // 9
            "settings_toggle_unusual_spend_alert",       // 10
            "settings_low_wallet_balance_card",          // 11
            "settings_toggle_savings_goal_alert",        // 12
            "settings_toggle_periodic_summary_alert",    // 13
            "settings_toggle_sync_problem_alert"         // 15
        )
        val yPositions = orderedTags.map { tag ->
            composeRule.onNodeWithTag(tag).fetchSemanticsNode().positionInRoot.y
        }
        assertEquals(14, yPositions.size)
        for (i in 0 until yPositions.lastIndex) {
            assertTrue(
                "Expected ${orderedTags[i]} (${yPositions[i]}) above ${orderedTags[i + 1]} (${yPositions[i + 1]})",
                yPositions[i] < yPositions[i + 1]
            )
        }

        // Verify all 4 Batch 2 toggles and inline threshold edit work
        composeRule.onNodeWithTag("settings_toggle_unusual_spend_alert").performScrollTo().performClick()
        assertEquals(false, unusualSpendToggled)

        composeRule.onNodeWithTag("settings_low_wallet_threshold_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("settings_low_wallet_threshold_input").performTextInput("1250")
        composeRule.onNodeWithTag("settings_low_wallet_threshold_save").performScrollTo().performClick()
        assertEquals(1250.0, savedLowThreshold ?: -1.0, 0.01)

        composeRule.onNodeWithTag("settings_toggle_low_wallet_balance_alert").performScrollTo().performClick()
        assertEquals(false, lowWalletToggled)

        composeRule.onNodeWithTag("settings_toggle_savings_goal_alert").performScrollTo().performClick()
        assertEquals(false, savingsGoalToggled)

        composeRule.onNodeWithTag("settings_toggle_periodic_summary_alert").performScrollTo().performClick()
        assertEquals(false, periodicSummaryToggled)
    }
}
