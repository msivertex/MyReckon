package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.ai.ReceiptVoucherMatcher
import com.example.data.ai.UnifiedCategoryDetector
import com.example.data.export.MonthlyReportExporter
import com.example.data.firebase.FirestoreManagedCategoryRecord
import com.example.data.firebase.FirestorePayloadMapper
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.ExpenseCategory
import com.example.data.model.LoanCategoryCodec
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.MultiCurrencyBudgetStreakCalculator
import com.example.data.model.ReceiptTransferFlow
import com.example.data.model.SubcategoryOption
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.SmartTransactionModal
import com.example.ui.screens.computeCategoryUsageCount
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
class CustomCategorySubcategoryParityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val customGovtCategory = ManagedCategoryItem(
        id = "custom_govt_deduction",
        type = TransactionType.EXPENSE,
        en = "Govt Deduction",
        bn = "সরকারি কর্তন",
        accentColor = Color(0xFFB45309),
        iconKey = "emoji:🏛️",
        isBuiltIn = false,
        isActive = true,
        legacyCategory = ExpenseCategory.OTHER,
        subcategories = listOf(
            SubcategoryOption(
                key = "sub_10_pct_govt",
                en = "10% Govt Deduction",
                bn = "১০% সরকারি কর্তন"
            ),
            SubcategoryOption(
                key = "sub_5_pct_tax",
                en = "5% Source Tax",
                bn = "৫% উৎস কর"
            )
        ),
        sortOrder = 0
    )

    private val salaryAccount = AccountEntity(
        id = 1L,
        name = "Salary Bank",
        type = AccountType.DEBIT_BANK,
        bankOrProvider = "City Bank",
        balance = 80_000.0,
        colorArgb = 0xFF0F766EL,
        currencyCode = "BDT"
    )

    @Test
    fun smartTransactionModal_savesCustomCategoryAndSubcategoryIdAndLabel_andRendersInDetails() {
        var savedTitle = ""
        var savedAmount = 0.0
        var savedType = TransactionType.EXPENSE
        var savedCategory = ExpenseCategory.OTHER
        var savedSubcategory = ""
        var savedNote = ""
        var savedTimestamp = 0L

        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = true) {
                SmartTransactionModal(
                    accounts = listOf(salaryAccount),
                    defaultAccountId = salaryAccount.id,
                    enableSubcategories = true,
                    hapticEnabled = false,
                    autoOpenKeypad = false,
                    language = AppLanguage.BN,
                    strings = StringsProvider.bangla,
                    managedCategoryOverrides = listOf(customGovtCategory),
                    onSaveExpenseOrIncome = { title, amount, type, category, subcat, _, note, ts ->
                        savedTitle = title
                        savedAmount = amount
                        savedType = type
                        savedCategory = category
                        savedSubcategory = subcat
                        savedNote = note
                        savedTimestamp = ts
                    },
                    onExecuteTransfer = { _, _, _, _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Enter amount directly
        composeRule.onNodeWithTag("calc_manual_amount_input").performTextInput("500")
        composeRule.waitForIdle()

        // Enter neutral expense title
        composeRule.onNodeWithTag("tx_title_input").performScrollTo().performTextInput("অফিসিয়াল চার্জ")
        composeRule.waitForIdle()

        // Select custom category "সরকারি কর্তন" and its sub-category "১০% সরকারি কর্তন"
        composeRule.onNodeWithTag("smart_tx_managed_cat_custom_govt_deduction").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_subcat_sub_10_pct_govt").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Save transaction
        composeRule.onNodeWithTag("tx_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(500.0, savedAmount, 0.001)
        assertEquals("১০% সরকারি কর্তন", savedSubcategory)
        assertEquals("custom_govt_deduction", LoanCategoryCodec.parseAnyCategoryId(savedNote))
        assertEquals("sub_10_pct_govt", LoanCategoryCodec.parseSubcategoryId(savedNote))
        assertEquals("", LoanCategoryCodec.stripAllMetadataTags(savedNote))

        // Verify resolution in both Bengali and English (including renaming subcategory via stored ID!)
        val tx = TransactionEntity(
            id = 55L,
            title = savedTitle,
            amount = savedAmount,
            type = savedType,
            category = savedCategory,
            subcategory = savedSubcategory,
            accountId = salaryAccount.id,
            note = savedNote,
            timestamp = savedTimestamp,
            currencyCode = "BDT"
        )
        val prefs = UserPrefs(
            language = AppLanguage.BN,
            managedCategoryOverrides = listOf(customGovtCategory)
        )
        val resolvedBn = LoanCategoryCodec.resolveDisplayCategory(tx, prefs, AppLanguage.BN)
        assertEquals("custom_govt_deduction", resolvedBn.categoryId)
        assertEquals("sub_10_pct_govt", resolvedBn.subcategoryId)
        assertEquals("সরকারি কর্তন", resolvedBn.categoryLabel)
        assertEquals("১০% সরকারি কর্তন", resolvedBn.subcategoryLabel)
        assertEquals("সরকারি কর্তন • ১০% সরকারি কর্তন", resolvedBn.combinedLabel)

        val resolvedEn = LoanCategoryCodec.resolveDisplayCategory(tx, prefs, AppLanguage.EN)
        assertEquals("Govt Deduction • 10% Govt Deduction", resolvedEn.combinedLabel)

        // Verify renaming the subcategory resolves dynamically via persisted [subcat_id:...]
        val renamedCategory = customGovtCategory.copy(
            subcategories = listOf(
                SubcategoryOption(
                    key = "sub_10_pct_govt",
                    en = "10% Statutory Levy",
                    bn = "১০% বাধ্যতামূলক কর্তন"
                )
            )
        )
        val renamedPrefs = prefs.copy(managedCategoryOverrides = listOf(renamedCategory))
        val resolvedAfterRename = LoanCategoryCodec.resolveDisplayCategory(tx, renamedPrefs, AppLanguage.BN)
        assertEquals("সরকারি কর্তন • ১০% বাধ্যতামূলক কর্তন", resolvedAfterRename.combinedLabel)
    }

    @Test
    fun activityTransactionDetails_rendersCustomCategoryAndSubcategoryIdenticallyToBuiltIn() {
        val encodedNote = LoanCategoryCodec.encodeCategoryAndSubcategoryTags(
            userNote = "Ref: GOV-2026-10",
            categoryId = customGovtCategory.id,
            subcategoryId = "sub_10_pct_govt"
        )
        val customTx = TransactionEntity(
            id = 202L,
            title = "মাসিক কর্তন",
            amount = 2_500.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.OTHER,
            subcategory = "১০% সরকারি কর্তন",
            accountId = salaryAccount.id,
            note = encodedNote,
            timestamp = 1_764_950_000_000L,
            currencyCode = "BDT"
        )
        val prefs = UserPrefs(
            language = AppLanguage.BN,
            managedCategoryOverrides = listOf(customGovtCategory)
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = true) {
                ActivityScreen(
                    state = MainUiState(
                        prefs = prefs,
                        accounts = listOf(salaryAccount),
                        transactions = listOf(customTx)
                    ),
                    strings = StringsProvider.bangla,
                    onOpenReceiptScan = {},
                    onDeleteTransaction = {},
                    onEditTransaction = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("activity_tx_card_202").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("activity_voucher_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("voucher_category_value")
            .assertIsDisplayed()
            .assertTextEquals("সরকারি কর্তন • ১০% সরকারি কর্তন")
    }

    @Test
    fun aiReceiptDetectorAndMatcher_autoMatchesCustomCategoryAndCustomSubcategory() {
        val allCats = BuiltInCategoriesCatalog.orderedMergedFor(
            type = TransactionType.EXPENSE,
            overrides = listOf(customGovtCategory),
            deletedIds = emptySet()
        )
        val detected = UnifiedCategoryDetector.detectCategory(
            text = "10% Govt Ded on Monthly Salary",
            type = TransactionType.EXPENSE,
            managedCategories = allCats,
            language = AppLanguage.BN
        )
        assertTrue(detected.isExactCustomMatch)
        assertEquals("custom_govt_deduction", detected.managedCategory.id)
        assertEquals("sub_10_pct_govt", detected.matchedSubcategory?.key)

        val matchedSubLabelBn = ReceiptVoucherMatcher.matchSubcategory(
            category = customGovtCategory,
            suggestedSubcategory = "10% Govt Ded",
            contextText = "Narration: 10% Govt Ded",
            transferFlow = ReceiptTransferFlow.GENERAL_SLIP,
            language = AppLanguage.BN
        )
        assertEquals("১০% সরকারি কর্তন", matchedSubLabelBn)

        val matchedSubOpt = ReceiptVoucherMatcher.matchSubcategoryOption(
            category = customGovtCategory,
            suggestedSubcategory = "",
            contextText = "10% Govt Ded",
            transferFlow = ReceiptTransferFlow.GENERAL_SLIP
        )
        assertEquals("sub_10_pct_govt", matchedSubOpt?.key)
    }

    @Test
    fun insightsReportsUsageAndFirestore_preserveFullCustomCategoryParity() {
        val now = System.currentTimeMillis()
        val encodedNote = LoanCategoryCodec.encodeCategoryAndSubcategoryTags(
            userNote = "A".repeat(520), // Longer than Firestore 500-char cap
            categoryId = customGovtCategory.id,
            subcategoryId = "sub_10_pct_govt"
        )
        val customTx = TransactionEntity(
            id = 303L,
            title = "10% Govt Ded",
            amount = 1_200.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.OTHER,
            subcategory = "১০% সরকারি কর্তন",
            accountId = salaryAccount.id,
            note = encodedNote,
            timestamp = now,
            currencyCode = "BDT"
        )
        val prefs = UserPrefs(
            language = AppLanguage.BN,
            managedCategoryOverrides = listOf(customGovtCategory)
        )

        // 1. Insights / Home CategorySpend aggregation keeps custom category distinct from "অন্যান্য"
        val breakdown = LoanCategoryCodec.aggregateCategorySpend(
            transactions = listOf(customTx),
            prefs = prefs
        )
        assertEquals(1, breakdown.size)
        assertEquals("custom_govt_deduction", breakdown.first().categoryId)
        assertEquals("সরকারি কর্তন", breakdown.first().label(AppLanguage.BN))
        assertEquals("Govt Deduction", breakdown.first().label(AppLanguage.EN))
        assertEquals("emoji:🏛️", breakdown.first().iconKey)
        assertEquals(customGovtCategory.accentColor, breakdown.first().displayColor)

        // 2. Multi-currency budget topCategories also carries custom category
        val budgetSummaries = MultiCurrencyBudgetStreakCalculator.computeBudgetSummaries(
            activeCurrencyCodes = listOf("BDT"),
            prefs = prefs,
            monthTransactions = listOf(customTx)
        )
        assertEquals("সরকারি কর্তন", budgetSummaries.first().topCategories.first().label(AppLanguage.BN))

        // 3. Monthly Report CSV exports custom category & subcategory cleanly
        val payload = MonthlyReportExporter.buildMonthlyPayload(
            state = MainUiState(
                prefs = prefs,
                accounts = listOf(salaryAccount),
                transactions = listOf(customTx)
            ),
            nowMillis = now
        )
        val csv = MonthlyReportExporter.generateMonthlyCsv(payload)
        assertTrue(csv.contains("সরকারি কর্তন"))
        assertTrue(csv.contains("১০% সরকারি কর্তন"))
        assertFalse(csv.contains("[cat_id:"))
        assertFalse(csv.contains("[subcat_id:"))

        // 4. Category usage count matches custom category accurately and does NOT inflate exp_other
        val otherBuiltIn = BuiltInCategoriesCatalog.defaultsFor(TransactionType.EXPENSE).first { it.id == "exp_other" }
        assertEquals(1, computeCategoryUsageCount(customGovtCategory, listOf(customTx)))
        assertEquals(0, computeCategoryUsageCount(otherBuiltIn, listOf(customTx)))

        // 5. Firestore payload preserves [cat_id:...] and [subcat_id:...] even when user note exceeds 500 chars
        val txMap = FirestorePayloadMapper.transactionCreateMap("uid_test", customTx)
        val cloudNote = txMap["note"] as String
        assertTrue(cloudNote.length <= 500)
        assertEquals("custom_govt_deduction", LoanCategoryCodec.parseAnyCategoryId(cloudNote))
        assertEquals("sub_10_pct_govt", LoanCategoryCodec.parseSubcategoryId(cloudNote))
        assertEquals("১০% সরকারি কর্তন", txMap["subcategory"])

        // 6. Firestore managed category hydration preserves custom emoji icon, color & subcategories
        val catMap = FirestorePayloadMapper.managedCategoryCreateMap("uid_test", customGovtCategory)
        @Suppress("UNCHECKED_CAST")
        val rec = FirestoreManagedCategoryRecord(
            categoryId = catMap["categoryId"] as String,
            type = catMap["type"] as String,
            en = catMap["en"] as String,
            bn = catMap["bn"] as String,
            colorArgb = catMap["colorArgb"] as Long,
            iconKey = catMap["iconKey"] as String,
            builtIn = catMap["builtIn"] as Boolean,
            active = catMap["active"] as Boolean,
            legacyCategory = catMap["legacyCategory"] as? String,
            sortOrder = (catMap["sortOrder"] as Int),
            subcategories = catMap["subcategories"] as List<Map<String, Any>>
        )
        val hydrated = FirestorePayloadMapper.toManagedCategoryItem(rec)
        assertNotNull(hydrated)
        assertEquals("emoji:🏛️", hydrated?.iconKey)
        assertEquals(2, hydrated?.subcategories?.size)
        assertEquals("sub_10_pct_govt", hydrated?.subcategories?.first()?.key)
        assertEquals("১০% সরকারি কর্তন", hydrated?.subcategories?.first()?.bn)
    }
}
