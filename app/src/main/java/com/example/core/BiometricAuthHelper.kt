package com.example.core

import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.localization.AppLanguage

enum class BiometricAvailability {
    AVAILABLE,
    NONE_ENROLLED,
    UNAVAILABLE
}

enum class BiometricAuthFailureReason {
    CANCELED,
    LOCKOUT,
    LOCKOUT_PERMANENT,
    NO_BIOMETRICS,
    HARDWARE_UNAVAILABLE,
    GENERIC
}

data class BiometricCapabilityInfo(
    val availability: BiometricAvailability,
    val canUseDeviceCredential: Boolean,
    val hasFingerprint: Boolean,
    val hasFace: Boolean
) {
    /** True when the OS can verify via biometrics, device PIN/password/pattern, or both. */
    val canAuthenticate: Boolean
        get() = availability == BiometricAvailability.AVAILABLE || canUseDeviceCredential

    /** True when biometrics are not active/available, but native device PIN/passcode/pattern is active. */
    val isDeviceCredentialOnly: Boolean
        get() = availability != BiometricAvailability.AVAILABLE && canUseDeviceCredential
}

data class AdaptiveSecurityLabels(
    val biometricToggleSubtitle: String,
    val unlockPromptSubtitle: String,
    val deviceReadinessBadge: String,
    val noDeviceLockHint: String
)

object BiometricAuthHelper {

