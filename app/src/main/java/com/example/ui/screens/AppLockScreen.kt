package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.core.AppCredentialMode
import com.example.core.AppPinSecurityManager
import com.example.core.BiometricAuthFailureReason
import com.example.core.BiometricAuthHelper
import com.example.core.BiometricAvailability
import com.example.core.BiometricCapabilityInfo
import com.example.core.DeviceHapticEngine
import com.example.core.HapticStyle
import com.example.core.LocalAppHaptics
import com.example.core.LocalAppSecurityCallbacks
import com.example.core.LocalRuntimeEnvironment
import com.example.core.NoOpAppHapticController
import com.example.data.local.UserPrefs
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.StringsProvider
import com.example.ui.components.CrystalCard
import com.example.ui.components.CrystalMeshBackground
import com.example.ui.theme.HindSiliguriFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCrystalColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class BiometricPromptRequest(
    val title: String,
    val subtitle: String,
    val negativeButtonText: String,
    val allowDeviceCredentialFallback: Boolean,
    val onSucceeded: () -> Unit,
    val onFailure: (BiometricAuthFailureReason, String) -> Unit
)

@Composable
fun AppLockScreen(
    expectedPin: String,
    biometricEnabled: Boolean,
    hapticEnabled: Boolean,
    strings: AppStrings,
    onUnlocked: () -> Unit,
    capabilityOverride: BiometricCapabilityInfo? = null,
    biometricAuthenticatorOverride: ((BiometricPromptRequest) -> Unit)? = null,
    prefs: UserPrefs? = null,
    onRecordFailedAttempt: (() -> Unit)? = null,
    onClearFailedAttempts: (() -> Unit)? = null,
    onRecordRecoveryFailedAttempt: (() -> Unit)? = null,
    onClearRecoveryFailedAttempts: (() -> Unit)? = null,
    onResetCredentialAfterRecovery: ((String, AppCredentialMode) -> Unit)? = null,
    onSetupAppCredentialWithQuestions: ((String, AppCredentialMode, String, String, String) -> Unit)? = null
) {
    val crystal = LocalCrystalColors.current
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val appHaptics = LocalAppHaptics.current
    val securityCallbacks = LocalAppSecurityCallbacks.current
    val scope = rememberCoroutineScope()
    val bioStrings = strings.biometricSecurity

    val fallbackLanguage = if (strings == StringsProvider.bangla) AppLanguage.BN else AppLanguage.EN
    val effectivePrefs = remember(prefs, expectedPin, biometricEnabled, fallbackLanguage) {
        prefs ?: UserPrefs(
            language = fallbackLanguage,
            appLockEnabled = expectedPin.length >= 4,
            appLockPin = expectedPin,
            appLockCredentialMode = AppCredentialMode.PIN.name,
            biometricUnlockEnabled = biometricEnabled
        )
    }
    val language = effectivePrefs.language
    val isBn = language.isBangla
    val credentialMode = effectivePrefs.credentialModeEnum
    val isLegacyFourDigitPin = effectivePrefs.isLegacyFourDigitPin
    val maxPinLength = if (isLegacyFourDigitPin) 4 else AppPinSecurityManager.MAX_PIN_LENGTH

    fun triggerLockHaptic(style: HapticStyle) {
        if (!hapticEnabled) return
        if (appHaptics !== NoOpAppHapticController) {
            appHaptics.trigger(style)
        } else {
            DeviceHapticEngine.vibrate(
                context = context,
                view = view,
                composeHaptic = haptic,
                style = style,
                enabled = true
            )
        }
    }

    val runtimeEnv = LocalRuntimeEnvironment.current
    val capability = remember(context, capabilityOverride) {
        capabilityOverride ?: BiometricAuthHelper.inspectCapabilities(context)
    }
    val adaptiveSecurity = remember(runtimeEnv, capability, language) {
        BiometricAuthHelper.resolveAdaptiveSecurityLabels(runtimeEnv, capability, language)
    }
    val hasValidPin = effectivePrefs.hasAppCredentialConfigured || expectedPin.length >= 4
    // Always prioritize active native device security (Face / Fingerprint / Device PIN / Passcode / Password) first.
    val canRunBiometrics = capability.canAuthenticate

    var showPinPad by remember(hasValidPin, canRunBiometrics) {
        mutableStateOf(hasValidPin && !canRunBiometrics)
    }
    var forceAppPinSetupFallback by remember { mutableStateOf(false) }
    var enteredPin by remember { mutableStateOf("") }
    var enteredPassword by remember { mutableStateOf("") }
    var showPasswordPlain by remember { mutableStateOf(false) }
    var showPinError by remember { mutableStateOf(false) }
    var biometricNotice by remember { mutableStateOf<String?>(null) }
    var showForgotRecoveryDialog by remember { mutableStateOf(false) }
    var showSetupPinDialog by remember { mutableStateOf(false) }

    var localFailedAttempts by remember(effectivePrefs.appLockFailedAttempts) {
        mutableIntStateOf(effectivePrefs.appLockFailedAttempts)
    }
    var localLockoutUntilMillis by remember(effectivePrefs.appLockLockoutUntilMillis) {
        mutableLongStateOf(effectivePrefs.appLockLockoutUntilMillis)
    }
    var remainingCooldownSec by remember {
        mutableIntStateOf(
            AppPinSecurityManager.remainingCooldownSeconds(
                effectivePrefs.appLockLockoutUntilMillis,
                System.currentTimeMillis()
            )
        )
    }
    LaunchedEffect(localLockoutUntilMillis) {
        while (true) {
            val rem = AppPinSecurityManager.remainingCooldownSeconds(
                localLockoutUntilMillis,
                System.currentTimeMillis()
            )
            remainingCooldownSec = rem
            if (rem <= 0) break
            delay(500L)
        }
    }
    val isCooldownActive = remainingCooldownSec > 0

    val shakeOffset = remember { Animatable(0f) }

    fun localizedBiometricMessage(reason: BiometricAuthFailureReason, raw: String): String = when (reason) {
        BiometricAuthFailureReason.LOCKOUT -> bioStrings.lockoutErrorMsg
        BiometricAuthFailureReason.LOCKOUT_PERMANENT -> bioStrings.permanentLockoutErrorMsg
        BiometricAuthFailureReason.NO_BIOMETRICS -> bioStrings.notEnrolledErrorMsg
        BiometricAuthFailureReason.HARDWARE_UNAVAILABLE -> bioStrings.hardwareUnavailableErrorMsg
        BiometricAuthFailureReason.CANCELED -> ""
        BiometricAuthFailureReason.GENERIC -> raw.ifBlank { bioStrings.hardwareUnavailableErrorMsg }
    }

    fun triggerBiometricPrompt() {
        biometricNotice = null
        showPinError = false
        // Always enable native OS Device PIN / Password / Pattern fallback when available so
        // biometric failure (wet hands, mask, low light, or desktop/PIN-only devices) never locks users out.
        val allowDeviceCredential = capability.canUseDeviceCredential
        val request = BiometricPromptRequest(
            title = strings.unlockVaultTitle,
            subtitle = bioStrings.biometricOnlySubtitle,
            negativeButtonText = strings.usePinFallback,
            allowDeviceCredentialFallback = allowDeviceCredential,
            onSucceeded = {
                triggerLockHaptic(HapticStyle.CONFIRM)
                onUnlocked()
            },
            onFailure = { reason, raw ->
                if (reason == BiometricAuthFailureReason.CANCELED) {
                    if (hasValidPin) {
                        showPinPad = true
                    }
                } else {
                    biometricNotice = localizedBiometricMessage(reason, raw)
                    if (hasValidPin) {
                        showPinPad = true
                    } else {
                        forceAppPinSetupFallback = true
                    }
                }
            }
        )

        if (biometricAuthenticatorOverride != null) {
            biometricAuthenticatorOverride(request)
        } else {
            BiometricAuthHelper.authenticate(
                context = context,
                title = request.title,
                subtitle = request.subtitle,
                negativeButtonText = request.negativeButtonText,
                allowDeviceCredentialFallback = request.allowDeviceCredentialFallback,
                onSucceeded = request.onSucceeded,
                onError = { /* handled via onFailureReason */ },
                onFailureReason = request.onFailure
            )
        }
    }

    // Automatically launch Android BiometricPrompt when vault lock appears
    LaunchedEffect(canRunBiometrics) {
        if (canRunBiometrics) {
            triggerBiometricPrompt()
        }
    }

    fun verifySubmittedCredential(candidate: String) {
        if (!hasValidPin || isCooldownActive || candidate.isEmpty()) return
        val matched = AppPinSecurityManager.verifyAppCredential(candidate, effectivePrefs)
        if (matched) {
            triggerLockHaptic(HapticStyle.CONFIRM)
            localFailedAttempts = 0
            localLockoutUntilMillis = 0L
            (onClearFailedAttempts ?: securityCallbacks?.onClearAppLockFailures)?.invoke()
            onUnlocked()
        } else {
            triggerLockHaptic(HapticStyle.WARNING)
            showPinError = true
            enteredPin = ""
            enteredPassword = ""
            val now = System.currentTimeMillis()
            val update = AppPinSecurityManager.computeAppLockFailureCooldown(localFailedAttempts, now)
            localFailedAttempts = update.failedAttempts
            if (update.lockoutUntilMillis > 0L) {
                localLockoutUntilMillis = update.lockoutUntilMillis
                remainingCooldownSec = update.cooldownSecondsApplied
            }
            (onRecordFailedAttempt ?: securityCallbacks?.onRecordAppLockFailedAttempt)?.invoke()
            scope.launch {
                for (x in listOf(-18f, 18f, -12f, 12f, -6f, 0f)) {
                    shakeOffset.animateTo(x, animationSpec = tween(45))
                }
            }
        }
    }

    fun onDigit(digit: String) {
        if (!hasValidPin || isCooldownActive) return
        showPinError = false
        biometricNotice = null
        triggerLockHaptic(HapticStyle.LIGHT_TAP)
        if (enteredPin.length < maxPinLength) {
            val next = enteredPin + digit
            enteredPin = next
            if (isLegacyFourDigitPin && next.length == 4) {
                verifySubmittedCredential(next)
            }
        }
    }

    val hardwareBadgeText = when {
        capability.availability == BiometricAvailability.AVAILABLE && capability.hasFingerprint && capability.hasFace ->
            bioStrings.fingerprintAndFaceReady
        capability.availability == BiometricAvailability.AVAILABLE && capability.hasFace ->
            bioStrings.faceReady
        capability.availability == BiometricAvailability.AVAILABLE ->
            bioStrings.fingerprintReady
        capability.canUseDeviceCredential ->
            if (runtimeEnv.isCompactPhone && runtimeEnv.os == com.example.core.RuntimeOs.ANDROID) {
                bioStrings.deviceLockFallbackReady
            } else {
                adaptiveSecurity.deviceReadinessBadge
            }
        capability.availability == BiometricAvailability.NONE_ENROLLED ->
            bioStrings.notEnrolledErrorMsg
        else ->
            bioStrings.hardwareUnavailableErrorMsg
    }

    val isPinModeActive = showPinPad && hasValidPin
    val scrollState = rememberScrollState()

    CrystalMeshBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(scrollState)
                .padding(horizontal = runtimeEnv.layoutSpec.horizontalPaddingDp.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CrystalCard(
                modifier = Modifier
                    .widthIn(max = runtimeEnv.layoutSpec.modalMaxWidthDp.dp)
                    .testTag("app_lock_card"),
                elevated = true
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (isPinModeActive) 10.dp else 14.dp)
                ) {
                    // Pulsing Biometric / Vault Emblem
                    val pulseTransition = rememberInfiniteTransition(label = "vaultPulse")
                    val pulseScale by pulseTransition.animateFloat(
                        initialValue = 1f,
                        targetValue = 1.07f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1400, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "pulseScale"
                    )

                    Box(
                        modifier = Modifier
                            .size(if (isPinModeActive) 56.dp else 76.dp)
                            .scale(if (!isPinModeActive && canRunBiometrics) pulseScale else 1f)
                            .clip(CircleShape)
                            .background(
                                MaterialTheme.colorScheme.primary.copy(
                                    alpha = if (crystal.isDark) 0.22f else 0.14f
                                )
                            )
                            .border(
                                width = 1.2.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (!isPinModeActive && canRunBiometrics) {
                                Icons.Filled.Fingerprint
                            } else {
                                Icons.Filled.Lock
                            },
                            contentDescription = strings.unlockVaultTitle,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(if (isPinModeActive) 28.dp else 36.dp)
                        )
                    }

                    Text(
                        text = strings.unlockVaultTitle,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = HindSiliguriFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = when {
                            isPinModeActive && credentialMode == AppCredentialMode.PASSWORD ->
                                if (isBn) "আনলক করতে অ্যাপ পাসওয়ার্ড দিন" else "Enter your App Password to unlock"
                            isPinModeActive && !isLegacyFourDigitPin ->
                                if (isBn) "আনলক করতে আপনার অ্যাপ পিন দিন (সর্বনিম্ন ৬ ডিজিট)" else "Enter your App PIN to unlock (min 6 digits)"
                            isPinModeActive ->
                                strings.enterPinToUnlock
                            canRunBiometrics ->
                                if (runtimeEnv.isCompactPhone) bioStrings.biometricOnlySubtitle else adaptiveSecurity.unlockPromptSubtitle
                            else ->
                                adaptiveSecurity.noDeviceLockHint
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = HindSiliguriFamily
                        ),
                        color = crystal.mutedText,
                        textAlign = TextAlign.Center
                    )

                    // Hardware Readiness Pill
                    if (biometricEnabled || canRunBiometrics) {
                        Surface(
                            shape = CircleShape,
                            color = if (capability.canAuthenticate) {
                                crystal.assetGreen.copy(alpha = if (crystal.isDark) 0.18f else 0.11f)
                            } else {
                                crystal.warningAmberBg
                            },
                            border = BorderStroke(
                                0.8.dp,
                                if (capability.canAuthenticate) {
                                    crystal.assetGreen.copy(alpha = 0.36f)
                                } else {
                                    crystal.warningAmber.copy(alpha = 0.4f)
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    tint = if (capability.canAuthenticate) crystal.assetGreen else crystal.warningAmber,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = hardwareBadgeText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = HindSiliguriFamily
                                    ),
                                    color = if (capability.canAuthenticate) crystal.assetGreen else crystal.warningAmber
                                )
                            }
                        }
                    }

                    if (!biometricNotice.isNullOrBlank()) {
                        Surface(
                            color = crystal.warningAmberBg,
                            border = BorderStroke(0.8.dp, crystal.warningAmber.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("biometric_error_notice")
                        ) {
                            Text(
                                text = biometricNotice!!,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = HindSiliguriFamily
                                ),
                                color = crystal.warningAmber,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = showPinPad && hasValidPin,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "lockModeTransition"
                    ) { isPinMode ->
                        if (isPinMode) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (isCooldownActive) {
                                    Surface(
                                        color = crystal.liabilityRedBg,
                                        border = BorderStroke(1.dp, crystal.liabilityRed.copy(alpha = 0.45f)),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("app_lock_cooldown_banner")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Timer,
                                                contentDescription = null,
                                                tint = crystal.liabilityRed,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = if (isBn) {
                                                    "অনেকবার ভুল চেষ্টা হয়েছে। অনুগ্রহ করে ${remainingCooldownSec} সেকেন্ড অপেক্ষা করুন।"
                                                } else {
                                                    "Too many failed attempts. Try again in ${remainingCooldownSec}s."
                                                },
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFamily = HindSiliguriFamily
                                                ),
                                                color = crystal.liabilityRed
                                            )
                                        }
                                    }
                                }

                                if (credentialMode == AppCredentialMode.PASSWORD) {
                                    // App Password Verification Field
                                    OutlinedTextField(
                                        value = enteredPassword,
                                        onValueChange = {
                                            enteredPassword = it.take(AppPinSecurityManager.MAX_PASSWORD_LENGTH)
                                            showPinError = false
                                        },
                                        enabled = !isCooldownActive,
                                        label = {
                                            Text(if (isBn) "অ্যাপ পাসওয়ার্ড দিন" else "Enter App Password")
                                        },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        visualTransformation = if (showPasswordPlain) {
                                            VisualTransformation.None
                                        } else {
                                            PasswordVisualTransformation()
                                        },
                                        trailingIcon = {
                                            IconButton(onClick = { showPasswordPlain = !showPasswordPlain }) {
                                                Icon(
                                                    imageVector = if (showPasswordPlain) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                    contentDescription = if (showPasswordPlain) {
                                                        if (isBn) "লুকান" else "Hide"
                                                    } else {
                                                        if (isBn) "দেখুন" else "Show"
                                                    }
                                                )
                                            }
                                        },
                                        isError = showPinError,
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                                            .testTag("lock_password_input")
                                    )

                                    if (showPinError && !isCooldownActive) {
                                        Text(
                                            text = if (isBn) "পাসওয়ার্ড সঠিক নয়। আবার চেষ্টা করুন।" else "Incorrect password. Please try again.",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = HindSiliguriFamily),
                                            color = crystal.liabilityRed,
                                            modifier = Modifier.testTag("pin_error_text")
                                        )
                                    }

                                    Button(
                                        onClick = { verifySubmittedCredential(enteredPassword) },
                                        enabled = !isCooldownActive && enteredPassword.isNotEmpty(),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 50.dp)
                                            .testTag("lock_password_submit_button")
                                    ) {
                                        Text(
                                            text = if (isBn) "আনলক করুন" else "Unlock",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = HindSiliguriFamily
                                            )
                                        )
                                    }
                                } else {
                                    // Dynamic 6+ digit PIN Dots (or legacy 4-digit) with subtle error shake
                                    val dotCount = if (isLegacyFourDigitPin) {
                                        4
                                    } else {
                                        maxOf(AppPinSecurityManager.MIN_PIN_LENGTH, enteredPin.length)
                                    }
                                    val dotSize = when {
                                        dotCount >= 12 -> 10.dp
                                        dotCount >= 9 -> 12.dp
                                        dotCount >= 6 -> 14.dp
                                        else -> 16.dp
                                    }
                                    val dotSpacing = when {
                                        dotCount >= 12 -> 6.dp
                                        dotCount >= 9 -> 8.dp
                                        dotCount >= 6 -> 10.dp
                                        else -> 14.dp
                                    }
                                    Row(
                                        modifier = Modifier
                                            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                                            .testTag("app_lock_pin_dots"),
                                        horizontalArrangement = Arrangement.spacedBy(dotSpacing)
                                    ) {
                                        repeat(dotCount) { idx ->
                                            val filled = idx < enteredPin.length
                                            Box(
                                                modifier = Modifier
                                                    .size(dotSize)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            showPinError -> crystal.liabilityRed
                                                            filled -> MaterialTheme.colorScheme.primary
                                                            else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                                        }
                                                    )
                                                    .border(1.dp, crystal.glassBorder, CircleShape)
                                            )
                                        }
                                    }

                                    if (showPinError && !isCooldownActive) {
                                        Text(
                                            text = strings.incorrectPinError,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = HindSiliguriFamily
                                            ),
                                            color = crystal.liabilityRed,
                                            modifier = Modifier.testTag("pin_error_text")
                                        )
                                    }

                                    val padRows = listOf(
                                        listOf("1", "2", "3"),
                                        listOf("4", "5", "6"),
                                        listOf("7", "8", "9"),
                                        listOf("", "0", "⌫")
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        padRows.forEach { row ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                row.forEach { key ->
                                                    if (key.isEmpty()) {
                                                        Spacer(modifier = Modifier.weight(1f))
                                                    } else {
                                                        Box(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .height(52.dp)
                                                                .clip(RoundedCornerShape(14.dp))
                                                                .background(
                                                                    if (crystal.isDark) MaterialTheme.colorScheme.surfaceVariant
                                                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                                                )
                                                                .border(1.dp, crystal.glassBorder, RoundedCornerShape(14.dp))
                                                                .clickable(enabled = !isCooldownActive) {
                                                                    if (key == "⌫") {
                                                                        triggerLockHaptic(HapticStyle.LIGHT_TAP)
                                                                        if (enteredPin.isNotEmpty()) {
                                                                            enteredPin = enteredPin.dropLast(1)
                                                                        }
                                                                    } else {
                                                                        onDigit(key)
                                                                    }
                                                                }
                                                                .testTag("lock_key_$key"),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            if (key == "⌫") {
                                                                Icon(
                                                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                                    contentDescription = if (isBn) "মুছুন" else "Delete",
                                                                    tint = MaterialTheme.colorScheme.onSurface
                                                                )
                                                            } else {
                                                                Text(
                                                                    text = key,
                                                                    style = MaterialTheme.typography.titleLarge.copy(
                                                                        fontFamily = JetBrainsMonoFamily,
                                                                        fontWeight = FontWeight.Bold
                                                                    ),
                                                                    color = MaterialTheme.colorScheme.onSurface
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (!isLegacyFourDigitPin) {
                                        Button(
                                            onClick = { verifySubmittedCredential(enteredPin) },
                                            enabled = !isCooldownActive && enteredPin.length >= AppPinSecurityManager.MIN_PIN_LENGTH,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 50.dp)
                                                .testTag("lock_pin_submit_button")
                                        ) {
                                            Text(
                                                text = if (isBn) "আনলক করুন" else "Unlock",
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = HindSiliguriFamily
                                                )
                                            )
                                        }
                                    }
                                }

                                // Forgot PIN / Password via 3 local security questions
                                TextButton(
                                    onClick = { showForgotRecoveryDialog = true },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("app_lock_forgot_pin_button")
                                ) {
                                    Text(
                                        text = if (isBn) "পিন / পাসওয়ার্ড ভুলে গেছেন?" else "Forgot PIN / Password?",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = HindSiliguriFamily
                                        )
                                    )
                                }

                                if (canRunBiometrics) {
                                    OutlinedButton(
                                        onClick = {
                                            showPinPad = false
                                            triggerBiometricPrompt()
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("biometric_unlock_button")
                                    ) {
                                        Icon(Icons.Filled.Fingerprint, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = bioStrings.switchToBiometricBtn,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = HindSiliguriFamily
                                            )
                                        )
                                    }
                                }
                            }
                        } else {
                            // Biometric-First Hero Action Panel
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("biometric_first_panel"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Spacer(modifier = Modifier.height(4.dp))

                                if (canRunBiometrics) {
                                    Button(
                                        onClick = ::triggerBiometricPrompt,
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                            .testTag("biometric_unlock_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Fingerprint,
                                            contentDescription = null,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = bioStrings.tapToUnlockBiometrics,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = HindSiliguriFamily
                                            )
                                        )
                                    }

                                    if (forceAppPinSetupFallback && !hasValidPin) {
                                        OutlinedButton(
                                            onClick = { showSetupPinDialog = true },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("lock_setup_app_pin_button")
                                        ) {
                                            Icon(Icons.Filled.Lock, contentDescription = null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (isBn) "অ্যাপ পিন / পাসওয়ার্ড সেট করুন" else "Set App PIN / Password",
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = HindSiliguriFamily
                                                )
                                            )
                                        }
                                    }
                                } else {
                                    // Device has no OS biometric/screen lock and no App PIN configured yet:
                                    // prompt user to set an App PIN (min 6 digits) or Password (min 6 chars) before opening.
                                    Button(
                                        onClick = { showSetupPinDialog = true },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                            .testTag("lock_setup_app_pin_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (isBn) "অ্যাপ পিন সেট করুন" else "Set App PIN",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = HindSiliguriFamily
                                            )
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(BiometricAuthHelper.createEnrollIntent(context))
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("lock_enroll_biometric_button")
                                    ) {
                                        Icon(Icons.Filled.Fingerprint, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = bioStrings.enrollBiometricsBtn,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = HindSiliguriFamily
                                            )
                                        )
                                    }
                                }

                                if (hasValidPin) {
                                    TextButton(
                                        onClick = {
                                            biometricNotice = null
                                            showPinPad = true
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("switch_to_pin_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Dialpad,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = bioStrings.switchToPinBtn,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontFamily = HindSiliguriFamily
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSetupPinDialog) {
        AppCredentialSetupDialog(
            initialMode = AppCredentialMode.PIN,
            language = language,
            strings = strings,
            requiredReasonSubtitle = if (isBn) {
                "ডিভাইস লক না থাকায় অ্যাপ খুলতে সর্বনিম্ন ৬ ডিজিটের অ্যাপ পিন বা ৬ অক্ষরের পাসওয়ার্ড সেট করুন।"
            } else {
                "No device lock detected. Set an App PIN (min 6 digits) or Password (min 6 characters) to protect and open the app."
            },
            onSave = { credential, mode, nickname, favPerson, favPlace ->
                showSetupPinDialog = false
                (onSetupAppCredentialWithQuestions ?: securityCallbacks?.onSetupCredentialWithQuestions)?.invoke(
                    credential,
                    mode,
                    nickname,
                    favPerson,
                    favPlace
                )
                triggerLockHaptic(HapticStyle.CONFIRM)
                onUnlocked()
            },
            onDismiss = { showSetupPinDialog = false }
        )
    }

    if (showForgotRecoveryDialog) {
        ForgotPinRecoveryDialog(
            prefs = effectivePrefs,
            language = language,
            strings = strings,
            onRecordRecoveryFailure = {
                (onRecordRecoveryFailedAttempt ?: securityCallbacks?.onRecordRecoveryFailedAttempt)?.invoke()
            },
            onClearRecoveryFailures = {
                (onClearRecoveryFailedAttempts ?: securityCallbacks?.onClearRecoveryFailures)?.invoke()
            },
            onResetCredential = { newCredential, newMode ->
                showForgotRecoveryDialog = false
                localFailedAttempts = 0
                localLockoutUntilMillis = 0L
                (onResetCredentialAfterRecovery ?: securityCallbacks?.onResetCredentialAfterRecovery)
                    ?.invoke(newCredential, newMode)
                onUnlocked()
            },
            onDismiss = { showForgotRecoveryDialog = false }
        )
    }
}
