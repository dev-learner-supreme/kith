package com.arun.kith.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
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
import com.arun.kith.data.model.SnapMediaType
import com.arun.kith.ui.AppIconBadge
import com.arun.kith.ui.MemoriesSegment
import com.arun.kith.ui.KithMotion
import com.arun.kith.ui.rememberKithHaptics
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
    onSignOut: () -> Unit
) {
    var showFriendsSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    BackHandler(enabled = showSettingsSheet) { showSettingsSheet = false }
    var showCreateGroupDialog by remember { mutableStateOf(false) }

    val selectedBubble = (friendBubbles + groupBubbles).firstOrNull { it.id == selectedBubbleId }
    BackHandler(enabled = selectedBubble != null) { onOpenBubble(null) }

    if (selectedBubble != null) {
        MemoryBubbleDetailView(
            bubble = selectedBubble,
            onBack = { onOpenBubble(null) },
            onOpenSnap = onOpenSnap
        )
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

        if (segment == MemoriesSegment.GROUPS) {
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
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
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
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun MemoryBubbleCard(
    bubble: MemoryBubble,
    onClick: () -> Unit
) {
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
                                if (index == 0) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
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
    onBack: () -> Unit,
    onOpenSnap: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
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
                Text(
                    text = bubble.title,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = bubble.participantNames.joinToString(", "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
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
            LazyColumn(
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(bubble.snaps, key = { it.id }) { snap ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenSnap(snap.id) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val reactionEmoji = KithReactions.displaySymbol(snap.reactionBadge)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(snap.senderName, style = MaterialTheme.typography.titleMedium)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (reactionEmoji != null) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = reactionEmoji,
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (snap.mediaType == SnapMediaType.VIDEO_PIP) {
                                            "3s clip (${"%.1fs".format(snap.durationMs / 1000f)})"
                                        } else {
                                            "Dual photo"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Text(
                                text = KithDomainRules.formatHumanDate(snap.createdAtEpochMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (snap.caption.isNotBlank()) {
                                Text(snap.caption, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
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
    var passphraseTarget by remember { mutableStateOf<Friend?>(null) }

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

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Invite Someone to Kith", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Generate a single-use invite code so any friend you choose can unlock the app.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onCreateInviteCode,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Generate Invite Code")
                    }
                    if (!generatedInviteCode.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Kith invite code", generatedInviteCode))
                                copiedInvite = true
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text(if (copiedInvite) "Copied $generatedInviteCode" else "Copy $generatedInviteCode")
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

            if (!statusMessage.isNullOrBlank()) {
                val isError = statusMessage.contains("could not", ignoreCase = true) ||
                    statusMessage.contains("cannot", ignoreCase = true) ||
                    statusMessage.contains("no allowlisted", ignoreCase = true) ||
                    statusMessage.contains("permission", ignoreCase = true) ||
                    statusMessage.contains("invalid", ignoreCase = true) ||
                    statusMessage.contains("fail", ignoreCase = true)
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
                        text = statusMessage,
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
                                    onClick = { onRemoveFriend(friend.uid) },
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
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var driveError by remember { mutableStateOf<String?>(null) }
    var isConnectingDrive by remember { mutableStateOf(false) }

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
                        onCheckedChange = onSetHapticsEnabled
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
                                    if (checked) selectedIds.remove(friend.uid) else selectedIds.add(friend.uid)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (checked) selectedIds.remove(friend.uid) else selectedIds.add(friend.uid)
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
