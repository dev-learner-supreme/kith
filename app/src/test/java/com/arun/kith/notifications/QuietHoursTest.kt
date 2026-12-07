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
class QuietHoursTest {

    @Test
    fun daytimeWindowMatchesOnlyInside() {
        assertThat(QuietHours.isQuiet(8 * 60, 9 * 60, 17 * 60)).isFalse()
        assertThat(QuietHours.isQuiet(9 * 60, 9 * 60, 17 * 60)).isTrue()
        assertThat(QuietHours.isQuiet(16 * 60 + 59, 9 * 60, 17 * 60)).isTrue()
        assertThat(QuietHours.isQuiet(17 * 60, 9 * 60, 17 * 60)).isFalse()
    }

    @Test
    fun overnightWindowWrapsMidnight() {
        assertThat(QuietHours.isQuiet(23 * 60, 22 * 60, 7 * 60)).isTrue()
        assertThat(QuietHours.isQuiet(3 * 60, 22 * 60, 7 * 60)).isTrue()
        assertThat(QuietHours.isQuiet(7 * 60, 22 * 60, 7 * 60)).isFalse()
        assertThat(QuietHours.isQuiet(12 * 60, 22 * 60, 7 * 60)).isFalse()
    }

    @Test
    fun equalTimesMeansNoWindow() {
        assertThat(QuietHours.isQuiet(12 * 60, 9 * 60, 9 * 60)).isFalse()
    }

    @Test
    fun preferencesPersistAndDefaultsAreQuietAtNight() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val prefs = NotificationPreferences(context)
        assertThat(prefs.quietHoursEnabled()).isFalse()
        assertThat(prefs.quietStartMinutes()).isEqualTo(QuietHours.DEFAULT_START_MINUTES)
        assertThat(prefs.quietEndMinutes()).isEqualTo(QuietHours.DEFAULT_END_MINUTES)

        prefs.setQuietHoursEnabled(true)
        prefs.setQuietStartMinutes(21 * 60 + 30)
        prefs.setQuietEndMinutes(6 * 60 + 15)

        assertThat(prefs.isQuietNow(22 * 60)).isTrue()
        assertThat(prefs.isQuietNow(12 * 60)).isFalse()
        assertThat(QuietHours.format(prefs.quietStartMinutes())).isEqualTo("21:30")
    }
}
