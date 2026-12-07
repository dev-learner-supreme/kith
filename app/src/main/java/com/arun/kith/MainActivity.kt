package com.arun.kith

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arun.kith.data.model.AuthState
import com.arun.kith.data.repository.InMemoryKithRepository
import com.arun.kith.data.repository.KithRepository
import com.arun.kith.data.prefs.AppIconManager
import com.arun.kith.data.prefs.AppIconOption
import com.arun.kith.data.prefs.CameraPreferences
import com.arun.kith.data.prefs.UpdatePreferences
import com.arun.kith.data.prefs.CaptureMode
import com.arun.kith.data.prefs.FirstRunPreferences
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.arun.kith.notifications.KithNotifications
import com.arun.kith.diagnostics.Diagnostics
import com.arun.kith.ui.KithHapticsProvider
import com.arun.kith.ui.KithMotion
import com.arun.kith.ui.KithTab
import com.arun.kith.ui.UpdatePromptDialog
import com.arun.kith.ui.shouldPromptForUpdate
import com.arun.kith.update.UpdateCheckResult
import com.arun.kith.ui.KithViewModel
import com.arun.kith.ui.rememberKithHaptics
import com.arun.kith.ui.screens.AuthGateScreen
import com.arun.kith.ui.screens.FirstRunScreen
import com.arun.kith.ui.screens.CameraScreen
import com.arun.kith.ui.screens.InboxScreen
import com.arun.kith.ui.screens.MemoriesScreen
import com.arun.kith.ui.theme.AppearanceMode
import com.arun.kith.ui.theme.KithTheme
import com.arun.kith.ui.theme.PaletteStyle
import com.arun.kith.ui.theme.ThemePreferences

