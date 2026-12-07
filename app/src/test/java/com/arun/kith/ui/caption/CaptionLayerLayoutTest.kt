package com.arun.kith.ui.caption

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.arun.kith.data.model.CaptionDesign
import com.arun.kith.ui.theme.AppearanceMode
import com.arun.kith.ui.theme.KithTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class CaptionLayerLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun shortGlowCaptionWrapsToContentWidthInsteadOfMaxWidth() {
        var text by mutableStateOf("Hi")
        composeRule.setContent {
            KithTheme(appearanceMode = AppearanceMode.DARK) {
                Box(
                    modifier = Modifier
                        .size(360.dp, 480.dp)
                        .background(Color(0xFF15121E))
                ) {
                    CaptionLayer(
                        caption = text,
                        design = CaptionDesign(glow = true),
                        editing = false,
                        editable = true,
                        onStartEditing = {},
                        onDone = {},
                        onCaptionChange = {},
                        onDesignChange = {},
                        onRequestStyle = {},
                        modifier = Modifier.size(360.dp, 480.dp)
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val shortBounds = composeRule.onNodeWithText("Hi").getUnclippedBoundsInRoot()
        val shortWidthDp = shortBounds.right.value - shortBounds.left.value
        assertThat(shortWidthDp).isLessThan(120f)

        text = "A much longer caption for the pill"
        composeRule.waitForIdle()
        val longBounds = composeRule.onNodeWithText(text).getUnclippedBoundsInRoot()
        val longWidthDp = longBounds.right.value - longBounds.left.value
        assertThat(longWidthDp).isGreaterThan(shortWidthDp + 80f)
    }

    @Test
    fun editingShortCaptionDoesNotStretchToFullMaxWidthAndDoneFiresOnce() {
        var editing by mutableStateOf(true)
        var doneCount = 0
        var hostView: View? = null

        composeRule.setContent {
            hostView = LocalView.current.rootView
            KithTheme(appearanceMode = AppearanceMode.DARK) {
                Box(
                    modifier = Modifier
                        .size(360.dp, 480.dp)
                        .background(Color(0xFF181622))
                ) {
                    CaptionLayer(
                        caption = "Yo",
                        design = CaptionDesign(glow = false),
                        editing = editing,
                        editable = true,
                        onStartEditing = { editing = true },
                        onDone = {
                            doneCount++
                            editing = false
                        },
                        onCaptionChange = {},
                        onDesignChange = {},
                        onRequestStyle = {},
                        modifier = Modifier.size(360.dp, 480.dp)
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val doneBounds = composeRule.onNodeWithText("Done").getUnclippedBoundsInRoot()
        val editCounterBounds = composeRule.onNodeWithText("2/120").getUnclippedBoundsInRoot()
        val toolbarSpanDp = doneBounds.right.value - editCounterBounds.left.value
        // Container maxCaptionWidth is 360 * 0.86 = 309.6dp; wrapped toolbar must stay compact.
        assertThat(toolbarSpanDp).isLessThan(240f)

        saveScreenshot(hostView, "caption_edit_wrap.png")

        composeRule.onNodeWithText("Done").performClick()
        composeRule.waitForIdle()
        assertThat(doneCount).isEqualTo(1)
        assertThat(editing).isFalse()

        val pillBounds = composeRule.onNodeWithText("Yo").getUnclippedBoundsInRoot()
        val finalWidthDp = pillBounds.right.value - pillBounds.left.value
        assertThat(finalWidthDp).isLessThan(90f)

        saveScreenshot(hostView, "caption_done_wrap.png")
    }

    @Test
    fun scaledCaptionRemainsCenteredAtDesignX() {
        var hostView: View? = null
        composeRule.setContent {
            hostView = LocalView.current.rootView
            KithTheme(appearanceMode = AppearanceMode.DARK) {
                Box(
                    modifier = Modifier
                        .size(360.dp, 480.dp)
                        .background(Color(0xFF181622))
                        .testTag("caption-stage")
                ) {
                    CaptionLayer(
                        caption = "Scaled",
                        design = CaptionDesign(x = 0.5f, y = 0.5f, scale = 1.6f),
                        editing = false,
                        editable = true,
                        onStartEditing = {},
                        onDone = {},
                        onCaptionChange = {},
                        onDesignChange = {},
                        onRequestStyle = {},
                        modifier = Modifier.size(360.dp, 480.dp)
                    )
                }
            }
        }
        composeRule.waitForIdle()
        saveScreenshot(hostView, "caption_scaled_center.png")

        val stage = composeRule.onNodeWithTag("caption-stage").getUnclippedBoundsInRoot()
        val text = composeRule.onNodeWithText("Scaled").getUnclippedBoundsInRoot()
        val stageCenterX = (stage.left.value + stage.right.value) / 2f
        val layoutWidth = text.right.value - text.left.value
        val visualCenterX = text.left.value + (layoutWidth * 1.6f) / 2f
        com.google.common.truth.Truth.assertWithMessage(
            "stage=$stage text=$text stageCenter=$stageCenterX visualCenter=$visualCenterX"
        ).that(abs(stageCenterX - visualCenterX)).isLessThan(4f)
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
