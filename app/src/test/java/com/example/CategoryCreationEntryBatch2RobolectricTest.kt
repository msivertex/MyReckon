package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.firebase.FirestoreManagedCategoryRecord
import com.example.data.firebase.FirestorePayloadMapper
import com.example.data.local.AccountEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.CategoryEditorCatalog
import com.example.data.model.LoanCategoryCodec
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.SubcategoryOption
import com.example.data.model.TransactionType
import com.example.data.model.TransferNoteCodec
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.CategoriesManagementSubPage
import com.example.ui.screens.CategoryCreationCopy
import com.example.ui.screens.SmartTransactionModal
import com.example.ui.theme.AmarHisabTheme
import kotlinx.coroutines.flow.first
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
class CategoryCreationEntryBatch2RobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val dummyAccounts = listOf(
        AccountEntity(
            id = 1L,
            name = "Dummy Cash Wallet",
            type = AccountType.CASH,
            bankOrProvider = "Cash",
            balance = 25_000.0,
            colorArgb = 0xFF0F766EL,
            currencyCode = "BDT"
        ),
        AccountEntity(
            id = 2L,
            name = "Dummy Bank Account",
            type = AccountType.DEBIT_BANK,
            bankOrProvider = "Dummy Bank",
            balance = 50_000.0,
            colorArgb = 0xFF1D4ED8L,
            currencyCode = "BDT"
        )
    )

    @Test
    fun tappingNewCategoryOffersBothChoicesAcrossIncomeExpenseAndTransferEnAndBn() {
        // Verify EN/BN localization and clean fallback for other languages
        assertEquals("New Category", CategoryCreationCopy.newCategoryButton(AppLanguage.EN))
        assertEquals("New Subcategory", CategoryCreationCopy.newSubcategoryButton(AppLanguage.EN))
        assertEquals("নতুন ক্যাটাগরি", CategoryCreationCopy.newCategoryButton(AppLanguage.BN))
        assertEquals("নতুন সাব-ক্যাটাগরি", CategoryCreationCopy.newSubcategoryButton(AppLanguage.BN))
        assertTrue(CategoryCreationCopy.newCategoryButton(AppLanguage.HI).isNotBlank())
        assertTrue(CategoryCreationCopy.newSubcategoryButton(AppLanguage.AR).isNotBlank())

        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = false) {
                SmartTransactionModal(
                    accounts = dummyAccounts,
                    strings = StringsProvider.get(AppLanguage.EN),
                    language = AppLanguage.EN,
                    initialMode = TransactionType.EXPENSE,
                    enableSubcategories = true,
                    hapticEnabled = false,
                    autoOpenKeypad = false,
                    onAddCustomCategory = {},
                    onDismiss = {},
                    onSaveExpenseOrIncome = { _, _, _, _, _, _, _, _ -> },
                    onExecuteTransfer = { _, _, _, _, _ -> }
                )
            }
        }

        // 1. Expense mode
        composeRule.onNodeWithTag("smart_tx_add_category_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("smart_tx_add_choice_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_tx_choice_new_category").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_tx_choice_new_subcategory").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_tx_choice_cancel").performClick()

        // 2. Income mode
        composeRule.onNodeWithTag("tx_mode_INCOME").performScrollTo().performClick()
        composeRule.onNodeWithTag("smart_tx_add_category_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("smart_tx_add_choice_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_tx_choice_new_category").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_tx_choice_new_subcategory").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_tx_choice_cancel").performClick()

        // 3. Transfer mode
        composeRule.onNodeWithTag("tx_mode_TRANSFER").performScrollTo().performClick()
        composeRule.onNodeWithTag("smart_tx_add_category_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("smart_tx_add_choice_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_tx_choice_new_category").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_tx_choice_new_subcategory").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_tx_choice_cancel").performClick()
    }

    @Test
    fun createNewCategoryFromEntryReusesFullSettingsOptionsPersistsAndAutoSelects() {
        val persisted = mutableListOf<ManagedCategoryItem>()
        var overrides by mutableStateOf<List<ManagedCategoryItem>>(emptyList())

        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = false) {
                SmartTransactionModal(
                    accounts = dummyAccounts,
                    strings = StringsProvider.get(AppLanguage.EN),
                    language = AppLanguage.EN,
                    initialMode = TransactionType.EXPENSE,
                    enableSubcategories = true,
                    hapticEnabled = false,
                    autoOpenKeypad = false,
                    managedCategoryOverrides = overrides,
                    onAddCustomCategory = { item ->
                        persisted.add(item)
                        overrides = overrides.filterNot { it.id == item.id } + item
                    },
                    onDismiss = {},
                    onSaveExpenseOrIncome = { _, _, _, _, _, _, _, _ -> },
                    onExecuteTransfer = { _, _, _, _, _ -> }
                )
            }
        }

        // Open + New Category -> New Category
        composeRule.onNodeWithTag("smart_tx_add_category_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("smart_tx_choice_new_category").performClick()
        composeRule.onNodeWithTag("category_editor_screen").assertIsDisplayed()

        // Transaction type locked to EXPENSE context
        composeRule.onNodeWithTag("editor_type_EXPENSE").assertIsSelected()
        composeRule.onNodeWithTag("editor_type_INCOME").assertIsNotEnabled()
        composeRule.onNodeWithTag("editor_type_TRANSFER").assertIsNotEnabled()

        // Full Settings options present: Name, Active toggle, Color swatches + Custom Color Picker, Icons + Emoji input, Subcategories
        composeRule.onNodeWithTag("editor_name_input").performTextInput("Dummy Pet Care")
        composeRule.onNodeWithTag("editor_active_switch").assertIsDisplayed()

        composeRule.onNodeWithTag("category_editor_form")
            .performScrollToNode(hasTestTag("editor_color_custom_button"))
        composeRule.onNodeWithTag("editor_color_4").performClick()
        composeRule.onNodeWithTag("editor_color_custom_button").assertIsDisplayed()

        val pickedIconKey = CategoryEditorCatalog.iconKeys[4]
        composeRule.onNodeWithTag("category_editor_form")
            .performScrollToNode(hasTestTag("editor_custom_icon_input"))
        composeRule.onNodeWithTag("editor_icon_$pickedIconKey").performClick()
        composeRule.onNodeWithTag("editor_custom_icon_input").assertIsDisplayed()

        composeRule.onNodeWithTag("category_editor_form")
            .performScrollToNode(hasTestTag("editor_add_subcategory_button"))
        composeRule.onNodeWithTag("editor_subcategory_input").performTextInput("Dummy Vet Visit")
        composeRule.onNodeWithTag("editor_add_subcategory_button").performClick()

        // Save category
        composeRule.onNodeWithTag("editor_save_category_button").performClick()
        composeRule.waitForIdle()

        assertEquals(1, persisted.size)
        val created = persisted.single()
        assertEquals(TransactionType.EXPENSE, created.type)
        assertEquals("Dummy Pet Care", created.en)
        assertEquals(pickedIconKey, created.iconKey)
        assertEquals(CategoryEditorCatalog.colorSwatches[4].toArgb(), created.accentColor.toArgb())
        assertTrue(created.isActive)
        assertTrue(created.subcategories.any { it.en.equals("Dummy Vet Visit", ignoreCase = true) })

        // Auto-selected in entry immediately
        composeRule.onNodeWithTag("smart_tx_managed_cat_${created.id}")
            .performScrollTo()
            .assertIsSelected()

        // Persists via DataStore repository without overwriting built-ins or other customs
        val repo = UserPreferencesRepository(ApplicationProvider.getApplicationContext())
        runBlocking {
            val anotherCustom = ManagedCategoryItem(
                id = "custom_existing_dummy",
                type = TransactionType.EXPENSE,
                en = "Dummy Existing Custom",
                bn = "ডামি কাস্টম",
                accentColor = CategoryEditorCatalog.colorSwatches[2],
                iconKey = "star",
                subcategories = emptyList(),
                isBuiltIn = false,
                isActive = true
            )
            repo.upsertManagedCategory(anotherCustom)
            repo.upsertManagedCategory(created)
            val savedPrefs = repo.userPrefs.first()
            assertTrue(savedPrefs.managedCategoryOverrides.any { it.id == anotherCustom.id })
            assertTrue(savedPrefs.managedCategoryOverrides.any { it.id == created.id && it.iconKey == pickedIconKey })
            val merged = BuiltInCategoriesCatalog.mergedFor(
                type = TransactionType.EXPENSE,
                overrides = savedPrefs.managedCategoryOverrides,
                deletedIds = emptySet()
            )
            assertTrue(merged.any { it.id == "exp_food_dining" })
            assertTrue(merged.any { it.id == created.id })
            assertTrue(merged.any { it.id == anotherCustom.id })
        }
    }

    @Test
    fun createNewSubcategoryPreselectsParentAllowsChangingParentAndAutoSelectsBoth() {
        val persisted = mutableListOf<ManagedCategoryItem>()
        var overrides by mutableStateOf<List<ManagedCategoryItem>>(emptyList())

        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = false) {
                SmartTransactionModal(
                    accounts = dummyAccounts,
                    strings = StringsProvider.get(AppLanguage.EN),
                    language = AppLanguage.EN,
                    initialMode = TransactionType.INCOME,
                    enableSubcategories = true,
                    hapticEnabled = false,
                    autoOpenKeypad = false,
                    managedCategoryOverrides = overrides,
                    onAddCustomCategory = { item ->
                        persisted.add(item)
                        overrides = overrides.filterNot { it.id == item.id } + item
                    },
                    onDismiss = {},
                    onSaveExpenseOrIncome = { _, _, _, _, _, _, _, _ -> },
                    onExecuteTransfer = { _, _, _, _, _ -> }
                )
            }
        }

        // Ensure "inc_salary" is selected first
        composeRule.onNodeWithTag("smart_tx_managed_cat_inc_salary").performScrollTo().performClick()
        composeRule.onNodeWithTag("smart_tx_managed_cat_inc_salary").assertIsSelected()

        // Open + New Category -> New Subcategory
        composeRule.onNodeWithTag("smart_tx_add_category_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("smart_tx_choice_new_subcategory").performClick()
        composeRule.onNodeWithTag("subcategory_editor_screen").assertIsDisplayed()

        // Locked to INCOME, preselects currently chosen parent ("inc_salary")
        composeRule.onNodeWithTag("editor_type_INCOME").assertIsSelected()
        composeRule.onNodeWithTag("subcategory_parent_option_inc_salary").assertIsSelected()

        // Change parent within same transaction type to "inc_business"
        composeRule.onNodeWithTag("subcategory_parent_option_inc_business").performClick()
        composeRule.onNodeWithTag("subcategory_parent_option_inc_business").assertIsSelected()
        composeRule.onNodeWithTag("subcategory_parent_option_inc_salary").assertIsNotSelected()

        // Fill full subcategory options (name, colour, icon, active toggle visible)
        composeRule.onNodeWithTag("subcategory_editor_form")
            .performScrollToNode(hasTestTag("editor_active_switch"))
        composeRule.onNodeWithTag("editor_name_input").performTextInput("Dummy Advisory")
        composeRule.onNodeWithTag("editor_active_switch").assertIsDisplayed()

        composeRule.onNodeWithTag("subcategory_editor_form")
            .performScrollToNode(hasTestTag("editor_color_custom_button"))
        composeRule.onNodeWithTag("editor_color_3").performClick()

        composeRule.onNodeWithTag("subcategory_editor_form")
            .performScrollToNode(hasTestTag("editor_custom_icon_input"))
        composeRule.onNodeWithTag("editor_icon_work").performClick()

        // Save subcategory
        composeRule.onNodeWithTag("editor_save_category_button").performClick()
        composeRule.waitForIdle()

        assertEquals(1, persisted.size)
        val updatedParent = persisted.single()
        assertEquals("inc_business", updatedParent.id)
        assertEquals(TransactionType.INCOME, updatedParent.type)
        // Existing built-in subcategories preserved + new subcategory added with full metadata
        assertTrue(updatedParent.subcategories.any { it.en == "Product Sales" })
        val addedSub = updatedParent.subcategories.firstOrNull { it.en == "Dummy Advisory" }
        assertNotNull(addedSub)
        assertEquals("work", addedSub!!.iconKey)
        assertEquals(CategoryEditorCatalog.colorSwatches[3].toArgb().toLong() and 0xFFFFFFFFL, addedSub.colorArgb)
        assertTrue(addedSub.isActive)

        // Entry automatically switched to new parent AND auto-selected new subcategory
        composeRule.onNodeWithTag("smart_tx_managed_cat_inc_business").performScrollTo().assertIsSelected()
        composeRule.onNodeWithTag("tx_subcat_${addedSub.key}").performScrollTo().assertIsSelected()
        composeRule.onNodeWithTag("tx_subcategory_input").performScrollTo().assertTextContains("Dummy Advisory")
    }

    @Test
    fun transferEntrySupportsAddingCategoryAndSubcategoryAndEncodesCleanly() {
        val persisted = mutableListOf<ManagedCategoryItem>()
        var overrides by mutableStateOf<List<ManagedCategoryItem>>(emptyList())

        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = false) {
                SmartTransactionModal(
                    accounts = dummyAccounts,
                    strings = StringsProvider.get(AppLanguage.EN),
                    language = AppLanguage.EN,
                    initialMode = TransactionType.TRANSFER,
                    enableSubcategories = true,
                    hapticEnabled = false,
                    autoOpenKeypad = false,
                    managedCategoryOverrides = overrides,
                    onAddCustomCategory = { item ->
                        persisted.add(item)
                        overrides = overrides.filterNot { it.id == item.id } + item
                    },
                    onDismiss = {},
                    onSaveExpenseOrIncome = { _, _, _, _, _, _, _, _ -> },
                    onExecuteTransfer = { _, _, _, _, _ -> }
                )
            }
        }

        // Add Transfer Subcategory under preselected first Transfer category
        composeRule.onNodeWithTag("smart_tx_add_category_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("smart_tx_choice_new_subcategory").performClick()
        composeRule.onNodeWithTag("editor_type_TRANSFER").assertIsSelected()
        composeRule.onNodeWithTag("subcategory_editor_form")
            .performScrollToNode(hasTestTag("editor_name_input"))
        composeRule.onNodeWithTag("editor_name_input").performTextInput("Dummy Wire Hop")
        composeRule.onNodeWithTag("editor_save_category_button").performClick()
        composeRule.waitForIdle()

        val subParent = persisted.last()
        assertEquals(TransactionType.TRANSFER, subParent.type)
        val newTransferSub = subParent.subcategories.firstOrNull { it.en == "Dummy Wire Hop" }
        assertNotNull(newTransferSub)
        composeRule.onNodeWithTag("tx_subcat_${newTransferSub!!.key}").performScrollTo().assertIsSelected()

        // Add Transfer Category
        composeRule.onNodeWithTag("smart_tx_add_category_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("smart_tx_choice_new_category").performClick()
        composeRule.onNodeWithTag("editor_type_TRANSFER").assertIsSelected()
        composeRule.onNodeWithTag("editor_name_input").performTextInput("Dummy Vault Move")
        composeRule.onNodeWithTag("editor_save_category_button").performClick()
        composeRule.waitForIdle()

        val newTransferCat = persisted.last()
        assertEquals(TransactionType.TRANSFER, newTransferCat.type)
        assertEquals("Dummy Vault Move", newTransferCat.en)
        composeRule.onNodeWithTag("smart_tx_managed_cat_${newTransferCat.id}").performScrollTo().assertIsSelected()

        // Verify TransferNoteCodec preserves category/sub tags internally while stripping them from user note
        val tagged = LoanCategoryCodec.encodeCategoryAndSubcategoryTags(
            userNote = "Dummy transfer memo",
            categoryId = newTransferCat.id,
            subcategoryId = newTransferSub.key
        )
        val encodedCross = TransferNoteCodec.encode(
            userNote = tagged,
            sourceCurrencyCode = "USD",
            destCurrencyCode = "BDT",
            exchangeRate = 120.0,
            receivedAmount = 12000.0
        )
        assertEquals(newTransferCat.id, LoanCategoryCodec.parseAnyCategoryId(encodedCross))
        assertEquals(newTransferSub.key, LoanCategoryCodec.parseSubcategoryId(encodedCross))
        assertEquals("Dummy transfer memo", TransferNoteCodec.stripEncodedSegment(encodedCross))
    }

    @Test
    fun duplicateNameWarningCaseInsensitiveAndEmptyNameValidationBlockSave() {
        val persisted = mutableListOf<ManagedCategoryItem>()

        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = false) {
                SmartTransactionModal(
                    accounts = dummyAccounts,
                    strings = StringsProvider.get(AppLanguage.EN),
                    language = AppLanguage.EN,
                    initialMode = TransactionType.EXPENSE,
                    enableSubcategories = true,
                    hapticEnabled = false,
                    autoOpenKeypad = false,
                    onAddCustomCategory = { persisted.add(it) },
                    onDismiss = {},
                    onSaveExpenseOrIncome = { _, _, _, _, _, _, _, _ -> },
                    onExecuteTransfer = { _, _, _, _, _ -> }
                )
            }
        }

        // 1. Category validation: empty name & case-insensitive duplicate name
        composeRule.onNodeWithTag("smart_tx_add_category_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("smart_tx_choice_new_category").performClick()

        // Empty save blocked
        composeRule.onNodeWithTag("editor_save_category_button").performClick()
        composeRule.onNodeWithTag("editor_name_required_error").assertIsDisplayed()
        assertTrue(persisted.isEmpty())

        // Case-insensitive duplicate ("food & dining" vs "Food & Dining") blocked
        composeRule.onNodeWithTag("editor_name_input").performTextInput("FOOD & DINING")
        composeRule.onNodeWithTag("editor_duplicate_name_error").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_save_category_button").performClick()
        assertTrue(persisted.isEmpty())
        composeRule.onNodeWithTag("editor_cancel_button").performClick()

        // 2. Subcategory validation: empty name & case-insensitive duplicate under selected parent
        composeRule.onNodeWithTag("smart_tx_managed_cat_exp_food_dining").performScrollTo().performClick()
        composeRule.onNodeWithTag("smart_tx_add_category_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("smart_tx_choice_new_subcategory").performClick()

        // Empty save blocked
        composeRule.onNodeWithTag("editor_save_category_button").performClick()
        composeRule.onNodeWithTag("subcategory_editor_form")
            .performScrollToNode(hasTestTag("editor_active_switch"))
        composeRule.onNodeWithTag("editor_name_required_error").assertIsDisplayed()
        assertTrue(persisted.isEmpty())

        // Duplicate existing subcategory under Food & Dining ("groceries" -> "Groceries") blocked
        val existingSubName = BuiltInCategoriesCatalog.defaultsFor(TransactionType.EXPENSE)
            .first { it.id == "exp_food_dining" }
            .subcategories.first().en
        composeRule.onNodeWithTag("editor_name_input").performTextInput(existingSubName.lowercase())
        composeRule.onNodeWithTag("subcategory_editor_form")
            .performScrollToNode(hasTestTag("editor_active_switch"))
        composeRule.onNodeWithTag("editor_duplicate_name_error").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_save_category_button").performClick()
        assertTrue(persisted.isEmpty())

        // Switching parent to a different category without that subcategory clears duplicate error
        composeRule.onNodeWithTag("subcategory_editor_form")
            .performScrollToNode(hasTestTag("subcategory_parent_option_exp_education"))
        composeRule.onNodeWithTag("subcategory_parent_option_exp_education").performClick()
        composeRule.onNodeWithTag("editor_duplicate_name_error").assertDoesNotExist()
        composeRule.onNodeWithTag("editor_cancel_button").performClick()
        assertTrue(persisted.isEmpty())
    }

    @Test
    fun cancelWithoutSavingReturnsToEntryWithPreviousSelectionIntact() {
        val persisted = mutableListOf<ManagedCategoryItem>()

        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = false) {
                SmartTransactionModal(
                    accounts = dummyAccounts,
                    strings = StringsProvider.get(AppLanguage.EN),
                    language = AppLanguage.EN,
                    initialMode = TransactionType.EXPENSE,
                    enableSubcategories = true,
                    hapticEnabled = false,
                    autoOpenKeypad = false,
                    onAddCustomCategory = { persisted.add(it) },
                    onDismiss = {},
                    onSaveExpenseOrIncome = { _, _, _, _, _, _, _, _ -> },
                    onExecuteTransfer = { _, _, _, _, _ -> }
                )
            }
        }

        // Pick a specific prior category & subcategory
        val transportCat = BuiltInCategoriesCatalog.defaultsFor(TransactionType.EXPENSE)
            .first { it.id == "exp_transport" }
        val secondSub = transportCat.subcategories[1]
        composeRule.onNodeWithTag("smart_tx_managed_cat_exp_transport").performScrollTo().performClick()
        composeRule.onNodeWithTag("tx_subcat_${secondSub.key}").performScrollTo().performClick()
        composeRule.onNodeWithTag("tx_subcat_${secondSub.key}").assertIsSelected()

        // Open New Category, type text, then Cancel
        composeRule.onNodeWithTag("smart_tx_add_category_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("smart_tx_choice_new_category").performClick()
        composeRule.onNodeWithTag("editor_name_input").performTextInput("Cancelled Dummy Cat")
        composeRule.onNodeWithTag("editor_cancel_button").performClick()
        composeRule.waitForIdle()

        assertTrue(persisted.isEmpty())
        composeRule.onNodeWithTag("smart_tx_managed_cat_exp_transport").performScrollTo().assertIsSelected()
        composeRule.onNodeWithTag("tx_subcat_${secondSub.key}").performScrollTo().assertIsSelected()

        // Open New Subcategory, switch parent & type text, then Cancel
        composeRule.onNodeWithTag("smart_tx_add_category_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("smart_tx_choice_new_subcategory").performClick()
        composeRule.onNodeWithTag("subcategory_parent_option_exp_shopping").performClick()
        composeRule.onNodeWithTag("subcategory_editor_form")
            .performScrollToNode(hasTestTag("editor_name_input"))
        composeRule.onNodeWithTag("editor_name_input").performTextInput("Cancelled Dummy Sub")
        composeRule.onNodeWithTag("editor_cancel_button").performClick()
        composeRule.waitForIdle()

        assertTrue(persisted.isEmpty())
        composeRule.onNodeWithTag("smart_tx_managed_cat_exp_transport").performScrollTo().assertIsSelected()
        composeRule.onNodeWithTag("tx_subcat_${secondSub.key}").performScrollTo().assertIsSelected()
    }

    @Test
    fun inactiveToggleAndSettingsVisibilityEditDeleteWorkForEntryCreatedItems() {
        var prefs by mutableStateOf(UserPrefs(language = AppLanguage.EN))
        var showSettings by mutableStateOf(false)

        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = false) {
                if (!showSettings) {
                    SmartTransactionModal(
                        accounts = dummyAccounts,
                        strings = StringsProvider.get(AppLanguage.EN),
                        language = AppLanguage.EN,
                        initialMode = TransactionType.EXPENSE,
                        enableSubcategories = true,
                        hapticEnabled = false,
                        autoOpenKeypad = false,
                        managedCategoryOverrides = prefs.managedCategoryOverrides,
                        deletedCategoryIds = prefs.deletedCategoryIds,
                        onAddCustomCategory = { item ->
                            prefs = prefs.copy(
                                managedCategoryOverrides = prefs.managedCategoryOverrides.filterNot { it.id == item.id } + item
                            )
                        },
                        onDismiss = {},
                        onSaveExpenseOrIncome = { _, _, _, _, _, _, _, _ -> },
                        onExecuteTransfer = { _, _, _, _, _ -> }
                    )
                } else {
                    CategoriesManagementSubPage(
                        prefs = prefs,
                        strings = StringsProvider.get(AppLanguage.EN),
                        onReorderCategories = { _, _ -> },
                        onUpsertCategory = { item ->
                            prefs = prefs.copy(
                                managedCategoryOverrides = prefs.managedCategoryOverrides.filterNot { it.id == item.id } + item
                            )
                        },
                        onDeleteCategory = { id, isBuiltIn ->
                            prefs = if (isBuiltIn) {
                                prefs.copy(deletedCategoryIds = prefs.deletedCategoryIds + id)
                            } else {
                                prefs.copy(
                                    managedCategoryOverrides = prefs.managedCategoryOverrides.filterNot { it.id == id }
                                )
                            }
                        },
                        onBack = {}
                    )
                }
            }
        }

        // Create an INACTIVE category from entry
        composeRule.onNodeWithTag("smart_tx_add_category_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("smart_tx_choice_new_category").performClick()
        composeRule.onNodeWithTag("editor_name_input").performTextInput("Dummy Archived Hobby")
        composeRule.onNodeWithTag("editor_active_switch").performClick() // toggle OFF
        composeRule.onNodeWithTag("editor_save_category_button").performClick()
        composeRule.waitForIdle()

        val inactiveCreated = prefs.managedCategoryOverrides.firstOrNull { it.en == "Dummy Archived Hobby" }
        assertNotNull(inactiveCreated)
        assertFalse(inactiveCreated!!.isActive)
        // Inactive category must NOT appear in active entry picker
        composeRule.onNodeWithTag("smart_tx_managed_cat_${inactiveCreated.id}").assertDoesNotExist()

        // Create an INACTIVE subcategory under Food & Dining
        composeRule.onNodeWithTag("smart_tx_managed_cat_exp_food_dining").performScrollTo().performClick()
        composeRule.onNodeWithTag("smart_tx_add_category_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("smart_tx_choice_new_subcategory").performClick()
        composeRule.onNodeWithTag("subcategory_editor_form")
            .performScrollToNode(hasTestTag("editor_active_switch"))
        composeRule.onNodeWithTag("editor_name_input").performTextInput("Dummy Hidden Snack")
        composeRule.onNodeWithTag("editor_active_switch").performClick() // toggle OFF
        composeRule.onNodeWithTag("editor_save_category_button").performClick()
        composeRule.waitForIdle()

        val foodOverride = prefs.managedCategoryOverrides.firstOrNull { it.id == "exp_food_dining" }
        val hiddenSub = foodOverride?.subcategories?.firstOrNull { it.en == "Dummy Hidden Snack" }
        assertNotNull(hiddenSub)
        assertFalse(hiddenSub!!.isActive)
        // Inactive subcategory must NOT appear in active entry subcategory chips
        composeRule.onNodeWithTag("tx_subcat_${hiddenSub.key}").assertDoesNotExist()

        // Switch to Settings Management: verify created category appears, can be edited, and can be deleted
        composeRule.runOnUiThread { showSettings = true }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("categories_list")
            .performScrollToNode(hasTestTag("category_card_${inactiveCreated.id}"))
        composeRule.onNodeWithTag("category_card_${inactiveCreated.id}").assertIsDisplayed().performClick()

        // Edit in Settings: rename + re-enable active
        composeRule.onNodeWithTag("editor_name_input").performTextClearance()
        composeRule.onNodeWithTag("editor_name_input").performTextInput("Dummy Active Hobby")
        composeRule.onNodeWithTag("editor_active_switch").performClick() // toggle ON
        composeRule.onNodeWithTag("editor_save_category_button").performClick()
        composeRule.waitForIdle()

        val edited = prefs.managedCategoryOverrides.first { it.id == inactiveCreated.id }
        assertEquals("Dummy Active Hobby", edited.en)
        assertTrue(edited.isActive)

        // Open again and Delete in Settings
        composeRule.onNodeWithTag("categories_list")
            .performScrollToNode(hasTestTag("category_card_${inactiveCreated.id}"))
        composeRule.onNodeWithTag("category_card_${inactiveCreated.id}").performClick()
        composeRule.onNodeWithTag("category_editor_delete_button").performClick()
        composeRule.onNodeWithTag("confirm_delete_category_button").performClick()
        composeRule.waitForIdle()

        assertNull(prefs.managedCategoryOverrides.firstOrNull { it.id == inactiveCreated.id })
    }

    @Test
    fun subcategoryMetadataRoundTripsThroughJsonBackupAndFirestoreHydrator() {
        val sampleColor = Color(0xFF7C3AED)
        val sampleArgb = sampleColor.toArgb().toLong() and 0xFFFFFFFFL
        val item = ManagedCategoryItem(
            id = "custom_roundtrip_dummy",
            type = TransactionType.EXPENSE,
            en = "Dummy Roundtrip",
            bn = "ডামি রাউন্ডট্রিপ",
            accentColor = sampleColor,
            iconKey = "pets",
            isBuiltIn = false,
            isActive = true,
            subcategories = listOf(
                SubcategoryOption(
                    key = "sub_custom_meta",
                    en = "Dummy Grooming",
                    bn = "ডামি গ্রুমিং",
                    originalLabel = "Dummy Grooming",
                    iconKey = "emoji:🐾",
                    colorArgb = sampleArgb,
                    isActive = false
                ),
                SubcategoryOption(
                    key = "sub_legacy_plain",
                    en = "Legacy Sub",
                    bn = "লিগ্যাসি সাব"
                )
            )
        )

        // 1. JSON Backup / DataStore round-trip
        val json = BuiltInCategoriesCatalog.encodeOverridesToJson(listOf(item))
        val decoded = BuiltInCategoriesCatalog.decodeOverridesFromJson(json)
        assertEquals(1, decoded.size)
        val decodedSub = decoded.single().subcategories.first { it.key == "sub_custom_meta" }
        assertEquals("emoji:🐾", decodedSub.iconKey)
        assertEquals(sampleArgb, decodedSub.colorArgb)
        assertFalse(decodedSub.isActive)
        val decodedLegacy = decoded.single().subcategories.first { it.key == "sub_legacy_plain" }
        assertEquals("", decodedLegacy.iconKey)
        assertNull(decodedLegacy.colorArgb)
        assertTrue(decodedLegacy.isActive)

        // 2. Firestore payload & hydrator round-trip
        val map = FirestorePayloadMapper.managedCategoryCreateMap("dummy_uid", item)
        @Suppress("UNCHECKED_CAST")
        val subMaps = map["subcategories"] as List<Map<String, Any>>
        val record = FirestoreManagedCategoryRecord(
            categoryId = item.id,
            type = item.type.name,
            en = item.en,
            bn = item.bn,
            colorArgb = sampleArgb,
            iconKey = item.iconKey,
            builtIn = item.isBuiltIn,
            active = item.isActive,
            subcategories = subMaps
        )
        val hydrated = FirestorePayloadMapper.toManagedCategoryItem(record)
        assertNotNull(hydrated)
        val hydratedSub = hydrated!!.subcategories.first { it.key == "sub_custom_meta" }
        assertEquals("emoji:🐾", hydratedSub.iconKey)
        assertEquals(sampleArgb, hydratedSub.colorArgb)
        assertFalse(hydratedSub.isActive)
    }
}
