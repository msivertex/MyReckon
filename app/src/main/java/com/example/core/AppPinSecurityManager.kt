package com.example.core

import android.util.Base64
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.local.UserPrefs
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.math.ceil

enum class AppCredentialMode {
    PIN,
    PASSWORD;

    val isNumericPin: Boolean
        get() = this == PIN

    companion object {
        fun fromStorage(raw: String?): AppCredentialMode = when (raw?.uppercase(Locale.ROOT)) {
            "PASSWORD" -> PASSWORD
            "PIN", "PIN_6", "PIN6", "PIN_4", "PIN4" -> PIN
            else -> PIN
        }
    }
}

data class AppSecurityCallbacks(
    val onSetupCredentialWithQuestions: (
        credential: String,
        mode: AppCredentialMode,
        childhoodNickname: String,
        favouritePerson: String,
        favouritePlace: String
    ) -> Unit,
    val onResetCredentialAfterRecovery: (newCredential: String, mode: AppCredentialMode) -> Unit,
    val onRecordAppLockFailedAttempt: () -> Unit,
    val onClearAppLockFailures: () -> Unit,
    val onRecordRecoveryFailedAttempt: () -> Unit,
    val onClearRecoveryFailures: () -> Unit
)

val LocalAppSecurityCallbacks = staticCompositionLocalOf<AppSecurityCallbacks?> { null }

data class SecurityQuestionAnswers(
    val childhoodNickname: String,
    val favouritePerson: String,
    val favouritePlace: String
) {
    val allNonBlank: Boolean
        get() = childhoodNickname.trim().isNotEmpty() &&
            favouritePerson.trim().isNotEmpty() &&
            favouritePlace.trim().isNotEmpty()
}

data class CooldownUpdate(
    val failedAttempts: Int,
    val lockoutUntilMillis: Long,
    val cooldownSecondsApplied: Int
)

/**
 * Local cryptographic security engine for App-Level PIN (min 6 digits, 6+ allowed) / Password
 * (min 6 characters/digits, 6+ allowed) and 3 local recovery security questions.
 *
 * - Never stores PINs, passwords, or security question answers in plain text.
 * - Uses per-secret 128-bit random salt + PBKDF2-HMAC-SHA256 key derivation.
 * - Uses constant-time digest comparison (`MessageDigest.isEqual`) to prevent timing leaks.
 * - Enforces persisted brute-force cooldowns for both unlock and recovery attempts.
 */
object AppPinSecurityManager {

    private const val FORMAT_PREFIX = "pbkdf2_sha256"
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 12_000
    private const val SALT_BYTES = 16
    private const val DERIVED_KEY_BITS = 256

    const val MIN_PIN_LENGTH = 6
    const val MAX_PIN_LENGTH = 16
    const val MIN_PASSWORD_LENGTH = 6
    const val MAX_PASSWORD_LENGTH = 32

    const val APP_LOCK_COOLDOWN_THRESHOLD = 5
    const val RECOVERY_COOLDOWN_THRESHOLD = 3

    private val secureRandom = SecureRandom()

    fun validateCredential(raw: String, mode: AppCredentialMode): Boolean = when (mode) {
        AppCredentialMode.PIN ->
            raw.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && raw.all { it in '0'..'9' }
        AppCredentialMode.PASSWORD ->
            raw.length in MIN_PASSWORD_LENGTH..MAX_PASSWORD_LENGTH && raw.isNotBlank()
    }

    /**
     * Normalizes a security question answer cleanly: trims outer whitespace, collapses internal
     * runs of whitespace to a single space, and lowercases with Locale.ROOT for case-insensitive matching.
     */
    fun normalizeSecurityAnswer(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)

    fun hashSecret(secret: String): String {
        require(secret.isNotEmpty()) { "Secret must not be empty" }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val derived = deriveKey(secret, salt, PBKDF2_ITERATIONS)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = Base64.encodeToString(derived, Base64.NO_WRAP)
        return "$FORMAT_PREFIX:$PBKDF2_ITERATIONS:$saltB64:$hashB64"
    }

    fun verifySecret(candidate: String, storedHash: String): Boolean {
        if (candidate.isEmpty() || storedHash.isBlank()) return false
        val parts = storedHash.split(":")
        if (parts.size != 4 || parts[0] != FORMAT_PREFIX) return false
        val iterations = parts[1].toIntOrNull()?.takeIf { it in 1_000..500_000 } ?: return false
        val salt = runCatching { Base64.decode(parts[2], Base64.NO_WRAP) }.getOrNull() ?: return false
        val expected = runCatching { Base64.decode(parts[3], Base64.NO_WRAP) }.getOrNull() ?: return false
        if (salt.isEmpty() || expected.isEmpty()) return false
        val actual = deriveKey(candidate, salt, iterations)
        return MessageDigest.isEqual(actual, expected)
    }

