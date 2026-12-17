package com.example.notifications

import android.app.KeyguardManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.ai.AndroidNativeTtsDriver
import com.example.localization.AppLanguage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID

enum class VoiceGender {
    MALE,
    FEMALE,
    UNKNOWN
}

data class VoiceCandidate(
    val name: String,
    val locale: Locale,
    val quality: Int,
    val requiresNetwork: Boolean,
    val features: Set<String> = emptySet()
)

data class VoiceSelectionResult(
    val selectedVoiceName: String?,
    val matchedExactGender: Boolean
)

data class VoiceAlertDeliveryConfig(
    val speechRate: Float,
    val pitch: Float,
    val volume: Float
)

interface VoiceAlertTtsDriver {
    suspend fun speakOnce(
        context: Context,
        text: String,
        language: AppLanguage,
        honorific: VoiceAlertHonorific = VoiceAlertHonorific.SIR
    ): Boolean
}

/**
 * Safe, lifecycle-clean native Android Text-to-Speech runner for time-based Voice Alerts.
 *
 * Automatically selects a male voice when [VoiceAlertHonorific.SIR] is active and a female voice
 * when [VoiceAlertHonorific.MADAM] is active for the currently selected app language, with safe
 * locale & pitch fallback if a gender-tagged voice is unavailable on the device.
 *
 * Works both when the app is open (in-app reminder after App Lock is satisfied) and when triggered
 * from a background BroadcastReceiver / lock screen (bounded timeout + clean TTS shutdown
 * + safe fallback if TTS engine or audio focus is unavailable).
 */
object VoiceAlertSpeaker {

    private const val TAG = "VoiceAlertSpeaker"
    private const val GOOGLE_TTS_PACKAGE = "com.google.android.tts"

    private val FEMALE_WORD_REGEX = Regex("(^|[^a-z])(female|woman|girl|fem|f00)([^a-z]|$)")
    private val MALE_WORD_REGEX = Regex("(^|[^a-z])(male|man|boy|masc|m00)([^a-z]|$)")

    // Known Google Speech Services voice variant IDs & common platform voice names.
    // Female checked strictly before male to prevent substring collisions.
    private val KNOWN_FEMALE_TOKENS = setOf(
        // Bengali (BD / IN)
        "bn-bd-x-ban", "bn-in-x-bnf", "bn-in-x-bna", "bn-in-x-bnc",
        // English (US / GB / IN / AU)
        "en-us-x-sfg", "en-us-x-tpf", "en-us-x-iob", "en-us-x-iog", "en-us-x-tpc",
        "en-gb-x-gba", "en-gb-x-gbg", "en-gb-x-rjs",
        "en-in-x-ena", "en-in-x-enc", "en-in-x-end",
        "en-au-x-aua", "en-au-x-auc",
        // Hindi & South Asian
        "hi-in-x-hia", "hi-in-x-hic", "hi-in-x-hid",
        "ur-pk-x-ura", "ur-pk-x-urc",
        "ta-in-x-taa", "ta-in-x-tac",
        "te-in-x-tea",
        // Arabic
        "ar-xa-x-ard", "ar-xa-x-are", "ar-xa-x-ara",
        // Major European & Asian Google TTS female variants
        "es-es-x-eea", "es-us-x-sfb", "es-us-x-esf",
        "fr-fr-x-fra", "fr-fr-x-frc", "fr-ca-x-caa",
        "de-de-x-dea", "de-de-x-deb", "de-de-x-deg",
        "it-it-x-ita", "it-it-x-itb",
        "pt-br-x-ptd", "pt-pt-x-pta",
        "ru-ru-x-ruc", "ru-ru-x-ruf",
        "tr-tr-x-ama", "tr-tr-x-trc",
        "id-id-x-idc", "id-id-x-ide",
        "ms-my-x-msa", "ms-my-x-msc",
        "ja-jp-x-jab", "ja-jp-x-jac",
        "ko-kr-x-kob", "ko-kr-x-koc",
        "zh-cn-x-ssa", "zh-tw-x-tpa",
        "th-th-x-tha", "vi-vn-x-via", "vi-vn-x-vic",
        // Common platform named female voices
        "nabanita", "tanisha", "ananya", "priya", "lekha", "veena", "heera", "kalpana",
        "samantha", "victoria", "karen", "moira", "tessa", "allison", "serena", "kate",
        "zira", "aria", "jenny", "sonia", "natasha", "salma", "zariyah"
    )

