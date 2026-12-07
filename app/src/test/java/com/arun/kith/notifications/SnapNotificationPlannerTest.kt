package com.arun.kith.notifications

import com.arun.kith.data.model.SnapItem
import com.arun.kith.data.model.SnapMediaType
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SnapNotificationPlannerTest {

    private fun snap(
        id: String,
        senderUid: String,
        senderName: String = "Friend",
        createdAtEpochMs: Long
    ) = SnapItem(
        id = id,
        senderUid = senderUid,
        senderName = senderName,
        recipientUids = listOf("uid_me"),
        mediaType = SnapMediaType.DUAL_PHOTO,
        createdAtEpochMs = createdAtEpochMs
    )

    @Test
    fun noBaseline_meansNoNotification() {
        val result = SnapNotificationPlanner.summarize(
            incoming = listOf(snap("s1", "uid_friend", createdAtEpochMs = 5_000)),
            currentUid = "uid_me",
            lastSeenEpochMs = null
        )

        assertThat(result).isNull()
    }

    @Test
    fun ignoresOwnSnapsAndEverythingAtOrBeforeTheMarker() {
        val result = SnapNotificationPlanner.summarize(
            incoming = listOf(
                snap("mine", "uid_me", createdAtEpochMs = 9_000),
                snap("old", "uid_friend", createdAtEpochMs = 4_000),
                snap("boundary", "uid_friend", createdAtEpochMs = 5_000)
            ),
            currentUid = "uid_me",
            lastSeenEpochMs = 5_000
        )

        assertThat(result).isNull()
    }

    @Test
    fun countsNewSnapsAndReportsTheLatestSender() {
        val result = SnapNotificationPlanner.summarize(
            incoming = listOf(
                snap("old", "uid_friend", createdAtEpochMs = 1_000),
                snap("a", "uid_ria", senderName = "Ria", createdAtEpochMs = 6_000),
                snap("b", "uid_sam", senderName = "Sam", createdAtEpochMs = 7_000),
                snap("mine", "uid_me", createdAtEpochMs = 8_000)
            ),
            currentUid = "uid_me",
            lastSeenEpochMs = 5_000
        )

        assertThat(result).isNotNull()
        assertThat(result!!.count).isEqualTo(2)
        assertThat(result.latestSenderName).isEqualTo("Sam")
        assertThat(result.latestCreatedAtEpochMs).isEqualTo(7_000)
    }

    @Test
    fun blankSenderNameFallsBackToAFriend() {
        val result = SnapNotificationPlanner.summarize(
            incoming = listOf(
                snap("a", "uid_ria", senderName = "  ", createdAtEpochMs = 6_000)
            ),
            currentUid = "uid_me",
            lastSeenEpochMs = 5_000
        )

        assertThat(result).isNotNull()
        assertThat(result!!.latestSenderName).isEqualTo("a friend")
    }
}
