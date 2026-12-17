package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.R
import com.example.core.AppUpdateUiState
import com.example.core.BiometricAuthFailureReason
import com.example.core.BiometricAuthHelper
import com.example.core.BiometricAvailability
import com.example.core.AppPermissionKind
import com.example.core.BiometricCapabilityInfo
import com.example.core.DevicePermissionsSnapshot
import com.example.core.DeviceTimeContext
import com.example.core.GoogleAccountProfile
import com.example.core.LocalRuntimeEnvironment
import com.example.core.HapticStyle
import com.example.core.LocalAppHaptics
import com.example.core.GoogleAuthManager
import com.example.core.GoogleSignInOutcome
import com.example.core.LocationRegionContext
import com.example.data.backup.DriveSyncUiState
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPrefs
import com.example.data.market.MarketSnapshot
import com.example.data.model.AppColourTheme
import com.example.data.model.AppCurrency
import com.example.data.model.AppThemeMode
import com.example.data.model.AuthMode
import com.example.data.model.CategorySortMode
import com.example.data.model.ExpenseCategory
import com.example.data.model.HomeLayoutStyle
import com.example.data.model.HomeSectionId
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.StartOfWeek
import com.example.data.model.TransactionType
import com.example.data.support.SupportCategoryId
import com.example.data.support.SupportQuickOption
import com.example.data.support.SupportUiState
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.AppUpdateStrings
import com.example.localization.BdtFormatter
import com.example.localization.NotificationBatch1Strings
import com.example.notifications.RecurringBillItem
import com.example.notifications.VoiceAlertHonorific
import com.example.notifications.VoiceAlertScriptBuilder
import com.example.ui.components.AppCurrencyPickerSheet
import com.example.ui.components.BuiltInPresetAvatars
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.CrystalCard
import com.example.ui.components.GoogleGLogo
import com.example.ui.components.PresetAvatarOption
import com.example.ui.components.UserProfileAvatar
import com.example.ui.theme.LocalCrystalColors
import com.example.ui.viewmodel.BackupMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SettingsSubPage {
    MAIN,
    DETAILED_PROFILE,
    GENERAL_CUSTOMIZATION,
    FINANCIAL_ALERTS,
    WALLET_CURRENCY_DATA,
    DATE_TIME,
    SECURITY_SYSTEM,
    THEME_CUSTOMIZATION,
    LANGUAGE,
    BACKUP_RESTORE,
    CATEGORIES,
    CUSTOMER_SUPPORT,
    ABOUT
}

