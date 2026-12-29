package com.example

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.widget.Toast
import androidx.compose.runtime.rememberCoroutineScope
import com.example.core.GoogleAuthManager
import com.example.core.GoogleSignInOutcome
import com.example.core.LocalAppHaptics
import com.example.core.LocalRuntimeEnvironment
import com.example.core.ProvideRuntimeEnvironment
import com.example.core.rememberAppHapticController
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.isSystemInDarkTheme
import com.example.core.DevicePermissionsHelper
import com.example.data.model.AppTab
import com.example.data.model.AppThemeMode
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.AppUpdateStrings
import com.example.localization.NotificationBatch1Strings
import com.example.localization.StringsProvider
import com.example.core.AppSecurityCallbacks
import com.example.core.AppUpdateManager
import com.example.core.LocalAppSecurityCallbacks
import com.example.core.configureAppCheck
import com.example.ui.components.CrystalMeshBackground
import com.example.ui.components.FloatingCrystalBottomBar
import com.example.ui.components.FloatingCrystalNavigationRail
import com.example.ui.components.LocalBalancesHidden
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.AddAccountWizardSheet
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.EditProfileBudgetDialog
import com.example.ui.screens.GlobalSearchSheet
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.LiveMarketScreen
import com.example.ui.screens.NotificationsSheet
import com.example.ui.screens.PlanScreen
import com.example.ui.screens.ReceiptScanSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SPLASH_EXIT_TRANSITION_MS
import com.example.ui.screens.SmartTransactionModal
import com.example.ui.screens.SplashNavyBackground
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.VoiceEntrySheet
import com.example.ui.screens.WelcomeScreen
import com.example.notifications.AmarHisabNotificationManager
import com.example.notifications.NotificationActionRoute
import com.example.ui.theme.AmarHisabTheme
import androidx.compose.ui.graphics.toArgb
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainActivity : FragmentActivity() {

    private val _pendingNotificationRoute = MutableStateFlow<NotificationActionRoute?>(null)
    private val pendingNotificationRoute: StateFlow<NotificationActionRoute?> =
        _pendingNotificationRoute.asStateFlow()

    private val _pendingSpeakVoiceAlert = MutableStateFlow(false)
    private val pendingSpeakVoiceAlert: StateFlow<Boolean> =
        _pendingSpeakVoiceAlert.asStateFlow()

    private val userPresentReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_USER_PRESENT) {
                if (AmarHisabNotificationManager.getPendingVoiceAlert(this@MainActivity) != null) {
                    val started = com.example.notifications.VoiceAlertAlarmService.startPendingDelivery(this@MainActivity)
                    if (!started) {
                        _pendingSpeakVoiceAlert.value = true
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configureAppCheck(this, intent)

        AmarHisabNotificationManager.ensureChannels(this)
        dispatchNotificationRoute(intent)
        runCatching {
            ContextCompat.registerReceiver(
                this,
                userPresentReceiver,
                IntentFilter(Intent.ACTION_USER_PRESENT),
                ContextCompat.RECEIVER_EXPORTED
            )
        }

        // Match Android launch theme dark navy blue (#0B0F19) from frame 0 so there is zero gray or light flash
        window.setBackgroundDrawable(ColorDrawable(SplashNavyBackground.toArgb()))
        val splashBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(
            statusBarStyle = splashBarStyle,
            navigationBarStyle = splashBarStyle
        )
        setContent {
            val externalRoute by pendingNotificationRoute.collectAsStateWithLifecycle()
            val pendingSpeak by pendingSpeakVoiceAlert.collectAsStateWithLifecycle()
            AmarHisabApp(
                pendingNotificationRoute = externalRoute,
                onConsumeNotificationRoute = { _pendingNotificationRoute.value = null },
                pendingSpeakVoiceAlert = pendingSpeak,
                onConsumePendingSpeakVoiceAlert = { _pendingSpeakVoiceAlert.value = false }
            )
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(userPresentReceiver) }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!intent.getStringExtra("FIREBASE_APPCHECK_DEBUG_TOKEN").isNullOrEmpty()) {
            configureAppCheck(this, intent)
        }
        dispatchNotificationRoute(intent)
    }

    private fun dispatchNotificationRoute(intent: Intent?) {
        val rawRoute = intent?.getStringExtra(AmarHisabNotificationManager.EXTRA_NOTIFICATION_ROUTE)
        val parsed = NotificationActionRoute.fromWireName(rawRoute)
        if (parsed != null) {
            _pendingNotificationRoute.value = parsed
            intent?.removeExtra(AmarHisabNotificationManager.EXTRA_NOTIFICATION_ROUTE)
        }
        if (intent?.getBooleanExtra(AmarHisabNotificationManager.EXTRA_SPEAK_PENDING_VOICE_ALERT, false) == true) {
            _pendingSpeakVoiceAlert.value = true
            intent.removeExtra(AmarHisabNotificationManager.EXTRA_SPEAK_PENDING_VOICE_ALERT)
        }
    }
}

