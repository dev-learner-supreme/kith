package com.arun.kith.ui.media

import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize

/**
 * Reads only the pixel size of an encoded image, without allocating the bitmap.
 * Used to keep overlays (captions) inside the part of the frame the photo really
 * occupies when it is letterboxed by [androidx.compose.ui.layout.ContentScale.Fit].
 */
@Composable
fun rememberEncodedImageSize(bytes: ByteArray?): IntSize? = remember(bytes) {
    if (bytes == null || bytes.isEmpty()) {
        null
    } else {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        if (options.outWidth > 0 && options.outHeight > 0) {
            IntSize(options.outWidth, options.outHeight)
        } else {
            null
        }
    }
}

/**
 * Lays its content over the visible rectangle of a Fit-scaled image instead of the
 * whole container, so a caption placed at 80% of the photo stays on the photo and
 * does not drift into the letterbox bars.
 *
 * Falls back to filling the container when the size is unknown (video, decode error).
 */
@Composable
fun FittedMediaBox(
    mediaSize: IntSize?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    BoxWithConstraints(modifier = modifier) {
        val containerWidth = constraints.maxWidth
        val containerHeight = constraints.maxHeight
        val width = mediaSize?.width ?: 0
        val height = mediaSize?.height ?: 0
        val childModifier = if (
            width > 0 &&
            height > 0 &&
            containerWidth > 0 &&
            containerHeight > 0 &&
            containerWidth != Int.MAX_VALUE &&
            containerHeight != Int.MAX_VALUE
        ) {
            val mediaAspect = width.toFloat() / height.toFloat()
            val containerAspect = containerWidth.toFloat() / containerHeight.toFloat()
            if (mediaAspect > containerAspect) {
                Modifier
                    .fillMaxWidth()
                    .height(maxWidth / mediaAspect)
            } else {
                Modifier
                    .fillMaxHeight()
                    .width(maxHeight * mediaAspect)
            }
        } else {
            Modifier.fillMaxSize()
        }
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .then(childModifier),
            content = content
        )
    }
}
