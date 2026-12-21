package com.example

import android.app.Application
import android.os.Looper
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.example.core.GoogleAccountProfile
import com.example.data.firebase.CloudCentralStoreSnapshot
import com.example.data.firebase.FirestoreAccountRecord
import com.example.data.firebase.FirestoreCategoryBudgetRecord
import com.example.data.firebase.FirestoreLoanRecord
import com.example.data.firebase.FirestoreManagedCategoryRecord
import com.example.data.firebase.FirestorePayloadMapper
import com.example.data.firebase.FirestoreReconcileMerger
import com.example.data.firebase.FirestoreSavingsGoalRecord
import com.example.data.firebase.FirestoreSyncFailureItem
import com.example.data.firebase.FirestoreSyncGateway
import com.example.data.firebase.FirestoreTransactionRecord
import com.example.data.firebase.FirestoreUserProfile
import com.example.data.firebase.LocalCentralStoreSnapshot
import com.example.data.firebase.OperationType
import com.example.data.firebase.SyncConnectivityProvider
import com.example.data.firebase.handleFirestoreError
import com.example.data.local.AccountEntity
import com.example.data.local.AppDatabase
import com.example.data.local.LoanEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.AccountType
import com.example.data.model.AppColourTheme
import com.example.data.model.AppThemeMode
import com.example.data.model.AuthMode
import com.example.data.model.ExpenseCategory
import com.example.data.model.LoanType
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.SubcategoryOption
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.notifications.NotificationCategory
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay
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
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LogoutSafeguardAndGuestIsolationRobolectricTest {

    private lateinit var app: Application
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var db: AppDatabase
    private val viewModelStores = mutableListOf<ViewModelStore>()

    private fun createViewModel(): MainViewModel {
        val store = ViewModelStore()
        viewModelStores += store
        val provider = ViewModelProvider(
            store,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(app) as T
            }
        )
        return provider[MainViewModel::class.java].also {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }
    }

    @Before
    fun setUp() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        prefsRepo = UserPreferencesRepository(app)
        db = AppDatabase.getInstance(app)
        db.transactionDao().deleteAllTransactions()
        db.accountDao().deleteAllAccounts()
        db.savingsGoalDao().deleteAllGoals()
        db.loanDao().deleteAllLoans()
        db.categoryBudgetDao().deleteAllCategoryBudgets()
        prefsRepo.clearAllPersonalData(returnToWelcome = true)
        prefsRepo.setLanguage(AppLanguage.EN)
    }

    @After
    fun tearDown() = runBlocking {
        viewModelStores.forEach { it.clear() }
        viewModelStores.clear()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        prefsRepo.clearAllPersonalData(returnToWelcome = true)
    }

    private suspend fun awaitCondition(timeoutMillis: Long = 5_000L, predicate: suspend () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return true
            delay(25L)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        return predicate()
    }

    /**
     * In-memory Firestore simulation backed by the real FirestoreReconcileMerger and
     * FirestorePayloadMapper.hydrateCloudProfileIntoPrefs so full round-trip push -> wipe -> restore
     * is exercised end-to-end without requiring network access.
     */
    private inner class InMemoryCloudGateway(
        var uid: String? = "uid_google_shariful",
        val failPushes: AtomicBoolean = AtomicBoolean(false),
        var failureMessage: String = "Simulated Firestore write failure"
    ) : FirestoreSyncGateway {
        val pushCount = AtomicInteger(0)
        val reconcileCount = AtomicInteger(0)

        var cloudAccounts: List<FirestoreAccountRecord> = emptyList()
        var cloudTransactions: List<FirestoreTransactionRecord> = emptyList()
        var cloudGoals: List<FirestoreSavingsGoalRecord> = emptyList()
        var cloudLoans: List<FirestoreLoanRecord> = emptyList()
        var cloudBudgets: List<FirestoreCategoryBudgetRecord> = emptyList()
        var cloudCategories: List<FirestoreManagedCategoryRecord> = emptyList()
        var cloudProfile: FirestoreUserProfile? = null

        override fun currentAuthenticatedUid(): String? = uid

        override suspend fun pushSnapshot(): Result<Unit> {
            pushCount.incrementAndGet()
            if (failPushes.get()) {
                return Result.failure(RuntimeException(failureMessage))
            }
            val currentPrefs = prefsRepo.userPrefs.first()
            val accounts = db.accountDao().getAllAccountsOnce()
            val orderIndexMap = currentPrefs.accountOrder.withIndex().associate { (i, id) -> id to i }
            cloudAccounts = accounts.mapIndexed { idx, acc ->
                FirestoreAccountRecord(
                    userId = uid.orEmpty(),
                    localId = acc.id,
                    name = acc.name,
                    type = acc.type.name,
                    balance = acc.balance,
                    creditLimit = acc.creditLimit,
                    bankOrProvider = acc.bankOrProvider,
                    accountSubtype = acc.accountSubtype,
                    cardNetwork = acc.cardNetwork,
                    accountNumberLast4 = acc.accountNumberLast4,
                    colorArgb = acc.colorArgb,
                    cardPattern = acc.cardPattern,
                    currencyCode = acc.currencyCode,
                    multiCurrency = acc.isMultiCurrency,
                    secondaryCurrencyCode = acc.secondaryCurrencyCode,
                    secondaryBalance = acc.secondaryBalance,
                    secondaryCreditLimit = acc.secondaryCreditLimit,
                    sortOrder = orderIndexMap[acc.id] ?: (currentPrefs.accountOrder.size + idx),
                    localCreatedAtMillis = acc.createdAt
                )
            }
            cloudTransactions = db.transactionDao().getAllTransactionsOnce().map { tx ->
                FirestoreTransactionRecord(
                    userId = uid.orEmpty(),
                    localId = tx.id,
                    title = tx.title,
                    amount = tx.amount,
                    type = tx.type.name,
                    category = tx.category.name,
                    subcategory = tx.subcategory,
                    accountLocalId = tx.accountId,
                    toAccountLocalId = tx.toAccountId,
                    note = tx.note,
                    currencyCode = tx.currencyCode,
                    timestampMillis = tx.timestamp
                )
            }
            cloudGoals = db.savingsGoalDao().getAllGoalsOnce().map { g ->
                FirestoreSavingsGoalRecord(
                    userId = uid.orEmpty(),
                    localId = g.id,
                    name = g.name,
                    targetAmount = g.targetAmount,
                    savedAmount = g.savedAmount,
                    dueDateMillis = g.dueDateMillis,
                    colorArgb = g.colorArgb,
                    currencyCode = g.currencyCode,
                    localCreatedAtMillis = g.createdAt
                )
            }
            cloudLoans = db.loanDao().getAllLoansOnce().map { l ->
                FirestoreLoanRecord(
                    userId = uid.orEmpty(),
                    localId = l.id,
                    personName = l.personName,
                    loanType = l.loanType.name,
                    totalAmount = l.totalAmount,
                    paidAmount = l.paidAmount,
                    note = l.note,
                    dueDateMillis = l.dueDateMillis,
                    currencyCode = l.currencyCode,
                    localCreatedAtMillis = l.createdAt
                )
            }
            cloudBudgets = db.categoryBudgetDao().getAllCategoryBudgetsOnce().map { b ->
                FirestoreCategoryBudgetRecord(
                    userId = uid.orEmpty(),
                    categoryName = b.categoryName,
                    limitAmount = b.limitAmount
                )
            }
            cloudCategories = currentPrefs.managedCategoryOverrides.mapIndexed { idx, cat ->
                val orderList = currentPrefs.categoryOrderFor(cat.type)
                val resolvedOrder = orderList.indexOf(cat.id).takeIf { it >= 0 } ?: idx
                FirestoreManagedCategoryRecord(
                    userId = uid.orEmpty(),
                    categoryId = cat.id,
                    type = cat.type.name,
                    en = cat.en,
                    bn = cat.bn,
                    colorArgb = cat.accentColor.value.toLong(),
                    iconKey = cat.iconKey,
                    builtIn = cat.isBuiltIn,
                    active = cat.isActive,
                    legacyCategory = cat.legacyCategory?.name,
                    sortOrder = resolvedOrder,
                    subcategories = cat.subcategories.map { s ->
                        mapOf("key" to s.key, "en" to s.en, "bn" to s.bn)
                    }
                )
            }
            val map = FirestorePayloadMapper.profileUpdateMap(currentPrefs)
            cloudProfile = FirestoreUserProfile(
                userId = uid.orEmpty(),
                displayName = map["displayName"] as? String ?: "",
                userCountryCode = map["userCountryCode"] as? String ?: "BD",
                mainCurrencyCode = map["mainCurrencyCode"] as? String ?: "BDT",
                secondaryCurrencyCode = map["secondaryCurrencyCode"] as? String ?: "",
                monthlyBudget = (map["monthlyBudget"] as? Number)?.toDouble() ?: 0.0,
                monthlyBudgetsByCurrency = @Suppress("UNCHECKED_CAST") (map["monthlyBudgetsByCurrency"] as? Map<String, Any>),
                accountOrder = @Suppress("UNCHECKED_CAST") (map["accountOrder"] as? List<Long>),
                categoryOrderExpense = @Suppress("UNCHECKED_CAST") (map["categoryOrderExpense"] as? List<String>),
                categoryOrderIncome = @Suppress("UNCHECKED_CAST") (map["categoryOrderIncome"] as? List<String>),
                categoryOrderTransfer = @Suppress("UNCHECKED_CAST") (map["categoryOrderTransfer"] as? List<String>),
                categorySortMode = map["categorySortMode"] as? String,
                deletedCategoryIds = @Suppress("UNCHECKED_CAST") (map["deletedCategoryIds"] as? List<String>),
                homeSectionOrder = @Suppress("UNCHECKED_CAST") (map["homeSectionOrder"] as? List<String>),
                hiddenHomeSections = @Suppress("UNCHECKED_CAST") (map["hiddenHomeSections"] as? List<String>),
                homeLayoutStyle = map["homeLayoutStyle"] as? String,
                languageCode = map["languageCode"] as? String,
                themeMode = map["themeMode"] as? String,
                colourTheme = map["colourTheme"] as? String,
                customThemeColorArgb = map["customThemeColorArgb"] as? Long,
                customAvatarId = map["customAvatarId"] as? String,
                hideBalances = map["hideBalances"] as? Boolean,
                enableSubcategories = map["enableSubcategories"] as? Boolean
            )
            return Result.success(Unit)
        }

        override suspend fun deleteDocumentByPathKey(docPathKey: String): Result<Unit> {
            return if (failPushes.get()) Result.failure(RuntimeException(failureMessage)) else Result.success(Unit)
        }

        override suspend fun reconcileOnSignIn(pendingDeleteKeys: Set<String>): Result<Int> {
            reconcileCount.incrementAndGet()
            val currentPrefs = prefsRepo.userPrefs.first()
            val localSnapshot = LocalCentralStoreSnapshot(
                accounts = db.accountDao().getAllAccountsOnce(),
                transactions = db.transactionDao().getAllTransactionsOnce(),
                goals = db.savingsGoalDao().getAllGoalsOnce(),
                loans = db.loanDao().getAllLoansOnce(),
                categoryBudgets = db.categoryBudgetDao().getAllCategoryBudgetsOnce(),
                prefs = currentPrefs
            )
            val cloudSnapshot = CloudCentralStoreSnapshot(
                accounts = cloudAccounts,
                transactions = cloudTransactions,
                goals = cloudGoals,
                loans = cloudLoans,
                categoryBudgets = cloudBudgets,
                categories = cloudCategories,
                profile = cloudProfile
            )
            val merged = FirestoreReconcileMerger.merge(
                local = localSnapshot,
                cloud = cloudSnapshot,
                pendingDeleteKeys = pendingDeleteKeys
            )
            db.withTransaction {
                if (merged.accountsToInsert.isNotEmpty()) db.accountDao().insertAccounts(merged.accountsToInsert)
                if (merged.transactionsToInsert.isNotEmpty()) db.transactionDao().insertTransactions(merged.transactionsToInsert)
                if (merged.goalsToInsert.isNotEmpty()) db.savingsGoalDao().insertGoals(merged.goalsToInsert)
                if (merged.loansToInsert.isNotEmpty()) db.loanDao().insertLoans(merged.loansToInsert)
                if (merged.budgetsToInsert.isNotEmpty()) db.categoryBudgetDao().insertCategoryBudgets(merged.budgetsToInsert)
            }
            if (merged.shouldHydrateFullProfile) {
                FirestorePayloadMapper.hydrateCloudProfileIntoPrefs(
                    prefsRepo = prefsRepo,
                    cloudProfile = cloudProfile,
                    cloudCategories = cloudCategories,
                    cloudAccounts = cloudAccounts,
                    fallbackDisplayName = currentPrefs.userName
                )
            } else {
                pushSnapshot()
            }
            return Result.success(merged.importedCloudItemCount)
        }
    }

    @Test
    fun googleLogout_flushesToCloudFirst_wipesAllLocalPersonalData_andReSignInRestoresEverythingExactly() = runBlocking {
        prefsRepo.linkGoogleAccount("Shariful Islam", "shariful@example.com", "https://example.com/photo.jpg")
        val vm = createViewModel()
        val gateway = InMemoryCloudGateway()
        vm.configureCentralSyncForTesting(
            gateway = gateway,
            connectivity = SyncConnectivityProvider { true },
            debounceMillis = 60_000L // large debounce so logout MUST explicitly flush pending data!
        )

        // Populate rich personal data & customizations: cards with colors/patterns, order, tx, goals, loans, budgets, categories/subcategories, profile prefs
        val acc1Id = db.accountDao().insertAccount(
            AccountEntity(
                name = "TRUST Salary",
                type = AccountType.DEBIT_BANK,
                balance = 75_000.0,
                bankOrProvider = "Trust Bank",
                colorArgb = 0xFF0F766EL,
                currencyCode = "BDT",
                cardPattern = "islamic_geo"
            )
        )
        val acc2Id = db.accountDao().insertAccount(
            AccountEntity(
                name = "DBBL Prepaid Card",
                type = AccountType.PREPAID_CARD,
                balance = 12_500.0,
                bankOrProvider = "Dutch-Bangla Bank",
                colorArgb = 0xFF7C3AEDL,
                currencyCode = "BDT",
                cardPattern = "ocean_wave",
                isMultiCurrency = true,
                secondaryCurrencyCode = "USD",
                secondaryBalance = 320.0
            )
        )
        vm.updateAccountOrder(listOf(acc2Id, acc1Id))
        vm.addTransaction(
            title = "Supermarket",
            amount = 2_400.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.GROCERIES,
            accountId = acc1Id
        )
        db.savingsGoalDao().insertGoal(
            SavingsGoalEntity(name = "Hajj Fund", targetAmount = 500_000.0, savedAmount = 150_000.0, colorArgb = 0xFF10B981L, currencyCode = "BDT")
        )
        db.loanDao().insertLoan(
            LoanEntity(personName = "Rahim", loanType = LoanType.OWED_TO_ME, totalAmount = 15_000.0, currencyCode = "BDT")
        )
        vm.upsertCategoryBudget(ExpenseCategory.GROCERIES, 18_000.0, "BDT")
        val customCat = ManagedCategoryItem(
            id = "custom_exp_family",
            type = TransactionType.EXPENSE,
            en = "Family Support",
            bn = "পারিবারিক সহায়তা",
            accentColor = Color(0xFFE11D48L),
            iconKey = "favorite",
            isBuiltIn = false,
            isActive = true,
            subcategories = listOf(SubcategoryOption("parents", "Parents", "মা-বাবা")),
            sortOrder = 0
        )
        vm.upsertManagedCategory(customCat)
        vm.updateDisplayName("Shariful Custom")
        vm.setUserCountry("KW")
        vm.setMainCurrency("KWD")
        vm.setSecondaryCurrency("BDT")
        vm.updateCurrencyMonthlyBudget("KWD", 450.0)
        vm.setThemeMode(AppThemeMode.DARK)
        vm.setCustomThemeColor(0xFF9333EAL)
        vm.selectPresetAvatar("preset:emerald_crown")
        vm.setPrivacyBalances(true)

        assertTrue(
            awaitCondition {
                val p = prefsRepo.userPrefs.first()
                p.userName == "Shariful Custom" &&
                    p.accountOrder == listOf(acc2Id, acc1Id) &&
                    p.managedCategoryOverrides.any { it.id == "custom_exp_family" } &&
                    p.googleCustomAvatarUrl == "preset:emerald_crown" &&
                    p.hideBalances
            }
        )

        // Trigger Google logout: must flush pending changes to cloud FIRST, then wipe local personal data.
        vm.logOut()

        val loggedOutAndWiped = awaitCondition(timeoutMillis = 4_000L) {
            val p = prefsRepo.userPrefs.first()
            !p.hasCompletedWelcome &&
                p.authMode == AuthMode.GUEST &&
                db.accountDao().getAllAccountsOnce().isEmpty()
        }
        assertTrue("Online logout should flush and then clear local data", loggedOutAndWiped)
        assertTrue("Flush must have pushed to Firestore before wiping", gateway.pushCount.get() >= 1)
        assertEquals("Cloud must safely hold both accounts", 2, gateway.cloudAccounts.size)
        assertEquals("Cloud must hold transaction", 1, gateway.cloudTransactions.size)
        assertEquals("Cloud must hold goal", 1, gateway.cloudGoals.size)
        assertEquals("Cloud must hold loan", 1, gateway.cloudLoans.size)
        assertEquals("Cloud must hold custom category", 1, gateway.cloudCategories.size)

        // Verify ALL local personal data was wiped from the phone
        assertTrue(db.accountDao().getAllAccountsOnce().isEmpty())
        assertTrue(db.transactionDao().getAllTransactionsOnce().isEmpty())
        assertTrue(db.savingsGoalDao().getAllGoalsOnce().isEmpty())
        assertTrue(db.loanDao().getAllLoansOnce().isEmpty())
        assertTrue(db.categoryBudgetDao().getAllCategoryBudgetsOnce().isEmpty())
        val wipedPrefs = prefsRepo.userPrefs.first()
        assertEquals("", wipedPrefs.userName)
        assertEquals("", wipedPrefs.userEmail)
        assertEquals("", wipedPrefs.googleCustomAvatarUrl)
        assertTrue(wipedPrefs.accountOrder.isEmpty())
        assertTrue(wipedPrefs.managedCategoryOverrides.isEmpty())
        assertTrue(wipedPrefs.monthlyBudgetsByCurrency.isEmpty())
        assertEquals(AppThemeMode.LIGHT, wipedPrefs.themeMode)
        assertEquals(AppColourTheme.SKY_CYAN, wipedPrefs.colourTheme)
        assertFalse(wipedPrefs.hideBalances)

        // Sign back in with the SAME Google account -> everything restores exactly as customized!
        vm.linkGoogleProfile(
            GoogleAccountProfile(
                displayName = "Shariful Islam",
                email = "shariful@example.com",
                avatarUrl = "https://example.com/photo.jpg"
            )
        )

        val restored = awaitCondition(timeoutMillis = 4_000L) {
            val p = prefsRepo.userPrefs.first()
            gateway.reconcileCount.get() >= 1 &&
                db.accountDao().getAllAccountsOnce().size == 2 &&
                p.userName == "Shariful Custom"
        }
        assertTrue("Re-signing in must restore cloud data & customizations", restored)

        val restoredAccounts = db.accountDao().getAllAccountsOnce().associateBy { it.name }
        val restoredTrust = restoredAccounts["TRUST Salary"]
        val restoredPrepaid = restoredAccounts["DBBL Prepaid Card"]
        assertNotNull(restoredTrust)
        assertEquals("islamic_geo", restoredTrust!!.cardPattern)
        assertEquals(0xFF0F766EL, restoredTrust.colorArgb)
        assertNotNull(restoredPrepaid)
        assertEquals("ocean_wave", restoredPrepaid!!.cardPattern)
        assertEquals(0xFF7C3AEDL, restoredPrepaid.colorArgb)
        assertTrue(restoredPrepaid.isMultiCurrency)
        assertEquals("USD", restoredPrepaid.secondaryCurrencyCode)
        assertEquals(320.0, restoredPrepaid.secondaryBalance, 0.01)

        assertEquals(1, db.transactionDao().getAllTransactionsOnce().size)
        assertEquals("Supermarket", db.transactionDao().getAllTransactionsOnce().first().title)
        assertEquals(1, db.savingsGoalDao().getAllGoalsOnce().size)
        assertEquals("Hajj Fund", db.savingsGoalDao().getAllGoalsOnce().first().name)
        assertEquals(1, db.loanDao().getAllLoansOnce().size)
        assertEquals("Rahim", db.loanDao().getAllLoansOnce().first().personName)
        assertEquals(1, db.categoryBudgetDao().getAllCategoryBudgetsOnce().size)

        val restoredPrefs = prefsRepo.userPrefs.first()
        assertEquals(listOf(acc2Id, acc1Id), restoredPrefs.accountOrder)
        assertEquals("Shariful Custom", restoredPrefs.userName)
        assertEquals("KW", restoredPrefs.userCountryCode)
        assertEquals("KWD", restoredPrefs.mainCurrencyCode)
        assertEquals("BDT", restoredPrefs.secondaryCurrencyCode)
        assertEquals(450.0, restoredPrefs.monthlyBudgetsByCurrency["KWD"] ?: 0.0, 0.01)
        assertEquals(AppThemeMode.DARK, restoredPrefs.themeMode)
        assertEquals(AppColourTheme.CUSTOM, restoredPrefs.colourTheme)
        assertEquals(0xFF9333EAL, restoredPrefs.customThemeColorArgb)
        assertEquals("preset:emerald_crown", restoredPrefs.googleCustomAvatarUrl)
        assertTrue(restoredPrefs.hideBalances)
        val restoredCat = restoredPrefs.managedCategoryOverrides.firstOrNull { it.id == "custom_exp_family" }
        assertNotNull(restoredCat)
        assertEquals("parents", restoredCat!!.subcategories.firstOrNull()?.key)
    }

    @Test
    fun googleLogout_whenOfflineOrSyncFails_warnsAndDoesNotSilentlyWipeLocalPersonalData() = runBlocking {
        prefsRepo.linkGoogleAccount("Shariful Islam", "shariful@example.com", "")
        val vm = createViewModel()
        val isOnline = AtomicBoolean(false)
        val gateway = InMemoryCloudGateway()
        vm.configureCentralSyncForTesting(
            gateway = gateway,
            connectivity = SyncConnectivityProvider { isOnline.get() },
            debounceMillis = 60_000L
        )

        val accId = db.accountDao().insertAccount(
            AccountEntity(
                name = "KFH Salary",
                type = AccountType.DEBIT_BANK,
                balance = 900.0,
                bankOrProvider = "KFH",
                colorArgb = 0xFF0284C7L,
                currencyCode = "KWD",
                cardPattern = "islamic_geo"
            )
        )
        vm.addTransaction(
            title = "Offline Dinner",
            amount = 12.5,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.FOOD_DINING,
            accountId = accId
        )
        assertTrue(awaitCondition { db.transactionDao().getAllTransactionsOnce().size == 1 })

        // Attempt logout while OFFLINE -> must warn and NOT wipe, and show what/how many items are pending!
        vm.logOut()

        val warningShown = awaitCondition(timeoutMillis = 3_000L) {
            vm.logoutGuardState.value.showWarningDialog && vm.logoutGuardState.value.isOfflineReason
        }
        assertTrue("Offline logout must show safeguard warning", warningShown)
        val offlineState = vm.logoutGuardState.value
        assertEquals(1, offlineState.pendingSummary.accountsCount)
        assertEquals(1, offlineState.pendingSummary.transactionsCount)
        assertTrue(
            "Pending breakdown must report accounts & transactions",
            offlineState.pendingSummary.formatBreakdown(isBangla = false).contains("1 account") &&
                offlineState.pendingSummary.formatBreakdown(isBangla = false).contains("1 transaction")
        )
        assertTrue("Real offline reason must be populated", offlineState.errorDetail.contains("offline", ignoreCase = true))
        assertTrue(
            "Offline logout block must also report friendly SYNC_PROBLEM warning in notifications inbox",
            awaitCondition {
                vm.uiState.value.smartAlerts.any {
                    it.id == MainViewModel.BG_TASK_FIRESTORE_SYNC_ID &&
                        it.category == NotificationCategory.SYNC_PROBLEM &&
                        it.isWarning &&
                        !it.title.contains("Firebase", ignoreCase = true) &&
                        !it.subtitle.contains("Firebase", ignoreCase = true)
                }
            }
        )

        // Verify local personal data & Google session are 100% untouched!
        assertEquals(AuthMode.GOOGLE, prefsRepo.userPrefs.first().authMode)
        assertTrue(prefsRepo.userPrefs.first().hasCompletedWelcome)
        assertTrue("Pending sync flag must stay persisted on disk", prefsRepo.userPrefs.first().firestorePendingSync)
        assertEquals(1, db.accountDao().getAllAccountsOnce().size)
        assertEquals(1, db.transactionDao().getAllTransactionsOnce().size)
        assertEquals(0, gateway.pushCount.get())

        // Now go online, but simulate a Firestore write failure with structured JSON error -> still must NOT wipe, and must report the real error cleanly!
        isOnline.set(true)
        gateway.failPushes.set(true)
        gateway.failureMessage = """{"error":"PERMISSION_DENIED: Missing or insufficient permissions","operationType":"write","path":"users/uid_google_shariful"}"""
        vm.retryLogoutAfterSync()

        val failureWarningShown = awaitCondition(timeoutMillis = 3_000L) {
            !vm.logoutGuardState.value.isSyncingBeforeLogout &&
                vm.logoutGuardState.value.showWarningDialog &&
                !vm.logoutGuardState.value.isOfflineReason &&
                vm.logoutGuardState.value.retryAttemptCount == 1
        }
        assertTrue("Failed sync before logout must warn and block wipe", failureWarningShown)
        val failState = vm.logoutGuardState.value
        assertTrue("Real Firestore error must be extracted cleanly", failState.errorDetail.contains("PERMISSION_DENIED"))
        assertFalse("Raw JSON wrapper must not leak to user error text", failState.errorDetail.startsWith("{"))
        assertTrue("Retry feedback must report failed retry with real error", failState.retryFeedbackMessage.contains("Retry #1 failed"))
        assertEquals(AuthMode.GOOGLE, prefsRepo.userPrefs.first().authMode)
        assertEquals(1, db.accountDao().getAllAccountsOnce().size)
        assertEquals(1, db.transactionDao().getAllTransactionsOnce().size)

        // Now Firestore succeeds -> retry flushes, clears pending, reports success, and wipes local personal data cleanly!
        gateway.failPushes.set(false)
        vm.retryLogoutAfterSync()

        val completedAfterConfirmedSync = awaitCondition(timeoutMillis = 3_000L) {
            !vm.logoutGuardState.value.showWarningDialog &&
                !prefsRepo.userPrefs.first().hasCompletedWelcome &&
                !prefsRepo.userPrefs.first().firestorePendingSync &&
                db.accountDao().getAllAccountsOnce().isEmpty()
        }
        assertTrue("Logout must proceed and wipe local data once sync is confirmed", completedAfterConfirmedSync)
        assertNotNull("Confirmed sync retry should emit success status notice", vm.logoutSyncStatusNotice.value)
        assertEquals("Cloud must contain flushed offline transaction", 1, gateway.cloudTransactions.size)
        assertEquals("Offline Dinner", gateway.cloudTransactions.first().title)
    }

    @Test
    fun googleLogout_whenFirebaseAuthSessionMissing_flagsSessionRecovery_andCompletesOnceRestored() = runBlocking {
        prefsRepo.linkGoogleAccount("User One", "user.one@example.com", "")
        val vm = createViewModel()
        val gateway = InMemoryCloudGateway(uid = null)
        vm.configureCentralSyncForTesting(
            gateway = gateway,
            connectivity = SyncConnectivityProvider { true },
            debounceMillis = 60_000L
        )

        val accId = db.accountDao().insertAccount(
            AccountEntity(
                name = "Main Wallet",
                type = AccountType.CASH,
                balance = 450.0,
                bankOrProvider = "Cash",
                colorArgb = 0xFF0284C7L,
                currencyCode = "BDT"
            )
        )
        vm.addTransaction(
            title = "Pending Lunch",
            amount = 120.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.FOOD_DINING,
            accountId = accId
        )
        assertTrue(awaitCondition { db.transactionDao().getAllTransactionsOnce().size == 1 })

        // Attempt logout while Firebase Auth UID is missing -> must block without wiping and flag isAuthSessionMissing!
        vm.logOut()
        val sessionBlocked = awaitCondition(timeoutMillis = 3_000L) {
            vm.logoutGuardState.value.showWarningDialog &&
                vm.logoutGuardState.value.isAuthSessionMissing
        }
        assertTrue("Missing Firebase Auth session must be flagged clearly", sessionBlocked)
        assertEquals(1, db.transactionDao().getAllTransactionsOnce().size)

        // Attempting recovery with a DIFFERENT Google email must be rejected safely without wiping!
        vm.recoverGoogleSessionAndRetryLogout(
            GoogleAccountProfile(
                displayName = "Other Person",
                email = "other@example.com",
                avatarUrl = "",
                firebaseUid = "uid_other"
            )
        )
        val mismatchReported = awaitCondition(timeoutMillis = 2_000L) {
            vm.logoutGuardState.value.showWarningDialog &&
                vm.logoutGuardState.value.errorDetail.contains("Different Google account", ignoreCase = true)
        }
        assertTrue("Wrong account recovery must be rejected without wiping local data", mismatchReported)
        assertEquals(1, db.transactionDao().getAllTransactionsOnce().size)

        // Recover with the SAME Google account session -> sync confirms, pending clears, local wiped, logout finishes!
        gateway.uid = "uid_user_one"
        vm.recoverGoogleSessionAndRetryLogout(
            GoogleAccountProfile(
                displayName = "User One",
                email = "user.one@example.com",
                avatarUrl = "",
                firebaseUid = "uid_user_one"
            )
        )
        val recoveredAndLoggedOut = awaitCondition(timeoutMillis = 3_000L) {
            !vm.logoutGuardState.value.showWarningDialog &&
                !prefsRepo.userPrefs.first().hasCompletedWelcome &&
                !prefsRepo.userPrefs.first().firestorePendingSync &&
                db.transactionDao().getAllTransactionsOnce().isEmpty()
        }
        assertTrue("Restored Google session must flush pending data and finish logout cleanly", recoveredAndLoggedOut)
        assertEquals(1, gateway.cloudTransactions.size)
        assertEquals("Pending Lunch", gateway.cloudTransactions.first().title)
    }

    @Test
    fun guestMode_startsEmptyWithFreshSetup_neverShowsGoogleData_andNeverMergesIntoGoogleOnSignIn() = runBlocking {
        // Pre-seed cloud for Shariful's Google account
        val vm = createViewModel()
        val gateway = InMemoryCloudGateway().apply {
            cloudAccounts = listOf(
                FirestoreAccountRecord(
                    userId = "uid_google_shariful",
                    localId = 1L,
                    name = "TRUST Salary",
                    type = AccountType.DEBIT_BANK.name,
                    balance = 60_000.0,
                    bankOrProvider = "Trust Bank",
                    colorArgb = 0xFF0284C7L,
                    cardPattern = "islamic_geo",
                    currencyCode = "BDT",
                    sortOrder = 0
                )
            )
            cloudTransactions = listOf(
                FirestoreTransactionRecord(
                    userId = "uid_google_shariful",
                    localId = 1L,
                    title = "Cloud Rent",
                    amount = 20_000.0,
                    type = TransactionType.EXPENSE.name,
                    category = ExpenseCategory.RENT_UTILITIES.name,
                    accountLocalId = 1L,
                    currencyCode = "BDT",
                    timestampMillis = 1_700_000_000_000L
                )
            )
            cloudProfile = FirestoreUserProfile(
                userId = "uid_google_shariful",
                displayName = "Shariful Cloud",
                userCountryCode = "BD",
                mainCurrencyCode = "BDT",
                accountOrder = listOf(1L),
                themeMode = AppThemeMode.DARK.name
            )
        }
        vm.configureCentralSyncForTesting(
            gateway = gateway,
            connectivity = SyncConnectivityProvider { true },
            debounceMillis = 40L
        )

        // First put some stale local data on disk, then enter Guest Mode via continueAsGuest:
        // Guest mode MUST start completely empty with fresh setup!
        db.accountDao().insertAccount(
            AccountEntity(
                name = "Stale Leftover Wallet",
                type = AccountType.CASH,
                balance = 9_999.0,
                bankOrProvider = "Cash",
                colorArgb = 0xFF10B981L,
                currencyCode = "BDT"
            )
        )
        prefsRepo.updateDisplayName("Stale Name")
        prefsRepo.setThemeMode(AppThemeMode.DARK)

        vm.continueAsGuest(AppLanguage.EN)

        val freshGuestReady = awaitCondition(timeoutMillis = 3_000L) {
            val p = prefsRepo.userPrefs.first()
            p.hasCompletedWelcome &&
                p.authMode == AuthMode.GUEST &&
                db.accountDao().getAllAccountsOnce().isEmpty() &&
                p.userName.isEmpty() &&
                p.themeMode == AppThemeMode.LIGHT
        }
        assertTrue("Guest mode must always start empty with fresh setup", freshGuestReady)

        // Now user creates Guest entries: must stay local-only and NEVER push to Firestore.
        val guestAccId = db.accountDao().insertAccount(
            AccountEntity(
                name = "Guest Cash Pocket",
                type = AccountType.CASH,
                balance = 500.0,
                bankOrProvider = "Cash",
                colorArgb = 0xFF10B981L,
                currencyCode = "BDT"
            )
        )
        vm.addTransaction(
            title = "Guest Tea",
            amount = 30.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.FOOD_DINING,
            accountId = guestAccId
        )
        vm.updateDisplayName("Guest Local User")
        assertTrue(awaitCondition { db.transactionDao().getAllTransactionsOnce().size == 1 })
        delay(200L)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals("Guest entries must never push to Firestore", 0, gateway.pushCount.get())

        // Now user signs in with Google from Guest Mode:
        // Guest entries MUST NOT merge into the Google account!
        vm.linkGoogleProfile(
            GoogleAccountProfile(
                displayName = "Shariful Islam",
                email = "shariful@example.com",
                avatarUrl = ""
            )
        )

        val googleRestoredCleanly = awaitCondition(timeoutMillis = 3_500L) {
            gateway.reconcileCount.get() >= 1 &&
                prefsRepo.userPrefs.first().authMode == AuthMode.GOOGLE &&
                db.accountDao().getAllAccountsOnce().any { it.name == "TRUST Salary" }
        }
        assertTrue("Google sign-in from Guest mode must restore Google cloud data", googleRestoredCleanly)

        val accountsAfterSignIn = db.accountDao().getAllAccountsOnce()
        val txsAfterSignIn = db.transactionDao().getAllTransactionsOnce()
        assertEquals(1, accountsAfterSignIn.size)
        assertEquals("TRUST Salary", accountsAfterSignIn.first().name)
        assertTrue("Guest account must NEVER merge into Google account", accountsAfterSignIn.none { it.name == "Guest Cash Pocket" })
        assertEquals(1, txsAfterSignIn.size)
        assertEquals("Cloud Rent", txsAfterSignIn.first().title)
        assertTrue("Guest transaction must NEVER merge into Google account", txsAfterSignIn.none { it.title == "Guest Tea" })
        assertTrue("Cloud must NEVER receive Guest account", gateway.cloudAccounts.none { it.name == "Guest Cash Pocket" })
        assertTrue("Cloud must NEVER receive Guest transaction", gateway.cloudTransactions.none { it.title == "Guest Tea" })
        assertEquals("Shariful Cloud", prefsRepo.userPrefs.first().userName)

        // Switching from Google to Offline Guest (unlinkGoogleAccount) must flush first, wipe Google data, and open fresh empty Guest mode!
        vm.unlinkGoogleAccount()
        val switchedToEmptyGuest = awaitCondition(timeoutMillis = 3_500L) {
            val p = prefsRepo.userPrefs.first()
            p.authMode == AuthMode.GUEST &&
                p.hasCompletedWelcome &&
                db.accountDao().getAllAccountsOnce().isEmpty() &&
                db.transactionDao().getAllTransactionsOnce().isEmpty() &&
                p.userName.isEmpty()
        }
        assertTrue("Switching to Offline Guest must wipe Google data and start empty", switchedToEmptyGuest)

        // Logging out of Guest Mode must also wipe local Guest data and return cleanly to WelcomeScreen.
        db.accountDao().insertAccount(
            AccountEntity(
                name = "Temp Guest Wallet",
                type = AccountType.CASH,
                balance = 250.0,
                bankOrProvider = "Cash",
                colorArgb = 0xFF10B981L,
                currencyCode = "BDT"
            )
        )
        vm.logOut()
        val guestLoggedOutCleanly = awaitCondition(timeoutMillis = 3_000L) {
            val p = prefsRepo.userPrefs.first()
            !p.hasCompletedWelcome &&
                p.authMode == AuthMode.GUEST &&
                db.accountDao().getAllAccountsOnce().isEmpty() &&
                p.userName.isEmpty()
        }
        assertTrue("Guest logout must wipe local session data and return to welcome", guestLoggedOutCleanly)
    }

    @Test
    fun syncFailureWithCollectionItemAttribution_surfacesInLogoutAndSyncStatusDialog_andRecoversOnRetry() = runBlocking {
        prefsRepo.linkGoogleAccount("Account Owner", "owner@example.com", "")
        val vm = createViewModel()
        val failWithPerItemError = AtomicBoolean(true)
        val baseGateway = InMemoryCloudGateway(uid = "uid_owner")
        val itemError = handleFirestoreError(
            error = RuntimeException("PERMISSION_DENIED: Missing or insufficient permissions"),
            operationType = OperationType.WRITE,
            path = "users/uid_owner/transactions/tx_1",
            collectionName = "transactions",
            itemLabel = "Coffee Shop",
            failedItems = listOf(
                FirestoreSyncFailureItem(
                    collection = "transactions",
                    docId = "tx_1",
                    itemLabel = "Coffee Shop",
                    errorCode = "PERMISSION_DENIED",
                    reason = "Missing or insufficient permissions"
                )
            )
        )
        val wrappingGateway = object : FirestoreSyncGateway {
            override fun currentAuthenticatedUid(): String? = baseGateway.currentAuthenticatedUid()
            override suspend fun pushSnapshot(): Result<Unit> {
                return if (failWithPerItemError.get()) {
                    Result.failure(itemError)
                } else {
                    baseGateway.pushSnapshot()
                }
            }
            override suspend fun deleteDocumentByPathKey(docPathKey: String): Result<Unit> =
                baseGateway.deleteDocumentByPathKey(docPathKey)
            override suspend fun reconcileOnSignIn(pendingDeleteKeys: Set<String>): Result<Int> =
                baseGateway.reconcileOnSignIn(pendingDeleteKeys)
        }
        vm.configureCentralSyncForTesting(
            gateway = wrappingGateway,
            connectivity = SyncConnectivityProvider { true },
            debounceMillis = 60_000L,
            retryBackoffScheduleMillis = listOf(10_000L)
        )

        val accId = db.accountDao().insertAccount(
            AccountEntity(
                name = "Primary Bank",
                type = AccountType.DEBIT_BANK,
                balance = 10_000.0,
                bankOrProvider = "Bank",
                colorArgb = 0xFF0284C7L,
                currencyCode = "BDT"
            )
        )
        vm.addTransaction(
            title = "Coffee Shop",
            amount = 350.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.FOOD_DINING,
            accountId = accId
        )
        assertTrue(awaitCondition { db.transactionDao().getAllTransactionsOnce().size == 1 })

        // Attempt logout -> must block and expose exact errorCode and failing collection/item
        vm.logOut()
        val blockedWithItem = awaitCondition(timeoutMillis = 3_000L) {
            vm.logoutGuardState.value.showWarningDialog &&
                vm.logoutGuardState.value.errorCode == "PERMISSION_DENIED" &&
                vm.logoutGuardState.value.failedItems.any { it.contains("transactions/tx_1 (Coffee Shop)") }
        }
        assertTrue("Logout warning must surface exact errorCode and failing collection/item", blockedWithItem)
        assertEquals(1, db.transactionDao().getAllTransactionsOnce().size)

        // Opening Sync Status dialog must also show the exact failing item and allow manual Retry Sync to succeed
        vm.dismissLogoutWarning()
        vm.openSyncStatusDialog()
        val dialogOpenedWithError = awaitCondition(timeoutMillis = 2_000L) {
            vm.syncStatusDialogState.value.visible &&
                vm.syncStatusDialogState.value.errorCode == "PERMISSION_DENIED" &&
                vm.syncStatusDialogState.value.failedItems.any { it.contains("transactions/tx_1 (Coffee Shop)") }
        }
        assertTrue("Sync Status dialog must show exact failing collection/item", dialogOpenedWithError)

        // Fix the failure and tap Retry Sync in Sync Status dialog -> confirms sync and clears pending flag
        failWithPerItemError.set(false)
        vm.retrySyncFromDialog()
        val syncDialogSucceeded = awaitCondition(timeoutMillis = 3_000L) {
            vm.syncStatusDialogState.value.syncSucceeded &&
                !prefsRepo.userPrefs.first().firestorePendingSync
        }
        assertTrue("Retry Sync from dialog must confirm sync and clear pending flag", syncDialogSucceeded)
        vm.dismissSyncStatusDialog()

        // Now logout succeeds cleanly, wipes local personal data, and preserves cloud snapshot
        vm.logOut()
        val loggedOutCleanly = awaitCondition(timeoutMillis = 3_000L) {
            !prefsRepo.userPrefs.first().hasCompletedWelcome &&
                db.accountDao().getAllAccountsOnce().isEmpty() &&
                db.transactionDao().getAllTransactionsOnce().isEmpty()
        }
        assertTrue("Logout must proceed cleanly after confirmed sync", loggedOutCleanly)
        assertEquals(1, baseGateway.cloudTransactions.size)
        assertEquals("Coffee Shop", baseGateway.cloudTransactions.first().title)
    }
}
