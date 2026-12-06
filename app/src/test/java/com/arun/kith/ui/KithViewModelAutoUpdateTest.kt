package com.arun.kith.ui

import com.arun.kith.crypto.InMemoryFriendVault
import com.arun.kith.crypto.KithEnvelopeCrypto
import com.arun.kith.data.repository.InMemoryKithRepository
import com.arun.kith.update.ReleaseManifest
import com.arun.kith.update.UpdateCheckResult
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

class KithViewModelAutoUpdateTest {

    @Before
    fun setMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun resetMainDispatcher() {
        Dispatchers.resetMain()
    }

    private fun manifest() = ReleaseManifest(
        versionCode = 3,
        versionName = "0.2.0",
        apkUrl = "https://example.com/kith.apk",
        sha256 = "a".repeat(64)
    )

    @Test
    fun automaticCheckRunsOncePerAppSession() = runTest {
        var calls = 0
        val viewModel = KithViewModel(
            repository = InMemoryKithRepository(
                vault = InMemoryFriendVault(),
                crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
                seedSampleData = true
            ),
            updateChecker = { _, _ ->
                calls++
                UpdateCheckResult.UpToDate(2)
            }
        )

        viewModel.maybeAutoCheckForUpdates()
        advanceUntilIdle()
        viewModel.maybeAutoCheckForUpdates()
        advanceUntilIdle()

        assertThat(calls).isEqualTo(1)
        assertThat(viewModel.uiState.value.updateStatus)
            .isEqualTo(UpdateCheckResult.UpToDate(2))
    }

    @Test
    fun availableUpdateIsStoredForThePrompt() = runTest {
        val viewModel = KithViewModel(
            repository = InMemoryKithRepository(
                vault = InMemoryFriendVault(),
                crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
                seedSampleData = true
            ),
            updateChecker = { _, _ -> UpdateCheckResult.UpdateAvailable(manifest()) }
        )

        viewModel.maybeAutoCheckForUpdates()
        advanceUntilIdle()

        val available = viewModel.uiState.value.updateStatus as UpdateCheckResult.UpdateAvailable
        assertThat(available.manifest.versionCode).isEqualTo(3)
        assertThat(viewModel.uiState.value.isCheckingUpdate).isFalse()
    }

    @Test
    fun automaticCheckDoesNotShowAConnectionErrorAsAStatusMessage() = runTest {
        val viewModel = KithViewModel(
            repository = InMemoryKithRepository(
                vault = InMemoryFriendVault(),
                crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
                seedSampleData = true
            ),
            updateChecker = { _, _ -> UpdateCheckResult.Error("offline") }
        )

        viewModel.maybeAutoCheckForUpdates()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.statusMessage).isNull()
        assertThat(viewModel.uiState.value.updateStatus)
            .isEqualTo(UpdateCheckResult.Error("offline"))
    }

    @Test
    fun manualCheckStillShowsTheError() = runTest {
        val viewModel = KithViewModel(
            repository = InMemoryKithRepository(
                vault = InMemoryFriendVault(),
                crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
                seedSampleData = true
            ),
            updateChecker = { _, _ -> UpdateCheckResult.Error("offline") }
        )

        viewModel.checkForAppUpdate()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.statusMessage).isEqualTo("offline")
    }
}
