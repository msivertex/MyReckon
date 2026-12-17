package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.ai.GeminiAiService
import com.example.data.ai.LocalReceiptTextParser
import com.example.data.ai.ReceiptVoucherMatcher
import com.example.data.local.AccountEntity
import com.example.data.model.AccountType
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.ExpenseCategory
import com.example.data.model.ReceiptDocumentKind
import com.example.data.model.ReceiptScanResult
import com.example.data.model.ReceiptTransferFlow
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.ReceiptScanSheet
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
class ReceiptScannerNexusPayFixesRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun nexusPayNpsbMemoToSonaliBank_detectsBdtCurrencyReceiverBlockEmptyNoteAndSlipDateTime() {
        // Exact scenario: DBBL NexusPay NPSB memo with ৳ 3,00,000.00, Receiver's Information lower on slip,
        // dashed month-name date/time, footer "*Applicable fee will be deducted", KWD default currency,
        // AND even an incidental KWD/KD mention elsewhere on the slip.
        val rawNexusPaySlip = """
            Dutch-Bangla Bank PLC
            NexusPay
            Fund Transfer (NPSB)
            Transaction Successful
            Date & Time: 15-Dec-2026 07:35 AM
            Transaction ID: NPSB261215073512
            Transfer Amount: ৳ 3,00,000.00

            Sender's Information
            Account Name: MD SHARIFUL ISLAM
            Account No: 1481510012345
            Branch: KWD Corporate Desk

            Receiver's Information
            Account Name: MD RAHIM UDDIN
            Bank Name: Sonali Bank PLC
            Branch Name: Motijheel Local Office
            Account No: 0100234567891

            *Applicable fee will be deducted
            This is an electronically generated receipt. Helpline: 16216
        """.trimIndent()

        val parsed = LocalReceiptTextParser.parseRawReceiptText(
            rawText = rawNexusPaySlip,
            defaultCurrencyCode = "KWD",
            managedCategories = BuiltInCategoriesCatalog.all,
            language = AppLanguage.BN
        )

        assertNotNull(parsed)
        val result = parsed!!

        // 1. Currency binds strictly to ৳ next to amount (never KWD despite KWD default & KWD elsewhere)
        assertEquals("BDT", result.currencyCode)
        assertEquals(300000.0, result.amountBdt, 0.01)
        assertEquals("Dutch-Bangla Bank", result.providerHint)
        assertEquals(ReceiptTransferFlow.BANK_TO_BANK, result.transferFlow)
        assertEquals(ReceiptDocumentKind.BANK_TRANSFER_SLIP, result.documentKind)

        // 2. Receiver's Information block lower on the slip is extracted completely
        assertTrue(
            "Expected receiver name in destinationAccountHint: ${result.destinationAccountHint}",
            result.destinationAccountHint.contains("MD RAHIM UDDIN", ignoreCase = true)
        )
        assertTrue(
            "Expected Sonali Bank in destinationAccountHint: ${result.destinationAccountHint}",
            result.destinationAccountHint.contains("Sonali Bank", ignoreCase = true)
        )
        assertTrue(
            "Expected branch in destinationAccountHint: ${result.destinationAccountHint}",
            result.destinationAccountHint.contains("Motijheel", ignoreCase = true)
        )
        assertTrue(
            "Expected account number in destinationAccountHint: ${result.destinationAccountHint}",
            result.destinationAccountHint.contains("0100234567891")
        )
        assertEquals(result.destinationAccountHint, result.recipientNameOrNumber)

        // 3. Footer boilerplate is NEVER copied into narration/note
        assertEquals("", result.narrationPurpose)
        assertFalse(
            "Footer boilerplate must not appear in itemsSummary: ${result.itemsSummary}",
            result.itemsSummary.contains("Applicable fee", ignoreCase = true)
        )
        assertFalse(
            "Helpline/electronically generated notice must not appear in itemsSummary: ${result.itemsSummary}",
            result.itemsSummary.contains("electronically generated", ignoreCase = true)
        )

