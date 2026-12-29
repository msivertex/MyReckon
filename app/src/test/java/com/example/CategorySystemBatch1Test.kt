package com.example

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.export.MonthlyReportExporter
import com.example.data.export.ReportPeriodType
import com.example.data.local.AccountEntity
import com.example.data.local.AppDatabase
import com.example.data.local.CategoryBudgetEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.CategorySortMode
import com.example.data.model.CategorySystemMigrator
import com.example.data.model.ExpenseCategory
import com.example.data.model.InvestmentReturnCodec
import com.example.data.model.LoanCategoryCodec
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.MultiCurrencyBudgetStreakCalculator
import com.example.data.model.SubcategoryOption
import com.example.data.model.TransactionType
import com.example.data.repository.FinanceRepository
import com.example.localization.AppLanguage
import com.example.ui.viewmodel.MainUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CategorySystemBatch1Test {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var financeRepo: FinanceRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefsRepo = UserPreferencesRepository(context)
        financeRepo = FinanceRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun defaultCatalog_matchesExactApprovedCountsOrderNamesAndSubcategories() {
        val expectedIncome = linkedMapOf(
            "Salary & Allowances" to listOf("Monthly Salary", "Monthly Allowance", "Bonus", "Overtime", "Commission", "Other"),
            "Business" to listOf("Product Sales", "Service Sales", "Business Profit", "Partnership Income", "Other"),
            "Freelancing & Remote Work" to listOf("Project Income", "Hourly Income", "Consulting", "Foreign Client", "Other"),
            "Content & Social Media" to listOf("Advertising Income", "Sponsorship", "Affiliate Income", "Live Gifts", "Subscription Income", "Other"),
            "Rent & Property" to listOf("House Rent", "Shop Rent", "Land Rent", "Vehicle Rent", "Other"),
            "Investment Income" to listOf("Bank Profit", "DPS & Fixed Deposit Profit", "Share Dividend", "Share Sale Profit", "Gold Sale Profit", "Digital Asset Income", "Other"),
            "Remittance & Family" to listOf("Remittance Incentive", "Family Support", "Cash Gift", "Other"),
            "Government & Social Benefits" to listOf("Pension", "Government Allowance", "Grant", "Tax Refund", "Other"),
            "Agriculture & Production" to listOf("Crop Sales", "Fish Sales", "Livestock & Farming", "Other"),
            "Service & Professional Income" to listOf("Tuition", "Training", "Consulting", "Repair Service", "Other"),
            "Sales, Refunds & Rewards" to listOf("Used Item Sales", "Product Refund", "Cashback", "Prize", "Other"),
            "Other Income" to listOf("Irregular Income", "Other")
        )

        val expectedExpense = linkedMapOf(
            "Food & Dining" to listOf("Restaurant", "Fast Food", "Tea & Coffee", "Online Food", "Guest Hospitality", "Other"),
            "Groceries" to listOf("Rice & Lentils", "Fish & Meat", "Vegetables", "Fruits", "Oil & Spices", "Milk & Eggs", "Household Supplies", "Other"),
            "Transport" to listOf("Bus", "Rickshaw", "Ride Sharing", "Taxi", "Train Ticket", "Flight Ticket", "Boat or Ferry", "Fuel", "Parking", "Toll", "Other"),
            "Shopping" to listOf("Clothing", "Shoes", "Cosmetics", "Electronics", "Mobile & Gadgets", "Furniture", "Household Products", "Other"),
            "Online Shopping" to listOf("E-commerce Marketplace", "Brand or Shop Website", "Shop Mobile App", "Facebook Page", "Instagram or TikTok Shop", "Online Grocery", "Online Food Order", "International Online Shopping", "Other"),
            "Home & Utilities" to listOf("House Rent", "Electricity Bill", "Gas Bill", "Water Bill", "Domestic Worker Salary", "Service Charge", "Cleaning Cost", "Repair & Service", "Furniture Purchase", "Home Decoration", "Kitchen Items", "Security Deposit", "House Moving", "Broker Fee", "Other"),
            "Mobile & Internet Bills" to listOf("Mobile Recharge", "Internet Pack", "Minute Pack", "Bundle Pack", "Wi-Fi Bill", "SIM & eSIM Purchase", "Roaming Charge", "Mobile Servicing", "Satellite Internet", "Other"),
            "Digital Subscriptions" to listOf("Dish Bill", "TV & Video Subscription", "Music Subscription", "Premium App Subscription", "AI Premium Subscription", "Cloud Storage", "Website, Domain & Hosting", "Verified Badge Subscription", "Gaming Subscription", "Digital Security", "Other Digital Services"),
            "Family" to listOf("Parents", "Spouse & Children", "Relatives", "Children's Expenses", "Elder Care", "Family Support", "Pets", "Other"),
            "Education" to listOf("School & College Fees", "University Fees", "Coaching", "Books & Study Materials", "Exam Fees", "Online Courses", "Training", "Other"),
            "Health & Medical" to listOf("Doctor", "Medicine", "Tests", "Hospital", "Dental Care", "Eye Care", "Mental Health", "Telemedicine", "Health Insurance", "Other"),
            "Personal Care" to listOf("Salon & Beauty Care", "Skin Care", "Gym & Exercise", "Personal Items", "Clothing Care", "Other"),
            "Donation & Sadaqah" to listOf("Zakat", "Sadaqah", "Fitra", "Mosque or Madrasa Donation", "Help for Needy People", "Relief & Emergency Help", "Other"),
            "Religious & Festivals" to listOf("Ramadan", "Iftar Party", "Sehri", "Eid al-Fitr", "Eid al-Adha", "Qurbani Animal or Share", "Qurbani Related Costs", "Hajj & Umrah", "Puja", "Christmas", "Other"),
            "Gifts" to listOf("Family Gift", "Birthday Gift", "Wedding Gift", "Eid & Festival Gift", "Children's Gift", "Friend Gift", "Colleague Gift", "Flowers & Cake", "Cash Gift", "Other"),
            "Events" to listOf("Wedding", "Gaye Holud & Bou Bhat", "Birthday", "Aqeeqah", "Social Event", "Office or Work Event", "Other"),
            "Entertainment" to listOf("Cinema", "Sports", "Games", "Concerts & Events", "Hobbies", "Books & Magazines", "Other"),
            "Travel & Holidays" to listOf("Hotel Booking", "Visa", "Tour Package", "Guide Cost", "Sightseeing", "Entry Ticket", "Other"),
            "Government Deduction" to listOf("Salary Deduction", "Security Fee", "Medical Assistance Fund", "Foreign Income Deduction", "Welfare Fund", "Pension Fund", "Insurance or Risk Fund", "Housing & Mess Deduction", "Ration & Uniform Deduction", "Other Government Deduction"),
            "Tax, Fees & Insurance" to listOf("Income Tax", "Government Fee", "License", "Passport & Documents", "Vehicle Insurance", "Life Insurance", "Other"),
            "Vehicle Expenses" to listOf("Fuel", "Electric Charging", "Servicing", "Parts", "Repair", "Vehicle Decoration", "Other"),
            "Work & Business" to listOf("Office Expenses", "Business Products", "Advertising", "Delivery", "Employee Salary", "Business Rent", "Home Office", "AI & Automation Services", "Other"),
            "Loan & Installments" to listOf("Car", "House", "Land", "Product", "Business Loan", "Cooperative Loan", "Credit Card Loan", "Advance Payment", "Penalty & Extra Fee", "Other"),
            "Other Expenses" to listOf("Emergency Expense", "Loss or Damage", "Unexpected Expense", "Other")
        )

        val expectedTransfer = linkedMapOf(
            "Own Account Transfer" to listOf("Bank to Bank", "Bank to Wallet", "Wallet to Bank", "Cash Deposit", "Cash Withdrawal", "Currency Exchange", "Other"),
            "Send Remittance" to listOf("Own Account", "Wife's Account", "Guardian's Account", "Send to Relative", "Mobile Banking", "Cash Pickup", "Transaction Fee", "Other"),
            "Debt & Receivables" to listOf("Borrowed", "Debt Repaid", "Lent", "Loan Returned"),
            "Loan Received" to listOf("Bank Loan", "Cooperative Loan", "Business Loan", "Credit Card Loan", "Other Loan"),
            "Savings & Investment" to listOf("Bank Savings", "DPS", "Fixed Deposit", "Shares", "Gold", "Digital Assets", "Business Investment", "Savings Withdrawal", "Investment Return", "Other"),
            "Land & House" to listOf("Land Purchase", "Land Registration", "House Construction", "House Renovation", "Construction Materials", "Labour Wages", "Other"),
            "Vehicle Purchase & Sale" to listOf("Car Purchase", "Motorcycle Purchase", "Vehicle Sale", "Other"),
            "Asset Sale" to listOf("Land Sale", "House Sale", "Gold Sale", "Other Asset Sale"),
            "Other Transfer" to listOf("Other")
        )

        val incomes = BuiltInCategoriesCatalog.defaultsFor(TransactionType.INCOME)
        val expenses = BuiltInCategoriesCatalog.defaultsFor(TransactionType.EXPENSE)
        val transfers = BuiltInCategoriesCatalog.defaultsFor(TransactionType.TRANSFER)

        assertEquals(12, incomes.size)
        assertEquals(24, expenses.size)
        assertEquals(9, transfers.size)
        assertEquals(45, BuiltInCategoriesCatalog.all.size)
        assertEquals(45, BuiltInCategoriesCatalog.all.map { it.id }.toSet().size)

        fun verifyGroup(actual: List<ManagedCategoryItem>, expected: LinkedHashMap<String, List<String>>) {
            assertEquals(expected.keys.toList(), actual.map { it.label(AppLanguage.EN) })
            actual.forEach { cat ->
                val expectedSubs = expected.getValue(cat.en)
                assertEquals("Subcategories mismatch for ${cat.en}", expectedSubs, cat.subcategories.map { it.label(AppLanguage.EN) })
            }
        }

        verifyGroup(incomes, expectedIncome)
        verifyGroup(expenses, expectedExpense)
        verifyGroup(transfers, expectedTransfer)
    }

    @Test
    fun allDefaultParentsAndSubcategories_haveBanglaTranslationsAndMultiLanguageFallbacks() {
        val banglaRegex = Regex("[\\u0980-\\u09FF]")
        val probeLanguages = listOf(AppLanguage.HI, AppLanguage.AR, AppLanguage.UR, AppLanguage.ES, AppLanguage.FR)

        BuiltInCategoriesCatalog.all.forEach { cat ->
            val bnParent = cat.label(AppLanguage.BN)
            assertTrue("Parent '${cat.en}' must have Bangla translation, got '$bnParent'", banglaRegex.containsMatchIn(bnParent))
            assertEquals(cat.en, cat.label(AppLanguage.EN))

            probeLanguages.forEach { lang ->
                val resolved = cat.label(lang)
                assertTrue("Parent '${cat.en}' must resolve non-blank for $lang", resolved.isNotBlank())
            }

            cat.subcategories.forEach { sub ->
                val bnSub = sub.label(AppLanguage.BN)
                assertTrue(
                    "Subcategory '${cat.en} -> ${sub.en}' must have Bangla translation, got '$bnSub'",
                    banglaRegex.containsMatchIn(bnSub)
                )
                assertEquals(sub.en, sub.label(AppLanguage.EN))
                probeLanguages.forEach { lang ->
                    val resolved = sub.label(lang)
                    assertTrue(
                        "Subcategory '${cat.en} -> ${sub.en}' must resolve non-blank for $lang",
                        resolved.isNotBlank()
                    )
                }
            }
        }
    }

    @Test
    fun migration_isIdempotent_preservesCustomCategoriesAndHistory_andAvoidsDuplicateDefaults() = runBlocking {
        // Seed dummy wallet
        val walletId = db.accountDao().insertAccount(
            AccountEntity(
                name = "Dummy Wallet",
                type = AccountType.CASH,
                balance = 10_000.0,
                bankOrProvider = "Cash",
                colorArgb = 0xFF0F766EL,
                currencyCode = "BDT"
            )
        )

        // Seed custom category + obsolete built-in override with user-added subcategory + unmodified stale built-in snapshot
        val customCategory = ManagedCategoryItem(
            id = "custom_exp_studio_gear",
            type = TransactionType.EXPENSE,
            en = "Studio Gear",
            bn = "স্টুডিও সরঞ্জাম",
            accentColor = Color(0xFF7C3AED),
            iconKey = "devices",
            subcategories = listOf(SubcategoryOption("Tripod", "Tripod", "ট্রাইপড")),
            isBuiltIn = false,
            isActive = true,
            legacyCategory = ExpenseCategory.OTHER
        )
        val obsoleteUtilitiesWithCustomSub = ManagedCategoryItem(
            id = "exp_utilities_bills",
            type = TransactionType.EXPENSE,
            en = "Utilities & Bills",
            bn = "ইউটিলিটি ও বিল",
            accentColor = Color(0xFF0284C7),
            iconKey = "bills",
            subcategories = listOf(
                SubcategoryOption("Electricity", "Electricity", "বিদ্যুৎ বিল"),
                SubcategoryOption("Solar Battery", "Solar Battery", "সোলার ব্যাটারি")
            ),
            isBuiltIn = true,
            isActive = true,
            legacyCategory = ExpenseCategory.RENT_UTILITIES
        )
        val staleRetainedFood = ManagedCategoryItem(
            id = "exp_food_dining",
            type = TransactionType.EXPENSE,
            en = "Food & Dining",
            bn = "খাবার ও ডাইনিং",
            accentColor = Color(0xFFF59E0B),
            iconKey = "restaurant",
            subcategories = listOf(SubcategoryOption("Snacks", "Snacks", "চা ও নাস্তা")),
            isBuiltIn = true,
            isActive = true,
            legacyCategory = ExpenseCategory.FOOD_DINING
        )

        prefsRepo.resetCategoriesToDefault()
        prefsRepo.upsertManagedCategory(customCategory)
        prefsRepo.upsertManagedCategory(obsoleteUtilitiesWithCustomSub)
        prefsRepo.upsertManagedCategory(staleRetainedFood)
        prefsRepo.setCategoryOrder(
            TransactionType.EXPENSE,
            listOf("custom_exp_studio_gear", "exp_utilities_bills", "exp_charity_gifts", "exp_give_loan", "exp_food_dining")
        )
        prefsRepo.setCategoryOrder(
            TransactionType.INCOME,
            listOf("inc_bonus", "inc_salary", "inc_take_loan")
        )
        prefsRepo.setCategoryOrder(
            TransactionType.TRANSFER,
            listOf("trf_bank", "trf_mfs", "trf_wallet")
        )

        // Seed legacy transactions + custom-tagged transaction
        val txIds = listOf(
            TransactionEntity(
                title = "Electricity",
                amount = 1_200.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.RENT_UTILITIES,
                subcategory = "Electricity",
                accountId = walletId,
                note = LoanCategoryCodec.encodeCategoryAndSubcategoryTags("Monthly bill", "exp_utilities_bills", null),
                currencyCode = "BDT"
            ),
            TransactionEntity(
                title = "Wi-Fi",
                amount = 800.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.RENT_UTILITIES,
                subcategory = "Wi-Fi & Internet",
                accountId = walletId,
                note = LoanCategoryCodec.encodeCategoryAndSubcategoryTags("Home fiber", "exp_utilities_bills", null),
                currencyCode = "BDT"
            ),
            TransactionEntity(
                title = "Bonus",
                amount = 5_000.0,
                type = TransactionType.INCOME,
                category = ExpenseCategory.SALARY_INCOME,
                subcategory = "Festival Bonus",
                accountId = walletId,
                note = LoanCategoryCodec.encodeCategoryAndSubcategoryTags("Annual", "inc_bonus", null),
                currencyCode = "BDT"
            ),
            TransactionEntity(
                title = "Dummy Borrower",
                amount = 2_000.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.OTHER,
                subcategory = "Cash Help",
                accountId = walletId,
                note = LoanCategoryCodec.encode("Personal lend", LoanCategoryCodec.GIVE_LOAN_CATEGORY_ID),
                currencyCode = "BDT"
            ),
            TransactionEntity(
                title = "Dummy Tripod",
                amount = 1_500.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.OTHER,
                subcategory = "Tripod",
                accountId = walletId,
                note = LoanCategoryCodec.encodeCategoryAndSubcategoryTags("Custom gear", "custom_exp_studio_gear", null),
                currencyCode = "BDT"
            )
        ).map { db.transactionDao().insertTransaction(it) }

        // Seed legacy category budget on obsolete utilities category
        db.categoryBudgetDao().upsertCategoryBudget(
            CategoryBudgetEntity(categoryName = "exp_utilities_bills::BDT", limitAmount = 4_000.0)
        )

        // First migration run (force = true simulates upgrade from schema version < 2)
        val firstChanged = CategorySystemMigrator.migrateDatabaseAndPrefs(db, prefsRepo, force = true)
        assertTrue("First migration run must report changes", firstChanged)

        val migratedPrefs = prefsRepo.userPrefs.first()
        assertEquals(CategorySystemMigrator.CURRENT_SCHEMA_VERSION, migratedPrefs.categoryCatalogSchemaVersion)

        // Custom category is strictly preserved
        val keptCustom = migratedPrefs.managedCategoryOverrides.firstOrNull { it.id == "custom_exp_studio_gear" }
        assertNotNull(keptCustom)
        assertEquals("Studio Gear", keptCustom!!.en)
        assertEquals(listOf("Tripod"), keptCustom.subcategories.map { it.key })

        // Obsolete default IDs are removed so zero duplicate defaults appear
        val mergedExpenses = BuiltInCategoriesCatalog.orderedMergedFor(
            type = TransactionType.EXPENSE,
            overrides = migratedPrefs.managedCategoryOverrides,
            deletedIds = migratedPrefs.deletedCategoryIds,
            savedOrder = migratedPrefs.categoryOrderExpense,
            sortMode = CategorySortMode.CUSTOM
        )
        assertEquals(25, mergedExpenses.size) // 24 built-in + 1 custom
        assertTrue(mergedExpenses.none { it.id in CategorySystemMigrator.LEGACY_OBSOLETE_BUILTIN_IDS })

        // User-added subcategory ("Solar Battery") from obsolete exp_utilities_bills was carried over to exp_housing_rent
        val homeUtilities = mergedExpenses.first { it.id == "exp_housing_rent" }
        assertTrue(homeUtilities.subcategories.any { it.key == "Solar Battery" })

        // Orders migrated cleanly without obsolete IDs or duplicates
        assertEquals(
            listOf("custom_exp_studio_gear", "exp_housing_rent", "exp_donation_sadaqah", "exp_food_dining"),
            migratedPrefs.categoryOrderExpense
        )
        assertEquals(listOf("inc_salary"), migratedPrefs.categoryOrderIncome)
        assertEquals(listOf("trf_wallet"), migratedPrefs.categoryOrderTransfer)

        // Transactions preserved count, types, amounts, and remapped cleanly
        val migratedTxs = db.transactionDao().getAllTransactionsOnce().associateBy { it.id }
        assertEquals(txIds.size, migratedTxs.size)

        val elecTx = migratedTxs.getValue(txIds[0])
        assertEquals("exp_housing_rent", LoanCategoryCodec.parseAnyCategoryId(elecTx.note))
        assertEquals("Electricity Bill", elecTx.subcategory)
        assertEquals(1_200.0, elecTx.amount, 0.001)

        val wifiTx = migratedTxs.getValue(txIds[1])
        assertEquals("exp_mobile_internet", LoanCategoryCodec.parseAnyCategoryId(wifiTx.note))
        assertEquals("Wi-Fi Bill", wifiTx.subcategory)

        val bonusTx = migratedTxs.getValue(txIds[2])
        assertEquals("inc_salary", LoanCategoryCodec.parseAnyCategoryId(bonusTx.note))
        assertEquals("Bonus", bonusTx.subcategory)

        val lendTx = migratedTxs.getValue(txIds[3])
        assertEquals(LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID, LoanCategoryCodec.parseAnyCategoryId(lendTx.note))
        assertEquals("Lent", lendTx.subcategory)
        assertEquals(TransactionType.EXPENSE, lendTx.type) // Preserves wallet reversal math

        val customTx = migratedTxs.getValue(txIds[4])
        assertEquals("custom_exp_studio_gear", LoanCategoryCodec.parseAnyCategoryId(customTx.note))
        assertEquals("Tripod", customTx.subcategory)

        // Category budget remapped cleanly from exp_utilities_bills::BDT to RENT_UTILITIES::BDT
        val migratedBudgets = db.categoryBudgetDao().getAllCategoryBudgetsOnce()
        assertEquals(1, migratedBudgets.size)
        assertEquals("RENT_UTILITIES::BDT", migratedBudgets.first().categoryName)
        assertEquals(4_000.0, migratedBudgets.first().limitAmount, 0.001)

        // Second migration run MUST be a no-op (100% idempotent)
        val secondChanged = CategorySystemMigrator.migrateDatabaseAndPrefs(db, prefsRepo, force = false)
        assertFalse("Second migration run must be idempotent no-op", secondChanged)
        val secondForceChanged = CategorySystemMigrator.migrateDatabaseAndPrefs(db, prefsRepo, force = true)
        assertFalse("Forced second migration run must also detect zero changes", secondForceChanged)
        assertEquals(migratedPrefs, prefsRepo.userPrefs.first())
        assertEquals(migratedTxs.values.toList(), db.transactionDao().getAllTransactionsOnce())
    }

    @Test
    fun accountingTotals_excludeBorrowingLendingAndRepayments_whilePreservingWalletMathAndOrdinaryTotals() = runBlocking {
        val now = 1_770_000_000_000L
        val walletId = db.accountDao().insertAccount(
            AccountEntity(
                name = "Test Cash",
                type = AccountType.CASH,
                balance = 10_000.0,
                bankOrProvider = "Cash",
                colorArgb = 0xFF0F766EL,
                currencyCode = "BDT"
            )
        )

        // 1. Ordinary income: 50,000 (Salary & Allowances) + 5,000 (Investment Income) = 55,000
        assertTrue(
            financeRepo.addTransaction(
                title = "Monthly Salary",
                amount = 50_000.0,
                type = TransactionType.INCOME,
                category = ExpenseCategory.SALARY_INCOME,
                subcategory = "Monthly Salary",
                accountId = walletId,
                note = LoanCategoryCodec.encodeCategoryAndSubcategoryTags("", "inc_salary", null),
                timestamp = now - 60_000L
            )
        )
        assertTrue(
            financeRepo.addTransaction(
                title = "Dividend",
                amount = 5_000.0,
                type = TransactionType.INCOME,
                category = ExpenseCategory.SALARY_INCOME,
                subcategory = "Share Dividend",
                accountId = walletId,
                note = LoanCategoryCodec.encodeCategoryAndSubcategoryTags("", InvestmentReturnCodec.INVESTMENT_RETURN_CATEGORY_ID, null),
                timestamp = now - 50_000L
            )
        )

        // 2. Borrowing / Loan Received (MUST NOT count as ordinary income, MUST credit wallet)
        assertTrue(
            financeRepo.addTransaction(
                title = "Dummy Bank",
                amount = 20_000.0,
                type = TransactionType.INCOME,
                category = ExpenseCategory.OTHER,
                subcategory = "Bank Loan",
                accountId = walletId,
                note = LoanCategoryCodec.encodeCategoryAndSubcategoryTags("Disbursed", LoanCategoryCodec.LOAN_RECEIVED_TRANSFER_CATEGORY_ID, null),
                timestamp = now - 40_000L
            )
        )
        assertTrue(
            financeRepo.addTransaction(
                title = "Dummy Friend A",
                amount = 4_000.0,
                type = TransactionType.INCOME,
                category = ExpenseCategory.OTHER,
                subcategory = "Borrowed",
                accountId = walletId,
                note = LoanCategoryCodec.encodeCategoryAndSubcategoryTags("", LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID, null),
                timestamp = now - 35_000L
            )
        )
        assertTrue(
            financeRepo.addTransaction(
                title = "Dummy Friend B",
                amount = 2_000.0,
                type = TransactionType.INCOME,
                category = ExpenseCategory.OTHER,
                subcategory = "Loan Returned",
                accountId = walletId,
                note = LoanCategoryCodec.encodeCategoryAndSubcategoryTags("", LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID, null),
                timestamp = now - 30_000L
            )
        )

        // 3. Ordinary expenses: 1,500 (Food & Dining) + 3,500 (Loan & Installments EMI) = 5,000
        assertTrue(
            financeRepo.addTransaction(
                title = "Dinner",
                amount = 1_500.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.FOOD_DINING,
                subcategory = "Restaurant",
                accountId = walletId,
                note = LoanCategoryCodec.encodeCategoryAndSubcategoryTags("", "exp_food_dining", null),
                timestamp = now - 25_000L
            )
        )
        assertTrue(
            financeRepo.addTransaction(
                title = "Car EMI",
                amount = 3_500.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.OTHER,
                subcategory = "Car",
                accountId = walletId,
                note = LoanCategoryCodec.encodeCategoryAndSubcategoryTags("", "exp_loan_installments", null),
                timestamp = now - 20_000L
            )
        )

        // 4. Lending & Debt Repayment (MUST NOT count as ordinary expense, MUST deduct wallet)
        assertTrue(
            financeRepo.addTransaction(
                title = "Dummy Friend C",
                amount = 6_000.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.OTHER,
                subcategory = "Lent",
                accountId = walletId,
                note = LoanCategoryCodec.encodeCategoryAndSubcategoryTags("", LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID, null),
                timestamp = now - 15_000L
            )
        )
        assertTrue(
            financeRepo.addTransaction(
                title = "Dummy Friend A",
                amount = 3_000.0,
                type = TransactionType.EXPENSE,
                category = ExpenseCategory.OTHER,
                subcategory = "Debt Repaid",
                accountId = walletId,
                note = LoanCategoryCodec.encodeCategoryAndSubcategoryTags("", LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID, null),
                timestamp = now - 10_000L
            )
        )

        // Verify wallet balance math includes EVERY inflow and outflow:
        // 10,000 + (50,000 + 5,000 + 20,000 + 4,000 + 2,000) - (1,500 + 3,500 + 6,000 + 3,000) = 77,000
        val wallet = db.accountDao().getAccountById(walletId)!!
        assertEquals(77_000.0, wallet.balance, 0.001)

        val allTxs = db.transactionDao().getAllTransactionsOnce()
        val allLoans = db.loanDao().getAllLoansOnce()
        val prefs = UserPrefs(mainCurrencyCode = "BDT", monthlyBudgetsByCurrency = mapOf("BDT" to 20_000.0), language = AppLanguage.EN)

        // Verify single-source-of-truth accounting filters
        val ordinaryIncomeTotal = allTxs
            .filter { LoanCategoryCodec.countsAsOrdinaryIncome(it, prefs, allLoans) }
            .sumOf { it.amount }
        val ordinaryExpenseTotal = allTxs
            .filter { LoanCategoryCodec.countsAsOrdinaryExpense(it, prefs, allLoans) }
            .sumOf { it.amount }
        assertEquals(55_000.0, ordinaryIncomeTotal, 0.001)
        assertEquals(5_000.0, ordinaryExpenseTotal, 0.001)

        // Verify MultiCurrencyBudgetStreakCalculator excludes lending/debt repayment from budget spent
        val budgetSummaries = MultiCurrencyBudgetStreakCalculator.computeBudgetSummaries(
            activeCurrencyCodes = listOf("BDT"),
            prefs = prefs,
            monthTransactions = allTxs,
            loans = allLoans
        )
        assertEquals(1, budgetSummaries.size)
        assertEquals(5_000.0, budgetSummaries.first().spentThisMonth, 0.001)

        // Verify MonthlyReportExporter excludes borrowing/lending/debt repayment from income/expense totals
        val reportPayload = MonthlyReportExporter.buildReportPayload(
            state = MainUiState(
                accounts = listOf(wallet),
                transactions = allTxs,
                loans = allLoans,
                prefs = prefs
            ),
            periodType = ReportPeriodType.MONTHLY,
            nowMillis = now
        )
        assertEquals(55_000.0, reportPayload.totalIncome, 0.001)
        assertEquals(5_000.0, reportPayload.totalExpense, 0.001)
    }
}
