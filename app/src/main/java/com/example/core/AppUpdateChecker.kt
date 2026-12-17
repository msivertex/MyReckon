package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import com.example.localization.AppLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

const val APP_UPDATE_MANIFEST_URL = "https://msivertex.github.io/AmarHisab/version.json"
const val APP_UPDATE_TIMEOUT_SECONDS = 5L
const val APP_UPDATE_SNOOZE_DURATION_MILLIS = 1L * 24L * 60L * 60L * 1000L

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val landingUrl: String,
    val minSupportedVersionCode: Int,
    val notesBn: String,
    val notesEn: String
) {
    val preferredUpdateUrl: String
        get() = apkUrl.ifBlank { landingUrl }

    /**
     * Shows Bangla notes for Bangla, English notes for English, and English notes fallback for all
     * other supported languages (falling back to the other only if the preferred field is blank).
     */
    fun localizedNotes(language: AppLanguage): String {
        return when (language) {
            AppLanguage.BN -> notesBn.ifBlank { notesEn }
            AppLanguage.EN -> notesEn.ifBlank { notesBn }
            else -> notesEn.ifBlank { notesBn }
        }
    }

    fun isForceRequired(currentVersionCode: Int): Boolean {
        return minSupportedVersionCode > 0 && currentVersionCode < minSupportedVersionCode
    }
}

data class AppUpdateUiState(
    val availableUpdate: AppUpdateInfo? = null,
    val isForceUpdate: Boolean = false,
    val isCheckingManual: Boolean = false,
    val upToDateNoticeVersion: String? = null
)

sealed interface AppUpdateCheckOutcome {
    data object SkippedWindowLimit : AppUpdateCheckOutcome
    data object Snoozed : AppUpdateCheckOutcome
    data object UpToDate : AppUpdateCheckOutcome
    data object SilentFailure : AppUpdateCheckOutcome
    data class UpdateAvailable(
        val info: AppUpdateInfo,
        val isForceUpdate: Boolean
    ) : AppUpdateCheckOutcome
}

fun interface AppUpdateFetcher {
    suspend fun fetchManifestJson(url: String): String?
}

interface AppUpdatePrefsStore {
    fun getLastAutoCheckWindow(): String?
    fun setLastAutoCheckWindow(windowKey: String)
    fun getSnoozeUntilMillis(): Long
    fun setSnoozeUntilMillis(untilMillis: Long)
}

class SharedPrefsAppUpdateStore(context: Context) : AppUpdatePrefsStore {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun getLastAutoCheckWindow(): String? = prefs.getString(KEY_LAST_AUTO_CHECK_WINDOW, null)

    override fun setLastAutoCheckWindow(windowKey: String) {
        prefs.edit().putString(KEY_LAST_AUTO_CHECK_WINDOW, windowKey).apply()
    }

    override fun getSnoozeUntilMillis(): Long = prefs.getLong(KEY_SNOOZE_UNTIL_MILLIS, 0L)

    override fun setSnoozeUntilMillis(untilMillis: Long) {
        prefs.edit().putLong(KEY_SNOOZE_UNTIL_MILLIS, untilMillis).apply()
    }

    private companion object {
        const val PREFS_NAME = "amar_hisab_app_update_prefs"
        const val KEY_LAST_AUTO_CHECK_WINDOW = "last_auto_check_window"
        const val KEY_SNOOZE_UNTIL_MILLIS = "snooze_until_millis"
    }
}

