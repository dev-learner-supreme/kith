package com.arun.kith.ui

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.arun.kith.KithRoot
import com.arun.kith.data.prefs.FirstRunPreferences
import com.arun.kith.data.repository.InMemoryKithRepository
import com.arun.kith.ui.screens.FirstRunScreen
import com.arun.kith.ui.theme.AppearanceMode
import com.arun.kith.ui.theme.KithTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class FirstRunTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun preferencesArePerAccountAndOneWay() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val prefs = FirstRunPreferences(context)
        context.getSharedPreferences("kith.first_run", 0).edit().clear().commit()

        assertThat(prefs.hasCompleted("uid_a")).isFalse()
        prefs.markCompleted("uid_a")
        assertThat(prefs.hasCompleted("uid_a")).isTrue()
        assertThat(prefs.hasCompleted("uid_b")).isFalse()
    }

    @Test
    fun firstRunScreenExplainsTheAppAndStarts() {
        var started = 0
        composeRule.setContent {
            KithTheme(AppearanceMode.LIGHT) {
                FirstRunScreen(onStart = { started++ })
            }
        }
        composeRule.onNodeWithText("Welcome to your circle").assertIsDisplayed()
        composeRule.onNodeWithText("Invite only").assertIsDisplayed()
        composeRule.onNodeWithText("Start").performClick()
        assertThat(started).isEqualTo(1)
    }

    @Test
    fun kithRootShowsFirstRunOnceForAConfiguredAccount() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        context.getSharedPreferences("kith.first_run", 0).edit().clear().commit()
        val repo = InMemoryKithRepository(isFirebaseConfigured = true, seedSampleData = true)

        composeRule.setContent {
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.LIGHT
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Welcome to your circle").assertIsDisplayed()
        composeRule.onNodeWithText("Start").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Welcome to your circle").assertDoesNotExist()
        composeRule.onNodeWithText("3s Video").assertIsDisplayed()
    }
}
