package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.data.local.AccountEntity
import com.example.data.local.LoanEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.AppColourTheme
import com.example.data.model.AppThemeMode
import com.example.data.model.CardColorCatalog
import com.example.data.model.CategoryEditorCatalog
import com.example.data.model.LoanType
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.CategoryEditorScreen
import com.example.ui.screens.PlanScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ThemeCustomizationScreen
import com.example.ui.theme.AmarHisabTheme
import com.example.ui.theme.ThemeContrastEngine
import com.example.ui.viewmodel.MainUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xhdpi")
class SettingsCategoryThemeAndPlanUpgradeRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun walletCurrencyDataSection_removesDefaultWalletChipsAndKeepsThreeCoreOptions() {
        val accounts = listOf(
            AccountEntity(
                id = 1L,
                name = "TBL Salary",
                type = AccountType.DEBIT_BANK,
                bankOrProvider = "Trust Bank",
                balance = 45000.0,
                colorArgb = 0xFF0284C7L,
                currencyCode = "BDT"
            ),
            AccountEntity(
                id = 2L,
                name = "bKash Personal",
                type = AccountType.MFS,
                bankOrProvider = "bKash",
                balance = 3200.0,
                colorArgb = 0xFFE2136EL,
                currencyCode = "BDT"
            )
        )
        val prefs = UserPrefs(language = AppLanguage.BN, defaultAccountId = 1L)

        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, colourTheme = AppColourTheme.SKY_CYAN, isBangla = true) {
                SettingsScreen(
                    prefs = prefs,
                    accounts = accounts,
                    backupStatus = null,
                    strings = StringsProvider.bangla,
                    onBack = {},
                    onEditProfileBudget = {},
                    onLinkGoogleProfile = {},
                    onUnlinkGoogleAccount = {},
                    onOpenAccounts = {},
                    onSetLanguage = {},
                    onSetDarkTheme = {},
                    onSetEnableSubcategories = {},
                    onSetAutoOpenKeypad = {},
                    onSetDefaultAccount = {},
                    onSetStartOfWeek = {},
                    onSetHapticFeedback = {},
                    onSetNotifications = { _, _, _ -> },
                    onUpdateDashboardLayout = { _, _, _ -> },
                    onSetAppLock = { _, _ -> },
                    onSetBiometricUnlock = {},
                    onLockNow = {},
                    onExportJson = {},
                    onExportCsv = {},
                    onRestoreJson = {},
                    onClearBackupStatus = {}
                )
            }
        }

        // Open "ওয়ালেট, মুদ্রা ও ডাটা" section
        composeRule.onNodeWithTag("settings_wallet_currency_data_tile").performClick()
        composeRule.onNodeWithTag("settings_section_page_wallet_data").assertIsDisplayed()

        // "ডিফল্ট ওয়ালেট" chips section must be completely removed
        assertTrue(
            composeRule.onAllNodesWithText(StringsProvider.bangla.defaultWalletLabel).fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            composeRule.onAllNodesWithText("TBL Salary", substring = true).fetchSemanticsNodes().isEmpty()
        )

        // All 3 core tiles remain cleanly visible
        composeRule.onNodeWithTag("settings_categories_tile").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_manage_accounts_tile").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_backup_restore_tile").assertIsDisplayed()
    }

    @Test
    fun categoryEditorScreen_hasCleanTenColorPaletteDirectKeyboardEmojiInputAndCustomPicker() {
        // Verify clean, non-repetitive 10-color universal palette & expanded 30 colorful non-duplicate everyday icons
        assertEquals(10, CategoryEditorCatalog.colorSwatches.size)
        assertEquals(10, CategoryEditorCatalog.colorSwatches.map { it.toArgb() }.toSet().size)
        assertEquals(30, CategoryEditorCatalog.iconKeys.size)
        assertEquals(30, CategoryEditorCatalog.iconKeys.toSet().size)
        assertEquals(
            30,
            CategoryEditorCatalog.iconKeys.map { com.example.ui.screens.resolveManagedCategoryIcon(it) }.toSet().size
        )

        // Verify single-emoji extraction, duplicate prevention ("💸 💸" -> "💸"), replacement, and single-backspace clear
        assertEquals("🏛️", CategoryEditorCatalog.extractSingleEmojiOrSymbol("🏛️"))
        assertEquals("👨‍👩‍👧‍👦", CategoryEditorCatalog.extractSingleEmojiOrSymbol("👨‍👩‍👧‍👦"))
        assertEquals("💸", CategoryEditorCatalog.normalizeSingleEmojiInput("💸", ""))
        assertEquals("💸", CategoryEditorCatalog.normalizeSingleEmojiInput("💸 💸", ""))
        assertEquals("💸", CategoryEditorCatalog.normalizeSingleEmojiInput("💸💸", "💸"))
        assertEquals("🚕", CategoryEditorCatalog.normalizeSingleEmojiInput("💸🚕", "💸"))
        assertEquals("", CategoryEditorCatalog.normalizeSingleEmojiInput("🏛", "🏛️"))
        assertEquals("", CategoryEditorCatalog.normalizeSingleEmojiInput("👨‍👩‍👧", "👨‍👩‍👧‍👦"))

        var savedItem: ManagedCategoryItem? = null
        composeRule.setContent {
            AmarHisabTheme(darkTheme = false, isBangla = true) {
                CategoryEditorScreen(
                    initialItem = null,
                    defaultType = TransactionType.EXPENSE,
                    language = AppLanguage.BN,
                    strings = StringsProvider.bangla,
                    onSave = { savedItem = it },
                    onBack = {}
                )
            }
        }

        // Top preview card ("যেমন: খাবার ও ডাইনিং") must be removed — only the TextField placeholder remains (count == 1)
        assertEquals(
            1,
            composeRule.onAllNodesWithText(StringsProvider.bangla.categoriesManagement.categoryNamePlaceholder)
                .fetchSemanticsNodes().size
        )

        // Removed helper text and separate custom emoji preset grid must NOT appear
        assertTrue(
            composeRule.onAllNodesWithText("অ্যাকাউন্ট কার্ডের রঙসহ আরও অপশন", substring = true)
                .fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            composeRule.onAllNodesWithText("কাস্টম আইকন / ইমোজি", substring = true)
                .fetchSemanticsNodes().isEmpty()
        )

        // Fill category name -> placeholder disappears completely (proving no top preview card exists)
        composeRule.onNodeWithTag("editor_name_input").performTextInput("সরকারি কর্তন")
        assertTrue(
            composeRule.onAllNodesWithText(StringsProvider.bangla.categoriesManagement.categoryNamePlaceholder)
                .fetchSemanticsNodes().isEmpty()
        )

        // Open sleek custom color/theme picker with live auto-contrast & apply custom HEX
        composeRule.onNodeWithTag("category_editor_form")
            .performScrollToNode(hasTestTag("editor_color_custom_button"))
        composeRule.onNodeWithTag("editor_color_custom_button").performClick()
        composeRule.onNodeWithTag("editor_custom_color_picker_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("custom_accent_contrast_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("custom_accent_hex_input").performTextClearance()
        composeRule.onNodeWithTag("custom_accent_hex_input").performTextInput("#1A56DB")
        composeRule.onNodeWithTag("custom_accent_apply_button").performClick()

        // Verify newly added colorful everyday icons exist in the grid
        composeRule.onNodeWithTag("category_editor_form")
            .performScrollToNode(hasTestTag("editor_icon_coffee"))
        composeRule.onNodeWithTag("editor_icon_coffee").assertIsDisplayed()
        composeRule.onNodeWithTag("category_editor_form")
            .performScrollToNode(hasTestTag("editor_icon_volunteer_activism"))
        composeRule.onNodeWithTag("editor_icon_volunteer_activism").assertIsDisplayed()

        // Enter an emoji, verify only ONE appears (no duplicate "💸 💸"), apply with "ব্যবহার", then clear freely without picking a preset
        composeRule.onNodeWithTag("category_editor_form")
            .performScrollToNode(hasTestTag("editor_custom_icon_input"))
        composeRule.onNodeWithTag("editor_custom_icon_input").performTextInput("💸")
        composeRule.onNodeWithTag("editor_custom_icon_apply").performClick()
        composeRule.onNodeWithTag("editor_active_custom_emoji_badge").assertIsDisplayed()

        // Clear entered emoji freely via clear button without selecting any preset icon first
        composeRule.onNodeWithTag("editor_custom_icon_clear").performClick()
        assertTrue(
            composeRule.onAllNodesWithText("💸").fetchSemanticsNodes().isEmpty()
        )

        // Enter replacement multi-codepoint emoji & apply via "ব্যবহার"
        composeRule.onNodeWithTag("editor_custom_icon_input").performTextInput("🏛️")
        composeRule.onNodeWithTag("editor_custom_icon_apply").performClick()
        composeRule.onNodeWithTag("editor_active_custom_emoji_badge").assertIsDisplayed()

        // Save category
        composeRule.onNodeWithTag("editor_save_category_button").performClick()

        val result = savedItem
        assertNotNull(result)
        assertEquals("সরকারি কর্তন", result!!.bn)
        assertEquals(0xFF1A56DB.toInt(), result.accentColor.toArgb())
        assertTrue(CategoryEditorCatalog.isCustomEmojiKey(result.iconKey))
        assertEquals("🏛️", CategoryEditorCatalog.extractCustomEmoji(result.iconKey))
    }

    @Test
    fun themeContrastEngine_enforcesWcagReadabilityForExtremeCustomColorsInLightAndDarkModes() {
        val extremeSeeds = listOf(
            Color(0xFFFACC15), // Bright Yellow (risky in Light mode)
            Color(0xFF0F172A), // Deep Midnight (risky in Dark mode)
            Color(0xFF38BDF8), // Light Cyan
            Color(0xFF006A4E), // Bangla Green
            Color(0xFFE11D48)  // Crimson Coral
        )
        val lightSurface = Color(0xFFFFFFFF)
        val darkSurface = Color(0xFF131A26)

        extremeSeeds.forEach { seed ->
            val derived = ThemeContrastEngine.derivePaletteFromSeed(seed)
            val lightRatio = ThemeContrastEngine.contrastRatio(derived.lightPrimary, lightSurface)
            val darkRatio = ThemeContrastEngine.contrastRatio(derived.darkPrimary, darkSurface)
            val onLightPrimary = ThemeContrastEngine.bestOnColor(derived.lightPrimary)
            val onDarkPrimary = ThemeContrastEngine.bestOnColor(derived.darkPrimary)

            assertTrue(
                "Light primary contrast too low ($lightRatio) for seed ${seed.toArgb()}",
                lightRatio >= 4.5
            )
            assertTrue(
                "Dark primary contrast too low ($darkRatio) for seed ${seed.toArgb()}",
                darkRatio >= 4.5
            )
            assertTrue(
                ThemeContrastEngine.contrastRatio(onLightPrimary, derived.lightPrimary) >= 4.5
            )
            assertTrue(
                ThemeContrastEngine.contrastRatio(onDarkPrimary, derived.darkPrimary) >= 4.5
            )
        }
    }

    @Test
    fun themeCustomizationScreen_supportsInternationalThemesAndManualCustomColor() {
        var chosenTheme: AppColourTheme? = null
        var chosenCustomArgb: Long? = null

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, colourTheme = AppColourTheme.NORDIC_TEAL, isBangla = true) {
                ThemeCustomizationScreen(
                    prefs = UserPrefs(
                        language = AppLanguage.BN,
                        themeMode = AppThemeMode.DARK,
                        colourTheme = AppColourTheme.NORDIC_TEAL
                    ),
                    strings = StringsProvider.bangla,
                    onBack = {},
                    onSelectThemeMode = {},
                    onSelectColourTheme = { chosenTheme = it },
                    onSelectCustomThemeColor = { chosenCustomArgb = it }
                )
            }
        }

        // Scroll to Custom Theme card & select synced CardColorCatalog swatch
        composeRule.onNodeWithTag("theme_customization_list")
            .performScrollToNode(hasTestTag("colour_theme_CUSTOM"))
        composeRule.onNodeWithTag("custom_theme_card_swatch_0").performClick()
        assertNotNull(chosenCustomArgb)

        // Scroll to modern international theme (Tokyo Sakura) & select it
        composeRule.onNodeWithTag("theme_customization_list")
            .performScrollToNode(hasTestTag("colour_theme_TOKYO_SAKURA"))
        composeRule.onNodeWithTag("colour_theme_TOKYO_SAKURA").performClick()
        assertEquals(AppColourTheme.TOKYO_SAKURA, chosenTheme)
    }

    @Test
    fun planScreen_fourTopOptionCardsFitCleanlyAndSwitchAllFourSections() {
        val state = MainUiState(
            isPrefsLoaded = true,
            prefs = UserPrefs(
                language = AppLanguage.BN,
                mainCurrencyCode = "BDT",
                monthlyBudget = 45000.0
            ),
            accounts = listOf(
                AccountEntity(
                    id = 1L,
                    name = "Cash",
                    type = AccountType.CASH,
                    bankOrProvider = "Cash",
                    balance = 60000.0,
                    colorArgb = 0xFF006A4EL,
                    currencyCode = "BDT"
                )
            ),
            goals = listOf(
                SavingsGoalEntity(
                    id = 1L,
                    name = "জরুরি তহবিল",
                    targetAmount = 100000.0,
                    savedAmount = 25000.0,
                    colorArgb = 0xFF0284C7L,
                    currencyCode = "BDT"
                )
            ),
            loans = listOf(
                LoanEntity(
                    id = 1L,
                    personName = "রহিম",
                    loanType = LoanType.I_OWE,
                    totalAmount = 5000.0,
                    paidAmount = 0.0,
                    currencyCode = "BDT"
                )
            )
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, colourTheme = AppColourTheme.AEGEAN_COBALT, isBangla = true) {
                PlanScreen(
                    state = state,
                    strings = StringsProvider.bangla,
                    onOpenAllAccounts = {},
                    onOpenAddWizard = {},
                    onEditBudget = {},
                    onUpsertCategoryBudget = { _, _ -> },
                    onAddGoal = { _, _, _, _ -> },
                    onFundGoalFromWallet = { _, _, _ -> },
                    onDeleteGoal = {},
                    onAddLoan = { _, _, _, _, _ -> },
                    onSettleLoan = { _, _, _ -> },
                    onDeleteLoan = {}
                )
            }
        }

        // All 4 top option cards are visible and non-overlapping
        composeRule.onNodeWithTag("plan_segmented_switch_bar").assertIsDisplayed()
        val nwBounds = composeRule.onNodeWithTag("plan_tab_net_worth")
            .assertIsDisplayed()
            .assertIsSelected()
            .getUnclippedBoundsInRoot()
        val budgetBounds = composeRule.onNodeWithTag("plan_tab_budgets")
            .assertIsDisplayed()
            .assertIsNotSelected()
            .getUnclippedBoundsInRoot()
        val goalBounds = composeRule.onNodeWithTag("plan_tab_goals")
            .assertIsDisplayed()
            .assertIsNotSelected()
            .getUnclippedBoundsInRoot()
        val loanBounds = composeRule.onNodeWithTag("plan_tab_loans")
            .assertIsDisplayed()
            .assertIsNotSelected()
            .getUnclippedBoundsInRoot()

        // 2x2 grid verification: top row side-by-side, bottom row below top row
        assertTrue(nwBounds.right <= budgetBounds.left)
        assertTrue(goalBounds.right <= loanBounds.left)
        assertTrue(nwBounds.bottom <= goalBounds.top)

        // Net Worth tab shows Net Worth card
        composeRule.onNodeWithTag("plan_net_worth_card").assertIsDisplayed()

        // Switch to Budgets -> shows spaced Monthly Budget Target card & action button without collision
        composeRule.onNodeWithTag("plan_tab_budgets").performClick()
        composeRule.onNodeWithTag("plan_tab_budgets").assertIsSelected()
        composeRule.onNodeWithTag("plan_monthly_budget_target_card").assertIsDisplayed()
        composeRule.onNodeWithTag("plan_edit_monthly_budget_button").assertIsDisplayed()

        // Switch to Savings Goals -> shows Add Goal button
        composeRule.onNodeWithTag("plan_tab_goals").performClick()
        composeRule.onNodeWithTag("plan_tab_goals").assertIsSelected()
        composeRule.onNodeWithTag("plan_add_goal_button").assertIsDisplayed()

        // Switch to Loans & Dues -> shows Loans filter & content
        composeRule.onNodeWithTag("plan_tab_loans").performClick()
        composeRule.onNodeWithTag("plan_tab_loans").assertIsSelected()
    }
}
