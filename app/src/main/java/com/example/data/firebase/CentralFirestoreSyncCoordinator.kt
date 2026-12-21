package com.example.data.firebase

import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.AuthMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "CentralFirestoreSync"

data class SyncFlushProgress(
    val stage: String,
    val attempt: Int,
    val maxAttempts: Int
)

data class PersistedPendingSyncState(
    val hasPendingSync: Boolean,
    val pendingDeletes: Set<String>,
    val isGoogleAuthMode: Boolean
) {
    val hasAnyWork: Boolean
        get() = hasPendingSync || pendingDeletes.isNotEmpty()
}

interface FirestoreSyncGateway {
    fun currentAuthenticatedUid(): String?
    suspend fun pushSnapshot(): Result<Unit>
    suspend fun deleteDocumentByPathKey(docPathKey: String): Result<Unit>
    suspend fun reconcileOnSignIn(pendingDeleteKeys: Set<String>): Result<Int>
}

interface FirestorePendingStore {
    suspend fun readState(): PersistedPendingSyncState
    suspend fun markPending(deletedDocKey: String? = null)
    suspend fun removePendingDelete(deletedDocKey: String)
    suspend fun recordFailure(errorMessage: String)
    suspend fun markSynced(syncedAtMillis: Long)
    suspend fun clearAll()
}

fun interface SyncConnectivityProvider {
    fun isOnlineNow(): Boolean
}

sealed interface BackgroundSyncEvent {
    val timestampMillis: Long

    data class PendingOffline(
        override val timestampMillis: Long,
        val pendingDeleteCount: Int = 0
    ) : BackgroundSyncEvent

    data class SyncFailed(
        val errorMessage: String,
        val attemptCount: Int,
        val nextRetryDelayMillis: Long,
        override val timestampMillis: Long,
        val errorCode: String = "",
        val failedItems: List<String> = emptyList()
    ) : BackgroundSyncEvent

    data class SyncCompleted(
        override val timestampMillis: Long,
        val recoveredFromIssue: Boolean,
        val isReconcile: Boolean = false,
        val importedCloudItems: Int = 0
    ) : BackgroundSyncEvent
}

class LogoutSyncBlockedException(
    val isOffline: Boolean,
    message: String,
    val isAuthSessionMissing: Boolean = false,
    val errorCode: String = "",
    val failedItems: List<String> = emptyList(),
    cause: Throwable? = null
) : IllegalStateException(message, cause)

class DefaultFirestoreSyncGateway(
    private val firestoreRepo: FirestoreFinanceRepository,
    private val roomDb: AppDatabase,
    private val prefsRepo: UserPreferencesRepository
) : FirestoreSyncGateway {
    override fun currentAuthenticatedUid(): String? = firestoreRepo.currentAuthenticatedUid()

    override suspend fun pushSnapshot(): Result<Unit> {
        val latestPrefs = prefsRepo.userPrefs.first()
        return firestoreRepo.pushCentralStoreSnapshot(roomDb, latestPrefs)
    }

    override suspend fun deleteDocumentByPathKey(docPathKey: String): Result<Unit> =
        firestoreRepo.deleteDocumentByPathKey(docPathKey)

    override suspend fun reconcileOnSignIn(pendingDeleteKeys: Set<String>): Result<Int> {
        val latestPrefs = prefsRepo.userPrefs.first()
        return firestoreRepo.reconcileOnSignIn(
            roomDb = roomDb,
            prefsRepo = prefsRepo,
            currentPrefs = latestPrefs,
            pendingDeleteKeys = pendingDeleteKeys
        )
    }
}

