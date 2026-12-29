package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.AppCredentialMode
import com.example.core.AppPinSecurityManager
import com.example.core.ProfilePhotoUrlNormalizer
import com.example.data.model.AppColourTheme
import com.example.data.model.AppCountry
import com.example.data.model.AppCurrency
import com.example.data.model.AppThemeMode
import com.example.data.model.AuthMode
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.CategorySortMode
import com.example.data.model.HomeLayoutStyle
import com.example.data.model.HomeSectionId
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.StartOfWeek
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.notifications.RecurringBillItem
import com.example.notifications.VoiceAlertHonorific
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "amar_hisab_prefs")

data class UserPrefs(
    val language: AppLanguage = AppLanguage.EN,
    val hasExplicitLanguage: Boolean = false,
    val isDarkTheme: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val colourTheme: AppColourTheme = AppColourTheme.SKY_CYAN,
    val customThemeColorArgb: Long = 0xFF0284C7L,
    val monthlyBudget: Double = 0.0,
    val monthlyBudgetsByCurrency: Map<String, Double> = emptyMap(),
    val userName: String = "",
    val userEmail: String = "",
    val userAvatarUrl: String = "",
    val guestAvatarUrl: String = "",
    val googleCustomAvatarUrl: String = "",
    val authMode: AuthMode = AuthMode.GUEST,
    val hasCompletedWelcome: Boolean = false,
    val hasRequestedLaunchPermissions: Boolean = false,
    val enableSubcategories: Boolean = true,
    val autoOpenKeypad: Boolean = true,
    val defaultAccountId: Long = 0L,
    val startOfWeek: StartOfWeek = StartOfWeek.SATURDAY,
    val hapticFeedbackEnabled: Boolean = true,
    val notifBudgetAlerts: Boolean = true,
    val notifCreditAlerts: Boolean = true,
    val notifLoanReminders: Boolean = true,
    val appLockEnabled: Boolean = false,
    val appLockPin: String = "",
    val appLockCredentialHash: String = "",
    val appLockCredentialMode: String = "PIN",
    val securityQuestionNicknameHash: String = "",
    val securityQuestionFavPersonHash: String = "",
    val securityQuestionFavPlaceHash: String = "",
    val appLockFailedAttempts: Int = 0,
    val appLockLockoutUntilMillis: Long = 0L,
    val recoveryFailedAttempts: Int = 0,
    val recoveryLockoutUntilMillis: Long = 0L,
    val biometricUnlockEnabled: Boolean = false,
    val homeSectionOrder: List<HomeSectionId> = HomeSectionId.entries,
    val hiddenHomeSections: Set<HomeSectionId> = emptySet(),
    val homeLayoutStyle: HomeLayoutStyle = HomeLayoutStyle.WALLET_STACK,
    val accountOrder: List<Long> = emptyList(),
    val categoryOrderExpense: List<String> = emptyList(),
    val categoryOrderIncome: List<String> = emptyList(),
    val categoryOrderTransfer: List<String> = emptyList(),
    val categorySortMode: CategorySortMode = CategorySortMode.DEFAULT,
    val managedCategoryOverrides: List<ManagedCategoryItem> = emptyList(),
    val deletedCategoryIds: Set<String> = emptySet(),
    val mainCurrencyCode: String = "BDT",
    val secondaryCurrencyCode: String = "",
    val userCountryCode: String = "BD",
    val notifDailyReminderEnabled: Boolean = true,
    val notifDailyReminderHour: Int = 21,
    val notifDailyReminderMinute: Int = 0,
    val voiceAlertEnabled: Boolean = false,
    val voiceAlertHonorific: VoiceAlertHonorific = VoiceAlertHonorific.SIR,
    val notifLoanDayBeforeEnabled: Boolean = true,
    val notifLoanReminderHour: Int = 10,
    val notifLoanReminderMinute: Int = 0,
    val notifHighSpendAlertEnabled: Boolean = true,
    val notifDailySpendLimit: Double = 0.0,
    val notificationLogJson: String = "",
    val driveLastSyncedAtMillis: Long = 0L,
    val drivePendingSync: Boolean = false,
    val driveLastLocalModifiedAtMillis: Long = 0L,
    val driveFolderLinked: Boolean = false,
    val lastLocalOwnerEmail: String = "",
    val customLabelTranslationsJson: String = "",
    val hideBalances: Boolean = false,
    val firestorePendingSync: Boolean = false,
    val firestorePendingDeletes: Set<String> = emptySet(),
    val firestoreLastSyncedAtMillis: Long = 0L,
    val firestoreLastSyncError: String = "",
    val notifAppUpdateEnabled: Boolean = true,
    val notifRecurringBillEnabled: Boolean = true,
    val notifCategoryBudgetEnabled: Boolean = true,
    val notifSyncProblemEnabled: Boolean = true,
    val notifUnusualSpendEnabled: Boolean = true,
    val notifLowWalletBalanceEnabled: Boolean = true,
    val notifLowWalletBalanceThreshold: Double = 0.0,
    val notifSavingsGoalEnabled: Boolean = true,
    val notifPeriodicSummaryEnabled: Boolean = true,
    val notifBackupEnabled: Boolean = true,
    val lastUserBackupAtMillis: Long = 0L,
    val recurringBills: List<RecurringBillItem> = emptyList(),
    val categoryCatalogSchemaVersion: Int = 0
) {
    val userCountry: AppCountry
        get() = AppCountry.fromCode(userCountryCode)

    val mainCurrency: AppCurrency
        get() = AppCurrency.fromCode(mainCurrencyCode)

    val secondaryCurrency: AppCurrency?
        get() = AppCurrency.fromCodeOrNull(secondaryCurrencyCode)
            ?.takeIf { it != mainCurrency }

    fun monthlyBudgetFor(currencyCode: String): Double {
        val normalized = AppCurrency.fromCode(currencyCode).code
        val mapped = monthlyBudgetsByCurrency[normalized]
        if (mapped != null) return mapped.coerceAtLeast(0.0)
        return if (normalized == mainCurrency.code) monthlyBudget.coerceAtLeast(0.0) else 0.0
    }

    val hasAppCredentialConfigured: Boolean
        get() = appLockEnabled && (
            appLockCredentialHash.isNotBlank() ||
                appLockPin.length >= 4
            )

    val isLegacyFourDigitPin: Boolean
        get() = appLockCredentialHash.isBlank() && appLockPin.length == 4

    val credentialModeEnum: AppCredentialMode
        get() = AppCredentialMode.fromStorage(appLockCredentialMode)

    val hasSecurityQuestionsConfigured: Boolean
        get() = securityQuestionNicknameHash.isNotBlank() &&
            securityQuestionFavPersonHash.isNotBlank() &&
            securityQuestionFavPlaceHash.isNotBlank()

    val isLaunchLockActive: Boolean
        get() = appLockEnabled || biometricUnlockEnabled

    fun categoryOrderFor(type: TransactionType): List<String> = when (type) {
        TransactionType.EXPENSE -> categoryOrderExpense
        TransactionType.INCOME -> categoryOrderIncome
        TransactionType.TRANSFER -> categoryOrderTransfer
    }

    val effectiveAvatarUrl: String
        get() = when (authMode) {
            AuthMode.GOOGLE -> googleCustomAvatarUrl.ifBlank {
                ProfilePhotoUrlNormalizer.toHighResUrl(userAvatarUrl)
            }
            AuthMode.GUEST -> guestAvatarUrl
        }

    val hasCustomAvatarOverride: Boolean
        get() = when (authMode) {
            AuthMode.GOOGLE -> googleCustomAvatarUrl.isNotBlank()
            AuthMode.GUEST -> guestAvatarUrl.isNotBlank()
        }
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val MONTHLY_BUDGET = doublePreferencesKey("monthly_budget")
        val MONTHLY_BUDGETS_BY_CURRENCY = stringPreferencesKey("monthly_budgets_by_currency")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_AVATAR_URL = stringPreferencesKey("user_avatar_url")
        val GUEST_AVATAR_URL = stringPreferencesKey("guest_avatar_url")
        val GOOGLE_CUSTOM_AVATAR_URL = stringPreferencesKey("google_custom_avatar_url")
        val AUTH_MODE = stringPreferencesKey("auth_mode")
        val HAS_COMPLETED_WELCOME = booleanPreferencesKey("has_completed_welcome")
        val HAS_REQUESTED_LAUNCH_PERMISSIONS = booleanPreferencesKey("has_requested_launch_permissions")
        val ENABLE_SUBCATEGORIES = booleanPreferencesKey("enable_subcategories")
        val AUTO_OPEN_KEYPAD = booleanPreferencesKey("auto_open_keypad")
        val DEFAULT_ACCOUNT_ID = longPreferencesKey("default_account_id")
        val START_OF_WEEK = stringPreferencesKey("start_of_week")
        val HAPTIC_ENABLED = booleanPreferencesKey("haptic_feedback_enabled")
        val NOTIF_BUDGET = booleanPreferencesKey("notif_budget_alerts")
        val NOTIF_CREDIT = booleanPreferencesKey("notif_credit_alerts")
        val NOTIF_LOAN = booleanPreferencesKey("notif_loan_reminders")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_PIN = stringPreferencesKey("app_lock_pin")
        val APP_LOCK_CREDENTIAL_HASH = stringPreferencesKey("app_lock_credential_hash")
        val APP_LOCK_CREDENTIAL_MODE = stringPreferencesKey("app_lock_credential_mode")
        val SECURITY_Q_NICKNAME_HASH = stringPreferencesKey("security_q_nickname_hash")
        val SECURITY_Q_FAV_PERSON_HASH = stringPreferencesKey("security_q_fav_person_hash")
        val SECURITY_Q_FAV_PLACE_HASH = stringPreferencesKey("security_q_fav_place_hash")
        val APP_LOCK_FAILED_ATTEMPTS = intPreferencesKey("app_lock_failed_attempts")
        val APP_LOCK_LOCKOUT_UNTIL = longPreferencesKey("app_lock_lockout_until_millis")
        val RECOVERY_FAILED_ATTEMPTS = intPreferencesKey("recovery_failed_attempts")
        val RECOVERY_LOCKOUT_UNTIL = longPreferencesKey("recovery_lockout_until_millis")
        val BIOMETRIC_UNLOCK_ENABLED = booleanPreferencesKey("biometric_unlock_enabled")
        val HOME_SECTION_ORDER = stringPreferencesKey("home_section_order")
        val HOME_SECTION_ORDER_VERSION = intPreferencesKey("home_section_order_version")
        val HIDDEN_HOME_SECTIONS = stringPreferencesKey("hidden_home_sections")
        val HOME_LAYOUT_STYLE = stringPreferencesKey("home_layout_style")
        val ACCOUNT_CARD_ORDER = stringPreferencesKey("account_card_order")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COLOUR_THEME = stringPreferencesKey("colour_theme")
        val CUSTOM_THEME_COLOR_ARGB = longPreferencesKey("custom_theme_color_argb")
        val CATEGORY_ORDER_EXPENSE = stringPreferencesKey("category_order_expense")
        val CATEGORY_ORDER_INCOME = stringPreferencesKey("category_order_income")
        val CATEGORY_ORDER_TRANSFER = stringPreferencesKey("category_order_transfer")
        val CATEGORY_SORT_MODE = stringPreferencesKey("category_sort_mode")
        val MANAGED_CATEGORIES_JSON = stringPreferencesKey("managed_categories_json")
        val DELETED_CATEGORY_IDS = stringPreferencesKey("deleted_category_ids")
        val MAIN_CURRENCY_CODE = stringPreferencesKey("main_currency_code")
        val SECONDARY_CURRENCY_CODE = stringPreferencesKey("secondary_currency_code")
        val USER_COUNTRY_CODE = stringPreferencesKey("user_country_code")
        val NOTIF_DAILY_ENABLED = booleanPreferencesKey("notif_daily_reminder_enabled")
        val NOTIF_DAILY_HOUR = intPreferencesKey("notif_daily_reminder_hour")
        val NOTIF_DAILY_MINUTE = intPreferencesKey("notif_daily_reminder_minute")
        val VOICE_ALERT_ENABLED = booleanPreferencesKey("voice_alert_enabled")
        val VOICE_ALERT_HONORIFIC = stringPreferencesKey("voice_alert_honorific")
        val NOTIF_LOAN_DAY_BEFORE = booleanPreferencesKey("notif_loan_day_before_enabled")
        val NOTIF_LOAN_HOUR = intPreferencesKey("notif_loan_reminder_hour")
        val NOTIF_LOAN_MINUTE = intPreferencesKey("notif_loan_reminder_minute")
        val NOTIF_HIGH_SPEND = booleanPreferencesKey("notif_high_spend_alert_enabled")
        val NOTIF_DAILY_SPEND_LIMIT = doublePreferencesKey("notif_daily_spend_limit")
        val NOTIFICATION_LOG_JSON = stringPreferencesKey("notification_log_json")
        val DRIVE_LAST_SYNCED_AT = longPreferencesKey("drive_last_synced_at_millis")
        val DRIVE_PENDING_SYNC = booleanPreferencesKey("drive_pending_sync")
        val DRIVE_LAST_LOCAL_MODIFIED_AT = longPreferencesKey("drive_last_local_modified_at_millis")
        val DRIVE_FOLDER_LINKED = booleanPreferencesKey("drive_folder_linked")
        val LAST_LOCAL_OWNER_EMAIL = stringPreferencesKey("last_local_owner_email")
        val CUSTOM_LABEL_TRANSLATIONS_JSON = stringPreferencesKey("custom_label_translations_json")
        val HIDE_BALANCES = booleanPreferencesKey("hide_balances")
        val FIRESTORE_PENDING_SYNC = booleanPreferencesKey("firestore_pending_sync")
        val FIRESTORE_PENDING_DELETES = stringPreferencesKey("firestore_pending_deletes")
        val FIRESTORE_LAST_SYNCED_AT = longPreferencesKey("firestore_last_synced_at_millis")
        val FIRESTORE_LAST_SYNC_ERROR = stringPreferencesKey("firestore_last_sync_error")
        val NOTIF_APP_UPDATE = booleanPreferencesKey("notif_app_update_enabled")
        val NOTIF_RECURRING_BILL = booleanPreferencesKey("notif_recurring_bill_enabled")
        val NOTIF_CATEGORY_BUDGET = booleanPreferencesKey("notif_category_budget_enabled")
        val NOTIF_SYNC_PROBLEM = booleanPreferencesKey("notif_sync_problem_enabled")
        val NOTIF_UNUSUAL_SPEND = booleanPreferencesKey("notif_unusual_spend_enabled")
        val NOTIF_LOW_WALLET_BALANCE = booleanPreferencesKey("notif_low_wallet_balance_enabled")
        val NOTIF_LOW_WALLET_THRESHOLD = doublePreferencesKey("notif_low_wallet_balance_threshold")
        val NOTIF_SAVINGS_GOAL = booleanPreferencesKey("notif_savings_goal_enabled")
        val NOTIF_PERIODIC_SUMMARY = booleanPreferencesKey("notif_periodic_summary_enabled")
        val NOTIF_BACKUP = booleanPreferencesKey("notif_backup_enabled")
        val LAST_USER_BACKUP_AT = longPreferencesKey("last_user_backup_at_millis")
        val RECURRING_BILLS_JSON = stringPreferencesKey("recurring_bills_json")
        val CATEGORY_CATALOG_SCHEMA_VERSION = intPreferencesKey("category_catalog_schema_version")
    }

    val userPrefs: Flow<UserPrefs> = context.dataStore.data.map { prefs ->
        val storedLangCode = prefs[Keys.LANGUAGE]
        val langCode = storedLangCode ?: AppLanguage.EN.code
        val lang = AppLanguage.fromCode(langCode)

        val startOfWeek = prefs[Keys.START_OF_WEEK]?.let { name ->
            runCatching { StartOfWeek.valueOf(name) }.getOrNull()
        } ?: StartOfWeek.SATURDAY

        val orderVersion = prefs[Keys.HOME_SECTION_ORDER_VERSION] ?: 1
        val rawOrderedSections = prefs[Keys.HOME_SECTION_ORDER]
            ?.split(",")
            ?.mapNotNull { runCatching { HomeSectionId.valueOf(it) }.getOrNull() }
            ?.let { list ->
                val missing = HomeSectionId.entries.filterNot { it in list }
                list + missing
            }
        val orderedSections = when {
            rawOrderedSections == null -> HomeSectionId.entries
            orderVersion < HOME_SECTION_ORDER_SCHEMA_VERSION &&
                rawOrderedSections == HomeSectionId.LEGACY_DEFAULT_ORDER -> HomeSectionId.entries
            else -> rawOrderedSections
        }

        val hiddenSections = prefs[Keys.HIDDEN_HOME_SECTIONS]
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?.mapNotNull { runCatching { HomeSectionId.valueOf(it) }.getOrNull() }
            ?.toSet()
            ?: emptySet()

        val authMode = prefs[Keys.AUTH_MODE]?.let { raw ->
            runCatching { AuthMode.valueOf(raw) }.getOrNull()
        } ?: AuthMode.GUEST

        val homeLayoutStyle = prefs[Keys.HOME_LAYOUT_STYLE]?.let { raw ->
            runCatching { HomeLayoutStyle.valueOf(raw) }.getOrNull()
        } ?: HomeLayoutStyle.WALLET_STACK

        val legacyDark = prefs[Keys.IS_DARK_THEME] ?: false
        val themeMode = prefs[Keys.THEME_MODE]?.let { raw ->
            runCatching { AppThemeMode.valueOf(raw) }.getOrNull()
        } ?: if (legacyDark) AppThemeMode.DARK else AppThemeMode.LIGHT

        val colourTheme = prefs[Keys.COLOUR_THEME]?.let { raw ->
            runCatching { AppColourTheme.valueOf(raw) }.getOrNull()
        } ?: AppColourTheme.SKY_CYAN

        UserPrefs(
            language = lang,
            hasExplicitLanguage = !storedLangCode.isNullOrBlank(),
            isDarkTheme = legacyDark,
            themeMode = themeMode,
            colourTheme = colourTheme,
            customThemeColorArgb = prefs[Keys.CUSTOM_THEME_COLOR_ARGB] ?: 0xFF0284C7L,
            monthlyBudget = prefs[Keys.MONTHLY_BUDGET] ?: 0.0,
            monthlyBudgetsByCurrency = decodeCurrencyBudgets(prefs[Keys.MONTHLY_BUDGETS_BY_CURRENCY] ?: ""),
            userName = (prefs[Keys.USER_NAME] ?: "").let { stored ->
                if (authMode == AuthMode.GUEST && stored == "Tahmid Hasan") "" else stored
            },
            userEmail = prefs[Keys.USER_EMAIL] ?: "",
            userAvatarUrl = prefs[Keys.USER_AVATAR_URL] ?: "",
            guestAvatarUrl = prefs[Keys.GUEST_AVATAR_URL] ?: "",
            googleCustomAvatarUrl = prefs[Keys.GOOGLE_CUSTOM_AVATAR_URL] ?: "",
            authMode = authMode,
            hasCompletedWelcome = prefs[Keys.HAS_COMPLETED_WELCOME] ?: false,
            hasRequestedLaunchPermissions = prefs[Keys.HAS_REQUESTED_LAUNCH_PERMISSIONS] ?: false,
            enableSubcategories = prefs[Keys.ENABLE_SUBCATEGORIES] ?: true,
            autoOpenKeypad = prefs[Keys.AUTO_OPEN_KEYPAD] ?: true,
            defaultAccountId = prefs[Keys.DEFAULT_ACCOUNT_ID] ?: 0L,
            startOfWeek = startOfWeek,
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_ENABLED] ?: true,
            notifBudgetAlerts = prefs[Keys.NOTIF_BUDGET] ?: true,
            notifCreditAlerts = prefs[Keys.NOTIF_CREDIT] ?: true,
            notifLoanReminders = prefs[Keys.NOTIF_LOAN] ?: true,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            appLockPin = prefs[Keys.APP_LOCK_PIN] ?: "",
            appLockCredentialHash = prefs[Keys.APP_LOCK_CREDENTIAL_HASH] ?: "",
            appLockCredentialMode = prefs[Keys.APP_LOCK_CREDENTIAL_MODE] ?: AppCredentialMode.PIN.name,
            securityQuestionNicknameHash = prefs[Keys.SECURITY_Q_NICKNAME_HASH] ?: "",
            securityQuestionFavPersonHash = prefs[Keys.SECURITY_Q_FAV_PERSON_HASH] ?: "",
            securityQuestionFavPlaceHash = prefs[Keys.SECURITY_Q_FAV_PLACE_HASH] ?: "",
            appLockFailedAttempts = prefs[Keys.APP_LOCK_FAILED_ATTEMPTS] ?: 0,
            appLockLockoutUntilMillis = prefs[Keys.APP_LOCK_LOCKOUT_UNTIL] ?: 0L,
            recoveryFailedAttempts = prefs[Keys.RECOVERY_FAILED_ATTEMPTS] ?: 0,
            recoveryLockoutUntilMillis = prefs[Keys.RECOVERY_LOCKOUT_UNTIL] ?: 0L,
            biometricUnlockEnabled = prefs[Keys.BIOMETRIC_UNLOCK_ENABLED] ?: false,
            homeSectionOrder = orderedSections,
            hiddenHomeSections = hiddenSections,
            homeLayoutStyle = homeLayoutStyle,
            accountOrder = prefs[Keys.ACCOUNT_CARD_ORDER]
                ?.split(",")
                ?.mapNotNull { it.trim().toLongOrNull() }
                ?.distinct()
                ?: emptyList(),
            categoryOrderExpense = prefs[Keys.CATEGORY_ORDER_EXPENSE]
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?: emptyList(),
            categoryOrderIncome = prefs[Keys.CATEGORY_ORDER_INCOME]
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?: emptyList(),
            categoryOrderTransfer = prefs[Keys.CATEGORY_ORDER_TRANSFER]
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?: emptyList(),
            categorySortMode = prefs[Keys.CATEGORY_SORT_MODE]?.let { raw ->
                runCatching { CategorySortMode.valueOf(raw) }.getOrNull()
            } ?: CategorySortMode.DEFAULT,
            managedCategoryOverrides = BuiltInCategoriesCatalog.decodeOverridesFromJson(
                prefs[Keys.MANAGED_CATEGORIES_JSON] ?: ""
            ),
            deletedCategoryIds = prefs[Keys.DELETED_CATEGORY_IDS]
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?.toSet()
                ?: emptySet(),
            mainCurrencyCode = AppCurrency.fromCode(prefs[Keys.MAIN_CURRENCY_CODE]).code,
            secondaryCurrencyCode = AppCurrency.fromCodeOrNull(prefs[Keys.SECONDARY_CURRENCY_CODE])?.code ?: "",
            userCountryCode = AppCountry.fromCode(prefs[Keys.USER_COUNTRY_CODE]).code,
            notifDailyReminderEnabled = prefs[Keys.NOTIF_DAILY_ENABLED] ?: true,
            notifDailyReminderHour = (prefs[Keys.NOTIF_DAILY_HOUR] ?: 21).coerceIn(0, 23),
            notifDailyReminderMinute = (prefs[Keys.NOTIF_DAILY_MINUTE] ?: 0).coerceIn(0, 59),
            voiceAlertEnabled = prefs[Keys.VOICE_ALERT_ENABLED] ?: false,
            voiceAlertHonorific = VoiceAlertHonorific.fromCode(prefs[Keys.VOICE_ALERT_HONORIFIC]),
            notifLoanDayBeforeEnabled = prefs[Keys.NOTIF_LOAN_DAY_BEFORE] ?: true,
            notifLoanReminderHour = (prefs[Keys.NOTIF_LOAN_HOUR] ?: 10).coerceIn(0, 23),
            notifLoanReminderMinute = (prefs[Keys.NOTIF_LOAN_MINUTE] ?: 0).coerceIn(0, 59),
            notifHighSpendAlertEnabled = prefs[Keys.NOTIF_HIGH_SPEND] ?: true,
            notifDailySpendLimit = (prefs[Keys.NOTIF_DAILY_SPEND_LIMIT] ?: 0.0).coerceAtLeast(0.0),
            notificationLogJson = prefs[Keys.NOTIFICATION_LOG_JSON] ?: "",
            driveLastSyncedAtMillis = prefs[Keys.DRIVE_LAST_SYNCED_AT] ?: 0L,
            drivePendingSync = prefs[Keys.DRIVE_PENDING_SYNC] ?: false,
            driveLastLocalModifiedAtMillis = prefs[Keys.DRIVE_LAST_LOCAL_MODIFIED_AT] ?: 0L,
            driveFolderLinked = prefs[Keys.DRIVE_FOLDER_LINKED] ?: false,
            lastLocalOwnerEmail = prefs[Keys.LAST_LOCAL_OWNER_EMAIL] ?: "",
            customLabelTranslationsJson = prefs[Keys.CUSTOM_LABEL_TRANSLATIONS_JSON] ?: "",
            hideBalances = prefs[Keys.HIDE_BALANCES] ?: false,
            firestorePendingSync = prefs[Keys.FIRESTORE_PENDING_SYNC] ?: false,
            firestorePendingDeletes = prefs[Keys.FIRESTORE_PENDING_DELETES]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?.toSet()
                ?: emptySet(),
            firestoreLastSyncedAtMillis = prefs[Keys.FIRESTORE_LAST_SYNCED_AT] ?: 0L,
            firestoreLastSyncError = prefs[Keys.FIRESTORE_LAST_SYNC_ERROR] ?: "",
            notifAppUpdateEnabled = prefs[Keys.NOTIF_APP_UPDATE] ?: true,
            notifRecurringBillEnabled = prefs[Keys.NOTIF_RECURRING_BILL] ?: true,
            notifCategoryBudgetEnabled = prefs[Keys.NOTIF_CATEGORY_BUDGET] ?: true,
            notifSyncProblemEnabled = prefs[Keys.NOTIF_SYNC_PROBLEM] ?: true,
            notifUnusualSpendEnabled = prefs[Keys.NOTIF_UNUSUAL_SPEND] ?: true,
            notifLowWalletBalanceEnabled = prefs[Keys.NOTIF_LOW_WALLET_BALANCE] ?: true,
            notifLowWalletBalanceThreshold = (prefs[Keys.NOTIF_LOW_WALLET_THRESHOLD] ?: 0.0).coerceAtLeast(0.0),
            notifSavingsGoalEnabled = prefs[Keys.NOTIF_SAVINGS_GOAL] ?: true,
            notifPeriodicSummaryEnabled = prefs[Keys.NOTIF_PERIODIC_SUMMARY] ?: true,
            notifBackupEnabled = prefs[Keys.NOTIF_BACKUP] ?: true,
            lastUserBackupAtMillis = (prefs[Keys.LAST_USER_BACKUP_AT] ?: 0L).coerceAtLeast(0L),
            recurringBills = RecurringBillItem.decodeListFromJson(prefs[Keys.RECURRING_BILLS_JSON] ?: ""),
            categoryCatalogSchemaVersion = prefs[Keys.CATEGORY_CATALOG_SCHEMA_VERSION] ?: 0
        ).also { resolved ->
            StartupThemeCache.syncFromPrefs(context, resolved)
            if (resolved.customLabelTranslationsJson.isNotBlank()) {
                com.example.localization.CustomLabelLocalizationEngine.hydratePersistentTranslations(
                    resolved.customLabelTranslationsJson
                )
            }
        }
    }

    suspend fun setCustomLabelTranslationsJson(json: String) {
        context.dataStore.edit { prefs ->
            if (json.isBlank()) {
                prefs.remove(Keys.CUSTOM_LABEL_TRANSLATIONS_JSON)
            } else {
                prefs[Keys.CUSTOM_LABEL_TRANSLATIONS_JSON] = json
            }
        }
    }

    suspend fun setHideBalances(hidden: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HIDE_BALANCES] = hidden
        }
    }

    suspend fun toggleLanguage(current: AppLanguage) {
        val next = if (current == AppLanguage.EN) AppLanguage.BN else AppLanguage.EN
        StartupThemeCache.writeLanguage(context, next)
        context.dataStore.edit { it[Keys.LANGUAGE] = next.code }
    }

    suspend fun setLanguage(language: AppLanguage) {
        StartupThemeCache.writeLanguage(context, language)
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun toggleDarkTheme(currentDark: Boolean) {
        val nextDark = !currentDark
        val nextMode = if (nextDark) AppThemeMode.DARK else AppThemeMode.LIGHT
        StartupThemeCache.writeThemeMode(context, nextMode)
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_DARK_THEME] = nextDark
            prefs[Keys.THEME_MODE] = nextMode.name
        }
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        val nextMode = if (isDark) AppThemeMode.DARK else AppThemeMode.LIGHT
        StartupThemeCache.writeThemeMode(context, nextMode)
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_DARK_THEME] = isDark
            prefs[Keys.THEME_MODE] = nextMode.name
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        StartupThemeCache.writeThemeMode(context, mode)
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
            if (mode != AppThemeMode.AUTO) {
                prefs[Keys.IS_DARK_THEME] = (mode == AppThemeMode.DARK)
            }
        }
    }

    suspend fun setColourTheme(theme: AppColourTheme) {
        StartupThemeCache.writeColourTheme(context, theme)
        context.dataStore.edit { it[Keys.COLOUR_THEME] = theme.name }
    }

    suspend fun setCustomThemeColor(colorArgb: Long) {
        val opaqueArgb = colorArgb or 0xFF000000L
        StartupThemeCache.writeCustomThemeColor(context, opaqueArgb)
        context.dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_THEME_COLOR_ARGB] = opaqueArgb
            prefs[Keys.COLOUR_THEME] = AppColourTheme.CUSTOM.name
        }
    }

    suspend fun updateProfileAndBudget(userName: String, monthlyBudget: Double) {
        context.dataStore.edit { prefs ->
            if (userName.isNotBlank()) prefs[Keys.USER_NAME] = userName.trim()
            if (monthlyBudget > 0.0) {
                prefs[Keys.MONTHLY_BUDGET] = monthlyBudget
                val mainCode = AppCurrency.fromCode(prefs[Keys.MAIN_CURRENCY_CODE]).code
                val existing = decodeCurrencyBudgets(prefs[Keys.MONTHLY_BUDGETS_BY_CURRENCY] ?: "").toMutableMap()
                existing[mainCode] = monthlyBudget
                prefs[Keys.MONTHLY_BUDGETS_BY_CURRENCY] = encodeCurrencyBudgets(existing)
            }
        }
    }

    suspend fun updateProfileAndCurrencyBudgets(
        userName: String,
        budgetsByCurrency: Map<String, Double>
    ) {
        context.dataStore.edit { prefs ->
            if (userName.isNotBlank()) prefs[Keys.USER_NAME] = userName.trim()
            val merged = decodeCurrencyBudgets(prefs[Keys.MONTHLY_BUDGETS_BY_CURRENCY] ?: "").toMutableMap()
            budgetsByCurrency.forEach { (rawCode, rawAmount) ->
                if (rawAmount.isFinite()) {
                    val code = AppCurrency.fromCode(rawCode).code
                    merged[code] = rawAmount.coerceAtLeast(0.0)
                }
            }
            prefs[Keys.MONTHLY_BUDGETS_BY_CURRENCY] = encodeCurrencyBudgets(merged)
            val mainCode = AppCurrency.fromCode(prefs[Keys.MAIN_CURRENCY_CODE]).code
            merged[mainCode]?.let { mainBudget ->
                prefs[Keys.MONTHLY_BUDGET] = mainBudget.coerceAtLeast(0.0)
            }
        }
    }

    suspend fun updateCurrencyMonthlyBudget(currencyCode: String, budget: Double) {
        if (!budget.isFinite()) return
        val normalizedCode = AppCurrency.fromCode(currencyCode).code
        val safeBudget = budget.coerceAtLeast(0.0)
        context.dataStore.edit { prefs ->
            val merged = decodeCurrencyBudgets(prefs[Keys.MONTHLY_BUDGETS_BY_CURRENCY] ?: "").toMutableMap()
            merged[normalizedCode] = safeBudget
            prefs[Keys.MONTHLY_BUDGETS_BY_CURRENCY] = encodeCurrencyBudgets(merged)
            val mainCode = AppCurrency.fromCode(prefs[Keys.MAIN_CURRENCY_CODE]).code
            if (normalizedCode == mainCode) {
                prefs[Keys.MONTHLY_BUDGET] = safeBudget
            }
        }
    }

    suspend fun updateDisplayName(userName: String) {
        val trimmed = userName.trim()
        if (trimmed.isNotEmpty()) {
            context.dataStore.edit { it[Keys.USER_NAME] = trimmed }
        }
    }

    suspend fun setGuestAvatarUrl(avatarUrl: String) {
        context.dataStore.edit { it[Keys.GUEST_AVATAR_URL] = avatarUrl.trim() }
    }

    suspend fun setCustomAvatarForMode(avatarValue: String, authMode: AuthMode) {
        context.dataStore.edit { prefs ->
            when (authMode) {
                AuthMode.GOOGLE -> prefs[Keys.GOOGLE_CUSTOM_AVATAR_URL] = avatarValue.trim()
                AuthMode.GUEST -> prefs[Keys.GUEST_AVATAR_URL] = avatarValue.trim()
            }
        }
    }

    suspend fun completeWelcomeAsGuest(guestDisplayName: String? = null) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HAS_COMPLETED_WELCOME] = true
            prefs[Keys.AUTH_MODE] = AuthMode.GUEST.name
            if (!guestDisplayName.isNullOrBlank()) {
                prefs[Keys.USER_NAME] = guestDisplayName.trim()
            }
        }
    }

    suspend fun setLaunchPermissionsRequested(requested: Boolean = true) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HAS_REQUESTED_LAUNCH_PERMISSIONS] = requested
        }
    }

    suspend fun linkGoogleAccount(
        displayName: String,
        email: String,
        avatarUrl: String
    ) {
        val normalizedEmail = email.trim()
        context.dataStore.edit { prefs ->
            val existingEmail = prefs[Keys.USER_EMAIL].orEmpty().trim().lowercase()
            val isSameAccount = existingEmail.isNotBlank() &&
                normalizedEmail.isNotBlank() &&
                existingEmail == normalizedEmail.lowercase()
            val existingAvatar = if (isSameAccount) prefs[Keys.USER_AVATAR_URL].orEmpty() else ""
            val resolvedHighResAvatar = ProfilePhotoUrlNormalizer.mergePreservingHighRes(
                incomingUrl = avatarUrl,
                existingUrl = existingAvatar
            )

            prefs[Keys.HAS_COMPLETED_WELCOME] = true
            prefs[Keys.AUTH_MODE] = AuthMode.GOOGLE.name
            if (displayName.isNotBlank()) prefs[Keys.USER_NAME] = displayName.trim()
            prefs[Keys.USER_EMAIL] = normalizedEmail
            prefs[Keys.LAST_LOCAL_OWNER_EMAIL] = normalizedEmail.lowercase()
            prefs[Keys.USER_AVATAR_URL] = resolvedHighResAvatar
            if (!isSameAccount) {
                prefs[Keys.GOOGLE_CUSTOM_AVATAR_URL] = ""
            }
        }
    }

    /**
     * Silently upgrades any previously stored low-resolution Google avatar URL (e.g. `=s96-c`)
     * to a sharp high-resolution URL (`=s400-c`) or backfills from Firebase Auth if blank,
     * without overwriting any custom avatar override.
     */
    suspend fun upgradeStoredGoogleAvatarIfNeeded(fallbackPhotoUrl: String = "") {
        context.dataStore.edit { prefs ->
            if (prefs[Keys.AUTH_MODE] != AuthMode.GOOGLE.name) return@edit
            val currentStored = prefs[Keys.USER_AVATAR_URL].orEmpty()
            val upgraded = ProfilePhotoUrlNormalizer.mergePreservingHighRes(
                incomingUrl = currentStored,
                existingUrl = fallbackPhotoUrl
            )
            if (upgraded.isNotBlank() && upgraded != currentStored) {
                prefs[Keys.USER_AVATAR_URL] = upgraded
            }
        }
    }

    /**
     * Clears user-scoped financial preferences and Drive sync watermarks when switching
     * from one Gmail user to another on the same device so each user's local state stays isolated.
     */
    suspend fun resetUserScopedPrefsForAccountSwitch() {
        context.dataStore.edit { prefs ->
            prefs[Keys.MONTHLY_BUDGET] = 0.0
            prefs[Keys.MONTHLY_BUDGETS_BY_CURRENCY] = ""
            prefs[Keys.DEFAULT_ACCOUNT_ID] = 0L
            prefs[Keys.ACCOUNT_CARD_ORDER] = ""
            prefs.remove(Keys.CATEGORY_ORDER_EXPENSE)
            prefs.remove(Keys.CATEGORY_ORDER_INCOME)
            prefs.remove(Keys.CATEGORY_ORDER_TRANSFER)
            prefs[Keys.CATEGORY_SORT_MODE] = CategorySortMode.DEFAULT.name
            prefs.remove(Keys.MANAGED_CATEGORIES_JSON)
            prefs.remove(Keys.DELETED_CATEGORY_IDS)
            prefs.remove(Keys.HOME_SECTION_ORDER)
            prefs.remove(Keys.HIDDEN_HOME_SECTIONS)
            prefs[Keys.HOME_LAYOUT_STYLE] = HomeLayoutStyle.WALLET_STACK.name
            prefs[Keys.NOTIFICATION_LOG_JSON] = ""
            prefs[Keys.DRIVE_PENDING_SYNC] = false
            prefs[Keys.DRIVE_FOLDER_LINKED] = false
            prefs[Keys.DRIVE_LAST_SYNCED_AT] = 0L
            prefs[Keys.DRIVE_LAST_LOCAL_MODIFIED_AT] = 0L
            prefs[Keys.FIRESTORE_PENDING_SYNC] = false
            prefs.remove(Keys.FIRESTORE_PENDING_DELETES)
            prefs[Keys.FIRESTORE_LAST_SYNCED_AT] = 0L
            prefs.remove(Keys.FIRESTORE_LAST_SYNC_ERROR)
            prefs.remove(Keys.RECURRING_BILLS_JSON)
            prefs[Keys.NOTIF_LOW_WALLET_THRESHOLD] = 0.0
            prefs[Keys.LAST_USER_BACKUP_AT] = 0L
        }
    }

    suspend fun unlinkGoogleAccount() {
        context.dataStore.edit { prefs ->
            val currentEmail = prefs[Keys.USER_EMAIL].orEmpty().trim().lowercase()
            if (currentEmail.isNotBlank()) {
                prefs[Keys.LAST_LOCAL_OWNER_EMAIL] = currentEmail
            }
            prefs[Keys.AUTH_MODE] = AuthMode.GUEST.name
            prefs[Keys.USER_NAME] = ""
            prefs[Keys.USER_EMAIL] = ""
            prefs[Keys.USER_AVATAR_URL] = ""
            prefs[Keys.GOOGLE_CUSTOM_AVATAR_URL] = ""
            prefs[Keys.DRIVE_PENDING_SYNC] = false
            prefs[Keys.DRIVE_FOLDER_LINKED] = false
            prefs[Keys.DRIVE_LAST_SYNCED_AT] = 0L
            prefs[Keys.FIRESTORE_PENDING_SYNC] = false
            prefs.remove(Keys.FIRESTORE_PENDING_DELETES)
            prefs.remove(Keys.FIRESTORE_LAST_SYNC_ERROR)
        }
    }

    /**
     * Cleanly wipes all personal local preferences, profile customizations, card/category
     * arrangements, budgets, theme/colour customizations, and sync watermarks from this device.
     *
     * Used after confirmed cloud sync on Google logout/switch-to-guest, when starting fresh Guest
     * mode, and before signing into a Google account so guest entries never bleed into cloud data.
     * Preserves device language and launch-permission prompt state.
     */
    suspend fun clearAllPersonalData(returnToWelcome: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HAS_COMPLETED_WELCOME] = !returnToWelcome
            prefs[Keys.AUTH_MODE] = AuthMode.GUEST.name
            prefs[Keys.USER_NAME] = ""
            prefs[Keys.USER_EMAIL] = ""
            prefs[Keys.USER_AVATAR_URL] = ""
            prefs[Keys.GUEST_AVATAR_URL] = ""
            prefs[Keys.GOOGLE_CUSTOM_AVATAR_URL] = ""
            prefs[Keys.LAST_LOCAL_OWNER_EMAIL] = ""

            // Budgets & accounts/cards arrangement
            prefs[Keys.MONTHLY_BUDGET] = 0.0
            prefs[Keys.MONTHLY_BUDGETS_BY_CURRENCY] = ""
            prefs[Keys.DEFAULT_ACCOUNT_ID] = 0L
            prefs[Keys.ACCOUNT_CARD_ORDER] = ""

            // Custom categories, subcategories, ordering & deleted built-ins
            prefs.remove(Keys.CATEGORY_ORDER_EXPENSE)
            prefs.remove(Keys.CATEGORY_ORDER_INCOME)
            prefs.remove(Keys.CATEGORY_ORDER_TRANSFER)
            prefs[Keys.CATEGORY_SORT_MODE] = CategorySortMode.DEFAULT.name
            prefs.remove(Keys.MANAGED_CATEGORIES_JSON)
            prefs.remove(Keys.DELETED_CATEGORY_IDS)

            // Home dashboard & theme/profile customizations
            prefs.remove(Keys.HOME_SECTION_ORDER)
            prefs.remove(Keys.HOME_SECTION_ORDER_VERSION)
            prefs.remove(Keys.HIDDEN_HOME_SECTIONS)
            prefs[Keys.HOME_LAYOUT_STYLE] = HomeLayoutStyle.WALLET_STACK.name
            prefs[Keys.IS_DARK_THEME] = false
            prefs[Keys.THEME_MODE] = AppThemeMode.LIGHT.name
            prefs[Keys.COLOUR_THEME] = AppColourTheme.SKY_CYAN.name
            prefs[Keys.CUSTOM_THEME_COLOR_ARGB] = 0xFF0284C7L
            prefs[Keys.MAIN_CURRENCY_CODE] = "BDT"
            prefs[Keys.SECONDARY_CURRENCY_CODE] = ""
            prefs[Keys.USER_COUNTRY_CODE] = "BD"
            prefs[Keys.ENABLE_SUBCATEGORIES] = true
            prefs[Keys.AUTO_OPEN_KEYPAD] = true
            prefs[Keys.START_OF_WEEK] = StartOfWeek.SATURDAY.name
            prefs[Keys.HAPTIC_ENABLED] = true
            prefs[Keys.HIDE_BALANCES] = false
            prefs.remove(Keys.CUSTOM_LABEL_TRANSLATIONS_JSON)

            // Notification & reminder customizations
            prefs[Keys.NOTIF_BUDGET] = true
            prefs[Keys.NOTIF_CREDIT] = true
            prefs[Keys.NOTIF_LOAN] = true
            prefs[Keys.NOTIF_DAILY_ENABLED] = true
            prefs[Keys.NOTIF_DAILY_HOUR] = 21
            prefs[Keys.NOTIF_DAILY_MINUTE] = 0
            prefs[Keys.VOICE_ALERT_ENABLED] = false
            prefs[Keys.VOICE_ALERT_HONORIFIC] = VoiceAlertHonorific.SIR.code
            prefs[Keys.NOTIF_LOAN_DAY_BEFORE] = true
            prefs[Keys.NOTIF_LOAN_HOUR] = 10
            prefs[Keys.NOTIF_LOAN_MINUTE] = 0
            prefs[Keys.NOTIF_HIGH_SPEND] = true
            prefs[Keys.NOTIF_DAILY_SPEND_LIMIT] = 0.0
            prefs[Keys.NOTIF_APP_UPDATE] = true
            prefs[Keys.NOTIF_RECURRING_BILL] = true
            prefs[Keys.NOTIF_CATEGORY_BUDGET] = true
            prefs[Keys.NOTIF_SYNC_PROBLEM] = true
            prefs[Keys.NOTIF_UNUSUAL_SPEND] = true
            prefs[Keys.NOTIF_LOW_WALLET_BALANCE] = true
            prefs[Keys.NOTIF_LOW_WALLET_THRESHOLD] = 0.0
            prefs[Keys.NOTIF_SAVINGS_GOAL] = true
            prefs[Keys.NOTIF_PERIODIC_SUMMARY] = true
            prefs[Keys.NOTIF_BACKUP] = true
            prefs[Keys.LAST_USER_BACKUP_AT] = 0L
            prefs.remove(Keys.RECURRING_BILLS_JSON)
            prefs[Keys.NOTIFICATION_LOG_JSON] = ""

            // Cloud sync state & watermarks
            prefs[Keys.DRIVE_PENDING_SYNC] = false
            prefs[Keys.DRIVE_FOLDER_LINKED] = false
            prefs[Keys.DRIVE_LAST_SYNCED_AT] = 0L
            prefs[Keys.DRIVE_LAST_LOCAL_MODIFIED_AT] = 0L
            prefs[Keys.FIRESTORE_PENDING_SYNC] = false
            prefs.remove(Keys.FIRESTORE_PENDING_DELETES)
            prefs[Keys.FIRESTORE_LAST_SYNCED_AT] = 0L
            prefs.remove(Keys.FIRESTORE_LAST_SYNC_ERROR)
        }
        StartupThemeCache.writeThemeMode(context, AppThemeMode.LIGHT)
        StartupThemeCache.writeColourTheme(context, AppColourTheme.SKY_CYAN)
        StartupThemeCache.writeCustomThemeColor(context, 0xFF0284C7L)
    }

    /**
     * Cleanly logs out the active guest session and returns to the initial startup welcome screen.
     */
    suspend fun logOut() {
        context.dataStore.edit { prefs ->
            prefs[Keys.HAS_COMPLETED_WELCOME] = false
            prefs[Keys.AUTH_MODE] = AuthMode.GUEST.name
            prefs[Keys.USER_EMAIL] = ""
            prefs[Keys.USER_AVATAR_URL] = ""
            prefs[Keys.GOOGLE_CUSTOM_AVATAR_URL] = ""
            prefs[Keys.DRIVE_PENDING_SYNC] = false
            prefs[Keys.DRIVE_FOLDER_LINKED] = false
            prefs[Keys.DRIVE_LAST_SYNCED_AT] = 0L
            prefs[Keys.FIRESTORE_PENDING_SYNC] = false
            prefs.remove(Keys.FIRESTORE_PENDING_DELETES)
            prefs.remove(Keys.FIRESTORE_LAST_SYNC_ERROR)
        }
    }

    suspend fun markFirestoreSyncPending(deletedDocKey: String? = null) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FIRESTORE_PENDING_SYNC] = true
            val cleanKey = deletedDocKey?.trim().orEmpty()
            if (cleanKey.isNotEmpty()) {
                val existing = (prefs[Keys.FIRESTORE_PENDING_DELETES] ?: "")
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .toMutableSet()
                existing.add(cleanKey)
                prefs[Keys.FIRESTORE_PENDING_DELETES] = existing.joinToString(",")
            }
        }
    }

    suspend fun removePendingFirestoreDelete(deletedDocKey: String) {
        val cleanKey = deletedDocKey.trim()
        if (cleanKey.isEmpty()) return
        context.dataStore.edit { prefs ->
            val remaining = (prefs[Keys.FIRESTORE_PENDING_DELETES] ?: "")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() && it != cleanKey }
            if (remaining.isEmpty()) {
                prefs.remove(Keys.FIRESTORE_PENDING_DELETES)
            } else {
                prefs[Keys.FIRESTORE_PENDING_DELETES] = remaining.joinToString(",")
            }
        }
    }

    suspend fun recordFirestoreSyncFailure(errorMessage: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FIRESTORE_PENDING_SYNC] = true
            prefs[Keys.FIRESTORE_LAST_SYNC_ERROR] = errorMessage.trim().take(240)
        }
    }

    suspend fun markFirestoreSynced(syncedAtMillis: Long = System.currentTimeMillis()) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FIRESTORE_PENDING_SYNC] = false
            prefs.remove(Keys.FIRESTORE_PENDING_DELETES)
            prefs[Keys.FIRESTORE_LAST_SYNCED_AT] = syncedAtMillis
            prefs.remove(Keys.FIRESTORE_LAST_SYNC_ERROR)
        }
    }

    suspend fun clearFirestoreSyncState() {
        context.dataStore.edit { prefs ->
            prefs[Keys.FIRESTORE_PENDING_SYNC] = false
            prefs.remove(Keys.FIRESTORE_PENDING_DELETES)
            prefs.remove(Keys.FIRESTORE_LAST_SYNC_ERROR)
        }
    }

    suspend fun markDriveSyncPending(modifiedAtMillis: Long = System.currentTimeMillis()) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DRIVE_PENDING_SYNC] = true
            prefs[Keys.DRIVE_LAST_LOCAL_MODIFIED_AT] = modifiedAtMillis
        }
    }

    suspend fun markDriveSynced(syncedAtMillis: Long, clearPending: Boolean = true) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DRIVE_LAST_SYNCED_AT] = syncedAtMillis
            prefs[Keys.DRIVE_FOLDER_LINKED] = true
            if (clearPending) {
                prefs[Keys.DRIVE_PENDING_SYNC] = false
            }
            if ((prefs[Keys.DRIVE_LAST_LOCAL_MODIFIED_AT] ?: 0L) < syncedAtMillis) {
                prefs[Keys.DRIVE_LAST_LOCAL_MODIFIED_AT] = syncedAtMillis
            }
        }
    }

    suspend fun clearDriveSyncState() {
        context.dataStore.edit { prefs ->
            prefs[Keys.DRIVE_PENDING_SYNC] = false
            prefs[Keys.DRIVE_FOLDER_LINKED] = false
            prefs[Keys.DRIVE_LAST_SYNCED_AT] = 0L
        }
    }

    suspend fun setEnableSubcategories(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ENABLE_SUBCATEGORIES] = enabled }
    }

    suspend fun setAutoOpenKeypad(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_OPEN_KEYPAD] = enabled }
    }

    suspend fun setDefaultAccountId(accountId: Long) {
        context.dataStore.edit { it[Keys.DEFAULT_ACCOUNT_ID] = accountId }
    }

    suspend fun setStartOfWeek(startOfWeek: StartOfWeek) {
        context.dataStore.edit { it[Keys.START_OF_WEEK] = startOfWeek.name }
    }

    suspend fun setMainCurrency(currencyCode: String) {
        val normalized = AppCurrency.fromCode(currencyCode).code
        context.dataStore.edit { prefs ->
            val previousMain = AppCurrency.fromCode(prefs[Keys.MAIN_CURRENCY_CODE]).code
            val budgets = decodeCurrencyBudgets(prefs[Keys.MONTHLY_BUDGETS_BY_CURRENCY] ?: "").toMutableMap()
            val legacyMainBudget = prefs[Keys.MONTHLY_BUDGET] ?: 0.0
            if (previousMain !in budgets && legacyMainBudget > 0.0) {
                budgets[previousMain] = legacyMainBudget
            }
            prefs[Keys.MAIN_CURRENCY_CODE] = normalized
            prefs[Keys.MONTHLY_BUDGETS_BY_CURRENCY] = encodeCurrencyBudgets(budgets)
            prefs[Keys.MONTHLY_BUDGET] = budgets[normalized] ?: 0.0
            // If user picked the same currency as secondary, clear secondary so they don't duplicate
            if (prefs[Keys.SECONDARY_CURRENCY_CODE]?.equals(normalized, ignoreCase = true) == true) {
                prefs[Keys.SECONDARY_CURRENCY_CODE] = ""
            }
        }
    }

    suspend fun setSecondaryCurrency(currencyCode: String) {
        val normalized = AppCurrency.fromCodeOrNull(currencyCode)?.code ?: ""
        context.dataStore.edit { prefs ->
            val currentMain = AppCurrency.fromCode(prefs[Keys.MAIN_CURRENCY_CODE]).code
            prefs[Keys.SECONDARY_CURRENCY_CODE] = if (normalized.equals(currentMain, ignoreCase = true)) {
                ""
            } else {
                normalized
            }
        }
    }

    suspend fun setUserCountryCode(countryCode: String) {
        val normalized = AppCountry.fromCode(countryCode).code
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_COUNTRY_CODE] = normalized
        }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTIC_ENABLED] = enabled }
    }

    suspend fun setNotificationPreferences(budget: Boolean, credit: Boolean, loan: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIF_BUDGET] = budget
            prefs[Keys.NOTIF_CREDIT] = credit
            prefs[Keys.NOTIF_LOAN] = loan
        }
    }

    suspend fun setDailyReminderConfig(enabled: Boolean, hour: Int, minute: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIF_DAILY_ENABLED] = enabled
            prefs[Keys.NOTIF_DAILY_HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.NOTIF_DAILY_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setVoiceAlertEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.VOICE_ALERT_ENABLED] = enabled
        }
    }

    suspend fun setVoiceAlertHonorific(honorific: VoiceAlertHonorific) {
        context.dataStore.edit { prefs ->
            prefs[Keys.VOICE_ALERT_HONORIFIC] = honorific.code
        }
    }

    suspend fun setLoanDayBeforeEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIF_LOAN_DAY_BEFORE] = enabled
        }
    }

    suspend fun setLoanReminderTime(hour: Int, minute: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIF_LOAN_HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.NOTIF_LOAN_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setHighSpendAlertConfig(enabled: Boolean, dailyLimit: Double = 0.0) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIF_HIGH_SPEND] = enabled
            if (dailyLimit >= 0.0) {
                prefs[Keys.NOTIF_DAILY_SPEND_LIMIT] = dailyLimit
            }
        }
    }

    suspend fun setAppUpdateNotifEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIF_APP_UPDATE] = enabled
        }
    }

    suspend fun setRecurringBillNotifEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIF_RECURRING_BILL] = enabled
        }
    }

    suspend fun setCategoryBudgetNotifEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIF_CATEGORY_BUDGET] = enabled
        }
    }

    suspend fun setSyncProblemNotifEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIF_SYNC_PROBLEM] = enabled
        }
    }

    suspend fun setUnusualSpendNotifEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIF_UNUSUAL_SPEND] = enabled
        }
    }

    suspend fun setLowWalletBalanceNotifEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIF_LOW_WALLET_BALANCE] = enabled
        }
    }

    suspend fun setLowWalletBalanceThreshold(threshold: Double) {
        if (!threshold.isFinite()) return
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIF_LOW_WALLET_THRESHOLD] = threshold.coerceAtLeast(0.0)
        }
    }

    suspend fun setSavingsGoalNotifEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIF_SAVINGS_GOAL] = enabled
        }
    }

    suspend fun setPeriodicSummaryNotifEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIF_PERIODIC_SUMMARY] = enabled
        }
    }

    suspend fun setBackupNotifEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIF_BACKUP] = enabled
        }
    }

    suspend fun recordSuccessfulUserBackup(timestampMillis: Long = System.currentTimeMillis()) {
        if (timestampMillis <= 0L) return
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_USER_BACKUP_AT] = timestampMillis
        }
    }

    suspend fun saveRecurringBills(bills: List<RecurringBillItem>) {
        context.dataStore.edit { prefs ->
            if (bills.isEmpty()) {
                prefs.remove(Keys.RECURRING_BILLS_JSON)
            } else {
                prefs[Keys.RECURRING_BILLS_JSON] = RecurringBillItem.encodeListToJson(bills)
            }
        }
    }

    suspend fun upsertRecurringBill(bill: RecurringBillItem) {
        context.dataStore.edit { prefs ->
            val current = RecurringBillItem.decodeListFromJson(prefs[Keys.RECURRING_BILLS_JSON] ?: "")
            val updated = current.filterNot { it.id == bill.id } + bill
            prefs[Keys.RECURRING_BILLS_JSON] = RecurringBillItem.encodeListToJson(updated)
        }
    }

    suspend fun deleteRecurringBill(billId: String) {
        context.dataStore.edit { prefs ->
            val current = RecurringBillItem.decodeListFromJson(prefs[Keys.RECURRING_BILLS_JSON] ?: "")
            val updated = current.filterNot { it.id == billId }
            if (updated.isEmpty()) {
                prefs.remove(Keys.RECURRING_BILLS_JSON)
            } else {
                prefs[Keys.RECURRING_BILLS_JSON] = RecurringBillItem.encodeListToJson(updated)
            }
        }
    }

    suspend fun appendNotificationLogEntry(item: com.example.notifications.NotificationLogItem) {
        context.dataStore.edit { prefs ->
            val current = com.example.notifications.NotificationLogItem
                .decodeListFromJson(prefs[Keys.NOTIFICATION_LOG_JSON] ?: "")
                .filterNot { it.id == item.id }
            val updated = (listOf(item) + current)
                .take(com.example.notifications.NotificationLogItem.MAX_STORED_ITEMS)
            prefs[Keys.NOTIFICATION_LOG_JSON] =
                com.example.notifications.NotificationLogItem.encodeListToJson(updated)
        }
    }

    suspend fun clearNotificationLog() {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATION_LOG_JSON] = ""
        }
    }

    suspend fun setAppLock(enabled: Boolean, pin: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = enabled
            if (enabled && pin.length in 4..AppPinSecurityManager.MAX_PIN_LENGTH && pin.all { it.isDigit() }) {
                prefs[Keys.APP_LOCK_CREDENTIAL_HASH] = AppPinSecurityManager.hashSecret(pin)
                prefs[Keys.APP_LOCK_CREDENTIAL_MODE] = AppCredentialMode.PIN.name
                prefs[Keys.APP_LOCK_PIN] = ""
                prefs[Keys.APP_LOCK_FAILED_ATTEMPTS] = 0
                prefs[Keys.APP_LOCK_LOCKOUT_UNTIL] = 0L
            }
        }
    }

    suspend fun setupAppCredentialWithSecurityQuestions(
        credential: String,
        mode: AppCredentialMode,
        childhoodNickname: String,
        favouritePerson: String,
        favouritePlace: String
    ) {
        require(AppPinSecurityManager.validateCredential(credential, mode)) {
            "Invalid app PIN or password"
        }
        val credentialHash = AppPinSecurityManager.hashSecret(credential)
        val q1Hash = AppPinSecurityManager.hashSecurityAnswer(childhoodNickname)
        val q2Hash = AppPinSecurityManager.hashSecurityAnswer(favouritePerson)
        val q3Hash = AppPinSecurityManager.hashSecurityAnswer(favouritePlace)

        context.dataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = true
            prefs[Keys.APP_LOCK_PIN] = "" // Never store plaintext PIN
            prefs[Keys.APP_LOCK_CREDENTIAL_HASH] = credentialHash
            prefs[Keys.APP_LOCK_CREDENTIAL_MODE] = mode.name
            prefs[Keys.SECURITY_Q_NICKNAME_HASH] = q1Hash
            prefs[Keys.SECURITY_Q_FAV_PERSON_HASH] = q2Hash
            prefs[Keys.SECURITY_Q_FAV_PLACE_HASH] = q3Hash
            prefs[Keys.APP_LOCK_FAILED_ATTEMPTS] = 0
            prefs[Keys.APP_LOCK_LOCKOUT_UNTIL] = 0L
            prefs[Keys.RECOVERY_FAILED_ATTEMPTS] = 0
            prefs[Keys.RECOVERY_LOCKOUT_UNTIL] = 0L
        }
    }

    /**
     * Resets the App PIN / Password after all 3 security questions have been verified.
     * Preserves all financial records (wallets, transactions, budgets, goals, dues) untouched.
     */
    suspend fun resetAppCredentialAfterRecovery(
        newCredential: String,
        mode: AppCredentialMode
    ) {
        require(AppPinSecurityManager.validateCredential(newCredential, mode)) {
            "Invalid replacement app PIN or password"
        }
        val credentialHash = AppPinSecurityManager.hashSecret(newCredential)
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = true
            prefs[Keys.APP_LOCK_PIN] = ""
            prefs[Keys.APP_LOCK_CREDENTIAL_HASH] = credentialHash
            prefs[Keys.APP_LOCK_CREDENTIAL_MODE] = mode.name
            prefs[Keys.APP_LOCK_FAILED_ATTEMPTS] = 0
            prefs[Keys.APP_LOCK_LOCKOUT_UNTIL] = 0L
            prefs[Keys.RECOVERY_FAILED_ATTEMPTS] = 0
            prefs[Keys.RECOVERY_LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun recordAppLockFailedAttempt(nowMillis: Long = System.currentTimeMillis()) {
        context.dataStore.edit { prefs ->
            val prev = prefs[Keys.APP_LOCK_FAILED_ATTEMPTS] ?: 0
            val update = AppPinSecurityManager.computeAppLockFailureCooldown(prev, nowMillis)
            prefs[Keys.APP_LOCK_FAILED_ATTEMPTS] = update.failedAttempts
            if (update.lockoutUntilMillis > 0L) {
                prefs[Keys.APP_LOCK_LOCKOUT_UNTIL] = update.lockoutUntilMillis
            }
        }
    }

    suspend fun clearAppLockFailures() {
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_FAILED_ATTEMPTS] = 0
            prefs[Keys.APP_LOCK_LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun recordRecoveryFailedAttempt(nowMillis: Long = System.currentTimeMillis()) {
        context.dataStore.edit { prefs ->
            val prev = prefs[Keys.RECOVERY_FAILED_ATTEMPTS] ?: 0
            val update = AppPinSecurityManager.computeRecoveryFailureCooldown(prev, nowMillis)
            prefs[Keys.RECOVERY_FAILED_ATTEMPTS] = update.failedAttempts
            if (update.lockoutUntilMillis > 0L) {
                prefs[Keys.RECOVERY_LOCKOUT_UNTIL] = update.lockoutUntilMillis
            }
        }
    }

    suspend fun clearRecoveryFailures() {
        context.dataStore.edit { prefs ->
            prefs[Keys.RECOVERY_FAILED_ATTEMPTS] = 0
            prefs[Keys.RECOVERY_LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun setBiometricUnlockEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_UNLOCK_ENABLED] = enabled
        }
    }

    suspend fun updateHomeDashboardLayout(
        layoutStyle: HomeLayoutStyle,
        order: List<HomeSectionId>,
        hidden: Set<HomeSectionId>
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HOME_LAYOUT_STYLE] = layoutStyle.name
            prefs[Keys.HOME_SECTION_ORDER] = order.joinToString(",") { it.name }
            prefs[Keys.HOME_SECTION_ORDER_VERSION] = HOME_SECTION_ORDER_SCHEMA_VERSION
            prefs[Keys.HIDDEN_HOME_SECTIONS] = hidden.joinToString(",") { it.name }
        }
    }

    suspend fun setAccountOrder(orderedIds: List<Long>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACCOUNT_CARD_ORDER] = orderedIds.distinct().joinToString(",")
        }
    }

    suspend fun setCategoryOrder(type: TransactionType, orderedIds: List<String>) {
        val key = when (type) {
            TransactionType.EXPENSE -> Keys.CATEGORY_ORDER_EXPENSE
            TransactionType.INCOME -> Keys.CATEGORY_ORDER_INCOME
            TransactionType.TRANSFER -> Keys.CATEGORY_ORDER_TRANSFER
        }
        val cleanIds = orderedIds.filter { it.isNotBlank() }.distinct()
        context.dataStore.edit { prefs ->
            prefs[key] = cleanIds.joinToString(",")
            prefs[Keys.CATEGORY_SORT_MODE] = CategorySortMode.CUSTOM.name
            val orderIndex = cleanIds.withIndex().associate { (idx, id) -> id to idx }
            val existingOverrides = BuiltInCategoriesCatalog
                .decodeOverridesFromJson(prefs[Keys.MANAGED_CATEGORIES_JSON] ?: "")
            if (existingOverrides.isNotEmpty()) {
                val updatedOverrides = existingOverrides.map { item ->
                    if (item.type == type) {
                        orderIndex[item.id]?.let { idx -> item.copy(sortOrder = idx) } ?: item
                    } else {
                        item
                    }
                }
                prefs[Keys.MANAGED_CATEGORIES_JSON] =
                    BuiltInCategoriesCatalog.encodeOverridesToJson(updatedOverrides)
            }
        }
    }

    suspend fun setCategorySortMode(mode: CategorySortMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CATEGORY_SORT_MODE] = mode.name
        }
    }

    suspend fun upsertManagedCategory(item: ManagedCategoryItem) {
        context.dataStore.edit { prefs ->
            val current = BuiltInCategoriesCatalog
                .decodeOverridesFromJson(prefs[Keys.MANAGED_CATEGORIES_JSON] ?: "")
                .toMutableList()
            val existingIdx = current.indexOfFirst { it.id == item.id }
            if (existingIdx >= 0) {
                current[existingIdx] = item
            } else {
                current.add(item)
            }
            prefs[Keys.MANAGED_CATEGORIES_JSON] = BuiltInCategoriesCatalog.encodeOverridesToJson(current)

            // Ensure restored/updated category is not marked deleted
            val deleted = (prefs[Keys.DELETED_CATEGORY_IDS] ?: "")
                .split(",")
                .filter { it.isNotBlank() && it != item.id }
            prefs[Keys.DELETED_CATEGORY_IDS] = deleted.joinToString(",")
        }
    }

    suspend fun deleteManagedCategory(categoryId: String, isBuiltIn: Boolean) {
        context.dataStore.edit { prefs ->
            val current = BuiltInCategoriesCatalog
                .decodeOverridesFromJson(prefs[Keys.MANAGED_CATEGORIES_JSON] ?: "")
                .filterNot { it.id == categoryId }
            prefs[Keys.MANAGED_CATEGORIES_JSON] = BuiltInCategoriesCatalog.encodeOverridesToJson(current)

            if (isBuiltIn) {
                val deleted = (prefs[Keys.DELETED_CATEGORY_IDS] ?: "")
                    .split(",")
                    .filter { it.isNotBlank() }
                    .toMutableSet()
                deleted.add(categoryId)
                prefs[Keys.DELETED_CATEGORY_IDS] = deleted.joinToString(",")
            }
        }
    }

    suspend fun restoreManagedCategories(
        overrides: List<ManagedCategoryItem>,
        deletedIds: Set<String>
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MANAGED_CATEGORIES_JSON] = BuiltInCategoriesCatalog.encodeOverridesToJson(overrides)
            prefs[Keys.DELETED_CATEGORY_IDS] = deletedIds.filter { it.isNotBlank() }.joinToString(",")
        }
    }

    suspend fun restoreCategoryOrders(
        expenseOrder: List<String>,
        incomeOrder: List<String>,
        transferOrder: List<String>,
        sortMode: CategorySortMode
    ) {
        context.dataStore.edit { prefs ->
            if (expenseOrder.isNotEmpty()) {
                prefs[Keys.CATEGORY_ORDER_EXPENSE] = expenseOrder.distinct().joinToString(",")
            } else {
                prefs.remove(Keys.CATEGORY_ORDER_EXPENSE)
            }
            if (incomeOrder.isNotEmpty()) {
                prefs[Keys.CATEGORY_ORDER_INCOME] = incomeOrder.distinct().joinToString(",")
            } else {
                prefs.remove(Keys.CATEGORY_ORDER_INCOME)
            }
            if (transferOrder.isNotEmpty()) {
                prefs[Keys.CATEGORY_ORDER_TRANSFER] = transferOrder.distinct().joinToString(",")
            } else {
                prefs.remove(Keys.CATEGORY_ORDER_TRANSFER)
            }
            prefs[Keys.CATEGORY_SORT_MODE] = sortMode.name
        }
    }

    suspend fun applyCloudProfileCustomizations(
        displayName: String? = null,
        userCountryCode: String? = null,
        mainCurrencyCode: String? = null,
        secondaryCurrencyCode: String? = null,
        monthlyBudget: Double? = null,
        monthlyBudgetsByCurrency: Map<String, Double>? = null,
        accountOrder: List<Long>? = null,
        categoryOrderExpense: List<String>? = null,
        categoryOrderIncome: List<String>? = null,
        categoryOrderTransfer: List<String>? = null,
        categorySortMode: CategorySortMode? = null,
        managedCategoryOverrides: List<ManagedCategoryItem>? = null,
        deletedCategoryIds: Set<String>? = null,
        homeSectionOrder: List<HomeSectionId>? = null,
        hiddenHomeSections: Set<HomeSectionId>? = null,
        homeLayoutStyle: HomeLayoutStyle? = null,
        language: AppLanguage? = null,
        themeMode: AppThemeMode? = null,
        colourTheme: AppColourTheme? = null,
        customThemeColorArgb: Long? = null,
        googleCustomAvatarUrl: String? = null,
        hideBalances: Boolean? = null,
        enableSubcategories: Boolean? = null,
        autoOpenKeypad: Boolean? = null,
        defaultAccountId: Long? = null,
        startOfWeek: StartOfWeek? = null,
        hapticFeedbackEnabled: Boolean? = null,
        notifBudgetAlerts: Boolean? = null,
        notifCreditAlerts: Boolean? = null,
        notifLoanReminders: Boolean? = null,
        notifDailyReminderEnabled: Boolean? = null,
        notifDailyReminderHour: Int? = null,
        notifDailyReminderMinute: Int? = null,
        voiceAlertEnabled: Boolean? = null,
        voiceAlertHonorific: VoiceAlertHonorific? = null,
        notifLoanDayBeforeEnabled: Boolean? = null,
        notifLoanReminderHour: Int? = null,
        notifLoanReminderMinute: Int? = null,
        notifHighSpendAlertEnabled: Boolean? = null,
        notifDailySpendLimit: Double? = null,
        notifAppUpdateEnabled: Boolean? = null,
        notifRecurringBillEnabled: Boolean? = null,
        notifCategoryBudgetEnabled: Boolean? = null,
        notifSyncProblemEnabled: Boolean? = null,
        notifUnusualSpendEnabled: Boolean? = null,
        notifLowWalletBalanceEnabled: Boolean? = null,
        notifLowWalletBalanceThreshold: Double? = null,
        notifSavingsGoalEnabled: Boolean? = null,
        notifPeriodicSummaryEnabled: Boolean? = null,
        notifBackupEnabled: Boolean? = null,
        recurringBills: List<RecurringBillItem>? = null,
        customLabelTranslationsJson: String? = null
    ) {
        context.dataStore.edit { prefs ->
            if (!displayName.isNullOrBlank()) prefs[Keys.USER_NAME] = displayName.trim()
            if (!userCountryCode.isNullOrBlank()) {
                prefs[Keys.USER_COUNTRY_CODE] = AppCountry.fromCode(userCountryCode).code
            }
            val resolvedMainCode = if (!mainCurrencyCode.isNullOrBlank()) {
                AppCurrency.fromCode(mainCurrencyCode).code.also { prefs[Keys.MAIN_CURRENCY_CODE] = it }
            } else {
                AppCurrency.fromCode(prefs[Keys.MAIN_CURRENCY_CODE]).code
            }
            if (secondaryCurrencyCode != null) {
                val normSec = AppCurrency.fromCodeOrNull(secondaryCurrencyCode)?.code ?: ""
                prefs[Keys.SECONDARY_CURRENCY_CODE] =
                    if (normSec.equals(resolvedMainCode, ignoreCase = true)) "" else normSec
            }
            val mergedBudgets = decodeCurrencyBudgets(prefs[Keys.MONTHLY_BUDGETS_BY_CURRENCY] ?: "").toMutableMap()
            monthlyBudgetsByCurrency?.forEach { (rawCode, amt) ->
                if (amt.isFinite() && amt >= 0.0) {
                    mergedBudgets[AppCurrency.fromCode(rawCode).code] = amt
                }
            }
            if (monthlyBudget != null && monthlyBudget.isFinite() && monthlyBudget >= 0.0) {
                prefs[Keys.MONTHLY_BUDGET] = monthlyBudget
                if (resolvedMainCode !in mergedBudgets && monthlyBudget > 0.0) {
                    mergedBudgets[resolvedMainCode] = monthlyBudget
                }
            }
            if (mergedBudgets.isNotEmpty()) {
                prefs[Keys.MONTHLY_BUDGETS_BY_CURRENCY] = encodeCurrencyBudgets(mergedBudgets)
                mergedBudgets[resolvedMainCode]?.let { prefs[Keys.MONTHLY_BUDGET] = it }
            }
            if (accountOrder != null) {
                prefs[Keys.ACCOUNT_CARD_ORDER] = accountOrder.distinct().joinToString(",")
            }
            if (categoryOrderExpense != null) {
                val clean = categoryOrderExpense.filter { it.isNotBlank() }.distinct()
                if (clean.isNotEmpty()) prefs[Keys.CATEGORY_ORDER_EXPENSE] = clean.joinToString(",")
                else prefs.remove(Keys.CATEGORY_ORDER_EXPENSE)
            }
            if (categoryOrderIncome != null) {
                val clean = categoryOrderIncome.filter { it.isNotBlank() }.distinct()
                if (clean.isNotEmpty()) prefs[Keys.CATEGORY_ORDER_INCOME] = clean.joinToString(",")
                else prefs.remove(Keys.CATEGORY_ORDER_INCOME)
            }
            if (categoryOrderTransfer != null) {
                val clean = categoryOrderTransfer.filter { it.isNotBlank() }.distinct()
                if (clean.isNotEmpty()) prefs[Keys.CATEGORY_ORDER_TRANSFER] = clean.joinToString(",")
                else prefs.remove(Keys.CATEGORY_ORDER_TRANSFER)
            }
            if (categorySortMode != null) {
                prefs[Keys.CATEGORY_SORT_MODE] = categorySortMode.name
            }
            if (managedCategoryOverrides != null) {
                prefs[Keys.MANAGED_CATEGORIES_JSON] =
                    BuiltInCategoriesCatalog.encodeOverridesToJson(managedCategoryOverrides)
            }
            if (deletedCategoryIds != null) {
                prefs[Keys.DELETED_CATEGORY_IDS] = deletedCategoryIds.filter { it.isNotBlank() }.joinToString(",")
            }
            if (!homeSectionOrder.isNullOrEmpty()) {
                val cleanOrder = homeSectionOrder.distinct().let { list ->
                    list + HomeSectionId.entries.filterNot { it in list }
                }
                prefs[Keys.HOME_SECTION_ORDER] = cleanOrder.joinToString(",") { it.name }
                prefs[Keys.HOME_SECTION_ORDER_VERSION] = HOME_SECTION_ORDER_SCHEMA_VERSION
            }
            if (hiddenHomeSections != null) {
                prefs[Keys.HIDDEN_HOME_SECTIONS] = hiddenHomeSections.joinToString(",") { it.name }
            }
            if (homeLayoutStyle != null) {
                prefs[Keys.HOME_LAYOUT_STYLE] = homeLayoutStyle.name
            }
            if (language != null) {
                StartupThemeCache.writeLanguage(context, language)
                prefs[Keys.LANGUAGE] = language.code
            }
            if (themeMode != null) {
                StartupThemeCache.writeThemeMode(context, themeMode)
                prefs[Keys.THEME_MODE] = themeMode.name
                if (themeMode != AppThemeMode.AUTO) {
                    prefs[Keys.IS_DARK_THEME] = (themeMode == AppThemeMode.DARK)
                }
            }
            if (colourTheme != null) {
                StartupThemeCache.writeColourTheme(context, colourTheme)
                prefs[Keys.COLOUR_THEME] = colourTheme.name
            }
            if (customThemeColorArgb != null) {
                val opaqueArgb = customThemeColorArgb or 0xFF000000L
                StartupThemeCache.writeCustomThemeColor(context, opaqueArgb)
                prefs[Keys.CUSTOM_THEME_COLOR_ARGB] = opaqueArgb
            }
            if (googleCustomAvatarUrl != null) {
                prefs[Keys.GOOGLE_CUSTOM_AVATAR_URL] = googleCustomAvatarUrl.trim()
            }
            if (hideBalances != null) {
                prefs[Keys.HIDE_BALANCES] = hideBalances
            }
            if (enableSubcategories != null) prefs[Keys.ENABLE_SUBCATEGORIES] = enableSubcategories
            if (autoOpenKeypad != null) prefs[Keys.AUTO_OPEN_KEYPAD] = autoOpenKeypad
            if (defaultAccountId != null && defaultAccountId >= 0L) prefs[Keys.DEFAULT_ACCOUNT_ID] = defaultAccountId
            if (startOfWeek != null) prefs[Keys.START_OF_WEEK] = startOfWeek.name
            if (hapticFeedbackEnabled != null) prefs[Keys.HAPTIC_ENABLED] = hapticFeedbackEnabled
            if (notifBudgetAlerts != null) prefs[Keys.NOTIF_BUDGET] = notifBudgetAlerts
            if (notifCreditAlerts != null) prefs[Keys.NOTIF_CREDIT] = notifCreditAlerts
            if (notifLoanReminders != null) prefs[Keys.NOTIF_LOAN] = notifLoanReminders
            if (notifDailyReminderEnabled != null) prefs[Keys.NOTIF_DAILY_ENABLED] = notifDailyReminderEnabled
            if (notifDailyReminderHour != null) prefs[Keys.NOTIF_DAILY_HOUR] = notifDailyReminderHour.coerceIn(0, 23)
            if (notifDailyReminderMinute != null) prefs[Keys.NOTIF_DAILY_MINUTE] = notifDailyReminderMinute.coerceIn(0, 59)
            if (voiceAlertEnabled != null) prefs[Keys.VOICE_ALERT_ENABLED] = voiceAlertEnabled
            if (voiceAlertHonorific != null) prefs[Keys.VOICE_ALERT_HONORIFIC] = voiceAlertHonorific.code
            if (notifLoanDayBeforeEnabled != null) prefs[Keys.NOTIF_LOAN_DAY_BEFORE] = notifLoanDayBeforeEnabled
            if (notifLoanReminderHour != null) prefs[Keys.NOTIF_LOAN_HOUR] = notifLoanReminderHour.coerceIn(0, 23)
            if (notifLoanReminderMinute != null) prefs[Keys.NOTIF_LOAN_MINUTE] = notifLoanReminderMinute.coerceIn(0, 59)
            if (notifHighSpendAlertEnabled != null) prefs[Keys.NOTIF_HIGH_SPEND] = notifHighSpendAlertEnabled
            if (notifDailySpendLimit != null && notifDailySpendLimit >= 0.0) {
                prefs[Keys.NOTIF_DAILY_SPEND_LIMIT] = notifDailySpendLimit
            }
            if (notifAppUpdateEnabled != null) prefs[Keys.NOTIF_APP_UPDATE] = notifAppUpdateEnabled
            if (notifRecurringBillEnabled != null) prefs[Keys.NOTIF_RECURRING_BILL] = notifRecurringBillEnabled
            if (notifCategoryBudgetEnabled != null) prefs[Keys.NOTIF_CATEGORY_BUDGET] = notifCategoryBudgetEnabled
            if (notifSyncProblemEnabled != null) prefs[Keys.NOTIF_SYNC_PROBLEM] = notifSyncProblemEnabled
            if (notifUnusualSpendEnabled != null) prefs[Keys.NOTIF_UNUSUAL_SPEND] = notifUnusualSpendEnabled
            if (notifLowWalletBalanceEnabled != null) prefs[Keys.NOTIF_LOW_WALLET_BALANCE] = notifLowWalletBalanceEnabled
            if (notifLowWalletBalanceThreshold != null && notifLowWalletBalanceThreshold.isFinite() && notifLowWalletBalanceThreshold >= 0.0) {
                prefs[Keys.NOTIF_LOW_WALLET_THRESHOLD] = notifLowWalletBalanceThreshold
            }
            if (notifSavingsGoalEnabled != null) prefs[Keys.NOTIF_SAVINGS_GOAL] = notifSavingsGoalEnabled
            if (notifPeriodicSummaryEnabled != null) prefs[Keys.NOTIF_PERIODIC_SUMMARY] = notifPeriodicSummaryEnabled
            if (notifBackupEnabled != null) prefs[Keys.NOTIF_BACKUP] = notifBackupEnabled
            if (recurringBills != null) {
                if (recurringBills.isEmpty()) {
                    prefs.remove(Keys.RECURRING_BILLS_JSON)
                } else {
                    prefs[Keys.RECURRING_BILLS_JSON] = RecurringBillItem.encodeListToJson(recurringBills)
                }
            }
            if (customLabelTranslationsJson != null) {
                val cleaned = customLabelTranslationsJson.trim()
                if (cleaned.isEmpty()) {
                    prefs.remove(Keys.CUSTOM_LABEL_TRANSLATIONS_JSON)
                } else {
                    prefs[Keys.CUSTOM_LABEL_TRANSLATIONS_JSON] = cleaned
                }
            }
        }
        if (customLabelTranslationsJson != null) {
            com.example.localization.CustomLabelLocalizationEngine.hydratePersistentTranslations(
                customLabelTranslationsJson.trim()
            )
        }
    }

    suspend fun applyCategoryCatalogMigration(
        overrides: List<ManagedCategoryItem>,
        deletedIds: Set<String>,
        expenseOrder: List<String>,
        incomeOrder: List<String>,
        transferOrder: List<String>,
        schemaVersion: Int
    ) {
        context.dataStore.edit { prefs ->
            if (overrides.isEmpty()) {
                prefs.remove(Keys.MANAGED_CATEGORIES_JSON)
            } else {
                prefs[Keys.MANAGED_CATEGORIES_JSON] = BuiltInCategoriesCatalog.encodeOverridesToJson(overrides)
            }
            val cleanDeleted = deletedIds.filter { it.isNotBlank() }
            if (cleanDeleted.isEmpty()) {
                prefs.remove(Keys.DELETED_CATEGORY_IDS)
            } else {
                prefs[Keys.DELETED_CATEGORY_IDS] = cleanDeleted.joinToString(",")
            }
            val cleanExpense = expenseOrder.filter { it.isNotBlank() }.distinct()
            if (cleanExpense.isEmpty()) {
                prefs.remove(Keys.CATEGORY_ORDER_EXPENSE)
            } else {
                prefs[Keys.CATEGORY_ORDER_EXPENSE] = cleanExpense.joinToString(",")
            }
            val cleanIncome = incomeOrder.filter { it.isNotBlank() }.distinct()
            if (cleanIncome.isEmpty()) {
                prefs.remove(Keys.CATEGORY_ORDER_INCOME)
            } else {
                prefs[Keys.CATEGORY_ORDER_INCOME] = cleanIncome.joinToString(",")
            }
            val cleanTransfer = transferOrder.filter { it.isNotBlank() }.distinct()
            if (cleanTransfer.isEmpty()) {
                prefs.remove(Keys.CATEGORY_ORDER_TRANSFER)
            } else {
                prefs[Keys.CATEGORY_ORDER_TRANSFER] = cleanTransfer.joinToString(",")
            }
            prefs[Keys.CATEGORY_CATALOG_SCHEMA_VERSION] = schemaVersion
        }
    }

    suspend fun resetCategoriesToDefault() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.CATEGORY_ORDER_EXPENSE)
            prefs.remove(Keys.CATEGORY_ORDER_INCOME)
            prefs.remove(Keys.CATEGORY_ORDER_TRANSFER)
            prefs.remove(Keys.MANAGED_CATEGORIES_JSON)
            prefs.remove(Keys.DELETED_CATEGORY_IDS)
            prefs[Keys.CATEGORY_SORT_MODE] = CategorySortMode.DEFAULT.name
            prefs[Keys.CATEGORY_CATALOG_SCHEMA_VERSION] =
                com.example.data.model.CategorySystemMigrator.CURRENT_SCHEMA_VERSION
        }
    }

    private fun encodeCurrencyBudgets(map: Map<String, Double>): String {
        if (map.isEmpty()) return ""
        val obj = JSONObject()
        map.entries
            .sortedBy { it.key }
            .forEach { (rawCode, amount) ->
                if (amount.isFinite() && amount >= 0.0) {
                    obj.put(AppCurrency.fromCode(rawCode).code, amount)
                }
            }
        return obj.toString()
    }

    private fun decodeCurrencyBudgets(raw: String): Map<String, Double> {
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val out = linkedMapOf<String, Double>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = obj.optDouble(key, Double.NaN)
                if (value.isFinite() && value >= 0.0) {
                    out[AppCurrency.fromCode(key).code] = value
                }
            }
            out.toMap()
        }.getOrDefault(emptyMap())
    }

    companion object {
        private const val HOME_SECTION_ORDER_SCHEMA_VERSION = 2
    }
}
