package com.arun.kith.notifications

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SnapNotificationPrefsTest {

    @Test
    fun baselineIsRecordedOncePerAccount() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val prefs = SnapNotificationPrefs(context)

        prefs.ensureBaseline("uid_1", now = 1_000)
        prefs.ensureBaseline("uid_1", now = 9_000)

        assertThat(prefs.lastSeen("uid_1")).isEqualTo(1_000)
        assertThat(prefs.lastSeen("uid_2")).isNull()
    }

    @Test
    fun markerOnlyMovesForward() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val prefs = SnapNotificationPrefs(context)
        prefs.ensureBaseline("uid_1", now = 1_000)

        assertThat(prefs.markSeen("uid_1", 2_000)).isTrue()
        assertThat(prefs.markSeen("uid_1", 1_500)).isFalse()
        assertThat(prefs.markSeen("uid_1", 0)).isFalse()
        assertThat(prefs.lastSeen("uid_1")).isEqualTo(2_000)
    }
}