class DataStoreFirestorePendingStore(
    private val prefsRepo: UserPreferencesRepository
) : FirestorePendingStore {
    override suspend fun readState(): PersistedPendingSyncState {
        val prefs = prefsRepo.userPrefs.first()
        return PersistedPendingSyncState(
            hasPendingSync = prefs.firestorePendingSync,
            pendingDeletes = prefs.firestorePendingDeletes,
            isGoogleAuthMode = prefs.authMode == AuthMode.GOOGLE
        )
    }

    override suspend fun markPending(deletedDocKey: String?) {
        prefsRepo.markFirestoreSyncPending(deletedDocKey)
    }

    override suspend fun removePendingDelete(deletedDocKey: String) {
        prefsRepo.removePendingFirestoreDelete(deletedDocKey)
    }

    override suspend fun recordFailure(errorMessage: String) {
        prefsRepo.recordFirestoreSyncFailure(errorMessage)
    }

    override suspend fun markSynced(syncedAtMillis: Long) {
        prefsRepo.markFirestoreSynced(syncedAtMillis)
    }

    override suspend fun clearAll() {
        prefsRepo.clearFirestoreSyncState()
    }
}

/**
 * Reliable, disk-backed automatic background Firestore sync coordinator:
 * 1. Triggers an immediate debounced push (~600ms, within ~1s) on every local mutation while signed in.
 * 2. Persists a pending-sync flag and pending delete keys to disk immediately so unsynced changes
 *    survive offline intervals and app restarts, retrying automatically on reconnect and on launch.
 * 3. Never silently drops a transient failure — retries continuously with bounded exponential backoff
 *    while the app is alive until sync succeeds or the user signs out.
 * 4. Runs safe non-destructive cloud-local merge reconciliation on sign-in.
 * 5. Reports pending-offline issues, sync failures, and sync completion updates to the app's
 *    in-app notification system via [onEvent].
 */