@Composable
fun AmarHisabApp(
    viewModel: MainViewModel = viewModel(),
    pendingNotificationRoute: NotificationActionRoute? = null,
    onConsumeNotificationRoute: () -> Unit = {},
    pendingSpeakVoiceAlert: Boolean = false,
    onConsumePendingSpeakVoiceAlert: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val receiptState by viewModel.receiptState.collectAsStateWithLifecycle()
    val searchAiState by viewModel.searchAiState.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val marketSyncState by viewModel.marketSyncState.collectAsStateWithLifecycle()
    val supportUiState by viewModel.supportUiState.collectAsStateWithLifecycle()
    val isAppUnlocked by viewModel.isAppUnlocked.collectAsStateWithLifecycle()
    val backupStatus by viewModel.backupStatus.collectAsStateWithLifecycle()
    val logoutGuardState by viewModel.logoutGuardState.collectAsStateWithLifecycle()
    val syncStatusDialogState by viewModel.syncStatusDialogState.collectAsStateWithLifecycle()
    val logoutSyncStatusNotice by viewModel.logoutSyncStatusNotice.collectAsStateWithLifecycle()
    val appUpdateState by viewModel.appUpdateState.collectAsStateWithLifecycle()
    val appScope = rememberCoroutineScope()
    val toastContext = LocalContext.current

    LaunchedEffect(logoutSyncStatusNotice) {
        val message = logoutSyncStatusNotice
        if (!message.isNullOrBlank()) {
            runCatching {
                Toast.makeText(toastContext, message, Toast.LENGTH_SHORT).show()
            }
            viewModel.clearLogoutSyncStatusNotice()
        }
    }

    val strings = remember(uiState.prefs.language) {
        StringsProvider.get(uiState.prefs.language)
    }

    var showSplash by remember { mutableStateOf(true) }
    var showSmartTxModal by remember { mutableStateOf(false) }
    var smartModalInitialMode by remember { mutableStateOf(TransactionType.EXPENSE) }
    var showReceiptScanSheet by remember { mutableStateOf(false) }
    var showVoiceEntrySheet by remember { mutableStateOf(false) }
    var showAddAccountWizard by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<com.example.data.local.AccountEntity?>(null) }
    var editingTransaction by remember { mutableStateOf<com.example.data.local.TransactionEntity?>(null) }
    var showGlobalSearch by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    var showProfileBudgetDialog by remember { mutableStateOf(false) }
    var requestedPlanTab by remember { mutableStateOf<Int?>(null) }
    var requestedSettingsRecurringBills by remember { mutableStateOf(false) }
    var requestedSettingsSyncPage by remember { mutableStateOf(false) }
    var requestedSettingsBackupRestore by remember { mutableStateOf(false) }

    val navigateNotificationRoute: (NotificationActionRoute) -> Unit = { route ->
        when (route) {
            NotificationActionRoute.QUICK_ADD_TX -> {
                viewModel.selectTab(AppTab.HOME)
                editingTransaction = null
                smartModalInitialMode = TransactionType.EXPENSE
                showSmartTxModal = true
            }
            NotificationActionRoute.OPEN_PLAN_LOANS -> {
                requestedPlanTab = 2
                viewModel.selectTab(AppTab.PLAN)
            }
            NotificationActionRoute.OPEN_PLAN_BUDGETS -> {
                requestedPlanTab = 0
                viewModel.selectTab(AppTab.PLAN)
            }
            NotificationActionRoute.OPEN_INSIGHTS_BUDGET -> {
                viewModel.selectTab(AppTab.INSIGHTS)
            }
            NotificationActionRoute.OPEN_ACCOUNTS -> {
                viewModel.openAccountsScreen()
            }
            NotificationActionRoute.OPEN_APP_UPDATE -> {
                viewModel.openAppUpdateFromNotification()
            }
            NotificationActionRoute.OPEN_RECURRING_BILLS -> {
                requestedSettingsRecurringBills = true
                viewModel.openSettingsScreen()
            }
            NotificationActionRoute.OPEN_SYNC_RETRY -> {
                viewModel.openSyncStatusDialog()
            }
            NotificationActionRoute.OPEN_ACTIVITY -> {
                viewModel.selectTab(AppTab.ACTIVITY)
            }
            NotificationActionRoute.OPEN_PLAN_GOALS -> {
                requestedPlanTab = 1
                viewModel.selectTab(AppTab.PLAN)
            }
            NotificationActionRoute.OPEN_INSIGHTS_SUMMARY -> {
                viewModel.selectTab(AppTab.INSIGHTS)
            }
            NotificationActionRoute.OPEN_BACKUP_RESTORE -> {
                requestedSettingsBackupRestore = true
                viewModel.openSettingsScreen()
            }
            NotificationActionRoute.OPEN_HOME -> {
                viewModel.selectTab(AppTab.HOME)
            }
        }
    }

    LaunchedEffect(
        pendingNotificationRoute,
        uiState.isPrefsLoaded,
        uiState.prefs.hasCompletedWelcome,
        showSplash,
        isAppUnlocked
    ) {
        val route = pendingNotificationRoute
        val canNavigate = route != null &&
            uiState.isPrefsLoaded &&
            !showSplash &&
            uiState.prefs.hasCompletedWelcome &&
            (!uiState.prefs.isLaunchLockActive || isAppUnlocked)
        if (canNavigate && route != null) {
            navigateNotificationRoute(route)
            onConsumeNotificationRoute()
        }
    }

    // Trigger in-app or deferred Voice Alert safely once unlocked (keeps App Lock completely intact)
    LaunchedEffect(
        uiState.isPrefsLoaded,
        uiState.prefs.hasCompletedWelcome,
        uiState.prefs.voiceAlertEnabled,
        showSplash,
        isAppUnlocked,
        pendingSpeakVoiceAlert
    ) {
        val canSpeakInApp = uiState.isPrefsLoaded &&
            !showSplash &&
            uiState.prefs.hasCompletedWelcome &&
            uiState.prefs.voiceAlertEnabled &&
            (!uiState.prefs.isLaunchLockActive || isAppUnlocked)
        if (canSpeakInApp) {
            viewModel.triggerInAppVoiceAlertIfDue(forceSpeakPending = pendingSpeakVoiceAlert)
            if (pendingSpeakVoiceAlert) {
                onConsumePendingSpeakVoiceAlert()
            }
        }
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isLaunchLockActive = uiState.prefs.isLaunchLockActive

    // Standard system runtime permissions requested once on initial app launch/setup
    // (Microphone for Voice Entry, Camera for Receipt Scan, Google Location for travel/region context).
    // Denying or modifying later still preserves full manual & offline functionality gracefully.
    var launchPermissionPromptDispatched by remember { mutableStateOf(false) }
    val launchPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        viewModel.markLaunchPermissionsRequested()
        val locationGranted = results.entries.any { (perm, granted) ->
            granted && perm in DevicePermissionsHelper.locationPermissions
        }
        if (locationGranted) {
            viewModel.refreshSystemTime()
            DevicePermissionsHelper.fetchGoogleLocationContext(context) { }
        }
    }

    LaunchedEffect(
        uiState.isPrefsLoaded,
        showSplash,
        uiState.prefs.hasRequestedLaunchPermissions
    ) {
        if (
            uiState.isPrefsLoaded &&
            !showSplash &&
            !uiState.prefs.hasRequestedLaunchPermissions &&
            !launchPermissionPromptDispatched
        ) {
            launchPermissionPromptDispatched = true
            val missing = DevicePermissionsHelper.missingLaunchPermissions(context)
            if (missing.isEmpty()) {
                viewModel.markLaunchPermissionsRequested()
            } else {
                launchPermissionsLauncher.launch(missing)
            }
        }
    }

    // Protect sensitive financial data from Recent Apps screenshots whenever vault lock is active
    DisposableEffect(context, isLaunchLockActive) {
        val activity = context.findHostActivity()
        if (isLaunchLockActive) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose { }
    }

    // Automatically re-lock financial vault when returning from background & refresh live device date/timezone
    DisposableEffect(lifecycleOwner, isLaunchLockActive) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                Lifecycle.Event.ON_START -> viewModel.onAppForegrounded()
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.onAppResumed()
                    val curState = viewModel.uiState.value
                    val unlockedNow = !curState.prefs.isLaunchLockActive || viewModel.isAppUnlocked.value
                    if (curState.isPrefsLoaded && !showSplash && unlockedNow) {
                        viewModel.checkForAppUpdateOnAppOpen()
                    }
                    if (
                        curState.isPrefsLoaded &&
                        !showSplash &&
                        curState.prefs.hasCompletedWelcome &&
                        curState.prefs.voiceAlertEnabled &&
                        unlockedNow
                    ) {
                        viewModel.triggerInAppVoiceAlertIfDue()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val rootScreenKey = when {
        showSplash || !uiState.isPrefsLoaded -> "splash"
        isLaunchLockActive && !isAppUnlocked -> "lock"
        !uiState.prefs.hasCompletedWelcome -> "welcome"
        else -> "main"
    }

    val canRunLaunchUpdateCheck = uiState.isPrefsLoaded && !showSplash && (!isLaunchLockActive || isAppUnlocked)
    LaunchedEffect(canRunLaunchUpdateCheck) {
        if (canRunLaunchUpdateCheck) {
            viewModel.checkForAppUpdateOnAppOpen()
        }
    }

    val systemDark = isSystemInDarkTheme()
    val resolvedDark = when (uiState.prefs.themeMode) {
        AppThemeMode.AUTO -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val appHaptics = rememberAppHapticController(enabled = uiState.prefs.hapticFeedbackEnabled)
    val appSecurityCallbacks = remember(viewModel) {
        AppSecurityCallbacks(
            onSetupCredentialWithQuestions = { credential, mode, nickname, favPerson, favPlace ->
                viewModel.setupAppCredentialWithSecurityQuestions(
                    credential = credential,
                    mode = mode,
                    childhoodNickname = nickname,
                    favouritePerson = favPerson,
                    favouritePlace = favPlace
                )
            },
            onResetCredentialAfterRecovery = { newCred, mode ->
                viewModel.resetAppCredentialAfterRecovery(newCred, mode)
            },
            onRecordAppLockFailedAttempt = { viewModel.recordAppLockFailedAttempt() },
            onClearAppLockFailures = { viewModel.clearAppLockFailures() },
            onRecordRecoveryFailedAttempt = { viewModel.recordRecoveryFailedAttempt() },
            onClearRecoveryFailures = { viewModel.clearRecoveryFailures() }
        )
    }

    AmarHisabTheme(
        darkTheme = resolvedDark,
        colourTheme = uiState.prefs.colourTheme,
        customThemeColorArgb = uiState.prefs.customThemeColorArgb,
        isBangla = uiState.prefs.language.isBangla,
        isRtl = uiState.prefs.language.isRtl
    ) {
        val activeCanvasColor = MaterialTheme.colorScheme.background
        val isSplashActive = rootScreenKey == "splash"

        LaunchedEffect(isSplashActive, resolvedDark, activeCanvasColor) {
            val activity = context.findHostActivity() ?: return@LaunchedEffect
            val targetBg = if (isSplashActive) SplashNavyBackground else activeCanvasColor
            activity.window.setBackgroundDrawable(ColorDrawable(targetBg.toArgb()))
            val targetBarStyle = if (isSplashActive || resolvedDark) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT
                )
            }
            (activity as? androidx.activity.ComponentActivity)?.enableEdgeToEdge(
                statusBarStyle = targetBarStyle,
                navigationBarStyle = targetBarStyle
            )
        }

        ProvideRuntimeEnvironment {
        CompositionLocalProvider(
            LocalAppHaptics provides appHaptics,
            LocalAppSecurityCallbacks provides appSecurityCallbacks,
            LocalBalancesHidden provides uiState.prefs.hideBalances
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isSplashActive) SplashNavyBackground else activeCanvasColor)
        ) {
        AnimatedContent(
            targetState = rootScreenKey,
            transitionSpec = {
                if (initialState == "splash") {
                    fadeIn(
                        animationSpec = tween(
                            durationMillis = SPLASH_EXIT_TRANSITION_MS,
                            easing = FastOutSlowInEasing
                        )
                    ) togetherWith fadeOut(
                        animationSpec = tween(
                            durationMillis = SPLASH_EXIT_TRANSITION_MS,
                            easing = FastOutSlowInEasing
                        )
                    )
                } else {
                    fadeIn(
                        animationSpec = tween(
                            durationMillis = 160,
                            delayMillis = 90,
                            easing = FastOutSlowInEasing
                        )
                    ) togetherWith fadeOut(
                        animationSpec = tween(
                            durationMillis = 90,
                            easing = FastOutSlowInEasing
                        )
                    )
                }
            },
            label = "rootScreenTransition"
        ) { screen ->
            when (screen) {
                "splash" -> {
                    SplashScreen(
                        strings = strings,
                        isAppReady = uiState.isPrefsLoaded,
                        onSplashFinished = { showSplash = false }
                    )
                }

                "lock" -> {
                    AppLockScreen(
                        expectedPin = uiState.prefs.appLockPin,
                        biometricEnabled = uiState.prefs.biometricUnlockEnabled,
                        hapticEnabled = uiState.prefs.hapticFeedbackEnabled,
                        strings = strings,
                        onUnlocked = { viewModel.unlockApp() },
                        prefs = uiState.prefs,
                        onRecordFailedAttempt = { viewModel.recordAppLockFailedAttempt() },
                        onClearFailedAttempts = { viewModel.clearAppLockFailures() },
                        onRecordRecoveryFailedAttempt = { viewModel.recordRecoveryFailedAttempt() },
                        onClearRecoveryFailedAttempts = { viewModel.clearRecoveryFailures() },
                        onResetCredentialAfterRecovery = { newCred, mode ->
                            viewModel.resetAppCredentialAfterRecovery(newCred, mode)
                        },
                        onSetupAppCredentialWithQuestions = { cred, mode, nick, person, place ->
                            viewModel.setupAppCredentialWithSecurityQuestions(
                                credential = cred,
                                mode = mode,
                                childhoodNickname = nick,
                                favouritePerson = person,
                                favouritePlace = place
                            )
                        }
                    )
                }

                "welcome" -> {
                    WelcomeScreen(
                        language = uiState.prefs.language,
                        strings = strings,
                        backupErrorMessage = backupStatus?.takeIf { it.isError }?.text,
                        onGoogleSignedIn = { profile -> viewModel.linkGoogleProfile(profile) },
                        onContinueAsGuest = { viewModel.continueAsGuest(uiState.prefs.language) },
                        onRestoreBackupUri = { uri ->
                            viewModel.restoreJsonFromUri(
                                uri = uri,
                                successMessage = strings.restoreSuccessMsg,
                                completeWelcome = true
                            )
                        }
                    )
                }

                else -> {
                    val runtimeEnv = LocalRuntimeEnvironment.current
                    val showMainTabNavigation =
                        !uiState.showAccountsScreen && !uiState.showSettingsScreen && !uiState.showLiveMarketScreen
                    val useNavigationRail = runtimeEnv.layoutSpec.useNavigationRail

                    CrystalMeshBackground {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets.statusBars,
                        bottomBar = {
                            if (showMainTabNavigation && !useNavigationRail) {
                                FloatingCrystalBottomBar(
                                    selectedTab = uiState.selectedTab,
                                    strings = strings,
                                    onSelectTab = { viewModel.selectTab(it) },
                                    onAddClick = {
                                        editingTransaction = null
                                        smartModalInitialMode = TransactionType.EXPENSE
                                        showSmartTxModal = true
                                    }
                                )
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (showMainTabNavigation && useNavigationRail) {
                                FloatingCrystalNavigationRail(
                                    selectedTab = uiState.selectedTab,
                                    strings = strings,
                                    onSelectTab = { viewModel.selectTab(it) },
                                    onAddClick = {
                                        editingTransaction = null
                                        smartModalInitialMode = TransactionType.EXPENSE
                                        showSmartTxModal = true
                                    }
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .widthIn(max = runtimeEnv.layoutSpec.contentMaxWidthDp.dp)
                                        .fillMaxSize()
                                ) {
                            when {
                                uiState.showAccountsScreen -> {
                                    AccountsScreen(
                                        accounts = uiState.accounts,
                                        netWorth = uiState.netWorth,
                                        language = uiState.prefs.language,
                                        strings = strings,
                                        onBack = { viewModel.closeAccountsScreen() },
                                        onOpenAddWizard = {
                                            editingAccount = null
                                            showAddAccountWizard = true
                                        },
                                        onDeleteAccount = { viewModel.deleteAccount(it) },
                                        onEditAccount = { accountToEdit ->
                                            editingAccount = accountToEdit
                                            showAddAccountWizard = true
                                        },
                                        onReorderAccounts = { orderedIds ->
                                            viewModel.updateAccountOrder(orderedIds)
                                        },
                                        mainCurrencyCode = uiState.prefs.mainCurrencyCode,
                                        secondaryCurrencyCode = uiState.prefs.secondaryCurrencyCode,
                                        marketSnapshot = marketSyncState.snapshot,
                                        investmentProfitByAccountId = uiState.investmentProfitByAccountId,
                                        totalInvestedCapital = uiState.totalInvestedCapital,
                                        investedBalancesByCurrency = uiState.investedBalancesByCurrency,
                                        prefs = uiState.prefs
                                    )
                                }

                                uiState.showSettingsScreen -> {
                                    SettingsScreen(
                                        prefs = uiState.prefs,
                                        accounts = uiState.accounts,
                                        backupStatus = backupStatus,
                                        strings = strings,
                                        onBack = { viewModel.closeSettingsScreen() },
                                        onEditProfileBudget = { showProfileBudgetDialog = true },
                                        onLinkGoogleProfile = { viewModel.linkGoogleProfile(it) },
                                        onUnlinkGoogleAccount = { viewModel.unlinkGoogleAccount() },
                                        onOpenAccounts = { viewModel.openAccountsScreen() },
                                        onSetLanguage = { viewModel.setLanguage(it) },
                                        onSetDarkTheme = { viewModel.setDarkTheme(it) },
                                        resolvedDarkTheme = resolvedDark,
                                        onSetThemeMode = { viewModel.setThemeMode(it) },
                                        onSetColourTheme = { viewModel.setColourTheme(it) },
                                        onSetCustomThemeColor = { viewModel.setCustomThemeColor(it) },
                                        onSetEnableSubcategories = { viewModel.setEnableSubcategories(it) },
                                        onSetAutoOpenKeypad = { viewModel.setAutoOpenKeypad(it) },
                                        onSetDefaultAccount = { viewModel.setDefaultAccountId(it) },
                                        onSetStartOfWeek = { viewModel.setStartOfWeek(it) },
                                        onSetHapticFeedback = { viewModel.setHapticFeedback(it) },
                                        onSetNotifications = { budget, credit, loan ->
                                            viewModel.setNotificationPreferences(budget, credit, loan)
                                        },
                                        onUpdateDashboardLayout = { layoutStyle, order, hidden ->
                                            viewModel.updateHomeDashboardLayout(layoutStyle, order, hidden)
                                        },
                                        onSetAppLock = { enabled, pin ->
                                            viewModel.setAppLock(enabled, pin)
                                        },
                                        onSetupAppCredentialWithQuestions = { cred, mode, q1, q2, q3 ->
                                            viewModel.setupAppCredentialWithSecurityQuestions(
                                                credential = cred,
                                                mode = mode,
                                                childhoodNickname = q1,
                                                favouritePerson = q2,
                                                favouritePlace = q3
                                            )
                                        },
                                        onSetBiometricUnlock = { enabled ->
                                            viewModel.setBiometricUnlock(enabled)
                                        },
                                        onLockNow = {
                                            viewModel.lockAppNow()
                                        },
                                        onExportJson = { uri ->
                                            viewModel.exportJsonToUri(uri, strings.backupSuccessMsg)
                                        },
                                        onExportCsv = { uri ->
                                            viewModel.exportCsvToUri(uri, strings.backupSuccessMsg)
                                        },
                                        onRestoreJson = { uri ->
                                            viewModel.restoreJsonFromUri(uri, strings.restoreSuccessMsg)
                                        },
                                        onExportSampleTemplate = { uri ->
                                            viewModel.exportSampleTemplateToUri(
                                                uri,
                                                strings.backupRestore.templateDownloadSuccessMsg
                                            )
                                        },
                                        onDeleteAllFinancialData = {
                                            viewModel.deleteAllFinancialData(strings.backupRestore.deleteSuccessMsg)
                                        },
                                        onClearBackupStatus = { viewModel.clearBackupStatus() },
                                        onUpdateDisplayName = { newName -> viewModel.updateDisplayName(newName) },
                                        onPickGuestAvatar = { uri -> viewModel.updateProfileAvatarFromUri(uri) },
                                        onSelectPresetAvatar = { presetId -> viewModel.selectPresetAvatar(presetId) },
                                        onClearGuestAvatar = { viewModel.resetProfileAvatar() },
                                        onUpdateCategoryOrder = { type, ids -> viewModel.updateCategoryOrder(type, ids) },
                                        transactions = uiState.transactions,
                                        onSetCategorySortMode = { mode -> viewModel.setCategorySortMode(mode) },
                                        onUpsertManagedCategory = { item -> viewModel.upsertManagedCategory(item) },
                                        onDeleteManagedCategory = { id, isBuiltIn -> viewModel.deleteManagedCategory(id, isBuiltIn) },
                                        onResetCategoriesToDefault = { viewModel.resetCategoriesToDefault() },
                                        deviceTimeContext = uiState.deviceTimeContext,
                                        onRefreshSystemTime = { viewModel.refreshSystemTime() },
                                        supportState = supportUiState,
                                        onEnsureSupportInitialized = { viewModel.ensureCustomerSupportInitialized() },
                                        onSelectSupportCategory = { viewModel.selectSupportCategory(it) },
                                        onSelectSupportQuickOption = { viewModel.selectSupportQuickOption(it) },
                                        onSendSupportMessage = { viewModel.sendCustomerSupportMessage(it) },
                                        onRequestLiveCareAfterTroubleshooting = { viewModel.requestLiveCareAfterTroubleshooting() },
                                        onResetSupportChat = { viewModel.resetCustomerSupportChat() },
                                        marketSnapshot = marketSyncState.snapshot,
                                        onSetUserCountry = { viewModel.setUserCountry(it) },
                                        onSetMainCurrency = { viewModel.setMainCurrency(it) },
                                        onSetSecondaryCurrency = { viewModel.setSecondaryCurrency(it) },
                                        onLogOut = { viewModel.logOut() },
                                        onSetDailyReminder = { enabled, hour, minute ->
                                            viewModel.setDailyReminderConfig(enabled, hour, minute)
                                        },
                                        onSetLoanDayBefore = { enabled ->
                                            viewModel.setLoanDayBeforeEnabled(enabled)
                                        },
                                        onSetLoanReminderTime = { hour, minute ->
                                            viewModel.setLoanReminderTime(hour, minute)
                                        },
                                        onSetHighSpendAlert = { enabled ->
                                            viewModel.setHighSpendAlertEnabled(enabled)
                                        },
                                        onSetVoiceAlertEnabled = { enabled ->
                                            viewModel.setVoiceAlertEnabled(enabled)
                                        },
                                        onSetVoiceAlertHonorific = { honorific ->
                                            viewModel.setVoiceAlertHonorific(honorific)
                                        },
                                        onNotificationPermissionChanged = { granted ->
                                            viewModel.onNotificationPermissionUpdated(granted)
                                        },
                                        onShareBackupJson = { onReady ->
                                            viewModel.prepareShareBackupJson(onReady)
                                        },
                                        appUpdateState = appUpdateState,
                                        onCheckForUpdates = { viewModel.checkForAppUpdateManually() },
                                        onSetAppUpdateNotif = { viewModel.setAppUpdateNotifEnabled(it) },
                                        onSetRecurringBillNotif = { viewModel.setRecurringBillNotifEnabled(it) },
                                        onSetCategoryBudgetNotif = { viewModel.setCategoryBudgetNotifEnabled(it) },
                                        onSetSyncProblemNotif = { viewModel.setSyncProblemNotifEnabled(it) },
                                        onSetUnusualSpendNotif = { viewModel.setUnusualSpendNotifEnabled(it) },
                                        onSetLowWalletBalanceNotif = { viewModel.setLowWalletBalanceNotifEnabled(it) },
                                        onSetLowWalletBalanceThreshold = { viewModel.setLowWalletBalanceThreshold(it) },
                                        onSetSavingsGoalNotif = { viewModel.setSavingsGoalNotifEnabled(it) },
                                        onSetPeriodicSummaryNotif = { viewModel.setPeriodicSummaryNotifEnabled(it) },
                                        onSetBackupNotif = { viewModel.setBackupNotifEnabled(it) },
                                        onUpsertRecurringBill = { viewModel.upsertRecurringBill(it) },
                                        onDeleteRecurringBill = { viewModel.deleteRecurringBill(it) },
                                        requestedOpenRecurringBills = requestedSettingsRecurringBills,
                                        onConsumeOpenRecurringBills = { requestedSettingsRecurringBills = false },
                                        requestedOpenSyncSettings = requestedSettingsSyncPage,
                                        onConsumeOpenSyncSettings = { requestedSettingsSyncPage = false },
                                        requestedOpenBackupRestore = requestedSettingsBackupRestore,
                                        onConsumeOpenBackupRestore = { requestedSettingsBackupRestore = false }
                                    )
                                }

                                uiState.showLiveMarketScreen -> {
                                    LiveMarketScreen(
                                        language = uiState.prefs.language,
                                        marketSyncState = marketSyncState,
                                        strings = strings,
                                        onRefreshMarketRates = { viewModel.refreshMarketRates(force = true) },
                                        onBack = { viewModel.closeLiveMarketScreen() }
                                    )
                                }

                                else -> {
                                    AnimatedContent(
                                        targetState = uiState.selectedTab,
                                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                                        label = "tabTransition"
                                    ) { tab ->
                                        when (tab) {
                                            AppTab.HOME -> HomeDashboardScreen(
                                                state = uiState,
                                                strings = strings,
                                                onOpenSearch = { showGlobalSearch = true },
                                                onOpenNotifications = { showNotifications = true },
                                                onOpenSettings = { viewModel.openSettingsScreen() },
                                                onOpenProfileEdit = { showProfileBudgetDialog = true },
                                                onOpenAllAccounts = { viewModel.openAccountsScreen() },
                                                onOpenAddAccount = { showAddAccountWizard = true },
                                                onOpenTransfer = {
                                                    editingTransaction = null
                                                    smartModalInitialMode = TransactionType.TRANSFER
                                                    showSmartTxModal = true
                                                },
                                                onOpenReceiptScan = {
                                                    viewModel.resetReceiptScan()
                                                    showReceiptScanSheet = true
                                                },
                                                onOpenQuickExpense = {
                                                    editingTransaction = null
                                                    smartModalInitialMode = TransactionType.EXPENSE
                                                    showSmartTxModal = true
                                                },
                                                onOpenVoiceEntry = {
                                                    viewModel.resetVoiceParse()
                                                    showVoiceEntrySheet = true
                                                },
                                                onSeeAllActivity = { viewModel.selectTab(AppTab.ACTIVITY) },
                                                onOpenPlan = { viewModel.selectTab(AppTab.PLAN) },
                                                onUpdateName = { newName -> viewModel.updateDisplayName(newName) },
                                                onPickGuestAvatar = { uri -> viewModel.updateGuestAvatarFromUri(uri) },
                                                onClearGuestAvatar = { viewModel.clearGuestAvatar() },
                                                marketSyncState = marketSyncState,
                                                onOpenLiveMarket = { viewModel.openLiveMarketScreen() },
                                                onTogglePrivacy = { viewModel.togglePrivacyBalances() }
                                            )

                                            AppTab.ACTIVITY -> ActivityScreen(
                                                state = uiState,
                                                strings = strings,
                                                onOpenReceiptScan = {
                                                    viewModel.resetReceiptScan()
                                                    showReceiptScanSheet = true
                                                },
                                                onDeleteTransaction = { viewModel.deleteTransaction(it) },
                                                onEditTransaction = { tx ->
                                                    editingTransaction = tx
                                                    smartModalInitialMode = tx.type
                                                    showSmartTxModal = true
                                                },
                                                marketSnapshot = marketSyncState.snapshot
                                            )

                                            AppTab.PLAN -> PlanScreen(
                                                state = uiState,
                                                strings = strings,
                                                onOpenAllAccounts = { viewModel.openAccountsScreen() },
                                                onOpenAddWizard = { showAddAccountWizard = true },
                                                onEditBudget = { showProfileBudgetDialog = true },
                                                onUpsertCategoryBudget = { cat, limit ->
                                                    viewModel.upsertCategoryBudget(cat, limit)
                                                },
                                                onUpsertCategoryBudgetWithCurrency = { cat, limit, currencyCode ->
                                                    viewModel.upsertCategoryBudget(cat, limit, currencyCode)
                                                },
                                                onUpsertManagedCategoryBudget = { managedCat, limit, currencyCode ->
                                                    viewModel.upsertManagedCategoryBudget(managedCat, limit, currencyCode)
                                                },
                                                onAddGoal = { name, target, dueDate, color ->
                                                    viewModel.addSavingsGoal(name, target, dueDate, color)
                                                },
                                                onAddGoalWithCurrency = { name, target, dueDate, color, currencyCode ->
                                                    viewModel.addSavingsGoal(name, target, dueDate, color, currencyCode)
                                                },
                                                onFundGoalFromWallet = { goal, amt, walletId ->
                                                    viewModel.fundGoalFromWallet(goal, amt, walletId)
                                                },
                                                onDeleteGoal = { viewModel.deleteGoal(it) },
                                                onAddLoan = { person, type, amount, note, dueDate ->
                                                    viewModel.addLoan(person, type, amount, note, dueDate)
                                                },
                                                onAddLoanWithCurrency = { person, type, amount, note, dueDate, currencyCode ->
                                                    viewModel.addLoan(person, type, amount, note, dueDate, currencyCode)
                                                },
                                                onUpdateLoan = { updated ->
                                                    viewModel.updateLoan(updated)
                                                },
                                                onSettleLoan = { loan, amount, walletId ->
                                                    viewModel.settleLoan(loan, amount, walletId)
                                                },
                                                onSettleLoanOptionalWallet = { loan, amount, walletId ->
                                                    viewModel.settleLoan(loan, amount, walletId)
                                                },
                                                onDeleteLoan = { viewModel.deleteLoan(it) },
                                                marketSnapshot = marketSyncState.snapshot,
                                                requestedTab = requestedPlanTab,
                                                onConsumeRequestedTab = { requestedPlanTab = null }
                                            )

                                            AppTab.INSIGHTS -> InsightsScreen(
                                                state = uiState,
                                                ttsState = ttsState,
                                                searchAiState = searchAiState,
                                                strings = strings,
                                                onSelectFilter = { viewModel.setInsightFilter(it) },
                                                onShiftMonth = { viewModel.shiftInsightMonth(it) },
                                                onPlayBriefingTts = { viewModel.playFinancialBriefingTts() },
                                                onPauseTts = { viewModel.pauseTtsPlayback() },
                                                onResumeTts = { viewModel.resumeTtsPlayback() },
                                                onStopTts = { viewModel.stopTtsPlayback() },
                                                onSearchMarket = { viewModel.searchMarketInfo(it) },
                                                marketSyncState = marketSyncState,
                                                onRefreshMarketRates = { viewModel.refreshMarketRates(force = true) }
                                            )
                                        }
                                    }
                                }
                            }
                                }
                            }
                        }
                    }

                    // Interactive Modals & Wizards
                    if (showSmartTxModal) {
                        SmartTransactionModalHost(
                            uiState = uiState,
                            marketSnapshot = marketSyncState.snapshot,
                            strings = strings,
                            activeEditTx = editingTransaction,
                            initialMode = smartModalInitialMode,
                            viewModel = viewModel,
                            onDismiss = {
                                showSmartTxModal = false
                                editingTransaction = null
                            }
                        )
                    }

                    if (showReceiptScanSheet) {
                        ReceiptScanSheet(
                            accounts = uiState.accounts,
                            receiptState = receiptState,
                            language = uiState.prefs.language,
                            strings = strings,
                            defaultCurrencyCode = uiState.prefs.mainCurrencyCode,
                            onPickImageUri = { viewModel.analyzeReceiptUri(it) },
                            onSaveExpense = { title, amount, category, accountId, note ->
                                viewModel.addTransaction(
                                    title = title,
                                    amount = amount,
                                    type = TransactionType.EXPENSE,
                                    category = category,
                                    accountId = accountId,
                                    note = note
                                )
                            },
                            onSaveExpenseWithDate = { title, amount, category, accountId, note, timestamp ->
                                viewModel.addTransaction(
                                    title = title,
                                    amount = amount,
                                    type = TransactionType.EXPENSE,
                                    category = category,
                                    accountId = accountId,
                                    note = note,
                                    timestamp = timestamp
                                )
                            },
                            onSaveVoucherTransaction = { title, amount, type, category, accountId, note, timestamp ->
                                viewModel.addTransaction(
                                    title = title,
                                    amount = amount,
                                    type = type,
                                    category = category,
                                    accountId = accountId,
                                    note = note,
                                    timestamp = timestamp
                                )
                            },
                            onSaveVoucherWithSubcategory = { title, amount, type, category, subcat, accountId, note, timestamp ->
                                viewModel.addTransaction(
                                    title = title,
                                    amount = amount,
                                    type = type,
                                    category = category,
                                    accountId = accountId,
                                    subcategory = subcat,
                                    note = note,
                                    timestamp = timestamp
                                )
                            },
                            onExecuteTransfer = { fromId, toId, amount, note, timestamp ->
                                viewModel.transferFunds(
                                    fromAccountId = fromId,
                                    toAccountId = toId,
                                    amount = amount,
                                    note = note,
                                    timestamp = timestamp
                                )
                            },
                            managedCategoryOverrides = uiState.prefs.managedCategoryOverrides,
                            deletedCategoryIds = uiState.prefs.deletedCategoryIds,
                            categoryOrderExpense = uiState.prefs.categoryOrderExpense,
                            categoryOrderIncome = uiState.prefs.categoryOrderIncome,
                            categoryOrderTransfer = uiState.prefs.categoryOrderTransfer,
                            categorySortMode = uiState.prefs.categorySortMode,
                            transactions = uiState.transactions,
                            onAddCustomCategory = { item -> viewModel.upsertManagedCategory(item) },
                            onAddAccount = {
                                showReceiptScanSheet = false
                                viewModel.resetReceiptScan()
                                showAddAccountWizard = true
                            },
                            onDismiss = {
                                showReceiptScanSheet = false
                                viewModel.resetReceiptScan()
                            }
                        )
                    }

                    if (showVoiceEntrySheet) {
                        VoiceEntrySheet(
                            accounts = uiState.accounts,
                            voiceState = voiceState,
                            ttsState = ttsState,
                            language = uiState.prefs.language,
                            strings = strings,
                            onParseUtterance = { viewModel.parseVoiceEntry(it) },
                            onPlayBriefingTts = { viewModel.playFinancialBriefingTts() },
                            onStopTts = { viewModel.stopTtsPlayback() },
                            onSaveParsedTransaction = { title, amount, type, category, accountId ->
                                viewModel.addTransaction(
                                    title = title,
                                    amount = amount,
                                    type = type,
                                    category = category,
                                    accountId = accountId
                                )
                            },
                            onSaveParsedTransactionWithSubcategory = { title, amount, type, category, subcat, accountId, note ->
                                viewModel.addTransaction(
                                    title = title,
                                    amount = amount,
                                    type = type,
                                    category = category,
                                    accountId = accountId,
                                    subcategory = subcat,
                                    note = note
                                )
                            },
                            onDismiss = { showVoiceEntrySheet = false },
                            defaultCurrencyCode = uiState.prefs.secondaryCurrencyCode.ifBlank {
                                uiState.prefs.mainCurrencyCode
                            },
                            onExecuteTransfer = { fromId, toId, amount, note ->
                                viewModel.transferFunds(
                                    fromAccountId = fromId,
                                    toAccountId = toId,
                                    amount = amount,
                                    note = note
                                )
                            },
                            managedCategoryOverrides = uiState.prefs.managedCategoryOverrides,
                            deletedCategoryIds = uiState.prefs.deletedCategoryIds,
                            categoryOrderExpense = uiState.prefs.categoryOrderExpense,
                            categoryOrderIncome = uiState.prefs.categoryOrderIncome,
                            categoryOrderTransfer = uiState.prefs.categoryOrderTransfer,
                            categorySortMode = uiState.prefs.categorySortMode,
                            transactions = uiState.transactions,
                            onAddCustomCategory = { item -> viewModel.upsertManagedCategory(item) }
                        )
                    }

                    if (showAddAccountWizard) {
                        val activeEdit = editingAccount
                        AddAccountWizardSheet(
                            language = uiState.prefs.language,
                            strings = strings,
                            onDismiss = {
                                showAddAccountWizard = false
                                editingAccount = null
                            },
                            onSaveAccount = { saved ->
                                if (activeEdit != null) {
                                    viewModel.updateAccount(saved)
                                } else {
                                    viewModel.addAccount(saved)
                                }
                            },
                            defaultCurrencyCode = uiState.prefs.mainCurrencyCode,
                            secondaryCurrencyCode = uiState.prefs.secondaryCurrencyCode,
                            userCountryCode = uiState.prefs.userCountryCode,
                            marketSnapshot = marketSyncState.snapshot,
                            existingAccount = activeEdit
                        )
                    }

                    if (showGlobalSearch) {
                        GlobalSearchSheet(
                            accounts = uiState.accounts,
                            transactions = uiState.transactions,
                            language = uiState.prefs.language,
                            strings = strings,
                            onOpenAccountList = { viewModel.openAccountsScreen() },
                            onDismiss = { showGlobalSearch = false },
                            prefs = uiState.prefs,
                            loans = uiState.loans
                        )
                    }

                    if (showNotifications) {
                        NotificationsSheet(
                            alerts = uiState.smartAlerts,
                            strings = strings,
                            language = uiState.prefs.language,
                            onSelectActionRoute = { route ->
                                navigateNotificationRoute(route)
                            },
                            onClearHistory = { viewModel.clearNotificationHistory() },
                            onDismiss = { showNotifications = false }
                        )
                    }

                    if (showProfileBudgetDialog) {
                        val activeCurrenciesForDialog = uiState.activeCurrencyCodes.ifEmpty {
                            buildList {
                                add(uiState.prefs.mainCurrency.code)
                                uiState.prefs.secondaryCurrency?.code?.let { add(it) }
                            }
                        }
                        val budgetsForDialog = activeCurrenciesForDialog.associateWith { code ->
                            uiState.prefs.monthlyBudgetFor(code)
                        }
                        EditProfileBudgetDialog(
                            currentName = uiState.prefs.userName.ifBlank { strings.profileDetails.guestUserFallback },
                            activeCurrencyCodes = activeCurrenciesForDialog,
                            currentBudgetsByCurrency = budgetsForDialog,
                            strings = strings,
                            onDismiss = { showProfileBudgetDialog = false },
                            onSave = { name, budgetsByCurrency ->
                                viewModel.updateProfileAndCurrencyBudgets(name, budgetsByCurrency)
                            }
                        )
                    }

                    if (logoutGuardState.isSyncingBeforeLogout) {
                        val logoutLang = remember(uiState.prefs.language, uiState.prefs.hasExplicitLanguage) {
                            NotificationBatch1Strings.resolveLanguage(
                                appLanguage = uiState.prefs.language,
                                hasExplicitAppLanguage = uiState.prefs.hasExplicitLanguage
                            )
                        }
                        val logoutStrings = remember(logoutLang) {
                            NotificationBatch1Strings.forLanguage(logoutLang)
                        }
                        val isLogoutBn = logoutLang.isBangla
                        val pendingBreakdownText = remember(logoutGuardState.pendingSummary, isLogoutBn) {
                            logoutGuardState.pendingSummary.formatBreakdown(isBangla = isLogoutBn)
                        }
                        AlertDialog(
                            onDismissRequest = {},
                            modifier = Modifier.testTag("logout_sync_progress_dialog"),
                            title = {
                                Text(text = logoutStrings.logoutSyncingTitle)
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.5.dp
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = logoutGuardState.progressMessage
                                                    .ifBlank { logoutStrings.logoutSyncingBody },
                                                modifier = Modifier.testTag("logout_sync_progress_stage")
                                            )
                                            if (logoutGuardState.maxAttempts > 1) {
                                                Text(
                                                    text = "Attempt ${logoutGuardState.currentAttempt}/${logoutGuardState.maxAttempts}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = pendingBreakdownText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            confirmButton = {}
                        )
                    } else if (logoutGuardState.showWarningDialog) {
                        val logoutLang = remember(uiState.prefs.language, uiState.prefs.hasExplicitLanguage) {
                            NotificationBatch1Strings.resolveLanguage(
                                appLanguage = uiState.prefs.language,
                                hasExplicitAppLanguage = uiState.prefs.hasExplicitLanguage
                            )
                        }
                        val logoutStrings = remember(logoutLang) {
                            NotificationBatch1Strings.forLanguage(logoutLang)
                        }
                        val isLogoutBn = logoutLang.isBangla
                        val titleText = if (logoutGuardState.isOfflineReason) {
                            logoutStrings.logoutOfflineTitle
                        } else {
                            logoutStrings.logoutSyncIncompleteTitle
                        }
                        val bodyText = if (logoutGuardState.isOfflineReason) {
                            logoutStrings.logoutOfflineBody
                        } else {
                            logoutStrings.logoutSyncIncompleteBody
                        }
                        val pendingBreakdownText = remember(logoutGuardState.pendingSummary, isLogoutBn) {
                            logoutGuardState.pendingSummary.formatBreakdown(isBangla = isLogoutBn)
                        }
                        val realErrorText = logoutGuardState.retryFeedbackMessage
                            .ifBlank { logoutGuardState.errorDetail }
                            .trim()
                        val failedItems = logoutGuardState.failedItems
                        var isReauthenticatingForLogout by remember { mutableStateOf(false) }
                        AlertDialog(
                            onDismissRequest = {
                                if (!isReauthenticatingForLogout) viewModel.dismissLogoutWarning()
                            },
                            modifier = Modifier.testTag("logout_sync_warning_dialog"),
                            title = { Text(text = titleText) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(text = bodyText)
                                    Text(
                                        text = pendingBreakdownText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.testTag("logout_sync_pending_summary")
                                    )
                                    if (failedItems.isNotEmpty()) {
                                        val visibleItems = failedItems.take(4)
                                        val remaining = failedItems.size - visibleItems.size
                                        val failedText = buildString {
                                            append(visibleItems.joinToString("\n") { "• $it" })
                                            if (remaining > 0) {
                                                append("\n(+$remaining more failed)")
                                            }
                                        }
                                        Text(
                                            text = failedText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.testTag("logout_sync_failed_items")
                                        )
                                    } else if (realErrorText.isNotBlank()) {
                                        Text(
                                            text = realErrorText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.testTag("logout_sync_error_detail")
                                        )
                                    }
                                    if (failedItems.isNotEmpty() && logoutGuardState.retryFeedbackMessage.isNotBlank()) {
                                        Text(
                                            text = logoutGuardState.retryFeedbackMessage,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.testTag("logout_sync_error_detail")
                                        )
                                    }
                                }
                            },
                            confirmButton = {
                                Button(
                                    enabled = !isReauthenticatingForLogout,
                                    onClick = {
                                        if (logoutGuardState.isAuthSessionMissing) {
                                            isReauthenticatingForLogout = true
                                            appScope.launch {
                                                val outcome = GoogleAuthManager.signInWithGoogle(toastContext)
                                                isReauthenticatingForLogout = false
                                                when (outcome) {
                                                    is GoogleSignInOutcome.Success -> {
                                                        viewModel.recoverGoogleSessionAndRetryLogout(outcome.profile)
                                                    }
                                                    is GoogleSignInOutcome.Cancelled -> {
                                                        viewModel.reportLogoutRetryAuthError(strings.googleSignInCancelled)
                                                    }
                                                    is GoogleSignInOutcome.Error -> {
                                                        val errText = outcome.rawMessage.ifBlank {
                                                            GoogleAuthManager.friendlyErrorMessage(
                                                                outcome.reason,
                                                                uiState.prefs.language
                                                            )
                                                        }
                                                        viewModel.reportLogoutRetryAuthError(errText)
                                                    }
                                                }
                                            }
                                        } else {
                                            viewModel.retryLogoutAfterSync()
                                        }
                                    },
                                    modifier = Modifier.testTag("logout_sync_retry_button")
                                ) {
                                    if (isReauthenticatingForLogout) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Text(text = logoutStrings.logoutRetrySyncButton)
                                    }
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    enabled = !isReauthenticatingForLogout,
                                    onClick = { viewModel.dismissLogoutWarning() },
                                    modifier = Modifier.testTag("logout_sync_cancel_button")
                                ) {
                                    Text(text = logoutStrings.logoutCancelButton)
                                }
                            }
                        )
                    } else if (syncStatusDialogState.visible) {
                        val syncLang = remember(uiState.prefs.language, uiState.prefs.hasExplicitLanguage) {
                            NotificationBatch1Strings.resolveLanguage(
                                appLanguage = uiState.prefs.language,
                                hasExplicitAppLanguage = uiState.prefs.hasExplicitLanguage
                            )
                        }
                        val syncStrings = remember(syncLang) {
                            NotificationBatch1Strings.forLanguage(syncLang)
                        }
                        val isSyncBn = syncLang.isBangla
                        val pendingBreakdownText = remember(syncStatusDialogState.pendingSummary, isSyncBn) {
                            syncStatusDialogState.pendingSummary.formatBreakdown(isBangla = isSyncBn)
                        }
                        var isReauthenticatingForSync by remember { mutableStateOf(false) }
                        AlertDialog(
                            onDismissRequest = {
                                if (!syncStatusDialogState.isSyncing && !isReauthenticatingForSync) {
                                    viewModel.dismissSyncStatusDialog()
                                }
                            },
                            modifier = Modifier.testTag("sync_status_dialog"),
                            title = {
                                Text(
                                    text = when {
                                        syncStatusDialogState.isSyncing -> syncStrings.logoutSyncingTitle
                                        syncStatusDialogState.syncSucceeded ->
                                            if (isSyncBn) "ক্লাউড সিঙ্ক সম্পন্ন" else "Cloud Sync Complete"
                                        else -> syncStrings.syncProblemNotifTitle
                                    }
                                )
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (syncStatusDialogState.isSyncing) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(22.dp),
                                                strokeWidth = 2.5.dp
                                            )
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = syncStatusDialogState.progressMessage
                                                        .ifBlank { syncStrings.logoutSyncingBody },
                                                    modifier = Modifier.testTag("sync_status_progress_stage")
                                                )
                                                if (syncStatusDialogState.maxAttempts > 1) {
                                                    Text(
                                                        text = "Attempt ${syncStatusDialogState.currentAttempt}/${syncStatusDialogState.maxAttempts}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    } else if (syncStatusDialogState.syncSucceeded) {
                                        Text(
                                            text = if (isSyncBn) {
                                                "আপনার সব ডেটা ক্লাউডে নিরাপদে সিঙ্ক হয়েছে।"
                                            } else {
                                                "All your data is confirmed synced to the cloud."
                                            },
                                            modifier = Modifier.testTag("sync_status_success_text")
                                        )
                                    } else {
                                        Text(text = syncStrings.syncProblemNotifBody)
                                        Text(
                                            text = pendingBreakdownText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.testTag("sync_status_pending_summary")
                                        )
                                        if (syncStatusDialogState.failedItems.isNotEmpty()) {
                                            val visibleItems = syncStatusDialogState.failedItems.take(4)
                                            val remaining = syncStatusDialogState.failedItems.size - visibleItems.size
                                            val failedText = buildString {
                                                append(visibleItems.joinToString("\n") { "• $it" })
                                                if (remaining > 0) {
                                                    append("\n(+$remaining more failed)")
                                                }
                                            }
                                            Text(
                                                text = failedText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.testTag("sync_status_failed_items")
                                            )
                                        } else if (syncStatusDialogState.errorDetail.isNotBlank()) {
                                            Text(
                                                text = syncStatusDialogState.errorDetail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.testTag("sync_status_error_detail")
                                            )
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                if (!syncStatusDialogState.isSyncing && !syncStatusDialogState.syncSucceeded) {
                                    Button(
                                        enabled = !isReauthenticatingForSync,
                                        onClick = {
                                            if (syncStatusDialogState.isAuthSessionMissing) {
                                                isReauthenticatingForSync = true
                                                appScope.launch {
                                                    val outcome = GoogleAuthManager.signInWithGoogle(toastContext)
                                                    isReauthenticatingForSync = false
                                                    when (outcome) {
                                                        is GoogleSignInOutcome.Success -> {
                                                            viewModel.recoverGoogleSessionAndRetrySyncDialog(outcome.profile)
                                                        }
                                                        is GoogleSignInOutcome.Cancelled -> {
                                                            viewModel.reportSyncDialogAuthError(strings.googleSignInCancelled)
                                                        }
                                                        is GoogleSignInOutcome.Error -> {
                                                            val errText = outcome.rawMessage.ifBlank {
                                                                GoogleAuthManager.friendlyErrorMessage(
                                                                    outcome.reason,
                                                                    uiState.prefs.language
                                                                )
                                                            }
                                                            viewModel.reportSyncDialogAuthError(errText)
                                                        }
                                                    }
                                                }
                                            } else {
                                                viewModel.retrySyncFromDialog()
                                            }
                                        },
                                        modifier = Modifier.testTag("sync_status_retry_button")
                                    ) {
                                        if (isReauthenticatingForSync) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Text(text = syncStrings.logoutRetrySyncButton)
                                        }
                                    }
                                } else if (syncStatusDialogState.syncSucceeded) {
                                    Button(
                                        onClick = { viewModel.dismissSyncStatusDialog() },
                                        modifier = Modifier.testTag("sync_status_done_button")
                                    ) {
                                        Text(text = if (isSyncBn) "ঠিক আছে" else "Done")
                                    }
                                }
                            },
                            dismissButton = {
                                if (!syncStatusDialogState.isSyncing && !syncStatusDialogState.syncSucceeded) {
                                    TextButton(
                                        enabled = !isReauthenticatingForSync,
                                        onClick = { viewModel.dismissSyncStatusDialog() },
                                        modifier = Modifier.testTag("sync_status_close_button")
                                    ) {
                                        Text(text = syncStrings.logoutCancelButton)
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
        }
        val updateInfo = appUpdateState.availableUpdate
        if (updateInfo != null && rootScreenKey != "splash" && rootScreenKey != "lock") {
            val updateLang = remember(uiState.prefs.language, uiState.prefs.hasExplicitLanguage) {
                AppUpdateStrings.resolveLanguage(
                    appLanguage = uiState.prefs.language,
                    hasExplicitAppLanguage = uiState.prefs.hasExplicitLanguage
                )
            }
            val updateStrings = remember(updateLang) {
                AppUpdateStrings.forLanguage(updateLang)
            }
            val formattedVersion = if (updateInfo.versionName.startsWith("v", ignoreCase = true)) {
                updateInfo.versionName
            } else {
                "v${updateInfo.versionName}"
            }
            val notesText = updateInfo.localizedNotes(updateLang)
            CompositionLocalProvider(
                LocalLayoutDirection provides if (updateLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                AlertDialog(
                    onDismissRequest = {
                        if (!appUpdateState.isForceUpdate) {
                            viewModel.dismissAppUpdateDialogOnly()
                        }
                    },
                    properties = DialogProperties(
                        dismissOnBackPress = !appUpdateState.isForceUpdate,
                        dismissOnClickOutside = !appUpdateState.isForceUpdate
                    ),
                    modifier = Modifier.testTag("app_update_available_dialog"),
                    title = {
                        Text(text = updateStrings.dialogTitle)
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = updateStrings.formatNewVersion(formattedVersion),
                                style = MaterialTheme.typography.titleSmall
                            )
                            if (notesText.isNotBlank()) {
                                Text(
                                    text = notesText,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                AppUpdateManager.openUpdateUrlInBrowser(context, updateInfo)
                                viewModel.onAppUpdateActionClicked()
                            },
                            modifier = Modifier.testTag("app_update_now_button")
                        ) {
                            Text(text = updateStrings.updateNowButton)
                        }
                    },
                    dismissButton = if (appUpdateState.isForceUpdate) {
                        null
                    } else {
                        {
                            TextButton(
                                onClick = { viewModel.dismissAppUpdateForLater() },
                                modifier = Modifier.testTag("app_update_later_button")
                            ) {
                                Text(text = updateStrings.laterButton)
                            }
                        }
                    }
                )
            }
        }
        }
        }
        }
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

@Composable
private fun SmartTransactionModalHost(
    uiState: com.example.ui.viewmodel.MainUiState,
    marketSnapshot: com.example.data.market.MarketSnapshot,
    strings: com.example.localization.AppStrings,
    activeEditTx: com.example.data.local.TransactionEntity?,
    initialMode: TransactionType,
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    SmartTransactionModal(
        accounts = uiState.accounts,
        initialMode = activeEditTx?.type ?: initialMode,
        defaultAccountId = uiState.prefs.defaultAccountId,
        autoOpenKeypad = uiState.prefs.autoOpenKeypad,
        enableSubcategories = uiState.prefs.enableSubcategories,
        hapticEnabled = uiState.prefs.hapticFeedbackEnabled,
        language = uiState.prefs.language,
        strings = strings,
        onDismiss = onDismiss,
        onSaveExpenseOrIncome = { title, amount, type, category, subcat, accountId, note, timestamp ->
            if (activeEditTx != null) {
                viewModel.updateTransaction(
                    transactionId = activeEditTx.id,
                    title = title,
                    amount = amount,
                    type = type,
                    category = category,
                    accountId = accountId,
                    subcategory = subcat,
                    note = note,
                    timestamp = timestamp
                )
            } else {
                viewModel.addTransaction(
                    title = title,
                    amount = amount,
                    type = type,
                    category = category,
                    accountId = accountId,
                    subcategory = subcat,
                    note = note,
                    timestamp = timestamp
                )
            }
        },
        onExecuteTransfer = { fromId, toId, amount, note, timestamp ->
            if (activeEditTx != null) {
                viewModel.updateTransferTransaction(
                    transactionId = activeEditTx.id,
                    fromAccountId = fromId,
                    toAccountId = toId,
                    amount = amount,
                    note = note,
                    timestamp = timestamp
                )
            } else {
                viewModel.transferFunds(
                    fromAccountId = fromId,
                    toAccountId = toId,
                    amount = amount,
                    note = note,
                    timestamp = timestamp
                )
            }
        },
        onExecuteTransferWithRate = { fromId, toId, amount, note, timestamp, customRate ->
            if (activeEditTx != null) {
                viewModel.updateTransferTransaction(
                    transactionId = activeEditTx.id,
                    fromAccountId = fromId,
                    toAccountId = toId,
                    amount = amount,
                    note = note,
                    timestamp = timestamp,
                    customConversionRate = customRate
                )
            } else {
                viewModel.transferFunds(
                    fromAccountId = fromId,
                    toAccountId = toId,
                    amount = amount,
                    note = note,
                    timestamp = timestamp,
                    customConversionRate = customRate
                )
            }
        },
        onExecuteTransferWithAdjustment = { fromId, toId, amount, note, timestamp, customRate, adjPct, fixedAdj ->
            if (activeEditTx != null) {
                viewModel.updateTransferTransaction(
                    transactionId = activeEditTx.id,
                    fromAccountId = fromId,
                    toAccountId = toId,
                    amount = amount,
                    note = note,
                    timestamp = timestamp,
                    customConversionRate = customRate,
                    adjustmentPercent = adjPct,
                    fixedAdjustmentAmount = fixedAdj
                )
            } else {
                viewModel.transferFunds(
                    fromAccountId = fromId,
                    toAccountId = toId,
                    amount = amount,
                    note = note,
                    timestamp = timestamp,
                    customConversionRate = customRate,
                    adjustmentPercent = adjPct,
                    fixedAdjustmentAmount = fixedAdj
                )
            }
        },
        userCountryCode = uiState.prefs.userCountryCode,
        defaultCurrencyCode = uiState.prefs.mainCurrencyCode,
        marketSnapshot = marketSnapshot,
        managedCategoryOverrides = uiState.prefs.managedCategoryOverrides,
        deletedCategoryIds = uiState.prefs.deletedCategoryIds,
        categoryOrderExpense = uiState.prefs.categoryOrderExpense,
        categoryOrderIncome = uiState.prefs.categoryOrderIncome,
        categoryOrderTransfer = uiState.prefs.categoryOrderTransfer,
        categorySortMode = uiState.prefs.categorySortMode,
        transactions = uiState.transactions,
        onAddCustomCategory = { item -> viewModel.upsertManagedCategory(item) },
        editingTransaction = activeEditTx,
        onCreateLoanInstallmentPlan = { req ->
            viewModel.createLoanInstallmentPlan(
                lenderName = req.lenderName,
                amountReceived = req.amountReceived,
                totalPayable = req.totalPayable,
                monthlyInstallment = req.monthlyInstallment,
                totalInstallments = req.totalInstallments,
                dueDateMillis = req.dueDateMillis,
                receivingWalletId = req.receivingWalletId,
                directToSeller = req.directToSeller,
                currencyCode = req.currencyCode,
                loanSubcategoryKey = req.loanSubcategoryKey,
                expenseSubcategoryKey = req.expenseSubcategoryKey,
                userNote = req.userNote,
                timestamp = req.timestamp
            )
        },
        onExecuteRemittanceTransfer = { req ->
            viewModel.executeRemittanceTransfer(
                fromAccountId = req.fromAccountId,
                toAccountId = req.toAccountId,
                principalAmount = req.principalAmount,
                conversionRate = req.conversionRate,
                destCurrencyCode = req.destCurrencyCode,
                channel = req.channel,
                subcategoryKey = req.subcategoryKey,
                subcategoryLabel = req.subcategoryLabel,
                transferFeeSourceCurrency = req.transferFeeSourceCurrency,
                incentiveActuallyReceived = req.incentiveActuallyReceived,
                manualOverride = req.manualOverride,
                note = req.note,
                timestamp = req.timestamp
            )
        }
    )
}
