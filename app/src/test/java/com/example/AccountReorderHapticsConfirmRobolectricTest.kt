package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.AppHapticController
import com.example.core.BiometricAvailability
import com.example.core.BiometricCapabilityInfo
import com.example.core.DeviceHapticEngine
import com.example.core.HapticStyle
import com.example.core.LocalAppHaptics
import com.example.data.local.AccountEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.NetWorthSummary
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.BackupRestoreSubPage
import com.example.ui.screens.BiometricPromptRequest
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AmarHisabTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class AccountReorderHapticsConfirmRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class RecordingHapticController(
        private val enabledProvider: () -> Boolean
    ) : AppHapticController {
        val triggered = mutableListOf<HapticStyle>()
        override val isEnabled: Boolean
            get() = enabledProvider()

        override fun trigger(style: HapticStyle, force: Boolean) {
            if (isEnabled || force) {
                triggered.add(style)
            }
        }
    }

    @Test
    fun `haptic vibration engine respects enabled flag and safe fallback`() {
        var composeFallbackCount = 0
        val fakeComposeHaptic = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                composeFallbackCount++
            }
        }

        // Disabled -> strictly no vibration
        val disabledResult = DeviceHapticEngine.vibrate(
            context = null,
            view = null,
            composeHaptic = fakeComposeHaptic,
            style = HapticStyle.LIGHT_TAP,
            enabled = false,
            force = false
        )
        assertFalse(disabledResult)
        assertEquals(0, composeFallbackCount)

        // Enabled with null hardware context -> safe Compose fallback fires
        val enabledResult = DeviceHapticEngine.vibrate(
            context = null,
            view = null,
            composeHaptic = fakeComposeHaptic,
            style = HapticStyle.TOGGLE,
            enabled = true,
            force = false
        )
        assertTrue(enabledResult)
        assertEquals(1, composeFallbackCount)

        // Forced pulse (e.g. toggling haptic feedback ON) fires even before state flips
        val forcedResult = DeviceHapticEngine.vibrate(
            context = null,
            view = null,
            composeHaptic = fakeComposeHaptic,
            style = HapticStyle.TOGGLE,
            enabled = false,
            force = true
        )
        assertTrue(forcedResult)
        assertEquals(2, composeFallbackCount)
    }

    @Test
    fun `settings haptic toggle enables and disables vibration cleanly`() {
        var hapticEnabled by mutableStateOf(true)
        val recorder = RecordingHapticController { hapticEnabled }

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                CompositionLocalProvider(LocalAppHaptics provides recorder) {
                    SettingsScreen(
                        prefs = UserPrefs(
                            language = AppLanguage.EN,
                            hapticFeedbackEnabled = hapticEnabled
                        ),
                        accounts = emptyList(),
                        backupStatus = null,
                        strings = StringsProvider.english,
                        onBack = {},
                        onEditProfileBudget = {},
                        onLinkGoogleProfile = {},
                        onUnlinkGoogleAccount = {},
                        onOpenAccounts = {},
                        onSetLanguage = {},
                        onSetDarkTheme = {},
                        onSetEnableSubcategories = {},
                        onSetAutoOpenKeypad = {},
                        onSetDefaultAccount = {},
                        onSetStartOfWeek = {},
                        onSetHapticFeedback = { hapticEnabled = it },
                        onSetNotifications = { _, _, _ -> },
                        onUpdateDashboardLayout = { _, _, _ -> },
                        onSetAppLock = { _, _ -> },
                        onSetBiometricUnlock = {},
                        onLockNow = {},
                        onExportJson = {},
                        onExportCsv = {},
                        onRestoreJson = {},
                        onClearBackupStatus = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Navigate into Security & System section
        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_security_card"))
        composeRule.onNodeWithTag("settings_security_card").performClick()
        composeRule.waitForIdle()

        // Clicking a tile while enabled triggered haptic feedback
        assertTrue("Expected haptic pulse when navigating with haptics enabled", recorder.triggered.isNotEmpty())
        recorder.triggered.clear()

        // Scroll to Haptic Vibration Feedback toggle inside Security & System
        composeRule.onNodeWithTag("settings_section_list")
            .performScrollToNode(hasTestTag("settings_toggle_haptic"))
        composeRule.waitForIdle()

        // Turn Haptic Feedback OFF -> should NOT vibrate when turning off
        composeRule.onNodeWithTag("settings_toggle_haptic").performClick()
        composeRule.waitForIdle()
        assertFalse(hapticEnabled)
        assertTrue("Turning haptic OFF must stay completely silent", recorder.triggered.isEmpty())

        // Turn Haptic Feedback back ON -> fires instant confirmation toggle pulse
        composeRule.onNodeWithTag("settings_toggle_haptic").performClick()
        composeRule.waitForIdle()
        assertTrue(hapticEnabled)
        assertEquals(listOf(HapticStyle.TOGGLE), recorder.triggered)
    }

    @Test
    fun `danger zone delete all financial data requires double confirmation`() {
        var deleteCount = 0
        var lastBioPrompt: BiometricPromptRequest? = null
        val availableBio = BiometricCapabilityInfo(
            availability = BiometricAvailability.AVAILABLE,
            canUseDeviceCredential = true,
            hasFingerprint = true,
            hasFace = false
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                BackupRestoreSubPage(
                    prefs = UserPrefs(
                        language = AppLanguage.EN,
                        biometricUnlockEnabled = true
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
                    onDeleteAllFinancialData = { deleteCount++ },
                    onClearBackupStatus = {},
                    biometricCapabilityOverride = availableBio,
                    biometricAuthenticatorOverride = { req -> lastBioPrompt = req }
                )
            }
        }
        composeRule.waitForIdle()

        // Scroll to Danger Zone button and tap it
        composeRule.onNodeWithTag("backup_restore_list")
            .performScrollToNode(hasTestTag("backup_delete_all_data_button"))
        composeRule.onNodeWithTag("backup_delete_all_data_button").performClick()
        composeRule.waitForIdle()

        // Must NOT wipe immediately and must NOT show an intermediate confirmation popup;
        // goes straight into native device security verification + 3s circular hold
        assertEquals(0, deleteCount)
        composeRule.onNodeWithTag("delete_all_confirm_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("tx_security_guard_dialog").assertIsDisplayed()
        assertNotNull(lastBioPrompt)

        // Cancel security dialog -> data stays intact
        composeRule.onNodeWithTag("tx_security_cancel_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0, deleteCount)
        composeRule.onNodeWithTag("tx_security_guard_dialog").assertDoesNotExist()

        // Tap Delete All again -> native device security succeeds -> 3s circular hold modal
        lastBioPrompt = null
        composeRule.onNodeWithTag("backup_delete_all_data_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0, deleteCount)
        assertNotNull(lastBioPrompt)
        composeRule.runOnUiThread { lastBioPrompt?.onSucceeded?.invoke() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_hold_confirm_stage").assertIsDisplayed()

        // Hold for full 3 seconds -> now wipes once
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput {
            down(center)
            advanceEventTime(3150L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(1, deleteCount)
    }

    @Test
    fun `account card removes direct icons and protects edit and delete with biometric plus 3s hold`() {
        val account1 = AccountEntity(
            id = 101L,
            name = "BRAC Salary",
            type = AccountType.DEBIT_BANK,
            balance = 45000.0,
            currencyCode = "BDT",
            bankOrProvider = "BRAC Bank",
            colorArgb = 0xFF1D4ED8L
        )
        val account2 = AccountEntity(
            id = 102L,
            name = "bKash Personal",
            type = AccountType.MFS,
            balance = 8500.0,
            currencyCode = "BDT",
            bankOrProvider = "bKash",
            colorArgb = 0xFFE2136EL
        )

        var editedAccount: AccountEntity? = null
        var deletedId: Long? = null
        var lastBiometricRequest: BiometricPromptRequest? = null

        val bioCapability = BiometricCapabilityInfo(
            availability = BiometricAvailability.AVAILABLE,
            canUseDeviceCredential = true,
            hasFingerprint = true,
            hasFace = false
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                AccountsScreen(
                    accounts = listOf(account1, account2),
                    netWorth = NetWorthSummary(
                        totalAssets = 53500.0,
                        totalLiabilities = 0.0
                    ),
                    language = AppLanguage.EN,
                    strings = StringsProvider.english,
                    onBack = {},
                    onOpenAddWizard = {},
                    onDeleteAccount = { deletedId = it },
                    onEditAccount = { editedAccount = it },
                    prefs = UserPrefs(
                        language = AppLanguage.EN,
                        biometricUnlockEnabled = true,
                        appLockEnabled = false
                    ),
                    biometricCapabilityOverride = bioCapability,
                    biometricAuthenticatorOverride = { req -> lastBiometricRequest = req }
                )
            }
        }
        composeRule.waitForIdle()

        // Direct edit & delete icons on card must NOT exist
        composeRule.onNodeWithTag("edit_account_101").assertDoesNotExist()
        composeRule.onNodeWithTag("delete_account_101").assertDoesNotExist()

        // Single tap on card opens action modal with compact Edit & Delete
        composeRule.onNodeWithTag("accounts_lazy_list")
            .performScrollToNode(hasTestTag("account_card_101"))
        composeRule.onNodeWithTag("account_card_101").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("account_action_modal").assertIsDisplayed()
        composeRule.onNodeWithTag("account_action_edit_button").assertIsDisplayed()
        composeRule.onNodeWithTag("account_action_delete_button").assertIsDisplayed()

        // 1. Tap Edit -> must NOT edit immediately; triggers biometric prompt first
        composeRule.onNodeWithTag("account_action_edit_button").performClick()
        composeRule.waitForIdle()
        assertNull("Account edit must not trigger before verification + 3s hold", editedAccount)
        assertNotNull("Biometric prompt must be triggered for account edit", lastBiometricRequest)

        // Biometric succeeds -> enters 3-second circular hold stage
        composeRule.runOnIdle { lastBiometricRequest?.onSucceeded?.invoke() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_hold_confirm_stage").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_hold_circular_progress").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_hold_fingerprint_icon").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_hold_countdown_label").assertDoesNotExist()
        composeRule.onNodeWithTag("tx_hold_status_text").assertDoesNotExist()

        // Early release (< 3s) cancels safely without editing
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(1_500L)
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(250L)
        assertNull("Early release must cancel account edit safely", editedAccount)

        // Full 3-second hold executes onEditAccount
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(3_150L)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_security_guard_dialog").assertDoesNotExist()
        assertEquals(account1.id, editedAccount?.id)

        // 2. Tap card again -> Delete -> triggers biometric prompt first
        lastBiometricRequest = null
        composeRule.onNodeWithTag("account_card_101").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("account_action_delete_button").performClick()
        composeRule.waitForIdle()
        assertNull("Account must not be deleted before verification + 3s hold", deletedId)
        assertNotNull("Biometric prompt must be triggered for account delete", lastBiometricRequest)

        composeRule.runOnIdle { lastBiometricRequest?.onSucceeded?.invoke() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_hold_confirm_stage").assertIsDisplayed()

        // Early release (< 3s) cancels safely without deleting
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(1_400L)
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(250L)
        assertNull("Early release must cancel account deletion safely", deletedId)

        // Full 3-second hold deletes account
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(3_150L)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_security_guard_dialog").assertDoesNotExist()
        assertEquals(101L, deletedId)
    }

    @Test
    fun `account card long press 1s drags vertically to reorder and persists order`() {
        val accounts = listOf(
            AccountEntity(
                id = 1L,
                name = "Card One",
                type = AccountType.DEBIT_BANK,
                balance = 10000.0,
                currencyCode = "BDT",
                bankOrProvider = "BRAC Bank",
                colorArgb = 0xFF1D4ED8L
            ),
            AccountEntity(
                id = 2L,
                name = "Card Two",
                type = AccountType.MFS,
                balance = 5000.0,
                currencyCode = "BDT",
                bankOrProvider = "bKash",
                colorArgb = 0xFFE2136EL
            ),
            AccountEntity(
                id = 3L,
                name = "Card Three",
                type = AccountType.CASH,
                balance = 2000.0,
                currencyCode = "BDT",
                bankOrProvider = "Cash",
                colorArgb = 0xFF059669L
            )
        )

        var savedOrder: List<Long>? = null
        val recorder = RecordingHapticController { true }

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                CompositionLocalProvider(LocalAppHaptics provides recorder) {
                    AccountsScreen(
                        accounts = accounts,
                        netWorth = NetWorthSummary(
                            totalAssets = 17000.0,
                            totalLiabilities = 0.0
                        ),
                        language = AppLanguage.EN,
                        strings = StringsProvider.english,
                        onBack = {},
                        onOpenAddWizard = {},
                        onDeleteAccount = {},
                        onReorderAccounts = { savedOrder = it }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Scroll first card into view
        composeRule.onNodeWithTag("accounts_lazy_list")
            .performScrollToNode(hasTestTag("account_card_1"))
        composeRule.waitForIdle()

        // Short press (< 1000ms) opens tap action modal rather than reordering
        composeRule.onNodeWithTag("account_card_1").performTouchInput {
            down(center)
            advanceEventTime(250L)
            up()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("account_action_modal").assertIsDisplayed()
        assertEquals(null, savedOrder)
        composeRule.onNodeWithTag("account_action_cancel_button").performClick()
        composeRule.waitForIdle()

        recorder.triggered.clear()

        // Hold >= 1000ms and drag downward past Card Two
        composeRule.onNodeWithTag("account_card_1").performTouchInput {
            down(center)
            advanceEventTime(1050L)
            moveBy(Offset(0f, 360f))
            advanceEventTime(100L)
            moveBy(Offset(0f, 220f))
            advanceEventTime(100L)
            up()
        }
        composeRule.waitForIdle()

        val finalOrder = requireNotNull(savedOrder) {
            "Expected onReorderAccounts to be invoked after 1s long-press drag"
        }
        assertEquals(setOf(1L, 2L, 3L), finalOrder.toSet())
        assertTrue("Card 1 should have moved below index 0, got $finalOrder", finalOrder.first() != 1L)
        assertTrue("Expected LONG_PRESS haptic on drag start", recorder.triggered.contains(HapticStyle.LONG_PRESS))
        assertTrue("Expected DRAG_STEP haptic on reorder swap", recorder.triggered.contains(HapticStyle.DRAG_STEP))

        // Verify persistence via UserPreferencesRepository across reads
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsRepo = UserPreferencesRepository(context)
        runBlocking {
            prefsRepo.setAccountOrder(finalOrder)
            val restored = prefsRepo.userPrefs.first().accountOrder
            assertEquals(finalOrder, restored)
        }
    }
}
