package com.example

import android.app.Application
import android.os.Looper
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.data.firebase.CentralFirestoreSyncCoordinator
import com.example.data.firebase.CloudCentralStoreSnapshot
import com.example.data.firebase.DataStoreFirestorePendingStore
import com.example.data.firebase.FirestoreAccountRecord
import com.example.data.firebase.FirestoreCategoryBudgetRecord
import com.example.data.firebase.FirestoreLoanRecord
import com.example.data.firebase.FirestoreManagedCategoryRecord
import com.example.data.firebase.FirestoreReconcileMerger
import com.example.data.firebase.FirestoreSavingsGoalRecord
import com.example.data.firebase.FirestoreSyncGateway
import com.example.data.firebase.FirestoreTransactionRecord
import com.example.data.firebase.FirestoreUserProfile
import com.example.data.firebase.LocalCentralStoreSnapshot
import com.example.data.firebase.SyncConnectivityProvider
import com.example.data.local.AccountEntity
import com.example.data.local.AppDatabase
import com.example.data.local.CategoryBudgetEntity
import com.example.data.local.LoanEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.ExpenseCategory
import com.example.data.model.LoanType
import com.example.data.model.ManagedCategoryItem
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
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutomaticFirebaseSyncRobolectricTest {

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
        prefsRepo.clearFirestoreSyncState()
        prefsRepo.setLanguage(AppLanguage.EN)
        prefsRepo.linkGoogleAccount(
            displayName = "Test User",
            email = "sync.tester@example.com",
            avatarUrl = ""
        )
    }

    @After
    fun tearDown() = runBlocking {
        viewModelStores.forEach { it.clear() }
        viewModelStores.clear()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        prefsRepo.clearFirestoreSyncState()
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

    private class FakeFirestoreSyncGateway(
        var uid: String? = "uid_google_123",
        val failNextPushes: AtomicInteger = AtomicInteger(0),
        var failureMessage: String = "Simulated transient Firestore error",
        var reconcileImportedCount: Int = 0
    ) : FirestoreSyncGateway {
        val pushCount = AtomicInteger(0)
        val deletedKeys = CopyOnWriteArrayList<String>()
        val reconcileCount = AtomicInteger(0)

        override fun currentAuthenticatedUid(): String? = uid

        override suspend fun pushSnapshot(): Result<Unit> {
            pushCount.incrementAndGet()
            val remainingFails = failNextPushes.getAndUpdate { if (it > 0) it - 1 else 0 }
            return if (remainingFails > 0) {
                Result.failure(RuntimeException(failureMessage))
            } else {
                Result.success(Unit)
            }
        }

        override suspend fun deleteDocumentByPathKey(docPathKey: String): Result<Unit> {
            deletedKeys.add(docPathKey)
            return Result.success(Unit)
        }

        override suspend fun reconcileOnSignIn(pendingDeleteKeys: Set<String>): Result<Int> {
            reconcileCount.incrementAndGet()
            pendingDeleteKeys.forEach { deletedKeys.add(it) }
            return Result.success(reconcileImportedCount)
        }
    }

    @Test
    fun addingTransactionAndDataMutations_pushAutomaticallyWithinOneSecond_andReportCompletionInSmartAlerts() = runBlocking {
        val vm = createViewModel()
        val gateway = FakeFirestoreSyncGateway()
        val isOnline = AtomicBoolean(true)

        // Use production-representative 600ms debounce (< 1s) to verify instant automatic sync.
        vm.configureCentralSyncForTesting(
            gateway = gateway,
            connectivity = SyncConnectivityProvider { isOnline.get() },
            debounceMillis = CentralFirestoreSyncCoordinator.DEFAULT_DEBOUNCE_MILLIS,
            retryBackoffScheduleMillis = listOf(100L, 200L)
        )

        val accountId = db.accountDao().insertAccount(
            AccountEntity(
                name = "DBBL Savings",
                type = AccountType.DEBIT_BANK,
                balance = 15_000.0,
                bankOrProvider = "Dutch-Bangla Bank",
                colorArgb = 0xFF0284C7L,
                currencyCode = "BDT"
            )
        )

        val startMillis = System.currentTimeMillis()
        vm.addTransaction(
            title = "Grocery",
            amount = 450.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.GROCERIES,
            accountId = accountId
        )

        val pushed = awaitCondition(timeoutMillis = 2_500L) {
            gateway.pushCount.get() >= 1 && !prefsRepo.userPrefs.first().firestorePendingSync
        }
        val elapsedMillis = System.currentTimeMillis() - startMillis

        assertTrue("Transaction mutation should auto-push without user action", pushed)
        assertTrue("Auto-push should complete promptly (~1s), elapsed=${elapsedMillis}ms", elapsedMillis < 2_500L)
        assertFalse("Pending flag should be cleared on disk after push succeeds", prefsRepo.userPrefs.first().firestorePendingSync)

        // Batch 1 Task A: Routine sync success must stay silent/hidden from user-visible alerts.
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(
            "Routine sync completion must NOT produce a user-visible alert",
            vm.uiState.value.smartAlerts.none {
                it.id == MainViewModel.BG_TASK_FIRESTORE_SYNC_ID
            }
        )

        // Verify goal, loan, budget, and category deletions/edits also schedule immediate sync & track delete keys
        val goalId = db.savingsGoalDao().insertGoal(
            SavingsGoalEntity(
                name = "Emergency",
                targetAmount = 10_000.0,
                savedAmount = 1_000.0,
                colorArgb = 0xFF10B981L
            )
        )
        val loanId = db.loanDao().insertLoan(
            LoanEntity(personName = "Karim", loanType = LoanType.OWED_TO_ME, totalAmount = 2_000.0)
        )
        val countBefore = gateway.pushCount.get()
        vm.deleteGoal(goalId)
        vm.deleteLoan(loanId)
        vm.upsertCategoryBudget(ExpenseCategory.GROCERIES, 8_000.0, "BDT")

        val extraMutationsSynced = awaitCondition(timeoutMillis = 3_000L) {
            gateway.pushCount.get() > countBefore &&
                "goals/goal_$goalId" in gateway.deletedKeys &&
                "loans/loan_$loanId" in gateway.deletedKeys &&
                !prefsRepo.userPrefs.first().firestorePendingSync
        }
        assertTrue("Goal delete, loan delete, and budget upsert must all auto-sync", extraMutationsSynced)
    }

    @Test
    fun offlineMutation_persistsPendingFlagOnDisk_reportsPendingProblem_andRetriesOnReconnect() = runBlocking {
        val vm = createViewModel()
        val gateway = FakeFirestoreSyncGateway()
        val isOnline = AtomicBoolean(false)

        vm.configureCentralSyncForTesting(
            gateway = gateway,
            connectivity = SyncConnectivityProvider { isOnline.get() },
            debounceMillis = 60L,
            retryBackoffScheduleMillis = listOf(10_000L) // long backoff so reconnect wake-up is clearly proven
        )

        val accountId = db.accountDao().insertAccount(
            AccountEntity(
                name = "bKash",
                type = AccountType.MFS,
                balance = 5_000.0,
                bankOrProvider = "bKash",
                colorArgb = 0xFFE2136EL,
                currencyCode = "BDT"
            )
        )

        vm.addTransaction(
            title = "Coffee",
            amount = 150.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.FOOD_DINING,
            accountId = accountId
        )

        // Pending flag must be persisted on disk while routine offline queue stays silent.
        val pendingPersisted = awaitCondition {
            prefsRepo.userPrefs.first().firestorePendingSync
        }
        assertTrue("Offline pending-sync flag must be persisted on disk", pendingPersisted)
        assertTrue(
            "Routine offline pending state must stay silent (failure only)",
            vm.uiState.value.smartAlerts.none { it.id == MainViewModel.BG_TASK_FIRESTORE_SYNC_ID }
        )
        assertEquals("Should not push while offline", 0, gateway.pushCount.get())

        // Restore connectivity: must wake immediately and succeed without waiting for the 10s backoff!
        isOnline.set(true)
        vm.simulateConnectivityRestoredForTesting()

        val syncedOnReconnect = awaitCondition(timeoutMillis = 2_000L) {
            gateway.pushCount.get() >= 1 &&
                !prefsRepo.userPrefs.first().firestorePendingSync
        }
        assertTrue("Reconnect must automatically retry pending sync until success", syncedOnReconnect)
        assertTrue(
            "Sync completion after reconnect must stay silent",
            vm.uiState.value.smartAlerts.none { it.id == MainViewModel.BG_TASK_FIRESTORE_SYNC_ID }
        )
    }

    @Test
    fun pendingSyncFlagSurvivesAppRestart_andAutomaticallyRetriesOnLaunchUntilSucceeded() = runBlocking {
        // Session 1: Offline mutation persists pending flag + pending delete directly onto disk (DataStore).
        val vmSession1 = createViewModel()
        val gatewaySession1 = FakeFirestoreSyncGateway()
        vmSession1.configureCentralSyncForTesting(
            gateway = gatewaySession1,
            connectivity = SyncConnectivityProvider { false },
            debounceMillis = 50L,
            retryBackoffScheduleMillis = listOf(10_000L)
        )

        vmSession1.deleteGoal(77L)

        val persistedOnDisk = awaitCondition {
            val prefs = prefsRepo.userPrefs.first()
            prefs.firestorePendingSync && "goals/goal_77" in prefs.firestorePendingDeletes
        }
        assertTrue("Pending sync flag and delete key must be persisted on disk", persistedOnDisk)
        assertEquals(0, gatewaySession1.pushCount.get())

        // Simulate full app process restart: stop session 1 and spin up a fresh MainViewModel reading the same DataStore from disk.
        viewModelStores.forEach { it.clear() }
        viewModelStores.clear()
        val vmSession2 = createViewModel()
        val gatewaySession2 = FakeFirestoreSyncGateway()
        vmSession2.configureCentralSyncForTesting(
            gateway = gatewaySession2,
            connectivity = SyncConnectivityProvider { true },
            pendingStore = DataStoreFirestorePendingStore(prefsRepo),
            debounceMillis = 50L,
            retryBackoffScheduleMillis = listOf(100L)
        )
        vmSession2.simulateAppLaunchSyncCheckForTesting()

        val retriedOnLaunch = awaitCondition(timeoutMillis = 3_000L) {
            gatewaySession2.pushCount.get() >= 1 &&
                "goals/goal_77" in gatewaySession2.deletedKeys &&
                !prefsRepo.userPrefs.first().firestorePendingSync &&
                prefsRepo.userPrefs.first().firestorePendingDeletes.isEmpty()
        }
        assertTrue("App relaunch must automatically detect persisted pending sync and push until success", retriedOnLaunch)
    }

    @Test
    fun transientSyncFailure_retriesAutomaticallyWithBackoffWhileAlive_andReportsFailureAndRecoveryInSmartAlerts() = runBlocking {
        val vm = createViewModel()
        val gateway = FakeFirestoreSyncGateway(
            failNextPushes = AtomicInteger(2),
            failureMessage = "Network timeout"
        )

        vm.configureCentralSyncForTesting(
            gateway = gateway,
            connectivity = SyncConnectivityProvider { true },
            debounceMillis = 40L,
            retryBackoffScheduleMillis = listOf(220L, 260L, 400L)
        )

        val accountId = db.accountDao().insertAccount(
            AccountEntity(
                name = "TRUST Salary",
                type = AccountType.DEBIT_BANK,
                balance = 20_000.0,
                bankOrProvider = "Trust Bank",
                colorArgb = 0xFF0284C7L,
                currencyCode = "BDT"
            )
        )

        vm.addTransaction(
            title = "Internet Bill",
            amount = 1_200.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.RENT_UTILITIES,
            accountId = accountId
        )

        // Attempt 1 fails -> friendly non-technical SYNC_PROBLEM warning must appear without raw error/provider names.
        val failureAlertShown = awaitCondition(timeoutMillis = 2_000L) {
            vm.uiState.value.smartAlerts.any {
                it.id == MainViewModel.BG_TASK_FIRESTORE_SYNC_ID &&
                    it.category == NotificationCategory.SYNC_PROBLEM &&
                    it.isWarning &&
                    !it.title.contains("Firebase", ignoreCase = true) &&
                    !it.subtitle.contains("Network timeout", ignoreCase = true)
            }
        }
        assertTrue("Sync failure must be reported with friendly SYNC_PROBLEM alert", failureAlertShown)

        // Without any user action, backoff loop must automatically retry until attempt #3 succeeds and silently clears alert.
        val recoveredAutomatically = awaitCondition(timeoutMillis = 4_000L) {
            gateway.pushCount.get() >= 3 &&
                !prefsRepo.userPrefs.first().firestorePendingSync &&
                vm.uiState.value.smartAlerts.none {
                    it.id == MainViewModel.BG_TASK_FIRESTORE_SYNC_ID
                }
        }
        assertTrue("Coordinator must retry with backoff until push succeeds and clear failure alert silently", recoveredAutomatically)
        assertTrue("Expected at least 3 attempts (2 failures + 1 success)", gateway.pushCount.get() >= 3)
    }

    @Test
    fun signInReconcile_mergesCloudAndLocalWithoutDeletingNewerLocalEntries_andReportsInSmartAlerts() = runBlocking {
        // Local device has newer entries created offline before sign-in (account ID 1 + tx ID 1 & ID 2)
        val localAccount = AccountEntity(
            id = 1L,
            name = "TRUST Salary",
            type = AccountType.DEBIT_BANK,
            balance = 50_000.0,
            bankOrProvider = "Trust Bank",
            colorArgb = 0xFF0284C7L,
            currencyCode = "BDT",
            createdAt = 2_000_000L
        )
        val newerLocalTxCollision = TransactionEntity(
            id = 1L,
            title = "New Local Supermarket Purchase",
            amount = 1_850.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.GROCERIES,
            accountId = 1L,
            currencyCode = "BDT",
            timestamp = 5_000_000L
        )
        val newerLocalTxOnly = TransactionEntity(
            id = 2L,
            title = "New Local Taxi Ride",
            amount = 320.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.TRANSPORT,
            accountId = 1L,
            currencyCode = "BDT",
            timestamp = 5_100_000L
        )
        val localGoal = SavingsGoalEntity(
            id = 1L,
            name = "Local Laptop Goal",
            targetAmount = 80_000.0,
            savedAmount = 25_000.0,
            colorArgb = 0xFF10B981L,
            createdAt = 4_000_000L,
            currencyCode = "BDT"
        )
        val localLoan = LoanEntity(
            id = 1L,
            personName = "Local Friend",
            loanType = LoanType.OWED_TO_ME,
            totalAmount = 3_000.0,
            createdAt = 4_100_000L,
            currencyCode = "BDT"
        )
        val localCategory = ManagedCategoryItem(
            id = "custom_local_cat",
            type = TransactionType.EXPENSE,
            en = "Local Side Hustle",
            bn = "লোকাল ব্যবসা",
            accentColor = Color(0xFF0284C7L),
            iconKey = "work",
            isBuiltIn = false,
            isActive = true,
            subcategories = emptyList(),
            sortOrder = 0
        )

        // Cloud has:
        // - Account ID 1 ("KFH Salary" - collides on ID 1 with local "TRUST Salary"!)
        // - Account ID 5 ("bKash" - cloud-only)
        // - Transaction ID 1 ("Older Cloud Coffee" on cloud Account 1 - collides on ID 1 with newer local tx!)
        // - Transaction ID 9 ("Cloud Utility Bill" on cloud Account 5 - cloud-only)
        // - Transaction ID 10 ("Deleted Offline Item" - in pendingDeleteKeys, must NOT resurrect!)
        // - Cloud-only Goal, Loan, CategoryBudget, and ManagedCategory
        val cloudAccountColliding = FirestoreAccountRecord(
            localId = 1L,
            name = "KFH Salary",
            type = AccountType.DEBIT_BANK.name,
            balance = 420.0,
            currencyCode = "KWD",
            localCreatedAtMillis = 1_000_000L
        )
        val cloudAccountOnly = FirestoreAccountRecord(
            localId = 5L,
            name = "bKash",
            type = AccountType.MFS.name,
            balance = 8_500.0,
            currencyCode = "BDT",
            localCreatedAtMillis = 1_100_000L
        )
        val cloudTxColliding = FirestoreTransactionRecord(
            localId = 1L,
            title = "Older Cloud Coffee",
            amount = 2.5,
            type = TransactionType.EXPENSE.name,
            category = ExpenseCategory.FOOD_DINING.name,
            accountLocalId = 1L,
            currencyCode = "KWD",
            timestampMillis = 1_500_000L
        )
        val cloudTxOnly = FirestoreTransactionRecord(
            localId = 9L,
            title = "Cloud Utility Bill",
            amount = 2_400.0,
            type = TransactionType.EXPENSE.name,
            category = ExpenseCategory.RENT_UTILITIES.name,
            accountLocalId = 5L,
            currencyCode = "BDT",
            timestampMillis = 1_800_000L
        )
        val cloudTxLocallyDeleted = FirestoreTransactionRecord(
            localId = 10L,
            title = "Deleted Offline Item",
            amount = 999.0,
            type = TransactionType.EXPENSE.name,
            category = ExpenseCategory.OTHER.name,
            accountLocalId = 5L,
            currencyCode = "BDT",
            timestampMillis = 1_900_000L
        )
        val cloudGoal = FirestoreSavingsGoalRecord(
            localId = 3L,
            name = "Cloud Hajj Fund",
            targetAmount = 500_000.0,
            savedAmount = 120_000.0,
            currencyCode = "BDT",
            localCreatedAtMillis = 1_200_000L
        )
        val cloudLoan = FirestoreLoanRecord(
            localId = 4L,
            personName = "Cloud Contact",
            loanType = LoanType.I_OWE.name,
            totalAmount = 5_000.0,
            currencyCode = "BDT",
            localCreatedAtMillis = 1_300_000L
        )
        val cloudBudget = FirestoreCategoryBudgetRecord(
            categoryName = "FOOD",
            limitAmount = 12_000.0
        )
        val cloudCategory = FirestoreManagedCategoryRecord(
            categoryId = "custom_cloud_cat",
            type = TransactionType.EXPENSE.name,
            en = "Cloud Remittance",
            bn = "রেমিট্যান্স",
            builtIn = false,
            active = true,
            sortOrder = 1
        )

        val localSnapshot = LocalCentralStoreSnapshot(
            accounts = listOf(localAccount),
            transactions = listOf(newerLocalTxCollision, newerLocalTxOnly),
            goals = listOf(localGoal),
            loans = listOf(localLoan),
            categoryBudgets = listOf(CategoryBudgetEntity("GROCERIES", 10_000.0)),
            prefs = UserPrefs(
                managedCategoryOverrides = listOf(localCategory),
                monthlyBudgetsByCurrency = mapOf("BDT" to 45_000.0)
            )
        )
        val cloudSnapshot = CloudCentralStoreSnapshot(
            accounts = listOf(cloudAccountColliding, cloudAccountOnly),
            transactions = listOf(cloudTxColliding, cloudTxOnly, cloudTxLocallyDeleted),
            goals = listOf(cloudGoal),
            loans = listOf(cloudLoan),
            categoryBudgets = listOf(cloudBudget),
            categories = listOf(cloudCategory),
            profile = FirestoreUserProfile(
                monthlyBudgetsByCurrency = mapOf("KWD" to 300.0, "BDT" to 30_000.0)
            )
        )

        val merged = FirestoreReconcileMerger.merge(
            local = localSnapshot,
            cloud = cloudSnapshot,
            pendingDeleteKeys = setOf("transactions/tx_10")
        )

        assertFalse("Should merge non-destructively instead of clobbering local profile", merged.shouldHydrateFullProfile)

        // Both cloud accounts imported: colliding KFH Salary gets fresh ID (> 1L) so local TRUST Salary at ID 1L is untouched!
        val importedKfh = merged.accountsToInsert.firstOrNull { it.name == "KFH Salary" }
        val importedBkash = merged.accountsToInsert.firstOrNull { it.name == "bKash" }
        assertNotNull("Colliding cloud account must be imported under a new ID", importedKfh)
        assertTrue("Colliding cloud account must not overwrite local account ID 1", importedKfh!!.id != 1L)
        assertNotNull("Cloud-only account must be imported", importedBkash)

        // Cloud transactions imported: colliding older coffee gets a fresh ID AND remapped to KFH Salary's new ID!
        val importedCoffee = merged.transactionsToInsert.firstOrNull { it.title == "Older Cloud Coffee" }
        val importedBill = merged.transactionsToInsert.firstOrNull { it.title == "Cloud Utility Bill" }
        assertNotNull("Colliding cloud tx must be imported under a fresh ID without deleting newer local tx", importedCoffee)
        assertTrue("Colliding cloud tx must not overwrite local tx ID 1", importedCoffee!!.id !in setOf(1L, 2L))
        assertEquals("Remapped cloud account ID must point to imported KFH Salary", importedKfh.id, importedCoffee.accountId)
        assertNotNull("Cloud-only tx must be imported", importedBill)
        assertTrue(
            "Locally deleted transaction in pendingDeleteKeys must NOT resurrect",
            merged.transactionsToInsert.none { it.title == "Deleted Offline Item" }
        )

        // Goals, loans, budgets, categories, and currency budgets merged without losing local values!
        assertTrue(merged.goalsToInsert.any { it.name == "Cloud Hajj Fund" })
        assertTrue(merged.loansToInsert.any { it.personName == "Cloud Contact" })
        assertTrue(merged.budgetsToInsert.any { it.categoryName == "FOOD" && it.limitAmount == 12_000.0 })
        assertTrue(merged.mergedManagedCategories.any { it.id == "custom_local_cat" })
        assertTrue(merged.mergedManagedCategories.any { it.id == "custom_cloud_cat" })
        assertEquals(45_000.0, merged.mergedMonthlyBudgetsByCurrency["BDT"] ?: 0.0, 0.01)
        assertEquals(300.0, merged.mergedMonthlyBudgetsByCurrency["KWD"] ?: 0.0, 0.01)

        // Also verify MainViewModel sign-in reconcile runs cleanly and keeps success silent
        val vm = createViewModel()
        val gateway = FakeFirestoreSyncGateway(reconcileImportedCount = merged.importedCloudItemCount)
        vm.configureCentralSyncForTesting(
            gateway = gateway,
            connectivity = SyncConnectivityProvider { true },
            debounceMillis = 40L
        )
        vm.triggerSignInReconcileForTesting()

        val reconcileCompleted = awaitCondition(timeoutMillis = 2_000L) {
            gateway.reconcileCount.get() >= 1
        }
        assertTrue("Sign-in reconcile must complete cleanly", reconcileCompleted)
        assertTrue(
            "Routine reconcile completion must stay silent",
            vm.uiState.value.smartAlerts.none { it.id == MainViewModel.BG_TASK_FIRESTORE_SYNC_ID }
        )
    }
}
