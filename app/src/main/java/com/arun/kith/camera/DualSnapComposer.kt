package com.arun.kith.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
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

        val oriented = applyOrientationAndScale(decoded, orientation, mirrorHorizontally)
        return scaleDownIfNeeded(oriented)
    }

    /**
     * Reads a single gallery image Uri without decoding a full high-megapixel bitmap into RAM:
     * reads EXIF orientation first, downsamples via power-of-2 `inSampleSize`, normalizes
     * orientation, caps longest edge at [MAX_DIM_PX], and compresses to JPEG bytes.
     */
    fun normalizeUri(context: Context, uri: Uri): ByteArray {
        val resolver = context.contentResolver
        val orientation = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val opened = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
            true
        } ?: false
        if (!opened) error("Unable to open selected photo")

        val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIM_PX)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: error("Unable to decode selected photo")

        val oriented = applyOrientationAndScale(decoded, orientation, mirrorHorizontally = false)
        val scaled = scaleDownIfNeeded(oriented)
        return bitmapToJpegBytes(scaled).also {
            scaled.recycle()
        }
    }

    internal fun computeInSampleSize(rawWidth: Int, rawHeight: Int, maxDimPx: Int): Int {
        if (rawWidth <= 0 || rawHeight <= 0 || maxDimPx <= 0) return 1
        var sample = 1
        var longest = max(rawWidth, rawHeight)
        while (longest / 2 >= maxDimPx) {
            sample *= 2
            longest /= 2
        }
        return sample
    }

    private fun applyOrientationAndScale(
        decoded: Bitmap,
        orientation: Int,
        mirrorHorizontally: Boolean
    ): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.postRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        }
        if (mirrorHorizontally) {
            matrix.postScale(-1f, 1f)
        }
        if (matrix.isIdentity) return decoded
        return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            .also { if (it !== decoded) decoded.recycle() }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= MAX_DIM_PX) return bitmap

        val scale = MAX_DIM_PX.toFloat() / longest.toFloat()
        val targetW = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val targetH = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true).also {
            if (it !== bitmap) bitmap.recycle()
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
