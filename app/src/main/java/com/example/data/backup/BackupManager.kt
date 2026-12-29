package com.example.data.backup

import android.content.Context
import androidx.room.withTransaction
import com.example.data.firebase.AvatarSyncCodec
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
import com.example.data.model.AppThemeMode
import com.example.data.model.AuthMode
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.CategorySortMode
import com.example.data.model.ExpenseCategory
import com.example.data.model.HomeLayoutStyle
import com.example.data.model.HomeSectionId
import com.example.data.model.LoanType
import com.example.data.model.StartOfWeek
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.CustomLabelLocalizationEngine
import com.example.notifications.RecurringBillItem
import com.example.notifications.VoiceAlertHonorific
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BackupManager {

    suspend fun exportJson(db: AppDatabase, prefs: UserPrefs): String {
        val accounts = db.accountDao().getAllAccountsOnce()
        val transactions = db.transactionDao().getAllTransactionsOnce()
        val goals = db.savingsGoalDao().getAllGoalsOnce()
        val loans = db.loanDao().getAllLoansOnce()
        val categoryBudgets = db.categoryBudgetDao().getAllCategoryBudgetsOnce()

        val root = JSONObject().apply {
            put("app", "Amar Hisab")
            put("version", "1.0.0")
            put("exportedAt", System.currentTimeMillis())

            put("preferences", JSONObject().apply {
                put("userName", prefs.userName)
                put("monthlyBudget", prefs.monthlyBudget)
                put("monthlyBudgetsByCurrency", JSONObject().apply {
                    prefs.monthlyBudgetsByCurrency.forEach { (code, amount) ->
                        if (amount.isFinite() && amount >= 0.0) {
                            put(code, amount)
                        }
                    }
                })
                put("language", prefs.language.code)
                put("isDarkTheme", prefs.isDarkTheme)
                put("themeMode", prefs.themeMode.name)
                put("colourTheme", prefs.colourTheme.name)
                put("customThemeColorArgb", prefs.customThemeColorArgb)
                put("enableSubcategories", prefs.enableSubcategories)
                put("autoOpenKeypad", prefs.autoOpenKeypad)
                put("defaultAccountId", prefs.defaultAccountId)
                put("startOfWeek", prefs.startOfWeek.name)
                put("hapticFeedbackEnabled", prefs.hapticFeedbackEnabled)
                put("mainCurrencyCode", prefs.mainCurrencyCode)
                put("secondaryCurrencyCode", prefs.secondaryCurrencyCode)
                put("userCountryCode", prefs.userCountryCode)
                put("managedCategoriesJson", BuiltInCategoriesCatalog.encodeOverridesToJson(prefs.managedCategoryOverrides))
                put("deletedCategoryIds", prefs.deletedCategoryIds.joinToString(","))
                put("categoryOrderExpense", prefs.categoryOrderExpense.joinToString(","))
                put("categoryOrderIncome", prefs.categoryOrderIncome.joinToString(","))
                put("categoryOrderTransfer", prefs.categoryOrderTransfer.joinToString(","))
                put("categorySortMode", prefs.categorySortMode.name)
                put("homeSectionOrder", prefs.homeSectionOrder.joinToString(",") { it.name })
                put("hiddenHomeSections", prefs.hiddenHomeSections.joinToString(",") { it.name })
                put("homeLayoutStyle", prefs.homeLayoutStyle.name)
                put("accountOrder", prefs.accountOrder.joinToString(","))
                put("notifBudgetAlerts", prefs.notifBudgetAlerts)
                put("notifCreditAlerts", prefs.notifCreditAlerts)
                put("notifLoanReminders", prefs.notifLoanReminders)
                put("notifDailyReminderEnabled", prefs.notifDailyReminderEnabled)
                put("notifDailyReminderHour", prefs.notifDailyReminderHour)
                put("notifDailyReminderMinute", prefs.notifDailyReminderMinute)
                put("voiceAlertEnabled", prefs.voiceAlertEnabled)
                put("voiceAlertHonorific", prefs.voiceAlertHonorific.code)
                put("notifLoanDayBeforeEnabled", prefs.notifLoanDayBeforeEnabled)
                put("notifLoanReminderHour", prefs.notifLoanReminderHour)
                put("notifLoanReminderMinute", prefs.notifLoanReminderMinute)
                put("notifHighSpendAlertEnabled", prefs.notifHighSpendAlertEnabled)
                put("notifDailySpendLimit", prefs.notifDailySpendLimit)
                put("notifAppUpdateEnabled", prefs.notifAppUpdateEnabled)
                put("notifRecurringBillEnabled", prefs.notifRecurringBillEnabled)
                put("notifCategoryBudgetEnabled", prefs.notifCategoryBudgetEnabled)
                put("notifSyncProblemEnabled", prefs.notifSyncProblemEnabled)
                put("notifUnusualSpendEnabled", prefs.notifUnusualSpendEnabled)
                put("notifLowWalletBalanceEnabled", prefs.notifLowWalletBalanceEnabled)
                put("notifLowWalletBalanceThreshold", prefs.notifLowWalletBalanceThreshold.coerceAtLeast(0.0))
                put("notifSavingsGoalEnabled", prefs.notifSavingsGoalEnabled)
                put("notifPeriodicSummaryEnabled", prefs.notifPeriodicSummaryEnabled)
                put("notifBackupEnabled", prefs.notifBackupEnabled)
                put("recurringBillsJson", RecurringBillItem.encodeListToJson(prefs.recurringBills))
                put("customLabelTranslationsJson", prefs.customLabelTranslationsJson)
                val activeCustomAvatar = if (prefs.authMode == AuthMode.GOOGLE) {
                    prefs.googleCustomAvatarUrl.trim()
                } else {
                    prefs.guestAvatarUrl.trim()
                }
                val portableAvatarId = if (
                    activeCustomAvatar.startsWith("preset:", ignoreCase = true) ||
                    activeCustomAvatar.startsWith("https://", ignoreCase = true)
                ) {
                    activeCustomAvatar.take(240)
                } else {
                    ""
                }
                val encodedAvatarBase64 = if (AvatarSyncCodec.isLocalAvatarPath(activeCustomAvatar)) {
                    (AvatarSyncCodec.encodeLocalAvatarToBase64(activeCustomAvatar) as? AvatarSyncCodec.EncodeResult.Encoded)
                        ?.base64Jpeg
                        .orEmpty()
                } else {
                    ""
                }
                put("customAvatarId", portableAvatarId)
                put("customAvatarImageBase64", encodedAvatarBase64)
            })

            put("accounts", JSONArray().apply {
                accounts.forEach { acc ->
                    put(JSONObject().apply {
                        put("id", acc.id)
                        put("name", acc.name)
                        put("type", acc.type.name)
                        put("balance", acc.balance)
                        put("creditLimit", acc.creditLimit)
                        put("bankOrProvider", acc.bankOrProvider)
                        put("accountSubtype", acc.accountSubtype)
                        put("cardNetwork", acc.cardNetwork)
                        put("accountNumberLast4", acc.accountNumberLast4)
                        put("colorArgb", acc.colorArgb)
                        put("createdAt", acc.createdAt)
                        put("currencyCode", acc.currencyCode)
                        put("cardPattern", acc.cardPattern)
                        put("isMultiCurrency", acc.isMultiCurrency)
                        put("secondaryCurrencyCode", acc.secondaryCurrencyCode)
                        put("secondaryBalance", acc.secondaryBalance)
                        put("secondaryCreditLimit", acc.secondaryCreditLimit)
                    })
                }
            })

            put("transactions", JSONArray().apply {
                transactions.forEach { tx ->
                    put(JSONObject().apply {
                        put("id", tx.id)
                        put("title", tx.title)
                        put("amount", tx.amount)
                        put("type", tx.type.name)
                        put("category", tx.category.name)
                        put("subcategory", tx.subcategory)
                        put("accountId", tx.accountId)
                        put("toAccountId", tx.toAccountId ?: JSONObject.NULL)
                        put("note", tx.note)
                        put("timestamp", tx.timestamp)
                        put("currencyCode", tx.currencyCode)
                    })
                }
            })

            put("savingsGoals", JSONArray().apply {
                goals.forEach { goal ->
                    put(JSONObject().apply {
                        put("id", goal.id)
                        put("name", goal.name)
                        put("targetAmount", goal.targetAmount)
                        put("savedAmount", goal.savedAmount)
                        put("dueDateMillis", goal.dueDateMillis ?: JSONObject.NULL)
                        put("colorArgb", goal.colorArgb)
                        put("createdAt", goal.createdAt)
                        put("currencyCode", goal.currencyCode)
                    })
                }
            })

            put("loans", JSONArray().apply {
                loans.forEach { loan ->
                    put(JSONObject().apply {
                        put("id", loan.id)
                        put("personName", loan.personName)
                        put("loanType", loan.loanType.name)
                        put("totalAmount", loan.totalAmount)
                        put("paidAmount", loan.paidAmount)
                        put("note", loan.note)
                        put("dueDateMillis", loan.dueDateMillis ?: JSONObject.NULL)
                        put("createdAt", loan.createdAt)
                        put("currencyCode", loan.currencyCode)
                    })
                }
            })

            put("categoryBudgets", JSONArray().apply {
                categoryBudgets.forEach { cb ->
                    put(JSONObject().apply {
                        put("categoryName", cb.categoryName)
                        put("limitAmount", cb.limitAmount)
                    })
                }
            })
        }
        return root.toString(2)
    }

    suspend fun exportCsv(
        db: AppDatabase,
        prefs: UserPrefs = UserPrefs()
    ): String {
        val accounts = db.accountDao().getAllAccountsOnce().associateBy { it.id }
        val transactions = db.transactionDao().getAllTransactionsOnce()
        val loans = db.loanDao().getAllLoansOnce()
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

        val sb = StringBuilder()
        sb.appendLine("ID,Date,Title,Type,Category,Subcategory,Account,ToAccount,Amount,Currency,Note")
        transactions.forEach { tx ->
            val dateStr = fmt.format(Date(tx.timestamp))
            val accName = accounts[tx.accountId]?.name.orEmpty()
            val toAccName = tx.toAccountId?.let { accounts[it]?.name.orEmpty() }.orEmpty()
            val resolvedCat = com.example.data.model.LoanCategoryCodec.resolveDisplayCategory(
                tx = tx,
                prefs = prefs,
                language = prefs.language,
                loans = loans
            )
            val cleanNote = if (tx.type == TransactionType.TRANSFER) {
                com.example.data.model.TransferNoteCodec.stripEncodedSegment(tx.note)
            } else {
                com.example.data.model.LoanCategoryCodec.stripAllMetadataTags(tx.note)
            }
            sb.appendLine(
                listOf(
                    tx.id.toString(),
                    csvEscape(dateStr),
                    csvEscape(tx.title),
                    tx.type.name,
                    csvEscape(resolvedCat.categoryLabel),
                    csvEscape(resolvedCat.subcategoryLabel),
                    csvEscape(accName),
                    csvEscape(toAccName),
                    tx.amount.toString(),
                    tx.currencyCode,
                    csvEscape(cleanNote)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    suspend fun restoreFromJson(
        jsonString: String,
        db: AppDatabase,
        prefsRepo: UserPreferencesRepository,
        context: Context? = null
    ): Int {
        val root = JSONObject(jsonString)

        val accountsList = mutableListOf<AccountEntity>()
        val accArr = root.optJSONArray("accounts") ?: JSONArray()
        for (i in 0 until accArr.length()) {
            val o = accArr.getJSONObject(i)
            accountsList += AccountEntity(
                id = o.optLong("id", 0L),
                name = o.getString("name"),
                type = runCatching { AccountType.valueOf(o.getString("type")) }.getOrDefault(AccountType.CASH),
                balance = o.getDouble("balance"),
                creditLimit = o.optDouble("creditLimit", 0.0),
                bankOrProvider = o.optString("bankOrProvider", ""),
                accountSubtype = o.optString("accountSubtype", ""),
                cardNetwork = o.optString("cardNetwork", ""),
                accountNumberLast4 = o.optString("accountNumberLast4", ""),
                colorArgb = o.optLong("colorArgb", 0xFF0284C7L),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                currencyCode = o.optString("currencyCode", "BDT").ifBlank { "BDT" },
                cardPattern = o.optString("cardPattern", ""),
                isMultiCurrency = o.optBoolean("isMultiCurrency", false),
                secondaryCurrencyCode = o.optString("secondaryCurrencyCode", ""),
                secondaryBalance = o.optDouble("secondaryBalance", 0.0),
                secondaryCreditLimit = o.optDouble("secondaryCreditLimit", 0.0)
            )
        }

        val txList = mutableListOf<TransactionEntity>()
        val txArr = root.optJSONArray("transactions") ?: JSONArray()
        for (i in 0 until txArr.length()) {
            val o = txArr.getJSONObject(i)
            val toAccId = if (o.isNull("toAccountId")) null else o.optLong("toAccountId")
            txList += TransactionEntity(
                id = o.optLong("id", 0L),
                title = o.getString("title"),
                amount = o.getDouble("amount"),
                type = runCatching { TransactionType.valueOf(o.getString("type")) }.getOrDefault(TransactionType.EXPENSE),
                category = runCatching { ExpenseCategory.valueOf(o.getString("category")) }.getOrDefault(ExpenseCategory.OTHER),
                subcategory = o.optString("subcategory", ""),
                accountId = o.getLong("accountId"),
                toAccountId = toAccId,
                note = o.optString("note", ""),
                timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                currencyCode = o.optString("currencyCode", "BDT").ifBlank { "BDT" }
            )
        }

        val goalsList = mutableListOf<SavingsGoalEntity>()
        val goalArr = root.optJSONArray("savingsGoals") ?: JSONArray()
        for (i in 0 until goalArr.length()) {
            val o = goalArr.getJSONObject(i)
            goalsList += SavingsGoalEntity(
                id = o.optLong("id", 0L),
                name = o.getString("name"),
                targetAmount = o.getDouble("targetAmount"),
                savedAmount = o.getDouble("savedAmount"),
                dueDateMillis = if (o.isNull("dueDateMillis")) null else o.optLong("dueDateMillis"),
                colorArgb = o.optLong("colorArgb", 0xFF10B981L),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                currencyCode = o.optString("currencyCode", "BDT").ifBlank { "BDT" }
            )
        }

        val loansList = mutableListOf<LoanEntity>()
        val loanArr = root.optJSONArray("loans") ?: JSONArray()
        for (i in 0 until loanArr.length()) {
            val o = loanArr.getJSONObject(i)
            loansList += LoanEntity(
                id = o.optLong("id", 0L),
                personName = o.getString("personName"),
                loanType = runCatching { LoanType.valueOf(o.getString("loanType")) }.getOrDefault(LoanType.I_OWE),
                totalAmount = o.getDouble("totalAmount"),
                paidAmount = o.optDouble("paidAmount", 0.0),
                note = o.optString("note", ""),
                dueDateMillis = if (o.isNull("dueDateMillis")) null else o.optLong("dueDateMillis"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                currencyCode = o.optString("currencyCode", "BDT").ifBlank { "BDT" }
            )
        }

        val cbList = mutableListOf<CategoryBudgetEntity>()
        val cbArr = root.optJSONArray("categoryBudgets") ?: JSONArray()
        for (i in 0 until cbArr.length()) {
            val o = cbArr.getJSONObject(i)
            cbList += CategoryBudgetEntity(
                categoryName = o.getString("categoryName"),
                limitAmount = o.getDouble("limitAmount")
            )
        }

        db.withTransaction {
            db.transactionDao().deleteAllTransactions()
            db.accountDao().deleteAllAccounts()
            db.savingsGoalDao().deleteAllGoals()
            db.loanDao().deleteAllLoans()
            db.categoryBudgetDao().deleteAllCategoryBudgets()

            if (accountsList.isNotEmpty()) db.accountDao().insertAccounts(accountsList)
            if (txList.isNotEmpty()) db.transactionDao().insertTransactions(txList)
            if (goalsList.isNotEmpty()) db.savingsGoalDao().insertGoals(goalsList)
            if (loansList.isNotEmpty()) db.loanDao().insertLoans(loansList)
            if (cbList.isNotEmpty()) db.categoryBudgetDao().insertCategoryBudgets(cbList)
        }

        root.optJSONObject("preferences")?.let { p ->
            prefsRepo.updateProfileAndBudget(
                userName = p.optString("userName", ""),
                monthlyBudget = p.optDouble("monthlyBudget", 0.0)
            )
            prefsRepo.setLanguage(AppLanguage.fromCode(p.optString("language")))
            prefsRepo.setDarkTheme(p.optBoolean("isDarkTheme", false))
            prefsRepo.setEnableSubcategories(p.optBoolean("enableSubcategories", true))
            prefsRepo.setHapticFeedback(p.optBoolean("hapticFeedbackEnabled", true))
            val sow = runCatching { StartOfWeek.valueOf(p.optString("startOfWeek")) }
                .getOrDefault(StartOfWeek.SATURDAY)
            prefsRepo.setStartOfWeek(sow)
            val mainCur = p.optString("mainCurrencyCode", "BDT")
            if (mainCur.isNotBlank()) prefsRepo.setMainCurrency(mainCur)
            val secCur = p.optString("secondaryCurrencyCode", "")
            prefsRepo.setSecondaryCurrency(secCur)
            p.optJSONObject("monthlyBudgetsByCurrency")?.let { budgetObj ->
                val restoredBudgets = mutableMapOf<String, Double>()
                val keys = budgetObj.keys()
                while (keys.hasNext()) {
                    val code = keys.next()
                    val amount = budgetObj.optDouble(code, Double.NaN)
                    if (amount.isFinite() && amount >= 0.0) {
                        restoredBudgets[code] = amount
                    }
                }
                if (restoredBudgets.isNotEmpty()) {
                    prefsRepo.updateProfileAndCurrencyBudgets(
                        userName = p.optString("userName", ""),
                        budgetsByCurrency = restoredBudgets
                    )
                }
            }
            val countryCode = p.optString("userCountryCode", "")
            if (countryCode.isNotBlank()) prefsRepo.setUserCountryCode(countryCode)
            if (p.has("managedCategoriesJson") || p.has("deletedCategoryIds")) {
                val restoredOverrides = BuiltInCategoriesCatalog.decodeOverridesFromJson(
                    p.optString("managedCategoriesJson", "")
                )
                val restoredDeleted = p.optString("deletedCategoryIds", "")
                    .split(",")
                    .filter { it.isNotBlank() }
                    .toSet()
                prefsRepo.restoreManagedCategories(restoredOverrides, restoredDeleted)
            }
            if (p.has("categoryOrderExpense") || p.has("categoryOrderIncome") ||
                p.has("categoryOrderTransfer") || p.has("categorySortMode")
            ) {
                val expOrder = p.optString("categoryOrderExpense", "")
                    .split(",").filter { it.isNotBlank() }.distinct()
                val incOrder = p.optString("categoryOrderIncome", "")
                    .split(",").filter { it.isNotBlank() }.distinct()
                val trfOrder = p.optString("categoryOrderTransfer", "")
                    .split(",").filter { it.isNotBlank() }.distinct()
                val sortMode = runCatching { CategorySortMode.valueOf(p.optString("categorySortMode", "DEFAULT")) }
                    .getOrDefault(
                        if (expOrder.isNotEmpty() || incOrder.isNotEmpty() || trfOrder.isNotEmpty()) {
                            CategorySortMode.CUSTOM
                        } else {
                            CategorySortMode.DEFAULT
                        }
                    )
                prefsRepo.restoreCategoryOrders(expOrder, incOrder, trfOrder, sortMode)
            }
            if (p.has("homeSectionOrder") || p.has("hiddenHomeSections") || p.has("homeLayoutStyle")) {
                val style = runCatching { HomeLayoutStyle.valueOf(p.optString("homeLayoutStyle", "")) }
                    .getOrDefault(HomeLayoutStyle.WALLET_STACK)
                val order = p.optString("homeSectionOrder", "")
                    .split(",")
                    .mapNotNull { runCatching { HomeSectionId.valueOf(it.trim()) }.getOrNull() }
                    .ifEmpty { HomeSectionId.entries }
                val hidden = p.optString("hiddenHomeSections", "")
                    .split(",")
                    .mapNotNull { runCatching { HomeSectionId.valueOf(it.trim()) }.getOrNull() }
                    .toSet()
                prefsRepo.updateHomeDashboardLayout(style, order, hidden)
            }
            if (p.has("themeMode")) {
                runCatching { AppThemeMode.valueOf(p.optString("themeMode", "")) }.getOrNull()
                    ?.let { prefsRepo.setThemeMode(it) }
            }
            if (p.has("customThemeColorArgb")) {
                val customArgb = p.optLong("customThemeColorArgb", 0xFF0284C7L)
                if (customArgb != 0L) {
                    prefsRepo.setCustomThemeColor(customArgb)
                }
            }
            if (p.has("colourTheme")) {
                runCatching { AppColourTheme.valueOf(p.optString("colourTheme", "")) }.getOrNull()
                    ?.let { prefsRepo.setColourTheme(it) }
            }
            if (p.has("autoOpenKeypad")) {
                prefsRepo.setAutoOpenKeypad(p.optBoolean("autoOpenKeypad", true))
            }
            if (p.has("defaultAccountId")) {
                prefsRepo.setDefaultAccountId(p.optLong("defaultAccountId", 0L).coerceAtLeast(0L))
            }
            if (p.has("accountOrder")) {
                val restoredOrder = p.optString("accountOrder", "")
                    .split(",")
                    .mapNotNull { it.trim().toLongOrNull() }
                    .distinct()
                prefsRepo.setAccountOrder(restoredOrder)
            }
            if (p.has("notifBudgetAlerts") || p.has("notifCreditAlerts") || p.has("notifLoanReminders")) {
                prefsRepo.setNotificationPreferences(
                    budget = p.optBoolean("notifBudgetAlerts", true),
                    credit = p.optBoolean("notifCreditAlerts", true),
                    loan = p.optBoolean("notifLoanReminders", true)
                )
            }
            if (p.has("notifDailyReminderEnabled")) {
                prefsRepo.setDailyReminderConfig(
                    enabled = p.optBoolean("notifDailyReminderEnabled", true),
                    hour = p.optInt("notifDailyReminderHour", 21),
                    minute = p.optInt("notifDailyReminderMinute", 0)
                )
            }
            if (p.has("voiceAlertEnabled")) {
                prefsRepo.setVoiceAlertEnabled(p.optBoolean("voiceAlertEnabled", false))
            }
            if (p.has("voiceAlertHonorific")) {
                prefsRepo.setVoiceAlertHonorific(
                    VoiceAlertHonorific.fromCode(p.optString("voiceAlertHonorific", "SIR"))
                )
            }
            if (p.has("notifLoanDayBeforeEnabled")) {
                prefsRepo.setLoanDayBeforeEnabled(p.optBoolean("notifLoanDayBeforeEnabled", true))
            }
            if (p.has("notifLoanReminderHour")) {
                prefsRepo.setLoanReminderTime(
                    hour = p.optInt("notifLoanReminderHour", 10),
                    minute = p.optInt("notifLoanReminderMinute", 0)
                )
            }
            if (p.has("notifHighSpendAlertEnabled")) {
                prefsRepo.setHighSpendAlertConfig(
                    enabled = p.optBoolean("notifHighSpendAlertEnabled", true),
                    dailyLimit = p.optDouble("notifDailySpendLimit", 0.0).coerceAtLeast(0.0)
                )
            }
            if (p.has("notifAppUpdateEnabled")) {
                prefsRepo.setAppUpdateNotifEnabled(p.optBoolean("notifAppUpdateEnabled", true))
            }
            if (p.has("notifRecurringBillEnabled")) {
                prefsRepo.setRecurringBillNotifEnabled(p.optBoolean("notifRecurringBillEnabled", true))
            }
            if (p.has("notifCategoryBudgetEnabled")) {
                prefsRepo.setCategoryBudgetNotifEnabled(p.optBoolean("notifCategoryBudgetEnabled", true))
            }
            if (p.has("notifSyncProblemEnabled")) {
                prefsRepo.setSyncProblemNotifEnabled(p.optBoolean("notifSyncProblemEnabled", true))
            }
            if (p.has("notifUnusualSpendEnabled")) {
                prefsRepo.setUnusualSpendNotifEnabled(p.optBoolean("notifUnusualSpendEnabled", true))
            }
            if (p.has("notifLowWalletBalanceEnabled")) {
                prefsRepo.setLowWalletBalanceNotifEnabled(p.optBoolean("notifLowWalletBalanceEnabled", true))
            }
            if (p.has("notifLowWalletBalanceThreshold")) {
                val threshold = p.optDouble("notifLowWalletBalanceThreshold", 0.0)
                if (threshold.isFinite() && threshold >= 0.0) {
                    prefsRepo.setLowWalletBalanceThreshold(threshold)
                }
            }
            if (p.has("notifSavingsGoalEnabled")) {
                prefsRepo.setSavingsGoalNotifEnabled(p.optBoolean("notifSavingsGoalEnabled", true))
            }
            if (p.has("notifPeriodicSummaryEnabled")) {
                prefsRepo.setPeriodicSummaryNotifEnabled(p.optBoolean("notifPeriodicSummaryEnabled", true))
            }
            if (p.has("notifBackupEnabled")) {
                prefsRepo.setBackupNotifEnabled(p.optBoolean("notifBackupEnabled", true))
            }
            if (p.has("recurringBillsJson")) {
                val bills = RecurringBillItem.decodeListFromJson(p.optString("recurringBillsJson", ""))
                prefsRepo.saveRecurringBills(bills)
            }
            if (p.has("customLabelTranslationsJson")) {
                val translationsJson = p.optString("customLabelTranslationsJson", "").trim()
                prefsRepo.setCustomLabelTranslationsJson(translationsJson)
                CustomLabelLocalizationEngine.hydratePersistentTranslations(translationsJson)
            }
            if (p.has("customAvatarId") || p.has("customAvatarImageBase64")) {
                val currentMode = prefsRepo.userPrefs.first().authMode
                val portableId = p.optString("customAvatarId", "").trim()
                val avatarBase64 = p.optString("customAvatarImageBase64", "").trim()
                val restoredAvatar = when {
                    portableId.startsWith("preset:", ignoreCase = true) ||
                        portableId.startsWith("https://", ignoreCase = true) -> portableId
                    avatarBase64.isNotBlank() && context != null -> {
                        val prefix = if (currentMode == AuthMode.GOOGLE) "google_avatar_" else "guest_avatar_"
                        AvatarSyncCodec.restoreBase64AvatarToLocalFile(
                            context = context,
                            base64Jpeg = avatarBase64,
                            filePrefix = prefix
                        )
                    }
                    else -> null
                }
                if (restoredAvatar != null) {
                    prefsRepo.setCustomAvatarForMode(restoredAvatar, currentMode)
                }
            }
        }

        com.example.data.model.CategorySystemMigrator.migrateDatabaseAndPrefs(
            db = db,
            prefsRepo = prefsRepo,
            force = true
        )

        return txList.size
    }

    fun generateSampleTemplateCsv(): String {
        val sb = StringBuilder()
        sb.appendLine("Date,Title,Type,Category,Subcategory,Account,Amount_BDT,Note")
        sb.appendLine("\"2026-11-01 10:00\",\"Monthly Salary Credit\",INCOME,SALARY_INCOME,\"Monthly Salary\",\"City Bank Salary\",65000.0,\"Payroll deposit\"")
        sb.appendLine("\"2026-11-02 18:30\",\"Shwapno Super Shop\",EXPENSE,GROCERIES,\"Super Shop\",\"bKash Personal\",3420.0,\"Weekly groceries\"")
        sb.appendLine("\"2026-11-05 09:15\",\"DESCO Prepaid Meter\",EXPENSE,RENT_UTILITIES,\"Electricity\",\"Nagad Wallet\",1850.0,\"Electricity top-up\"")
        sb.appendLine("\"2026-11-08 13:20\",\"Star Kabab Lunch\",EXPENSE,FOOD_DINING,\"Restaurant\",\"Cash Wallet\",780.0,\"Lunch with colleagues\"")
        return sb.toString()
    }

    suspend fun clearAllFinancialData(db: AppDatabase) {
        db.withTransaction {
            db.transactionDao().deleteAllTransactions()
            db.accountDao().deleteAllAccounts()
            db.savingsGoalDao().deleteAllGoals()
            db.loanDao().deleteAllLoans()
            db.categoryBudgetDao().deleteAllCategoryBudgets()
        }
    }

    private fun csvEscape(raw: String): String {
        val cleaned = raw.replace("\"", "\"\"")
        return "\"$cleaned\""
    }
}
