package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.export.MonthlyReportExporter
import com.example.data.export.ReportExportFormat
import com.example.data.export.ReportPeriodType
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import com.example.data.market.MarketSnapshot
import com.example.data.model.AccountNameResolver
import com.example.data.model.AccountType
import com.example.data.model.ExpenseCategory
import com.example.data.model.TransactionType
import com.example.data.model.TransferNoteCodec
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.TransactionVoucherDetailSheet
import com.example.ui.theme.AmarHisabTheme
import com.example.ui.viewmodel.MainUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class UnifiedWalletLabelDisplayRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val profileName = "MD Shariful Islam"

    private val allUserAccounts = listOf(
        AccountEntity(
            id = 1L,
            name = "Shariful Islam",
            type = AccountType.DEBIT_BANK,
            balance = 45_000.0,
            bankOrProvider = "Trust Bank",
            accountSubtype = "Salary Account",
            colorArgb = 0xFF006A4EL,
            currencyCode = "BDT"
        ),
        AccountEntity(
            id = 2L,
            name = "MD Shariful Islam",
            type = AccountType.DEBIT_BANK,
            balance = 240.0,
            bankOrProvider = "Kuwait Finance House (KFH)",
            accountSubtype = "Salary Account",
            colorArgb = 0xFF007E33L,
            currencyCode = "KWD"
        ),
        AccountEntity(
            id = 3L,
            name = "Shariful Islam",
            type = AccountType.DEBIT_BANK,
            balance = 82_000.0,
            bankOrProvider = "Dutch-Bangla Bank",
            accountSubtype = "Savings Account",
            colorArgb = 0xFF005B9AL,
            currencyCode = "BDT"
        ),
        AccountEntity(
            id = 4L,
            name = "MD Shariful Islam",
            type = AccountType.CREDIT_CARD,
            balance = 12_500.0,
            creditLimit = 100_000.0,
            bankOrProvider = "Trust Bank",
            colorArgb = 0xFF0F766EL,
            currencyCode = "BDT"
        ),
        AccountEntity(
            id = 5L,
            name = "Shariful Islam",
            type = AccountType.PREPAID_CARD,
            balance = 5_000.0,
            bankOrProvider = "Dutch-Bangla Bank",
            colorArgb = 0xFF1E3A8AL,
            currencyCode = "BDT"
        ),
        AccountEntity(
            id = 6L,
            name = "Shariful Islam",
            type = AccountType.MFS,
            balance = 8_200.0,
            bankOrProvider = "bKash",
            accountSubtype = "Personal",
            colorArgb = 0xFFE2136EL,
            currencyCode = "BDT"
        ),
        AccountEntity(
            id = 7L,
            name = "MD Shariful Islam",
            type = AccountType.MFS,
            balance = 3_100.0,
            bankOrProvider = "Nagad",
            accountSubtype = "Personal",
            colorArgb = 0xFFEA580CL,
            currencyCode = "BDT"
        ),
        AccountEntity(
            id = 8L,
            name = "Shariful Islam",
            type = AccountType.CASH,
            balance = 45.0,
            bankOrProvider = "Cash",
            colorArgb = 0xFF10B981L,
            currencyCode = "KWD"
        ),
        AccountEntity(
            id = 9L,
            name = "MD Shariful Islam",
            type = AccountType.CASH,
            balance = 4_500.0,
            bankOrProvider = "নগদ টাকা",
            colorArgb = 0xFF059669L,
            currencyCode = "BDT"
        )
    )

    @Test
    fun resolver_unifiesAllAccountWalletLabelsWithoutHolderName() {
        val expectedBn = mapOf(
            1L to "TRUST Salary",
            2L to "KFH Salary",
            3L to "DBBL Savings",
            4L to "TRUST Credit Card",
            5L to "DBBL Prepaid Card",
            6L to "বিকাশ",
            7L to "নগদ",
            8L to "নগদ দিনার",
            9L to "নগদ টাকা"
        )
        allUserAccounts.forEach { acc ->
            val label = AccountNameResolver.resolveWalletDisplayLabel(
                account = acc,
                allAccounts = allUserAccounts,
                language = AppLanguage.BN,
                profileUserName = profileName
            )
            assertEquals("Account ${acc.id} BN label mismatch", expectedBn.getValue(acc.id), label)
            assertFalse("Label must not contain holder name: $label", label.contains("Shariful", ignoreCase = true))
        }

        val expectedEn = mapOf(
            1L to "TRUST Salary",
            2L to "KFH Salary",
            3L to "DBBL Savings",
            4L to "TRUST Credit Card",
            5L to "DBBL Prepaid Card",
            6L to "bKash",
            7L to "Nagad",
            8L to "Cash Dinar",
            9L to "Cash Taka"
        )
        allUserAccounts.forEach { acc ->
            val label = AccountNameResolver.resolveWalletDisplayLabel(
                account = acc,
                allAccounts = allUserAccounts,
                language = AppLanguage.EN,
                profileUserName = profileName
            )
            assertEquals("Account ${acc.id} EN label mismatch", expectedEn.getValue(acc.id), label)
            assertFalse("Label must not contain holder name: $label", label.contains("Shariful", ignoreCase = true))
        }
    }

    @Test
    fun activityListAndTransactionDetails_showSpecificWalletLabelsNeverHolderName() {
        val nowMillis = System.currentTimeMillis()
        val txBkash = TransactionEntity(
            id = 1001L,
            title = "মোবাইল রিচার্জ",
            amount = 500.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.RENT_UTILITIES,
            subcategory = "মোবাইল রিচার্জ",
            accountId = 6L, // bKash with name="Shariful Islam"
            note = "Ref: TRX991234 • ব্যক্তিগত নম্বর",
            currencyCode = "BDT",
            timestamp = nowMillis
        )
        val txTrustSalary = TransactionEntity(
            id = 1002L,
            title = "মাসিক বেতন",
            amount = 55_000.0,
            type = TransactionType.INCOME,
            category = ExpenseCategory.SALARY_INCOME,
            subcategory = "বেতন",
            accountId = 1L, // Trust Bank Salary with name="Shariful Islam"
            note = "Ref: SAL-2026-12",
            currencyCode = "BDT",
            timestamp = nowMillis - 1_000L
        )
        val txCashDinar = TransactionEntity(
            id = 1003L,
            title = "Lunch",
            amount = 3.5,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.FOOD_DINING,
            subcategory = "দুপুরের খাবার",
            accountId = 8L, // Cash KWD with name="Shariful Islam"
            note = "Kuwait City",
            currencyCode = "KWD",
            timestamp = nowMillis - 2_000L
        )
        val txTransfer = TransactionEntity(
            id = 1004L,
            // Legacy stored title containing holder name — must still resolve cleanly by account IDs
            title = "MD Shariful Islam (KFH • KWD) → Shariful Islam (bKash • BDT)",
            amount = 20.0,
            type = TransactionType.TRANSFER,
            category = ExpenseCategory.TRANSFER,
            subcategory = "Wallet Transfer",
            accountId = 2L, // KFH Salary
            toAccountId = 6L, // bKash
            note = TransferNoteCodec.encode("পরিবারের খরচ", "KWD", "BDT", 395.0, 7900.0),
            currencyCode = "KWD",
            timestamp = nowMillis - 3_000L
        )

        val state = MainUiState(
            prefs = UserPrefs(userName = profileName, language = AppLanguage.BN, mainCurrencyCode = "BDT"),
            accounts = allUserAccounts,
            transactions = listOf(txBkash, txTrustSalary, txCashDinar, txTransfer)
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = true) {
                ActivityScreen(
                    state = state,
                    strings = StringsProvider.bangla,
                    onOpenReceiptScan = {},
                    onDeleteTransaction = {},
                    marketSnapshot = MarketSnapshot.defaultReference()
                )
            }
        }
        composeRule.waitForIdle()

        // Activity list must display wallet names and NEVER "Shariful Islam"
        assertTrue(composeRule.onAllNodesWithText("বিকাশ", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("TRUST Salary", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("নগদ দিনার", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("KFH Salary → বিকাশ", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(
            "Activity list must never leak holder name",
            composeRule.onAllNodesWithText("Shariful Islam", substring = true).fetchSemanticsNodes().isEmpty()
        )

        // Open Transaction Details ("লেনদেনের বিবরণ") for TRUST Salary entry
        composeRule.onNodeWithTag("activity_tx_card_1002").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("activity_voucher_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("voucher_wallet_name")
            .assertIsDisplayed()
            .assertTextEquals("TRUST Salary")
        composeRule.onNodeWithTag("voucher_reference_value")
            .performScrollTo()
            .assertTextEquals("SAL-2026-12")
        assertTrue(
            "Transaction details must never show holder name",
            composeRule.onAllNodesWithText("Shariful Islam", substring = true).fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    fun transactionDetailsSheet_transferEndpointsShowUnifiedWalletNamesNotHolderName() {
        val nowMillis = System.currentTimeMillis()
        val accountsById = allUserAccounts.associateBy { it.id }
        val txTransfer = TransactionEntity(
            id = 2001L,
            title = "Shariful Islam → MD Shariful Islam",
            amount = 15.0,
            type = TransactionType.TRANSFER,
            category = ExpenseCategory.TRANSFER,
            subcategory = "Wallet Transfer",
            accountId = 2L, // KFH Salary
            toAccountId = 1L, // TRUST Salary
            note = TransferNoteCodec.encode("ব্যাংক ট্রান্সফার", "KWD", "BDT", 395.0, 5925.0),
            currencyCode = "KWD",
            timestamp = nowMillis
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                TransactionVoucherDetailSheet(
                    tx = txTransfer,
                    accountsById = accountsById,
                    language = AppLanguage.BN,
                    strings = StringsProvider.bangla,
                    prefs = UserPrefs(userName = profileName, language = AppLanguage.BN),
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("voucher_from_wallet")
            .performScrollTo()
            .assertTextEquals("KFH Salary")
        composeRule.onNodeWithTag("voucher_to_wallet")
            .performScrollTo()
            .assertTextEquals("TRUST Salary")
        assertTrue(
            composeRule.onAllNodesWithText("Shariful Islam", substring = true).fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    fun pdfAndCsvReport_populateWalletColumnWithSpecificWallets_whilePreservingAccountHolderHeader() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val nowMillis = System.currentTimeMillis()
        val transactions = listOf(
            TransactionEntity(
                id = 3001L,
                title = "Grocery",
                amount = 1200.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.GROCERIES,
                subcategory = "কাঁচাবাজার",
                accountId = 6L, // বিকাশ
                note = "Ref: BK887766 • সাপ্তাহিক বাজার",
                currencyCode = "BDT",
                timestamp = nowMillis
            ),
            TransactionEntity(
                id = 3002L,
                title = "Card Bill",
                amount = 3500.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.SHOPPING,
                subcategory = "পোশাক",
                accountId = 4L, // TRUST Credit Card
                note = "Ref: CC-441",
                currencyCode = "BDT",
                timestamp = nowMillis - 1_000L
            ),
            TransactionEntity(
                id = 3003L,
                title = "Prepaid Topup",
                amount = 800.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.RENT_UTILITIES,
                subcategory = "ইন্টারনেট",
                accountId = 5L, // DBBL Prepaid Card
                note = "",
                currencyCode = "BDT",
                timestamp = nowMillis - 2_000L
            ),
            TransactionEntity(
                id = 3004L,
                title = "Shariful Islam → MD Shariful Islam",
                amount = 25.0,
                type = TransactionType.TRANSFER,
                category = ExpenseCategory.TRANSFER,
                subcategory = "Wallet Transfer",
                accountId = 2L, // KFH Salary
                toAccountId = 3L, // DBBL Savings
                note = TransferNoteCodec.encode("সঞ্চয়", "KWD", "BDT", 395.0, 9875.0),
                currencyCode = "KWD",
                timestamp = nowMillis - 3_000L
            ),
            TransactionEntity(
                id = 3005L,
                title = "Tea & Snacks",
                amount = 200.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.FOOD_DINING,
                subcategory = "নাস্তা",
                accountId = 9L, // নগদ টাকা
                note = "",
                currencyCode = "BDT",
                timestamp = nowMillis - 4_000L
            )
        )

        val state = MainUiState(
            prefs = UserPrefs(userName = profileName, language = AppLanguage.BN, mainCurrencyCode = "BDT"),
            accounts = allUserAccounts,
            transactions = transactions
        )
        val payload = MonthlyReportExporter.buildReportPayload(
            state = state,
            periodType = ReportPeriodType.MONTHLY,
            nowMillis = nowMillis
        )

        // 1. Top report header MUST preserve the user profile name intact
        assertEquals(profileName, payload.userName)
        assertTrue(payload.qrPayload.contains("হিসাবধারী: $profileName"))

        // 2. Payload accountNames map MUST hold specific wallet names, never holder name
        assertEquals("TRUST Salary", payload.accountNames[1L])
        assertEquals("KFH Salary", payload.accountNames[2L])
        assertEquals("DBBL Savings", payload.accountNames[3L])
        assertEquals("TRUST Credit Card", payload.accountNames[4L])
        assertEquals("DBBL Prepaid Card", payload.accountNames[5L])
        assertEquals("বিকাশ", payload.accountNames[6L])
        assertEquals("নগদ", payload.accountNames[7L])
        assertEquals("নগদ দিনার", payload.accountNames[8L])
        assertEquals("নগদ টাকা", payload.accountNames[9L])

        // 3. CSV ledger lines MUST use specific wallet names while keeping Account_Holder in Summary
        val csv = MonthlyReportExporter.generateMonthlyCsv(payload)
        assertTrue(csv.contains("Summary,Account_Holder,\"$profileName\""))
        val ledgerSection = csv.substringAfter("Date,Title,Type,Category,Subcategory,Wallet,To_Wallet,Currency,Amount,Conversion_Details,Note")
        assertTrue(ledgerSection.contains("\"বিকাশ\""))
        assertTrue(ledgerSection.contains("\"TRUST Credit Card\""))
        assertTrue(ledgerSection.contains("\"DBBL Prepaid Card\""))
        assertTrue(ledgerSection.contains("\"KFH Salary\",\"DBBL Savings\""))
        assertTrue(ledgerSection.contains("\"নগদ টাকা\""))
        assertTrue(ledgerSection.contains("Ref: BK887766"))
        assertTrue(ledgerSection.contains("কাঁচাবাজার"))
        assertFalse(
            "Ledger wallet column must never contain account holder name",
            ledgerSection.contains("Shariful", ignoreCase = true)
        )

        // 4. PDF single-source "ওয়ালেট" rule for Transfer, Expense, and Income
        val accountsById = allUserAccounts.associateBy { it.id }
        val transferTrustToBkash = TransactionEntity(
            id = 3006L,
            title = "Shariful Islam → MD Shariful Islam",
            amount = 5_000.0,
            type = TransactionType.TRANSFER,
            category = ExpenseCategory.TRANSFER,
            subcategory = "Wallet Transfer",
            accountId = 1L, // TRUST Salary (source)
            toAccountId = 6L, // বিকাশ (destination)
            note = "মাসিক খরচ",
            currencyCode = "BDT",
            timestamp = nowMillis - 5_000L
        )
        val incomeToTrustSalary = TransactionEntity(
            id = 3007L,
            title = "মাসিক বেতন",
            amount = 65_000.0,
            type = TransactionType.INCOME,
            category = ExpenseCategory.SALARY_INCOME,
            subcategory = "বেতন",
            accountId = 1L, // TRUST Salary (receiving)
            note = "Ref: PAY-12",
            currencyCode = "BDT",
            timestamp = nowMillis - 6_000L
        )

        val transferRow = MonthlyReportExporter.resolvePdfLedgerRowLabels(transferTrustToBkash, accountsById, payload)
        assertEquals("TRUST Salary → বিকাশ", transferRow.displayTitle)
        assertEquals("TRUST Salary", transferRow.walletColumn)
        assertFalse("Transfer wallet column must not contain arrow", transferRow.walletColumn.contains("→"))
        assertEquals(
            "TRUST Salary",
            AccountNameResolver.resolvePrimaryWalletLabel(transferTrustToBkash, accountsById, AppLanguage.BN, profileName)
        )

        val expenseRow = MonthlyReportExporter.resolvePdfLedgerRowLabels(transactions[0], accountsById, payload)
        assertEquals("Grocery", expenseRow.displayTitle)
        assertEquals("বিকাশ", expenseRow.walletColumn)

        val incomeRow = MonthlyReportExporter.resolvePdfLedgerRowLabels(incomeToTrustSalary, accountsById, payload)
        assertEquals("মাসিক বেতন", incomeRow.displayTitle)
        assertEquals("TRUST Salary", incomeRow.walletColumn)

        // 5. PDF section order: "লেনদেন তালিকা" MUST appear BEFORE "খাতভিত্তিক ব্যয় বিশ্লেষণ" (at bottom)
        val pdfFile = java.io.File(context.cacheDir, "test_section_order_bn.pdf")
        val renderedSections = mutableListOf<String>()
        MonthlyReportExporter.generateMonthlyPdfInternal(
            context = context,
            payload = payload,
            outputFile = pdfFile,
            sectionOrderRecorder = renderedSections
        )
        assertTrue(pdfFile.exists() && pdfFile.length() > 500L)
        assertEquals(
            listOf("লেনদেন তালিকা", "খাতভিত্তিক ব্যয় বিশ্লেষণ"),
            renderedSections
        )

        // Fallback PDF lines also place Transactions BEFORE Category Expense Breakdown and use single-source wallet
        val fallbackLines = MonthlyReportExporter.buildFallbackPdfLines(payload)
        val txHeadingIndex = fallbackLines.indexOfFirst { it.startsWith("Transactions:") }
        val catHeadingIndex = fallbackLines.indexOfFirst { it.startsWith("Category Expense Breakdown:") }
        assertTrue("Transactions heading must exist in fallback PDF", txHeadingIndex >= 0)
        assertTrue("Category breakdown heading must exist in fallback PDF", catHeadingIndex >= 0)
        assertTrue(
            "Category Expense Breakdown ($catHeadingIndex) must come AFTER Transactions ($txHeadingIndex)",
            catHeadingIndex > txHeadingIndex
        )
        val transferFallbackLine = fallbackLines.first { it.contains("KFH Salary") && it.contains("DBBL Savings") }
        assertTrue(
            "Transfer fallback row must show ONLY source wallet (KFH Salary) in wallet column: $transferFallbackLine",
            transferFallbackLine.contains("| KFH Salary |")
        )
        assertFalse(
            "Transfer fallback row must never leak holder name: $transferFallbackLine",
            transferFallbackLine.contains("Shariful", ignoreCase = true)
        )

        // 6. Standard PDF export helper succeeds
        val pdfExport = MonthlyReportExporter.exportAndBuildShareIntent(
            context = context,
            state = state,
            format = ReportExportFormat.PDF,
            strings = StringsProvider.bangla,
            nowMillis = nowMillis,
            periodType = ReportPeriodType.MONTHLY
        ).getOrThrow()
        assertTrue(pdfExport.file.exists())
        assertTrue(pdfExport.file.length() > 500L)

        // 7. Transaction Voucher QR payload carries unified wallet name
        val walletForVoucher = AccountNameResolver.resolveTransactionWalletDisplay(
            tx = transactions.first(),
            accountsById = accountsById,
            language = AppLanguage.BN,
            profileUserName = profileName
        )
        val voucherQr = MonthlyReportExporter.buildTransactionVoucherQrPayload(
            tx = transactions.first(),
            walletLabel = walletForVoucher,
            language = AppLanguage.BN
        )
        assertTrue(voucherQr.contains("ওয়ালেট: বিকাশ"))
        assertFalse(voucherQr.contains("Shariful", ignoreCase = true))
    }
}