@Composable
fun SettingsScreen(
    prefs: UserPrefs,
    accounts: List<AccountEntity>,
    backupStatus: BackupMessage?,
    strings: AppStrings,
    onBack: () -> Unit,
    onEditProfileBudget: () -> Unit,
    onLinkGoogleProfile: (GoogleAccountProfile) -> Unit,
    onUnlinkGoogleAccount: () -> Unit,
    onOpenAccounts: () -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetEnableSubcategories: (Boolean) -> Unit,
    onSetAutoOpenKeypad: (Boolean) -> Unit,
    onSetDefaultAccount: (Long) -> Unit,
    onSetStartOfWeek: (StartOfWeek) -> Unit,
    onSetHapticFeedback: (Boolean) -> Unit,
    onSetNotifications: (budget: Boolean, credit: Boolean, loan: Boolean) -> Unit,
    onUpdateDashboardLayout: (HomeLayoutStyle, List<HomeSectionId>, Set<HomeSectionId>) -> Unit,
    onSetAppLock: (enabled: Boolean, pin: String) -> Unit,
    onSetupAppCredentialWithQuestions: ((
        credential: String,
        mode: com.example.core.AppCredentialMode,
        childhoodNickname: String,
        favouritePerson: String,
        favouritePlace: String
    ) -> Unit)? = null,
    onSetBiometricUnlock: (Boolean) -> Unit,
    onLockNow: () -> Unit,
    onExportJson: (android.net.Uri) -> Unit,
    onExportCsv: (android.net.Uri) -> Unit,
    onRestoreJson: (android.net.Uri) -> Unit,
    onClearBackupStatus: () -> Unit,
    onUpdateDisplayName: (String) -> Unit = {},
    onPickGuestAvatar: (Uri) -> Unit = {},
    onSelectPresetAvatar: (String) -> Unit = {},
    onClearGuestAvatar: () -> Unit = {},
    resolvedDarkTheme: Boolean = prefs.isDarkTheme,
    onSetThemeMode: (AppThemeMode) -> Unit = { mode ->
        if (mode != AppThemeMode.AUTO) onSetDarkTheme(mode == AppThemeMode.DARK)
    },
    onSetColourTheme: (AppColourTheme) -> Unit = {},
    onSetCustomThemeColor: (Long) -> Unit = {},
    onExportSampleTemplate: (android.net.Uri) -> Unit = {},
    onDeleteAllFinancialData: () -> Unit = {},
    onUpdateCategoryOrder: (TransactionType, List<String>) -> Unit = { _, _ -> },
    transactions: List<TransactionEntity> = emptyList(),
    onSetCategorySortMode: (CategorySortMode) -> Unit = {},
    onUpsertManagedCategory: (ManagedCategoryItem) -> Unit = {},
    onDeleteManagedCategory: (String, Boolean) -> Unit = { _, _ -> },
    onResetCategoriesToDefault: () -> Unit = {},
    biometricCapabilityOverride: BiometricCapabilityInfo? = null,
    biometricVerifyOverride: ((onSucceeded: () -> Unit, onFailure: (BiometricAuthFailureReason, String) -> Unit) -> Unit)? = null,
    deviceTimeContext: DeviceTimeContext = DeviceTimeContext.current(),
    onRefreshSystemTime: () -> Unit = {},
    permissionsOverride: DevicePermissionsSnapshot? = null,
    locationContextOverride: LocationRegionContext? = null,
    onRequestPermissionOverride: ((AppPermissionKind) -> Unit)? = null,
    supportState: SupportUiState = SupportUiState(),
    onEnsureSupportInitialized: () -> Unit = {},
    onSelectSupportCategory: (SupportCategoryId?) -> Unit = {},
    onSelectSupportQuickOption: (SupportQuickOption) -> Unit = {},
    onSendSupportMessage: (String) -> Unit = {},
    onRequestLiveCareAfterTroubleshooting: () -> Unit = {},
    onResetSupportChat: () -> Unit = {},
    marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference(),
    onSetUserCountry: (String) -> Unit = {},
    onSetMainCurrency: (String) -> Unit = {},
    onSetSecondaryCurrency: (String) -> Unit = {},
    onLogOut: () -> Unit = {},
    onSetDailyReminder: (enabled: Boolean, hour: Int, minute: Int) -> Unit = { _, _, _ -> },
    onSetLoanDayBefore: (enabled: Boolean) -> Unit = {},
    onSetLoanReminderTime: (hour: Int, minute: Int) -> Unit = { _, _ -> },
    onSetHighSpendAlert: (enabled: Boolean) -> Unit = {},
    onSetVoiceAlertEnabled: (Boolean) -> Unit = {},
    onSetVoiceAlertHonorific: (VoiceAlertHonorific) -> Unit = {},
    onNotificationPermissionChanged: (Boolean) -> Unit = {},
    onShareBackupJson: ((File) -> Unit) -> Unit = {},
    driveSyncState: DriveSyncUiState = DriveSyncUiState(),
    onSyncDriveNow: (() -> Unit)? = null,
    onRestoreFromDrive: () -> Unit = {},
    onGrantDriveAccess: () -> Unit = {},
    appUpdateState: AppUpdateUiState = AppUpdateUiState(),
    onCheckForUpdates: () -> Unit = {},
    onSetAppUpdateNotif: (Boolean) -> Unit = {},
    onSetRecurringBillNotif: (Boolean) -> Unit = {},
    onSetCategoryBudgetNotif: (Boolean) -> Unit = {},
    onSetSyncProblemNotif: (Boolean) -> Unit = {},
    onSetUnusualSpendNotif: (Boolean) -> Unit = {},
    onSetLowWalletBalanceNotif: (Boolean) -> Unit = {},
    onSetLowWalletBalanceThreshold: (Double) -> Unit = {},
    onSetSavingsGoalNotif: (Boolean) -> Unit = {},
    onSetPeriodicSummaryNotif: (Boolean) -> Unit = {},
    onSetBackupNotif: (Boolean) -> Unit = {},
    onUpsertRecurringBill: (RecurringBillItem) -> Unit = {},
    onDeleteRecurringBill: (String) -> Unit = {},
    requestedOpenRecurringBills: Boolean = false,
    onConsumeOpenRecurringBills: () -> Unit = {},
    requestedOpenSyncSettings: Boolean = false,
    onConsumeOpenSyncSettings: () -> Unit = {},
    requestedOpenBackupRestore: Boolean = false,
    onConsumeOpenBackupRestore: () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val crystal = LocalCrystalColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val lang = prefs.language
    val dateStamp = remember(deviceTimeContext.dayKey) {
        SimpleDateFormat("yyyyMMdd", Locale.US).apply {
            timeZone = deviceTimeContext.timeZone
        }.format(Date(deviceTimeContext.epochMillis))
    }
    var biometricCapability by remember(context, biometricCapabilityOverride) {
        mutableStateOf(biometricCapabilityOverride ?: BiometricAuthHelper.inspectCapabilities(context))
    }
    val biometricAvailability = biometricCapability.availability
    var biometricFeedback by remember { mutableStateOf<String?>(null) }
    var biometricFeedbackIsError by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, context, biometricCapabilityOverride) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && biometricCapabilityOverride == null) {
                biometricCapability = BiometricAuthHelper.inspectCapabilities(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var showDashboardCustomizer by remember { mutableStateOf(false) }
    var showWeekStartSheet by remember { mutableStateOf(false) }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var isGoogleSignInLoading by remember { mutableStateOf(false) }
    var googleNotice by remember { mutableStateOf<String?>(null) }

    var showAvatarSheet by remember { mutableStateOf(false) }
    var activeSubPage by rememberSaveable { mutableStateOf(SettingsSubPage.MAIN) }
    var parentSectionPage by rememberSaveable { mutableStateOf(SettingsSubPage.MAIN) }
    var activeAlertDetail by rememberSaveable { mutableStateOf<FinancialAlertDetail?>(null) }

    LaunchedEffect(requestedOpenRecurringBills, requestedOpenSyncSettings, requestedOpenBackupRestore) {
        when {
            requestedOpenRecurringBills -> {
                activeSubPage = SettingsSubPage.FINANCIAL_ALERTS
                activeAlertDetail = FinancialAlertDetail.RECURRING_BILLS
                onConsumeOpenRecurringBills()
            }
            requestedOpenSyncSettings -> {
                parentSectionPage = SettingsSubPage.MAIN
                activeSubPage = SettingsSubPage.BACKUP_RESTORE
                onConsumeOpenSyncSettings()
            }
            requestedOpenBackupRestore -> {
                parentSectionPage = SettingsSubPage.MAIN
                activeSubPage = SettingsSubPage.BACKUP_RESTORE
                onConsumeOpenBackupRestore()
            }
        }
    }

    fun triggerGoogleLink() {
        if (isGoogleSignInLoading) return
        googleNotice = null
        scope.launch {
            isGoogleSignInLoading = true
            when (val outcome = GoogleAuthManager.signInWithGoogle(context)) {
                is GoogleSignInOutcome.Success -> {
                    isGoogleSignInLoading = false
                    onLinkGoogleProfile(outcome.profile)
                }

                is GoogleSignInOutcome.Cancelled -> {
                    isGoogleSignInLoading = false
                    googleNotice = strings.googleSignInCancelled
                }

                is GoogleSignInOutcome.Error -> {
                    isGoogleSignInLoading = false
                    googleNotice = GoogleAuthManager.friendlyErrorMessage(outcome.reason, prefs.language)
                }
            }
        }
    }

    // Play-compliant zero-permission Storage Access Framework launchers
    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(onExportJson) }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let(onExportCsv) }

    val restoreJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onRestoreJson) }

    val exportTemplateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let(onExportSampleTemplate) }

    AnimatedContent(
        targetState = activeSubPage,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "settingsSubPageTransition"
    ) { subPage ->
        when (subPage) {
            SettingsSubPage.DETAILED_PROFILE -> {
                DetailedProfileSubPage(
                    prefs = prefs,
                    strings = strings,
                    isGoogleSignInLoading = isGoogleSignInLoading,
                    googleNotice = googleNotice,
                    marketSnapshot = marketSnapshot,
                    onBack = { activeSubPage = SettingsSubPage.MAIN },
                    onOpenAvatarSelector = { showAvatarSheet = true },
                    onUpdateDisplayName = onUpdateDisplayName,
                    onTriggerGoogleSignIn = { triggerGoogleLink() },
                    onUnlinkGoogleAccount = {
                        googleNotice = null
                        onUnlinkGoogleAccount()
                    },
                    onOpenBackupRestore = {
                        parentSectionPage = SettingsSubPage.DETAILED_PROFILE
                        activeSubPage = SettingsSubPage.BACKUP_RESTORE
                    },
                    onSetUserCountry = onSetUserCountry,
                    onSetMainCurrency = onSetMainCurrency,
                    onSetSecondaryCurrency = onSetSecondaryCurrency,
                    onLogOut = onLogOut
                )
            }

            SettingsSubPage.GENERAL_CUSTOMIZATION -> {
                val refined = strings.settingsRefinement
                val modeDisplayLabel = when (prefs.themeMode) {
                    AppThemeMode.AUTO -> "Auto"
                    AppThemeMode.LIGHT -> "Light"
                    AppThemeMode.DARK -> "Dark"
                }
                val activeLanguageDisplay = when (prefs.language) {
                    AppLanguage.BN -> refined.languageActiveBangla
                    AppLanguage.EN -> refined.languageActiveEnglish
                    else -> "${prefs.language.nativeName} · ${prefs.language.englishName}"
                }
                SettingsSectionSubPageScaffold(
                    title = strings.settingsCustomization,
                    icon = Icons.Filled.Tune,
                    closeDescription = strings.close,
                    sectionTag = "settings_section_page_general",
                    onBack = { activeSubPage = SettingsSubPage.MAIN }
                ) {
                    CrystalCard(
                        modifier = Modifier.fillMaxWidth(),
                        elevated = true
                    ) {
                        SettingsNavTile(
                            title = strings.themeSettings.themeTileTitle,
                            subtitle = "${prefs.colourTheme.label(lang)} · $modeDisplayLabel",
                            icon = Icons.Filled.Palette,
                            testTag = "settings_theme_tile",
                            onClick = {
                                parentSectionPage = SettingsSubPage.GENERAL_CUSTOMIZATION
                                activeSubPage = SettingsSubPage.THEME_CUSTOMIZATION
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        SettingsNavTile(
                            title = refined.languageTileTitle,
                            subtitle = activeLanguageDisplay,
                            icon = Icons.Filled.Translate,
                            testTag = "settings_language_tile",
                            onClick = {
                                parentSectionPage = SettingsSubPage.GENERAL_CUSTOMIZATION
                                activeSubPage = SettingsSubPage.LANGUAGE
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        SettingsNavTile(
                            title = strings.customizeDashboard,
                            subtitle = refined.customizeHomeSubtitle,
                            icon = Icons.Filled.DashboardCustomize,
                            testTag = "customize_home_button",
                            onClick = { showDashboardCustomizer = true }
                        )
                    }
                }
            }

            SettingsSubPage.FINANCIAL_ALERTS -> {
                val isBnLang = lang == AppLanguage.BN
                val resolvedNotifLang = remember(prefs.language, prefs.hasExplicitLanguage) {
                    NotificationBatch1Strings.resolveLanguage(
                        appLanguage = prefs.language,
                        hasExplicitAppLanguage = prefs.hasExplicitLanguage
                    )
                }
                val batch1Strings = remember(resolvedNotifLang) {
                    NotificationBatch1Strings.forLanguage(resolvedNotifLang)
                }
                val alertsHeaderTitle = when (activeAlertDetail) {
                    null -> strings.settingsRefinement.financialAlertsGroupTitle
                    FinancialAlertDetail.VOICE_ALERT -> VoiceAlertScriptBuilder.featureTitle(lang)
                    FinancialAlertDetail.DAILY_REMINDER -> if (isBnLang) {
                        "দৈনন্দিন হিসাব যোগ করার রিমাইন্ডার"
                    } else {
                        "Daily Expense & Income Reminder"
                    }
                    FinancialAlertDetail.DUES_REMINDER -> strings.notifLoanReminders
                    FinancialAlertDetail.RECURRING_BILLS -> batch1Strings.recurringBillSettingTitle
                }
                val alertsHeaderIcon = when (activeAlertDetail) {
                    null -> Icons.Filled.NotificationsActive
                    FinancialAlertDetail.VOICE_ALERT -> Icons.Filled.RecordVoiceOver
                    FinancialAlertDetail.DAILY_REMINDER -> Icons.Filled.Alarm
                    FinancialAlertDetail.DUES_REMINDER -> Icons.AutoMirrored.Filled.EventNote
                    FinancialAlertDetail.RECURRING_BILLS -> Icons.Filled.Repeat
                }
                SettingsSectionSubPageScaffold(
                    title = alertsHeaderTitle,
                    icon = alertsHeaderIcon,
                    closeDescription = strings.close,
                    sectionTag = "settings_section_page_alerts",
                    onBack = {
                        if (activeAlertDetail != null) {
                            activeAlertDetail = null
                        } else {
                            activeSubPage = SettingsSubPage.MAIN
                        }
                    }
                ) {
                    CrystalCard(
                        modifier = Modifier.fillMaxWidth(),
                        elevated = true
                    ) {
                        NotificationSettingsSection(
                            prefs = prefs,
                            strings = strings,
                            deviceTimeContext = deviceTimeContext,
                            onSetNotifications = onSetNotifications,
                            onSetDailyReminder = onSetDailyReminder,
                            onSetLoanDayBefore = onSetLoanDayBefore,
                            onSetLoanReminderTime = onSetLoanReminderTime,
                            onSetHighSpendAlert = onSetHighSpendAlert,
                            onSetVoiceAlertEnabled = onSetVoiceAlertEnabled,
                            onSetVoiceAlertHonorific = onSetVoiceAlertHonorific,
                            onNotificationPermissionChanged = onNotificationPermissionChanged,
                            onSetAppUpdateNotif = onSetAppUpdateNotif,
                            onSetRecurringBillNotif = onSetRecurringBillNotif,
                            onSetCategoryBudgetNotif = onSetCategoryBudgetNotif,
                            onSetSyncProblemNotif = onSetSyncProblemNotif,
                            onSetUnusualSpendNotif = onSetUnusualSpendNotif,
                            onSetLowWalletBalanceNotif = onSetLowWalletBalanceNotif,
                            onSetLowWalletBalanceThreshold = onSetLowWalletBalanceThreshold,
                            onSetSavingsGoalNotif = onSetSavingsGoalNotif,
                            onSetPeriodicSummaryNotif = onSetPeriodicSummaryNotif,
                            onSetBackupNotif = onSetBackupNotif,
                            onUpsertRecurringBill = onUpsertRecurringBill,
                            onDeleteRecurringBill = onDeleteRecurringBill,
                            activeDetail = activeAlertDetail,
                            onActiveDetailChange = { activeAlertDetail = it }
                        )
                    }
                }
            }

            SettingsSubPage.WALLET_CURRENCY_DATA -> {
                val refined = strings.settingsRefinement
                SettingsSectionSubPageScaffold(
                    title = strings.settingsWalletCurrencyData,
                    icon = Icons.Filled.AccountBalanceWallet,
                    closeDescription = strings.close,
                    sectionTag = "settings_section_page_wallet_data",
                    onBack = { activeSubPage = SettingsSubPage.MAIN }
                ) {
                    CrystalCard(
                        modifier = Modifier.fillMaxWidth(),
                        elevated = true
                    ) {
                        SettingsNavTile(
                            title = strings.categoriesOverviewLabel,
                            subtitle = refined.categoriesSubtitle,
                            icon = Icons.Filled.Category,
                            testTag = "settings_categories_tile",
                            onClick = {
                                parentSectionPage = SettingsSubPage.WALLET_CURRENCY_DATA
                                activeSubPage = SettingsSubPage.CATEGORIES
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        SettingsNavTile(
                            title = "${strings.manageAccountsLabel} (${BdtFormatter.formatNumber(accounts.size, lang)})",
                            subtitle = refined.manageAccountsSubtitle,
                            icon = Icons.Filled.AccountBalanceWallet,
                            testTag = "settings_manage_accounts_tile",
                            onClick = onOpenAccounts
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        SettingsNavTile(
                            title = strings.backupRestore.tileTitle,
                            subtitle = strings.backupRestore.tileSubtitle,
                            icon = Icons.Filled.Sync,
                            testTag = "settings_backup_restore_tile",
                            onClick = {
                                parentSectionPage = SettingsSubPage.WALLET_CURRENCY_DATA
                                activeSubPage = SettingsSubPage.BACKUP_RESTORE
                            }
                        )
                    }
                }
            }

            SettingsSubPage.DATE_TIME -> {
                SettingsSectionSubPageScaffold(
                    title = strings.settingsDateTimeSection,
                    icon = Icons.Filled.Schedule,
                    closeDescription = strings.close,
                    sectionTag = "settings_section_page_date_time",
                    onBack = { activeSubPage = SettingsSubPage.MAIN }
                ) {
                    CrystalCard(
                        modifier = Modifier.fillMaxWidth(),
                        elevated = true
                    ) {
                        LiveDeviceClockSyncBanner(
                            timeContext = deviceTimeContext,
                            language = lang,
                            strings = strings,
                            onRefreshTime = onRefreshSystemTime
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        SettingsNavTile(
                            title = strings.startOfWeekLabel,
                            subtitle = prefs.startOfWeek.label(lang),
                            icon = Icons.Filled.EventNote,
                            testTag = "settings_start_of_week_tile",
                            onClick = { showWeekStartSheet = true }
                        )
                    }
                }
            }

            SettingsSubPage.SECURITY_SYSTEM -> {
                val refined = strings.settingsRefinement
                val bioStrings = strings.biometricSecurity
                val runtimeEnv = LocalRuntimeEnvironment.current
                val adaptiveSecurity = remember(runtimeEnv, biometricCapability, prefs.language) {
                    BiometricAuthHelper.resolveAdaptiveSecurityLabels(
                        runtimeEnv = runtimeEnv,
                        capability = biometricCapability,
                        language = prefs.language
                    )
                }
                SettingsSectionSubPageScaffold(
                    title = strings.settingsSecuritySystem,
                    icon = Icons.Filled.Security,
                    closeDescription = strings.close,
                    sectionTag = "settings_section_page_security",
                    onBack = { activeSubPage = SettingsSubPage.MAIN }
                ) {
                    CrystalCard(
                        modifier = Modifier.fillMaxWidth(),
                        elevated = true
                    ) {
                        // Direct Biometric Unlock on Launch (Fingerprint / Face) Toggle
                        SettingSwitchRow(
                            label = bioStrings.biometricLaunchTitle,
                            subtitle = if (runtimeEnv.isCompactPhone) {
                                bioStrings.biometricLaunchSubtitle
                            } else {
                                adaptiveSecurity.biometricToggleSubtitle
                            },
                            icon = Icons.Filled.Fingerprint,
                            iconTint = crystal.assetGreen,
                            checked = prefs.biometricUnlockEnabled,
                            testTag = "settings_toggle_biometric",
                            onCheckedChange = { enable ->
                                biometricFeedback = null
                                biometricFeedbackIsError = false
                                if (!enable) {
                                    onSetBiometricUnlock(false)
                                } else if (!biometricCapability.canAuthenticate) {
                                    biometricFeedbackIsError = true
                                    biometricFeedback = if (biometricAvailability == BiometricAvailability.NONE_ENROLLED) {
                                        bioStrings.notEnrolledErrorMsg
                                    } else {
                                        bioStrings.hardwareUnavailableErrorMsg
                                    }
                                } else {
                                    val handleSuccess = {
                                        onSetBiometricUnlock(true)
                                        biometricFeedbackIsError = false
                                        biometricFeedback = null
                                    }
                                    val handleFailure: (BiometricAuthFailureReason, String) -> Unit = { reason, raw ->
                                        if (reason != BiometricAuthFailureReason.CANCELED) {
                                            biometricFeedbackIsError = true
                                            biometricFeedback = when (reason) {
                                                BiometricAuthFailureReason.LOCKOUT -> bioStrings.lockoutErrorMsg
                                                BiometricAuthFailureReason.LOCKOUT_PERMANENT -> bioStrings.permanentLockoutErrorMsg
                                                BiometricAuthFailureReason.NO_BIOMETRICS -> bioStrings.notEnrolledErrorMsg
                                                BiometricAuthFailureReason.HARDWARE_UNAVAILABLE -> bioStrings.hardwareUnavailableErrorMsg
                                                else -> raw.ifBlank { bioStrings.hardwareUnavailableErrorMsg }
                                            }
                                        }
                                    }
                                    if (biometricVerifyOverride != null) {
                                        biometricVerifyOverride(handleSuccess, handleFailure)
                                    } else {
                                        BiometricAuthHelper.authenticate(
                                            context = context,
                                            title = bioStrings.verifyBiometricTitle,
                                            subtitle = bioStrings.verifyBiometricSubtitle,
                                            negativeButtonText = bioStrings.verifyCancelBtn,
                                            allowDeviceCredentialFallback = biometricCapability.canUseDeviceCredential,
                                            onSucceeded = handleSuccess,
                                            onError = { /* handled via onFailureReason */ },
                                            onFailureReason = handleFailure
                                        )
                                    }
                                }
                            }
                        )

                        if (biometricAvailability == BiometricAvailability.NONE_ENROLLED) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(BiometricAuthHelper.createEnrollIntent(context))
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_enroll_biometric_button")
                            ) {
                                Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(bioStrings.enrollBiometricsBtn, maxLines = 1)
                            }
                        }

                        if (biometricFeedbackIsError && !biometricFeedback.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = crystal.warningAmberBg,
                                border = BorderStroke(1.dp, crystal.warningAmber.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_biometric_feedback")
                            ) {
                                Text(
                                    text = biometricFeedback!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = crystal.warningAmber,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // App-Level PIN / Password Lock Toggle (min 6 digits/chars + 3 local recovery questions)
                        val appPinSubtitle = if (prefs.hasAppCredentialConfigured) {
                            val modeLabel = when (prefs.credentialModeEnum) {
                                com.example.core.AppCredentialMode.PIN ->
                                    if (prefs.language.isBangla) "অ্যাপ পিন" else "App PIN"
                                com.example.core.AppCredentialMode.PASSWORD ->
                                    if (prefs.language.isBangla) "অ্যাপ পাসওয়ার্ড" else "App Password"
                            }
                            if (prefs.hasSecurityQuestionsConfigured) {
                                if (prefs.language.isBangla) {
                                    "$modeLabel ও ৩টি নিরাপত্তা প্রশ্ন সক্রিয় আছে"
                                } else {
                                    "$modeLabel & 3 local security questions active"
                                }
                            } else {
                                refined.appScreenLockSubtitle
                            }
                        } else {
                            if (prefs.language.isBangla) {
                                "সর্বনিম্ন ৬ ডিজিটের পিন বা ৬ অক্ষরের পাসওয়ার্ড এবং ৩টি নিরাপত্তা প্রশ্ন সেট করুন"
                            } else {
                                "Set a PIN (6+ digits) or Password (6+ characters) with 3 local security questions"
                            }
                        }
                        SettingSwitchRow(
                            label = if (prefs.language.isBangla) "অ্যাপ পিন / পাসওয়ার্ড লক" else "App PIN / Password Lock",
                            subtitle = appPinSubtitle,
                            icon = Icons.Filled.Lock,
                            iconTint = MaterialTheme.colorScheme.primary,
                            checked = prefs.appLockEnabled,
                            testTag = "settings_toggle_app_lock",
                            onCheckedChange = { enable ->
                                if (enable) {
                                    showPinSetupDialog = true
                                } else {
                                    onSetAppLock(false, "")
                                }
                            }
                        )

                        if (prefs.appLockEnabled) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { showPinSetupDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_change_pin_button")
                            ) {
                                Text(
                                    text = if (prefs.language.isBangla) "পিন / পাসওয়ার্ড বদলান" else "Change PIN / Password",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val securityHaptics = LocalAppHaptics.current
                        SettingSwitchRow(
                            label = strings.hapticFeedbackLabel,
                            subtitle = refined.hapticFeedbackSubtitle,
                            icon = Icons.Filled.Vibration,
                            iconTint = MaterialTheme.colorScheme.secondary,
                            checked = prefs.hapticFeedbackEnabled,
                            testTag = "settings_toggle_haptic",
                            triggerBuiltInHaptic = false,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    securityHaptics.trigger(HapticStyle.TOGGLE, force = true)
                                }
                                onSetHapticFeedback(enable)
                            }
                        )
                    }
                }
            }

            SettingsSubPage.THEME_CUSTOMIZATION -> {
                ThemeCustomizationScreen(
                    prefs = prefs,
                    strings = strings,
                    onBack = { activeSubPage = parentSectionPage },
                    onSelectThemeMode = onSetThemeMode,
                    onSelectColourTheme = onSetColourTheme,
                    onSelectCustomThemeColor = onSetCustomThemeColor
                )
            }

            SettingsSubPage.LANGUAGE -> {
                LanguageSelectionSubPage(
                    activeLanguage = prefs.language,
                    strings = strings,
                    onSelectLanguage = onSetLanguage,
                    onBack = { activeSubPage = parentSectionPage }
                )
            }

            SettingsSubPage.BACKUP_RESTORE -> {
                BackupRestoreSubPage(
                    prefs = prefs,
                    backupStatus = backupStatus,
                    isGoogleSignInLoading = false,
                    googleNotice = null,
                    strings = strings,
                    onBack = { activeSubPage = parentSectionPage },
                    onExportJsonClick = {
                        exportJsonLauncher.launch("amar_hisab_backup_$dateStamp.json")
                    },
                    onExportCsvClick = {
                        exportCsvLauncher.launch("amar_hisab_ledger_$dateStamp.csv")
                    },
                    onImportRestoreClick = {
                        restoreJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onDownloadSampleTemplateClick = {
                        exportTemplateLauncher.launch("amar_hisab_sample_template.csv")
                    },
                    onTriggerGoogleSignIn = {},
                    onDeleteAllFinancialData = onDeleteAllFinancialData,
                    onClearBackupStatus = onClearBackupStatus,
                    onShareBackupJson = onShareBackupJson,
                    driveSyncState = driveSyncState,
                    onSyncDriveNow = onSyncDriveNow,
                    onRestoreFromDrive = onRestoreFromDrive,
                    onGrantDriveAccess = onGrantDriveAccess
                )
            }

            SettingsSubPage.CATEGORIES -> {
                CategoriesManagementSubPage(
                    prefs = prefs,
                    strings = strings,
                    transactions = transactions,
                    onReorderCategories = onUpdateCategoryOrder,
                    onSetSortMode = onSetCategorySortMode,
                    onUpsertCategory = onUpsertManagedCategory,
                    onDeleteCategory = onDeleteManagedCategory,
                    onResetDefaults = onResetCategoriesToDefault,
                    onBack = { activeSubPage = parentSectionPage }
                )
            }

            SettingsSubPage.CUSTOMER_SUPPORT -> {
                CustomerSupportScreen(
                    supportState = supportState,
                    language = lang,
                    deviceTimeContext = deviceTimeContext,
                    strings = strings,
                    onEnsureInitialized = onEnsureSupportInitialized,
                    onSelectCategory = onSelectSupportCategory,
                    onSelectQuickOption = onSelectSupportQuickOption,
                    onSendMessage = onSendSupportMessage,
                    onRequestLiveCareAfterTroubleshooting = onRequestLiveCareAfterTroubleshooting,
                    onResetChat = onResetSupportChat,
                    onBack = { activeSubPage = SettingsSubPage.MAIN }
                )
            }

            SettingsSubPage.ABOUT -> {
                AboutSubPage(
                    strings = strings,
                    onBack = { activeSubPage = SettingsSubPage.MAIN }
                )
            }

            SettingsSubPage.MAIN -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxSize()
                        .testTag("settings_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("settings_back_button")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = crystal.glassSurfaceElevated,
                            border = BorderStroke(1.dp, crystal.glassBorder),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = strings.close,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = strings.settingsTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            if (backupStatus != null) {
                item {
                    Surface(
                        color = if (backupStatus.isError) crystal.liabilityRedBg else crystal.assetGreenBg,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = backupStatus.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (backupStatus.isError) crystal.liabilityRed else crystal.assetGreen,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onClearBackupStatus) {
                                Text(strings.close)
                            }
                        }
                    }
                }
            }

            // 1. Main Settings Profile Summary Card (Avatar, Name, Country/Currency Badges, Signed-In Email or Guest Status, Arrow -> Profile Details)
            item {
                val effectiveName = prefs.userName.ifBlank { strings.profileDetails.guestUserFallback }
                CrystalCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_profile_card"),
                    elevated = true
                ) {
                    Text(
                        text = strings.settingsProfileSection,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { activeSubPage = SettingsSubPage.DETAILED_PROFILE },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .clickable { showAvatarSheet = true }
                                .testTag("settings_profile_avatar_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            UserProfileAvatar(
                                userName = effectiveName,
                                avatarUrl = prefs.effectiveAvatarUrl,
                                authMode = prefs.authMode,
                                size = 58.dp,
                                contentDescription = strings.chooseProfilePhotoTitle
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = effectiveName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = if (crystal.isDark) Color(0xFF1B2335) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                    shape = CircleShape,
                                    border = BorderStroke(0.8.dp, crystal.glassBorder)
                                ) {
                                    Text(
                                        text = prefs.userCountry.label(lang),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.18f else 0.12f),
                                    shape = CircleShape,
                                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = prefs.mainCurrency.codeAndSymbolLabel(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { activeSubPage = SettingsSubPage.DETAILED_PROFILE },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("settings_open_detailed_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = strings.profileDetails.openProfileDetailsDesc,
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (prefs.authMode != AuthMode.GOOGLE) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = crystal.glassBorder
                        )
                        Text(
                            text = strings.offlineGuestLabel,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = crystal.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("settings_profile_guest_status")
                        )
                    }
                }
            }

            // 2. Main Settings Options Only (tapping any main section opens its dedicated sub-options screen)
            item {
                val refined = strings.settingsRefinement
                val bioStrings = strings.biometricSecurity
                val modeDisplayLabel = when (prefs.themeMode) {
                    AppThemeMode.AUTO -> "Auto"
                    AppThemeMode.LIGHT -> "Light"
                    AppThemeMode.DARK -> "Dark"
                }
                val activeLanguageDisplay = when (prefs.language) {
                    AppLanguage.BN -> refined.languageActiveBangla
                    AppLanguage.EN -> refined.languageActiveEnglish
                    else -> "${prefs.language.nativeName} · ${prefs.language.englishName}"
                }
                val enabledAlertsCount = listOf(
                    prefs.notifAppUpdateEnabled,
                    prefs.notifDailyReminderEnabled,
                    prefs.voiceAlertEnabled,
                    prefs.notifLoanReminders,
                    prefs.notifRecurringBillEnabled,
                    prefs.notifBudgetAlerts,
                    prefs.notifCategoryBudgetEnabled,
                    prefs.notifCreditAlerts,
                    prefs.notifHighSpendAlertEnabled,
                    prefs.notifUnusualSpendEnabled,
                    prefs.notifLowWalletBalanceEnabled,
                    prefs.notifSavingsGoalEnabled,
                    prefs.notifPeriodicSummaryEnabled,
                    prefs.notifBackupEnabled,
                    prefs.notifSyncProblemEnabled
                ).count { it }
                val resolvedAlertsLang = NotificationBatch1Strings.resolveLanguage(
                    appLanguage = prefs.language,
                    hasExplicitAppLanguage = prefs.hasExplicitLanguage
                )
                val alertsSubtitle = NotificationBatch1Strings
                    .forLanguage(resolvedAlertsLang)
                    .formatAlertsActiveCount(BdtFormatter.formatNumber(enabledAlertsCount, resolvedAlertsLang))
                val walletDataSubtitle = "${prefs.mainCurrency.codeAndSymbolLabel()} · ${strings.manageAccountsLabel} (${BdtFormatter.formatNumber(accounts.size, lang)})"
                val dateTimeSubtitle = "${deviceTimeContext.utcOffsetLabel} · ${prefs.startOfWeek.label(lang)}"
                val securitySubtitle = if (prefs.isLaunchLockActive) {
                    bioStrings.vaultProtectedBadge
                } else {
                    refined.appScreenLockSubtitle
                }

                CrystalCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_main_options_card"),
                    elevated = true
                ) {
                    SettingsNavTile(
                        title = strings.settingsCustomization,
                        subtitle = "${prefs.colourTheme.label(lang)} · $modeDisplayLabel · $activeLanguageDisplay",
                        icon = Icons.Filled.Tune,
                        testTag = "settings_general_customization_card",
                        onClick = { activeSubPage = SettingsSubPage.GENERAL_CUSTOMIZATION }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    SettingsNavTile(
                        title = refined.financialAlertsGroupTitle,
                        subtitle = alertsSubtitle,
                        icon = Icons.Filled.NotificationsActive,
                        iconTint = crystal.warningAmber,
                        testTag = "settings_financial_alerts_tile",
                        onClick = {
                            activeAlertDetail = null
                            activeSubPage = SettingsSubPage.FINANCIAL_ALERTS
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    SettingsNavTile(
                        title = strings.settingsWalletCurrencyData,
                        subtitle = walletDataSubtitle,
                        icon = Icons.Filled.AccountBalanceWallet,
                        iconTint = crystal.assetGreen,
                        testTag = "settings_wallet_currency_data_tile",
                        onClick = { activeSubPage = SettingsSubPage.WALLET_CURRENCY_DATA }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    SettingsNavTile(
                        title = strings.settingsDateTimeSection,
                        subtitle = dateTimeSubtitle,
                        icon = Icons.Filled.Schedule,
                        testTag = "settings_date_time_card",
                        onClick = { activeSubPage = SettingsSubPage.DATE_TIME }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    SettingsNavTile(
                        title = strings.settingsSecuritySystem,
                        subtitle = securitySubtitle,
                        icon = Icons.Filled.Security,
                        iconTint = crystal.assetGreen,
                        testTag = "settings_security_card",
                        onClick = { activeSubPage = SettingsSubPage.SECURITY_SYSTEM }
                    )
                }
            }

            // 3. Customer Support & About (Main Options)
            item {
                CrystalCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_support_about_card"),
                    elevated = true
                ) {
                    SettingsNavTile(
                        title = strings.customerSupport.tileTitle,
                        subtitle = strings.customerSupport.tileSubtitle,
                        icon = Icons.Filled.SupportAgent,
                        testTag = "settings_customer_support_tile",
                        onClick = {
                            onEnsureSupportInitialized()
                            activeSubPage = SettingsSubPage.CUSTOMER_SUPPORT
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    val updateLang = remember(prefs.language, prefs.hasExplicitLanguage) {
                        AppUpdateStrings.resolveLanguage(
                            appLanguage = prefs.language,
                            hasExplicitAppLanguage = prefs.hasExplicitLanguage
                        )
                    }
                    val updateStrings = remember(updateLang) {
                        AppUpdateStrings.forLanguage(updateLang)
                    }
                    val installedVerLabel = if (BuildConfig.VERSION_NAME.startsWith("v", ignoreCase = true)) {
                        BuildConfig.VERSION_NAME
                    } else {
                        "v${BuildConfig.VERSION_NAME}"
                    }
                    val checkUpdatesSubtitle = when {
                        appUpdateState.isCheckingManual -> updateStrings.checkingSubtitle
                        appUpdateState.upToDateNoticeVersion != null -> {
                            val noticeVer = appUpdateState.upToDateNoticeVersion.let {
                                if (it.startsWith("v", ignoreCase = true)) it else "v$it"
                            }
                            updateStrings.formatLatestVersion(noticeVer)
                        }
                        else -> updateStrings.formatCurrentVersion(installedVerLabel)
                    }
                    CheckForUpdatesNavTile(
                        title = updateStrings.checkUpdatesTitle,
                        subtitle = checkUpdatesSubtitle,
                        isChecking = appUpdateState.isCheckingManual,
                        isUpToDateNotice = appUpdateState.upToDateNoticeVersion != null,
                        onClick = onCheckForUpdates
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    SettingsNavTile(
                        title = strings.aboutPage.pageTitle,
                        subtitle = strings.aboutPage.tileSubtitle,
                        icon = Icons.Filled.Info,
                        testTag = "settings_about_tile",
                        onClick = { activeSubPage = SettingsSubPage.ABOUT }
                    )
                }
            }
        }
            }
        }
        }
    }

    if (showDashboardCustomizer) {
        HomeDashboardCustomizerSheet(
            prefs = prefs,
            strings = strings,
            onUpdateLayout = { layoutStyle, order, hidden ->
                onUpdateDashboardLayout(layoutStyle, order, hidden)
            },
            onDismiss = { showDashboardCustomizer = false }
        )
    }

    if (showWeekStartSheet) {
        WeekStartSelectorSheet(
            selectedDay = prefs.startOfWeek,
            language = lang,
            strings = strings,
            onSelectDay = onSetStartOfWeek,
            onDismiss = { showWeekStartSheet = false }
        )
    }

    if (showPinSetupDialog) {
        AppCredentialSetupDialog(
            initialMode = if (prefs.hasAppCredentialConfigured) {
                prefs.credentialModeEnum
            } else {
                com.example.core.AppCredentialMode.PIN
            },
            language = prefs.language,
            strings = strings,
            onSave = { credential, mode, nickname, favPerson, favPlace ->
                if (onSetupAppCredentialWithQuestions != null) {
                    onSetupAppCredentialWithQuestions(credential, mode, nickname, favPerson, favPlace)
                } else {
                    onSetAppLock(true, credential)
                }
                showPinSetupDialog = false
            },
            onDismiss = { showPinSetupDialog = false }
        )
    }

    if (showAvatarSheet) {
        ProfileAvatarSelectorSheet(
            prefs = prefs,
            strings = strings,
            onSelectPhotoUri = { uri ->
                onPickGuestAvatar(uri)
                showAvatarSheet = false
            },
            onSelectPresetAvatar = { presetId ->
                onSelectPresetAvatar(presetId)
                showAvatarSheet = false
            },
            onRestoreDefault = {
                onClearGuestAvatar()
                showAvatarSheet = false
            },
            onDismiss = { showAvatarSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileAvatarSelectorSheet(
    prefs: UserPrefs,
    strings: AppStrings,
    onSelectPhotoUri: (Uri) -> Unit,
    onSelectPresetAvatar: (String) -> Unit,
    onRestoreDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val crystal = LocalCrystalColors.current
    val context = LocalContext.current
    val lang = prefs.language

    var showPresetGrid by remember { mutableStateOf(false) }
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var cameraNotice by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                cameraNotice = null
                onSelectPhotoUri(uri)
            }
        }
    )

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
        onResult = { success ->
            val captured = pendingCameraUriString?.let(Uri::parse)
            if (success && captured != null) {
                cameraNotice = null
                onSelectPhotoUri(captured)
            }
        }
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("avatar_selector_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UserProfileAvatar(
                    userName = prefs.userName.ifBlank { strings.profileDetails.guestUserFallback },
                    avatarUrl = prefs.effectiveAvatarUrl,
                    authMode = prefs.authMode,
                    size = 50.dp,
                    contentDescription = strings.chooseProfilePhotoTitle
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.chooseProfilePhotoTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.chooseProfilePhotoSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = crystal.mutedText
                    )
                }
            }

            if (cameraNotice != null) {
                Surface(
                    color = crystal.warningAmberBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = cameraNotice!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = crystal.warningAmber,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            AnimatedContent(
                targetState = showPresetGrid,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "avatarSheetStepTransition"
            ) { inPresetStep ->
                if (!inPresetStep) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AvatarSelectorActionRow(
                            title = strings.uploadPhotoOption,
                            subtitle = strings.uploadPhotoSubtitle,
                            icon = Icons.Filled.PhotoLibrary,
                            testTag = "avatar_option_upload_photo",
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        )

                        AvatarSelectorActionRow(
                            title = strings.takePhotoOption,
                            subtitle = strings.takePhotoSubtitle,
                            icon = Icons.Filled.PhotoCamera,
                            testTag = "avatar_option_take_photo",
                            onClick = {
                                val outputUri = runCatching { createAvatarCaptureUri(context) }.getOrNull()
                                if (outputUri == null) {
                                    cameraNotice = strings.cameraUnavailableNotice
                                } else {
                                    pendingCameraUriString = outputUri.toString()
                                    val launched = runCatching { cameraLauncher.launch(outputUri) }.isSuccess
                                    if (!launched) {
                                        cameraNotice = strings.cameraUnavailableNotice
                                    }
                                }
                            }
                        )

                        AvatarSelectorActionRow(
                            title = strings.chooseAvatarOption,
                            subtitle = strings.chooseAvatarSubtitle,
                            icon = Icons.Filled.AutoAwesome,
                            testTag = "avatar_option_choose_avatar",
                            onClick = {
                                cameraNotice = null
                                showPresetGrid = true
                            }
                        )

                        if (prefs.hasCustomAvatarOverride) {
                            TextButton(
                                onClick = onRestoreDefault,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("avatar_option_restore_default")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (prefs.authMode == AuthMode.GOOGLE) {
                                        strings.restoreGooglePhoto
                                    } else {
                                        strings.resetProfilePhoto
                                    },
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = { showPresetGrid = false },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("avatar_picker_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = strings.backToOptions,
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = strings.chooseAvatarOption,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preset_avatar_grid"),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BuiltInPresetAvatars.all.chunked(4).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowItems.forEach { preset ->
                                        val isSelected = prefs.effectiveAvatarUrl == preset.id
                                        PresetAvatarGridItem(
                                            preset = preset,
                                            language = lang,
                                            selected = isSelected,
                                            modifier = Modifier.weight(1f),
                                            onClick = { onSelectPresetAvatar(preset.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun AvatarSelectorActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = crystal.glassSurfaceElevated,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (crystal.isDark) Color.White.copy(alpha = 0.16f) else crystal.glassBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = crystal.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = crystal.mutedText
            )
        }
    }
}

@Composable
private fun PresetAvatarGridItem(
    preset: PresetAvatarOption,
    language: AppLanguage,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    val label = if (language == AppLanguage.BN) preset.labelBn else preset.labelEn

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp)
            .testTag("preset_avatar_${preset.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else if (crystal.isDark) {
                        Color.White.copy(alpha = 0.2f)
                    } else {
                        crystal.glassBorder
                    },
                    shape = CircleShape
                )
                .background(Brush.linearGradient(preset.gradient)),
            contentAlignment = Alignment.Center
        ) {
            if (preset.glyphText != null) {
                Text(
                    text = preset.glyphText,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White
                )
            } else if (preset.icon != null) {
                Icon(
                    imageVector = preset.icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

private fun createAvatarCaptureUri(context: Context): Uri {
    val captureDir = File(context.cacheDir, "avatars_capture").apply { mkdirs() }
    val imageFile = File(captureDir, "avatar_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        imageFile
    )
}

@Composable
private fun SettingsSectionSubPageScaffold(
    title: String,
    icon: ImageVector,
    closeDescription: String,
    sectionTag: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    BackHandler(onBack = onBack)
    val crystal = LocalCrystalColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag(sectionTag),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("settings_section_back_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = crystal.glassSurfaceElevated,
                        border = BorderStroke(1.dp, crystal.glassBorder),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = closeDescription,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                SettingsSectionHeader(
                    title = title,
                    icon = icon
                )
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("settings_section_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    content()
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    title: String,
    icon: ImageVector
) {
    val crystal = LocalCrystalColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    MaterialTheme.colorScheme.primary.copy(
                        alpha = if (crystal.isDark) 0.22f else 0.14f
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun SettingsNavTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    testTag: String,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    val haptics = LocalAppHaptics.current
    val shape = RoundedCornerShape(16.dp)
    Surface(
        onClick = {
            haptics.trigger(HapticStyle.LIGHT_TAP)
            onClick()
        },
        shape = shape,
        color = if (crystal.isDark) Color(0xFF161C2B) else crystal.glassSurfaceElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (crystal.isDark) Color.White.copy(alpha = 0.14f) else crystal.glassBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .shadow(
                elevation = if (crystal.isDark) 6.dp else 3.dp,
                shape = shape,
                ambientColor = if (crystal.isDark) Color.Black.copy(alpha = 0.45f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                spotColor = if (crystal.isDark) Color.Black.copy(alpha = 0.50f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            )
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconTint.copy(alpha = if (crystal.isDark) 0.22f else 0.14f))
                    .border(
                        width = 0.7.dp,
                        color = iconTint.copy(alpha = if (crystal.isDark) 0.34f else 0.22f),
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = crystal.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = title,
                tint = crystal.mutedText
            )
        }
    }
}

@Composable
private fun CheckForUpdatesNavTile(
    title: String,
    subtitle: String,
    isChecking: Boolean,
    isUpToDateNotice: Boolean,
    onClick: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    val haptics = LocalAppHaptics.current
    val shape = RoundedCornerShape(16.dp)
    val iconTint = if (isUpToDateNotice) crystal.assetGreen else MaterialTheme.colorScheme.primary
    Surface(
        onClick = {
            if (!isChecking) {
                haptics.trigger(HapticStyle.LIGHT_TAP)
                onClick()
            }
        },
        shape = shape,
        color = if (crystal.isDark) Color(0xFF161C2B) else crystal.glassSurfaceElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (isUpToDateNotice) {
                crystal.assetGreen.copy(alpha = 0.45f)
            } else if (crystal.isDark) {
                Color.White.copy(alpha = 0.14f)
            } else {
                crystal.glassBorder
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .shadow(
                elevation = if (crystal.isDark) 6.dp else 3.dp,
                shape = shape,
                ambientColor = if (crystal.isDark) Color.Black.copy(alpha = 0.45f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                spotColor = if (crystal.isDark) Color.Black.copy(alpha = 0.50f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            )
            .testTag("settings_check_updates_tile")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconTint.copy(alpha = if (crystal.isDark) 0.22f else 0.14f))
                    .border(
                        width = 0.7.dp,
                        color = iconTint.copy(alpha = if (crystal.isDark) 0.34f else 0.22f),
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isUpToDateNotice) Icons.Filled.CheckCircle else Icons.Filled.SystemUpdate,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isUpToDateNotice) crystal.assetGreen else crystal.mutedText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isChecking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = title,
                    tint = crystal.mutedText
                )
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    testTag: String? = null,
    triggerBuiltInHaptic: Boolean = true
) {
    val crystal = LocalCrystalColors.current
    val haptics = LocalAppHaptics.current
    val shape = RoundedCornerShape(16.dp)
    val handleToggle: (Boolean) -> Unit = { next ->
        if (triggerBuiltInHaptic) {
            haptics.trigger(HapticStyle.TOGGLE)
        }
        onCheckedChange(next)
    }
    Surface(
        onClick = { handleToggle(!checked) },
        shape = shape,
        color = if (crystal.isDark) Color(0xFF161C2B) else crystal.glassSurfaceElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (checked) {
                MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.34f else 0.26f)
            } else if (crystal.isDark) {
                Color.White.copy(alpha = 0.12f)
            } else {
                crystal.glassBorder
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .let { m -> if (testTag != null) m.testTag(testTag) else m }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(iconTint.copy(alpha = if (crystal.isDark) 0.22f else 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = crystal.mutedText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Switch(
                checked = checked,
                onCheckedChange = handleToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    uncheckedThumbColor = if (crystal.isDark) Color(0xFFF8FAFC) else MaterialTheme.colorScheme.outline,
                    uncheckedTrackColor = if (crystal.isDark) Color(0xFF1B2335) else MaterialTheme.colorScheme.surfaceVariant,
                    uncheckedBorderColor = MaterialTheme.colorScheme.outline
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeDashboardCustomizerSheet(
    prefs: UserPrefs,
    strings: AppStrings,
    onUpdateLayout: (HomeLayoutStyle, List<HomeSectionId>, Set<HomeSectionId>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val crystal = LocalCrystalColors.current
    val lang = prefs.language
    val density = LocalDensity.current
    val rowSwapThresholdPx = with(density) { 56.dp.toPx() }

    var selectedStyle by remember { mutableStateOf(prefs.homeLayoutStyle) }
    var workingOrder by remember { mutableStateOf(prefs.homeSectionOrder) }
    var workingHidden by remember { mutableStateOf(prefs.hiddenHomeSections) }

    fun applyChange(
        style: HomeLayoutStyle = selectedStyle,
        order: List<HomeSectionId> = workingOrder,
        hidden: Set<HomeSectionId> = workingHidden
    ) {
        val nextHidden = if (style == HomeLayoutStyle.BALANCE_CARD && selectedStyle != HomeLayoutStyle.BALANCE_CARD) {
            hidden - HomeSectionId.SUMMARY
        } else {
            hidden
        }
        selectedStyle = style
        workingOrder = order
        workingHidden = nextHidden
        onUpdateLayout(style, order, nextHidden)
    }

    ModalBottomSheet(
        onDismissRequest = {
            onUpdateLayout(selectedStyle, workingOrder, workingHidden)
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = if (crystal.isDark) Color(0xFF111622) else MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = if (crystal.isDark) Color.White.copy(alpha = 0.28f) else crystal.glassBorder
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp)
                .padding(bottom = 16.dp)
                .testTag("dashboard_customizer_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header with Reset Default action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DashboardCustomize,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column {
                        Text(
                            text = strings.customizeDashboard,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.dashboard.customizerSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = crystal.mutedText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                TextButton(
                    onClick = {
                        applyChange(
                            style = HomeLayoutStyle.WALLET_STACK,
                            order = HomeSectionId.entries,
                            hidden = emptySet()
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("customizer_reset_button")
                ) {
                    Text(
                        text = strings.dashboard.resetDefaultLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // 1. Visual Layout Style Selector (Balance Card vs. Wallet Card Stack)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.dashboard.layoutStyleLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LayoutStylePreviewCard(
                        title = strings.dashboard.balanceCardViewTitle,
                        subtitle = strings.dashboard.balanceCardViewDesc,
                        isSelected = selectedStyle == HomeLayoutStyle.BALANCE_CARD,
                        isWalletStackPreview = false,
                        testTag = "layout_option_balance_card",
                        modifier = Modifier.weight(1f),
                        onClick = { applyChange(style = HomeLayoutStyle.BALANCE_CARD) }
                    )
                    LayoutStylePreviewCard(
                        title = strings.dashboard.walletStackViewTitle,
                        subtitle = strings.dashboard.walletStackViewDesc,
                        isSelected = selectedStyle == HomeLayoutStyle.WALLET_STACK,
                        isWalletStackPreview = true,
                        testTag = "layout_option_wallet_stack",
                        modifier = Modifier.weight(1f),
                        onClick = { applyChange(style = HomeLayoutStyle.WALLET_STACK) }
                    )
                }
            }

            // 2. Dashboard Sections Toggle & Reordering
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.dashboard.sectionsOrderLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = strings.dashboard.reorderHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = crystal.mutedText,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    workingOrder.forEachIndexed { idx, section ->
                        val isVisible = section !in workingHidden
                        val sectionIcon = when (section) {
                            HomeSectionId.SUMMARY -> Icons.Filled.AccountBalance
                            HomeSectionId.WALLETS -> Icons.Filled.CreditCard
                            HomeSectionId.BUDGET -> Icons.Filled.PieChart
                            HomeSectionId.STREAK -> Icons.Filled.LocalFireDepartment
                            HomeSectionId.SHORTCUTS -> Icons.Filled.Bolt
                            HomeSectionId.RECENT -> Icons.Filled.ReceiptLong
                            HomeSectionId.UPCOMING_BILLS -> Icons.Filled.EventNote
                            HomeSectionId.GOALS -> Icons.Filled.Savings
                            HomeSectionId.FINANCIAL_HEALTH -> Icons.Filled.Favorite
                        }
                        var dragDeltaY by remember(section) { mutableFloatStateOf(0f) }

                        Surface(
                            color = if (crystal.isDark) {
                                if (isVisible) Color(0xFF161C2B) else Color(0xFF121724)
                            } else {
                                if (isVisible) crystal.glassSurfaceElevated else crystal.glassSurface
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isVisible) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.36f else 0.28f)
                                } else {
                                    crystal.glassBorder
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("customizer_section_row_${section.name}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 6.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Drag handle supporting direct vertical drag-to-reorder
                                Box(
                                    modifier = Modifier
                                        .width(26.dp)
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .pointerInput(workingOrder, idx) {
                                            detectVerticalDragGestures(
                                                onDragStart = { dragDeltaY = 0f },
                                                onDragEnd = { dragDeltaY = 0f },
                                                onDragCancel = { dragDeltaY = 0f },
                                                onVerticalDrag = { _, dragAmount ->
                                                    dragDeltaY += dragAmount
                                                    val currentIdx = workingOrder.indexOf(section)
                                                    if (currentIdx >= 0) {
                                                        if (dragDeltaY > rowSwapThresholdPx && currentIdx < workingOrder.lastIndex) {
                                                            val mutable = workingOrder.toMutableList()
                                                            val tmp = mutable[currentIdx + 1]
                                                            mutable[currentIdx + 1] = mutable[currentIdx]
                                                            mutable[currentIdx] = tmp
                                                            dragDeltaY -= rowSwapThresholdPx
                                                            applyChange(order = mutable)
                                                        } else if (dragDeltaY < -rowSwapThresholdPx && currentIdx > 0) {
                                                            val mutable = workingOrder.toMutableList()
                                                            val tmp = mutable[currentIdx - 1]
                                                            mutable[currentIdx - 1] = mutable[currentIdx]
                                                            mutable[currentIdx] = tmp
                                                            dragDeltaY += rowSwapThresholdPx
                                                            applyChange(order = mutable)
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                        .testTag("drag_handle_${section.name}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DragIndicator,
                                        contentDescription = strings.dashboard.dragHandleDesc,
                                        tint = crystal.mutedText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (isVisible) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                            else crystal.mutedText.copy(alpha = 0.12f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = sectionIcon,
                                        contentDescription = null,
                                        tint = if (isVisible) MaterialTheme.colorScheme.primary else crystal.mutedText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }

                                Text(
                                    text = section.label(lang),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.5.sp,
                                        lineHeight = 17.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (isVisible) MaterialTheme.colorScheme.onSurface else crystal.mutedText,
                                    maxLines = 3,
                                    softWrap = true,
                                    overflow = TextOverflow.Clip,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 2.dp)
                                        .testTag("customizer_section_label_${section.name}")
                                )

                                // Compact, balanced right-side reorder & visibility controls
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(30.dp)
                                            .heightIn(min = 44.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(
                                                enabled = idx > 0,
                                                role = Role.Button,
                                                onClick = {
                                                    if (idx > 0) {
                                                        val mutable = workingOrder.toMutableList()
                                                        val tmp = mutable[idx - 1]
                                                        mutable[idx - 1] = mutable[idx]
                                                        mutable[idx] = tmp
                                                        applyChange(order = mutable)
                                                    }
                                                }
                                            )
                                            .testTag("move_up_${section.name}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ArrowUpward,
                                            contentDescription = strings.dashboard.moveUpDesc,
                                            tint = if (idx > 0) MaterialTheme.colorScheme.onSurface else crystal.mutedText.copy(alpha = 0.32f),
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .width(30.dp)
                                            .heightIn(min = 44.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(
                                                enabled = idx < workingOrder.lastIndex,
                                                role = Role.Button,
                                                onClick = {
                                                    if (idx < workingOrder.lastIndex) {
                                                        val mutable = workingOrder.toMutableList()
                                                        val tmp = mutable[idx + 1]
                                                        mutable[idx + 1] = mutable[idx]
                                                        mutable[idx] = tmp
                                                        applyChange(order = mutable)
                                                    }
                                                }
                                            )
                                            .testTag("move_down_${section.name}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ArrowDownward,
                                            contentDescription = strings.dashboard.moveDownDesc,
                                            tint = if (idx < workingOrder.lastIndex) MaterialTheme.colorScheme.onSurface else crystal.mutedText.copy(alpha = 0.32f),
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }

                                    Box(
                                        modifier = Modifier.width(44.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Switch(
                                            checked = isVisible,
                                            onCheckedChange = { visible ->
                                                val nextHidden = if (visible) workingHidden - section else workingHidden + section
                                                applyChange(hidden = nextHidden)
                                            },
                                            modifier = Modifier
                                                .scale(0.84f)
                                                .testTag("toggle_section_${section.name}"),
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color.White,
                                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                                uncheckedThumbColor = if (crystal.isDark) Color(0xFFF8FAFC) else MaterialTheme.colorScheme.outline,
                                                uncheckedTrackColor = if (crystal.isDark) Color(0xFF1B2335) else MaterialTheme.colorScheme.surfaceVariant,
                                                uncheckedBorderColor = MaterialTheme.colorScheme.outline
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    onUpdateLayout(selectedStyle, workingOrder, workingHidden)
                    onDismiss()
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("customizer_done_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.dashboard.doneLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun LayoutStylePreviewCard(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    isWalletStackPreview: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    val borderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else if (crystal.isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        crystal.glassBorder
    }
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.16f else 0.10f)
    } else if (crystal.isDark) {
        Color(0xFF161C2B)
    } else {
        crystal.glassSurfaceElevated
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
        modifier = modifier.testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Visual mini illustration of Balance Card vs Wallet Card Stack
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (crystal.isDark) Color(0xFF0B0F19) else MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                        )
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isWalletStackPreview) {
                        // Layered stacked physical card wireframe peeking from top
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.82f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                    .background(Color(0xFFEC4899).copy(alpha = 0.78f))
                            )
                            Box(
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .fillMaxWidth(0.91f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                    .background(Color(0xFFF97316).copy(alpha = 0.88f))
                            )
                            Box(
                                modifier = Modifier
                                    .padding(top = 16.dp)
                                    .fillMaxWidth()
                                    .height(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary,
                                                Color(0xFF0284C7)
                                            )
                                        )
                                    )
                            )
                        }
                    } else {
                        // Prominent Balance Card hero + compact strip wireframe
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                                                Color(0xFF0EA5E9).copy(alpha = 0.65f)
                                            )
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                repeat(3) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(
                                                if (crystal.isDark) Color.White.copy(alpha = 0.18f)
                                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                            )
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .border(
                                width = 1.5.dp,
                                color = crystal.mutedText.copy(alpha = 0.45f),
                                shape = CircleShape
                            )
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = crystal.mutedText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CurrencySelectionTile(
    title: String,
    subtitle: String,
    flag: String?,
    badgeText: String,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(16.dp)

    Surface(
        color = if (crystal.isDark) Color(0xFF161C2B) else crystal.glassSurfaceElevated,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = shape,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) primary.copy(alpha = if (crystal.isDark) 0.42f else 0.30f) else crystal.glassBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            primary.copy(alpha = if (crystal.isDark) 0.22f else 0.14f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (!flag.isNullOrBlank()) {
                        Text(
                            text = flag,
                            fontSize = 21.sp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.CurrencyExchange,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = crystal.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    color = if (isSelected) {
                        primary.copy(alpha = if (crystal.isDark) 0.24f else 0.13f)
                    } else {
                        if (crystal.isDark) Color(0xFF1E293B) else Color(0xFFEAF2FA)
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isSelected) primary else crystal.mutedText,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = title,
                    tint = crystal.mutedText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