    private val KNOWN_MALE_TOKENS = setOf(
        // Bengali (BD / IN)
        "bn-bd-x-bab", "bn-in-x-bnb", "bn-in-x-bnd",
        // English (US / GB / IN / AU)
        "en-us-x-iom", "en-us-x-tpd", "en-us-x-iol", "en-us-x-sfb",
        "en-gb-x-gbb", "en-gb-x-gbd", "en-gb-x-fis",
        "en-in-x-enb", "en-in-x-ene", "en-in-x-ahp",
        "en-au-x-aub", "en-au-x-aud",
        // Hindi & South Asian
        "hi-in-x-hib", "hi-in-x-hie",
        "ur-pk-x-urb", "ur-pk-x-urd",
        "ta-in-x-tab", "ta-in-x-tad",
        "te-in-x-teb",
        // Arabic
        "ar-xa-x-arm", "ar-xa-x-arz", "ar-xa-x-arc", "ar-xa-x-arb",
        // Major European & Asian Google TTS male variants
        "es-es-x-eeb", "es-us-x-esd",
        "fr-fr-x-frb", "fr-fr-x-frd", "fr-ca-x-cab",
        "de-de-x-ded", "de-de-x-def",
        "it-it-x-itc", "it-it-x-itd",
        "pt-br-x-pte", "pt-pt-x-ptb",
        "ru-ru-x-rud", "ru-ru-x-rue",
        "tr-tr-x-tmc", "tr-tr-x-trb",
        "id-id-x-idd", "id-id-x-idf",
        "ms-my-x-msb", "ms-my-x-msd",
        "ja-jp-x-jad", "ja-jp-x-jae",
        "ko-kr-x-kod", "ko-kr-x-koe",
        "zh-cn-x-ssb", "zh-tw-x-tpb",
        "th-th-x-thb", "vi-vn-x-vib", "vi-vn-x-vid",
        // Common platform named male voices
        "pradeep", "bashkar", "rishi", "madhur", "prabhat", "asad", "salman",
        "alex", "daniel", "oliver", "arthur", "david", "mark", "guy", "george",
        "james", "ryan", "christopher", "hamed", "shakir"
    )

    @Volatile
    var testDriverOverride: VoiceAlertTtsDriver? = null

    @Volatile
    var testImmediateAudioAllowedOverride: Boolean? = null

    @Volatile
    private var activeTts: TextToSpeech? = null

    @Volatile
    private var activeAudioManager: AudioManager? = null

    @Volatile
    private var activeFocusRequest: AudioFocusRequest? = null

    /**
     * Immediately silences and cleans up any active Voice Alert utterance
     * (called when the user switches Voice Alert OFF).
     */
    fun stopSpeaking() {
        val tts = activeTts
        val am = activeAudioManager
        val focusReq = activeFocusRequest
        activeTts = null
        activeAudioManager = null
        activeFocusRequest = null
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        abandonAudioFocus(am, focusReq)
    }

