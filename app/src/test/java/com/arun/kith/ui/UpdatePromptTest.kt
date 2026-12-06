package com.arun.kith.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.robolectric.shadows.ShadowDialog
import com.arun.kith.ui.theme.AppearanceMode
import com.arun.kith.ui.theme.KithTheme
import com.arun.kith.ui.theme.PaletteStyle
import com.arun.kith.update.GitHubReleaseUpdater
import com.arun.kith.update.ReleaseManifest
import com.arun.kith.update.UpdateCheckResult
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdatePromptTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun manifest() = ReleaseManifest(
        versionCode = 3,
        versionName = "0.2.0",
        apkUrl = "https://example.com/kith.apk",
        sha256 = "a".repeat(64),
        releaseNotes = "Fixes camera selection"
    )

    @Test
    fun promptOnlyAppearsForAnAvailableNewerVersion() {
        assertThat(shouldPromptForUpdate(null, 0)).isFalse()
        assertThat(shouldPromptForUpdate(UpdateCheckResult.UpToDate(2), 0)).isFalse()
        assertThat(shouldPromptForUpdate(UpdateCheckResult.Error("offline"), 0)).isFalse()
        assertThat(
            shouldPromptForUpdate(UpdateCheckResult.UpdateAvailable(manifest()), 0)
        ).isTrue()
        assertThat(
            shouldPromptForUpdate(UpdateCheckResult.UpdateAvailable(manifest()), 3)
        ).isFalse()
        assertThat(
            shouldPromptForUpdate(UpdateCheckResult.UpdateAvailable(manifest()), 4)
        ).isFalse()
        assertThat(
            shouldPromptForUpdate(UpdateCheckResult.UpdateAvailable(manifest()), 2)
        ).isTrue()
    }

    @Test
    fun dialogShowsVersionAndCallsInstallAndDismiss() {
        var installs = 0
        var dismissals = 0
        composeTestRule.setContent {
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                UpdatePromptDialog(
                    manifest = manifest(),
                    busy = false,
                    onInstall = { installs++ },
                    onDismiss = { dismissals++ }
                )
            }
        }

        composeTestRule.onNodeWithText("Kith 0.2.0 is available.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Fixes camera selection").assertIsDisplayed()
        composeTestRule.onNodeWithText("Later").performClick()

        assertThat(dismissals).isEqualTo(1)
        assertThat(installs).isEqualTo(0)
    }

    @Test
    fun updateButtonStartsTheInstall() {
        var installs = 0
        composeTestRule.setContent {
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                UpdatePromptDialog(
                    manifest = manifest(),
                    busy = false,
                    onInstall = { installs++ },
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Update").performClick()

        assertThat(installs).isEqualTo(1)
    }

    @Test
    fun busyDialogDisablesButtonsAndIgnoresBackDismiss() {
        var dismissals = 0
        composeTestRule.setContent {
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                UpdatePromptDialog(
                    manifest = manifest(),
                    busy = true,
                    onInstall = {},
                    onDismiss = { dismissals++ }
                )
            }
        }

        composeTestRule.onNodeWithText("Update").assertIsNotEnabled()
        composeTestRule.onNodeWithText("Later").assertIsNotEnabled()
        composeTestRule.runOnIdle {
            @Suppress("DEPRECATION")
            ShadowDialog.getLatestDialog()?.onBackPressed()
        }
        composeTestRule.waitForIdle()

        assertThat(dismissals).isEqualTo(0)
    }

    @Test
    fun parsedManifestWithoutReleaseNotesRendersDialogWithoutCrashing() {
        val json = """
            {
              "versionCode": 4,
              "versionName": "0.1.3",
              "apkUrl": "https://example.com/kith.apk",
              "sha256": "${"a".repeat(64)}"
            }
        """.trimIndent()
        val parsed = GitHubReleaseUpdater().evaluateManifest(json, currentVersionCode = 3)
        val available = parsed as UpdateCheckResult.UpdateAvailable

        composeTestRule.setContent {
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                UpdatePromptDialog(
                    manifest = available.manifest,
                    busy = false,
                    onInstall = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Kith 0.1.3 is available.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Update").assertIsDisplayed()
    }
}
