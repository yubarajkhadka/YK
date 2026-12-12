package com.example.ui.tiktok

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ContentModeration
import com.example.data.ModerationStore
import com.example.data.ProfileStore
import com.example.data.ReelComment
import com.example.data.ReelItem
import com.example.data.ReelStore
import com.example.data.UserProfile
import com.example.ui.chat.MessagesHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class TikTokTab {
    HOME,
    DISCOVER,
    INBOX,
    PROFILE
}

@Composable
fun TikTokApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val profileStore = remember { ProfileStore(context) }
    val reelStore = remember { ReelStore(context) }
    val moderationStore = remember { ModerationStore(context) }

    var activeTab by remember { mutableStateOf(TikTokTab.HOME) }
    var profile by remember { mutableStateOf(profileStore.load()) }
    var reels by remember { mutableStateOf(reelStore.loadAll()) }
    var targetReelId by remember { mutableStateOf<String?>(null) }
    var moderationState by remember { mutableStateOf(moderationStore.loadState()) }
    var showAccountBannedDialog by remember { mutableStateOf(false) }

    var pendingVideoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCaption by remember { mutableStateOf("") }
    var isImporting by remember { mutableStateOf(false) }

    var showLiveHubDialog by remember { mutableStateOf(false) }
    var showLiveLockedDialog by remember { mutableStateOf(false) }
    var showLiveStartDialog by remember { mutableStateOf(false) }
    var liveTitleDraft by remember { mutableStateOf("") }
    var isLiveActive by remember { mutableStateOf(false) }

    fun handleOpenWatchLive() {
        showLiveHubDialog = true
    }

    fun handleOpenHostLive() {
        if (moderationState.isAccountBanned) {
            showAccountBannedDialog = true
            return
        }
        if (profile.followersList.size >= MIN_FOLLOWERS_FOR_LIVE) {
            liveTitleDraft = ""
            showLiveStartDialog = true
        } else {
            showLiveLockedDialog = true
        }
    }

    val creatorName = profile.name.trim().ifBlank { "TikDay User" }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingVideoUri = uri
            pendingCaption = ""
        }
    }

    fun launchUploadPicker() {
        if (moderationState.isAccountBanned) {
            showAccountBannedDialog = true
            return
        }
        if (!isImporting) {
            videoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
            )
        }
    }

    fun showFeedback(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    fun updateReels(transform: (List<ReelItem>) -> List<ReelItem>) {
        val next = transform(reels)
        reels = next
        reelStore.saveAll(next)
    }

    fun saveProfile(next: UserProfile) {
        profileStore.save(next)
        profile = next
        showFeedback("Profile updated")
    }

    fun handlePickPhoto(uri: Uri) {
        scope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                profileStore.importProfilePhoto(uri)
            }
            if (savedPath != null) {
                val updated = profile.copy(photoPath = savedPath)
                profileStore.save(updated)
                profile = updated
                showFeedback("Profile photo updated")
            } else {
                showFeedback("Could not load selected photo")
            }
        }
    }

    fun handleRemovePhoto() {
        if (profile.photoPath.isBlank()) return
        val oldPath = profile.photoPath
        scope.launch {
            withContext(Dispatchers.IO) { profileStore.deletePhotoFile(oldPath) }
            val updated = profile.copy(photoPath = "")
            profileStore.save(updated)
            profile = updated
            showFeedback("Profile photo removed")
        }
    }

    fun toggleLike(reelId: String, forceLikeOnly: Boolean) {
        updateReels { list ->
            list.map { item ->
                if (item.id != reelId) item
                else if (forceLikeOnly && item.isLiked) item
                else {
                    val nowLiked = if (forceLikeOnly) true else !item.isLiked
                    val delta = when {
                        nowLiked && !item.isLiked -> 1
                        !nowLiked && item.isLiked -> -1
                        else -> 0
                    }
                    item.copy(
                        isLiked = nowLiked,
                        likesCount = (item.likesCount + delta).coerceAtLeast(0)
                    )
                }
            }
        }
    }

    fun toggleSave(reelId: String) {
        updateReels { list ->
            list.map { item ->
                if (item.id == reelId) item.copy(isSaved = !item.isSaved) else item
            }
        }
    }

    fun addComment(reelId: String, text: String) {
        val comment = ReelComment(author = creatorName, text = text)
        updateReels { list ->
            list.map { item ->
                if (item.id == reelId) item.copy(comments = item.comments + comment) else item
            }
        }
    }

    fun incrementView(reelId: String) {
        updateReels { list ->
            list.map { item ->
                if (item.id == reelId) item.copy(viewsCount = item.viewsCount + 1) else item
            }
        }
    }

    fun incrementShare(reel: ReelItem) {
        updateReels { list ->
            list.map { item ->
                if (item.id == reel.id) item.copy(sharesCount = item.sharesCount + 1) else item
            }
        }
    }

    fun deleteReel(target: ReelItem) {
        updateReels { it.filterNot { item -> item.id == target.id } }
        scope.launch(Dispatchers.IO) { reelStore.deleteVideoFile(target.videoPath) }
        showFeedback("Video deleted")
    }

    fun openReelInFeed(reelId: String) {
        targetReelId = reelId
        activeTab = TikTokTab.HOME
    }

    if (isLiveActive) {
        BackHandler { isLiveActive = false }
        TikTokLiveScreen(
            profile = profile,
            liveTitle = liveTitleDraft.trim(),
            onEndLive = {
                isLiveActive = false
                showFeedback("LIVE ended")
            }
        )
        return
    }

    BackHandler(enabled = activeTab != TikTokTab.HOME) {
        activeTab = TikTokTab.HOME
    }

    Scaffold(
        containerColor = Color.Black,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            TikTokBottomBar(
                activeTab = activeTab,
                isUploading = isImporting,
                onSelectTab = { activeTab = it },
                onCreateClick = { launchUploadPicker() }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color.Black)
        ) {
            when (activeTab) {
                TikTokTab.HOME -> TikTokFeedScreen(
                    reels = reels,
                    profile = profile,
                    initialReelId = targetReelId,
                    onClearInitialReelId = { targetReelId = null },
                    onToggleLike = ::toggleLike,
                    onToggleSave = ::toggleSave,
                    onAddComment = ::addComment,
                    onIncrementView = ::incrementView,
                    onShare = ::incrementShare,
                    onDeleteReel = ::deleteReel,
                    onReportViolation = { reel, reason ->
                        deleteReel(reel)
                        if (reel.creatorName.equals(creatorName, ignoreCase = true) ||
                            (profile.username.isNotBlank() && reel.creatorName.equals(profile.username, ignoreCase = true))
                        ) {
                            moderationStore.banAccount(reason, creatorId = creatorName, username = profile.username)
                            moderationState = moderationStore.loadState()
                            showAccountBannedDialog = true
                        } else {
                            moderationStore.recordViolationForCreator(reel.creatorName, reason)
                            moderationState = moderationStore.loadState()
                        }
                        showFeedback("Video deleted and account ID banned.")
                    },
                    onOpenUpload = { launchUploadPicker() },
                    onOpenDiscover = { activeTab = TikTokTab.DISCOVER },
                    onOpenProfile = { activeTab = TikTokTab.PROFILE },
                    onOpenLive = ::handleOpenWatchLive
                )

                TikTokTab.DISCOVER -> TikTokDiscoverScreen(
                    reels = reels,
                    onOpenReel = ::openReelInFeed
                )

                TikTokTab.INBOX -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    MessagesHost(
                        fallbackDisplayName = profile.name,
                        onFeedback = ::showFeedback
                    )
                }

                TikTokTab.PROFILE -> TikTokProfileScreen(
                    profile = profile,
                    reels = reels,
                    onSaveProfile = ::saveProfile,
                    onPickPhoto = ::handlePickPhoto,
                    onRemovePhoto = ::handleRemovePhoto,
                    onOpenReel = ::openReelInFeed,
                    onAddComment = ::addComment,
                    onShareReel = ::incrementShare,
                    onOpenUpload = { launchUploadPicker() },
                    onOpenLive = ::handleOpenHostLive,
                    onFeedback = ::showFeedback
                )
            }
        }
    }

    // Caption dialog after selecting a video
    pendingVideoUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingVideoUri = null },
            title = { Text("Post Video") },
            text = {
                OutlinedTextField(
                    value = pendingCaption,
                    onValueChange = { if (it.length <= 200) pendingCaption = it },
                    placeholder = { Text("Write a caption for your video…") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tiktok_upload_caption_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val caption = pendingCaption.trim()
                        pendingVideoUri = null
                        if (ContentModeration.containsExplicitContent(caption)) {
                            moderationStore.banAccount(
                                reason = "Sexual / Adult content is strictly prohibited on TikDay.",
                                creatorId = creatorName,
                                username = profile.username
                            )
                            moderationState = moderationStore.loadState()
                            showAccountBannedDialog = true
                            showFeedback("Video blocked & account ID banned!")
                            return@Button
                        }
                        isImporting = true
                        scope.launch {
                            val savedPath = withContext(Dispatchers.IO) {
                                reelStore.importVideo(uri)
                            }
                            isImporting = false
                            if (savedPath != null) {
                                val newItem = ReelItem(
                                    videoPath = savedPath,
                                    caption = caption,
                                    creatorName = creatorName
                                )
                                updateReels { listOf(newItem) + it }
                                targetReelId = newItem.id
                                activeTab = TikTokTab.HOME
                                showFeedback("Video posted!")
                            } else {
                                showFeedback("Could not import selected video")
                            }
                        }
                    },
                    modifier = Modifier.testTag("tiktok_upload_post_button")
                ) {
                    Text("Post")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingVideoUri = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAccountBannedDialog) {
        AlertDialog(
            onDismissRequest = { showAccountBannedDialog = false },
            containerColor = Color(0xFF1A1D2E),
            titleContentColor = Color(0xFFFE2C55),
            textContentColor = Color.White.copy(alpha = 0.9f),
            title = { Text("Account ID Banned", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    moderationState.banReason.ifBlank {
                        "Your account ID has been banned for violating TikDay's zero-tolerance policy against sexual or adult content. Violating videos have been deleted and uploading/LIVE are disabled."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = { showAccountBannedDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFE2C55),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("account_banned_ok_button")
                ) {
                    Text("OK", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Watch Others LIVE dialog (opened from Home LIVE button; open to everyone)
    if (showLiveHubDialog) {
        AlertDialog(
            onDismissRequest = { showLiveHubDialog = false },
            title = { Text("Watch LIVE") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Live Streams",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "No creators are LIVE right now. Whenever someone goes LIVE on TikDay, you can watch them here even with 0 followers.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = "Tip: To start your own LIVE broadcast, go to your Profile and tap Go LIVE (requires $MIN_FOLLOWERS_FOR_LIVE followers).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showLiveHubDialog = false },
                    modifier = Modifier.testTag("watch_live_close_button")
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showLiveHubDialog = false
                        activeTab = TikTokTab.INBOX
                    }
                ) {
                    Text("Open Inbox")
                }
            }
        )
    }

    // LIVE locked dialog (< 50 followers)
    if (showLiveLockedDialog) {
        val currentFollowers = profile.followersList.size
        val remaining = (MIN_FOLLOWERS_FOR_LIVE - currentFollowers).coerceAtLeast(0)
        val progress = (currentFollowers.toFloat() / MIN_FOLLOWERS_FOR_LIVE.toFloat()).coerceIn(0f, 1f)
        AlertDialog(
            onDismissRequest = { showLiveLockedDialog = false },
            title = { Text("LIVE Locked") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("LIVE unlocks at $MIN_FOLLOWERS_FOR_LIVE followers. You need $remaining more follower${if (remaining == 1) "" else "s"} to go LIVE.")
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .height(10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFFFF6B35))
                        )
                    }
                    Text(
                        text = "$currentFollowers / $MIN_FOLLOWERS_FOR_LIVE followers",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLiveLockedDialog = false
                        activeTab = TikTokTab.PROFILE
                    }
                ) {
                    Text("Go to Profile")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLiveLockedDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    // Start LIVE dialog (>= 50 followers)
    if (showLiveStartDialog) {
        AlertDialog(
            onDismissRequest = { showLiveStartDialog = false },
            title = { Text("Go LIVE") },
            text = {
                OutlinedTextField(
                    value = liveTitleDraft,
                    onValueChange = { if (it.length <= 80) liveTitleDraft = it },
                    placeholder = { Text("Add a title for your LIVE…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLiveStartDialog = false
                        isLiveActive = true
                    }
                ) {
                    Text("Start LIVE")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLiveStartDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun TikTokBottomBar(
    activeTab: TikTokTab,
    isUploading: Boolean,
    onSelectTab: (TikTokTab) -> Unit,
    onCreateClick: () -> Unit
) {
    Surface(
        color = Color.Black,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(58.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            TikTokNavItem(
                label = "Home",
                selected = activeTab == TikTokTab.HOME,
                selectedIcon = Icons.Rounded.Home,
                unselectedIcon = Icons.Outlined.Home,
                onClick = { onSelectTab(TikTokTab.HOME) },
                tag = "tiktok_nav_home",
                modifier = Modifier.weight(1f)
            )
            TikTokNavItem(
                label = "Discover",
                selected = activeTab == TikTokTab.DISCOVER,
                selectedIcon = Icons.Rounded.Search,
                unselectedIcon = Icons.Outlined.Search,
                onClick = { onSelectTab(TikTokTab.DISCOVER) },
                tag = "tiktok_nav_discover",
                modifier = Modifier.weight(1f)
            )

            // Signature TikTok layered + Create button
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onCreateClick)
                    .testTag("tiktok_nav_create"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .offset(x = (-3).dp)
                        .width(42.dp)
                        .height(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color(0xFF25F4EE))
                )
                Box(
                    modifier = Modifier
                        .offset(x = 3.dp)
                        .width(42.dp)
                        .height(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color(0xFFFE2C55))
                )
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    if (isUploading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color.Black,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Upload video",
                            tint = Color.Black,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            TikTokNavItem(
                label = "Inbox",
                selected = activeTab == TikTokTab.INBOX,
                selectedIcon = Icons.Rounded.ChatBubble,
                unselectedIcon = Icons.Outlined.ChatBubbleOutline,
                onClick = { onSelectTab(TikTokTab.INBOX) },
                tag = "tiktok_nav_inbox",
                modifier = Modifier.weight(1f)
            )
            TikTokNavItem(
                label = "Profile",
                selected = activeTab == TikTokTab.PROFILE,
                selectedIcon = Icons.Rounded.Person,
                unselectedIcon = Icons.Outlined.Person,
                onClick = { onSelectTab(TikTokTab.PROFILE) },
                tag = "tiktok_nav_profile",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TikTokNavItem(
    label: String,
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val contentColor = if (selected) Color.White else Color.White.copy(alpha = 0.58f)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) selectedIcon else unselectedIcon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1
        )
    }
}
