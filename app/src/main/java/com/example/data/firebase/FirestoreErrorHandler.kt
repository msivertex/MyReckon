package com.example.data.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
    CREATE, UPDATE, DELETE, LIST, GET, WRITE
}

data class FirestoreSyncFailureItem(
    val collection: String,
    val docId: String,
    val itemLabel: String = "",
    val errorCode: String,
    val reason: String
) {
    fun formatLine(): String {
        val target = buildString {
            append(collection)
            if (docId.isNotBlank()) {
                append("/")
                append(docId)
            }
            if (itemLabel.isNotBlank()) {
                append(" (")
                append(itemLabel.take(40))
                append(")")
            }
        }
        val cleanReason = reason.trim().removePrefix("$errorCode:").trim()
        return if (cleanReason.isNotBlank()) {
            "$errorCode on $target: $cleanReason"
        } else {
            "$errorCode on $target"
        }
    }
}

class FirestoreSyncException(
    val errorCode: String,
    val operationType: OperationType,
    val path: String?,
    val collectionName: String? = null,
    val itemLabel: String? = null,
    val rawReason: String = "",
    val failedItems: List<FirestoreSyncFailureItem> = emptyList(),
    jsonMessage: String,
    cause: Throwable? = null
) : RuntimeException(jsonMessage, cause)

fun extractFirestoreErrorCode(error: Throwable?): String {
    if (error == null) return ""
    var current: Throwable? = error
    val visited = HashSet<Throwable>()
    while (current != null && visited.add(current)) {
        when (current) {
            is FirestoreSyncException -> if (current.errorCode.isNotBlank()) return current.errorCode
            is LogoutSyncBlockedException -> when {
                current.errorCode.isNotBlank() -> return current.errorCode
                current.isOffline -> return "OFFLINE"
                current.isAuthSessionMissing -> return "UNAUTHENTICATED"
            }
            is FirebaseFirestoreException -> return current.code.name
            is FirebaseAuthException -> return current.errorCode.ifBlank { "AUTH_ERROR" }
            is FirebaseNetworkException -> return "NETWORK_ERROR"
        }
        val msg = current.message?.trim().orEmpty()
        if (msg.startsWith("{") && msg.endsWith("}")) {
            val fromJson = runCatching {
                val json = JSONObject(msg)
                json.optString("code", "").trim().ifBlank {
                    parseCodePrefixFromText(json.optString("error", ""))
                }
            }.getOrNull().orEmpty()
            if (fromJson.isNotBlank()) return fromJson
        }
        val prefixCode = parseCodePrefixFromText(msg)
        if (prefixCode.isNotBlank()) return prefixCode
        current = current.cause
    }
    return ""
}

private fun parseCodePrefixFromText(text: String): String {
    val clean = text.trim()
    if (clean.isEmpty()) return ""
    val knownCodes = listOf(
        "PERMISSION_DENIED",
        "UNAUTHENTICATED",
        "UNAVAILABLE",
        "DEADLINE_EXCEEDED",
        "FAILED_PRECONDITION",
        "INVALID_ARGUMENT",
        "NOT_FOUND",
        "ALREADY_EXISTS",
        "RESOURCE_EXHAUSTED",
        "ABORTED",
        "INTERNAL",
        "DATA_LOSS",
        "CANCELLED",
        "UNIMPLEMENTED",
        "OUT_OF_RANGE",
        "NETWORK_ERROR",
        "AUTH_SESSION_MISSING",
        "OFFLINE"
    )
    for (code in knownCodes) {
        if (clean.contains(code, ignoreCase = false)) return code
    }
    return ""
}

fun isTransientSyncError(error: Throwable?): Boolean {
    if (error == null) return false
    val code = extractFirestoreErrorCode(error)
    if (code in setOf(
            "UNAVAILABLE",
            "DEADLINE_EXCEEDED",
            "ABORTED",
            "INTERNAL",
            "RESOURCE_EXHAUSTED",
            "NETWORK_ERROR",
            "UNKNOWN"
        )
    ) {
        return true
    }
    if (code in setOf(
            "PERMISSION_DENIED",
            "UNAUTHENTICATED",
            "INVALID_ARGUMENT",
            "FAILED_PRECONDITION",
            "OFFLINE",
            "AUTH_SESSION_MISSING"
        )
    ) {
        return false
    }
    val lower = extractReadableSyncError(error).lowercase()
    return lower.contains("timeout") ||
        lower.contains("timed out") ||
        lower.contains("unavailable") ||
        lower.contains("unable to resolve") ||
        lower.contains("connection reset") ||
        lower.contains("transient") ||
        lower.contains("temporarily")
}

