package com.example

import com.example.core.APP_UPDATE_MANIFEST_URL
import com.example.core.APP_UPDATE_SNOOZE_DURATION_MILLIS
import com.example.core.AppUpdateCheckOutcome
import com.example.core.AppUpdateFetcher
import com.example.core.AppUpdateManager
import com.example.core.AppUpdateManifestParser
import com.example.core.AppUpdatePrefsStore
import com.example.localization.AppLanguage
import com.example.localization.AppUpdateStrings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppUpdateCheckerUnitTest {

    private class InMemoryUpdatePrefsStore : AppUpdatePrefsStore {
        private var lastWindow: String? = null
        private var snoozeUntil: Long = 0L

        override fun getLastAutoCheckWindow(): String? = lastWindow
        override fun setLastAutoCheckWindow(windowKey: String) {
            lastWindow = windowKey
        }

        override fun getSnoozeUntilMillis(): Long = snoozeUntil
        override fun setSnoozeUntilMillis(untilMillis: Long) {
            snoozeUntil = untilMillis
        }
    }

    private fun sampleJson(
        versionCode: Int = 3,
        versionName: String = "1.2.0",
        apkUrl: String = "https://github.com/msivertex/MyReckon/releases/download/latest/MyReckon.apk",
        landingUrl: String = "https://msivertex.github.io/MyReckon/",
        minSupportedVersionCode: Int = 1,
        notesBn: String = "নতুন ফিচার ও বাগ ফিক্স",
        notesEn: String = "New features and bug fixes"
    ): String = """
        {
          "versionCode": $versionCode,
          "versionName": "$versionName",
          "apkUrl": "$apkUrl",
          "landingUrl": "$landingUrl",
          "minSupportedVersionCode": $minSupportedVersionCode,
          "notesBn": "$notesBn",
          "notesEn": "$notesEn"
        }
    """.trimIndent()

    private fun utcMillis(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, monthZeroBased, day, hour, minute, 0)
        }.timeInMillis
    }

    @Test
    fun parser_andNotesFallback_andAllSupportedLanguagesLocalized() {
        val parsed = AppUpdateManifestParser.parse(sampleJson())
        assertNotNull(parsed)
        assertEquals(3, parsed!!.versionCode)
        assertEquals("1.2.0", parsed.versionName)
        assertEquals("https://msivertex.github.io/MyReckon/version.json", APP_UPDATE_MANIFEST_URL)
        assertEquals("https://github.com/msivertex/MyReckon/releases/download/latest/MyReckon.apk", parsed.apkUrl)
        assertEquals("https://msivertex.github.io/MyReckon/", parsed.landingUrl)
        assertEquals(1, parsed.minSupportedVersionCode)

        // Notes rules: BN -> notesBn, EN -> notesEn, other languages -> notesEn fallback
        assertEquals("নতুন ফিচার ও বাগ ফিক্স", parsed.localizedNotes(AppLanguage.BN))
        assertEquals("New features and bug fixes", parsed.localizedNotes(AppLanguage.EN))
        assertEquals("New features and bug fixes", parsed.localizedNotes(AppLanguage.AR))
        assertEquals("New features and bug fixes", parsed.localizedNotes(AppLanguage.HI))
        assertEquals("New features and bug fixes", parsed.localizedNotes(AppLanguage.ES))
        assertEquals("New features and bug fixes", parsed.localizedNotes(AppLanguage.JA))

        // Language resolution: app language takes priority when explicitly chosen, otherwise device default
        assertEquals(
            AppLanguage.BN,
            AppUpdateStrings.resolveLanguage(
                appLanguage = AppLanguage.BN,
                hasExplicitAppLanguage = true,
                deviceLocale = Locale("ar", "SA")
            )
        )
        assertEquals(
            AppLanguage.AR,
            AppUpdateStrings.resolveLanguage(
                appLanguage = AppLanguage.EN,
                hasExplicitAppLanguage = false,
                deviceLocale = Locale("ar", "KW")
            )
        )
        assertEquals(
            AppLanguage.HI,
            AppUpdateStrings.resolveLanguage(
                appLanguage = AppLanguage.EN,
                hasExplicitAppLanguage = false,
                deviceLocale = Locale("hi", "IN")
            )
        )
        assertEquals(
            AppLanguage.ID,
            AppUpdateStrings.resolveLanguage(
                appLanguage = AppLanguage.EN,
                hasExplicitAppLanguage = false,
                deviceLocale = Locale("in", "ID")
            )
        )
        assertEquals(
            AppLanguage.FIL,
            AppUpdateStrings.resolveLanguage(
                appLanguage = AppLanguage.EN,
                hasExplicitAppLanguage = false,
                deviceLocale = Locale("tl", "PH")
            )
        )
        assertEquals(
            AppLanguage.EN,
            AppUpdateStrings.resolveLanguage(
                appLanguage = AppLanguage.EN,
                hasExplicitAppLanguage = false,
                deviceLocale = Locale("zu", "ZA")
            )
        )

        // Every supported AppLanguage has complete, non-blank popup & settings strings
        AppLanguage.entries.forEach { lang ->
            val s = AppUpdateStrings.forLanguage(lang)
            assertTrue("dialogTitle blank for $lang", s.dialogTitle.isNotBlank())
            assertTrue("updateNowButton blank for $lang", s.updateNowButton.isNotBlank())
            assertTrue("laterButton blank for $lang", s.laterButton.isNotBlank())
            assertTrue("checkUpdatesTitle blank for $lang", s.checkUpdatesTitle.isNotBlank())
            assertTrue("checkingSubtitle blank for $lang", s.checkingSubtitle.isNotBlank())
            assertTrue("latestVersion missing version for $lang", s.formatLatestVersion("v1.1.0").contains("v1.1.0"))
            assertTrue("currentVersion missing version for $lang", s.formatCurrentVersion("v1.1.0").contains("v1.1.0"))
        }

        // Reject malformed or unsafe URLs
        assertNull(AppUpdateManifestParser.parse("{not-valid-json"))
        assertNull(AppUpdateManifestParser.parse(""))
        assertNull(AppUpdateManifestParser.parse(sampleJson(apkUrl = "javascript:alert(1)", landingUrl = "")))
    }

    @Test
    fun twiceDailyWindows_checksOnceAfterMidnight_andOnceAfterNoon_notEveryOpen() = runBlocking {
        val store = InMemoryUpdatePrefsStore()
        val fetchCount = AtomicInteger(0)
        val utc = TimeZone.getTimeZone("UTC")
        var nowMillis = utcMillis(2026, Calendar.DECEMBER, 17, 0, 15) // 00:15 AM (AM window)

        val manager = AppUpdateManager(
            prefsStore = store,
            fetcher = AppUpdateFetcher {
                fetchCount.incrementAndGet()
                sampleJson(versionCode = 3)
            },
            currentVersionCode = 2,
            currentVersionName = "1.1.0",
            nowMillisProvider = { nowMillis },
            timeZoneProvider = { utc }
        )

        // 1st open after 12:00 AM -> fetches
        assertTrue(manager.checkInBackgroundForCurrentWindow() is AppUpdateCheckOutcome.UpdateAvailable)
        assertEquals(1, fetchCount.get())

        // 2nd open at 10:45 AM (still AM window) -> skipped, no fetch
        nowMillis = utcMillis(2026, Calendar.DECEMBER, 17, 10, 45)
        assertEquals(AppUpdateCheckOutcome.SkippedWindowLimit, manager.checkInBackgroundForCurrentWindow())
        assertEquals(1, fetchCount.get())

        // 1st open after 12:00 PM (12:05 PM, PM window) -> fetches
        nowMillis = utcMillis(2026, Calendar.DECEMBER, 17, 12, 5)
        assertTrue(manager.checkInBackgroundForCurrentWindow() is AppUpdateCheckOutcome.UpdateAvailable)
        assertEquals(2, fetchCount.get())

        // 2nd open at 11:30 PM (still PM window) -> skipped, no fetch
        nowMillis = utcMillis(2026, Calendar.DECEMBER, 17, 23, 30)
        assertEquals(AppUpdateCheckOutcome.SkippedWindowLimit, manager.checkInBackgroundForCurrentWindow())
        assertEquals(2, fetchCount.get())

        // Next day 00:01 AM (new AM window) -> fetches again
        nowMillis = utcMillis(2026, Calendar.DECEMBER, 18, 0, 1)
        assertTrue(manager.checkInBackgroundForCurrentWindow() is AppUpdateCheckOutcome.UpdateAvailable)
        assertEquals(3, fetchCount.get())
    }

    @Test
    fun snoozeForOneDay_suppressesOptionalPopupFor24Hours_butForceUpdateAndManualCheckStillShow() = runBlocking {
        assertEquals(24L * 60L * 60L * 1000L, APP_UPDATE_SNOOZE_DURATION_MILLIS)

        val store = InMemoryUpdatePrefsStore()
        val utc = TimeZone.getTimeZone("UTC")
        var nowMillis = utcMillis(2026, Calendar.DECEMBER, 17, 9, 0)
        var manifest = sampleJson(versionCode = 3, minSupportedVersionCode = 1)

        val manager = AppUpdateManager(
            prefsStore = store,
            fetcher = AppUpdateFetcher { manifest },
            currentVersionCode = 2,
            currentVersionName = "1.1.0",
            nowMillisProvider = { nowMillis },
            timeZoneProvider = { utc }
        )

        val initial = manager.checkInBackgroundForCurrentWindow()
        assertTrue(initial is AppUpdateCheckOutcome.UpdateAvailable)
        assertFalse((initial as AppUpdateCheckOutcome.UpdateAvailable).isForceUpdate)

        // User taps "Later" / "পরে" -> snoozed for 1 day (24 hours)
        manager.snoozeForOneDay()

        // 12 hours later (same day 21:00 PM window) -> new window checks, but still snoozed!
        nowMillis = utcMillis(2026, Calendar.DECEMBER, 17, 21, 0)
        assertEquals(AppUpdateCheckOutcome.Snoozed, manager.checkInBackgroundForCurrentWindow())

        // Manual check from Settings ignores snooze and shows update
        val manual = manager.checkManually()
        assertTrue(manual is AppUpdateCheckOutcome.UpdateAvailable)
        assertFalse((manual as AppUpdateCheckOutcome.UpdateAvailable).isForceUpdate)

        // Mandatory update (currentVersionCode < minSupportedVersionCode) bypasses 1-day snooze!
        manifest = sampleJson(versionCode = 4, minSupportedVersionCode = 3)
        nowMillis = utcMillis(2026, Calendar.DECEMBER, 18, 1, 0) // 16 hours later (< 24h)
        val forced = manager.checkInBackgroundForCurrentWindow()
        assertTrue(forced is AppUpdateCheckOutcome.UpdateAvailable)
        assertTrue((forced as AppUpdateCheckOutcome.UpdateAvailable).isForceUpdate)

        // After 1 full day (24+ hours) in next window, optional update shows again
        manifest = sampleJson(versionCode = 3, minSupportedVersionCode = 1)
        nowMillis = utcMillis(2026, Calendar.DECEMBER, 18, 12, 30) // 27.5 hours later
        val afterSnooze = manager.checkInBackgroundForCurrentWindow()
        assertTrue(afterSnooze is AppUpdateCheckOutcome.UpdateAvailable)
        assertFalse((afterSnooze as AppUpdateCheckOutcome.UpdateAvailable).isForceUpdate)
    }

    @Test
    fun upToDate_andSilentFailure_behaveSafelyWithoutExceptions() = runBlocking {
        val store = InMemoryUpdatePrefsStore()
        var response: String? = sampleJson(versionCode = 2, versionName = "1.1.0")
        val manager = AppUpdateManager(
            prefsStore = store,
            fetcher = AppUpdateFetcher { response },
            currentVersionCode = 2,
            currentVersionName = "1.1.0"
        )

        assertEquals(AppUpdateCheckOutcome.UpToDate, manager.checkManually())

        // Network/timeout failure returns SilentFailure cleanly
        response = null
        assertEquals(AppUpdateCheckOutcome.SilentFailure, manager.checkManually())

        // Malformed JSON returns SilentFailure cleanly
        response = "<html>404 Not Found</html>"
        assertEquals(AppUpdateCheckOutcome.SilentFailure, manager.checkManually())
    }
}
