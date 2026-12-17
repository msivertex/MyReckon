package com.example.notifications

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.local.AppDatabase
import com.example.data.local.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone

/**
 * Short-lived foreground service (`mediaPlayback`) that delivers scheduled or deferred Voice Alerts
 * reliably like a native alarm across locked screens and other apps (e.g., YouTube / Facebook).
 *
 * Acquires a bounded partial WakeLock so the device CPU remains awake during TTS initialization
 * and speech, keeps the localized Voice Alert notification visible via [STOP_FOREGROUND_DETACH],
 * and stops itself cleanly immediately after playback or queueing completes.
 */
class VoiceAlertAlarmService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_DELIVER_SCHEDULED
        val appContext = applicationContext

        // Immediately enter foreground with a localized Voice Alert notification so Android 12–15
        // never kills the service while TTS binds and speaks.
        val initialNotif = AmarHisabNotificationManager.buildQuickForegroundVoiceAlertNotification(appContext)
        promoteToForegroundSafely(initialNotif)

        serviceScope.launch {
            val wakeLock = acquireBoundedWakeLock(appContext)
            try {
                val prefsRepo = UserPreferencesRepository(appContext)
                val prefs = prefsRepo.userPrefs.first()
                val nowMillis = System.currentTimeMillis()
                val localTz = TimeZone.getDefault()

                if (!prefs.voiceAlertEnabled || !prefs.hasCompletedWelcome) {
                    AmarHisabNotificationManager.clearPendingVoiceAlert(appContext)
                    stopForegroundSafely(removeNotification = true)
                    return@launch
                }

                // Refresh foreground notification with the exact localized time-of-day message
                val hourOfDay = Calendar.getInstance(localTz).apply {
                    timeInMillis = nowMillis
                }.get(Calendar.HOUR_OF_DAY)
                val message = VoiceAlertScriptBuilder.buildReminder(
                    language = prefs.language,
                    honorific = prefs.voiceAlertHonorific,
                    hourOfDay = hourOfDay
                )
                promoteToForegroundSafely(
                    AmarHisabNotificationManager.buildVoiceAlertNotification(
                        context = appContext,
                        prefs = prefs,
                        message = message
                    )
                )

                when (action) {
                    ACTION_SPEAK_PENDING -> {
                        AmarHisabNotificationManager.deliverPendingVoiceAlertIfReady(
                            context = appContext,
                            prefs = prefs,
                            nowMillis = nowMillis,
                            timeZone = localTz
                        )
                    }

                    else -> {
                        val outcome = AmarHisabNotificationManager.handleScheduledVoiceAlertTrigger(
                            context = appContext,
                            prefs = prefs,
                            loggedToday = false,
                            nowMillis = nowMillis,
                            timeZone = localTz
                        )
                        outcome.logEntry?.let { entry ->
                            prefsRepo.appendNotificationLogEntry(entry)
                        }
                        val loans = AppDatabase.getInstance(appContext).loanDao().getAllLoansOnce()
                        AmarHisabNotificationManager.scheduleAllReminders(
                            context = appContext,
                            prefs = prefs,
                            loans = loans,
                            nowMillis = nowMillis + 60_000L,
                            timeZone = localTz
                        )
                    }
                }

                // Detach foreground status while keeping the delivered Voice Alert notification visible
                stopForegroundSafely(removeNotification = false)
            } catch (e: Exception) {
                Log.w(TAG, "VoiceAlertAlarmService execution failed safely for $action", e)
                stopForegroundSafely(removeNotification = false)
            } finally {
                releaseWakeLockSafely(wakeLock)
                stopSelf(startId)
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun promoteToForegroundSafely(notification: android.app.Notification) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    AmarHisabNotificationManager.NOTIF_ID_VOICE_ALERT,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(AmarHisabNotificationManager.NOTIF_ID_VOICE_ALERT, notification)
            }
        }.onFailure { e ->
            Log.w(TAG, "Unable to promote VoiceAlertAlarmService to foreground", e)
        }
    }

    private fun stopForegroundSafely(removeNotification: Boolean) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(
                    if (removeNotification) STOP_FOREGROUND_REMOVE else STOP_FOREGROUND_DETACH
                )
            } else {
                @Suppress("DEPRECATION")
                stopForeground(removeNotification)
            }
        }
    }

    private fun acquireBoundedWakeLock(context: Context): PowerManager.WakeLock? {
        return runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return null
            pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG).apply {
                setReferenceCounted(false)
                acquire(MAX_WAKE_LOCK_MS)
            }
        }.getOrNull()
    }

    private fun releaseWakeLockSafely(wakeLock: PowerManager.WakeLock?) {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock.release()
            }
        }
    }

    companion object {
        private const val TAG = "VoiceAlertAlarmSvc"
        private const val WAKE_LOCK_TAG = "amar_hisab:voice_alert_alarm_wl"
        private const val MAX_WAKE_LOCK_MS = 18_000L

        const val ACTION_DELIVER_SCHEDULED = "com.example.action.VOICE_ALERT_SERVICE_DELIVER"
        const val ACTION_SPEAK_PENDING = "com.example.action.VOICE_ALERT_SERVICE_SPEAK_PENDING"

        fun startScheduledDelivery(context: Context): Boolean {
            val intent = Intent(context.applicationContext, VoiceAlertAlarmService::class.java).apply {
                action = ACTION_DELIVER_SCHEDULED
            }
            return runCatching {
                ContextCompat.startForegroundService(context.applicationContext, intent)
                true
            }.onFailure { e ->
                Log.w(TAG, "Foreground start for scheduled Voice Alert unavailable; will fall back cleanly", e)
            }.getOrDefault(false)
        }

        fun startPendingDelivery(context: Context): Boolean {
            val intent = Intent(context.applicationContext, VoiceAlertAlarmService::class.java).apply {
                action = ACTION_SPEAK_PENDING
            }
            return runCatching {
                ContextCompat.startForegroundService(context.applicationContext, intent)
                true
            }.onFailure { e ->
                Log.w(TAG, "Foreground start for pending Voice Alert unavailable; will fall back cleanly", e)
            }.getOrDefault(false)
        }

        fun stopIfRunning(context: Context) {
            runCatching {
                context.applicationContext.stopService(
                    Intent(context.applicationContext, VoiceAlertAlarmService::class.java)
                )
            }
        }
    }
}
