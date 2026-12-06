package com.arun.kith.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.media.ExifInterface
import com.arun.kith.data.model.PipCorner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Normalizes camera JPEG rotation/mirroring and composites BeReal-style PiP dual photos
 * with aspect-fill center cropping so neither camera frame is stretched.
 */
object DualSnapComposer {
    private const val MAX_DIM_PX = 1280
    private const val JPEG_QUALITY = 85
    private val PIP_BACKGROUND = 0xFF11111A.toInt()
    private val DEFAULT_PIP_BORDER = 0xFFC8B6FF.toInt()

    fun normalizeJpeg(rawJpeg: ByteArray, mirrorHorizontally: Boolean = false): Bitmap {
        val decoded = BitmapFactory.decodeByteArray(rawJpeg, 0, rawJpeg.size)
            ?: error("Unable to decode camera JPEG")

        val orientation = runCatching {
            ExifInterface(ByteArrayInputStream(rawJpeg)).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val rotationDegrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }

        val matrix = Matrix().apply {
            if (rotationDegrees != 0f) postRotate(rotationDegrees)
            if (mirrorHorizontally) postScale(-1f, 1f)
        }

        val oriented = if (rotationDegrees != 0f || mirrorHorizontally) {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                .also { if (it !== decoded) decoded.recycle() }
        } else {
            decoded
        }

        val longest = max(oriented.width, oriented.height)
        if (longest <= MAX_DIM_PX) return oriented

        val scale = MAX_DIM_PX.toFloat() / longest.toFloat()
        val targetW = (oriented.width * scale).roundToInt().coerceAtLeast(1)
        val targetH = (oriented.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(oriented, targetW, targetH, true).also {
            if (it !== oriented) oriented.recycle()
        }
    }

    fun fitCenterBitmap(src: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        if (src.width == targetWidth && src.height == targetHeight) return src
        val scale = min(
            targetWidth.toFloat() / src.width.toFloat(),
            targetHeight.toFloat() / src.height.toFloat()
        )
        val scaledW = (src.width * scale).roundToInt().coerceAtLeast(1)
        val scaledH = (src.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(src, scaledW, scaledH, true)
        val fitted = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(fitted)
        canvas.drawColor(PIP_BACKGROUND)
        canvas.drawBitmap(
            scaled,
            (targetWidth - scaledW) / 2f,
            (targetHeight - scaledH) / 2f,
            null
        )
        if (scaled !== src) scaled.recycle()
        return fitted
    }

    fun compositeDualPhoto(
        primaryJpeg: ByteArray,
        pipJpeg: ByteArray,
        pipCorner: PipCorner,
        mirrorPrimary: Boolean,
        mirrorPip: Boolean,
        pipBorderColor: Int = DEFAULT_PIP_BORDER
    ): ByteArray {
        val base = normalizeJpeg(primaryJpeg, mirrorPrimary)
        val pipRaw = normalizeJpeg(pipJpeg, mirrorPip)

        val result = base.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(result)

        val pipWidth = (result.width * 0.28f).roundToInt().coerceAtLeast(120)
        val pipHeight = (pipWidth * 4f / 3f).roundToInt()
        val margin = (result.width * 0.04f).roundToInt().coerceAtLeast(16)
        val left = if (pipCorner == PipCorner.TOP_LEFT) margin.toFloat() else (result.width - pipWidth - margin).toFloat()
        val top = margin.toFloat()
        val rect = RectF(left, top, left + pipWidth, top + pipHeight)
        val radius = pipWidth * 0.14f

        val fittedPip = fitCenterBitmap(pipRaw, pipWidth, pipHeight)
        val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        val saveCount = canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawBitmap(fittedPip, left, top, null)
        canvas.restoreToCount(saveCount)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = pipBorderColor
        }
        canvas.drawRoundRect(rect, radius, radius, borderPaint)

        if (fittedPip !== pipRaw) fittedPip.recycle()
        pipRaw.recycle()
        base.recycle()

        return ByteArrayOutputStream().use { out ->
            result.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            result.recycle()
            out.toByteArray()
        }
    }

    fun bitmapToJpegBytes(bitmap: Bitmap): ByteArray {
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            out.toByteArray()
        }
    }
}
