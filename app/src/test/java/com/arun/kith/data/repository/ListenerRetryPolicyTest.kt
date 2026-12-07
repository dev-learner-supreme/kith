package com.arun.kith.data.repository

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ListenerRetryPolicyTest {

    private class FakeFirestoreException(private val codeName: String) : RuntimeException(codeName) {
        @Suppress("unused")
        fun getCode(): Code = Code(codeName)
    }

    private class Code(private val value: String) {
        fun name(): String = value
        override fun toString(): String = value
    }

    @Test
    fun classifiesRetryableAndPermanentErrors() {
        assertThat(ListenerRetryPolicy.isRetryable(IOException("timeout"))).isTrue()
        assertThat(ListenerRetryPolicy.isRetryable(FakeFirestoreException("UNAVAILABLE"))).isTrue()
        assertThat(ListenerRetryPolicy.isRetryable(FakeFirestoreException("UNAUTHENTICATED"))).isTrue()

        assertThat(ListenerRetryPolicy.isRetryable(FakeFirestoreException("PERMISSION_DENIED"))).isFalse()
        assertThat(ListenerRetryPolicy.isRetryable(FakeFirestoreException("FAILED_PRECONDITION"))).isFalse()
        assertThat(ListenerRetryPolicy.errorCodeName(FakeFirestoreException("PERMISSION_DENIED")))
            .isEqualTo("PERMISSION_DENIED")
    }

    @Test
    fun backoffIsExponentialBoundedAndClampsJitter() {
        assertThat(ListenerRetryPolicy.computeBackoffMs(0, 0.0)).isEqualTo(1_000L)
        assertThat(ListenerRetryPolicy.computeBackoffMs(1, 0.0)).isEqualTo(2_000L)
        assertThat(ListenerRetryPolicy.computeBackoffMs(2, 0.0)).isEqualTo(4_000L)
        assertThat(ListenerRetryPolicy.computeBackoffMs(6, 0.0)).isEqualTo(60_000L)
        assertThat(ListenerRetryPolicy.computeBackoffMs(20, 0.9)).isEqualTo(60_000L)
        assertThat(ListenerRetryPolicy.computeBackoffMs(0, -0.5)).isEqualTo(800L)
        assertThat(ListenerRetryPolicy.computeBackoffMs(0, 0.5)).isEqualTo(1_200L)
    }

    @Test
    fun transientErrorRetriesDeduplicatesDiagnosticsAndRecovers() = runTest {
        var attachCount = 0
        var removedCount = 0
        val diagnosticsTags = mutableListOf<String>()
        val eventCallbacks = mutableMapOf<Int, () -> Unit>()
        val errorCallbacks = mutableMapOf<Int, (Throwable) -> Unit>()

        val manager = ListenerSessionManager(
            scope = backgroundScope,
            jitterProvider = { 0.0 },
            onRecordError = { tag, _, _ -> diagnosticsTags += tag },
            attachStream = { _, onEvent, onError ->
                val id = ++attachCount
                eventCallbacks[id] = onEvent
                errorCallbacks[id] = onError
                { removedCount++ }
            }
        )

        manager.start(listOf(ListenerStream.SNAPS_INCOMING))
        assertThat(attachCount).isEqualTo(1)
        assertThat(manager.syncHealth.value.isHealthy).isTrue()

        // First transient failure -> schedules retry at 1s and logs diagnostics once
        errorCallbacks[1]!!.invoke(FakeFirestoreException("UNAVAILABLE"))
        assertThat(removedCount).isEqualTo(1)
        assertThat(diagnosticsTags).containsExactly("listener-snaps_in")
        assertThat(manager.syncHealth.value.isRetrying).isTrue()
        assertThat(manager.syncHealth.value.hasPermanentFailure).isFalse()

        advanceTimeBy(1_000L)
        runCurrent()
        assertThat(attachCount).isEqualTo(2)

        // Repeated error with same code does NOT spam diagnostics
        errorCallbacks[2]!!.invoke(FakeFirestoreException("UNAVAILABLE"))
        assertThat(diagnosticsTags).hasSize(1)

        advanceTimeBy(2_000L)
        runCurrent()
        assertThat(attachCount).isEqualTo(3)

        // Snapshot arrives -> clears degraded state and resets episode tracking
        eventCallbacks[3]!!.invoke()
        assertThat(manager.syncHealth.value.isHealthy).isTrue()

        // A later failure episode logs to diagnostics again
        errorCallbacks[3]!!.invoke(FakeFirestoreException("UNAVAILABLE"))
        assertThat(diagnosticsTags).hasSize(2)

        manager.stop()
    }

    @Test
    fun nonTransientErrorMarksPermanentFailureWithoutLoopingAndCanRetryManually() = runTest {
        var attachCount = 0
        var removedCount = 0
        val eventCallbacks = mutableMapOf<Int, () -> Unit>()
        val errorCallbacks = mutableMapOf<Int, (Throwable) -> Unit>()

        val manager = ListenerSessionManager(
            scope = backgroundScope,
            jitterProvider = { 0.0 },
            attachStream = { _, onEvent, onError ->
                val id = ++attachCount
                eventCallbacks[id] = onEvent
                errorCallbacks[id] = onError
                { removedCount++ }
            }
        )

        manager.start(listOf(ListenerStream.FRIENDS))
        errorCallbacks[1]!!.invoke(FakeFirestoreException("PERMISSION_DENIED"))
        advanceTimeBy(120_000L)
        runCurrent()

        assertThat(attachCount).isEqualTo(1)
        assertThat(removedCount).isEqualTo(1)
        assertThat(manager.syncHealth.value.hasPermanentFailure).isTrue()
        assertThat(manager.syncHealth.value.summaryMessage()).contains("friends")

        manager.retryAllDegraded()
        assertThat(attachCount).isEqualTo(2)
        eventCallbacks[2]!!.invoke()
        assertThat(manager.syncHealth.value.isHealthy).isTrue()
        manager.stop()
    }

    @Test
    fun boundedRetriesStopAfterMaxAttemptsAndStopPreventsLeaks() = runTest {
        var attachCount = 0
        var removedCount = 0
        val errorCallbacks = mutableMapOf<Int, (Throwable) -> Unit>()

        val manager = ListenerSessionManager(
            scope = backgroundScope,
            jitterProvider = { 0.0 },
            attachStream = { _, _, onError ->
                val id = ++attachCount
                errorCallbacks[id] = onError
                { removedCount++ }
            }
        )

        manager.start(listOf(ListenerStream.GROUPS))
        repeat(ListenerRetryPolicy.MAX_RETRY_ATTEMPTS + 1) { index ->
            errorCallbacks[index + 1]!!.invoke(FakeFirestoreException("UNAVAILABLE"))
            advanceTimeBy(ListenerRetryPolicy.MAX_DELAY_MS)
            runCurrent()
        }

        // Initial attach (1) + MAX_RETRY_ATTEMPTS retries (6) = 7; 7th failure marks permanent
        assertThat(attachCount).isEqualTo(ListenerRetryPolicy.MAX_RETRY_ATTEMPTS + 1)
        assertThat(manager.syncHealth.value.hasPermanentFailure).isTrue()
        assertThat(removedCount).isEqualTo(attachCount)

        // Re-start and immediately stop before scheduled retry fires: must clean up
        attachCount = 0
        removedCount = 0
        errorCallbacks.clear()
        manager.start(listOf(ListenerStream.SNAPS_OUTGOING))
        errorCallbacks[1]!!.invoke(FakeFirestoreException("UNAVAILABLE"))
        manager.stop()
        advanceTimeBy(10_000L)
        runCurrent()

        assertThat(attachCount).isEqualTo(1)
        assertThat(removedCount).isEqualTo(1)
        assertThat(manager.syncHealth.value.isHealthy).isTrue()
    }

    @Test
    fun synchronousErrorDuringAttachStillRemovesReturnedHandle() = runTest {
        var removedCount = 0

        val manager = ListenerSessionManager(
            scope = backgroundScope,
            jitterProvider = { 0.0 },
            attachStream = { _, _, onError ->
                onError(FakeFirestoreException("PERMISSION_DENIED"))
                val remove: () -> Unit = { removedCount++ }
                remove
            }
        )

        manager.start(listOf(ListenerStream.FRIENDS))
        assertThat(removedCount).isEqualTo(1)
        assertThat(manager.syncHealth.value.hasPermanentFailure).isTrue()
        manager.stop()
    }
}
