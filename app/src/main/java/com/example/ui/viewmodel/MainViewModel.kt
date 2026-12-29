package com.example.ui.viewmodel

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppUpdateCheckOutcome
import com.example.core.AppUpdateManager
import com.example.core.AppUpdateUiState
import com.example.core.DeviceTimeContext
import com.example.core.GoogleAccountProfile
import com.example.core.GoogleAuthManager
import com.example.core.NetworkConnectivityMonitor
import com.example.core.SharedPrefsAppUpdateStore
import com.example.core.SystemClockMonitor
import com.example.data.ai.GeminiAiService
import com.example.data.ai.InsightsSummaryHelper
import com.example.data.ai.LocalReceiptTextParser
import com.example.data.ai.LocalVoiceTransactionParser
import com.example.data.ai.MarketErrorCategory
import com.example.data.ai.ReceiptScanErrorCategory
import com.example.data.ai.SpeechEngineSource
import com.example.data.ai.TtsAudioPlayer
import com.example.data.ai.VoiceSummaryPlaybackListener
import com.example.data.ai.VoiceSummarySpeechEngine
import com.example.data.backup.BackupManager
import com.example.data.backup.DriveAuthErrorKind
import com.example.data.backup.DriveAuthOutcome
import com.example.data.backup.DriveAutoRestoreOutcome
import com.example.data.backup.DriveConsentExtraction
import com.example.data.backup.DriveSyncCoordinator
import com.example.data.backup.DriveSyncStatus
import com.example.data.backup.DriveSyncUiState
import com.example.data.backup.DriveUploadOutcome
import com.example.data.backup.GoogleDriveAuthHelper
import com.example.data.backup.GoogleDriveBackupService
import androidx.annotation.VisibleForTesting
import com.example.data.firebase.BackgroundSyncEvent
import com.example.data.firebase.CentralFirestoreSyncCoordinator
import com.example.data.firebase.DataStoreFirestorePendingStore
import com.example.data.firebase.DefaultFirestoreSyncGateway
import com.example.data.firebase.FirestoreFinanceRepository
import com.example.data.firebase.FirestorePayloadMapper
import com.example.data.firebase.FirestorePendingStore
import com.example.data.firebase.FirestoreReconcileMerger
import com.example.data.firebase.FirestoreSyncGateway
import com.example.data.firebase.PendingSyncSummary
import com.example.data.firebase.SyncConnectivityProvider
import com.example.data.firebase.extractFailedItemsSummary
import com.example.data.firebase.extractFirestoreErrorCode
import com.example.data.firebase.extractReadableSyncError
import com.example.data.local.AccountEntity
import com.example.data.local.AppDatabase
import com.example.data.local.CategoryBudgetEntity
import com.example.data.local.LoanEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserPrefs
import com.example.data.market.MarketDataRepository
import com.example.data.market.MarketSnapshot
import com.example.data.market.MarketSyncUiState
import com.example.data.model.AccountType
import com.example.data.model.AppColourTheme
import com.example.data.model.AppCurrency
import com.example.data.model.AppTab
import com.example.data.model.AppThemeMode
import com.example.data.model.AuthMode
import com.example.data.model.CategorySortMode
import com.example.data.model.CategorySpend
import com.example.data.model.CurrencyBudgetSummary
import com.example.data.model.CurrencyNetWorthSummary
import com.example.data.model.CurrencyStreakSummary
import com.example.data.model.DailyTrendPoint
import com.example.data.model.ExpenseCategory
import com.example.data.model.HomeLayoutStyle
import com.example.data.model.HomeSectionId
import com.example.data.model.InsightTimeFilter
import com.example.data.model.LoanType
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.MultiCurrencyBudgetStreakCalculator
import com.example.data.model.NetWorthSummary
import com.example.data.model.ReceiptScanResult
import com.example.data.model.SearchGroundingResult
import com.example.data.model.SmartAlert
import com.example.data.model.StartOfWeek
import com.example.data.model.TransactionType
import com.example.data.model.VoiceParsedTransaction
import com.example.data.repository.FinanceRepository
import com.example.data.support.CustomerSupportEngine
import com.example.data.support.SUPPORT_GREETING_REPLY_BN
import com.example.data.support.SUPPORT_INITIAL_GREETING_BN
import com.example.data.support.SUPPORT_OFFLINE_AI_NOTICE_BN
import com.example.data.support.SUPPORT_OFFLINE_GUIDE_FOOTER_BN
import com.example.data.support.SupportCategoryId
import com.example.data.support.SupportChatMessage
import com.example.data.support.SupportQuickOption
import com.example.data.support.SupportSender
import com.example.data.support.SupportUiState
import com.example.localization.AppLanguage
import com.example.localization.BdtFormatter
import com.example.localization.NotificationBatch1Strings
import com.example.localization.NotificationBatch3Strings
import com.example.notifications.AmarHisabNotificationManager
import com.example.notifications.NotificationActionRoute
import com.example.notifications.NotificationBatch1Triggers
import com.example.notifications.NotificationCategory
import com.example.notifications.NotificationLogItem
import com.example.notifications.NotificationTimeCalculator
import com.example.notifications.RecurringBillItem
import com.example.notifications.VoiceAlertHonorific
import com.example.notifications.VoiceAlertScriptBuilder
import com.example.notifications.VoiceAlertSpeaker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

private const val TAG = "MainViewModel"

data class AnalyticsSnapshot(
    val periodLabel: String = "",
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val netFlow: Double = 0.0,
    val dailyAverage: Double = 0.0,
    val peakAmount: Double = 0.0,
    val trendPoints: List<DailyTrendPoint> = emptyList(),
    val categoryBreakdown: List<CategorySpend> = emptyList(),
    val previousPeriodExpense: Double = 0.0,
    val previousPeriodIncome: Double = 0.0,
    val expenseChangePercent: Int? = null,
    val savingsRatePercent: Int? = null,
    val topCategory: CategorySpend? = null,
    val transactionCount: Int = 0,
    val incomeBreakdown: List<CategorySpend> = emptyList(),
    val investmentProfitInPeriod: Double = 0.0,
    val investmentProfitByCurrencyInPeriod: Map<String, Double> = emptyMap(),
    val capitalAllocatedInPeriod: Double = 0.0,
    val totalInvestedCapital: Double = 0.0,
    val cumulativeInvestmentProfit: Double = 0.0,
    val cumulativeInvestmentProfitByCurrency: Map<String, Double> = emptyMap()
)

data class MainUiState(
    val isPrefsLoaded: Boolean = false,
    val prefs: UserPrefs = UserPrefs(),
    val accounts: List<AccountEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val goals: List<SavingsGoalEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val categoryBudgets: List<CategoryBudgetEntity> = emptyList(),
    val totalLiquidBalance: Double = 0.0,
    val liquidBalancesByCurrency: Map<String, Double> = emptyMap(),
    val totalInvestedCapital: Double = 0.0,
    val investedBalancesByCurrency: Map<String, Double> = emptyMap(),
    val investmentProfitByAccountId: Map<Long, Double> = emptyMap(),
    val totalInvestmentProfit: Double = 0.0,
    val netWorth: NetWorthSummary = NetWorthSummary(),
    val spentThisMonth: Double = 0.0,
    val incomeThisMonth: Double = 0.0,
    val dailyAverageSpend: Double = 0.0,
    val todaySpend: Double = 0.0,
    val streakDays: Int = 0,
    val topCategories: List<CategorySpend> = emptyList(),
    val activeCurrencyCodes: List<String> = emptyList(),
    val currencyBudgetSummaries: List<CurrencyBudgetSummary> = emptyList(),
    val currencyStreakSummaries: List<CurrencyStreakSummary> = emptyList(),
    val currencyNetWorthSummaries: List<CurrencyNetWorthSummary> = emptyList(),
    val categorySpentByCurrency: Map<String, Map<ExpenseCategory, Double>> = emptyMap(),
    val categorySpentMap: Map<ExpenseCategory, Double> = emptyMap(),
    val smartAlerts: List<SmartAlert> = emptyList(),
    val selectedTab: AppTab = AppTab.HOME,
    val showAccountsScreen: Boolean = false,
    val showSettingsScreen: Boolean = false,
    val showLiveMarketScreen: Boolean = false,
    val insightFilter: InsightTimeFilter = InsightTimeFilter.THIS_MONTH,
    val insightMonthOffset: Int = 0,
    val analytics: AnalyticsSnapshot = AnalyticsSnapshot(),
    val deviceTimeContext: DeviceTimeContext = DeviceTimeContext.current()
)

sealed interface ReceiptScanUiState {
    data object Idle : ReceiptScanUiState
    data object Loading : ReceiptScanUiState
    data class Success(val result: ReceiptScanResult) : ReceiptScanUiState
    data class Error(
        val message: String,
        val guidance: String = "",
        val category: ReceiptScanErrorCategory = ReceiptScanErrorCategory.GENERAL
    ) : ReceiptScanUiState
}

sealed interface SearchAiUiState {
    data object Idle : SearchAiUiState
    data object Loading : SearchAiUiState
    data class Success(val result: SearchGroundingResult) : SearchAiUiState
    data class Error(
        val message: String,
        val category: MarketErrorCategory = MarketErrorCategory.GENERAL,
        val failedQuery: String = ""
    ) : SearchAiUiState
}

sealed interface VoiceParseUiState {
    data object Idle : VoiceParseUiState
    data object Loading : VoiceParseUiState
    data class Success(val result: VoiceParsedTransaction) : VoiceParseUiState
    data class Error(val message: String) : VoiceParseUiState
}

sealed interface TtsUiState {
    data object Idle : TtsUiState
    data object Generating : TtsUiState
    data class Playing(
        val script: String,
        val progress: Float = 0f,
        val currentChunkIndex: Int = 0,
        val totalChunks: Int = 1,
        val engineLabel: String = "",
        val voiceLocaleLabel: String = ""
    ) : TtsUiState
    data class Paused(
        val script: String,
        val progress: Float = 0f,
        val currentChunkIndex: Int = 0,
        val totalChunks: Int = 1,
        val engineLabel: String = "",
        val voiceLocaleLabel: String = ""
    ) : TtsUiState
    data class Completed(
        val script: String,
        val totalChunks: Int = 1,
        val engineLabel: String = "",
        val voiceLocaleLabel: String = ""
    ) : TtsUiState
    data class Error(
        val message: String,
        val category: MarketErrorCategory = MarketErrorCategory.GENERAL,
        val script: String = ""
    ) : TtsUiState
}

data class BackupMessage(val text: String, val isError: Boolean = false)

enum class LogoutSyncAction {
    LOG_OUT_TO_WELCOME,
    SWITCH_TO_GUEST
}

data class LogoutGuardState(
    val isSyncingBeforeLogout: Boolean = false,
    val showWarningDialog: Boolean = false,
    val isOfflineReason: Boolean = false,
    val isAuthSessionMissing: Boolean = false,
    val progressMessage: String = "",
    val currentAttempt: Int = 1,
    val maxAttempts: Int = 3,
    val errorCode: String = "",
    val errorDetail: String = "",
    val failedItems: List<String> = emptyList(),
    val retryFeedbackMessage: String = "",
    val retryAttemptCount: Int = 0,
    val pendingSummary: PendingSyncSummary = PendingSyncSummary(),
    val pendingAction: LogoutSyncAction = LogoutSyncAction.LOG_OUT_TO_WELCOME
)