fun extractFailedItemsSummary(error: Throwable?): List<String> {
    var current: Throwable? = error
    val visited = HashSet<Throwable>()
    while (current != null && visited.add(current)) {
        if (current is LogoutSyncBlockedException && current.failedItems.isNotEmpty()) {
            return current.failedItems
        }
        if (current is FirestoreSyncException && current.failedItems.isNotEmpty()) {
            return current.failedItems.map { it.formatLine() }
        }
        current = current.cause
    }
    return emptyList()
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?,
    collectionName: String? = null,
    itemLabel: String? = null,
    failedItems: List<FirestoreSyncFailureItem> = emptyList()
): FirestoreSyncException {
    // Prevent double-wrapping an already-structured FirestoreSyncException so exact collection/item/code survive intact.
    if (error is FirestoreSyncException && failedItems.isEmpty()) {
        return error
    }

    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    val errorCode = extractFirestoreErrorCode(error).ifBlank { "UNKNOWN" }
    val rawReason = when (error) {
        is FirestoreSyncException -> error.rawReason.ifBlank { error.message.orEmpty() }
        else -> error.message?.trim().takeIf { !it.isNullOrBlank() }
            ?: error.cause?.message?.trim().takeIf { !it.isNullOrBlank() }
            ?: error.javaClass.simpleName
    }

    val jsonString = runCatching {
        val providerInfo = JSONArray().apply {
            currentUser?.providerData?.forEach { info ->
                put(
                    JSONObject().apply {
                        put("providerId", info.providerId)
                        put("displayName", info.displayName ?: JSONObject.NULL)
                        put("email", info.email ?: JSONObject.NULL)
                        put("photoUrl", info.photoUrl?.toString() ?: JSONObject.NULL)
                    }
                )
            }
        }
        val failedItemsArray = JSONArray().apply {
            failedItems.forEach { item ->
                put(
                    JSONObject().apply {
                        put("collection", item.collection)
                        put("docId", item.docId)
                        put("itemLabel", item.itemLabel)
                        put("errorCode", item.errorCode)
                        put("reason", item.reason)
                    }
                )
            }
        }
        val errInfo = JSONObject().apply {
            put("code", errorCode)
            put("error", rawReason)
            put("operationType", operationType.name.lowercase())
            put("path", path ?: JSONObject.NULL)
            if (!collectionName.isNullOrBlank()) {
                put("collection", collectionName)
            }
            if (!itemLabel.isNullOrBlank()) {
                put("itemLabel", itemLabel)
            }
            if (failedItems.isNotEmpty()) {
                put("failedItems", failedItemsArray)
            }
            put(
                "authInfo",
                JSONObject().apply {
                    put("userId", currentUser?.uid ?: JSONObject.NULL)
                    put("email", currentUser?.email ?: JSONObject.NULL)
                    put("emailVerified", currentUser?.isEmailVerified ?: false)
                    put("isAnonymous", currentUser?.isAnonymous ?: false)
                    put("tenantId", currentUser?.tenantId ?: JSONObject.NULL)
                    put("providerInfo", providerInfo)
                }
            )
        }
        errInfo.toString()
    }.getOrElse {
        "$errorCode (${operationType.name.lowercase()} ${path ?: collectionName.orEmpty()}): $rawReason"
    }
    runCatching { Log.e("FirestoreError", jsonString) }
    return FirestoreSyncException(
        errorCode = errorCode,
        operationType = operationType,
        path = path,
        collectionName = collectionName,
        itemLabel = itemLabel,
        rawReason = rawReason,
        failedItems = failedItems,
        jsonMessage = jsonString,
        cause = error
    )
}

/**
 * Unwraps a structured [handleFirestoreError] JSON message (or a raw exception chain)
 * into a concise, accurate, human-readable error description containing the exact error code,
 * failing collection/item (when known), and reason for sync notifications and dialogs.
 */
