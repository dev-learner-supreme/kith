package com.arun.kith.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arun.kith.KithRoot
import com.arun.kith.camera.DualSnapComposer
import com.arun.kith.crypto.InMemoryFriendVault
import com.arun.kith.crypto.KithEnvelopeCrypto
import com.arun.kith.data.model.PipCorner
import com.arun.kith.data.model.SnapMediaType
import com.arun.kith.data.repository.InMemoryKithRepository
import com.arun.kith.ui.screens.CameraScreen
import com.arun.kith.ui.theme.AppearanceMode
import com.arun.kith.ui.theme.KithTheme
import com.arun.kith.ui.theme.PaletteStyle
import com.arun.kith.ui.theme.ThemePreferences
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
class KithUiScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun renderAllTabs_andArchiveScreenshots() {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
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
        composeTestRule.waitForIdle()

        // Default landing tab: Camera
        composeTestRule.onNodeWithText("Dual Photo").assertIsDisplayed()
        composeTestRule.onNodeWithText("3s Video").assertIsDisplayed()
        captureScreenshot(hostView, "01-camera-tab.png")

        // Switch to Inbox tab
        composeTestRule.onNodeWithText("Inbox").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Evening tea on the terrace").assertIsDisplayed()
        captureScreenshot(hostView, "02-inbox-tab.png")

        // Switch to Memories tab (Friends bubbles) in Lavender Dark
        composeTestRule.onNodeWithText("Memories").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("You & Ria").assertIsDisplayed()
        composeTestRule.onNodeWithText("You & Sam").assertIsDisplayed()
        captureScreenshot(hostView, "03-memories-friends.png")

