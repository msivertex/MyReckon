package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.AppCredentialMode
import com.example.core.AppPinSecurityManager
import com.example.core.BiometricAuthFailureReason
import com.example.core.BiometricAuthHelper
import com.example.core.BiometricCapabilityInfo
import com.example.core.HapticStyle
import com.example.core.LocalAppHaptics
import com.example.core.LocalAppSecurityCallbacks
import com.example.core.LocalRuntimeEnvironment
import com.example.data.local.UserPrefs
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCrystalColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ProtectedTransactionAction {
    EDIT,
    DELETE
}

enum class ProtectedEntityType {
    TRANSACTION,
    ACCOUNT,
    DUE_ENTRY,
    SAVINGS_GOAL,
    BUDGET,
    ALL_FINANCIAL_DATA
}

private enum class SecurityGuardStage {
    AUTHENTICATING,
    HOLD_TO_CONFIRM
}

internal const val TRANSACTION_HOLD_DURATION_MS = 3_000

/**
 * Two-step security protection for sensitive financial actions (Edit & Delete across
 * Transactions, Account Cards, and Dues / Payables & Receivables entries):
 * 1. Security verification using the app's configured biometric / PIN / device credential system.
 * 2. Mandatory 3-second (3000ms) press-and-hold with a live circular progress ring.
 *    Releasing before 3 seconds cancels safely without modifying or deleting anything.
 */
