package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.data.ai.LocalReceiptTextParser
import com.example.data.ai.ReceiptVoucherMatcher
import com.example.data.ai.ReferenceIdKind
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.AccountType
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.ExpenseCategory
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.ReceiptDocumentKind
import com.example.data.model.ReceiptScanResult
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.ReceiptScanSheet
import com.example.ui.screens.SmartTransactionModal
import com.example.ui.theme.AmarHisabTheme
import com.example.ui.viewmodel.ReceiptScanUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class ReceiptReferenceAndTimestampRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun localReceiptParserHandlesBankReferenceNoAnd24HourTimestampAccurately() {
        val rawBankReceipt = """
            Kuwait Finance House
            Online Wire Transfer
            Beneficiary: Al-Muzaini Remittance
            Reference No: OWS100139031117
            Date: 03/12/2026 14:23:56
            Total Amount: 125.500 KWD
        """.trimIndent()

        val parsed = LocalReceiptTextParser.parseRawReceiptText(
            rawText = rawBankReceipt,
            defaultCurrencyCode = "BDT"
        )

        assertNotNull(parsed)
        assertEquals("OWS100139031117", parsed!!.referenceId)
        assertEquals("REF", parsed.referenceType)
        assertTrue(
            "Expected Ref: OWS100139031117 in summary but got: ${parsed.itemsSummary}",
            parsed.itemsSummary.contains("Ref: OWS100139031117")
        )
        assertFalse(
            "Bank transfer Reference No should not be forced to TrxID: ${parsed.itemsSummary}",
            parsed.itemsSummary.contains("TrxID:", ignoreCase = true)
        )

        val ts = parsed.timestampMillis
        assertNotNull("Timestamp should be parsed from 03/12/2026 14:23:56", ts)
        val cal = Calendar.getInstance().apply { timeInMillis = ts!! }
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH))
        assertEquals(3, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(14, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(23, cal.get(Calendar.MINUTE))
        assertEquals(56, cal.get(Calendar.SECOND))
    }

    @Test
    fun localReceiptParserKeepsTrxIdForMobileBankingReceipts() {
        val rawBkash = """
            bKash Payment Successful
            Merchant: Aarong Dhanmondi
            Amount: BDT 1,450.00
            Charge: BDT 0.00
            TrxID: BK8A92C11X
            Time: 2026-12-03 09:45 PM
        """.trimIndent()

        val parsed = LocalReceiptTextParser.parseRawReceiptText(
            rawText = rawBkash,
            defaultCurrencyCode = "BDT"
        )

        assertNotNull(parsed)
        assertEquals("BK8A92C11X", parsed!!.referenceId)
        assertEquals("TRX_ID", parsed.referenceType)
        assertTrue(
            "Expected TrxID: BK8A92C11X in summary but got: ${parsed.itemsSummary}",
            parsed.itemsSummary.contains("TrxID: BK8A92C11X")
        )
        val cal = Calendar.getInstance().apply { timeInMillis = parsed.timestampMillis!! }
        assertEquals(21, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(45, cal.get(Calendar.MINUTE))
    }

    @Test
    fun timestampHelpersPreserveTimeOnDateOnlyReceiptsAndUtcDatePickerMerges() {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val fallbackCal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.NOVEMBER, 15, 14, 23, 56)
            set(Calendar.MILLISECOND, 0)
        }

        // Date-only string should keep fallback local time (14:23) instead of resetting to 12:00 AM
        val dateOnlyMillis = ReceiptVoucherMatcher.parseReceiptTimestamp(
            dateLabel = "2026-12-03",
            fallbackMillis = fallbackCal.timeInMillis,
            timeZone = tz
        )
        assertNotNull(dateOnlyMillis)
        val parsedCal = Calendar.getInstance(tz).apply { timeInMillis = dateOnlyMillis!! }
        assertEquals(2026, parsedCal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, parsedCal.get(Calendar.MONTH))
        assertEquals(3, parsedCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(14, parsedCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(23, parsedCal.get(Calendar.MINUTE))

        // Material 3 DatePicker UTC midnight selection preserves existing local hour/minute
        val utcMidnight = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.DECEMBER, 10, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val mergedUtcDate = ReceiptVoucherMatcher.mergeUtcPickerDatePreservingLocalTime(
            utcPickerDateMillis = utcMidnight,
            existingLocalTimestampMillis = fallbackCal.timeInMillis,
            timeZone = tz
        )
        val mergedCal = Calendar.getInstance(tz).apply { timeInMillis = mergedUtcDate }
        assertEquals(2026, mergedCal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, mergedCal.get(Calendar.MONTH))
        assertEquals(10, mergedCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(14, mergedCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(23, mergedCal.get(Calendar.MINUTE))

        // Manual time update preserves date accurately (both 24h and 12h equivalents)
        val updatedTime = ReceiptVoucherMatcher.mergeLocalTimePreservingDate(
            hourOfDay = 19,
            minute = 5,
            existingTimestampMillis = mergedUtcDate,
            timeZone = tz
        )
        val updatedCal = Calendar.getInstance(tz).apply { timeInMillis = updatedTime }
        assertEquals(10, updatedCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(19, updatedCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(5, updatedCal.get(Calendar.MINUTE))

        // Reference kind resolution sanity check
        assertEquals(
            ReferenceIdKind.REF,
            ReceiptVoucherMatcher.resolveReferenceKind(
                referenceId = "OWS100139031117",
                explicitType = "REF",
                providerHint = "KFH"
            )
        )
        assertEquals(
            "Ref: OWS100139031117",
            ReceiptVoucherMatcher.formatReferenceTag("Ref: OWS100139031117", ReferenceIdKind.REF)
        )
    }

    @Test
    fun receiptScanSheetShowsRefTagAndPreservedReceiptTimeAndSavesAccurately() {
        val accounts = listOf(
            AccountEntity(
                id = 10L,
                name = "KFH Salary",
                type = AccountType.DEBIT_BANK,
                balance = 950.0,
                currencyCode = "KWD",
                bankOrProvider = "KFH",
                colorArgb = 0xFF0D9488
            )
        )
        val receiptTimeMillis = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 3, 14, 23, 56)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val scanResult = ReceiptScanResult(
            merchantName = "Al-Muzaini Transfer",
            amountBdt = 125.5,
            category = ExpenseCategory.OTHER,
            itemsSummary = "Bank Transfer",
            transactionType = TransactionType.EXPENSE,
            currencyCode = "KWD",
            providerHint = "KFH",
            dateLabel = "2026-12-03 14:23:56",
            timestampMillis = receiptTimeMillis,
            referenceId = "OWS100139031117",
            referenceType = "REF"
        )

        var savedNote = ""
        var savedTimestamp = 0L

        composeRule.setContent {
            AmarHisabTheme {
                ReceiptScanSheet(
                    accounts = accounts,
                    receiptState = ReceiptScanUiState.Success(scanResult),
                    language = AppLanguage.EN,
                    strings = StringsProvider.get(AppLanguage.EN),
                    onPickImageUri = {},
                    onSaveExpense = { _, _, _, _, _ -> },
                    onSaveVoucherTransaction = { _, _, _, _, _, note, ts ->
                        savedNote = note
                        savedTimestamp = ts
                    },
                    onDismiss = {},
                    defaultCurrencyCode = "KWD"
                )
            }
        }

        composeRule.waitForIdle()

        // Preview card displays Ref: OWS100139031117 (not TrxID)
        composeRule.onNodeWithTag("receipt_preview_reference_id")
            .performScrollTo()
            .assertTextContains("Ref: OWS100139031117", substring = true)

        // Note input displays Ref: OWS100139031117
        composeRule.onNodeWithTag("receipt_note_input")
            .performScrollTo()
            .assertTextContains("Ref: OWS100139031117", substring = true)

        // Time chip preserves 02:23 PM (never defaults to 12:00 AM)
        composeRule.onNodeWithTag("receipt_time_custom")
            .performScrollTo()
            .assertTextContains("02:23", substring = true)

        // Clean labels without redundant "(KWD)" appended next to Select Wallet / Total Amount
        composeRule.onNodeWithText("Select Wallet (KWD)").assertDoesNotExist()
        composeRule.onNodeWithText("Total Amount (KWD)").assertDoesNotExist()

        // Save transaction and confirm exact preserved timestamp & Ref tag
        composeRule.onNodeWithTag("receipt_save_expense_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue("Expected Ref: OWS100139031117 in saved note, got: $savedNote", savedNote.contains("Ref: OWS100139031117"))
        assertFalse("Saved note must not force TrxID:, got: $savedNote", savedNote.contains("TrxID:", ignoreCase = true))
        val savedCal = Calendar.getInstance().apply { timeInMillis = savedTimestamp }
        assertEquals(14, savedCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(23, savedCal.get(Calendar.MINUTE))
    }

    @Test
    fun smartTransactionModalEditPreservesTimeAndSupportsEditableSubcategoryAndRefNote() {
        val accounts = listOf(
            AccountEntity(
                id = 1L,
                name = "KFH Salary",
                type = AccountType.DEBIT_BANK,
                balance = 1200.0,
                currencyCode = "KWD",
                bankOrProvider = "KFH",
                colorArgb = 0xFF0284C7
            )
        )
        val initialTs = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 3, 14, 23, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val editingTx = TransactionEntity(
            id = 55L,
            title = "Wire Transfer",
            amount = 75.25,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.OTHER,
            subcategory = "Remittance",
            accountId = 1L,
            note = "Ref: OWS100139031117",
            timestamp = initialTs
        )

        var savedTitle = ""
        var savedSubcategory = ""
        var savedNote = ""
        var savedTimestamp = 0L

        composeRule.setContent {
            AmarHisabTheme {
                SmartTransactionModal(
                    accounts = accounts,
                    initialMode = TransactionType.EXPENSE,
                    defaultAccountId = 1L,
                    autoOpenKeypad = false,
                    enableSubcategories = true,
                    hapticEnabled = false,
                    language = AppLanguage.EN,
                    strings = StringsProvider.get(AppLanguage.EN),
                    editingTransaction = editingTx,
                    onDismiss = {},
                    onSaveExpenseOrIncome = { title, _, _, _, subcat, _, note, ts ->
                        savedTitle = title
                        savedSubcategory = subcat
                        savedNote = note
                        savedTimestamp = ts
                    },
                    onExecuteTransfer = { _, _, _, _, _ -> }
                )
            }
        }

        composeRule.waitForIdle()

        // Time chip shows 02:23 PM
        composeRule.onNodeWithTag("tx_time_picker_chip")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("02:23", substring = true)

        // Subcategory and note are cleanly editable
        composeRule.onNodeWithTag("tx_subcategory_input")
            .performScrollTo()
            .assertIsDisplayed()
            .performTextClearance()
        composeRule.onNodeWithTag("tx_subcategory_input")
            .performTextInput("Bank Wire")

        composeRule.onNodeWithTag("tx_note_input")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Ref: OWS100139031117", substring = true)

        // Tapping Today preserves 14:23 time instead of clobbering it
        composeRule.onNodeWithTag("tx_date_today").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tx_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("Wire Transfer", savedTitle)
        assertEquals("Bank Wire", savedSubcategory)
        assertEquals("Ref: OWS100139031117", savedNote)
        val savedCal = Calendar.getInstance().apply { timeInMillis = savedTimestamp }
        assertEquals(14, savedCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(23, savedCal.get(Calendar.MINUTE))
    }

    @Test
    fun localReceiptParserAutoMatchesCustomGovtDedCategoryAndExtractsNarrationAndRef() {
        val customGovtDed = ManagedCategoryItem(
            id = "custom_govt_ded",
            type = TransactionType.EXPENSE,
            en = "সরকারি কর্তন।",
            bn = "সরকারি কর্তন।",
            accentColor = Color(0xFF0EA5E9),
            iconKey = "tag",
            subcategories = emptyList(),
            isBuiltIn = false,
            isActive = true,
            legacyCategory = ExpenseCategory.OTHER
        )
        val managedCategories = BuiltInCategoriesCatalog.all + customGovtDed

        val rawReceipt = """
            Kuwait Finance House
            Account Debit Advice
            Reference No: OWS100139031117
            Date: 03/12/2026 14:23:56
            Narration: 01 Nov - 30 Nov 2026, 10% Govt Ded
            Amount: 25.500 KWD
        """.trimIndent()

        val parsed = LocalReceiptTextParser.parseRawReceiptText(
            rawText = rawReceipt,
            defaultCurrencyCode = "KWD",
            managedCategories = managedCategories,
            language = AppLanguage.BN
        )

        assertNotNull(parsed)
        assertEquals(TransactionType.EXPENSE, parsed!!.transactionType)
        assertEquals("custom_govt_ded", parsed.managedCategoryId)
        assertEquals("OWS100139031117", parsed.referenceId)
        assertEquals("REF", parsed.referenceType)
        assertTrue(
            "Expected Ref: OWS100139031117 in summary, got: ${parsed.itemsSummary}",
            parsed.itemsSummary.contains("Ref: OWS100139031117")
        )
        assertTrue(
            "Expected narration period & deduction text in summary, got: ${parsed.itemsSummary}",
            parsed.itemsSummary.contains("01 Nov - 30 Nov 2026, 10% Govt Ded")
        )
        val cal = Calendar.getInstance().apply { timeInMillis = parsed.timestampMillis!! }
        assertEquals(14, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(23, cal.get(Calendar.MINUTE))
    }

    @Test
    fun receiptScanSheetAutoSelectsCustomGovtDedCategoryAndPreFillsEditableDetailsField() {
        val accounts = listOf(
            AccountEntity(
                id = 10L,
                name = "KFH Salary",
                type = AccountType.DEBIT_BANK,
                balance = 950.0,
                currencyCode = "KWD",
                bankOrProvider = "KFH",
                colorArgb = 0xFF0D9488
            )
        )
        val customGovtDed = ManagedCategoryItem(
            id = "custom_govt_ded",
            type = TransactionType.EXPENSE,
            en = "সরকারি কর্তন।",
            bn = "সরকারি কর্তন।",
            accentColor = Color(0xFF0EA5E9),
            iconKey = "tag",
            subcategories = emptyList(),
            isBuiltIn = false,
            isActive = true,
            legacyCategory = ExpenseCategory.OTHER
        )
        val receiptTimeMillis = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 3, 14, 23, 56)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val scanResult = ReceiptScanResult(
            merchantName = "Kuwait Finance House",
            amountBdt = 25.5,
            category = ExpenseCategory.OTHER,
            managedCategoryId = "exp_other",
            itemsSummary = "01 Nov - 30 Nov 2026, 10% Govt Ded",
            transactionType = TransactionType.EXPENSE,
            currencyCode = "KWD",
            providerHint = "KFH",
            dateLabel = "2026-12-03 14:23:56",
            timestampMillis = receiptTimeMillis,
            referenceId = "OWS100139031117",
            referenceType = "REF"
        )

        var savedSubcategory = ""
        var savedNote = ""
        var savedTimestamp = 0L

        composeRule.setContent {
            AmarHisabTheme {
                ReceiptScanSheet(
                    accounts = accounts,
                    receiptState = ReceiptScanUiState.Success(scanResult),
                    language = AppLanguage.BN,
                    strings = StringsProvider.get(AppLanguage.BN),
                    managedCategoryOverrides = listOf(customGovtDed),
                    onPickImageUri = {},
                    onSaveExpense = { _, _, _, _, _ -> },
                    onSaveVoucherWithSubcategory = { _, _, _, _, subcat, _, note, ts ->
                        savedSubcategory = subcat
                        savedNote = note
                        savedTimestamp = ts
                    },
                    onDismiss = {},
                    defaultCurrencyCode = "KWD"
                )
            }
        }

        composeRule.waitForIdle()

        // Custom category "সরকারি কর্তন।" is auto-selected immediately
        composeRule.onNodeWithTag("receipt_managed_cat_custom_govt_ded")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsSelected()

        // Details / Ref / TrxID input auto-populates both Ref and narration text
        composeRule.onNodeWithTag("receipt_note_input")
            .performScrollTo()
            .assertTextContains("Ref: OWS100139031117", substring = true)
            .assertTextContains("01 Nov - 30 Nov 2026, 10% Govt Ded", substring = true)

        // Preserves accurate time (০২:২৩ / 02:23 PM from 14:23:56, localized in Bangla)
        composeRule.onNodeWithTag("receipt_time_custom")
            .performScrollTo()
            .assertTextContains("০২:২৩", substring = true)

        // Field stays freely editable
        composeRule.onNodeWithTag("receipt_note_input")
            .performScrollTo()
            .performTextInput(" (Verified)")

        composeRule.onNodeWithTag("receipt_save_expense_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        assertEquals("সরকারি কর্তন।", savedSubcategory)
        assertTrue("Expected Ref in saved note, got: $savedNote", savedNote.contains("Ref: OWS100139031117"))
        assertTrue(
            "Expected narration in saved note, got: $savedNote",
            savedNote.contains("01 Nov - 30 Nov 2026, 10% Govt Ded")
        )
        assertTrue("Expected user edit in saved note, got: $savedNote", savedNote.contains("(Verified)"))
        val savedCal = Calendar.getInstance().apply { timeInMillis = savedTimestamp }
        assertEquals(14, savedCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(23, savedCal.get(Calendar.MINUTE))
    }

    @Test
    fun restaurantBillIgnoresSubtotalAndTenderedAndAdaptsReceiptFormWithoutBankFields() {
        val rawRestaurantBill = """
            Sultan's Dine Restaurant
            Dhanmondi Branch
            Bill No: 402
            Date: 03/12/2026 19:45:10
            2x Kacchi Biryani 900.00
            2x Borhani 180.00
            Subtotal: 1080.00
            VAT: 54.00
            Grand Total: 1134.00 BDT
            Cash Tendered: 1500.00
            Change Due: 366.00
        """.trimIndent()

        val parsed = LocalReceiptTextParser.parseRawReceiptText(
            rawText = rawRestaurantBill,
            defaultCurrencyCode = "BDT",
            managedCategories = BuiltInCategoriesCatalog.all,
            language = AppLanguage.BN
        )

        assertNotNull(parsed)
        assertEquals(ReceiptDocumentKind.RETAIL_DINING_EXPENSE, parsed!!.documentKind)
        assertEquals(TransactionType.EXPENSE, parsed.transactionType)
        assertEquals(1134.0, parsed.amountBdt, 0.01)
        assertEquals("Bill #402", parsed.invoiceOrReceiptNo)
        assertEquals("exp_food_dining", parsed.managedCategoryId)
        assertTrue(
            "Expected store/restaurant name, got: ${parsed.merchantName}",
            parsed.merchantName.contains("Sultan's Dine", ignoreCase = true)
        )
        assertTrue(
            "Expected items summary to include Kacchi Biryani, got: ${parsed.itemsSummary}",
            parsed.itemsSummary.contains("Kacchi Biryani", ignoreCase = true)
        )
        assertTrue(
            "Expected items summary to include Bill #402, got: ${parsed.itemsSummary}",
            parsed.itemsSummary.contains("Bill #402")
        )
        val cal = Calendar.getInstance().apply { timeInMillis = parsed.timestampMillis!! }
        assertEquals(19, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(45, cal.get(Calendar.MINUTE))

        val accounts = listOf(
            AccountEntity(
                id = 21L,
                name = "Cash Wallet",
                type = AccountType.CASH,
                balance = 5000.0,
                currencyCode = "BDT",
                bankOrProvider = "Cash",
                colorArgb = 0xFF16A34A
            )
        )

        composeRule.setContent {
            AmarHisabTheme {
                ReceiptScanSheet(
                    accounts = accounts,
                    receiptState = ReceiptScanUiState.Success(parsed),
                    language = AppLanguage.BN,
                    strings = StringsProvider.get(AppLanguage.BN),
                    onPickImageUri = {},
                    onSaveExpense = { _, _, _, _, _ -> },
                    onDismiss = {},
                    defaultCurrencyCode = "BDT"
                )
            }
        }
        composeRule.waitForIdle()

        // Retail/Dining badge is displayed and bank-transfer-only fields are NOT forced onto the form
        composeRule.onNodeWithTag("receipt_detected_doc_kind_badge")
            .performScrollTo()
            .assertTextContains("কেনাকাটা / ডাইনিং বিল", substring = true)
        composeRule.onNodeWithTag("receipt_destination_input").assertDoesNotExist()
        composeRule.onNodeWithTag("receipt_source_account_input").assertDoesNotExist()

        // Dining category is automatically selected
        composeRule.onNodeWithTag("receipt_managed_cat_exp_food_dining")
            .performScrollTo()
            .assertIsSelected()

        // Bill number and purchased items are pre-filled in the editable details field
        composeRule.onNodeWithTag("receipt_note_input")
            .performScrollTo()
            .assertTextContains("Bill #402", substring = true)
            .assertTextContains("Kacchi Biryani", substring = true)

        // Manual override to Bank / Transfer dynamically reveals transfer fields
        composeRule.onNodeWithTag("receipt_doc_kind_BANK_TRANSFER_SLIP")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("receipt_destination_input")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun saleIncomeInvoiceDetectsIncomeModeBuyerAndSoldItemsAndBankSlipExtractsSourceAndDestination() {
        val rawSaleInvoice = """
            Sales Invoice
            Invoice No: INV-2026-99
            Buyer: Rahim Traders
            Date: 03/12/2026 11:15:00
            2x LED Monitor 24000
            Total Payable: 24000 BDT
        """.trimIndent()

        val parsedSale = LocalReceiptTextParser.parseRawReceiptText(
            rawText = rawSaleInvoice,
            defaultCurrencyCode = "BDT",
            managedCategories = BuiltInCategoriesCatalog.all,
            language = AppLanguage.EN
        )

        assertNotNull(parsedSale)
        assertEquals(ReceiptDocumentKind.SALE_INCOME_RECEIPT, parsedSale!!.documentKind)
        assertEquals(TransactionType.INCOME, parsedSale.transactionType)
        assertEquals("Rahim Traders", parsedSale.merchantName)
        assertEquals("Invoice #INV-2026-99", parsedSale.invoiceOrReceiptNo)
        assertEquals(24000.0, parsedSale.amountBdt, 0.01)
        assertTrue(
            "Expected sold items in summary, got: ${parsedSale.itemsSummary}",
            parsedSale.itemsSummary.contains("LED Monitor", ignoreCase = true)
        )

        val accounts = listOf(
            AccountEntity(
                id = 31L,
                name = "Business Bank",
                type = AccountType.DEBIT_BANK,
                balance = 10000.0,
                currencyCode = "BDT",
                bankOrProvider = "DBBL",
                colorArgb = 0xFF2563EB
            )
        )
        var savedType: TransactionType? = null
        var savedTitle = ""

        composeRule.setContent {
            AmarHisabTheme {
                ReceiptScanSheet(
                    accounts = accounts,
                    receiptState = ReceiptScanUiState.Success(parsedSale),
                    language = AppLanguage.EN,
                    strings = StringsProvider.get(AppLanguage.EN),
                    onPickImageUri = {},
                    onSaveExpense = { _, _, _, _, _ -> },
                    onSaveVoucherWithSubcategory = { title, _, type, _, _, _, _, _ ->
                        savedTitle = title
                        savedType = type
                    },
                    onDismiss = {},
                    defaultCurrencyCode = "BDT"
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("receipt_detected_doc_kind_badge")
            .performScrollTo()
            .assertTextContains("Sale / Income Voucher", substring = true)
        composeRule.onNodeWithTag("receipt_destination_input").assertDoesNotExist()
        composeRule.onNodeWithTag("receipt_merchant_input")
            .performScrollTo()
            .assertTextContains("Rahim Traders", substring = true)
        composeRule.onNodeWithTag("receipt_save_expense_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        assertEquals(TransactionType.INCOME, savedType)
        assertEquals("Rahim Traders", savedTitle)

        // Verify Bank Transfer slip extracts source account, destination/recipient, narration, and Ref cleanly
        val rawBankSlip = """
            Kuwait Finance House
            Online Wire Transfer
            From Account: KFH Salary **** 4321
            Beneficiary: DBBL A/C 148105009911
            Reference No: OWS100139031117
            Purpose: Eid Gift for Family
            Date: 03/12/2026 14:23:56
            Total Amount: 150.000 KWD
        """.trimIndent()
        val parsedBank = LocalReceiptTextParser.parseRawReceiptText(
            rawText = rawBankSlip,
            defaultCurrencyCode = "KWD",
            managedCategories = BuiltInCategoriesCatalog.all,
            language = AppLanguage.EN
        )
        assertNotNull(parsedBank)
        assertEquals(ReceiptDocumentKind.BANK_TRANSFER_SLIP, parsedBank!!.documentKind)
        assertTrue(parsedBank.sourceAccountHint.contains("4321"))
        assertTrue(parsedBank.destinationAccountHint.contains("DBBL A/C 148105009911"))
        assertEquals("OWS100139031117", parsedBank.referenceId)
        assertEquals("REF", parsedBank.referenceType)
        assertTrue(parsedBank.narrationPurpose.contains("Eid Gift", ignoreCase = true))
        assertEquals("exp_charity_gifts", parsedBank.managedCategoryId)
    }
}
