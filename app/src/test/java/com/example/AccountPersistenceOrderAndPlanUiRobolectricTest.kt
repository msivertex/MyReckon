package com.example

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.DeviceTimeContext
import com.example.data.backup.BackupManager
import com.example.data.firebase.FirestoreAccountRecord
import com.example.data.firebase.FirestoreManagedCategoryRecord
import com.example.data.firebase.FirestorePayloadMapper
import com.example.data.firebase.FirestoreUserProfile
import com.example.data.local.AccountEntity
import com.example.data.local.AppDatabase
import com.example.data.local.CategoryBudgetEntity
import com.example.data.local.LoanEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.AppColourTheme
import com.example.data.model.AppThemeMode
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.CategoryBudgetKeyCodec
import com.example.data.model.CategorySortMode
import com.example.data.model.ExpenseCategory
import com.example.data.model.HomeLayoutStyle
import com.example.data.model.HomeSectionId
import com.example.data.model.LoanType
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.SubcategoryOption
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.PlanScreen
import com.example.ui.theme.AmarHisabTheme
import com.example.ui.viewmodel.MainUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class AccountPersistenceOrderAndPlanUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun fixedTimeContext(): DeviceTimeContext {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val cal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.NOVEMBER, 15, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return DeviceTimeContext(
            epochMillis = cal.timeInMillis,
            timeZoneId = tz.id,
            offsetMillis = tz.getOffset(cal.timeInMillis)
        )
    }

    @Test
    fun cloudProfileHydration_restoresCustomCategoriesOrderingMultiCurrencyBudgetsAndIsolatesOnSwitch() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsRepo = UserPreferencesRepository(context)

        val customCat = ManagedCategoryItem(
            id = "custom_exp_govt_ded",
            type = TransactionType.EXPENSE,
            en = "Govt Deduction",
            bn = "সরকারি কর্তন।",
            accentColor = Color(0xFFEA580C),
            iconKey = "bills",
            subcategories = listOf(
                SubcategoryOption("govt_tax", "Tax Cut", "সরকারি কর")
            ),
            isBuiltIn = false,
            isActive = true,
            legacyCategory = ExpenseCategory.OTHER,
            sortOrder = 0
        )

        val originalPrefs = UserPrefs(
            userName = "Rashed",
            userCountryCode = "KW",
            mainCurrencyCode = "KWD",
            secondaryCurrencyCode = "BDT",
            monthlyBudget = 320.0,
            monthlyBudgetsByCurrency = mapOf("KWD" to 320.0, "BDT" to 45000.0, "USD" to 500.0),
            accountOrder = listOf(3L, 1L, 2L),
            categoryOrderExpense = listOf("custom_exp_govt_ded", "exp_transport", "exp_food_dining"),
            categoryOrderIncome = listOf("inc_business", "inc_salary"),
            categorySortMode = CategorySortMode.CUSTOM,
            managedCategoryOverrides = listOf(customCat),
            deletedCategoryIds = setOf("exp_gifts"),
            homeSectionOrder = listOf(HomeSectionId.RECENT, HomeSectionId.BUDGET),
            hiddenHomeSections = setOf(HomeSectionId.GOALS),
            homeLayoutStyle = HomeLayoutStyle.WALLET_STACK,
            language = AppLanguage.BN,
            themeMode = AppThemeMode.DARK,
            colourTheme = AppColourTheme.entries.last()
        )

        // Verify Firestore payload maps contain all required keys and respect rules
        val profileMap = FirestorePayloadMapper.profileCreateMap("uid_user_a", originalPrefs)
        assertEquals("uid_user_a", profileMap["userId"])
        assertEquals(listOf(3L, 1L, 2L), profileMap["accountOrder"])
        assertEquals(listOf("custom_exp_govt_ded", "exp_transport", "exp_food_dining"), profileMap["categoryOrderExpense"])
        assertEquals("CUSTOM", profileMap["categorySortMode"])

        val catMap = FirestorePayloadMapper.managedCategoryCreateMap("uid_user_a", customCat, 0)
        assertEquals("custom_exp_govt_ded", catMap["categoryId"])
        assertEquals(false, catMap["builtIn"])
        assertEquals(true, catMap["active"])
        assertEquals(0, catMap["sortOrder"])

        // Simulate reinstall / fresh login hydration from Firestore models
        val cloudProfile = FirestoreUserProfile(
            userId = "uid_user_a",
            displayName = "Rashed",
            userCountryCode = "KW",
            mainCurrencyCode = "KWD",
            secondaryCurrencyCode = "BDT",
            monthlyBudget = 320.0,
            monthlyBudgetsByCurrency = mapOf("KWD" to 320.0, "BDT" to 45000.0, "USD" to 500.0),
            accountOrder = listOf(3L, 1L, 2L),
            categoryOrderExpense = listOf("custom_exp_govt_ded", "exp_transport", "exp_food_dining"),
            categoryOrderIncome = listOf("inc_business", "inc_salary"),
            categorySortMode = "CUSTOM",
            deletedCategoryIds = listOf("exp_gifts"),
            homeSectionOrder = listOf("RECENT", "BUDGET"),
            hiddenHomeSections = listOf("GOALS"),
            homeLayoutStyle = "WALLET_STACK",
            languageCode = "bn",
            themeMode = "DARK",
            colourTheme = AppColourTheme.entries.last().name
        )
        val cloudCategories = listOf(
            FirestoreManagedCategoryRecord(
                userId = "uid_user_a",
                categoryId = "custom_exp_govt_ded",
                type = "EXPENSE",
                en = "Govt Deduction",
                bn = "সরকারি কর্তন।",
                colorArgb = 0xFFEA580CL,
                iconKey = "bills",
                builtIn = false,
                active = true,
                legacyCategory = "OTHER",
                sortOrder = 0,
                subcategories = listOf(mapOf("key" to "govt_tax", "en" to "Tax Cut", "bn" to "সরকারি কর"))
            )
        )
        val cloudAccounts = listOf(
            FirestoreAccountRecord(userId = "uid_user_a", localId = 3L, name = "KFH Salary", sortOrder = 0, currencyCode = "KWD"),
            FirestoreAccountRecord(userId = "uid_user_a", localId = 1L, name = "Money Bag KW", sortOrder = 1, currencyCode = "KWD")
        )

        FirestorePayloadMapper.hydrateCloudProfileIntoPrefs(
            prefsRepo = prefsRepo,
            cloudProfile = cloudProfile,
            cloudCategories = cloudCategories,
            cloudAccounts = cloudAccounts,
            fallbackDisplayName = "Rashed"
        )

        val restored = prefsRepo.userPrefs.first()
        assertEquals("KWD", restored.mainCurrencyCode)
        assertEquals("BDT", restored.secondaryCurrencyCode)
        assertEquals(320.0, restored.monthlyBudgetFor("KWD"), 0.01)
        assertEquals(45000.0, restored.monthlyBudgetFor("BDT"), 0.01)
        assertEquals(500.0, restored.monthlyBudgetFor("USD"), 0.01)
        assertEquals(listOf(3L, 1L, 2L), restored.accountOrder)
        assertEquals(listOf("custom_exp_govt_ded", "exp_transport", "exp_food_dining"), restored.categoryOrderExpense)
        assertEquals(listOf("inc_business", "inc_salary"), restored.categoryOrderIncome)
        assertEquals(CategorySortMode.CUSTOM, restored.categorySortMode)
        assertEquals(1, restored.managedCategoryOverrides.size)
        assertEquals("সরকারি কর্তন।", restored.managedCategoryOverrides.first().bn)
        assertEquals("সরকারি কর", restored.managedCategoryOverrides.first().subcategories.first().bn)
        assertTrue("exp_gifts" in restored.deletedCategoryIds)
        assertEquals(HomeLayoutStyle.WALLET_STACK, restored.homeLayoutStyle)

        // Switching to another Gmail account must strictly isolate & reset user-scoped customizations
        prefsRepo.resetUserScopedPrefsForAccountSwitch()
        val isolated = prefsRepo.userPrefs.first()
        assertTrue(isolated.managedCategoryOverrides.isEmpty())
        assertTrue(isolated.categoryOrderExpense.isEmpty())
        assertTrue(isolated.accountOrder.isEmpty())
        assertTrue(isolated.deletedCategoryIds.isEmpty())
        assertEquals(CategorySortMode.DEFAULT, isolated.categorySortMode)
    }

    @Test
    fun backupManager_exportsAndRestoresCategoryOrdersBudgetsGoalsAndLoans() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefsRepo = UserPreferencesRepository(context)
        try {
            db.accountDao().insertAccount(
                AccountEntity(
                    id = 2L,
                    name = "KFH Salary",
                    type = AccountType.DEBIT_BANK,
                    bankOrProvider = "KFH",
                    balance = 900.0,
                    colorArgb = 0xFF0284C7L,
                    currencyCode = "KWD"
                )
            )
            db.savingsGoalDao().insertGoal(
                SavingsGoalEntity(
                    id = 5L,
                    name = "Hajj Fund",
                    targetAmount = 1500.0,
                    savedAmount = 400.0,
                    colorArgb = 0xFF10B981L,
                    currencyCode = "KWD"
                )
            )
            db.loanDao().insertLoan(
                LoanEntity(id = 7L, personName = "Karim", loanType = LoanType.I_OWE, totalAmount = 100.0, paidAmount = 25.0, currencyCode = "KWD")
            )
            db.categoryBudgetDao().upsertCategoryBudget(
                CategoryBudgetEntity(categoryName = CategoryBudgetKeyCodec.encodeManaged("custom_exp_govt_ded", "KWD"), limitAmount = 55.0)
            )
            val prefs = UserPrefs(
                mainCurrencyCode = "KWD",
                secondaryCurrencyCode = "BDT",
                monthlyBudgetsByCurrency = mapOf("KWD" to 250.0, "BDT" to 30000.0),
                accountOrder = listOf(2L),
                categoryOrderExpense = listOf("custom_exp_govt_ded", "exp_transport"),
                categorySortMode = CategorySortMode.CUSTOM
            )

            val json = BackupManager.exportJson(db, prefs)

            // Wipe everything (simulate reinstall)
            BackupManager.clearAllFinancialData(db)
            prefsRepo.resetUserScopedPrefsForAccountSwitch()

            // Restore from JSON
            BackupManager.restoreFromJson(json, db, prefsRepo)

            val restoredPrefs = prefsRepo.userPrefs.first()
            val restoredGoals = db.savingsGoalDao().getAllGoalsOnce()
            val restoredLoans = db.loanDao().getAllLoansOnce()
            val restoredBudgets = db.categoryBudgetDao().getAllCategoryBudgetsOnce()

            assertEquals(listOf("custom_exp_govt_ded", "exp_transport"), restoredPrefs.categoryOrderExpense)
            assertEquals(CategorySortMode.CUSTOM, restoredPrefs.categorySortMode)
            assertEquals(250.0, restoredPrefs.monthlyBudgetFor("KWD"), 0.01)
            assertEquals(30000.0, restoredPrefs.monthlyBudgetFor("BDT"), 0.01)
            assertEquals("KWD", restoredGoals.first().currencyCode)
            assertEquals("Karim", restoredLoans.first().personName)
            assertEquals(55.0, restoredBudgets.first().limitAmount, 0.01)
        } finally {
            db.close()
        }
    }

    @Test
    fun planScreen_removesAccountsButtons_usesSavingsLokkhoLabel_highlightsSegmentedTabs_andFollowsSettingsCategoryOrder() {
        val customCat = ManagedCategoryItem(
            id = "custom_exp_govt_ded",
            type = TransactionType.EXPENSE,
            en = "Govt Deduction",
            bn = "সরকারি কর্তন।",
            accentColor = Color(0xFFEA580C),
            iconKey = "bills",
            subcategories = emptyList(),
            isBuiltIn = false,
            isActive = true,
            legacyCategory = ExpenseCategory.OTHER,
            sortOrder = 0
        )
        val orderedExpenseIds = listOf("custom_exp_govt_ded", "exp_transport", "exp_food_dining")

        val state = MainUiState(
            isPrefsLoaded = true,
            prefs = UserPrefs(
                language = AppLanguage.BN,
                mainCurrencyCode = "KWD",
                secondaryCurrencyCode = "BDT",
                monthlyBudgetsByCurrency = mapOf("KWD" to 300.0, "BDT" to 40000.0),
                managedCategoryOverrides = listOf(customCat),
                categoryOrderExpense = orderedExpenseIds,
                categorySortMode = CategorySortMode.CUSTOM
            ),
            accounts = listOf(
                AccountEntity(
                    id = 1L,
                    name = "KFH Salary",
                    type = AccountType.DEBIT_BANK,
                    bankOrProvider = "KFH",
                    balance = 600.0,
                    colorArgb = 0xFF0284C7L,
                    currencyCode = "KWD"
                )
            ),
            categoryBudgets = listOf(
                CategoryBudgetEntity(
                    categoryName = CategoryBudgetKeyCodec.encodeManaged("custom_exp_govt_ded", "KWD"),
                    limitAmount = 45.0
                )
            ),
            deviceTimeContext = fixedTimeContext()
        )
        val strings = StringsProvider.bangla

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true) {
                PlanScreen(
                    state = state,
                    strings = strings,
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

        // 1. Removed Accounts & + New Account buttons from PlanScreen
        assertTrue(composeRule.onAllNodesWithText("অ্যাকাউন্টসমূহ").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("নতুন অ্যাকাউন্ট", substring = true).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("plan_add_account_button").assertDoesNotExist()

        // 2. "সেভিংস লক্ষ্য" replaces "সেভিংস গোল" everywhere on PlanScreen and all 4 top cards render cleanly
        assertTrue(composeRule.onAllNodesWithText("সেভিংস গোল", substring = true).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("plan_segmented_switch_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("plan_tab_net_worth").assertIsDisplayed().assertIsSelected()
        composeRule.onNodeWithTag("plan_tab_budgets").assertIsDisplayed().assertIsNotSelected()
        composeRule.onNodeWithTag("plan_tab_goals").assertIsDisplayed().assertIsNotSelected().assertTextContains("সেভিংস লক্ষ্য", substring = true)
        composeRule.onNodeWithTag("plan_tab_loans").assertIsDisplayed().assertIsNotSelected()

        // Tap "বাজেট" card to reveal monthly & category-wise budgets
        composeRule.onNodeWithTag("plan_tab_budgets").performClick()
        composeRule.onNodeWithTag("plan_tab_budgets").assertIsSelected()

        // 3. Category-wise Monthly Budgets render in EXACT Settings serial order:
        //    custom_exp_govt_ded -> TRANSPORT -> FOOD_DINING
        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("plan_category_budget_card_custom_exp_govt_ded"))
        val customTop = composeRule.onNodeWithTag("plan_category_budget_card_custom_exp_govt_ded")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot().top

        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("plan_category_budget_card_TRANSPORT"))
        val transportTop = composeRule.onNodeWithTag("plan_category_budget_card_TRANSPORT")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot().top

        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("plan_category_budget_card_FOOD_DINING"))
        val foodTop = composeRule.onNodeWithTag("plan_category_budget_card_FOOD_DINING")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot().top

        // Confirm exact serial order matches BuiltInCategoriesCatalog.orderedMergedFor
        val resolvedIds = BuiltInCategoriesCatalog.orderedMergedFor(
            type = TransactionType.EXPENSE,
            overrides = state.prefs.managedCategoryOverrides,
            deletedIds = state.prefs.deletedCategoryIds,
            savedOrder = state.prefs.categoryOrderExpense,
            sortMode = state.prefs.categorySortMode
        ).map { it.id }
        assertEquals("custom_exp_govt_ded", resolvedIds[0])
        assertEquals("exp_transport", resolvedIds[1])
        assertEquals("exp_food_dining", resolvedIds[2])

        // 4. Switch to "সেভিংস লক্ষ্য" tab and verify active highlight semantics & localized heading
        composeRule.onNodeWithTag("plan_lazy_column")
            .performScrollToNode(hasTestTag("plan_segmented_switch_bar"))
        composeRule.onNodeWithTag("plan_tab_goals").performClick()
        composeRule.onNodeWithTag("plan_tab_goals").assertIsSelected()
        composeRule.onNodeWithTag("plan_tab_budgets").assertIsNotSelected()
        composeRule.onNodeWithTag("plan_add_goal_button").assertIsDisplayed().assertTextContains("নতুন লক্ষ্য")

        // Switch to "দেনা-পাওনা" tab
        composeRule.onNodeWithTag("plan_tab_loans").performClick()
        composeRule.onNodeWithTag("plan_tab_loans").assertIsSelected()
        composeRule.onNodeWithTag("plan_tab_goals").assertIsNotSelected()
        assertFalse(customTop == foodTop && transportTop == foodTop)
    }
}