@Composable
fun TransactionActionSecurityDialog(
    action: ProtectedTransactionAction,
    txSummaryTitle: String,
    txFormattedAmount: String,
    prefs: UserPrefs,
    language: AppLanguage,
    strings: AppStrings,
    onConfirmed: () -> Unit,
    onDismiss: () -> Unit,
    entityType: ProtectedEntityType = ProtectedEntityType.TRANSACTION,
    biometricCapabilityOverride: BiometricCapabilityInfo? = null,
    biometricAuthenticatorOverride: ((BiometricPromptRequest) -> Unit)? = null,
    onSetupAppCredentialWithQuestions: ((String, AppCredentialMode, String, String, String) -> Unit)? = null
) {
    val crystal = LocalCrystalColors.current
    val context = LocalContext.current
    val haptics = LocalAppHaptics.current
    val runtimeEnv = LocalRuntimeEnvironment.current
    val securityCallbacks = LocalAppSecurityCallbacks.current
    val scope = rememberCoroutineScope()
    val isBn = language.isBangla

    val capability = remember(context, biometricCapabilityOverride) {
        biometricCapabilityOverride ?: BiometricAuthHelper.inspectCapabilities(context)
    }
    val hasValidAppPin = prefs.hasAppCredentialConfigured
    val credentialMode = prefs.credentialModeEnum
    val isLegacyFourDigitPin = prefs.isLegacyFourDigitPin
    val maxPinLength = if (isLegacyFourDigitPin) 4 else AppPinSecurityManager.MAX_PIN_LENGTH
    // Always check device-level security (Face / Fingerprint / Device PIN / Passcode / Password) FIRST.
    val canUseBiometricOrDeviceCred = capability.canAuthenticate
    val shouldStartWithBiometric = canUseBiometricOrDeviceCred

    var stage by remember { mutableStateOf(SecurityGuardStage.AUTHENTICATING) }
    var showPinPad by remember(hasValidAppPin, shouldStartWithBiometric) {
        mutableStateOf(hasValidAppPin && !shouldStartWithBiometric)
    }
    var forceAppPinSetupFallback by remember { mutableStateOf(false) }
    var showSetupPinDialog by remember { mutableStateOf(false) }
    var showForgotRecoveryDialog by remember { mutableStateOf(false) }
    var enteredPin by remember { mutableStateOf("") }
    var enteredPassword by remember { mutableStateOf("") }
    var showPasswordPlain by remember { mutableStateOf(false) }
    var showPinError by remember { mutableStateOf(false) }
    var authNotice by remember { mutableStateOf<String?>(null) }
    val shakeOffset = remember { Animatable(0f) }

    var localFailedAttempts by remember(prefs.appLockFailedAttempts) {
        mutableIntStateOf(prefs.appLockFailedAttempts)
    }
    var localLockoutUntilMillis by remember(prefs.appLockLockoutUntilMillis) {
        mutableLongStateOf(prefs.appLockLockoutUntilMillis)
    }
    var remainingCooldownSec by remember {
        mutableIntStateOf(
            AppPinSecurityManager.remainingCooldownSeconds(
                prefs.appLockLockoutUntilMillis,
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

    val isDelete = action == ProtectedTransactionAction.DELETE
    val accentColor = if (isDelete) crystal.liabilityRed else MaterialTheme.colorScheme.primary
    val actionTitle = when (entityType) {
        ProtectedEntityType.TRANSACTION -> when (action) {
            ProtectedTransactionAction.EDIT -> if (isBn) "লেনদেন এডিট যাচাইকরণ" else "Verify to Edit Transaction"
            ProtectedTransactionAction.DELETE -> if (isBn) "লেনদেন মুছে ফেলা যাচাইকরণ" else "Verify to Delete Transaction"
        }
        ProtectedEntityType.ACCOUNT -> when (action) {
            ProtectedTransactionAction.EDIT -> if (isBn) "অ্যাকাউন্ট এডিট যাচাইকরণ" else "Verify to Edit Account"
            ProtectedTransactionAction.DELETE -> if (isBn) "অ্যাকাউন্ট মুছে ফেলা যাচাইকরণ" else "Verify to Delete Account"
        }
        ProtectedEntityType.DUE_ENTRY -> when (action) {
            ProtectedTransactionAction.EDIT -> if (isBn) "দেনা-পাওনা এডিট যাচাইকরণ" else "Verify to Edit Due Entry"
            ProtectedTransactionAction.DELETE -> if (isBn) "দেনা-পাওনা মুছে ফেলা যাচাইকরণ" else "Verify to Delete Due Entry"
        }
        ProtectedEntityType.SAVINGS_GOAL -> when (action) {
            ProtectedTransactionAction.EDIT -> if (isBn) "সঞ্চয় লক্ষ্য এডিট যাচাইকরণ" else "Verify to Edit Savings Goal"
            ProtectedTransactionAction.DELETE -> if (isBn) "সঞ্চয় লক্ষ্য মুছে ফেলা যাচাইকরণ" else "Verify to Delete Savings Goal"
        }
        ProtectedEntityType.BUDGET -> when (action) {
            ProtectedTransactionAction.EDIT -> if (isBn) "বাজেট এডিট যাচাইকরণ" else "Verify to Edit Budget"
            ProtectedTransactionAction.DELETE -> if (isBn) "বাজেট মুছে ফেলা যাচাইকরণ" else "Verify to Delete Budget"
        }
        ProtectedEntityType.ALL_FINANCIAL_DATA -> when (action) {
            ProtectedTransactionAction.EDIT -> if (isBn) "আর্থিক তথ্য যাচাইকরণ" else "Verify Financial Data Action"
            ProtectedTransactionAction.DELETE -> if (isBn) "সমস্ত তথ্য মুছে ফেলা যাচাইকরণ" else "Verify to Delete All Data"
        }
    }
    val authSubtitle = when (entityType) {
        ProtectedEntityType.TRANSACTION -> when (action) {
            ProtectedTransactionAction.EDIT -> if (isBn) {
                "এই লেনদেনটি পরিবর্তন করতে আপনার পরিচয় যাচাই করুন"
            } else {
                "Authenticate to unlock editing for this transaction"
            }
            ProtectedTransactionAction.DELETE -> if (isBn) {
                "এই লেনদেনটি স্থায়ীভাবে মুছতে আপনার পরিচয় যাচাই করুন"
            } else {
                "Authenticate to unlock deletion for this transaction"
            }
        }
        ProtectedEntityType.ACCOUNT -> when (action) {
            ProtectedTransactionAction.EDIT -> if (isBn) {
                "এই অ্যাকাউন্ট কার্ডটি এডিট করতে আপনার পরিচয় যাচাই করুন"
            } else {
                "Authenticate to unlock editing for this account card"
            }
            ProtectedTransactionAction.DELETE -> if (isBn) {
                "এই অ্যাকাউন্ট কার্ডটি স্থায়ীভাবে মুছতে আপনার পরিচয় যাচাই করুন"
            } else {
                "Authenticate to unlock deletion for this account card"
            }
        }
        ProtectedEntityType.DUE_ENTRY -> when (action) {
            ProtectedTransactionAction.EDIT -> if (isBn) {
                "এই দেনা-পাওনার হিসাবটি এডিট করতে আপনার পরিচয় যাচাই করুন"
            } else {
                "Authenticate to unlock editing for this due entry"
            }
            ProtectedTransactionAction.DELETE -> if (isBn) {
                "এই দেনা-পাওনার হিসাবটি স্থায়ীভাবে মুছতে আপনার পরিচয় যাচাই করুন"
            } else {
                "Authenticate to unlock deletion for this due entry"
            }
        }
        ProtectedEntityType.SAVINGS_GOAL -> when (action) {
            ProtectedTransactionAction.EDIT -> if (isBn) {
                "এই সঞ্চয় লক্ষ্যটি এডিট করতে আপনার পরিচয় যাচাই করুন"
            } else {
                "Authenticate to unlock editing for this savings goal"
            }
            ProtectedTransactionAction.DELETE -> if (isBn) {
                "এই সঞ্চয় লক্ষ্যটি স্থায়ীভাবে মুছতে আপনার পরিচয় যাচাই করুন"
            } else {
                "Authenticate to unlock deletion for this savings goal"
            }
        }
        ProtectedEntityType.BUDGET -> when (action) {
            ProtectedTransactionAction.EDIT -> if (isBn) {
                "এই বাজেটটি পরিবর্তন করতে আপনার পরিচয় যাচাই করুন"
            } else {
                "Authenticate to unlock editing for this budget"
            }
            ProtectedTransactionAction.DELETE -> if (isBn) {
                "এই বাজেটটি স্থায়ীভাবে মুছতে আপনার পরিচয় যাচাই করুন"
            } else {
                "Authenticate to unlock deletion for this budget"
            }
        }
        ProtectedEntityType.ALL_FINANCIAL_DATA -> if (isBn) {
            "সমস্ত ওয়ালেট, লেনদেন, বাজেট, সঞ্চয় লক্ষ্য ও দেনা-পাওনা স্থায়ীভাবে মুছতে আপনার পরিচয় যাচাই করুন"
        } else {
            "Authenticate to permanently delete all wallets, transactions, budgets, goals, and dues"
        }
    }

    fun localizedFailure(reason: BiometricAuthFailureReason, raw: String): String {
        val bioStrings = strings.biometricSecurity
        return when (reason) {
            BiometricAuthFailureReason.LOCKOUT -> bioStrings.lockoutErrorMsg
            BiometricAuthFailureReason.LOCKOUT_PERMANENT -> bioStrings.permanentLockoutErrorMsg
            BiometricAuthFailureReason.NO_BIOMETRICS -> bioStrings.notEnrolledErrorMsg
            BiometricAuthFailureReason.HARDWARE_UNAVAILABLE -> bioStrings.hardwareUnavailableErrorMsg
            BiometricAuthFailureReason.CANCELED -> ""
            BiometricAuthFailureReason.GENERIC -> raw.ifBlank { bioStrings.hardwareUnavailableErrorMsg }
        }
    }

    fun launchBiometricPrompt() {
        authNotice = null
        showPinError = false
        // Connect directly to native OS Biometric + Device PIN/Password/Pattern fallback whenever
        // supported by the OS so users are never locked out (wet hands, mask, low light, desktop).
        val allowDeviceCredential = capability.canUseDeviceCredential
        val request = BiometricPromptRequest(
            title = actionTitle,
            subtitle = authSubtitle,
            negativeButtonText = strings.usePinFallback,
            allowDeviceCredentialFallback = allowDeviceCredential,
            onSucceeded = {
                haptics.trigger(HapticStyle.CONFIRM)
                stage = SecurityGuardStage.HOLD_TO_CONFIRM
            },
            onFailure = { reason, raw ->
                if (reason == BiometricAuthFailureReason.CANCELED) {
                    if (hasValidAppPin) {
                        showPinPad = true
                    } else {
                        authNotice = if (isBn) {
                            "যাচাইকরণ বাতিল করা হয়েছে। পুনরায় চেষ্টা করুন।"
                        } else {
                            "Authentication cancelled. Tap below to try again."
                        }
                    }
                } else {
                    authNotice = localizedFailure(reason, raw)
                    if (hasValidAppPin) {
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

    LaunchedEffect(stage, shouldStartWithBiometric) {
        if (stage == SecurityGuardStage.AUTHENTICATING && shouldStartWithBiometric) {
            launchBiometricPrompt()
        }
    }

    fun verifyCredentialForHold(candidate: String) {
        if (!hasValidAppPin || isCooldownActive || candidate.isEmpty()) return
        if (AppPinSecurityManager.verifyAppCredential(candidate, prefs)) {
            haptics.trigger(HapticStyle.CONFIRM)
            localFailedAttempts = 0
            localLockoutUntilMillis = 0L
            securityCallbacks?.onClearAppLockFailures?.invoke()
            stage = SecurityGuardStage.HOLD_TO_CONFIRM
        } else {
            haptics.trigger(HapticStyle.WARNING)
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
            securityCallbacks?.onRecordAppLockFailedAttempt?.invoke()
            scope.launch {
                for (x in listOf(-16f, 16f, -12f, 12f, -6f, 0f)) {
                    shakeOffset.animateTo(x, animationSpec = tween(42))
                }
            }
        }
    }

    fun onPinDigit(digit: String) {
        if (!hasValidAppPin || isCooldownActive) return
        showPinError = false
        authNotice = null
        haptics.trigger(HapticStyle.LIGHT_TAP)
        if (enteredPin.length < maxPinLength) {
            val next = enteredPin + digit
            enteredPin = next
            if (isLegacyFourDigitPin && next.length == 4) {
                verifyCredentialForHold(next)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = if (crystal.isDark) Color(0xFF101929) else Color(0xFFFBFDFF),
            border = BorderStroke(1.dp, accentColor.copy(alpha = if (crystal.isDark) 0.38f else 0.25f)),
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .widthIn(max = runtimeEnv.layoutSpec.modalMaxWidthDp.dp)
                .heightIn(max = 640.dp)
                .testTag("tx_security_guard_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header row with close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(accentColor.copy(alpha = if (crystal.isDark) 0.22f else 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (stage == SecurityGuardStage.HOLD_TO_CONFIRM) {
                                    Icons.Filled.VerifiedUser
                                } else {
                                    Icons.Filled.Lock
                                },
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = if (stage == SecurityGuardStage.HOLD_TO_CONFIRM) {
                                if (isDelete) {
                                    if (isBn) "৩ সেকেন্ড চেপে ধরুন (মুছুন)" else "Hold 3s to Delete"
                                } else {
                                    if (isBn) "৩ সেকেন্ড চেপে ধরুন (এডিট)" else "Hold 3s to Edit"
                                }
                            } else {
                                actionTitle
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("tx_security_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.close,
                            tint = crystal.mutedText
                        )
                    }
                }

                // Transaction compact context pill
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = crystal.glassSurfaceElevated,
                    border = BorderStroke(0.8.dp, crystal.glassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = txSummaryTitle,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = txFormattedAmount,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = accentColor
                        )
                    }
                }

                AnimatedContent(
                    targetState = stage,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    label = "txSecurityStageTransition"
                ) { currentStage ->
                    when (currentStage) {
                        SecurityGuardStage.AUTHENTICATING -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tx_security_auth_stage"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = authSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = crystal.mutedText,
                                    textAlign = TextAlign.Center
                                )

                                if (showPinPad && hasValidAppPin) {
                                    // App PIN / Password verification pad with brute-force cooldown
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("tx_security_pin_pad")
                                    ) {
                                        if (isCooldownActive) {
                                            Surface(
                                                color = crystal.liabilityRedBg,
                                                border = BorderStroke(1.dp, crystal.liabilityRed.copy(alpha = 0.45f)),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("tx_security_cooldown_banner")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Timer,
                                                        contentDescription = null,
                                                        tint = crystal.liabilityRed,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = if (isBn) {
                                                            "অনেকবার ভুল চেষ্টা হয়েছে। ${remainingCooldownSec} সেকেন্ড অপেক্ষা করুন।"
                                                        } else {
                                                            "Too many failed attempts. Wait ${remainingCooldownSec}s."
                                                        },
                                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                        color = crystal.liabilityRed
                                                    )
                                                }
                                            }
                                        }

                                        if (credentialMode == AppCredentialMode.PASSWORD) {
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
                                                    .testTag("tx_security_password_input")
                                            )

                                            if (showPinError && !isCooldownActive) {
                                                Text(
                                                    text = if (isBn) "পাসওয়ার্ড সঠিক নয়" else "Incorrect password",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = crystal.liabilityRed,
                                                    modifier = Modifier.testTag("tx_security_pin_error")
                                                )
                                            }

                                            Button(
                                                onClick = { verifyCredentialForHold(enteredPassword) },
                                                enabled = !isCooldownActive && enteredPassword.isNotEmpty(),
                                                shape = RoundedCornerShape(14.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .testTag("tx_security_password_submit_button")
                                            ) {
                                                Text(
                                                    text = if (isBn) "যাচাই করুন" else "Verify Password",
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        } else {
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
                                                horizontalArrangement = Arrangement.spacedBy(dotSpacing),
                                                modifier = Modifier
                                                    .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                                                    .testTag("tx_security_pin_dots")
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
                                                                    filled -> accentColor
                                                                    else -> crystal.glassBorder
                                                                }
                                                            )
                                                    )
                                                }
                                            }

                                            if (showPinError && !isCooldownActive) {
                                                Text(
                                                    text = strings.incorrectPinError,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = crystal.liabilityRed,
                                                    modifier = Modifier.testTag("tx_security_pin_error")
                                                )
                                            }

                                            val rows = listOf(
                                                listOf("1", "2", "3"),
                                                listOf("4", "5", "6"),
                                                listOf("7", "8", "9"),
                                                listOf("BIO", "0", "DEL")
                                            )
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                rows.forEach { row ->
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        row.forEach { key ->
                                                            when (key) {
                                                                "BIO" -> {
                                                                    if (canUseBiometricOrDeviceCred) {
                                                                        Surface(
                                                                            shape = CircleShape,
                                                                            color = crystal.glassSurfaceElevated,
                                                                            border = BorderStroke(1.dp, crystal.glassBorder),
                                                                            modifier = Modifier
                                                                                .size(56.dp)
                                                                                .clip(CircleShape)
                                                                                .clickable(role = Role.Button) { launchBiometricPrompt() }
                                                                                .testTag("tx_security_switch_biometric")
                                                                        ) {
                                                                            Box(contentAlignment = Alignment.Center) {
                                                                                Icon(
                                                                                    imageVector = Icons.Filled.Fingerprint,
                                                                                    contentDescription = strings.biometricUnlockLabel,
                                                                                    tint = accentColor,
                                                                                    modifier = Modifier.size(24.dp)
                                                                                )
                                                                            }
                                                                        }
                                                                    } else {
                                                                        Spacer(modifier = Modifier.size(56.dp))
                                                                    }
                                                                }
                                                                "DEL" -> {
                                                                    Surface(
                                                                        shape = CircleShape,
                                                                        color = crystal.glassSurfaceElevated,
                                                                        border = BorderStroke(1.dp, crystal.glassBorder),
                                                                        modifier = Modifier
                                                                            .size(56.dp)
                                                                            .clip(CircleShape)
                                                                            .clickable(enabled = !isCooldownActive, role = Role.Button) {
                                                                                if (enteredPin.isNotEmpty()) {
                                                                                    haptics.trigger(HapticStyle.LIGHT_TAP)
                                                                                    enteredPin = enteredPin.dropLast(1)
                                                                                }
                                                                            }
                                                                            .testTag("tx_security_pin_backspace")
                                                                    ) {
                                                                        Box(contentAlignment = Alignment.Center) {
                                                                            Icon(
                                                                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                                                contentDescription = if (isBn) "মুছুন" else "Delete",
                                                                                tint = crystal.mutedText,
                                                                                modifier = Modifier.size(20.dp)
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                                else -> {
                                                                    Surface(
                                                                        shape = CircleShape,
                                                                        color = crystal.glassSurfaceElevated,
                                                                        border = BorderStroke(1.dp, crystal.glassBorder),
                                                                        modifier = Modifier
                                                                            .size(56.dp)
                                                                            .clip(CircleShape)
                                                                            .clickable(enabled = !isCooldownActive, role = Role.Button) { onPinDigit(key) }
                                                                            .testTag("tx_security_pin_key_$key")
                                                                    ) {
                                                                        Box(contentAlignment = Alignment.Center) {
                                                                            Text(
                                                                                text = key,
                                                                                style = MaterialTheme.typography.titleMedium.copy(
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
                                            }

                                            if (!isLegacyFourDigitPin) {
                                                Button(
                                                    onClick = { verifyCredentialForHold(enteredPin) },
                                                    enabled = !isCooldownActive && enteredPin.length >= AppPinSecurityManager.MIN_PIN_LENGTH,
                                                    shape = RoundedCornerShape(14.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(48.dp)
                                                        .testTag("tx_security_pin_submit_button")
                                                ) {
                                                    Text(
                                                        text = if (isBn) "পিন যাচাই করুন" else "Verify PIN",
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        }

                                        if (prefs.hasSecurityQuestionsConfigured) {
                                            TextButton(
                                                onClick = { showForgotRecoveryDialog = true },
                                                modifier = Modifier.testTag("tx_security_forgot_pin_button")
                                            ) {
                                                Text(
                                                    text = if (isBn) "পিন / পাসওয়ার্ড ভুলে গেছেন?" else "Forgot PIN / Password?"
                                                )
                                            }
                                        }
                                    }
                                } else if (canUseBiometricOrDeviceCred) {
                                    // Biometric / Device Credential waiting & retry UI
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = accentColor.copy(alpha = if (crystal.isDark) 0.18f else 0.10f),
                                            border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.45f)),
                                            modifier = Modifier
                                                .size(72.dp)
                                                .clip(CircleShape)
                                                .clickable(role = Role.Button) { launchBiometricPrompt() }
                                                .testTag("tx_security_biometric_trigger")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.Fingerprint,
                                                    contentDescription = strings.biometricUnlockLabel,
                                                    tint = accentColor,
                                                    modifier = Modifier.size(36.dp)
                                                )
                                            }
                                        }

                                        authNotice?.takeIf { it.isNotBlank() }?.let { msg ->
                                            Text(
                                                text = msg,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = crystal.liabilityRed,
                                                textAlign = TextAlign.Center
                                            )
                                        }

                                        Button(
                                            onClick = { launchBiometricPrompt() },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("tx_security_biometric_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Fingerprint,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.size(8.dp))
                                            Text(
                                                text = if (isBn) "বায়োমেট্রিক / ডিভাইস পিন দিয়ে যাচাই করুন" else "Verify with Biometric / Device PIN",
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }

                                        if (hasValidAppPin) {
                                            TextButton(
                                                onClick = { showPinPad = true },
                                                modifier = Modifier.testTag("tx_security_use_pin_button")
                                            ) {
                                                Text(text = strings.usePinFallback)
                                            }
                                        } else if (forceAppPinSetupFallback) {
                                            TextButton(
                                                onClick = { showSetupPinDialog = true },
                                                modifier = Modifier.testTag("tx_security_setup_pin_button")
                                            ) {
                                                Text(
                                                    text = if (isBn) "অ্যাপ পিন / পাসওয়ার্ড সেট করুন" else "Set App PIN / Password"
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    // Device has no OS biometric/screen lock and no App PIN configured yet:
                                    // prompt user to set an App PIN (supporting 6-digit option) before the 3-second hold.
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (isBn) {
                                                "এই ডিভাইসে কোনো ডিভাইস লক নেই। এগিয়ে যেতে প্রথমে একটি অ্যাপ পিন সেট করুন।"
                                            } else {
                                                "No device biometric or passcode is configured. Set an App PIN first to verify and continue."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = crystal.mutedText,
                                            textAlign = TextAlign.Center
                                        )
                                        Button(
                                            onClick = { showSetupPinDialog = true },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("tx_security_setup_pin_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Lock,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.size(8.dp))
                                            Text(
                                                text = if (isBn) "অ্যাপ পিন সেট করুন" else "Set App PIN",
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }

                                OutlinedButton(
                                    onClick = onDismiss,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("tx_security_cancel_button")
                                ) {
                                    Text(text = strings.cancel)
                                }
                            }
                        }

                        SecurityGuardStage.HOLD_TO_CONFIRM -> {
                            ThreeSecondCircularHoldSection(
                                action = action,
                                entityType = entityType,
                                accentColor = accentColor,
                                language = language,
                                strings = strings,
                                onConfirmed = onConfirmed,
                                onCancel = onDismiss
                            )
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
                "ডিভাইস লক না থাকায় নিরাপদ যাচাইয়ের জন্য সর্বনিম্ন ৬ ডিজিটের অ্যাপ পিন বা ৬ অক্ষরের পাসওয়ার্ড সেট করুন।"
            } else {
                "No device lock detected. Set an App PIN (min 6 digits) or Password (min 6 characters) to complete verification."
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
                haptics.trigger(HapticStyle.CONFIRM)
                stage = SecurityGuardStage.HOLD_TO_CONFIRM
            },
            onDismiss = { showSetupPinDialog = false }
        )
    }

    if (showForgotRecoveryDialog) {
        ForgotPinRecoveryDialog(
            prefs = prefs,
            language = language,
            strings = strings,
            onRecordRecoveryFailure = { securityCallbacks?.onRecordRecoveryFailedAttempt?.invoke() },
            onClearRecoveryFailures = { securityCallbacks?.onClearRecoveryFailures?.invoke() },
            onResetCredential = { newCredential, newMode ->
                showForgotRecoveryDialog = false
                localFailedAttempts = 0
                localLockoutUntilMillis = 0L
                securityCallbacks?.onResetCredentialAfterRecovery?.invoke(newCredential, newMode)
                haptics.trigger(HapticStyle.CONFIRM)
                stage = SecurityGuardStage.HOLD_TO_CONFIRM
            },
            onDismiss = { showForgotRecoveryDialog = false }
        )
    }
}

@Composable
private fun ThreeSecondCircularHoldSection(
    action: ProtectedTransactionAction,
    entityType: ProtectedEntityType,
    accentColor: Color,
    language: AppLanguage,
    strings: AppStrings,
    onConfirmed: () -> Unit,
    onCancel: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    val haptics = LocalAppHaptics.current
    val scope = rememberCoroutineScope()
    val isBn = language.isBangla
    val isDelete = action == ProtectedTransactionAction.DELETE

    val holdProgress = remember { Animatable(0f) }
    var isHolding by remember { mutableStateOf(false) }
    var executed by remember { mutableStateOf(false) }

    val pressScale by animateFloatAsState(
        targetValue = if (isHolding) 0.94f else 1f,
        animationSpec = tween(140),
        label = "holdCircleScale"
    )

    val fingerprintContentDescription = when (entityType) {
        ProtectedEntityType.ACCOUNT -> if (isDelete) {
            if (isBn) "অ্যাকাউন্ট মুছতে ৩ সেকেন্ড চেপে ধরুন" else "Hold 3 seconds to delete account"
        } else {
            if (isBn) "অ্যাকাউন্ট এডিট করতে ৩ সেকেন্ড চেপে ধরুন" else "Hold 3 seconds to edit account"
        }
        ProtectedEntityType.DUE_ENTRY -> if (isDelete) {
            if (isBn) "দেনা-পাওনা মুছতে ৩ সেকেন্ড চেপে ধরুন" else "Hold 3 seconds to delete due entry"
        } else {
            if (isBn) "দেনা-পাওনা এডিট করতে ৩ সেকেন্ড চেপে ধরুন" else "Hold 3 seconds to edit due entry"
        }
        ProtectedEntityType.TRANSACTION -> if (isDelete) {
            if (isBn) "লেনদেন মুছতে ৩ সেকেন্ড চেপে ধরুন" else "Hold 3 seconds to delete transaction"
        } else {
            if (isBn) "লেনদেন এডিট করতে ৩ সেকেন্ড চেপে ধরুন" else "Hold 3 seconds to edit transaction"
        }
        ProtectedEntityType.SAVINGS_GOAL -> if (isDelete) {
            if (isBn) "সঞ্চয় লক্ষ্য মুছতে ৩ সেকেন্ড চেপে ধরুন" else "Hold 3 seconds to delete savings goal"
        } else {
            if (isBn) "সঞ্চয় লক্ষ্য এডিট করতে ৩ সেকেন্ড চেপে ধরুন" else "Hold 3 seconds to edit savings goal"
        }
        ProtectedEntityType.BUDGET -> if (isDelete) {
            if (isBn) "বাজেট মুছতে ৩ সেকেন্ড চেপে ধরুন" else "Hold 3 seconds to delete budget"
        } else {
            if (isBn) "বাজেট এডিট করতে ৩ সেকেন্ড চেপে ধরুন" else "Hold 3 seconds to edit budget"
        }
        ProtectedEntityType.ALL_FINANCIAL_DATA -> if (isBn) {
            "সমস্ত আর্থিক তথ্য স্থায়ীভাবে মুছতে ৩ সেকেন্ড চেপে ধরুন"
        } else {
            "Hold 3 seconds to permanently delete all financial data"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tx_hold_confirm_stage"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Verified pill badge
        Surface(
            shape = CircleShape,
            color = crystal.assetGreenBg,
            border = BorderStroke(0.8.dp, crystal.assetGreen.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = crystal.assetGreen,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (isBn) "নিরাপত্তা যাচাই সম্পন্ন" else "Security Verified",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = crystal.assetGreen
                )
            }
        }

        // 3-second Circular Press-and-Hold Ring
        val trackColor = crystal.glassBorder.copy(alpha = 0.7f)
        val innerFillColor = if (isHolding) {
            accentColor.copy(alpha = if (crystal.isDark) 0.28f else 0.16f)
        } else {
            accentColor.copy(alpha = if (crystal.isDark) 0.16f else 0.09f)
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(148.dp)
                .scale(pressScale)
                .clip(CircleShape)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (executed) return@awaitEachGesture

                        isHolding = true
                        haptics.trigger(HapticStyle.LIGHT_TAP)

                        val holdJob: Job = scope.launch {
                            try {
                                holdProgress.snapTo(0f)
                                val result = holdProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(
                                        durationMillis = TRANSACTION_HOLD_DURATION_MS,
                                        easing = LinearEasing
                                    )
                                )
                                if (result.endReason == AnimationEndReason.Finished &&
                                    holdProgress.value >= 0.999f &&
                                    !executed
                                ) {
                                    executed = true
                                    isHolding = false
                                    haptics.trigger(HapticStyle.CONFIRM)
                                    onConfirmed()
                                }
                            } catch (_: CancellationException) {
                                // Safely cancelled when released before 3 seconds
                            }
                        }

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                if (change == null || !change.pressed || change.isConsumed) {
                                    break
                                }
                                val pos = change.position
                                val outOfBounds = pos.x < -16f || pos.y < -16f ||
                                    pos.x > size.width + 16f || pos.y > size.height + 16f
                                if (outOfBounds) {
                                    break
                                }
                            }
                        } finally {
                            isHolding = false
                            if (!executed) {
                                holdJob.cancel()
                                scope.launch {
                                    holdProgress.animateTo(0f, animationSpec = tween(180))
                                }
                            }
                        }
                    }
                }
                .testTag("tx_hold_confirm_button")
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("tx_hold_circular_progress")
            ) {
                val strokeWidth = 9.dp.toPx()
                val inset = strokeWidth / 2f + 3.dp.toPx()
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val topLeft = Offset(inset, inset)

                // Background circular track
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                val progress = holdProgress.value.coerceIn(0f, 1f)
                if (progress > 0.001f) {
                    val sweep = progress * 360f
                    // Filling circular progress arc
                    drawArc(
                        color = accentColor,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )

                    // Leading rotating indicator bead on the circular ring
                    val angleRad = Math.toRadians((-90f + sweep).toDouble())
                    val radius = arcSize.width / 2f
                    val cx = size.width / 2f + (radius * cos(angleRad)).toFloat()
                    val cy = size.height / 2f + (radius * sin(angleRad)).toFloat()
                    drawCircle(
                        color = Color.White,
                        radius = strokeWidth * 0.42f,
                        center = Offset(cx, cy)
                    )
                }
            }

            // Inner circular press surface with clean Fingerprint indicator
            Box(
                modifier = Modifier
                    .size(112.dp)
                    .clip(CircleShape)
                    .background(innerFillColor)
                    .border(
                        width = if (isHolding) 1.6.dp else 1.2.dp,
                        color = accentColor.copy(alpha = if (isHolding) 0.9f else 0.45f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (executed) Icons.Filled.CheckCircle else Icons.Filled.Fingerprint,
                    contentDescription = fingerprintContentDescription,
                    tint = accentColor,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("tx_hold_fingerprint_icon")
                )
            }
        }

        OutlinedButton(
            onClick = onCancel,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("tx_hold_cancel_button")
        ) {
            Text(text = strings.cancel)
        }
    }
}
