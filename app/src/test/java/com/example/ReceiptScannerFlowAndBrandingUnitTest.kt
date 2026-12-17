package com.example

import com.example.data.ai.InsightsSummaryHelper
import com.example.data.ai.LocalReceiptTextParser
import com.example.data.ai.ReceiptScanErrorCategory
import com.example.data.ai.ReceiptVoucherMatcher
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.ReceiptDocumentKind
import com.example.data.model.ReceiptTransferFlow
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptScannerFlowAndBrandingUnitTest {

    @Test
    fun detectsBankToBankBeftnTransferSlip() {
        val raw = """
            City Bank Citytouch
            BEFTN Fund Transfer Successful
            From Account: City Bank A/C **** 4821
            To Account: Dutch-Bangla Bank A/C **** 7788
            Amount: BDT 25,000.00
            Reference No: CTY99881122
            Date: 2026-11-18 14:23:56
        """.trimIndent()

        val parsed = LocalReceiptTextParser.parseRawReceiptText(raw, "BDT")
        assertNotNull(parsed)
        assertEquals(ReceiptTransferFlow.BANK_TO_BANK, parsed!!.transferFlow)
        assertEquals(ReceiptDocumentKind.BANK_TRANSFER_SLIP, parsed.documentKind)
        assertEquals("BDT", parsed.currencyCode)
        assertEquals(25000.0, parsed.amountBdt, 0.01)
        assertEquals("CTY99881122", parsed.referenceId)
        assertEquals("BEFTN", parsed.paymentChannelLabel)
    }

    @Test
    fun detectsBankToMfsTransferSlip() {
        val raw = """
            BRAC Bank Astha
            Bank to bKash Transfer
            From Account: BRAC Bank **** 3104
            To Account: bKash 01711223344
            Amount: Tk 8,500
            Reference No: BBL44556677
            Date: 19/11/2026 11:10 AM
        """.trimIndent()

        val parsed = LocalReceiptTextParser.parseRawReceiptText(raw, "BDT")
        assertNotNull(parsed)
        assertEquals(ReceiptTransferFlow.BANK_TO_MFS, parsed!!.transferFlow)
        assertEquals(ReceiptDocumentKind.BANK_TRANSFER_SLIP, parsed.documentKind)
        assertEquals(8500.0, parsed.amountBdt, 0.01)
        assertEquals("BDT", parsed.currencyCode)
    }

    @Test
    fun detectsMfsCashOutCashInAndBanglaQr() {
        val cashOutRaw = """
            bKash Cash Out Successful
            Agent: 01819001122
            Amount: Tk 5,000.00
            Charge: Tk 92.50
            TrxID: BKA88442211
            2026-11-20 18:45
        """.trimIndent()
        val cashOut = LocalReceiptTextParser.parseRawReceiptText(cashOutRaw, "BDT")
        assertNotNull(cashOut)
        assertEquals(ReceiptTransferFlow.MFS_CASH_OUT, cashOut!!.transferFlow)
        assertEquals(TransactionType.EXPENSE, cashOut.transactionType)
        assertEquals(5000.0, cashOut.amountBdt, 0.01)
        assertEquals(92.50, cashOut.feeAmount, 0.01)
        assertEquals("BKA88442211", cashOut.referenceId)

        val cashInRaw = """
            Nagad Cash In Received
            From: Agent 01911002233
            Amount: BDT 12,000
            TrxID: NGD77331100
        """.trimIndent()
        val cashIn = LocalReceiptTextParser.parseRawReceiptText(cashInRaw, "BDT")
        assertNotNull(cashIn)
        assertEquals(ReceiptTransferFlow.MFS_CASH_IN, cashIn!!.transferFlow)
        assertEquals(TransactionType.INCOME, cashIn.transactionType)
        assertEquals(12000.0, cashIn.amountBdt, 0.01)

        val banglaQrRaw = """
            Bangla QR Payment
            Merchant: Shwapno Dhanmondi
            Paid via bKash
            Total Amount: BDT 1,450.00
            TrxID: BQR55221199
        """.trimIndent()
        val qr = LocalReceiptTextParser.parseRawReceiptText(banglaQrRaw, "BDT")
        assertNotNull(qr)
        assertEquals(ReceiptTransferFlow.MFS_BANGLA_QR, qr!!.transferFlow)
        assertEquals(TransactionType.EXPENSE, qr.transactionType)
        assertEquals("Bangla QR", qr.paymentChannelLabel)
        assertEquals(1450.0, qr.amountBdt, 0.01)
    }

    @Test
    fun detectsInternationalCrossBorderRemittanceWithCurrencyAndFx() {
        val kwdRemit = """
            Al Muzaini Exchange
            International Remittance Receipt
            Amount: KD 120.000
            Fee: KD 1.500
            Exchange Rate: 1 KWD = 398.50 BDT
            Receive Amount: BDT 47,820.00
            Beneficiary: Rahim Uddin - Islami Bank
            Ref No: MUZ2026112109
            Date: 2026-11-21 15:30:00
        """.trimIndent()

        val parsed = LocalReceiptTextParser.parseRawReceiptText(kwdRemit, "BDT")
        assertNotNull(parsed)
        assertEquals(ReceiptTransferFlow.INTERNATIONAL_REMITTANCE, parsed!!.transferFlow)
        assertEquals("KWD", parsed.currencyCode)
        assertEquals(120.0, parsed.amountBdt, 0.001)
        assertEquals(1.5, parsed.feeAmount, 0.001)
        assertEquals("BDT", parsed.destinationCurrencyCode)
        assertEquals(47820.0, parsed.destinationAmount, 0.01)
        assertEquals(398.5, parsed.exchangeRate, 0.01)
        assertEquals("KW", parsed.sourceCountryCode)
        assertEquals("BD", parsed.destinationCountryCode)
        assertEquals("MUZ2026112109", parsed.referenceId)
    }

    @Test
    fun detectsRetailDiningBillAndSalesIncomeVoucherWithSubcategory() {
        val diningRaw = """
            Sultan's Dine Restaurant
            Invoice #INV-882
            2x Kacchi Biryani 900.00
            2x Borhani 160.00
            Subtotal: 1,060.00
            VAT: 53.00
            Grand Total: BDT 1,113.00
        """.trimIndent()
        val dining = LocalReceiptTextParser.parseRawReceiptText(
            rawText = diningRaw,
            defaultCurrencyCode = "BDT",
            managedCategories = BuiltInCategoriesCatalog.all,
            language = AppLanguage.BN
        )
        assertNotNull(dining)
        assertEquals(ReceiptTransferFlow.RETAIL_DINING_BILL, dining!!.transferFlow)
        assertEquals(ReceiptDocumentKind.RETAIL_DINING_EXPENSE, dining.documentKind)
        assertEquals(TransactionType.EXPENSE, dining.transactionType)
        assertEquals(1113.0, dining.amountBdt, 0.01)
        assertEquals("exp_food_dining", dining.managedCategoryId)
        assertEquals("রেস্টুরেন্ট", dining.suggestedSubcategory)

        val salesRaw = """
            Sales Invoice #SI-904
            Sold To: Karim Electronics
            2x LED Monitor 24000
            Total Amount: BDT 24,000.00
            Payment Received
        """.trimIndent()
        val sales = LocalReceiptTextParser.parseRawReceiptText(salesRaw, "BDT")
        assertNotNull(sales)
        assertEquals(ReceiptTransferFlow.SALE_INCOME_VOUCHER, sales!!.transferFlow)
        assertEquals(ReceiptDocumentKind.SALE_INCOME_RECEIPT, sales.documentKind)
        assertEquals(TransactionType.INCOME, sales.transactionType)
        assertEquals(24000.0, sales.amountBdt, 0.01)
    }

    @Test
    fun enforcesStrictAiScanningBrandingWithoutGeminiOrGoogleAiStudio() {
        val bn = StringsProvider.bangla
        val en = StringsProvider.english

        assertEquals("এআই স্ক্যানিং", bn.actionReceiptScan)
        assertEquals("এআই স্ক্যানিং", bn.receiptScanTitle)
        assertTrue(bn.analyzingReceipt.contains("এআই স্ক্যানিং"))

        assertEquals("AI Scanning", en.actionReceiptScan)
        assertEquals("AI Scanning", en.receiptScanTitle)
        assertTrue(en.analyzingReceipt.contains("AI Scanning"))

        val allChecked = listOf(
            bn.actionReceiptScan,
            bn.receiptScanTitle,
            bn.receiptScanSubtitle,
            bn.analyzingReceipt,
            bn.aiBriefingSubtitle,
            en.actionReceiptScan,
            en.receiptScanTitle,
            en.receiptScanSubtitle,
            en.analyzingReceipt,
            en.aiBriefingSubtitle
        )
        allChecked.forEach { text ->
            val lower = text.lowercase()
            assertFalse("Unexpected Gemini mention in: $text", lower.contains("gemini"))
            assertFalse("Unexpected জেমিনি mention in: $text", text.contains("জেমিনি"))
            assertFalse("Unexpected Google AI Studio mention in: $text", lower.contains("google ai studio"))
        }

        // Verify 'স্ক্রিনশট' / 'screenshot' is cleanly removed from scanner labels
        assertFalse(bn.receiptScanSubtitle.contains("স্ক্রিনশট"))
        assertFalse(bn.pickReceiptPhoto.contains("স্ক্রিনশট"))
        assertFalse(en.receiptScanSubtitle.lowercase().contains("screenshot"))
        assertFalse(en.pickReceiptPhoto.lowercase().contains("screenshot"))
    }

    @Test
    fun parsesClearDigitalBkashTransferReceiptWithCommaTotalAndAllFields() {
        val raw = """
            Total: BDT 1,000.00
            Amount: BDT 1,000.00
            bKash Number: 01992639898
            Reference No: OWS100139171253
            Narration: Helping
            Transaction Date Time: 2026-12-04 10:05:57
        """.trimIndent()

        val parsed = LocalReceiptTextParser.parseRawReceiptText(raw, "BDT")
        assertNotNull(parsed)
        assertEquals("BDT", parsed!!.currencyCode)
        assertEquals(1000.0, parsed.amountBdt, 0.01)
        assertEquals("bKash 01992639898", parsed.destinationAccountHint)
        assertEquals("OWS100139171253", parsed.referenceId)
        assertEquals("REF", parsed.referenceType)
        assertEquals("Helping", parsed.narrationPurpose)
        assertTrue(parsed.itemsSummary.contains("Ref: OWS100139171253"))
        assertTrue(parsed.itemsSummary.contains("Helping"))
        assertEquals("2026-12-04 10:05:57", parsed.dateLabel)
        assertNotNull(parsed.timestampMillis)
        assertEquals(ReceiptDocumentKind.BANK_TRANSFER_SLIP, parsed.documentKind)
        assertFalse("Merchant should not be the Total line", parsed.merchantName.startsWith("Total", ignoreCase = true))
    }

    @Test
    fun parsesTwoColumnSplitLinesAndLargeCommaAmountsIgnoringIdsAndPhones() {
        val raw = """
            Bank Transfer Receipt
            bKash Number
            01992639898
            Reference No: OWS100139171253
            Amount
            BDT 16,926.00
            Total
            BDT 16,926.00
            Narration: Family Support
            Transaction Date Time: 2026-12-04 10:05:57
        """.trimIndent()

        val parsed = LocalReceiptTextParser.parseRawReceiptText(raw, "BDT")
        assertNotNull(parsed)
        assertEquals("BDT", parsed!!.currencyCode)
        assertEquals(16926.0, parsed.amountBdt, 0.01)
        assertEquals("bKash 01992639898", parsed.destinationAccountHint)
        assertEquals("OWS100139171253", parsed.referenceId)
        assertEquals("Family Support", parsed.narrationPurpose)
    }

    @Test
    fun extractsUnmaskedSourceAndMfsNumbersForBdt500ReceiptAndSanitizesErrorsHonestly() {
        val raw = """
            City Bank Transfer
            From Account: 102030405060
            bKash Number: 01992639898
            Total: BDT 500.00
            Reference No: CTB500112233
            Narration: Monthly Allowance
            Date: 2026-12-05 09:15:00
        """.trimIndent()

        val parsed = LocalReceiptTextParser.parseRawReceiptText(raw, "BDT")
        assertNotNull(parsed)
        assertEquals("BDT", parsed!!.currencyCode)
        assertEquals(500.0, parsed.amountBdt, 0.01)
        assertEquals("102030405060", parsed.sourceAccountHint)
        assertEquals("bKash 01992639898", parsed.destinationAccountHint)
        assertEquals("CTB500112233", parsed.referenceId)
        assertEquals(ReceiptTransferFlow.BANK_TO_MFS, parsed.transferFlow)

        val appCheckErrBn = InsightsSummaryHelper.sanitizeReceiptScanError(
            rawMessage = "HTTP 403 App Check token is invalid",
            language = AppLanguage.BN
        )
        assertEquals(ReceiptScanErrorCategory.APP_CHECK_INVALID, appCheckErrBn.category)
        assertFalse(appCheckErrBn.guidance.contains("ইন্টারনেট সংযোগ"))
        assertFalse(appCheckErrBn.message.lowercase().contains("gemini"))
        assertFalse(appCheckErrBn.message.lowercase().contains("google ai"))

        val genericNetworkWordErr = InsightsSummaryHelper.sanitizeReceiptScanError(
            rawMessage = "Internal network parser failure",
            language = AppLanguage.EN
        )
        assertEquals(ReceiptScanErrorCategory.GENERAL, genericNetworkWordErr.category)
        assertFalse(genericNetworkWordErr.message.lowercase().contains("offline"))
    }
}
