package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.local.AccountEntity
import com.example.data.model.AccountNameResolver
import com.example.data.model.AccountType
import com.example.data.model.BusinessSectorCatalog
import com.example.localization.AppLanguage
import com.example.localization.CustomLabelLocalizationEngine
import com.example.localization.OnlineLabelTranslation
import com.example.localization.StringsProvider
import com.example.ui.components.AccountVisualCard
import com.example.ui.components.InvestmentBusinessVisualCard
import com.example.ui.theme.AmarHisabTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UnifiedCustomLabelLocalizationRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setUp() {
        CustomLabelLocalizationEngine.clearPersistentCacheForTest()
    }

    @After
    fun tearDown() {
        CustomLabelLocalizationEngine.clearPersistentCacheForTest()
    }

    @Test
    fun offlineDictionaryResolvesWalletsSectorsGoalsAndSubtypesAcrossBnEnHiAr() {
        // 1. Auto-generated Cash wallet with currency tag
        val cashAcc = AccountEntity(
            id = 1L,
            name = "নগদ টাকা (BDT)",
            type = AccountType.CASH,
            balance = 5000.0,
            bankOrProvider = "",
            colorArgb = 0xFF059669L,
            currencyCode = "BDT"
        )
        assertEquals("নগদ টাকা (BDT)", AccountNameResolver.resolveAccountName(cashAcc, AppLanguage.BN))
        assertEquals("Cash (BDT)", AccountNameResolver.resolveAccountName(cashAcc, AppLanguage.EN))
        assertEquals("नकद (BDT)", AccountNameResolver.resolveAccountName(cashAcc, AppLanguage.HI))
        assertEquals("نقدي (BDT)", AccountNameResolver.resolveAccountName(cashAcc, AppLanguage.AR))

        // 2. Bank account created in Bengali switches cleanly to English/Hindi/Arabic
        val bankAcc = AccountEntity(
            id = 2L,
            name = "সিটি ব্যাংক স্যালারি অ্যাকাউন্ট",
            type = AccountType.DEBIT_BANK,
            balance = 45000.0,
            bankOrProvider = "সিটি ব্যাংক",
            accountSubtype = "স্যালারি অ্যাকাউন্ট",
            colorArgb = 0xFF1D4ED8L,
            currencyCode = "BDT"
        )
        assertEquals("সিটি ব্যাংক স্যালারি অ্যাকাউন্ট", AccountNameResolver.resolveAccountName(bankAcc, AppLanguage.BN))
        assertEquals("City Bank Salary Account", AccountNameResolver.resolveAccountName(bankAcc, AppLanguage.EN))
        assertEquals("City Bank", AccountNameResolver.resolveBankOrProvider(bankAcc, AppLanguage.EN))
        assertEquals("Salary Account", AccountNameResolver.resolveAccountSubtype(bankAcc, AppLanguage.EN))
        assertEquals("सैलरी अकाउंट", AccountNameResolver.resolveAccountSubtype(bankAcc, AppLanguage.HI))
        assertEquals("حساب الراتب", AccountNameResolver.resolveAccountSubtype(bankAcc, AppLanguage.AR))

        // 3. Built-in & custom investment / business sectors
        assertEquals(
            "E-Commerce / Online Shop",
            BusinessSectorCatalog.resolveSectorLabel("ই-কমার্স / অনলাইন শপ", AppLanguage.EN)
        )
        assertEquals(
            "التجارة الإلكترونية / متجر إلكتروني",
            BusinessSectorCatalog.resolveSectorLabel("E-Commerce / Online Shop", AppLanguage.AR)
        )
        val customSectorAcc = AccountEntity(
            id = 3L,
            name = "পোল্ট্রি খামার",
            type = AccountType.INVESTMENT,
            balance = 120000.0,
            bankOrProvider = "পোল্ট্রি খামার",
            accountSubtype = "পার্টনারশিপ",
            colorArgb = 0xFF10B981L,
            currencyCode = "BDT"
        )
        assertEquals("Poultry Farm", AccountNameResolver.resolveAccountName(customSectorAcc, AppLanguage.EN))
        assertEquals("पोल्ट्री फार्म", AccountNameResolver.resolveBankOrProvider(customSectorAcc, AppLanguage.HI))
        assertEquals("مزرعة دواجن", AccountNameResolver.resolveBankOrProvider(customSectorAcc, AppLanguage.AR))
        assertEquals("Partnership", AccountNameResolver.resolveAccountSubtype(customSectorAcc, AppLanguage.EN))

        // 4. Savings goals & custom currency-tagged wallets
        assertEquals("Hajj & Umrah Fund", CustomLabelLocalizationEngine.resolveRawText("হজ ও ওমরাহ ফান্ড", AppLanguage.EN))
        assertEquals("हज और उमराह फंड", CustomLabelLocalizationEngine.resolveRawText("হজ ও ওমরাহ ফান্ড", AppLanguage.HI))
        assertEquals("صندوق الحج والعمرة", CustomLabelLocalizationEngine.resolveRawText("হজ ও ওমরাহ ফান্ড", AppLanguage.AR))
        assertEquals("Emergency Savings (KWD)", CustomLabelLocalizationEngine.resolveRawText("জরুরি সঞ্চয় (KWD)", AppLanguage.EN))
    }

    @Test
    fun persistentOnlineEnglishPivotCachePersistsAndProtectsNonTranslatableProperNames() {
        val customLabel = "ছাদ বাগান পরিচর্যা"
        val properShopName = "রহিম ভাই স্টোর"

        assertTrue(CustomLabelLocalizationEngine.textNeedsOnlineTranslation(customLabel, AppLanguage.EN))
        assertTrue(CustomLabelLocalizationEngine.textNeedsOnlineTranslation(properShopName, AppLanguage.EN))

        // Protected brand "Money Bag KW" is never sent for translation and never mutated
        assertFalse(CustomLabelLocalizationEngine.textNeedsOnlineTranslation("Money Bag KW", AppLanguage.BN))
        val moneyBagAcc = AccountEntity(
            id = 10L,
            name = "Money Bag KW",
            type = AccountType.CASH,
            balance = 150.0,
            bankOrProvider = "",
            colorArgb = 0xFF059669L,
            currencyCode = "KWD"
        )
        assertEquals("Money Bag KW", AccountNameResolver.resolveAccountName(moneyBagAcc, AppLanguage.BN))
        assertEquals("Money Bag KW", AccountNameResolver.resolveAccountName(moneyBagAcc, AppLanguage.EN))
        assertEquals("Money Bag KW", AccountNameResolver.resolveAccountName(moneyBagAcc, AppLanguage.AR))

        // Simulate background online English-pivot response
        val json = CustomLabelLocalizationEngine.mergePersistentOnlineTranslations(
            results = mapOf(
                "t0" to OnlineLabelTranslation(
                    id = "t0",
                    hasClearMeaning = true,
                    canonicalEnglish = "Roof Garden Maintenance",
                    translations = mapOf(
                        "en" to "Roof Garden Maintenance",
                        "bn" to "ছাদ বাগান পরিচর্যা",
                        "hi" to "छत बागवानी रखरखाव",
                        "ar" to "صيانة حديقة السطح"
                    )
                ),
                "t1" to OnlineLabelTranslation(
                    id = "t1",
                    hasClearMeaning = false
                )
            ),
            seedById = mapOf(
                "t0" to customLabel,
                "t1" to properShopName
            )
        )
        assertNotNull(json)

        // Simulate app restart by clearing memory and hydrating from persisted JSON
        CustomLabelLocalizationEngine.clearPersistentCacheForTest()
        CustomLabelLocalizationEngine.hydratePersistentTranslations(json!!)

        // Custom label resolves dynamically in BN, EN, HI, AR, and English pivot for other locales
        assertEquals("Roof Garden Maintenance", CustomLabelLocalizationEngine.resolveRawText(customLabel, AppLanguage.EN))
        assertEquals("ছাদ বাগান পরিচর্যা", CustomLabelLocalizationEngine.resolveRawText("Roof Garden Maintenance", AppLanguage.BN))
        assertEquals("छत बागवानी रखरखाव", CustomLabelLocalizationEngine.resolveRawText(customLabel, AppLanguage.HI))
        assertEquals("صيانة حديقة السطح", CustomLabelLocalizationEngine.resolveRawText(customLabel, AppLanguage.AR))
        assertEquals("Roof Garden Maintenance", CustomLabelLocalizationEngine.resolveRawText(customLabel, AppLanguage.FR))
        assertFalse(CustomLabelLocalizationEngine.textNeedsOnlineTranslation(customLabel, AppLanguage.EN))

        // Proper shop name marked non-translatable stays untouched and won't be re-queried
        assertFalse(CustomLabelLocalizationEngine.textNeedsOnlineTranslation(properShopName, AppLanguage.EN))
        assertEquals(properShopName, CustomLabelLocalizationEngine.resolveRawText(properShopName, AppLanguage.EN))
        assertEquals(properShopName, CustomLabelLocalizationEngine.resolveRawText(properShopName, AppLanguage.AR))
    }

    @Test
    fun investmentAndAccountCardsUpdateDisplayedLabelsDynamicallyOnLanguageSwitch() {
        var activeLang by mutableStateOf(AppLanguage.BN)

        val businessAcc = AccountEntity(
            id = 21L,
            name = "পোল্ট্রি খামার",
            type = AccountType.INVESTMENT,
            balance = 250000.0,
            bankOrProvider = "পোল্ট্রি খামার",
            accountSubtype = "পার্টনারশিপ",
            colorArgb = 0xFF10B981L,
            currencyCode = "BDT"
        )
        val bankAcc = AccountEntity(
            id = 22L,
            name = "জরুরি সঞ্চয় (BDT)",
            type = AccountType.DEBIT_BANK,
            balance = 60000.0,
            bankOrProvider = "সিটি ব্যাংক",
            accountSubtype = "সেভিংস অ্যাকাউন্ট",
            colorArgb = 0xFF1D4ED8L,
            currencyCode = "BDT"
        )

        composeRule.setContent {
            val strings = StringsProvider.get(activeLang)
            AmarHisabTheme(darkTheme = false) {
                Column {
                    InvestmentBusinessVisualCard(
                        account = businessAcc,
                        language = activeLang,
                        strings = strings,
                        earnedProfit = 15000.0
                    )
                    AccountVisualCard(
                        account = bankAcc,
                        strings = strings,
                        language = activeLang
                    )
                }
            }
        }

        // Initially Bengali
        composeRule.onAllNodesWithText("পোল্ট্রি খামার", substring = true).onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("জরুরি সঞ্চয় (BDT)").assertIsDisplayed()

        // Switch to English -> cards update immediately without touching stored data
        composeRule.runOnIdle { activeLang = AppLanguage.EN }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Poultry Farm", substring = true).onFirst().assertIsDisplayed()
        composeRule.onAllNodesWithText("Partnership", substring = true).onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("Emergency Savings (BDT)").assertIsDisplayed()
        composeRule.onNodeWithText("City Bank • Savings Account").assertIsDisplayed()

        // Switch to Arabic -> cards resolve cleanly in Arabic
        composeRule.runOnIdle { activeLang = AppLanguage.AR }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("مزرعة دواجن", substring = true).onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("مدخرات الطوارئ (BDT)").assertIsDisplayed()
    }

    @Test
    fun sanitizerDeduplicatesRepeatedHindiWordsAndEnglishFirstParserSupportsUrdu() {
        assertEquals(
            "सरकारी कटौती",
            CustomLabelLocalizationEngine.sanitizeTranslatedLabel("सरकारी कटौती कटौती")
        )
        assertEquals(
            "बचत",
            CustomLabelLocalizationEngine.sanitizeTranslatedLabel("बचत बचत")
        )
        assertEquals(
            "घर का किराया",
            CustomLabelLocalizationEngine.sanitizeTranslatedLabel("घर का किराया घर का किराया")
        )
        assertEquals(
            "कटौती",
            CustomLabelLocalizationEngine.sanitizeTranslatedLabel("कटौती (कटौती)")
        )

        val aiService = com.example.data.ai.GeminiAiService()
        val sampleJson = """
            {
              "items": [
                {
                  "id": "sub_1",
                  "hasClearMeaning": true,
                  "en": "Office Lunch",
                  "bn": "অফিস লাঞ্চ",
                  "hi": "ऑफिस लंच लंच",
                  "ar": "غداء المكتب",
                  "ur": "دفتر کا دوپہر کا کھانا"
                }
              ]
            }
        """.trimIndent()
        val parsed = aiService.parseLabelTranslationJson(sampleJson)
        val tr = requireNotNull(parsed["sub_1"])
        assertEquals("Office Lunch", tr.canonicalEnglish)
        assertEquals("ऑफिस लंच", tr.translations["hi"])
        assertEquals("غداء المكتب", tr.translations["ar"])
        assertEquals("دفتر کا دوپہر کا کھانا", tr.translations["ur"])

        // Built-in subcategory resolves cleanly across BN, EN, HI, AR, UR without duplication
        val mealSub = com.example.data.model.BuiltInCategoriesCatalog.all
            .first { it.id == "exp_food_dining" }
            .subcategories
            .first { it.key == "Snacks" }
        assertEquals("নাস্তা ও খাবার", mealSub.label(AppLanguage.BN))
        assertEquals("Meals & Snacks", mealSub.label(AppLanguage.EN))
        assertEquals("भोजन और नाश्ता", mealSub.label(AppLanguage.HI))
        assertEquals("وجبات وخفائف", mealSub.label(AppLanguage.AR))
        assertEquals("کھانا اور ناشتہ", mealSub.label(AppLanguage.UR))
    }

    @Test
    fun smartTransactionSubcategoryChipsWrapAndInputBoxUpdatesOnLanguageSwitch() {
        var activeLang by mutableStateOf(AppLanguage.BN)
        val cashAcc = AccountEntity(
            id = 1L,
            name = "নগদ টাকা (BDT)",
            type = AccountType.CASH,
            balance = 5000.0,
            bankOrProvider = "Physical Cash",
            colorArgb = 0xFF0F766E,
            currencyCode = "BDT"
        )
        val customCat = com.example.data.model.ManagedCategoryItem(
            id = "custom_deductions",
            type = com.example.data.model.TransactionType.EXPENSE,
            en = "সরকারি কর্তন",
            bn = "সরকারি কর্তন",
            originalLabel = "সরকারি কর্তন",
            accentColor = androidx.compose.ui.graphics.Color(0xFF0EA5E9),
            iconKey = "bills",
            isBuiltIn = false,
            subcategories = listOf(
                com.example.data.model.SubcategoryOption(
                    key = "sub_tax",
                    en = "আয়কর",
                    bn = "আয়কর",
                    originalLabel = "আয়কর"
                ),
                com.example.data.model.SubcategoryOption(
                    key = "sub_pf",
                    en = "প্রভিডেন্ট ফান্ড",
                    bn = "প্রভিডেন্ট ফান্ড",
                    originalLabel = "প্রভিডেন্ট ফান্ড"
                ),
                com.example.data.model.SubcategoryOption(
                    key = "sub_allowance",
                    en = "চিকিৎসা ভাতা",
                    bn = "চিকিৎসা ভাতা",
                    originalLabel = "চিকিৎসা ভাতা"
                )
            )
        )

        composeRule.setContent {
            val strings = StringsProvider.get(activeLang)
            AmarHisabTheme(darkTheme = false) {
                com.example.ui.screens.SmartTransactionModal(
                    accounts = listOf(cashAcc),
                    initialMode = com.example.data.model.TransactionType.EXPENSE,
                    defaultAccountId = cashAcc.id,
                    autoOpenKeypad = false,
                    enableSubcategories = true,
                    hapticEnabled = false,
                    language = activeLang,
                    strings = strings,
                    onDismiss = {},
                    onSaveExpenseOrIncome = { _, _, _, _, _, _, _, _ -> },
                    onExecuteTransfer = { _, _, _, _, _ -> },
                    managedCategoryOverrides = listOf(customCat)
                )
            }
        }
        composeRule.waitForIdle()

        // Select custom category
        composeRule.onNodeWithTag("smart_tx_managed_cat_custom_deductions")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        // Subcategory FlowRow wrap container displays all subcategories cleanly
        composeRule.onNodeWithTag("tx_subcategory_chips_wrap").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("tx_subcat_sub_tax").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_subcat_sub_pf").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_subcat_sub_allowance").assertIsDisplayed()

        // Select "প্রভিডেন্ট ফান্ড" -> input box displays Bengali label
        composeRule.onNodeWithTag("tx_subcat_sub_pf").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_subcategory_input")
            .performScrollTo()
            .assert(androidx.compose.ui.test.hasText("প্রভিডেন্ট ফান্ড"))

        // Switch to English -> both chip and selected subcategory input box switch to "Provident Fund"
        composeRule.runOnIdle { activeLang = AppLanguage.EN }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_subcategory_input")
            .performScrollTo()
            .assert(androidx.compose.ui.test.hasText("Provident Fund"))

        // Switch to Hindi -> both chip and selected subcategory input box switch cleanly to "भविष्य निधि"
        composeRule.runOnIdle { activeLang = AppLanguage.HI }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_subcategory_input")
            .performScrollTo()
            .assert(androidx.compose.ui.test.hasText("भविष्य निधि"))
    }
}
