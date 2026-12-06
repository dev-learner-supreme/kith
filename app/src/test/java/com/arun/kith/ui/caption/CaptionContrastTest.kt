package com.arun.kith.ui.caption

import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CaptionContrastTest {

    @Test
    fun darkCaptionTextGetsALightPill() {
        val pill = captionPillColor(Color(0xFF111111), editing = false)

        assertThat(pill.red).isEqualTo(1f)
        assertThat(pill.green).isEqualTo(1f)
        assertThat(pill.blue).isEqualTo(1f)
        assertThat(pill.alpha).isWithin(0.01f).of(0.86f)
    }

    @Test
    fun lightCaptionTextKeepsTheDarkPill() {
        val pill = captionPillColor(Color.White, editing = false)

        assertThat(pill.red).isEqualTo(0f)
        assertThat(pill.alpha).isWithin(0.01f).of(0.58f)
    }

    @Test
    fun editingUsesTheSameContrastRuleButStronger() {
        val editingPill = captionPillColor(Color.Black, editing = true)

        assertThat(editingPill.red).isEqualTo(1f)
        assertThat(editingPill.alpha).isWithin(0.01f).of(0.92f)
    }

    @Test
    fun chromeContrastsWithThePill() {
        assertThat(captionChromeColor(Color(0xFF111111))).isEqualTo(Color(0xFF1A1A1A))
        assertThat(captionChromeColor(Color.White)).isEqualTo(Color.White)
    }

    @Test
    fun mediumTonesUseTheDarkPill() {
        val pill = captionPillColor(Color(0xFFBBBBBB), editing = false)

        assertThat(pill.red).isEqualTo(0f)
    }
}
