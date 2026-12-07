package com.arun.kith.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import com.arun.kith.data.invite.InviteQr
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arun.kith.BuildConfig
import com.arun.kith.data.drive.DriveAuthOutcome
import com.arun.kith.data.drive.GoogleDriveAuthHelper
import com.arun.kith.data.prefs.AppIconOption
import com.arun.kith.data.model.Friend
import com.arun.kith.data.model.FriendStatus
import com.arun.kith.data.model.KithDomainRules
import com.arun.kith.data.model.KithReactions
import com.arun.kith.data.model.KithUser
import com.arun.kith.data.model.MemoryBubble
import com.arun.kith.data.model.SnapDecodeResult
import com.arun.kith.data.model.SnapItem
import com.arun.kith.data.model.SnapMediaType
import com.arun.kith.ui.AppIconBadge
import com.arun.kith.ui.MemoriesSegment
import com.arun.kith.ui.MemoryTileState
import com.arun.kith.ui.MemoryTileStatus
import com.arun.kith.ui.KithMotion
import com.arun.kith.ui.media.DecryptedMediaView
import com.arun.kith.notifications.NotificationPreferences
import com.arun.kith.notifications.QuietHours
import com.arun.kith.ui.rememberKithHaptics
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.arun.kith.ui.theme.AppearanceMode
import com.arun.kith.ui.theme.PaletteStyle
import com.arun.kith.update.ReleaseManifest
import com.arun.kith.update.UpdateCheckResult
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoriesScreen(
    currentUser: KithUser,
    segment: MemoriesSegment,
    friendBubbles: List<MemoryBubble>,
    groupBubbles: List<MemoryBubble>,
    friends: List<Friend>,
    selectedBubbleId: String?,
    generatedInviteCode: String?,
    statusMessage: String? = null,
    appearanceMode: AppearanceMode,
    paletteStyle: PaletteStyle,
    hapticsEnabled: Boolean,
    appIcon: AppIconOption = AppIconOption.DEFAULT,
    isFirebaseConfigured: Boolean,
    isCheckingUpdate: Boolean,
    updateStatus: UpdateCheckResult?,
    onSelectSegment: (MemoriesSegment) -> Unit,
    onOpenBubble: (String?) -> Unit,
    onOpenSnap: (String) -> Unit,
    onCreateInviteCode: () -> Unit,
    onAddFriend: (String) -> Unit,
    onAcceptFriendRequest: (String) -> Unit,
    onDeclineFriendRequest: (String) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onSetFriendPassphrase: (String, String) -> Unit,
    onCreateGroup: (String, List<String>) -> Unit,
    onConnectGoogleDrive: (String) -> Unit,
    onDisconnectGoogleDrive: () -> Unit,
    onSetAppearanceMode: (AppearanceMode) -> Unit,
    onSetPaletteStyle: (PaletteStyle) -> Unit,
    onSelectAppIcon: (AppIconOption) -> Unit = {},
    onSetHapticsEnabled: (Boolean) -> Unit,
    onCheckForUpdate: () -> Unit,
    onInstallUpdate: (Context, ReleaseManifest) -> Unit,
    onSignOut: () -> Unit,
    onExportMemories: (Uri) -> Unit,
    tileStates: Map<String, MemoryTileState> = emptyMap(),
    thumbnailLookup: (String) -> Bitmap? = { null },
    decodedLookup: (String) -> SnapDecodeResult.Ready? = { null },
    fullBitmapLookup: (String) -> Bitmap? = { null },
    onBitmapDecoded: (String, Bitmap) -> Unit = { _, _ -> },
    activeMemorySnapId: String? = null,
    onOpenMemorySnap: ((String?) -> Unit)? = null,
    onLoadPagerSnap: (suspend (SnapItem) -> SnapDecodeResult)? = null,
    onUnlockSnap: (suspend (SnapItem, String) -> SnapDecodeResult)? = null
) {
    var showFriendsSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    BackHandler(enabled = showSettingsSheet) { showSettingsSheet = false }
    var showCreateGroupDialog by remember { mutableStateOf(false) }

    val selectedBubble = (friendBubbles + groupBubbles).firstOrNull { it.id == selectedBubbleId }
    BackHandler(enabled = selectedBubble != null && activeMemorySnapId == null) { onOpenBubble(null) }

    if (selectedBubble != null) {
        MemoryBubbleDetailView(
            bubble = selectedBubble,
            tileStates = tileStates,
            thumbnailLookup = thumbnailLookup,
            onBack = { onOpenBubble(null) },
            onOpenTile = { snapId ->
                if (onOpenMemorySnap != null) {
                    onOpenMemorySnap(snapId)
                } else {
                    onOpenSnap(snapId)
                }
            },
            onUnlockSnap = onUnlockSnap
        )
        if (activeMemorySnapId != null && selectedBubble.snaps.isNotEmpty()) {
            MemoryGalleryViewerDialog(
                snaps = selectedBubble.snaps,
                initialSnapId = activeMemorySnapId,
                decodedLookup = decodedLookup,
                fullBitmapLookup = fullBitmapLookup,
                onBitmapDecoded = onBitmapDecoded,
                onLoadPagerSnap = onLoadPagerSnap,
                onUnlockSnap = onUnlockSnap,
                onDismiss = { onOpenMemorySnap?.invoke(null) }
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Memories", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Code: ${currentUser.friendCode}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                IconButton(
                    onClick = { showFriendsSheet = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = "Manage Friends")
                }
                IconButton(
                    onClick = { showSettingsSheet = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings and Updates")
                }
            }
        }

        // Segmented toggle: Friends | Groups
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SegmentTab(
                label = "Friends (${friendBubbles.size})",
                selected = segment == MemoriesSegment.FRIENDS,
                onClick = { onSelectSegment(MemoriesSegment.FRIENDS) },
                modifier = Modifier.weight(1f)
            )
            SegmentTab(
                label = "Groups (${groupBubbles.size})",
                selected = segment == MemoriesSegment.GROUPS,
                onClick = { onSelectSegment(MemoriesSegment.GROUPS) },
                modifier = Modifier.weight(1f)
            )
        }

        AnimatedVisibility(
            visible = segment == MemoriesSegment.GROUPS,
            enter = expandVertically(KithMotion.page()) + fadeIn(KithMotion.effects()),
            exit = shrinkVertically(KithMotion.page()) + fadeOut(KithMotion.effects())
        ) {
            OutlinedButton(
                onClick = { showCreateGroupDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.GroupAdd, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Create Friend Group")
            }
        }

        val bubblesToShow = if (segment == MemoriesSegment.FRIENDS) friendBubbles else groupBubbles

        if (bubblesToShow.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = if (segment == MemoriesSegment.FRIENDS) {
                            "No friend bubbles yet"
                        } else {
                            "No group bubbles yet"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (segment == MemoriesSegment.FRIENDS) {
                            "Add a friend by code to start a shared memory bubble."
                        } else {
                            "Create a friend group to keep group memories separate from 1-on-1 bubbles."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(bubblesToShow, key = { it.id }) { bubble ->
                    MemoryBubbleCard(
                        bubble = bubble,
                        onClick = { onOpenBubble(bubble.id) }
                    )
                }
            }
        }
    }

    val activeFriends = friends.filter { it.status == FriendStatus.ACTIVE }

    if (showFriendsSheet) {
        ManageFriendsSheet(
            myFriendCode = currentUser.friendCode,
            generatedInviteCode = generatedInviteCode,
            friends = friends,
            statusMessage = statusMessage,
            onDismiss = { showFriendsSheet = false },
            onCreateInviteCode = onCreateInviteCode,
            onAddFriend = onAddFriend,
            onAcceptFriendRequest = onAcceptFriendRequest,
            onDeclineFriendRequest = onDeclineFriendRequest,
            onRemoveFriend = onRemoveFriend,
            onSetFriendPassphrase = onSetFriendPassphrase
        )
    }

    AnimatedVisibility(
        visible = showSettingsSheet,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = KithMotion.page()
        ),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = KithMotion.page()
        )
    ) {
        SettingsAndUpdateSheet(
            currentUser = currentUser,
            appearanceMode = appearanceMode,
            paletteStyle = paletteStyle,
            hapticsEnabled = hapticsEnabled,
            appIcon = appIcon,
            isFirebaseConfigured = isFirebaseConfigured,
            isCheckingUpdate = isCheckingUpdate,
            updateStatus = updateStatus,
            onConnectGoogleDrive = onConnectGoogleDrive,
            onDisconnectGoogleDrive = onDisconnectGoogleDrive,
            onSetAppearanceMode = onSetAppearanceMode,
            onSetPaletteStyle = onSetPaletteStyle,
            onSelectAppIcon = onSelectAppIcon,
            onSetHapticsEnabled = onSetHapticsEnabled,
            onCheckForUpdate = onCheckForUpdate,
            onInstallUpdate = onInstallUpdate,
            onSignOut = onSignOut,
            onExportMemories = onExportMemories,
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showCreateGroupDialog) {
        CreateGroupDialog(
            friends = activeFriends,
            onDismiss = { showCreateGroupDialog = false },
            onCreate = { name, members ->
                onCreateGroup(name, members)
                showCreateGroupDialog = false
            }
        )
    }
}

