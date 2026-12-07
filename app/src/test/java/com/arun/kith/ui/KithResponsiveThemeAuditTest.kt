package com.arun.kith.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arun.kith.KithRoot
import com.arun.kith.crypto.InMemoryFriendVault
import com.arun.kith.crypto.KithEnvelopeCrypto
import com.arun.kith.data.model.AuthState
import com.arun.kith.data.repository.InMemoryKithRepository
import com.arun.kith.camera.DualSnapComposer
import com.arun.kith.data.model.SnapMediaType
import com.arun.kith.ui.screens.AuthGateScreen
import com.arun.kith.ui.screens.CameraScreen
import com.arun.kith.ui.screens.PhotoAdjustSheet
import com.arun.kith.ui.theme.AppearanceMode
import com.arun.kith.ui.theme.KithTheme
import com.arun.kith.ui.theme.PaletteStyle
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KithResponsiveThemeAuditTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val outputDirectory =
        File(System.getProperty("user.home"), "Pictures/robolectric/kith-responsive-20261206")

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h568dp-mdpi")
    fun compactPhone_layoutStaysUsable() {
        auditPhone("compact-320x568", compact = true)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h568dp-mdpi")
    fun compactPhone_authScreensRemainCentered() {
        var authState by mutableStateOf<AuthState>(AuthState.SignedOut)
        var hostView: View? = null
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithTheme(AppearanceMode.LIGHT, PaletteStyle.PASTEL_PURPLE) {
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
        capture("compact-320x568-auth-signed-out", hostView)
        composeTestRule.runOnUiThread {
            authState = AuthState.InviteRequired("friend@example.com")
        }
        composeTestRule.waitForIdle()
        capture("compact-320x568-auth-invite", hostView)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h640dp-mdpi")
    fun standardPhone_layoutStaysUsable() {
        auditPhone("standard-360x640", compact = false)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w412dp-h915dp-mdpi")
    fun tallPhone_layoutStaysUsable() {
        auditPhone("tall-412x915", compact = false)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
    fun lavenderLightAndDark_screenshots() {
        val repo = newRepository()
        var appearance by mutableStateOf(AppearanceMode.LIGHT)
        var hostView: View? = null
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(
                repository = repo,
                forcedAppearanceMode = appearance,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE
            )
        }
        composeTestRule.onNodeWithText("Memories").performClick()
        capture("lavender-light-memories", hostView)
        composeTestRule.onNodeWithText("Camera").performClick()
        capture("lavender-light-camera", hostView)

        composeTestRule.runOnUiThread { appearance = AppearanceMode.DARK }
        composeTestRule.waitForIdle()
        capture("lavender-dark-camera", hostView)
        composeTestRule.onNodeWithText("Memories").performClick()
        capture("lavender-dark-memories", hostView)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
    fun authGateAcrossAppearanceModes() {
        var mode by mutableStateOf(AppearanceMode.SYSTEM)
        var hostView: View? = null
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithTheme(mode, PaletteStyle.PASTEL_PURPLE) {
                AuthGateScreen(
                    authState = AuthState.SignedOut,
                    isFirebaseConfigured = true,
                    statusMessage = null,
                    onGoogleIdToken = {},
                    onRedeemInviteCode = {},
                    onRetry = {},
                    onSignOut = {}
                )
            }
        }
        capture("theme-system-auth", hostView)

        composeTestRule.runOnUiThread { mode = AppearanceMode.LIGHT }
        composeTestRule.waitForIdle()
        capture("theme-light-auth", hostView)

        composeTestRule.runOnUiThread { mode = AppearanceMode.DARK }
        composeTestRule.waitForIdle()
        capture("theme-dark-auth", hostView)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
    fun captionEditBarAcrossAppearanceModes() {
        val bmp = Bitmap.createBitmap(240, 320, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(96, 128, 112))
        }
        val photo = DualSnapComposer.bitmapToJpegBytes(bmp)
        bmp.recycle()
        var mode by mutableStateOf(AppearanceMode.SYSTEM)
        var hostView: View? = null
        val draft = CameraDraftState(
            mediaType = SnapMediaType.DUAL_PHOTO,
            capturedBytes = photo,
            caption = "Screenshots sharing works!"
        )
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithTheme(mode, PaletteStyle.PASTEL_PURPLE) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                CameraScreen(
                    draft = draft,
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
                    forcedCaptionEditing = true
                )
                }
            }
        }
        composeTestRule.waitForIdle()
        capture("theme-system-caption-bar", hostView)

        composeTestRule.runOnUiThread { mode = AppearanceMode.LIGHT }
        composeTestRule.waitForIdle()
        capture("theme-light-caption-bar", hostView)

        composeTestRule.runOnUiThread { mode = AppearanceMode.DARK }
        composeTestRule.waitForIdle()
        capture("theme-dark-caption-bar", hostView)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
    fun adjustSheetAcrossAppearanceModes() {
        var mode by mutableStateOf(AppearanceMode.SYSTEM)
        composeTestRule.setContent {
            KithTheme(mode, PaletteStyle.PASTEL_PURPLE) {
                PhotoAdjustSheet(
                    hueDegrees = 35f,
                    exposureEv = 0.5f,
                    onUpdate = { _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        captureSheet("theme-system-adjust-sheet")

        composeTestRule.runOnUiThread { mode = AppearanceMode.LIGHT }
        composeTestRule.waitForIdle()
        captureSheet("theme-light-adjust-sheet")

        composeTestRule.runOnUiThread { mode = AppearanceMode.DARK }
        composeTestRule.waitForIdle()
        captureSheet("theme-dark-adjust-sheet")
    }

    private fun captureSheet(name: String) {
        val view = ShadowDialog.getLatestDialog()?.window?.decorView
        capture(name, view)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
    fun dynamicLightAndDark_screenshots() {
        val repo = newRepository()
        var appearance by mutableStateOf(AppearanceMode.LIGHT)
        var hostView: View? = null
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(
                repository = repo,
                forcedAppearanceMode = appearance,
                forcedPaletteStyle = PaletteStyle.DYNAMIC
            )
        }
        composeTestRule.onNodeWithText("Memories").performClick()
        capture("dynamic-light-memories", hostView)
        composeTestRule.onNodeWithText("Camera").performClick()
        capture("dynamic-light-camera", hostView)

        composeTestRule.runOnUiThread { appearance = AppearanceMode.DARK }
        composeTestRule.waitForIdle()
        capture("dynamic-dark-camera", hostView)
        composeTestRule.onNodeWithText("Memories").performClick()
        capture("dynamic-dark-memories", hostView)
    }

    private fun auditPhone(name: String, compact: Boolean) {
        var hostView: View? = null
        composeTestRule.setContent {
            hostView = LocalView.current.rootView
            KithRoot(
                repository = newRepository(),
                forcedAppearanceMode = AppearanceMode.DARK,
                forcedPaletteStyle = PaletteStyle.PASTEL_PURPLE
            )
        }

        composeTestRule.onNodeWithText("Camera access needed").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Capture").assertIsDisplayed()
        composeTestRule.onNodeWithText("Inbox").assertIsDisplayed()
        capture("$name-camera", hostView)

        composeTestRule.onNodeWithText("Inbox").performClick()
        capture("$name-inbox", hostView)

        composeTestRule.onNodeWithText("Memories").performClick()
        capture("$name-memories", hostView)

        composeTestRule.onNodeWithContentDescription("Settings and Updates").performClick()
        composeTestRule.onNodeWithText("Appearance").assertIsDisplayed()
        capture("$name-settings", hostView)
        if (compact) {
            composeTestRule.onNodeWithText("Sign Out").assertExists()
        }
    }

    private fun newRepository(): InMemoryKithRepository {
        return InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )
    }

    private fun capture(name: String, rootView: View?) {
        composeTestRule.mainClock.advanceTimeBy(400L)
        ShadowLooper.idleMainLooper()
        val dialogView = ShadowDialog.getLatestDialog()
            ?.takeIf { it.isShowing }
            ?.window
            ?.decorView
        val view = requireNotNull(dialogView?.takeIf { it.width > 0 } ?: rootView)
        assertThat(view.width).isGreaterThan(0)
        assertThat(view.height).isGreaterThan(0)

        outputDirectory.mkdirs()
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        FileOutputStream(File(outputDirectory, "$name.png")).use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        }
    }
}