class MainActivity : ComponentActivity() {
    private val inboxOpenRequests = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as KithApplication
        val themePrefs = ThemePreferences(applicationContext)
        val useDebugPreview = BuildConfig.DEBUG &&
            intent.getBooleanExtra("preview_mode", false)
        val repo = if (useDebugPreview) {
            InMemoryKithRepository(isFirebaseConfigured = false, seedSampleData = true)
        } else {
            app.repository
        }
        if (intent.getBooleanExtra(KithNotifications.EXTRA_OPEN_INBOX, false)) {
            inboxOpenRequests.intValue = 1
        }
        setContent {
            KithRoot(
                repository = repo,
                themePreferences = themePrefs,
                openInboxRequest = inboxOpenRequests.intValue
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(KithNotifications.EXTRA_OPEN_INBOX, false)) {
            inboxOpenRequests.intValue += 1
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KithRoot(
    repository: KithRepository,
    themePreferences: ThemePreferences? = null,
    forcedAppearanceMode: AppearanceMode? = null,
    forcedPaletteStyle: PaletteStyle? = null,
    forcedImeVisible: Boolean? = null,
    openInboxRequest: Int = 0
) {
    val context = LocalContext.current
    val cameraPreferences = remember(context) { CameraPreferences(context) }
    var captureMode by remember {
        mutableStateOf(cameraPreferences.captureMode())
    }
    var appIcon by remember(context) {
        mutableStateOf(AppIconManager.currentIcon(context))
    }
    val updatePreferences = remember(context) { UpdatePreferences(context) }
    var skippedUpdateCode by remember {
        mutableStateOf(updatePreferences.skippedVersionCode())
    }
    val viewModel: KithViewModel = viewModel(
        factory = KithViewModel.Factory(repository, themePreferences, context.applicationContext)
    )
    LaunchedEffect(Unit) {
        if (captureMode == CaptureMode.FRONT) {
            viewModel.setPrimaryFront(true)
        }
    }
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activeFriends by viewModel.activeFriends.collectAsStateWithLifecycle()
    val allFriends by viewModel.allFriends.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val snaps by viewModel.snaps.collectAsStateWithLifecycle()
    val friendMemories by viewModel.friendMemories.collectAsStateWithLifecycle()
    val groupMemories by viewModel.groupMemories.collectAsStateWithLifecycle()
    val syncHealth by viewModel.syncHealth.collectAsStateWithLifecycle()

    val firstRunPreferences = remember(context) { FirstRunPreferences(context) }
    val readyUid = (authState as? AuthState.Ready)?.user?.uid
    var firstRunCompleted by remember(readyUid) {
        mutableStateOf(readyUid == null || firstRunPreferences.hasCompleted(readyUid))
    }
    LaunchedEffect(readyUid) {
        firstRunCompleted = readyUid == null || firstRunPreferences.hasCompleted(readyUid)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(authState is AuthState.Ready) {
        if (authState is AuthState.Ready &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(authState, openInboxRequest) {
        if (openInboxRequest > 0 && authState is AuthState.Ready) {
            viewModel.selectTab(KithTab.INBOX)
            // The listener may still be attaching on a cold start. Fetch once so
            // the notification tap lands on a populated inbox, not an empty state.
            viewModel.refreshInbox()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    KithHapticsProvider(enabled = uiState.hapticsEnabled) {
        KithTheme(
            appearanceMode = forcedAppearanceMode ?: uiState.appearanceMode,
            paletteStyle = forcedPaletteStyle ?: uiState.paletteStyle
        ) {
            val haptics = rememberKithHaptics()
            LaunchedEffect(uiState.statusMessage) {
                if (uiState.statusMessage == "Snap encrypted and sent" ||
                    uiState.statusMessage == "3s clip encrypted and sent"
                ) {
                    haptics.confirmation()
                }
            }
            LaunchedEffect(authState) {
                val uid = (authState as? AuthState.Ready)?.user?.uid
                Diagnostics.setUser(uid)
                Diagnostics.breadcrumb(
                    if (uid == null) "auth:signed-out" else "auth:ready"
                )
            }
            LaunchedEffect(authState is AuthState.Ready) {
                if (authState is AuthState.Ready && viewModel.isFirebaseConfigured) {
                    viewModel.maybeAutoCheckForUpdates()
                }
            }
            Crossfade(
                targetState = authState is AuthState.Ready,
                animationSpec = KithMotion.page(),
                label = "kith-auth-root"
            ) { isReady ->
                if (!isReady) {
                    AuthGateScreen(
                        authState = authState,
                        isFirebaseConfigured = viewModel.isFirebaseConfigured,
                        statusMessage = uiState.statusMessage,
                        appIcon = appIcon,
                        onGoogleIdToken = viewModel::signInWithGoogleIdToken,
                        onRedeemInviteCode = viewModel::redeemAppInviteCode,
                        onRetry = viewModel::retrySignIn,
                        onSignOut = viewModel::signOut
                    )
                } else {
                    val auth = authState as? AuthState.Ready ?: return@Crossfade
                    if (viewModel.isFirebaseConfigured && !firstRunCompleted) {
                        FirstRunScreen(
                            onStart = {
                                firstRunPreferences.markCompleted(auth.user.uid)
                                firstRunCompleted = true
                                viewModel.selectTab(KithTab.CAMERA)
                            }
                        )
                        return@Crossfade
                    }
            LaunchedEffect(uiState.activeTab) {
                Diagnostics.breadcrumb("tab:${uiState.activeTab.name}")
            }
            val unreadCount = snaps.count { !it.viewedByMe && it.senderUid != auth.user.uid }
            val availableManifest = (
                uiState.updateStatus as? UpdateCheckResult.UpdateAvailable
            )?.manifest
            if (availableManifest != null && shouldPromptForUpdate(uiState.updateStatus, skippedUpdateCode)) {
                UpdatePromptDialog(
                    manifest = availableManifest,
                    busy = uiState.isCheckingUpdate,
                    onInstall = {
                        viewModel.downloadUpdate(context, availableManifest)
                    },
                    onDismiss = {
                        skippedUpdateCode = availableManifest.versionCode
                        updatePreferences.skipVersion(availableManifest.versionCode)
                    }
                )
            }
            val density = LocalDensity.current
            val navigationInset = with(density) {
                WindowInsets.navigationBars.getBottom(this).toDp()
            }
            val imeInset = with(density) { WindowInsets.ime.getBottom(this).toDp() }
            val fullBarHeight = 80.dp + navigationInset
            // On a device the IME inset is already animated by the platform
            // (WindowInsetsAnimation), so collapsing the bar by the current inset
            // keeps it locked to the keyboard instead of racing it with a spring.
            val navigationHeight = if (forcedImeVisible != null) {
                val target = if (forcedImeVisible) 0.dp else fullBarHeight
                animateDpAsState(
                    targetValue = target,
                    animationSpec = KithMotion.page(),
                    label = "kith-bottom-navigation-height"
                ).value
            } else {
                (fullBarHeight - imeInset).coerceAtLeast(0.dp)
            }
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(navigationHeight)
                            .clipToBounds(),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = navigationInset)
                        ) {
                        val navItemColors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                        NavigationBar(
                            modifier = Modifier.height(80.dp),
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets(0, 0, 0, 0)
                        ) {
                        NavigationBarItem(
                            selected = uiState.activeTab == KithTab.INBOX,
                            onClick = {
                                haptics.selection()
                                viewModel.selectTab(KithTab.INBOX)
                            },
                            colors = navItemColors,
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (unreadCount > 0) {
                                            Badge { Text(unreadCount.toString()) }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Inbox")
                                }
                            },
                            label = { Text("Inbox") }
                        )
                        NavigationBarItem(
                            selected = uiState.activeTab == KithTab.CAMERA,
                            onClick = {
                                haptics.selection()
                                viewModel.selectTab(KithTab.CAMERA)
                            },
                            colors = navItemColors,
                            icon = { Icon(Icons.Rounded.CameraAlt, contentDescription = "Camera") },
                            label = { Text("Camera") }
                        )
                        NavigationBarItem(
                            selected = uiState.activeTab == KithTab.MEMORIES,
                            onClick = {
                                haptics.selection()
                                viewModel.selectTab(KithTab.MEMORIES)
                            },
                            colors = navItemColors,
                            icon = { Icon(Icons.Rounded.AutoAwesomeMotion, contentDescription = "Memories") },
                            label = { Text("Memories") }
                        )
                    }
                    }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    AnimatedVisibility(
                        visible = !syncHealth.isHealthy,
                        enter = expandVertically(KithMotion.page()) + fadeIn(KithMotion.effects()),
                        exit = shrinkVertically(KithMotion.page()) + fadeOut(KithMotion.effects()),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .zIndex(2f)
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = if (syncHealth.hasPermanentFailure) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            tonalElevation = 4.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = syncHealth.summaryMessage() ?: "Syncing...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (syncHealth.hasPermanentFailure) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = viewModel::retrySync) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                    Crossfade(
                        targetState = uiState.activeTab,
                        animationSpec = KithMotion.page(),
                        label = "kith-main-tabs"
                    ) { activeTab ->
                        when (activeTab) {
                        KithTab.INBOX -> InboxScreen(
                            currentUser = auth.user,
                            snaps = snaps,
                            activeSnapId = uiState.activeSnapViewerId,
                            activeSnapDecode = uiState.activeSnapDecode,
                            isDecodingSnap = uiState.isDecodingSnap,
                            onOpenSnap = viewModel::openSnapViewer,
                            onCloseSnap = { viewModel.openSnapViewer(null) },
                            onRetryDecrypt = viewModel::retryDecryptActiveSnap,
                            onSnapBack = viewModel::snapBackTo,
                            onSetReaction = viewModel::setReaction,
                            onFindFriends = { viewModel.selectTab(KithTab.MEMORIES) },
                            onOpenCamera = { viewModel.selectTab(KithTab.CAMERA) },
                            onClearInbox = viewModel::clearInbox,
                            seenByNames = uiState.seenByNames,
                            seenByLoaded = uiState.seenByLoaded
                        )
                        KithTab.CAMERA -> CameraScreen(
                            draft = uiState.cameraDraft,
                            friends = activeFriends,
                            groups = groups,
                            driveConnected = auth.user.driveConnected,
                            onOpenDriveSettings = { viewModel.selectTab(KithTab.MEMORIES) },
                            onMediaTypeChange = viewModel::setMediaType,
                            onToggleCamera = viewModel::togglePrimaryCamera,
                            onSetPrimaryFront = viewModel::setPrimaryFront,
                            onTogglePipCorner = viewModel::togglePipCorner,
                            onConcurrentSupportDetected = viewModel::setConcurrentDualSupport,
                            onCaptionChange = viewModel::updateCaption,
                            onCaptionDesignChange = viewModel::setCaptionDesign,
                            onMediaCaptured = viewModel::onMediaCaptured,
                            onUpdatePhotoAdjustments = viewModel::updatePhotoAdjustments,
                            onCaptureError = viewModel::reportError,
                            onDiscard = viewModel::discardCapture,
                            onSend = viewModel::sendCapturedSnap,
                            onSetFriendPassphrase = viewModel::setFriendPassphrase,
                            captureMode = captureMode,
                            onCaptureModeChange = { mode ->
                                captureMode = mode
                                cameraPreferences.setCaptureMode(mode)
                            }
                        )
                        KithTab.MEMORIES -> MemoriesScreen(
                            currentUser = auth.user,
                            segment = uiState.memoriesSegment,
                            friendBubbles = friendMemories,
                            groupBubbles = groupMemories,
                            friends = allFriends,
                            selectedBubbleId = uiState.selectedBubbleId,
                            generatedInviteCode = uiState.generatedInviteCode,
                            statusMessage = uiState.statusMessage,
                            appearanceMode = uiState.appearanceMode,
                            paletteStyle = uiState.paletteStyle,
                            appIcon = appIcon,
                            hapticsEnabled = uiState.hapticsEnabled,
                            isFirebaseConfigured = viewModel.isFirebaseConfigured,
                            isCheckingUpdate = uiState.isCheckingUpdate,
                            updateStatus = uiState.updateStatus,
                            onSelectSegment = viewModel::selectMemoriesSegment,
                            onOpenBubble = viewModel::openBubble,
                            onOpenSnap = { snapId ->
                                viewModel.selectTab(KithTab.INBOX)
                                viewModel.openSnapViewer(snapId)
                            },
                            onCreateInviteCode = viewModel::createAppInviteCode,
                            onAddFriend = viewModel::addFriend,
                            onAcceptFriendRequest = viewModel::acceptFriendRequest,
                            onDeclineFriendRequest = viewModel::declineFriendRequest,
                            onRemoveFriend = viewModel::removeFriend,
                            onSetFriendPassphrase = viewModel::setFriendPassphrase,
                            onCreateGroup = viewModel::createGroup,
                            onConnectGoogleDrive = viewModel::connectGoogleDrive,
                            onDisconnectGoogleDrive = viewModel::disconnectGoogleDrive,
                            onSetAppearanceMode = viewModel::setAppearanceMode,
                            onSetPaletteStyle = viewModel::setPaletteStyle,
                            onSelectAppIcon = { option ->
                                val changed = AppIconManager.applyIcon(context, option)
                                appIcon = option
                                if (changed) {
                                    viewModel.showStatusMessage(
                                        "App icon set to ${option.label}. Launcher updates shortly."
                                    )
                                }
                            },
                            onCheckForUpdate = viewModel::checkForAppUpdate,
                            onInstallUpdate = { context, manifest ->
                                viewModel.downloadUpdate(context, manifest)
                            },
                            onSignOut = viewModel::signOut,
                            onExportMemories = viewModel::exportMemories,
                            onSetHapticsEnabled = viewModel::setHapticsEnabled,
                            tileStates = uiState.bubbleTileStates,
                            thumbnailLookup = viewModel::getMemoryThumbnail,
                            decodedLookup = viewModel::getCachedDecodedSnap,
                            fullBitmapLookup = viewModel::getFullMemoryBitmap,
                            onBitmapDecoded = viewModel::putFullMemoryBitmap,
                            activeMemorySnapId = uiState.activeMemorySnapId,
                            onOpenMemorySnap = viewModel::openMemorySnapViewer,
                            onLoadPagerSnap = viewModel::loadSnapForPager,
                            onUnlockSnap = viewModel::unlockMemorySnap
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
