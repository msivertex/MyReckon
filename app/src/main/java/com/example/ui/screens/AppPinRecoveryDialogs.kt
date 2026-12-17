package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.AppCredentialMode
import com.example.core.AppPinSecurityManager
import com.example.core.HapticStyle
import com.example.core.LocalAppHaptics
import com.example.data.local.UserPrefs
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.ui.theme.LocalCrystalColors
import kotlinx.coroutines.delay

/**
 * Settings > Security modal for setting up or updating an App-Level PIN (min 6 digits, 6+ allowed)
 * or Password (min 6 characters/digits, 6+ allowed) together with the 3 mandatory local recovery
 * security questions:
 * 1) Childhood nickname
 * 2) Favourite person
 * 3) Favourite place
 *
 * Uses a bounded, scrollable Dialog with a pinned header and pinned bottom action bar so
 * Cancel and Save Changes are always comfortably visible and clickable on every screen size.
 */
@Composable
fun AppCredentialSetupDialog(
    initialMode: AppCredentialMode,
    language: AppLanguage,
    strings: AppStrings,
    onSave: (
        credential: String,
        mode: AppCredentialMode,
        childhoodNickname: String,
        favouritePerson: String,
        favouritePlace: String
    ) -> Unit,
    onDismiss: () -> Unit,
    requiredReasonSubtitle: String? = null
) {
    val crystal = LocalCrystalColors.current
    val haptics = LocalAppHaptics.current
    val isBn = language.isBangla

    var mode by remember { mutableStateOf(initialMode) }
    var credentialInput by remember { mutableStateOf("") }
    var confirmInput by remember { mutableStateOf("") }
    var showSecret by remember { mutableStateOf(false) }

    var qNickname by remember { mutableStateOf("") }
    var qFavPerson by remember { mutableStateOf("") }
    var qFavPlace by remember { mutableStateOf("") }

    val credentialValid = AppPinSecurityManager.validateCredential(credentialInput, mode)
    val credentialTooShort = credentialInput.isNotEmpty() && !credentialValid
    val confirmStarted = confirmInput.isNotEmpty()
    val mismatch = confirmStarted && credentialInput != confirmInput
    val allQuestionsFilled = qNickname.trim().isNotEmpty() &&
        qFavPerson.trim().isNotEmpty() &&
        qFavPlace.trim().isNotEmpty()
    val canSave = credentialValid && credentialInput == confirmInput && allQuestionsFilled

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, crystal.glassBorder),
            tonalElevation = 6.dp,
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .widthIn(max = 440.dp)
                .heightIn(max = 640.dp)
                .testTag("app_credential_setup_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Pinned header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (isBn) "অ্যাপ পিন / পাসওয়ার্ড সেটআপ" else "App PIN / Password Setup",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Scrollable body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!requiredReasonSubtitle.isNullOrBlank()) {
                        Text(
                            text = requiredReasonSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = crystal.mutedText,
                            modifier = Modifier.testTag("pin_setup_reason_subtitle")
                        )
                    }

                    // Clean 2-option selector: PIN (6+ digits) or Password (6+ characters/digits)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = mode == AppCredentialMode.PIN,
                            onClick = {
                                if (mode != AppCredentialMode.PIN) {
                                    mode = AppCredentialMode.PIN
                                    credentialInput = ""
                                    confirmInput = ""
                                }
                            },
                            label = {
                                Text(if (isBn) "পিন" else "PIN")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("pin_mode_chip_PIN")
                        )
                        FilterChip(
                            selected = mode == AppCredentialMode.PASSWORD,
                            onClick = {
                                if (mode != AppCredentialMode.PASSWORD) {
                                    mode = AppCredentialMode.PASSWORD
                                    credentialInput = ""
                                    confirmInput = ""
                                }
                            },
                            label = {
                                Text(if (isBn) "পাসওয়ার্ড" else "Password")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("pin_mode_chip_PASSWORD")
                        )
                    }

                    val keyboardType = if (mode.isNumericPin) {
                        KeyboardType.NumberPassword
                    } else {
                        KeyboardType.Password
                    }
                    val visualTransform = if (showSecret) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    }
                    val showDesc = if (isBn) "দেখুন" else "Show"
                    val hideDesc = if (isBn) "লুকান" else "Hide"

                    OutlinedTextField(
                        value = credentialInput,
                        onValueChange = { raw ->
                            credentialInput = when (mode) {
                                AppCredentialMode.PIN -> raw.filter { it.isDigit() }.take(AppPinSecurityManager.MAX_PIN_LENGTH)
                                AppCredentialMode.PASSWORD -> raw.take(AppPinSecurityManager.MAX_PASSWORD_LENGTH)
                            }
                        },
                        label = {
                            Text(
                                when (mode) {
                                    AppCredentialMode.PIN ->
                                        if (isBn) "পিন দিন (সর্বনিম্ন ৬ ডিজিট)" else "Enter PIN (min 6 digits)"
                                    AppCredentialMode.PASSWORD ->
                                        if (isBn) "পাসওয়ার্ড দিন (সর্বনিম্ন ৬ অক্ষর)" else "Enter Password (min 6 characters)"
                                }
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                        visualTransformation = visualTransform,
                        isError = credentialTooShort,
                        supportingText = if (credentialTooShort) {
                            {
                                Text(
                                    when (mode) {
                                        AppCredentialMode.PIN ->
                                            if (isBn) "সর্বনিম্ন ৬ ডিজিট প্রয়োজন" else "Minimum 6 digits required"
                                        AppCredentialMode.PASSWORD ->
                                            if (isBn) "সর্বনিম্ন ৬ অক্ষর প্রয়োজন" else "Minimum 6 characters required"
                                    }
                                )
                            }
                        } else null,
                        trailingIcon = {
                            IconButton(onClick = { showSecret = !showSecret }) {
                                Icon(
                                    imageVector = if (showSecret) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showSecret) hideDesc else showDesc
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pin_setup_input")
                    )

                    OutlinedTextField(
                        value = confirmInput,
                        onValueChange = { raw ->
                            confirmInput = when (mode) {
                                AppCredentialMode.PIN -> raw.filter { it.isDigit() }.take(AppPinSecurityManager.MAX_PIN_LENGTH)
                                AppCredentialMode.PASSWORD -> raw.take(AppPinSecurityManager.MAX_PASSWORD_LENGTH)
                            }
                        },
                        label = {
                            Text(
                                when (mode) {
                                    AppCredentialMode.PIN ->
                                        if (isBn) "পিন নিশ্চিত করুন" else "Confirm PIN"
                                    AppCredentialMode.PASSWORD ->
                                        if (isBn) "পাসওয়ার্ড নিশ্চিত করুন" else "Confirm Password"
                                }
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                        visualTransformation = visualTransform,
                        isError = mismatch,
                        supportingText = if (mismatch) {
                            {
                                Text(
                                    if (mode.isNumericPin) {
                                        if (isBn) "পিন মিলছে না" else "PINs do not match"
                                    } else {
                                        if (isBn) "পাসওয়ার্ড মিলছে না" else "Passwords do not match"
                                    }
                                )
                            }
                        } else null,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pin_confirm_input")
                    )

                    HorizontalDivider(color = crystal.glassBorder)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isBn) {
                                "রিকাভারির জন্য ৩টি নিরাপত্তা প্রশ্ন (আবশ্যক)"
                            } else {
                                "3 Security Questions for Recovery (Required)"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Text(
                        text = if (isBn) {
                            "ভবিষ্যতে পিন বা পাসওয়ার্ড ভুলে গেলে এই ৩টি প্রশ্নের উত্তর দিয়ে তথ্য অক্ষুণ্ণ রেখেই নতুন পিন সেট করতে পারবেন।"
                        } else {
                            "Stored securely on this device only. If you ever forget your PIN or password, answer all 3 questions to reset without losing data."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = crystal.mutedText
                    )

                    OutlinedTextField(
                        value = qNickname,
                        onValueChange = { qNickname = it.take(64) },
                        label = {
                            Text(if (isBn) "১. শৈশবের ডাকনাম" else "1. Childhood nickname")
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("security_q_nickname_input")
                    )

                    OutlinedTextField(
                        value = qFavPerson,
                        onValueChange = { qFavPerson = it.take(64) },
                        label = {
                            Text(if (isBn) "২. প্রিয় মানুষ" else "2. Favourite person")
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("security_q_fav_person_input")
                    )

                    OutlinedTextField(
                        value = qFavPlace,
                        onValueChange = { qFavPlace = it.take(64) },
                        label = {
                            Text(if (isBn) "৩. প্রিয় জায়গা" else "3. Favourite place")
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("security_q_fav_place_input")
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Pinned safe bottom action bar
                HorizontalDivider(color = crystal.glassBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("pin_setup_cancel_button")
                    ) {
                        Text(strings.cancel)
                    }
                    Button(
                        onClick = {
                            if (canSave) {
                                haptics.trigger(HapticStyle.CONFIRM)
                                onSave(
                                    credentialInput,
                                    mode,
                                    qNickname.trim(),
                                    qFavPerson.trim(),
                                    qFavPlace.trim()
                                )
                            }
                        },
                        enabled = canSave,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("pin_setup_save_button")
                    ) {
                        Text(strings.saveChanges)
                    }
                }
            }
        }
    }
}

/**
 * Local offline Forgot PIN / Password recovery dialog using the 3 configured security questions:
 * 1) Childhood nickname
 * 2) Favourite person
 * 3) Favourite place
 *
 * Enforces brute-force cooldown after repeated failed attempts, never allows bypassing verification,
 * and keeps all existing financial data completely intact upon successful reset.
 */
@Composable
fun ForgotPinRecoveryDialog(
    prefs: UserPrefs,
    language: AppLanguage,
    strings: AppStrings,
    onRecordRecoveryFailure: () -> Unit,
    onClearRecoveryFailures: () -> Unit,
    onResetCredential: (newCredential: String, mode: AppCredentialMode) -> Unit,
    onDismiss: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    val haptics = LocalAppHaptics.current
    val isBn = language.isBangla

    var verified by remember { mutableStateOf(false) }
    var ansNickname by remember { mutableStateOf("") }
    var ansFavPerson by remember { mutableStateOf("") }
    var ansFavPlace by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Mirror persisted failure count + lockout locally so UI reacts instantaneously on click
    var localFailures by remember(prefs.recoveryFailedAttempts) {
        mutableIntStateOf(prefs.recoveryFailedAttempts)
    }
    var localLockoutUntil by remember(prefs.recoveryLockoutUntilMillis) {
        mutableLongStateOf(prefs.recoveryLockoutUntilMillis)
    }
    var remainingCooldownSec by remember {
        mutableIntStateOf(
            AppPinSecurityManager.remainingCooldownSeconds(
                prefs.recoveryLockoutUntilMillis,
                System.currentTimeMillis()
            )
        )
    }

    LaunchedEffect(localLockoutUntil) {
        while (true) {
            val rem = AppPinSecurityManager.remainingCooldownSeconds(
                localLockoutUntil,
                System.currentTimeMillis()
            )
            remainingCooldownSec = rem
            if (rem <= 0) break
            delay(500L)
        }
    }

    // Step 2: New PIN / Password state
    var newMode by remember { mutableStateOf(prefs.credentialModeEnum) }
    var newCredential by remember { mutableStateOf("") }
    var confirmNewCredential by remember { mutableStateOf("") }
    var showSecret by remember { mutableStateOf(false) }

    val isCooldownActive = remainingCooldownSec > 0
    val hasQuestions = prefs.hasSecurityQuestionsConfigured

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, crystal.glassBorder),
            tonalElevation = 6.dp,
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .widthIn(max = 440.dp)
                .heightIn(max = 640.dp)
                .testTag("forgot_pin_recovery_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Pinned header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (verified) Icons.Filled.CheckCircle else Icons.Filled.LockReset,
                        contentDescription = null,
                        tint = if (verified) crystal.assetGreen else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = when {
                            !hasQuestions -> if (isBn) "নিরাপত্তা প্রশ্ন সেট করা নেই" else "Security Questions Not Set"
                            verified -> if (isBn) "নতুন পিন / পাসওয়ার্ড সেট করুন" else "Set New PIN / Password"
                            else -> if (isBn) "পিন / পাসওয়ার্ড রিকাভারি" else "Recover PIN / Password"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Scrollable body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!hasQuestions) {
                        Text(
                            text = if (isBn) {
                                "এই পিনের জন্য এখনো ৩টি নিরাপত্তা প্রশ্ন সেট করা হয়নি। আনলক করতে আপনার ডিভাইসের বায়োমেট্রিক / ডিভাইস পিন ব্যবহার করুন, তারপর সেটিংস > নিরাপত্তা থেকে পিন ও ৩টি নিরাপত্তা প্রশ্ন আপডেট করুন।"
                            } else {
                                "Security questions have not been configured for this PIN yet. Unlock using your device biometric / device PIN, then update your App PIN with 3 security questions in Settings > Security."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = crystal.mutedText,
                            modifier = Modifier.testTag("recovery_no_questions_notice")
                        )
                    } else if (!verified) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("forgot_pin_questions_step")
                        ) {
                            Text(
                                text = if (isBn) {
                                    "নতুন পিন / পাসওয়ার্ড সেট করতে নিচের ৩টি নিরাপত্তা প্রশ্নের সঠিক উত্তর দিন। আপনার সব আর্থিক তথ্য সম্পূর্ণ নিরাপদ থাকবে।"
                                } else {
                                    "Answer all 3 security questions to reset your App PIN or password. All your financial data stays intact."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = crystal.mutedText
                            )

                            if (isCooldownActive) {
                                Surface(
                                    color = crystal.liabilityRedBg,
                                    border = BorderStroke(1.dp, crystal.liabilityRed.copy(alpha = 0.45f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("recovery_cooldown_banner")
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
                                                "অনেকবার ভুল উত্তর দেওয়া হয়েছে। অনুগ্রহ করে ${remainingCooldownSec} সেকেন্ড অপেক্ষা করুন।"
                                            } else {
                                                "Too many failed attempts. Please wait ${remainingCooldownSec}s before trying again."
                                            },
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = crystal.liabilityRed
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = ansNickname,
                                onValueChange = {
                                    ansNickname = it.take(64)
                                    errorMessage = null
                                },
                                enabled = !isCooldownActive,
                                label = {
                                    Text(if (isBn) "১. শৈশবের ডাকনাম" else "1. Childhood nickname")
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("recovery_q_nickname_input")
                            )

                            OutlinedTextField(
                                value = ansFavPerson,
                                onValueChange = {
                                    ansFavPerson = it.take(64)
                                    errorMessage = null
                                },
                                enabled = !isCooldownActive,
                                label = {
                                    Text(if (isBn) "২. প্রিয় মানুষ" else "2. Favourite person")
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("recovery_q_fav_person_input")
                            )

                            OutlinedTextField(
                                value = ansFavPlace,
                                onValueChange = {
                                    ansFavPlace = it.take(64)
                                    errorMessage = null
                                },
                                enabled = !isCooldownActive,
                                label = {
                                    Text(if (isBn) "৩. প্রিয় জায়গা" else "3. Favourite place")
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("recovery_q_fav_place_input")
                            )

                            if (!errorMessage.isNullOrBlank()) {
                                Text(
                                    text = errorMessage!!,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = crystal.liabilityRed,
                                    modifier = Modifier.testTag("recovery_error_text")
                                )
                            }
                        }
                    } else {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("forgot_pin_reset_step")
                        ) {
                            Surface(
                                color = crystal.assetGreenBg,
                                border = BorderStroke(0.8.dp, crystal.assetGreen.copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isBn) {
                                        "৩টি নিরাপত্তা প্রশ্ন যাচাই সম্পন্ন হয়েছে। আপনার সব ওয়ালেট, লেনদেন, বাজেট ও দেনা-পাওনা অক্ষুণ্ণ রেখেই নতুন পিন বা পাসওয়ার্ড সেট করুন।"
                                    } else {
                                        "All 3 security questions verified. Set your new PIN or password below — all wallets, transactions, budgets, goals, and dues remain intact."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = crystal.assetGreen,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = newMode == AppCredentialMode.PIN,
                                    onClick = {
                                        if (newMode != AppCredentialMode.PIN) {
                                            newMode = AppCredentialMode.PIN
                                            newCredential = ""
                                            confirmNewCredential = ""
                                        }
                                    },
                                    label = { Text(if (isBn) "পিন" else "PIN") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("recovery_mode_chip_PIN")
                                )
                                FilterChip(
                                    selected = newMode == AppCredentialMode.PASSWORD,
                                    onClick = {
                                        if (newMode != AppCredentialMode.PASSWORD) {
                                            newMode = AppCredentialMode.PASSWORD
                                            newCredential = ""
                                            confirmNewCredential = ""
                                        }
                                    },
                                    label = { Text(if (isBn) "পাসওয়ার্ড" else "Password") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("recovery_mode_chip_PASSWORD")
                                )
                            }

                            val keyboardType = if (newMode.isNumericPin) {
                                KeyboardType.NumberPassword
                            } else {
                                KeyboardType.Password
                            }
                            val visualTransform = if (showSecret) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            }
                            val showDesc = if (isBn) "দেখুন" else "Show"
                            val hideDesc = if (isBn) "লুকান" else "Hide"
                            val newCredValid = AppPinSecurityManager.validateCredential(newCredential, newMode)
                            val newCredTooShort = newCredential.isNotEmpty() && !newCredValid
                            val newMismatch = confirmNewCredential.isNotEmpty() && newCredential != confirmNewCredential

                            OutlinedTextField(
                                value = newCredential,
                                onValueChange = { raw ->
                                    newCredential = when (newMode) {
                                        AppCredentialMode.PIN -> raw.filter { it.isDigit() }.take(AppPinSecurityManager.MAX_PIN_LENGTH)
                                        AppCredentialMode.PASSWORD -> raw.take(AppPinSecurityManager.MAX_PASSWORD_LENGTH)
                                    }
                                },
                                label = {
                                    Text(
                                        when (newMode) {
                                            AppCredentialMode.PIN ->
                                                if (isBn) "নতুন পিন (সর্বনিম্ন ৬ ডিজিট)" else "New PIN (min 6 digits)"
                                            AppCredentialMode.PASSWORD ->
                                                if (isBn) "নতুন পাসওয়ার্ড (সর্বনিম্ন ৬ অক্ষর)" else "New Password (min 6 characters)"
                                        }
                                    )
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                                visualTransformation = visualTransform,
                                isError = newCredTooShort,
                                supportingText = if (newCredTooShort) {
                                    {
                                        Text(
                                            when (newMode) {
                                                AppCredentialMode.PIN ->
                                                    if (isBn) "সর্বনিম্ন ৬ ডিজিট প্রয়োজন" else "Minimum 6 digits required"
                                                AppCredentialMode.PASSWORD ->
                                                    if (isBn) "সর্বনিম্ন ৬ অক্ষর প্রয়োজন" else "Minimum 6 characters required"
                                            }
                                        )
                                    }
                                } else null,
                                trailingIcon = {
                                    IconButton(onClick = { showSecret = !showSecret }) {
                                        Icon(
                                            imageVector = if (showSecret) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showSecret) hideDesc else showDesc
                                        )
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("recovery_new_credential_input")
                            )

                            OutlinedTextField(
                                value = confirmNewCredential,
                                onValueChange = { raw ->
                                    confirmNewCredential = when (newMode) {
                                        AppCredentialMode.PIN -> raw.filter { it.isDigit() }.take(AppPinSecurityManager.MAX_PIN_LENGTH)
                                        AppCredentialMode.PASSWORD -> raw.take(AppPinSecurityManager.MAX_PASSWORD_LENGTH)
                                    }
                                },
                                label = {
                                    Text(
                                        when (newMode) {
                                            AppCredentialMode.PIN ->
                                                if (isBn) "নতুন পিন নিশ্চিত করুন" else "Confirm New PIN"
                                            AppCredentialMode.PASSWORD ->
                                                if (isBn) "নতুন পাসওয়ার্ড নিশ্চিত করুন" else "Confirm New Password"
                                        }
                                    )
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                                visualTransformation = visualTransform,
                                isError = newMismatch,
                                supportingText = if (newMismatch) {
                                    {
                                        Text(
                                            if (newMode.isNumericPin) {
                                                if (isBn) "পিন মিলছে না" else "PINs do not match"
                                            } else {
                                                if (isBn) "পাসওয়ার্ড মিলছে না" else "Passwords do not match"
                                            }
                                        )
                                    }
                                } else null,
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("recovery_confirm_credential_input")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Pinned safe bottom action bar
                HorizontalDivider(color = crystal.glassBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasQuestions) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("recovery_cancel_button")
                        ) {
                            Text(strings.cancel)
                        }
                    }

                    if (!hasQuestions) {
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(strings.close)
                        }
                    } else if (!verified) {
                        val allEntered = ansNickname.trim().isNotEmpty() &&
                            ansFavPerson.trim().isNotEmpty() &&
                            ansFavPlace.trim().isNotEmpty()
                        Button(
                            onClick = {
                                if (isCooldownActive) return@Button
                                val matched = AppPinSecurityManager.verifySecurityAnswers(
                                    childhoodNickname = ansNickname,
                                    favouritePerson = ansFavPerson,
                                    favouritePlace = ansFavPlace,
                                    nicknameHash = prefs.securityQuestionNicknameHash,
                                    favPersonHash = prefs.securityQuestionFavPersonHash,
                                    favPlaceHash = prefs.securityQuestionFavPlaceHash
                                )
                                if (matched) {
                                    haptics.trigger(HapticStyle.CONFIRM)
                                    localFailures = 0
                                    localLockoutUntil = 0L
                                    errorMessage = null
                                    onClearRecoveryFailures()
                                    verified = true
                                } else {
                                    haptics.trigger(HapticStyle.WARNING)
                                    val now = System.currentTimeMillis()
                                    val update = AppPinSecurityManager.computeRecoveryFailureCooldown(localFailures, now)
                                    localFailures = update.failedAttempts
                                    if (update.lockoutUntilMillis > 0L) {
                                        localLockoutUntil = update.lockoutUntilMillis
                                        remainingCooldownSec = update.cooldownSecondsApplied
                                    }
                                    onRecordRecoveryFailure()
                                    val attemptsLeft = (AppPinSecurityManager.RECOVERY_COOLDOWN_THRESHOLD - localFailures)
                                        .coerceAtLeast(0)
                                    errorMessage = if (update.cooldownSecondsApplied > 0) {
                                        if (isBn) {
                                            "উত্তর মেলেনি। নিরাপত্তার জন্য ${update.cooldownSecondsApplied} সেকেন্ড অপেক্ষা করুন।"
                                        } else {
                                            "Answers did not match. Wait ${update.cooldownSecondsApplied}s before retrying."
                                        }
                                    } else {
                                        if (isBn) {
                                            "এক বা একাধিক উত্তর সঠিক নয়। বাকি চেষ্টা: $attemptsLeft"
                                        } else {
                                            "One or more answers do not match. Attempts left before cooldown: $attemptsLeft"
                                        }
                                    }
                                }
                            },
                            enabled = allEntered && !isCooldownActive,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("recovery_verify_button")
                        ) {
                            Text(if (isBn) "যাচাই করুন" else "Verify Answers")
                        }
                    } else {
                        val canReset = AppPinSecurityManager.validateCredential(newCredential, newMode) &&
                            newCredential == confirmNewCredential
                        Button(
                            onClick = {
                                if (canReset) {
                                    haptics.trigger(HapticStyle.CONFIRM)
                                    onResetCredential(newCredential, newMode)
                                }
                            },
                            enabled = canReset,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("recovery_save_new_credential_button")
                        ) {
                            Text(if (isBn) "নতুন পিন সেট ও আনলক" else "Reset & Unlock")
                        }
                    }
                }
            }
        }
    }
}