        // Switch to Groups segment inside Memories
        composeTestRule.onNodeWithText("Groups (1)").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Weekend Crew").assertIsDisplayed()
        captureScreenshot(hostView, "04-memories-groups.png")
    }

    @Test
    fun lightPastelPurpleAndAppearanceSettings_renderCleanly() {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )
        var hostView: View? = null

        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(repository = repo)
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Memories").performClick()
        composeTestRule.waitForIdle()

        // Open Settings and switch to Light + Lavender
        composeTestRule.onNodeWithContentDescription("Settings and Updates").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Appearance").assertIsDisplayed()
        composeTestRule.onNodeWithText("Lavender").assertIsDisplayed()
        composeTestRule.onNodeWithText("Dynamic").assertIsDisplayed()
        composeTestRule.onNodeWithText("Haptics").assertIsDisplayed()

        composeTestRule.onNodeWithText("Light").performClick()
        composeTestRule.waitForIdle()
        captureScreenshot(hostView, "05-settings-appearance-light.png")

        // Verify Light Lavender Memories screen renders cleanly
        composeTestRule.onNodeWithText("You & Ria").assertIsDisplayed()
    }

    @Test
    fun lightPastelPurpleMemories_screenshot() {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )
        var hostView: View? = null

        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.LIGHT,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Memories").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("You & Ria").assertIsDisplayed()
        captureScreenshot(hostView, "06-memories-pastel-light.png")
    }

    @Test
    fun dualSnapComposer_compositesAndCropsFrontAndBackJpegs() {
        val rear = Bitmap.createBitmap(800, 1000, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.BLUE)
        }
        // Wide landscape front frame should center-crop cleanly into 3:4 PiP without squishing
        val front = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.GREEN)
        }
        val rearBytes = DualSnapComposer.bitmapToJpegBytes(rear)
        val frontBytes = DualSnapComposer.bitmapToJpegBytes(front)

        val composited = DualSnapComposer.compositeDualPhoto(
            primaryJpeg = rearBytes,
            pipJpeg = frontBytes,
            pipCorner = PipCorner.TOP_LEFT,
            mirrorPrimary = false,
            mirrorPip = true
        )
        assertThat(composited.size).isGreaterThan(1000)
        val decoded = android.graphics.BitmapFactory.decodeByteArray(composited, 0, composited.size)
        assertThat(decoded.width).isEqualTo(800)
        assertThat(decoded.height).isEqualTo(1000)
    }

    @Test
    fun dualSnapComposer_fitsTallPipWithoutClippingTopOrBottom() {
        val tallPip = Bitmap.createBitmap(100, 300, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(tallPip)
        canvas.drawColor(android.graphics.Color.RED)
        canvas.drawRect(0f, 100f, 100f, 200f, android.graphics.Paint().apply {
            color = android.graphics.Color.GREEN
        })
        canvas.drawRect(0f, 200f, 100f, 300f, android.graphics.Paint().apply {
            color = android.graphics.Color.BLUE
        })

        val fitted = DualSnapComposer.fitCenterBitmap(tallPip, 100, 100)

        assertThat(fitted.getPixel(50, 2)).isEqualTo(android.graphics.Color.RED)
        assertThat(fitted.getPixel(50, 50)).isEqualTo(android.graphics.Color.GREEN)
        assertThat(fitted.getPixel(50, 97)).isEqualTo(android.graphics.Color.BLUE)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h640dp-mdpi")
    fun recipientSheet_sendActionRemainsVisibleOnSmallScreen() {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )
        var hostView: View? = null
        val friends = repo.friends.value
        val groups = repo.groups.value

        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithTheme(
                appearanceMode = AppearanceMode.DARK,
                paletteStyle = PaletteStyle.PASTEL_PURPLE
            ) {
                CameraScreen(
                    draft = CameraDraftState(capturedBytes = byteArrayOf(1)),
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
        composeTestRule.onNodeWithText("Send To").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Share With").assertIsDisplayed()
        captureScreenshot(hostView, "07-recipient-sheet-small-screen.png")

        composeTestRule.onNodeWithText("Encrypt & Send to Drive").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h640dp-mdpi")
    fun smallScreenCamera_controlsAndCaptureErrorStayReachable() {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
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
        composeTestRule.onNodeWithText("Enable Camera").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Capture").assertIsDisplayed()
        composeTestRule.onNodeWithText("Inbox").assertIsDisplayed()
        captureScreenshot(hostView, "08-camera-small-screen.png")

        composeTestRule.onNodeWithContentDescription("Capture").performClick()
        composeTestRule.onNodeWithText(
            "Enable camera access and wait for the viewfinder before taking a photo."
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText("Retake").assertDoesNotExist()
    }

    @Test
    fun sendWithoutCapture_showsErrorInsteadOfCreatingPlaceholderMedia() {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )
        val viewModel = KithViewModel(repo)
        val snapCount = repo.snaps.value.size

        viewModel.sendCapturedSnap(listOf("uid_ria"), null)

        assertThat(repo.snaps.value).hasSize(snapCount)
        assertThat(viewModel.uiState.value.statusMessage)
            .isEqualTo("Capture a photo or video before sending.")
    }

    @Test
    fun captionTyping_preservesSpacesForTheNextWord() {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )
        val viewModel = KithViewModel(repo)

        viewModel.updateCaption("looking ")
        assertThat(viewModel.uiState.value.cameraDraft.caption).isEqualTo("looking ")

        viewModel.updateCaption("looking good ")
        assertThat(viewModel.uiState.value.cameraDraft.caption).isEqualTo("looking good ")
    }

    @Test
    fun mediaTypeChangeAfterCapture_doesNotRelabelCapturedBytes() {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )
        val viewModel = KithViewModel(repo)
        val photoBytes = byteArrayOf(1, 2, 3)
        viewModel.onMediaCaptured(photoBytes, null, 0L)

        viewModel.setMediaType(SnapMediaType.VIDEO_PIP)

        assertThat(viewModel.uiState.value.cameraDraft.mediaType).isEqualTo(SnapMediaType.DUAL_PHOTO)
        assertThat(viewModel.uiState.value.cameraDraft.capturedBytes).isEqualTo(photoBytes)
    }

    @Test
    fun themePreferences_hapticsChoicePersistsAcrossInstances() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = ThemePreferences(ctx)
        val original = prefs.loadHapticsEnabled()
        try {
            prefs.saveHapticsEnabled(false)
            assertThat(ThemePreferences(ctx).loadHapticsEnabled()).isFalse()

            prefs.saveHapticsEnabled(true)
            assertThat(ThemePreferences(ctx).loadHapticsEnabled()).isTrue()
        } finally {
            prefs.saveHapticsEnabled(original)
        }
    }

    @Test
    fun driveConnectionPrefs_persistsAcrossInstances() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = com.arun.kith.data.drive.DriveConnectionPrefs(ctx)
        assertThat(prefs.isDriveConnected("uid_test")).isFalse()

        prefs.saveConnected("uid_test", "folder_abc")
        val reloaded = com.arun.kith.data.drive.DriveConnectionPrefs(ctx)
        assertThat(reloaded.isDriveConnected("uid_test")).isTrue()
        assertThat(reloaded.getDriveFolderId("uid_test")).isEqualTo("folder_abc")

        reloaded.clearConnected("uid_test")
        assertThat(com.arun.kith.data.drive.DriveConnectionPrefs(ctx).isDriveConnected("uid_test")).isFalse()
    }

    private fun captureScreenshot(rootView: View?, fileName: String) {
        composeTestRule.waitForIdle()
        val dialogView = ShadowDialog.getLatestDialog()
            ?.takeIf { it.isShowing }
            ?.window
            ?.decorView
        val view = requireNotNull(dialogView ?: rootView) { "Missing screenshot host for $fileName" }
        assertThat(view.width).isGreaterThan(0)
        assertThat(view.height).isGreaterThan(0)

        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        view.draw(canvas)

        val dir = File(System.getProperty("user.home"), "Pictures/robolectric/kith-init").apply {
            mkdirs()
        }
        FileOutputStream(File(dir, fileName)).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }
}