    fun hashSecurityAnswer(rawAnswer: String): String {
        val normalized = normalizeSecurityAnswer(rawAnswer)
        require(normalized.isNotEmpty()) { "Security question answer must not be blank" }
        return hashSecret(normalized)
    }

    /**
     * Verifies all 3 local security questions cleanly (trimmed, case-insensitive, constant-time).
     * Evaluates all 3 answers without short-circuiting so individual answer correctness is not leaked.
     */
    fun verifySecurityAnswers(
        childhoodNickname: String,
        favouritePerson: String,
        favouritePlace: String,
        nicknameHash: String,
        favPersonHash: String,
        favPlaceHash: String
    ): Boolean {
        if (nicknameHash.isBlank() || favPersonHash.isBlank() || favPlaceHash.isBlank()) {
            return false
        }
        val n1 = normalizeSecurityAnswer(childhoodNickname)
        val n2 = normalizeSecurityAnswer(favouritePerson)
        val n3 = normalizeSecurityAnswer(favouritePlace)
        if (n1.isEmpty() || n2.isEmpty() || n3.isEmpty()) return false

        val ok1 = verifySecret(n1, nicknameHash)
        val ok2 = verifySecret(n2, favPersonHash)
        val ok3 = verifySecret(n3, favPlaceHash)
        return ok1 && ok2 && ok3
    }

    /**
     * Verifies a user-entered PIN or password against UserPrefs.
     * Supports Phase 2 salted hashes AND backwards-compatible legacy 4-digit PINs cleanly.
     */
    fun verifyAppCredential(candidate: String, prefs: UserPrefs): Boolean {
        if (!prefs.appLockEnabled || candidate.isEmpty()) return false
        return when {
            prefs.appLockCredentialHash.isNotBlank() ->
                verifySecret(candidate, prefs.appLockCredentialHash)
            prefs.appLockPin.length >= 4 ->
                MessageDigest.isEqual(
                    candidate.toByteArray(Charsets.UTF_8),
                    prefs.appLockPin.toByteArray(Charsets.UTF_8)
                )
            else -> false
        }
    }

    fun computeAppLockFailureCooldown(
        previousFailures: Int,
        nowMillis: Long
    ): CooldownUpdate {
        val nextFailures = (previousFailures.coerceAtLeast(0)) + 1
        val cooldownSec = when {
            nextFailures < APP_LOCK_COOLDOWN_THRESHOLD -> 0
            nextFailures % APP_LOCK_COOLDOWN_THRESHOLD != 0 && nextFailures < 10 -> 0
            nextFailures < 10 -> 30
            nextFailures < 15 -> 60
            else -> 120
        }
        val lockoutUntil = if (cooldownSec > 0) nowMillis + cooldownSec * 1_000L else 0L
        return CooldownUpdate(
            failedAttempts = nextFailures,
            lockoutUntilMillis = lockoutUntil,
            cooldownSecondsApplied = cooldownSec
        )
    }

    fun computeRecoveryFailureCooldown(
        previousFailures: Int,
        nowMillis: Long
    ): CooldownUpdate {
        val nextFailures = (previousFailures.coerceAtLeast(0)) + 1
        val cooldownSec = when {
            nextFailures < RECOVERY_COOLDOWN_THRESHOLD -> 0
            nextFailures < 6 -> 60
            nextFailures < 9 -> 120
            else -> 300
        }
        val lockoutUntil = if (cooldownSec > 0) nowMillis + cooldownSec * 1_000L else 0L
        return CooldownUpdate(
            failedAttempts = nextFailures,
            lockoutUntilMillis = lockoutUntil,
            cooldownSecondsApplied = cooldownSec
        )
    }

    fun remainingCooldownSeconds(lockoutUntilMillis: Long, nowMillis: Long): Int {
        val diff = lockoutUntilMillis - nowMillis
        if (diff <= 0L) return 0
        return ceil(diff / 1_000.0).toInt().coerceAtLeast(1)
    }

    private fun deriveKey(secret: String, salt: ByteArray, iterations: Int): ByteArray {
        val chars = secret.toCharArray()
        return try {
            val spec = PBEKeySpec(chars, salt, iterations, DERIVED_KEY_BITS)
            try {
                SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        } catch (_: Exception) {
            // Safe salted iterated SHA-256 fallback if PBKDF2WithHmacSHA256 is unavailable on an edge JVM
            val digest = MessageDigest.getInstance("SHA-256")
            var block = digest.digest(salt + secret.toByteArray(Charsets.UTF_8))
            repeat(2_000) {
                digest.reset()
                digest.update(salt)
                block = digest.digest(block)
            }
            block
        } finally {
            chars.fill('\u0000')
        }
    }
}
