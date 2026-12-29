package com.example

import androidx.compose.ui.graphics.Color
import com.example.data.firebase.FirestoreAccountRecord
import com.example.data.firebase.FirestoreManagedCategoryRecord
import com.example.data.firebase.FirestorePayloadMapper
import com.example.data.firebase.FirestoreUserProfile
import com.example.data.local.AccountEntity
import com.example.data.local.CategoryBudgetEntity
import com.example.data.local.SavingsGoalEntity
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
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.SubcategoryOption
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountPersistenceAndOrderUnitTest {

    @Test
    fun firestorePayloadMapper_roundTripsCustomCategoriesOrderingAndMultiCurrencyBudgets() {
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

        val prefs = UserPrefs(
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

        val profileMap = FirestorePayloadMapper.profileCreateMap("uid_user_a", prefs)
        assertEquals("uid_user_a", profileMap["userId"])
        assertEquals(listOf(3L, 1L, 2L), profileMap["accountOrder"])
        assertEquals(listOf("custom_exp_govt_ded", "exp_transport", "exp_food_dining"), profileMap["categoryOrderExpense"])
        assertEquals("CUSTOM", profileMap["categorySortMode"])
        assertFalse(profileMap.containsKey("id"))

        val catMap = FirestorePayloadMapper.managedCategoryCreateMap("uid_user_a", customCat, 0)
        assertEquals("custom_exp_govt_ded", catMap["categoryId"])
        assertEquals(false, catMap["builtIn"])
        assertEquals(true, catMap["active"])
        assertEquals(0, catMap["sortOrder"])
        assertFalse(catMap.containsKey("id"))

        val accEntity = AccountEntity(
            id = 3L,
            name = "KFH Salary",
            type = AccountType.DEBIT_BANK,
            bankOrProvider = "KFH",
            balance = 850.0,
            colorArgb = 0xFF0284C7L,
            currencyCode = "KWD"
        )
        val accMap = FirestorePayloadMapper.accountCreateMap("uid_user_a", accEntity, sortOrder = 0)
        assertEquals(0, accMap["sortOrder"])
        assertEquals("KWD", accMap["currencyCode"])

        val goalEntity = SavingsGoalEntity(
            id = 5L,
            name = "Hajj Fund",
            targetAmount = 1500.0,
            savedAmount = 400.0,
            colorArgb = 0xFF10B981L,
            currencyCode = "KWD"
        )
        val goalMap = FirestorePayloadMapper.goalCreateMap("uid_user_a", goalEntity)
        assertEquals("KWD", goalMap["currencyCode"])

        val hydratedCat = FirestorePayloadMapper.toManagedCategoryItem(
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
        assertEquals("সরকারি কর্তন।", hydratedCat?.bn)
        assertEquals("সরকারি কর", hydratedCat?.subcategories?.first()?.bn)
        assertEquals(0, hydratedCat?.sortOrder)

        val budgets = FirestorePayloadMapper.extractCurrencyBudgets(
            mapOf("KWD" to 320.0, "BDT" to 45000L, "USD" to 500.0)
        )
        assertEquals(320.0, budgets["KWD"] ?: 0.0, 0.01)
        assertEquals(45000.0, budgets["BDT"] ?: 0.0, 0.01)
        assertEquals(500.0, budgets["USD"] ?: 0.0, 0.01)

        val fallbackAccountOrder = FirestorePayloadMapper.resolveRestoredAccountOrder(
            cloudProfile = FirestoreUserProfile(userId = "uid_user_a", accountOrder = emptyList()),
            cloudAccounts = listOf(
                FirestoreAccountRecord(localId = 1L, sortOrder = 2),
                FirestoreAccountRecord(localId = 3L, sortOrder = 0),
                FirestoreAccountRecord(localId = 2L, sortOrder = 1)
            )
        )
        assertEquals(listOf(3L, 2L, 1L), fallbackAccountOrder)
        assertTrue(
            FirestorePayloadMapper.hasCloudProfileCustomizations(
                FirestoreUserProfile(monthlyBudgetsByCurrency = mapOf("KWD" to 320.0))
            )
        )
    }

    @Test
    fun builtInCategoriesCatalog_enforcesExactSettingsSerialOrderAndCustomCategoryBudgetCodec() {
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

        val savedOrder = listOf("custom_exp_govt_ded", "exp_transport", "exp_food_dining")
        val ordered = BuiltInCategoriesCatalog.orderedMergedFor(
            type = TransactionType.EXPENSE,
            overrides = listOf(customCat),
            deletedIds = emptySet(),
            savedOrder = savedOrder,
            sortMode = CategorySortMode.CUSTOM
        )
        assertEquals("custom_exp_govt_ded", ordered[0].id)
        assertEquals("exp_transport", ordered[1].id)
        assertEquals("exp_food_dining", ordered[2].id)

        // Verify CategoryBudgetKeyCodec supports both primary built-ins and custom categories per currency
        val customBudgetKey = CategoryBudgetKeyCodec.encodeManaged("custom_exp_govt_ded", "KWD")
        assertEquals("custom_exp_govt_ded::KWD", customBudgetKey)
        val foodBudgetKey = CategoryBudgetKeyCodec.encodeManaged("exp_food_dining", "KWD")
        assertEquals("FOOD_DINING::KWD", foodBudgetKey)

        val budgets = listOf(
            CategoryBudgetEntity(categoryName = customBudgetKey, limitAmount = 55.0),
            CategoryBudgetEntity(categoryName = foodBudgetKey, limitAmount = 120.0)
        )
        assertEquals(
            55.0,
            CategoryBudgetKeyCodec.resolveManagedLimit(budgets, customCat, "KWD", "BDT"),
            0.01
        )
        val foodItem = ordered.first { it.id == "exp_food_dining" }
        assertEquals(
            120.0,
            CategoryBudgetKeyCodec.resolveManagedLimit(budgets, foodItem, "KWD", "BDT"),
            0.01
        )
    }

    @Test
    fun bengaliStrings_useSavingsLokkhoConsistently() {
        val bn = StringsProvider.bangla
        assertEquals("সেভিংস লক্ষ্য", bn.planTabGoals)
        assertEquals("সেভিংস লক্ষ্য", bn.savingsGoals)
        assertEquals("নতুন লক্ষ্য", bn.addGoal)
        assertEquals("সেভিংস লক্ষ্যে জমা দিন", bn.fundGoalTitle)
        assertFalse(bn.planTabGoals.contains("গোল"))
        assertFalse(bn.savingsGoals.contains("গোল"))
    }
}