class CentralFirestoreSyncCoordinator(
    private val scope: CoroutineScope,
    private val gateway: FirestoreSyncGateway,
    private val pendingStore: FirestorePendingStore,
    private val connectivity: SyncConnectivityProvider,
    private val onEvent: (BackgroundSyncEvent) -> Unit = {},
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val debounceMillis: Long = DEFAULT_DEBOUNCE_MILLIS,
    private val retryBackoffScheduleMillis: List<Long> = DEFAULT_BACKOFF_SCHEDULE_MILLIS,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) {
    private val runMutex = Mutex()
    private val runnerLock = Any()
    private val mutationEpoch = AtomicLong(0L)
    private val consecutiveFailures = AtomicInteger(0)
    private val hadActiveIssue = AtomicBoolean(false)
    private val needsSignInReconcile = AtomicBoolean(false)
    private val wakeSignal = Channel<Long>(Channel.CONFLATED)

    @Volatile
    private var runnerJob: Job? = null

    /**
     * Marks a local data change (add/edit/delete of transaction, account, goal, loan, budget,
     * category, or preference) and schedules an automatic background push within ~1 second.
     */
    fun notifyLocalChange(deletedDocKey: String? = null) {
        scope.launch(dispatcher) {
            val state = pendingStore.readState()
            if (!state.isGoogleAuthMode) return@launch

            mutationEpoch.incrementAndGet()
            pendingStore.markPending(deletedDocKey)
            consecutiveFailures.set(0)
            scheduleAttempt(delayMillis = debounceMillis)
        }
    }

    /**
     * Called on every app launch: checks disk-persisted pending sync state and automatically
     * resumes syncing until it succeeds.
     */
    fun onAppLaunch() {
        scope.launch(dispatcher) {
            val state = pendingStore.readState()
            if (!state.isGoogleAuthMode) return@launch
            if (state.hasAnyWork) {
                consecutiveFailures.set(0)
                scheduleAttempt(delayMillis = LAUNCH_RETRY_DELAY_MILLIS)
            }
        }
    }

    /**
     * Called whenever app returns to foreground: resumes any persisted pending sync immediately.
     */
    fun onAppResumed() {
        scope.launch(dispatcher) {
            val state = pendingStore.readState()
            if (!state.isGoogleAuthMode) return@launch
            if (state.hasAnyWork) {
                consecutiveFailures.set(0)
                scheduleAttempt(delayMillis = LAUNCH_RETRY_DELAY_MILLIS)
            }
        }
    }

    /**
     * Called as soon as internet connectivity returns: wakes any active backoff sleep and retries
     * immediately if any pending sync or sign-in reconcile remains on disk.
     */
    fun onConnectivityRestored() {
        scope.launch(dispatcher) {
            val state = pendingStore.readState()
            if (!state.isGoogleAuthMode) return@launch
            if (state.hasAnyWork || needsSignInReconcile.get()) {
                consecutiveFailures.set(0)
                scheduleAttempt(delayMillis = RECONNECT_RETRY_DELAY_MILLIS)
            }
        }
    }

    /**
     * Triggers non-destructive cloud-local merge reconciliation right after Google Sign-In.
     * Persists pending state if offline or if reconcile fails, retrying automatically with backoff
     * until merge + convergence succeeds.
     */
    fun reconcileAfterSignIn() {
        scope.launch(dispatcher) {
            needsSignInReconcile.set(true)
            pendingStore.markPending(null)
            consecutiveFailures.set(0)
            scheduleAttempt(delayMillis = 0L)
        }
    }

    /**
     * Flushes all pending deletes and pushes the complete current local snapshot to Firestore
     * BEFORE Google logout wipes local personal data.
     *
     * Safeguard:
     * - Automatically retries transient failures up to [maxAttempts] while reporting live progress
     *   via [onProgress].
     * - Returns [Result.success] ONLY after Firestore confirms all deletes and the full snapshot push.
     * - If offline, unauthenticated, timed out, or if any Firestore write fails, preserves the
     *   pending-sync flag on disk, keeps background retries active, and returns [Result.failure]
     *   with exact errorCode, failing collection/item details, and reason so the caller MUST NOT
     *   silently wipe local personal data.
     */
    suspend fun flushBeforeSignOut(
        timeoutMillis: Long = 35_000L,
        maxAttempts: Int = 3,
        onProgress: (SyncFlushProgress) -> Unit = {}
    ): Result<Unit> = executeForceFlush(
        timeoutMillis = timeoutMillis,
        maxAttempts = maxAttempts,
        cancelRetriesWhenNotGoogle = true,
        onProgress = onProgress
    )

    /**
     * Runs an immediate manual force-sync with visible progress and automatic retries on transient
     * failures (used by the Sync Status & Retry dialog / Sync Problem notification tap).
     */
    suspend fun forceSyncNow(
        timeoutMillis: Long = 35_000L,
        maxAttempts: Int = 3,
        onProgress: (SyncFlushProgress) -> Unit = {}
    ): Result<Unit> = executeForceFlush(
        timeoutMillis = timeoutMillis,
        maxAttempts = maxAttempts,
        cancelRetriesWhenNotGoogle = false,
        onProgress = onProgress
    )

    private suspend fun executeForceFlush(
        timeoutMillis: Long,
        maxAttempts: Int,
        cancelRetriesWhenNotGoogle: Boolean,
        onProgress: (SyncFlushProgress) -> Unit
    ): Result<Unit> {
        val safeMaxAttempts = maxAttempts.coerceIn(1, 5)
        val initialState = pendingStore.readState()
        if (!initialState.isGoogleAuthMode) {
            if (cancelRetriesWhenNotGoogle) {
                cancelScheduledRetries()
            }
            needsSignInReconcile.set(false)
            return Result.success(Unit)
        }

        onProgress(
            SyncFlushProgress(
                stage = "Checking internet connection and Google session…",
                attempt = 1,
                maxAttempts = safeMaxAttempts
            )
        )

        if (!connectivity.isOnlineNow()) {
            hadActiveIssue.set(true)
            pendingStore.markPending(null)
            onEvent(
                BackgroundSyncEvent.PendingOffline(
                    timestampMillis = clockMillis(),
                    pendingDeleteCount = initialState.pendingDeletes.size
                )
            )
            scheduleAttempt(delayMillis = nextBackoffDelayMillis(incrementFailure = false))
            return Result.failure(
                LogoutSyncBlockedException(
                    isOffline = true,
                    errorCode = "OFFLINE",
                    message = "OFFLINE: Device is offline; cloud sync is still pending."
                )
            )
        }

        if (gateway.currentAuthenticatedUid() == null) {
            val err = LogoutSyncBlockedException(
                isOffline = false,
                isAuthSessionMissing = true,
                errorCode = "AUTH_SESSION_MISSING",
                message = "AUTH_SESSION_MISSING: Google cloud session is missing or expired. Re-authenticate with Google to complete sync."
            )
            val retryDelay = handleAttemptFailure(err)
            scheduleAttempt(delayMillis = retryDelay)
            return Result.failure(err)
        }

        cancelScheduledRetries()

        val outcome: Result<Unit>? = withTimeoutOrNull(timeoutMillis) {
            runMutex.withLock {
                var lastFailure: LogoutSyncBlockedException? = null
                for (attempt in 1..safeMaxAttempts) {
                    if (!connectivity.isOnlineNow()) {
                        return@withLock Result.failure<Unit>(
                            LogoutSyncBlockedException(
                                isOffline = true,
                                errorCode = "OFFLINE",
                                message = "OFFLINE: Internet connection dropped while syncing."
                            )
                        )
                    }
                    if (gateway.currentAuthenticatedUid() == null) {
                        return@withLock Result.failure<Unit>(
                            LogoutSyncBlockedException(
                                isOffline = false,
                                isAuthSessionMissing = true,
                                errorCode = "AUTH_SESSION_MISSING",
                                message = "AUTH_SESSION_MISSING: Google cloud session expired during sync. Re-authenticate with Google."
                            )
                        )
                    }

                    val attemptResult = runSingleForceFlushPass(
                        attempt = attempt,
                        maxAttempts = safeMaxAttempts,
                        onProgress = onProgress
                    )
                    if (attemptResult.isSuccess) {
                        return@withLock attemptResult
                    }

                    val cause = attemptResult.exceptionOrNull()
                    val code = extractFirestoreErrorCode(cause)
                    val failedItems = extractFailedItemsSummary(cause)
                    val readable = extractReadableSyncError(cause)
                        .ifBlank { "Cloud sync failed." }
                    val authMissing = gateway.currentAuthenticatedUid() == null ||
                        code == "UNAUTHENTICATED" ||
                        code == "AUTH_SESSION_MISSING"
                    val offlineNow = !connectivity.isOnlineNow()
                    val blockedErr = if (cause is LogoutSyncBlockedException) {
                        cause
                    } else {
                        LogoutSyncBlockedException(
                            isOffline = offlineNow,
                            isAuthSessionMissing = authMissing,
                            errorCode = code,
                            failedItems = failedItems,
                            message = readable,
                            cause = cause
                        )
                    }
                    lastFailure = blockedErr

                    val canRetryTransient = attempt < safeMaxAttempts &&
                        !offlineNow &&
                        !authMissing &&
                        isTransientSyncError(cause)
                    if (!canRetryTransient) {
                        return@withLock Result.failure<Unit>(blockedErr)
                    }

                    val retryCodeLabel = code.ifBlank { "transient error" }
                    onProgress(
                        SyncFlushProgress(
                            stage = "Temporary issue ($retryCodeLabel). Retrying (${attempt + 1}/$safeMaxAttempts)…",
                            attempt = attempt + 1,
                            maxAttempts = safeMaxAttempts
                        )
                    )
                    val capDelay = if (attempt == 1) 800L else 1_600L
                    delay(minOf(backoffForAttempt(attempt), capDelay).coerceAtLeast(10L))
                }

                Result.failure(
                    lastFailure ?: LogoutSyncBlockedException(
                        isOffline = !connectivity.isOnlineNow(),
                        message = "Sync failed after $safeMaxAttempts attempts."
                    )
                )
            }
        }

        if (outcome == null) {
            val timeoutErr = LogoutSyncBlockedException(
                isOffline = !connectivity.isOnlineNow(),
                errorCode = "DEADLINE_EXCEEDED",
                message = "DEADLINE_EXCEEDED: Sync timed out while waiting for Firebase confirmation."
            )
            val retryDelay = handleAttemptFailure(timeoutErr)
            scheduleAttempt(delayMillis = retryDelay)
            return Result.failure(timeoutErr)
        }

        if (outcome.isFailure) {
            val err = outcome.exceptionOrNull() ?: LogoutSyncBlockedException(
                isOffline = !connectivity.isOnlineNow(),
                message = "Sync failed before logout."
            )
            val retryDelay = handleAttemptFailure(err)
            scheduleAttempt(delayMillis = retryDelay)
        }

        return outcome
    }

    private suspend fun runSingleForceFlushPass(
        attempt: Int,
        maxAttempts: Int,
        onProgress: (SyncFlushProgress) -> Unit
    ): Result<Unit> {
        // If initial sign-in reconcile never completed yet (e.g. user signed in offline),
        // reconcile non-destructively BEFORE pushing so empty local state never overwrites cloud.
        if (needsSignInReconcile.get()) {
            onProgress(
                SyncFlushProgress(
                    stage = "Reconciling cloud account data…",
                    attempt = attempt,
                    maxAttempts = maxAttempts
                )
            )
            val stateForReconcile = pendingStore.readState()
            val reconcileRes = gateway.reconcileOnSignIn(stateForReconcile.pendingDeletes)
            if (reconcileRes.isFailure) {
                return Result.failure(
                    reconcileRes.exceptionOrNull()
                        ?: IllegalStateException("Failed to finish cloud sign-in sync.")
                )
            }
            needsSignInReconcile.set(false)
        }

        // Loop up to 2 passes if a local mutation arrived mid-flush so pending state reliably clears.
        var pass = 0
        while (pass < 2) {
            pass++
            val epochBefore = mutationEpoch.get()
            val state = pendingStore.readState()

            if (state.pendingDeletes.isNotEmpty()) {
                onProgress(
                    SyncFlushProgress(
                        stage = "Syncing ${state.pendingDeletes.size} pending deletion(s)…",
                        attempt = attempt,
                        maxAttempts = maxAttempts
                    )
                )
                val deletesRes = flushPendingDeletes(state.pendingDeletes)
                if (deletesRes.isFailure) {
                    return Result.failure(
                        deletesRes.exceptionOrNull()
                            ?: IllegalStateException("Failed to sync pending deletions.")
                    )
                }
            }

            onProgress(
                SyncFlushProgress(
                    stage = "Uploading your latest records to Firebase…",
                    attempt = attempt,
                    maxAttempts = maxAttempts
                )
            )
            val pushRes = gateway.pushSnapshot()
            if (pushRes.isFailure) {
                return Result.failure(
                    pushRes.exceptionOrNull()
                        ?: IllegalStateException("Failed to upload local data to Firebase.")
                )
            }

            onProgress(
                SyncFlushProgress(
                    stage = "Confirming Firebase sync…",
                    attempt = attempt,
                    maxAttempts = maxAttempts
                )
            )
            val postState = pendingStore.readState()
            if (mutationEpoch.get() == epochBefore && postState.pendingDeletes.isEmpty()) {
                val now = clockMillis()
                val recovered = hadActiveIssue.getAndSet(false)
                pendingStore.markSynced(now)
                needsSignInReconcile.set(false)
                consecutiveFailures.set(0)
                onEvent(
                    BackgroundSyncEvent.SyncCompleted(
                        timestampMillis = now,
                        recoveredFromIssue = recovered,
                        isReconcile = false,
                        importedCloudItems = 0
                    )
                )
                return Result.success(Unit)
            }
        }

        return Result.failure(
            LogoutSyncBlockedException(
                isOffline = !connectivity.isOnlineNow(),
                errorCode = "ABORTED",
                message = "ABORTED: New local edits arrived while syncing; please retry sync."
            )
        )
    }

    fun hasPendingSignInReconcile(): Boolean = needsSignInReconcile.get()

    fun cancelForSignOut() {
        cancelScheduledRetries()
        needsSignInReconcile.set(false)
        consecutiveFailures.set(0)
        hadActiveIssue.set(false)
    }

    private fun cancelScheduledRetries() {
        synchronized(runnerLock) {
            runnerJob?.cancel()
            runnerJob = null
            wakeSignal.tryReceive()
        }
    }

    private fun scheduleAttempt(delayMillis: Long) {
        val safeDelay = delayMillis.coerceAtLeast(0L)
        synchronized(runnerLock) {
            wakeSignal.trySend(safeDelay)
            if (runnerJob?.isActive != true) {
                runnerJob = scope.launch(dispatcher) {
                    executeAttemptLoop()
                }
            }
        }
    }

    private suspend fun executeAttemptLoop() {
        var nextDelay: Long = wakeSignal.tryReceive().getOrNull() ?: 0L
        while (scope.isActive) {
            // Wait phase: a new mutation or connectivity-restored wake signal interrupts only the sleep,
            // never an in-flight Firestore network call.
            while (nextDelay > 0L && scope.isActive) {
                val wokenDelay = withTimeoutOrNull(nextDelay) {
                    wakeSignal.receive()
                }
                if (wokenDelay != null) {
                    nextDelay = wokenDelay.coerceAtLeast(0L)
                } else {
                    nextDelay = 0L
                }
            }
            if (!scope.isActive) return

            // Drain any stale signal before running the serialized attempt.
            wakeSignal.tryReceive()

            val retryDelayMillis: Long? = runMutex.withLock {
                performSingleSyncAttempt()
            }

            val wakeWhileRunning = wakeSignal.tryReceive().getOrNull()
            when {
                wakeWhileRunning != null -> nextDelay = wakeWhileRunning.coerceAtLeast(0L)
                retryDelayMillis != null -> nextDelay = retryDelayMillis.coerceAtLeast(10L)
                else -> {
                    val shouldContinue = synchronized(runnerLock) {
                        val lateWake = wakeSignal.tryReceive().getOrNull()
                        if (lateWake != null) {
                            nextDelay = lateWake.coerceAtLeast(0L)
                            true
                        } else {
                            runnerJob = null
                            false
                        }
                    }
                    if (!shouldContinue) return
                }
            }
        }
    }

    /**
     * Performs a single sync/reconcile pass.
     * Returns `null` when all work is complete (or user signed out), or a positive delay in ms
     * indicating when the next retry/follow-up pass should run.
     */
    private suspend fun performSingleSyncAttempt(): Long? {
        val stateBefore = pendingStore.readState()
        val uid = gateway.currentAuthenticatedUid()
        val signedInMode = stateBefore.isGoogleAuthMode

        if (!signedInMode) {
            needsSignInReconcile.set(false)
            consecutiveFailures.set(0)
            return null
        }

        val shouldReconcile = needsSignInReconcile.get()
        if (!stateBefore.hasAnyWork && !shouldReconcile) {
            consecutiveFailures.set(0)
            return null
        }

        val epochSnapshot = mutationEpoch.get()

        if (!connectivity.isOnlineNow()) {
            hadActiveIssue.set(true)
            pendingStore.markPending(null)
            onEvent(
                BackgroundSyncEvent.PendingOffline(
                    timestampMillis = clockMillis(),
                    pendingDeleteCount = stateBefore.pendingDeletes.size
                )
            )
            // Keep checking periodically while alive in case connectivity callback wasn't delivered;
            // onConnectivityRestored() wakes this immediately when online returns.
            return nextBackoffDelayMillis(incrementFailure = false)
        }

        if (uid == null) {
            // Google mode is persisted, waiting for FirebaseAuth session hydration on cold start
            // or user needs to re-authenticate with Google.
            hadActiveIssue.set(true)
            val attempt = consecutiveFailures.incrementAndGet()
            val retryDelay = backoffForAttempt(attempt)
            val msg = "AUTH_SESSION_MISSING: Google sign-in session is missing or expired. Re-authenticate with Google to sync."
            pendingStore.recordFailure(msg)
            onEvent(
                BackgroundSyncEvent.SyncFailed(
                    errorMessage = msg,
                    attemptCount = attempt,
                    nextRetryDelayMillis = retryDelay,
                    timestampMillis = clockMillis(),
                    errorCode = "AUTH_SESSION_MISSING"
                )
            )
            return retryDelay
        }

        return try {
            if (shouldReconcile) {
                val reconcileResult = gateway.reconcileOnSignIn(stateBefore.pendingDeletes)
                if (reconcileResult.isFailure) {
                    val err = reconcileResult.exceptionOrNull()
                    handleAttemptFailure(err ?: IllegalStateException("Cloud reconcile failed"))
                } else {
                    val importedCount = reconcileResult.getOrDefault(0)
                    needsSignInReconcile.set(false)
                    if (mutationEpoch.get() != epochSnapshot) {
                        // A new local mutation arrived while reconcile was running — push right away!
                        debounceMillis
                    } else {
                        val now = clockMillis()
                        val recovered = hadActiveIssue.getAndSet(false)
                        consecutiveFailures.set(0)
                        pendingStore.markSynced(now)
                        onEvent(
                            BackgroundSyncEvent.SyncCompleted(
                                timestampMillis = now,
                                recoveredFromIssue = recovered,
                                isReconcile = true,
                                importedCloudItems = importedCount
                            )
                        )
                        null
                    }
                }
            } else {
                val deleteResult = flushPendingDeletes(stateBefore.pendingDeletes)
                if (deleteResult.isFailure) {
                    handleAttemptFailure(
                        deleteResult.exceptionOrNull() ?: IllegalStateException("Cloud delete sync failed")
                    )
                } else {
                    val pushResult = gateway.pushSnapshot()
                    if (pushResult.isFailure) {
                        handleAttemptFailure(
                            pushResult.exceptionOrNull() ?: IllegalStateException("Cloud sync failed")
                        )
                    } else {
                        val stateAfter = pendingStore.readState()
                        if (mutationEpoch.get() != epochSnapshot || stateAfter.pendingDeletes.isNotEmpty()) {
                            // Another edit or delete happened mid-push; coalesce and push immediately.
                            debounceMillis
                        } else {
                            val now = clockMillis()
                            val recovered = hadActiveIssue.getAndSet(false)
                            consecutiveFailures.set(0)
                            pendingStore.markSynced(now)
                            onEvent(
                                BackgroundSyncEvent.SyncCompleted(
                                    timestampMillis = now,
                                    recoveredFromIssue = recovered,
                                    isReconcile = false,
                                    importedCloudItems = 0
                                )
                            )
                            null
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleAttemptFailure(e)
        }
    }

    private suspend fun flushPendingDeletes(pendingDeletes: Set<String>): Result<Unit> {
        for (docKey in pendingDeletes) {
            val res = gateway.deleteDocumentByPathKey(docKey)
            if (res.isFailure) return res
            pendingStore.removePendingDelete(docKey)
        }
        return Result.success(Unit)
    }

    private suspend fun handleAttemptFailure(error: Throwable): Long {
        runCatching {
            Log.w(TAG, "Background Firestore sync attempt failed; scheduling automatic retry", error)
        }
        hadActiveIssue.set(true)
        val attempt = consecutiveFailures.incrementAndGet()
        val retryDelay = backoffForAttempt(attempt)
        val errorCode = extractFirestoreErrorCode(error)
        val failedItems = extractFailedItemsSummary(error)
        val cleanMsg = extractReadableSyncError(error)
            .ifBlank { error.javaClass.simpleName }
        pendingStore.recordFailure(cleanMsg)
        onEvent(
            BackgroundSyncEvent.SyncFailed(
                errorMessage = cleanMsg,
                attemptCount = attempt,
                nextRetryDelayMillis = retryDelay,
                timestampMillis = clockMillis(),
                errorCode = errorCode,
                failedItems = failedItems
            )
        )
        return retryDelay
    }

    private fun nextBackoffDelayMillis(incrementFailure: Boolean): Long {
        val idx = if (incrementFailure) consecutiveFailures.incrementAndGet() else consecutiveFailures.get() + 1
        return backoffForAttempt(idx)
    }

    private fun backoffForAttempt(attempt: Int): Long {
        if (retryBackoffScheduleMillis.isEmpty()) return 5_000L
        val safeIndex = (attempt - 1).coerceIn(0, retryBackoffScheduleMillis.lastIndex)
        return retryBackoffScheduleMillis[safeIndex].coerceAtLeast(10L)
    }

    companion object {
        const val DEFAULT_DEBOUNCE_MILLIS = 600L
        const val LAUNCH_RETRY_DELAY_MILLIS = 250L
        const val RECONNECT_RETRY_DELAY_MILLIS = 250L
        val DEFAULT_BACKOFF_SCHEDULE_MILLIS = listOf(
            2_000L,
            5_000L,
            15_000L,
            30_000L,
            60_000L
        )
    }
}
