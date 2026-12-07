package com.arun.kith.camera

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.view.View
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.arun.kith.crypto.InMemoryFriendVault
import com.arun.kith.crypto.KithEnvelopeCrypto
import com.arun.kith.data.model.SnapMediaType
import com.arun.kith.data.repository.InMemoryKithRepository
import com.arun.kith.ui.CameraDraftState
import com.arun.kith.ui.KithViewModel
import com.arun.kith.ui.screens.CameraScreen
import com.arun.kith.ui.screens.exposureGradientColors
import com.arun.kith.ui.screens.hueGradientColors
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
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class PhotoAdjustmentsAndGalleryTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun identityAdjustmentsReturnNullMatrixAndSkipReencode() {
        assertThat(PhotoAdjustments.buildColorMatrixValues(0f, 0f)).isNull()
        val input = byteArrayOf(1, 2, 3, 4)
        assertThat(PhotoAdjustments.applyToJpegBytes(input, 0f, 0f)).isSameInstanceAs(input)
    }

    @Test
    fun exposureAndHueAdjustmentsModifyPixelsDeterministically() {
        val srcBitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(100, 50, 25))
        }
        val jpeg = DualSnapComposer.bitmapToJpegBytes(srcBitmap)
        srcBitmap.recycle()

        // +1 EV should roughly double brightness (100 -> ~200)
        val brighterBytes = PhotoAdjustments.applyToJpegBytes(jpeg, hueDegrees = 0f, exposureEv = 1f)
        val brighter = BitmapFactory.decodeByteArray(brighterBytes, 0, brighterBytes.size)
        val brighterPixel = brighter.getPixel(16, 16)
        brighter.recycle()
        assertThat(Color.red(brighterPixel)).isGreaterThan(170)

        // -1 EV should roughly halve brightness (100 -> ~50)
        val darkerBytes = PhotoAdjustments.applyToJpegBytes(jpeg, hueDegrees = 0f, exposureEv = -1f)
        val darker = BitmapFactory.decodeByteArray(darkerBytes, 0, darkerBytes.size)
        val darkerPixel = darker.getPixel(16, 16)
        darker.recycle()
        assertThat(Color.red(darkerPixel)).isLessThan(70)

        // +120 deg hue rotation shifts a strong red source toward green dominance
        val redBmp = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(220, 20, 20))
        }
        val redJpeg = DualSnapComposer.bitmapToJpegBytes(redBmp)
        redBmp.recycle()
        val rotatedBytes = PhotoAdjustments.applyToJpegBytes(redJpeg, hueDegrees = 120f, exposureEv = 0f)
        val rotated = BitmapFactory.decodeByteArray(rotatedBytes, 0, rotatedBytes.size)
        val rotatedPixel = rotated.getPixel(16, 16)
        rotated.recycle()
        assertThat(Color.green(rotatedPixel)).isGreaterThan(Color.red(rotatedPixel))
    }

    @Test
    fun inSampleSizeAndNormalizeUriScaleDownLargeGalleryPhotos() {
        assertThat(DualSnapComposer.computeInSampleSize(1200, 900, 1280)).isEqualTo(1)
        assertThat(DualSnapComposer.computeInSampleSize(4000, 3000, 1280)).isEqualTo(2)
        assertThat(DualSnapComposer.computeInSampleSize(8000, 6000, 1280)).isEqualTo(4)

        val context = ApplicationProvider.getApplicationContext<Application>()
        val tempFile = File(context.cacheDir, "gallery_large_test.jpg")
        val bigBitmap = Bitmap.createBitmap(2400, 1800, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(40, 110, 180))
        }
        FileOutputStream(tempFile).use { out ->
            bigBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }
        bigBitmap.recycle()

        val normalizedBytes = DualSnapComposer.normalizeUri(context, Uri.fromFile(tempFile))
        tempFile.delete()

        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(normalizedBytes, 0, normalizedBytes.size, opts)
        assertThat(opts.outWidth).isEqualTo(1280)
        assertThat(opts.outHeight).isEqualTo(960)
    }

    @Test
    fun viewModelClampsAdjustmentsAndResetsOnNewCaptureOrDiscard() {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = false
        )
        val viewModel = KithViewModel(repo)

        viewModel.updatePhotoAdjustments(hueDegrees = 250f, exposureEv = -5f)
        assertThat(viewModel.uiState.value.cameraDraft.hueDegrees).isEqualTo(180f)
        assertThat(viewModel.uiState.value.cameraDraft.exposureEv).isEqualTo(-2f)

        viewModel.onMediaCaptured(byteArrayOf(10, 20), null, 0L)
        assertThat(viewModel.uiState.value.cameraDraft.hueDegrees).isEqualTo(0f)
        assertThat(viewModel.uiState.value.cameraDraft.exposureEv).isEqualTo(0f)

        viewModel.updatePhotoAdjustments(hueDegrees = -45f, exposureEv = 0.7f)
        viewModel.discardCapture()
        assertThat(viewModel.uiState.value.cameraDraft.hueDegrees).isEqualTo(0f)
        assertThat(viewModel.uiState.value.cameraDraft.exposureEv).isEqualTo(0f)
    }

    @Test
    fun cameraScreenRendersGalleryButtonAndPostCaptureAdjustSheet() {
        val sampleBmp = Bitmap.createBitmap(240, 320, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(70, 90, 130))
        }
        val sampleJpeg = DualSnapComposer.bitmapToJpegBytes(sampleBmp)
        sampleBmp.recycle()

        var captureModeScreenHost: View? = null
        composeRule.setContent {
            captureModeScreenHost = LocalView.current.rootView
            KithTheme(AppearanceMode.DARK) {
                CameraScreen(
                    draft = CameraDraftState(mediaType = SnapMediaType.DUAL_PHOTO),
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
                    onSend = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Pick photo from gallery").assertIsDisplayed()
        saveScreenshot(captureModeScreenHost, "camera_with_gallery_btn.png")
    }

    @Test
    fun postCaptureShowsAdjustButtonAndOpensHueExposureSheet() {
        val sampleBmp = Bitmap.createBitmap(240, 320, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(70, 90, 130))
        }
        val sampleJpeg = DualSnapComposer.bitmapToJpegBytes(sampleBmp)
        sampleBmp.recycle()

        var hostView: View? = null
        composeRule.setContent {
            hostView = LocalView.current.rootView
            KithTheme(AppearanceMode.DARK) {
                CameraScreen(
                    draft = CameraDraftState(
                        mediaType = SnapMediaType.DUAL_PHOTO,
                        capturedBytes = sampleJpeg,
                        hueDegrees = 35f,
                        exposureEv = 0.5f
                    ),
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
                    onSend = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Adjust photo").assertIsDisplayed()
        saveScreenshot(hostView, "camera_post_capture_adjust.png")

        composeRule.onNodeWithContentDescription("Adjust photo").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Adjust photo").assertIsDisplayed()
        composeRule.onNodeWithText("Hue").assertIsDisplayed()
        composeRule.onNodeWithText("Exposure").assertIsDisplayed()
        composeRule.onNodeWithText("Reset").assertIsDisplayed()

        val sheetView = ShadowDialog.getLatestDialog()?.window?.decorView
        saveScreenshot(sheetView, "camera_adjust_sheet.png")
    }

    @Test
    fun hueGradientCoversTheColourWheelAndExposureRunsBlackToWhite() {
        val hue = hueGradientColors()
        assertThat(hue.size).isAtLeast(7)
        assertThat(hue.distinct().size).isAtLeast(10)

        val first = hue.first()
        val middle = hue[hue.size / 2]
        assertThat(first.green).isGreaterThan(first.red)
        assertThat(first.blue).isGreaterThan(first.red)
        assertThat(middle.red).isGreaterThan(middle.green)
        assertThat(middle.red).isGreaterThan(middle.blue)

        val exposure = exposureGradientColors()
        assertThat(exposure.first().luminance()).isLessThan(0.05f)
        assertThat(exposure.last().luminance()).isGreaterThan(0.95f)
        assertThat(exposure[exposure.size / 2].red).isWithin(0.05f).of(0.5f)
    }

    @Test
    fun adjustSheetSlidersPaintTheGradients() {
        val sampleBmp = Bitmap.createBitmap(240, 320, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(70, 90, 130))
        }
        val sampleJpeg = DualSnapComposer.bitmapToJpegBytes(sampleBmp)
        sampleBmp.recycle()

        composeRule.setContent {
            KithTheme(AppearanceMode.DARK) {
                CameraScreen(
                    draft = CameraDraftState(
                        mediaType = SnapMediaType.DUAL_PHOTO,
                        capturedBytes = sampleJpeg,
                        hueDegrees = 0f,
                        exposureEv = 0.5f
                    ),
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
                    onSend = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Adjust photo").performClick()
        composeRule.waitForIdle()

        val decor = ShadowDialog.getLatestDialog()?.window?.decorView
            ?: error("Adjust sheet dialog missing")
        val bitmap = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        decor.draw(Canvas(bitmap))

        fun sample(tag: String, fraction: Float): Int {
            val bounds = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            val x = (bounds.left + bounds.width * fraction).toInt()
            val y = (bounds.top + bounds.height / 2f).toInt()
            return bitmap.getPixel(x, y)
        }

        val hueLeft = sample("hue-slider", 0.2f)
        val hueRight = sample("hue-slider", 0.8f)
        val hueSpread = maxOf(
            abs(Color.red(hueLeft) - Color.red(hueRight)),
            abs(Color.green(hueLeft) - Color.green(hueRight)),
            abs(Color.blue(hueLeft) - Color.blue(hueRight))
        )
        assertThat(hueSpread).isAtLeast(80)

        val exposureLeft = sample("exposure-slider", 0.15f)
        val exposureRight = sample("exposure-slider", 0.9f)
        val leftLuma = (Color.red(exposureLeft) + Color.green(exposureLeft) + Color.blue(exposureLeft)) / 3
        val rightLuma = (Color.red(exposureRight) + Color.green(exposureRight) + Color.blue(exposureRight)) / 3
        assertThat(leftLuma).isLessThan(80)
        assertThat(rightLuma).isGreaterThan(170)

        bitmap.recycle()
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