    /**
     * Checks whether the device currently permits immediate spoken voice alert delivery.
     * Blocks during active phone/VoIP calls or incoming ringtones, or when every playable
     * stream (alarm, notification, and media) is muted to 0.
     * Allows alarm-grade playback across locked screens, vibrate mode, and over media apps
     * (YouTube/Facebook) via transient audio focus.
     */
    fun canDeliverImmediateAudio(context: Context): Boolean {
        testImmediateAudioAllowedOverride?.let { return it }
        val appContext = context.applicationContext
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return true
        val mode = runCatching { am.mode }.getOrDefault(AudioManager.MODE_NORMAL)
        if (mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_IN_COMMUNICATION ||
            mode == AudioManager.MODE_RINGTONE
        ) {
            return false
        }
        val alarmVol = runCatching { am.getStreamVolume(AudioManager.STREAM_ALARM) }.getOrDefault(1)
        if (alarmVol > 0) {
            return true
        }
        val ringerMode = runCatching { am.ringerMode }.getOrDefault(AudioManager.RINGER_MODE_NORMAL)
        if (ringerMode == AudioManager.RINGER_MODE_SILENT) {
            val notifVol = runCatching { am.getStreamVolume(AudioManager.STREAM_NOTIFICATION) }.getOrDefault(0)
            val mediaVol = runCatching { am.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(0)
            if (notifVol <= 0 && mediaVol <= 0) {
                return false
            }
        }
        return true
    }

    fun isDeviceLocked(context: Context): Boolean {
        val km = context.applicationContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            ?: return false
        return runCatching { km.isKeyguardLocked }.getOrDefault(false)
    }

    fun classifyVoiceGender(voiceName: String, features: Set<String> = emptySet()): VoiceGender {
        val normalizedFeatures = features.map { it.lowercase(Locale.ROOT) }
        if (normalizedFeatures.any { it.contains("female") || it == "gender=f" }) {
            return VoiceGender.FEMALE
        }
        if (normalizedFeatures.any { MALE_WORD_REGEX.containsMatchIn(it) || it == "gender=m" }) {
            return VoiceGender.MALE
        }

        val normalizedName = voiceName.lowercase(Locale.ROOT)
        if (FEMALE_WORD_REGEX.containsMatchIn(normalizedName)) {
            return VoiceGender.FEMALE
        }
        if (MALE_WORD_REGEX.containsMatchIn(normalizedName)) {
            return VoiceGender.MALE
        }
        if (KNOWN_FEMALE_TOKENS.any { normalizedName.contains(it) }) {
            return VoiceGender.FEMALE
        }
        if (KNOWN_MALE_TOKENS.any { normalizedName.contains(it) }) {
            return VoiceGender.MALE
        }
        return VoiceGender.UNKNOWN
    }

    fun selectBestVoiceCandidate(
        candidates: List<VoiceCandidate>,
        targetLocales: List<Locale>,
        honorific: VoiceAlertHonorific
    ): VoiceSelectionResult {
        if (candidates.isEmpty() || targetLocales.isEmpty()) {
            return VoiceSelectionResult(selectedVoiceName = null, matchedExactGender = false)
        }

        val desiredGender = when (honorific) {
            VoiceAlertHonorific.SIR -> VoiceGender.MALE
            VoiceAlertHonorific.MADAM -> VoiceGender.FEMALE
        }
        val oppositeGender = when (honorific) {
            VoiceAlertHonorific.SIR -> VoiceGender.FEMALE
            VoiceAlertHonorific.MADAM -> VoiceGender.MALE
        }

        val qualityComparator = compareBy<VoiceCandidate> { it.requiresNetwork }
            .thenByDescending { it.quality }
            .thenBy { it.name }

        val genderByName = candidates.associate { it.name to classifyVoiceGender(it.name, it.features) }

        fun matchesLocale(voiceLocale: Locale, target: Locale, strictCountry: Boolean): Boolean {
            if (!voiceLocale.language.equals(target.language, ignoreCase = true)) return false
            if (!strictCountry || target.country.isBlank()) return true
            return voiceLocale.country.equals(target.country, ignoreCase = true)
        }

        // Tier 1: Exact language + country match AND exact requested gender
        for (target in targetLocales) {
            val match = candidates
                .filter { matchesLocale(it.locale, target, strictCountry = true) && genderByName[it.name] == desiredGender }
                .sortedWith(qualityComparator)
                .firstOrNull()
            if (match != null) {
                return VoiceSelectionResult(selectedVoiceName = match.name, matchedExactGender = true)
            }
        }

        // Tier 2: Same active language (any regional variant) AND exact requested gender
        for (target in targetLocales) {
            val match = candidates
                .filter { matchesLocale(it.locale, target, strictCountry = false) && genderByName[it.name] == desiredGender }
                .sortedWith(qualityComparator)
                .firstOrNull()
            if (match != null) {
                return VoiceSelectionResult(selectedVoiceName = match.name, matchedExactGender = true)
            }
        }

        // Tier 3 (Safe fallback): Active language voice that is not explicitly opposite gender
        for (strictCountry in listOf(true, false)) {
            for (target in targetLocales) {
                val match = candidates
                    .filter { matchesLocale(it.locale, target, strictCountry = strictCountry) && genderByName[it.name] != oppositeGender }
                    .sortedWith(qualityComparator)
                    .firstOrNull()
                if (match != null) {
                    return VoiceSelectionResult(selectedVoiceName = match.name, matchedExactGender = false)
                }
            }
        }

        // Tier 4 (Safe fallback): Highest quality voice for active language regardless of gender tag
        for (strictCountry in listOf(true, false)) {
            for (target in targetLocales) {
                val match = candidates
                    .filter { matchesLocale(it.locale, target, strictCountry = strictCountry) }
                    .sortedWith(qualityComparator)
                    .firstOrNull()
                if (match != null) {
                    return VoiceSelectionResult(selectedVoiceName = match.name, matchedExactGender = false)
                }
            }
        }

        return VoiceSelectionResult(selectedVoiceName = null, matchedExactGender = false)
    }

    /**
     * Lively, fluent, loud/clear, well-articulated, and natural TTS delivery tuning:
     * - Full utterance volume (1.0f) for clear audibility.
     * - Crisp, fluent speech rate (0.98f) that stays natural and articulate.
     * - Natural male/female pitch distinction, with stronger pitch shaping when falling back
     *   to a device voice without explicit gender tags.
     */
    fun resolveDeliveryConfig(
        honorific: VoiceAlertHonorific,
        matchedExactGender: Boolean
    ): VoiceAlertDeliveryConfig {
        val pitch = when (honorific) {
            VoiceAlertHonorific.SIR -> if (matchedExactGender) 0.96f else 0.88f
            VoiceAlertHonorific.MADAM -> if (matchedExactGender) 1.05f else 1.12f
        }
        return VoiceAlertDeliveryConfig(
            speechRate = 0.98f,
            pitch = pitch,
            volume = 1.0f
        )
    }

    suspend fun speakOnce(
        context: Context,
        text: String,
        language: AppLanguage,
        honorific: VoiceAlertHonorific = VoiceAlertHonorific.SIR,
        alarmPriority: Boolean = true
    ): Boolean {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return false

        val appContext = context.applicationContext
        if (!canDeliverImmediateAudio(appContext)) {
            return false
        }

        val override = testDriverOverride
        if (override != null) {
            return runCatching {
                override.speakOnce(appContext, cleanText, language, honorific)
            }.getOrDefault(false)
        }

        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        var focusRequest: AudioFocusRequest? = null

        val tts = initTtsEngine(appContext, preferGoogle = true)
            ?: initTtsEngine(appContext, preferGoogle = false)
            ?: return false

        activeTts = tts
        activeAudioManager = audioManager

        val audioUsage = if (alarmPriority) {
            AudioAttributes.USAGE_ALARM
        } else {
            AudioAttributes.USAGE_NOTIFICATION_EVENT
        }
        val legacyStream = if (alarmPriority) {
            AudioManager.STREAM_ALARM
        } else {
            AudioManager.STREAM_NOTIFICATION
        }

        return try {
            val matchedExactGender = applyBestVoiceForHonorific(tts, language, honorific)
            val delivery = resolveDeliveryConfig(honorific, matchedExactGender)
            val attrs = AudioAttributes.Builder()
                .setUsage(audioUsage)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            runCatching {
                tts.setSpeechRate(delivery.speechRate)
                tts.setPitch(delivery.pitch)
                tts.setAudioAttributes(attrs)
            }

            val focusResult = requestTransientAudioFocus(audioManager, attrs, legacyStream)
            if (!focusResult.granted) {
                return false
            }
            focusRequest = focusResult.request
            activeFocusRequest = focusRequest

            val doneDeferred = CompletableDeferred<Boolean>()
            val utteranceId = "amar_hisab_voice_alert_${UUID.randomUUID()}"
            val utteranceStarted = java.util.concurrent.atomic.AtomicBoolean(false)

            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {
                    if (id == utteranceId) {
                        utteranceStarted.set(true)
                    }
                }

                override fun onDone(id: String?) {
                    if (id == utteranceId && !doneDeferred.isCompleted) {
                        doneDeferred.complete(true)
                    }
                }

                @Deprecated("Deprecated in Android API")
                override fun onError(id: String?) {
                    if (id == utteranceId && !doneDeferred.isCompleted) {
                        doneDeferred.complete(false)
                    }
                }

                override fun onError(id: String?, errorCode: Int) {
                    if (id == utteranceId && !doneDeferred.isCompleted) {
                        doneDeferred.complete(false)
                    }
                }
            })

            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, delivery.volume)
                putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, legacyStream)
            }
            val queued = runCatching {
                tts.speak(cleanText, TextToSpeech.QUEUE_FLUSH, params, utteranceId) == TextToSpeech.SUCCESS
            }.getOrDefault(false)

            if (!queued) {
                false
            } else {
                withTimeoutOrNull(12_000L) { doneDeferred.await() } ?: utteranceStarted.get()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Voice alert TTS playback failed safely", e)
            false
        } finally {
            if (activeTts === tts) {
                activeTts = null
                activeAudioManager = null
                activeFocusRequest = null
            }
            abandonAudioFocus(audioManager, focusRequest)
            runCatching { tts.stop() }
            runCatching { tts.shutdown() }
        }
    }

    private suspend fun initTtsEngine(context: Context, preferGoogle: Boolean): TextToSpeech? {
        return withContext(Dispatchers.Main) {
            val ready = CompletableDeferred<Int>()
            val instance = runCatching {
                val listener = TextToSpeech.OnInitListener { status ->
                    if (!ready.isCompleted) ready.complete(status)
                }
                if (preferGoogle) {
                    TextToSpeech(context, listener, GOOGLE_TTS_PACKAGE)
                } else {
                    TextToSpeech(context, listener)
                }
            }.getOrNull() ?: return@withContext null

            val status = withTimeoutOrNull(4_500L) { ready.await() }
            if (status == TextToSpeech.SUCCESS) {
                instance
            } else {
                runCatching { instance.shutdown() }
                null
            }
        }
    }

    private fun applyBestVoiceForHonorific(
        tts: TextToSpeech,
        language: AppLanguage,
        honorific: VoiceAlertHonorific
    ): Boolean {
        val targetLocales = AndroidNativeTtsDriver.candidateLocalesFor(language)
        val voices = runCatching { tts.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        val voiceByName = voices.associateBy { it.name }

        val candidates = voices.mapNotNull { voice ->
            val locale = voice.locale ?: return@mapNotNull null
            VoiceCandidate(
                name = voice.name,
                locale = locale,
                quality = voice.quality,
                requiresNetwork = voice.isNetworkConnectionRequired,
                features = runCatching { voice.features.orEmpty() }.getOrDefault(emptySet())
            )
        }

        val selection = selectBestVoiceCandidate(
            candidates = candidates,
            targetLocales = targetLocales,
            honorific = honorific
        )
        if (selection.selectedVoiceName != null) {
            val chosenVoice = voiceByName[selection.selectedVoiceName]
            if (chosenVoice != null) {
                val applied = runCatching { tts.setVoice(chosenVoice) == TextToSpeech.SUCCESS }.getOrDefault(false)
                if (applied) {
                    return selection.matchedExactGender
                }
            }
        }

        // Safe fallback to active language locale
        for (candidate in targetLocales) {
            val avail = runCatching { tts.isLanguageAvailable(candidate) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (avail >= TextToSpeech.LANG_AVAILABLE) {
                val res = runCatching { tts.setLanguage(candidate) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                if (res >= TextToSpeech.LANG_AVAILABLE) return false
            }
        }

        // Final safe fallback to English or system locale
        val fallbackLocales = listOf(Locale.US, Locale.UK, Locale.getDefault())
        val fallbackSelection = selectBestVoiceCandidate(
            candidates = candidates,
            targetLocales = fallbackLocales,
            honorific = honorific
        )
        if (fallbackSelection.selectedVoiceName != null) {
            val chosenFallback = voiceByName[fallbackSelection.selectedVoiceName]
            if (chosenFallback != null) {
                val applied = runCatching { tts.setVoice(chosenFallback) == TextToSpeech.SUCCESS }.getOrDefault(false)
                if (applied) return fallbackSelection.matchedExactGender
            }
        }
        for (fallback in fallbackLocales) {
            val res = runCatching { tts.setLanguage(fallback) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (res >= TextToSpeech.LANG_AVAILABLE) return false
        }
        return false
    }

    private data class AudioFocusOutcome(
        val granted: Boolean,
        val request: AudioFocusRequest?
    )

    private fun requestTransientAudioFocus(
        audioManager: AudioManager?,
        audioAttributes: AudioAttributes,
        legacyStream: Int
    ): AudioFocusOutcome {
        val am = audioManager ?: return AudioFocusOutcome(granted = true, request = null)
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // First try AUDIOFOCUS_GAIN_TRANSIENT so active media apps (YouTube / Facebook)
                // pause cleanly for the voice alarm and resume automatically once finished.
                val transientReq = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(audioAttributes)
                    .setAcceptsDelayedFocusGain(false)
                    .build()
                val primaryRes = am.requestAudioFocus(transientReq)
                if (primaryRes == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                    return@runCatching AudioFocusOutcome(granted = true, request = transientReq)
                }

                // Fallback: request transient ducking so speech still plays over media if pause is denied.
                val duckReq = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(audioAttributes)
                    .build()
                val duckRes = am.requestAudioFocus(duckReq)
                AudioFocusOutcome(
                    granted = duckRes == AudioManager.AUDIOFOCUS_REQUEST_GRANTED,
                    request = if (duckRes == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) duckReq else null
                )
            } else {
                @Suppress("DEPRECATION")
                val res = am.requestAudioFocus(
                    null,
                    legacyStream,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                )
                AudioFocusOutcome(
                    granted = res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED,
                    request = null
                )
            }
        }.getOrDefault(AudioFocusOutcome(granted = true, request = null))
    }

    private fun abandonAudioFocus(audioManager: AudioManager?, req: AudioFocusRequest?) {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && req != null) {
                am.abandonAudioFocusRequest(req)
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(null)
            }
        }
    }
}
