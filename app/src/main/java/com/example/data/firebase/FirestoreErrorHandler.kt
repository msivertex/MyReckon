package com.example.data.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
    CREATE, UPDATE, DELETE, LIST, GET, WRITE
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?
): RuntimeException {
    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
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
    val errInfo = JSONObject().apply {
        put("error", error.message ?: error.toString())
        put("operationType", operationType.name.lowercase())
        put("path", path ?: JSONObject.NULL)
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
    val jsonString = errInfo.toString()
    Log.e("FirestoreError", jsonString)
    return RuntimeException(jsonString, error)
}

/**
 * Unwraps a structured [handleFirestoreError] JSON message (or a raw exception chain)
 * into a concise, accurate, human-readable error description for sync/logout diagnostics.
 */
fun extractReadableSyncError(error: Throwable?): String {
    if (error == null) return ""
    val rawMessage = error.message?.trim().orEmpty()
    if (rawMessage.startsWith("{") && rawMessage.endsWith("}")) {
        val parsed = runCatching {
            val json = JSONObject(rawMessage)
            val innerError = json.optString("error", "").trim()
            val op = json.optString("operationType", "").trim()
            val path = json.optString("path", "").trim().takeIf { it.isNotEmpty() && it != "null" }
            when {
                innerError.isNotEmpty() && op.isNotEmpty() && path != null -> "$innerError ($op $path)"
                innerError.isNotEmpty() -> innerError
                else -> rawMessage
            }
        }.getOrNull()
        if (!parsed.isNullOrBlank()) return parsed.take(240)
    }
    if (rawMessage.isNotBlank()) return rawMessage.take(240)
    val causeMsg = error.cause?.message?.trim().orEmpty()
    if (causeMsg.isNotBlank()) return causeMsg.take(240)
    return error.javaClass.simpleName
}

