package com.arun.kith.notifications

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KithNotificationsTest {

    @Test
    fun channelIsCreatedWithTheSnapChannelId() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        KithNotifications.ensureChannel(context)

        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = manager.getNotificationChannel(KithNotifications.CHANNEL_ID)

        assertThat(channel).isNotNull()
        assertThat(channel!!.name.toString()).isEqualTo("New snaps")
    }

    @Test
    fun postingWithoutPermissionDoesNotThrowAndReportsFalse() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        assertThat(KithNotifications.canPost(context)).isFalse()
        assertThat(KithNotifications.postNewSnaps(context, count = 1, latestSenderName = "Ria"))
            .isFalse()
    }

    @Test
    fun postingWithPermissionShowsOneSummaryNotification() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val posted = KithNotifications.postNewSnaps(
            context,
            count = 2,
            latestSenderName = "Ria"
        )

        assertThat(posted).isTrue()
        val notifications = shadowOf(
            context.getSystemService(NotificationManager::class.java)
        ).allNotifications
        assertThat(notifications).hasSize(1)
        assertThat(notifications.first().category).isEqualTo("social")
    }

    @Test
    fun quietHoursSuppressTheNotificationWithoutAdvancingTheCaller() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val prefs = NotificationPreferences(context)
        prefs.setQuietHoursEnabled(true)
        prefs.setQuietStartMinutes(22 * 60)
        prefs.setQuietEndMinutes(7 * 60)

        assertThat(
            KithNotifications.postNewSnaps(context, 1, "Ria", nowMinutes = 23 * 60)
        ).isFalse()
        assertThat(
            KithNotifications.postNewSnaps(context, 1, "Ria", nowMinutes = 12 * 60)
        ).isTrue()
    }

    @Test
    fun cancelRemovesTheSummary() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        KithNotifications.postNewSnaps(context, count = 1, latestSenderName = "Ria")

        KithNotifications.cancel(context)

        val notifications = shadowOf(
            context.getSystemService(NotificationManager::class.java)
        ).allNotifications
        assertThat(notifications).isEmpty()
    }
}
