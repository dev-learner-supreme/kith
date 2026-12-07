package com.arun.kith.ui.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.arun.kith.data.model.CaptionDesign
import com.arun.kith.data.model.PipCorner
import com.arun.kith.data.model.SnapDecodeResult
import com.arun.kith.data.model.SnapMediaType
import com.arun.kith.ui.caption.CaptionLayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun DecryptedMediaView(
    snapId: String,
    decoded: SnapDecodeResult.Ready,
    caption: String,
    captionDesign: CaptionDesign,
    hideOverlays: Boolean,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
    fullBitmapLookup: ((String) -> Bitmap?)? = null,
    onBitmapDecoded: ((String, Bitmap) -> Unit)? = null
) {
    Box(modifier = modifier) {
        if (decoded.mediaType == SnapMediaType.VIDEO_PIP && isActive) {
            Looping3sVideoPlayer(
                snapId = snapId,
                videoBytes = decoded.primaryBytes,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp))
            )
        } else {
            val bitmap = remember(snapId, decoded.primaryBytes) {
                fullBitmapLookup?.invoke(snapId) ?: BitmapFactory.decodeByteArray(
                    decoded.primaryBytes,
                    0,
                    decoded.primaryBytes.size
                )?.also { onBitmapDecoded?.invoke(snapId, it) }
            }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Decrypted snap",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                )
            } else if (decoded.mediaType == SnapMediaType.VIDEO_PIP) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }

        if (
            !hideOverlays &&
            decoded.mediaType == SnapMediaType.VIDEO_PIP &&
            decoded.reactionBytes != null
        ) {
            val reactionBmp = remember(decoded.reactionBytes) {
                BitmapFactory.decodeByteArray(
                    decoded.reactionBytes,
                    0,
                    decoded.reactionBytes.size
                )
            }
            if (reactionBmp != null) {
                Image(
                    bitmap = reactionBmp.asImageBitmap(),
                    contentDescription = "Reaction overlay",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(
                            if (decoded.pipCorner == PipCorner.TOP_LEFT) {
                                Alignment.TopStart
                            } else {
                                Alignment.TopEnd
                            }
                        )
                        .padding(top = 64.dp, start = 12.dp, end = 12.dp)
                        .width(96.dp)
                        .aspectRatio(3f / 4f)
                        .clip(RoundedCornerShape(14.dp))
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                )
            }
        }

        if (caption.isNotBlank()) {
            val captionMediaSize = rememberEncodedImageSize(
                if (decoded.mediaType == SnapMediaType.DUAL_PHOTO) decoded.primaryBytes else null
            )
            FittedMediaBox(
                mediaSize = captionMediaSize,
                modifier = Modifier.fillMaxSize()
            ) {
                CaptionLayer(
                    caption = caption,
                    design = captionDesign,
                    editing = false,
                    editable = false,
                    onStartEditing = {},
                    onDone = {},
                    onCaptionChange = {},
                    onDesignChange = {},
                    onRequestStyle = {},
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
fun Looping3sVideoPlayer(
    snapId: String,
    videoBytes: ByteArray,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tempFile by produceState<File?>(initialValue = null, snapId, videoBytes) {
        value = withContext(Dispatchers.IO) {
            File(context.cacheDir, "play_$snapId.mp4").apply { writeBytes(videoBytes) }
        }
    }
    val file = tempFile
    if (file == null) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    val exoPlayer = remember(file) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(file.toURI().toString()))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer, file) {
        onDispose {
            exoPlayer.release()
            file.delete()
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                player = exoPlayer
            }
        },
        modifier = modifier
    )
}