data class SyncStatusDialogState(
    val visible: Boolean = false,
    val isSyncing: Boolean = false,
    val syncSucceeded: Boolean = false,
    val isOfflineReason: Boolean = false,
    val isAuthSessionMissing: Boolean = false,
    val progressMessage: String = "",
    val currentAttempt: Int = 1,
    val maxAttempts: Int = 3,
    val errorCode: String = "",
    val errorDetail: String = "",
    val failedItems: List<String> = emptyList(),
    val pendingSummary: PendingSyncSummary = PendingSyncSummary()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val repository = FinanceRepository(db)
    private val prefsRepo = UserPreferencesRepository(application)
    private val initialStartupPrefs = com.example.data.local.StartupThemeCache.seedInitialPrefs(application)
    private val aiService = GeminiAiService()
    private val ttsPlayer = TtsAudioPlayer(application)
    private val voiceSummaryEngine = VoiceSummarySpeechEngine.createDefault(application, aiService, ttsPlayer)
    private val connectivityMonitor = NetworkConnectivityMonitor(application)
    private val systemClockMonitor = SystemClockMonitor(application)
    private val marketRepository = MarketDataRepository(application)
    private val driveSyncCoordinator = DriveSyncCoordinator()
    private val firestoreRepo = FirestoreFinanceRepository(application)
    private enum class BackgroundSyncAlertKind {
        SYNC_FAILED,
        LOGOUT_OFFLINE,
        LOGOUT_SYNC_INCOMPLETE
    }

    private data class BackgroundTaskAlertRecord(
        val id: String,
        val kind: BackgroundSyncAlertKind,
        val isWarning: Boolean,
        val timestampMillis: Long,
        val actionRoute: NotificationActionRoute = NotificationActionRoute.OPEN_SYNC_RETRY,
        val errorCode: String = "",
        val errorDetail: String = "",
        val failedItems: List<String> = emptyList()
    )
    private val _backgroundTaskAlerts = MutableStateFlow<Map<String, BackgroundTaskAlertRecord>>(emptyMap())
    private var centralSyncCoordinator: CentralFirestoreSyncCoordinator = CentralFirestoreSyncCoordinator(
        scope = viewModelScope,
        gateway = DefaultFirestoreSyncGateway(firestoreRepo, db, prefsRepo),
        pendingStore = DataStoreFirestorePendingStore(prefsRepo),
        connectivity = SyncConnectivityProvider { connectivityMonitor.refreshNow() },
        onEvent = ::handleBackgroundSyncEvent
    )
    private val attemptedCustomLabelTranslations: MutableSet<String> =
        java.util.Collections.synchronizedSet(mutableSetOf())

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    private val _showAccountsScreen = MutableStateFlow(false)
    private val _showSettingsScreen = MutableStateFlow(false)
    private val _showLiveMarketScreen = MutableStateFlow(false)
    private val _insightFilter = MutableStateFlow(InsightTimeFilter.THIS_MONTH)
    private val _insightMonthOffset = MutableStateFlow(0)

    private val _isAppUnlocked = MutableStateFlow(false)
    val isAppUnlocked: StateFlow<Boolean> = _isAppUnlocked.asStateFlow()

    private var lastBackgroundedAtMillis: Long = 0L

    private val _backupStatus = MutableStateFlow<BackupMessage?>(null)
    val backupStatus: StateFlow<BackupMessage?> = _backupStatus.asStateFlow()

    private val _logoutGuardState = MutableStateFlow(LogoutGuardState())
    val logoutGuardState: StateFlow<LogoutGuardState> = _logoutGuardState.asStateFlow()

    private val _syncStatusDialogState = MutableStateFlow(SyncStatusDialogState())
    val syncStatusDialogState: StateFlow<SyncStatusDialogState> = _syncStatusDialogState.asStateFlow()

    private val _logoutSyncStatusNotice = MutableStateFlow<String?>(null)
    val logoutSyncStatusNotice: StateFlow<String?> = _logoutSyncStatusNotice.asStateFlow()

    private val appUpdateManager = AppUpdateManager(
        prefsStore = SharedPrefsAppUpdateStore(application)
    )
    private val _appUpdateState = MutableStateFlow(AppUpdateUiState())
    val appUpdateState: StateFlow<AppUpdateUiState> = _appUpdateState.asStateFlow()
    @Volatile
    private var isAutoUpdateCheckInFlight: Boolean = false

    private enum class DrivePendingAction {
        AUTO_RESTORE_OR_SYNC,
        FORCE_RESTORE,
        SYNC_NOW
    }

    private val _driveSyncState = MutableStateFlow(DriveSyncUiState())
    val driveSyncState: StateFlow<DriveSyncUiState> = _driveSyncState.asStateFlow()

    private val _pendingDriveConsent = MutableStateFlow<PendingIntent?>(null)
    val pendingDriveConsent: StateFlow<PendingIntent?> = _pendingDriveConsent.asStateFlow()

    private var cachedDriveAccessToken: String? = null
    private var pendingDriveConsentAction: DrivePendingAction = DrivePendingAction.AUTO_RESTORE_OR_SYNC
    @Volatile
    private var isDriveRestoreInProgress: Boolean = false
    @Volatile
    private var isDriveSyncRunning: Boolean = false
    @Volatile
    private var driveSyncRequestedWhileRunning: Boolean = false
    private var driveAutoSyncDebounceJob: Job? = null
    private var lastObservedDbSignature: Int? = null
    private var lastObservedPrefSignature: Int? = null
    private var hasCheckedStartupDriveSync: Boolean = false

    private val _receiptState = MutableStateFlow<ReceiptScanUiState>(ReceiptScanUiState.Idle)
    val receiptState: StateFlow<ReceiptScanUiState> = _receiptState.asStateFlow()

    private val _searchAiState = MutableStateFlow<SearchAiUiState>(SearchAiUiState.Idle)
    val searchAiState: StateFlow<SearchAiUiState> = _searchAiState.asStateFlow()

    private val _voiceState = MutableStateFlow<VoiceParseUiState>(VoiceParseUiState.Idle)
    val voiceState: StateFlow<VoiceParseUiState> = _voiceState.asStateFlow()

    private val _ttsState = MutableStateFlow<TtsUiState>(TtsUiState.Idle)
    val ttsState: StateFlow<TtsUiState> = _ttsState.asStateFlow()

    private val _isMarketSyncing = MutableStateFlow(false)
    private val _lastMarketSyncFailed = MutableStateFlow(false)
    private val _lastMarketSyncAttemptedMillis = MutableStateFlow(0L)
    val marketSyncState: StateFlow<MarketSyncUiState> = combine(
        marketRepository.snapshotFlow,
        connectivityMonitor.isOnline,
        _isMarketSyncing,
        _lastMarketSyncFailed,
        _lastMarketSyncAttemptedMillis
    ) { snapshot, isOnline, isSyncing, lastSyncFailed, lastAttemptedMillis ->
        MarketSyncUiState(
            snapshot = snapshot,
            isOnline = isOnline,
            isSyncing = isSyncing,
            lastSyncFailed = lastSyncFailed && isOnline,
            lastAttemptedMillis = lastAttemptedMillis
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MarketSyncUiState(isOnline = connectivityMonitor.isOnline.value)
    )

    private var supportMessageCounter = 0L
    private val _supportState = MutableStateFlow(
        SupportUiState(isOnline = connectivityMonitor.isOnline.value)
    )
    val supportUiState: StateFlow<SupportUiState> = combine(
        _supportState,
        connectivityMonitor.isOnline
    ) { state, online ->
        state.copy(isOnline = online)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SupportUiState(isOnline = connectivityMonitor.isOnline.value)
    )

    private data class PendingDashboardLayout(
        val layoutStyle: HomeLayoutStyle,
        val order: List<HomeSectionId>,
        val hidden: Set<HomeSectionId>
    )

    private val _pendingDashboardLayout = MutableStateFlow<PendingDashboardLayout?>(null)
    private val _pendingAccountOrder = MutableStateFlow<List<Long>?>(null)

    private val screenNavFlow = combine(
        _selectedTab,
        _showAccountsScreen,
        _showSettingsScreen,
        _showLiveMarketScreen
    ) { tab, showAccounts, showSettings, showLiveMarket ->
        ScreenNavState(tab, showAccounts, showSettings, showLiveMarket)
    }

    private val navAndFilterFlow = combine(
        screenNavFlow,
        _insightFilter,
        _insightMonthOffset
    ) { screenNav, filter, monthOffset ->
        NavFilterState(
            tab = screenNav.tab,
            showAccounts = screenNav.showAccounts,
            showSettings = screenNav.showSettings,
            showLiveMarket = screenNav.showLiveMarket,
            filter = filter,
            monthOffset = monthOffset
        )
    }

    private val dbFlow = combine(
        repository.accounts,
        repository.transactions,
        repository.goals,
        repository.loans,
        repository.categoryBudgets
    ) { accounts, transactions, goals, loans, categoryBudgets ->
        DbSnapshot(accounts, transactions, goals, loans, categoryBudgets)
    }

    private val _dismissedAlertSignatures = MutableStateFlow<Set<String>>(emptySet())

    private data class RuntimeOverlayState(
        val timeContext: DeviceTimeContext,
        val marketSnapshot: MarketSnapshot,
        val dismissedAlertSignatures: Set<String>,
        val backgroundTaskAlerts: Map<String, BackgroundTaskAlertRecord>
    )

    private val timeAndMarketFlow = combine(
        systemClockMonitor.timeContext,
        marketRepository.snapshotFlow,
        _dismissedAlertSignatures,
        _backgroundTaskAlerts
    ) { timeCtx, snapshot, dismissed, bgAlerts ->
        RuntimeOverlayState(timeCtx, snapshot, dismissed, bgAlerts)
    }

    private val effectivePrefsFlow = combine(
        prefsRepo.userPrefs,
        _pendingDashboardLayout,
        _pendingAccountOrder
    ) { prefs, pendingLayout, pendingAccountOrder ->
        var resolved = prefs
        if (pendingLayout != null) {
            resolved = resolved.copy(
                homeLayoutStyle = pendingLayout.layoutStyle,
                homeSectionOrder = pendingLayout.order,
                hiddenHomeSections = pendingLayout.hidden
            )
        }
        if (pendingAccountOrder != null) {
            resolved = resolved.copy(accountOrder = pendingAccountOrder)
        }
        resolved
    }

    val uiState: StateFlow<MainUiState> = combine(
        effectivePrefsFlow,
        dbFlow,
        navAndFilterFlow,
        timeAndMarketFlow
    ) { effectivePrefs, dbData, nav, runtime ->
        buildMainUiState(
            prefs = effectivePrefs,
            dbData = dbData,
            nav = nav,
            timeContext = runtime.timeContext,
            marketSnapshot = runtime.marketSnapshot,
            dismissedAlertSignatures = runtime.dismissedAlertSignatures,
            backgroundTaskAlerts = runtime.backgroundTaskAlerts
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = MainUiState(prefs = initialStartupPrefs)
    )

    init {
        runCatching { connectivityMonitor.start() }
            .onFailure { Log.w(TAG, "Connectivity monitor failed to start", it) }
        runCatching { systemClockMonitor.start() }
            .onFailure { Log.w(TAG, "System clock monitor failed to start", it) }
        runCatching { AmarHisabNotificationManager.ensureChannels(application) }
            .onFailure { Log.w(TAG, "Notification channels init skipped", it) }
        // Upgrade legacy default categories & historical transaction tags idempotently on launch
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                com.example.data.model.CategorySystemMigrator.migrateDatabaseAndPrefs(
                    db = db,
                    prefsRepo = prefsRepo
                )
            }.onFailure { Log.w(TAG, "Category catalog migration skipped", it) }
        }
        // Preserve & upgrade any stored low-res Google photoURL (=s96-c -> =s400-c) on launch
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val firebasePhoto = GoogleAuthManager.currentFirebasePhotoUrl(application)
                prefsRepo.upgradeStoredGoogleAvatarIfNeeded(firebasePhoto)
            }
        }
        // Keep a crisp high-resolution circular avatar cached on disk for instant, offline-safe notification banners
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.userPrefs
                .distinctUntilChanged { old, new -> old.effectiveAvatarUrl == new.effectiveAvatarUrl }
                .collect { prefs ->
                    runCatching {
                        com.example.notifications.NotificationVisualProvider.syncProfileAvatarCache(
                            context = getApplication(),
                            rawAvatarUrl = prefs.effectiveAvatarUrl
                        )
                    }
                }
        }
        // Resume any persisted pending Firestore sync immediately on every app launch.
        centralSyncCoordinator.onAppLaunch()
        // Automatically sync live exchange rates & XAU gold spot on launch
        // and whenever internet connectivity is restored (15-min freshness window).
        viewModelScope.launch {
            connectivityMonitor.isOnline.collect { online ->
                if (online) {
                    val cached = marketRepository.getCachedSnapshot()
                    if (cached.isFreshSyncNeeded()) {
                        refreshMarketRates(force = false)
                    }
                    centralSyncCoordinator.onConnectivityRestored()
                    schedulePendingCustomCategoryTranslations(uiState.value.prefs.language)
                }
            }
        }
        // Automatically schedule/reschedule local-timezone reminders whenever notification settings,
        // loans, or the device's timezone change.
        viewModelScope.launch {
            combine(
                prefsRepo.userPrefs,
                repository.loans,
                systemClockMonitor.timeContext
            ) { prefs, loans, timeCtx ->
                Triple(prefs, loans, timeCtx.timeZoneId)
            }
                .distinctUntilChanged { old, new ->
                    old.third == new.third &&
                        old.second == new.second &&
                        old.first.language == new.first.language &&
                        old.first.notifDailyReminderEnabled == new.first.notifDailyReminderEnabled &&
                        old.first.notifDailyReminderHour == new.first.notifDailyReminderHour &&
                        old.first.notifDailyReminderMinute == new.first.notifDailyReminderMinute &&
                        old.first.voiceAlertEnabled == new.first.voiceAlertEnabled &&
                        old.first.voiceAlertHonorific == new.first.voiceAlertHonorific &&
                        old.first.notifLoanReminders == new.first.notifLoanReminders &&
                        old.first.notifLoanDayBeforeEnabled == new.first.notifLoanDayBeforeEnabled &&
                        old.first.notifLoanReminderHour == new.first.notifLoanReminderHour &&
                        old.first.notifLoanReminderMinute == new.first.notifLoanReminderMinute &&
                        old.first.notifRecurringBillEnabled == new.first.notifRecurringBillEnabled &&
                        old.first.recurringBills == new.first.recurringBills &&
                        old.first.notifPeriodicSummaryEnabled == new.first.notifPeriodicSummaryEnabled &&
                        old.first.notifBackupEnabled == new.first.notifBackupEnabled &&
                        old.first.lastUserBackupAtMillis == new.first.lastUserBackupAtMillis &&
                        old.first.startOfWeek == new.first.startOfWeek
                }
                .collect { (prefs, loans, tzId) ->
                    runCatching {
                        AmarHisabNotificationManager.scheduleAllReminders(
                            context = getApplication(),
                            prefs = prefs,
                            loans = loans,
                            nowMillis = System.currentTimeMillis(),
                            timeZone = TimeZone.getTimeZone(tzId)
                        )
                    }.onFailure { e ->
                        Log.w(TAG, "Reminder scheduling skipped", e)
                    }
                }
        }
    }

    fun refreshSystemTime(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ) {
        systemClockMonitor.refreshNow(nowMillis, timeZone)
    }

    fun onAppResumed() {
        refreshSystemTime()
        refreshMarketRates(force = false)
        centralSyncCoordinator.onAppResumed()
        evaluateDueTomorrowRecurringBillsIfNeeded()
        evaluateDuePeriodicSummariesIfNeeded()
        evaluateBackupReminderIfNeeded()
    }

    private fun evaluateDueTomorrowRecurringBillsIfNeeded() = viewModelScope.launch(Dispatchers.IO) {
        runCatching {
            val prefs = prefsRepo.userPrefs.first()
            if (!prefs.notifRecurringBillEnabled || prefs.recurringBills.isEmpty()) return@launch
            val triggered = AmarHisabNotificationManager.evaluateDueTomorrowRecurringBills(
                context = getApplication(),
                prefs = prefs,
                nowMillis = System.currentTimeMillis(),
                timeZone = systemClockMonitor.timeContext.value.timeZone
            )
            triggered.forEach { item ->
                prefsRepo.appendNotificationLogEntry(item)
            }
        }.onFailure { e ->
            Log.w(TAG, "Recurring bill reminder evaluation skipped", e)
        }
    }

    private fun evaluateDuePeriodicSummariesIfNeeded() = viewModelScope.launch(Dispatchers.IO) {
        runCatching {
            val prefs = prefsRepo.userPrefs.first()
            if (!prefs.notifPeriodicSummaryEnabled || !prefs.hasCompletedWelcome) return@launch
            val transactions = db.transactionDao().getAllTransactionsOnce()
            if (transactions.isEmpty()) return@launch
            val triggered = AmarHisabNotificationManager.evaluateDuePeriodicSummariesIfNeeded(
                context = getApplication(),
                prefs = prefs,
                transactions = transactions,
                marketSnapshot = marketSyncState.value.snapshot,
                nowMillis = System.currentTimeMillis(),
                timeZone = systemClockMonitor.timeContext.value.timeZone
            )
            triggered.forEach { item ->
                prefsRepo.appendNotificationLogEntry(item)
            }
        }.onFailure { e ->
            Log.w(TAG, "Periodic summary evaluation skipped", e)
        }
    }

    private fun evaluateBackupReminderIfNeeded() = viewModelScope.launch(Dispatchers.IO) {
        runCatching {
            val prefs = prefsRepo.userPrefs.first()
            if (!prefs.notifBackupEnabled || !prefs.hasCompletedWelcome) return@launch
            val entry = AmarHisabNotificationManager.postBackupReminderIfNeeded(
                context = getApplication(),
                prefs = prefs,
                nowMillis = System.currentTimeMillis(),
                timeZone = systemClockMonitor.timeContext.value.timeZone
            )
            if (entry != null) {
                prefsRepo.appendNotificationLogEntry(entry)
            }
        }.onFailure { e ->
            Log.w(TAG, "Backup reminder evaluation skipped", e)
        }
    }

    fun refreshMarketRates(force: Boolean = true) {
        if (_isMarketSyncing.value) return
        val online = connectivityMonitor.refreshNow()
        if (!online) return
        viewModelScope.launch {
            if (!force) {
                val cached = marketRepository.getCachedSnapshot()
                if (!cached.isFreshSyncNeeded()) return@launch
            }
            _isMarketSyncing.value = true
            _lastMarketSyncAttemptedMillis.value = System.currentTimeMillis()
            try {
                val updated = marketRepository.syncLiveMarketRates()
                _lastMarketSyncFailed.value = (updated == null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _lastMarketSyncFailed.value = true
                Log.w(TAG, "Market rate auto-sync fell back to cache", e)
            } finally {
                _isMarketSyncing.value = false
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _showAccountsScreen.value = false
        _showSettingsScreen.value = false
        _showLiveMarketScreen.value = false
        _selectedTab.value = tab
    }

    fun openAccountsScreen() {
        _showSettingsScreen.value = false
        _showLiveMarketScreen.value = false
        _showAccountsScreen.value = true
    }

    fun closeAccountsScreen() {
        _showAccountsScreen.value = false
    }

    fun openSettingsScreen() {
        _showAccountsScreen.value = false
        _showLiveMarketScreen.value = false
        _showSettingsScreen.value = true
    }

    fun closeSettingsScreen() {
        _showSettingsScreen.value = false
    }

    fun openLiveMarketScreen() {
        _showAccountsScreen.value = false
        _showSettingsScreen.value = false
        _showLiveMarketScreen.value = true
        refreshMarketRates(force = false)
    }

    fun closeLiveMarketScreen() {
        _showLiveMarketScreen.value = false
    }

    fun setInsightFilter(filter: InsightTimeFilter) {
        _insightFilter.value = filter
        if (filter == InsightTimeFilter.THIS_MONTH) _insightMonthOffset.value = 0
        if (filter == InsightTimeFilter.LAST_MONTH) _insightMonthOffset.value = -1
    }

    fun shiftInsightMonth(delta: Int) {
        _insightFilter.value = InsightTimeFilter.THIS_MONTH
        _insightMonthOffset.value = (_insightMonthOffset.value + delta).coerceIn(-12, 0)
    }

    fun unlockApp() {
        _isAppUnlocked.value = true
    }

    fun markLaunchPermissionsRequested() = viewModelScope.launch {
        prefsRepo.setLaunchPermissionsRequested(true)
    }

    fun lockAppNow() {
        _isAppUnlocked.value = false
    }

    fun toggleLanguage() = viewModelScope.launch {
        val current = uiState.value.prefs.language
        val next = if (current == AppLanguage.BN) AppLanguage.EN else AppLanguage.BN
        prefsRepo.toggleLanguage(current)
        scheduleCentralFirestoreSync()
        schedulePendingCustomCategoryTranslations(next)
    }

    fun setLanguage(language: AppLanguage) = viewModelScope.launch {
        prefsRepo.setLanguage(language)
        scheduleCentralFirestoreSync()
        schedulePendingCustomCategoryTranslations(language)
    }

    fun toggleDarkTheme(currentResolvedDark: Boolean = uiState.value.prefs.isDarkTheme) = viewModelScope.launch {
        prefsRepo.toggleDarkTheme(currentResolvedDark)
        scheduleCentralFirestoreSync()
    }

    fun togglePrivacyBalances() = viewModelScope.launch {
        val next = !uiState.value.prefs.hideBalances
        prefsRepo.setHideBalances(next)
        scheduleCentralFirestoreSync()
    }

    fun setPrivacyBalances(hidden: Boolean) = viewModelScope.launch {
        prefsRepo.setHideBalances(hidden)
        scheduleCentralFirestoreSync()
    }

    fun setDarkTheme(isDark: Boolean) = viewModelScope.launch {
        prefsRepo.setDarkTheme(isDark)
        scheduleCentralFirestoreSync()
    }

    fun setThemeMode(mode: AppThemeMode) = viewModelScope.launch {
        prefsRepo.setThemeMode(mode)
        scheduleCentralFirestoreSync()
    }

    fun setColourTheme(theme: AppColourTheme) = viewModelScope.launch {
        prefsRepo.setColourTheme(theme)
        scheduleCentralFirestoreSync()
    }

    fun setCustomThemeColor(colorArgb: Long) = viewModelScope.launch {
        prefsRepo.setCustomThemeColor(colorArgb)
        scheduleCentralFirestoreSync()
    }

    fun updateProfileAndBudget(name: String, budget: Double) = viewModelScope.launch {
        prefsRepo.updateProfileAndBudget(name, budget)
        scheduleCentralFirestoreSync()
    }

    fun updateProfileAndCurrencyBudgets(
        name: String,
        budgetsByCurrency: Map<String, Double>
    ) = viewModelScope.launch {
        prefsRepo.updateProfileAndCurrencyBudgets(name, budgetsByCurrency)
        scheduleCentralFirestoreSync()
    }

    fun updateCurrencyMonthlyBudget(currencyCode: String, budget: Double) = viewModelScope.launch {
        prefsRepo.updateCurrencyMonthlyBudget(currencyCode, budget)
        scheduleCentralFirestoreSync()
    }

    fun updateDisplayName(name: String) = viewModelScope.launch {
        prefsRepo.updateDisplayName(name)
        scheduleCentralFirestoreSync()
    }

    fun updateProfileAvatarFromUri(uri: Uri) = viewModelScope.launch {
        val currentMode = uiState.value.prefs.authMode
        val prefix = if (currentMode == AuthMode.GOOGLE) "google_avatar_" else "guest_avatar_"
        val savedUri = withContext(Dispatchers.IO) {
            try {
                val app = getApplication<Application>()
                val avatarDir = File(app.filesDir, "avatars").apply { mkdirs() }
                avatarDir.listFiles()?.forEach { existing ->
                    if (existing.isFile && existing.name.startsWith(prefix)) {
                        existing.delete()
                    }
                }
                val destFile = File(avatarDir, "${prefix}${System.currentTimeMillis()}.jpg")
                app.contentResolver.openInputStream(uri)?.use { input ->
                    destFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext null
                if (destFile.length() > 0L) Uri.fromFile(destFile).toString() else null
            } catch (e: Exception) {
                Log.w(TAG, "Failed to save profile avatar locally", e)
                null
            }
        }
        if (savedUri != null) {
            prefsRepo.setCustomAvatarForMode(savedUri, currentMode)
            if (currentMode == AuthMode.GOOGLE) {
                val encodeOutcome = withContext(Dispatchers.IO) {
                    com.example.data.firebase.AvatarSyncCodec.encodeLocalAvatarToBase64(savedUri)
                }
                if (encodeOutcome is com.example.data.firebase.AvatarSyncCodec.EncodeResult.TooLarge) {
                    val maxKb = encodeOutcome.maxBytes / 1024
                    val isBn = uiState.value.prefs.language == AppLanguage.BN
                    _backupStatus.value = BackupMessage(
                        text = if (isBn) {
                            "কাস্টম ছবি এই ফোনে সেভ হয়েছে, তবে কমপ্রেস করার পরও ${maxKb}KB-এর বেশি হওয়ায় ক্লাউড প্রোফাইলে সিঙ্ক করা যাবে না। ছোট ছবি বা প্রিসেট অ্যাভাটার ব্যবহার করুন।"
                        } else {
                            "Custom avatar saved on this device, but it exceeds the ${maxKb}KB cloud profile sync limit even after compression. Choose a smaller photo or a preset avatar to sync across devices."
                        },
                        isError = false
                    )
                }
                scheduleCentralFirestoreSync()
            }
        }
    }

    fun selectPresetAvatar(presetId: String) = viewModelScope.launch {
        val currentMode = prefsRepo.userPrefs.first().authMode
        prefsRepo.setCustomAvatarForMode(presetId, currentMode)
        if (currentMode == AuthMode.GOOGLE) {
            scheduleCentralFirestoreSync()
        }
    }

    fun resetProfileAvatar() = viewModelScope.launch {
        val currentMode = prefsRepo.userPrefs.first().authMode
        val prefix = if (currentMode == AuthMode.GOOGLE) "google_avatar_" else "guest_avatar_"
        withContext(Dispatchers.IO) {
            try {
                val avatarDir = File(getApplication<Application>().filesDir, "avatars")
                avatarDir.listFiles()?.forEach { existing ->
                    if (existing.isFile && existing.name.startsWith(prefix)) {
                        existing.delete()
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to delete profile avatar files", e)
            }
        }
        prefsRepo.setCustomAvatarForMode("", currentMode)
        if (currentMode == AuthMode.GOOGLE) {
            scheduleCentralFirestoreSync()
        }
    }

    fun updateGuestAvatarFromUri(uri: Uri) = updateProfileAvatarFromUri(uri)

    fun clearGuestAvatar() = resetProfileAvatar()

    /**
     * Guest Mode always starts completely empty with a fresh setup and never displays
     * any previous Google account data or leftover personal customizations.
     */
    fun continueAsGuest(language: AppLanguage) = viewModelScope.launch {
        _logoutGuardState.value = LogoutGuardState()
        _syncStatusDialogState.value = SyncStatusDialogState()
        driveAutoSyncDebounceJob?.cancel()
        driveAutoSyncDebounceJob = null
        centralSyncCoordinator.cancelForSignOut()
        clearBackgroundTaskAlert(BG_TASK_FIRESTORE_SYNC_ID)
        AmarHisabNotificationManager.clearSyncProblemState(getApplication())
        cachedDriveAccessToken = null
        _pendingDriveConsent.value = null
        hasCheckedStartupDriveSync = false
        wipeLocalPersonalData(returnToWelcome = false)
        _driveSyncState.value = DriveSyncUiState(status = DriveSyncStatus.SIGNED_OUT)
    }

    fun completeLocalProfileSetup(displayName: String) = viewModelScope.launch {
        _backupStatus.value = null
        prefsRepo.completeWelcomeAsGuest(displayName.trim().ifBlank { null })
    }

    fun linkGoogleProfile(profile: GoogleAccountProfile) = viewModelScope.launch {
        _logoutGuardState.value = LogoutGuardState()
        driveAutoSyncDebounceJob?.cancel()
        driveAutoSyncDebounceJob = null
        cachedDriveAccessToken = null
        _pendingDriveConsent.value = null

        val currentPrefs = prefsRepo.userPrefs.first()
        val incomingEmail = profile.email.trim().lowercase()
        val previousOwner = currentPrefs.lastLocalOwnerEmail
            .ifBlank { currentPrefs.userEmail }
            .trim()
            .lowercase()
        val isComingFromGuest = currentPrefs.authMode == AuthMode.GUEST
        val isSwitchingToDifferentUser = previousOwner.isNotBlank() &&
            incomingEmail.isNotBlank() &&
            previousOwner != incomingEmail

        // Strict isolation:
        // - Guest entries must NEVER merge into a Google account on sign-in.
        // - Switching from Google User A to Google User B must NEVER leak User A's records.
        // - Re-authenticating while already in the SAME Google session preserves newer local entries.
        if (isComingFromGuest || isSwitchingToDifferentUser) {
            wipeLocalPersonalData(returnToWelcome = false)
        }

        prefsRepo.linkGoogleAccount(
            displayName = profile.displayName,
            email = profile.email,
            avatarUrl = profile.avatarUrl
        )
        hasCheckedStartupDriveSync = true
        // Connect central data store to Firestore in the background (non-blocking).
        // On a freshly wiped local store (after logout or Guest sign-in), hydrates the Google
        // account's complete cloud data & customizations; on same-account re-auth, merges
        // non-destructively without deleting newer local entries.
        centralSyncCoordinator.reconcileAfterSignIn()
    }

    fun dismissLogoutWarning() {
        _logoutGuardState.value = LogoutGuardState()
    }

    fun checkForAppUpdateOnAppOpen() {
        if (isAutoUpdateCheckInFlight) return
        if (_appUpdateState.value.availableUpdate != null) return
        isAutoUpdateCheckInFlight = true
        viewModelScope.launch {
            try {
                when (val outcome = appUpdateManager.checkInBackgroundForCurrentWindow()) {
                    is AppUpdateCheckOutcome.UpdateAvailable -> {
                        _appUpdateState.value = _appUpdateState.value.copy(
                            availableUpdate = outcome.info,
                            isForceUpdate = outcome.isForceUpdate,
                            upToDateNoticeVersion = null
                        )
                        val prefs = runCatching { prefsRepo.userPrefs.first() }.getOrElse { uiState.value.prefs }
                        val notifLog = AmarHisabNotificationManager.postAppUpdateNotificationIfNeeded(
                            context = getApplication(),
                            prefs = prefs,
                            updateInfo = outcome.info,
                            isForceUpdate = outcome.isForceUpdate
                        )
                        if (notifLog != null) {
                            prefsRepo.appendNotificationLogEntry(notifLog)
                        }
                    }
                    else -> Unit
                }
            } finally {
                isAutoUpdateCheckInFlight = false
            }
        }
    }

    fun openAppUpdateFromNotification() {
        if (_appUpdateState.value.availableUpdate != null) return
        checkForAppUpdateManually()
    }

    fun retryBackgroundSyncNow() {
        centralSyncCoordinator.onConnectivityRestored()
    }

    fun openSyncStatusDialog() = viewModelScope.launch {
        val currentPrefs = prefsRepo.userPrefs.first()
        val summary = FirestoreFinanceRepository.computePendingSyncSummary(db, currentPrefs)
        val alertRec = _backgroundTaskAlerts.value[BG_TASK_FIRESTORE_SYNC_ID]
        val detail = alertRec?.errorDetail?.takeIf { it.isNotBlank() }
            ?: currentPrefs.firestoreLastSyncError.trim()
        val code = alertRec?.errorCode?.takeIf { it.isNotBlank() }
            ?: when {
                detail.contains("PERMISSION_DENIED") -> "PERMISSION_DENIED"
                detail.contains("UNAUTHENTICATED") -> "UNAUTHENTICATED"
                detail.contains("AUTH_SESSION_MISSING") -> "AUTH_SESSION_MISSING"
                detail.contains("OFFLINE") -> "OFFLINE"
                else -> ""
            }
        val authMissing = currentPrefs.authMode == AuthMode.GOOGLE &&
            (firestoreRepo.currentAuthenticatedUid() == null ||
                code == "UNAUTHENTICATED" ||
                code == "AUTH_SESSION_MISSING")
        _syncStatusDialogState.value = SyncStatusDialogState(
            visible = true,
            isSyncing = false,
            syncSucceeded = !currentPrefs.firestorePendingSync &&
                currentPrefs.firestorePendingDeletes.isEmpty() &&
                detail.isBlank(),
            isOfflineReason = !connectivityMonitor.refreshNow() || code == "OFFLINE",
            isAuthSessionMissing = authMissing,
            errorCode = code,
            errorDetail = detail,
            failedItems = alertRec?.failedItems.orEmpty(),
            pendingSummary = summary
        )
    }

    fun dismissSyncStatusDialog() {
        if (!_syncStatusDialogState.value.isSyncing) {
            _syncStatusDialogState.value = SyncStatusDialogState()
        }
    }

    fun retrySyncFromDialog() = viewModelScope.launch {
        if (_syncStatusDialogState.value.isSyncing) return@launch
        val currentPrefs = prefsRepo.userPrefs.first()
        val initialSummary = FirestoreFinanceRepository.computePendingSyncSummary(db, currentPrefs)
        _syncStatusDialogState.value = _syncStatusDialogState.value.copy(
            visible = true,
            isSyncing = true,
            syncSucceeded = false,
            progressMessage = "Starting cloud sync…",
            currentAttempt = 1,
            maxAttempts = 3,
            pendingSummary = initialSummary
        )
        val res = centralSyncCoordinator.forceSyncNow(
            timeoutMillis = 35_000L,
            maxAttempts = 3,
            onProgress = { progress ->
                _syncStatusDialogState.value = _syncStatusDialogState.value.copy(
                    isSyncing = true,
                    progressMessage = progress.stage,
                    currentAttempt = progress.attempt,
                    maxAttempts = progress.maxAttempts
                )
            }
        )
        val latestPrefs = runCatching { prefsRepo.userPrefs.first() }.getOrDefault(currentPrefs)
        val updatedSummary = FirestoreFinanceRepository.computePendingSyncSummary(db, latestPrefs)
        if (res.isSuccess) {
            clearBackgroundTaskAlert(BG_TASK_FIRESTORE_SYNC_ID)
            AmarHisabNotificationManager.clearSyncProblemState(getApplication())
            _syncStatusDialogState.value = SyncStatusDialogState(
                visible = true,
                isSyncing = false,
                syncSucceeded = true,
                pendingSummary = updatedSummary
            )
        } else {
            val err = res.exceptionOrNull()
            val blocked = err as? com.example.data.firebase.LogoutSyncBlockedException
            val code = blocked?.errorCode?.takeIf { it.isNotBlank() } ?: extractFirestoreErrorCode(err)
            val failedItems = blocked?.failedItems?.takeIf { it.isNotEmpty() } ?: extractFailedItemsSummary(err)
            val detail = extractReadableSyncError(err).ifBlank { "Cloud sync failed." }
            _syncStatusDialogState.value = SyncStatusDialogState(
                visible = true,
                isSyncing = false,
                syncSucceeded = false,
                isOfflineReason = blocked?.isOffline == true || code == "OFFLINE",
                isAuthSessionMissing = blocked?.isAuthSessionMissing == true ||
                    code == "UNAUTHENTICATED" ||
                    code == "AUTH_SESSION_MISSING",
                errorCode = code,
                errorDetail = detail,
                failedItems = failedItems,
                pendingSummary = updatedSummary
            )
        }
    }

    fun recoverGoogleSessionAndRetrySyncDialog(profile: GoogleAccountProfile) = viewModelScope.launch {
        val currentPrefs = prefsRepo.userPrefs.first()
        val expectedEmail = currentPrefs.userEmail.trim().lowercase()
        val incomingEmail = profile.email.trim().lowercase()
        if (expectedEmail.isNotBlank() && incomingEmail.isNotBlank() && expectedEmail != incomingEmail) {
            val mismatchMsg = if (currentPrefs.language.isBangla) {
                "ভিন্ন Google অ্যাকাউন্ট নির্বাচন করা হয়েছে। সিঙ্ক সম্পন্ন করতে ${currentPrefs.userEmail} দিয়ে সাইন-ইন করুন।"
            } else {
                "Different Google account selected. Please sign in with ${currentPrefs.userEmail} to finish syncing."
            }
            _syncStatusDialogState.value = _syncStatusDialogState.value.copy(
                visible = true,
                isSyncing = false,
                errorDetail = mismatchMsg
            )
            return@launch
        }
        retrySyncFromDialog()
    }

    fun reportSyncDialogAuthError(message: String) {
        val cleanMsg = message.trim().ifBlank { "Google re-authentication did not complete." }
        _syncStatusDialogState.value = _syncStatusDialogState.value.copy(
            visible = true,
            isSyncing = false,
            errorDetail = cleanMsg
        )
    }

    fun checkForAppUpdateManually() {
        if (_appUpdateState.value.isCheckingManual) return
        _appUpdateState.value = _appUpdateState.value.copy(
            isCheckingManual = true,
            upToDateNoticeVersion = null
        )
        viewModelScope.launch {
            when (val outcome = appUpdateManager.checkManually()) {
                is AppUpdateCheckOutcome.UpdateAvailable -> {
                    _appUpdateState.value = AppUpdateUiState(
                        availableUpdate = outcome.info,
                        isForceUpdate = outcome.isForceUpdate,
                        isCheckingManual = false,
                        upToDateNoticeVersion = null
                    )
                }
                AppUpdateCheckOutcome.UpToDate -> {
                    _appUpdateState.value = _appUpdateState.value.copy(
                        isCheckingManual = false,
                        upToDateNoticeVersion = appUpdateManager.installedVersionName
                    )
                }
                else -> {
                    // Fail silently on network/timeout/JSON errors — no crash, no error popup
                    _appUpdateState.value = _appUpdateState.value.copy(
                        isCheckingManual = false
                    )
                }
            }
        }
    }

    fun dismissAppUpdateForLater() {
        val current = _appUpdateState.value
        if (current.isForceUpdate) return
        appUpdateManager.snoozeForOneDay()
        _appUpdateState.value = current.copy(
            availableUpdate = null,
            isForceUpdate = false
        )
    }

    fun dismissAppUpdateDialogOnly() {
        val current = _appUpdateState.value
        if (current.isForceUpdate) return
        _appUpdateState.value = current.copy(
            availableUpdate = null,
            isForceUpdate = false
        )
    }

    fun onAppUpdateActionClicked() {
        val current = _appUpdateState.value
        if (!current.isForceUpdate) {
            _appUpdateState.value = current.copy(
                availableUpdate = null,
                isForceUpdate = false
            )
        }
    }

    fun clearAppUpdateUpToDateNotice() {
        if (_appUpdateState.value.upToDateNoticeVersion != null) {
            _appUpdateState.value = _appUpdateState.value.copy(upToDateNoticeVersion = null)
        }
    }

    fun clearLogoutSyncStatusNotice() {
        _logoutSyncStatusNotice.value = null
    }

    fun retryLogoutAfterSync() {
        val action = _logoutGuardState.value.pendingAction
        performGuardedSignOut(action = action, isRetry = true)
    }

    /**
     * Called when Retry Sync detects a missing/expired Firebase Auth session and the user
     * completes Google re-authentication from the logout dialog. Verifies the same account
     * email (never mixing accounts) and immediately retries the confirmed Firebase sync + logout.
     */
    fun recoverGoogleSessionAndRetryLogout(profile: GoogleAccountProfile) = viewModelScope.launch {
        val currentState = _logoutGuardState.value
        val currentPrefs = prefsRepo.userPrefs.first()
        val expectedEmail = currentPrefs.userEmail.trim().lowercase()
        val incomingEmail = profile.email.trim().lowercase()
        if (expectedEmail.isNotBlank() && incomingEmail.isNotBlank() && expectedEmail != incomingEmail) {
            val isBn = currentPrefs.language.isBangla
            val mismatchMsg = if (isBn) {
                "ভিন্ন Google অ্যাকাউন্ট নির্বাচন করা হয়েছে। সিঙ্ক সম্পন্ন করতে ${currentPrefs.userEmail} দিয়ে সাইন-ইন করুন।"
            } else {
                "Different Google account selected. Please sign in with ${currentPrefs.userEmail} to finish syncing."
            }
            _logoutGuardState.value = currentState.copy(
                isSyncingBeforeLogout = false,
                showWarningDialog = true,
                retryAttemptCount = currentState.retryAttemptCount + 1,
                errorDetail = mismatchMsg,
                retryFeedbackMessage = mismatchMsg
            )
            return@launch
        }
        performGuardedSignOut(action = currentState.pendingAction, isRetry = true)
    }

    fun reportLogoutRetryAuthError(message: String) {
        val currentState = _logoutGuardState.value
        if (!currentState.showWarningDialog && !currentState.isSyncingBeforeLogout) return
        val cleanMsg = message.trim().ifBlank { "Google re-authentication did not complete." }
        _logoutGuardState.value = currentState.copy(
            isSyncingBeforeLogout = false,
            showWarningDialog = true,
            retryAttemptCount = currentState.retryAttemptCount + 1,
            errorDetail = cleanMsg,
            retryFeedbackMessage = cleanMsg
        )
    }

    fun unlinkGoogleAccount() {
        performGuardedSignOut(action = LogoutSyncAction.SWITCH_TO_GUEST, isRetry = false)
    }

    /**
     * On Google logout:
     * 1. First flushes all pending deletes and local data/customizations to Firestore.
     * 2. Safeguard: ONLY wipes local personal data after Firebase sync is confirmed successful.
     *    If offline or sync fails, shows what/how many items are pending + the real error,
     *    leaves all local data & session intact, and provides a working Retry Sync action.
     * 3. On Guest logout: wipes local session data and returns cleanly to WelcomeScreen without
     *    invoking Firebase.
     */
    fun logOut() {
        performGuardedSignOut(action = LogoutSyncAction.LOG_OUT_TO_WELCOME, isRetry = false)
    }

    private fun performGuardedSignOut(
        action: LogoutSyncAction,
        isRetry: Boolean = false
    ) = viewModelScope.launch {
        val previousState = _logoutGuardState.value
        if (previousState.isSyncingBeforeLogout) return@launch

        val currentPrefs = prefsRepo.userPrefs.first()
        if (currentPrefs.authMode != AuthMode.GOOGLE) {
            _logoutGuardState.value = LogoutGuardState()
            if (action == LogoutSyncAction.LOG_OUT_TO_WELCOME) {
                driveAutoSyncDebounceJob?.cancel()
                driveAutoSyncDebounceJob = null
                centralSyncCoordinator.cancelForSignOut()
                clearBackgroundTaskAlert(BG_TASK_FIRESTORE_SYNC_ID)
                AmarHisabNotificationManager.clearSyncProblemState(getApplication())
                wipeLocalPersonalData(returnToWelcome = true)
                _driveSyncState.value = DriveSyncUiState(status = DriveSyncStatus.SIGNED_OUT)
                _showSettingsScreen.value = false
                _showAccountsScreen.value = false
            }
            return@launch
        }

        val initialSummary = FirestoreFinanceRepository.computePendingSyncSummary(db, currentPrefs)
        val wasAlreadySyncedCleanly = !currentPrefs.firestorePendingSync &&
            currentPrefs.firestorePendingDeletes.isEmpty() &&
            currentPrefs.firestoreLastSyncedAtMillis > 0L &&
            !centralSyncCoordinator.hasPendingSignInReconcile()
        val nextAttemptCount = if (isRetry) previousState.retryAttemptCount + 1 else 0

        _logoutGuardState.value = LogoutGuardState(
            isSyncingBeforeLogout = true,
            showWarningDialog = false,
            progressMessage = "Checking connection and preparing sync…",
            currentAttempt = 1,
            maxAttempts = 3,
            retryAttemptCount = nextAttemptCount,
            pendingSummary = initialSummary,
            pendingAction = action
        )

        val flushResult = centralSyncCoordinator.flushBeforeSignOut(
            timeoutMillis = 35_000L,
            maxAttempts = 3,
            onProgress = { progress ->
                _logoutGuardState.value = _logoutGuardState.value.copy(
                    isSyncingBeforeLogout = true,
                    progressMessage = progress.stage,
                    currentAttempt = progress.attempt,
                    maxAttempts = progress.maxAttempts
                )
            }
        )
        if (flushResult.isFailure) {
            val err = flushResult.exceptionOrNull()
            val blocked = err as? com.example.data.firebase.LogoutSyncBlockedException
            val isOffline = blocked?.isOffline == true
            val errorCode = blocked?.errorCode?.takeIf { it.isNotBlank() }
                ?: extractFirestoreErrorCode(err)
            val failedItems = blocked?.failedItems?.takeIf { it.isNotEmpty() }
                ?: extractFailedItemsSummary(err)
            val isAuthMissing = blocked?.isAuthSessionMissing == true ||
                errorCode == "UNAUTHENTICATED" ||
                errorCode == "AUTH_SESSION_MISSING"
            val latestPrefs = runCatching { prefsRepo.userPrefs.first() }.getOrDefault(currentPrefs)
            val updatedSummary = FirestoreFinanceRepository.computePendingSyncSummary(db, latestPrefs)

            // Only block logout if data is genuinely unsynced: if everything was already confirmed
            // synced before this attempt and there are zero new edits/deletes, do not trap the user
            // merely because the device went offline afterward.
            val canProceedWithoutBlock = wasAlreadySyncedCleanly &&
                isOffline &&
                latestPrefs.firestorePendingDeletes.isEmpty()

            if (!canProceedWithoutBlock) {
                val detail = extractReadableSyncError(err)
                    .ifBlank { "Cloud sync could not be confirmed." }
                val isBn = latestPrefs.language.isBangla
                val retryFeedback = if (isRetry) {
                    if (isBn) {
                        "পুনরায় চেষ্টা (#$nextAttemptCount) ব্যর্থ: $detail"
                    } else {
                        "Retry #$nextAttemptCount failed: $detail"
                    }
                } else {
                    ""
                }
                _logoutGuardState.value = LogoutGuardState(
                    isSyncingBeforeLogout = false,
                    showWarningDialog = true,
                    isOfflineReason = isOffline,
                    isAuthSessionMissing = isAuthMissing,
                    errorCode = errorCode,
                    errorDetail = detail,
                    failedItems = failedItems,
                    retryFeedbackMessage = retryFeedback,
                    retryAttemptCount = nextAttemptCount,
                    pendingSummary = updatedSummary,
                    pendingAction = action
                )
                if (latestPrefs.notifSyncProblemEnabled) {
                    publishBackgroundTaskAlert(
                        BackgroundTaskAlertRecord(
                            id = BG_TASK_FIRESTORE_SYNC_ID,
                            kind = if (isOffline) {
                                BackgroundSyncAlertKind.LOGOUT_OFFLINE
                            } else {
                                BackgroundSyncAlertKind.LOGOUT_SYNC_INCOMPLETE
                            },
                            isWarning = true,
                            timestampMillis = System.currentTimeMillis(),
                            actionRoute = NotificationActionRoute.OPEN_SYNC_RETRY,
                            errorCode = errorCode,
                            errorDetail = detail,
                            failedItems = failedItems
                        )
                    )
                }
                return@launch
            }
        }

        // Confirmed synced to Firestore! Now safely revoke auth and wipe personal local data from phone.
        val isBn = currentPrefs.language.isBangla
        _logoutSyncStatusNotice.value = if (isBn) {
            "সিঙ্ক সম্পন্ন হয়েছে। নিরাপদে লগআউট সম্পন্ন হয়েছে।"
        } else {
            "Sync confirmed. Signed out safely."
        }
        _logoutGuardState.value = LogoutGuardState()
        _syncStatusDialogState.value = SyncStatusDialogState()
        driveAutoSyncDebounceJob?.cancel()
        driveAutoSyncDebounceJob = null
        centralSyncCoordinator.cancelForSignOut()
        clearBackgroundTaskAlert(BG_TASK_FIRESTORE_SYNC_ID)
        AmarHisabNotificationManager.clearSyncProblemState(getApplication())
        cachedDriveAccessToken = null
        _pendingDriveConsent.value = null
        hasCheckedStartupDriveSync = false
        // Detach Firestore listeners inside NonCancellable BEFORE signing out of Firebase Auth
        firestoreRepo.detachAllListeners()
        runCatching { GoogleAuthManager.signOut(getApplication()) }
        wipeLocalPersonalData(returnToWelcome = (action == LogoutSyncAction.LOG_OUT_TO_WELCOME))
        _driveSyncState.value = DriveSyncUiState(status = DriveSyncStatus.SIGNED_OUT)
        _showSettingsScreen.value = false
        _showAccountsScreen.value = false
    }

    /**
     * Wipes all personal local data from Room, DataStore, avatar files, and in-memory caches.
     * Cloud data in Firestore is never touched.
     */
    private suspend fun wipeLocalPersonalData(returnToWelcome: Boolean) {
        isDriveRestoreInProgress = true
        try {
            withContext(Dispatchers.IO) {
                BackupManager.clearAllFinancialData(db)
                runCatching {
                    val avatarDir = File(getApplication<Application>().filesDir, "avatars")
                    avatarDir.listFiles()?.forEach { file ->
                        if (file.isFile) file.delete()
                    }
                }
                runCatching {
                    com.example.notifications.NotificationVisualProvider.syncProfileAvatarCache(
                        context = getApplication(),
                        rawAvatarUrl = ""
                    )
                }
            }
            com.example.localization.CustomLabelLocalizationEngine.hydratePersistentTranslations("")
            attemptedCustomLabelTranslations.clear()
            prefsRepo.clearAllPersonalData(returnToWelcome = returnToWelcome)
            lastObservedDbSignature = null
            lastObservedPrefSignature = null
            _pendingAccountOrder.value = null
            _pendingDashboardLayout.value = null
            _dismissedAlertSignatures.value = emptySet()
            _backgroundTaskAlerts.value = emptyMap()
            _selectedTab.value = AppTab.HOME
            _showLiveMarketScreen.value = false
            _insightFilter.value = InsightTimeFilter.THIS_MONTH
            _insightMonthOffset.value = 0
            _receiptState.value = ReceiptScanUiState.Idle
            _searchAiState.value = SearchAiUiState.Idle
            _voiceState.value = VoiceParseUiState.Idle
            _ttsState.value = TtsUiState.Idle
            _backupStatus.value = null
        } finally {
            isDriveRestoreInProgress = false
        }
    }

    /**
     * Non-blocking central data store sync: persists pending-sync state to disk immediately and
     * automatically pushes accounts/cards, transactions (including Voice Entry & Receipt Scan),
     * goals, loans, budgets, categories, and profile prefs to Firebase Firestore within ~1 second
     * whenever signed in with Google.
     */
    private fun scheduleCentralFirestoreSync(deletedDocKey: String? = null) {
        centralSyncCoordinator.notifyLocalChange(deletedDocKey = deletedDocKey)
    }

    private fun handleBackgroundSyncEvent(event: BackgroundSyncEvent) {
        when (event) {
            // Routine sync success and normal offline queueing are completely silent (Batch 1 Tasks A & B).
            is BackgroundSyncEvent.SyncCompleted -> {
                clearBackgroundTaskAlert(BG_TASK_FIRESTORE_SYNC_ID)
                AmarHisabNotificationManager.clearSyncProblemState(getApplication())
            }

            is BackgroundSyncEvent.PendingOffline -> {
                // Local changes are safely queued on disk and auto-retry on reconnect; not a failure.
            }

            is BackgroundSyncEvent.SyncFailed -> {
                val prefs = uiState.value.prefs
                if (!prefs.notifSyncProblemEnabled) {
                    clearBackgroundTaskAlert(BG_TASK_FIRESTORE_SYNC_ID)
                    return
                }
                val cleanDetail = event.errorMessage.trim()
                publishBackgroundTaskAlert(
                    BackgroundTaskAlertRecord(
                        id = BG_TASK_FIRESTORE_SYNC_ID,
                        kind = BackgroundSyncAlertKind.SYNC_FAILED,
                        isWarning = true,
                        timestampMillis = event.timestampMillis,
                        actionRoute = NotificationActionRoute.OPEN_SYNC_RETRY,
                        errorCode = event.errorCode,
                        errorDetail = cleanDetail,
                        failedItems = event.failedItems
                    )
                )
                AmarHisabNotificationManager.postSyncProblemNotificationIfNeeded(
                    context = getApplication(),
                    prefs = prefs,
                    nowMillis = event.timestampMillis,
                    errorDetail = cleanDetail
                )
            }
        }
    }

    private fun publishBackgroundTaskAlert(record: BackgroundTaskAlertRecord) {
        // Ensure fresh sync status updates or failures reappear even if an older sync alert was cleared.
        _dismissedAlertSignatures.value = _dismissedAlertSignatures.value
            .filterNot { it.startsWith("${record.id}|") }
            .toSet()
        _backgroundTaskAlerts.value = _backgroundTaskAlerts.value + (record.id to record)
    }

    private fun clearBackgroundTaskAlert(id: String) {
        if (id in _backgroundTaskAlerts.value) {
            _backgroundTaskAlerts.value = _backgroundTaskAlerts.value - id
        }
    }

    @VisibleForTesting
    internal fun configureCentralSyncForTesting(
        gateway: FirestoreSyncGateway,
        connectivity: SyncConnectivityProvider,
        pendingStore: FirestorePendingStore = DataStoreFirestorePendingStore(prefsRepo),
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
        debounceMillis: Long = 100L,
        retryBackoffScheduleMillis: List<Long> = listOf(80L, 160L, 320L),
        clockMillis: () -> Long = { System.currentTimeMillis() }
    ) {
        centralSyncCoordinator.cancelForSignOut()
        centralSyncCoordinator = CentralFirestoreSyncCoordinator(
            scope = viewModelScope,
            gateway = gateway,
            pendingStore = pendingStore,
            connectivity = connectivity,
            onEvent = ::handleBackgroundSyncEvent,
            dispatcher = dispatcher,
            debounceMillis = debounceMillis,
            retryBackoffScheduleMillis = retryBackoffScheduleMillis,
            clockMillis = clockMillis
        )
    }

    @VisibleForTesting
    internal fun simulateConnectivityRestoredForTesting() {
        centralSyncCoordinator.onConnectivityRestored()
    }

    @VisibleForTesting
    internal fun simulateAppLaunchSyncCheckForTesting() {
        centralSyncCoordinator.onAppLaunch()
    }

    @VisibleForTesting
    internal fun triggerSignInReconcileForTesting() {
        centralSyncCoordinator.reconcileAfterSignIn()
    }

    // --- Encrypted Google Drive Backup, Immediate Auto-Sync & Login Auto-Restore ---

    fun consumePendingDriveConsent() {
        _pendingDriveConsent.value = null
    }

    fun onDriveConsentResult(resultOk: Boolean, data: Intent?) {
        _pendingDriveConsent.value = null
        val isBn = uiState.value.prefs.language == AppLanguage.BN
        when (val extracted = GoogleDriveAuthHelper.extractConsentResult(getApplication(), resultOk, data)) {
            is DriveConsentExtraction.Token -> {
                cachedDriveAccessToken = extracted.accessToken
                when (pendingDriveConsentAction) {
                    DrivePendingAction.AUTO_RESTORE_OR_SYNC ->
                        initiateDriveAutoRestoreOrSync(forceRestore = false, allowConsentPrompt = false)
                    DrivePendingAction.FORCE_RESTORE ->
                        initiateDriveAutoRestoreOrSync(forceRestore = true, allowConsentPrompt = false)
                    DrivePendingAction.SYNC_NOW ->
                        syncToGoogleDriveNow(allowConsentPrompt = false)
                }
            }

            is DriveConsentExtraction.Declined -> {
                _driveSyncState.value = _driveSyncState.value.copy(
                    status = DriveSyncStatus.NEEDS_PERMISSION,
                    message = if (isBn) {
                        "Google Drive অনুমতি দেওয়া হয়নি। আপনার সব হিসাব লোকালি নিরাপদ আছে—যেকোনো সময় অনুমতি দিয়ে অটো-ব্যাকআপ চালু করতে পারবেন।"
                    } else {
                        "Google Drive access was declined. Your local accounts and transactions remain safe—you can grant permission anytime."
                    },
                    isError = false
                )
            }

            is DriveConsentExtraction.Restricted403 -> {
                _driveSyncState.value = _driveSyncState.value.copy(
                    status = DriveSyncStatus.RESTRICTED_403,
                    message = driveRestricted403Message(isBn),
                    isError = true
                )
            }

            is DriveConsentExtraction.Failed -> {
                _driveSyncState.value = _driveSyncState.value.copy(
                    status = DriveSyncStatus.NEEDS_PERMISSION,
                    message = if (isBn) {
                        "Google Drive টোকেন যাচাই করা যায়নি। লোকাল অ্যাপ স্বাভাবিকভাবে চলছে—আবার চেষ্টা করুন।"
                    } else {
                        "Could not verify Google Drive permission. Local tracking continues normally—please try again."
                    },
                    isError = true
                )
            }
        }
    }

    fun syncToGoogleDriveNow(allowConsentPrompt: Boolean = true) {
        viewModelScope.launch {
            executeEncryptedDriveUpload(allowConsentPrompt = allowConsentPrompt)
        }
    }

    fun restoreFromGoogleDriveNow() {
        initiateDriveAutoRestoreOrSync(forceRestore = true, allowConsentPrompt = true)
    }

    fun requestDrivePermissionAndSync() {
        initiateDriveAutoRestoreOrSync(forceRestore = false, allowConsentPrompt = true)
    }

    private fun onLocalFinancialDataMutated() {
        viewModelScope.launch {
            val prefs = prefsRepo.userPrefs.first()
            prefsRepo.markDriveSyncPending(System.currentTimeMillis())
            if (prefs.authMode == AuthMode.GOOGLE && prefs.userEmail.isNotBlank()) {
                if (connectivityMonitor.refreshNow()) {
                    scheduleImmediateDriveAutoSync(debounceMillis = 1500L)
                } else {
                    val isBn = prefs.language == AppLanguage.BN
                    _driveSyncState.value = _driveSyncState.value.copy(
                        status = DriveSyncStatus.PENDING_OFFLINE,
                        hasPendingChanges = true,
                        message = if (isBn) {
                            "অফলাইন — ইন্টারনেট এলেই Google Drive-এ এনক্রিপ্টেড সিঙ্ক হবে।"
                        } else {
                            "Offline — encrypted Google Drive sync queued until online."
                        },
                        isError = false
                    )
                }
            }
        }
    }

    private fun scheduleImmediateDriveAutoSync(debounceMillis: Long = 1500L) {
        if (isDriveSyncRunning) {
            driveSyncRequestedWhileRunning = true
            return
        }
        driveAutoSyncDebounceJob?.cancel()
        driveAutoSyncDebounceJob = viewModelScope.launch {
            delay(debounceMillis)
            executeEncryptedDriveUpload(allowConsentPrompt = false)
        }
    }

    private fun flushPendingDriveSyncIfSignedIn(allowConsentPrompt: Boolean) {
        viewModelScope.launch {
            val prefs = prefsRepo.userPrefs.first()
            if (prefs.authMode == AuthMode.GOOGLE &&
                prefs.userEmail.isNotBlank() &&
                (prefs.drivePendingSync || !prefs.driveFolderLinked)
            ) {
                executeEncryptedDriveUpload(allowConsentPrompt = allowConsentPrompt)
            }
        }
    }

    private fun initiateDriveAutoRestoreOrSync(
        forceRestore: Boolean,
        allowConsentPrompt: Boolean
    ) {
        viewModelScope.launch {
            performDriveAutoRestoreOrSync(
                forceRestore = forceRestore,
                allowConsentPrompt = allowConsentPrompt
            )
        }
    }

    private suspend fun performDriveAutoRestoreOrSync(
        forceRestore: Boolean,
        allowConsentPrompt: Boolean
    ) {
        val prefs = prefsRepo.userPrefs.first()
        val isBn = prefs.language == AppLanguage.BN
        if (prefs.authMode != AuthMode.GOOGLE || prefs.userEmail.isBlank()) {
            _driveSyncState.value = DriveSyncUiState(status = DriveSyncStatus.SIGNED_OUT)
            return
        }
        if (!connectivityMonitor.refreshNow()) {
            _driveSyncState.value = _driveSyncState.value.copy(
                status = DriveSyncStatus.PENDING_OFFLINE,
                message = if (isBn) {
                    "ইন্টারনেট সংযোগ নেই — অফলাইনে স্বাভাবিকভাবে হিসাব রাখুন, অনলাইন হলে অটো-রিস্টোর/সিঙ্ক হবে।"
                } else {
                    "Offline — local tracking works normally; Drive restore & encrypted sync will run once online."
                },
                isError = false
            )
            return
        }

        val token = obtainDriveAccessToken(
            userEmail = prefs.userEmail,
            actionOnConsent = if (forceRestore) {
                DrivePendingAction.FORCE_RESTORE
            } else {
                DrivePendingAction.AUTO_RESTORE_OR_SYNC
            },
            allowConsentPrompt = allowConsentPrompt
        ) ?: return

        _driveSyncState.value = _driveSyncState.value.copy(
            status = DriveSyncStatus.RESTORING,
            message = if (isBn) {
                "Google Drive-এ এনক্রিপ্টেড ব্যাকআপ যাচাই করা হচ্ছে..."
            } else {
                "Checking encrypted Google Drive vault..."
            },
            isError = false
        )

        isDriveRestoreInProgress = true
        try {
            when (
                val outcome = driveSyncCoordinator.autoRestoreOrInitialSync(
                    accessToken = token,
                    userEmail = prefs.userEmail,
                    db = db,
                    prefsRepo = prefsRepo,
                    forceRestore = forceRestore,
                    context = getApplication()
                )
            ) {
                is DriveAutoRestoreOutcome.Restored -> {
                    _pendingDashboardLayout.value = null
                    val msg = if (isBn) {
                        "Google Drive থেকে এনক্রিপ্টেড ব্যাকআপ স্বয়ংক্রিয়ভাবে রিস্টোর হয়েছে।"
                    } else {
                        "Encrypted backup restored automatically from Google Drive."
                    }
                    _driveSyncState.value = DriveSyncUiState(
                        status = DriveSyncStatus.SYNCED,
                        lastSyncedAtMillis = outcome.updatedAtMillis,
                        hasPendingChanges = false,
                        message = "",
                        isError = false
                    )
                    if (forceRestore) {
                        _backupStatus.value = BackupMessage(msg, isError = false)
                    }
                }

                is DriveAutoRestoreOutcome.UploadedLocal -> {
                    val msg = if (isBn) {
                        "Google Drive-এ এনক্রিপ্টেড ব্যাকআপ ফোল্ডার সিঙ্ক হয়েছে।"
                    } else {
                        "Encrypted backup synced to Google Drive."
                    }
                    _driveSyncState.value = DriveSyncUiState(
                        status = DriveSyncStatus.SYNCED,
                        lastSyncedAtMillis = outcome.updatedAtMillis,
                        hasPendingChanges = false,
                        message = msg,
                        isError = false
                    )
                }

                is DriveAutoRestoreOutcome.Unauthorized -> {
                    cachedDriveAccessToken = null
                    if (allowConsentPrompt) {
                        obtainDriveAccessToken(
                            userEmail = prefs.userEmail,
                            actionOnConsent = if (forceRestore) {
                                DrivePendingAction.FORCE_RESTORE
                            } else {
                                DrivePendingAction.AUTO_RESTORE_OR_SYNC
                            },
                            allowConsentPrompt = true
                        )
                    } else {
                        _driveSyncState.value = _driveSyncState.value.copy(
                            status = DriveSyncStatus.NEEDS_PERMISSION,
                            isError = false
                        )
                    }
                }

                is DriveAutoRestoreOutcome.Restricted403 -> {
                    cachedDriveAccessToken = null
                    val msg = driveRestricted403Message(isBn)
                    _driveSyncState.value = _driveSyncState.value.copy(
                        status = DriveSyncStatus.RESTRICTED_403,
                        message = msg,
                        isError = true
                    )
                    if (forceRestore) {
                        _backupStatus.value = BackupMessage(msg, isError = true)
                    }
                }

                is DriveAutoRestoreOutcome.Error -> {
                    val errMsg = if (isBn) {
                        "Google Drive ব্যাকআপ যাচাই করা যায়নি — লোকাল হিসাব নিরাপদ আছে। (${outcome.message})"
                    } else {
                        "Unable to reach Google Drive right now; local records remain safe. (${outcome.message})"
                    }
                    _driveSyncState.value = _driveSyncState.value.copy(
                        status = DriveSyncStatus.ERROR,
                        message = errMsg,
                        isError = true
                    )
                    if (forceRestore) {
                        _backupStatus.value = BackupMessage(errMsg, isError = true)
                    }
                }
            }
        } finally {
            isDriveRestoreInProgress = false
        }
    }

    private suspend fun executeEncryptedDriveUpload(allowConsentPrompt: Boolean) {
        if (isDriveRestoreInProgress) return
        if (isDriveSyncRunning) {
            driveSyncRequestedWhileRunning = true
            return
        }

        val prefs = prefsRepo.userPrefs.first()
        val isBn = prefs.language == AppLanguage.BN
        if (prefs.authMode != AuthMode.GOOGLE || prefs.userEmail.isBlank()) {
            _driveSyncState.value = DriveSyncUiState(status = DriveSyncStatus.SIGNED_OUT)
            return
        }
        if (!connectivityMonitor.refreshNow()) {
            _driveSyncState.value = _driveSyncState.value.copy(
                status = DriveSyncStatus.PENDING_OFFLINE,
                hasPendingChanges = true,
                message = if (isBn) {
                    "অফলাইন — ইন্টারনেট এলেই এনক্রিপ্টেড ব্যাকআপ আপলোড হবে।"
                } else {
                    "Offline — encrypted Drive backup will upload automatically when online."
                },
                isError = false
            )
            return
        }

        val token = obtainDriveAccessToken(
            userEmail = prefs.userEmail,
            actionOnConsent = DrivePendingAction.SYNC_NOW,
            allowConsentPrompt = allowConsentPrompt
        ) ?: return

        isDriveSyncRunning = true
        driveSyncRequestedWhileRunning = false
        _driveSyncState.value = _driveSyncState.value.copy(
            status = DriveSyncStatus.SYNCING,
            message = if (isBn) {
                "এনক্রিপ্টেড ব্যাকআপ Google Drive-এ সিঙ্ক হচ্ছে..."
            } else {
                "Syncing encrypted vault to Google Drive..."
            },
            isError = false
        )

        var shouldFollowUpSync = false
        try {
            when (
                val outcome = driveSyncCoordinator.uploadLocalSnapshot(
                    accessToken = token,
                    userEmail = prefs.userEmail,
                    db = db,
                    prefsRepo = prefsRepo
                )
            ) {
                is DriveUploadOutcome.Success -> {
                    val syncedMsg = if (isBn) {
                        "Google Drive-এ এনক্রিপ্টেড সিঙ্ক সম্পন্ন হয়েছে।"
                    } else {
                        "Encrypted backup synced to Google Drive."
                    }
                    _driveSyncState.value = DriveSyncUiState(
                        status = DriveSyncStatus.SYNCED,
                        lastSyncedAtMillis = outcome.updatedAtMillis,
                        hasPendingChanges = driveSyncRequestedWhileRunning,
                        message = "",
                        isError = false
                    )
                }

                is DriveUploadOutcome.Unauthorized -> {
                    cachedDriveAccessToken = null
                    _driveSyncState.value = _driveSyncState.value.copy(
                        status = DriveSyncStatus.NEEDS_PERMISSION,
                        hasPendingChanges = true,
                        message = if (isBn) {
                            "Google Drive অনুমতি পুনরায় নিশ্চিত করুন।"
                        } else {
                            "Please re-confirm Google Drive access to resume encrypted sync."
                        },
                        isError = false
                    )
                    if (allowConsentPrompt) {
                        obtainDriveAccessToken(
                            userEmail = prefs.userEmail,
                            actionOnConsent = DrivePendingAction.SYNC_NOW,
                            allowConsentPrompt = true
                        )
                    }
                }

                is DriveUploadOutcome.Restricted403 -> {
                    cachedDriveAccessToken = null
                    val msg = driveRestricted403Message(isBn)
                    _driveSyncState.value = _driveSyncState.value.copy(
                        status = DriveSyncStatus.RESTRICTED_403,
                        hasPendingChanges = true,
                        message = msg,
                        isError = true
                    )
                    if (allowConsentPrompt) {
                        _backupStatus.value = BackupMessage(msg, isError = true)
                    }
                }

                is DriveUploadOutcome.Error -> {
                    _driveSyncState.value = _driveSyncState.value.copy(
                        status = DriveSyncStatus.ERROR,
                        hasPendingChanges = true,
                        message = if (isBn) {
                            "সিঙ্ক সাময়িকভাবে ব্যর্থ হয়েছে — লোকাল হিসাব নিরাপদ আছে, পরে স্বয়ংক্রিয়ভাবে আবার চেষ্টা হবে।"
                        } else {
                            "Sync paused — local data is safe and will retry automatically."
                        },
                        isError = true
                    )
                }
            }
        } finally {
            shouldFollowUpSync = driveSyncRequestedWhileRunning
            driveSyncRequestedWhileRunning = false
            isDriveSyncRunning = false
        }

        if (shouldFollowUpSync && !isDriveRestoreInProgress) {
            scheduleImmediateDriveAutoSync(debounceMillis = 1200L)
        }
    }

    private suspend fun obtainDriveAccessToken(
        userEmail: String,
        actionOnConsent: DrivePendingAction,
        allowConsentPrompt: Boolean
    ): String? {
        cachedDriveAccessToken?.takeIf { it.isNotBlank() }?.let { return it }

        val isBn = uiState.value.prefs.language == AppLanguage.BN
        return when (
            val auth = GoogleDriveAuthHelper.requestDriveAccessToken(
                context = getApplication(),
                accountEmail = userEmail
            )
        ) {
            is DriveAuthOutcome.Authorized -> {
                cachedDriveAccessToken = auth.accessToken
                auth.accessToken
            }

            is DriveAuthOutcome.NeedsUserConsent -> {
                pendingDriveConsentAction = actionOnConsent
                _driveSyncState.value = _driveSyncState.value.copy(
                    status = DriveSyncStatus.NEEDS_PERMISSION,
                    message = if (isBn) {
                        "Google Drive এনক্রিপ্টেড ব্যাকআপের জন্য অনুমতি প্রয়োজন।"
                    } else {
                        "Google Drive permission required for automatic encrypted sync."
                    },
                    isError = false
                )
                if (allowConsentPrompt) {
                    _pendingDriveConsent.value = auth.pendingIntent
                }
                null
            }

            is DriveAuthOutcome.Error -> {
                when (auth.kind) {
                    DriveAuthErrorKind.OAUTH_RESTRICTED_403 -> {
                        _driveSyncState.value = _driveSyncState.value.copy(
                            status = DriveSyncStatus.RESTRICTED_403,
                            message = driveRestricted403Message(isBn),
                            isError = true
                        )
                    }

                    DriveAuthErrorKind.OFFLINE -> {
                        _driveSyncState.value = _driveSyncState.value.copy(
                            status = DriveSyncStatus.PENDING_OFFLINE,
                            message = if (isBn) {
                                "অফলাইন — অনলাইন হলে Google Drive অটো-সিঙ্ক চালু হবে।"
                            } else {
                                "Offline — encrypted Google Drive sync will resume once online."
                            },
                            isError = false
                        )
                    }

                    DriveAuthErrorKind.DECLINED -> {
                        _driveSyncState.value = _driveSyncState.value.copy(
                            status = DriveSyncStatus.NEEDS_PERMISSION,
                            message = if (isBn) {
                                "Google Drive অনুমতি বাতিল হয়েছে। লোকাল হিসাব নিরাপদ আছে—যেকোনো সময় অনুমতি দিতে পারবেন।"
                            } else {
                                "Google Drive permission was declined. Local records remain safe."
                            },
                            isError = false
                        )
                    }

                    DriveAuthErrorKind.PLAY_SERVICES_UNAVAILABLE,
                    DriveAuthErrorKind.GENERAL -> {
                        _driveSyncState.value = _driveSyncState.value.copy(
                            status = DriveSyncStatus.NEEDS_PERMISSION,
                            message = if (isBn) {
                                "এই মুহূর্তে Google Drive সংযোগ করা যায়নি। লোকাল অ্যাপ ও JSON/CSV ব্যাকআপ সম্পূর্ণ সচল আছে।"
                            } else {
                                "Unable to connect to Google Drive right now. Local tracking and JSON/CSV backup remain fully available."
                            },
                            isError = false
                        )
                    }
                }
                null
            }
        }
    }

    private fun driveRestricted403Message(isBn: Boolean): String = if (isBn) {
        "Google OAuth/Drive যাচাইকরণ সীমাবদ্ধতার (Error 403) কারণে ক্লাউড সিঙ্ক সাময়িকভাবে বন্ধ আছে। আপনার সব হিসাব লোকালি নিরাপদ আছে এবং JSON/CSV ব্যাকআপ সম্পূর্ণ সচল রয়েছে।"
    } else {
        "Google Drive sync is temporarily blocked by external OAuth verification settings (Error 403). Your local accounts, transactions, AI tools, and JSON/CSV backup continue working safely."
    }

    fun setEnableSubcategories(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setEnableSubcategories(enabled)
        scheduleCentralFirestoreSync()
    }

    fun setAutoOpenKeypad(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setAutoOpenKeypad(enabled)
        scheduleCentralFirestoreSync()
    }

    fun setDefaultAccountId(accountId: Long) = viewModelScope.launch {
        prefsRepo.setDefaultAccountId(accountId)
        scheduleCentralFirestoreSync()
    }

    fun setStartOfWeek(startOfWeek: StartOfWeek) = viewModelScope.launch {
        prefsRepo.setStartOfWeek(startOfWeek)
        scheduleCentralFirestoreSync()
    }

    fun setMainCurrency(currencyCode: String) = viewModelScope.launch {
        prefsRepo.setMainCurrency(currencyCode)
        scheduleCentralFirestoreSync()
    }

    fun setSecondaryCurrency(currencyCode: String) = viewModelScope.launch {
        prefsRepo.setSecondaryCurrency(currencyCode)
        scheduleCentralFirestoreSync()
    }

    fun setUserCountry(countryCode: String) = viewModelScope.launch {
        prefsRepo.setUserCountryCode(countryCode)
        scheduleCentralFirestoreSync()
    }

    fun setHapticFeedback(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setHapticFeedback(enabled)
        scheduleCentralFirestoreSync()
    }

    fun setNotificationPreferences(budget: Boolean, credit: Boolean, loan: Boolean) = viewModelScope.launch {
        prefsRepo.setNotificationPreferences(budget, credit, loan)
        scheduleCentralFirestoreSync()
    }

    fun setDailyReminderConfig(enabled: Boolean, hour: Int, minute: Int) = viewModelScope.launch {
        prefsRepo.setDailyReminderConfig(enabled, hour, minute)
        scheduleCentralFirestoreSync()
    }

    fun setLoanDayBeforeEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setLoanDayBeforeEnabled(enabled)
        scheduleCentralFirestoreSync()
    }

    fun setLoanReminderTime(hour: Int, minute: Int) = viewModelScope.launch {
        prefsRepo.setLoanReminderTime(hour, minute)
        scheduleCentralFirestoreSync()
    }

    fun setHighSpendAlertEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setHighSpendAlertConfig(enabled)
        scheduleCentralFirestoreSync()
    }

    fun setAppUpdateNotifEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setAppUpdateNotifEnabled(enabled)
        scheduleCentralFirestoreSync()
    }

    fun setRecurringBillNotifEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setRecurringBillNotifEnabled(enabled)
        scheduleCentralFirestoreSync()
    }

    fun setCategoryBudgetNotifEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setCategoryBudgetNotifEnabled(enabled)
        scheduleCentralFirestoreSync()
    }

    fun setSyncProblemNotifEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setSyncProblemNotifEnabled(enabled)
        if (!enabled) {
            clearBackgroundTaskAlert(BG_TASK_FIRESTORE_SYNC_ID)
            AmarHisabNotificationManager.clearSyncProblemState(getApplication())
        }
        scheduleCentralFirestoreSync()
    }

    fun setUnusualSpendNotifEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setUnusualSpendNotifEnabled(enabled)
        scheduleCentralFirestoreSync()
    }

    fun setLowWalletBalanceNotifEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setLowWalletBalanceNotifEnabled(enabled)
        scheduleCentralFirestoreSync()
    }

    fun setLowWalletBalanceThreshold(threshold: Double) = viewModelScope.launch {
        prefsRepo.setLowWalletBalanceThreshold(threshold)
        scheduleCentralFirestoreSync()
    }

    fun setSavingsGoalNotifEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setSavingsGoalNotifEnabled(enabled)
        scheduleCentralFirestoreSync()
    }

    fun setPeriodicSummaryNotifEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setPeriodicSummaryNotifEnabled(enabled)
        scheduleCentralFirestoreSync()
    }

    fun setBackupNotifEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setBackupNotifEnabled(enabled)
        scheduleCentralFirestoreSync()
    }

    fun upsertRecurringBill(bill: RecurringBillItem) = viewModelScope.launch {
        prefsRepo.upsertRecurringBill(bill)
        scheduleCentralFirestoreSync()
        evaluateDueTomorrowRecurringBillsIfNeeded()
    }

    fun deleteRecurringBill(billId: String) = viewModelScope.launch {
        prefsRepo.deleteRecurringBill(billId)
        scheduleCentralFirestoreSync()
    }

    private val voiceAlertSpeakInFlight = java.util.concurrent.atomic.AtomicBoolean(false)

    fun setVoiceAlertEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setVoiceAlertEnabled(enabled)
        scheduleCentralFirestoreSync()
        val appContext = getApplication<Application>()
        val tz = systemClockMonitor.timeContext.value.timeZone
        runCatching {
            if (enabled) {
                AmarHisabNotificationManager.syncVoiceAlertSchedule(
                    context = appContext,
                    prefs = uiState.value.prefs.copy(voiceAlertEnabled = true),
                    nowMillis = System.currentTimeMillis(),
                    timeZone = tz
                )
            } else {
                AmarHisabNotificationManager.cancelVoiceAlertSchedule(appContext)
            }
        }.onFailure { e ->
            Log.w(TAG, "Immediate voice alert schedule sync failed", e)
        }
    }

    fun setVoiceAlertHonorific(honorific: VoiceAlertHonorific) = viewModelScope.launch {
        prefsRepo.setVoiceAlertHonorific(honorific)
        scheduleCentralFirestoreSync()
        val currentPrefs = uiState.value.prefs
        if (currentPrefs.voiceAlertEnabled) {
            runCatching {
                AmarHisabNotificationManager.syncVoiceAlertSchedule(
                    context = getApplication(),
                    prefs = currentPrefs.copy(voiceAlertHonorific = honorific),
                    nowMillis = System.currentTimeMillis(),
                    timeZone = systemClockMonitor.timeContext.value.timeZone
                )
            }
        }
    }

    fun onNotificationPermissionUpdated(granted: Boolean) = viewModelScope.launch {
        if (!granted) return@launch
        val state = uiState.value
        runCatching {
            AmarHisabNotificationManager.ensureChannels(getApplication(), state.prefs.language)
            AmarHisabNotificationManager.scheduleAllReminders(
                context = getApplication(),
                prefs = state.prefs,
                loans = state.loans,
                nowMillis = System.currentTimeMillis(),
                timeZone = systemClockMonitor.timeContext.value.timeZone
            )
        }.onFailure { e ->
            Log.w(TAG, "Resync after notification permission update skipped", e)
        }
    }

    /**
     * Speaks any queued deferred Voice Alert (or a missed due scheduled alert whose trigger time
     * has already passed) once the device and app are unlocked, then clears the queue so it never
     * repeats endlessly. Never fires early before the scheduled alarm time.
     */
    fun triggerInAppVoiceAlertIfDue(forceSpeakPending: Boolean = false) = viewModelScope.launch(Dispatchers.IO) {
        val state = uiState.value
        val prefs = state.prefs
        val appContext = getApplication<Application>()
        if (!prefs.voiceAlertEnabled || !prefs.hasCompletedWelcome) {
            AmarHisabNotificationManager.clearPendingVoiceAlert(appContext)
            return@launch
        }
        if (VoiceAlertSpeaker.isDeviceLocked(appContext)) return@launch
        if (!voiceAlertSpeakInFlight.compareAndSet(false, true)) return@launch

        try {
            val nowMillis = System.currentTimeMillis()
            val tz = systemClockMonitor.timeContext.value.timeZone
            AmarHisabNotificationManager.deliverPendingVoiceAlertIfReady(
                context = appContext,
                prefs = prefs,
                nowMillis = nowMillis,
                timeZone = tz
            )
        } finally {
            voiceAlertSpeakInFlight.set(false)
        }
    }

    fun clearNotificationHistory() = viewModelScope.launch {
        val currentSignatures = uiState.value.smartAlerts.map { alertSignature(it) }
        if (currentSignatures.isNotEmpty()) {
            _dismissedAlertSignatures.value = _dismissedAlertSignatures.value + currentSignatures
        }
        _backgroundTaskAlerts.value = emptyMap()
        prefsRepo.clearNotificationLog()
    }

    fun setAppLock(enabled: Boolean, pin: String) = viewModelScope.launch {
        prefsRepo.setAppLock(enabled, pin)
        if (enabled) {
            // Keep current authenticated session unlocked after user explicitly enables PIN lock;
            // next cold launch or background return will require authentication.
            _isAppUnlocked.value = true
        } else if (!uiState.value.prefs.biometricUnlockEnabled) {
            _isAppUnlocked.value = true
        }
    }

    fun setupAppCredentialWithSecurityQuestions(
        credential: String,
        mode: com.example.core.AppCredentialMode,
        childhoodNickname: String,
        favouritePerson: String,
        favouritePlace: String
    ) = viewModelScope.launch {
        prefsRepo.setupAppCredentialWithSecurityQuestions(
            credential = credential,
            mode = mode,
            childhoodNickname = childhoodNickname,
            favouritePerson = favouritePerson,
            favouritePlace = favouritePlace
        )
        _isAppUnlocked.value = true
    }

    fun resetAppCredentialAfterRecovery(
        newCredential: String,
        mode: com.example.core.AppCredentialMode
    ) = viewModelScope.launch {
        prefsRepo.resetAppCredentialAfterRecovery(newCredential, mode)
        _isAppUnlocked.value = true
    }

    fun recordAppLockFailedAttempt() = viewModelScope.launch {
        prefsRepo.recordAppLockFailedAttempt()
    }

    fun clearAppLockFailures() = viewModelScope.launch {
        prefsRepo.clearAppLockFailures()
    }

    fun recordRecoveryFailedAttempt() = viewModelScope.launch {
        prefsRepo.recordRecoveryFailedAttempt()
    }

    fun clearRecoveryFailures() = viewModelScope.launch {
        prefsRepo.clearRecoveryFailures()
    }

    fun setBiometricUnlock(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setBiometricUnlockEnabled(enabled)
        if (enabled) {
            // User already verified biometrics when toggling ON; stay unlocked in this session,
            // and enforce biometric authentication on launch and background return.
            _isAppUnlocked.value = true
        } else if (!uiState.value.prefs.appLockEnabled) {
            _isAppUnlocked.value = true
        }
    }

    fun onAppBackgrounded(nowMillis: Long = System.currentTimeMillis()) {
        if (uiState.value.prefs.isLaunchLockActive && _isAppUnlocked.value) {
            lastBackgroundedAtMillis = nowMillis
        }
    }

    fun onAppForegrounded(
        nowMillis: Long = System.currentTimeMillis(),
        graceWindowMillis: Long = 2_000L
    ) {
        val bgAt = lastBackgroundedAtMillis
        lastBackgroundedAtMillis = 0L
        if (bgAt > 0L && uiState.value.prefs.isLaunchLockActive) {
            if (nowMillis - bgAt >= graceWindowMillis) {
                _isAppUnlocked.value = false
            }
        }
    }

    fun updateHomeDashboardLayout(
        layoutStyle: HomeLayoutStyle,
        order: List<HomeSectionId>,
        hidden: Set<HomeSectionId>
    ) {
        val cleanOrder = order.distinct().let { list ->
            list + HomeSectionId.entries.filterNot { it in list }
        }
        val cleanHidden = hidden.toSet()
        _pendingDashboardLayout.value = PendingDashboardLayout(
            layoutStyle = layoutStyle,
            order = cleanOrder,
            hidden = cleanHidden
        )
        viewModelScope.launch {
            prefsRepo.updateHomeDashboardLayout(layoutStyle, cleanOrder, cleanHidden)
            scheduleCentralFirestoreSync()
        }
    }

    fun updateCategoryOrder(type: TransactionType, orderedIds: List<String>) = viewModelScope.launch {
        prefsRepo.setCategoryOrder(type, orderedIds)
        scheduleCentralFirestoreSync()
    }

    fun setCategorySortMode(mode: CategorySortMode) = viewModelScope.launch {
        prefsRepo.setCategorySortMode(mode)
        scheduleCentralFirestoreSync()
    }

    fun upsertManagedCategory(item: ManagedCategoryItem) = viewModelScope.launch {
        val activeLang = uiState.value.prefs.language
        val locallyEnriched = com.example.localization.CustomLabelLocalizationEngine.enrichCategoryLocally(
            item = item,
            inputLanguage = activeLang
        )
        prefsRepo.upsertManagedCategory(locallyEnriched)
        scheduleCentralFirestoreSync()
        scheduleBackgroundCategoryTranslation(locallyEnriched, activeLang)
    }

    private fun schedulePendingCustomCategoryTranslations(targetLanguage: AppLanguage) {
        if (!connectivityMonitor.isOnline.value) return
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = runCatching { prefsRepo.userPrefs.first() }.getOrNull() ?: return@launch
            prefs.managedCategoryOverrides
                .filter { it.id !in prefs.deletedCategoryIds }
                .take(24)
                .forEach { cat ->
                    scheduleBackgroundCategoryTranslation(cat, targetLanguage)
                }

            // Also scan user-created wallets/accounts, custom business sectors, savings goals,
            // and recent manual transaction subcategories/titles in one batched background call.
            val accounts = runCatching { db.accountDao().getAllAccountsOnce() }.getOrDefault(emptyList())
            val goals = runCatching { db.savingsGoalDao().getAllGoalsOnce() }.getOrDefault(emptyList())
            val recentTx = runCatching { db.transactionDao().getAllTransactionsOnce() }
                .getOrDefault(emptyList())
                .take(30)

            val candidateLabels = buildList {
                accounts.forEach { acc -> addAll(extractAccountTranslatableLabels(acc)) }
                goals.forEach { goal -> if (goal.name.isNotBlank()) add(goal.name) }
                recentTx.forEach { tx ->
                    if (tx.subcategory.isNotBlank()) add(tx.subcategory)
                    if (tx.type != TransactionType.TRANSFER && tx.title.trim().length in 2..48) {
                        add(tx.title)
                    }
                }
            }
            if (candidateLabels.isNotEmpty()) {
                scheduleBackgroundManualTextTranslations(candidateLabels, targetLanguage)
            }
        }
    }

    private fun extractAccountTranslatableLabels(account: AccountEntity): List<String> = buildList {
        val rawName = account.name.trim()
        val rawProvider = account.bankOrProvider.trim()
        val rawSubtype = account.accountSubtype.trim()
        if (rawProvider.isNotBlank() && !isKnownCatalogProviderOrSector(account.type, rawProvider)) {
            add(rawProvider)
        }
        if (rawSubtype.isNotBlank()) {
            add(rawSubtype)
        }
        if (rawName.isNotBlank() && !isKnownCatalogProviderOrSector(account.type, rawName)) {
            val generatedEn = com.example.data.model.AccountNameResolver.defaultAccountName(
                type = account.type,
                bankOrProvider = account.bankOrProvider,
                accountSubtype = account.accountSubtype,
                cardNetwork = account.cardNetwork,
                currencyCode = account.currencyCode,
                language = AppLanguage.EN
            )
            val generatedBn = com.example.data.model.AccountNameResolver.defaultAccountName(
                type = account.type,
                bankOrProvider = account.bankOrProvider,
                accountSubtype = account.accountSubtype,
                cardNetwork = account.cardNetwork,
                currencyCode = account.currencyCode,
                language = AppLanguage.BN
            )
            val normName = com.example.localization.CustomLabelLocalizationEngine.normalizeKey(rawName)
            val isAutoGenerated = normName == com.example.localization.CustomLabelLocalizationEngine.normalizeKey(generatedEn) ||
                normName == com.example.localization.CustomLabelLocalizationEngine.normalizeKey(generatedBn)
            if (!isAutoGenerated) {
                add(rawName)
            }
        }
    }

    private fun isKnownCatalogProviderOrSector(type: AccountType, raw: String): Boolean {
        val norm = com.example.localization.CustomLabelLocalizationEngine.normalizeKey(raw)
        if (norm.isBlank()) return true
        if (type.isInvestmentOrBusiness && com.example.data.model.BusinessSectorCatalog.findMatchingSector(raw) != null) {
            return true
        }
        if (type.isWallet && com.example.data.model.InternationalMfsCatalog.allProviders().any {
                com.example.localization.CustomLabelLocalizationEngine.normalizeKey(it.en) == norm ||
                    com.example.localization.CustomLabelLocalizationEngine.normalizeKey(it.bn) == norm
            }
        ) {
            return true
        }
        if (type.isBankOrCard &&
            com.example.data.model.InternationalBankCatalog.all.any {
                com.example.localization.CustomLabelLocalizationEngine.normalizeKey(it.en) == norm ||
                    com.example.localization.CustomLabelLocalizationEngine.normalizeKey(it.bn) == norm
            }
        ) {
            return true
        }
        return false
    }

    private fun scheduleBackgroundManualTextTranslations(
        rawLabels: List<String>,
        activeLanguage: AppLanguage = uiState.value.prefs.language
    ) {
        if (!connectivityMonitor.isOnline.value) return
        val langCode = activeLanguage.code.lowercase(java.util.Locale.ROOT)
        val batch = mutableListOf<Pair<String, String>>()
        val seedById = linkedMapOf<String, String>()
        val seenNorm = hashSetOf<String>()

        rawLabels.forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.length < 2) return@forEach
            val norm = com.example.localization.CustomLabelLocalizationEngine.normalizeKey(trimmed)
            if (norm.isBlank() || !seenNorm.add(norm)) return@forEach
            if (!com.example.localization.CustomLabelLocalizationEngine.textNeedsOnlineTranslation(trimmed, activeLanguage)) {
                return@forEach
            }
            val attemptKey = "txt:$norm:$langCode"
            if (!attemptedCustomLabelTranslations.add(attemptKey)) return@forEach
            val id = "t${batch.size}"
            batch += (id to trimmed)
            seedById[id] = trimmed
            if (batch.size >= 12) return@forEach
        }

        if (batch.isEmpty()) return

        viewModelScope.launch(Dispatchers.IO) {
            val resolved = aiService.translateCustomFinanceLabels(
                items = batch,
                activeLanguage = activeLanguage
            )
            if (resolved.isEmpty()) return@launch

            val updatedJson = com.example.localization.CustomLabelLocalizationEngine
                .mergePersistentOnlineTranslations(
                    results = resolved,
                    seedById = seedById
                )
            if (updatedJson != null) {
                prefsRepo.setCustomLabelTranslationsJson(updatedJson)
                scheduleCentralFirestoreSync()
            }
        }
    }

    private fun scheduleBackgroundCategoryTranslation(
        item: ManagedCategoryItem,
        activeLanguage: AppLanguage
    ) {
        if (!connectivityMonitor.isOnline.value) return
        val itemsToResolve = mutableListOf<Pair<String, String>>()
        val seedById = linkedMapOf<String, String>()
        val langCode = activeLanguage.code.lowercase(java.util.Locale.ROOT)

        fun preferredEnglishFirstInput(en: String, bn: String, orig: String, translations: Map<String, String>): String {
            val pivotEn = translations["en"]?.trim()
                ?.takeIf { it.isNotBlank() && com.example.localization.CustomLabelLocalizationEngine.containsLatinScript(it) && !com.example.localization.CustomLabelLocalizationEngine.containsBengaliScript(it) }
                ?: en.trim().takeIf {
                    it.isNotBlank() && !it.equals(bn.trim(), ignoreCase = true) &&
                        com.example.localization.CustomLabelLocalizationEngine.containsLatinScript(it) &&
                        !com.example.localization.CustomLabelLocalizationEngine.containsBengaliScript(it)
                }
            return pivotEn ?: orig.trim().ifBlank { en.trim().ifBlank { bn.trim() } }
        }

        if (!item.isBuiltIn &&
            com.example.localization.CustomLabelLocalizationEngine.labelNeedsOnlineTranslation(
                en = item.en,
                bn = item.bn,
                originalLabel = item.originalLabel,
                translations = item.translations,
                activeLanguage = activeLanguage
            )
        ) {
            val seed = item.originalLabel.trim().ifBlank { item.en.trim().ifBlank { item.bn.trim() } }
            val promptInput = preferredEnglishFirstInput(item.en, item.bn, item.originalLabel, item.translations)
            val cacheKey = "cat:${item.id}:$seed:$langCode"
            if (attemptedCustomLabelTranslations.add(cacheKey)) {
                itemsToResolve += ("__cat__" to promptInput)
                seedById["__cat__"] = seed
            }
        }

        item.subcategories.forEach { sub ->
            if (com.example.localization.CustomLabelLocalizationEngine.labelNeedsOnlineTranslation(
                    en = sub.en,
                    bn = sub.bn,
                    originalLabel = sub.originalLabel,
                    translations = sub.translations,
                    activeLanguage = activeLanguage
                )
            ) {
                val seed = sub.originalLabel.trim().ifBlank { sub.en.trim().ifBlank { sub.bn.trim() } }
                val promptInput = preferredEnglishFirstInput(sub.en, sub.bn, sub.originalLabel, sub.translations)
                val cacheKey = "sub:${item.id}:${sub.key}:$seed:$langCode"
                if (attemptedCustomLabelTranslations.add(cacheKey)) {
                    val reqId = "sub:${sub.key}"
                    itemsToResolve += (reqId to promptInput)
                    seedById[reqId] = seed
                }
            }
        }

        if (itemsToResolve.isEmpty()) return

        val snapshotOrig = item.originalLabel.trim().ifBlank { item.en.trim().ifBlank { item.bn.trim() } }
        viewModelScope.launch(Dispatchers.IO) {
            val resolved = aiService.translateCustomFinanceLabels(
                items = itemsToResolve,
                activeLanguage = activeLanguage
            )
            if (resolved.isEmpty()) return@launch

            val updatedCacheJson = com.example.localization.CustomLabelLocalizationEngine
                .mergePersistentOnlineTranslations(
                    results = resolved,
                    seedById = seedById
                )
            if (updatedCacheJson != null) {
                prefsRepo.setCustomLabelTranslationsJson(updatedCacheJson)
                scheduleCentralFirestoreSync()
            }

            val catResult = resolved["__cat__"]
            val subResults = resolved.entries
                .filter { it.key.startsWith("sub:") }
                .associate { it.key.removePrefix("sub:") to it.value }

            val hasUsefulTranslation = (catResult?.hasClearMeaning == true) ||
                subResults.values.any { it.hasClearMeaning }
            if (!hasUsefulTranslation) return@launch

            val latestPrefs = runCatching { prefsRepo.userPrefs.first() }.getOrNull() ?: return@launch
            if (item.id in latestPrefs.deletedCategoryIds) return@launch
            val currentItem = latestPrefs.managedCategoryOverrides.firstOrNull { it.id == item.id } ?: return@launch

            // Guard against overwriting if user manually renamed the category while background call was in flight
            val currentOrig = currentItem.originalLabel.trim()
                .ifBlank { currentItem.en.trim().ifBlank { currentItem.bn.trim() } }
            val effectiveCatResult = if (currentOrig == snapshotOrig) catResult else null

            val merged = com.example.localization.CustomLabelLocalizationEngine.mergeOnlineTranslations(
                item = currentItem,
                categoryTranslation = effectiveCatResult,
                subcategoryTranslations = subResults
            )
            if (merged != currentItem) {
                prefsRepo.upsertManagedCategory(merged)
                scheduleCentralFirestoreSync()
            }
        }
    }

    fun deleteManagedCategory(categoryId: String, isBuiltIn: Boolean) = viewModelScope.launch {
        prefsRepo.deleteManagedCategory(categoryId, isBuiltIn)
        scheduleCentralFirestoreSync(
            deletedDocKey = "categories/${FirestorePayloadMapper.categoryDocId(categoryId)}"
        )
    }

    fun resetCategoriesToDefault() = viewModelScope.launch {
        prefsRepo.resetCategoriesToDefault()
        scheduleCentralFirestoreSync()
    }

    fun addAccount(account: AccountEntity) = viewModelScope.launch {
        repository.addAccount(account)
        scheduleCentralFirestoreSync()
        scheduleBackgroundManualTextTranslations(
            extractAccountTranslatableLabels(account),
            uiState.value.prefs.language
        )
        evaluateWalletAndGoalAlerts()
    }

    fun updateAccount(account: AccountEntity) = viewModelScope.launch {
        val previousBalances = db.accountDao().getAllAccountsOnce().associate { it.id to it.balance }
        repository.updateAccount(account)
        scheduleCentralFirestoreSync()
        scheduleBackgroundManualTextTranslations(
            extractAccountTranslatableLabels(account),
            uiState.value.prefs.language
        )
        evaluateWalletAndGoalAlerts(previousBalancesByAccountId = previousBalances)
    }

    fun deleteAccount(accountId: Long) = viewModelScope.launch {
        repository.deleteAccount(accountId)
        val currentOrder = uiState.value.prefs.accountOrder
        if (accountId in currentOrder) {
            val pruned = currentOrder.filterNot { it == accountId }
            _pendingAccountOrder.value = pruned
            prefsRepo.setAccountOrder(pruned)
            _pendingAccountOrder.value = null
        }
        scheduleCentralFirestoreSync(
            deletedDocKey = "accounts/${FirestorePayloadMapper.accountDocId(accountId)}"
        )
    }

    fun updateAccountOrder(orderedIds: List<Long>) = viewModelScope.launch {
        val clean = orderedIds.distinct()
        _pendingAccountOrder.value = clean
        try {
            prefsRepo.setAccountOrder(clean)
            scheduleCentralFirestoreSync()
        } finally {
            if (_pendingAccountOrder.value == clean) {
                _pendingAccountOrder.value = null
            }
        }
    }

    fun addTransaction(
        title: String,
        amount: Double,
        type: TransactionType,
        category: ExpenseCategory,
        accountId: Long,
        subcategory: String = "",
        note: String = "",
        timestamp: Long = System.currentTimeMillis(),
        managedCategoryId: String? = null
    ) = viewModelScope.launch {
        val previousBalances = db.accountDao().getAllAccountsOnce().associate { it.id to it.balance }
        val saved = repository.addTransaction(
            title = title,
            amount = amount,
            type = type,
            category = category,
            subcategory = subcategory,
            accountId = accountId,
            note = note,
            timestamp = timestamp,
            managedCategoryId = managedCategoryId
        )
        if (!saved) return@launch
        scheduleCentralFirestoreSync()
        if (type != TransactionType.TRANSFER) {
            val manualLabels = buildList {
                if (subcategory.isNotBlank()) add(subcategory)
                if (title.trim().length in 2..48) add(title)
            }
            if (manualLabels.isNotEmpty()) {
                scheduleBackgroundManualTextTranslations(manualLabels, uiState.value.prefs.language)
            }
        }
        if (type == TransactionType.EXPENSE) {
            val newestExpense = db.transactionDao().getAllTransactionsOnce()
                .filter {
                    it.type == TransactionType.EXPENSE &&
                        it.accountId == accountId &&
                        it.timestamp == timestamp &&
                        kotlin.math.abs(it.amount - amount) < 0.005
                }
                .maxByOrNull { it.id }
            evaluateImmediateThresholdAlerts(
                newestExpenseTransaction = newestExpense,
                previousBalancesByAccountId = previousBalances
            )
        } else {
            evaluateWalletAndGoalAlerts(previousBalancesByAccountId = previousBalances)
        }
    }

    private suspend fun evaluateImmediateThresholdAlerts(
        newestExpenseTransaction: TransactionEntity? = null,
        previousBalancesByAccountId: Map<Long, Double> = emptyMap()
    ) {
        runCatching {
            val prefs = prefsRepo.userPrefs.first()
            val accounts = db.accountDao().getAllAccountsOnce()
            val transactions = db.transactionDao().getAllTransactionsOnce()
            val goals = db.savingsGoalDao().getAllGoalsOnce()
            if (transactions.isEmpty() && accounts.isEmpty() && goals.isEmpty()) return

            val timeCtx = systemClockMonitor.timeContext.value
            val activeTz = timeCtx.timeZone
            val snapshot = marketSyncState.value.snapshot
            val mainCur = prefs.mainCurrencyCode

            val cal = Calendar.getInstance(activeTz).apply { timeInMillis = System.currentTimeMillis() }
            val currentMonth = cal.get(Calendar.MONTH)
            val currentYear = cal.get(Calendar.YEAR)

            val categoryBudgets = db.categoryBudgetDao().getAllCategoryBudgetsOnce()
            val loans = db.loanDao().getAllLoansOnce()

            val spentThisMonth = transactions
                .filter { tx ->
                    if (!com.example.data.model.LoanCategoryCodec.countsAsOrdinaryExpense(tx, prefs, loans)) {
                        return@filter false
                    }
                    val txCal = Calendar.getInstance(activeTz).apply { timeInMillis = tx.timestamp }
                    txCal.get(Calendar.MONTH) == currentMonth && txCal.get(Calendar.YEAR) == currentYear
                }
                .sumOf { snapshot.convertCurrencyCode(it.amount, it.currencyCode, mainCur) }

            val todayStartCal = Calendar.getInstance(activeTz).apply {
                timeInMillis = System.currentTimeMillis()
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val todayStart = todayStartCal.timeInMillis
            todayStartCal.add(Calendar.DAY_OF_MONTH, 1)
            val tomorrowStart = todayStartCal.timeInMillis

            val todaySpend = transactions
                .filter {
                    com.example.data.model.LoanCategoryCodec.countsAsOrdinaryExpense(it, prefs, loans) &&
                        it.timestamp in todayStart until tomorrowStart
                }
                .sumOf { snapshot.convertCurrencyCode(it.amount, it.currencyCode, mainCur) }
            val triggered = AmarHisabNotificationManager.evaluateAndTriggerImmediateThresholdAlerts(
                context = getApplication(),
                prefs = prefs,
                accounts = accounts,
                transactions = transactions,
                spentThisMonth = spentThisMonth,
                todaySpend = todaySpend,
                nowMillis = System.currentTimeMillis(),
                timeZone = activeTz,
                categoryBudgets = categoryBudgets,
                loans = loans,
                newestExpenseTransaction = newestExpenseTransaction,
                previousBalancesByAccountId = previousBalancesByAccountId,
                goals = goals,
                marketSnapshot = snapshot
            )
            triggered.forEach { item ->
                prefsRepo.appendNotificationLogEntry(item)
            }
        }.onFailure { e ->
            Log.w(TAG, "Threshold alert evaluation skipped", e)
        }
    }

    private suspend fun evaluateWalletAndGoalAlerts(
        previousBalancesByAccountId: Map<Long, Double> = emptyMap()
    ) {
        runCatching {
            val prefs = prefsRepo.userPrefs.first()
            val accounts = db.accountDao().getAllAccountsOnce()
            val goals = db.savingsGoalDao().getAllGoalsOnce()
            val snapshot = marketSyncState.value.snapshot
            val nowMillis = System.currentTimeMillis()
            val triggered = buildList {
                if (accounts.isNotEmpty()) {
                    addAll(
                        AmarHisabNotificationManager.evaluateLowWalletBalanceAlerts(
                            context = getApplication(),
                            prefs = prefs,
                            accounts = accounts,
                            previousBalancesByAccountId = previousBalancesByAccountId,
                            marketSnapshot = snapshot,
                            nowMillis = nowMillis
                        )
                    )
                }
                if (goals.isNotEmpty()) {
                    addAll(
                        AmarHisabNotificationManager.evaluateSavingsGoalAlerts(
                            context = getApplication(),
                            prefs = prefs,
                            goals = goals,
                            nowMillis = nowMillis
                        )
                    )
                }
            }
            triggered.forEach { item ->
                prefsRepo.appendNotificationLogEntry(item)
            }
        }.onFailure { e ->
            Log.w(TAG, "Wallet/goal alert evaluation skipped", e)
        }
    }

    fun transferFunds(
        fromAccountId: Long,
        toAccountId: Long,
        amount: Double,
        note: String,
        timestamp: Long = System.currentTimeMillis(),
        customConversionRate: Double? = null,
        adjustmentPercent: Double = 0.0,
        fixedAdjustmentAmount: Double = 0.0
    ) = viewModelScope.launch {
        val previousBalances = db.accountDao().getAllAccountsOnce().associate { it.id to it.balance }
        val currentAccounts = uiState.value.accounts
        val fromCode = currentAccounts.firstOrNull { it.id == fromAccountId }?.currencyCode ?: "BDT"
        val toCode = currentAccounts.firstOrNull { it.id == toAccountId }?.currencyCode ?: fromCode
        val conversionRate = if (fromCode.equals(toCode, ignoreCase = true)) {
            1.0
        } else {
            customConversionRate?.takeIf { it > 0.0 && it.isFinite() }
                ?: marketSyncState.value.snapshot.convertCurrencyCode(1.0, fromCode, toCode)
        }
        val transferred = repository.transferFunds(
            fromAccountId = fromAccountId,
            toAccountId = toAccountId,
            amount = amount,
            note = note,
            timestamp = timestamp,
            conversionRate = conversionRate,
            adjustmentPercent = adjustmentPercent,
            fixedAdjustmentAmount = fixedAdjustmentAmount
        )
        if (!transferred) return@launch
        scheduleCentralFirestoreSync()
        val fromAccount = currentAccounts.firstOrNull { it.id == fromAccountId }
        if (fromAccount?.type == AccountType.CREDIT_CARD) {
            evaluateImmediateThresholdAlerts(previousBalancesByAccountId = previousBalances)
        } else {
            evaluateWalletAndGoalAlerts(previousBalancesByAccountId = previousBalances)
        }
    }

    fun deleteTransaction(id: Long) = viewModelScope.launch {
        val previousBalances = db.accountDao().getAllAccountsOnce().associate { it.id to it.balance }
        repository.deleteTransaction(id)
        scheduleCentralFirestoreSync(
            deletedDocKey = "transactions/${FirestorePayloadMapper.transactionDocId(id)}"
        )
        evaluateWalletAndGoalAlerts(previousBalancesByAccountId = previousBalances)
    }

    fun updateTransaction(
        transactionId: Long,
        title: String,
        amount: Double,
        type: TransactionType,
        category: ExpenseCategory,
        accountId: Long,
        subcategory: String = "",
        note: String = "",
        timestamp: Long = System.currentTimeMillis()
    ) = viewModelScope.launch {
        val previousBalances = db.accountDao().getAllAccountsOnce().associate { it.id to it.balance }
        val updated = repository.updateTransaction(
            transactionId = transactionId,
            title = title,
            amount = amount,
            type = type,
            category = category,
            subcategory = subcategory,
            accountId = accountId,
            note = note,
            timestamp = timestamp
        )
        if (!updated) return@launch
        scheduleCentralFirestoreSync()
        if (type != TransactionType.TRANSFER) {
            val manualLabels = buildList {
                if (subcategory.isNotBlank()) add(subcategory)
                if (title.trim().length in 2..48) add(title)
            }
            if (manualLabels.isNotEmpty()) {
                scheduleBackgroundManualTextTranslations(manualLabels, uiState.value.prefs.language)
            }
        }
        if (type == TransactionType.EXPENSE) {
            evaluateImmediateThresholdAlerts(previousBalancesByAccountId = previousBalances)
        } else {
            evaluateWalletAndGoalAlerts(previousBalancesByAccountId = previousBalances)
        }
    }

    fun updateTransferTransaction(
        transactionId: Long,
        fromAccountId: Long,
        toAccountId: Long,
        amount: Double,
        note: String,
        timestamp: Long = System.currentTimeMillis(),
        customConversionRate: Double? = null,
        adjustmentPercent: Double = 0.0,
        fixedAdjustmentAmount: Double = 0.0
    ) = viewModelScope.launch {
        val previousBalances = db.accountDao().getAllAccountsOnce().associate { it.id to it.balance }
        val currentAccounts = uiState.value.accounts
        val fromCode = currentAccounts.firstOrNull { it.id == fromAccountId }?.currencyCode ?: "BDT"
        val toCode = currentAccounts.firstOrNull { it.id == toAccountId }?.currencyCode ?: fromCode
        val conversionRate = if (fromCode.equals(toCode, ignoreCase = true)) {
            1.0
        } else {
            customConversionRate?.takeIf { it > 0.0 && it.isFinite() }
                ?: marketSyncState.value.snapshot.convertCurrencyCode(1.0, fromCode, toCode)
        }
        val updated = repository.updateTransferTransaction(
            transactionId = transactionId,
            fromAccountId = fromAccountId,
            toAccountId = toAccountId,
            amount = amount,
            note = note,
            timestamp = timestamp,
            conversionRate = conversionRate,
            adjustmentPercent = adjustmentPercent,
            fixedAdjustmentAmount = fixedAdjustmentAmount
        )
        if (!updated) return@launch
        scheduleCentralFirestoreSync()
        evaluateWalletAndGoalAlerts(previousBalancesByAccountId = previousBalances)
    }

    fun addSavingsGoal(
        name: String,
        target: Double,
        dueDateMillis: Long?,
        colorArgb: Long,
        currencyCode: String = uiState.value.prefs.mainCurrencyCode
    ) = viewModelScope.launch {
        repository.addSavingsGoal(name, target, dueDateMillis, colorArgb, currencyCode)
        scheduleCentralFirestoreSync()
        if (name.isNotBlank()) {
            scheduleBackgroundManualTextTranslations(listOf(name), uiState.value.prefs.language)
        }
        evaluateWalletAndGoalAlerts()
    }

    fun fundGoalFromWallet(goal: SavingsGoalEntity, amount: Double, walletId: Long) =
        viewModelScope.launch {
            val previousBalances = db.accountDao().getAllAccountsOnce().associate { it.id to it.balance }
            val targetAcc = uiState.value.accounts.firstOrNull { it.id == walletId }
            val rate = if (targetAcc != null && !targetAcc.currencyCode.equals(goal.currencyCode, ignoreCase = true)) {
                marketSyncState.value.snapshot.convertCurrencyCode(1.0, goal.currencyCode, targetAcc.currencyCode)
            } else {
                1.0
            }
            val funded = repository.fundGoalFromWallet(goal, amount, walletId, conversionRate = rate)
            if (!funded) return@launch
            scheduleCentralFirestoreSync()
            evaluateWalletAndGoalAlerts(previousBalancesByAccountId = previousBalances)
        }

    fun deleteGoal(goalId: Long) = viewModelScope.launch {
        repository.deleteGoal(goalId)
        scheduleCentralFirestoreSync(
            deletedDocKey = "goals/${FirestorePayloadMapper.goalDocId(goalId)}"
        )
    }

    fun addLoan(
        personName: String,
        loanType: LoanType,
        totalAmount: Double,
        note: String,
        dueDateMillis: Long?,
        currencyCode: String = uiState.value.prefs.secondaryCurrencyCode.ifBlank {
            uiState.value.prefs.mainCurrencyCode
        }
    ) = viewModelScope.launch {
        repository.addLoan(personName, loanType, totalAmount, note, dueDateMillis, currencyCode)
        scheduleCentralFirestoreSync()
    }

    fun updateLoan(loan: LoanEntity) = viewModelScope.launch {
        repository.updateLoan(loan)
        scheduleCentralFirestoreSync()
    }

    fun settleLoan(loan: LoanEntity, amount: Double, walletId: Long?) = viewModelScope.launch {
        val previousBalances = db.accountDao().getAllAccountsOnce().associate { it.id to it.balance }
        val targetAcc = walletId?.let { id -> uiState.value.accounts.firstOrNull { it.id == id } }
        val rate = if (targetAcc != null && !targetAcc.currencyCode.equals(loan.currencyCode, ignoreCase = true)) {
            marketSyncState.value.snapshot.convertCurrencyCode(1.0, loan.currencyCode, targetAcc.currencyCode)
        } else {
            1.0
        }
        val isInstallmentPlan = com.example.data.model.LoanInstallmentPlanCodec.isInstallmentPlan(loan)
        val settled = repository.settleLoan(loan, amount, walletId, conversionRate = rate)
        if (!settled) return@launch
        scheduleCentralFirestoreSync()
        if (isInstallmentPlan) {
            evaluateImmediateThresholdAlerts(previousBalancesByAccountId = previousBalances)
        } else {
            evaluateWalletAndGoalAlerts(previousBalancesByAccountId = previousBalances)
        }
    }

    fun createLoanInstallmentPlan(
        lenderName: String,
        amountReceived: Double,
        totalPayable: Double,
        monthlyInstallment: Double,
        totalInstallments: Int,
        dueDateMillis: Long?,
        receivingWalletId: Long?,
        directToSeller: Boolean,
        currencyCode: String,
        loanSubcategoryKey: String = "bank_loan",
        expenseSubcategoryKey: String = com.example.data.model.LoanInstallmentPlanCodec.defaultExpenseSubcategoryKeyForLoanSub(loanSubcategoryKey),
        userNote: String = "",
        timestamp: Long = System.currentTimeMillis()
    ) = viewModelScope.launch {
        val loanId = repository.createLoanInstallmentPlan(
            lenderName = lenderName,
            amountReceived = amountReceived,
            totalPayable = totalPayable,
            monthlyInstallment = monthlyInstallment,
            totalInstallments = totalInstallments,
            dueDateMillis = dueDateMillis,
            receivingWalletId = receivingWalletId,
            directToSeller = directToSeller,
            currencyCode = currencyCode,
            loanSubcategoryKey = loanSubcategoryKey,
            expenseSubcategoryKey = expenseSubcategoryKey,
            userNote = userNote,
            timestamp = timestamp
        ) ?: return@launch
        if (loanId > 0L) {
            scheduleCentralFirestoreSync()
            if (lenderName.isNotBlank()) {
                scheduleBackgroundManualTextTranslations(listOf(lenderName), uiState.value.prefs.language)
            }
            evaluateWalletAndGoalAlerts()
        }
    }

    fun payLoanInstallment(
        loan: LoanEntity,
        paymentAmountLoanCurrency: Double,
        walletId: Long?,
        expenseSubcategoryKeyOverride: String? = null,
        userNote: String = "",
        timestamp: Long = System.currentTimeMillis()
    ) = viewModelScope.launch {
        val previousBalances = db.accountDao().getAllAccountsOnce().associate { it.id to it.balance }
        val targetAcc = walletId?.let { id -> uiState.value.accounts.firstOrNull { it.id == id } }
        val rate = if (targetAcc != null && !targetAcc.currencyCode.equals(loan.currencyCode, ignoreCase = true)) {
            marketSyncState.value.snapshot.convertCurrencyCode(1.0, loan.currencyCode, targetAcc.currencyCode)
        } else {
            1.0
        }
        val paid = repository.payLoanInstallment(
            loan = loan,
            paymentAmountLoanCurrency = paymentAmountLoanCurrency,
            walletId = walletId,
            conversionRate = rate,
            timestamp = timestamp,
            expenseSubcategoryKeyOverride = expenseSubcategoryKeyOverride,
            userNote = userNote
        )
        if (!paid) return@launch
        scheduleCentralFirestoreSync()
        evaluateImmediateThresholdAlerts(previousBalancesByAccountId = previousBalances)
    }

    fun executeRemittanceTransfer(
        fromAccountId: Long,
        toAccountId: Long?,
        principalAmount: Double,
        conversionRate: Double?,
        destCurrencyCode: String,
        channel: com.example.data.model.RemittanceChannel = com.example.data.model.RemittanceChannel.BANK_TRANSFER,
        subcategoryKey: String = com.example.data.model.RemittanceIncentiveEngine.OWN_ACCOUNT_SUBCAT_KEY,
        subcategoryLabel: String = "Own Account",
        transferFeeSourceCurrency: Double = 0.0,
        incentiveActuallyReceived: Boolean = true,
        destinationCountryCode: String? = null,
        customRule: com.example.data.model.RemittanceIncentiveRule? = null,
        manualOverride: com.example.data.model.RemittanceManualOverride? = null,
        note: String = "",
        timestamp: Long = System.currentTimeMillis()
    ) = viewModelScope.launch {
        val previousBalances = db.accountDao().getAllAccountsOnce().associate { it.id to it.balance }
        val fromAcc = uiState.value.accounts.firstOrNull { it.id == fromAccountId } ?: return@launch
        val toAcc = toAccountId?.let { id -> uiState.value.accounts.firstOrNull { it.id == id } }
        val resolvedDestCode = toAcc?.currencyCode ?: destCurrencyCode
        val snapshot = marketSyncState.value.snapshot
        val resolvedRate = when {
            fromAcc.currencyCode.equals(resolvedDestCode, ignoreCase = true) -> 1.0
            conversionRate != null && conversionRate > 0.0 && conversionRate.isFinite() -> conversionRate
            else -> snapshot.convertCurrencyCode(1.0, fromAcc.currencyCode, resolvedDestCode)
        }
        val result = repository.executeRemittanceTransfer(
            fromAccountId = fromAccountId,
            toAccountId = toAccountId,
            principalAmount = principalAmount,
            conversionRate = resolvedRate,
            destCurrencyCode = resolvedDestCode,
            channel = channel,
            subcategoryKey = subcategoryKey,
            subcategoryLabel = subcategoryLabel,
            transferFeeSourceCurrency = transferFeeSourceCurrency,
            incentiveActuallyReceived = incentiveActuallyReceived,
            destinationCountryCode = destinationCountryCode,
            customRule = customRule,
            manualOverride = manualOverride,
            note = note,
            timestamp = timestamp,
            marketSnapshot = snapshot
        ) ?: return@launch
        scheduleCentralFirestoreSync()
        if (result.transferFeeSourceCurrency > 0.0) {
            evaluateImmediateThresholdAlerts(previousBalancesByAccountId = previousBalances)
        } else {
            evaluateWalletAndGoalAlerts(previousBalancesByAccountId = previousBalances)
        }
    }

    fun deleteLoan(loanId: Long) = viewModelScope.launch {
        repository.deleteLoan(loanId)
        scheduleCentralFirestoreSync(
            deletedDocKey = "loans/${FirestorePayloadMapper.loanDocId(loanId)}"
        )
    }

    fun upsertCategoryBudget(
        category: ExpenseCategory,
        limitAmount: Double,
        currencyCode: String = uiState.value.prefs.mainCurrencyCode
    ) = viewModelScope.launch {
        repository.upsertCategoryBudget(category, limitAmount, currencyCode)
        scheduleCentralFirestoreSync()
        evaluateImmediateThresholdAlerts()
    }

    fun upsertManagedCategoryBudget(
        managedCategory: ManagedCategoryItem,
        limitAmount: Double,
        currencyCode: String = uiState.value.prefs.mainCurrencyCode
    ) = viewModelScope.launch {
        repository.upsertManagedCategoryBudget(managedCategory, limitAmount, currencyCode)
        scheduleCentralFirestoreSync()
        evaluateImmediateThresholdAlerts()
    }

    // --- Offline Backup & Restore ---
    private suspend fun reportUserBackupResult(succeeded: Boolean) {
        val now = System.currentTimeMillis()
        if (succeeded) {
            prefsRepo.recordSuccessfulUserBackup(now)
        }
        val latestPrefs = prefsRepo.userPrefs.first()
        val entry = AmarHisabNotificationManager.postUserBackupResultNotification(
            context = getApplication(),
            prefs = latestPrefs,
            succeeded = succeeded,
            nowMillis = now
        )
        if (entry != null) {
            prefsRepo.appendNotificationLogEntry(entry)
        }
    }

    fun exportJsonToUri(uri: Uri, successMessage: String) {
        viewModelScope.launch {
            try {
                val json = withContext(Dispatchers.IO) {
                    BackupManager.exportJson(db, uiState.value.prefs)
                }
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("Cannot open output stream.")
                }
                _backupStatus.value = BackupMessage(successMessage)
                reportUserBackupResult(succeeded = true)
            } catch (e: Exception) {
                Log.e(TAG, "JSON Export failed", e)
                val prefs = uiState.value.prefs
                val lang = NotificationBatch3Strings.resolveLanguage(prefs.language, prefs.hasExplicitLanguage)
                _backupStatus.value = BackupMessage(
                    NotificationBatch3Strings.forLanguage(lang).backupFailureBody,
                    isError = true
                )
                reportUserBackupResult(succeeded = false)
            }
        }
    }

    fun exportCsvToUri(uri: Uri, successMessage: String) {
        viewModelScope.launch {
            try {
                val currentPrefs = uiState.value.prefs
                val csv = withContext(Dispatchers.IO) {
                    BackupManager.exportCsv(db, currentPrefs)
                }
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        // Write UTF-8 BOM so Excel displays Bangla script properly
                        out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("Cannot open output stream.")
                }
                _backupStatus.value = BackupMessage(successMessage)
                reportUserBackupResult(succeeded = true)
            } catch (e: Exception) {
                Log.e(TAG, "CSV Export failed", e)
                val prefs = uiState.value.prefs
                val lang = NotificationBatch3Strings.resolveLanguage(prefs.language, prefs.hasExplicitLanguage)
                _backupStatus.value = BackupMessage(
                    NotificationBatch3Strings.forLanguage(lang).backupFailureBody,
                    isError = true
                )
                reportUserBackupResult(succeeded = false)
            }
        }
    }

    fun restoreJsonFromUri(
        uri: Uri,
        successMessage: String,
        completeWelcome: Boolean = false
    ) {
        viewModelScope.launch {
            try {
                val jsonString = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()
                        ?.use { it.readText() }
                        ?: throw IllegalStateException("Cannot read backup file.")
                }
                val parsedRoot = org.json.JSONObject(jsonString)
                val appField = parsedRoot.optString("app")
                val looksValid = parsedRoot.has("accounts") ||
                    parsedRoot.has("transactions") ||
                    appField.equals("My Reckon", ignoreCase = true) ||
                    appField.equals("Amar Hisab", ignoreCase = true)
                if (!looksValid) {
                    throw IllegalArgumentException(
                        if (uiState.value.prefs.language == AppLanguage.BN) {
                            "এটি সঠিক 'My Reckon' ব্যাকআপ ফাইল নয় (.json ফাইল নির্বাচন করুন)।"
                        } else {
                            "Not a valid My Reckon backup file. Please select a .json backup."
                        }
                    )
                }
                withContext(Dispatchers.IO) {
                    BackupManager.restoreFromJson(jsonString, db, prefsRepo, getApplication())
                }
                if (completeWelcome) {
                    prefsRepo.completeWelcomeAsGuest(null)
                }
                _pendingDashboardLayout.value = null
                _backupStatus.value = BackupMessage(successMessage)
                scheduleCentralFirestoreSync()
            } catch (e: Exception) {
                Log.e(TAG, "JSON Restore failed", e)
                val isBn = uiState.value.prefs.language == AppLanguage.BN
                _backupStatus.value = BackupMessage(
                    e.localizedMessage ?: if (isBn) {
                        "ব্যাকআপ ফাইল রিস্টোর করা যায়নি—সঠিক JSON ফাইল দিন।"
                    } else {
                        "Invalid backup JSON file."
                    },
                    isError = true
                )
            }
        }
    }

    fun prepareShareBackupJson(onReady: (File) -> Unit) {
        viewModelScope.launch {
            try {
                val json = withContext(Dispatchers.IO) {
                    BackupManager.exportJson(db, uiState.value.prefs)
                }
                val file = withContext(Dispatchers.IO) {
                    val dir = File(getApplication<Application>().cacheDir, "backups").apply { mkdirs() }
                    dir.listFiles()?.forEach { old ->
                        if (old.isFile && old.name.endsWith(".json")) old.delete()
                    }
                    val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.US)
                        .format(java.util.Date())
                    val outFile = File(dir, "MyReckon_backup_$stamp.json")
                    outFile.writeText(json, Charsets.UTF_8)
                    outFile
                }
                reportUserBackupResult(succeeded = true)
                onReady(file)
            } catch (e: Exception) {
                Log.e(TAG, "Share backup preparation failed", e)
                val prefs = uiState.value.prefs
                val lang = NotificationBatch3Strings.resolveLanguage(prefs.language, prefs.hasExplicitLanguage)
                _backupStatus.value = BackupMessage(
                    NotificationBatch3Strings.forLanguage(lang).backupFailureBody,
                    isError = true
                )
                reportUserBackupResult(succeeded = false)
            }
        }
    }

    fun exportSampleTemplateToUri(uri: Uri, successMessage: String) {
        viewModelScope.launch {
            try {
                val templateCsv = BackupManager.generateSampleTemplateCsv()
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                        out.write(templateCsv.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("Cannot open output stream.")
                }
                _backupStatus.value = BackupMessage(successMessage)
            } catch (e: Exception) {
                Log.e(TAG, "Template export failed", e)
                _backupStatus.value = BackupMessage(
                    e.localizedMessage ?: "Template download failed.",
                    isError = true
                )
            }
        }
    }

    fun deleteAllFinancialData(successMessage: String) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    BackupManager.clearAllFinancialData(db)
                }
                _pendingAccountOrder.value = null
                prefsRepo.setAccountOrder(emptyList())
                scheduleCentralFirestoreSync(deletedDocKey = FirestoreReconcileMerger.PENDING_CLEAR_ALL_KEY)
                _backupStatus.value = BackupMessage(successMessage)
            } catch (e: Exception) {
                Log.e(TAG, "Clear all financial data failed", e)
                _backupStatus.value = BackupMessage(
                    e.localizedMessage ?: "Failed to clear data.",
                    isError = true
                )
            }
        }
    }

    fun clearBackupStatus() {
        _backupStatus.value = null
    }

    // --- AI Scanning (Firebase AI Logic with automatic on-device ML Kit OCR fallback when offline) ---
    fun analyzeReceiptUri(uri: Uri) {
        val snapshot = uiState.value
        val lang = snapshot.prefs.language
        val defaultCurrency = snapshot.prefs.secondaryCurrencyCode.ifBlank {
            snapshot.prefs.mainCurrencyCode
        }
        viewModelScope.launch {
            _receiptState.value = ReceiptScanUiState.Loading
            val bitmap = try {
                withContext(Dispatchers.IO) { loadBitmapFromUri(uri) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Unable to decode receipt bitmap", e)
                val sanitized = InsightsSummaryHelper.sanitizeReceiptScanError(
                    rawMessage = e.localizedMessage,
                    throwable = e,
                    language = lang
                )
                _receiptState.value = ReceiptScanUiState.Error(
                    message = sanitized.message,
                    guidance = sanitized.guidance,
                    category = sanitized.category
                )
                return@launch
            }

            val mergedCategories = com.example.data.model.BuiltInCategoriesCatalog.orderedMergedAll(
                overrides = snapshot.prefs.managedCategoryOverrides,
                deletedIds = snapshot.prefs.deletedCategoryIds,
                expenseOrder = snapshot.prefs.categoryOrderExpense,
                incomeOrder = snapshot.prefs.categoryOrderIncome,
                transferOrder = snapshot.prefs.categoryOrderTransfer,
                sortMode = snapshot.prefs.categorySortMode
            )

            val customCategoryHints = mergedCategories
                .filter { !it.isBuiltIn && it.isActive }
                .map { it.label(lang) }
                .filter { it.isNotBlank() }

            val allCategoriesSummary = mergedCategories
                .filter { it.isActive }
                .map { cat ->
                    val subs = cat.subcategories.takeIf { it.isNotEmpty() }
                        ?.joinToString("/") { it.label(lang) }
                        ?.let { " ($it)" }
                        .orEmpty()
                    "${cat.label(lang)} [${cat.type.name}]$subs"
                }

            val availableAccountsSummary = snapshot.accounts.map { acc ->
                val last4 = acc.accountNumberLast4.takeIf { it.isNotBlank() }?.let { ", ••••$it" }.orEmpty()
                val provider = acc.bankOrProvider.ifBlank { acc.type.name }
                "${acc.name} ($provider, ${acc.currencyCode}$last4)"
            }

            // 1. Run cloud AI Scanning via Firebase AI Logic (never falsely blocked by connectivity validation checks)
            var cloudError: Exception? = null
            val aiResult = try {
                aiService.analyzeReceiptImage(
                    bitmap = bitmap,
                    language = lang,
                    customCategoryHints = customCategoryHints,
                    availableAccountsSummary = availableAccountsSummary,
                    allCategoriesSummary = allCategoriesSummary,
                    defaultCurrencyCode = defaultCurrency
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                cloudError = e
                Log.e(TAG, "Cloud AI Scanning failed; falling back to bundled on-device OCR", e)
                null
            }

            if (aiResult != null && aiResult.amountBdt > 0.0) {
                val aiMissingReceiver = aiResult.destinationAccountHint.isBlank() &&
                    aiResult.recipientNameOrNumber.isBlank()
                val aiMissingDate = !com.example.data.ai.ReceiptVoucherMatcher.hasExplicitPrintedDate(aiResult.dateLabel) ||
                    (aiResult.timestampMillis == null &&
                        com.example.data.ai.ReceiptVoucherMatcher.parseReceiptTimestamp(aiResult.dateLabel) == null)
                val localSupplement = if (aiMissingReceiver || aiMissingDate) {
                    try {
                        LocalReceiptTextParser.scanBitmapLocally(
                            bitmap = bitmap,
                            defaultCurrencyCode = defaultCurrency,
                            managedCategories = mergedCategories,
                            language = lang
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Optional local OCR supplement failed", e)
                        null
                    }
                } else {
                    null
                }
                val mergedAiResult = com.example.data.ai.ReceiptVoucherMatcher.mergeReceiptScanResults(
                    aiResult = aiResult,
                    localResult = localSupplement
                )

                val combinedContext = listOf(
                    mergedAiResult.managedCategoryLabel,
                    mergedAiResult.suggestedSubcategory,
                    mergedAiResult.merchantName,
                    mergedAiResult.destinationAccountHint,
                    mergedAiResult.recipientNameOrNumber,
                    mergedAiResult.narrationPurpose,
                    mergedAiResult.purchasedItemsSummary,
                    mergedAiResult.itemsSummary,
                    mergedAiResult.detectedDirectionKeyword,
                    mergedAiResult.paymentChannelLabel,
                    mergedAiResult.providerHint,
                    mergedAiResult.transferFlow.label(lang)
                ).filter { it.isNotBlank() }.joinToString(" ")

                // Match AI's direct category label suggestion first (respects custom & built-in names)
                val directLabelMatch = mergedAiResult.managedCategoryLabel.takeIf { it.isNotBlank() }?.let { suggested ->
                    val normSug = suggested.trim().lowercase()
                    mergedCategories.firstOrNull { cat ->
                        cat.isActive && cat.type == mergedAiResult.transactionType && (
                            cat.label(lang).trim().lowercase() == normSug ||
                                cat.en.trim().lowercase() == normSug ||
                                cat.bn.trim().lowercase() == normSug
                            )
                    }
                }

                val unified = com.example.data.ai.UnifiedCategoryDetector.detectCategory(
                    text = combinedContext,
                    type = mergedAiResult.transactionType,
                    managedCategories = mergedCategories,
                    language = lang
                )
                val resolvedManaged = when {
                    unified.isExactCustomMatch -> unified.managedCategory
                    directLabelMatch != null -> directLabelMatch
                    unified.managedCategory.id != "exp_other" && unified.managedCategory.id != "inc_other" ->
                        unified.managedCategory
                    else -> com.example.data.model.BuiltInCategoriesCatalog.resolveForLegacy(
                        type = mergedAiResult.transactionType,
                        legacyCategory = mergedAiResult.category,
                        mergedItems = mergedCategories
                    ) ?: unified.managedCategory
                }
                val resolvedSubcategory = com.example.data.ai.ReceiptVoucherMatcher.matchSubcategory(
                    category = resolvedManaged,
                    suggestedSubcategory = mergedAiResult.suggestedSubcategory,
                    contextText = combinedContext,
                    transferFlow = mergedAiResult.transferFlow,
                    language = lang
                )
                val enriched = mergedAiResult.copy(
                    category = resolvedManaged.legacyCategory ?: mergedAiResult.category,
                    managedCategoryId = resolvedManaged.id,
                    managedCategoryLabel = resolvedManaged.label(lang),
                    suggestedSubcategory = resolvedSubcategory
                )
                _receiptState.value = ReceiptScanUiState.Success(enriched)
                return@launch
            }

            // 2. Seamless on-device ML Kit OCR fallback focusing on Total Amount, Currency & Flow
            val localResult = try {
                LocalReceiptTextParser.scanBitmapLocally(
                    bitmap = bitmap,
                    defaultCurrencyCode = defaultCurrency,
                    managedCategories = mergedCategories,
                    language = lang
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "On-device receipt OCR fallback failed", e)
                null
            }

            if (localResult != null && localResult.amountBdt > 0.0) {
                _receiptState.value = ReceiptScanUiState.Success(localResult)
                return@launch
            }

            // 3. Report real cloud/network error transparently when one prevented scanning,
            //    or show calm manual-entry fallback if OCR genuinely found no readable total.
            if (cloudError != null) {
                val sanitized = InsightsSummaryHelper.sanitizeReceiptScanError(
                    rawMessage = cloudError.localizedMessage,
                    throwable = cloudError,
                    language = lang
                )
                _receiptState.value = ReceiptScanUiState.Error(
                    message = sanitized.message,
                    guidance = sanitized.guidance,
                    category = sanitized.category
                )
                return@launch
            }

            val isBn = lang == AppLanguage.BN
            _receiptState.value = ReceiptScanUiState.Error(
                message = if (isBn) {
                    "ছবিটি থেকে মোট টাকা স্পষ্টভাবে শনাক্ত করা যায়নি।"
                } else {
                    "Could not clearly detect the total amount on this image."
                },
                guidance = if (isBn) {
                    "ছবিটি দেখে নিচে ম্যানুয়ালি টাকা ও মুদ্রা লিখে সেভ করুন, অথবা স্পষ্ট ছবি দিয়ে আবার এআই স্ক্যানিং করুন।"
                } else {
                    "Tap below to enter the amount and currency manually while viewing the image, or retry AI Scanning with a clearer photo."
                },
                category = ReceiptScanErrorCategory.GENERAL
            )
        }
    }

    fun resetReceiptScan() {
        _receiptState.value = ReceiptScanUiState.Idle
        com.example.data.ai.TempReceiptImageCleaner.cleanupAllTempReceipts(getApplication())
    }

    // --- Gemini Search Grounding (gemini-3.8-flash + googleSearch) ---
    fun searchMarketInfo(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        val lang = uiState.value.prefs.language
        viewModelScope.launch {
            _searchAiState.value = SearchAiUiState.Loading
            try {
                val result = aiService.askFinancialSearch(trimmed, lang)
                _searchAiState.value = SearchAiUiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Search grounding timed out", e)
                val sanitized = InsightsSummaryHelper.sanitizeAiError(
                    rawMessage = "timeout",
                    throwable = e,
                    language = lang,
                    isVoice = false
                )
                _searchAiState.value = SearchAiUiState.Error(
                    message = sanitized.message,
                    category = sanitized.category,
                    failedQuery = trimmed
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Search grounding failed", e)
                val sanitized = InsightsSummaryHelper.sanitizeAiError(
                    rawMessage = e.localizedMessage,
                    throwable = e,
                    language = lang,
                    isVoice = false
                )
                _searchAiState.value = SearchAiUiState.Error(
                    message = sanitized.message,
                    category = sanitized.category,
                    failedQuery = trimmed
                )
            }
        }
    }

    // --- AI Voice / Text Entry Parser (Gemini AI with automatic local Bangla/English fallback) ---
    fun parseVoiceEntry(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        val snapshot = uiState.value
        val lang = snapshot.prefs.language
        val accounts = snapshot.accounts
        val defaultCurrency = snapshot.prefs.secondaryCurrencyCode.ifBlank {
            snapshot.prefs.mainCurrencyCode
        }
        val accountLabels = accounts.map { acc ->
            "${acc.name} (${acc.bankOrProvider.ifBlank { acc.type.name }}, ${acc.currencyCode})"
        }

        viewModelScope.launch {
            _voiceState.value = VoiceParseUiState.Loading

            val mergedCategories = com.example.data.model.BuiltInCategoriesCatalog.orderedMergedAll(
                overrides = snapshot.prefs.managedCategoryOverrides,
                deletedIds = snapshot.prefs.deletedCategoryIds,
                expenseOrder = snapshot.prefs.categoryOrderExpense,
                incomeOrder = snapshot.prefs.categoryOrderIncome,
                transferOrder = snapshot.prefs.categoryOrderTransfer,
                sortMode = snapshot.prefs.categorySortMode
            )

            // 1. Try cloud Gemini AI first when online
            val aiParsed = if (connectivityMonitor.refreshNow()) {
                try {
                    aiService.parseVoiceOrTextEntry(
                        utterance = trimmed,
                        language = lang,
                        availableAccountNames = accountLabels,
                        defaultCurrencyCode = defaultCurrency
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Cloud voice AI unavailable; switching seamlessly to local parser", e)
                    null
                }
            } else {
                null
            }

            if (aiParsed != null && aiParsed.amountBdt > 0.0) {
                val unified = com.example.data.ai.UnifiedCategoryDetector.detectCategory(
                    text = "$trimmed ${aiParsed.title}",
                    type = aiParsed.type,
                    managedCategories = mergedCategories,
                    language = lang
                )
                val resolvedManaged = if (unified.isExactCustomMatch ||
                    (unified.managedCategory.id != "exp_other" && unified.managedCategory.id != "inc_other")
                ) {
                    unified.managedCategory
                } else {
                    com.example.data.model.BuiltInCategoriesCatalog.resolveForLegacy(
                        type = aiParsed.type,
                        legacyCategory = aiParsed.category,
                        mergedItems = mergedCategories
                    ) ?: unified.managedCategory
                }
                val enriched = aiParsed.copy(
                    category = resolvedManaged.legacyCategory ?: aiParsed.category,
                    managedCategoryId = resolvedManaged.id,
                    managedCategoryLabel = resolvedManaged.label(lang)
                )
                _voiceState.value = VoiceParseUiState.Success(enriched)
                return@launch
            }

            // 2. Seamless local Bangla/English/Banglish parser fallback (supports transfers, bKash, multi-currency)
            val localParsed = LocalVoiceTransactionParser.parse(
                utterance = trimmed,
                accounts = accounts,
                language = lang,
                defaultCurrencyCode = defaultCurrency,
                managedCategories = mergedCategories
            )
            if (localParsed.amountBdt > 0.0) {
                _voiceState.value = VoiceParseUiState.Success(localParsed)
                return@launch
            }

            // 3. Friendly prompt if no amount was spoken/typed
            val isBn = lang == AppLanguage.BN
            _voiceState.value = VoiceParseUiState.Error(
                if (isBn) {
                    "টাকার পরিমাণ স্পষ্টভাবে বলুন বা লিখুন — যেমন: \"বিকাশ থেকে বাজার খরচ ১৫০০ টাকা\" বা \"Trust থেকে Dutch-Bangla তে ৫০০০ টাকা পাঠিয়েছি\""
                } else {
                    "Please include an amount — e.g. \"bKash groceries 1500 BDT\" or \"Transfer 5000 from Trust to Dutch-Bangla\"."
                }
            )
        }
    }

    fun resetVoiceParse() {
        _voiceState.value = VoiceParseUiState.Idle
    }

    // --- Full Detailed Voice Financial Summary (Chunked Native TTS + Built-In Audio Fallback) ---
    fun playFinancialBriefingTts() {
        val snapshot = uiState.value
        val lang = snapshot.prefs.language
        val currencyCode = snapshot.prefs.mainCurrencyCode
        val fullSummaryScript = InsightsSummaryHelper.buildPeriodSummary(snapshot)

        val engineLabelFor: (SpeechEngineSource) -> String = { source ->
            when (source) {
                SpeechEngineSource.NATIVE_TTS -> if (lang == AppLanguage.BN) "ডিভাইস ভয়েস" else "Device Voice"
                SpeechEngineSource.BUILT_IN_AUDIO -> if (lang == AppLanguage.BN) "বিল্ট-ইন অডিও" else "Built-in Audio"
            }
        }

        voiceSummaryEngine.play(
            displayScript = fullSummaryScript,
            language = lang,
            currencyCode = currencyCode,
            listener = object : VoiceSummaryPlaybackListener {
                override fun onPreparing(script: String) {
                    _ttsState.value = TtsUiState.Generating
                }

                override fun onPlaying(
                    script: String,
                    progress: Float,
                    currentChunkIndex: Int,
                    totalChunks: Int,
                    engineSource: SpeechEngineSource,
                    voiceLabel: String
                ) {
                    _ttsState.value = TtsUiState.Playing(
                        script = script,
                        progress = progress,
                        currentChunkIndex = currentChunkIndex,
                        totalChunks = totalChunks,
                        engineLabel = engineLabelFor(engineSource),
                        voiceLocaleLabel = voiceLabel
                    )
                }

                override fun onPaused(
                    script: String,
                    progress: Float,
                    currentChunkIndex: Int,
                    totalChunks: Int,
                    engineSource: SpeechEngineSource,
                    voiceLabel: String
                ) {
                    _ttsState.value = TtsUiState.Paused(
                        script = script,
                        progress = progress,
                        currentChunkIndex = currentChunkIndex,
                        totalChunks = totalChunks,
                        engineLabel = engineLabelFor(engineSource),
                        voiceLocaleLabel = voiceLabel
                    )
                }

                override fun onCompleted(
                    script: String,
                    totalChunks: Int,
                    engineSource: SpeechEngineSource,
                    voiceLabel: String
                ) {
                    _ttsState.value = TtsUiState.Completed(
                        script = script,
                        totalChunks = totalChunks,
                        engineLabel = engineLabelFor(engineSource),
                        voiceLocaleLabel = voiceLabel
                    )
                }

                override fun onStopped() {
                    _ttsState.value = TtsUiState.Idle
                }

                override fun onUnavailable(script: String, reason: String) {
                    Log.w(TAG, "Voice summary playback fallback notice: $reason")
                    val sanitized = InsightsSummaryHelper.sanitizeAiError(
                        rawMessage = reason,
                        language = lang,
                        isVoice = true
                    )
                    _ttsState.value = TtsUiState.Error(
                        message = sanitized.message,
                        category = sanitized.category,
                        script = script
                    )
                }
            }
        )
    }

    fun pauseTtsPlayback() {
        if (_ttsState.value is TtsUiState.Playing) {
            voiceSummaryEngine.pause()
        }
    }

    fun resumeTtsPlayback() {
        if (_ttsState.value is TtsUiState.Paused) {
            voiceSummaryEngine.resume()
        }
    }

    fun stopTtsPlayback() {
        voiceSummaryEngine.stop()
        _ttsState.value = TtsUiState.Idle
    }

    // ─── Customer Support (কাস্টমার সাপোর্ট) ───────────────────────────────────────────

    private fun nextSupportMsgId(): String {
        supportMessageCounter += 1L
        return "sup_${supportMessageCounter}_${System.nanoTime()}"
    }

    fun ensureCustomerSupportInitialized() {
        val current = _supportState.value
        if (current.messages.isNotEmpty()) return
        val now = systemClockMonitor.timeContext.value.epochMillis
        _supportState.value = current.copy(
            messages = listOf(
                SupportChatMessage(
                    id = nextSupportMsgId(),
                    sender = SupportSender.ASSISTANT,
                    text = SUPPORT_INITIAL_GREETING_BN,
                    timestampMillis = now
                )
            )
        )
    }

    fun resetCustomerSupportChat() {
        val now = systemClockMonitor.timeContext.value.epochMillis
        _supportState.value = SupportUiState(
            messages = listOf(
                SupportChatMessage(
                    id = nextSupportMsgId(),
                    sender = SupportSender.ASSISTANT,
                    text = SUPPORT_INITIAL_GREETING_BN,
                    timestampMillis = now
                )
            ),
            selectedCategoryId = null,
            isTyping = false,
            isOnline = connectivityMonitor.isOnline.value,
            hasAttemptedTroubleshooting = false
        )
    }

    fun selectSupportCategory(categoryId: SupportCategoryId?) {
        ensureCustomerSupportInitialized()
        _supportState.value = _supportState.value.copy(selectedCategoryId = categoryId)
    }

    fun selectSupportQuickOption(option: SupportQuickOption) {
        ensureCustomerSupportInitialized()
        val now = System.currentTimeMillis()
        val prev = _supportState.value
        val userMsg = SupportChatMessage(
            id = nextSupportMsgId(),
            sender = SupportSender.USER,
            text = option.labelBn,
            timestampMillis = now
        )

        val escalateNow = option.isLiveCareTrigger && prev.hasAttemptedTroubleshooting
        val assistantMsg = if (escalateNow) {
            SupportChatMessage(
                id = nextSupportMsgId(),
                sender = SupportSender.ASSISTANT,
                text = CustomerSupportEngine.buildWhatsAppEscalationMessage(isCritical = false),
                timestampMillis = now + 1L,
                showWhatsAppCard = true
            )
        } else {
            SupportChatMessage(
                id = nextSupportMsgId(),
                sender = SupportSender.ASSISTANT,
                text = option.guideBn,
                timestampMillis = now + 1L,
                showWhatsAppCard = false,
                offerNotResolvedAction = true
            )
        }

        _supportState.value = prev.copy(
            messages = prev.messages + userMsg + assistantMsg,
            selectedCategoryId = null,
            hasAttemptedTroubleshooting = true
        )
    }

    fun requestLiveCareAfterTroubleshooting() {
        ensureCustomerSupportInitialized()
        val prev = _supportState.value
        val now = System.currentTimeMillis()
        val userMsg = SupportChatMessage(
            id = nextSupportMsgId(),
            sender = SupportSender.USER,
            text = "সমাধান হয়নি — লাইভ সাপোর্ট চাই",
            timestampMillis = now
        )
        val escalationMsg = SupportChatMessage(
            id = nextSupportMsgId(),
            sender = SupportSender.ASSISTANT,
            text = CustomerSupportEngine.buildWhatsAppEscalationMessage(isCritical = false),
            timestampMillis = now + 1L,
            showWhatsAppCard = true
        )
        _supportState.value = prev.copy(
            messages = prev.messages + userMsg + escalationMsg,
            selectedCategoryId = null,
            hasAttemptedTroubleshooting = true
        )
    }

    fun sendCustomerSupportMessage(rawMessage: String) {
        val trimmed = rawMessage.trim()
        if (trimmed.isEmpty()) return
        ensureCustomerSupportInitialized()

        val prev = _supportState.value
        val now = System.currentTimeMillis()
        val userMsg = SupportChatMessage(
            id = nextSupportMsgId(),
            sender = SupportSender.USER,
            text = trimmed,
            timestampMillis = now
        )

        // 1. Non-blocking polite greeting response (never leaks WhatsApp)
        if (CustomerSupportEngine.isPureGreeting(trimmed)) {
            val reply = SupportChatMessage(
                id = nextSupportMsgId(),
                sender = SupportSender.ASSISTANT,
                text = SUPPORT_GREETING_REPLY_BN,
                timestampMillis = now + 1L,
                showWhatsAppCard = false
            )
            _supportState.value = prev.copy(
                messages = prev.messages + userMsg + reply,
                selectedCategoryId = null
            )
            return
        }

        // 2. Explicit live-care request AFTER prior troubleshooting
        val isCritical = CustomerSupportEngine.isCriticalIssue(trimmed)
        if (prev.hasAttemptedTroubleshooting && CustomerSupportEngine.isExplicitHumanRequest(trimmed)) {
            val reply = SupportChatMessage(
                id = nextSupportMsgId(),
                sender = SupportSender.ASSISTANT,
                text = CustomerSupportEngine.buildWhatsAppEscalationMessage(isCritical = isCritical),
                timestampMillis = now + 1L,
                showWhatsAppCard = true
            )
            _supportState.value = prev.copy(
                messages = prev.messages + userMsg + reply,
                selectedCategoryId = null
            )
            return
        }

        val onlineNow = connectivityMonitor.refreshNow()
        val updatedMessages = prev.messages + userMsg

        // 3. Offline handling: built-in guide match or polite Bangla offline notice
        if (!onlineNow) {
            val matchedGuide = CustomerSupportEngine.matchLocalGuide(trimmed)
            val escalate = CustomerSupportEngine.shouldEscalateToWhatsApp(
                userMessage = trimmed,
                hasAttemptedTroubleshooting = prev.hasAttemptedTroubleshooting
            )
            val assistantMsg = when {
                matchedGuide != null -> SupportChatMessage(
                    id = nextSupportMsgId(),
                    sender = SupportSender.ASSISTANT,
                    text = matchedGuide.guideBn + SUPPORT_OFFLINE_GUIDE_FOOTER_BN,
                    timestampMillis = now + 1L,
                    showWhatsAppCard = escalate,
                    offerNotResolvedAction = !escalate
                )

                escalate -> SupportChatMessage(
                    id = nextSupportMsgId(),
                    sender = SupportSender.ASSISTANT,
                    text = CustomerSupportEngine.buildWhatsAppEscalationMessage(isCritical = isCritical),
                    timestampMillis = now + 1L,
                    showWhatsAppCard = true
                )

                else -> SupportChatMessage(
                    id = nextSupportMsgId(),
                    sender = SupportSender.ASSISTANT,
                    text = SUPPORT_OFFLINE_AI_NOTICE_BN,
                    timestampMillis = now + 1L,
                    showWhatsAppCard = false,
                    isOfflineNotice = true
                )
            }
            _supportState.value = prev.copy(
                messages = updatedMessages + assistantMsg,
                selectedCategoryId = null,
                isTyping = false,
                hasAttemptedTroubleshooting = prev.hasAttemptedTroubleshooting || matchedGuide != null || escalate
            )
            return
        }

        // 4. Online custom query via Firebase AI Logic (gemini-3.8-flash)
        _supportState.value = prev.copy(
            messages = updatedMessages,
            selectedCategoryId = null,
            isTyping = true
        )

        viewModelScope.launch {
            try {
                val aiReply = aiService.askCustomerSupport(
                    userMessage = trimmed,
                    recentHistory = updatedMessages,
                    hasAttemptedTroubleshooting = prev.hasAttemptedTroubleshooting
                )
                val escalate = CustomerSupportEngine.shouldEscalateToWhatsApp(
                    userMessage = trimmed,
                    hasAttemptedTroubleshooting = prev.hasAttemptedTroubleshooting,
                    aiSuggestedEscalation = aiReply.needsHumanEscalation
                )
                val assistantMsg = SupportChatMessage(
                    id = nextSupportMsgId(),
                    sender = SupportSender.ASSISTANT,
                    text = aiReply.replyText,
                    timestampMillis = System.currentTimeMillis(),
                    showWhatsAppCard = escalate,
                    offerNotResolvedAction = !escalate,
                    followUpChips = aiReply.suggestedFollowUps
                )
                val latest = _supportState.value
                _supportState.value = latest.copy(
                    messages = latest.messages + assistantMsg,
                    isTyping = false,
                    hasAttemptedTroubleshooting = true
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Customer support AI fallback engaged", e)
                val matchedGuide = CustomerSupportEngine.matchLocalGuide(trimmed)
                val escalate = CustomerSupportEngine.shouldEscalateToWhatsApp(
                    userMessage = trimmed,
                    hasAttemptedTroubleshooting = prev.hasAttemptedTroubleshooting
                )
                val fallbackText = when {
                    matchedGuide != null -> matchedGuide.guideBn
                    escalate -> CustomerSupportEngine.buildWhatsAppEscalationMessage(isCritical = isCritical)
                    e is TimeoutCancellationException ->
                        "এই মুহূর্তে লাইভ এআই সাড়া দিতে একটু সময় নিচ্ছে। আপনি নিচের ক্যাটাগরি গাইড থেকে তাৎক্ষণিক উত্তর দেখতে পারেন অথবা আবার চেষ্টা করুন।"
                    else ->
                        "এই মুহূর্তে লাইভ এআই সংযোগে সাময়িক সমস্যা হয়েছে। নিচের ক্যাটাগরি গাইডগুলো অফলাইনেও কাজ করে—অথবা কিছুক্ষণ পর আবার চেষ্টা করুন।"
                }
                val assistantMsg = SupportChatMessage(
                    id = nextSupportMsgId(),
                    sender = SupportSender.ASSISTANT,
                    text = fallbackText,
                    timestampMillis = System.currentTimeMillis(),
                    showWhatsAppCard = escalate,
                    offerNotResolvedAction = !escalate && matchedGuide != null
                )
                val latest = _supportState.value
                _supportState.value = latest.copy(
                    messages = latest.messages + assistantMsg,
                    isTyping = false,
                    hasAttemptedTroubleshooting = latest.hasAttemptedTroubleshooting || matchedGuide != null || escalate
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceSummaryEngine.shutdown()
        ttsPlayer.stop()
        connectivityMonitor.stop()
        systemClockMonitor.stop()
    }

    /**
     * Decodes a crisp software ARGB_8888 bitmap (never HARDWARE) with no cropping,
     * compositing transparent PNG receipts onto a white background so both Gemini Vision
     * and on-device ML Kit OCR read every digit and line clearly.
     */
    private fun loadBitmapFromUri(uri: Uri): Bitmap {
        val resolver = getApplication<Application>().contentResolver
        val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(resolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
                val maxSide = maxOf(info.size.width, info.size.height)
                if (maxSide > 2400) {
                    val scale = 2400f / maxSide.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            val streamBitmap = resolver.openInputStream(uri)?.use { stream ->
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeStream(stream, null, opts)
            }
            streamBitmap ?: run {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(resolver, uri)
            }
        }

        // Guarantee software ARGB_8888 config (never HARDWARE) and opaque white backdrop for alpha PNGs
        val softwareBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            decoded.config == Bitmap.Config.HARDWARE
        ) {
            decoded.copy(Bitmap.Config.ARGB_8888, false)
        } else if (decoded.config != Bitmap.Config.ARGB_8888) {
            decoded.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            decoded
        }

        return if (softwareBitmap.hasAlpha()) {
            val flattened = Bitmap.createBitmap(
                softwareBitmap.width,
                softwareBitmap.height,
                Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(flattened)
            canvas.drawColor(AndroidColor.WHITE)
            canvas.drawBitmap(softwareBitmap, 0f, 0f, null)
            flattened
        } else {
            softwareBitmap
        }
    }

    private data class DbSnapshot(
        val accounts: List<AccountEntity>,
        val transactions: List<TransactionEntity>,
        val goals: List<SavingsGoalEntity>,
        val loans: List<LoanEntity>,
        val categoryBudgets: List<CategoryBudgetEntity>
    )

    private data class ScreenNavState(
        val tab: AppTab,
        val showAccounts: Boolean,
        val showSettings: Boolean,
        val showLiveMarket: Boolean
    )

    private data class NavFilterState(
        val tab: AppTab,
        val showAccounts: Boolean,
        val showSettings: Boolean,
        val showLiveMarket: Boolean,
        val filter: InsightTimeFilter,
        val monthOffset: Int
    )

    private fun buildMainUiState(
        prefs: UserPrefs,
        dbData: DbSnapshot,
        nav: NavFilterState,
        timeContext: DeviceTimeContext,
        marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference(),
        dismissedAlertSignatures: Set<String> = emptySet(),
        backgroundTaskAlerts: Map<String, BackgroundTaskAlertRecord> = emptyMap()
    ): MainUiState {
        val clampedAccounts = dbData.accounts.map { acc ->
            val clamped = com.example.data.model.AccountBalanceGuard.clampNonNegative(acc.balance)
            if (clamped == acc.balance) acc else acc.copy(balance = clamped)
        }
        val accounts = if (prefs.accountOrder.isEmpty()) {
            clampedAccounts
        } else {
            val orderIndex = prefs.accountOrder.withIndex().associate { (idx, id) -> id to idx }
            clampedAccounts.sortedBy { orderIndex[it.id] ?: Int.MAX_VALUE }
        }
        val transactions = dbData.transactions
        val activeTz = timeContext.timeZone
        val mainCurCode = prefs.mainCurrencyCode

        fun toMainCurrency(amount: Double, currencyCode: String): Double =
            marketSnapshot.convertCurrencyCode(amount, currencyCode, mainCurCode)

        val liquidBalancesByCurrency: Map<String, Double> = accounts
            .filter { it.type.isLiquid }
            .groupBy { AppCurrency.fromCode(it.currencyCode).code }
            .mapValues { (_, list) -> list.sumOf { it.balance.coerceAtLeast(0.0) } }

        val totalLiquid = accounts
            .filter { it.type.isLiquid }
            .sumOf { toMainCurrency(it.balance.coerceAtLeast(0.0), it.currencyCode) }

        val investedBalancesByCurrency = com.example.data.model.InvestmentMetricsCalculator
            .investedBalancesByCurrency(accounts)
        val totalInvestedCapital = com.example.data.model.InvestmentMetricsCalculator
            .totalInvestedCapitalInMain(accounts, mainCurCode, marketSnapshot)
        val investmentProfitByAccountId = com.example.data.model.InvestmentMetricsCalculator
            .earnedProfitByAccountId(accounts, transactions, marketSnapshot)
        val totalInvestmentProfit = com.example.data.model.InvestmentMetricsCalculator
            .totalInvestmentProfitInMain(transactions, mainCurCode, marketSnapshot)

        val assets = totalLiquid + totalInvestedCapital
        val liabilities = accounts
            .filter { it.type == AccountType.CREDIT_CARD }
            .sumOf { toMainCurrency(it.balance.coerceAtLeast(0.0), it.currencyCode) }

        val cal = Calendar.getInstance(activeTz).apply { timeInMillis = timeContext.epochMillis }
        val currentMonth = cal.get(Calendar.MONTH)
        val currentYear = cal.get(Calendar.YEAR)
        val currentDay = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)

        val monthTx = transactions.filter { tx ->
            val txCal = Calendar.getInstance(activeTz).apply { timeInMillis = tx.timestamp }
            txCal.get(Calendar.MONTH) == currentMonth && txCal.get(Calendar.YEAR) == currentYear
        }
        val monthOrdinaryExpenses = monthTx.filter {
            com.example.data.model.LoanCategoryCodec.countsAsOrdinaryExpense(it, prefs, dbData.loans)
        }
        val monthOrdinaryIncomes = monthTx.filter {
            com.example.data.model.LoanCategoryCodec.countsAsOrdinaryIncome(it, prefs, dbData.loans)
        }
        val spentThisMonth = monthOrdinaryExpenses
            .sumOf { toMainCurrency(it.amount, it.currencyCode) }
        val incomeThisMonth = monthOrdinaryIncomes
            .sumOf { toMainCurrency(it.amount, it.currencyCode) }
        val dailyAverage = if (spentThisMonth > 0) spentThisMonth / currentDay else 0.0

        val todayStartCal = Calendar.getInstance(activeTz).apply {
            timeInMillis = timeContext.epochMillis
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val todayStart = todayStartCal.timeInMillis
        val tomorrowStart = (todayStartCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis

        val allOrdinaryExpenses = transactions.filter {
            com.example.data.model.LoanCategoryCodec.countsAsOrdinaryExpense(it, prefs, dbData.loans)
        }
        val todaySpend = allOrdinaryExpenses
            .filter { it.timestamp in todayStart until tomorrowStart }
            .sumOf { toMainCurrency(it.amount, it.currencyCode) }

        var streak = 0
        if (transactions.isNotEmpty()) {
            val dayCap = maxOf(dailyAverage * 1.15, prefs.monthlyBudget / 30.0)
            for (offset in 0..29) {
                val dayStartCal = Calendar.getInstance(activeTz).apply {
                    timeInMillis = timeContext.epochMillis
                    add(Calendar.DAY_OF_MONTH, -offset)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                val dayStart = dayStartCal.timeInMillis
                val nextDayStart = (dayStartCal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_MONTH, 1)
                }.timeInMillis
                val daySpent = allOrdinaryExpenses
                    .filter { it.timestamp in dayStart until nextDayStart }
                    .sumOf { toMainCurrency(it.amount, it.currencyCode) }
                if (daySpent <= dayCap) streak++ else break
            }
        }

        val catSpentMap = monthOrdinaryExpenses
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { toMainCurrency(it.amount, it.currencyCode) } }

        val topCategories = com.example.data.model.LoanCategoryCodec.aggregateCategorySpend(
            transactions = monthOrdinaryExpenses,
            prefs = prefs,
            loans = dbData.loans,
            totalBase = spentThisMonth,
            amountSelector = { toMainCurrency(it.amount, it.currencyCode) }
        ).take(3)

        val activeCurrencyCodes = MultiCurrencyBudgetStreakCalculator.resolvePlanActiveCurrencyCodes(
            prefs = prefs,
            accounts = accounts,
            transactions = transactions,
            loans = dbData.loans,
            goals = dbData.goals,
            timeContext = timeContext
        )
        val homeActiveCurrencies = MultiCurrencyBudgetStreakCalculator.resolveActiveCurrencyCodes(
            prefs = prefs,
            accounts = accounts,
            transactions = transactions,
            timeContext = timeContext
        )
        val currencyBudgetSummaries = MultiCurrencyBudgetStreakCalculator.computeBudgetSummaries(
            activeCurrencyCodes = homeActiveCurrencies,
            prefs = prefs,
            monthTransactions = monthTx,
            loans = dbData.loans
        )
        val currencyStreakSummaries = MultiCurrencyBudgetStreakCalculator.computeStreakSummaries(
            activeCurrencyCodes = homeActiveCurrencies,
            prefs = prefs,
            allTransactions = transactions,
            monthTransactions = monthTx,
            timeContext = timeContext,
            loans = dbData.loans
        )
        val currencyNetWorthSummaries = MultiCurrencyBudgetStreakCalculator.computeNetWorthSummaries(
            activeCurrencyCodes = activeCurrencyCodes,
            accounts = accounts,
            loans = dbData.loans
        )
        val categorySpentByCurrency = MultiCurrencyBudgetStreakCalculator.computeCategorySpentByCurrency(
            monthTransactions = monthTx,
            prefs = prefs,
            loans = dbData.loans
        )

        val analytics = computeAnalytics(
            accounts = accounts,
            transactions = transactions,
            filter = nav.filter,
            monthOffset = nav.monthOffset,
            startOfWeek = prefs.startOfWeek,
            timeContext = timeContext,
            mainCurrencyCode = mainCurCode,
            marketSnapshot = marketSnapshot,
            totalInvestedCapital = totalInvestedCapital,
            cumulativeInvestmentProfit = totalInvestmentProfit,
            prefs = prefs,
            loans = dbData.loans
        )

        val alerts = buildSmartAlerts(
            prefs = prefs,
            accounts = accounts,
            transactions = transactions,
            loans = dbData.loans,
            categoryBudgets = dbData.categoryBudgets,
            spentThisMonth = spentThisMonth,
            todaySpend = todaySpend,
            timeContext = timeContext,
            dismissedAlertSignatures = dismissedAlertSignatures,
            backgroundTaskAlerts = backgroundTaskAlerts
        )

        return MainUiState(
            isPrefsLoaded = true,
            prefs = prefs,
            accounts = accounts,
            transactions = transactions,
            goals = dbData.goals,
            loans = dbData.loans,
            categoryBudgets = dbData.categoryBudgets,
            totalLiquidBalance = totalLiquid,
            liquidBalancesByCurrency = liquidBalancesByCurrency,
            totalInvestedCapital = totalInvestedCapital,
            investedBalancesByCurrency = investedBalancesByCurrency,
            investmentProfitByAccountId = investmentProfitByAccountId,
            totalInvestmentProfit = totalInvestmentProfit,
            netWorth = NetWorthSummary(assets, liabilities),
            spentThisMonth = spentThisMonth,
            incomeThisMonth = incomeThisMonth,
            dailyAverageSpend = dailyAverage,
            todaySpend = todaySpend,
            streakDays = if (transactions.isEmpty()) 0 else streak.coerceAtLeast(1),
            topCategories = topCategories,
            activeCurrencyCodes = activeCurrencyCodes,
            currencyBudgetSummaries = currencyBudgetSummaries,
            currencyStreakSummaries = currencyStreakSummaries,
            currencyNetWorthSummaries = currencyNetWorthSummaries,
            categorySpentByCurrency = categorySpentByCurrency,
            categorySpentMap = catSpentMap,
            smartAlerts = alerts,
            selectedTab = nav.tab,
            showAccountsScreen = nav.showAccounts,
            showSettingsScreen = nav.showSettings,
            showLiveMarketScreen = nav.showLiveMarket,
            insightFilter = nav.filter,
            insightMonthOffset = nav.monthOffset,
            analytics = analytics,
            deviceTimeContext = timeContext
        )
    }

    private fun computeAnalytics(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        filter: InsightTimeFilter,
        monthOffset: Int,
        startOfWeek: StartOfWeek,
        timeContext: DeviceTimeContext,
        mainCurrencyCode: String = "BDT",
        marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference(),
        totalInvestedCapital: Double = 0.0,
        cumulativeInvestmentProfit: Double = 0.0,
        prefs: UserPrefs = UserPrefs(),
        loans: List<LoanEntity> = emptyList()
    ): AnalyticsSnapshot {
        val activeTz = timeContext.timeZone
        val startCal = Calendar.getInstance(activeTz).apply {
            timeInMillis = timeContext.epochMillis
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance(activeTz)

        val periodLabel: String
        when (filter) {
            InsightTimeFilter.DAILY -> {
                endCal.timeInMillis = startCal.timeInMillis
                endCal.add(Calendar.DAY_OF_MONTH, 1)
                periodLabel = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                    .apply { timeZone = activeTz }
                    .format(startCal.time)
            }
            InsightTimeFilter.THIS_WEEK -> {
                startCal.firstDayOfWeek = startOfWeek.calendarDay
                while (startCal.get(Calendar.DAY_OF_WEEK) != startOfWeek.calendarDay) {
                    startCal.add(Calendar.DAY_OF_MONTH, -1)
                }
                endCal.timeInMillis = startCal.timeInMillis
                endCal.add(Calendar.DAY_OF_MONTH, 7)
                val fmt = SimpleDateFormat("dd MMM", Locale.getDefault()).apply { timeZone = activeTz }
                periodLabel = "${fmt.format(startCal.time)} – ${fmt.format(endCal.timeInMillis - 1)}"
            }
            InsightTimeFilter.LAST_MONTH -> {
                startCal.add(Calendar.MONTH, -1)
                startCal.set(Calendar.DAY_OF_MONTH, 1)
                endCal.timeInMillis = startCal.timeInMillis
                endCal.add(Calendar.MONTH, 1)
                periodLabel = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                    .apply { timeZone = activeTz }
                    .format(startCal.time)
            }
            InsightTimeFilter.THIS_MONTH -> {
                startCal.add(Calendar.MONTH, monthOffset)
                startCal.set(Calendar.DAY_OF_MONTH, 1)
                endCal.timeInMillis = startCal.timeInMillis
                endCal.add(Calendar.MONTH, 1)
                periodLabel = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                    .apply { timeZone = activeTz }
                    .format(startCal.time)
            }
        }

        val prevStartCal = Calendar.getInstance(activeTz).apply { timeInMillis = startCal.timeInMillis }
        val prevEndMillis = startCal.timeInMillis
        when (filter) {
            InsightTimeFilter.DAILY -> prevStartCal.add(Calendar.DAY_OF_MONTH, -1)
            InsightTimeFilter.THIS_WEEK -> prevStartCal.add(Calendar.DAY_OF_MONTH, -7)
            InsightTimeFilter.LAST_MONTH, InsightTimeFilter.THIS_MONTH -> prevStartCal.add(Calendar.MONTH, -1)
        }
        val prevStartMillis = prevStartCal.timeInMillis

        val periodTx = transactions.filter {
            it.timestamp >= startCal.timeInMillis && it.timestamp < endCal.timeInMillis
        }
        val prevPeriodTx = transactions.filter {
            it.timestamp >= prevStartMillis && it.timestamp < prevEndMillis
        }
        fun toMain(tx: TransactionEntity): Double =
            marketSnapshot.convertCurrencyCode(tx.amount, tx.currencyCode, mainCurrencyCode)

        val periodOrdinaryIncomes = periodTx.filter {
            com.example.data.model.LoanCategoryCodec.countsAsOrdinaryIncome(it, prefs, loans)
        }
        val periodOrdinaryExpenses = periodTx.filter {
            com.example.data.model.LoanCategoryCodec.countsAsOrdinaryExpense(it, prefs, loans)
        }
        val prevOrdinaryIncomes = prevPeriodTx.filter {
            com.example.data.model.LoanCategoryCodec.countsAsOrdinaryIncome(it, prefs, loans)
        }
        val prevOrdinaryExpenses = prevPeriodTx.filter {
            com.example.data.model.LoanCategoryCodec.countsAsOrdinaryExpense(it, prefs, loans)
        }

        val totalIncome = periodOrdinaryIncomes.sumOf { toMain(it) }
        val totalExpense = periodOrdinaryExpenses.sumOf { toMain(it) }
        val prevIncome = prevOrdinaryIncomes.sumOf { toMain(it) }
        val prevExpense = prevOrdinaryExpenses.sumOf { toMain(it) }
        val expenseChangePercent = if (prevExpense > 0.0) {
            (((totalExpense - prevExpense) / prevExpense) * 100.0).toInt()
        } else {
            null
        }
        val savingsRatePercent = if (totalIncome > 0.0) {
            (((totalIncome - totalExpense) / totalIncome) * 100.0).toInt().coerceIn(0, 100)
        } else {
            null
        }

        val breakdown = com.example.data.model.LoanCategoryCodec.aggregateCategorySpend(
            transactions = periodOrdinaryExpenses,
            prefs = prefs,
            loans = loans,
            totalBase = totalExpense,
            amountSelector = { toMain(it) }
        )

        val incomeBreakdown = com.example.data.model.LoanCategoryCodec.aggregateCategorySpend(
            transactions = periodOrdinaryIncomes,
            prefs = prefs,
            loans = loans,
            totalBase = totalIncome,
            amountSelector = { toMain(it) }
        )

        // Build trend buckets (up to 10 buckets or daily buckets for week/month) in active local timezone
        val dayFormat = SimpleDateFormat("dd", Locale.getDefault()).apply { timeZone = activeTz }
        val expenseByDayKey = periodOrdinaryExpenses
            .groupBy { dayFormat.format(it.timestamp) }
            .mapValues { (_, list) -> list.sumOf { toMain(it) } }

        val rawPoints = mutableListOf<DailyTrendPoint>()
        if (filter == InsightTimeFilter.DAILY) {
            val labels = listOf("Morning", "Noon", "Evening", "Night")
            val hourSlices = listOf(0..11, 12..15, 16..19, 20..23)
            hourSlices.forEachIndexed { i, range ->
                val amt = periodOrdinaryExpenses.filter { tx ->
                    val c = Calendar.getInstance(activeTz).apply { timeInMillis = tx.timestamp }
                    c.get(Calendar.HOUR_OF_DAY) in range
                }.sumOf { toMain(it) }
                rawPoints += DailyTrendPoint(labels[i], amt)
            }
        } else {
            val totalDays = (((endCal.timeInMillis - startCal.timeInMillis + 43_200_000L) / 86_400_000L).toInt())
                .coerceIn(1, 31)
            val step = if (totalDays > 10) 3 else 1
            val iter = Calendar.getInstance(activeTz).apply { timeInMillis = startCal.timeInMillis }
            var dayIndex = 0
            while (dayIndex < totalDays) {
                var bucketSum = 0.0
                val label = dayFormat.format(iter.time)
                repeat(step) {
                    if (dayIndex < totalDays) {
                        val key = dayFormat.format(iter.time)
                        bucketSum += expenseByDayKey[key] ?: 0.0
                        iter.add(Calendar.DAY_OF_MONTH, 1)
                        dayIndex++
                    }
                }
                rawPoints += DailyTrendPoint(label, bucketSum)
            }
        }

        val maxAmt = rawPoints.maxOfOrNull { it.amount } ?: 0.0
        val pointsWithPeak = rawPoints.map { pt ->
            pt.copy(isPeak = maxAmt > 0.0 && pt.amount == maxAmt)
        }
        val avg = if (pointsWithPeak.isNotEmpty()) pointsWithPeak.sumOf { it.amount } / pointsWithPeak.size else 0.0

        val accountsById = accounts.associateBy { it.id }
        val investmentProfitInPeriod = com.example.data.model.InvestmentMetricsCalculator
            .totalInvestmentProfitInMain(periodTx, mainCurrencyCode, marketSnapshot)
        val investmentProfitByCurrencyInPeriod = com.example.data.model.InvestmentMetricsCalculator
            .investmentProfitByCurrency(accounts, periodTx, marketSnapshot)
        val cumulativeInvestmentProfitByCurrency = com.example.data.model.InvestmentMetricsCalculator
            .investmentProfitByCurrency(accounts, transactions, marketSnapshot)
        val capitalAllocatedInPeriod = com.example.data.model.InvestmentMetricsCalculator
            .capitalAllocatedInMain(periodTx, accountsById, mainCurrencyCode, marketSnapshot)

        return AnalyticsSnapshot(
            periodLabel = periodLabel,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netFlow = (totalIncome - totalExpense).coerceAtLeast(0.0),
            dailyAverage = avg,
            peakAmount = maxAmt,
            trendPoints = pointsWithPeak,
            categoryBreakdown = breakdown,
            previousPeriodExpense = prevExpense,
            previousPeriodIncome = prevIncome,
            expenseChangePercent = expenseChangePercent,
            savingsRatePercent = savingsRatePercent,
            topCategory = breakdown.firstOrNull(),
            transactionCount = periodTx.size,
            incomeBreakdown = incomeBreakdown,
            investmentProfitInPeriod = investmentProfitInPeriod,
            investmentProfitByCurrencyInPeriod = investmentProfitByCurrencyInPeriod,
            capitalAllocatedInPeriod = capitalAllocatedInPeriod,
            totalInvestedCapital = totalInvestedCapital,
            cumulativeInvestmentProfit = cumulativeInvestmentProfit,
            cumulativeInvestmentProfitByCurrency = cumulativeInvestmentProfitByCurrency
        )
    }

    private fun alertSignature(alert: SmartAlert): String =
        "${alert.id}|${alert.title}|${alert.subtitle}"

    private fun buildSmartAlerts(
        prefs: UserPrefs,
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        loans: List<LoanEntity>,
        categoryBudgets: List<CategoryBudgetEntity>,
        spentThisMonth: Double,
        todaySpend: Double,
        timeContext: DeviceTimeContext,
        dismissedAlertSignatures: Set<String> = emptySet(),
        backgroundTaskAlerts: Map<String, BackgroundTaskAlertRecord> = emptyMap()
    ): List<SmartAlert> {
        val activeTz = timeContext.timeZone
        val nowMillis = timeContext.epochMillis
        val mainCur = prefs.mainCurrencyCode
        val resolvedBatch1Lang = NotificationBatch1Strings.resolveLanguage(
            appLanguage = prefs.language,
            hasExplicitAppLanguage = prefs.hasExplicitLanguage
        )
        val isBn = resolvedBatch1Lang == AppLanguage.BN
        val batch1Strings = NotificationBatch1Strings.forLanguage(resolvedBatch1Lang)
        val batch3Strings = NotificationBatch3Strings.forLanguage(resolvedBatch1Lang)
        val alerts = mutableListOf<SmartAlert>()
        val seenIds = mutableSetOf<String>()

        fun addUnique(alert: SmartAlert) {
            if (alertSignature(alert) in dismissedAlertSignatures) return
            if (seenIds.add(alert.id)) {
                alerts += alert
            }
        }

        // Serial 15: Sync Problem (failure only, localized across all supported languages with exact failure detail)
        if (prefs.notifSyncProblemEnabled) {
            backgroundTaskAlerts.values
                .filter { it.isWarning }
                .sortedByDescending { it.timestampMillis }
                .forEach { bg ->
                    val (title, baseSubtitle) = when (bg.kind) {
                        BackgroundSyncAlertKind.SYNC_FAILED ->
                            batch1Strings.syncProblemNotifTitle to batch1Strings.syncProblemNotifBody
                        BackgroundSyncAlertKind.LOGOUT_OFFLINE ->
                            batch1Strings.logoutOfflineTitle to batch1Strings.logoutOfflineBody
                        BackgroundSyncAlertKind.LOGOUT_SYNC_INCOMPLETE ->
                            batch1Strings.logoutSyncIncompleteTitle to batch1Strings.logoutSyncIncompleteBody
                    }
                    val detailText = bg.errorDetail.trim()
                    val subtitle = if (detailText.isNotBlank()) {
                        "$baseSubtitle\n$detailText"
                    } else {
                        baseSubtitle
                    }
                    addUnique(
                        SmartAlert(
                            id = bg.id,
                            title = title,
                            subtitle = subtitle,
                            isWarning = true,
                            actionRoute = bg.actionRoute,
                            category = NotificationCategory.SYNC_PROBLEM,
                            timestampMillis = bg.timestampMillis.takeIf { it > 0L }
                        )
                    )
                }
        }

        // Strict zero-state discipline: emit only real, triggered alerts based on actual user data.
        // 0. Triggered Unlogged Daily Entry Reminder (when past daily reminder time with zero entries today)
        if (prefs.notifDailyReminderEnabled && (accounts.isNotEmpty() || transactions.isNotEmpty())) {
            val todayStartCal = Calendar.getInstance(activeTz).apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val nowCal = Calendar.getInstance(activeTz).apply { timeInMillis = nowMillis }
            val nowMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
            val targetMinutes = prefs.notifDailyReminderHour * 60 + prefs.notifDailyReminderMinute
            val hasEntryToday = transactions.any { it.timestamp >= todayStartCal.timeInMillis && it.timestamp <= nowMillis }
            if (!hasEntryToday && nowMinutes >= targetMinutes) {
                addUnique(
                    SmartAlert(
                        id = "daily_unlogged_${timeContext.dayKey}",
                        title = batch3Strings.dailyNotifTitle,
                        subtitle = batch3Strings.dailyNotifBody,
                        isWarning = false,
                        actionRoute = NotificationActionRoute.QUICK_ADD_TX,
                        category = NotificationCategory.DAILY_REMINDER,
                        timestampMillis = nowMillis
                    )
                )
            }
        }

        // 1. Immediate Monthly Budget Limit Alert (80% / 100%)
        if (prefs.notifBudgetAlerts && prefs.monthlyBudget > 0.0 && spentThisMonth > 0.0) {
            val budgetPct = ((spentThisMonth / prefs.monthlyBudget) * 100.0).toInt()
            if (budgetPct >= 80) {
                val pctStr = if (isBn) BdtFormatter.toBanglaDigits("$budgetPct%") else "$budgetPct%"
                val spentStr = BdtFormatter.formatCurrency(spentThisMonth, mainCur, resolvedBatch1Lang)
                val limitStr = BdtFormatter.formatCurrency(prefs.monthlyBudget, mainCur, resolvedBatch1Lang)
                addUnique(
                    SmartAlert(
                        id = "budget_high",
                        title = batch3Strings.formatMonthlyBudgetTitle(pctLabel = pctStr, exceeded = budgetPct >= 100),
                        subtitle = batch3Strings.formatMonthlyBudgetBody(spentLabel = spentStr, limitLabel = limitStr),
                        isWarning = true,
                        actionRoute = NotificationActionRoute.OPEN_INSIGHTS_BUDGET,
                        category = NotificationCategory.BUDGET_THRESHOLD,
                        timestampMillis = nowMillis
                    )
                )
            }
        }

        // 2. Credit Card Utilization & Limit Enforcement Alerts (> 30% / >= 80% / 100% / Over Limit)
        if (prefs.notifCreditAlerts) {
            accounts.filter { it.type == AccountType.CREDIT_CARD && it.creditLimit > 0.0 }.forEach { cc ->
                val util = cc.utilizationPercent
                if (cc.isOverCreditLimit || cc.isAtCreditLimit || util > 30) {
                    val utilStr = if (isBn) BdtFormatter.toBanglaDigits("$util%") else "$util%"
                    val dueStr = BdtFormatter.formatCurrency(cc.balance, cc.currencyCode, resolvedBatch1Lang)
                    val limitStr = BdtFormatter.formatCurrency(cc.creditLimit, cc.currencyCode, resolvedBatch1Lang)
                    addUnique(
                        SmartAlert(
                            id = "cc_${cc.id}",
                            title = batch3Strings.formatCreditCardTitle(
                                cardName = cc.name,
                                utilLabel = utilStr,
                                isOver = cc.isOverCreditLimit,
                                isAtLimit = cc.isAtCreditLimit,
                                isNear = cc.isApproachingCreditLimit
                            ),
                            subtitle = batch3Strings.formatCreditCardBody(
                                dueLabel = dueStr,
                                limitLabel = limitStr,
                                isOver = cc.isOverCreditLimit,
                                isAtLimit = cc.isAtCreditLimit,
                                isNear = cc.isApproachingCreditLimit
                            ),
                            isWarning = true,
                            actionRoute = NotificationActionRoute.OPEN_ACCOUNTS,
                            category = NotificationCategory.HIGH_SPEND_CARD,
                            timestampMillis = nowMillis
                        )
                    )
                }
            }
        }

        // 3. High Daily Spend Alert (when real daily spending exceeds user's daily pace or custom limit)
        if (prefs.notifHighSpendAlertEnabled && todaySpend > 0.0) {
            val daysInMonth = Calendar.getInstance(activeTz).apply { timeInMillis = nowMillis }
                .getActualMaximum(Calendar.DAY_OF_MONTH)
                .coerceAtLeast(28)
            val dailyLimit = when {
                prefs.notifDailySpendLimit > 0.0 -> prefs.notifDailySpendLimit
                prefs.monthlyBudget > 0.0 -> (prefs.monthlyBudget / daysInMonth) * 1.5
                else -> 0.0
            }
            if (dailyLimit > 0.0 && todaySpend >= dailyLimit) {
                val spentStr = BdtFormatter.formatCurrency(todaySpend, mainCur, resolvedBatch1Lang)
                val limitStr = BdtFormatter.formatCurrency(dailyLimit, mainCur, resolvedBatch1Lang)
                addUnique(
                    SmartAlert(
                        id = "high_daily_spend",
                        title = batch3Strings.highDailySpendNotifTitle,
                        subtitle = batch3Strings.formatHighDailySpendBody(spentLabel = spentStr, limitLabel = limitStr),
                        isWarning = true,
                        actionRoute = NotificationActionRoute.OPEN_INSIGHTS_BUDGET,
                        category = NotificationCategory.HIGH_SPEND_CARD,
                        timestampMillis = nowMillis
                    )
                )
            }
        }

        // 4. Dues, Loans & Planned Bills (Overdue, Due Today, or Due Tomorrow in exact loan currency)
        if (prefs.notifLoanReminders) {
            loans.filter { !it.isSettled && it.remainingAmount > 0.0 }.forEach { loan ->
                val dueMillis = loan.dueDateMillis ?: return@forEach
                val daysUntil = NotificationTimeCalculator.localCalendarDaysUntil(dueMillis, nowMillis, activeTz)
                val shouldShow = daysUntil <= 0 || (daysUntil == 1 && prefs.notifLoanDayBeforeEnabled)
                if (shouldShow) {
                    val amtStr = BdtFormatter.formatCurrency(loan.remainingAmount, loan.currencyCode, resolvedBatch1Lang)
                    val kindLabel = when (loan.loanType) {
                        LoanType.I_OWE -> batch3Strings.duesPayableLabel
                        LoanType.OWED_TO_ME -> batch3Strings.duesReceivableLabel
                    }
                    val title = batch3Strings.formatDuesTitle(
                        typeLabel = kindLabel,
                        personName = loan.personName,
                        daysUntil = daysUntil
                    )
                    val subtitle = batch3Strings.formatDuesBody(
                        amountLabel = amtStr,
                        isDayBefore = daysUntil > 0
                    )
                    addUnique(
                        SmartAlert(
                            id = "loan_due_${loan.id}",
                            title = title,
                            subtitle = subtitle,
                            isWarning = daysUntil <= 0,
                            actionRoute = NotificationActionRoute.OPEN_PLAN_LOANS,
                            category = NotificationCategory.DUE_LOAN,
                            timestampMillis = dueMillis
                        )
                    )
                }
            }
        }

        // 4b. Serial 5: Recurring Bills & Subscriptions due tomorrow (1 day before due date)
        if (prefs.notifRecurringBillEnabled && prefs.recurringBills.isNotEmpty()) {
            val dateLocale = Locale.forLanguageTag(resolvedBatch1Lang.code)
            val dateFmt = SimpleDateFormat("d MMM", dateLocale).apply { timeZone = activeTz }
            prefs.recurringBills.filter { it.isActive && it.nextDueDateMillis > 0L }.forEach { bill ->
                val effectiveDue = bill.effectiveDueDateMillis(nowMillis, activeTz)
                val daysUntil = NotificationTimeCalculator.localCalendarDaysUntil(effectiveDue, nowMillis, activeTz)
                if (daysUntil == 1) {
                    val dueDayKey = NotificationTimeCalculator.localDayKey(effectiveDue, activeTz)
                    val amountLabel = if (bill.amount > 0.0) {
                        BdtFormatter.formatCurrency(bill.amount, bill.currencyCode, resolvedBatch1Lang)
                    } else {
                        null
                    }
                    val dueDateLabel = dateFmt.format(java.util.Date(effectiveDue))
                    addUnique(
                        SmartAlert(
                            id = "recurring_bill_${bill.id}_$dueDayKey",
                            title = batch1Strings.recurringBillNotifTitle,
                            subtitle = batch1Strings.formatRecurringBillBody(bill.name, amountLabel, dueDateLabel),
                            isWarning = false,
                            actionRoute = NotificationActionRoute.OPEN_RECURRING_BILLS,
                            category = NotificationCategory.RECURRING_BILL,
                            timestampMillis = effectiveDue
                        )
                    )
                }
            }
        }

        // 4c. Serial 7: Category Budget Alerts (80% warning & 100% exceeded, distinct from Monthly Budget)
        if (prefs.notifCategoryBudgetEnabled && categoryBudgets.isNotEmpty() && transactions.isNotEmpty()) {
            val monthKey = NotificationTimeCalculator.localMonthKey(nowMillis, activeTz)
            val catHits = NotificationBatch1Triggers.computeCategoryBudgetHits(
                prefs = prefs,
                transactions = transactions,
                categoryBudgets = categoryBudgets,
                loans = loans,
                nowMillis = nowMillis,
                timeZone = activeTz,
                displayLanguage = resolvedBatch1Lang
            )
            catHits.forEach { hit ->
                val pctLabel = if (resolvedBatch1Lang == AppLanguage.BN) {
                    BdtFormatter.toBanglaDigits("${hit.pct}%")
                } else {
                    "${hit.pct}%"
                }
                val spentLabel = BdtFormatter.formatCurrency(hit.spent, hit.currencyCode, resolvedBatch1Lang)
                val limitLabel = BdtFormatter.formatCurrency(hit.limit, hit.currencyCode, resolvedBatch1Lang)
                addUnique(
                    SmartAlert(
                        id = "cat_budget_${hit.budgetKey}_${monthKey}_${hit.tier}",
                        title = batch1Strings.formatCategoryBudgetTitle(hit.categoryLabel, pctLabel, hit.pct >= 100),
                        subtitle = batch1Strings.formatCategoryBudgetBody(spentLabel, limitLabel),
                        isWarning = true,
                        actionRoute = NotificationActionRoute.OPEN_PLAN_BUDGETS,
                        category = NotificationCategory.CATEGORY_BUDGET,
                        timestampMillis = nowMillis
                    )
                )
            }
        }

        // 5. Persisted System-Delivered Notification History (respecting current category toggles)
        val loggedItems = NotificationLogItem.decodeListFromJson(prefs.notificationLogJson)
        loggedItems.forEach { item ->
            val categoryEnabled = when (item.category) {
                NotificationCategory.APP_UPDATE -> prefs.notifAppUpdateEnabled
                NotificationCategory.DAILY_REMINDER -> prefs.notifDailyReminderEnabled
                NotificationCategory.VOICE_ALERT -> prefs.voiceAlertEnabled
                NotificationCategory.DUE_LOAN -> prefs.notifLoanReminders
                NotificationCategory.RECURRING_BILL -> prefs.notifRecurringBillEnabled
                NotificationCategory.BUDGET_THRESHOLD -> prefs.notifBudgetAlerts
                NotificationCategory.CATEGORY_BUDGET -> prefs.notifCategoryBudgetEnabled
                NotificationCategory.HIGH_SPEND_CARD -> prefs.notifCreditAlerts || prefs.notifHighSpendAlertEnabled
                NotificationCategory.UNUSUAL_SPEND -> prefs.notifUnusualSpendEnabled
                NotificationCategory.LOW_WALLET_BALANCE -> prefs.notifLowWalletBalanceEnabled
                NotificationCategory.SAVINGS_GOAL -> prefs.notifSavingsGoalEnabled
                NotificationCategory.PERIODIC_SUMMARY -> prefs.notifPeriodicSummaryEnabled
                NotificationCategory.BACKUP_REMINDER -> prefs.notifBackupEnabled
                NotificationCategory.SYNC_PROBLEM -> prefs.notifSyncProblemEnabled && item.isWarning
            }
            if (categoryEnabled) {
                addUnique(
                    SmartAlert(
                        id = item.id,
                        title = item.title,
                        subtitle = item.body,
                        isWarning = item.isWarning,
                        actionRoute = item.route,
                        category = item.category,
                        timestampMillis = item.timestampMillis.takeIf { it > 0L }
                    )
                )
            }
        }

        return alerts
    }

    companion object {
        internal const val BG_TASK_FIRESTORE_SYNC_ID = "bg_firestore_sync"
    }
}
