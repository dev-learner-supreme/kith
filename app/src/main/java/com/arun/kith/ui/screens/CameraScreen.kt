package com.arun.kith.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.camera.core.ConcurrentCamera
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VerticalAlignCenter
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.arun.kith.camera.DualSnapComposer
import com.arun.kith.camera.PhotoAdjustments
import com.arun.kith.data.model.CaptionDesign
import com.arun.kith.data.model.Friend
import com.arun.kith.data.model.FriendGroup
import com.arun.kith.data.model.KithDomainRules
import com.arun.kith.data.model.PipCorner
import com.arun.kith.data.model.SnapMediaType
import com.arun.kith.data.prefs.CaptureMode
import com.arun.kith.ui.CameraDraftState
import com.arun.kith.ui.KithMotion
import com.arun.kith.ui.media.FittedMediaBox
import com.arun.kith.ui.media.rememberEncodedImageSize
import com.arun.kith.ui.caption.CaptionEditBar
import com.arun.kith.ui.caption.CaptionLayer
import com.arun.kith.ui.caption.CaptionStyleSheet
import com.arun.kith.ui.rememberKithHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlin.coroutines.resumeWithException

internal fun capturingProgressLabel(
    captureMode: CaptureMode,
    effectivePrimaryFront: Boolean
): String = when (captureMode) {
    CaptureMode.BOTH -> "Capturing front & rear..."
    CaptureMode.FRONT -> "Capturing front..."
    CaptureMode.REAR -> if (effectivePrimaryFront) "Capturing front..." else "Capturing rear..."
}

internal fun focusRingTopLeftPx(
    tapX: Float,
    tapY: Float,
    widthPx: Int,
    heightPx: Int,
    ringSizePx: Float
): Pair<Int, Int> {
    if (!tapX.isFinite() || !tapY.isFinite() || widthPx <= 0 || heightPx <= 0) {
        return 0 to 0
    }
    val half = ringSizePx / 2f
    val maxX = (widthPx - ringSizePx).coerceAtLeast(0f)
    val maxY = (heightPx - ringSizePx).coerceAtLeast(0f)
    val left = (tapX - half).coerceIn(0f, maxX).roundToInt()
    val top = (tapY - half).coerceIn(0f, maxY).roundToInt()
    return left to top
}

internal fun buildTapFocusAction(
    previewView: PreviewView,
    x: Float,
    y: Float
): FocusMeteringAction {
    val point = previewView.meteringPointFactory.createPoint(x, y)
    // Focus-only action (FLAG_AF) without AE/AWB so exposure stays untouched.
    return FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
        .setAutoCancelDuration(3, TimeUnit.SECONDS)
        .build()
}

private data class FocusRingState(
    val x: Float,
    val y: Float,
    val id: Long
)

internal fun supportsFrontBackConcurrent(cameraPairs: List<List<Int>>): Boolean {
    return cameraPairs.any { lenses ->
        CameraSelector.LENS_FACING_BACK in lenses && CameraSelector.LENS_FACING_FRONT in lenses
    }
}

internal fun createCameraPreview(context: Context): PreviewView {
    return PreviewView(context).apply {
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        scaleType = PreviewView.ScaleType.FIT_CENTER
    }
}

private class CameraControllerHolder {
    var cameraProvider: ProcessCameraProvider? = null
    var primaryImageCapture: ImageCapture? = null
    var pipImageCapture: ImageCapture? = null
    var videoCapture: VideoCapture<Recorder>? = null
    var primaryPreviewView: PreviewView? = null
    var pipPreviewView: PreviewView? = null
    var isConcurrentBound: Boolean = false
    var cameras: List<Camera> = emptyList()
    var primaryCamera: Camera? = null
    var linearZoom: Float = 0f

    fun updateZoom(value: Float) {
        linearZoom = value.coerceIn(0f, 1f)
        applyZoom()
    }

    fun applyZoom() {
        cameras.forEach { camera ->
            runCatching { camera.cameraControl.setLinearZoom(linearZoom) }
        }
    }

