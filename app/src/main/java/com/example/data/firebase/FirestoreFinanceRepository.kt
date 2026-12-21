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
            "notifDailySpendLimit" to safeNonNegativeDouble(prefs.notifDailySpendLimit)
        )
    }

    fun profileCreateMap(uid: String, prefs: UserPrefs): Map<String, Any> = buildMap {
        put("userId", uid)
        putAll(profileSharedFields(prefs))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun profileUpdateMap(prefs: UserPrefs): Map<String, Any> = buildMap {
        putAll(profileSharedFields(prefs))
        put("updatedAt", FieldValue.serverTimestamp())
    }

    private fun managedCategorySharedFields(
        item: ManagedCategoryItem,
        resolvedSortOrder: Int
    ): Map<String, Any> {
        val subs = item.subcategories
            .take(50)
            .map { sub ->
                mapOf<String, Any>(
                    "key" to sub.key.trim().take(80),
                    "en" to sub.en.trim().take(120),
                    "bn" to sub.bn.trim().take(120)
                )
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
        resolvedSortOrder: Int = item.sortOrder.takeIf { it in 0 until Int.MAX_VALUE } ?: 0
    ): Map<String, Any> = buildMap {
        putAll(managedCategorySharedFields(item, resolvedSortOrder))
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

    fun transactionUpdateMap(entity: TransactionEntity): Map<String, Any> = mapOf<String, Any?>(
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
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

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

    fun goalUpdateMap(entity: SavingsGoalEntity): Map<String, Any> = mapOf<String, Any?>(
        "localId" to entity.id.coerceAtLeast(1L),
        "name" to entity.name.trim().ifBlank { "Goal" }.take(120),
        "targetAmount" to safePositiveDouble(entity.targetAmount),
        "savedAmount" to safeNonNegativeDouble(entity.savedAmount),
        "dueDateMillis" to entity.dueDateMillis?.takeIf { it >= 0L },
        "colorArgb" to entity.colorArgb,
        "currencyCode" to safeCurrencyCode(entity.currencyCode),
        "localCreatedAtMillis" to entity.createdAt.coerceAtLeast(0L),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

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

    fun loanUpdateMap(entity: LoanEntity): Map<String, Any> = mapOf<String, Any?>(
        "localId" to entity.id.coerceAtLeast(1L),
        "personName" to entity.personName.trim().ifBlank { "Contact" }.take(120),
        "loanType" to entity.loanType.name,
        "totalAmount" to safePositiveDouble(entity.totalAmount),
        "paidAmount" to safeNonNegativeDouble(entity.paidAmount),
        "note" to entity.note.trim().take(500),
        "dueDateMillis" to entity.dueDateMillis?.takeIf { it >= 0L },
        "currencyCode" to safeCurrencyCode(entity.currencyCode),
        "localCreatedAtMillis" to entity.createdAt.coerceAtLeast(0L),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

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
            if (key.isBlank() && en.isBlank() && bn.isBlank()) null
            else SubcategoryOption(
                key = key.ifBlank { en.ifBlank { bn } },
                en = en.ifBlank { bn.ifBlank { key } },
                bn = bn.ifBlank { en.ifBlank { key } }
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
            profile.hideBalances == true ||
            profile.startOfWeek != null ||
            profile.voiceAlertEnabled == true ||
            (profile.notifDailySpendLimit ?: 0.0) > 0.0
    }

    suspend fun hydrateCloudProfileIntoPrefs(
        prefsRepo: UserPreferencesRepository,
        cloudProfile: FirestoreUserProfile?,
        cloudCategories: List<FirestoreManagedCategoryRecord>,
        cloudAccounts: List<FirestoreAccountRecord>,
        fallbackDisplayName: String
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

        prefsRepo.applyCloudProfileCustomizations(
            displayName = cloudProfile?.displayName?.ifBlank { fallbackDisplayName },
            userCountryCode = cloudProfile?.userCountryCode?.takeIf { it.isNotBlank() },
            mainCurrencyCode = cloudProfile?.mainCurrencyCode?.takeIf { it.isNotBlank() },
            secondaryCurrencyCode = cloudProfile?.secondaryCurrencyCode,
            monthlyBudget = cloudProfile?.monthlyBudget,
            monthlyBudgetsByCurrency = currencyBudgets.takeIf { it.isNotEmpty() },
            accountOrder = resolvedAccountOrder,
            categoryOrderExpense = cloudProfile?.categoryOrderExpense,
            categoryOrderIncome = cloudProfile?.categoryOrderIncome,
            categoryOrderTransfer = cloudProfile?.categoryOrderTransfer,
            categorySortMode = parsedSortMode,
            managedCategoryOverrides = if (cloudCategories.isNotEmpty()) restoredCategories else null,
            deletedCategoryIds = cloudProfile?.deletedCategoryIds?.toSet(),
            homeSectionOrder = parsedHomeOrder,
            hiddenHomeSections = parsedHiddenHome,
            homeLayoutStyle = parsedHomeStyle,
            language = parsedLanguage,
            themeMode = parsedThemeMode,
            colourTheme = parsedColourTheme,
            customThemeColorArgb = cloudProfile?.customThemeColorArgb,
            googleCustomAvatarUrl = cloudProfile?.customAvatarId,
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
            notifDailySpendLimit = cloudProfile?.notifDailySpendLimit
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
        data class Set(val ref: DocumentReference, val data: Map<String, Any>) : BatchWriteOp
        data class Update(val ref: DocumentReference, val data: Map<String, Any>) : BatchWriteOp
        data class Delete(val ref: DocumentReference) : BatchWriteOp
    }

    private fun canSafelyUpdateExistingDoc(existing: DocumentSnapshot?, uid: String): Boolean {
        if (existing == null || !existing.exists()) return false
        return existing.getString("userId") == uid && existing.getTimestamp("createdAt") != null
    }

    private suspend fun commitBatchOperations(
        fs: FirebaseFirestore,
        operations: List<BatchWriteOp>,
        fallbackPath: String
    ) {
        if (operations.isEmpty()) return
        // Firestore WriteBatch supports up to 500 writes per batch; use 400 for headroom.
        for (chunk in operations.chunked(400)) {
            val batch = fs.batch()
            for (op in chunk) {
                when (op) {
                    is BatchWriteOp.Set -> batch.set(op.ref, op.data)
                    is BatchWriteOp.Update -> batch.update(op.ref, op.data)
                    is BatchWriteOp.Delete -> batch.delete(op.ref)
                }
            }
            try {
                batch.commit().awaitTask()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw handleFirestoreError(e, OperationType.WRITE, fallbackPath)
            }
        }
    }

    /**
     * Pushes the complete current central Room data store and all account-scoped customizations
     * (cards/accounts + ordering, transactions, goals + currency, loans, category budgets,
     * custom categories/sub-categories + ordering, multi-currency monthly budgets, and profile prefs)
     * to Firestore under `/users/{uid}/...` using parallel server metadata reads and batched commits
     * so sync completes reliably in ~1-2 network round trips instead of timing out on N*2 sequential calls.
     */
    suspend fun pushCentralStoreSnapshot(
        roomDb: AppDatabase,
        prefs: UserPrefs
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentAuthenticatedUid()
            ?: return@withContext Result.failure(IllegalStateException("Account sign-in required for cloud sync"))
        val fs = getFirestoreOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Cloud sync service is currently unavailable"))
        val userDoc = fs.collection("users").document(uid)
        val userPath = "users/$uid"

        try {
            // Read all local records from Room and existing server document metadata in parallel.
            val accounts = roomDb.accountDao().getAllAccountsOnce()
            val transactions = roomDb.transactionDao().getAllTransactionsOnce()
            val goals = roomDb.savingsGoalDao().getAllGoalsOnce()
            val loans = roomDb.loanDao().getAllLoansOnce()
            val budgets = roomDb.categoryBudgetDao().getAllCategoryBudgetsOnce()

            val (
                existingProfileDoc,
                existingCategoriesById,
                existingAccountsById,
                existingTransactionsById,
                existingGoalsById,
                existingLoansById,
                existingBudgetsById
            ) = coroutineScope {
                val profileDef = async { userDoc.get(Source.SERVER).awaitTask() }
                val catsDef = async { userDoc.collection("categories").get(Source.SERVER).awaitTask().documents.associateBy { it.id } }
                val accsDef = async { userDoc.collection("accounts").get(Source.SERVER).awaitTask().documents.associateBy { it.id } }
                val txsDef = async { userDoc.collection("transactions").get(Source.SERVER).awaitTask().documents.associateBy { it.id } }
                val goalsDef = async { userDoc.collection("goals").get(Source.SERVER).awaitTask().documents.associateBy { it.id } }
                val loansDef = async { userDoc.collection("loans").get(Source.SERVER).awaitTask().documents.associateBy { it.id } }
                val budgetsDef = async { userDoc.collection("budgets").get(Source.SERVER).awaitTask().documents.associateBy { it.id } }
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

            val writeOps = mutableListOf<BatchWriteOp>()

            // 1. User profile, multi-currency monthly budgets, ordering & customization preferences
            writeOps += if (canSafelyUpdateExistingDoc(existingProfileDoc, uid)) {
                BatchWriteOp.Update(userDoc, FirestorePayloadMapper.profileUpdateMap(prefs))
            } else {
                BatchWriteOp.Set(userDoc, FirestorePayloadMapper.profileCreateMap(uid, prefs))
            }

            // 2. Custom & overridden categories/sub-categories with explicit sortOrder + stale pruning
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
                writeOps += if (canSafelyUpdateExistingDoc(existingCategoriesById[docId], uid)) {
                    BatchWriteOp.Update(docRef, FirestorePayloadMapper.managedCategoryUpdateMap(cat, resolvedOrder))
                } else {
                    BatchWriteOp.Set(docRef, FirestorePayloadMapper.managedCategoryCreateMap(uid, cat, resolvedOrder))
                }
            }
            existingCategoriesById.forEach { (docId, docSnap) ->
                if (docId !in activeCategoryDocIds) {
                    writeOps += BatchWriteOp.Delete(docSnap.reference)
                }
            }

            // 3. Accounts / Cards (including explicit sortOrder)
            val orderIndexMap = prefs.accountOrder.withIndex().associate { (i, id) -> id to i }
            accounts.forEachIndexed { fallbackIdx, acc ->
                val resolvedAccOrder = orderIndexMap[acc.id] ?: (prefs.accountOrder.size + fallbackIdx)
                val docId = FirestorePayloadMapper.accountDocId(acc.id)
                val docRef = userDoc.collection("accounts").document(docId)
                writeOps += if (canSafelyUpdateExistingDoc(existingAccountsById[docId], uid)) {
                    BatchWriteOp.Update(docRef, FirestorePayloadMapper.accountUpdateMap(acc, resolvedAccOrder))
                } else {
                    BatchWriteOp.Set(docRef, FirestorePayloadMapper.accountCreateMap(uid, acc, resolvedAccOrder))
                }
            }

            // 4. Transactions (including Voice Entry, Receipt Scan, manual entries & transfers)
            transactions.forEach { tx ->
                val docId = FirestorePayloadMapper.transactionDocId(tx.id)
                val docRef = userDoc.collection("transactions").document(docId)
                writeOps += if (canSafelyUpdateExistingDoc(existingTransactionsById[docId], uid)) {
                    BatchWriteOp.Update(docRef, FirestorePayloadMapper.transactionUpdateMap(tx))
                } else {
                    BatchWriteOp.Set(docRef, FirestorePayloadMapper.transactionCreateMap(uid, tx))
                }
            }

            // 5. Savings Goals (including currencyCode)
            goals.forEach { goal ->
                val docId = FirestorePayloadMapper.goalDocId(goal.id)
                val docRef = userDoc.collection("goals").document(docId)
                writeOps += if (canSafelyUpdateExistingDoc(existingGoalsById[docId], uid)) {
                    BatchWriteOp.Update(docRef, FirestorePayloadMapper.goalUpdateMap(goal))
                } else {
                    BatchWriteOp.Set(docRef, FirestorePayloadMapper.goalCreateMap(uid, goal))
                }
            }

            // 6. Loans / Debts & Dues
            loans.forEach { loan ->
                val docId = FirestorePayloadMapper.loanDocId(loan.id)
                val docRef = userDoc.collection("loans").document(docId)
                writeOps += if (canSafelyUpdateExistingDoc(existingLoansById[docId], uid)) {
                    BatchWriteOp.Update(docRef, FirestorePayloadMapper.loanUpdateMap(loan))
                } else {
                    BatchWriteOp.Set(docRef, FirestorePayloadMapper.loanCreateMap(uid, loan))
                }
            }

            // 7. Category Budgets (multi-currency & custom categories) + stale pruning
            val activeBudgetDocIds = mutableSetOf<String>()
            budgets.forEach { budget ->
                val docId = FirestorePayloadMapper.budgetDocId(budget.categoryName)
                activeBudgetDocIds.add(docId)
                val docRef = userDoc.collection("budgets").document(docId)
                writeOps += if (canSafelyUpdateExistingDoc(existingBudgetsById[docId], uid)) {
                    BatchWriteOp.Update(docRef, FirestorePayloadMapper.budgetUpdateMap(budget))
                } else {
                    BatchWriteOp.Set(docRef, FirestorePayloadMapper.budgetCreateMap(uid, budget))
                }
            }
            existingBudgetsById.forEach { (docId, docSnap) ->
                if (docId !in activeBudgetDocIds) {
                    writeOps += BatchWriteOp.Delete(docSnap.reference)
                }
            }

            // Commit all operations to Firestore server in batched chunks (awaitTask completes ONLY after server ack).
            commitBatchOperations(fs, writeOps, userPath)

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val wrapped = handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(wrapped)
        }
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
            ?: return@withContext Result.failure(IllegalStateException("Account sign-in required for cloud sync"))
        val fs = getFirestoreOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Cloud sync service is currently unavailable"))
        val userDoc = fs.collection("users").document(uid)
        val subcollections = listOf("accounts", "transactions", "goals", "loans", "budgets", "categories")
        try {
            val deleteOps = coroutineScope {
                subcollections.map { sub ->
                    async {
                        userDoc.collection(sub).get(Source.SERVER).awaitTask().documents.map { doc ->
                            BatchWriteOp.Delete(doc.reference)
                        }
                    }
                }.flatMap { it.await() }
            }
            commitBatchOperations(fs, deleteOps, "users/$uid")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val wrapped = handleFirestoreError(e, OperationType.DELETE, "users/$uid")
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
            ?: return@withContext Result.failure(IllegalStateException("Account sign-in required for cloud sync"))
        val fs = getFirestoreOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Cloud sync service is currently unavailable"))
        val userDoc = fs.collection("users").document(uid)
        val userPath = "users/$uid"

        try {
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

            val cloudSnapshot = coroutineScope {
                val accDef = async {
                    userDoc.collection("accounts").get(Source.SERVER).awaitTask().documents.mapNotNull {
                        it.toObject(FirestoreAccountRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }
                val txDef = async {
                    userDoc.collection("transactions").get(Source.SERVER).awaitTask().documents.mapNotNull {
                        it.toObject(FirestoreTransactionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }
                val goalDef = async {
                    userDoc.collection("goals").get(Source.SERVER).awaitTask().documents.mapNotNull {
                        it.toObject(FirestoreSavingsGoalRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }
                val loanDef = async {
                    userDoc.collection("loans").get(Source.SERVER).awaitTask().documents.mapNotNull {
                        it.toObject(FirestoreLoanRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }
                val budgetDef = async {
                    userDoc.collection("budgets").get(Source.SERVER).awaitTask().documents.mapNotNull {
                        it.toObject(FirestoreCategoryBudgetRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }
                val catDef = async {
                    userDoc.collection("categories").get(Source.SERVER).awaitTask().documents.mapNotNull {
                        it.toObject(FirestoreManagedCategoryRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }
                val profileDef = async {
                    userDoc.get(Source.SERVER).awaitTask().toObject(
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
                    fallbackDisplayName = currentPrefs.userName
                )
            } else {
                // Non-destructive prefs merge: preserve local settings & newer local customizations,
                // only appending cloud-only categories, account order entries, and missing currency budgets.
                val needsPrefsUpdate = merged.mergedManagedCategories != currentPrefs.managedCategoryOverrides ||
                    merged.mergedDeletedCategoryIds != currentPrefs.deletedCategoryIds ||
                    merged.mergedAccountOrder != currentPrefs.accountOrder ||
                    merged.mergedMonthlyBudgetsByCurrency != currentPrefs.monthlyBudgetsByCurrency
                if (needsPrefsUpdate) {
                    prefsRepo.applyCloudProfileCustomizations(
                        accountOrder = merged.mergedAccountOrder.takeIf { it.isNotEmpty() },
                        managedCategoryOverrides = merged.mergedManagedCategories,
                        deletedCategoryIds = merged.mergedDeletedCategoryIds,
                        monthlyBudgetsByCurrency = merged.mergedMonthlyBudgetsByCurrency.takeIf { it.isNotEmpty() }
                    )
                }
            }

            // Always push converged store back up when local had data or when cloud was empty,
            // so newer local entries are immediately persisted to Firestore as well.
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

    private suspend fun deleteSubcollectionDoc(subcollection: String, docId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val uid = currentAuthenticatedUid()
                ?: return@withContext Result.failure(IllegalStateException("Account sign-in required for cloud sync"))
            val fs = getFirestoreOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Cloud sync service is currently unavailable"))
            val path = "users/$uid/$subcollection/$docId"
            try {
                fs.collection("users").document(uid).collection(subcollection).document(docId).delete().awaitTask()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val wrapped = handleFirestoreError(e, OperationType.DELETE, path)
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
            val pendingDeletesCount = prefs.firestorePendingDeletes.size
            val hasProfileChanges = prefs.firestorePendingSync ||
                prefs.userName.isNotBlank() ||
                prefs.accountOrder.isNotEmpty() ||
                prefs.monthlyBudgetsByCurrency.isNotEmpty() ||
                prefs.deletedCategoryIds.isNotEmpty() ||
                prefs.hiddenHomeSections.isNotEmpty() ||
                prefs.googleCustomAvatarUrl.isNotBlank()
            PendingSyncSummary(
                accountsCount = accountsCount,
                transactionsCount = transactionsCount,
                goalsCount = goalsCount,
                loansCount = loansCount,
                budgetsCount = budgetsCount,
                customCategoriesCount = customCategoriesCount,
                pendingDeletesCount = pendingDeletesCount,
                hasProfileCustomizationChanges = hasProfileChanges
            )
        }
    }
}
