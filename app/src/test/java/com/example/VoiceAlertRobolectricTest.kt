package com.example

import android.app.AlarmManager
import android.content.Context
import android.speech.tts.Voice
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.core.DeviceTimeContext
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserPrefs
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.notifications.AmarHisabNotificationManager
import com.example.notifications.NotificationActionRoute
import com.example.notifications.NotificationCategory
import com.example.notifications.VoiceAlertDayPart
import com.example.notifications.VoiceAlertHonorific
import com.example.notifications.VoiceAlertScriptBuilder
import com.example.notifications.VoiceAlertSpeaker
import com.example.notifications.VoiceCandidate
import com.example.notifications.VoiceGender
import com.example.ui.screens.NotificationSettingsSection
import com.example.ui.theme.AmarHisabTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class VoiceAlertRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AmarHisabNotificationManager.clearDedupStateForTesting(context)
        VoiceAlertSpeaker.testDriverOverride = null
        VoiceAlertSpeaker.testImmediateAudioAllowedOverride = null
    }

    @After
    fun tearDown() {
        VoiceAlertSpeaker.testDriverOverride = null
        VoiceAlertSpeaker.testImmediateAudioAllowedOverride = null
    }

    @Test
    fun `voice alert appears at top of financial alerts and detail screen keeps only toggle and sir madam selector`() {
        var voiceEnabled by mutableStateOf(false)
        var honorific by mutableStateOf(VoiceAlertHonorific.SIR)

        val eveningMillis = Calendar.getInstance(TimeZone.getTimeZone("Asia/Dhaka")).apply {
            set(2026, Calendar.NOVEMBER, 29, 19, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    NotificationSettingsSection(
                        prefs = UserPrefs(
                            language = AppLanguage.EN,
                            voiceAlertEnabled = voiceEnabled,
                            voiceAlertHonorific = honorific
                        ),
                        strings = StringsProvider.english,
                        deviceTimeContext = DeviceTimeContext(
                            epochMillis = eveningMillis,
                            timeZoneId = "Asia/Dhaka",
                            offsetMillis = 6 * 3600 * 1000
                        ),
                        onSetNotifications = { _, _, _ -> },
                        onSetDailyReminder = { _, _, _ -> },
                        onSetLoanDayBefore = {},
                        onSetHighSpendAlert = {},
                        onSetVoiceAlertEnabled = { voiceEnabled = it },
                        onSetVoiceAlertHonorific = { honorific = it }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // 1. Batch 1 serial order: App Update (1) -> Daily Reminder (2) -> Voice Alert (3)
        val appUpdateToggle = composeRule.onNodeWithTag("settings_toggle_app_update_alert").assertIsDisplayed()
        val dailyCard = composeRule.onNodeWithTag("settings_daily_reminder_card").assertIsDisplayed()
        val voiceCard = composeRule.onNodeWithTag("settings_voice_alert_card").assertIsDisplayed()
        val appUpdateBounds = appUpdateToggle.getBoundsInRoot()
        val dailyBounds = dailyCard.getBoundsInRoot()
        val voiceBounds = voiceCard.getBoundsInRoot()
        assertTrue(
            "App Update must sit above Daily Reminder (appUpdateTop=${appUpdateBounds.top}, dailyTop=${dailyBounds.top})",
            appUpdateBounds.top < dailyBounds.top
        )
        assertTrue(
            "Daily Reminder must sit above Voice Alert (dailyTop=${dailyBounds.top}, voiceTop=${voiceBounds.top})",
            dailyBounds.top < voiceBounds.top
        )

        // 2. Clicking Voice Alert opens clean detail view with ONLY ON/OFF toggle and Sir/Madam selector
        voiceCard.performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_voice_alert_detail_panel").assertIsDisplayed()
        val toggleNode = composeRule.onNodeWithTag("settings_toggle_voice_alert").assertIsDisplayed()
        val sirNode = composeRule.onNodeWithTag("voice_alert_honorific_sir").assertIsDisplayed()
        val madamNode = composeRule.onNodeWithTag("voice_alert_honorific_madam").assertIsDisplayed()

        assertTrue(
            "Sir/Madam selector must appear below the ON/OFF toggle",
            sirNode.getBoundsInRoot().top >= toggleNode.getBoundsInRoot().bottom
        )

        // 3. Preview card, preview button, and preview script must NOT exist
        composeRule.onNodeWithTag("voice_alert_preview_card").assertDoesNotExist()
        composeRule.onNodeWithTag("voice_alert_preview_button").assertDoesNotExist()
        composeRule.onNodeWithTag("voice_alert_preview_script").assertDoesNotExist()

        // 4. Toggle Voice Alert ON and switch between Sir & Madam
        toggleNode.performClick()
        composeRule.waitForIdle()
        assertTrue(voiceEnabled)

        madamNode.performClick()
        composeRule.waitForIdle()
        assertEquals(VoiceAlertHonorific.MADAM, honorific)

        sirNode.performClick()
        composeRule.waitForIdle()
        assertEquals(VoiceAlertHonorific.SIR, honorific)
    }

    @Test
    fun `voice speaker picks male voice for sir female voice for madam and tunes lively clear delivery`() {
        // Gender classification avoids "female" containing "male" substring collision
        assertEquals(VoiceGender.FEMALE, VoiceAlertSpeaker.classifyVoiceGender("en-US-female-high"))
        assertEquals(VoiceGender.MALE, VoiceAlertSpeaker.classifyVoiceGender("en-US-male-high"))
        assertEquals(VoiceGender.FEMALE, VoiceAlertSpeaker.classifyVoiceGender("bn-bd-x-ban-local"))
        assertEquals(VoiceGender.MALE, VoiceAlertSpeaker.classifyVoiceGender("bn-bd-x-bab-local"))
        assertEquals(
            VoiceGender.FEMALE,
            VoiceAlertSpeaker.classifyVoiceGender("custom-voice-1", setOf("gender=female"))
        )
        assertEquals(
            VoiceGender.MALE,
            VoiceAlertSpeaker.classifyVoiceGender("custom-voice-2", setOf("gender=male"))
        )

        val bnBd = Locale("bn", "BD")
        val bnIn = Locale("bn", "IN")
        val voices = listOf(
            VoiceCandidate("bn-bd-x-ban-local", bnBd, Voice.QUALITY_HIGH, requiresNetwork = false),
            VoiceCandidate("bn-bd-x-bab-local", bnBd, Voice.QUALITY_HIGH, requiresNetwork = false),
            VoiceCandidate("en-us-x-sfg-local", Locale.US, Voice.QUALITY_HIGH, requiresNetwork = false),
            VoiceCandidate("en-us-x-iom-local", Locale.US, Voice.QUALITY_HIGH, requiresNetwork = false)
        )

        val bnSir = VoiceAlertSpeaker.selectBestVoiceCandidate(voices, listOf(bnBd, bnIn), VoiceAlertHonorific.SIR)
        assertEquals("bn-bd-x-bab-local", bnSir.selectedVoiceName)
        assertTrue(bnSir.matchedExactGender)

        val bnMadam = VoiceAlertSpeaker.selectBestVoiceCandidate(voices, listOf(bnBd, bnIn), VoiceAlertHonorific.MADAM)
        assertEquals("bn-bd-x-ban-local", bnMadam.selectedVoiceName)
        assertTrue(bnMadam.matchedExactGender)

        val enSir = VoiceAlertSpeaker.selectBestVoiceCandidate(voices, listOf(Locale.US, Locale.UK), VoiceAlertHonorific.SIR)
        assertEquals("en-us-x-iom-local", enSir.selectedVoiceName)
        assertTrue(enSir.matchedExactGender)

        val enMadam = VoiceAlertSpeaker.selectBestVoiceCandidate(voices, listOf(Locale.US, Locale.UK), VoiceAlertHonorific.MADAM)
        assertEquals("en-us-x-sfg-local", enMadam.selectedVoiceName)
        assertTrue(enMadam.matchedExactGender)

        // Safe fallback when device only exposes an untagged voice for the active language
        val untaggedOnly = listOf(
            VoiceCandidate("bn-bd-default-v1", bnBd, Voice.QUALITY_NORMAL, requiresNetwork = false)
        )
        val fallbackSir = VoiceAlertSpeaker.selectBestVoiceCandidate(untaggedOnly, listOf(bnBd), VoiceAlertHonorific.SIR)
        assertEquals("bn-bd-default-v1", fallbackSir.selectedVoiceName)
        assertFalse(fallbackSir.matchedExactGender)

        // Delivery tuning: full volume, clear/fluent speech rate, distinct male vs female pitch
        val exactSirDelivery = VoiceAlertSpeaker.resolveDeliveryConfig(VoiceAlertHonorific.SIR, matchedExactGender = true)
        val exactMadamDelivery = VoiceAlertSpeaker.resolveDeliveryConfig(VoiceAlertHonorific.MADAM, matchedExactGender = true)
        assertEquals(1.0f, exactSirDelivery.volume, 0.001f)
        assertEquals(1.0f, exactMadamDelivery.volume, 0.001f)
        assertTrue(exactSirDelivery.speechRate in 0.95f..1.02f)
        assertTrue(exactMadamDelivery.speechRate in 0.95f..1.02f)
        assertTrue(exactSirDelivery.pitch < exactMadamDelivery.pitch)

        val fallbackSirDelivery = VoiceAlertSpeaker.resolveDeliveryConfig(VoiceAlertHonorific.SIR, matchedExactGender = false)
        val fallbackMadamDelivery = VoiceAlertSpeaker.resolveDeliveryConfig(VoiceAlertHonorific.MADAM, matchedExactGender = false)
        assertTrue(fallbackSirDelivery.pitch < exactSirDelivery.pitch)
        assertTrue(fallbackMadamDelivery.pitch > exactMadamDelivery.pitch)
    }

    @Test
    fun `voice alert script covers all app languages and time parts without salam or balances`() {
        val sampleHours = mapOf(
            8 to VoiceAlertDayPart.MORNING,
            14 to VoiceAlertDayPart.AFTERNOON,
            18 to VoiceAlertDayPart.EVENING,
            22 to VoiceAlertDayPart.NIGHT,
            2 to VoiceAlertDayPart.NIGHT
        )

        val forbiddenFragments = listOf(
            "assalamu",
            "alaikum",
            "আসসালামু",
            "আলাইকুম",
            "السلام عليكم",
            "سلام عليكم",
            "bdt",
            "kwd",
            "sar",
            "balance",
            "৳",
            "$"
        )

        AppLanguage.entries.forEach { lang ->
            VoiceAlertHonorific.entries.forEach { honorific ->
                val expectedAddress = VoiceAlertScriptBuilder.honorificLabel(honorific, lang)
                sampleHours.forEach { (hour, expectedPart) ->
                    val msg = VoiceAlertScriptBuilder.buildReminder(lang, honorific, hour)
                    assertEquals(expectedPart, msg.dayPart)
                    assertTrue("Title blank for $lang", msg.title.isNotBlank())
                    assertTrue("Body blank for $lang", msg.body.isNotBlank())
                    assertTrue(
                        "Expected address '$expectedAddress' in '${msg.spokenText}' for $lang/$honorific",
                        msg.spokenText.contains(expectedAddress)
                    )
                    val lower = msg.spokenText.lowercase()
                    forbiddenFragments.forEach { forbidden ->
                        assertFalse(
                            "Forbidden fragment '$forbidden' found in $lang script: ${msg.spokenText}",
                            lower.contains(forbidden)
                        )
                    }
                    assertFalse(
                        "Spoken script should never contain numeric balances in $lang: ${msg.spokenText}",
                        msg.spokenText.any { it.isDigit() }
                    )
                }
            }
        }

        // Spot-check Bangla morning/night scripts
        val bnMorning = VoiceAlertScriptBuilder.buildReminder(AppLanguage.BN, VoiceAlertHonorific.SIR, 9)
        assertTrue(bnMorning.spokenText.contains("শুভ সকাল"))
        assertTrue(bnMorning.spokenText.contains("স্যার"))

        val bnNight = VoiceAlertScriptBuilder.buildReminder(AppLanguage.BN, VoiceAlertHonorific.MADAM, 22)
        assertTrue(bnNight.spokenText.contains("শুভ রাত্রি"))
        assertTrue(bnNight.spokenText.contains("ম্যাডাম"))
    }

    @Test
    fun `voice alert schedules background alarm posts safe notification and persists prefs`() {
        val prefs = UserPrefs(
            language = AppLanguage.BN,
            voiceAlertEnabled = true,
            voiceAlertHonorific = VoiceAlertHonorific.MADAM,
            notifDailyReminderEnabled = false,
            notifLoanReminders = false,
            notifDailyReminderHour = 20,
            notifDailyReminderMinute = 30
        )

        val nowMillis = Calendar.getInstance(TimeZone.getTimeZone("Asia/Dhaka")).apply {
            set(2026, Calendar.NOVEMBER, 29, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        AmarHisabNotificationManager.scheduleAllReminders(
            context = context,
            prefs = prefs,
            loans = emptyList(),
            nowMillis = nowMillis,
            timeZone = TimeZone.getTimeZone("Asia/Dhaka")
        )

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarm = Shadows.shadowOf(alarmManager)
        assertTrue(
            "Expected background Voice Alert alarm to be scheduled",
            shadowAlarm.scheduledAlarms.isNotEmpty()
        )

        val (message, logItem) = AmarHisabNotificationManager.postVoiceAlertReminder(
            context = context,
            prefs = prefs,
            nowMillis = nowMillis,
            timeZone = TimeZone.getTimeZone("Asia/Dhaka")
        )
        assertEquals(VoiceAlertDayPart.AFTERNOON, message.dayPart)
        assertEquals(NotificationCategory.VOICE_ALERT, logItem.category)
        assertEquals(NotificationActionRoute.QUICK_ADD_TX, logItem.route)
        assertTrue(logItem.title.contains("শুভ দুপুর"))
        assertTrue(logItem.title.contains("ম্যাডাম"))
        assertFalse(logItem.body.any { it.isDigit() })

        // Verify DataStore persistence
        val prefsRepo = UserPreferencesRepository(context)
        runBlocking {
            prefsRepo.setVoiceAlertEnabled(true)
            prefsRepo.setVoiceAlertHonorific(VoiceAlertHonorific.MADAM)
            val saved = prefsRepo.userPrefs.first()
            assertTrue(saved.voiceAlertEnabled)
            assertEquals(VoiceAlertHonorific.MADAM, saved.voiceAlertHonorific)
        }
    }

    @Test
    fun `turning voice alert on persists native schedule and turning off cancels alarm and pending alert`() {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val nowMillis = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 3, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val enabledPrefs = UserPrefs(
            language = AppLanguage.BN,
            voiceAlertEnabled = true,
            voiceAlertHonorific = VoiceAlertHonorific.SIR,
            notifDailyReminderEnabled = false,
            notifLoanReminders = false,
            notifDailyReminderHour = 21,
            notifDailyReminderMinute = 15
        )

        val persisted = AmarHisabNotificationManager.syncVoiceAlertSchedule(
            context = context,
            prefs = enabledPrefs,
            nowMillis = nowMillis,
            timeZone = tz
        )
        assertTrue(persisted != null && persisted.enabled)
        assertEquals(21, persisted?.hour)
        assertEquals(15, persisted?.minute)
        assertEquals("Asia/Dhaka", persisted?.timeZoneId)
        assertEquals(AppLanguage.BN.code, persisted?.languageCode)
        assertEquals(VoiceAlertHonorific.SIR.code, persisted?.honorificCode)

        val readBack = AmarHisabNotificationManager.getPersistedVoiceAlertSchedule(context)
        assertEquals(persisted, readBack)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarm = Shadows.shadowOf(alarmManager)
        assertTrue(shadowAlarm.scheduledAlarms.isNotEmpty())

        // Seed a pending deferred alert and verify turning OFF cancels both alarm and pending alert
        AmarHisabNotificationManager.savePendingVoiceAlert(
            context = context,
            pending = com.example.notifications.PendingVoiceAlert(
                dayKey = "2026-12-03",
                spokenText = "Test deferred speech",
                languageCode = AppLanguage.BN.code,
                honorificCode = VoiceAlertHonorific.SIR.code,
                hourOfDay = 21,
                createdAtMillis = nowMillis
            )
        )
        assertTrue(AmarHisabNotificationManager.getPendingVoiceAlert(context) != null)

        AmarHisabNotificationManager.cancelVoiceAlertSchedule(context)
        assertTrue(
            "Expected Voice Alert alarm to be cancelled cleanly when toggled OFF",
            shadowAlarm.scheduledAlarms.isEmpty()
        )
        assertEquals(null, AmarHisabNotificationManager.getPersistedVoiceAlertSchedule(context))
        assertEquals(null, AmarHisabNotificationManager.getPendingVoiceAlert(context))
    }

    @Test
    fun `blocked or locked trigger defers speech without marking spoken and unlocked trigger speaks once`() {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val eveningMillis = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 3, 19, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dayKey = com.example.notifications.NotificationTimeCalculator.localDayKey(eveningMillis, tz)

        val prefs = UserPrefs(
            language = AppLanguage.BN,
            hasCompletedWelcome = true,
            voiceAlertEnabled = true,
            voiceAlertHonorific = VoiceAlertHonorific.MADAM
        )

        val spokenCalls = mutableListOf<Triple<String, AppLanguage, VoiceAlertHonorific>>()
        VoiceAlertSpeaker.testDriverOverride = object : com.example.notifications.VoiceAlertTtsDriver {
            override suspend fun speakOnce(
                context: Context,
                text: String,
                language: AppLanguage,
                honorific: VoiceAlertHonorific
            ): Boolean {
                spokenCalls += Triple(text, language, honorific)
                return true
            }
        }

        // 1. Simulate locked/blocked background audio (e.g., locked screen, silent mode, or call)
        VoiceAlertSpeaker.testImmediateAudioAllowedOverride = false
        val deferredOutcome = runBlocking {
            AmarHisabNotificationManager.handleScheduledVoiceAlertTrigger(
                context = context,
                prefs = prefs,
                loggedToday = false,
                nowMillis = eveningMillis,
                timeZone = tz
            )
        }
        assertTrue("Expected log entry / top notification to still be delivered", deferredOutcome.logEntry != null)
        assertFalse(deferredOutcome.spokenImmediately)
        assertTrue(deferredOutcome.deferredForUnlockOrReturn)
        assertTrue("No speech should fire while blocked", spokenCalls.isEmpty())
        assertFalse(
            "Day must NOT be marked spoken when immediate speech was deferred",
            AmarHisabNotificationManager.wasVoiceAlertSpokenForDay(context, dayKey)
        )
        val pending = AmarHisabNotificationManager.getPendingVoiceAlert(context)
        assertTrue("Expected pending voice alert queued for unlock/return", pending != null)
        assertEquals(dayKey, pending?.dayKey)

        // 2. Now audio is allowed (unlocked / other-app ducking permitted) -> speaks immediately and marks day spoken
        VoiceAlertSpeaker.testImmediateAudioAllowedOverride = true
        val spokenOutcome = runBlocking {
            AmarHisabNotificationManager.handleScheduledVoiceAlertTrigger(
                context = context,
                prefs = prefs,
                loggedToday = false,
                nowMillis = eveningMillis,
                timeZone = tz
            )
        }
        assertTrue(spokenOutcome.spokenImmediately)
        assertFalse(spokenOutcome.deferredForUnlockOrReturn)
        assertEquals(1, spokenCalls.size)
        assertTrue(spokenCalls[0].first.contains("শুভ সন্ধ্যা"))
        assertTrue(spokenCalls[0].first.contains("ম্যাডাম"))
        assertEquals(AppLanguage.BN, spokenCalls[0].second)
        assertEquals(VoiceAlertHonorific.MADAM, spokenCalls[0].third)
        assertTrue(AmarHisabNotificationManager.wasVoiceAlertSpokenForDay(context, dayKey))
        assertEquals(null, AmarHisabNotificationManager.getPendingVoiceAlert(context))
    }

    @Test
    fun `financial alerts UI never shows separate exact alarm redirect banner in bangla`() {
        var voiceEnabled by mutableStateOf(false)
        val eveningMillis = Calendar.getInstance(TimeZone.getTimeZone("Asia/Dhaka")).apply {
            set(2026, Calendar.DECEMBER, 3, 20, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    NotificationSettingsSection(
                        prefs = UserPrefs(
                            language = AppLanguage.BN,
                            voiceAlertEnabled = voiceEnabled,
                            voiceAlertHonorific = VoiceAlertHonorific.SIR
                        ),
                        strings = StringsProvider.bangla,
                        deviceTimeContext = DeviceTimeContext(
                            epochMillis = eveningMillis,
                            timeZoneId = "Asia/Dhaka",
                            offsetMillis = 6 * 3600 * 1000
                        ),
                        onSetNotifications = { _, _, _ -> },
                        onSetDailyReminder = { _, _, _ -> },
                        onSetLoanDayBefore = {},
                        onSetHighSpendAlert = {},
                        onSetVoiceAlertEnabled = { voiceEnabled = it },
                        onSetVoiceAlertHonorific = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // No separate exact-alarm permission screen banner should ever appear
        composeRule.onNodeWithTag("settings_exact_alarm_banner").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_voice_alert_card").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_exact_alarm_banner").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_toggle_voice_alert").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(voiceEnabled)

        composeRule.onNodeWithTag("settings_toggle_voice_alert").performClick()
        composeRule.waitForIdle()
        assertFalse(voiceEnabled)
    }

    @Test
    fun `scheduled voice alert speaks immediately on locked screen like an alarm and posts alarm notification`() {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val triggerMillis = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 3, 21, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dayKey = com.example.notifications.NotificationTimeCalculator.localDayKey(triggerMillis, tz)

        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
        Shadows.shadowOf(keyguardManager).setIsDeviceLocked(true)
        Shadows.shadowOf(keyguardManager).setInRestrictedInputMode(true)

        val prefs = UserPrefs(
            language = AppLanguage.BN,
            hasCompletedWelcome = true,
            voiceAlertEnabled = true,
            voiceAlertHonorific = VoiceAlertHonorific.SIR
        )

        val spokenCalls = mutableListOf<Triple<String, AppLanguage, VoiceAlertHonorific>>()
        VoiceAlertSpeaker.testDriverOverride = object : com.example.notifications.VoiceAlertTtsDriver {
            override suspend fun speakOnce(
                context: Context,
                text: String,
                language: AppLanguage,
                honorific: VoiceAlertHonorific
            ): Boolean {
                spokenCalls += Triple(text, language, honorific)
                return true
            }
        }
        VoiceAlertSpeaker.testImmediateAudioAllowedOverride = true

        val outcome = runBlocking {
            AmarHisabNotificationManager.handleScheduledVoiceAlertTrigger(
                context = context,
                prefs = prefs,
                loggedToday = false,
                nowMillis = triggerMillis,
                timeZone = tz
            )
        }

        assertTrue("Alarm notification log entry should be generated", outcome.logEntry != null)
        assertTrue("Locked-screen voice alert must speak immediately like an alarm when audio is allowed", outcome.spokenImmediately)
        assertFalse(outcome.deferredForUnlockOrReturn)
        assertEquals(1, spokenCalls.size)
        assertTrue(spokenCalls[0].first.contains("স্যার"))
        assertEquals(AppLanguage.BN, spokenCalls[0].second)
        assertEquals(VoiceAlertHonorific.SIR, spokenCalls[0].third)
        assertTrue(AmarHisabNotificationManager.wasVoiceAlertSpokenForDay(context, dayKey))
        assertEquals(null, AmarHisabNotificationManager.getPendingVoiceAlert(context))

        val builtNotification = AmarHisabNotificationManager.buildVoiceAlertNotification(
            context = context,
            prefs = prefs,
            message = VoiceAlertScriptBuilder.buildReminder(AppLanguage.BN, VoiceAlertHonorific.SIR, 21)
        )
        assertEquals(androidx.core.app.NotificationCompat.CATEGORY_ALARM, builtNotification.category)
        assertEquals(androidx.core.app.NotificationCompat.VISIBILITY_PUBLIC, builtNotification.visibility)
    }

    @Test
    fun `deferred pending voice alert speaks once on unlock or app return and clears without repeating`() {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val triggerMillis = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 3, 20, 45, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dayKey = com.example.notifications.NotificationTimeCalculator.localDayKey(triggerMillis, tz)

        val prefs = UserPrefs(
            language = AppLanguage.BN,
            hasCompletedWelcome = true,
            voiceAlertEnabled = true,
            voiceAlertHonorific = VoiceAlertHonorific.MADAM
        )

        val spokenCalls = mutableListOf<Triple<String, AppLanguage, VoiceAlertHonorific>>()
        VoiceAlertSpeaker.testDriverOverride = object : com.example.notifications.VoiceAlertTtsDriver {
            override suspend fun speakOnce(
                context: Context,
                text: String,
                language: AppLanguage,
                honorific: VoiceAlertHonorific
            ): Boolean {
                spokenCalls += Triple(text, language, honorific)
                return true
            }
        }

        // 1. Blocked audio at scheduled time queues pending voice alert
        VoiceAlertSpeaker.testImmediateAudioAllowedOverride = false
        val blockedOutcome = runBlocking {
            AmarHisabNotificationManager.handleScheduledVoiceAlertTrigger(
                context = context,
                prefs = prefs,
                loggedToday = false,
                nowMillis = triggerMillis,
                timeZone = tz
            )
        }
        assertFalse(blockedOutcome.spokenImmediately)
        assertTrue(blockedOutcome.deferredForUnlockOrReturn)
        assertTrue(AmarHisabNotificationManager.getPendingVoiceAlert(context) != null)
        assertTrue(spokenCalls.isEmpty())

        // 2. Device unlocks / user taps notification / returns to app -> speaks ONCE and clears queue
        VoiceAlertSpeaker.testImmediateAudioAllowedOverride = true
        val firstDelivery = runBlocking {
            AmarHisabNotificationManager.deliverPendingVoiceAlertIfReady(
                context = context,
                prefs = prefs,
                nowMillis = triggerMillis + 120_000L,
                timeZone = tz
            )
        }
        assertTrue("Pending voice alert must speak once unlocked", firstDelivery)
        assertEquals(1, spokenCalls.size)
        assertTrue(spokenCalls[0].first.contains("ম্যাডাম"))
        assertEquals(null, AmarHisabNotificationManager.getPendingVoiceAlert(context))
        assertTrue(AmarHisabNotificationManager.wasVoiceAlertSpokenForDay(context, dayKey))

        // 3. Subsequent app resume / unlock must NOT repeat endlessly
        val secondDelivery = runBlocking {
            AmarHisabNotificationManager.deliverPendingVoiceAlertIfReady(
                context = context,
                prefs = prefs,
                nowMillis = triggerMillis + 240_000L,
                timeZone = tz
            )
        }
        assertFalse("Cleared voice alert must never repeat endlessly", secondDelivery)
        assertEquals(1, spokenCalls.size)
    }

    @Test
    fun `missed persisted voice schedule recovers once when due time passes and updating alarm time allows same day trigger`() {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val scheduledAt = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 3, 21, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val prefs = UserPrefs(
            language = AppLanguage.BN,
            hasCompletedWelcome = true,
            voiceAlertEnabled = true,
            voiceAlertHonorific = VoiceAlertHonorific.SIR,
            notifDailyReminderHour = 21,
            notifDailyReminderMinute = 0
        )

        // Persist schedule at 20:50 for 21:00
        AmarHisabNotificationManager.syncVoiceAlertSchedule(
            context = context,
            prefs = prefs,
            nowMillis = scheduledAt - 10 * 60_000L,
            timeZone = tz
        )

        val spokenCalls = mutableListOf<String>()
        VoiceAlertSpeaker.testDriverOverride = object : com.example.notifications.VoiceAlertTtsDriver {
            override suspend fun speakOnce(
                context: Context,
                text: String,
                language: AppLanguage,
                honorific: VoiceAlertHonorific
            ): Boolean {
                spokenCalls += text
                return true
            }
        }
        VoiceAlertSpeaker.testImmediateAudioAllowedOverride = true

        // Opening app at 20:55 (BEFORE scheduled 21:00) must NOT fire early or steal today's spoken flag
        val earlyCheck = runBlocking {
            AmarHisabNotificationManager.deliverPendingVoiceAlertIfReady(
                context = context,
                prefs = prefs,
                nowMillis = scheduledAt - 5 * 60_000L,
                timeZone = tz
            )
        }
        assertFalse("Must not fire early before scheduled alarm time", earlyCheck)
        assertTrue(spokenCalls.isEmpty())

        // Opening/unlocking at 21:02 (AFTER missed scheduled 21:00) recovers and speaks once
        val missedRecovery = runBlocking {
            AmarHisabNotificationManager.deliverPendingVoiceAlertIfReady(
                context = context,
                prefs = prefs,
                nowMillis = scheduledAt + 2 * 60_000L,
                timeZone = tz
            )
        }
        assertTrue("Missed persisted alarm should recover and speak once", missedRecovery)
        assertEquals(1, spokenCalls.size)

        // Changing the schedule time to 21:30 clears today's spoken lock so the new alarm time fires today
        val dayKey = com.example.notifications.NotificationTimeCalculator.localDayKey(scheduledAt, tz)
        assertTrue(AmarHisabNotificationManager.wasVoiceAlertSpokenForDay(context, dayKey))
        AmarHisabNotificationManager.syncVoiceAlertSchedule(
            context = context,
            prefs = prefs.copy(notifDailyReminderHour = 21, notifDailyReminderMinute = 30),
            nowMillis = scheduledAt + 5 * 60_000L,
            timeZone = tz
        )
        assertFalse(
            "Updating Voice Alert time should allow the newly configured alarm time to fire today",
            AmarHisabNotificationManager.wasVoiceAlertSpokenForDay(context, dayKey)
        )
    }
}
