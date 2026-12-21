package com.example

import androidx.compose.ui.graphics.Color
import com.example.data.firebase.BackgroundSyncEvent
import com.example.data.firebase.CentralFirestoreSyncCoordinator
import com.example.data.firebase.CloudCentralStoreSnapshot
import com.example.data.firebase.FirestoreAccountRecord
import com.example.data.firebase.FirestoreCategoryBudgetRecord
import com.example.data.firebase.FirestoreLoanRecord
import com.example.data.firebase.FirestoreManagedCategoryRecord
import com.example.data.firebase.FirestorePendingStore
import com.example.data.firebase.FirestoreReconcileMerger
import com.example.data.firebase.FirestoreSavingsGoalRecord
import com.example.data.firebase.FirestoreSyncFailureItem
import com.example.data.firebase.FirestoreSyncGateway
import com.example.data.firebase.FirestoreTransactionRecord
import com.example.data.firebase.FirestoreUserProfile
import com.example.data.firebase.LocalCentralStoreSnapshot
import com.example.data.firebase.LogoutSyncBlockedException
import com.example.data.firebase.OperationType
import com.example.data.firebase.PersistedPendingSyncState
import com.example.data.firebase.SyncConnectivityProvider
import com.example.data.firebase.SyncFlushProgress
import com.example.data.firebase.extractFailedItemsSummary
import com.example.data.firebase.extractFirestoreErrorCode
import com.example.data.firebase.extractReadableSyncError
import com.example.data.firebase.handleFirestoreError
import com.example.data.firebase.isTransientSyncError
import com.example.data.local.AccountEntity
import com.example.data.local.CategoryBudgetEntity
import com.example.data.local.LoanEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.ExpenseCategory
import com.example.data.model.LoanType
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.TransactionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Properties
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Fast, deterministic JVM unit tests verifying:
 * 1. Immediate (~600ms, within ~1s) automatic push on local mutations while signed in.
 * 2. Disk-persisted pending-sync flag + pending deletes surviving app restart, retrying on reconnect & launch.
 * 3. Bounded exponential backoff retries while alive without silently dropping transient failures.
 * 4. Non-destructive sign-in reconcile merging cloud + local without deleting newer local entries.
 * 5. Background-task notification events emitted for pending offline, sync failure, and sync completion.
 */
class CentralFirestoreSyncUnitTest {

    /**
     * Disk-backed pending store (using a temp file) that truly survives coordinator/process restart.
     */
    private class DiskFilePendingStore(
        private val file: File,
        private val googleSignedInMode: Boolean = true
    ) : FirestorePendingStore {
        private val lock = Any()

        private fun loadProps(): Properties = Properties().apply {
            if (file.exists()) {
                file.inputStream().use { load(it) }
            }
        }

        private fun saveProps(props: Properties) {
            file.outputStream().use { props.store(it, "pending_sync") }
        }

        override suspend fun readState(): PersistedPendingSyncState = synchronized(lock) {
            val props = loadProps()
            val pending = props.getProperty("pending", "false").toBoolean()
            val deletes = props.getProperty("deletes", "")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .toSet()
            PersistedPendingSyncState(
                hasPendingSync = pending,
                pendingDeletes = deletes,
                isGoogleAuthMode = googleSignedInMode
            )
        }

        override suspend fun markPending(deletedDocKey: String?) = synchronized(lock) {
            val props = loadProps()
            props.setProperty("pending", "true")
            val clean = deletedDocKey?.trim().orEmpty()
            if (clean.isNotEmpty()) {
                val existing = props.getProperty("deletes", "")
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .toMutableSet()
                existing.add(clean)
                props.setProperty("deletes", existing.joinToString(","))
            }
            saveProps(props)
        }

        override suspend fun removePendingDelete(deletedDocKey: String) = synchronized(lock) {
            val props = loadProps()
            val remaining = props.getProperty("deletes", "")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() && it != deletedDocKey }
            props.setProperty("deletes", remaining.joinToString(","))
            saveProps(props)
        }

        override suspend fun recordFailure(errorMessage: String) = synchronized(lock) {
            val props = loadProps()
            props.setProperty("pending", "true")
            props.setProperty("lastError", errorMessage)
            saveProps(props)
        }

