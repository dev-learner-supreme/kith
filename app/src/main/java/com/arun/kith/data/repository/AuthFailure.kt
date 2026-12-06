package com.arun.kith.data.repository

import java.io.IOException

/**
 * Separates "the network is unavailable" from "this account is not allowed".
 *
 * Kith must never sign a test user out because their train went into a tunnel.
 * Bootstrap failures that are transient keep the Firebase session and surface an
 * offline screen with a retry; only real authorization answers end the session.
 *
 * Firestore types are inspected by name and reflection on purpose: it keeps this
 * classifier runnable in plain JVM tests, where the Firestore class initializer
 * depends on Android.
 */
object AuthFailure {
    private val TRANSIENT_CODES = setOf(
        "UNAVAILABLE",
        "DEADLINE_EXCEEDED",
        "ABORTED",
        "RESOURCE_EXHAUSTED",
        "INTERNAL",
        "CANCELLED"
    )

    fun isTransient(throwable: Throwable): Boolean =
        generateSequence(throwable) { it.cause }.any { cause ->
            cause is IOException || isTransientPlatformFailure(cause)
        }

    private fun isTransientPlatformFailure(cause: Throwable): Boolean {
        val className = cause.javaClass.name
        if (className.endsWith("FirebaseNetworkException")) return true
        if (!className.contains("FirestoreException")) return false
        return statusName(cause) in TRANSIENT_CODES
    }

    private fun statusName(cause: Throwable): String? = runCatching {
        val code = cause.javaClass.getMethod("getCode").invoke(cause)
        runCatching {
            code.javaClass.getMethod("name").invoke(code) as? String
        }.getOrNull() ?: code.toString()
    }.getOrNull()
}
