package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.example.core.AppCredentialMode
import com.example.core.AppPinSecurityManager
import com.example.core.BiometricAvailability
import com.example.core.BiometricCapabilityInfo
import com.example.data.local.UserPrefs
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.BackupRestoreSubPage
import com.example.ui.screens.BiometricPromptRequest
import com.example.ui.theme.AmarHisabTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class DangerZoneSecurityHoldRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val availableBioCapability = BiometricCapabilityInfo(
        availability = BiometricAvailability.AVAILABLE,
        canUseDeviceCredential = true,
        hasFingerprint = true,
        hasFace = false
    )

    private val unavailableBioCapability = BiometricCapabilityInfo(
        availability = BiometricAvailability.UNAVAILABLE,
        canUseDeviceCredential = false,
        hasFingerprint = false,
        hasFace = false
    )

    @Test
    fun dangerZoneDeleteAll_removesWarningTextAndIntermediatePopup_andRunsDeviceSecurityThen3SecondHold() {
        var wipeCount = 0
        var lastPrompt: BiometricPromptRequest? = null

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                BackupRestoreSubPage(
                    prefs = UserPrefs(
                        language = AppLanguage.BN,
                        appLockEnabled = true,
                        appLockPin = "4321",
                        biometricUnlockEnabled = true
                    ),
                    backupStatus = null,
                    isGoogleSignInLoading = false,
                    googleNotice = null,
                    strings = StringsProvider.bangla,
                    onBack = {},
                    onExportJsonClick = {},
                    onExportCsvClick = {},
                    onImportRestoreClick = {},
                    onDownloadSampleTemplateClick = {},
                    onTriggerGoogleSignIn = {},
                    onDeleteAllFinancialData = { wipeCount++ },
                    onClearBackupStatus = {},
                    biometricCapabilityOverride = availableBioCapability,
                    biometricAuthenticatorOverride = { req -> lastPrompt = req }
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Small warning text beneath the red button must NOT exist
        composeRule.onNodeWithTag("backup_restore_list")
            .performScrollToNode(hasTestTag("backup_delete_all_data_button"))
        composeRule.onNodeWithText(StringsProvider.bangla.backupRestore.deleteAllDataDesc)
            .assertDoesNotExist()

        // 2. Tap "সমস্ত আর্থিক তথ্য মুছে ফেলুন" -> NO intermediate popup; goes directly to device security verification
        composeRule.onNodeWithTag("backup_delete_all_data_button").performClick()
        composeRule.waitForIdle()

        assertEquals(0, wipeCount)
        composeRule.onNodeWithTag("delete_all_confirm_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("tx_security_guard_dialog").assertIsDisplayed()
        assertNotNull("Device security prompt should launch immediately", lastPrompt)

        // 3. Device security succeeds -> transitions to clean 3-second circular hold with centered Fingerprint icon
        composeRule.runOnUiThread { lastPrompt?.onSucceeded?.invoke() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tx_hold_confirm_stage").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_hold_circular_progress").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_hold_fingerprint_icon", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("tx_hold_countdown_text").assertDoesNotExist()
        composeRule.onNodeWithTag("tx_hold_status_text").assertDoesNotExist()
        assertEquals(0, wipeCount)

        // 4. Early release at 1500ms (< 3000ms) -> safely aborts without deleting anything
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput {
            down(center)
            advanceEventTime(1500L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals("Early release before 3s must NOT delete financial data", 0, wipeCount)
        composeRule.onNodeWithTag("tx_hold_confirm_stage").assertIsDisplayed()

        // 5. Cancel button aborts safely without deleting anything
        composeRule.onNodeWithTag("tx_hold_cancel_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0, wipeCount)
        composeRule.onNodeWithTag("tx_security_guard_dialog").assertDoesNotExist()

        // 6. Re-open, authenticate again, and complete full 3-second (3000ms) hold -> executes wipe once
        lastPrompt = null
        composeRule.onNodeWithTag("backup_delete_all_data_button").performClick()
        composeRule.waitForIdle()
        assertNotNull(lastPrompt)
        composeRule.runOnUiThread { lastPrompt?.onSucceeded?.invoke() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput {
            down(center)
            advanceEventTime(3150L)
            up()
        }
        composeRule.waitForIdle()

        assertEquals("Full 3-second hold must execute permanent wipe exactly once", 1, wipeCount)
        composeRule.onNodeWithTag("tx_security_guard_dialog").assertDoesNotExist()
    }

    @Test
    fun dangerZoneDeleteAll_withoutDeviceLock_uses6PlusDigitAppPinFallbackAndFull3SecondHold() {
        var wipeCount = 0

        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = false) {
                BackupRestoreSubPage(
                    prefs = UserPrefs(
                        language = AppLanguage.EN,
                        appLockEnabled = true,
                        appLockCredentialHash = AppPinSecurityManager.hashSecret("65432109"),
                        appLockCredentialMode = AppCredentialMode.PIN.name,
                        biometricUnlockEnabled = false
                    ),
                    backupStatus = null,
                    isGoogleSignInLoading = false,
                    googleNotice = null,
                    strings = StringsProvider.english,
                    onBack = {},
                    onExportJsonClick = {},
                    onExportCsvClick = {},
                    onImportRestoreClick = {},
                    onDownloadSampleTemplateClick = {},
                    onTriggerGoogleSignIn = {},
                    onDeleteAllFinancialData = { wipeCount++ },
                    onClearBackupStatus = {},
                    biometricCapabilityOverride = unavailableBioCapability
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("backup_restore_list")
            .performScrollToNode(hasTestTag("backup_delete_all_data_button"))
        composeRule.onNodeWithTag("backup_delete_all_data_button").performClick()
        composeRule.waitForIdle()

        // No intermediate popup; 6+ digit PIN pad appears immediately when device lock is unavailable
        composeRule.onNodeWithTag("delete_all_confirm_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("tx_security_pin_pad").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_security_pin_dots").assertIsDisplayed()

        // Wrong 6-digit PIN is rejected on submit
        listOf("1", "1", "1", "1", "1", "1").forEach { d ->
            composeRule.onNodeWithTag("tx_security_pin_key_$d").performScrollTo().performClick()
        }
        composeRule.onNodeWithTag("tx_security_pin_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_security_pin_error").assertIsDisplayed()
        assertEquals(0, wipeCount)

        // Correct 8-digit PIN unlocks 3-second circular hold stage
        listOf("6", "5", "4", "3", "2", "1", "0", "9").forEach { d ->
            composeRule.onNodeWithTag("tx_security_pin_key_$d").performScrollTo().performClick()
        }
        composeRule.onNodeWithTag("tx_security_pin_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_hold_confirm_stage").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_hold_fingerprint_icon", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(0, wipeCount)

        // Complete 3000ms hold -> executes permanent wipe
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput {
            down(center)
            advanceEventTime(3150L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(1, wipeCount)
    }

    @Test
    fun dangerZoneDeleteAll_withoutDeviceLockOrAppPin_promptsToSet6DigitAppPinBefore3SecondHold() {
        var wipeCount = 0

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                BackupRestoreSubPage(
                    prefs = UserPrefs(
                        language = AppLanguage.EN,
                        appLockEnabled = false,
                        appLockPin = "",
                        biometricUnlockEnabled = false
                    ),
                    backupStatus = null,
                    isGoogleSignInLoading = false,
                    googleNotice = null,
                    strings = StringsProvider.english,
                    onBack = {},
                    onExportJsonClick = {},
                    onExportCsvClick = {},
                    onImportRestoreClick = {},
                    onDownloadSampleTemplateClick = {},
                    onTriggerGoogleSignIn = {},
                    onDeleteAllFinancialData = { wipeCount++ },
                    onClearBackupStatus = {},
                    biometricCapabilityOverride = unavailableBioCapability
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("backup_restore_list")
            .performScrollToNode(hasTestTag("backup_delete_all_data_button"))
        composeRule.onNodeWithTag("backup_delete_all_data_button").performClick()
        composeRule.waitForIdle()

        // Prompts to set an App PIN (supporting 6-digit PIN by default) — never bypasses unauthenticated
        composeRule.onNodeWithTag("tx_security_setup_pin_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_credential_setup_dialog").assertIsDisplayed()

        // Enter 6-digit PIN + 3 security questions
        composeRule.onNodeWithTag("pin_setup_input").performTextInput("123456")
        composeRule.onNodeWithTag("pin_confirm_input").performTextInput("123456")
        composeRule.onNodeWithTag("security_q_nickname_input").performScrollTo().performTextInput("Rafi")
        composeRule.onNodeWithTag("security_q_fav_person_input").performScrollTo().performTextInput("Mom")
        composeRule.onNodeWithTag("security_q_fav_place_input").performScrollTo().performTextInput("Sylhet")
        composeRule.onNodeWithTag("pin_setup_save_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        // Transitions straight into the 3-second circular fingerprint hold
        composeRule.onNodeWithTag("tx_hold_confirm_stage").assertIsDisplayed()
        composeRule.onNodeWithText("Hold 3s to Delete").assertIsDisplayed()
        assertEquals(0, wipeCount)

        // Quick tap does NOT wipe
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput {
            down(center)
            advanceEventTime(500L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(0, wipeCount)

        // Full 3-second hold wipes once
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput {
            down(center)
            advanceEventTime(3150L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(1, wipeCount)
    }
}
