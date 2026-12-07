package com.arun.kith.ui

import com.arun.kith.crypto.InMemoryFriendVault
import com.arun.kith.crypto.KithEnvelopeCrypto
import com.arun.kith.data.repository.InMemoryKithRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KithOutboxTest {

    @Before
    fun setMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun resetMainDispatcher() {
        Dispatchers.resetMain()
    }

    private fun repository() = InMemoryKithRepository(
        vault = InMemoryFriendVault(),
        crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
        seedSampleData = true
    )

    @Test
    fun offlineSendIsQueuedAndFlushedWhenNetworkReturns() = runTest {
        val repo = repository()
        val fixturePassphrase = java.util.UUID.randomUUID().toString()
        repo.setFriendPassphrase("uid_dev", fixturePassphrase)
        repo.networkAvailable = false
        val viewModel = KithViewModel(repository = repo)
        val before = repo.snaps.value.size

        viewModel.onMediaCaptured(ByteArray(32) { 1 }, null, 0L)
        viewModel.sendCapturedSnap(listOf("uid_dev"), null)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.statusMessage).contains("outbox")
        assertThat(repo.snaps.value).hasSize(before)

        repo.networkAvailable = true
        val delivered = repo.flushPendingSends().getOrThrow()

        assertThat(delivered).isEqualTo(1)
        assertThat(repo.snaps.value).hasSize(before + 1)
        assertThat(repo.snaps.value.any { it.recipientUids.contains("uid_dev") }).isTrue()
    }

    @Test
    fun permanentFailureIsNotQueued() = runTest {
        val repo = repository()
        repo.networkAvailable = true
        val viewModel = KithViewModel(repository = repo)
        val before = repo.snaps.value.size

        viewModel.onMediaCaptured(ByteArray(32) { 2 }, null, 0L)
        viewModel.sendCapturedSnap(listOf("uid_dev"), null)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.statusMessage).contains("password")
        assertThat(repo.snaps.value).hasSize(before)
    }
}
