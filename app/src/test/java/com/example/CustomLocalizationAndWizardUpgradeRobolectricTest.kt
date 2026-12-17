package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.AppCountry
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.CardColorCatalog
import com.example.data.model.ExpenseCategory
import com.example.data.model.LoanCategoryCodec
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.SubcategoryOption
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.CustomLabelLocalizationEngine
import com.example.localization.OnlineLabelTranslation
import com.example.localization.StringsProvider
import com.example.ui.screens.AddAccountWizardSheet
import com.example.ui.screens.BankCardColorDetector
import com.example.ui.theme.AmarHisabTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CustomLocalizationAndWizardUpgradeRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun bilingualDictionaryResolvesManualCategoriesSubcategoriesAndModifiersAcrossLanguages() {
        val rawCat = BuiltInCategoriesCatalog.createCustomCategory(
            type = TransactionType.EXPENSE,
            name = "সরকারি কর্তন"
        )
        assertEquals("সরকারি কর্তন", rawCat.label(AppLanguage.BN))
        assertEquals("Government deductions", rawCat.label(AppLanguage.EN))
        assertEquals("सरकारी कटौती", rawCat.label(AppLanguage.HI))
        assertEquals("استقطاعات حكومية", rawCat.label(AppLanguage.AR))

        val pctCat = BuiltInCategoriesCatalog.createCustomCategory(
            type = TransactionType.EXPENSE,
            name = "১০% সরকারি কর্তন"
        )
        assertEquals("১০% সরকারি কর্তন", pctCat.label(AppLanguage.BN))
        assertEquals("10% Government deductions", pctCat.label(AppLanguage.EN))

        val allowanceSub = CustomLabelLocalizationEngine.enrichSubcategoryLocally(
            SubcategoryOption(key = "sub_hra", en = "House Rent Allowance", bn = "House Rent Allowance"),
            inputLanguage = AppLanguage.EN
        )
        assertEquals("বাড়ি ভাড়া ভাতা", allowanceSub.label(AppLanguage.BN))
        assertEquals("House Rent Allowance", allowanceSub.label(AppLanguage.EN))

        // Safe non-translation fallback: personal/shop name stays untouched without forced nonsense
        val personalCat = BuiltInCategoriesCatalog.createCustomCategory(
            type = TransactionType.EXPENSE,
            name = "রহিম ভাই স্টোর"
        )
        assertEquals("রহিম ভাই স্টোর", personalCat.label(AppLanguage.BN))
        assertEquals("রহিম ভাই স্টোর", personalCat.label(AppLanguage.EN))

        // Historical transaction with raw Bengali subcategory dynamically switches in English
        val tx = TransactionEntity(
            id = 10L,
            title = "Payroll",
            amount = 500.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.OTHER,
            subcategory = "১০% সরকারি কর্তন",
            accountId = 1L,
            note = "",
            currencyCode = "BDT"
        )
        val resolvedEn = LoanCategoryCodec.resolveDisplayCategory(
            tx = tx,
            prefs = UserPrefs(),
            language = AppLanguage.EN
        )
        assertEquals("10% Government deductions", resolvedEn.subcategoryLabel)
    }

    @Test
    fun onlineEnglishPivotTranslationsMergeSafelyAndRoundTripThroughJson() {
        val customCat = ManagedCategoryItem(
            id = "custom_exp_colloquial",
            type = TransactionType.EXPENSE,
            en = "গাড়ির কাগজপত্র নবায়ন",
            bn = "গাড়ির কাগজপত্র নবায়ন",
            accentColor = Color(0xFF0284C7),
            iconKey = "car",
            subcategories = listOf(
                SubcategoryOption(
                    key = "sub_tax_token",
                    en = "ট্যাক্স টোকেন",
                    bn = "ট্যাক্স টোকেন",
                    originalLabel = "ট্যাক্স টোকেন"
                )
            ),
            isBuiltIn = false,
            originalLabel = "গাড়ির কাগজপত্র নবায়ন"
        )

        val merged = CustomLabelLocalizationEngine.mergeOnlineTranslations(
            item = customCat,
            categoryTranslation = OnlineLabelTranslation(
                id = "__cat__",
                hasClearMeaning = true,
                canonicalEnglish = "Vehicle Document Renewal",
                translations = mapOf(
                    "en" to "Vehicle Document Renewal",
                    "bn" to "গাড়ির কাগজপত্র নবায়ন",
                    "hi" to "वाहन दस्तावेज़ नवीनीकरण",
                    "ar" to "تجديد وثائق المركبة"
                )
            ),
            subcategoryTranslations = mapOf(
                "sub_tax_token" to OnlineLabelTranslation(
                    id = "sub:sub_tax_token",
                    hasClearMeaning = true,
                    canonicalEnglish = "Road Tax Token",
                    translations = mapOf(
                        "en" to "Road Tax Token",
                        "bn" to "ট্যাক্স টোকেন"
                    )
                )
            )
        )

        assertEquals("Vehicle Document Renewal", merged.label(AppLanguage.EN))
        assertEquals("গাড়ির কাগজপত্র নবায়ন", merged.label(AppLanguage.BN))
        assertEquals("वाहन दस्तावेज़ नवीनीकरण", merged.label(AppLanguage.HI))
        assertEquals("تجديد وثائق المركبة", merged.label(AppLanguage.AR))
        // Non-cached language falls back cleanly to canonical English pivot
        assertEquals("Vehicle Document Renewal", merged.label(AppLanguage.ES))
        assertEquals("Road Tax Token", merged.subcategories.first().label(AppLanguage.EN))

        // Persist and decode through JSON
        val json = BuiltInCategoriesCatalog.encodeOverridesToJson(listOf(merged))
        val decoded = BuiltInCategoriesCatalog.decodeOverridesFromJson(json).single()
        assertEquals("Vehicle Document Renewal", decoded.label(AppLanguage.EN))
        assertEquals("গাড়ির কাগজপত্র নবায়ন", decoded.label(AppLanguage.BN))
        assertEquals("वाहन दस्तावेज़ नवीनीकरण", decoded.label(AppLanguage.HI))
        assertEquals("Road Tax Token", decoded.subcategories.first().label(AppLanguage.EN))

        // When online detector reports hasClearMeaning = false, saved text stays intact
        val unchanged = CustomLabelLocalizationEngine.mergeOnlineTranslations(
            item = customCat,
            categoryTranslation = OnlineLabelTranslation(id = "__cat__", hasClearMeaning = false),
            subcategoryTranslations = emptyMap()
        )
        assertEquals("গাড়ির কাগজপত্র নবায়ন", unchanged.label(AppLanguage.EN))
    }

    @Test
    fun accountWizardOrdersCashFirstInvestmentLastRemovesSwipeCountryPillsAndAutoDetectsBankColor() {
        var savedAccount: AccountEntity? = null

        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = true) {
                AddAccountWizardSheet(
                    language = AppLanguage.BN,
                    strings = StringsProvider.bangla,
                    onDismiss = {},
                    onSaveAccount = { savedAccount = it },
                    defaultCurrencyCode = "BDT",
                    userCountryCode = "BD"
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Account type order: exact 8 types in canonical reading order (top, left)
        val expectedOrder = listOf(
            AccountType.CASH,
            AccountType.DEBIT_BANK,
            AccountType.CREDIT_CARD,
            AccountType.PREPAID_CARD,
            AccountType.MFS,
            AccountType.DIGITAL_WALLET,
            AccountType.INVESTMENT,
            AccountType.BUSINESS
        )
        val boundsByType = expectedOrder.map { type ->
            type to composeRule.onNodeWithTag("wizard_type_${type.name}").getUnclippedBoundsInRoot()
        }
        for (i in 0 until boundsByType.lastIndex) {
            val (firstType, firstBounds) = boundsByType[i]
            val (secondType, secondBounds) = boundsByType[i + 1]
            val sameRow = kotlin.math.abs((firstBounds.top - secondBounds.top).value) < 8f
            val isOrdered = if (sameRow) {
                firstBounds.left < secondBounds.left
            } else {
                firstBounds.top < secondBounds.top
            }
            assertTrue(
                "Expected $firstType before $secondType (first=$firstBounds, second=$secondBounds)",
                isOrdered
            )
        }

        // 2. Country and Bank arrow cards exist, and horizontal swipe chips + extra currency + name helper caption are removed
        composeRule.onNodeWithTag("wizard_selected_country_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wizard_country_BD").assertDoesNotExist()
        composeRule.onNodeWithTag("wizard_country_KW").assertDoesNotExist()
        composeRule.onNodeWithTag("wizard_bank_selector_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wizard_bank_bd_city").assertDoesNotExist()
        composeRule.onNodeWithTag("wizard_bank_custom").assertDoesNotExist()
        composeRule.onNodeWithTag("wizard_currency_selector").assertDoesNotExist()
        composeRule.onNodeWithTag("wizard_name_auto_hint", useUnmergedTree = true).assertDoesNotExist()

        // Balance field automatically reflects Bangladesh currency (BDT)
        composeRule.onNodeWithTag("wizard_balance_input")
            .performScrollTo()
            .assert(hasText("BDT", substring = true))

        // 3. Bank arrow-tab selector opens searchable bottom sheet, supports custom bank + HSBC auto-color + manual override
        val detectedHsbc = BankCardColorDetector.detectForBankName("HSBC Premier", AppCountry.fromCode("BD"))
        assertNotNull(detectedHsbc)
        composeRule.onNodeWithTag("wizard_bank_selector_card")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_bank_picker_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("wizard_bank_search_input").performTextReplacement("NonExistentBankXYZ")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_bank_custom")
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_custom_bank_input")
            .performScrollTo()
            .performTextReplacement("HSBC Premier")
        composeRule.waitForIdle()
        // Auto-detected badge and raw HEX badge stay hidden in UI while silent brand color detection runs
        composeRule.onNodeWithTag("wizard_card_color_auto_badge").assertDoesNotExist()
        composeRule.onNodeWithTag("wizard_card_color_hex_badge").assertDoesNotExist()
        composeRule.onNodeWithTag("wizard_country_picker_button").assertDoesNotExist()
        composeRule.onNodeWithTag("wizard_bank_picker_button").assertDoesNotExist()

        // User can still override auto-detected color via bottom Card Color sheet
        composeRule.onNodeWithTag("wizard_card_color_selector_card")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_card_color_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("wizard_card_color_2")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_card_color_auto_badge").assertDoesNotExist()

        // Leave account name blank -> silently auto-names in background without helper caption
        composeRule.onNodeWithTag("wizard_save_account_button")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        val saved = requireNotNull(savedAccount)
        assertEquals("HSBC Premier", saved.bankOrProvider)
        assertEquals("BDT", saved.currencyCode)
        assertTrue("Expected silent auto-generated account name", saved.name.contains("HSBC Premier"))
        assertEquals(CardColorCatalog.swatches[2].toArgb().toLong() and 0xFFFFFFFFL, saved.colorArgb)
    }

    @Test
    fun accountWizardBankAndMfsArrowPickersAutoSyncCurrencyAndBrandColor() {
        var savedAccount: AccountEntity? = null

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                AddAccountWizardSheet(
                    language = AppLanguage.EN,
                    strings = StringsProvider.english,
                    onDismiss = {},
                    onSaveAccount = { savedAccount = it },
                    defaultCurrencyCode = "BDT",
                    userCountryCode = "BD"
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Open Bank arrow-tab picker, search cross-country for Kuwait bank (NBK) -> auto-assigns KWD & brand color
        composeRule.onNodeWithTag("wizard_bank_selector_card")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_bank_picker_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("wizard_bank_search_input").performTextReplacement("NBK")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_bank_kw_nbk")
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        // Extra manual currency section and auto/hex badges do not exist; balance input reflects KWD automatically
        composeRule.onNodeWithTag("wizard_currency_selector").assertDoesNotExist()
        composeRule.onNodeWithTag("wizard_card_color_auto_badge").assertDoesNotExist()
        composeRule.onNodeWithTag("wizard_card_color_hex_badge").assertDoesNotExist()
        composeRule.onNodeWithTag("wizard_balance_input")
            .performScrollTo()
            .assert(hasText("KWD", substring = true))

        // 2. Switch to MFS -> arrow-tab selector opens bottom picker sheet (no horizontal MFS chip row or count pill)
        composeRule.onNodeWithTag("wizard_type_MFS")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_mfs_bd_bkash").assertDoesNotExist()
        composeRule.onNodeWithTag("wizard_mfs_picker_button").assertDoesNotExist()
        composeRule.onNodeWithTag("wizard_mfs_selector_card")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_mfs_picker_sheet").assertIsDisplayed()

        // Search across countries directly in bottom sheet (e.g. KNET in Kuwait)
        composeRule.onNodeWithTag("wizard_mfs_search_input").performTextReplacement("KNET")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_mfs_kw_knet")
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wizard_save_account_button")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        val saved = requireNotNull(savedAccount)
        assertEquals(AccountType.MFS, saved.type)
        assertEquals("KNET", saved.bankOrProvider)
        assertEquals("KWD", saved.currencyCode)
    }

    @Test
    fun accountWizardCashShowsCountryCurrencyPickerAndAccountTypesWrapCleanly() {
        var savedAccount: AccountEntity? = null

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                AddAccountWizardSheet(
                    language = AppLanguage.BN,
                    strings = StringsProvider.bangla,
                    onDismiss = {},
                    onSaveAccount = { savedAccount = it },
                    defaultCurrencyCode = "BDT",
                    userCountryCode = "BD"
                )
            }
        }
        composeRule.waitForIdle()

        // Account Type selector uses wrapping FlowRow with all 5 types visible without horizontal scrolling
        composeRule.onNodeWithTag("wizard_account_type_wrap").assertIsDisplayed()
        AccountType.entries.forEach { type ->
            composeRule.onNodeWithTag("wizard_type_${type.name}").assertIsDisplayed()
        }

        // Select Cash -> country/currency arrow card is visible (without extra count pill)
        composeRule.onNodeWithTag("wizard_type_CASH")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_country_picker_button").assertDoesNotExist()
        composeRule.onNodeWithTag("wizard_selected_country_card")
            .performScrollTo()
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        // Search Kuwait in bottom country picker -> currency updates to KWD immediately
        composeRule.onNodeWithTag("app_country_picker_search").performTextReplacement("Kuwait")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_country_option_KW")
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wizard_balance_input")
            .performScrollTo()
            .assert(hasText("KWD", substring = true))

        // Save Cash account with empty custom name -> background default naming & KWD currency preserved
        composeRule.onNodeWithTag("wizard_save_account_button")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        val saved = requireNotNull(savedAccount)
        assertEquals(AccountType.CASH, saved.type)
        assertEquals("KWD", saved.currencyCode)
        assertTrue("Expected KWD in cash default name", saved.name.contains("KWD"))
    }
}