    fun focusAt(x: Float, y: Float): Boolean {
        val camera = primaryCamera ?: return false
        val previewView = primaryPreviewView ?: return false
        val action = buildTapFocusAction(previewView, x, y)
        return runCatching {
            camera.cameraControl.startFocusAndMetering(action)
            true
        }.getOrDefault(false)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraScreen(
    draft: CameraDraftState,
    friends: List<Friend>,
    groups: List<FriendGroup>,
    driveConnected: Boolean,
    onOpenDriveSettings: () -> Unit,
    onMediaTypeChange: (SnapMediaType) -> Unit,
    onToggleCamera: () -> Unit,
    onTogglePipCorner: () -> Unit,
    onConcurrentSupportDetected: (Boolean) -> Unit,
    onCaptionChange: (String) -> Unit,
    onCaptionDesignChange: (CaptionDesign) -> Unit,
    onMediaCaptured: (primaryBytes: ByteArray, reactionBytes: ByteArray?, durationMs: Long) -> Unit,
    onCaptureError: (String) -> Unit,
    onDiscard: () -> Unit,
    onSend: (recipientFriendUids: List<String>, groupId: String?) -> Unit,
    forcedCaptionEditing: Boolean? = null,
    onSetFriendPassphrase: (friendUid: String, passphrase: String) -> Unit = { _, _ -> },
    captureMode: CaptureMode = CaptureMode.REAR,
    onCaptureModeChange: (CaptureMode) -> Unit = {},
    onSetPrimaryFront: (Boolean) -> Unit = {},
    onUpdatePhotoAdjustments: (hueDegrees: Float, exposureEv: Float) -> Unit = { _, _ -> }
) {
    // Front-camera PiP is a photo feature. Video mode showed the chip but never
    // previewed or reliably recorded a PiP, so the control is hidden there and
    // the capture stays single-camera.
    val pipSupported = draft.mediaType == SnapMediaType.DUAL_PHOTO
    val includeFrontCamera = captureMode == CaptureMode.BOTH && pipSupported
    val selfieOn = includeFrontCamera
    val effectivePrimaryFront = if (includeFrontCamera) {
        draft.primaryFront
    } else {
        captureMode == CaptureMode.FRONT
    }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val controller = remember { CameraControllerHolder() }
    val haptics = rememberKithHaptics()
    val pipBorderColor = MaterialTheme.colorScheme.primary.toArgb()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCameraPermission = grants[Manifest.permission.CAMERA] == true
    }

    var isCapturingDual by remember { mutableStateOf(false) }
    var isRecording3s by remember { mutableStateOf(false) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var showRecipientSheet by remember { mutableStateOf(false) }
    var showCaptionStyleSheet by remember { mutableStateOf(false) }
    var showAdjustSheet by remember { mutableStateOf(false) }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isCapturingDual = true
            runCatching {
                withContext(Dispatchers.IO) {
                    DualSnapComposer.normalizeUri(context, uri)
                }
            }.onSuccess { bytes ->
                if (draft.mediaType != SnapMediaType.DUAL_PHOTO) {
                    onMediaTypeChange(SnapMediaType.DUAL_PHOTO)
                }
                onMediaCaptured(bytes, null, 0L)
            }.onFailure {
                onCaptureError("Could not open the selected photo. Please try another.")
            }
            isCapturingDual = false
        }
    }
    var localCaptionEditing by remember { mutableStateOf(false) }
    var passwordTarget by remember { mutableStateOf<Friend?>(null) }
    var passwordText by remember { mutableStateOf("") }
    val captionEditing = forcedCaptionEditing ?: localCaptionEditing
    val captionFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    LaunchedEffect(captionEditing) {
        if (captionEditing) {
            captionFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    LaunchedEffect(draft.capturedBytes) {
        if (draft.capturedBytes == null) localCaptionEditing = false
    }

    LaunchedEffect(isRecording3s) {
        if (isRecording3s) {
            elapsedMs = 0L
            while (elapsedMs < KithDomainRules.MAX_VIDEO_DURATION_MS && isRecording3s) {
                delay(50L)
                elapsedMs += 50L
            }
            if (isRecording3s) {
                activeRecording?.stop()
                isRecording3s = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedVisibility(
            visible = !driveConnected,
            enter = expandVertically(KithMotion.page()) + fadeIn(KithMotion.effects()),
            exit = shrinkVertically(KithMotion.page()) + fadeOut(KithMotion.effects())
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenDriveSettings)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Google Drive isn't connected",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Connect it in Settings to send snaps.",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Text(
                        text = "Connect",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = draft.capturedBytes == null,
            enter = expandVertically(KithMotion.page()) + fadeIn(KithMotion.effects()),
            exit = shrinkVertically(KithMotion.page()) + fadeOut(KithMotion.effects())
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ModePill(
                    label = "Photo",
                    selected = draft.mediaType == SnapMediaType.DUAL_PHOTO,
                    onClick = { onMediaTypeChange(SnapMediaType.DUAL_PHOTO) },
                    enabled = !isCapturingDual && !isRecording3s,
                    modifier = Modifier.weight(1f)
                )
                ModePill(
                    label = "3s Video",
                    selected = draft.mediaType == SnapMediaType.VIDEO_PIP,
                    onClick = { onMediaTypeChange(SnapMediaType.VIDEO_PIP) },
                    enabled = !isCapturingDual && !isRecording3s,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Viewfinder / Captured preview frame
        var focusIndicator by remember { mutableStateOf<FocusRingState?>(null) }
        var viewfinderSize by remember { mutableStateOf(IntSize.Zero) }
        LaunchedEffect(focusIndicator?.id) {
            if (focusIndicator != null) {
                delay(900L)
                focusIndicator = null
            }
        }
        LaunchedEffect(captureMode, effectivePrimaryFront, draft.capturedBytes != null) {
            focusIndicator = null
        }

        val pinchZoomModifier = if (hasCameraPermission && draft.capturedBytes == null) {
            Modifier.pointerInput(Unit) {
                detectTransformGestures { _, _, pinch, _ ->
                    controller.updateZoom(
                        nextLinearZoom(controller.linearZoom, pinch)
                    )
                }
            }
        } else {
            Modifier
        }
        val tapToFocusModifier = if (
            hasCameraPermission &&
            draft.capturedBytes == null &&
            !isCapturingDual &&
            !isRecording3s
        ) {
            Modifier.pointerInput(Unit) {
                detectTapGestures { offset ->
                    focusIndicator = FocusRingState(
                        x = offset.x,
                        y = offset.y,
                        id = System.nanoTime()
                    )
                    controller.focusAt(offset.x, offset.y)
                }
            }
        } else {
            Modifier
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .onSizeChanged { viewfinderSize = it }
                .then(pinchZoomModifier)
                .then(tapToFocusModifier)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF0E0C14))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
        ) {
            val primaryView = remember { createCameraPreview(context) }
            val pipView = remember { createCameraPreview(context) }

            if (draft.capturedBytes == null) {
                if (hasCameraPermission) {
                    CameraXDualSurface(
                        primaryFront = effectivePrimaryFront,
                        mediaType = draft.mediaType,
                        frontCameraEnabled = includeFrontCamera,
                        primaryView = primaryView,
                        pipView = pipView,
                        controller = controller,
                        onConcurrentSupportDetected = onConcurrentSupportDetected,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = if (draft.mediaType == SnapMediaType.VIDEO_PIP) {
                                Icons.Rounded.Videocam
                            } else {
                                Icons.Rounded.PhotoCamera
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Camera access needed",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (draft.mediaType == SnapMediaType.VIDEO_PIP) {
                                "Record a 3s clip from the chosen camera."
                            } else {
                                "Choose rear, front, or both cameras."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFB7AFC9),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.CAMERA,
                                        Manifest.permission.RECORD_AUDIO
                                    )
                                )
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Enable Camera")
                        }
                    }
                }
            } else {
                val previewBitmap = remember(draft.capturedBytes) {
                    if (draft.mediaType == SnapMediaType.DUAL_PHOTO) {
                        BitmapFactory.decodeByteArray(
                            draft.capturedBytes,
                            0,
                            draft.capturedBytes.size
                        )
                    } else {
                        null
                    }
                }
                val previewColorFilter = remember(draft.hueDegrees, draft.exposureEv) {
                    PhotoAdjustments.buildColorMatrixValues(draft.hueDegrees, draft.exposureEv)
                        ?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }
                }
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "Captured dual snap",
                        contentScale = ContentScale.Fit,
                        colorFilter = previewColorFilter,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (draft.mediaType == SnapMediaType.VIDEO_PIP) {
                                if (draft.reactionBytes != null) {
                                    "3s Clip Ready (${"%.1fs".format(draft.capturedDurationMs / 1000f)} + Reaction PiP)"
                                } else {
                                    "3s Clip Ready (${"%.1fs".format(draft.capturedDurationMs / 1000f)})"
                                }
                            } else {
                                "Dual Snap Ready"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Encrypted with per-friend AES-256-GCM before upload",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFB7AFC9)
                        )
                    }
                }
            }

            val showReactionOverlay = draft.reactionBytes != null &&
                (draft.capturedBytes == null || draft.mediaType == SnapMediaType.VIDEO_PIP)
            val showLivePip = draft.capturedBytes == null &&
                includeFrontCamera &&
                hasCameraPermission &&
                draft.concurrentDualSupported == true &&
                draft.mediaType == SnapMediaType.DUAL_PHOTO

            val pipHorizontalBias by animateFloatAsState(
                targetValue = if (draft.pipCorner == PipCorner.TOP_LEFT) -1f else 1f,
                animationSpec = KithMotion.spatial(),
                label = "kith-pip-corner-bias"
            )
            androidx.compose.animation.AnimatedVisibility(
                visible = showReactionOverlay || showLivePip,
                enter = fadeIn(KithMotion.effects()) + scaleIn(
                    initialScale = 0.92f,
                    animationSpec = KithMotion.spatial()
                ),
                exit = fadeOut(KithMotion.effects()),
                modifier = Modifier
                    .align(BiasAlignment(pipHorizontalBias, -1f))
                    .padding(14.dp)
                    .fillMaxWidth(0.28f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(3f / 4f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF11111A))
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                        .clickable(onClick = onTogglePipCorner),
                    contentAlignment = Alignment.Center
                ) {
                    val reactionBmp = remember(draft.reactionBytes) {
                        draft.reactionBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                    }
                    when {
                        reactionBmp != null -> {
                            Image(
                                bitmap = reactionBmp.asImageBitmap(),
                                contentDescription = "Reaction PiP",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        showLivePip -> {
                            AndroidView(
                                factory = { pipView },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            val activeFocus = focusIndicator
            if (activeFocus != null && hasCameraPermission && draft.capturedBytes == null) {
                val density = LocalDensity.current
                val ringSizeDp = 56.dp
                val ringSizePx = with(density) { ringSizeDp.toPx() }
                val focusScale = remember(activeFocus.id) { Animatable(1.22f) }
                LaunchedEffect(activeFocus.id) {
                    focusScale.animateTo(1f, animationSpec = KithMotion.spatial())
                }
                val (ringX, ringY) = focusRingTopLeftPx(
                    tapX = activeFocus.x,
                    tapY = activeFocus.y,
                    widthPx = viewfinderSize.width,
                    heightPx = viewfinderSize.height,
                    ringSizePx = ringSizePx
                )
                Box(
                    modifier = Modifier
                        .offset { IntOffset(ringX, ringY) }
                        .size(ringSizeDp)
                        .graphicsLayer {
                            scaleX = focusScale.value
                            scaleY = focusScale.value
                        }
                        .border(2.dp, Color.White.copy(alpha = 0.9f), CircleShape)
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = isCapturingDual,
                enter = fadeIn(KithMotion.effects()),
                exit = fadeOut(KithMotion.effects())
            ) {
                Surface(
                    color = Color(0xAA000000),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = capturingProgressLabel(captureMode, effectivePrimaryFront),
                            color = Color.White
                        )
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = isRecording3s,
                enter = fadeIn(KithMotion.effects()),
                exit = fadeOut(KithMotion.effects()),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Recording %.1fs / 3.0s".format(elapsedMs / 1000f),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = {
                            (elapsedMs.toFloat() / KithDomainRules.MAX_VIDEO_DURATION_MS).coerceIn(0f, 1f)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            if (draft.capturedBytes != null) {
                val captionMediaSize = rememberEncodedImageSize(
                    if (draft.mediaType == SnapMediaType.DUAL_PHOTO) draft.capturedBytes else null
                )
                FittedMediaBox(
                    mediaSize = captionMediaSize,
                    modifier = Modifier.fillMaxSize()
                ) {
                    CaptionLayer(
                        caption = draft.caption,
                        design = draft.captionDesign,
                        editing = captionEditing,
                        editable = true,
                        onStartEditing = { localCaptionEditing = true },
                        onDone = {
                            if (localCaptionEditing || forcedCaptionEditing == true) {
                                localCaptionEditing = false
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            }
                        },
                        onCaptionChange = onCaptionChange,
                        onDesignChange = onCaptionDesignChange,
                        focusRequester = captionFocusRequester,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Controls row
        if (draft.capturedBytes == null) {
            if (pipSupported) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    FilterChip(
                        selected = selfieOn,
                        enabled = !isCapturingDual && !isRecording3s,
                        onClick = {
                            if (selfieOn) {
                                onCaptureModeChange(
                                    if (draft.primaryFront) CaptureMode.FRONT else CaptureMode.REAR
                                )
                            } else {
                                onSetPrimaryFront(captureMode == CaptureMode.FRONT)
                                onCaptureModeChange(CaptureMode.BOTH)
                            }
                        },
                        label = { Text("PiP") },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.PictureInPictureAlt,
                                contentDescription = "Picture in picture"
                            )
                        },
                        modifier = Modifier.semantics {
                            contentDescription = "Picture in picture"
                        }
                    )
                }
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                IconButton(
                    enabled = !isCapturingDual && !isRecording3s,
                    onClick = {
                        galleryPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Icon(
                        Icons.Rounded.PhotoLibrary,
                        contentDescription = "Pick photo from gallery",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = {
                        if (draft.mediaType == SnapMediaType.VIDEO_PIP) {
                            if (isRecording3s) {
                                activeRecording?.stop()
                                isRecording3s = false
                            } else if (hasCameraPermission && controller.videoCapture != null) {
                                val videoOutFile = File(context.cacheDir, "clip_${System.currentTimeMillis()}.mp4")
                                val outputOptions = FileOutputOptions.Builder(videoOutFile).build()
                                val hasAudio = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED

                                val pending = controller.videoCapture!!
                                    .output
                                    .prepareRecording(context, outputOptions)
                                    .apply { if (hasAudio) withAudioEnabled() }

                                haptics.capture()
                                isRecording3s = true
                                val startedAt = System.currentTimeMillis()
                                activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                                    if (event is VideoRecordEvent.Finalize) {
                                        isRecording3s = false
                                        val recordedMs = (System.currentTimeMillis() - startedAt)
                                            .coerceAtLeast(400L)
                                        scope.launch {
                                            val videoBytes = withContext(Dispatchers.IO) {
                                                runCatching { videoOutFile.readBytes() }.getOrDefault(ByteArray(0))
                                                    .also { videoOutFile.delete() }
                                            }
                                            if (
                                                event.error == VideoRecordEvent.Finalize.ERROR_NONE &&
                                                videoBytes.isNotEmpty()
                                            ) {
                                                val reactionBytes = if (includeFrontCamera) {
                                                    runCatching {
                                                        captureOppositeReactionPhoto(
                                                            context = context,
                                                            lifecycleOwner = lifecycleOwner,
                                                            controller = controller,
                                                            primaryFront = effectivePrimaryFront
                                                        )
                                                    }.getOrNull()
                                                } else {
                                                    null
                                                }
                                                onMediaCaptured(videoBytes, reactionBytes, recordedMs)
                                            } else {
                                                onCaptureError("Recording failed. Please try the 3s clip again.")
                                            }
                                        }
                                    }
                                }
                            } else {
                                onCaptureError("Enable camera access and wait for the viewfinder before recording.")
                            }
                        } else {
                            if (hasCameraPermission && controller.primaryImageCapture != null) {
                                haptics.capture()
                                scope.launch {
                                    isCapturingDual = true
                                    runCatching {
                                        captureSelectedPhotoBytes(
                                            context = context,
                                            lifecycleOwner = lifecycleOwner,
                                            controller = controller,
                                            primaryFront = effectivePrimaryFront,
                                            pipCorner = draft.pipCorner,
                                            pipBorderColor = pipBorderColor,
                                            includeFrontCamera = includeFrontCamera
                                        )
                                    }.onSuccess { (photoBytes, reaction) ->
                                        onMediaCaptured(photoBytes, reaction, 0L)
                                    }.onFailure {
                                        onCaptureError("Could not take the photo. Please try again.")
                                    }
                                    isCapturingDual = false
                                }
                            } else {
                                onCaptureError("Enable camera access and wait for the viewfinder before taking a photo.")
                            }
                        }
                    },
                    enabled = !isCapturingDual,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(72.dp)
                        .border(
                            3.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = if (draft.mediaType == SnapMediaType.VIDEO_PIP) {
                            Icons.Rounded.Videocam
                        } else {
                            Icons.Rounded.PhotoCamera
                        },
                        contentDescription = "Capture"
                    )
                }

                IconButton(
                    enabled = !isCapturingDual && !isRecording3s,
                    onClick = {
                        if (selfieOn) {
                            onToggleCamera()
                        } else {
                            val nextFront = captureMode != CaptureMode.FRONT
                            onSetPrimaryFront(nextFront)
                            onCaptureModeChange(
                                if (nextFront) CaptureMode.FRONT else CaptureMode.REAR
                            )
                        }
                    },
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    Icon(
                        Icons.Rounded.Cameraswitch,
                        contentDescription = "Switch camera",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (captionEditing) {
            CaptionEditBar(
                captionLength = draft.caption.length,
                onRequestStyle = {
                    localCaptionEditing = false
                    focusManager.clearFocus()
                    keyboardController?.hide()
                    showCaptionStyleSheet = true
                },
                onDone = {
                    localCaptionEditing = false
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }
            )
        } else {
            val hasPhotoEdits = !PhotoAdjustments.isIdentity(draft.hueDegrees, draft.exposureEv)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDiscard,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Retake")
                }
                if (draft.mediaType == SnapMediaType.DUAL_PHOTO) {
                    OutlinedIconButton(
                        onClick = { showAdjustSheet = true },
                        border = BorderStroke(
                            1.dp,
                            if (hasPhotoEdits) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Tune,
                            contentDescription = "Adjust photo",
                            tint = if (hasPhotoEdits) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                Button(
                    onClick = { showRecipientSheet = true },
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send To")
                }
            }
        }
    }

    if (showRecipientSheet) {
        val selectedFriends = remember(draft.preselectedFriendUid) {
            mutableStateListOf<String>().apply {
                draft.preselectedFriendUid?.let { add(it) }
            }
        }
        var selectedGroupId by remember { mutableStateOf<String?>(null) }

        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showRecipientSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(
                        max = with(LocalDensity.current) {
                            LocalWindowInfo.current.containerSize.height.toDp() * 0.92f
                        }
                    )
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Share With",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Pick individual friends or a group. Only selected people receive a wrapped decryption key.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                passwordTarget?.let { target ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Shared password for ${target.displayName}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                "Both of you must type the same password. It stays on this phone and protects the snaps you send each other.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = passwordText,
                                onValueChange = { passwordText = it },
                                singleLine = true,
                                label = { Text("Shared password") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        if (passwordText.isNotBlank()) {
                                            onSetFriendPassphrase(target.uid, passwordText)
                                            passwordTarget = null
                                            passwordText = ""
                                        }
                                    },
                                    enabled = passwordText.isNotBlank(),
                                    modifier = Modifier.height(44.dp)
                                ) {
                                    Text("Save")
                                }
                                TextButton(
                                    onClick = {
                                        passwordTarget = null
                                        passwordText = ""
                                    }
                                ) {
                                    Text("Cancel")
                                }
                            }
                        }
                    }
                }

                if (groups.isNotEmpty()) {
                    Text("Friend Groups", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(groups, key = { it.id }) { group ->
                            FilterChip(
                                selected = selectedGroupId == group.id,
                                onClick = {
                                    selectedGroupId = if (selectedGroupId == group.id) null else group.id
                                    if (selectedGroupId != null) selectedFriends.clear()
                                },
                                label = { Text(group.name) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                }

                Text("Friends", style = MaterialTheme.typography.titleMedium)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    contentPadding = PaddingValues(bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(friends, key = { it.uid }) { friend ->
                        val checked = friend.uid in selectedFriends
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (!friend.hasPassphraseConfigured) {
                                        passwordTarget = friend
                                        passwordText = ""
                                    } else {
                                        selectedGroupId = null
                                        if (checked) {
                                            selectedFriends.remove(friend.uid)
                                        } else if (selectedFriends.size < KithDomainRules.MAX_RECIPIENTS) {
                                            selectedFriends.add(friend.uid)
                                        }
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = checked,
                                        enabled = friend.hasPassphraseConfigured &&
                                            (checked || selectedFriends.size < KithDomainRules.MAX_RECIPIENTS),
                                        onCheckedChange = {
                                            selectedGroupId = null
                                            if (checked) {
                                                selectedFriends.remove(friend.uid)
                                            } else if (selectedFriends.size < KithDomainRules.MAX_RECIPIENTS) {
                                                selectedFriends.add(friend.uid)
                                            }
                                        }
                                    )
                                    Column {
                                        Text(friend.displayName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = if (friend.hasPassphraseConfigured) {
                                                "Encryption key ready"
                                            } else {
                                                "Set a shared password first"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (friend.hasPassphraseConfigured) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.error
                                            }
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = if (friend.hasPassphraseConfigured) Icons.Rounded.Lock else Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        showRecipientSheet = false
                        onSend(selectedFriends.toList(), selectedGroupId)
                    },
                    enabled = driveConnected && (selectedGroupId != null || selectedFriends.isNotEmpty()),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Encrypt & Send to Drive")
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showCaptionStyleSheet) {
        CaptionStyleSheet(
            caption = draft.caption,
            design = draft.captionDesign,
            onDesignChange = onCaptionDesignChange,
            onDismiss = { showCaptionStyleSheet = false }
        )
    }

    if (showAdjustSheet && draft.capturedBytes != null && draft.mediaType == SnapMediaType.DUAL_PHOTO) {
        PhotoAdjustSheet(
            hueDegrees = draft.hueDegrees,
            exposureEv = draft.exposureEv,
            onUpdate = onUpdatePhotoAdjustments,
            onDismiss = { showAdjustSheet = false }
        )
    }
}


@Composable
private fun GradientSliderTrack(brush: Brush) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(CircleShape)
            .background(brush)
    )
}

/** Full hue wheel: -180 degrees is cyan, 0 is red, +180 is cyan again. */
internal fun hueGradientColors(): List<Color> = (0..12).map { step ->
    val hue = ((step * 30f) - 180f + 360f) % 360f
    Color.hsv(hue, 0.92f, 1f)
}

internal fun hueGradientBrush(): Brush = Brush.horizontalGradient(hueGradientColors())

/** Exposure stops: black at -2 EV, neutral grey at 0 EV, white at +2 EV. */
internal fun exposureGradientColors(): List<Color> = listOf(
    Color.Black,
    Color(0xFF303030),
    Color(0xFF808080),
    Color(0xFFC8C8C8),
    Color.White
)

internal fun exposureGradientBrush(): Brush =
    Brush.horizontalGradient(exposureGradientColors())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PhotoAdjustSheet(
    hueDegrees: Float,
    exposureEv: Float,
    onUpdate: (hueDegrees: Float, exposureEv: Float) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isIdentity = PhotoAdjustments.isIdentity(hueDegrees, exposureEv)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Adjust photo", style = MaterialTheme.typography.titleLarge)
                TextButton(
                    onClick = { onUpdate(0f, 0f) },
                    enabled = !isIdentity
                ) {
                    Text("Reset")
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Hue", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = "%+.0f deg".format(hueDegrees),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Slider(
                    value = hueDegrees,
                    onValueChange = { onUpdate(it, exposureEv) },
                    valueRange = PhotoAdjustments.MIN_HUE_DEGREES..PhotoAdjustments.MAX_HUE_DEGREES,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hue-slider"),
                    track = { GradientSliderTrack(hueGradientBrush()) }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Exposure", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = "%+.1f EV".format(exposureEv),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Slider(
                    value = exposureEv,
                    onValueChange = { onUpdate(hueDegrees, it) },
                    valueRange = PhotoAdjustments.MIN_EXPOSURE_EV..PhotoAdjustments.MAX_EXPOSURE_EV,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("exposure-slider"),
                    track = { GradientSliderTrack(exposureGradientBrush()) }
                )
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Done")
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val haptics = rememberKithHaptics()
    val containerColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = KithMotion.effects(),
        label = "kith-mode-pill-bg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.onPrimary.copy(
                alpha = if (enabled) 1f else 0.72f
            )
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = KithMotion.effects(),
        label = "kith-mode-pill-text"
    )
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        modifier = modifier
            .height(48.dp)
            .clickable(enabled = enabled) {
                haptics.selection()
                onClick()
            }
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor
            )
        }
    }
}

@Composable
private fun CameraXDualSurface(
    primaryFront: Boolean,
    mediaType: SnapMediaType,
    frontCameraEnabled: Boolean,
    primaryView: PreviewView,
    pipView: PreviewView,
    controller: CameraControllerHolder,
    onConcurrentSupportDetected: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(primaryFront, mediaType, frontCameraEnabled, lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        future.addListener(
            {
                runCatching {
                    val provider = future.get()
                    val hasFrontBackPair = supportsFrontBackConcurrent(
                        provider.availableConcurrentCameraInfos.map { pair ->
                            pair.map { it.lensFacing }
                        }
                    )

                    val boundConcurrent = if (
                        hasFrontBackPair &&
                        mediaType == SnapMediaType.DUAL_PHOTO &&
                        frontCameraEnabled
                    ) {
                        runCatching {
                            bindConcurrentPhotoUseCases(
                                provider = provider,
                                lifecycleOwner = lifecycleOwner,
                                primaryView = primaryView,
                                pipView = pipView,
                                primaryFront = primaryFront,
                                controller = controller
                            )
                        }.getOrDefault(false)
                    } else {
                        false
                    }
                    onConcurrentSupportDetected(boundConcurrent)

                    if (!boundConcurrent) {
                        bindSingleCameraUseCases(
                            provider = provider,
                            lifecycleOwner = lifecycleOwner,
                            previewView = primaryView,
                            front = primaryFront,
                            controller = controller
                        )
                    }
                }
            },
            executor
        )
        onDispose {
            runCatching { future.get().unbindAll() }
            controller.cameras = emptyList()
            controller.primaryCamera = null
        }
    }

    AndroidView(
        factory = { primaryView },
        modifier = modifier
    )
}

private fun bindConcurrentPhotoUseCases(
    provider: ProcessCameraProvider,
    lifecycleOwner: LifecycleOwner,
    primaryView: PreviewView,
    pipView: PreviewView,
    primaryFront: Boolean,
    controller: CameraControllerHolder
): Boolean {
    val primarySelector = if (primaryFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
    val pipSelector = if (primaryFront) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA

    val primaryPreview = Preview.Builder().build().apply {
        surfaceProvider = primaryView.surfaceProvider
    }
    val primaryCapture = ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
        .build()

    val pipPreview = Preview.Builder().build().apply {
        surfaceProvider = pipView.surfaceProvider
    }
    val pipCapture = ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
        .build()

    val primaryConfig = ConcurrentCamera.SingleCameraConfig(
        primarySelector,
        UseCaseGroup.Builder()
            .addUseCase(primaryPreview)
            .addUseCase(primaryCapture)
            .build(),
        lifecycleOwner
    )
    val pipConfig = ConcurrentCamera.SingleCameraConfig(
        pipSelector,
        UseCaseGroup.Builder()
            .addUseCase(pipPreview)
            .addUseCase(pipCapture)
            .build(),
        lifecycleOwner
    )

    provider.unbindAll()
    val bound = provider.bindToLifecycle(listOf(primaryConfig, pipConfig))

    controller.cameraProvider = provider
    controller.primaryImageCapture = primaryCapture
    controller.pipImageCapture = pipCapture
    controller.videoCapture = null
    controller.primaryPreviewView = primaryView
    controller.pipPreviewView = pipView
    controller.isConcurrentBound = true
    controller.cameras = bound.cameras
    val primaryFacing = if (primaryFront) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
    controller.primaryCamera = bound.cameras.firstOrNull { cam ->
        runCatching { cam.cameraInfo.lensFacing == primaryFacing }.getOrDefault(false)
    } ?: bound.cameras.firstOrNull()
    controller.applyZoom()
    return true
}

private fun bindSingleCameraUseCases(
    provider: ProcessCameraProvider,
    lifecycleOwner: LifecycleOwner,
    previewView: PreviewView,
    front: Boolean,
    controller: CameraControllerHolder
) {
    val selector = if (front) {
        CameraSelector.DEFAULT_FRONT_CAMERA
    } else {
        CameraSelector.DEFAULT_BACK_CAMERA
    }
    val preview = Preview.Builder().build().apply {
        surfaceProvider = previewView.surfaceProvider
    }
    val imageCapture = ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
        .build()
    val recorder = Recorder.Builder()
        .setQualitySelector(QualitySelector.from(Quality.HD))
        .build()
    val videoCapture = VideoCapture.withOutput(recorder)

    provider.unbindAll()
    val camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture, videoCapture)

    controller.cameraProvider = provider
    controller.primaryImageCapture = imageCapture
    controller.pipImageCapture = null
    controller.videoCapture = videoCapture
    controller.primaryPreviewView = previewView
    controller.isConcurrentBound = false
    controller.cameras = listOf(camera)
    controller.primaryCamera = camera
    controller.applyZoom()
}

private suspend fun captureSelectedPhotoBytes(
    context: Context,
    lifecycleOwner: LifecycleOwner,
    controller: CameraControllerHolder,
    primaryFront: Boolean,
    pipCorner: PipCorner,
    pipBorderColor: Int,
    includeFrontCamera: Boolean
): Pair<ByteArray, ByteArray?> {
    if (includeFrontCamera) {
        return captureDualPhotoBytes(
            context = context,
            lifecycleOwner = lifecycleOwner,
            controller = controller,
            primaryFront = primaryFront,
            pipCorner = pipCorner,
            pipBorderColor = pipBorderColor
        )
    }

    val imageCapture = controller.primaryImageCapture
        ?: error("Camera is not ready")
    val raw = takePhotoToBytes(context, imageCapture)
    val single = withContext(Dispatchers.Default) {
        DualSnapComposer.bitmapToJpegBytes(
            DualSnapComposer.normalizeJpeg(raw, mirrorHorizontally = primaryFront)
        )
    }
    return single to null
}

private suspend fun captureDualPhotoBytes(
    context: Context,
    lifecycleOwner: LifecycleOwner,
    controller: CameraControllerHolder,
    primaryFront: Boolean,
    pipCorner: PipCorner,
    pipBorderColor: Int
): Pair<ByteArray, ByteArray> {
    val primaryRaw: ByteArray
    val pipRaw: ByteArray

    val primaryCapture = controller.primaryImageCapture ?: error("Camera is not ready")
    val pipCapture = controller.pipImageCapture

    if (controller.isConcurrentBound && pipCapture != null) {
        // Simultaneous single-frame capture across both rear and front sensors.
        val pair = coroutineScope {
            val pDeferred = async { takePhotoToBytes(context, primaryCapture) }
            val pipDeferred = async { takePhotoToBytes(context, pipCapture) }
            pDeferred.await() to pipDeferred.await()
        }
        primaryRaw = pair.first
        pipRaw = pair.second
    } else {
        // Sequential hardware fallback when device ISP lacks concurrent front+back streams.
        primaryRaw = takePhotoToBytes(context, primaryCapture)
        val provider = controller.cameraProvider ?: error("Camera provider is unavailable")
        val previewView = controller.primaryPreviewView ?: error("Camera preview is unavailable")
        withContext(Dispatchers.Main) {
            bindSingleCameraUseCases(provider, lifecycleOwner, previewView, !primaryFront, controller)
        }
        delay(280L)
        val oppositeCapture = controller.primaryImageCapture ?: error("Camera was unbound during capture")
        pipRaw = takePhotoToBytes(context, oppositeCapture)
        withContext(Dispatchers.Main) {
            bindSingleCameraUseCases(provider, lifecycleOwner, previewView, primaryFront, controller)
        }
    }

    return withContext(Dispatchers.Default) {
        val composited = DualSnapComposer.compositeDualPhoto(
            primaryJpeg = primaryRaw,
            pipJpeg = pipRaw,
            pipCorner = pipCorner,
            mirrorPrimary = primaryFront,
            mirrorPip = !primaryFront,
            pipBorderColor = pipBorderColor
        )
        val pipNormalized = DualSnapComposer.bitmapToJpegBytes(
            DualSnapComposer.normalizeJpeg(pipRaw, mirrorHorizontally = !primaryFront)
        )
        composited to pipNormalized
    }
}

private suspend fun captureOppositeReactionPhoto(
    context: Context,
    lifecycleOwner: LifecycleOwner,
    controller: CameraControllerHolder,
    primaryFront: Boolean
): ByteArray {
    val provider = controller.cameraProvider ?: error("Missing provider")
    val previewView = controller.primaryPreviewView ?: error("Missing previewView")
    withContext(Dispatchers.Main) {
        bindSingleCameraUseCases(provider, lifecycleOwner, previewView, !primaryFront, controller)
    }
    delay(280L)
    val oppositeCapture = controller.primaryImageCapture ?: error("Camera was unbound during capture")
    val raw = takePhotoToBytes(context, oppositeCapture)
    withContext(Dispatchers.Main) {
        bindSingleCameraUseCases(provider, lifecycleOwner, previewView, primaryFront, controller)
    }
    return withContext(Dispatchers.Default) {
        DualSnapComposer.bitmapToJpegBytes(
            DualSnapComposer.normalizeJpeg(raw, mirrorHorizontally = !primaryFront)
        )
    }
}

private suspend fun takePhotoToBytes(
    context: Context,
    imageCapture: ImageCapture
): ByteArray = suspendCancellableCoroutine { cont ->
    val file = File(context.cacheDir, "shot_${System.nanoTime()}.jpg")
    val options = ImageCapture.OutputFileOptions.Builder(file).build()
    imageCapture.takePicture(
        options,
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                val bytes = runCatching { file.readBytes() }.getOrElse { ByteArray(0) }
                file.delete()
                if (cont.isActive) cont.resume(bytes)
            }

            override fun onError(exception: ImageCaptureException) {
                file.delete()
                if (cont.isActive) cont.resumeWithException(exception)
            }
        }
    )
}
