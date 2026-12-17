package com.example.notifications

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone

/**
 * Deep-link routes triggered when tapping either a system status-bar notification
 * or an in-app Notification Center card.
 */
enum class NotificationActionRoute {
    QUICK_ADD_TX,
    OPEN_PLAN_LOANS,
    OPEN_INSIGHTS_BUDGET,
    OPEN_ACCOUNTS,
    OPEN_HOME,
    OPEN_APP_UPDATE,
    OPEN_RECURRING_BILLS,
    OPEN_PLAN_BUDGETS,
    OPEN_SYNC_RETRY,
    OPEN_ACTIVITY,
    OPEN_PLAN_GOALS,
    OPEN_INSIGHTS_SUMMARY,
    OPEN_BACKUP_RESTORE;

    companion object {
        fun fromWireName(raw: String?): NotificationActionRoute? =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }
}

enum class NotificationCategory {
    APP_UPDATE,
    DAILY_REMINDER,
    VOICE_ALERT,
    DUE_LOAN,
    RECURRING_BILL,
    BUDGET_THRESHOLD,
    CATEGORY_BUDGET,
    HIGH_SPEND_CARD,
    UNUSUAL_SPEND,
    LOW_WALLET_BALANCE,
    SAVINGS_GOAL,
    PERIODIC_SUMMARY,
    BACKUP_REMINDER,
    SYNC_PROBLEM;

    companion object {
        fun fromWireName(raw: String?): NotificationCategory {
            if (raw.equals("BACKGROUND_SYNC", ignoreCase = true)) {
                return SYNC_PROBLEM
            }
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                ?: BUDGET_THRESHOLD
        }
    }
}

enum class RecurringBillCycle {
    MONTHLY,
    WEEKLY,
    YEARLY;

    companion object {
        fun fromWireName(raw: String?): RecurringBillCycle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MONTHLY
    }
}

/**
 * Lightweight user-configured recurring bill or subscription reminder item.
 * Persisted in DataStore preferences without altering the Room database schema.
 */
data class RecurringBillItem(
    val id: String,
    val name: String,
    val amount: Double = 0.0,
    val currencyCode: String = "BDT",
    val nextDueDateMillis: Long,
    val cycle: RecurringBillCycle = RecurringBillCycle.MONTHLY,
    val isActive: Boolean = true
) {
    /**
     * Advances a past recurring bill due date cleanly into the current/upcoming billing cycle
     * so 1-day-before reminders continue firing automatically every cycle.
     */
    fun effectiveDueDateMillis(
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        if (nextDueDateMillis <= 0L) return nextDueDateMillis
        val todayStart = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val dueCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nextDueDateMillis
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        var guard = 0
        while (dueCal.timeInMillis < todayStart && guard < 120) {
            when (cycle) {
                RecurringBillCycle.WEEKLY -> dueCal.add(Calendar.WEEK_OF_YEAR, 1)
                RecurringBillCycle.MONTHLY -> dueCal.add(Calendar.MONTH, 1)
                RecurringBillCycle.YEARLY -> dueCal.add(Calendar.YEAR, 1)
            }
            guard++
        }
        return dueCal.timeInMillis
    }

    companion object {
        const val MAX_STORED_BILLS = 60

        fun encodeListToJson(items: List<RecurringBillItem>): String {
            val arr = JSONArray()
            items.take(MAX_STORED_BILLS).forEach { item ->
                val obj = JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("amount", item.amount.coerceAtLeast(0.0))
                    put("currencyCode", item.currencyCode)
                    put("nextDueDateMillis", item.nextDueDateMillis)
                    put("cycle", item.cycle.name)
                    put("isActive", item.isActive)
                }
                arr.put(obj)
            }
            return arr.toString()
        }

        fun decodeListFromJson(raw: String): List<RecurringBillItem> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim().takeIf { it.isNotEmpty() } ?: continue
                        val name = obj.optString("name").trim().takeIf { it.isNotEmpty() } ?: continue
                        val amount = obj.optDouble("amount", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
                        val currencyCode = obj.optString("currencyCode").trim().ifBlank { "BDT" }
                        val dueDate = obj.optLong("nextDueDateMillis", 0L)
                        if (dueDate <= 0L) continue
                        val cycle = RecurringBillCycle.fromWireName(obj.optString("cycle"))
                        val isActive = obj.optBoolean("isActive", true)
                        add(
                            RecurringBillItem(
                                id = id,
                                name = name,
                                amount = amount,
                                currencyCode = currencyCode,
                                nextDueDateMillis = dueDate,
                                cycle = cycle,
                                isActive = isActive
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}

/**
 * Persisted in-app notification history item created whenever a scheduled reminder
 * or immediate threshold alert fires, keeping the system notification bar and the
 * in-app Notification Center synchronized.
 */
data class NotificationLogItem(
    val id: String,
    val title: String,
    val body: String,
    val category: NotificationCategory,
    val route: NotificationActionRoute,
    val timestampMillis: Long,
    val isWarning: Boolean
) {
    companion object {
        const val MAX_STORED_ITEMS = 25

        fun encodeListToJson(items: List<NotificationLogItem>): String {
            val arr = JSONArray()
            items.take(MAX_STORED_ITEMS).forEach { item ->
                val obj = JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("body", item.body)
                    put("category", item.category.name)
                    put("route", item.route.name)
                    put("timestampMillis", item.timestampMillis)
                    put("isWarning", item.isWarning)
                }
                arr.put(obj)
            }
            return arr.toString()
        }

        fun decodeListFromJson(raw: String): List<NotificationLogItem> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val title = obj.optString("title").takeIf { it.isNotBlank() } ?: continue
                        val body = obj.optString("body")
                        val category = NotificationCategory.fromWireName(obj.optString("category"))
                        val route = NotificationActionRoute.fromWireName(obj.optString("route"))
                            ?: NotificationActionRoute.OPEN_HOME
                        val ts = obj.optLong("timestampMillis", 0L)
                        val isWarning = obj.optBoolean("isWarning", false)
                        add(
                            NotificationLogItem(
                                id = id,
                                title = title,
                                body = body,
                                category = category,
                                route = route,
                                timestampMillis = ts,
                                isWarning = isWarning
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
