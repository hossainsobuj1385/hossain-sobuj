package com.example.core

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

/**
 * Logs structured Firestore error diagnostics for debugging permission or quota issues.
 */
fun handleFirestoreError(
    error: Exception,
    operationType: OperationType,
    path: String?
) {
    val user = runCatching { Firebase.auth.currentUser }.getOrNull()
    val payload = JSONObject().apply {
        put("error", error.message ?: error.javaClass.simpleName)
        put("operationType", operationType.value)
        put("path", path ?: JSONObject.NULL)
        if (error is FirebaseFirestoreException) {
            put("code", error.code.name)
        }
        put(
            "authInfo",
            JSONObject().apply {
                put("userId", user?.uid ?: JSONObject.NULL)
                put("email", user?.email ?: JSONObject.NULL)
                put("emailVerified", user?.isEmailVerified ?: false)
            }
        )
    }
    Log.e("FirestoreError", payload.toString(), error)
}

fun isQuotaExceededError(error: Throwable): Boolean {
    val fsErr = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    return fsErr?.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ||
        (error.message?.contains("quota", ignoreCase = true) == true)
}

fun friendlyBnError(error: Throwable, fallbackBn: String): String {
    if (isQuotaExceededError(error)) {
        return "আজকের ফ্রি ডেটাবেস কোটা শেষ হয়ে গেছে। ক্যাশ করা ডেটা দেখানো হচ্ছে—পরে আবার চেষ্টা করুন।"
    }
    val fsErr = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    return when (fsErr?.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> "আপনার এই কাজটি করার অনুমতি নেই।"
        FirebaseFirestoreException.Code.UNAVAILABLE -> "ইন্টারনেট সংযোগ পরীক্ষা করুন ও আবার চেষ্টা করুন।"
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> "সময় শেষ হয়েছে। অনুগ্রহ করে পুনরায় চেষ্টা করুন।"
        else -> error.localizedMessage?.take(180) ?: fallbackBn
    }
}
