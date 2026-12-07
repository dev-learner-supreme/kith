package com.arun.kith.data.repository

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.random.Random

enum class ListenerStream(val key: String, val label: String) {
    FRIENDS("friends", "friends"),
    GROUPS("groups", "groups"),
    SNAPS_INCOMING("snaps_in", "incoming snaps"),
    SNAPS_OUTGOING("snaps_out", "sent snaps")
}

data class StreamHealth(
    val stream: ListenerStream,
    val errorCode: String?,
    val isRetrying: Boolean,
    val permanentFailure: Boolean,
    val attempt: Int
)

data class SyncHealth(
    val degradedStreams: Map<ListenerStream, StreamHealth> = emptyMap()
) {
    val isHealthy: Boolean get() = degradedStreams.isEmpty()
    val isRetrying: Boolean get() = degradedStreams.values.any { it.isRetrying }
    val hasPermanentFailure: Boolean get() = degradedStreams.values.any { it.permanentFailure }

    fun summaryMessage(): String? {
        if (degradedStreams.isEmpty()) return null
        val streamLabels = degradedStreams.keys.joinToString(", ") { it.label }
        return if (hasPermanentFailure) {
            "Sync stopped for $streamLabels. Check connection or tap Retry."
        } else {
            "Reconnecting sync for $streamLabels..."
        }
    }
}

/**
 * Classifies Firestore listener failures and computes jittered exponential backoff.
 *
 * Kept free of direct Android/Firestore class references so JVM unit tests can exercise
 * classification and retry bounds without initializing Firebase on Android.
 */
object ListenerRetryPolicy {
    const val MAX_RETRY_ATTEMPTS = 6
    const val BASE_DELAY_MS = 1_000L
    const val MAX_DELAY_MS = 60_000L
    private const val JITTER_SPAN = 0.20

    fun errorCodeName(throwable: Throwable): String {
        val statusCode = generateSequence(throwable) { it.cause }
            .mapNotNull(::firestoreStatusName)
            .firstOrNull()
        return statusCode ?: throwable.javaClass.simpleName.ifBlank { "UNKNOWN" }
    }

    fun isRetryable(throwable: Throwable): Boolean {
        if (AuthFailure.isTransient(throwable)) return true
        return errorCodeName(throwable) == "UNAUTHENTICATED"
    }

    /**
     * Computes `min(BASE_DELAY_MS * 2^attempt, MAX_DELAY_MS)` adjusted by `jitterRatio`
     * clamped to `[-0.20, +0.20]`.
     */
    fun computeBackoffMs(attempt: Int, jitterRatio: Double = 0.0): Long {
        val safeAttempt = attempt.coerceIn(0, 20)
        val raw = if (safeAttempt >= 16) {
            MAX_DELAY_MS
        } else {
            min(BASE_DELAY_MS shl safeAttempt, MAX_DELAY_MS)
        }
        val clampedJitter = jitterRatio.coerceIn(-JITTER_SPAN, JITTER_SPAN)
        return (raw * (1.0 + clampedJitter)).roundToLong().coerceIn(250L, MAX_DELAY_MS)
    }

    private fun firestoreStatusName(cause: Throwable): String? = runCatching {
        if (!cause.javaClass.name.contains("FirestoreException")) return@runCatching null
        val code = cause.javaClass.getMethod("getCode").invoke(cause) ?: return@runCatching null
        runCatching {
            code.javaClass.getMethod("name").invoke(code) as? String
        }.getOrNull() ?: code.toString()
    }.getOrNull()
}

/**
 * Coordinates lifecycle, error logging, diagnostics deduplication, and bounded backoff retries
 * for multiple concurrent snapshot streams without leaking listener registrations.
 */
