package com.arun.kith.diagnostics

/**
 * Builds the document written to Firestore for a crash or a caught error.
 *
 * Kept free of Android and Firebase types so the payload rules (field names,
 * truncation, breadcrumb cap) can be unit tested on the JVM.
 */
object CrashReportFactory {
    const val MAX_MESSAGE_CHARS = 500
    const val MAX_STACK_CHARS = 20_000
    const val MAX_BREADCRUMBS = 40

    private val ALLOWED_KINDS = setOf("crash", "error")
    private val EMAIL_PATTERN = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")

    /** Keeps reports useful without shipping a tester's email address to Firestore. */
    internal fun redact(value: String): String = EMAIL_PATTERN.replace(value, "[email]")

    fun build(
        kind: String,
        throwable: Throwable?,
        threadName: String,
        appVersion: String,
        versionCode: Int,
        buildType: String,
        androidSdk: Int,
        device: String,
        locale: String,
        uid: String?,
        installId: String,
        sessionId: String,
        breadcrumbs: List<String>,
        nowEpochMs: Long,
        extra: Map<String, Any?> = emptyMap()
    ): Map<String, Any?> {
        require(kind in ALLOWED_KINDS) { "Unsupported report kind: $kind" }

        return linkedMapOf<String, Any?>(
            "schemaVersion" to 1,
            "kind" to kind,
            "exceptionType" to (throwable?.javaClass?.name ?: ""),
            "message" to redact(throwable?.message ?: "").take(MAX_MESSAGE_CHARS),
            "stackTrace" to redact(throwable?.stackTraceToString() ?: "").take(MAX_STACK_CHARS),
            "thread" to threadName.take(120),
            "appVersion" to appVersion,
            "versionCode" to versionCode,
            "buildType" to buildType,
            "androidSdk" to androidSdk,
            "device" to device.take(160),
            "locale" to locale,
            "uid" to uid,
            "installId" to installId,
            "sessionId" to sessionId,
            "breadcrumbs" to breadcrumbs.map(::redact).takeLast(MAX_BREADCRUMBS),
            "createdAtEpochMs" to nowEpochMs
        ) + extra.mapValues { (_, value) ->
            if (value is String) redact(value) else value
        }
    }
}
