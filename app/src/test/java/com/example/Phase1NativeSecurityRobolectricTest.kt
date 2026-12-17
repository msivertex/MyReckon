package com.example

import android.os.Build
import androidx.biometric.BiometricManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.example.core.AppCredentialMode
import com.example.core.BiometricAuthHelper
import com.example.core.BiometricAvailability
import com.example.core.BiometricCapabilityInfo
import com.example.data.local.UserPrefs
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.BiometricPromptRequest
import com.example.ui.screens.ProtectedEntityType
import com.example.ui.screens.ProtectedTransactionAction
import com.example.ui.screens.TransactionActionSecurityDialog
import com.example.ui.theme.AmarHisabTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class Phase1NativeSecurityRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun biometricAuthHelper_resolvesNativeBiometricPlusDeviceCredentialOnApi30AndLegacy() {
        // API 30+ with biometrics + device lock -> BIOMETRIC_STRONG | BIOMETRIC_WEAK | DEVICE_CREDENTIAL
        val api30Combined = BiometricAuthHelper.resolveAllowedAuthenticators(
            sdkInt = Build.VERSION_CODES.R,
            allowDeviceCredentialFallback = true,
            availability = BiometricAvailability.AVAILABLE,
            canUseDeviceCred = true
        )
        assertTrue(BiometricAuthHelper.usesDeviceCredential(api30Combined))
        assertEquals(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            api30Combined
        )

        // API 29 with biometrics + device lock -> BIOMETRIC_WEAK | DEVICE_CREDENTIAL (safe for Android 10)
        val api29Combined = BiometricAuthHelper.resolveAllowedAuthenticators(
            sdkInt = Build.VERSION_CODES.Q,
            allowDeviceCredentialFallback = true,
            availability = BiometricAvailability.AVAILABLE,
            canUseDeviceCred = true
        )
        assertTrue(BiometricAuthHelper.usesDeviceCredential(api29Combined))
        assertEquals(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            api29Combined
        )

        // Device PIN/password only (e.g., tablet/desktop/no fingerprint enrolled) -> still supports DEVICE_CREDENTIAL
        val deviceCredOnly = BiometricAuthHelper.resolveAllowedAuthenticators(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            allowDeviceCredentialFallback = true,
            availability = BiometricAvailability.UNAVAILABLE,
            canUseDeviceCred = true
        )
        assertTrue(BiometricAuthHelper.usesDeviceCredential(deviceCredOnly))

        // No biometrics and no OS screen lock -> cleanly returns 0 without crashing
        val noneConfigured = BiometricAuthHelper.resolveAllowedAuthenticators(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            allowDeviceCredentialFallback = true,
            availability = BiometricAvailability.NONE_ENROLLED,
            canUseDeviceCred = false
        )
        assertEquals(0, noneConfigured)
        assertFalse(BiometricAuthHelper.usesDeviceCredential(noneConfigured))
    }

    @Test
    fun appLockScreen_promptsNativeBiometricWithDeviceCredentialFallback() {
        var capturedRequest: BiometricPromptRequest? = null
        var unlockedCount = 0

        val bioAndDeviceLock = BiometricCapabilityInfo(
            availability = BiometricAvailability.AVAILABLE,
            canUseDeviceCredential = true,
            hasFingerprint = true,
            hasFace = true
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                AppLockScreen(
                    expectedPin = "2580",
                    biometricEnabled = true,
                    hapticEnabled = false,
                    strings = StringsProvider.english,
                    onUnlocked = { unlockedCount++ },
                    capabilityOverride = bioAndDeviceLock,
                    biometricAuthenticatorOverride = { req -> capturedRequest = req }
                )
            }
        }
        composeRule.waitForIdle()

        assertNotNull("Native OS biometric prompt must launch automatically", capturedRequest)
        assertTrue(
            "Native OS prompt must allow OS Device PIN / Password / Pattern fallback even when App PIN exists",
            capturedRequest!!.allowDeviceCredentialFallback
        )
        composeRule.onNodeWithText("Biometric & Device PIN ready").assertIsDisplayed()
        composeRule.onNodeWithText("Unlock with Biometric / Device PIN").assertIsDisplayed()

        // Device authentication succeeds -> unlocks vault
        composeRule.runOnUiThread { capturedRequest?.onSucceeded?.invoke() }
        composeRule.waitForIdle()
        assertEquals(1, unlockedCount)
    }

    @Test
    fun appLockScreen_deviceCredentialOnlyDesktopOrTablet_unlocksViaNativeOsPrompt() {
        var capturedRequest: BiometricPromptRequest? = null
        var unlockedCount = 0

        val deviceLockOnlyCapability = BiometricCapabilityInfo(
            availability = BiometricAvailability.UNAVAILABLE,
            canUseDeviceCredential = true,
            hasFingerprint = false,
            hasFace = false
        )
        assertTrue(deviceLockOnlyCapability.isDeviceCredentialOnly)
        assertTrue(deviceLockOnlyCapability.canAuthenticate)

        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = false) {
                AppLockScreen(
                    expectedPin = "",
                    biometricEnabled = true,
                    hapticEnabled = false,
                    strings = StringsProvider.english,
                    onUnlocked = { unlockedCount++ },
                    capabilityOverride = deviceLockOnlyCapability,
                    biometricAuthenticatorOverride = { req -> capturedRequest = req }
                )
            }
        }
        composeRule.waitForIdle()

        assertNotNull("Native OS device PIN/password prompt must launch on biometric-less devices", capturedRequest)
        assertTrue(capturedRequest!!.allowDeviceCredentialFallback)
        composeRule.onNodeWithText("Device PIN / Password ready").assertIsDisplayed()

        composeRule.runOnUiThread { capturedRequest?.onSucceeded?.invoke() }
        composeRule.waitForIdle()
        assertEquals(1, unlockedCount)
    }

    @Test
    fun appLockScreen_noOsLockAndNoAppPin_promptsToSetAppPinBeforeOpeningApp() {
        var unlockedCount = 0
        var savedPin: String? = null
        var savedMode: AppCredentialMode? = null

        val noSecurityCapability = BiometricCapabilityInfo(
            availability = BiometricAvailability.NONE_ENROLLED,
            canUseDeviceCredential = false,
            hasFingerprint = false,
            hasFace = false
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                AppLockScreen(
                    expectedPin = "",
                    biometricEnabled = true,
                    hapticEnabled = false,
                    strings = StringsProvider.english,
                    onUnlocked = { unlockedCount++ },
                    capabilityOverride = noSecurityCapability,
                    onSetupAppCredentialWithQuestions = { cred, mode, _, _, _ ->
                        savedPin = cred
                        savedMode = mode
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // Never bypasses unauthenticated: prompts user to set an App PIN (defaulting to 6-digit PIN)
        composeRule.onNodeWithTag("lock_no_os_security_continue_button").assertDoesNotExist()
        composeRule.onNodeWithTag("lock_setup_app_pin_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("app_credential_setup_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("pin_setup_input").performTextInput("789456")
        composeRule.onNodeWithTag("pin_confirm_input").performTextInput("789456")
        composeRule.onNodeWithTag("security_q_nickname_input").performScrollTo().performTextInput("Bubu")
        composeRule.onNodeWithTag("security_q_fav_person_input").performScrollTo().performTextInput("Mom")
        composeRule.onNodeWithTag("security_q_fav_place_input").performScrollTo().performTextInput("Dhaka")
        composeRule.onNodeWithTag("pin_setup_save_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals("789456", savedPin)
        assertEquals(AppCredentialMode.PIN, savedMode)
        assertEquals(1, unlockedCount)
    }

    @Test
    fun highRiskSecurityDialog_usesNativeDeviceCredentialFallbackAndKeepsClean3sHold() {
        var capturedRequest: BiometricPromptRequest? = null
        var confirmedCount = 0

        val bioAndDeviceLock = BiometricCapabilityInfo(
            availability = BiometricAvailability.AVAILABLE,
            canUseDeviceCredential = true,
            hasFingerprint = true,
            hasFace = false
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                TransactionActionSecurityDialog(
                    action = ProtectedTransactionAction.DELETE,
                    entityType = ProtectedEntityType.TRANSACTION,
                    txSummaryTitle = "Grocery Store",
                    txFormattedAmount = "BDT 2,500",
                    prefs = UserPrefs(
                        language = AppLanguage.EN,
                        appLockEnabled = true,
                        appLockPin = "1234",
                        biometricUnlockEnabled = true
                    ),
                    language = AppLanguage.EN,
                    strings = StringsProvider.english,
                    onConfirmed = { confirmedCount++ },
                    onDismiss = {},
                    biometricCapabilityOverride = bioAndDeviceLock,
                    biometricAuthenticatorOverride = { req -> capturedRequest = req }
                )
            }
        }
        composeRule.waitForIdle()

        assertNotNull(capturedRequest)
        assertTrue(
            "High-risk verification must enable native OS device PIN/password/pattern fallback",
            capturedRequest!!.allowDeviceCredentialFallback
        )
        assertEquals(0, confirmedCount)

        // Native OS auth succeeds -> enters clean 3-second circular fingerprint-hold modal
        composeRule.runOnUiThread { capturedRequest?.onSucceeded?.invoke() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tx_hold_confirm_stage").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_hold_fingerprint_icon", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("tx_hold_countdown_text").assertDoesNotExist()
        composeRule.onNodeWithTag("tx_hold_status_text").assertDoesNotExist()

        // Early release (<3000ms) aborts safely
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput {
            down(center)
            advanceEventTime(1200L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(0, confirmedCount)

        // Full 3000ms hold confirms action once
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput {
            down(center)
            advanceEventTime(3150L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(1, confirmedCount)
    }

    @Test
    fun highRiskSecurityDialog_noOsLockAndNoAppPin_promptsAppPinSetupBefore3SecondCircularHold() {
        var confirmedCount = 0
        var savedPin: String? = null

        val noSecurityCapability = BiometricCapabilityInfo(
            availability = BiometricAvailability.UNAVAILABLE,
            canUseDeviceCredential = false,
            hasFingerprint = false,
            hasFace = false
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                TransactionActionSecurityDialog(
                    action = ProtectedTransactionAction.DELETE,
                    entityType = ProtectedEntityType.ACCOUNT,
                    txSummaryTitle = "NBK Salary",
                    txFormattedAmount = "KWD 850.000",
                    prefs = UserPrefs(
                        language = AppLanguage.EN,
                        appLockEnabled = false,
                        appLockPin = "",
                        biometricUnlockEnabled = false
                    ),
                    language = AppLanguage.EN,
                    strings = StringsProvider.english,
                    onConfirmed = { confirmedCount++ },
                    onDismiss = {},
                    biometricCapabilityOverride = noSecurityCapability,
                    onSetupAppCredentialWithQuestions = { cred, _, _, _, _ -> savedPin = cred }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tx_security_setup_pin_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pin_setup_input").performTextInput("112233")
        composeRule.onNodeWithTag("pin_confirm_input").performTextInput("112233")
        composeRule.onNodeWithTag("security_q_nickname_input").performScrollTo().performTextInput("Chotu")
        composeRule.onNodeWithTag("security_q_fav_person_input").performScrollTo().performTextInput("Dad")
        composeRule.onNodeWithTag("security_q_fav_place_input").performScrollTo().performTextInput("Cox")
        composeRule.onNodeWithTag("pin_setup_save_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals("112233", savedPin)
        composeRule.onNodeWithTag("tx_hold_confirm_stage").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_hold_fingerprint_icon", useUnmergedTree = true).assertIsDisplayed()

        // Full 3000ms hold completes action safely
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput {
            down(center)
            advanceEventTime(3150L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(1, confirmedCount)
    }
}