    fun checkBiometricAvailability(context: Context): BiometricAvailability {
        val manager = BiometricManager.from(context)
        val result = runCatching {
            manager.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
            )
        }.getOrDefault(BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE)
        return when (result) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NONE_ENROLLED
            else -> BiometricAvailability.UNAVAILABLE
        }
    }

    /**
     * Checks whether the device has a secure OS screen lock (PIN, password, or pattern) configured.
     * Ensures reliable fallback detection across phones, tablets, foldables, and ChromeOS/desktop runtimes.
     */
    fun hasDeviceScreenLock(context: Context): Boolean {
        val km = runCatching {
            context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        }.getOrNull()
        return runCatching { km?.isDeviceSecure == true }.getOrDefault(false)
    }

    fun canUseDeviceCredentialOrBiometric(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        val authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }
        val biometricOrCredentialReady = runCatching {
            manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
        }.getOrDefault(false)
        return biometricOrCredentialReady || hasDeviceScreenLock(context)
    }

    fun inspectCapabilities(context: Context): BiometricCapabilityInfo {
        val pm = context.packageManager
        val hasFingerprint = runCatching {
            pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        }.getOrDefault(false)
        val hasFace = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { pm.hasSystemFeature(PackageManager.FEATURE_FACE) }.getOrDefault(false)
        } else {
            false
        }
        return BiometricCapabilityInfo(
            availability = checkBiometricAvailability(context),
            canUseDeviceCredential = canUseDeviceCredentialOrBiometric(context),
            hasFingerprint = hasFingerprint,
            hasFace = hasFace
        )
    }

    /**
     * Resolves the optimal native OS authenticator bitmask:
     * - When [allowDeviceCredentialFallback] is enabled and device credentials are supported,
     *   combines Biometrics + DEVICE_CREDENTIAL so the OS prompts the biometric sensor first
     *   and automatically offers native Device PIN / Password / Pattern fallback if biometrics
     *   fail (wet hands, mask, low light, lockout) or are absent (desktop/tablet).
     * - Returns 0 when neither biometrics nor OS device lock is configured.
     */
    internal fun resolveAllowedAuthenticators(
        sdkInt: Int,
        allowDeviceCredentialFallback: Boolean,
        availability: BiometricAvailability,
        canUseDeviceCred: Boolean
    ): Int {
        val biometricPlusCredential = if (sdkInt >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }
        val biometricOnly = if (sdkInt >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        }

        return when {
            allowDeviceCredentialFallback && canUseDeviceCred -> biometricPlusCredential
            availability == BiometricAvailability.AVAILABLE -> biometricOnly
            canUseDeviceCred -> biometricPlusCredential
            else -> 0
        }
    }

    internal fun usesDeviceCredential(authenticators: Int): Boolean =
        (authenticators and BiometricManager.Authenticators.DEVICE_CREDENTIAL) != 0

    fun createEnrollIntent(context: Context? = null): Intent {
        val enrollIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(
                    Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
        if (context != null) {
            val resolvable = runCatching {
                enrollIntent.resolveActivity(context.packageManager) != null
            }.getOrDefault(false)
            if (!resolvable) {
                return Intent(Settings.ACTION_SECURITY_SETTINGS)
            }
        }
        return enrollIntent
    }

    fun authenticate(
        context: Context,
        title: String,
        subtitle: String,
        negativeButtonText: String,
        allowDeviceCredentialFallback: Boolean = true,
        onSucceeded: () -> Unit,
        onError: (String) -> Unit,
        onFailureReason: ((BiometricAuthFailureReason, String) -> Unit)? = null
    ) {
        val activity = context.findFragmentActivity()
        if (activity == null) {
            val msg = "Device security prompt host unavailable."
            onFailureReason?.invoke(BiometricAuthFailureReason.HARDWARE_UNAVAILABLE, msg)
            onError(msg)
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val biometricPrompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSucceeded()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    val message = errString.toString()
                    val reason = mapErrorCode(errorCode)
                    if (reason == BiometricAuthFailureReason.CANCELED) {
                        onFailureReason?.invoke(reason, message)
                        return
                    }
                    onFailureReason?.invoke(reason, message)
                    if (message.isNotBlank()) {
                        onError(message)
                    }
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    // Native OS prompt stays open so the user can retry or switch to device PIN/password/pattern.
                }
            }
        )

        val availability = checkBiometricAvailability(activity)
        val canUseDeviceCred = canUseDeviceCredentialOrBiometric(activity)
        val allowedAuthenticators = resolveAllowedAuthenticators(
            sdkInt = Build.VERSION.SDK_INT,
            allowDeviceCredentialFallback = allowDeviceCredentialFallback,
            availability = availability,
            canUseDeviceCred = canUseDeviceCred
        )

        if (allowedAuthenticators == 0) {
            val reason = if (availability == BiometricAvailability.NONE_ENROLLED) {
                BiometricAuthFailureReason.NO_BIOMETRICS
            } else {
                BiometricAuthFailureReason.HARDWARE_UNAVAILABLE
            }
            val msg = "Biometrics or device screen lock not configured."
            onFailureReason?.invoke(reason, msg)
            onError(msg)
            return
        }

        val promptBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setConfirmationRequired(false)
            .setAllowedAuthenticators(allowedAuthenticators)

        // AndroidX forbids setting negativeButtonText when DEVICE_CREDENTIAL is included.
        if (!usesDeviceCredential(allowedAuthenticators)) {
            promptBuilder.setNegativeButtonText(negativeButtonText)
        }

        try {
            biometricPrompt.authenticate(promptBuilder.build())
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Device security verification failed."
            onFailureReason?.invoke(BiometricAuthFailureReason.GENERIC, msg)
            onError(msg)
        }
    }

    internal fun mapErrorCode(errorCode: Int): BiometricAuthFailureReason = when (errorCode) {
        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
        BiometricPrompt.ERROR_USER_CANCELED,
        BiometricPrompt.ERROR_CANCELED -> BiometricAuthFailureReason.CANCELED
        BiometricPrompt.ERROR_LOCKOUT -> BiometricAuthFailureReason.LOCKOUT
        BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> BiometricAuthFailureReason.LOCKOUT_PERMANENT
        BiometricPrompt.ERROR_NO_BIOMETRICS,
        BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL -> BiometricAuthFailureReason.NO_BIOMETRICS
        BiometricPrompt.ERROR_HW_NOT_PRESENT,
        BiometricPrompt.ERROR_HW_UNAVAILABLE -> BiometricAuthFailureReason.HARDWARE_UNAVAILABLE
        else -> BiometricAuthFailureReason.GENERIC
    }

    fun resolveAdaptiveSecurityLabels(
        runtimeEnv: RuntimeEnvironmentInfo,
        capability: BiometricCapabilityInfo,
        language: AppLanguage
    ): AdaptiveSecurityLabels {
        val isBn = language.isBangla
        return when {
            runtimeEnv.os == RuntimeOs.ANDROID_TV || runtimeEnv.formFactor == DeviceFormFactor.TV ->
                AdaptiveSecurityLabels(
                    biometricToggleSubtitle = if (isBn) {
                        "টিভি ডিভাইসে রিমোট-বান্ধব অ্যাপ পিন বা পাসওয়ার্ড দিয়ে ভল্ট সুরক্ষিত রাখুন"
                    } else {
                        "Protect your vault on TV with a remote-friendly App PIN or Password"
                    },
                    unlockPromptSubtitle = if (isBn) {
                        "টিভি স্ক্রিনে আনলক করতে ডিভাইস পিন বা অ্যাপ পাসওয়ার্ড ব্যবহার করুন"
                    } else {
                        "Use Device Lock or App PIN / Password to unlock on TV"
                    },
                    deviceReadinessBadge = if (isBn) {
                        "টিভি ভল্ট সুরক্ষা প্রস্তুত"
                    } else {
                        "TV Vault Security Ready"
                    },
                    noDeviceLockHint = if (isBn) {
                        "টিভি ডিভাইসে বায়োমেট্রিক না থাকায় অ্যাপ পিন বা পাসওয়ার্ড সেট করুন।"
                    } else {
                        "Biometrics are unavailable on TV. Set an App PIN or Password to unlock."
                    }
                )

            runtimeEnv.os == RuntimeOs.IOS || runtimeEnv.os == RuntimeOs.IPADOS ->
                AdaptiveSecurityLabels(
                    biometricToggleSubtitle = if (isBn) {
                        "Face ID, Touch ID বা ডিভাইস পাসকোড দিয়ে দ্রুত আনলক"
                    } else {
                        "Unlock quickly with Face ID, Touch ID, or device passcode"
                    },
                    unlockPromptSubtitle = if (isBn) {
                        "Face ID, Touch ID বা ডিভাইস পাসকোড দিয়ে আনলক করুন"
                    } else {
                        "Unlock with Face ID, Touch ID, or device passcode"
                    },
                    deviceReadinessBadge = if (isBn) {
                        "Face ID / Touch ID প্রস্তুত"
                    } else {
                        "Face ID / Touch ID Ready"
                    },
                    noDeviceLockHint = if (isBn) {
                        "ডিভাইস পাসকোড পাওয়া যায়নি। অ্যাপ পিন বা পাসওয়ার্ড সেট করুন।"
                    } else {
                        "No device passcode detected. Set an App PIN or Password to continue."
                    }
                )

            runtimeEnv.os == RuntimeOs.MACOS ->
                AdaptiveSecurityLabels(
                    biometricToggleSubtitle = if (isBn) {
                        "Touch ID বা Mac পাসওয়ার্ড দিয়ে অ্যাপ সুরক্ষিত রাখুন"
                    } else {
                        "Unlock securely with Touch ID or Mac system password"
                    },
                    unlockPromptSubtitle = if (isBn) {
                        "Touch ID বা Mac পাসওয়ার্ড দিয়ে আনলক করুন"
                    } else {
                        "Authenticate with Touch ID or your Mac password"
                    },
                    deviceReadinessBadge = if (isBn) {
                        "Touch ID / Mac লক প্রস্তুত"
                    } else {
                        "Touch ID / Mac Lock Ready"
                    },
                    noDeviceLockHint = if (isBn) {
                        "ব্রাউজার সেশনে অ্যাপ পিন বা পাসওয়ার্ড দিয়ে ভল্ট সুরক্ষিত রাখুন।"
                    } else {
                        "Set an App PIN or Password to protect your vault in this Mac session."
                    }
                )

            runtimeEnv.os == RuntimeOs.WINDOWS ->
                AdaptiveSecurityLabels(
                    biometricToggleSubtitle = if (isBn) {
                        "Windows Hello বা সিস্টেম পিন দিয়ে দ্রুত আনলক"
                    } else {
                        "Unlock with Windows Hello or system PIN"
                    },
                    unlockPromptSubtitle = if (isBn) {
                        "Windows Hello বা সিস্টেম পিন দিয়ে আনলক করুন"
                    } else {
                        "Authenticate with Windows Hello or your system PIN"
                    },
                    deviceReadinessBadge = if (isBn) {
                        "Windows Hello / পিন প্রস্তুত"
                    } else {
                        "Windows Hello / PIN Ready"
                    },
                    noDeviceLockHint = if (isBn) {
                        "ডেস্কটপ সেশনে সুরক্ষার জন্য অ্যাপ পিন বা পাসওয়ার্ড সেট করুন।"
                    } else {
                        "Set an App PIN or Password to secure this desktop session."
                    }
                )

            runtimeEnv.os == RuntimeOs.CHROME_OS || runtimeEnv.isDesktopMode ->
                AdaptiveSecurityLabels(
                    biometricToggleSubtitle = if (isBn) {
                        "ডেস্কটপ পিন, পাসওয়ার্ড বা বায়োমেট্রিক দিয়ে দ্রুত আনলক"
                    } else {
                        "Unlock with desktop PIN, password, or biometrics"
                    },
                    unlockPromptSubtitle = if (isBn) {
                        "ডেস্কটপ ডিভাইস লক বা অ্যাপ পিন দিয়ে আনলক করুন"
                    } else {
                        "Verify with desktop device lock or App PIN"
                    },
                    deviceReadinessBadge = if (capability.availability == BiometricAvailability.AVAILABLE) {
                        if (isBn) "ডেস্কটপ বায়োমেট্রিক ও পিন প্রস্তুত" else "Desktop Biometric & PIN Ready"
                    } else if (capability.canUseDeviceCredential) {
                        if (isBn) "ডেস্কটপ ডিভাইস লক প্রস্তুত" else "Desktop Device Lock Ready"
                    } else {
                        if (isBn) "অ্যাপ পিন / পাসওয়ার্ড ফলব্যাক" else "App PIN / Password Fallback"
                    },
                    noDeviceLockHint = if (isBn) {
                        "এই ডেস্কটপ ডিভাইসে স্ক্রিন লক নেই। অ্যাপ পিন বা পাসওয়ার্ড সেট করুন।"
                    } else {
                        "No screen lock is set on this desktop. Set an App PIN or Password to unlock."
                    }
                )

            else -> {
                val deviceKind = runtimeEnv.formFactorLabel(language)
                val badge = when {
                    capability.availability == BiometricAvailability.AVAILABLE && capability.hasFingerprint && capability.hasFace ->
                        if (isBn) "ফিঙ্গারপ্রিন্ট ও ফেস আনলক প্রস্তুত ($deviceKind)" else "Fingerprint & Face Ready ($deviceKind)"
                    capability.availability == BiometricAvailability.AVAILABLE && capability.hasFace ->
                        if (isBn) "ফেস আনলক প্রস্তুত ($deviceKind)" else "Face Unlock Ready ($deviceKind)"
                    capability.availability == BiometricAvailability.AVAILABLE ->
                        if (isBn) "ফিঙ্গারপ্রিন্ট প্রস্তুত ($deviceKind)" else "Fingerprint Ready ($deviceKind)"
                    capability.canUseDeviceCredential ->
                        if (isBn) "ডিভাইস পিন / পাসওয়ার্ড প্রস্তুত ($deviceKind)" else "Device PIN / Password Ready ($deviceKind)"
                    else ->
                        if (isBn) "অ্যাপ পিন / পাসওয়ার্ড প্রস্তুত" else "App PIN / Password Ready"
                }
                AdaptiveSecurityLabels(
                    biometricToggleSubtitle = if (isBn) {
                        "এই $deviceKind-এ ফিঙ্গারপ্রিন্ট, ফেস বা ডিভাইস পিন দিয়ে আনলক"
                    } else {
                        "Unlock on this $deviceKind with Fingerprint, Face, or Device PIN"
                    },
                    unlockPromptSubtitle = if (isBn) {
                        "ফিঙ্গারপ্রিন্ট, ফেস আইডি বা ডিভাইস পিন দিয়ে আনলক করুন"
                    } else {
                        "Verify with Fingerprint, Face, or Device PIN"
                    },
                    deviceReadinessBadge = badge,
                    noDeviceLockHint = if (isBn) {
                        "এই ডিভাইসে কোনো ডিভাইস লক নেই। অ্যাপ খুলতে একটি অ্যাপ পিন বা পাসওয়ার্ড সেট করুন।"
                    } else {
                        "No device lock is set on this device. Set an App PIN or Password to unlock the app."
                    }
                )
            }
        }
    }

    private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
        is FragmentActivity -> this
        is ContextWrapper -> baseContext.findFragmentActivity()
        else -> null
    }
}
