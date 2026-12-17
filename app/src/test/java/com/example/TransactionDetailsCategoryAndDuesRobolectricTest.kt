package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.export.MonthlyReportExporter
import com.example.data.local.AccountEntity
import com.example.data.local.LoanEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.ExpenseCategory
import com.example.data.model.LoanCategoryCodec
import com.example.data.model.LoanCategoryKind
import com.example.data.model.LoanType
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.TransactionNoteCodec
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.SmartTransactionModal
import com.example.ui.screens.TransactionVoucherDetailSheet
import com.example.ui.theme.AmarHisabTheme
import com.example.ui.viewmodel.MainUiState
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
class TransactionDetailsCategoryAndDuesRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val tblSalaryAccount = AccountEntity(
        id = 7L,
        name = "TBL Salary",
        type = AccountType.DEBIT_BANK,
        bankOrProvider = "Trust Bank",
        balance = 45_000.0,
        accountNumberLast4 = "4412",
        colorArgb = 0xFF0F766EL,
        currencyCode = "BDT"
    )

    @Test
    fun giveLoanVoucherDetails_showsExactCategoryFlowDetailsOpenDuesStatusAndActionsInBengali() {
        val txTimestamp = 1_764_920_000_000L
        val giveLoanTx = TransactionEntity(
            id = 101L,
            title = "Esha Gazi",
            amount = 1_000.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.OTHER,
            subcategory = "ব্যাংক / কার্ড",
            accountId = tblSalaryAccount.id,
            note = LoanCategoryCodec.encode(
                "Ref: OWS100139171253 • প্রাপক: bKash 01992639898",
                LoanCategoryCodec.GIVE_LOAN_CATEGORY_ID
            ),
            timestamp = txTimestamp,
            currencyCode = "BDT"
        )
        val openReceivable = LoanEntity(
            id = 11L,
            personName = "Esha Gazi",
            loanType = LoanType.OWED_TO_ME,
            totalAmount = 1_000.0,
            paidAmount = 0.0,
            note = "TBL Salary • ব্যাংক / কার্ড • Ref: OWS100139171253",
            createdAt = txTimestamp,
            currencyCode = "BDT"
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = true) {
                ActivityScreen(
                    state = MainUiState(
                        prefs = UserPrefs(language = AppLanguage.BN),
                        accounts = listOf(tblSalaryAccount),
                        transactions = listOf(giveLoanTx),
                        loans = listOf(openReceivable)
                    ),
                    strings = StringsProvider.bangla,
                    onOpenReceiptScan = {},
                    onDeleteTransaction = {},
                    onEditTransaction = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("activity_tx_card_101").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("activity_voucher_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("voucher_flow_classification")
            .assertIsDisplayed()
            .assertTextEquals("ধার প্রদান • পাওনা তৈরি")
        composeRule.onNodeWithTag("voucher_title_value")
            .assertIsDisplayed()
            .assertTextEquals("Esha Gazi")
        composeRule.onNodeWithTag("voucher_wallet_name")
            .assertIsDisplayed()
            .assertTextContains("TRUST Salary", substring = true)
        composeRule.onNodeWithTag("voucher_category_value")
            .assertIsDisplayed()
            .assertTextEquals("ধার প্রদান • ব্যাংক / কার্ড")
        composeRule.onNodeWithTag("voucher_dues_status")
            .assertIsDisplayed()
            .assertTextContains("পাওনা", substring = true)
            .assertTextContains("বকেয়া", substring = true)
        composeRule.onNodeWithTag("voucher_recipient_value")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextEquals("bKash 01992639898")
        composeRule.onNodeWithTag("voucher_reference_value")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextEquals("OWS100139171253")

        // Recipient / Destination MUST ALWAYS appear ABOVE Reference / TrxID (even when raw note had Ref first)
        val recipientBounds = composeRule.onNodeWithTag("voucher_recipient_row").getUnclippedBoundsInRoot()
        val referenceBounds = composeRule.onNodeWithTag("voucher_reference_row").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected Recipient (${recipientBounds.bottom}) above Reference (${referenceBounds.top})",
            recipientBounds.bottom <= referenceBounds.top
        )

        composeRule.onNodeWithTag("voucher_qr_code")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("voucher_edit_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("voucher_delete_button")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun giveLoanVoucherDetails_reflectsSettledDuesStatusWhenLoanIsPaid() {
        val txTimestamp = 1_764_920_500_000L
        val giveLoanTx = TransactionEntity(
            id = 102L,
            title = "Esha Gazi",
            amount = 1_000.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.OTHER,
            subcategory = "ব্যাংক / কার্ড",
            accountId = tblSalaryAccount.id,
            note = LoanCategoryCodec.encode("Helping", LoanCategoryCodec.GIVE_LOAN_CATEGORY_ID),
            timestamp = txTimestamp,
            currencyCode = "BDT"
        )
        val settledReceivable = LoanEntity(
            id = 12L,
            personName = "Esha Gazi",
            loanType = LoanType.OWED_TO_ME,
            totalAmount = 1_000.0,
            paidAmount = 1_000.0,
            note = "TBL Salary",
            createdAt = txTimestamp,
            currencyCode = "BDT"
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = true) {
                TransactionVoucherDetailSheet(
                    tx = giveLoanTx,
                    accountsById = mapOf(tblSalaryAccount.id to tblSalaryAccount),
                    language = AppLanguage.BN,
                    strings = StringsProvider.bangla,
                    prefs = UserPrefs(language = AppLanguage.BN),
                    loans = listOf(settledReceivable),
                    onEdit = {},
                    onDelete = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("voucher_category_value")
            .assertTextEquals("ধার প্রদান • ব্যাংক / কার্ড")
        composeRule.onNodeWithTag("voucher_dues_status")
            .assertIsDisplayed()
            .assertTextContains("পরিশোধিত", substring = true)
    }

    @Test
    fun categoryResolver_resolvesUntaggedLoanCustomRenamedAndEnglishCategoriesWithoutOtherFallback() {
        val ts = 1_764_921_000_000L

        // 1. Legacy untagged Give Loan ("ধার প্রদান" + "ব্যাংক / কার্ড") saved under OTHER
        val untaggedGiveLoan = TransactionEntity(
            id = 201L,
            title = "Esha Gazi",
            amount = 1_000.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.OTHER,
            subcategory = "ব্যাংক / কার্ড",
            accountId = tblSalaryAccount.id,
            note = "Ref: OWS100139171253 • প্রাপক: bKash 01992639898",
            timestamp = ts,
            currencyCode = "BDT"
        )
        val bnResolved = LoanCategoryCodec.resolveDisplayCategory(untaggedGiveLoan, UserPrefs(), AppLanguage.BN)
        assertEquals(LoanCategoryKind.GIVE_LOAN, bnResolved.loanKind)
        assertEquals("ধার প্রদান", bnResolved.categoryLabel)
        assertEquals("ব্যাংক / কার্ড", bnResolved.subcategoryLabel)
        assertEquals("ধার প্রদান • ব্যাংক / কার্ড", bnResolved.combinedLabel)
        assertFalse(bnResolved.combinedLabel.contains("অন্যান্য"))

        val enResolved = LoanCategoryCodec.resolveDisplayCategory(untaggedGiveLoan, UserPrefs(), AppLanguage.EN)
        assertEquals("Give Loan • Bank / Card", enResolved.combinedLabel)
        assertFalse(enResolved.combinedLabel.contains("Other"))

        // 2. QR payload uses resolved category instead of "অন্যান্য" / "Other"
        val qrPayloadBn = MonthlyReportExporter.buildTransactionVoucherQrPayload(
            tx = untaggedGiveLoan,
            walletLabel = "TBL Salary",
            language = AppLanguage.BN
        )
        assertTrue(qrPayloadBn.contains("ধার প্রদান • ব্যাংক / কার্ড"))
        assertFalse(qrPayloadBn.contains("অন্যান্য"))

        // 3. Custom category encoded with [cat_id:...] resolves accurately without "অন্যান্য"
        val customCat = ManagedCategoryItem(
            id = "custom_office_tiffin",
            type = TransactionType.EXPENSE,
            en = "Office Tiffin",
            bn = "অফিস টিফিন",
            accentColor = Color(0xFF0284C7),
            iconKey = "restaurant",
            subcategories = emptyList(),
            isBuiltIn = false,
            legacyCategory = ExpenseCategory.OTHER
        )
        val customPrefs = UserPrefs(managedCategoryOverrides = listOf(customCat))
        val customTx = TransactionEntity(
            id = 202L,
            title = "Afternoon Snacks",
            amount = 250.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.OTHER,
            subcategory = "অফিস টিফিন",
            accountId = tblSalaryAccount.id,
            note = LoanCategoryCodec.encodeCategoryTag("Team tea", customCat.id),
            timestamp = ts + 1000L,
            currencyCode = "BDT"
        )
        val resolvedCustomBn = LoanCategoryCodec.resolveDisplayCategory(customTx, customPrefs, AppLanguage.BN)
        assertEquals("অফিস টিফিন", resolvedCustomBn.combinedLabel)
        assertNotNull(resolvedCustomBn.managedCategory)
        assertEquals("Team tea", LoanCategoryCodec.stripAllMetadataTags(customTx.note))

        val resolvedCustomEn = LoanCategoryCodec.resolveDisplayCategory(customTx, customPrefs, AppLanguage.EN)
        assertEquals("Office Tiffin", resolvedCustomEn.combinedLabel)
    }

    @Test
    fun transactionNoteCodec_and_smartTransactionModal_separateReferenceAndNoteWithRecipientFirstOrder() {
        // 1. Canonical composition puts Recipient FIRST, Reference/TrxID SECOND, Note LAST
        val composed = TransactionNoteCodec.compose(
            recipient = "bKash 01711223344",
            referenceId = "TRX99887766",
            userNote = "বাসা ভাড়া অগ্রিম",
            language = AppLanguage.BN,
            preferTrxIdPrefix = true
        )
        val recipientIdx = composed.indexOf("প্রাপক:")
        val refIdx = composed.indexOf("TrxID:")
        val noteIdx = composed.indexOf("বাসা ভাড়া অগ্রিম")
        assertTrue(recipientIdx >= 0 && refIdx > recipientIdx && noteIdx > refIdx)

        val parsed = TransactionNoteCodec.parse(composed)
        assertEquals("bKash 01711223344", parsed.recipient)
        assertEquals("TRX99887766", parsed.referenceId)
        assertEquals("বাসা ভাড়া অগ্রিম", parsed.userNote)

        // 2. SmartTransactionModal separates Reference / TrxID and Description / Purpose / Note on save
        var savedNote: String? = null
        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = true) {
                SmartTransactionModal(
                    initialMode = TransactionType.EXPENSE,
                    accounts = listOf(tblSalaryAccount),
                    language = AppLanguage.BN,
                    strings = StringsProvider.bangla,
                    enableSubcategories = true,
                    autoOpenKeypad = true,
                    hapticEnabled = false,
                    onSaveExpenseOrIncome = { _, _, _, _, _, _, note, _ -> savedNote = note },
                    onExecuteTransfer = { _, _, _, _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Enter amount 500 via calculator keypad
        composeRule.onNodeWithTag("calc_key_5").performScrollTo().performClick()
        composeRule.onNodeWithTag("calc_key_0").performClick()
        composeRule.onNodeWithTag("calc_key_0").performClick()

        // Enter Reference / TrxID and Note in their separate inputs
        composeRule.onNodeWithTag("tx_reference_input").performScrollTo().performTextInput("OWS55443322")
        composeRule.onNodeWithTag("tx_note_input").performScrollTo().performTextInput("অফিস নাস্তা বিল")
        composeRule.onNodeWithTag("tx_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertNotNull(savedNote)
        val parsedSaved = TransactionNoteCodec.parse(savedNote!!)
        assertEquals("OWS55443322", parsedSaved.referenceId)
        assertEquals("অফিস নাস্তা বিল", parsedSaved.userNote)
    }

    @Test
    fun transactionDetails_ordersRecipientFirstThenReferenceThenNoteInSameCard() {
        val tx = TransactionEntity(
            id = 301L,
            title = "আরিফ হোসেন",
            amount = 2_500.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.OTHER,
            subcategory = "মোবাইল ব্যাংকিং (MFS)",
            accountId = tblSalaryAccount.id,
            note = LoanCategoryCodec.encode(
                "Ref: TXN771122 • প্রাপক: Nagad 01811223344 • জরুরি চিকিৎসা সহায়তা",
                LoanCategoryCodec.GIVE_LOAN_CATEGORY_ID
            ),
            timestamp = 1_764_922_000_000L,
            currencyCode = "BDT"
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = true) {
                TransactionVoucherDetailSheet(
                    tx = tx,
                    accountsById = mapOf(tblSalaryAccount.id to tblSalaryAccount),
                    language = AppLanguage.BN,
                    strings = StringsProvider.bangla,
                    prefs = UserPrefs(language = AppLanguage.BN),
                    onEdit = {},
                    onDelete = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("voucher_recipient_value").performScrollTo().assertTextEquals("Nagad 01811223344")
        composeRule.onNodeWithTag("voucher_reference_value").performScrollTo().assertTextEquals("TXN771122")
        composeRule.onNodeWithTag("voucher_note_value").performScrollTo().assertTextEquals("জরুরি চিকিৎসা সহায়তা")

        val recipientBounds = composeRule.onNodeWithTag("voucher_recipient_row").getUnclippedBoundsInRoot()
        val referenceBounds = composeRule.onNodeWithTag("voucher_reference_row").getUnclippedBoundsInRoot()
        val noteBounds = composeRule.onNodeWithTag("voucher_note_row").getUnclippedBoundsInRoot()

        assertTrue(recipientBounds.bottom <= referenceBounds.top)
        assertTrue(referenceBounds.bottom <= noteBounds.top)
    }
}