        // 4. Printed date/time "15-Dec-2026 07:35 AM" is parsed accurately (not Today)
        assertNotNull("Expected timestampMillis for 15-Dec-2026 07:35 AM", result.timestampMillis)
        val cal = Calendar.getInstance().apply { timeInMillis = result.timestampMillis!! }
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH))
        assertEquals(15, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(7, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(35, cal.get(Calendar.MINUTE))
    }

    @Test
    fun receiptScanSheet_populatesReceiverEmptyNoteBdtCurrencyAndExactPrintedDateTime() {
        val rawSlip = """
            Dutch-Bangla Bank PLC
            NexusPay NPSB Transfer
            Date & Time: 10-Nov-2026 07:35 AM
            Transaction ID: NPSB261110073599
            Amount: ৳ 3,00,000.00

            Receiver's Information
            Name
            MD RAHIM UDDIN
            Bank
            Sonali Bank PLC
            Branch
            Motijheel Branch
            Account No
            0100234567891

            *Applicable fee will be deducted
        """.trimIndent()

        val parsed = LocalReceiptTextParser.parseRawReceiptText(
            rawText = rawSlip,
            defaultCurrencyCode = "KWD",
            managedCategories = BuiltInCategoriesCatalog.all,
            language = AppLanguage.EN
        )
        assertNotNull(parsed)

        val accounts = listOf(
            AccountEntity(
                id = 1L,
                name = "KFH Salary",
                type = AccountType.DEBIT_BANK,
                balance = 1200.0,
                currencyCode = "KWD",
                bankOrProvider = "KFH",
                colorArgb = 0xFF0D9488
            ),
            AccountEntity(
                id = 2L,
                name = "DBBL Savings",
                type = AccountType.DEBIT_BANK,
                balance = 500000.0,
                currencyCode = "BDT",
                bankOrProvider = "Dutch-Bangla Bank",
                colorArgb = 0xFF2563EB
            )
        )

        var savedAccountId = -1L
        var savedAmount = 0.0
        var savedNote = ""
        var savedTimestamp = 0L

        composeRule.setContent {
            AmarHisabTheme {
                ReceiptScanSheet(
                    accounts = accounts,
                    receiptState = ReceiptScanUiState.Success(parsed!!),
                    language = AppLanguage.EN,
                    strings = StringsProvider.english,
                    defaultCurrencyCode = "KWD",
                    onPickImageUri = {},
                    onSaveExpense = { _, _, _, _, _ -> },
                    onSaveVoucherWithSubcategory = { _, amount, _, _, _, accId, note, ts ->
                        savedAmount = amount
                        savedAccountId = accId
                        savedNote = note
                        savedTimestamp = ts
                    },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Receiver field is filled with full receiver block details
        composeRule.onNodeWithTag("receipt_destination_input")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("MD RAHIM UDDIN", substring = true)
            .assertTextContains("Sonali Bank", substring = true)
            .assertTextContains("0100234567891", substring = true)

        // Custom date chip reflects 10 Nov 2026 (NOT Today!) and time chip reflects 07:35 AM
        composeRule.onNodeWithTag("receipt_date_custom")
            .performScrollTo()
            .assertTextContains("10 Nov 2026", substring = true)
        composeRule.onNodeWithTag("receipt_time_custom")
            .performScrollTo()
            .assertTextContains("07:35", substring = true)

        // Save and verify BDT account matched, exact amount, exact timestamp, and zero footer boilerplate
        composeRule.onNodeWithTag("receipt_save_expense_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        assertEquals(2L, savedAccountId)
        assertEquals(300000.0, savedAmount, 0.01)
        assertFalse("Saved note must not contain footer boilerplate: $savedNote", savedNote.contains("Applicable fee", ignoreCase = true))
        assertTrue("Saved note should contain receiver details: $savedNote", savedNote.contains("MD RAHIM UDDIN"))

        val savedCal = Calendar.getInstance().apply { timeInMillis = savedTimestamp }
        assertEquals(2026, savedCal.get(Calendar.YEAR))
        assertEquals(Calendar.NOVEMBER, savedCal.get(Calendar.MONTH))
        assertEquals(10, savedCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(7, savedCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(35, savedCal.get(Calendar.MINUTE))
    }

    @Test
    fun geminiParseAndMerge_prefersGeminiReceiverStripsBoilerplateAndParsesBroadDateFormats() {
        val service = GeminiAiService()
        val rawJson = """
            {
              "documentKind": "BANK_TRANSFER_SLIP",
              "transferFlow": "BANK_TO_BANK",
              "transactionType": "EXPENSE",
              "merchantName": "Dutch-Bangla Bank NexusPay",
              "amount": 300000.0,
              "feeAmount": 0.0,
              "currencyCode": "৳",
              "providerHint": "Dutch-Bangla Bank",
              "paymentChannelLabel": "NPSB",
              "recipientNameOrNumber": "MD RAHIM UDDIN",
              "destinationAccountHint": "Sonali Bank PLC • Motijheel • 0100234567891",
              "referenceId": "NPSB261215073512",
              "referenceType": "TRX_ID",
              "dateLabel": "15-Dec-2026 07:35 AM",
              "narrationPurpose": "*Applicable fee will be deducted",
              "itemsSummary": "*Applicable fee will be deducted • Thank you for banking with us"
            }
        """.trimIndent()

        val geminiResult = service.parseReceiptJson(rawJson, defaultCurrencyCode = "KWD")
        assertEquals("BDT", geminiResult.currencyCode)
        assertEquals(300000.0, geminiResult.amountBdt, 0.01)
        assertEquals("", geminiResult.narrationPurpose)
        assertFalse(geminiResult.itemsSummary.contains("Applicable fee", ignoreCase = true))
        assertFalse(geminiResult.itemsSummary.contains("Thank you", ignoreCase = true))
        assertTrue(geminiResult.destinationAccountHint.contains("MD RAHIM UDDIN"))
        assertTrue(geminiResult.destinationAccountHint.contains("Sonali Bank PLC"))
        assertNotNull(geminiResult.timestampMillis)

        // Merge prefers Gemini's receiver over local OCR when Gemini returned receiver fields
        val localResult = ReceiptScanResult(
            merchantName = "DBBL",
            amountBdt = 300000.0,
            category = ExpenseCategory.OTHER,
            dateLabel = "15-Dec-2026 07:35 AM",
            itemsSummary = "",
            currencyCode = "BDT",
            recipientNameOrNumber = "OCR NOISE NAME",
            destinationAccountHint = "OCR NOISE BANK"
        )
        val mergedPreferGemini = ReceiptVoucherMatcher.mergeReceiptScanResults(geminiResult, localResult)
        assertTrue(mergedPreferGemini.destinationAccountHint.contains("MD RAHIM UDDIN"))
        assertFalse(mergedPreferGemini.destinationAccountHint.contains("OCR NOISE"))

        // Merge fills missing receiver & missing date from local OCR when Gemini left them blank / Today
        val geminiMissing = geminiResult.copy(
            recipientNameOrNumber = "",
            destinationAccountHint = "",
            dateLabel = "Today",
            timestampMillis = System.currentTimeMillis()
        )
        val localComplete = localResult.copy(
            recipientNameOrNumber = "MD RAHIM UDDIN • Sonali Bank • 0100234567891",
            destinationAccountHint = "MD RAHIM UDDIN • Sonali Bank • 0100234567891",
            dateLabel = "15-Dec-2026 07:35 AM",
            timestampMillis = ReceiptVoucherMatcher.parseReceiptTimestamp("15-Dec-2026 07:35 AM")
        )
        val mergedFillGaps = ReceiptVoucherMatcher.mergeReceiptScanResults(geminiMissing, localComplete)
        assertTrue(mergedFillGaps.destinationAccountHint.contains("Sonali Bank"))
        assertEquals("15-Dec-2026 07:35 AM", mergedFillGaps.dateLabel)
        assertEquals(localComplete.timestampMillis, mergedFillGaps.timestampMillis)

        // Broadened timestamp parser covers dashed month names, 'at' separator, 2-digit year, and Bengali digits
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val variants = listOf(
            "15-Dec-2026 07:35 AM",
            "15-Dec-26 07:35 AM",
            "15 Dec 2026 at 07:35 AM",
            "15 Dec, 2026 07:35 AM",
            "১৫-Dec-২০২৬ ০৭:৩৫ AM"
        )
        variants.forEach { sample ->
            val ts = ReceiptVoucherMatcher.parseReceiptTimestamp(sample, timeZone = tz)
            assertNotNull("Expected parseReceiptTimestamp to parse '$sample'", ts)
            val c = Calendar.getInstance(tz).apply { timeInMillis = ts!! }
            assertEquals("Year mismatch for '$sample'", 2026, c.get(Calendar.YEAR))
            assertEquals("Month mismatch for '$sample'", Calendar.DECEMBER, c.get(Calendar.MONTH))
            assertEquals("Day mismatch for '$sample'", 15, c.get(Calendar.DAY_OF_MONTH))
            assertEquals("Hour mismatch for '$sample'", 7, c.get(Calendar.HOUR_OF_DAY))
            assertEquals("Minute mismatch for '$sample'", 35, c.get(Calendar.MINUTE))
        }
    }

    @Test
    fun currencyFallsBackToDefaultOnlyWhenNoCurrencyNearAmount() {
        val noCurrencySlip = """
            Transfer Receipt
            Amount: 250.00
            Date: 15-Dec-2026 09:00 AM
        """.trimIndent()
        val parsedDefaultKwd = LocalReceiptTextParser.parseRawReceiptText(
            rawText = noCurrencySlip,
            defaultCurrencyCode = "KWD"
        )
        assertNotNull(parsedDefaultKwd)
        assertEquals("KWD", parsedDefaultKwd!!.currencyCode)

        // KWD printed next to amount must still yield KWD even if BDT appears in Receive Amount
        val kwdRemittance = """
            Al Muzaini Exchange
            Amount: KD 85.000
            Exchange Rate: 1 KWD = 398.50 BDT
            Receive Amount: BDT 33,872.50
        """.trimIndent()
        val parsedKwd = LocalReceiptTextParser.parseRawReceiptText(
            rawText = kwdRemittance,
            defaultCurrencyCode = "BDT"
        )
        assertNotNull(parsedKwd)
        assertEquals("KWD", parsedKwd!!.currencyCode)
        assertEquals(85.0, parsedKwd.amountBdt, 0.001)
    }

    @Test
    fun bankAndMfsNameCurrencyDetection_worksAcrossAllSupportedCountriesWhenNoSymbolPrinted() {
        // Bangladesh banks & MFS with NO currency symbol printed and default = KWD -> must infer BDT
        val bdCases = listOf(
            "Dutch-Bangla Bank PLC\nNexusPay Transfer\nAmount: 3,00,000.00\nDate: 15-Dec-2026 07:35 AM",
            "Sonali Bank PLC\nFund Transfer\nAmount: 25,000.00\nDate: 15-Dec-2026",
            "Trust Bank Limited\nTransfer Receipt\nAmount: 12,500.00\nDate: 15-Dec-2026",
            "bKash Send Money\nAmount: 1,500.00\nTrxID: BKA8X12M9Q",
            "Nagad Cash Out\nAmount: 2,000.00\nTxnID: NGD992811"
        )
        bdCases.forEach { slip ->
            val res = LocalReceiptTextParser.parseRawReceiptText(rawText = slip, defaultCurrencyCode = "KWD")
            assertNotNull("Expected parse result for BD slip: $slip", res)
            assertEquals("Expected BDT for BD slip:\n$slip", "BDT", res!!.currencyCode)
        }

        // Kuwait banks with NO clear currency symbol printed and default = BDT -> must infer KWD
        val kwCases = listOf(
            "Kuwait Finance House\nTransfer Receipt\nAmount: 145.500\nDate: 15-Dec-2026",
            "Gulf Bank Kuwait\nOnline Transfer\nAmount: 80.250\nDate: 15-Dec-2026",
            "National Bank of Kuwait\nMobile Transfer\nAmount: 210.000\nDate: 15-Dec-2026"
        )
        kwCases.forEach { slip ->
            val res = LocalReceiptTextParser.parseRawReceiptText(rawText = slip, defaultCurrencyCode = "BDT")
            assertNotNull("Expected parse result for KW slip: $slip", res)
            assertEquals("Expected KWD for KW slip:\n$slip", "KWD", res!!.currencyCode)
        }

        // Other supported countries worldwide with NO currency symbol printed and default = BDT
        val globalCountryCases = listOf(
            "Al Rajhi Bank" to "SAR",
            "stc pay" to "SAR",
            "Emirates NBD" to "AED",
            "Qatar National Bank" to "QAR",
            "Bank Muscat" to "OMR",
            "BenefitPay" to "BHD",
            "Maybank" to "MYR",
            "Touch 'n Go eWallet" to "MYR",
            "DBS Bank" to "SGD",
            "PayNow" to "SGD",
            "State Bank of India" to "INR",
            "Paytm" to "INR",
            "Meezan Bank" to "PKR",
            "JazzCash" to "PKR",
            "eSewa" to "NPR",
            "Bank of Ceylon" to "LKR",
            "Barclays" to "GBP",
            "Monzo" to "GBP",
            "JPMorgan Chase" to "USD",
            "Zelle" to "USD",
            "TD Canada Trust" to "CAD",
            "Interac e-Transfer" to "CAD",
            "Commonwealth Bank" to "AUD",
            "MUFG Bank" to "JPY",
            "PayPay" to "JPY",
            "KakaoPay" to "KRW",
            "Intesa Sanpaolo" to "EUR",
            "Deutsche Bank" to "EUR",
            "BNP Paribas" to "EUR",
            "Bank Mandiri" to "IDR",
            "GoPay" to "IDR",
            "GCash" to "PHP",
            "Kasikornbank" to "THB",
            "Vietcombank" to "VND",
            "Ziraat Bank" to "TRY",
            "National Bank of Egypt" to "EGP",
            "QNB Alahli" to "EGP",
            "Nubank" to "BRL",
            "OPay" to "NGN",
            "M-Pesa" to "KES"
        )
        globalCountryCases.forEach { (provider, expectedCurrency) ->
            val slip = """
                $provider
                Payment Receipt
                Amount: 125.00
                Date: 15-Dec-2026
            """.trimIndent()
            val res = LocalReceiptTextParser.parseRawReceiptText(
                rawText = slip,
                defaultCurrencyCode = "BDT"
            )
            assertNotNull("Expected parse result for $provider", res)
            assertEquals("Expected $expectedCurrency for $provider", expectedCurrency, res!!.currencyCode)
        }
    }

    @Test
    fun printedCurrencySymbolAlwaysBeatsBankCountryAndGlobalProvidersFallbackToDefault() {
        // Conflict 1: Kuwaiti bank slip printing USD 50.00 -> printed USD must beat KWD
        val kfhUsdSlip = """
            Kuwait Finance House
            Card Payment
            Total Amount: USD 50.00
            Date: 15-Dec-2026
        """.trimIndent()
        val kfhUsd = LocalReceiptTextParser.parseRawReceiptText(kfhUsdSlip, defaultCurrencyCode = "BDT")
        assertNotNull(kfhUsd)
        assertEquals("USD", kfhUsd!!.currencyCode)

        // Conflict 2: Bangladeshi bank slip printing $ 20.00 -> printed USD must beat BDT
        val dbblUsdSlip = """
            Dutch-Bangla Bank PLC
            Card Purchase
            Amount: $ 20.00
            Date: 15-Dec-2026
        """.trimIndent()
        val dbblUsd = LocalReceiptTextParser.parseRawReceiptText(dbblUsdSlip, defaultCurrencyCode = "BDT")
        assertNotNull(dbblUsd)
        assertEquals("USD", dbblUsd!!.currencyCode)

        // Conflict 3: UAE bank slip printing € 120.00 -> printed EUR must beat AED
        val enbdEurSlip = """
            Emirates NBD
            International POS
            Total: € 120.00
            Date: 15-Dec-2026
        """.trimIndent()
        val enbdEur = LocalReceiptTextParser.parseRawReceiptText(enbdEurSlip, defaultCurrencyCode = "BDT")
        assertNotNull(enbdEur)
        assertEquals("EUR", enbdEur!!.currencyCode)

        // Source bank wins over receiver bank when no symbol is printed
        val kfhToSonaliNoSymbol = """
            Kuwait Finance House
            Transfer Receipt
            Amount: 95.000
            Date: 15-Dec-2026

            Receiver's Information
            Account Name: MD RAHIM UDDIN
            Bank Name: Sonali Bank PLC
            Account No: 0100234567891
        """.trimIndent()
        val kfhToSonali = LocalReceiptTextParser.parseRawReceiptText(kfhToSonaliNoSymbol, defaultCurrencyCode = "BDT")
        assertNotNull(kfhToSonali)
        assertEquals("KWD", kfhToSonali!!.currencyCode)

        // Multi-country global providers with NO printed symbol fall back to defaultCurrencyCode
        listOf("PayPal", "Wise", "Revolut", "HSBC").forEach { globalProvider ->
            val slip = """
                $globalProvider
                Payment Receipt
                Amount: 42.00
                Date: 15-Dec-2026
            """.trimIndent()
            val asBdt = LocalReceiptTextParser.parseRawReceiptText(slip, defaultCurrencyCode = "BDT")
            val asKwd = LocalReceiptTextParser.parseRawReceiptText(slip, defaultCurrencyCode = "KWD")
            assertEquals("Global provider $globalProvider should fallback to BDT", "BDT", asBdt!!.currencyCode)
            assertEquals("Global provider $globalProvider should fallback to KWD", "KWD", asKwd!!.currencyCode)
        }
    }

    @Test
    fun geminiParseReceiptJson_enforcesThreeTierCurrencyPriorityAcrossCountries() {
        val service = GeminiAiService()

        // Tier 1 > Tier 2: Printed USD next to amount on a Kuwait Finance House slip -> USD
        val kfhPrintedUsd = """
            {
              "documentKind": "BANK_TRANSFER_SLIP",
              "transactionType": "EXPENSE",
              "merchantName": "Kuwait Finance House",
              "amount": 50.0,
              "currencyCode": "USD",
              "currencyPrintedNextToAmount": true,
              "providerHint": "Kuwait Finance House",
              "dateLabel": "2026-12-15 09:00"
            }
        """.trimIndent()
        assertEquals("USD", service.parseReceiptJson(kfhPrintedUsd, defaultCurrencyCode = "BDT").currencyCode)

        // Tier 2: No printed currency symbol on Kuwait Finance House slip (even if model echoed default BDT) -> KWD
        val kfhNoSymbol = """
            {
              "documentKind": "BANK_TRANSFER_SLIP",
              "transactionType": "EXPENSE",
              "merchantName": "Kuwait Finance House",
              "amount": 145.5,
              "currencyCode": "BDT",
              "currencyPrintedNextToAmount": false,
              "providerHint": "Kuwait Finance House",
              "dateLabel": "2026-12-15 09:00"
            }
        """.trimIndent()
        assertEquals("KWD", service.parseReceiptJson(kfhNoSymbol, defaultCurrencyCode = "BDT").currencyCode)

        // Tier 2: Blank currencyCode on Dutch-Bangla Bank slip with default KWD -> BDT
        val dbblBlankCur = """
            {
              "documentKind": "BANK_TRANSFER_SLIP",
              "transactionType": "EXPENSE",
              "merchantName": "Dutch-Bangla Bank",
              "amount": 300000.0,
              "currencyCode": "",
              "currencyPrintedNextToAmount": false,
              "providerHint": "Dutch-Bangla Bank",
              "dateLabel": "2026-12-15 07:35"
            }
        """.trimIndent()
        assertEquals("BDT", service.parseReceiptJson(dbblBlankCur, defaultCurrencyCode = "KWD").currencyCode)

        // Tier 2: Other supported countries (Al Rajhi -> SAR, Maybank -> MYR, Barclays -> GBP)
        listOf(
            "Al Rajhi Bank" to "SAR",
            "Maybank" to "MYR",
            "Barclays" to "GBP",
            "State Bank of India" to "INR"
        ).forEach { (bank, expected) ->
            val raw = """
                {
                  "documentKind": "BANK_TRANSFER_SLIP",
                  "transactionType": "EXPENSE",
                  "merchantName": "$bank",
                  "amount": 100.0,
                  "currencyCode": "",
                  "currencyPrintedNextToAmount": false,
                  "providerHint": "$bank",
                  "dateLabel": "2026-12-15 10:00"
                }
            """.trimIndent()
            assertEquals(expected, service.parseReceiptJson(raw, defaultCurrencyCode = "BDT").currencyCode)
        }

        // Tier 3: Global multi-country provider without printed symbol -> defaultCurrencyCode
        val paypalNoSymbol = """
            {
              "documentKind": "BANK_TRANSFER_SLIP",
              "transactionType": "EXPENSE",
              "merchantName": "PayPal",
              "amount": 25.0,
              "currencyCode": "USD",
              "currencyPrintedNextToAmount": false,
              "providerHint": "PayPal",
              "dateLabel": "2026-12-15 10:00"
            }
        """.trimIndent()
        assertEquals("BDT", service.parseReceiptJson(paypalNoSymbol, defaultCurrencyCode = "BDT").currencyCode)

        // Tier 1 on global provider: PayPal WITH printed USD symbol -> USD
        val paypalPrintedUsd = """
            {
              "documentKind": "BANK_TRANSFER_SLIP",
              "transactionType": "EXPENSE",
              "merchantName": "PayPal",
              "amount": 25.0,
              "currencyCode": "USD",
              "currencyPrintedNextToAmount": true,
              "providerHint": "PayPal",
              "dateLabel": "2026-12-15 10:00"
            }
        """.trimIndent()
        assertEquals("USD", service.parseReceiptJson(paypalPrintedUsd, defaultCurrencyCode = "BDT").currencyCode)
    }
}

