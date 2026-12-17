package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.BiometricAvailability
import com.example.core.BiometricCapabilityInfo
import com.example.data.local.AccountEntity
import com.example.data.local.AppDatabase
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.ExpenseCategory
import com.example.data.model.TransactionType
import com.example.data.repository.FinanceRepository
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.BiometricPromptRequest
import com.example.ui.theme.AmarHisabTheme
import com.example.ui.viewmodel.MainUiState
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
class TransactionSecurityAndEditRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleAccount = AccountEntity(
        id = 1L,
        name = "Cash Wallet",
        type = AccountType.CASH,
        bankOrProvider = "Cash",
        balance = 2_500.0,
        colorArgb = 0xFF1E40AF,
        currencyCode = "BDT"
    )

    private val sampleTx = TransactionEntity(
        id = 42L,
        title = "Lunch Bazaar",
        amount = 350.0,
        type = TransactionType.EXPENSE,
        category = ExpenseCategory.FOOD_DINING,
        accountId = 1L,
        note = "Fresh groceries",
        timestamp = System.currentTimeMillis(),
        currencyCode = "BDT"
    )

    @Test
    fun `activity list has no direct delete icon and details places edit directly above delete with biometric plus 3s hold`() {
        var deletedId: Long? = null
        var editedTx: TransactionEntity? = null
        var lastBiometricRequest: BiometricPromptRequest? = null

        val bioCapability = BiometricCapabilityInfo(
            availability = BiometricAvailability.AVAILABLE,
            canUseDeviceCredential = true,
            hasFingerprint = true,
            hasFace = false
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                ActivityScreen(
                    state = MainUiState(
                        prefs = UserPrefs(
                            language = AppLanguage.EN,
                            biometricUnlockEnabled = true,
                            appLockEnabled = false
                        ),
                        accounts = listOf(sampleAccount),
                        transactions = listOf(sampleTx)
                    ),
                    strings = StringsProvider.english,
                    onOpenReceiptScan = {},
                    onDeleteTransaction = { deletedId = it },
                    onEditTransaction = { editedTx = it },
                    biometricCapabilityOverride = bioCapability,
                    biometricAuthenticatorOverride = { req -> lastBiometricRequest = req }
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Direct delete button must NOT exist on the Activity & Transactions list row
        assertEquals(
            "Direct delete icon must be removed from Activity & Transactions list rows",
            0,
            composeRule.onAllNodesWithContentDescription(StringsProvider.english.deleteAccount)
                .fetchSemanticsNodes().size
        )

        // 2. Clicking the transaction card opens Transaction Details sheet
        composeRule.onNodeWithTag("activity_tx_card_42").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("activity_voucher_sheet").assertIsDisplayed()

        // 3. Edit button sits directly ABOVE Delete button
        val editBtn = composeRule.onNodeWithTag("voucher_edit_button").performScrollTo().assertIsDisplayed()
        val deleteBtn = composeRule.onNodeWithTag("voucher_delete_button").performScrollTo().assertIsDisplayed()
        val editBounds = editBtn.getBoundsInRoot()
        val deleteBounds = deleteBtn.getBoundsInRoot()
        assertTrue(
            "Edit button must sit directly above Delete button (editBottom=${editBounds.bottom}, deleteTop=${deleteBounds.top})",
            editBounds.bottom <= deleteBounds.top
        )

        // 4. Tapping Delete first requires biometric authentication and does NOT delete immediately
        deleteBtn.performClick()
        composeRule.waitForIdle()
        assertNull("Transaction must not be deleted on single click", deletedId)
        assertNotNull("Biometric prompt must be triggered before hold step", lastBiometricRequest)

        // 5. Simulate biometric authentication success -> enters 3-second circular hold stage
        composeRule.runOnIdle { lastBiometricRequest?.onSucceeded?.invoke() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_hold_confirm_stage").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_hold_circular_progress").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_hold_fingerprint_icon").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_hold_countdown_label").assertDoesNotExist()
        composeRule.onNodeWithTag("tx_hold_status_text").assertDoesNotExist()

        // 6. Release BEFORE 3 seconds (1500ms) -> safely cancels without deleting
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput {
            down(center)
        }
        composeRule.mainClock.advanceTimeBy(1_500L)
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput {
            up()
        }
        composeRule.mainClock.advanceTimeBy(250L)
        assertNull("Releasing before 3 seconds must cancel deletion safely", deletedId)
        assertNull("Edit must not be triggered during delete flow", editedTx)

        // 7. Hold for the FULL 3 seconds (3150ms) -> executes permanent delete & closes dialog
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput {
            down(center)
        }
        composeRule.mainClock.advanceTimeBy(3_150L)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tx_security_guard_dialog").assertDoesNotExist()
        assertEquals(42L, deletedId)
    }

    @Test
    fun `edit action verifies 4-digit app pin then requires full 3-second circular hold`() {
        var editedTx: TransactionEntity? = null
        var deletedId: Long? = null

        val noBioCapability = BiometricCapabilityInfo(
            availability = BiometricAvailability.UNAVAILABLE,
            canUseDeviceCredential = false,
            hasFingerprint = false,
            hasFace = false
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                ActivityScreen(
                    state = MainUiState(
                        prefs = UserPrefs(
                            language = AppLanguage.BN,
                            appLockEnabled = true,
                            appLockPin = "2468",
                            biometricUnlockEnabled = false
                        ),
                        accounts = listOf(sampleAccount),
                        transactions = listOf(sampleTx)
                    ),
                    strings = StringsProvider.bangla,
                    onOpenReceiptScan = {},
                    onDeleteTransaction = { deletedId = it },
                    onEditTransaction = { editedTx = it },
                    biometricCapabilityOverride = noBioCapability
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("activity_tx_card_42").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("voucher_edit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // PIN pad must appear first
        composeRule.onNodeWithTag("tx_security_pin_pad").assertIsDisplayed()

        // Wrong PIN should show error and block hold stage
        listOf("1", "1", "1", "1").forEach { d ->
            composeRule.onNodeWithTag("tx_security_pin_key_$d").performClick()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_security_pin_error").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_hold_confirm_stage").assertDoesNotExist()
        assertNull(editedTx)

        // Correct PIN unlocks the 3-second circular hold step
        listOf("2", "4", "6", "8").forEach { d ->
            composeRule.onNodeWithTag("tx_security_pin_key_$d").performClick()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_hold_confirm_stage").assertIsDisplayed()

        // Short tap / 1s hold cancels safely
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(1_000L)
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(250L)
        assertNull("Releasing before 3 seconds must not open editor", editedTx)

        // Full 3-second hold triggers Edit callback & closes security dialog
        composeRule.onNodeWithTag("tx_hold_confirm_button").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(3_150L)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tx_security_guard_dialog").assertDoesNotExist()
        assertEquals(42L, editedTx?.id)
        assertNull(deletedId)
    }

    @Test
    fun `repository updateTransaction and deleteTransaction maintain exact wallet balances atomically`() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = FinanceRepository(db)
            val walletId = repo.addAccount(
                AccountEntity(
                    name = "Cash",
                    type = AccountType.CASH,
                    bankOrProvider = "Cash",
                    balance = 1_000.0,
                    colorArgb = 0xFF1E40AF,
                    currencyCode = "BDT"
                )
            )
            val added = repo.addTransaction(
                title = "Groceries",
                amount = 300.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.FOOD_DINING,
                accountId = walletId
            )
            assertTrue(added)
            assertEquals(700.0, db.accountDao().getAccountById(walletId)!!.balance, 0.01)

            val txId = db.transactionDao().getAllTransactionsOnce().first().id

            // Edit expense from 300 -> 450 (balance must become 1000 - 450 = 550)
            val updated = repo.updateTransaction(
                transactionId = txId,
                title = "Groceries Updated",
                amount = 450.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.FOOD_DINING,
                accountId = walletId,
                note = "Corrected"
            )
            assertTrue(updated)
            assertEquals(550.0, db.accountDao().getAccountById(walletId)!!.balance, 0.01)
            val updatedRow = db.transactionDao().getTransactionById(txId)!!
            assertEquals("Groceries Updated", updatedRow.title)
            assertEquals(450.0, updatedRow.amount, 0.01)

            // Reject edit exceeding restored balance (1200 > 1000) without corrupting balance (stays 550)
            val rejected = repo.updateTransaction(
                transactionId = txId,
                title = "Too Large",
                amount = 1_200.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.FOOD_DINING,
                accountId = walletId
            )
            assertFalse(rejected)
            assertEquals(550.0, db.accountDao().getAccountById(walletId)!!.balance, 0.01)
            assertEquals(450.0, db.transactionDao().getTransactionById(txId)!!.amount, 0.01)

            // Delete transaction -> restores full 1000 balance
            repo.deleteTransaction(txId)
            assertEquals(1_000.0, db.accountDao().getAccountById(walletId)!!.balance, 0.01)
            assertNull(db.transactionDao().getTransactionById(txId))
        } finally {
            db.close()
        }
    }
}
