package com.arun.kith.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arun.kith.camera.DualSnapComposer
import com.arun.kith.crypto.InMemoryFriendVault
import com.arun.kith.crypto.KithEnvelopeCrypto
import com.arun.kith.data.model.Friend
import com.arun.kith.data.model.FriendGroup
import com.arun.kith.data.model.FriendStatus
import com.arun.kith.data.model.KithUser
import com.arun.kith.data.model.MemoryBubble
import com.arun.kith.data.model.PipCorner
import com.arun.kith.data.model.SnapDecodeResult
import com.arun.kith.data.model.SnapItem
import com.arun.kith.data.model.SnapMediaType
import com.arun.kith.data.repository.InMemoryKithRepository
import com.arun.kith.data.repository.KithRepository
import com.arun.kith.ui.media.SnapMediaCache
import com.arun.kith.ui.screens.MemoriesScreen
import com.arun.kith.ui.screens.groupSnapsByDayLabel
import com.arun.kith.ui.theme.AppearanceMode
import com.arun.kith.ui.theme.KithTheme
import com.arun.kith.ui.theme.PaletteStyle
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.io.FileOutputStream
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class MemoriesGalleryTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun snapMediaCacheCreatesDownsampledRgb565ThumbnailAndHandlesVideoFallback() {
        val bigBitmap = Bitmap.createBitmap(960, 1280, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(65, 130, 95))
        }
        val jpegBytes = DualSnapComposer.bitmapToJpegBytes(bigBitmap)
        bigBitmap.recycle()

        val cache = SnapMediaCache()
        val photoReady = SnapDecodeResult.Ready(
            mediaType = SnapMediaType.DUAL_PHOTO,
            primaryBytes = jpegBytes,
            reactionBytes = null,
            caption = "Beach walk",
            durationMs = 0L,
            pipCorner = PipCorner.TOP_LEFT
        )
        val thumb = runBlocking { cache.getOrCreateThumbnail("s1", photoReady, targetPx = 360) }
        assertThat(thumb).isNotNull()
        assertThat(maxOf(thumb!!.width, thumb.height)).isAtMost(360)
        assertThat(thumb.config).isEqualTo(Bitmap.Config.RGB_565)

        // VIDEO_PIP mock JPEG fallback (e.g. preview mode) does not crash MediaMetadataRetriever
        val videoReady = SnapDecodeResult.Ready(
            mediaType = SnapMediaType.VIDEO_PIP,
            primaryBytes = jpegBytes,
            reactionBytes = null,
            caption = "",
            durationMs = 2_400L,
            pipCorner = PipCorner.TOP_LEFT
        )
        val videoThumb = runBlocking { cache.getOrCreateThumbnail("s2", videoReady, targetPx = 360) }
        assertThat(videoThumb).isNotNull()

        cache.clear()
        assertThat(cache.getThumbnail("s1")).isNull()
        assertThat(cache.getDecoded("s1")).isNull()
    }

    @Test
    fun groupSnapsByDayLabelBucketsTodayYesterdayAndDatesCleanly() {
        val now = 1_700_000_000_000L // 2023-11-14T22:13:20Z
        val oneDayMs = 86_400_000L
        val snaps = listOf(
            SnapItem("1", "u1", "Ria", listOf("me"), mediaType = SnapMediaType.DUAL_PHOTO, createdAtEpochMs = now - 60_000L),
            SnapItem("2", "u1", "Ria", listOf("me"), mediaType = SnapMediaType.DUAL_PHOTO, createdAtEpochMs = now - oneDayMs),
            SnapItem("3", "u1", "Ria", listOf("me"), mediaType = SnapMediaType.DUAL_PHOTO, createdAtEpochMs = now - 5 * oneDayMs),
            SnapItem("4", "u1", "Ria", listOf("me"), mediaType = SnapMediaType.DUAL_PHOTO, createdAtEpochMs = now - 400 * oneDayMs)
        )
        val grouped = groupSnapsByDayLabel(snaps, nowEpochMs = now, zoneId = ZoneOffset.UTC)
        assertThat(grouped.map { it.first }).containsExactly("Today", "Yesterday", "Nov 9", "Oct 10, 2022").inOrder()
    }

    @Test
    fun viewModelAutoDecryptsBubbleSnapsAndUnlocksSiblingLockedSnaps() {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )
        val mediaCache = SnapMediaCache()
        var samLocked = true

        val wrappedRepo = object : KithRepository by repo {
            override suspend fun loadSnapMedia(snap: SnapItem, overridePassphrase: String?): SnapDecodeResult {
                if (snap.senderUid == "uid_sam") {
                    if (overridePassphrase == "secret") {
                        samLocked = false
                    } else if (samLocked) {
                        return SnapDecodeResult.PassphraseRequired
                    }
                }
                return repo.loadSnapMedia(snap, overridePassphrase)
            }
        }

        val viewModel = KithViewModel(wrappedRepo, mediaCache = mediaCache)

        // Friend bubble with Ria auto-decrypts without user prompt
        viewModel.openBubble("friend_uid_ria")
        val riaDeadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < riaDeadline) {
            val states = viewModel.uiState.value.bubbleTileStates
            if (states.isNotEmpty() && states.values.none { it.status == MemoryTileStatus.LOADING }) break
            Thread.sleep(25L)
        }
        assertThat(viewModel.uiState.value.bubbleTileStates.values.all { it.status == MemoryTileStatus.READY }).isTrue()

        // Friend bubble with Sam shows LOCKED until unlocked, then transitions to READY
        viewModel.openBubble("friend_uid_sam")
        val samDeadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < samDeadline) {
            val states = viewModel.uiState.value.bubbleTileStates
            if (states.isNotEmpty() && states.values.none { it.status == MemoryTileStatus.LOADING }) break
            Thread.sleep(25L)
        }

        val tiles = viewModel.uiState.value.bubbleTileStates
        assertThat(tiles.values.any { it.status == MemoryTileStatus.LOCKED }).isTrue()

        val lockedSnap = viewModel.friendMemories.value.first { it.id == "friend_uid_sam" }.snaps.first {
            tiles[it.id]?.status == MemoryTileStatus.LOCKED
        }
        val unlocked = runBlocking { viewModel.unlockMemorySnap(lockedSnap, "secret") }
        assertThat(unlocked).isInstanceOf(SnapDecodeResult.Ready::class.java)
        assertThat(viewModel.uiState.value.bubbleTileStates[lockedSnap.id]?.status)
            .isEqualTo(MemoryTileStatus.READY)

        viewModel.signOut()
        assertThat(mediaCache.getThumbnail("snap_1")).isNull()
        assertThat(mediaCache.getThumbnail("snap_2")).isNull()
    }

    @Test
    fun memoryGridRendersThumbnailsLocksBadgesAndOpensSwipePager() {
        val now = System.currentTimeMillis()
        val me = KithUser("uid_me", "Arun", "arun@example.com", "KITH-4829")
        val snaps = listOf(
            SnapItem("m1", "uid_ria", "Ria", listOf("uid_me"), mediaType = SnapMediaType.DUAL_PHOTO, createdAtEpochMs = now - 30_000L, reactionBadge = "Fire"),
            SnapItem("m2", "uid_me", "Arun", listOf("uid_ria"), mediaType = SnapMediaType.VIDEO_PIP, durationMs = 2_800L, createdAtEpochMs = now - 60_000L),
            SnapItem("m3", "uid_sam", "Sam", listOf("uid_me"), mediaType = SnapMediaType.DUAL_PHOTO, createdAtEpochMs = now - 120_000L),
            SnapItem("m4", "uid_ria", "Ria", listOf("uid_me"), mediaType = SnapMediaType.DUAL_PHOTO, createdAtEpochMs = now - 90_000_000L)
        )
        val thumb1 = Bitmap.createBitmap(240, 320, Bitmap.Config.RGB_565).apply { eraseColor(Color.rgb(90, 120, 160)) }
        val thumb2 = Bitmap.createBitmap(240, 320, Bitmap.Config.RGB_565).apply { eraseColor(Color.rgb(150, 95, 110)) }
        val thumb4 = Bitmap.createBitmap(240, 320, Bitmap.Config.RGB_565).apply { eraseColor(Color.rgb(70, 140, 110)) }
        // Tall, light image: the viewer header used to disappear against it.
        val tallLight = Bitmap.createBitmap(600, 1800, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
        }
        val jpeg1 = DualSnapComposer.bitmapToJpegBytes(tallLight)

        val tileStates = mapOf(
            "m1" to MemoryTileState("m1", MemoryTileStatus.READY, "uid_ria", "Ria", "Sunset pier", version = 1),
            "m2" to MemoryTileState("m2", MemoryTileStatus.READY, "uid_me", "Arun", "", version = 1),
            "m3" to MemoryTileState("m3", MemoryTileStatus.LOCKED, "uid_sam", "Sam", "", version = 1),
            "m4" to MemoryTileState("m4", MemoryTileStatus.READY, "uid_ria", "Ria", "", version = 1)
        )
        val thumbs = mapOf("m1" to thumb1, "m2" to thumb2, "m4" to thumb4)
        val bubble = MemoryBubble(
            id = "bubble_1",
            title = "You & Ria",
            isGroup = false,
            participantNames = listOf("You", "Ria"),
            snapCount = snaps.size,
            latestSnapAtEpochMs = now,
            latestCaption = "",
            snaps = snaps
        )

        var activeSnapId by mutableStateOf<String?>(null)
        var hostView: View? = null

        composeRule.setContent {
            hostView = LocalView.current.rootView
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                MemoriesScreen(
                    currentUser = me,
                    segment = MemoriesSegment.FRIENDS,
                    friendBubbles = listOf(bubble),
                    groupBubbles = emptyList(),
                    friends = listOf(Friend("uid_ria", "Ria", "", "KITH-9012", FriendStatus.ACTIVE, true)),
                    selectedBubbleId = bubble.id,
                    generatedInviteCode = null,
                    appearanceMode = AppearanceMode.DARK,
                    paletteStyle = PaletteStyle.PASTEL_PURPLE,
                    hapticsEnabled = false,
                    isFirebaseConfigured = false,
                    isCheckingUpdate = false,
                    updateStatus = null,
                    onSelectSegment = {},
                    onOpenBubble = {},
                    onOpenSnap = {},
                    onCreateInviteCode = {},
                    onAddFriend = {},
                    onAcceptFriendRequest = {},
                    onDeclineFriendRequest = {},
                    onRemoveFriend = {},
                    onSetFriendPassphrase = { _, _ -> },
                    onCreateGroup = { _, _ -> },
                    onConnectGoogleDrive = {},
                    onDisconnectGoogleDrive = {},
                    onSetAppearanceMode = {},
                    onSetPaletteStyle = {},
                    onSetHapticsEnabled = {},
                    onCheckForUpdate = {},
                    onInstallUpdate = { _, _ -> },
                    onSignOut = {},
                            onExportMemories = {},
                    tileStates = tileStates,
                    thumbnailLookup = { thumbs[it] },
                    decodedLookup = { id ->
                        if (id == "m1") {
                            SnapDecodeResult.Ready(
                                mediaType = SnapMediaType.DUAL_PHOTO,
                                primaryBytes = jpeg1,
                                reactionBytes = null,
                                caption = "Sunset pier",
                                durationMs = 0L,
                                pipCorner = PipCorner.TOP_LEFT
                            )
                        } else null
                    },
                    activeMemorySnapId = activeSnapId,
                    onOpenMemorySnap = { activeSnapId = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithText("2.8s").assertIsDisplayed()
        composeRule.onNodeWithText("\uD83D\uDD25").assertIsDisplayed()
        composeRule.onNodeWithText("Unlock").assertIsDisplayed()
        saveScreenshot(hostView, "memories_photo_grid.png")

        composeRule.onAllNodesWithContentDescription("Memory photo from Ria").onFirst().performClick()
        composeRule.waitForIdle()
        assertThat(activeSnapId).isEqualTo("m1")
        composeRule.onAllNodesWithText("Sunset pier").assertCountEquals(2)

        composeRule.onNodeWithTag("viewer-header-scrim").assertExists()
        composeRule.onNodeWithTag("viewer-header").assertIsDisplayed()
        val scrim = composeRule.onNodeWithTag("viewer-header-scrim")
            .fetchSemanticsNode().boundsInRoot
        val header = composeRule.onNodeWithTag("viewer-header")
            .fetchSemanticsNode().boundsInRoot
        assertThat(header.top).isAtLeast(scrim.top)
        assertThat(header.bottom).isAtMost(scrim.bottom)

        val dialogView = ShadowDialog.getLatestDialog()?.window?.decorView
        saveScreenshot(dialogView, "memories_swipe_viewer.png")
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
