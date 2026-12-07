package com.arun.kith.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arun.kith.camera.DualSnapComposer
import com.arun.kith.crypto.InMemoryFriendVault
import com.arun.kith.crypto.KithEnvelopeCrypto
import com.arun.kith.data.model.CaptionDesign
import com.arun.kith.data.model.KithReactions
import com.arun.kith.data.model.KithUser
import com.arun.kith.data.model.SnapDecodeResult
import com.arun.kith.data.model.SnapItem
import com.arun.kith.data.model.SnapMediaType
import com.arun.kith.data.repository.InMemoryKithRepository
import com.arun.kith.ui.screens.InboxScreen
import com.arun.kith.ui.theme.AppearanceMode
import com.arun.kith.ui.theme.KithTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class ReactionAndReplyTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun kithReactionsResolveLegacyAliasesAndCuratedSymbols() {
        assertThat(KithReactions.displaySymbol("Love")).isEqualTo("\u2764\uFE0F")
        assertThat(KithReactions.displaySymbol("Fire")).isEqualTo("\uD83D\uDD25")
        assertThat(KithReactions.displaySymbol("Haha")).isEqualTo("\uD83D\uDE02")
        assertThat(KithReactions.displaySymbol("100")).isEqualTo("\uD83D\uDCAF")
        assertThat(KithReactions.displaySymbol("   ")).isNull()
        assertThat(KithReactions.displaySymbol(null)).isNull()
        assertThat(KithReactions.matches("Fire", KithReactions.curated[1])).isTrue()
        assertThat(KithReactions.matches("\uD83D\uDD25", KithReactions.curated[1])).isTrue()
    }

    @Test
    fun snapBackToPreloadsEmojiOntoReplyDraftAndDiscardClearsIt() {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )
        val viewModel = KithViewModel(repo)

        viewModel.snapBackTo("uid_ria", "\uD83D\uDD25")
        val preloaded = viewModel.uiState.value
        assertThat(preloaded.activeTab).isEqualTo(KithTab.CAMERA)
        assertThat(preloaded.cameraDraft.preselectedFriendUid).isEqualTo("uid_ria")
        assertThat(preloaded.cameraDraft.caption).isEqualTo("\uD83D\uDD25")
        assertThat(preloaded.cameraDraft.captionDesign.scale).isWithin(0.01f).of(1.4f)

        viewModel.discardCapture()
        val cleared = viewModel.uiState.value.cameraDraft
        assertThat(cleared.caption).isEmpty()
        assertThat(cleared.captionDesign).isEqualTo(CaptionDesign())
        assertThat(cleared.preselectedFriendUid).isNull()
    }

    @Test
    fun inboxDisplaysReactionPillAndCuratedEmojisPreloadSnapBack() {
        val me = KithUser(
            uid = "uid_me",
            displayName = "Arun",
            email = "arun@example.com",
            friendCode = "KITH-4829"
        )
        val incomingSnap = SnapItem(
            id = "snap_r1",
            senderUid = "uid_ria",
            senderName = "Ria",
            recipientUids = listOf("uid_me"),
            mediaType = SnapMediaType.DUAL_PHOTO,
            caption = "",
            durationMs = 0L,
            createdAtEpochMs = 1_700_000_000_000L,
            driveFileId = "drive-1",
            viewedByMe = false,
            reactionBadge = "Fire"
        )
        val bitmap = Bitmap.createBitmap(160, 200, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.DKGRAY)
        }
        val jpegBytes = DualSnapComposer.bitmapToJpegBytes(bitmap)
        bitmap.recycle()

        var selectedReaction: Pair<String, String?>? = null
        var snapBackResult: Pair<String, String?>? = null
        var activeId by mutableStateOf<String?>(null)
        var hostView: View? = null

        composeRule.setContent {
            hostView = LocalView.current.rootView
            KithTheme(AppearanceMode.DARK) {
                InboxScreen(
                    currentUser = me,
                    snaps = listOf(incomingSnap),
                    activeSnapId = activeId,
                    activeSnapDecode = SnapDecodeResult.Ready(
                        mediaType = SnapMediaType.DUAL_PHOTO,
                        primaryBytes = jpegBytes,
                        reactionBytes = null,
                        caption = "",
                        durationMs = 0L,
                        pipCorner = com.arun.kith.data.model.PipCorner.TOP_LEFT
                    ),
                    isDecodingSnap = false,
                    onOpenSnap = { activeId = it },
                    onCloseSnap = { activeId = null },
                    onRetryDecrypt = {},
                    onSnapBack = { uid, emoji -> snapBackResult = uid to emoji },
                    onSetReaction = { id, badge -> selectedReaction = id to badge }
                )
            }
        }
        composeRule.waitForIdle()

        // Inbox card displays converted emoji badge for "Fire"
        composeRule.onNodeWithText("\uD83D\uDD25").assertIsDisplayed()
        saveScreenshot(hostView, "inbox_reaction_card.png")

        // Open snap viewer and verify curated emojis & preload on Snap Back
        composeRule.runOnUiThread { activeId = incomingSnap.id }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Heart").performClick()
        composeRule.waitForIdle()
        assertThat(selectedReaction).isEqualTo("snap_r1" to "heart")

        val dialogView = ShadowDialog.getLatestDialog()?.window?.decorView
        saveScreenshot(dialogView, "inbox_viewer_emojis.png")

        composeRule.onNodeWithText("Snap Back to Ria").performClick()
        composeRule.waitForIdle()
        assertThat(snapBackResult).isEqualTo("uid_ria" to "\uD83D\uDD25")
    }

    @Test
    fun senderSeesWhoOpenedTheSnap() {
        val me = KithUser("uid_me", "Arun", "arun@example.com", "KITH-4829")
        val snap = SnapItem(
            id = "snap_seen",
            senderUid = "uid_me",
            senderName = "Arun",
            recipientUids = listOf("uid_ria"),
            mediaType = SnapMediaType.DUAL_PHOTO,
            createdAtEpochMs = 1_700_000_000_000L,
            viewedByMe = true
        )
        composeRule.setContent {
            KithTheme(AppearanceMode.DARK) {
                InboxScreen(
                    currentUser = me,
                    snaps = listOf(snap),
                    activeSnapId = snap.id,
                    activeSnapDecode = SnapDecodeResult.Error("Preview"),
                    isDecodingSnap = false,
                    onOpenSnap = {},
                    onCloseSnap = {},
                    onRetryDecrypt = {},
                    onSnapBack = { _, _ -> },
                    onSetReaction = { _, _ -> },
                    seenByNames = listOf("Ria"),
                    seenByLoaded = true
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Seen by Ria").assertIsDisplayed()
    }

    @Test
    fun senderSeesPerRecipientDigestAndLegacyFallback() {
        val me = KithUser("uid_me", "Arun", "arun@example.com", "KITH-4829")
        val snap = SnapItem(
            id = "snap_digest",
            senderUid = "uid_me",
            senderName = "Arun",
            recipientUids = listOf("uid_ria", "uid_sam"),
            mediaType = SnapMediaType.DUAL_PHOTO,
            createdAtEpochMs = 1_700_000_000_000L,
            viewedByMe = true,
            reactions = mapOf(
                "uid_ria" to "heart",
                "uid_sam" to "heart",
                "uid_me" to "fire"
            )
        )
        composeRule.setContent {
            KithTheme(AppearanceMode.DARK) {
                InboxScreen(
                    currentUser = me,
                    snaps = listOf(snap),
                    activeSnapId = snap.id,
                    activeSnapDecode = SnapDecodeResult.Error("Preview"),
                    isDecodingSnap = false,
                    onOpenSnap = {},
                    onCloseSnap = {},
                    onRetryDecrypt = {},
                    onSnapBack = { _, _ -> },
                    onSetReaction = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText("\u2764\uFE0F 2").assertCountEquals(1)
        composeRule.onAllNodesWithText("\uD83D\uDD25").assertCountEquals(1)
        assertThat(composeRule.onAllNodesWithText("Snap Back to Arun").fetchSemanticsNodes()).isEmpty()
    }

    @Test
    fun feltReactionCanBeSelectedAndCleared() {
        val me = KithUser("uid_me", "Arun", "arun@example.com", "KITH-4829")
        val snap = SnapItem(
            id = "snap_felt",
            senderUid = "uid_ria",
            senderName = "Ria",
            recipientUids = listOf("uid_me"),
            mediaType = SnapMediaType.DUAL_PHOTO,
            createdAtEpochMs = 1_700_000_000_000L,
            viewedByMe = false
        )
        var chosen: Pair<String, String?>? = null
        composeRule.setContent {
            KithTheme(AppearanceMode.DARK) {
                InboxScreen(
                    currentUser = me,
                    snaps = listOf(snap),
                    activeSnapId = snap.id,
                    activeSnapDecode = SnapDecodeResult.Error("Preview"),
                    isDecodingSnap = false,
                    onOpenSnap = {},
                    onCloseSnap = {},
                    onRetryDecrypt = {},
                    onSnapBack = { _, _ -> },
                    onSetReaction = { id, reaction -> chosen = id to reaction }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Felt").performClick()
        composeRule.waitForIdle()
        assertThat(chosen).isEqualTo("snap_felt" to "felt")
    }

    @Test
    fun reactionSummaryNormalisesLegacyAliasesAndCounts() {
        val summary = KithReactions.summary(
            mapOf(
                "a" to "Love",
                "b" to "heart",
                "c" to "\uD83D\uDD25",
                "d" to "felt"
            )
        )
        assertThat(summary.first().first.id).isEqualTo("heart")
        assertThat(summary.first().second).isEqualTo(2)
        assertThat(summary.map { it.first.id }).contains("fire")
        assertThat(summary.map { it.first.id }).contains("felt")
    }

    @Test
    fun ownSnapViewerShowsSavedReactionReadOnlyWithoutReplyControls() {
        val me = KithUser(
            uid = "uid_me",
            displayName = "Arun",
            email = "arun@example.com",
            friendCode = "KITH-4829"
        )
        val ownSnap = SnapItem(
            id = "snap_own_react",
            senderUid = "uid_me",
            senderName = "Arun",
            recipientUids = listOf("uid_ria"),
            mediaType = SnapMediaType.DUAL_PHOTO,
            caption = "",
            durationMs = 0L,
            createdAtEpochMs = 1_700_000_000_000L,
            driveFileId = "drive-own",
            viewedByMe = true,
            reactionBadge = "\u2764\uFE0F"
        )

        composeRule.setContent {
            KithTheme(AppearanceMode.DARK) {
                InboxScreen(
                    currentUser = me,
                    snaps = listOf(ownSnap),
                    activeSnapId = ownSnap.id,
                    activeSnapDecode = SnapDecodeResult.Error("Preview"),
                    isDecodingSnap = false,
                    onOpenSnap = {},
                    onCloseSnap = {},
                    onRetryDecrypt = {},
                    onSnapBack = { _, _ -> },
                    onSetReaction = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        // Sender sees friend's reaction pill in header, while reply chips stay hidden.
        composeRule.onNodeWithText("\u2764\uFE0F").assertIsDisplayed()
        assertThat(composeRule.onAllNodesWithText("Snap Back to Arun").fetchSemanticsNodes()).isEmpty()
    }

    private fun saveScreenshot(view: View?, filename: String) {
        val target = view ?: return
        if (target.width <= 0 || target.height <= 0) return
        val dir = File(System.getProperty("user.home"), "Pictures/robolectric")
        dir.mkdirs()
        val bitmap = Bitmap.createBitmap(target.width, target.height, Bitmap.Config.ARGB_8888)
        target.draw(Canvas(bitmap))
        FileOutputStream(File(dir, filename)).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bitmap.recycle()
    }
}