class DefaultAppUpdateFetcher(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(APP_UPDATE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(APP_UPDATE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .callTimeout(APP_UPDATE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) : AppUpdateFetcher {
    override suspend fun fetchManifestJson(url: String): String? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                response.body?.string()?.takeIf { it.isNotBlank() }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
    }
}

object AppUpdateManifestParser {
    fun parse(rawJson: String?): AppUpdateInfo? {
        if (rawJson.isNullOrBlank()) return null
        return try {
            val json = JSONObject(rawJson)
            val versionCode = json.optInt("versionCode", -1)
            if (versionCode <= 0) return null

            val versionName = json.optString("versionName", "").trim()
            val apkUrl = json.optString("apkUrl", "").trim()
            val landingUrl = json.optString("landingUrl", "").trim()
            val minSupportedVersionCode = json.optInt("minSupportedVersionCode", 0).coerceAtLeast(0)
            val notesBn = json.optString("notesBn", "").trim()
            val notesEn = json.optString("notesEn", "").trim()

            val targetUrl = apkUrl.ifBlank { landingUrl }
            if (!isSafeHttpUrl(targetUrl)) return null

            AppUpdateInfo(
                versionCode = versionCode,
                versionName = versionName.ifBlank { versionCode.toString() },
                apkUrl = apkUrl,
                landingUrl = landingUrl,
                minSupportedVersionCode = minSupportedVersionCode,
                notesBn = notesBn,
                notesEn = notesEn
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun isSafeHttpUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
    }
}

class AppUpdateManager(
    private val prefsStore: AppUpdatePrefsStore,
    private val fetcher: AppUpdateFetcher = DefaultAppUpdateFetcher(),
    private val currentVersionCode: Int = BuildConfig.VERSION_CODE,
    private val currentVersionName: String = BuildConfig.VERSION_NAME,
    private val manifestUrl: String = APP_UPDATE_MANIFEST_URL,
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
    private val timeZoneProvider: () -> TimeZone = { TimeZone.getDefault() },
    private val checkWindowKeyProvider: (() -> String)? = null
) {
    val installedVersionName: String
        get() = currentVersionName

    /**
     * Checks at most once per half-day window when the app is opened:
     * - Window 1 (AM): 00:00..11:59 local time (after 12:00 AM)
     * - Window 2 (PM): 12:00..23:59 local time (after 12:00 PM)
     */
    suspend fun checkInBackgroundForCurrentWindow(): AppUpdateCheckOutcome {
        val windowKey = checkWindowKeyProvider?.invoke()
            ?: computeCheckWindowKey(nowMillisProvider(), timeZoneProvider())
        if (prefsStore.getLastAutoCheckWindow() == windowKey) {
            return AppUpdateCheckOutcome.SkippedWindowLimit
        }
        prefsStore.setLastAutoCheckWindow(windowKey)

        val rawJson = fetcher.fetchManifestJson(manifestUrl)
            ?: return AppUpdateCheckOutcome.SilentFailure
        val info = AppUpdateManifestParser.parse(rawJson)
            ?: return AppUpdateCheckOutcome.SilentFailure

        if (info.versionCode <= currentVersionCode) {
            return AppUpdateCheckOutcome.UpToDate
        }

        val isForce = info.isForceRequired(currentVersionCode)
        if (!isForce && nowMillisProvider() < prefsStore.getSnoozeUntilMillis()) {
            return AppUpdateCheckOutcome.Snoozed
        }

        return AppUpdateCheckOutcome.UpdateAvailable(
            info = info,
            isForceUpdate = isForce
        )
    }

    suspend fun checkManually(): AppUpdateCheckOutcome {
        val rawJson = fetcher.fetchManifestJson(manifestUrl)
            ?: return AppUpdateCheckOutcome.SilentFailure
        val info = AppUpdateManifestParser.parse(rawJson)
            ?: return AppUpdateCheckOutcome.SilentFailure

        if (info.versionCode > currentVersionCode) {
            return AppUpdateCheckOutcome.UpdateAvailable(
                info = info,
                isForceUpdate = info.isForceRequired(currentVersionCode)
            )
        }
        return AppUpdateCheckOutcome.UpToDate
    }

    fun snoozeForOneDay() {
        prefsStore.setSnoozeUntilMillis(nowMillisProvider() + APP_UPDATE_SNOOZE_DURATION_MILLIS)
    }

    companion object {
        fun computeCheckWindowKey(
            nowMillis: Long,
            timeZone: TimeZone = TimeZone.getDefault()
        ): String {
            val cal = Calendar.getInstance(timeZone).apply {
                timeInMillis = nowMillis
            }
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH) + 1
            val day = cal.get(Calendar.DAY_OF_MONTH)
            val half = if (cal.get(Calendar.HOUR_OF_DAY) < 12) "AM" else "PM"
            return String.format(Locale.US, "%04d-%02d-%02d-%s", year, month, day, half)
        }

        fun openUpdateUrlInBrowser(context: Context, info: AppUpdateInfo): Boolean {
            val targetUrl = info.preferredUpdateUrl
            if (!AppUpdateManifestParser.isSafeHttpUrl(targetUrl)) return false
            return runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }
}
