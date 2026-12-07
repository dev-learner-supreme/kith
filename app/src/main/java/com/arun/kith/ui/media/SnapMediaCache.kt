package com.arun.kith.ui.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaDataSource
import android.media.MediaMetadataRetriever
import android.util.LruCache
import com.arun.kith.camera.DualSnapComposer
import com.arun.kith.data.model.SnapDecodeResult
import com.arun.kith.data.model.SnapMediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min

/**
 * Bounded in-memory caches for grid thumbnails and recently opened snaps.
 * Plaintext bitmaps stay strictly in memory (never written unencrypted to disk)
 * and are cleared immediately on sign-out.
 */
class SnapMediaCache {
    private val maxHeapBytes = Runtime.getRuntime().maxMemory().coerceAtLeast(16L * 1024 * 1024)

    private val thumbnailCache = object : LruCache<String, Bitmap>(
        min((maxHeapBytes / 8L).toInt(), 20 * 1024 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount.coerceAtLeast(1)
    }

    private val decodedBundleCache = object : LruCache<String, SnapDecodeResult.Ready>(
        16 * 1024 * 1024
    ) {
        override fun sizeOf(key: String, value: SnapDecodeResult.Ready): Int =
            (value.primaryBytes.size + (value.reactionBytes?.size ?: 0)).coerceAtLeast(1)
    }

    private val fullBitmapCache = object : LruCache<String, Bitmap>(
        min((maxHeapBytes / 8L).toInt(), 24 * 1024 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount.coerceAtLeast(1)
    }

    fun getThumbnail(snapId: String): Bitmap? = thumbnailCache.get(snapId)

    fun putThumbnail(snapId: String, bitmap: Bitmap) {
        thumbnailCache.put(snapId, bitmap)
    }

    fun getDecoded(snapId: String): SnapDecodeResult.Ready? = decodedBundleCache.get(snapId)

    fun putDecoded(snapId: String, ready: SnapDecodeResult.Ready) {
        decodedBundleCache.put(snapId, ready)
    }

    fun getFullBitmap(snapId: String): Bitmap? = fullBitmapCache.get(snapId)

    fun putFullBitmap(snapId: String, bitmap: Bitmap) {
        fullBitmapCache.put(snapId, bitmap)
    }

    suspend fun getOrCreateThumbnail(
        snapId: String,
        decoded: SnapDecodeResult.Ready,
        targetPx: Int = DEFAULT_THUMBNAIL_PX
    ): Bitmap? {
        getThumbnail(snapId)?.let { return it }
        putDecoded(snapId, decoded)
        val generated = withContext(Dispatchers.Default) {
            decodeThumbnailBitmap(decoded, targetPx)
        } ?: return null
        putThumbnail(snapId, generated)
        return generated
    }

    fun clear() {
        thumbnailCache.evictAll()
        decodedBundleCache.evictAll()
        fullBitmapCache.evictAll()
    }

    companion object {
        const val DEFAULT_THUMBNAIL_PX = 360

        fun decodeThumbnailBitmap(
            decoded: SnapDecodeResult.Ready,
            targetPx: Int = DEFAULT_THUMBNAIL_PX
        ): Bitmap? {
            if (decoded.mediaType == SnapMediaType.VIDEO_PIP) {
                extractVideoFrame(decoded.primaryBytes, targetPx)?.let { return it }
                decoded.reactionBytes?.let { bytes ->
                    decodeDownsampledRgb565(bytes, targetPx)?.let { return it }
                }
                return decodeDownsampledRgb565(decoded.primaryBytes, targetPx)
            }
            return decodeDownsampledRgb565(decoded.primaryBytes, targetPx)
        }

        private fun decodeDownsampledRgb565(bytes: ByteArray, targetPx: Int): Bitmap? {
            if (bytes.isEmpty()) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = DualSnapComposer.computeInSampleSize(
                    bounds.outWidth,
                    bounds.outHeight,
                    targetPx
                )
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
            val longest = maxOf(decoded.width, decoded.height)
            if (longest <= targetPx) return decoded
            val scale = targetPx.toFloat() / longest.toFloat()
            val scaledW = (decoded.width * scale).toInt().coerceAtLeast(1)
            val scaledH = (decoded.height * scale).toInt().coerceAtLeast(1)
            return Bitmap.createScaledBitmap(decoded, scaledW, scaledH, true).also {
                if (it !== decoded) decoded.recycle()
            }
        }

        private fun extractVideoFrame(videoBytes: ByteArray, targetPx: Int): Bitmap? {
            if (videoBytes.isEmpty()) return null
            val retriever = MediaMetadataRetriever()
            return try {
                val dataSource = object : MediaDataSource() {
                    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
                        if (position >= videoBytes.size) return -1
                        val available = (videoBytes.size - position.toInt()).coerceAtMost(size)
                        System.arraycopy(videoBytes, position.toInt(), buffer, offset, available)
                        return available
                    }

                    override fun getSize(): Long = videoBytes.size.toLong()
                    override fun close() {}
                }
                retriever.setDataSource(dataSource)
                retriever.getScaledFrameAtTime(
                    0L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    targetPx,
                    targetPx
                ) ?: retriever.getFrameAtTime(0L)
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
    }
}
