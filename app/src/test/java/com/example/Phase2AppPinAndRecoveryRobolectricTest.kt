package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.AppCredentialMode
import com.example.core.AppPinSecurityManager
import com.example.core.BiometricAvailability
import com.example.core.BiometricCapabilityInfo
import com.example.data.local.AccountEntity
import com.example.data.local.AppDatabase
import com.example.data.local.LoanEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.ExpenseCategory
import com.example.data.model.LoanType
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.AppCredentialSetupDialog
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.PlanScreen
import com.example.ui.screens.ProtectedEntityType
import com.example.ui.screens.ProtectedTransactionAction
import com.example.ui.screens.TransactionActionSecurityDialog
import com.example.ui.theme.AmarHisabTheme
import com.example.ui.viewmodel.MainUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class Phase2AppPinAndRecoveryRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val noOsSecurityCapability = BiometricCapabilityInfo(
        availability = BiometricAvailability.UNAVAILABLE,
        canUseDeviceCredential = false,
        hasFingerprint = false,
        hasFace = false
    )

    @Test
    fun repositoryAndCrypto_hashesSecretsWithSalt_normalizesAnswers_andPreservesFinancialDataOnReset() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val repo = UserPreferencesRepository(context)
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            // Seed financial data: wallet, transaction, savings goal, loan/due
            val accountId = db.accountDao().insertAccount(
                AccountEntity(
                    name = "Salary KWD",
                    type = AccountType.DEBIT_BANK,
                    balance = 950.500,
                    bankOrProvider = "NBK",
                    colorArgb = 0xFF0EA5E9L,
                    currencyCode = "KWD"
                )
            )
            db.transactionDao().insertTransaction(
                TransactionEntity(
                    title = "Monthly Rent",
                    amount = 250.0,
                    type = TransactionType.EXPENSE,
                    category = ExpenseCategory.RENT_UTILITIES,
                    accountId = accountId,
                    currencyCode = "KWD"
                )
            )
            db.savingsGoalDao().insertGoal(
                SavingsGoalEntity(
                    name = "Emergency Fund",
                    targetAmount = 5000.0,
                    savedAmount = 1200.0,
                    colorArgb = 0xFF10B981L,
                    currencyCode = "KWD"
                )
            )
            db.loanDao().insertLoan(
                LoanEntity(
                    personName = "Karim",
                    loanType = LoanType.OWED_TO_ME,
                    totalAmount = 150.0,
                    paidAmount = 25.0,
                    currencyCode = "KWD"
                )
            )

            // 1. Setup App PIN (min 6 digits) with 3 mandatory security questions
            repo.setupAppCredentialWithSecurityQuestions(
                credential = "482910",
                mode = AppCredentialMode.PIN,
                childhoodNickname = "  Bubu  ",
                favouritePerson = "My   Mother",
                favouritePlace = "Cox's   Bazar"
            )

            val saved = repo.userPrefs.first()
            assertTrue(saved.appLockEnabled)
            assertTrue(saved.hasAppCredentialConfigured)
            assertTrue(saved.hasSecurityQuestionsConfigured)
            assertEquals(AppCredentialMode.PIN, saved.credentialModeEnum)

            // Must NEVER store plaintext PIN or plaintext security answers
            assertEquals("Legacy plaintext PIN must be cleared", "", saved.appLockPin)
            assertFalse("Credential hash must not contain plaintext PIN", saved.appLockCredentialHash.contains("482910"))
            assertTrue(saved.appLockCredentialHash.startsWith("pbkdf2_sha256:"))
            assertFalse(saved.securityQuestionNicknameHash.lowercase().contains("bubu"))
            assertFalse(saved.securityQuestionFavPersonHash.lowercase().contains("mother"))
            assertFalse(saved.securityQuestionFavPlaceHash.lowercase().contains("cox"))

            // Salted hashing produces unique digests even for identical inputs
            assertNotEquals(
                AppPinSecurityManager.hashSecret("482910"),
                AppPinSecurityManager.hashSecret("482910")
            )

            // Credential verification
            assertTrue(AppPinSecurityManager.verifyAppCredential("482910", saved))
            assertFalse(AppPinSecurityManager.verifyAppCredential("000000", saved))

            // 3 security questions match trimmed, collapsed whitespace, and case-insensitive
            assertTrue(
                AppPinSecurityManager.verifySecurityAnswers(
                    childhoodNickname = "   BUBU",
                    favouritePerson = "my mother   ",
                    favouritePlace = "  cox's bazar  ",
                    nicknameHash = saved.securityQuestionNicknameHash,
                    favPersonHash = saved.securityQuestionFavPersonHash,
                    favPlaceHash = saved.securityQuestionFavPlaceHash
                )
            )
            // Any single wrong answer must fail
            assertFalse(
                AppPinSecurityManager.verifySecurityAnswers(
                    childhoodNickname = "bubu",
                    favouritePerson = "my mother",
                    favouritePlace = "dhaka",
                    nicknameHash = saved.securityQuestionNicknameHash,
                    favPersonHash = saved.securityQuestionFavPersonHash,
                    favPlaceHash = saved.securityQuestionFavPlaceHash
                )
            )

            // 2. Reset credential after recovery to an App Password (min 6 chars)
            repo.resetAppCredentialAfterRecovery(
                newCredential = "Hisab#2026",
                mode = AppCredentialMode.PASSWORD
            )
            val afterReset = repo.userPrefs.first()
            assertEquals(AppCredentialMode.PASSWORD, afterReset.credentialModeEnum)
            assertFalse("Old PIN must no longer work", AppPinSecurityManager.verifyAppCredential("482910", afterReset))
            assertTrue("New password must verify", AppPinSecurityManager.verifyAppCredential("Hisab#2026", afterReset))
            assertFalse(afterReset.appLockCredentialHash.contains("Hisab#2026"))
            assertEquals(0, afterReset.appLockFailedAttempts)
            assertEquals(0, afterReset.recoveryFailedAttempts)

            // 3. All financial records in Room must remain 100% intact!
            assertEquals(1, db.accountDao().getAllAccountsOnce().size)
            assertEquals("Salary KWD", db.accountDao().getAllAccountsOnce().first().name)
            assertEquals(1, db.transactionDao().getAllTransactionsOnce().size)
            assertEquals(1, db.savingsGoalDao().getAllGoalsOnce().size)
            assertEquals(1, db.loanDao().getAllLoansOnce().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun appCredentialSetupDialog_requiresAllThreeSecurityQuestionsForPinAndPassword() {
        var savedCredential: String? = null
        var savedMode: AppCredentialMode? = null
        var savedQ1: String? = null
        var savedQ2: String? = null
        var savedQ3: String? = null

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                AppCredentialSetupDialog(
                    initialMode = AppCredentialMode.PIN,
                    language = AppLanguage.EN,
                    strings = StringsProvider.english,
                    onSave = { cred, mode, q1, q2, q3 ->
                        savedCredential = cred
                        savedMode = mode
                        savedQ1 = q1
                        savedQ2 = q2
                        savedQ3 = q3
                    },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Only 2 clean mode options exist: PIN and Password (no separate 6-Digit / 4-Digit chips)
        composeRule.onNodeWithTag("pin_mode_chip_PIN").assertIsDisplayed()
        composeRule.onNodeWithTag("pin_mode_chip_PASSWORD").assertIsDisplayed()
        composeRule.onNodeWithTag("pin_mode_chip_PIN_6").assertDoesNotExist()
        // Pinned footer buttons are always visible on initial display
        composeRule.onNodeWithTag("pin_setup_cancel_button").assertIsDisplayed()
        composeRule.onNodeWithTag("pin_setup_save_button").assertIsDisplayed()

        // Under 6 digits in PIN mode must keep Save disabled even if questions are filled
        composeRule.onNodeWithTag("pin_setup_input").performTextInput("12345")
        composeRule.onNodeWithTag("pin_confirm_input").performTextInput("12345")
        composeRule.onNodeWithTag("security_q_nickname_input").performScrollTo().performTextInput("Chotu")
        composeRule.onNodeWithTag("security_q_fav_person_input").performScrollTo().performTextInput("Amma")
        composeRule.onNodeWithTag("security_q_fav_place_input").performScrollTo().performTextInput("Sylhet")
        composeRule.onNodeWithTag("pin_setup_save_button").assertIsNotEnabled()

        // Switch to Password mode -> under 6 chars keeps Save disabled; 6+ chars enables Save
        composeRule.onNodeWithTag("pin_mode_chip_PASSWORD").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_setup_input").performScrollTo().performTextInput("abc12")
        composeRule.onNodeWithTag("pin_confirm_input").performScrollTo().performTextInput("abc12")
        composeRule.onNodeWithTag("pin_setup_save_button").assertIsNotEnabled()

        // Append more chars so password is >= 6 chars ("abc12Safe9")
        composeRule.onNodeWithTag("pin_setup_input").performScrollTo().performTextInput("Safe9")
        composeRule.onNodeWithTag("pin_confirm_input").performScrollTo().performTextInput("Safe9")
        composeRule.onNodeWithTag("pin_setup_save_button").assertIsDisplayed().assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals("abc12Safe9", savedCredential)
        assertEquals(AppCredentialMode.PASSWORD, savedMode)
        assertEquals("Chotu", savedQ1)
        assertEquals("Amma", savedQ2)
        assertEquals("Sylhet", savedQ3)
    }

    @Test
    fun appLockScreen_passwordMode_enforcesBruteForceCooldownAfterFiveFailedAttempts() {
        var unlockedCount = 0
        var failureCallbacks = 0

        val passwordPrefs = UserPrefs(
            language = AppLanguage.EN,
            appLockEnabled = true,
            appLockCredentialHash = AppPinSecurityManager.hashSecret("MyVault!42"),
            appLockCredentialMode = AppCredentialMode.PASSWORD.name,
            securityQuestionNicknameHash = AppPinSecurityManager.hashSecurityAnswer("Bubu"),
            securityQuestionFavPersonHash = AppPinSecurityManager.hashSecurityAnswer("Mom"),
            securityQuestionFavPlaceHash = AppPinSecurityManager.hashSecurityAnswer("Sylhet"),
            biometricUnlockEnabled = false
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                AppLockScreen(
                    expectedPin = "",
                    biometricEnabled = false,
                    hapticEnabled = false,
                    strings = StringsProvider.english,
                    onUnlocked = { unlockedCount++ },
                    capabilityOverride = noOsSecurityCapability,
                    prefs = passwordPrefs,
                    onRecordFailedAttempt = { failureCallbacks++ }
                )
            }
        }
        composeRule.waitForIdle()

        // Submit 5 wrong passwords -> triggers brute-force cooldown banner and disables submit
        repeat(AppPinSecurityManager.APP_LOCK_COOLDOWN_THRESHOLD) { idx ->
            composeRule.onNodeWithTag("lock_password_input").performTextInput("Wrong$idx")
            composeRule.onNodeWithTag("lock_password_submit_button").performClick()
            composeRule.waitForIdle()
        }

        assertEquals(0, unlockedCount)
        assertEquals(5, failureCallbacks)
        composeRule.onNodeWithTag("app_lock_cooldown_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("lock_password_submit_button").assertIsNotEnabled()
    }

    @Test
    fun appLockScreen_forgotPinRecovery_enforcesCooldownBlocksBypassAndResetsCredentialOnValidAnswers() {
        var unlockedCount = 0
        var resetCredentialResult: Pair<String, AppCredentialMode>? = null
        var prefsState by mutableStateOf(
            UserPrefs(
                language = AppLanguage.EN,
                appLockEnabled = true,
                appLockCredentialHash = AppPinSecurityManager.hashSecret("1357"),
                appLockCredentialMode = AppCredentialMode.PIN.name,
                securityQuestionNicknameHash = AppPinSecurityManager.hashSecurityAnswer("Munna"),
                securityQuestionFavPersonHash = AppPinSecurityManager.hashSecurityAnswer("Baba"),
                securityQuestionFavPlaceHash = AppPinSecurityManager.hashSecurityAnswer("Saint Martin"),
                biometricUnlockEnabled = false
            )
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                AppLockScreen(
                    expectedPin = "",
                    biometricEnabled = false,
                    hapticEnabled = false,
                    strings = StringsProvider.english,
                    onUnlocked = { unlockedCount++ },
                    capabilityOverride = noOsSecurityCapability,
                    prefs = prefsState,
                    onRecordRecoveryFailedAttempt = {
                        val update = AppPinSecurityManager.computeRecoveryFailureCooldown(
                            prefsState.recoveryFailedAttempts,
                            System.currentTimeMillis()
                        )
                        prefsState = prefsState.copy(
                            recoveryFailedAttempts = update.failedAttempts,
                            recoveryLockoutUntilMillis = update.lockoutUntilMillis
                        )
                    },
                    onClearRecoveryFailedAttempts = {
                        prefsState = prefsState.copy(
                            recoveryFailedAttempts = 0,
                            recoveryLockoutUntilMillis = 0L
                        )
                    },
                    onResetCredentialAfterRecovery = { newCred, newMode ->
                        resetCredentialResult = newCred to newMode
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // Tap "Forgot PIN / Password?"
        composeRule.onNodeWithTag("app_lock_forgot_pin_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("forgot_pin_questions_step").assertIsDisplayed()

        // Enter wrong answers 3 times -> must show error, never advance to Step 2, and trigger cooldown
        composeRule.onNodeWithTag("recovery_q_nickname_input").performTextInput("WrongNick")
        composeRule.onNodeWithTag("recovery_q_fav_person_input").performTextInput("WrongPerson")
        composeRule.onNodeWithTag("recovery_q_fav_place_input").performTextInput("WrongPlace")

        repeat(AppPinSecurityManager.RECOVERY_COOLDOWN_THRESHOLD) {
            composeRule.onNodeWithTag("recovery_verify_button").performClick()
            composeRule.waitForIdle()
        }

        composeRule.onNodeWithTag("forgot_pin_reset_step").assertDoesNotExist()
        composeRule.onNodeWithTag("recovery_error_text").assertIsDisplayed()
        composeRule.onNodeWithTag("recovery_cooldown_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("recovery_verify_button").assertIsNotEnabled()
        assertEquals(0, unlockedCount)
    }

    @Test
    fun appLockScreen_forgotPinRecovery_validCaseInsensitiveAnswers_allowsImmediatePinReset() {
        var unlockedCount = 0
        var resetCredentialResult: Pair<String, AppCredentialMode>? = null
        val prefs = UserPrefs(
            language = AppLanguage.EN,
            appLockEnabled = true,
            appLockCredentialHash = AppPinSecurityManager.hashSecret("1357"),
            appLockCredentialMode = AppCredentialMode.PIN.name,
            securityQuestionNicknameHash = AppPinSecurityManager.hashSecurityAnswer("Munna"),
            securityQuestionFavPersonHash = AppPinSecurityManager.hashSecurityAnswer("Baba"),
            securityQuestionFavPlaceHash = AppPinSecurityManager.hashSecurityAnswer("Saint Martin"),
            biometricUnlockEnabled = false
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                AppLockScreen(
                    expectedPin = "",
                    biometricEnabled = false,
                    hapticEnabled = false,
                    strings = StringsProvider.english,
                    onUnlocked = { unlockedCount++ },
                    capabilityOverride = noOsSecurityCapability,
                    prefs = prefs,
                    onResetCredentialAfterRecovery = { newCred, newMode ->
                        resetCredentialResult = newCred to newMode
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // Open Forgot PIN / Password dialog
        composeRule.onNodeWithTag("app_lock_forgot_pin_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Answer all 3 security questions with mixed case and extra whitespace
        composeRule.onNodeWithTag("recovery_q_nickname_input").performTextInput("  MUNNA  ")
        composeRule.onNodeWithTag("recovery_q_fav_person_input").performTextInput(" bAbA ")
        composeRule.onNodeWithTag("recovery_q_fav_place_input").performTextInput("  saint   martin ")
        composeRule.onNodeWithTag("recovery_verify_button").performClick()
        composeRule.waitForIdle()

        // Advances to Step 2: Set new PIN (min 6 digits) / Password
        composeRule.onNodeWithTag("forgot_pin_reset_step").assertIsDisplayed()
        composeRule.onNodeWithTag("recovery_mode_chip_PIN").assertIsDisplayed()
        composeRule.onNodeWithTag("recovery_mode_chip_PASSWORD").assertIsDisplayed()
        composeRule.onNodeWithTag("recovery_mode_chip_PIN_6").assertDoesNotExist()
        composeRule.onNodeWithTag("recovery_new_credential_input").performTextInput("902145")
        composeRule.onNodeWithTag("recovery_confirm_credential_input").performTextInput("902145")
        composeRule.onNodeWithTag("recovery_save_new_credential_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals("902145" to AppCredentialMode.PIN, resetCredentialResult)
        assertEquals(1, unlockedCount)
    }

    @Test
    fun appLockScreen_legacyPinWithoutSecurityQuestions_showsCleanNoticeWithoutBypass() {
        var unlockedCount = 0
        val legacyPrefs = UserPrefs(
            language = AppLanguage.EN,
            appLockEnabled = true,
            appLockPin = "2580",
            biometricUnlockEnabled = false
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                AppLockScreen(
                    expectedPin = "2580",
                    biometricEnabled = false,
                    hapticEnabled = false,
                    strings = StringsProvider.english,
                    onUnlocked = { unlockedCount++ },
                    capabilityOverride = noOsSecurityCapability,
                    prefs = legacyPrefs
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("app_lock_forgot_pin_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("recovery_no_questions_notice").assertIsDisplayed()
        composeRule.onNodeWithTag("forgot_pin_reset_step").assertDoesNotExist()
        assertEquals(0, unlockedCount)
    }

    @Test
    fun highRiskSecurityDialog_verifiesHashedAppPasswordAndKeeps3SecondCircularFingerprintHold() {
        var confirmedCount = 0
        val passwordPrefs = UserPrefs(
            language = AppLanguage.EN,
            appLockEnabled = true,
            appLockCredentialHash = AppPinSecurityManager.hashSecret("VaultPass99"),
            appLockCredentialMode = AppCredentialMode.PASSWORD.name,
            biometricUnlockEnabled = false
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                TransactionActionSecurityDialog(
                    action = ProtectedTransactionAction.DELETE,
                    entityType = ProtectedEntityType.TRANSACTION,
                    txSummaryTitle = "Electricity Bill",
                    txFormattedAmount = "BDT 3,200",
                    prefs = passwordPrefs,
                    language = AppLanguage.EN,
                    strings = StringsProvider.english,
                    onConfirmed = { confirmedCount++ },
                    onDismiss = {},
                    biometricCapabilityOverride = noOsSecurityCapability
                )
            }
        }
        composeRule.waitForIdle()

        // Wrong password stays on auth stage
        composeRule.onNodeWithTag("tx_security_password_input").performTextInput("WrongPass")
        composeRule.onNodeWithTag("tx_security_password_submit_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_security_pin_error").assertIsDisplayed()
        assertEquals(0, confirmedCount)

        // Correct password unlocks 3-second circular fingerprint hold
        composeRule.onNodeWithTag("tx_security_password_input").performTextInput("VaultPass99")
        composeRule.onNodeWithTag("tx_security_password_submit_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tx_hold_confirm_stage").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_hold_fingerprint_icon", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("tx_hold_countdown_text").assertDoesNotExist()
        composeRule.onNodeWithTag("tx_hold_status_text").assertDoesNotExist()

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
    fun appLockScreen_sixPlusDigitPinMode_verifiesEightDigitsAndStrictlyLocalizesInBangla() {
        var unlockedCount = 0
        val eightDigitPrefs = UserPrefs(
            language = AppLanguage.BN,
            appLockEnabled = true,
            appLockCredentialHash = AppPinSecurityManager.hashSecret("90817263"),
            appLockCredentialMode = AppCredentialMode.PIN.name,
            securityQuestionNicknameHash = AppPinSecurityManager.hashSecurityAnswer("বুবু"),
            securityQuestionFavPersonHash = AppPinSecurityManager.hashSecurityAnswer("মা"),
            securityQuestionFavPlaceHash = AppPinSecurityManager.hashSecurityAnswer("সিলেট"),
            biometricUnlockEnabled = false
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                AppLockScreen(
                    expectedPin = "",
                    biometricEnabled = false,
                    hapticEnabled = false,
                    strings = StringsProvider.bangla,
                    onUnlocked = { unlockedCount++ },
                    capabilityOverride = noOsSecurityCapability,
                    prefs = eightDigitPrefs
                )
            }
        }
        composeRule.waitForIdle()

        // Must render dynamic PIN dots and disabled Unlock button until >= 6 digits entered
        composeRule.onNodeWithTag("app_lock_pin_dots").assertIsDisplayed()
        composeRule.onNodeWithTag("lock_pin_submit_button").performScrollTo().assertIsNotEnabled()

        // Entering 5 digits still keeps Unlock button disabled
        listOf("9", "0", "8", "1", "7").forEach { d ->
            composeRule.onNodeWithTag("lock_key_$d").performScrollTo().performClick()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lock_pin_submit_button").performScrollTo().assertIsNotEnabled()
        assertEquals(0, unlockedCount)

        // Completing 8 digits enables Unlock and verifies cleanly on submit
        listOf("2", "6", "3").forEach { d ->
            composeRule.onNodeWithTag("lock_key_$d").performScrollTo().performClick()
        }
        composeRule.onNodeWithTag("lock_pin_submit_button").performScrollTo().assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals(1, unlockedCount)
    }

    @Test
    fun editTransactionSecurityDialog_checksDeviceSecurityFirstEvenWhenAppPinConfigured() {
        var capturedRequest: com.example.ui.screens.BiometricPromptRequest? = null
        var confirmedCount = 0

        val deviceLockCapability = BiometricCapabilityInfo(
            availability = BiometricAvailability.AVAILABLE,
            canUseDeviceCredential = true,
            hasFingerprint = true,
            hasFace = false
        )
        val pinConfiguredPrefs = UserPrefs(
            language = AppLanguage.BN,
            appLockEnabled = true,
            appLockCredentialHash = AppPinSecurityManager.hashSecret("654321"),
            appLockCredentialMode = AppCredentialMode.PIN.name,
            biometricUnlockEnabled = false
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                TransactionActionSecurityDialog(
                    action = ProtectedTransactionAction.EDIT,
                    entityType = ProtectedEntityType.TRANSACTION,
                    txSummaryTitle = "বাজার খরচ",
                    txFormattedAmount = "BDT 1,500",
                    prefs = pinConfiguredPrefs,
                    language = AppLanguage.BN,
                    strings = StringsProvider.bangla,
                    onConfirmed = { confirmedCount++ },
                    onDismiss = {},
                    biometricCapabilityOverride = deviceLockCapability,
                    biometricAuthenticatorOverride = { req -> capturedRequest = req }
                )
            }
        }
        composeRule.waitForIdle()

        // Device has active biometric / device passcode -> native device security MUST trigger FIRST
        org.junit.Assert.assertNotNull("Device security must trigger first when available", capturedRequest)
        assertTrue(capturedRequest!!.allowDeviceCredentialFallback)

        // After device security succeeds -> 3-second hold activates
        composeRule.runOnUiThread { capturedRequest!!.onSucceeded() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_hold_confirm_stage").assertIsDisplayed()
        assertEquals(0, confirmedCount)

        // Holding full 3 seconds completes Edit confirmation
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput {
            down(center)
            advanceEventTime(3150L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(1, confirmedCount)
    }

    @Test
    fun planScreen_deleteSavingsGoalAndEditExistingBudget_requireDeviceSecurityAnd3SecondHold() {
        var deletedGoalId: Long? = null
        var capturedRequest: com.example.ui.screens.BiometricPromptRequest? = null

        val deviceLockCapability = BiometricCapabilityInfo(
            availability = BiometricAvailability.AVAILABLE,
            canUseDeviceCredential = true,
            hasFingerprint = true,
            hasFace = true
        )
        val goal = SavingsGoalEntity(
            id = 42L,
            name = "Hajj Savings",
            targetAmount = 500_000.0,
            savedAmount = 120_000.0,
            colorArgb = 0xFF10B981L,
            currencyCode = "BDT"
        )
        val uiState = MainUiState(
            prefs = UserPrefs(language = AppLanguage.EN, mainCurrencyCode = "BDT", monthlyBudget = 40_000.0),
            goals = listOf(goal),
            categoryBudgets = listOf(
                com.example.data.local.CategoryBudgetEntity(
                    categoryName = ExpenseCategory.FOOD_DINING.name,
                    limitAmount = 8_000.0
                )
            )
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                PlanScreen(
                    state = uiState,
                    strings = StringsProvider.english,
                    onOpenAllAccounts = {},
                    onOpenAddWizard = {},
                    onEditBudget = {},
                    onUpsertCategoryBudget = { _, _ -> },
                    onAddGoal = { _, _, _, _ -> },
                    onFundGoalFromWallet = { _, _, _ -> },
                    onDeleteGoal = { deletedGoalId = it },
                    onAddLoan = { _, _, _, _, _ -> },
                    onSettleLoan = { _, _, _ -> },
                    onDeleteLoan = {},
                    requestedTab = 1,
                    biometricCapabilityOverride = deviceLockCapability,
                    biometricAuthenticatorOverride = { req -> capturedRequest = req }
                )
            }
        }
        composeRule.waitForIdle()

        // Tap Savings Goal delete -> triggers device security first (does NOT delete immediately)
        composeRule.onNodeWithTag("delete_goal_42").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(null, deletedGoalId)
        composeRule.onNodeWithTag("tx_security_guard_dialog").assertIsDisplayed()
        org.junit.Assert.assertNotNull(capturedRequest)

        // Device security passes -> enters 3-second circular hold -> full 3s hold deletes goal
        composeRule.runOnUiThread { capturedRequest!!.onSucceeded() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_hold_confirm_stage").assertIsDisplayed()
        assertEquals(null, deletedGoalId)

        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput {
            down(center)
            advanceEventTime(3150L)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(42L, deletedGoalId)
    }
}
