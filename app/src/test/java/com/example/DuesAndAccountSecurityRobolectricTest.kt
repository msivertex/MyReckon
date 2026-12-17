package com.example

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import com.example.core.BiometricAvailability
import com.example.core.BiometricCapabilityInfo
import com.example.data.local.AccountEntity
import com.example.data.local.LoanEntity
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.LoanType
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.BiometricPromptRequest
import com.example.ui.screens.LoanCurrencyEntryCard
import com.example.ui.screens.PlanScreen
import com.example.ui.theme.AmarHisabTheme
import com.example.ui.viewmodel.MainUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.SimpleDateFormat
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class DuesAndAccountSecurityRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleAccount = AccountEntity(
        id = 10L,
        name = "Cash Wallet",
        type = AccountType.CASH,
        bankOrProvider = "Cash",
        balance = 15_000.0,
        colorArgb = 0xFF059669L,
        currencyCode = "BDT"
    )

    private val sampleDue = LoanEntity(
        id = 77L,
        personName = "Saiful Islam",
        loanType = LoanType.I_OWE,
        totalAmount = 5_000.0,
        paidAmount = 1_000.0,
        note = "Shop invoice balance",
        currencyCode = "BDT"
    )

    @Test
    fun `dues card settle button triggers settle without interfering with card tap action`() {
        var cardClicks = 0
        var settleClicks = 0
        val fmt = SimpleDateFormat("dd MMM yyyy", Locale.US)

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                LoanCurrencyEntryCard(
                    loan = sampleDue,
                    language = AppLanguage.BN,
                    strings = StringsProvider.bangla,
                    dateFormatter = fmt,
                    onCardClick = { cardClicks++ },
                    onSettle = { settleClicks++ }
                )
            }
        }
        composeRule.waitForIdle()

        // Direct edit (pencil) and delete (trash) icons must NOT exist on the card
        composeRule.onNodeWithTag("loan_edit_button_77").assertDoesNotExist()
        composeRule.onNodeWithTag("loan_delete_button_77").assertDoesNotExist()

        // Tapping "পরিশোধ" invokes settle ONLY (never triggers card edit/delete menu)
        composeRule.onNodeWithTag("loan_settle_button_77").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(1, settleClicks)
        assertEquals(0, cardClicks)

        // Tapping the card itself invokes card action menu ONLY (never triggers settle)
        composeRule.onNodeWithTag("loan_card_77").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals(1, settleClicks)
        assertEquals(1, cardClicks)
    }

    @Test
    fun `dues card removes direct edit and delete icons and protects edit with PIN plus 3s hold`() {
        var deletedLoanId: Long? = null

        val noBioCapability = BiometricCapabilityInfo(
            availability = BiometricAvailability.UNAVAILABLE,
            canUseDeviceCredential = false,
            hasFingerprint = false,
            hasFace = false
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                PlanScreen(
                    state = MainUiState(
                        prefs = UserPrefs(
                            language = AppLanguage.BN,
                            appLockEnabled = true,
                            appLockPin = "2580",
                            biometricUnlockEnabled = false
                        ),
                        accounts = listOf(sampleAccount),
                        loans = listOf(sampleDue)
                    ),
                    strings = StringsProvider.bangla,
                    onOpenAllAccounts = {},
                    onOpenAddWizard = {},
                    onEditBudget = {},
                    onUpsertCategoryBudget = { _, _ -> },
                    onAddGoal = { _, _, _, _ -> },
                    onFundGoalFromWallet = { _, _, _ -> },
                    onDeleteGoal = {},
                    onAddLoan = { _, _, _, _, _ -> },
                    onSettleLoan = { _, _, _ -> },
                    onDeleteLoan = { deletedLoanId = it },
                    requestedTab = 2,
                    biometricCapabilityOverride = noBioCapability
                )
            }
        }
        composeRule.waitForIdle()

        // Scroll to Saiful Islam due card
        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("loan_card_77"))
        composeRule.waitForIdle()

        // 1. Direct edit (pencil) and delete (trash) buttons must NOT exist on the dues card
        composeRule.onNodeWithTag("loan_edit_button_77").assertDoesNotExist()
        composeRule.onNodeWithTag("loan_delete_button_77").assertDoesNotExist()

        // 1b. "পরিশোধ" settle button opens LoanSettlementDialog cleanly without opening action modal
        composeRule.onNodeWithTag("loan_settle_button_77").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("loan_settle_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("loan_action_modal").assertDoesNotExist()
        composeRule.onNodeWithTag("loan_settle_cancel_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("loan_settle_dialog").assertDoesNotExist()

        // 2. Tapping the dues card opens the clean action dialog with Edit & Delete options
        composeRule.onNodeWithTag("loan_card_77").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("loan_action_modal").assertIsDisplayed()
        composeRule.onNodeWithTag("loan_action_edit_button").assertIsDisplayed()
        composeRule.onNodeWithTag("loan_action_delete_button").assertIsDisplayed()

        // 3. Tapping Edit opens security verification (4-digit App PIN) before opening editor
        composeRule.onNodeWithTag("loan_action_edit_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_security_pin_pad").assertIsDisplayed()
        composeRule.onNodeWithTag("loan_editor_dialog").assertDoesNotExist()

        // Wrong PIN keeps lock active
        listOf("1", "1", "1", "1").forEach { d ->
            composeRule.onNodeWithTag("tx_security_pin_key_$d").performClick()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_security_pin_error").assertIsDisplayed()

        // Correct PIN unlocks -> enters 3-second circular hold stage
        listOf("2", "5", "8", "0").forEach { d ->
            composeRule.onNodeWithTag("tx_security_pin_key_$d").performClick()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_hold_confirm_stage").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_hold_circular_progress").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_hold_fingerprint_icon").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_hold_countdown_label").assertDoesNotExist()
        composeRule.onNodeWithTag("tx_hold_status_text").assertDoesNotExist()

        // Early release (< 3s) cancels safely without opening editor
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(1_500L)
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(250L)
        composeRule.onNodeWithTag("loan_editor_dialog").assertDoesNotExist()

        // Full 3-second hold opens the Loan Editor dialog with Saiful Islam prefilled
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(3_150L)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_security_guard_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("loan_editor_dialog").assertIsDisplayed()
        assertNull(deletedLoanId)
    }

    @Test
    fun `dues card delete requires biometric verification plus 3s circular hold before deleting`() {
        var deletedLoanId: Long? = null
        var lastBiometricRequest: BiometricPromptRequest? = null

        val bioCapability = BiometricCapabilityInfo(
            availability = BiometricAvailability.AVAILABLE,
            canUseDeviceCredential = true,
            hasFingerprint = true,
            hasFace = false
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                PlanScreen(
                    state = MainUiState(
                        prefs = UserPrefs(
                            language = AppLanguage.EN,
                            biometricUnlockEnabled = true,
                            appLockEnabled = false
                        ),
                        accounts = listOf(sampleAccount),
                        loans = listOf(sampleDue)
                    ),
                    strings = StringsProvider.english,
                    onOpenAllAccounts = {},
                    onOpenAddWizard = {},
                    onEditBudget = {},
                    onUpsertCategoryBudget = { _, _ -> },
                    onAddGoal = { _, _, _, _ -> },
                    onFundGoalFromWallet = { _, _, _ -> },
                    onDeleteGoal = {},
                    onAddLoan = { _, _, _, _, _ -> },
                    onSettleLoan = { _, _, _ -> },
                    onDeleteLoan = { deletedLoanId = it },
                    requestedTab = 2,
                    biometricCapabilityOverride = bioCapability,
                    biometricAuthenticatorOverride = { req -> lastBiometricRequest = req }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("loan_card_77"))
        composeRule.onNodeWithTag("loan_card_77").performClick()
        composeRule.waitForIdle()

        // Tap Delete -> must trigger biometric auth first and NOT delete immediately
        composeRule.onNodeWithTag("loan_action_delete_button").performClick()
        composeRule.waitForIdle()
        assertNull("Due entry must not be deleted immediately", deletedLoanId)
        assertNotNull("Biometric prompt must fire before hold stage", lastBiometricRequest)

        // Biometric succeeds -> enters 3s hold stage
        composeRule.runOnIdle { lastBiometricRequest?.onSucceeded?.invoke() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_hold_confirm_stage").assertIsDisplayed()

        // Early release (< 3s) cancels safely
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(1_600L)
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(250L)
        assertNull("Releasing before 3 seconds must not delete due entry", deletedLoanId)

        // Full 3-second hold completes deletion
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(3_150L)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_security_guard_dialog").assertDoesNotExist()
        assertEquals(77L, deletedLoanId)
    }
}
