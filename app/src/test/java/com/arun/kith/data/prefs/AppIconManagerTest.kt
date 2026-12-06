package com.arun.kith.data.prefs

import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.arun.kith.KithRoot
import com.arun.kith.crypto.InMemoryFriendVault
import com.arun.kith.crypto.KithEnvelopeCrypto
import com.arun.kith.data.model.AuthState
import com.arun.kith.data.repository.InMemoryKithRepository
import com.arun.kith.ui.screens.AuthGateScreen
import com.arun.kith.ui.theme.AppearanceMode
import com.arun.kith.ui.theme.KithTheme
import com.arun.kith.ui.theme.PaletteStyle
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppIconManagerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun defaultIconIsWarmLinen() {
        val context = ApplicationProvider.getApplicationContext<Application>()

        assertThat(AppIconManager.currentIcon(context)).isEqualTo(AppIconOption.LINEN)
        assertThat(AppIconOption.LINEN.isDefault).isTrue()
        assertThat(AppIconOption.POLAROIDS.isDefault).isFalse()
    }

    @Test
    fun switchingToPolaroidsAndBackUpdatesAliasesCleanly() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val pm = context.packageManager
        val linen = ComponentName(context.packageName, AppIconOption.LINEN.aliasClassName)
        val polaroids = ComponentName(context.packageName, AppIconOption.POLAROIDS.aliasClassName)

        val changedToPolaroids = AppIconManager.applyIcon(context, AppIconOption.POLAROIDS)
        assertThat(changedToPolaroids).isTrue()
        assertThat(AppIconManager.currentIcon(context)).isEqualTo(AppIconOption.POLAROIDS)
        assertThat(pm.getComponentEnabledSetting(polaroids))
            .isEqualTo(PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
        assertThat(pm.getComponentEnabledSetting(linen))
            .isEqualTo(PackageManager.COMPONENT_ENABLED_STATE_DISABLED)

        // Repeated selection of the currently active icon is an idempotent no-op.
        assertThat(AppIconManager.applyIcon(context, AppIconOption.POLAROIDS)).isFalse()

        val changedBack = AppIconManager.applyIcon(context, AppIconOption.LINEN)
        assertThat(changedBack).isTrue()
        assertThat(AppIconManager.currentIcon(context)).isEqualTo(AppIconOption.LINEN)
        assertThat(pm.getComponentEnabledSetting(linen))
            .isEqualTo(PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
        assertThat(pm.getComponentEnabledSetting(polaroids))
            .isEqualTo(PackageManager.COMPONENT_ENABLED_STATE_DISABLED)

        assertThat(AppIconManager.applyIcon(context, AppIconOption.LINEN)).isFalse()
    }

    @Test
    fun repairsConflictingOrDisabledStates() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val pm = context.packageManager
        val linen = ComponentName(context.packageName, AppIconOption.LINEN.aliasClassName)
        val polaroids = ComponentName(context.packageName, AppIconOption.POLAROIDS.aliasClassName)

        // Simulate both disabled (corrupted state) -> default reads LINEN, apply restores it.
        pm.setComponentEnabledSetting(
            linen,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
        pm.setComponentEnabledSetting(
            polaroids,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
        assertThat(AppIconManager.currentIcon(context)).isEqualTo(AppIconOption.LINEN)
        assertThat(AppIconManager.applyIcon(context, AppIconOption.LINEN)).isTrue()
        assertThat(pm.getComponentEnabledSetting(linen))
            .isEqualTo(PackageManager.COMPONENT_ENABLED_STATE_ENABLED)

        // Simulate both enabled -> applying POLAROIDS disables LINEN.
        pm.setComponentEnabledSetting(
            polaroids,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        assertThat(AppIconManager.applyIcon(context, AppIconOption.POLAROIDS)).isTrue()
        assertThat(pm.getComponentEnabledSetting(linen))
            .isEqualTo(PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
        assertThat(pm.getComponentEnabledSetting(polaroids))
            .isEqualTo(PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
    }

    @Test
    fun settingsSheetAllowsSelectingAppIcon() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )

        composeTestRule.setContent {
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.LIGHT,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE
            )
        }

        composeTestRule.onNodeWithText("Memories").performClick()
        composeTestRule.onNodeWithContentDescription("Settings and Updates").performClick()

        composeTestRule.onNodeWithText("App Icon").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Warm Linen").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithText("Polaroids").performScrollTo().assertIsNotSelected()

        composeTestRule.onNodeWithText("Polaroids").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Polaroids").assertIsSelected()
        composeTestRule.onNodeWithText("Warm Linen").assertIsNotSelected()
        assertThat(AppIconManager.currentIcon(context)).isEqualTo(AppIconOption.POLAROIDS)

        composeTestRule.onNodeWithText("Warm Linen").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Warm Linen").assertIsSelected()
        assertThat(AppIconManager.currentIcon(context)).isEqualTo(AppIconOption.LINEN)
    }

    @Test
    fun authGateDisplaysSelectedAppIconDuringLoadingAndSignIn() {
        var currentIcon by mutableStateOf(AppIconOption.DEFAULT)
        var currentAuth by mutableStateOf<AuthState>(AuthState.Loading)

        composeTestRule.setContent {
            KithTheme(AppearanceMode.LIGHT, PaletteStyle.PASTEL_PURPLE) {
                AuthGateScreen(
                    authState = currentAuth,
                    isFirebaseConfigured = true,
                    statusMessage = null,
                    appIcon = currentIcon,
                    onGoogleIdToken = {},
                    onRedeemInviteCode = {},
                    onRetry = {},
                    onSignOut = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Checking your invite").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(AppIconOption.LINEN.label).assertIsDisplayed()

        composeTestRule.runOnUiThread {
            currentIcon = AppIconOption.POLAROIDS
            currentAuth = AuthState.SignedOut
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Welcome to Kith").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(AppIconOption.POLAROIDS.label).assertIsDisplayed()
    }
}
