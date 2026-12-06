package com.arun.kith.data.prefs

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdatePreferencesTest {

    @Test
    fun nothingIsSkippedByDefault() {
        val context = ApplicationProvider.getApplicationContext<Application>()

        assertThat(UpdatePreferences(context).skippedVersionCode()).isEqualTo(0)
    }

    @Test
    fun skippedVersionIsRememberedAcrossInstances() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        UpdatePreferences(context).skipVersion(3)

        assertThat(UpdatePreferences(context).skippedVersionCode()).isEqualTo(3)
    }
}
