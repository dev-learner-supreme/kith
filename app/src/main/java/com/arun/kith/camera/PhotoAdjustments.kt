package com.arun.kith.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Non-destructive Hue (-180..180 deg) and Exposure (-2..+2 EV) color math shared
 * between Compose live preview and final JPEG encoding on send.
 */
object PhotoAdjustments {
    const val MIN_HUE_DEGREES = -180f
    const val MAX_HUE_DEGREES = 180f
    const val MIN_EXPOSURE_EV = -2f
    const val MAX_EXPOSURE_EV = 2f

    fun isIdentity(hueDegrees: Float, exposureEv: Float): Boolean {
        return abs(hueDegrees) < 0.05f && abs(exposureEv) < 0.01f
    }

    /**
     * Builds a 4x5 row-major ColorMatrix float array (20 floats) combining luma-preserving
     * hue rotation and 2^EV exposure gain, or `null` when both adjustments are effectively 0.
     */
    fun buildColorMatrixValues(hueDegrees: Float, exposureEv: Float): FloatArray? {
        val hue = hueDegrees.coerceIn(MIN_HUE_DEGREES, MAX_HUE_DEGREES)
        val ev = exposureEv.coerceIn(MIN_EXPOSURE_EV, MAX_EXPOSURE_EV)
        if (isIdentity(hue, ev)) return null

        val gain = 2.0.pow(ev.toDouble()).toFloat()
        val rad = Math.toRadians(hue.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()

        // Rec.709 luminance weights matching Android's standard color-matrix hue rotation.
        val lumR = 0.213f
        val lumG = 0.715f
        val lumB = 0.072f

        val r00 = lumR + cosA * (1f - lumR) + sinA * (-lumR)
        val r01 = lumG + cosA * (-lumG) + sinA * (-lumG)
        val r02 = lumB + cosA * (-lumB) + sinA * (1f - lumB)

        val r10 = lumR + cosA * (-lumR) + sinA * 0.143f
        val r11 = lumG + cosA * (1f - lumG) + sinA * 0.140f
        val r12 = lumB + cosA * (-lumB) + sinA * (-0.283f)

        val r20 = lumR + cosA * (-lumR) + sinA * (-(1f - lumR))
        val r21 = lumG + cosA * (-lumG) + sinA * lumG
        val r22 = lumB + cosA * (1f - lumB) + sinA * lumB

        return floatArrayOf(
            r00 * gain, r01 * gain, r02 * gain, 0f, 0f,
            r10 * gain, r11 * gain, r12 * gain, 0f, 0f,
            r20 * gain, r21 * gain, r22 * gain, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    }

    fun applyToJpegBytes(
        jpegBytes: ByteArray,
        hueDegrees: Float,
        exposureEv: Float
    ): ByteArray {
        val values = buildColorMatrixValues(hueDegrees, exposureEv) ?: return jpegBytes
        val source = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
            ?: return jpegBytes
        val output = Bitmap.createBitmap(
            source.width,
            source.height,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix(values))
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        source.recycle()
        return DualSnapComposer.bitmapToJpegBytes(output).also {
            output.recycle()
        }
    }
}
