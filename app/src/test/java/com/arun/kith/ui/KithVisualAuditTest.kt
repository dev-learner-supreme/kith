package com.arun.kith.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.provider.Settings
import android.view.View
import androidx.camera.core.CameraSelector
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.test.core.app.ApplicationProvider
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.arun.kith.data.model.FriendStatus
import com.arun.kith.ui.caption.CaptionStyleSheet
import com.arun.kith.KithRoot
import com.arun.kith.camera.DualSnapComposer
import com.arun.kith.crypto.InMemoryFriendVault
import com.arun.kith.crypto.KithEnvelopeCrypto
import com.arun.kith.data.model.AuthState
import com.arun.kith.data.model.CaptionDesign
import com.arun.kith.data.model.CaptionFont
import com.arun.kith.data.model.KithUser
import com.arun.kith.data.model.PipCorner
import com.arun.kith.data.model.SnapDecodeResult
import com.arun.kith.data.model.SnapItem
import com.arun.kith.data.model.SnapMediaType
import com.arun.kith.data.prefs.CaptureMode
import com.arun.kith.data.repository.InMemoryKithRepository
import com.arun.kith.ui.screens.AuthGateScreen
import com.arun.kith.ui.screens.CameraScreen
import com.arun.kith.ui.screens.InboxScreen
import com.arun.kith.ui.screens.MemoriesScreen
import com.arun.kith.ui.screens.createCameraPreview
import com.arun.kith.ui.screens.supportsFrontBackConcurrent
import com.arun.kith.ui.theme.AppearanceMode
import com.arun.kith.ui.theme.KithTheme
import com.arun.kith.ui.theme.PaletteStyle
import kotlinx.coroutines.runBlocking
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowLooper
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class KithVisualAuditTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val outputDirectory =
        File(System.getProperty("user.home"), "Pictures/robolectric/kith-design-audit-20261206")

    @Before
    fun enableAnimationScales() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        Settings.Global.putFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        Settings.Global.putFloat(
            context.contentResolver,
            Settings.Global.TRANSITION_ANIMATION_SCALE,
            1f
        )
    }

    @Test
    fun authScreens_screenshots() {
        var hostView: View? = null
        var authState by mutableStateOf<AuthState>(AuthState.Loading)
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                AuthGateScreen(
                    authState = authState,
                    isFirebaseConfigured = true,
                    statusMessage = null,
                    onGoogleIdToken = {},
                    onRedeemInviteCode = {},
                    onRetry = {},
                    onSignOut = {}
                )
            }
        }
        capture("01-auth-loading", hostView)

        composeTestRule.runOnUiThread { authState = AuthState.SignedOut }
        composeTestRule.waitForIdle()
        capture("02-auth-signed-out", hostView)

        composeTestRule.runOnUiThread {
            authState = AuthState.InviteRequired("friend@example.com")
        }
        composeTestRule.waitForIdle()
        capture("03-auth-invite-required", hostView)
    }

    @Test
    fun cameraPreview_usesTextureModeAndConsistentFitScaling() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val preview = createCameraPreview(context)

        assertThat(preview.implementationMode).isEqualTo(PreviewView.ImplementationMode.COMPATIBLE)
        assertThat(preview.scaleType).isEqualTo(PreviewView.ScaleType.FIT_CENTER)
    }

    @Test
    fun concurrentCameraSupport_requiresRealFrontAndBackPair() {
        assertThat(
            supportsFrontBackConcurrent(
                listOf(
                    listOf(CameraSelector.LENS_FACING_BACK, CameraSelector.LENS_FACING_BACK),
                    listOf(CameraSelector.LENS_FACING_FRONT, CameraSelector.LENS_FACING_BACK)
                )
            )
        ).isTrue()
        assertThat(
            supportsFrontBackConcurrent(
                listOf(listOf(CameraSelector.LENS_FACING_BACK, CameraSelector.LENS_FACING_BACK))
            )
        ).isFalse()
        assertThat(supportsFrontBackConcurrent(emptyList())).isFalse()
    }

    @Test
    fun cameraStates_screenshots() {
        val repo = newRepository()
        val friends = repo.friends.value
        val groups = repo.groups.value
        var hostView: View? = null
        var driveConnected by mutableStateOf(true)
        var draft by mutableStateOf(CameraDraftState())
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                AuditSurface {
                    CameraScreen(
                        draft = draft,
                        friends = friends,
                        groups = groups,
                        driveConnected = driveConnected,
                        onOpenDriveSettings = {},
                        onMediaTypeChange = {},
                        onToggleCamera = {},
                        onTogglePipCorner = {},
                        onConcurrentSupportDetected = {},
                        onCaptionChange = { draft = draft.copy(caption = it) },
                        onCaptionDesignChange = { draft = draft.copy(captionDesign = it) },
                        onMediaCaptured = { _, _, _ -> },
                        onCaptureError = {},
                        onDiscard = {},
                        onSend = { _, _ -> }
                    )
                }
            }
        }
        capture("04-camera-default", hostView)

        composeTestRule.runOnUiThread { driveConnected = false }
        capture("04b-camera-drive-disconnected", hostView)
        composeTestRule.runOnUiThread { driveConnected = true }

        composeTestRule.runOnUiThread {
            draft = draft.copy(mediaType = SnapMediaType.VIDEO_PIP)
        }
        capture("05-camera-video-permission", hostView)

        val photo = samplePhoto()
        composeTestRule.runOnUiThread {
            draft = CameraDraftState(
                mediaType = SnapMediaType.DUAL_PHOTO,
                capturedBytes = DualSnapComposer.compositeDualPhoto(
                    primaryJpeg = photo,
                    pipJpeg = sampleSquarePhoto(),
                    pipCorner = PipCorner.TOP_LEFT,
                    mirrorPrimary = false,
                    mirrorPip = true
                )
            )
        }
        capture("06-camera-captured-photo", hostView)

        composeTestRule.onNodeWithText("Add a caption")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.onNode(hasSetTextAction()).performTextInput("looking good ")
        capture("06b-camera-caption-editing", hostView)
        composeTestRule.onNodeWithText("Done").performClick()

        composeTestRule.runOnUiThread {
            draft = CameraDraftState(
                mediaType = SnapMediaType.VIDEO_PIP,
                capturedBytes = byteArrayOf(1),
                reactionBytes = sampleSquarePhoto(),
                capturedDurationMs = 2_700L
            )
        }
        capture("07-camera-captured-video", hostView)

        composeTestRule.runOnUiThread {
            draft = CameraDraftState(
                mediaType = SnapMediaType.DUAL_PHOTO,
                capturedBytes = photo
            )
        }
        composeTestRule.onNodeWithText("Send To").performClick()
        composeTestRule.waitForIdle()
        capture("08-recipient-sheet", hostView)
    }

    @Test
    fun inboxStates_screenshots() {
        val repo = newRepository()
        val user = (repo.authState.value as AuthState.Ready).user
        val incoming = repo.snaps.value.filter { it.senderUid != user.uid }
        var snaps by mutableStateOf<List<SnapItem>>(emptyList())
        var activeId by mutableStateOf<String?>(null)
        var decode by mutableStateOf<SnapDecodeResult?>(null)
        var decoding by mutableStateOf(false)
        var hostView: View? = null

        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                AuditSurface {
                    InboxScreen(
                        currentUser = user,
                        snaps = snaps,
                        activeSnapId = activeId,
                        activeSnapDecode = decode,
                        isDecodingSnap = decoding,
                        onOpenSnap = {},
                        onCloseSnap = {},
                        onRetryDecrypt = {},
                        onSnapBack = { _, _ -> },
                        onSetReaction = { _, _ -> }
                    )
                }
            }
        }
        capture("09-inbox-empty", hostView)

        composeTestRule.runOnUiThread { snaps = incoming }
        capture("10-inbox-list", hostView)

        composeTestRule.runOnUiThread {
            activeId = incoming.first().id
            decoding = true
        }
        composeTestRule.onNodeWithText("Downloading & decrypting from Drive...").assertIsDisplayed()
        capture("11-snap-decoding", hostView)

        composeTestRule.runOnUiThread {
            decoding = false
            decode = SnapDecodeResult.PassphraseRequired
        }
        composeTestRule.onNodeWithText("Enter password from Ria").assertIsDisplayed()
        capture("12-snap-passphrase-required", hostView)

        composeTestRule.runOnUiThread {
            decode = SnapDecodeResult.Error("This snap could not be decrypted.")
        }
        composeTestRule.onNodeWithText("This snap could not be decrypted.").assertIsDisplayed()
        capture("13-snap-error", hostView)

        composeTestRule.runOnUiThread {
            decode = SnapDecodeResult.Ready(
                mediaType = SnapMediaType.DUAL_PHOTO,
                primaryBytes = samplePhoto(),
                reactionBytes = sampleSquarePhoto(),
                caption = "A complete preview at golden hour.",
                durationMs = 0L,
                pipCorner = PipCorner.TOP_LEFT
            )
        }
        composeTestRule.onNodeWithContentDescription("Decrypted snap").assertIsDisplayed()
        assertThat(composeTestRule.onAllNodesWithContentDescription("Reaction overlay")
            .fetchSemanticsNodes()).isEmpty()
        capture("14-snap-photo-ready", hostView)

        composeTestRule.runOnUiThread {
            decode = SnapDecodeResult.Ready(
                mediaType = SnapMediaType.VIDEO_PIP,
                primaryBytes = byteArrayOf(1),
                reactionBytes = sampleSquarePhoto(),
                caption = "A video preview state.",
                durationMs = 3_000L,
                pipCorner = PipCorner.TOP_RIGHT
            )
        }
        capture("15-snap-video-ready", hostView)
    }

    @Test
    fun memoriesAndSheets_screenshots() {
        val repo = newRepository()
        var hostView: View? = null
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.DARK,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE
            )
        }
        composeTestRule.onNodeWithText("Memories").performClick()
        capture("16-memories-friends", hostView)

        composeTestRule.onNodeWithText("You & Ria").performClick()
        capture("17-friend-memory-detail", hostView)
        composeTestRule.onNodeWithContentDescription("Back").performClick()

        composeTestRule.onNodeWithText("You & Dev").performClick()
        capture("18-friend-memory-empty", hostView)
    }

    @Test
    fun groupScreens_screenshots() {
        val repo = newRepository()
        var hostView: View? = null
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.DARK,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE
            )
        }
        composeTestRule.onNodeWithText("Memories").performClick()
        composeTestRule.onNodeWithText("Groups (1)").performClick()
        capture("19-memories-groups", hostView)
        composeTestRule.onNodeWithText("Weekend Crew").performClick()
        capture("20-group-memory-detail", hostView)
        composeTestRule.onNodeWithContentDescription("Back").performClick()
        composeTestRule.onNodeWithText("Create Friend Group").performClick()
        capture("21-create-group-dialog", hostView)
    }

    @Test
    fun manageFriendsScreens_screenshots() {
        val repo = newRepository()
        var hostView: View? = null
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.DARK,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE
            )
        }
        composeTestRule.onNodeWithText("Memories").performClick()
        composeTestRule.onNodeWithContentDescription("Manage Friends").performClick()
        capture("22-manage-friends", hostView)
        composeTestRule.onAllNodesWithContentDescription("Set Encryption Key")[0].performClick()
        capture("23-passphrase-dialog", hostView)
    }

    @Test
    fun settingsScreens_screenshots() {
        val repo = newRepository()
        var hostView: View? = null
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.DARK,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE
            )
        }
        composeTestRule.onNodeWithText("Memories").performClick()
        composeTestRule.onNodeWithContentDescription("Settings and Updates").performClick()
        capture("24-settings-top", hostView)
        composeTestRule.onNodeWithText("Sign Out").performScrollTo().assertIsDisplayed()
        capture("25-settings-bottom", hostView)
    }

    @Test
    fun emptyFriends_screenshots() {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = false
        )
        var hostView: View? = null
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.DARK,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE
            )
        }
        composeTestRule.onNodeWithText("Memories").performClick()
        capture("26-memories-friends-empty", hostView)
        composeTestRule.onNodeWithContentDescription("Manage Friends").performClick()
        composeTestRule.onNodeWithText("Invite a friend").assertIsDisplayed()
        capture("27-manage-friends-empty", hostView)
    }

    @Test
    fun settingsSheet_animationFrames() {
        val repo = newRepository()
        var hostView: View? = null
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.DARK,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE
            )
        }
        composeTestRule.onNodeWithText("Memories").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithContentDescription("Settings and Updates").performClick()
        captureFrames("animation-settings-open", rootView = hostView)
    }

    @Test
    fun friendsSheet_animationFrames() {
        val repo = newRepository()
        var hostView: View? = null
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.DARK,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE
            )
        }
        composeTestRule.onNodeWithText("Memories").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithContentDescription("Manage Friends").performClick()
        captureFrames("animation-friends-open", rootView = hostView)
    }

    @Test
    fun createGroupDialog_animationFrames() {
        val repo = newRepository()
        var hostView: View? = null
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.DARK,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE
            )
        }
        composeTestRule.onNodeWithText("Memories").performClick()
        composeTestRule.onNodeWithText("Groups (1)").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithText("Create Friend Group").performClick()
        captureFrames("animation-group-dialog-open", frameCount = 10, rootView = hostView)
    }

    @Test
    fun snapViewer_animationFrames() {
        val repo = newRepository()
        var hostView: View? = null
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.DARK,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE
            )
        }
        composeTestRule.onNodeWithText("Inbox").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithText("Evening tea on the terrace").performClick()
        captureFrames("animation-snap-viewer-open", frameCount = 10, rootView = hostView)
    }

    @Test
    fun tabSwitch_animationFrames() {
        val repo = newRepository()
        var hostView: View? = null
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.DARK,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE
            )
        }
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithText("Inbox").performClick()
        captureFrames("animation-tab-switch", frameCount = 8, rootView = hostView)
    }

    @Test
    fun segmentedControl_animationFrames() {
        val repo = newRepository()
        var hostView: View? = null
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.DARK,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE
            )
        }
        composeTestRule.onNodeWithText("Memories").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithText("Groups (1)").performClick()
        captureFrames("animation-segmented-control", frameCount = 8, rootView = hostView)
    }

    @Test
    fun memoryDetail_animationFrames() {
        val repo = newRepository()
        var hostView: View? = null
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.DARK,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE
            )
        }
        composeTestRule.onNodeWithText("Memories").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithText("You & Ria").performClick()
        captureFrames("animation-memory-detail", frameCount = 8, rootView = hostView)
    }

    @Test
    fun hapticsToggle_animationFrames() {
        val repo = newRepository()
        var hostView: View? = null
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.DARK,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE
            )
        }
        composeTestRule.onNodeWithText("Memories").performClick()
        composeTestRule.onNodeWithContentDescription("Settings and Updates").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithTag("haptics-switch").performClick()
        captureFrames("animation-haptics-toggle", frameCount = 8, rootView = hostView)
    }

    @Test
    fun captionCanBeReopenedAndStyled() {
        val repo = newRepository()
        val friends = repo.friends.value
        val groups = repo.groups.value
        var hostView: View? = null
        var draft by mutableStateOf(
            CameraDraftState(
                mediaType = SnapMediaType.DUAL_PHOTO,
                capturedBytes = samplePhoto()
            )
        )
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                AuditSurface {
                    CameraScreen(
                        draft = draft,
                        friends = friends,
                        groups = groups,
                        driveConnected = true,
                        onOpenDriveSettings = {},
                        onMediaTypeChange = {},
                        onToggleCamera = {},
                        onTogglePipCorner = {},
                        onConcurrentSupportDetected = {},
                        onCaptionChange = { draft = draft.copy(caption = it) },
                        onCaptionDesignChange = { draft = draft.copy(captionDesign = it) },
                        onMediaCaptured = { _, _, _ -> },
                        onCaptureError = {},
                        onDiscard = {},
                        onSend = { _, _ -> }
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("Add a caption")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.onNode(hasSetTextAction()).performTextInput("first caption")
        composeTestRule.onNodeWithText("Done").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("first caption")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.waitForIdle()
        val editorNode = composeTestRule.onNode(hasSetTextAction())
            .assertIsDisplayed()
            .assertTextContains("first caption")
            .fetchSemanticsNode()
        assertThat(editorNode.boundsInRoot.width).isGreaterThan(0f)
        assertThat(editorNode.boundsInRoot.height).isGreaterThan(0f)
        composeTestRule.onNodeWithText("Style").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Script").performClick()
        composeTestRule.onNodeWithText("Bold").performClick()
        composeTestRule.onNodeWithText("Underline").performClick()
        composeTestRule.onNodeWithText("Glow").performClick()
        val colourBefore = draft.captionDesign.colorArgb
        composeTestRule.onNodeWithContentDescription("Hue")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.5f) }
        composeTestRule.waitForIdle()

        assertThat(draft.captionDesign.font).isEqualTo(CaptionFont.SCRIPT)
        assertThat(draft.captionDesign.bold).isTrue()
        assertThat(draft.captionDesign.underline).isTrue()
        assertThat(draft.captionDesign.glow).isTrue()
        assertThat(draft.captionDesign.colorArgb).isNotEqualTo(colourBefore)
        capture("06c-caption-style-sheet", hostView)
    }

    @Test
    fun captionCanBeDraggedAcrossThePhoto() {
        val repo = newRepository()
        val friends = repo.friends.value
        val groups = repo.groups.value
        var hostView: View? = null
        var draft by mutableStateOf(
            CameraDraftState(
                mediaType = SnapMediaType.DUAL_PHOTO,
                capturedBytes = samplePhoto(),
                caption = "draggable",
                captionDesign = CaptionDesign(x = 0.5f, y = 0.82f)
            )
        )
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                AuditSurface {
                    CameraScreen(
                        draft = draft,
                        friends = friends,
                        groups = groups,
                        driveConnected = true,
                        onOpenDriveSettings = {},
                        onMediaTypeChange = {},
                        onToggleCamera = {},
                        onTogglePipCorner = {},
                        onConcurrentSupportDetected = {},
                        onCaptionChange = { draft = draft.copy(caption = it) },
                        onCaptionDesignChange = { draft = draft.copy(captionDesign = it) },
                        onMediaCaptured = { _, _, _ -> },
                        onCaptureError = {},
                        onDiscard = {},
                        onSend = { _, _ -> }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        run {
            val n = composeTestRule.onNodeWithText("draggable").fetchSemanticsNode()
            assertThat(n.boundsInRoot.width).isGreaterThan(0f)
        }
        composeTestRule.onNodeWithText("draggable").performTouchInput { swipeRight() }
        composeTestRule.waitForIdle()

        assertThat(draft.captionDesign.x).isGreaterThan(0.5f)
        capture("06d-caption-dragged", hostView)
    }

    @Test
    fun captionCanBePinchedAndRotated() {
        val repo = newRepository()
        val friends = repo.friends.value
        val groups = repo.groups.value
        var hostView: View? = null
        var draft by mutableStateOf(
            CameraDraftState(
                mediaType = SnapMediaType.DUAL_PHOTO,
                capturedBytes = samplePhoto(),
                caption = "transform me",
                captionDesign = CaptionDesign(x = 0.5f, y = 0.82f)
            )
        )
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                AuditSurface {
                    CameraScreen(
                        draft = draft,
                        friends = friends,
                        groups = groups,
                        driveConnected = true,
                        onOpenDriveSettings = {},
                        onMediaTypeChange = {},
                        onToggleCamera = {},
                        onTogglePipCorner = {},
                        onConcurrentSupportDetected = {},
                        onCaptionChange = { draft = draft.copy(caption = it) },
                        onCaptionDesignChange = { draft = draft.copy(captionDesign = it) },
                        onMediaCaptured = { _, _, _ -> },
                        onCaptureError = {},
                        onDiscard = {},
                        onSend = { _, _ -> }
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("transform me").performTouchInput {
            val middle = center
            down(0, middle + Offset(-18f, 0f))
            down(1, middle + Offset(18f, 0f))
            advanceEventTime(16L)
            moveTo(0, middle + Offset(-40f, -24f))
            moveTo(1, middle + Offset(40f, 24f))
            up(0)
            up(1)
        }
        composeTestRule.waitForIdle()

        assertThat(draft.captionDesign.scale).isGreaterThan(1f)
        assertThat(draft.captionDesign.rotation).isNotEqualTo(0f)
        capture("06e-caption-transformed", hostView)
    }

    @Test
    fun captionEditor_open_animationFrames() {
        val repo = newRepository()
        val friends = repo.friends.value
        val groups = repo.groups.value
        var hostView: View? = null
        var editing by mutableStateOf(false)
        var draft by mutableStateOf(
            CameraDraftState(
                mediaType = SnapMediaType.DUAL_PHOTO,
                capturedBytes = samplePhoto()
            )
        )
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                AuditSurface {
                    CameraScreen(
                        draft = draft,
                        friends = friends,
                        groups = groups,
                        driveConnected = true,
                        onOpenDriveSettings = {},
                        onMediaTypeChange = {},
                        onToggleCamera = {},
                        onTogglePipCorner = {},
                        onConcurrentSupportDetected = {},
                        onCaptionChange = { draft = draft.copy(caption = it) },
                        onCaptionDesignChange = { draft = draft.copy(captionDesign = it) },
                        onMediaCaptured = { _, _, _ -> },
                        onCaptureError = {},
                        onDiscard = {},
                        onSend = { _, _ -> },
                        forcedCaptionEditing = editing
                    )
                }
            }
        }
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.runOnUiThread { editing = true }
        captureFrames(
            "animation-caption-editor-open",
            frameCount = 24,
            rootView = hostView,
            frameMillis = 10L
        )
    }

    @Test
    fun captionEditor_close_animationFrames() {
        val repo = newRepository()
        val friends = repo.friends.value
        val groups = repo.groups.value
        var hostView: View? = null
        var editing by mutableStateOf(true)
        var draft by mutableStateOf(
            CameraDraftState(
                mediaType = SnapMediaType.DUAL_PHOTO,
                capturedBytes = samplePhoto(),
                caption = "caption"
            )
        )
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                AuditSurface {
                    CameraScreen(
                        draft = draft,
                        friends = friends,
                        groups = groups,
                        driveConnected = true,
                        onOpenDriveSettings = {},
                        onMediaTypeChange = {},
                        onToggleCamera = {},
                        onTogglePipCorner = {},
                        onConcurrentSupportDetected = {},
                        onCaptionChange = { draft = draft.copy(caption = it) },
                        onCaptionDesignChange = { draft = draft.copy(captionDesign = it) },
                        onMediaCaptured = { _, _, _ -> },
                        onCaptureError = {},
                        onDiscard = {},
                        onSend = { _, _ -> },
                        forcedCaptionEditing = editing
                    )
                }
            }
        }
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.runOnUiThread { editing = false }
        captureFrames(
            "animation-caption-editor-close",
            frameCount = 24,
            rootView = hostView,
            frameMillis = 10L
        )
    }

    @Test
    fun imeOpen_bottomNavigation_animationFrames() {
        val repo = newRepository()
        var hostView: View? = null
        var imeVisible by mutableStateOf(false)
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.DARK,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE,
                forcedImeVisible = imeVisible
            )
        }
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.runOnUiThread { imeVisible = true }
        captureFrames(
            "animation-ime-open-transition",
            frameCount = 32,
            rootView = hostView,
            frameMillis = 10L
        )
    }

    @Test
    fun imeClose_bottomNavigation_animationFrames() {
        val repo = newRepository()
        var hostView: View? = null
        var imeVisible by mutableStateOf(true)
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.DARK,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE,
                forcedImeVisible = imeVisible
            )
        }
        capture("animation-ime-open", hostView)
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.runOnUiThread { imeVisible = false }
        captureFrames(
            "animation-ime-close",
            frameCount = 32,
            rootView = hostView,
            frameMillis = 10L
        )
    }

    @Test
    fun capturedPhotoTransition_animationFrames() {
        val repo = newRepository()
        val friends = repo.friends.value
        val groups = repo.groups.value
        var hostView: View? = null
        var draft by mutableStateOf(CameraDraftState())
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                AuditSurface {
                    CameraScreen(
                        draft = draft,
                        friends = friends,
                        groups = groups,
                        driveConnected = true,
                        onOpenDriveSettings = {},
                        onMediaTypeChange = {},
                        onToggleCamera = {},
                        onTogglePipCorner = {},
                        onConcurrentSupportDetected = {},
                        onCaptionChange = {},
                        onCaptionDesignChange = {},
                        onMediaCaptured = { _, _, _ -> },
                        onCaptureError = {},
                        onDiscard = {},
                        onSend = { _, _ -> }
                    )
                }
            }
        }
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.runOnUiThread {
            draft = CameraDraftState(
                mediaType = SnapMediaType.DUAL_PHOTO,
                capturedBytes = samplePhoto()
            )
        }
        captureFrames("animation-capture-to-review", frameCount = 8, rootView = hostView)
    }

    @Test
    fun offlineAuthScreenKeepsTheSessionAndOffersRetry() {
        var retried = 0
        composeTestRule.setContent {
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                AuthGateScreen(
                    authState = AuthState.Offline("tester@example.com"),
                    isFirebaseConfigured = true,
                    statusMessage = null,
                    onGoogleIdToken = {},
                    onRedeemInviteCode = {},
                    onRetry = { retried++ },
                    onSignOut = {}
                )
            }
        }

        composeTestRule.onNodeWithText("You're offline").assertIsDisplayed()
        composeTestRule.onNodeWithText("Try again").performClick()

        assertThat(retried).isEqualTo(1)
        composeTestRule.onNodeWithText("Sign out").assertIsDisplayed()
    }

    @Test
    fun captionStyleSheetIsFullyUsableWithoutGestures() {
        var design by mutableStateOf(CaptionDesign())
        composeTestRule.setContent {
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                CaptionStyleSheet(
                    caption = "Accessible",
                    design = design,
                    onDesignChange = { design = it },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithContentDescription("Move left")
            .performScrollTo()
            .performClick()
        assertThat(design.x).isLessThan(0.5f)

        composeTestRule.onNodeWithContentDescription("Move up")
            .performScrollTo()
            .performClick()
        assertThat(design.y).isLessThan(0.82f)

        composeTestRule.onNodeWithContentDescription("Caption size")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(2f) }
        assertThat(design.scale).isEqualTo(2f)

        composeTestRule.onNodeWithContentDescription("Caption tilt")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(90f) }
        assertThat(design.rotation).isEqualTo(90f)

        composeTestRule.onNodeWithContentDescription("Hue")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.5f) }
        assertThat(design.colorArgb).isNotEqualTo(0xFFFFFFFFL)
    }

    @Test
    fun captionStyleSheetRendersAtLargeFontScale() {
        composeTestRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 1.5f)
            ) {
                KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                    CaptionStyleSheet(
                        caption = "Large text",
                        design = CaptionDesign(),
                        onDesignChange = {},
                        onDismiss = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Caption style").assertIsDisplayed()
        composeTestRule.onNodeWithText("Blush").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Glow").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Colour").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun cameraModeCanBeSwitchedBetweenRearFrontAndBoth() {
        var mode by mutableStateOf(CaptureMode.REAR)
        val changes = mutableListOf<CaptureMode>()
        composeTestRule.setContent {
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                AuditSurface {
                    CameraScreen(
                        draft = CameraDraftState(),
                        friends = emptyList(),
                        groups = emptyList(),
                        driveConnected = true,
                        onOpenDriveSettings = {},
                        onMediaTypeChange = {},
                        onToggleCamera = {},
                        onTogglePipCorner = {},
                        onConcurrentSupportDetected = {},
                        onCaptionChange = {},
                        onCaptionDesignChange = {},
                        onMediaCaptured = { _, _, _ -> },
                        onCaptureError = {},
                        onDiscard = {},
                        onSend = { _, _ -> },
                        captureMode = mode,
                        onCaptureModeChange = {
                            changes += it
                            mode = it
                        }
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("PiP").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertThat(changes).containsExactly(CaptureMode.BOTH)

        composeTestRule.onNodeWithText("PiP").performClick()
        composeTestRule.waitForIdle()
        assertThat(changes).containsExactly(CaptureMode.BOTH, CaptureMode.REAR)
    }

    @Test
    fun pipToggleOnlyExistsForPhotoMode() {
        var media by mutableStateOf(SnapMediaType.DUAL_PHOTO)
        composeTestRule.setContent {
            KithTheme(AppearanceMode.LIGHT, PaletteStyle.PASTEL_PURPLE) {
                CameraScreen(
                    draft = CameraDraftState(mediaType = media),
                    friends = emptyList(),
                    groups = emptyList(),
                    driveConnected = true,
                    onOpenDriveSettings = {},
                    onMediaTypeChange = {},
                    onToggleCamera = {},
                    onTogglePipCorner = {},
                    onConcurrentSupportDetected = {},
                    onCaptionChange = {},
                    onCaptionDesignChange = {},
                    onMediaCaptured = { _, _, _ -> },
                    onCaptureError = {},
                    onDiscard = {},
                    onSend = { _, _ -> },
                    captureMode = CaptureMode.BOTH,
                    onCaptureModeChange = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("PiP").assertIsDisplayed()

        composeTestRule.runOnUiThread { media = SnapMediaType.VIDEO_PIP }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("PiP").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("Capture").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Switch camera").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Pick photo from gallery").assertIsDisplayed()
        composeTestRule.onNodeWithText("Retake").assertDoesNotExist()
    }

    @Test
    fun settingsSheetCanBeClosed() {
        val repo = newRepository()
        composeTestRule.setContent {
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.DARK,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE
            )
        }
        composeTestRule.onNodeWithText("Memories").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Settings and Updates").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Close").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertThat(composeTestRule.onAllNodesWithText("Close").fetchSemanticsNodes()).isEmpty()
    }

    @Test
    fun recipientWithoutAPasswordCanSetOneInsideTheSendSheet() {
        val repo = newRepository()
        val friends = repo.friends.value
        val groups = repo.groups.value
        var savedUid: String? = null
        var savedPassphrase: String? = null
        composeTestRule.setContent {
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                AuditSurface {
                    CameraScreen(
                        draft = CameraDraftState(
                            mediaType = SnapMediaType.DUAL_PHOTO,
                            capturedBytes = samplePhoto()
                        ),
                        friends = friends,
                        groups = groups,
                        driveConnected = true,
                        onOpenDriveSettings = {},
                        onMediaTypeChange = {},
                        onToggleCamera = {},
                        onTogglePipCorner = {},
                        onConcurrentSupportDetected = {},
                        onCaptionChange = {},
                        onCaptionDesignChange = {},
                        onMediaCaptured = { _, _, _ -> },
                        onCaptureError = {},
                        onDiscard = {},
                        onSend = { _, _ -> },
                        onSetFriendPassphrase = { uid, passphrase ->
                            savedUid = uid
                            savedPassphrase = passphrase
                        }
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("Send To").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Dev").performClick()
        composeTestRule.onNodeWithText("Shared password for Dev").assertIsDisplayed()

        composeTestRule.onNode(hasSetTextAction()).performTextInput("shared-secret")
        composeTestRule.onNodeWithText("Save").performClick()

        assertThat(savedUid).isEqualTo("uid_dev")
        assertThat(savedPassphrase).isEqualTo("shared-secret")
    }

    @Test
    fun pendingFriendRequestShowsAcceptAndDecline() {
        var acceptedUid: String? = null
        val requester = com.arun.kith.data.model.Friend(
            uid = "uid_nina",
            displayName = "Nina",
            email = "nina@example.com",
            friendCode = "KITH-5520",
            status = FriendStatus.PENDING
        )
        composeTestRule.setContent {
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                MemoriesScreen(
                    currentUser = KithUser(
                        uid = "uid_me",
                        displayName = "Me",
                        email = "me@example.com",
                        friendCode = "KITH-4829"
                    ),
                    segment = MemoriesSegment.FRIENDS,
                    friendBubbles = emptyList(),
                    groupBubbles = emptyList(),
                    friends = listOf(requester),
                    selectedBubbleId = null,
                    generatedInviteCode = null,
                    appearanceMode = AppearanceMode.DARK,
                    paletteStyle = PaletteStyle.PASTEL_PURPLE,
                    hapticsEnabled = true,
                    isFirebaseConfigured = true,
                    isCheckingUpdate = false,
                    updateStatus = null,
                    onSelectSegment = {},
                    onOpenBubble = {},
                    onOpenSnap = {},
                    onCreateInviteCode = {},
                    onAddFriend = {},
                    onAcceptFriendRequest = { acceptedUid = it },
                    onDeclineFriendRequest = {},
                    onRemoveFriend = {},
                    onSetFriendPassphrase = { _, _ -> },
                    onCreateGroup = { _, _ -> },
                    onConnectGoogleDrive = {},
                    onDisconnectGoogleDrive = {},
                    onSetAppearanceMode = {},
                    onSetPaletteStyle = {},
                    onCheckForUpdate = {},
                    onInstallUpdate = { _, _ -> },
                    onExportMemories = {},
                    onSignOut = {},
                    onSetHapticsEnabled = {}
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Manage Friends").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Requests").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Accept").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Decline").performScrollTo().assertIsDisplayed()

        assertThat(acceptedUid).isEqualTo("uid_nina")
    }

    @Test
    fun emptyInboxCanPointPeopleToFriends() {
        var opened = false
        val user = KithUser(
            uid = "uid_me",
            displayName = "Me",
            email = "me@example.com",
            friendCode = "KITH-4829"
        )
        composeTestRule.setContent {
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                InboxScreen(
                    currentUser = user,
                    snaps = emptyList(),
                    activeSnapId = null,
                    activeSnapDecode = null,
                    isDecodingSnap = false,
                    onOpenSnap = {},
                    onCloseSnap = {},
                    onRetryDecrypt = {},
                    onSnapBack = { _, _ -> },
                    onSetReaction = { _, _ -> },
                    onFindFriends = { opened = true }
                )
            }
        }

        composeTestRule.onNodeWithText("Find friends").performClick()

        assertThat(opened).isTrue()
    }

    @Test
    fun pipToggleFromFrontPreservesFrontCameraAndSwitchCameraWorksInPip() {
        var mode by mutableStateOf(CaptureMode.FRONT)
        var primaryFront by mutableStateOf(true)
        var toggleCalls = 0
        composeTestRule.setContent {
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                AuditSurface {
                    CameraScreen(
                        draft = CameraDraftState(primaryFront = primaryFront),
                        friends = emptyList(),
                        groups = emptyList(),
                        driveConnected = true,
                        onOpenDriveSettings = {},
                        onMediaTypeChange = {},
                        onToggleCamera = {
                            toggleCalls++
                            primaryFront = !primaryFront
                        },
                        onSetPrimaryFront = { primaryFront = it },
                        onTogglePipCorner = {},
                        onConcurrentSupportDetected = {},
                        onCaptionChange = {},
                        onCaptionDesignChange = {},
                        onMediaCaptured = { _, _, _ -> },
                        onCaptureError = {},
                        onDiscard = {},
                        onSend = { _, _ -> },
                        captureMode = mode,
                        onCaptureModeChange = { mode = it }
                    )
                }
            }
        }

        // Turning PiP on from Front keeps Front as the primary camera.
        composeTestRule.onNodeWithText("PiP").performClick()
        composeTestRule.waitForIdle()
        assertThat(mode).isEqualTo(CaptureMode.BOTH)
        assertThat(primaryFront).isTrue()

        // Switch camera in PiP mode flips primaryFront instead of no-oping.
        composeTestRule.onNodeWithContentDescription("Switch camera").performClick()
        composeTestRule.waitForIdle()
        assertThat(toggleCalls).isEqualTo(1)
        assertThat(primaryFront).isFalse()

        // Turning PiP off lands on Rear because primaryFront was flipped to false.
        composeTestRule.onNodeWithText("PiP").performClick()
        composeTestRule.waitForIdle()
        assertThat(mode).isEqualTo(CaptureMode.REAR)
    }

    @Test
    fun memoryBubbleDetailClosesOnSystemBack() {
        var selectedBubbleId by mutableStateOf<String?>("bubble_ria")
        var dispatcher: androidx.activity.OnBackPressedDispatcher? = null
        val bubble = com.arun.kith.data.model.MemoryBubble(
            id = "bubble_ria",
            title = "You & Ria",
            isGroup = false,
            participantNames = listOf("You", "Ria"),
            snapCount = 0,
            latestSnapAtEpochMs = null,
            latestCaption = "",
            snaps = emptyList()
        )
        composeTestRule.setContent {
            dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                MemoriesScreen(
                    currentUser = KithUser(
                        uid = "uid_me",
                        displayName = "Me",
                        email = "me@example.com",
                        friendCode = "KITH-4829"
                    ),
                    segment = MemoriesSegment.FRIENDS,
                    friendBubbles = listOf(bubble),
                    groupBubbles = emptyList(),
                    friends = emptyList(),
                    selectedBubbleId = selectedBubbleId,
                    generatedInviteCode = null,
                    appearanceMode = AppearanceMode.DARK,
                    paletteStyle = PaletteStyle.PASTEL_PURPLE,
                    hapticsEnabled = true,
                    isFirebaseConfigured = true,
                    isCheckingUpdate = false,
                    updateStatus = null,
                    onSelectSegment = {},
                    onOpenBubble = { selectedBubbleId = it },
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
                    onExportMemories = {},
                    onSignOut = {}
                )
            }
        }

        composeTestRule.onNodeWithText("You & Ria").assertIsDisplayed()
        composeTestRule.runOnIdle { dispatcher?.onBackPressed() }
        composeTestRule.waitForIdle()
        assertThat(selectedBubbleId).isNull()
    }

    @Test
    fun manageFriendsPasswordSaveIsDisabledWhenBlank() {
        assertThat(com.arun.kith.ui.screens.isFriendPassphraseValid("")).isFalse()
        assertThat(com.arun.kith.ui.screens.isFriendPassphraseValid("   ")).isFalse()
        assertThat(com.arun.kith.ui.screens.isFriendPassphraseValid("secret")).isTrue()
    }

    @Composable
    private fun AuditSurface(content: @Composable () -> Unit) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            content = content
        )
    }

    private fun newRepository(): InMemoryKithRepository {
        return InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )
    }

    private fun samplePhoto(): ByteArray {
        val bitmap = Bitmap.createBitmap(900, 1200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(37, 72, 61))
        canvas.drawRect(0f, 760f, 900f, 1200f, Paint().apply { color = Color.rgb(155, 83, 49) })
        canvas.drawCircle(450f, 500f, 180f, Paint().apply { color = Color.rgb(200, 182, 255) })
        return DualSnapComposer.bitmapToJpegBytes(bitmap)
    }

    private fun sampleSquarePhoto(): ByteArray {
        val bitmap = Bitmap.createBitmap(600, 800, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(63, 112, 153))
        canvas.drawRect(0f, 520f, 600f, 800f, Paint().apply { color = Color.rgb(152, 92, 68) })
        return DualSnapComposer.bitmapToJpegBytes(bitmap)
    }

    private fun capture(name: String, rootView: View? = null) {
        composeTestRule.mainClock.advanceTimeBy(400L)
        ShadowLooper.idleMainLooper()
        val view = currentCapturableView(rootView)
        writeView(name, view)
    }

    private fun captureFrames(
        prefix: String,
        frameCount: Int = 16,
        rootView: View? = null,
        frameMillis: Long = 40L
    ) {
        repeat(frameCount) { index ->
            composeTestRule.mainClock.advanceTimeBy(frameMillis)
            if (ShadowDialog.getLatestDialog()?.isShowing == true) {
                ShadowLooper.idleMainLooper()
            }
            val view = runCatching { currentCapturableView(rootView) }.getOrNull() ?: return@repeat
            writeView("$prefix-${index.toString().padStart(2, '0')}", view)
        }
    }

    private fun currentCapturableView(rootView: View?): View {
        var dialogView = latestDialogView()
        repeat(5) {
            if (dialogView != null && dialogView.width > 0 && dialogView.height > 0) {
                return dialogView!!
            }
            composeTestRule.mainClock.advanceTimeBy(100L)
            dialogView = latestDialogView()
        }
        val view = requireNotNull(dialogView?.takeIf { it.width > 0 } ?: rootView)
        assertThat(view.width).isGreaterThan(0)
        assertThat(view.height).isGreaterThan(0)
        return view
    }

    private fun latestDialogView(): View? {
        return ShadowDialog.getLatestDialog()
            ?.takeIf { it.isShowing }
            ?.window
            ?.decorView
    }

    private fun writeView(name: String, view: View) {
        outputDirectory.mkdirs()
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        FileOutputStream(File(outputDirectory, "$name.png")).use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        }
    }
}
