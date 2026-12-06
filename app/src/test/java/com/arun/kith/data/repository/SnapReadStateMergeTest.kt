package com.arun.kith.data.repository

import android.app.PendingIntent
import android.content.Context
import androidx.activity.result.IntentSenderRequest
import com.arun.kith.data.drive.DriveAuthOutcome
import com.arun.kith.data.drive.DriveHttpException
import com.arun.kith.data.model.SnapItem
import com.arun.kith.data.model.SnapMediaType
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SnapReadStateMergeTest {

    private fun snap(
        id: String,
        senderUid: String,
        createdAt: Long,
        viewedByMe: Boolean = false
    ) = SnapItem(
        id = id,
        senderUid = senderUid,
        senderName = "Friend",
        recipientUids = listOf("me"),
        mediaType = SnapMediaType.DUAL_PHOTO,
        caption = "",
        durationMs = 0L,
        createdAtEpochMs = createdAt,
        driveFileId = "drive-$id",
        viewedByMe = viewedByMe
    )

    @Test
    fun mergeSnapLists_appliesViewedIdsAndMarksOutgoingViewed() {
        val incoming = listOf(
            snap("s1", "friend1", 100L, viewedByMe = false),
            snap("s2", "friend2", 200L, viewedByMe = false)
        )
        val outgoing = listOf(
            snap("s3", "me", 300L, viewedByMe = false)
        )

        val merged = mergeSnapLists(
            incoming = incoming,
            outgoing = outgoing,
            viewedIds = setOf("s1")
        )

        assertThat(merged.map { it.id }).containsExactly("s3", "s2", "s1").inOrder()
        assertThat(merged.first { it.id == "s1" }.viewedByMe).isTrue()
        assertThat(merged.first { it.id == "s2" }.viewedByMe).isFalse()
        assertThat(merged.first { it.id == "s3" }.viewedByMe).isTrue()
    }

    @Test
    fun executeDriveUploadWithRefresh_retriesOnceAfter401() = runTest {
        val tokensUsed = mutableListOf<String>()
        var refreshedToken: String? = null

        val result = executeDriveUploadWithRefresh(
            initialToken = "expired-token",
            requestFreshToken = { DriveAuthOutcome.Authorized("fresh-token") },
            onTokenRefreshed = { refreshedToken = it },
            onNeedsConsent = { error("Should not mark needs consent") }
        ) { token ->
            tokensUsed += token
            if (token == "expired-token") {
                throw DriveHttpException(401, "HTTP 401")
            }
            "ok"
        }

        assertThat(result).isEqualTo("ok")
        assertThat(tokensUsed).containsExactly("expired-token", "fresh-token").inOrder()
        assertThat(refreshedToken).isEqualTo("fresh-token")
    }

    @Test
    fun executeDriveUploadWithRefresh_marksNeedsReconnectOnConsentRequired() = runTest {
        var needsReconnectCalled = false
        val fakePending = PendingIntent.getActivity(
            androidx.test.core.app.ApplicationProvider.getApplicationContext<Context>(),
            0,
            android.content.Intent(),
            PendingIntent.FLAG_IMMUTABLE
        )
        val consent = DriveAuthOutcome.NeedsConsent(
            IntentSenderRequest.Builder(fakePending.intentSender).build()
        )

        val error = runCatching {
            executeDriveUploadWithRefresh(
                initialToken = "expired-token",
                requestFreshToken = { consent },
                onTokenRefreshed = {},
                onNeedsConsent = { needsReconnectCalled = true }
            ) {
                throw DriveHttpException(401, "HTTP 401")
            }
        }.exceptionOrNull()

        assertThat(needsReconnectCalled).isTrue()
        assertThat(error?.message).contains("Reconnect Google Drive")
    }

    @Test
    fun executeDriveUploadWithRefresh_rethrowsNon401WithoutRefreshing() = runTest {
        var refreshCalled = false
        val error = runCatching {
            executeDriveUploadWithRefresh(
                initialToken = "valid-token",
                requestFreshToken = {
                    refreshCalled = true
                    DriveAuthOutcome.Authorized("other")
                },
                onTokenRefreshed = {},
                onNeedsConsent = {}
            ) {
                throw DriveHttpException(503, "HTTP 503")
            }
        }.exceptionOrNull()

        assertThat(refreshCalled).isFalse()
        assertThat(error).isInstanceOf(DriveHttpException::class.java)
        assertThat((error as DriveHttpException).statusCode).isEqualTo(503)
    }
}