        override suspend fun markSynced(syncedAtMillis: Long) = synchronized(lock) {
            val props = loadProps()
            props.setProperty("pending", "false")
            props.setProperty("deletes", "")
            props.setProperty("lastSyncedAt", syncedAtMillis.toString())
            props.remove("lastError")
            saveProps(props)
        }

        override suspend fun clearAll() = synchronized(lock) {
            val props = loadProps()
            props.setProperty("pending", "false")
            props.setProperty("deletes", "")
            props.remove("lastError")
            saveProps(props)
        }
    }

    private class FakeGateway(
        var uid: String? = "uid_123",
        val failNextPushes: AtomicInteger = AtomicInteger(0),
        var failureMessage: String = "Transient network error",
        var reconcileImportedCount: Int = 2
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

    private suspend fun awaitCondition(timeoutMillis: Long = 3_500L, predicate: suspend () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return true
            delay(20L)
        }
        return predicate()
    }

    @Test
    fun localChangeWhileSignedIn_triggersAutomaticPushWithinOneSecond_andEmitsCompletionEvent() = runBlocking {
        val tempFile = File.createTempFile("sync_test_immediate", ".properties")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store = DiskFilePendingStore(tempFile)
            val gateway = FakeGateway()
            val events = CopyOnWriteArrayList<BackgroundSyncEvent>()
            val coordinator = CentralFirestoreSyncCoordinator(
                scope = scope,
                gateway = gateway,
                pendingStore = store,
                connectivity = SyncConnectivityProvider { true },
                onEvent = { events.add(it) },
                debounceMillis = CentralFirestoreSyncCoordinator.DEFAULT_DEBOUNCE_MILLIS
            )

            val started = System.currentTimeMillis()
            coordinator.notifyLocalChange()

            val done = awaitCondition(timeoutMillis = 2_000L) {
                gateway.pushCount.get() == 1 && !store.readState().hasPendingSync
            }
            val elapsed = System.currentTimeMillis() - started

            assertTrue("Push must succeed automatically", done)
            assertTrue("Default debounce should sync within ~1s (elapsed=${elapsed}ms)", elapsed < 1_800L)
            assertTrue(
                "Completion event must be emitted for notification inbox",
                events.any { it is BackgroundSyncEvent.SyncCompleted }
            )
        } finally {
            scope.cancel()
            tempFile.delete()
        }
    }

    @Test
    fun offlineChange_persistsOnDiskAcrossRestart_andRetriesOnReconnectAndLaunch() = runBlocking {
        val tempFile = File.createTempFile("sync_test_restart", ".properties")
        val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            // Session 1: Offline mutation + delete persists on disk and emits PendingOffline event
            val store1 = DiskFilePendingStore(tempFile)
            val gateway1 = FakeGateway()
            val events1 = CopyOnWriteArrayList<BackgroundSyncEvent>()
            val coordinator1 = CentralFirestoreSyncCoordinator(
                scope = scope1,
                gateway = gateway1,
                pendingStore = store1,
                connectivity = SyncConnectivityProvider { false },
                onEvent = { events1.add(it) },
                debounceMillis = 40L,
                retryBackoffScheduleMillis = listOf(10_000L)
            )

            coordinator1.notifyLocalChange(deletedDocKey = "transactions/tx_42")

            val offlineRecorded = awaitCondition {
                val state = store1.readState()
                state.hasPendingSync &&
                    "transactions/tx_42" in state.pendingDeletes &&
                    events1.any { it is BackgroundSyncEvent.PendingOffline }
            }
            assertTrue("Offline change must persist on disk and report PendingOffline", offlineRecorded)
            assertEquals(0, gateway1.pushCount.get())

            // Kill Session 1 (simulate app process termination)
            scope1.cancel()

            // Session 2: Brand-new coordinator reading the same disk file on app launch while online
            val store2 = DiskFilePendingStore(tempFile)
            val gateway2 = FakeGateway()
            val events2 = CopyOnWriteArrayList<BackgroundSyncEvent>()
            val online2 = AtomicBoolean(false)
            val coordinator2 = CentralFirestoreSyncCoordinator(
                scope = scope2,
                gateway = gateway2,
                pendingStore = store2,
                connectivity = SyncConnectivityProvider { online2.get() },
                onEvent = { events2.add(it) },
                debounceMillis = 40L,
                retryBackoffScheduleMillis = listOf(10_000L)
            )

            // Launch while still offline -> keeps pending flag on disk and reports PendingOffline
            coordinator2.onAppLaunch()
            assertTrue(
                awaitCondition { events2.any { it is BackgroundSyncEvent.PendingOffline } }
            )
            assertTrue(store2.readState().hasPendingSync)

            // Connectivity returns -> wakes immediately and flushes persisted delete + snapshot!
            online2.set(true)
            coordinator2.onConnectivityRestored()

            val synced = awaitCondition {
                gateway2.pushCount.get() == 1 &&
                    "transactions/tx_42" in gateway2.deletedKeys &&
                    !store2.readState().hasPendingSync &&
                    store2.readState().pendingDeletes.isEmpty() &&
                    events2.any { it is BackgroundSyncEvent.SyncCompleted }
            }
            assertTrue("Reconnect after restart must automatically flush persisted delete and snapshot", synced)
        } finally {
            scope1.cancel()
            scope2.cancel()
            tempFile.delete()
        }
    }

    @Test
    fun transientFailure_retriesWithExponentialBackoffWhileAlive_untilPushSucceeds() = runBlocking {
        val tempFile = File.createTempFile("sync_test_backoff", ".properties")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store = DiskFilePendingStore(tempFile)
            val gateway = FakeGateway(
                failNextPushes = AtomicInteger(2),
                failureMessage = "Socket timeout"
            )
            val events = CopyOnWriteArrayList<BackgroundSyncEvent>()
            val coordinator = CentralFirestoreSyncCoordinator(
                scope = scope,
                gateway = gateway,
                pendingStore = store,
                connectivity = SyncConnectivityProvider { true },
                onEvent = { events.add(it) },
                debounceMillis = 30L,
                retryBackoffScheduleMillis = listOf(100L, 180L, 300L)
            )

            coordinator.notifyLocalChange()

            val recovered = awaitCondition(timeoutMillis = 3_000L) {
                gateway.pushCount.get() >= 3 &&
                    !store.readState().hasPendingSync &&
                    events.any { it is BackgroundSyncEvent.SyncCompleted }
            }
            assertTrue("Coordinator must retry with backoff until push succeeds", recovered)

            val failures = events.filterIsInstance<BackgroundSyncEvent.SyncFailed>()
            assertEquals("Should emit failure events for both failed attempts", 2, failures.size)
            assertEquals(100L, failures[0].nextRetryDelayMillis)
            assertEquals(180L, failures[1].nextRetryDelayMillis)
            assertEquals("Socket timeout", failures[0].errorMessage)

            val completed = events.filterIsInstance<BackgroundSyncEvent.SyncCompleted>().last()
            assertTrue("Completion event should flag recovery after prior failure", completed.recoveredFromIssue)
        } finally {
            scope.cancel()
            tempFile.delete()
        }
    }

    @Test
    fun signInMerge_preservesNewerLocalEntriesAndRemapsCollidingCloudRecordsWithoutLoss() {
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
        val newerLocalTx = TransactionEntity(
            id = 1L,
            title = "New Local Grocery",
            amount = 1_500.0,
            type = TransactionType.EXPENSE,
            category = ExpenseCategory.GROCERIES,
            accountId = 1L,
            currencyCode = "BDT",
            timestamp = 5_000_000L
        )
        val localCategory = ManagedCategoryItem(
            id = "local_custom",
            type = TransactionType.EXPENSE,
            en = "Local Custom",
            bn = "লোকাল",
            accentColor = Color(0xFF0284C7L),
            iconKey = "work",
            isBuiltIn = false,
            isActive = true,
            subcategories = emptyList(),
            sortOrder = 0
        )

        val cloudAccountColliding = FirestoreAccountRecord(
            localId = 1L,
            name = "KFH Salary",
            type = AccountType.DEBIT_BANK.name,
            balance = 300.0,
            currencyCode = "KWD",
            localCreatedAtMillis = 1_000_000L
        )
        val cloudTxColliding = FirestoreTransactionRecord(
            localId = 1L,
            title = "Older Cloud Lunch",
            amount = 3.5,
            type = TransactionType.EXPENSE.name,
            category = ExpenseCategory.FOOD_DINING.name,
            accountLocalId = 1L,
            currencyCode = "KWD",
            timestampMillis = 1_500_000L
        )
        val cloudTxDeletedOffline = FirestoreTransactionRecord(
            localId = 8L,
            title = "Deleted Offline",
            amount = 400.0,
            type = TransactionType.EXPENSE.name,
            category = ExpenseCategory.OTHER.name,
            accountLocalId = 1L,
            currencyCode = "BDT",
            timestampMillis = 1_600_000L
        )
        val cloudGoal = FirestoreSavingsGoalRecord(
            localId = 2L,
            name = "Cloud Emergency",
            targetAmount = 100_000.0,
            savedAmount = 10_000.0,
            currencyCode = "BDT"
        )
        val cloudLoan = FirestoreLoanRecord(
            localId = 2L,
            personName = "Cloud Friend",
            loanType = LoanType.I_OWE.name,
            totalAmount = 4_000.0,
            currencyCode = "BDT"
        )
        val cloudBudget = FirestoreCategoryBudgetRecord(
            categoryName = "FOOD_DINING",
            limitAmount = 9_000.0
        )
        val cloudCategory = FirestoreManagedCategoryRecord(
            categoryId = "cloud_custom",
            type = TransactionType.EXPENSE.name,
            en = "Cloud Custom",
            bn = "ক্লাউড",
            builtIn = false,
            active = true,
            sortOrder = 1
        )

        val merged = FirestoreReconcileMerger.merge(
            local = LocalCentralStoreSnapshot(
                accounts = listOf(localAccount),
                transactions = listOf(newerLocalTx),
                goals = emptyList(),
                loans = emptyList(),
                categoryBudgets = listOf(CategoryBudgetEntity("GROCERIES", 12_000.0)),
                prefs = UserPrefs(
                    managedCategoryOverrides = listOf(localCategory),
                    monthlyBudgetsByCurrency = mapOf("BDT" to 40_000.0)
                )
            ),
            cloud = CloudCentralStoreSnapshot(
                accounts = listOf(cloudAccountColliding),
                transactions = listOf(cloudTxColliding, cloudTxDeletedOffline),
                goals = listOf(cloudGoal),
                loans = listOf(cloudLoan),
                categoryBudgets = listOf(cloudBudget),
                categories = listOf(cloudCategory),
                profile = FirestoreUserProfile(monthlyBudgetsByCurrency = mapOf("KWD" to 250.0, "BDT" to 20_000.0))
            ),
            pendingDeleteKeys = setOf("transactions/tx_8")
        )

        assertFalse(merged.shouldHydrateFullProfile)
        val importedKfh = merged.accountsToInsert.firstOrNull { it.name == "KFH Salary" }
        assertNotNull(importedKfh)
        assertTrue(importedKfh!!.id != 1L)

        val importedCloudTx = merged.transactionsToInsert.firstOrNull { it.title == "Older Cloud Lunch" }
        assertNotNull(importedCloudTx)
        assertTrue(importedCloudTx!!.id != 1L)
        assertEquals(importedKfh.id, importedCloudTx.accountId)
        assertTrue(merged.transactionsToInsert.none { it.title == "Deleted Offline" })

        assertTrue(merged.goalsToInsert.any { it.name == "Cloud Emergency" })
        assertTrue(merged.loansToInsert.any { it.personName == "Cloud Friend" })
        assertTrue(merged.budgetsToInsert.any { it.categoryName == "FOOD_DINING" })
        assertTrue(merged.mergedManagedCategories.any { it.id == "local_custom" })
        assertTrue(merged.mergedManagedCategories.any { it.id == "cloud_custom" })
        assertEquals(40_000.0, merged.mergedMonthlyBudgetsByCurrency["BDT"] ?: 0.0, 0.01)
        assertEquals(250.0, merged.mergedMonthlyBudgetsByCurrency["KWD"] ?: 0.0, 0.01)
    }

    @Test
    fun flushBeforeSignOut_retriesTransientFailureWithProgress_andStopsFastOnPermissionDeniedWithFailedItems() = runBlocking {
        val tempFile = File.createTempFile("sync_test_flush_retry", ".properties")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store = DiskFilePendingStore(tempFile)
            store.markPending(null)

            // 1. Transient UNAVAILABLE fails once, then succeeds on attempt 2 inside flushBeforeSignOut
            val transientGateway = FakeGateway(
                failNextPushes = AtomicInteger(1),
                failureMessage = "UNAVAILABLE: Backend temporarily unavailable"
            )
            val progressSteps = CopyOnWriteArrayList<SyncFlushProgress>()
            val coordinator = CentralFirestoreSyncCoordinator(
                scope = scope,
                gateway = transientGateway,
                pendingStore = store,
                connectivity = SyncConnectivityProvider { true },
                debounceMillis = 30L,
                retryBackoffScheduleMillis = listOf(20L, 40L)
            )

            val flushRes = coordinator.flushBeforeSignOut(
                timeoutMillis = 5_000L,
                maxAttempts = 3,
                onProgress = { progressSteps.add(it) }
            )
            assertTrue("Flush should recover automatically on transient failure", flushRes.isSuccess)
            assertEquals(2, transientGateway.pushCount.get())
            assertFalse("Pending flag must be cleared after confirmed flush", store.readState().hasPendingSync)
            assertTrue("Progress callbacks should report retry attempt 2", progressSteps.any { it.attempt == 2 })

            // 2. Deterministic PERMISSION_DENIED with per-item attribution stops immediately (no wasted retries)
            store.markPending(null)
            val failedItem = FirestoreSyncFailureItem(
                collection = "transactions",
                docId = "tx_9",
                itemLabel = "Groceries",
                errorCode = "PERMISSION_DENIED",
                reason = "Missing or insufficient permissions"
            )
            val structuredErr = handleFirestoreError(
                error = RuntimeException("PERMISSION_DENIED: Missing or insufficient permissions"),
                operationType = OperationType.WRITE,
                path = "users/uid_123/transactions/tx_9",
                collectionName = "transactions",
                itemLabel = "Groceries",
                failedItems = listOf(failedItem)
            )
            // Calling handleFirestoreError again must NOT double-wrap
            val wrappedAgain = handleFirestoreError(structuredErr, OperationType.WRITE, "users/uid_123")
            assertTrue("handleFirestoreError must not double-wrap FirestoreSyncException", wrappedAgain === structuredErr)
            assertEquals("PERMISSION_DENIED", extractFirestoreErrorCode(structuredErr))
            assertFalse(isTransientSyncError(structuredErr))
            assertTrue(extractReadableSyncError(structuredErr).contains("transactions/tx_9 (Groceries)"))
            assertEquals(1, extractFailedItemsSummary(structuredErr).size)

            val permCalls = AtomicInteger(0)
            val permGateway = object : FirestoreSyncGateway {
                override fun currentAuthenticatedUid(): String = "uid_123"
                override suspend fun pushSnapshot(): Result<Unit> {
                    permCalls.incrementAndGet()
                    return Result.failure(structuredErr)
                }
                override suspend fun deleteDocumentByPathKey(docPathKey: String): Result<Unit> = Result.success(Unit)
                override suspend fun reconcileOnSignIn(pendingDeleteKeys: Set<String>): Result<Int> = Result.success(0)
            }
            val permEvents = CopyOnWriteArrayList<BackgroundSyncEvent>()
            val permCoord = CentralFirestoreSyncCoordinator(
                scope = scope,
                gateway = permGateway,
                pendingStore = store,
                connectivity = SyncConnectivityProvider { true },
                onEvent = { permEvents.add(it) },
                debounceMillis = 30L,
                retryBackoffScheduleMillis = listOf(10_000L)
            )

            val permFlush = permCoord.flushBeforeSignOut(timeoutMillis = 5_000L, maxAttempts = 3)
            assertTrue("Deterministic PERMISSION_DENIED must fail flush", permFlush.isFailure)
            assertEquals("Must not waste retries on deterministic PERMISSION_DENIED", 1, permCalls.get())
            val blocked = permFlush.exceptionOrNull() as? LogoutSyncBlockedException
            assertNotNull(blocked)
            assertEquals("PERMISSION_DENIED", blocked!!.errorCode)
            assertEquals(1, blocked.failedItems.size)
            assertTrue(blocked.failedItems.first().contains("transactions/tx_9 (Groceries)"))
            assertTrue(store.readState().hasPendingSync)
            val failEvent = permEvents.filterIsInstance<BackgroundSyncEvent.SyncFailed>().firstOrNull()
            assertNotNull(failEvent)
            assertEquals("PERMISSION_DENIED", failEvent!!.errorCode)
            assertEquals(1, failEvent.failedItems.size)
        } finally {
            scope.cancel()
            tempFile.delete()
        }
    }
}