fun extractReadableSyncError(error: Throwable?): String {
    if (error == null) return ""

    if (error is LogoutSyncBlockedException) {
        val causeSummary = error.cause?.let { extractReadableSyncError(it) }.orEmpty()
        val ownMsg = error.message?.trim().orEmpty()
        val base = when {
            ownMsg.isNotBlank() && !ownMsg.startsWith("{") -> ownMsg
            causeSummary.isNotBlank() -> causeSummary
            else -> "Cloud sync could not be confirmed."
        }
        return base.take(320)
    }

    if (error is FirestoreSyncException) {
        if (error.failedItems.isNotEmpty()) {
            val first = error.failedItems.first().formatLine()
            val extra = error.failedItems.size - 1
            return if (extra > 0) {
                "$first (+$extra more failed)".take(320)
            } else {
                first.take(320)
            }
        }
        return formatStructuredDiagnostic(
            code = error.errorCode,
            rawReason = unwrapNestedJsonError(error.rawReason),
            op = error.operationType.name.lowercase(),
            path = error.path,
            collection = error.collectionName,
            itemLabel = error.itemLabel
        ).take(320)
    }

    val rawMessage = error.message?.trim().orEmpty()
    if (rawMessage.startsWith("{") && rawMessage.endsWith("}")) {
        val parsed = runCatching {
            val json = JSONObject(rawMessage)
            val failedArr = json.optJSONArray("failedItems")
            if (failedArr != null && failedArr.length() > 0) {
                val firstObj = failedArr.getJSONObject(0)
                val firstItem = FirestoreSyncFailureItem(
                    collection = firstObj.optString("collection", ""),
                    docId = firstObj.optString("docId", ""),
                    itemLabel = firstObj.optString("itemLabel", ""),
                    errorCode = firstObj.optString("errorCode", "UNKNOWN"),
                    reason = firstObj.optString("reason", "")
                )
                val extra = failedArr.length() - 1
                if (extra > 0) "${firstItem.formatLine()} (+$extra more failed)" else firstItem.formatLine()
            } else {
                val code = json.optString("code", "").trim()
                val innerError = unwrapNestedJsonError(json.optString("error", "").trim())
                val op = json.optString("operationType", "").trim()
                val path = json.optString("path", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                val col = json.optString("collection", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                val label = json.optString("itemLabel", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                formatStructuredDiagnostic(
                    code = code.ifBlank { extractFirestoreErrorCode(error) },
                    rawReason = innerError,
                    op = op,
                    path = path,
                    collection = col,
                    itemLabel = label
                )
            }
        }.getOrNull()
        if (!parsed.isNullOrBlank()) return parsed.take(320)
    }

    val code = extractFirestoreErrorCode(error)
    val cleanMsg = rawMessage.ifBlank { error.cause?.message?.trim().orEmpty() }
    if (cleanMsg.isNotBlank()) {
        val formatted = if (code.isNotBlank() && !cleanMsg.contains(code, ignoreCase = false)) {
            "$code: $cleanMsg"
        } else {
            cleanMsg
        }
        return formatted.take(320)
    }
    return code.ifBlank { error.javaClass.simpleName }
}

private fun unwrapNestedJsonError(raw: String): String {
    var current = raw.trim()
    repeat(3) {
        if (current.startsWith("{") && current.endsWith("}")) {
            val inner = runCatching { JSONObject(current).optString("error", "").trim() }.getOrNull()
            if (!inner.isNullOrBlank() && inner != current) {
                current = inner
            } else {
                return current
            }
        } else {
            return current
        }
    }
    return current
}

private fun formatStructuredDiagnostic(
    code: String,
    rawReason: String,
    op: String,
    path: String?,
    collection: String?,
    itemLabel: String?
): String {
    val cleanCode = code.trim().takeIf { it.isNotBlank() && it != "UNKNOWN" }.orEmpty()
    val cleanReason = rawReason.trim()
    val displayTarget = buildString {
        val target = when {
            !path.isNullOrBlank() -> simplifyUserPath(path)
            !collection.isNullOrBlank() -> collection
            else -> ""
        }
        if (target.isNotBlank()) append(target)
        if (!itemLabel.isNullOrBlank()) {
            if (isNotEmpty()) append(" ")
            append("(")
            append(itemLabel.take(40))
            append(")")
        }
    }

    val reasonHasCode = cleanCode.isNotBlank() && cleanReason.contains(cleanCode, ignoreCase = false)
    val head = when {
        cleanCode.isNotBlank() && displayTarget.isNotBlank() && !reasonHasCode ->
            "$cleanCode on $displayTarget"
        cleanCode.isNotBlank() && !reasonHasCode ->
            cleanCode
        else -> ""
    }

    return when {
        head.isNotBlank() && cleanReason.isNotBlank() -> "$head: $cleanReason"
        head.isNotBlank() -> head
        cleanReason.isNotBlank() && displayTarget.isNotBlank() && op.isNotBlank() ->
            "$cleanReason ($op $displayTarget)"
        cleanReason.isNotBlank() -> cleanReason
        displayTarget.isNotBlank() && op.isNotBlank() -> "Sync error ($op $displayTarget)"
        else -> "Sync error"
    }
}

private fun simplifyUserPath(path: String): String {
    val clean = path.trim()
    // Keep collection/doc readable without exposing raw internal prefix noise, while retaining uid path if root
    val parts = clean.split("/").filter { it.isNotBlank() }
    return when {
        parts.size >= 4 && parts[0] == "users" -> "${parts[2]}/${parts[3]}"
        parts.size == 3 && parts[0] == "users" -> parts[2]
        parts.size == 2 && parts[0] == "users" -> "profile (${clean})"
        else -> clean
    }
}
