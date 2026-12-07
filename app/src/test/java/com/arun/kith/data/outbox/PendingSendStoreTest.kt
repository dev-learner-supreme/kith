package com.arun.kith.data.outbox

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.arun.kith.data.model.CaptionDesign
import com.arun.kith.data.model.CaptionFont
import com.arun.kith.data.model.PipCorner
import com.arun.kith.data.model.SnapMediaType
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PendingSendStoreTest {

    private fun newDirectory(): File {
        val context = ApplicationProvider.getApplicationContext<Application>()
        return File(context.cacheDir, "outbox-${System.nanoTime()}")
    }

    private fun store(directory: File = newDirectory()): PendingSendStore =
        PendingSendStore(directory) { testOutboxKey() }

    private fun send(id: String = "queue-1") = PendingSend(
        id = id,
        mediaType = SnapMediaType.DUAL_PHOTO,
        primaryBytes = ByteArray(64) { it.toByte() },
        reactionBytes = ByteArray(8) { 9 },
        caption = "queued caption",
        captionDesign = CaptionDesign(font = CaptionFont.CLASSIC, glow = true),
        durationMs = 0L,
        pipCorner = PipCorner.TOP_RIGHT,
        recipientFriendUids = listOf("uid_ria", "uid_sam"),
        groupId = null,
        createdAtEpochMs = 1_700_000_000_000L
    )

    @Test
    fun roundTripKeepsMediaAndCaptionDesign() {
        val store = store()
        assertThat(store.save(send())).isTrue()
        assertThat(store.count()).isEqualTo(1)

        val loaded = store.loadAll().single()
        assertThat(loaded.id).isEqualTo("queue-1")
        assertThat(loaded.primaryBytes).isEqualTo(ByteArray(64) { it.toByte() })
        assertThat(loaded.reactionBytes).isEqualTo(ByteArray(8) { 9 })
        assertThat(loaded.caption).isEqualTo("queued caption")
        assertThat(loaded.captionDesign.font).isEqualTo(CaptionFont.CLASSIC)
        assertThat(loaded.captionDesign.glow).isTrue()
        assertThat(loaded.pipCorner).isEqualTo(PipCorner.TOP_RIGHT)
        assertThat(loaded.recipientFriendUids).containsExactly("uid_ria", "uid_sam").inOrder()
    }

    @Test
    fun deleteRemovesOnlyTheRequestedSend() {
        val store = store()
        store.save(send("a"))
        store.save(send("b"))

        store.delete("a")

        assertThat(store.count()).isEqualTo(1)
        assertThat(store.loadAll().single().id).isEqualTo("b")
    }

    @Test
    fun corruptFileIsIgnoredInsteadOfCrashingTheFlush() {
        val directory = newDirectory()
        val store = store(directory)
        store.save(send("good"))

        File(directory, "broken.send").writeBytes(byteArrayOf(1, 2, 3, 4))

        val loaded = store.loadAll()
        assertThat(loaded).hasSize(1)
        assertThat(loaded.single().id).isEqualTo("good")
    }
}
