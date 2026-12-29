package com.example.data.firebase

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.room.withTransaction
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.AppDatabase
import com.example.data.local.CategoryBudgetEntity
import com.example.data.local.LoanEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserPrefs
import com.example.data.model.AccountType
import com.example.data.model.AppColourTheme
import com.example.data.model.AppCurrency
import com.example.data.model.AppThemeMode
import com.example.data.model.CategorySortMode
import com.example.data.model.ExpenseCategory
import com.example.data.model.HomeLayoutStyle
import com.example.data.model.HomeSectionId
import com.example.data.model.LoanType
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.StartOfWeek
import com.example.data.model.SubcategoryOption
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.CustomLabelLocalizationEngine
import com.example.notifications.RecurringBillCycle
import com.example.notifications.RecurringBillItem
import com.example.notifications.VoiceAlertHonorific
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "FirestoreFinanceRepo"

data class PendingSyncSummary(
    val accountsCount: Int = 0,
    val transactionsCount: Int = 0,
    val goalsCount: Int = 0,
    val loansCount: Int = 0,
    val budgetsCount: Int = 0,
    val customCategoriesCount: Int = 0,
    val recurringBillsCount: Int = 0,
    val pendingDeletesCount: Int = 0,
    val hasProfileCustomizationChanges: Boolean = false
) {
    val totalPendingCount: Int
        get() = accountsCount +
            transactionsCount +
            goalsCount +
            loansCount +
            budgetsCount +
            customCategoriesCount +
            recurringBillsCount +
            pendingDeletesCount +
            if (hasProfileCustomizationChanges) 1 else 0

    fun formatBreakdown(isBangla: Boolean = false): String {
        val parts = mutableListOf<String>()
        if (accountsCount > 0) {
            parts += if (isBangla) "${accountsCount}টি অ্যাকাউন্ট"
            else if (accountsCount == 1) "1 account" else "$accountsCount accounts"
        }
        if (transactionsCount > 0) {
            parts += if (isBangla) "${transactionsCount}টি লেনদেন"
            else if (transactionsCount == 1) "1 transaction" else "$transactionsCount transactions"
        }
        if (goalsCount > 0) {
            parts += if (isBangla) "${goalsCount}টি লক্ষ্য"
            else if (goalsCount == 1) "1 goal" else "$goalsCount goals"
        }
        if (loansCount > 0) {
            parts += if (isBangla) "${loansCount}টি ঋণ"
            else if (loansCount == 1) "1 loan" else "$loansCount loans"
        }
        if (budgetsCount > 0) {
            parts += if (isBangla) "${budgetsCount}টি বাজেট"
            else if (budgetsCount == 1) "1 budget" else "$budgetsCount budgets"
        }
        if (customCategoriesCount > 0) {
            parts += if (isBangla) "${customCategoriesCount}টি ক্যাটাগরি"
            else if (customCategoriesCount == 1) "1 category" else "$customCategoriesCount categories"
        }
        if (recurringBillsCount > 0) {
            parts += if (isBangla) "${recurringBillsCount}টি নিয়মিত বিল"
            else if (recurringBillsCount == 1) "1 recurring bill" else "$recurringBillsCount recurring bills"
        }
        if (pendingDeletesCount > 0) {
            parts += if (isBangla) "${pendingDeletesCount}টি মুছে ফেলা আইটেম"
            else if (pendingDeletesCount == 1) "1 pending delete" else "$pendingDeletesCount pending deletes"
        }
        if (hasProfileCustomizationChanges) {
            parts += if (isBangla) "প্রোফাইল ও সেটিংস" else "profile & settings"
        }
        if (parts.isEmpty()) {
            return if (isBangla) {
                "সিঙ্ক বাকি (১): প্রোফাইল ও সেটিংস"
            } else {
                "Pending sync (1): profile & settings"
            }
        }
        return if (isBangla) {
            "সিঙ্ক বাকি ($totalPendingCount): ${parts.joinToString(", ")}"
        } else {
            "Pending sync ($totalPendingCount): ${parts.joinToString(", ")}"
        }
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreUserProfile(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val userCountryCode: String = "BD",
    val mainCurrencyCode: String = "BDT",
    val secondaryCurrencyCode: String = "",
    val monthlyBudget: Double = 0.0,
    val monthlyBudgetsByCurrency: Map<String, Any>? = null,
    val accountOrder: List<Long>? = null,
    val categoryOrderExpense: List<String>? = null,
    val categoryOrderIncome: List<String>? = null,
    val categoryOrderTransfer: List<String>? = null,
    val categorySortMode: String? = null,
    val deletedCategoryIds: List<String>? = null,
    val homeSectionOrder: List<String>? = null,
    val hiddenHomeSections: List<String>? = null,
    val homeLayoutStyle: String? = null,
    val languageCode: String? = null,
    val themeMode: String? = null,
    val colourTheme: String? = null,
    val customThemeColorArgb: Long? = null,
    val customAvatarId: String? = null,
    val customAvatarImageBase64: String? = null,
    val hideBalances: Boolean? = null,
    val enableSubcategories: Boolean? = null,
    val autoOpenKeypad: Boolean? = null,
    val defaultAccountId: Long? = null,
    val startOfWeek: String? = null,
    val hapticFeedbackEnabled: Boolean? = null,
    val notifBudgetAlerts: Boolean? = null,
    val notifCreditAlerts: Boolean? = null,
    val notifLoanReminders: Boolean? = null,
    val notifDailyReminderEnabled: Boolean? = null,
    val notifDailyReminderHour: Int? = null,
    val notifDailyReminderMinute: Int? = null,
    val voiceAlertEnabled: Boolean? = null,
    val voiceAlertHonorific: String? = null,
    val notifLoanDayBeforeEnabled: Boolean? = null,
    val notifLoanReminderHour: Int? = null,
    val notifLoanReminderMinute: Int? = null,
    val notifHighSpendAlertEnabled: Boolean? = null,
    val notifDailySpendLimit: Double? = null,
    val notifAppUpdateEnabled: Boolean? = null,
    val notifRecurringBillEnabled: Boolean? = null,
    val notifCategoryBudgetEnabled: Boolean? = null,
    val notifSyncProblemEnabled: Boolean? = null,
    val notifUnusualSpendEnabled: Boolean? = null,
    val notifLowWalletBalanceEnabled: Boolean? = null,
    val notifLowWalletBalanceThreshold: Double? = null,
    val notifSavingsGoalEnabled: Boolean? = null,
    val notifPeriodicSummaryEnabled: Boolean? = null,
    val notifBackupEnabled: Boolean? = null,
    val recurringBills: List<Map<String, Any>>? = null,
    val customLabelTranslationsJson: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreManagedCategoryRecord(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val userId: String = "",
    val categoryId: String = "",
    val type: String = TransactionType.EXPENSE.name,
    val en: String = "",
    val bn: String = "",
    val colorArgb: Long = 0xFF0284C7L,
    val iconKey: String = "category",
    val builtIn: Boolean = false,
    val active: Boolean = true,
    val legacyCategory: String? = null,
    val sortOrder: Int = 0,
    val subcategories: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreAccountRecord(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val name: String = "",
    val type: String = AccountType.CASH.name,
    val balance: Double = 0.0,
    val creditLimit: Double = 0.0,
    val bankOrProvider: String = "",
    val accountSubtype: String = "",
    val cardNetwork: String = "",
    val accountNumberLast4: String = "",
    val colorArgb: Long = 0xFF0284C7L,
    val cardPattern: String = "",
    val currencyCode: String = "BDT",
    val multiCurrency: Boolean = false,
    val secondaryCurrencyCode: String = "",
    val secondaryBalance: Double = 0.0,
    val secondaryCreditLimit: Double = 0.0,
    val sortOrder: Int? = null,
    val localCreatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreTransactionRecord(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val title: String = "",
    val amount: Double = 0.0,
    val type: String = TransactionType.EXPENSE.name,
    val category: String = ExpenseCategory.OTHER.name,
    val subcategory: String = "",
    val accountLocalId: Long = 0L,
    val toAccountLocalId: Long? = null,
    val note: String = "",
    val currencyCode: String = "BDT",
    val timestampMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreSavingsGoalRecord(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val name: String = "",
    val targetAmount: Double = 0.0,
    val savedAmount: Double = 0.0,
    val dueDateMillis: Long? = null,
    val colorArgb: Long = 0xFF10B981L,
    val currencyCode: String? = null,
    val localCreatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreLoanRecord(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val personName: String = "",
    val loanType: String = LoanType.I_OWE.name,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val note: String = "",
    val dueDateMillis: Long? = null,
    val currencyCode: String = "BDT",
    val localCreatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreCategoryBudgetRecord(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val userId: String = "",
    val categoryName: String = "",
    val limitAmount: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Pure payload mappers and domain hydrators matching `firestore.rules` 1:1 (no `"id"` key,
 * null optional fields omitted, strict string/list bounds enforced, and
 * `FieldValue.serverTimestamp()` used for timestamps).
 */
object FirestorePayloadMapper {
    fun accountDocId(localId: Long): String = "acc_${localId.coerceAtLeast(1L)}"
    fun transactionDocId(localId: Long): String = "tx_${localId.coerceAtLeast(1L)}"
    fun goalDocId(localId: Long): String = "goal_${localId.coerceAtLeast(1L)}"
    fun loanDocId(localId: Long): String = "loan_${localId.coerceAtLeast(1L)}"
    fun categoryDocId(categoryId: String): String {
        val clean = categoryId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(80).ifBlank { "custom_cat" }
        return "cat_$clean"
    }
    fun budgetDocId(categoryName: String): String {
        val clean = categoryName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(110).ifBlank { "OTHER" }
        return "budget_$clean"
    }

    private fun cleanCurrencyBudgetsMap(raw: Map<String, Double>): Map<String, Double> {
        val out = linkedMapOf<String, Double>()
        raw.entries
            .sortedBy { it.key }
            .take(24)
            .forEach { (code, value) ->
                if (value.isFinite() && value >= 0.0) {
                    out[AppCurrency.fromCode(code).code] = value
                }
            }
        return out
    }

    private fun safeFiniteDouble(value: Double, fallback: Double = 0.0): Double =
        if (value.isFinite()) value else fallback

    private fun safeNonNegativeDouble(value: Double): Double =
        if (value.isFinite() && value >= 0.0) value else 0.0

    private fun safePositiveDouble(value: Double, minPositive: Double = 0.01): Double =
        if (value.isFinite() && value >= minPositive) value else minPositive

    private fun safeCountryCode(raw: String): String {
        val trimmed = raw.trim().take(8)
        return if (trimmed.length >= 2) trimmed else "BD"
    }

    private fun safeCurrencyCode(raw: String): String =
        AppCurrency.fromCode(raw.trim()).code.take(8)

    private fun safeLanguageCode(raw: String): String {
        val trimmed = raw.trim().take(8)
        return if (trimmed.length >= 2) trimmed else "en"
    }

    fun recurringBillsToMaps(bills: List<RecurringBillItem>): List<Map<String, Any>> =
        bills
            .filter { it.id.isNotBlank() && it.name.isNotBlank() && it.nextDueDateMillis > 0L }
            .distinctBy { it.id }
            .take(RecurringBillItem.MAX_STORED_BILLS)
            .map { bill ->
                mapOf<String, Any>(
                    "id" to bill.id.trim().take(80),
                    "name" to bill.name.trim().take(160),
                    "amount" to safeNonNegativeDouble(bill.amount),
                    "currencyCode" to safeCurrencyCode(bill.currencyCode),
                    "nextDueDateMillis" to bill.nextDueDateMillis.coerceAtLeast(1L),
                    "cycle" to bill.cycle.name,
                    "isActive" to bill.isActive
                )
            }

    fun mapsToRecurringBills(raw: List<Map<String, Any>>?): List<RecurringBillItem> {
        if (raw.isNullOrEmpty()) return emptyList()
        return raw.mapNotNull { entry ->
            val id = (entry["id"] as? String)?.trim().orEmpty()
            val name = (entry["name"] as? String)?.trim().orEmpty()
            val due = (entry["nextDueDateMillis"] as? Number)?.toLong() ?: 0L
            if (id.isBlank() || name.isBlank() || due <= 0L) return@mapNotNull null
            val amount = ((entry["amount"] as? Number)?.toDouble() ?: 0.0)
                .takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            val currencyCode = safeCurrencyCode((entry["currencyCode"] as? String).orEmpty())
            val cycle = RecurringBillCycle.fromWireName(entry["cycle"] as? String)
            val isActive = (entry["isActive"] as? Boolean) ?: true
            RecurringBillItem(
                id = id.take(80),
                name = name.take(160),
                amount = amount,
                currencyCode = currencyCode,
                nextDueDateMillis = due,
                cycle = cycle,
                isActive = isActive
            )
        }.distinctBy { it.id }.take(RecurringBillItem.MAX_STORED_BILLS)
    }

    private fun safeCustomLabelTranslationsJson(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        return if (trimmed.length <= 100_000) {
            trimmed
        } else {
            runCatching {
                CustomLabelLocalizationEngine.boundSerializedTranslations(trimmed, maxChars = 100_000)
            }.getOrDefault("")
        }
    }

    private fun syncableCustomAvatarBase64(rawAvatarUrl: String): String {
        if (!AvatarSyncCodec.isLocalAvatarPath(rawAvatarUrl)) return ""
        return when (val encoded = AvatarSyncCodec.encodeLocalAvatarToBase64(rawAvatarUrl)) {
            is AvatarSyncCodec.EncodeResult.Encoded -> encoded.base64Jpeg
            else -> ""
        }
    }

    private fun profileSharedFields(prefs: UserPrefs): Map<String, Any> {
        val normalizedBudgets = cleanCurrencyBudgetsMap(prefs.monthlyBudgetsByCurrency)
        return mapOf(
            "displayName" to prefs.userName.trim().take(120),
            "userCountryCode" to safeCountryCode(prefs.userCountryCode),
            "mainCurrencyCode" to safeCurrencyCode(prefs.mainCurrencyCode),
            "secondaryCurrencyCode" to prefs.secondaryCurrencyCode.trim().take(8),
            "monthlyBudget" to safeNonNegativeDouble(prefs.monthlyBudget),
            "monthlyBudgetsByCurrency" to normalizedBudgets,
            "accountOrder" to prefs.accountOrder.filter { it >= 1L }.distinct().take(100),
            "categoryOrderExpense" to prefs.categoryOrderExpense.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(100),
            "categoryOrderIncome" to prefs.categoryOrderIncome.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(100),
            "categoryOrderTransfer" to prefs.categoryOrderTransfer.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(100),
            "categorySortMode" to prefs.categorySortMode.name,
            "deletedCategoryIds" to prefs.deletedCategoryIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(100),
            "homeSectionOrder" to prefs.homeSectionOrder.map { it.name }.distinct().take(20),
            "hiddenHomeSections" to prefs.hiddenHomeSections.map { it.name }.distinct().take(20),
            "homeLayoutStyle" to prefs.homeLayoutStyle.name,
            "languageCode" to safeLanguageCode(prefs.language.code),
            "themeMode" to prefs.themeMode.name,
            "colourTheme" to prefs.colourTheme.name.ifBlank { AppColourTheme.SKY_CYAN.name }.take(40),
            "customThemeColorArgb" to (prefs.customThemeColorArgb or 0xFF000000L),
            "customAvatarId" to syncableCustomAvatarId(prefs.googleCustomAvatarUrl),
            "customAvatarImageBase64" to syncableCustomAvatarBase64(prefs.googleCustomAvatarUrl),
            "hideBalances" to prefs.hideBalances,
            "enableSubcategories" to prefs.enableSubcategories,
            "autoOpenKeypad" to prefs.autoOpenKeypad,
            "defaultAccountId" to prefs.defaultAccountId.coerceAtLeast(0L),
            "startOfWeek" to prefs.startOfWeek.name.ifBlank { StartOfWeek.SATURDAY.name }.take(20),
            "hapticFeedbackEnabled" to prefs.hapticFeedbackEnabled,
            "notifBudgetAlerts" to prefs.notifBudgetAlerts,
            "notifCreditAlerts" to prefs.notifCreditAlerts,
            "notifLoanReminders" to prefs.notifLoanReminders,
            "notifDailyReminderEnabled" to prefs.notifDailyReminderEnabled,
            "notifDailyReminderHour" to prefs.notifDailyReminderHour.coerceIn(0, 23),
            "notifDailyReminderMinute" to prefs.notifDailyReminderMinute.coerceIn(0, 59),
            "voiceAlertEnabled" to prefs.voiceAlertEnabled,
            "voiceAlertHonorific" to prefs.voiceAlertHonorific.code.ifBlank { VoiceAlertHonorific.SIR.code }.take(20),
            "notifLoanDayBeforeEnabled" to prefs.notifLoanDayBeforeEnabled,
            "notifLoanReminderHour" to prefs.notifLoanReminderHour.coerceIn(0, 23),
            "notifLoanReminderMinute" to prefs.notifLoanReminderMinute.coerceIn(0, 59),
            "notifHighSpendAlertEnabled" to prefs.notifHighSpendAlertEnabled,
            "notifDailySpendLimit" to safeNonNegativeDouble(prefs.notifDailySpendLimit),
            "notifAppUpdateEnabled" to prefs.notifAppUpdateEnabled,
            "notifRecurringBillEnabled" to prefs.notifRecurringBillEnabled,
            "notifCategoryBudgetEnabled" to prefs.notifCategoryBudgetEnabled,
            "notifSyncProblemEnabled" to prefs.notifSyncProblemEnabled,
            "notifUnusualSpendEnabled" to prefs.notifUnusualSpendEnabled,
            "notifLowWalletBalanceEnabled" to prefs.notifLowWalletBalanceEnabled,
            "notifLowWalletBalanceThreshold" to safeNonNegativeDouble(prefs.notifLowWalletBalanceThreshold),
            "notifSavingsGoalEnabled" to prefs.notifSavingsGoalEnabled,
            "notifPeriodicSummaryEnabled" to prefs.notifPeriodicSummaryEnabled,
            "notifBackupEnabled" to prefs.notifBackupEnabled,
            "recurringBills" to recurringBillsToMaps(prefs.recurringBills),
            "customLabelTranslationsJson" to safeCustomLabelTranslationsJson(prefs.customLabelTranslationsJson)
        )
    }

    val ALLOWED_PROFILE_KEYS: Set<String> = setOf(
        "userId", "displayName", "userCountryCode", "mainCurrencyCode",
        "secondaryCurrencyCode", "monthlyBudget", "monthlyBudgetsByCurrency",
        "accountOrder", "categoryOrderExpense", "categoryOrderIncome",
        "categoryOrderTransfer", "categorySortMode", "deletedCategoryIds",
        "homeSectionOrder", "hiddenHomeSections", "homeLayoutStyle",
        "languageCode", "themeMode", "colourTheme", "customThemeColorArgb",
        "customAvatarId", "customAvatarImageBase64", "hideBalances",
        "enableSubcategories", "autoOpenKeypad", "defaultAccountId",
        "startOfWeek", "hapticFeedbackEnabled", "notifBudgetAlerts",
        "notifCreditAlerts", "notifLoanReminders", "notifDailyReminderEnabled",
        "notifDailyReminderHour", "notifDailyReminderMinute",
        "voiceAlertEnabled", "voiceAlertHonorific",
        "notifLoanDayBeforeEnabled", "notifLoanReminderHour",
        "notifLoanReminderMinute", "notifHighSpendAlertEnabled",
        "notifDailySpendLimit", "notifAppUpdateEnabled",
        "notifRecurringBillEnabled", "notifCategoryBudgetEnabled",
        "notifSyncProblemEnabled", "notifUnusualSpendEnabled",
        "notifLowWalletBalanceEnabled", "notifLowWalletBalanceThreshold",
        "notifSavingsGoalEnabled", "notifPeriodicSummaryEnabled",
        "notifBackupEnabled", "recurringBills",
        "customLabelTranslationsJson", "createdAt", "updatedAt"
    )

    fun profileCreateMap(uid: String, prefs: UserPrefs): Map<String, Any> = buildMap {
        put("userId", uid)
        putAll(profileSharedFields(prefs))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun profileUpdateMap(
        prefs: UserPrefs,
        existingDoc: DocumentSnapshot? = null
    ): Map<String, Any> = buildMap {
        putAll(profileSharedFields(prefs))
        // Strip any unrecognized legacy fields on /users/{uid} in place so hasOnly(...) never blocks updates.
        existingDoc?.data?.keys?.forEach { key ->
            if (key !in ALLOWED_PROFILE_KEYS) {
                put(key, FieldValue.delete())
            }
        }
        put("updatedAt", FieldValue.serverTimestamp())
    }

    private fun managedCategorySharedFields(
        item: ManagedCategoryItem,
        resolvedSortOrder: Int
    ): Map<String, Any> {
        val subs = item.subcategories
            .take(50)
            .map { sub ->
                buildMap<String, Any> {
                    put("key", sub.key.trim().take(80))
                    put("en", sub.en.trim().take(120))
                    put("bn", sub.bn.trim().take(120))
                    if (sub.originalLabel.isNotBlank()) {
                        put("originalLabel", sub.originalLabel.trim().take(120))
                    }
                    if (sub.iconKey.isNotBlank()) {
                        put("iconKey", sub.iconKey.trim().take(40))
                    }
                    if (sub.colorArgb != null && sub.colorArgb != 0L) {
                        put("colorArgb", sub.colorArgb and 0xFFFFFFFFL)
                    }
                    if (!sub.isActive) {
                        put("active", false)
                    }
                }
            }
        return mapOf<String, Any?>(
            "categoryId" to item.id.trim().ifBlank { "custom_cat" }.take(80),
            "type" to item.type.name,
            "en" to item.en.trim().take(120),
            "bn" to item.bn.trim().take(120),
            "colorArgb" to (item.accentColor.toArgb().toLong() and 0xFFFFFFFFL),
            "iconKey" to item.iconKey.trim().ifBlank { "category" }.take(40),
            "builtIn" to item.isBuiltIn,
            "active" to item.isActive,
            "legacyCategory" to item.legacyCategory?.name?.take(60),
            "sortOrder" to resolvedSortOrder.coerceAtLeast(0),
            "subcategories" to subs
        ).filterValues { it != null }.mapValues { it.value!! }
    }

    fun managedCategoryCreateMap(
        uid: String,
        item: ManagedCategoryItem,
        resolvedSortOrder: Int = item.sortOrder.takeIf { it in 0 until Int.MAX_VALUE } ?: 0
    ): Map<String, Any> = buildMap {
        put("userId", uid)
        putAll(managedCategorySharedFields(item, resolvedSortOrder))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun managedCategoryUpdateMap(
        item: ManagedCategoryItem,
        resolvedSortOrder: Int = item.sortOrder.takeIf { it in 0 until Int.MAX_VALUE } ?: 0,
        existingDoc: DocumentSnapshot? = null
    ): Map<String, Any> = buildMap {
        putAll(managedCategorySharedFields(item, resolvedSortOrder))
        if (item.legacyCategory == null && existingDoc?.contains("legacyCategory") == true) {
            put("legacyCategory", FieldValue.delete())
        }
        put("updatedAt", FieldValue.serverTimestamp())
    }

    private fun syncableCustomAvatarId(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        // Only sync portable avatar identifiers (built-in preset IDs or https URLs), never device-local file:// paths.
        return if (trimmed.startsWith("preset:", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed.take(240)
        } else {
            ""
        }
    }

    fun accountCreateMap(
        uid: String,
        entity: AccountEntity,
        sortOrder: Int = 0
    ): Map<String, Any> = mapOf(
        "userId" to uid,
        "localId" to entity.id.coerceAtLeast(1L),
        "name" to entity.name.trim().ifBlank { "Wallet" }.take(120),
        "type" to entity.type.name,
        "balance" to safeFiniteDouble(entity.balance),
        "creditLimit" to safeNonNegativeDouble(entity.creditLimit),
        "bankOrProvider" to entity.bankOrProvider.trim().take(120),
        "accountSubtype" to entity.accountSubtype.trim().take(80),
        "cardNetwork" to entity.cardNetwork.trim().take(60),
        "accountNumberLast4" to entity.accountNumberLast4.trim().takeLast(8),
        "colorArgb" to entity.colorArgb,
        "cardPattern" to entity.cardPattern.trim().take(60),
        "currencyCode" to safeCurrencyCode(entity.currencyCode),
        "multiCurrency" to entity.isMultiCurrency,
        "secondaryCurrencyCode" to entity.secondaryCurrencyCode.trim().take(8),
        "secondaryBalance" to safeFiniteDouble(entity.secondaryBalance),
        "secondaryCreditLimit" to safeNonNegativeDouble(entity.secondaryCreditLimit),
        "sortOrder" to sortOrder.coerceAtLeast(0),
        "localCreatedAtMillis" to entity.createdAt.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun accountUpdateMap(
        entity: AccountEntity,
        sortOrder: Int = 0
    ): Map<String, Any> = mapOf(
        "localId" to entity.id.coerceAtLeast(1L),
        "name" to entity.name.trim().ifBlank { "Wallet" }.take(120),
        "type" to entity.type.name,
        "balance" to safeFiniteDouble(entity.balance),
        "creditLimit" to safeNonNegativeDouble(entity.creditLimit),
        "bankOrProvider" to entity.bankOrProvider.trim().take(120),
        "accountSubtype" to entity.accountSubtype.trim().take(80),
        "cardNetwork" to entity.cardNetwork.trim().take(60),
        "accountNumberLast4" to entity.accountNumberLast4.trim().takeLast(8),
        "colorArgb" to entity.colorArgb,
        "cardPattern" to entity.cardPattern.trim().take(60),
        "currencyCode" to safeCurrencyCode(entity.currencyCode),
        "multiCurrency" to entity.isMultiCurrency,
        "secondaryCurrencyCode" to entity.secondaryCurrencyCode.trim().take(8),
        "secondaryBalance" to safeFiniteDouble(entity.secondaryBalance),
        "secondaryCreditLimit" to safeNonNegativeDouble(entity.secondaryCreditLimit),
        "sortOrder" to sortOrder.coerceAtLeast(0),
        "localCreatedAtMillis" to entity.createdAt.coerceAtLeast(0L),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun preserveMetadataTagsWithinLimit(rawNote: String, maxChars: Int = 500): String {
        val trimmed = rawNote.trim()
        if (trimmed.length <= maxChars) return trimmed
        val catId = com.example.data.model.LoanCategoryCodec.parseAnyCategoryId(trimmed)
        val subcatId = com.example.data.model.LoanCategoryCodec.parseSubcategoryId(trimmed)
        if (catId == null && subcatId == null) return trimmed.take(maxChars)
        val tagSuffix = com.example.data.model.LoanCategoryCodec.encodeCategoryAndSubcategoryTags(
            userNote = "",
            categoryId = catId,
            subcategoryId = subcatId
        )
        if (tagSuffix.isBlank()) return trimmed.take(maxChars)
        val allowedBody = (maxChars - tagSuffix.length - 1).coerceAtLeast(0)
        val cleanBody = com.example.data.model.LoanCategoryCodec.stripTag(trimmed).take(allowedBody).trimEnd()
        return if (cleanBody.isBlank()) tagSuffix.take(maxChars) else "$cleanBody $tagSuffix"
    }

    fun transactionCreateMap(uid: String, entity: TransactionEntity): Map<String, Any> = mapOf<String, Any?>(
        "userId" to uid,
        "localId" to entity.id.coerceAtLeast(1L),
        "title" to entity.title.trim().ifBlank { "Transaction" }.take(160),
        "amount" to safePositiveDouble(entity.amount),
        "type" to entity.type.name,
        "category" to entity.category.name.take(60),
        "subcategory" to entity.subcategory.trim().take(80),
        "accountLocalId" to entity.accountId.coerceAtLeast(1L),
        "toAccountLocalId" to entity.toAccountId?.takeIf { it >= 1L },
        "note" to preserveMetadataTagsWithinLimit(entity.note, 500),
        "currencyCode" to safeCurrencyCode(entity.currencyCode),
        "timestampMillis" to entity.timestamp.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

    fun transactionUpdateMap(
        entity: TransactionEntity,
        existingDoc: DocumentSnapshot? = null
    ): Map<String, Any> = buildMap {
        put("localId", entity.id.coerceAtLeast(1L))
        put("title", entity.title.trim().ifBlank { "Transaction" }.take(160))
        put("amount", safePositiveDouble(entity.amount))
        put("type", entity.type.name)
        put("category", entity.category.name.take(60))
        put("subcategory", entity.subcategory.trim().take(80))
        put("accountLocalId", entity.accountId.coerceAtLeast(1L))
        val toAcc = entity.toAccountId?.takeIf { it >= 1L }
        if (toAcc != null) {
            put("toAccountLocalId", toAcc)
        } else if (existingDoc?.contains("toAccountLocalId") == true) {
            put("toAccountLocalId", FieldValue.delete())
        }
        put("note", preserveMetadataTagsWithinLimit(entity.note, 500))
        put("currencyCode", safeCurrencyCode(entity.currencyCode))
        put("timestampMillis", entity.timestamp.coerceAtLeast(0L))
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun goalCreateMap(uid: String, entity: SavingsGoalEntity): Map<String, Any> = mapOf<String, Any?>(
        "userId" to uid,
        "localId" to entity.id.coerceAtLeast(1L),
        "name" to entity.name.trim().ifBlank { "Goal" }.take(120),
        "targetAmount" to safePositiveDouble(entity.targetAmount),
        "savedAmount" to safeNonNegativeDouble(entity.savedAmount),
        "dueDateMillis" to entity.dueDateMillis?.takeIf { it >= 0L },
        "colorArgb" to entity.colorArgb,
        "currencyCode" to safeCurrencyCode(entity.currencyCode),
        "localCreatedAtMillis" to entity.createdAt.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

    fun goalUpdateMap(
        entity: SavingsGoalEntity,
        existingDoc: DocumentSnapshot? = null
    ): Map<String, Any> = buildMap {
        put("localId", entity.id.coerceAtLeast(1L))
        put("name", entity.name.trim().ifBlank { "Goal" }.take(120))
        put("targetAmount", safePositiveDouble(entity.targetAmount))
        put("savedAmount", safeNonNegativeDouble(entity.savedAmount))
        val due = entity.dueDateMillis?.takeIf { it >= 0L }
        if (due != null) {
            put("dueDateMillis", due)
        } else if (existingDoc?.contains("dueDateMillis") == true) {
            put("dueDateMillis", FieldValue.delete())
        }
        put("colorArgb", entity.colorArgb)
        put("currencyCode", safeCurrencyCode(entity.currencyCode))
        put("localCreatedAtMillis", entity.createdAt.coerceAtLeast(0L))
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun loanCreateMap(uid: String, entity: LoanEntity): Map<String, Any> = mapOf<String, Any?>(
        "userId" to uid,
        "localId" to entity.id.coerceAtLeast(1L),
        "personName" to entity.personName.trim().ifBlank { "Contact" }.take(120),
        "loanType" to entity.loanType.name,
        "totalAmount" to safePositiveDouble(entity.totalAmount),
        "paidAmount" to safeNonNegativeDouble(entity.paidAmount),
        "note" to entity.note.trim().take(500),
        "dueDateMillis" to entity.dueDateMillis?.takeIf { it >= 0L },
        "currencyCode" to safeCurrencyCode(entity.currencyCode),
        "localCreatedAtMillis" to entity.createdAt.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

    fun loanUpdateMap(
        entity: LoanEntity,
        existingDoc: DocumentSnapshot? = null
    ): Map<String, Any> = buildMap {
        put("localId", entity.id.coerceAtLeast(1L))
        put("personName", entity.personName.trim().ifBlank { "Contact" }.take(120))
        put("loanType", entity.loanType.name)
        put("totalAmount", safePositiveDouble(entity.totalAmount))
        put("paidAmount", safeNonNegativeDouble(entity.paidAmount))
        put("note", entity.note.trim().take(500))
        val due = entity.dueDateMillis?.takeIf { it >= 0L }
        if (due != null) {
            put("dueDateMillis", due)
        } else if (existingDoc?.contains("dueDateMillis") == true) {
            put("dueDateMillis", FieldValue.delete())
        }
        put("currencyCode", safeCurrencyCode(entity.currencyCode))
        put("localCreatedAtMillis", entity.createdAt.coerceAtLeast(0L))
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun budgetCreateMap(uid: String, entity: CategoryBudgetEntity): Map<String, Any> = mapOf(
        "userId" to uid,
        "categoryName" to entity.categoryName.trim().ifBlank { "OTHER" }.take(120),
        "limitAmount" to safeNonNegativeDouble(entity.limitAmount),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun budgetUpdateMap(entity: CategoryBudgetEntity): Map<String, Any> = mapOf(
        "categoryName" to entity.categoryName.trim().ifBlank { "OTHER" }.take(120),
        "limitAmount" to safeNonNegativeDouble(entity.limitAmount),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    // --- Pure Domain Hydrators (used on cloud restore and unit-tested directly) ---

    fun toManagedCategoryItem(rec: FirestoreManagedCategoryRecord): ManagedCategoryItem? {
        val id = rec.categoryId.trim().ifBlank { return null }
        val type = runCatching { TransactionType.valueOf(rec.type) }.getOrDefault(TransactionType.EXPENSE)
        val legacy = rec.legacyCategory?.takeIf { it.isNotBlank() }?.let { raw ->
            runCatching { ExpenseCategory.valueOf(raw) }.getOrNull()
        }
        val subs = rec.subcategories.mapNotNull { map ->
            val key = (map["key"] as? String)?.trim().orEmpty()
            val en = (map["en"] as? String)?.trim().orEmpty()
            val bn = (map["bn"] as? String)?.trim().orEmpty()
            val orig = (map["originalLabel"] as? String)?.trim().orEmpty()
            val iconKey = (map["iconKey"] as? String)?.trim().orEmpty()
            val colorArgb = (map["colorArgb"] as? Number)?.toLong()?.takeIf { it != 0L }
            val isActive = (map["active"] as? Boolean) ?: (map["isActive"] as? Boolean) ?: true
            if (key.isBlank() && en.isBlank() && bn.isBlank()) null
            else SubcategoryOption(
                key = key.ifBlank { en.ifBlank { bn } },
                en = en.ifBlank { bn.ifBlank { key } },
                bn = bn.ifBlank { en.ifBlank { key } },
                originalLabel = orig,
                iconKey = iconKey,
                colorArgb = colorArgb,
                isActive = isActive
            )
        }
        return ManagedCategoryItem(
            id = id,
            type = type,
            en = rec.en.ifBlank { rec.bn.ifBlank { id } },
            bn = rec.bn.ifBlank { rec.en.ifBlank { id } },
            accentColor = Color(rec.colorArgb),
            iconKey = rec.iconKey.ifBlank { "category" },
            isBuiltIn = rec.builtIn,
            isActive = rec.active,
            legacyCategory = legacy,
            subcategories = subs,
            sortOrder = rec.sortOrder.coerceAtLeast(0)
        )
    }

    fun extractCurrencyBudgets(raw: Map<String, Any>?): Map<String, Double> {
        if (raw.isNullOrEmpty()) return emptyMap()
        val out = linkedMapOf<String, Double>()
        raw.forEach { (key, value) ->
            val num = (value as? Number)?.toDouble() ?: (value as? String)?.toDoubleOrNull()
            if (num != null && num.isFinite() && num >= 0.0) {
                out[AppCurrency.fromCode(key).code] = num
            }
        }
        return out
    }

    fun resolveRestoredAccountOrder(
        cloudProfile: FirestoreUserProfile?,
        cloudAccounts: List<FirestoreAccountRecord>
    ): List<Long>? {
        val fromProfile = cloudProfile?.accountOrder?.filter { it >= 1L }?.distinct().orEmpty()
        if (fromProfile.isNotEmpty()) return fromProfile
        val withSort = cloudAccounts.filter { it.sortOrder != null && it.localId >= 1L }
        if (withSort.isNotEmpty()) {
            return cloudAccounts
                .sortedWith(compareBy<FirestoreAccountRecord> { it.sortOrder ?: Int.MAX_VALUE }.thenBy { it.localId })
                .map { it.localId.coerceAtLeast(1L) }
                .distinct()
        }
        return null
    }

    fun hasCloudProfileCustomizations(profile: FirestoreUserProfile?): Boolean {
        if (profile == null) return false
        return profile.displayName.isNotBlank() ||
            profile.monthlyBudget > 0.0 ||
            extractCurrencyBudgets(profile.monthlyBudgetsByCurrency).isNotEmpty() ||
            !profile.accountOrder.isNullOrEmpty() ||
            !profile.categoryOrderExpense.isNullOrEmpty() ||
            !profile.categoryOrderIncome.isNullOrEmpty() ||
            !profile.categoryOrderTransfer.isNullOrEmpty() ||
            !profile.deletedCategoryIds.isNullOrEmpty() ||
            !profile.homeSectionOrder.isNullOrEmpty() ||
            !profile.hiddenHomeSections.isNullOrEmpty() ||
            profile.homeLayoutStyle != null ||
            profile.categorySortMode != null ||
            profile.secondaryCurrencyCode.isNotBlank() ||
            (profile.mainCurrencyCode.isNotBlank() && !profile.mainCurrencyCode.equals("BDT", ignoreCase = true)) ||
            (profile.userCountryCode.isNotBlank() && !profile.userCountryCode.equals("BD", ignoreCase = true)) ||
            !profile.languageCode.isNullOrBlank() ||
            profile.themeMode != null ||
            profile.colourTheme != null ||
            profile.customThemeColorArgb != null ||
            !profile.customAvatarId.isNullOrBlank() ||
            !profile.customAvatarImageBase64.isNullOrBlank() ||
            profile.hideBalances == true ||
            profile.startOfWeek != null ||
            profile.voiceAlertEnabled == true ||
            (profile.notifDailySpendLimit ?: 0.0) > 0.0 ||
            profile.notifAppUpdateEnabled == false ||
            profile.notifRecurringBillEnabled == false ||
            profile.notifCategoryBudgetEnabled == false ||
            profile.notifSyncProblemEnabled == false ||
            profile.notifUnusualSpendEnabled == false ||
            profile.notifLowWalletBalanceEnabled == false ||
            (profile.notifLowWalletBalanceThreshold ?: 0.0) > 0.0 ||
            profile.notifSavingsGoalEnabled == false ||
            profile.notifPeriodicSummaryEnabled == false ||
            profile.notifBackupEnabled == false ||
            !profile.recurringBills.isNullOrEmpty() ||
            !profile.customLabelTranslationsJson.isNullOrBlank()
    }

    fun resolveRestoredAvatarUrl(
        cloudProfile: FirestoreUserProfile?,
        context: Context?
    ): String? {
        if (cloudProfile == null) return null
        val portableId = cloudProfile.customAvatarId?.trim()
        if (!portableId.isNullOrBlank()) return portableId
        val base64 = cloudProfile.customAvatarImageBase64?.trim()
        if (!base64.isNullOrBlank() && context != null) {
            AvatarSyncCodec.restoreBase64AvatarToLocalFile(
                context = context,
                base64Jpeg = base64,
                filePrefix = "google_avatar_"
            )?.let { return it }
        }
        // Only clear local custom avatar if cloud explicitly synced BOTH fields as empty.
        return if (cloudProfile.customAvatarId != null && cloudProfile.customAvatarImageBase64 != null) {
            ""
        } else {
            null
        }
    }

    suspend fun hydrateCloudProfileIntoPrefs(
        prefsRepo: UserPreferencesRepository,
        cloudProfile: FirestoreUserProfile?,
        cloudCategories: List<FirestoreManagedCategoryRecord>,
        cloudAccounts: List<FirestoreAccountRecord>,
        fallbackDisplayName: String,
        context: Context? = null
    ) {
        val restoredCategories = cloudCategories
            .sortedBy { it.sortOrder }
            .mapNotNull { toManagedCategoryItem(it) }
        val resolvedAccountOrder = resolveRestoredAccountOrder(cloudProfile, cloudAccounts)
        val currencyBudgets = extractCurrencyBudgets(cloudProfile?.monthlyBudgetsByCurrency)
        val parsedSortMode = cloudProfile?.categorySortMode?.let {
            runCatching { CategorySortMode.valueOf(it) }.getOrNull()
        }
        val parsedHomeOrder = cloudProfile?.homeSectionOrder?.mapNotNull {
            runCatching { HomeSectionId.valueOf(it) }.getOrNull()
        }?.takeIf { it.isNotEmpty() }
        val parsedHiddenHome = cloudProfile?.hiddenHomeSections?.mapNotNull {
            runCatching { HomeSectionId.valueOf(it) }.getOrNull()
        }?.toSet()
        val parsedHomeStyle = cloudProfile?.homeLayoutStyle?.let {
            runCatching { HomeLayoutStyle.valueOf(it) }.getOrNull()
        }
        val parsedLanguage = cloudProfile?.languageCode?.takeIf { it.isNotBlank() }?.let {
            AppLanguage.fromCode(it)
        }
        val parsedThemeMode = cloudProfile?.themeMode?.let {
            runCatching { AppThemeMode.valueOf(it) }.getOrNull()
        }
        val parsedColourTheme = cloudProfile?.colourTheme?.let {
            runCatching { AppColourTheme.valueOf(it) }.getOrNull()
        }
        val parsedStartOfWeek = cloudProfile?.startOfWeek?.let {
            runCatching { StartOfWeek.valueOf(it) }.getOrNull()
        }
        val parsedHonorific = cloudProfile?.voiceAlertHonorific?.takeIf { it.isNotBlank() }?.let {
            VoiceAlertHonorific.fromCode(it)
        }
        val restoredBills = cloudProfile?.recurringBills?.let { mapsToRecurringBills(it) }
        val restoredAvatarUrl = resolveRestoredAvatarUrl(cloudProfile, context)
        val restoredTranslations = cloudProfile?.customLabelTranslationsJson?.takeIf { it.isNotBlank() }

        val migratedCloudCategories = com.example.data.model.CategorySystemMigrator.migrateCategoryPrefs(
            overrides = restoredCategories,
            deletedIds = cloudProfile?.deletedCategoryIds?.toSet().orEmpty(),
            expenseOrder = cloudProfile?.categoryOrderExpense.orEmpty(),
            incomeOrder = cloudProfile?.categoryOrderIncome.orEmpty(),
            transferOrder = cloudProfile?.categoryOrderTransfer.orEmpty()
        )

        prefsRepo.applyCloudProfileCustomizations(
            displayName = cloudProfile?.displayName?.ifBlank { fallbackDisplayName },
            userCountryCode = cloudProfile?.userCountryCode?.takeIf { it.isNotBlank() },
            mainCurrencyCode = cloudProfile?.mainCurrencyCode?.takeIf { it.isNotBlank() },
            secondaryCurrencyCode = cloudProfile?.secondaryCurrencyCode,
            monthlyBudget = cloudProfile?.monthlyBudget,
            monthlyBudgetsByCurrency = currencyBudgets.takeIf { it.isNotEmpty() },
            accountOrder = resolvedAccountOrder,
            categoryOrderExpense = cloudProfile?.categoryOrderExpense?.let { migratedCloudCategories.categoryOrderExpense },
            categoryOrderIncome = cloudProfile?.categoryOrderIncome?.let { migratedCloudCategories.categoryOrderIncome },
            categoryOrderTransfer = cloudProfile?.categoryOrderTransfer?.let { migratedCloudCategories.categoryOrderTransfer },
            categorySortMode = parsedSortMode,
            managedCategoryOverrides = if (cloudCategories.isNotEmpty()) migratedCloudCategories.managedCategoryOverrides else null,
            deletedCategoryIds = cloudProfile?.deletedCategoryIds?.let { migratedCloudCategories.deletedCategoryIds },
            homeSectionOrder = parsedHomeOrder,
            hiddenHomeSections = parsedHiddenHome,
            homeLayoutStyle = parsedHomeStyle,
            language = parsedLanguage,
            themeMode = parsedThemeMode,
            colourTheme = parsedColourTheme,
            customThemeColorArgb = cloudProfile?.customThemeColorArgb,
            googleCustomAvatarUrl = restoredAvatarUrl,
            hideBalances = cloudProfile?.hideBalances,
            enableSubcategories = cloudProfile?.enableSubcategories,
            autoOpenKeypad = cloudProfile?.autoOpenKeypad,
            defaultAccountId = cloudProfile?.defaultAccountId,
            startOfWeek = parsedStartOfWeek,
            hapticFeedbackEnabled = cloudProfile?.hapticFeedbackEnabled,
            notifBudgetAlerts = cloudProfile?.notifBudgetAlerts,
            notifCreditAlerts = cloudProfile?.notifCreditAlerts,
            notifLoanReminders = cloudProfile?.notifLoanReminders,
            notifDailyReminderEnabled = cloudProfile?.notifDailyReminderEnabled,
            notifDailyReminderHour = cloudProfile?.notifDailyReminderHour,
            notifDailyReminderMinute = cloudProfile?.notifDailyReminderMinute,
            voiceAlertEnabled = cloudProfile?.voiceAlertEnabled,
            voiceAlertHonorific = parsedHonorific,
            notifLoanDayBeforeEnabled = cloudProfile?.notifLoanDayBeforeEnabled,
            notifLoanReminderHour = cloudProfile?.notifLoanReminderHour,
            notifLoanReminderMinute = cloudProfile?.notifLoanReminderMinute,
            notifHighSpendAlertEnabled = cloudProfile?.notifHighSpendAlertEnabled,
            notifDailySpendLimit = cloudProfile?.notifDailySpendLimit,
            notifAppUpdateEnabled = cloudProfile?.notifAppUpdateEnabled,
            notifRecurringBillEnabled = cloudProfile?.notifRecurringBillEnabled,
            notifCategoryBudgetEnabled = cloudProfile?.notifCategoryBudgetEnabled,
            notifSyncProblemEnabled = cloudProfile?.notifSyncProblemEnabled,
            notifUnusualSpendEnabled = cloudProfile?.notifUnusualSpendEnabled,
            notifLowWalletBalanceEnabled = cloudProfile?.notifLowWalletBalanceEnabled,
            notifLowWalletBalanceThreshold = cloudProfile?.notifLowWalletBalanceThreshold,
            notifSavingsGoalEnabled = cloudProfile?.notifSavingsGoalEnabled,
            notifPeriodicSummaryEnabled = cloudProfile?.notifPeriodicSummaryEnabled,
            notifBackupEnabled = cloudProfile?.notifBackupEnabled,
            recurringBills = restoredBills,
            customLabelTranslationsJson = restoredTranslations
        )
    }
}

/**
 * Central Firebase Firestore data store connected to the app's accounts/cards, transactions
 * (including entries created via Voice Entry and Receipt Scan), goals, loans, budgets,
 * custom categories/sub-categories, ordering, and user profile customizations.
 *
 * - Strictly connects to the provisioned named database (`R.string.firestore_database_id`).
 * - Always operates asynchronously in the background so local Room storage stays instant and
 *   completely non-blocking offline or in Guest Mode.
 * - Strictly requires a signed-in Google Firebase Auth `uid` (`Firebase.auth.currentUser?.uid`)
 *   and isolates all documents under `/users/{uid}/...`.
 */
class FirestoreFinanceRepository(context: Context) {

    private val appContext = context.applicationContext
    private val activeListeners = mutableListOf<ListenerRegistration>()

    private fun getFirestoreOrNull(): FirebaseFirestore? {
        return try {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
            if (FirebaseApp.getApps(appContext).isEmpty()) return null
            val databaseId = appContext.getString(R.string.firestore_database_id).trim()
            if (databaseId.isBlank()) return null
            FirebaseFirestore.getInstance(databaseId)
        } catch (e: Exception) {
            Log.d(TAG, "Firestore instance unavailable in current environment: ${e.localizedMessage}")
            null
        }
    }

    fun currentAuthenticatedUid(): String? {
        return try {
            if (FirebaseApp.getApps(appContext).isEmpty()) return null
            Firebase.auth.currentUser?.uid?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Detaches all active Firestore snapshot listeners cleanly inside `NonCancellable`
     * before signing out of Firebase Auth to prevent teardown PERMISSION_DENIED races.
     */
    suspend fun detachAllListeners() = withContext(NonCancellable) {
        synchronized(activeListeners) {
            activeListeners.forEach { reg -> runCatching { reg.remove() } }
            activeListeners.clear()
        }
    }

    /**
     * Observes the authenticated user's accounts/cards collection in real time.
     * Call ONLY when `uid` is verified from `Firebase.auth.currentUser?.uid`.
     */
    fun observeAccounts(uid: String): Flow<List<FirestoreAccountRecord>> = callbackFlow {
        val db = getFirestoreOrNull()
        if (db == null || uid.isBlank()) {
            close()
            return@callbackFlow
        }
        val path = "users/$uid/accounts"
        val registration = db.collection("users")
            .document(uid)
            .collection("accounts")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    val wrapped = handleFirestoreError(error, OperationType.LIST, path)
                    close(wrapped)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreAccountRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.orEmpty()
                trySend(items)
            }
        synchronized(activeListeners) { activeListeners.add(registration) }
        awaitClose {
            registration.remove()
            synchronized(activeListeners) { activeListeners.remove(registration) }
        }
    }

    private sealed interface BatchWriteOp {
        val ref: DocumentReference
        val collectionName: String
        val docId: String
        val itemLabel: String

        data class Set(
            override val ref: DocumentReference,
            val data: Map<String, Any>,
            override val collectionName: String,
            override val docId: String,
            override val itemLabel: String = ""
        ) : BatchWriteOp

        data class Update(
            override val ref: DocumentReference,
            val data: Map<String, Any>,
            override val collectionName: String,
            override val docId: String,
            override val itemLabel: String = ""
        ) : BatchWriteOp

        data class Delete(
            override val ref: DocumentReference,
            override val collectionName: String,
            override val docId: String,
            override val itemLabel: String = ""
        ) : BatchWriteOp
    }

    private suspend fun ensureFreshAuthToken(forceRefresh: Boolean = false) {
        val user = runCatching {
            if (FirebaseApp.getApps(appContext).isEmpty()) null else Firebase.auth.currentUser
        }.getOrNull() ?: throw handleFirestoreError(
            error = IllegalStateException("UNAUTHENTICATED: Google sign-in session is missing or expired."),
            operationType = OperationType.GET,
            path = "auth/session",
            collectionName = "auth"
        )
        try {
            user.getIdToken(forceRefresh).awaitTask()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw handleFirestoreError(
                error = e,
                operationType = OperationType.GET,
                path = "auth/${user.uid}",
                collectionName = "auth"
            )
        }
    }

    private suspend fun fetchProfileDocFromServer(userDoc: DocumentReference, userPath: String): DocumentSnapshot {
        return try {
            userDoc.get(Source.SERVER).awaitTask()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw handleFirestoreError(
                error = e,
                operationType = OperationType.GET,
                path = userPath,
                collectionName = "profile"
            )
        }
    }

    private suspend fun fetchSubcollectionFromServer(
        userDoc: DocumentReference,
        userPath: String,
        subcollection: String
    ): List<DocumentSnapshot> {
        val path = "$userPath/$subcollection"
        return try {
            userDoc.collection(subcollection).get(Source.SERVER).awaitTask().documents
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw handleFirestoreError(
                error = e,
                operationType = OperationType.LIST,
                path = path,
                collectionName = subcollection
            )
        }
    }

    private suspend fun executeSingleWriteOp(op: BatchWriteOp) {
        when (op) {
            is BatchWriteOp.Set -> op.ref.set(op.data).awaitTask()
            is BatchWriteOp.Update -> op.ref.update(op.data).awaitTask()
            is BatchWriteOp.Delete -> op.ref.delete().awaitTask()
        }
    }

    /**
     * Commits one collection's operations in fast batched chunks (400 writes/batch).
     * - If UNAUTHENTICATED occurs, refreshes Firebase Auth ID token once and retries.
     * - If a global transient/network/quota error occurs, throws immediately so coordinator retries.
     * - If a document/rule error occurs (e.g. PERMISSION_DENIED, INVALID_ARGUMENT, NOT_FOUND),
     *   automatically isolates per document so all valid items STILL sync while every failing item
     *   is returned with its exact collection, docId, item label, Firestore code, and reason.
     */
    private suspend fun commitCollectionOperations(
        fs: FirebaseFirestore,
        collectionName: String,
        collectionPath: String,
        operations: List<BatchWriteOp>
    ): List<FirestoreSyncFailureItem> {
        if (operations.isEmpty()) return emptyList()
        val failedItems = mutableListOf<FirestoreSyncFailureItem>()
        // Deduplicate by docId so two local items never issue conflicting ops on the same DocumentReference.
        val dedupedOps = linkedMapOf<String, BatchWriteOp>()
        operations.forEach { op ->
            dedupedOps[op.docId] = op
        }

        for (chunk in dedupedOps.values.toList().chunked(400)) {
            val batchErr = commitSingleChunk(fs, chunk)
            if (batchErr == null) continue

            val firstCode = extractFirestoreErrorCode(batchErr)
            // Self-heal stale ID tokens once on UNAUTHENTICATED.
            if (firstCode == "UNAUTHENTICATED") {
                runCatching { ensureFreshAuthToken(forceRefresh = true) }
                val retryErr = commitSingleChunk(fs, chunk)
                if (retryErr == null) continue
                throw handleFirestoreError(
                    error = retryErr,
                    operationType = OperationType.WRITE,
                    path = collectionPath,
                    collectionName = collectionName
                )
            }

            // Global transient or connectivity errors affect the whole request; surface immediately for retry.
            if (isTransientSyncError(batchErr)) {
                throw handleFirestoreError(
                    error = batchErr,
                    operationType = OperationType.WRITE,
                    path = collectionPath,
                    collectionName = collectionName
                )
            }

            // Single-doc batch failure -> record directly without redundant retry.
            if (chunk.size == 1) {
                val single = chunk.first()
                failedItems += buildFailureItem(single, batchErr)
                continue
            }

            // Document/rule error in a multi-doc batch -> isolate per document so all valid items sync
            // and the exact failing document(s) + error code + reason are pinpointed.
            for (op in chunk) {
                try {
                    executeSingleWriteOp(op)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (isTransientSyncError(e) || extractFirestoreErrorCode(e) == "UNAUTHENTICATED") {
                        throw handleFirestoreError(
                            error = e,
                            operationType = OperationType.WRITE,
                            path = op.ref.path,
                            collectionName = op.collectionName,
                            itemLabel = op.itemLabel.takeIf { it.isNotBlank() }
                        )
                    }
                    failedItems += buildFailureItem(op, e)
                }
            }
        }
        return failedItems
    }

    private suspend fun commitSingleChunk(
        fs: FirebaseFirestore,
        chunk: List<BatchWriteOp>
    ): Exception? {
        val batch = fs.batch()
        for (op in chunk) {
            when (op) {
                is BatchWriteOp.Set -> batch.set(op.ref, op.data)
                is BatchWriteOp.Update -> batch.update(op.ref, op.data)
                is BatchWriteOp.Delete -> batch.delete(op.ref)
            }
        }
        return try {
            batch.commit().awaitTask()
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e
        }
    }

    private fun buildFailureItem(op: BatchWriteOp, error: Throwable): FirestoreSyncFailureItem {
        val code = extractFirestoreErrorCode(error).ifBlank { "UNKNOWN" }
        val reason = error.message?.trim().takeIf { !it.isNullOrBlank() }
            ?: error.cause?.message?.trim().takeIf { !it.isNullOrBlank() }
            ?: error.javaClass.simpleName
        return FirestoreSyncFailureItem(
            collection = op.collectionName,
            docId = op.docId,
            itemLabel = op.itemLabel,
            errorCode = code,
            reason = reason
        )
    }

    /**
     * Pushes the complete current central Room data store and all account-scoped customizations
     * (cards/accounts + ordering, transactions, goals + currency, loans, category budgets,
     * custom categories/sub-categories + ordering, multi-currency monthly budgets, and profile prefs)
     * to Firestore under `/users/{uid}/...` using parallel server metadata reads and per-collection
     * batched commits with automatic per-item failure isolation.
     */
    suspend fun pushCentralStoreSnapshot(
        roomDb: AppDatabase,
        prefs: UserPrefs
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentAuthenticatedUid()
            ?: return@withContext Result.failure(
                handleFirestoreError(
                    error = IllegalStateException("UNAUTHENTICATED: Account sign-in required for cloud sync."),
                    operationType = OperationType.WRITE,
                    path = "auth/session",
                    collectionName = "auth"
                )
            )
        val fs = getFirestoreOrNull()
            ?: return@withContext Result.failure(
                handleFirestoreError(
                    error = IllegalStateException("UNAVAILABLE: Cloud sync service is currently unavailable."),
                    operationType = OperationType.WRITE,
                    path = "users/$uid",
                    collectionName = "firestore"
                )
            )
        val userDoc = fs.collection("users").document(uid)
        val userPath = "users/$uid"

        try {
            // Ensure Firebase Auth ID token is fresh before issuing server reads/writes.
            ensureFreshAuthToken(forceRefresh = false)

            // Read all local records from Room and existing server document metadata in parallel.
            val accounts = roomDb.accountDao().getAllAccountsOnce()
            val transactions = roomDb.transactionDao().getAllTransactionsOnce()
            val goals = roomDb.savingsGoalDao().getAllGoalsOnce()
            val loans = roomDb.loanDao().getAllLoansOnce()
            val budgets = roomDb.categoryBudgetDao().getAllCategoryBudgetsOnce()

            val metadata = try {
                fetchServerMetadata(userDoc, userPath)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (extractFirestoreErrorCode(e) == "UNAUTHENTICATED") {
                    ensureFreshAuthToken(forceRefresh = true)
                    fetchServerMetadata(userDoc, userPath)
                } else {
                    throw e
                }
            }

            val allFailedItems = mutableListOf<FirestoreSyncFailureItem>()

            // 1. User profile, multi-currency monthly budgets, ordering & customization preferences.
            // Never call Set(createMap) on an existing doc because Firestore evaluates Set on an existing
            // doc as `allow update` and rejects createdAt changes.
            val profileOp = if (metadata.profileDoc.exists()) {
                BatchWriteOp.Update(
                    ref = userDoc,
                    data = FirestorePayloadMapper.profileUpdateMap(prefs, metadata.profileDoc),
                    collectionName = "profile",
                    docId = uid,
                    itemLabel = prefs.userName.ifBlank { "Profile & Settings" }
                )
            } else {
                BatchWriteOp.Set(
                    ref = userDoc,
                    data = FirestorePayloadMapper.profileCreateMap(uid, prefs),
                    collectionName = "profile",
                    docId = uid,
                    itemLabel = prefs.userName.ifBlank { "Profile & Settings" }
                )
            }
            allFailedItems += commitCollectionOperations(
                fs = fs,
                collectionName = "profile",
                collectionPath = userPath,
                operations = listOf(profileOp)
            )

            // 2. Custom & overridden categories/sub-categories with explicit sortOrder + stale pruning
            val categoryOps = mutableListOf<BatchWriteOp>()
            val activeCategoryDocIds = mutableSetOf<String>()
            prefs.managedCategoryOverrides.forEachIndexed { idx, cat ->
                val orderList = prefs.categoryOrderFor(cat.type)
                val resolvedOrder = orderList.indexOf(cat.id)
                    .takeIf { it >= 0 }
                    ?: cat.sortOrder.takeIf { it in 0 until Int.MAX_VALUE }
                    ?: idx
                val docId = FirestorePayloadMapper.categoryDocId(cat.id)
                activeCategoryDocIds.add(docId)
                val docRef = userDoc.collection("categories").document(docId)
                val existing = metadata.categoriesById[docId]
                val label = cat.en.ifBlank { cat.bn.ifBlank { cat.id } }
                categoryOps += if (existing != null && existing.exists()) {
                    BatchWriteOp.Update(
                        ref = docRef,
                        data = FirestorePayloadMapper.managedCategoryUpdateMap(cat, resolvedOrder, existing),
                        collectionName = "categories",
                        docId = docId,
                        itemLabel = label
                    )
                } else {
                    BatchWriteOp.Set(
                        ref = docRef,
                        data = FirestorePayloadMapper.managedCategoryCreateMap(uid, cat, resolvedOrder),
                        collectionName = "categories",
                        docId = docId,
                        itemLabel = label
                    )
                }
            }
            metadata.categoriesById.forEach { (docId, docSnap) ->
                if (docId !in activeCategoryDocIds) {
                    categoryOps += BatchWriteOp.Delete(
                        ref = docSnap.reference,
                        collectionName = "categories",
                        docId = docId,
                        itemLabel = docSnap.getString("en").orEmpty()
                    )
                }
            }
            allFailedItems += commitCollectionOperations(
                fs = fs,
                collectionName = "categories",
                collectionPath = "$userPath/categories",
                operations = categoryOps
            )

            // 3. Accounts / Cards (including explicit sortOrder)
            val accountOps = mutableListOf<BatchWriteOp>()
            val orderIndexMap = prefs.accountOrder.withIndex().associate { (i, id) -> id to i }
            accounts.forEachIndexed { fallbackIdx, acc ->
                val resolvedAccOrder = orderIndexMap[acc.id] ?: (prefs.accountOrder.size + fallbackIdx)
                val docId = FirestorePayloadMapper.accountDocId(acc.id)
                val docRef = userDoc.collection("accounts").document(docId)
                val existing = metadata.accountsById[docId]
                accountOps += if (existing != null && existing.exists()) {
                    BatchWriteOp.Update(
                        ref = docRef,
                        data = FirestorePayloadMapper.accountUpdateMap(acc, resolvedAccOrder),
                        collectionName = "accounts",
                        docId = docId,
                        itemLabel = acc.name
                    )
                } else {
                    BatchWriteOp.Set(
                        ref = docRef,
                        data = FirestorePayloadMapper.accountCreateMap(uid, acc, resolvedAccOrder),
                        collectionName = "accounts",
                        docId = docId,
                        itemLabel = acc.name
                    )
                }
            }
            allFailedItems += commitCollectionOperations(
                fs = fs,
                collectionName = "accounts",
                collectionPath = "$userPath/accounts",
                operations = accountOps
            )

            // 4. Transactions (including Voice Entry, Receipt Scan, manual entries & transfers)
            val txOps = transactions.map { tx ->
                val docId = FirestorePayloadMapper.transactionDocId(tx.id)
                val docRef = userDoc.collection("transactions").document(docId)
                val existing = metadata.transactionsById[docId]
                if (existing != null && existing.exists()) {
                    BatchWriteOp.Update(
                        ref = docRef,
                        data = FirestorePayloadMapper.transactionUpdateMap(tx, existing),
                        collectionName = "transactions",
                        docId = docId,
                        itemLabel = tx.title
                    )
                } else {
                    BatchWriteOp.Set(
                        ref = docRef,
                        data = FirestorePayloadMapper.transactionCreateMap(uid, tx),
                        collectionName = "transactions",
                        docId = docId,
                        itemLabel = tx.title
                    )
                }
            }
            allFailedItems += commitCollectionOperations(
                fs = fs,
                collectionName = "transactions",
                collectionPath = "$userPath/transactions",
                operations = txOps
            )

            // 5. Savings Goals (including currencyCode)
            val goalOps = goals.map { goal ->
                val docId = FirestorePayloadMapper.goalDocId(goal.id)
                val docRef = userDoc.collection("goals").document(docId)
                val existing = metadata.goalsById[docId]
                if (existing != null && existing.exists()) {
                    BatchWriteOp.Update(
                        ref = docRef,
                        data = FirestorePayloadMapper.goalUpdateMap(goal, existing),
                        collectionName = "goals",
                        docId = docId,
                        itemLabel = goal.name
                    )
                } else {
                    BatchWriteOp.Set(
                        ref = docRef,
                        data = FirestorePayloadMapper.goalCreateMap(uid, goal),
                        collectionName = "goals",
                        docId = docId,
                        itemLabel = goal.name
                    )
                }
            }
            allFailedItems += commitCollectionOperations(
                fs = fs,
                collectionName = "goals",
                collectionPath = "$userPath/goals",
                operations = goalOps
            )

            // 6. Loans / Debts & Dues
            val loanOps = loans.map { loan ->
                val docId = FirestorePayloadMapper.loanDocId(loan.id)
                val docRef = userDoc.collection("loans").document(docId)
                val existing = metadata.loansById[docId]
                if (existing != null && existing.exists()) {
                    BatchWriteOp.Update(
                        ref = docRef,
                        data = FirestorePayloadMapper.loanUpdateMap(loan, existing),
                        collectionName = "loans",
                        docId = docId,
                        itemLabel = loan.personName
                    )
                } else {
                    BatchWriteOp.Set(
                        ref = docRef,
                        data = FirestorePayloadMapper.loanCreateMap(uid, loan),
                        collectionName = "loans",
                        docId = docId,
                        itemLabel = loan.personName
                    )
                }
            }
            allFailedItems += commitCollectionOperations(
                fs = fs,
                collectionName = "loans",
                collectionPath = "$userPath/loans",
                operations = loanOps
            )

            // 7. Category Budgets (multi-currency & custom categories) + stale pruning
            val budgetOps = mutableListOf<BatchWriteOp>()
            val activeBudgetDocIds = mutableSetOf<String>()
            budgets.forEach { budget ->
                val docId = FirestorePayloadMapper.budgetDocId(budget.categoryName)
                activeBudgetDocIds.add(docId)
                val docRef = userDoc.collection("budgets").document(docId)
                val existing = metadata.budgetsById[docId]
                budgetOps += if (existing != null && existing.exists()) {
                    BatchWriteOp.Update(
                        ref = docRef,
                        data = FirestorePayloadMapper.budgetUpdateMap(budget),
                        collectionName = "budgets",
                        docId = docId,
                        itemLabel = budget.categoryName
                    )
                } else {
                    BatchWriteOp.Set(
                        ref = docRef,
                        data = FirestorePayloadMapper.budgetCreateMap(uid, budget),
                        collectionName = "budgets",
                        docId = docId,
                        itemLabel = budget.categoryName
                    )
                }
            }
            metadata.budgetsById.forEach { (docId, docSnap) ->
                if (docId !in activeBudgetDocIds) {
                    budgetOps += BatchWriteOp.Delete(
                        ref = docSnap.reference,
                        collectionName = "budgets",
                        docId = docId,
                        itemLabel = docSnap.getString("categoryName").orEmpty()
                    )
                }
            }
            allFailedItems += commitCollectionOperations(
                fs = fs,
                collectionName = "budgets",
                collectionPath = "$userPath/budgets",
                operations = budgetOps
            )

            if (allFailedItems.isNotEmpty()) {
                val primary = allFailedItems.first()
                val err = handleFirestoreError(
                    error = IllegalStateException(primary.formatLine()),
                    operationType = OperationType.WRITE,
                    path = "$userPath/${primary.collection}/${primary.docId}",
                    collectionName = primary.collection,
                    itemLabel = primary.itemLabel.takeIf { it.isNotBlank() },
                    failedItems = allFailedItems
                )
                return@withContext Result.failure(err)
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val wrapped = handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(wrapped)
        }
    }

    private suspend fun fetchServerMetadata(
        userDoc: DocumentReference,
        userPath: String
    ): ServerSnapshotMetadata = coroutineScope {
        val profileDef = async { fetchProfileDocFromServer(userDoc, userPath) }
        val catsDef = async { fetchSubcollectionFromServer(userDoc, userPath, "categories").associateBy { it.id } }
        val accsDef = async { fetchSubcollectionFromServer(userDoc, userPath, "accounts").associateBy { it.id } }
        val txsDef = async { fetchSubcollectionFromServer(userDoc, userPath, "transactions").associateBy { it.id } }
        val goalsDef = async { fetchSubcollectionFromServer(userDoc, userPath, "goals").associateBy { it.id } }
        val loansDef = async { fetchSubcollectionFromServer(userDoc, userPath, "loans").associateBy { it.id } }
        val budgetsDef = async { fetchSubcollectionFromServer(userDoc, userPath, "budgets").associateBy { it.id } }
        ServerSnapshotMetadata(
            profileDoc = profileDef.await(),
            categoriesById = catsDef.await(),
            accountsById = accsDef.await(),
            transactionsById = txsDef.await(),
            goalsById = goalsDef.await(),
            loansById = loansDef.await(),
            budgetsById = budgetsDef.await()
        )
    }

    private data class ServerSnapshotMetadata(
        val profileDoc: DocumentSnapshot,
        val categoriesById: Map<String, DocumentSnapshot>,
        val accountsById: Map<String, DocumentSnapshot>,
        val transactionsById: Map<String, DocumentSnapshot>,
        val goalsById: Map<String, DocumentSnapshot>,
        val loansById: Map<String, DocumentSnapshot>,
        val budgetsById: Map<String, DocumentSnapshot>
    )

    suspend fun deleteAccountDoc(localAccountId: Long): Result<Unit> =
        deleteSubcollectionDoc("accounts", FirestorePayloadMapper.accountDocId(localAccountId))

    suspend fun deleteTransactionDoc(localTransactionId: Long): Result<Unit> =
        deleteSubcollectionDoc("transactions", FirestorePayloadMapper.transactionDocId(localTransactionId))

    suspend fun deleteGoalDoc(localGoalId: Long): Result<Unit> =
        deleteSubcollectionDoc("goals", FirestorePayloadMapper.goalDocId(localGoalId))

    suspend fun deleteLoanDoc(localLoanId: Long): Result<Unit> =
        deleteSubcollectionDoc("loans", FirestorePayloadMapper.loanDocId(localLoanId))

    suspend fun deleteCategoryDoc(categoryId: String): Result<Unit> =
        deleteSubcollectionDoc("categories", FirestorePayloadMapper.categoryDocId(categoryId))

    suspend fun deleteDocumentByPathKey(docPathKey: String): Result<Unit> {
        val clean = docPathKey.trim()
        if (clean.isEmpty()) return Result.success(Unit)
        if (clean == FirestoreReconcileMerger.PENDING_CLEAR_ALL_KEY) {
            return clearAllUserSubcollections()
        }
        val parts = clean.split("/", limit = 2)
        if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            return Result.success(Unit)
        }
        return deleteSubcollectionDoc(parts[0], parts[1])
    }

    suspend fun clearAllUserSubcollections(): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentAuthenticatedUid()
            ?: return@withContext Result.failure(
                handleFirestoreError(
                    error = IllegalStateException("UNAUTHENTICATED: Account sign-in required for cloud sync."),
                    operationType = OperationType.DELETE,
                    path = "auth/session",
                    collectionName = "auth"
                )
            )
        val fs = getFirestoreOrNull()
            ?: return@withContext Result.failure(
                handleFirestoreError(
                    error = IllegalStateException("UNAVAILABLE: Cloud sync service is currently unavailable."),
                    operationType = OperationType.DELETE,
                    path = "users/$uid",
                    collectionName = "firestore"
                )
            )
        val userDoc = fs.collection("users").document(uid)
        val userPath = "users/$uid"
        val subcollections = listOf("accounts", "transactions", "goals", "loans", "budgets", "categories")
        try {
            ensureFreshAuthToken(forceRefresh = false)
            val failedItems = mutableListOf<FirestoreSyncFailureItem>()
            for (sub in subcollections) {
                val docs = fetchSubcollectionFromServer(userDoc, userPath, sub)
                val ops = docs.map { doc ->
                    BatchWriteOp.Delete(
                        ref = doc.reference,
                        collectionName = sub,
                        docId = doc.id
                    )
                }
                failedItems += commitCollectionOperations(
                    fs = fs,
                    collectionName = sub,
                    collectionPath = "$userPath/$sub",
                    operations = ops
                )
            }
            if (failedItems.isNotEmpty()) {
                val primary = failedItems.first()
                return@withContext Result.failure(
                    handleFirestoreError(
                        error = IllegalStateException(primary.formatLine()),
                        operationType = OperationType.DELETE,
                        path = "$userPath/${primary.collection}/${primary.docId}",
                        collectionName = primary.collection,
                        failedItems = failedItems
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val wrapped = handleFirestoreError(e, OperationType.DELETE, userPath)
            Result.failure(wrapped)
        }
    }

    /**
     * Reconciles Firestore and the local Room/DataStore central data store upon Google Sign-In:
     * - Always fetches authoritative server records (`Source.SERVER`) in parallel so re-login
     *   never reads stale local SDK cache and restores all cloud records & customizations cleanly.
     * - Merges non-destructively with local Room/DataStore using [FirestoreReconcileMerger] so
     *   newer local entries are NEVER deleted or overwritten.
     * - On an empty device (after logout, reinstall, or Guest->Google sign-in), hydrates all cloud
     *   records and full profile customizations directly.
     *
     * Returns the count of cloud records imported into local storage.
     */
    suspend fun reconcileOnSignIn(
        roomDb: AppDatabase,
        prefsRepo: UserPreferencesRepository,
        currentPrefs: UserPrefs,
        pendingDeleteKeys: Set<String> = emptySet()
    ): Result<Int> = withContext(Dispatchers.IO) {
        val uid = currentAuthenticatedUid()
            ?: return@withContext Result.failure(
                handleFirestoreError(
                    error = IllegalStateException("UNAUTHENTICATED: Account sign-in required for cloud sync."),
                    operationType = OperationType.GET,
                    path = "auth/session",
                    collectionName = "auth"
                )
            )
        val fs = getFirestoreOrNull()
            ?: return@withContext Result.failure(
                handleFirestoreError(
                    error = IllegalStateException("UNAVAILABLE: Cloud sync service is currently unavailable."),
                    operationType = OperationType.GET,
                    path = "users/$uid",
                    collectionName = "firestore"
                )
            )
        val userDoc = fs.collection("users").document(uid)
        val userPath = "users/$uid"

        try {
            ensureFreshAuthToken(forceRefresh = false)

            // Apply any persisted local deletions before reading cloud so deleted items never resurrect.
            for (deleteKey in pendingDeleteKeys) {
                deleteDocumentByPathKey(deleteKey).getOrThrow()
                prefsRepo.removePendingFirestoreDelete(deleteKey)
            }

            val localSnapshot = LocalCentralStoreSnapshot(
                accounts = roomDb.accountDao().getAllAccountsOnce(),
                transactions = roomDb.transactionDao().getAllTransactionsOnce(),
                goals = roomDb.savingsGoalDao().getAllGoalsOnce(),
                loans = roomDb.loanDao().getAllLoansOnce(),
                categoryBudgets = roomDb.categoryBudgetDao().getAllCategoryBudgetsOnce(),
                prefs = currentPrefs
            )

            val cloudSnapshot = try {
                fetchCloudCentralSnapshot(userDoc, userPath)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (extractFirestoreErrorCode(e) == "UNAUTHENTICATED") {
                    ensureFreshAuthToken(forceRefresh = true)
                    fetchCloudCentralSnapshot(userDoc, userPath)
                } else {
                    throw e
                }
            }

            val merged = FirestoreReconcileMerger.merge(
                local = localSnapshot,
                cloud = cloudSnapshot,
                pendingDeleteKeys = pendingDeleteKeys
            )

            val hasRoomImports = merged.accountsToInsert.isNotEmpty() ||
                merged.transactionsToInsert.isNotEmpty() ||
                merged.goalsToInsert.isNotEmpty() ||
                merged.loansToInsert.isNotEmpty() ||
                merged.budgetsToInsert.isNotEmpty()

            if (hasRoomImports) {
                roomDb.withTransaction {
                    if (merged.accountsToInsert.isNotEmpty()) {
                        roomDb.accountDao().insertAccounts(merged.accountsToInsert)
                    }
                    if (merged.transactionsToInsert.isNotEmpty()) {
                        roomDb.transactionDao().insertTransactions(merged.transactionsToInsert)
                    }
                    if (merged.goalsToInsert.isNotEmpty()) {
                        roomDb.savingsGoalDao().insertGoals(merged.goalsToInsert)
                    }
                    if (merged.loansToInsert.isNotEmpty()) {
                        roomDb.loanDao().insertLoans(merged.loansToInsert)
                    }
                    if (merged.budgetsToInsert.isNotEmpty()) {
                        roomDb.categoryBudgetDao().insertCategoryBudgets(merged.budgetsToInsert)
                    }
                }
            }

            if (merged.shouldHydrateFullProfile) {
                FirestorePayloadMapper.hydrateCloudProfileIntoPrefs(
                    prefsRepo = prefsRepo,
                    cloudProfile = cloudSnapshot.profile,
                    cloudCategories = cloudSnapshot.categories,
                    cloudAccounts = cloudSnapshot.accounts,
                    fallbackDisplayName = currentPrefs.userName,
                    context = appContext
                )
            } else {
                // Non-destructive prefs merge: preserve local settings & newer local customizations,
                // only appending cloud-only categories, account order entries, missing currency budgets,
                // recurring bills, translations, and a cloud custom avatar if local has none.
                val cloudOnlyAvatar = if (currentPrefs.googleCustomAvatarUrl.isBlank()) {
                    FirestorePayloadMapper.resolveRestoredAvatarUrl(cloudSnapshot.profile, appContext)
                        ?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
                val needsPrefsUpdate = merged.mergedManagedCategories != currentPrefs.managedCategoryOverrides ||
                    merged.mergedDeletedCategoryIds != currentPrefs.deletedCategoryIds ||
                    merged.mergedAccountOrder != currentPrefs.accountOrder ||
                    merged.mergedMonthlyBudgetsByCurrency != currentPrefs.monthlyBudgetsByCurrency ||
                    merged.mergedRecurringBills != currentPrefs.recurringBills ||
                    merged.mergedCustomLabelTranslationsJson != currentPrefs.customLabelTranslationsJson ||
                    cloudOnlyAvatar != null
                if (needsPrefsUpdate) {
                    prefsRepo.applyCloudProfileCustomizations(
                        accountOrder = merged.mergedAccountOrder.takeIf { it.isNotEmpty() },
                        managedCategoryOverrides = merged.mergedManagedCategories,
                        deletedCategoryIds = merged.mergedDeletedCategoryIds,
                        monthlyBudgetsByCurrency = merged.mergedMonthlyBudgetsByCurrency.takeIf { it.isNotEmpty() },
                        googleCustomAvatarUrl = cloudOnlyAvatar,
                        recurringBills = merged.mergedRecurringBills.takeIf { it != currentPrefs.recurringBills },
                        customLabelTranslationsJson = merged.mergedCustomLabelTranslationsJson
                            .takeIf { it != currentPrefs.customLabelTranslationsJson }
                    )
                }
            }

            // Always push converged store back up when local had data or when cloud was empty,
            // so newer local entries (and any new fields absent in legacy cloud docs) are immediately
            // persisted to Firestore without losing local values.
            if (!merged.shouldHydrateFullProfile) {
                val refreshedPrefs = prefsRepo.userPrefs.first()
                pushCentralStoreSnapshot(roomDb, refreshedPrefs).getOrThrow()
            }

            Result.success(merged.importedCloudItemCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val wrapped = handleFirestoreError(e, OperationType.GET, userPath)
            Result.failure(wrapped)
        }
    }

    private suspend fun fetchCloudCentralSnapshot(
        userDoc: DocumentReference,
        userPath: String
    ): CloudCentralStoreSnapshot = coroutineScope {
        val accDef = async {
            fetchSubcollectionFromServer(userDoc, userPath, "accounts").mapNotNull {
                it.toObject(FirestoreAccountRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }
        val txDef = async {
            fetchSubcollectionFromServer(userDoc, userPath, "transactions").mapNotNull {
                it.toObject(FirestoreTransactionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }
        val goalDef = async {
            fetchSubcollectionFromServer(userDoc, userPath, "goals").mapNotNull {
                it.toObject(FirestoreSavingsGoalRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }
        val loanDef = async {
            fetchSubcollectionFromServer(userDoc, userPath, "loans").mapNotNull {
                it.toObject(FirestoreLoanRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }
        val budgetDef = async {
            fetchSubcollectionFromServer(userDoc, userPath, "budgets").mapNotNull {
                it.toObject(FirestoreCategoryBudgetRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }
        val catDef = async {
            fetchSubcollectionFromServer(userDoc, userPath, "categories").mapNotNull {
                it.toObject(FirestoreManagedCategoryRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }
        val profileDef = async {
            fetchProfileDocFromServer(userDoc, userPath).toObject(
                FirestoreUserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
        }
        CloudCentralStoreSnapshot(
            accounts = accDef.await(),
            transactions = txDef.await(),
            goals = goalDef.await(),
            loans = loanDef.await(),
            categoryBudgets = budgetDef.await(),
            categories = catDef.await(),
            profile = profileDef.await()
        )
    }

    private suspend fun deleteSubcollectionDoc(subcollection: String, docId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val uid = currentAuthenticatedUid()
                ?: return@withContext Result.failure(
                    handleFirestoreError(
                        error = IllegalStateException("UNAUTHENTICATED: Account sign-in required for cloud sync."),
                        operationType = OperationType.DELETE,
                        path = "auth/session",
                        collectionName = "auth"
                    )
                )
            val fs = getFirestoreOrNull()
                ?: return@withContext Result.failure(
                    handleFirestoreError(
                        error = IllegalStateException("UNAVAILABLE: Cloud sync service is currently unavailable."),
                        operationType = OperationType.DELETE,
                        path = "users/$uid/$subcollection/$docId",
                        collectionName = subcollection
                    )
                )
            val path = "users/$uid/$subcollection/$docId"
            try {
                fs.collection("users").document(uid).collection(subcollection).document(docId).delete().awaitTask()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val wrapped = handleFirestoreError(
                    error = e,
                    operationType = OperationType.DELETE,
                    path = path,
                    collectionName = subcollection
                )
                Result.failure(wrapped)
            }
        }

    private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exc ->
            if (cont.isActive) cont.resumeWithException(exc)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }

    companion object {
        /**
         * Computes a transparent breakdown of the user's real local records and pending deletes
         * waiting to be confirmed in Firebase Firestore before logout.
         */
        suspend fun computePendingSyncSummary(
            roomDb: AppDatabase,
            prefs: UserPrefs
        ): PendingSyncSummary = withContext(Dispatchers.IO) {
            val accountsCount = roomDb.accountDao().getAllAccountsOnce().size
            val transactionsCount = roomDb.transactionDao().getAllTransactionsOnce().size
            val goalsCount = roomDb.savingsGoalDao().getAllGoalsOnce().size
            val loansCount = roomDb.loanDao().getAllLoansOnce().size
            val budgetsCount = roomDb.categoryBudgetDao().getAllCategoryBudgetsOnce().size
            val customCategoriesCount = prefs.managedCategoryOverrides.size
            val recurringBillsCount = prefs.recurringBills.size
            val pendingDeletesCount = prefs.firestorePendingDeletes.size
            val hasCustomNewerNotifPrefs = !prefs.notifAppUpdateEnabled ||
                !prefs.notifRecurringBillEnabled ||
                !prefs.notifCategoryBudgetEnabled ||
                !prefs.notifSyncProblemEnabled ||
                !prefs.notifUnusualSpendEnabled ||
                !prefs.notifLowWalletBalanceEnabled ||
                prefs.notifLowWalletBalanceThreshold > 0.0 ||
                !prefs.notifSavingsGoalEnabled ||
                !prefs.notifPeriodicSummaryEnabled ||
                !prefs.notifBackupEnabled
            val hasProfileChanges = prefs.firestorePendingSync ||
                prefs.userName.isNotBlank() ||
                prefs.accountOrder.isNotEmpty() ||
                prefs.monthlyBudgetsByCurrency.isNotEmpty() ||
                prefs.deletedCategoryIds.isNotEmpty() ||
                prefs.hiddenHomeSections.isNotEmpty() ||
                prefs.googleCustomAvatarUrl.isNotBlank() ||
                prefs.customLabelTranslationsJson.isNotBlank() ||
                hasCustomNewerNotifPrefs
            PendingSyncSummary(
                accountsCount = accountsCount,
                transactionsCount = transactionsCount,
                goalsCount = goalsCount,
                loansCount = loansCount,
                budgetsCount = budgetsCount,
                customCategoriesCount = customCategoriesCount,
                recurringBillsCount = recurringBillsCount,
                pendingDeletesCount = pendingDeletesCount,
                hasProfileCustomizationChanges = hasProfileChanges
            )
        }
    }
}
