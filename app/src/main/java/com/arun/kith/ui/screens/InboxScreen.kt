package com.arun.kith.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.arun.kith.data.model.CaptionDesign
import com.arun.kith.data.model.KithDomainRules
import com.arun.kith.data.model.KithReactions
import com.arun.kith.data.model.KithUser
import com.arun.kith.data.model.PipCorner
import com.arun.kith.data.model.SnapDecodeResult
import com.arun.kith.data.model.SnapItem
import com.arun.kith.data.model.SnapMediaType
import com.arun.kith.ui.caption.CaptionLayer
import com.arun.kith.ui.media.FittedMediaBox
import com.arun.kith.ui.media.rememberEncodedImageSize
import com.arun.kith.ui.rememberKithHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun InboxScreen(
    currentUser: KithUser,
    snaps: List<SnapItem>,
    activeSnapId: String?,
    activeSnapDecode: SnapDecodeResult?,
    isDecodingSnap: Boolean,
    onOpenSnap: (String) -> Unit,
    onCloseSnap: () -> Unit,
    onRetryDecrypt: (String) -> Unit,
    onSnapBack: (friendUid: String, preloadedCaption: String?) -> Unit,
    onSetReaction: (snapId: String, badge: String?) -> Unit,
    onFindFriends: () -> Unit = {}
) {
    val incomingSnaps = snaps.filter { it.senderUid != currentUser.uid }
    val activeSnap = snaps.firstOrNull { it.id == activeSnapId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Inbox",
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = "Moments shared directly with you or your groups. No chat threads.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (incomingSnaps.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("No snaps waiting", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Open the Camera tab to send a dual photo or 3s clip.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onFindFriends,
                        modifier = Modifier.height(44.dp)
                    ) {
                        Text("Find friends")
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(incomingSnaps, key = { it.id }) { snap ->
                    SnapInboxCard(
                        snap = snap,
                        onClick = { onOpenSnap(snap.id) }
                    )
                }
            }
        }
    }

    if (activeSnap != null) {
        SnapViewerDialog(
            snap = activeSnap,
            isOwnSnap = activeSnap.senderUid == currentUser.uid,
            decodeResult = activeSnapDecode,
            isDecoding = isDecodingSnap,
            onDismiss = onCloseSnap,
            onRetryDecrypt = onRetryDecrypt,
            onSnapBack = { preloadedEmoji ->
                onSnapBack(activeSnap.senderUid, preloadedEmoji)
            },
            onSelectReaction = { badge -> onSetReaction(activeSnap.id, badge) }
        )
    }
}

@Composable
private fun SnapInboxCard(
    snap: SnapItem,
    onClick: () -> Unit
) {
    val haptics = rememberKithHaptics()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                haptics.selection()
                onClick()
            },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (!snap.viewedByMe) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.size(46.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = snap.senderName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                if (!snap.viewedByMe) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = snap.senderName,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (snap.groupName != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = snap.groupName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = KithDomainRules.formatHumanDate(snap.createdAtEpochMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (snap.caption.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = snap.caption,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            val reactionEmoji = KithReactions.displaySymbol(snap.reactionBadge)
            if (reactionEmoji != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = reactionEmoji,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (snap.mediaType == SnapMediaType.VIDEO_PIP) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "%.1fs".format(snap.durationMs / 1000f),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    } else {
                        Text(
                            text = "Dual",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SnapViewerDialog(
    snap: SnapItem,
    isOwnSnap: Boolean,
    decodeResult: SnapDecodeResult?,
    isDecoding: Boolean,
    onDismiss: () -> Unit,
    onRetryDecrypt: (String) -> Unit,
    onSnapBack: (preloadedEmoji: String?) -> Unit,
    onSelectReaction: (String?) -> Unit
) {
    var hideOverlays by remember { mutableStateOf(false) }
    var passphrasePrompt by remember { mutableStateOf("") }
    val haptics = rememberKithHaptics()
    val reactionOptions = KithReactions.curated
    val selectedReaction = KithReactions.displaySymbol(snap.reactionBadge)
    val displayCaption = (decodeResult as? SnapDecodeResult.Ready)?.caption
        ?.takeIf { it.isNotBlank() }
        ?: snap.caption
    val captionDesign = (decodeResult as? SnapDecodeResult.Ready)?.captionDesign
        ?: snap.captionDesign

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = { hideOverlays = true },
                        onPress = {
                            tryAwaitRelease()
                            hideOverlays = false
                        }
                    )
                },
            color = Color(0xFF0A0C0E),
            contentColor = Color.White
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding()
                    .padding(16.dp)
            ) {
                // Decrypted content layer
                when {
                    isDecoding -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Downloading & decrypting from Drive...")
                        }
                    }
                    decodeResult is SnapDecodeResult.PassphraseRequired -> {
                        Card(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Enter password from ${snap.senderName}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Saved locally in Android Keystore once verified.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = passphrasePrompt,
                                    onValueChange = { passphrasePrompt = it },
                                    singleLine = true,
                                    label = { Text("Friend password") },
                                    modifier = Modifier.fillMaxWidth(),
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                                )
                                Button(
                                    onClick = { onRetryDecrypt(passphrasePrompt) },
                                    enabled = passphrasePrompt.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("Decrypt Snap")
                                }
                            }
                        }
                    }
                    decodeResult is SnapDecodeResult.Error -> {
                        Text(
                            text = decodeResult.message,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    decodeResult is SnapDecodeResult.Ready -> {
                        DecryptedMediaView(
                            snapId = snap.id,
                            decoded = decodeResult,
                            caption = displayCaption,
                            captionDesign = captionDesign,
                            hideOverlays = hideOverlays,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                if (!hideOverlays) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = snap.senderName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = KithDomainRules.formatHumanDate(snap.createdAtEpochMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isOwnSnap && selectedReaction != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                Text(
                                    text = selectedReaction,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close")
                        }
                    }

                    if (!isOwnSnap) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                reactionOptions.forEach { option ->
                                    val selected = KithReactions.matches(snap.reactionBadge, option)
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            haptics.selection()
                                            onSelectReaction(if (selected) null else option.symbol)
                                        },
                                        label = {
                                            Text(
                                                text = option.symbol,
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                        },
                                        modifier = Modifier.semantics {
                                            contentDescription = option.label
                                        }
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    haptics.selection()
                                    onSnapBack(selectedReaction)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Snap Back to ${snap.senderName}")
                                if (selectedReaction != null) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = selectedReaction,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DecryptedMediaView(
    snapId: String,
    decoded: SnapDecodeResult.Ready,
    caption: String,
    captionDesign: CaptionDesign,
    hideOverlays: Boolean,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        if (decoded.mediaType == SnapMediaType.VIDEO_PIP) {
            Looping3sVideoPlayer(
                snapId = snapId,
                videoBytes = decoded.primaryBytes,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp))
            )
        } else {
            val bitmap = remember(decoded.primaryBytes) {
                BitmapFactory.decodeByteArray(decoded.primaryBytes, 0, decoded.primaryBytes.size)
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
            }
        }

        if (
            !hideOverlays &&
            decoded.mediaType == SnapMediaType.VIDEO_PIP &&
            decoded.reactionBytes != null
        ) {
            val reactionBmp = remember(decoded.reactionBytes) {
                BitmapFactory.decodeByteArray(decoded.reactionBytes, 0, decoded.reactionBytes.size)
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
private fun Looping3sVideoPlayer(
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