internal class ListenerSessionManager(
    private val scope: CoroutineScope,
    private val jitterProvider: () -> Double = { Random.nextDouble(-0.20, 0.20) },
    private val onWarn: (tag: String, message: String, error: Throwable?) -> Unit = { _, _, _ -> },
    private val onBreadcrumb: (event: String) -> Unit = {},
    private val onRecordError: (tag: String, error: Throwable, extra: Map<String, Any?>) -> Unit = { _, _, _ -> },
    private val attachStream: (
        stream: ListenerStream,
        onEvent: () -> Unit,
        onError: (Throwable) -> Unit
    ) -> () -> Unit
) {
    private val lock = Any()
    private var currentGeneration = 0L
    private var activeStreams: List<ListenerStream> = emptyList()
    private val activeRemoves = mutableMapOf<ListenerStream, () -> Unit>()
    private val retryJobs = mutableMapOf<ListenerStream, Job>()
    private val attempts = mutableMapOf<ListenerStream, Int>()
    private val reportedErrorCodes = mutableMapOf<ListenerStream, String>()
    private val failedInGeneration = mutableSetOf<Pair<Long, ListenerStream>>()
    private val degraded = mutableMapOf<ListenerStream, StreamHealth>()

    private val _syncHealth = MutableStateFlow(SyncHealth())
    val syncHealth: StateFlow<SyncHealth> = _syncHealth.asStateFlow()

    fun start(streams: List<ListenerStream>) {
        val generation: Long
        val toRemove: List<() -> Unit>
        synchronized(lock) {
            currentGeneration++
            generation = currentGeneration
            activeStreams = streams
            toRemove = activeRemoves.values.toList()
            activeRemoves.clear()
            retryJobs.values.forEach { it.cancel() }
            retryJobs.clear()
            attempts.clear()
            reportedErrorCodes.clear()
            failedInGeneration.clear()
            degraded.clear()
            _syncHealth.value = SyncHealth()
        }
        toRemove.forEach { runCatching { it() } }
        streams.forEach { stream -> attachOne(generation, stream) }
    }

    fun retryAllDegraded() {
        val streamsToRetry: List<ListenerStream>
        val generation: Long
        val toRemove = mutableListOf<() -> Unit>()
        synchronized(lock) {
            if (activeStreams.isEmpty()) return
            generation = currentGeneration
            streamsToRetry = degraded.keys.toList().ifEmpty { activeStreams }
            streamsToRetry.forEach { stream ->
                retryJobs.remove(stream)?.cancel()
                activeRemoves.remove(stream)?.let { toRemove += it }
                attempts.remove(stream)
                reportedErrorCodes.remove(stream)
                failedInGeneration.remove(generation to stream)
                degraded.remove(stream)
            }
            _syncHealth.value = SyncHealth(degraded.toMap())
        }
        toRemove.forEach { runCatching { it() } }
        streamsToRetry.forEach { stream -> attachOne(generation, stream) }
    }

    fun stop() {
        val toRemove: List<() -> Unit>
        synchronized(lock) {
            currentGeneration++
            activeStreams = emptyList()
            toRemove = activeRemoves.values.toList()
            activeRemoves.clear()
            retryJobs.values.forEach { it.cancel() }
            retryJobs.clear()
            attempts.clear()
            reportedErrorCodes.clear()
            failedInGeneration.clear()
            degraded.clear()
            _syncHealth.value = SyncHealth()
        }
        toRemove.forEach { runCatching { it() } }
    }

    private fun attachOne(generation: Long, stream: ListenerStream) {
        synchronized(lock) {
            if (generation != currentGeneration) return
            failedInGeneration.remove(generation to stream)
        }
        val handle = attachStream(
            stream,
            { handleSnapshotSuccess(generation, stream) },
            { error -> handleStreamError(generation, stream, error) }
        )
        val stale = synchronized(lock) {
            if (generation != currentGeneration || (generation to stream) in failedInGeneration) {
                true
            } else {
                activeRemoves.remove(stream)?.let { old -> runCatching { old() } }
                activeRemoves[stream] = handle
                false
            }
        }
        if (stale) {
            runCatching { handle() }
        }
    }

    private fun handleSnapshotSuccess(generation: Long, stream: ListenerStream) {
        val recovered: Boolean
        synchronized(lock) {
            if (generation != currentGeneration) return
            attempts.remove(stream)
            reportedErrorCodes.remove(stream)
            retryJobs.remove(stream)?.cancel()
            recovered = degraded.remove(stream) != null
            if (recovered) {
                _syncHealth.value = SyncHealth(degraded.toMap())
            }
        }
        if (recovered) {
            onBreadcrumb("listener:${stream.key}:recovered")
        }
    }

    private fun handleStreamError(generation: Long, stream: ListenerStream, error: Throwable) {
        val oldHandle: (() -> Unit)?
        val code = ListenerRetryPolicy.errorCodeName(error)
        val retryable = ListenerRetryPolicy.isRetryable(error)
        val attempt: Int
        val shouldReportDiagnostics: Boolean
        val shouldScheduleRetry: Boolean

        synchronized(lock) {
            if (generation != currentGeneration) return
            failedInGeneration.add(generation to stream)
            oldHandle = activeRemoves.remove(stream)
            retryJobs.remove(stream)?.cancel()
            attempt = attempts[stream] ?: 0
            shouldReportDiagnostics = reportedErrorCodes[stream] != code
            if (shouldReportDiagnostics) {
                reportedErrorCodes[stream] = code
            }
            shouldScheduleRetry = retryable && attempt < ListenerRetryPolicy.MAX_RETRY_ATTEMPTS
            if (shouldScheduleRetry) {
                attempts[stream] = attempt + 1
            }
            degraded[stream] = StreamHealth(
                stream = stream,
                errorCode = code,
                isRetrying = shouldScheduleRetry,
                permanentFailure = !shouldScheduleRetry,
                attempt = attempt
            )
            _syncHealth.value = SyncHealth(degraded.toMap())
        }

        oldHandle?.let { runCatching { it() } }

        onWarn(
            "KithSync",
            "Listener ${stream.key} error code=$code retryable=$retryable attempt=$attempt gen=$generation",
            error
        )
        onBreadcrumb("listener:${stream.key}:err:$code")

        if (shouldReportDiagnostics) {
            onRecordError(
                "listener-${stream.key}",
                error,
                mapOf(
                    "stream" to stream.key,
                    "code" to code,
                    "transient" to retryable,
                    "attempt" to attempt
                )
            )
        }

        if (shouldScheduleRetry) {
            val delayMs = ListenerRetryPolicy.computeBackoffMs(attempt, jitterProvider())
            val job = scope.launch {
                delay(delayMs)
                attachOne(generation, stream)
            }
            synchronized(lock) {
                if (generation == currentGeneration) {
                    retryJobs[stream] = job
                } else {
                    job.cancel()
                }
            }
        }
    }
}