@Composable
private fun SegmentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberKithHaptics()
    val containerColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = KithMotion.effects(),
        label = "kith-segment-bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = KithMotion.effects(),
        label = "kith-segment-text"
    )
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        modifier = modifier
            .height(48.dp)
            .clickable {
                haptics.selection()
                onClick()
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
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
private fun MemoryBubbleCard(
    bubble: MemoryBubble,
    onClick: () -> Unit
) {
    val isGroup = bubble.id.startsWith("group_")
    val accent = if (isGroup) groupAccentColor(bubble.id) else null
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Overlapping bubble avatars ("You + Friend" or Group initials)
            Box(modifier = Modifier.height(44.dp)) {
                val initials = bubble.participantNames.take(3)
                initials.forEachIndexed { index, name ->
                    Box(
                        modifier = Modifier
                            .offset(x = (index * 26).dp)
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    accent != null && index == 0 -> accent.copy(alpha = 0.72f)
                                    accent != null -> accent.copy(alpha = 0.42f)
                                    index == 0 -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.secondaryContainer
                                }
                            )
                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = name.take(1).uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Text(
                text = bubble.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "${bubble.snapCount} ${if (bubble.snapCount == 1) "moment" else "moments"}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            val latestDate = bubble.latestSnapAtEpochMs?.let {
                KithDomainRules.formatHumanDate(it)
            } ?: "No snaps yet"
            Text(
                text = latestDate,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MemoryBubbleDetailView(
    bubble: MemoryBubble,
    tileStates: Map<String, MemoryTileState>,
    thumbnailLookup: (String) -> Bitmap?,
    onBack: () -> Unit,
    onOpenTile: (String) -> Unit,
    onUnlockSnap: (suspend (SnapItem, String) -> SnapDecodeResult)?
) {
    val scope = rememberCoroutineScope()
    var unlockTargetSnap by remember { mutableStateOf<SnapItem?>(null) }
    var unlockPassphrase by remember { mutableStateOf("") }
    var unlockBusy by remember { mutableStateOf(false) }
    var unlockError by remember { mutableStateOf<String?>(null) }
    var errorDetailSnap by remember { mutableStateOf<Pair<SnapItem, String>?>(null) }

    val dayGroups = remember(bubble.snaps) {
        groupSnapsByDayLabel(bubble.snaps)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                if (bubble.id.startsWith("group_")) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(groupAccentColor(bubble.id))
                    )
                }
                Text(
                    text = bubble.title,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${bubble.snapCount} ${if (bubble.snapCount == 1) "moment" else "moments"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (bubble.snaps.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    text = "No shared memories here yet.",
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                dayGroups.forEach { (dayLabel, daySnaps) ->
                    item(
                        key = "hdr_$dayLabel",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        Text(
                            text = dayLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp, start = 4.dp)
                        )
                    }
                    items(daySnaps, key = { it.id }) { snap ->
                        val tile = tileStates[snap.id]
                        val thumb = remember(tile?.version, snap.id) { thumbnailLookup(snap.id) }
                        MemoryPhotoTile(
                            snap = snap,
                            tile = tile,
                            thumbnail = thumb,
                            onClick = {
                                when (tile?.status) {
                                    MemoryTileStatus.LOCKED -> {
                                        if (onUnlockSnap != null) {
                                            unlockPassphrase = ""
                                            unlockError = null
                                            unlockTargetSnap = snap
                                        } else {
                                            onOpenTile(snap.id)
                                        }
                                    }
                                    MemoryTileStatus.ERROR -> {
                                        errorDetailSnap = snap to (tile.errorMessage ?: "Unavailable")
                                    }
                                    else -> onOpenTile(snap.id)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    val targetToUnlock = unlockTargetSnap
    if (targetToUnlock != null && onUnlockSnap != null) {
        AlertDialog(
            onDismissRequest = {
                if (!unlockBusy) unlockTargetSnap = null
            },
            title = { Text("Unlock snaps from ${targetToUnlock.senderName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Saved locally in Android Keystore and unlocks all snaps from this friend.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = unlockPassphrase,
                        onValueChange = {
                            unlockPassphrase = it
                            unlockError = null
                        },
                        singleLine = true,
                        label = { Text("Friend password") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (unlockError != null) {
                        Text(
                            text = unlockError.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = unlockPassphrase.isNotBlank() && !unlockBusy,
                    onClick = {
                        scope.launch {
                            unlockBusy = true
                            when (val res = onUnlockSnap(targetToUnlock, unlockPassphrase)) {
                                is SnapDecodeResult.Ready -> {
                                    unlockTargetSnap = null
                                }
                                is SnapDecodeResult.PassphraseRequired -> {
                                    unlockError = "Incorrect password. Try again."
                                }
                                is SnapDecodeResult.Error -> {
                                    unlockError = res.message
                                }
                            }
                            unlockBusy = false
                        }
                    }
                ) {
                    Text(if (unlockBusy) "Unlocking..." else "Unlock")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !unlockBusy,
                    onClick = { unlockTargetSnap = null }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    val errored = errorDetailSnap
    if (errored != null) {
        AlertDialog(
            onDismissRequest = { errorDetailSnap = null },
            title = { Text("Could not load snap") },
            text = { Text(errored.second) },
            confirmButton = {
                TextButton(onClick = { errorDetailSnap = null }) {
                    Text("OK")
                }
            }
        )
    }
}

@Composable
private fun MemoryPhotoTile(
    snap: SnapItem,
    tile: MemoryTileState?,
    thumbnail: Bitmap?,
    onClick: () -> Unit
) {
    val topReaction = KithReactions.top(snap.reactions, snap.reactionBadge)
    val tileCaption = tile?.caption?.takeIf { it.isNotBlank() } ?: snap.caption

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Memory photo from ${snap.senderName}" }
    ) {
        when {
            thumbnail != null -> {
                Image(
                    bitmap = thumbnail.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            tile?.status == MemoryTileStatus.LOCKED -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = "Locked",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Unlock",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            tile?.status == MemoryTileStatus.ERROR -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.BrokenImage,
                        contentDescription = "Unavailable",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            tile?.status == MemoryTileStatus.LOADING -> {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(20.dp)
                )
            }
            else -> {
                Text(
                    text = when {
                        snap.mediaType == SnapMediaType.VIDEO_PIP -> "3s clip"
                        snap.hasPip -> "Dual photo"
                        else -> "Photo"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        if (tileCaption.isNotBlank() && thumbnail != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0x99000000))
                        )
                    )
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Text(
                    text = tileCaption,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (topReaction != null) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xAA11111A),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
            ) {
                Text(
                    text = if (topReaction.second > 1) {
                        "${topReaction.first.symbol} ${topReaction.second}"
                    } else {
                        topReaction.first.symbol
                    },
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }

        if (snap.mediaType == SnapMediaType.VIDEO_PIP) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color(0xAA11111A),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "%.1fs".format(snap.durationMs / 1000f),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun MemoryGalleryViewerDialog(
    snaps: List<SnapItem>,
    initialSnapId: String,
    decodedLookup: (String) -> SnapDecodeResult.Ready?,
    fullBitmapLookup: (String) -> Bitmap?,
    onBitmapDecoded: (String, Bitmap) -> Unit,
    onLoadPagerSnap: (suspend (SnapItem) -> SnapDecodeResult)?,
    onUnlockSnap: (suspend (SnapItem, String) -> SnapDecodeResult)?,
    onDismiss: () -> Unit
) {
    val startIndex = remember(snaps, initialSnapId) {
        snaps.indexOfFirst { it.id == initialSnapId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = startIndex) { snaps.size }
    var hideOverlays by remember { mutableStateOf(false) }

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
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val pageSnap = snaps[page]
                    val cachedReady = decodedLookup(pageSnap.id)
                    var unlockedOverride by remember(pageSnap.id) { mutableStateOf<SnapDecodeResult?>(null) }
                    val loaded by produceState<SnapDecodeResult?>(
                        initialValue = cachedReady,
                        pageSnap.id
                    ) {
                        if (cachedReady != null) {
                            value = cachedReady
                        } else if (onLoadPagerSnap != null) {
                            value = onLoadPagerSnap(pageSnap)
                        }
                    }
                    val currentDecode = unlockedOverride ?: loaded

                    Box(modifier = Modifier.fillMaxSize()) {
                        when (currentDecode) {
                            null -> {
                                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                            }
                            is SnapDecodeResult.PassphraseRequired -> {
                                var promptPw by remember(pageSnap.id) { mutableStateOf("") }
                                Card(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Enter password from ${pageSnap.senderName}",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        OutlinedTextField(
                                            value = promptPw,
                                            onValueChange = { promptPw = it },
                                            singleLine = true,
                                            label = { Text("Friend password") },
                                            visualTransformation = PasswordVisualTransformation(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        val scope = rememberCoroutineScope()
                                        Button(
                                            enabled = promptPw.isNotBlank() && onUnlockSnap != null,
                                            onClick = {
                                                scope.launch {
                                                    unlockedOverride = onUnlockSnap?.invoke(pageSnap, promptPw)
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth().height(48.dp)
                                        ) {
                                            Text("Unlock")
                                        }
                                    }
                                }
                            }
                            is SnapDecodeResult.Error -> {
                                Text(
                                    text = currentDecode.message,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            }
                            is SnapDecodeResult.Ready -> {
                                val captionText = currentDecode.caption.takeIf { it.isNotBlank() }
                                    ?: pageSnap.caption
                                DecryptedMediaView(
                                    snapId = pageSnap.id,
                                    decoded = currentDecode,
                                    caption = captionText,
                                    captionDesign = currentDecode.captionDesign,
                                    hideOverlays = hideOverlays,
                                    isActive = (pagerState.currentPage == page),
                                    fullBitmapLookup = fullBitmapLookup,
                                    onBitmapDecoded = onBitmapDecoded,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = !hideOverlays,
                    enter = fadeIn(KithMotion.effects()),
                    exit = fadeOut(KithMotion.effects()),
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    val activeSnap = snaps[pagerState.currentPage.coerceIn(0, snaps.lastIndex)]
                    val activeReaction = KithReactions.top(
                        activeSnap.reactions,
                        activeSnap.reactionBadge
                    )
                    // Light or very tall images used to sit under this header and hide
                    // the white text. A dark fade above the row keeps the sender, date,
                    // counter and close button readable on any image.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("viewer-header-scrim")
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.80f),
                                        Color.Black.copy(alpha = 0.50f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("viewer-header"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeSnap.senderName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${KithDomainRules.formatHumanDate(activeSnap.createdAtEpochMs)}  •  ${pagerState.currentPage + 1}/${snaps.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.86f)
                            )
                        }
                        if (activeReaction != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                Text(
                                    text = if (activeReaction.second > 1) {
                                        "${activeReaction.first.symbol} ${activeReaction.second}"
                                    } else {
                                        activeReaction.first.symbol
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close")
                        }
                    }
                    }
                }
            }
        }
    }
}

/** Stable accent per group so groups have a small, quiet identity. */
internal fun groupAccentColor(seed: String): Color {
    val palette = listOf(
        Color(0xFFC8B6FF),
        Color(0xFFE8B4D8),
        Color(0xFF9FD8C4),
        Color(0xFFF0C987)
    )
    return palette[(seed.hashCode() and Int.MAX_VALUE) % palette.size]
}

internal fun groupSnapsByDayLabel(
    snaps: List<SnapItem>,
    nowEpochMs: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault()
): List<Pair<String, List<SnapItem>>> {
    if (snaps.isEmpty()) return emptyList()
    val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
    val yesterday = today.minusDays(1)
    val sameYearFormatter = DateTimeFormatter.ofPattern("MMM d")
    val fullFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy")

    val grouped = LinkedHashMap<String, MutableList<SnapItem>>()
    for (snap in snaps) {
        val date = Instant.ofEpochMilli(snap.createdAtEpochMs).atZone(zoneId).toLocalDate()
        val label = when (date) {
            today -> "Today"
            yesterday -> "Yesterday"
            else -> if (date.year == today.year) {
                date.format(sameYearFormatter)
            } else {
                date.format(fullFormatter)
            }
        }
        grouped.getOrPut(label) { mutableListOf() }.add(snap)
    }
    return grouped.entries.map { (k, v) -> k to v.toList() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManageFriendsSheet(
    myFriendCode: String,
    generatedInviteCode: String?,
    friends: List<Friend>,
    statusMessage: String? = null,
    onDismiss: () -> Unit,
    onCreateInviteCode: () -> Unit,
    onAddFriend: (String) -> Unit,
    onAcceptFriendRequest: (String) -> Unit,
    onDeclineFriendRequest: (String) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onSetFriendPassphrase: (String, String) -> Unit
) {
    val context = LocalContext.current
    val incomingRequests = friends.filter { it.status == FriendStatus.PENDING }
    val connectedFriends = friends.filter {
        it.status == FriendStatus.ACTIVE || it.status == FriendStatus.REQUESTED
    }
    var codeInput by remember { mutableStateOf("") }
    var copiedInvite by remember(generatedInviteCode) { mutableStateOf(false) }
    val inviteQr = remember(generatedInviteCode) {
        generatedInviteCode?.takeIf { it.isNotBlank() }?.let { InviteQr.bitmap(it) }
    }
    var passphraseTarget by remember { mutableStateOf<Friend?>(null) }
    var removeTarget by remember { mutableStateOf<Friend?>(null) }
    val displayedStatus = statusMessage?.takeUnless {
        !generatedInviteCode.isNullOrBlank() && it.startsWith("Invite code ", ignoreCase = true)
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetGesturesEnabled = false,
        dragHandle = null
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
            Text("Friends", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "Your friend code: $myFriendCode",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            val hasInvite = !generatedInviteCode.isNullOrBlank()
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Invite a friend",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        if (hasInvite) {
                            TextButton(onClick = onCreateInviteCode) {
                                Text("New code")
                            }
                        }
                    }

                    if (!hasInvite) {
                        Text(
                            text = "Single-use code, expires in seven days.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onCreateInviteCode,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Generate invite")
                        }
                    } else {
                        val codeText = generatedInviteCode.orEmpty()
                        inviteQr?.let { qr ->
                            Image(
                                bitmap = qr.asImageBitmap(),
                                contentDescription = "Invite QR code",
                                modifier = Modifier
                                    .size(156.dp)
                                    .background(Color.White)
                                    .padding(6.dp)
                            )
                        }
                        Text(
                            text = codeText,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("Kith invite code", codeText))
                                    copiedInvite = true
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                        Text(
                            text = if (copiedInvite) "Copied to clipboard" else "Tap the code to copy",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                val shareText =
                                    "Join me on Kith. Use invite code $codeText. It is single-use and expires in 7 days."
                                val qr = inviteQr
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    if (qr != null) {
                                        val dir = java.io.File(context.cacheDir, "invite-cards").apply { mkdirs() }
                                        val file = java.io.File(dir, "$codeText.png")
                                        file.outputStream().use { out ->
                                            qr.compress(android.graphics.Bitmap.CompressFormat.PNG, 95, out)
                                        }
                                        type = "image/png"
                                        putExtra(
                                            Intent.EXTRA_STREAM,
                                            FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                file
                                            )
                                        )
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    } else {
                                        type = "text/plain"
                                    }
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(send, "Share invite"))
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Share invite")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it },
                    label = { Text("Friend code") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        onAddFriend(codeInput)
                        codeInput = ""
                    },
                    enabled = codeInput.isNotBlank(),
                    modifier = Modifier.height(52.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }

            AnimatedVisibility(
                visible = !displayedStatus.isNullOrBlank(),
                enter = expandVertically(KithMotion.page()) + fadeIn(KithMotion.effects()),
                exit = shrinkVertically(KithMotion.page()) + fadeOut(KithMotion.effects())
            ) {
                val msg = displayedStatus.orEmpty()
                val isError = msg.contains("could not", ignoreCase = true) ||
                    msg.contains("cannot", ignoreCase = true) ||
                    msg.contains("no allowlisted", ignoreCase = true) ||
                    msg.contains("permission", ignoreCase = true) ||
                    msg.contains("invalid", ignoreCase = true) ||
                    msg.contains("fail", ignoreCase = true)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (incomingRequests.isNotEmpty()) {
                    item {
                        Text("Requests", style = MaterialTheme.typography.titleMedium)
                    }
                    items(incomingRequests, key = { "request-${it.uid}" }) { friend ->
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
                                Text(friend.displayName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${friend.friendCode} wants to connect",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onAcceptFriendRequest(friend.uid) },
                                        modifier = Modifier.height(44.dp)
                                    ) {
                                        Text("Accept")
                                    }
                                    OutlinedButton(
                                        onClick = { onDeclineFriendRequest(friend.uid) },
                                        modifier = Modifier.height(44.dp)
                                    ) {
                                        Text("Decline")
                                    }
                                }
                            }
                        }
                    }
                }

                if (connectedFriends.isEmpty() && incomingRequests.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("No friends yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Add someone using their KITH friend code above.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                items(connectedFriends, key = { it.uid }) { friend ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(friend.displayName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = when {
                                        friend.status == FriendStatus.REQUESTED ->
                                            "${friend.friendCode} - Waiting for them to accept"
                                        friend.hasPassphraseConfigured ->
                                            "${friend.friendCode} - Key saved locally"
                                        else ->
                                            "${friend.friendCode} - Password needed"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = { passphraseTarget = friend },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Key, contentDescription = "Set Encryption Key")
                                }
                                IconButton(
                                    onClick = { removeTarget = friend },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove Friend",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    val target = passphraseTarget
    if (target != null) {
        FriendPassphraseDialog(
            friendName = target.displayName,
            onSave = { passphrase ->
                onSetFriendPassphrase(target.uid, passphrase)
                passphraseTarget = null
            },
            onDismiss = { passphraseTarget = null }
        )
    }

    removeTarget?.let { ex ->
        FriendRemovalDialog(
            friendName = ex.displayName,
            onRemove = {
                onRemoveFriend(ex.uid)
                removeTarget = null
            },
            onDismiss = { removeTarget = null }
        )
    }
}

@Composable
internal fun FriendRemovalDialog(
    friendName: String,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Remove $friendName?") },
        text = {
            Text(
                "You will stop seeing each other's snaps, and the shared passwords stored on this phone are deleted. This cannot be undone."
            )
        },
        confirmButton = {
            Button(onClick = onRemove) {
                Text("Remove")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

internal fun isFriendPassphraseValid(passphrase: String): Boolean = passphrase.isNotBlank()

@Composable
internal fun FriendPassphraseDialog(
    friendName: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var passphraseText by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Encryption password for $friendName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Stored only in Android Keystore on this phone. Share this password directly with $friendName so they can decrypt snaps you send.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = passphraseText,
                    onValueChange = { passphraseText = it },
                    singleLine = true,
                    label = { Text("Shared password") }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isFriendPassphraseValid(passphraseText)) {
                        onSave(passphraseText)
                    }
                },
                enabled = isFriendPassphraseValid(passphraseText)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsAndUpdateSheet(
    currentUser: KithUser,
    appearanceMode: AppearanceMode,
    paletteStyle: PaletteStyle,
    hapticsEnabled: Boolean,
    appIcon: AppIconOption,
    isFirebaseConfigured: Boolean,
    isCheckingUpdate: Boolean,
    updateStatus: UpdateCheckResult?,
    onConnectGoogleDrive: (String) -> Unit,
    onDisconnectGoogleDrive: () -> Unit,
    onSetAppearanceMode: (AppearanceMode) -> Unit,
    onSetPaletteStyle: (PaletteStyle) -> Unit,
    onSelectAppIcon: (AppIconOption) -> Unit,
    onSetHapticsEnabled: (Boolean) -> Unit,
    onCheckForUpdate: () -> Unit,
    onInstallUpdate: (Context, ReleaseManifest) -> Unit,
    onSignOut: () -> Unit,
    onExportMemories: (Uri) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var driveError by remember { mutableStateOf<String?>(null) }
    var isConnectingDrive by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) onExportMemories(uri)
    }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        isConnectingDrive = false
        when (val outcome = GoogleDriveAuthHelper.handleConsentResult(
            context,
            activityResult.resultCode,
            activityResult.data
        )) {
            is DriveAuthOutcome.Authorized -> {
                driveError = null
                onConnectGoogleDrive(outcome.accessToken)
            }
            is DriveAuthOutcome.NeedsConsent -> Unit
            is DriveAuthOutcome.Failed -> {
                driveError = outcome.message
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text("Close")
                }
            }

            // Appearance card (Light / Dark / System + Lavender / Dynamic)
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Appearance", style = MaterialTheme.typography.titleLarge)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AppearanceMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = appearanceMode == mode,
                                onClick = { onSetAppearanceMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = AppearanceMode.entries.size
                                ),
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    Text("Color Theme", style = MaterialTheme.typography.labelMedium)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        PaletteStyle.entries.forEachIndexed { index, style ->
                            SegmentedButton(
                                selected = paletteStyle == style,
                                onClick = { onSetPaletteStyle(style) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = PaletteStyle.entries.size
                                ),
                                label = { Text(style.label) }
                            )
                        }
                    }
                    Text(
                        text = if (paletteStyle == PaletteStyle.DYNAMIC) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                "Uses your phone wallpaper colors (Material You)."
                            } else {
                                "Dynamic colors require Android 12+; using Lavender on this device."
                            }
                        } else {
                            "Soft pastel lavender theme."
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AppIconPickerCard(
                selectedIcon = appIcon,
                onSelectIcon = onSelectAppIcon
            )

            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Haptics", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Subtle feedback for navigation, capture and sending.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = hapticsEnabled,
                        modifier = Modifier.testTag("haptics-switch"),
                        onCheckedChange = onSetHapticsEnabled
                    )
                }
            }

            val notificationPrefs = remember { NotificationPreferences(context) }
            var quietEnabled by remember { mutableStateOf(notificationPrefs.quietHoursEnabled()) }
            var quietStart by remember { mutableStateOf(notificationPrefs.quietStartMinutes()) }
            var quietEnd by remember { mutableStateOf(notificationPrefs.quietEndMinutes()) }

            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Quiet hours", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "Pause new-snap notifications inside this window.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = quietEnabled,
                            modifier = Modifier.testTag("quiet-hours-switch"),
                            onCheckedChange = {
                                quietEnabled = it
                                notificationPrefs.setQuietHoursEnabled(it)
                            }
                        )
                    }
                    if (quietEnabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    TimePickerDialog(
                                        context,
                                        { _, hour, minute ->
                                            quietStart = hour * 60 + minute
                                            notificationPrefs.setQuietStartMinutes(quietStart)
                                        },
                                        quietStart / 60,
                                        quietStart % 60,
                                        true
                                    ).show()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("From ${QuietHours.format(quietStart)}")
                            }
                            OutlinedButton(
                                onClick = {
                                    TimePickerDialog(
                                        context,
                                        { _, hour, minute ->
                                            quietEnd = hour * 60 + minute
                                            notificationPrefs.setQuietEndMinutes(quietEnd)
                                        },
                                        quietEnd / 60,
                                        quietEnd % 60,
                                        true
                                    ).show()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("To ${QuietHours.format(quietEnd)}")
                            }
                        }
                    }
                    Text(
                        text = "Outside quiet hours Kith sends one summary for new snaps.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Export my memories", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Writes every moment this phone can decrypt to a plaintext zip. Keep it somewhere safe.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { exportLauncher.launch("kith-memories.zip") },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Export to zip")
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (currentUser.driveConnected) {
                            "Google Drive Connected (My Drive/${currentUser.driveFolderName}/)"
                        } else {
                            "Connect Your Google Drive"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = if (currentUser.driveConnected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Text(
                        text = "Creates one encrypted Kith/ folder at your Drive root using drive.file scope. Kith cannot see any other files on your Drive.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isFirebaseConfigured) {
                        Text(
                            text = "Local preview mode (drop google-services.json into app/ for live Firebase)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (driveError != null) {
                        Text(
                            text = driveError.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (currentUser.driveConnected) {
                        OutlinedButton(
                            onClick = onDisconnectGoogleDrive,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Disconnect Google Drive")
                        }
                    } else {
                        Button(
                            onClick = {
                                if (!isFirebaseConfigured) {
                                    onConnectGoogleDrive("local-preview-drive-token")
                                } else {
                                    isConnectingDrive = true
                                    scope.launch {
                                        when (val outcome = GoogleDriveAuthHelper.requestDriveAccess(context)) {
                                            is DriveAuthOutcome.Authorized -> {
                                                isConnectingDrive = false
                                                driveError = null
                                                onConnectGoogleDrive(outcome.accessToken)
                                            }
                                            is DriveAuthOutcome.NeedsConsent -> {
                                                driveConsentLauncher.launch(outcome.intentSenderRequest)
                                            }
                                            is DriveAuthOutcome.Failed -> {
                                                isConnectingDrive = false
                                                driveError = outcome.message
                                            }
                                        }
                                    }
                                }
                            },
                            enabled = !isConnectingDrive,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text(if (isConnectingDrive) "Connecting..." else "Connect My Google Drive")
                        }
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "App Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Text(
                        text = "Checks GitHub Releases (kith-releases/version.json) and verifies SHA-256 before installing.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onCheckForUpdate,
                        enabled = !isCheckingUpdate,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(if (isCheckingUpdate) "Checking GitHub..." else "Check for Updates")
                    }
                    if (updateStatus is UpdateCheckResult.UpdateAvailable) {
                        Button(
                            onClick = { onInstallUpdate(context, updateStatus.manifest) },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Download & Verify ${updateStatus.manifest.versionName}")
                        }
                    }
                }
            }

            TextButton(
                onClick = {
                    onDismiss()
                    onSignOut()
                },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Sign Out")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AppIconPickerCard(
    selectedIcon: AppIconOption,
    onSelectIcon: (AppIconOption) -> Unit
) {
    val haptics = rememberKithHaptics()
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("App Icon", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Choose how Kith appears on your home screen. Launchers may take a moment to refresh.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppIconOption.entries.forEach { option ->
                    val selected = option == selectedIcon
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .selectable(
                                selected = selected,
                                onClick = {
                                    haptics.selection()
                                    onSelectIcon(option)
                                },
                                role = Role.RadioButton
                            ),
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 14.dp)
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .align(Alignment.TopEnd)
                                )
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AppIconBadge(
                                    option = option,
                                    size = 56.dp,
                                    cornerRadius = 15.dp
                                )
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = option.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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
private fun CreateGroupDialog(
    friends: List<Friend>,
    onDismiss: () -> Unit,
    onCreate: (String, List<String>) -> Unit
) {
    var groupName by remember { mutableStateOf("") }
    val selectedIds = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Friend Group") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = KithDomainRules.sanitizeGroupName(it) },
                    singleLine = true,
                    label = { Text("Group name") }
                )
                Text("Members", style = MaterialTheme.typography.labelMedium)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    friends.forEach { friend ->
                        val checked = friend.uid in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    if (checked) {
                                        selectedIds.remove(friend.uid)
                                    } else if (selectedIds.size < KithDomainRules.MAX_GROUP_MEMBERS - 1) {
                                        selectedIds.add(friend.uid)
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                enabled = checked ||
                                    selectedIds.size < KithDomainRules.MAX_GROUP_MEMBERS - 1,
                                onCheckedChange = {
                                    if (checked) {
                                        selectedIds.remove(friend.uid)
                                    } else if (selectedIds.size < KithDomainRules.MAX_GROUP_MEMBERS - 1) {
                                        selectedIds.add(friend.uid)
                                    }
                                }
                            )
                            Text(friend.displayName)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(groupName, selectedIds.toList()) },
                enabled = groupName.isNotBlank() && selectedIds.isNotEmpty()
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
