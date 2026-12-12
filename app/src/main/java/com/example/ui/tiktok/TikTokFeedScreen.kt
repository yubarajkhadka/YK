package com.example.ui.tiktok

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.ReelItem
import com.example.data.UserProfile
import com.example.data.loadProfileBitmap
import kotlinx.coroutines.delay
import java.io.File

private enum class FeedTab(val label: String) {
    FOLLOWING("Following"),
    FOR_YOU("For You")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TikTokFeedScreen(
    reels: List<ReelItem>,
    profile: UserProfile,
    initialReelId: String?,
    onClearInitialReelId: () -> Unit,
    onToggleLike: (String, Boolean) -> Unit,
    onToggleSave: (String) -> Unit,
    onAddComment: (String, String) -> Unit,
    onIncrementView: (String) -> Unit,
    onShare: (ReelItem) -> Unit,
    onDeleteReel: (ReelItem) -> Unit,
    onReportViolation: (ReelItem, String) -> Unit = { reel, _ -> onDeleteReel(reel) },
    onOpenUpload: () -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(FeedTab.FOR_YOU) }
    var isMuted by remember { mutableStateOf(false) }
    var activeCommentReelId by remember { mutableStateOf<String?>(null) }
    var commentDraft by remember { mutableStateOf("") }
    var reelPendingDelete by remember { mutableStateOf<ReelItem?>(null) }
    var reelPendingReport by remember { mutableStateOf<ReelItem?>(null) }
    val viewedIds = remember { mutableSetOf<String>() }

    val displayedReels = remember(reels, activeTab, profile.followingList) {
        when (activeTab) {
            FeedTab.FOR_YOU -> reels
            FeedTab.FOLLOWING -> {
                val handles = profile.followingList.map { it.lowercase().removePrefix("@").replace(" ", "_") }.toSet()
                if (handles.isEmpty()) emptyList()
                else reels.filter { reel ->
                    val creatorHandle = reel.creatorName.lowercase().replace(" ", "_")
                    creatorHandle in handles || profile.followingList.any { it.equals(reel.creatorName, ignoreCase = true) }
                }
            }
        }
    }

    val avatarBitmap = remember(profile.photoPath) {
        loadProfileBitmap(profile.photoPath)?.asImageBitmap()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val showAd = activeTab == FeedTab.FOR_YOU
        if (displayedReels.isEmpty() && showAd) {
            SponsoredAdPage(
                isActive = true,
                onOpenUpload = onOpenUpload,
                modifier = Modifier.fillMaxSize()
            )
        } else if (displayedReels.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.1f),
                    modifier = Modifier.size(88.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.VideoLibrary,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "No videos from Following",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Add people to your Following list in Profile or switch to For You.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = { activeTab = FeedTab.FOR_YOU },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFE2C55),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                    modifier = Modifier.testTag("feed_primary_cta_button")
                ) {
                    Text(
                        text = "Go to For You",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            val adPageIndex = if (showAd) 1 else -1
            val totalPages = displayedReels.size + if (showAd) 1 else 0
            fun reelIndexForPage(page: Int): Int {
                if (!showAd || page < adPageIndex) return page
                return page - 1
            }
            fun pageForReelIndex(reelIdx: Int): Int {
                if (!showAd || reelIdx < adPageIndex) return reelIdx
                return reelIdx + 1
            }

            val initialPage = remember(initialReelId, totalPages) {
                if (initialReelId == null) 0
                else {
                    val idx = displayedReels.indexOfFirst { it.id == initialReelId }
                    if (idx >= 0) pageForReelIndex(idx) else 0
                }
            }
            val pagerState = rememberPagerState(
                initialPage = initialPage,
                pageCount = { totalPages }
            )

            LaunchedEffect(initialReelId, totalPages) {
                if (initialReelId != null) {
                    val idx = displayedReels.indexOfFirst { it.id == initialReelId }
                    if (idx >= 0) pagerState.scrollToPage(pageForReelIndex(idx))
                    onClearInitialReelId()
                }
            }

            LaunchedEffect(pagerState.currentPage, totalPages, activeTab) {
                if (pagerState.currentPage == adPageIndex) return@LaunchedEffect
                val active = displayedReels.getOrNull(reelIndexForPage(pagerState.currentPage)) ?: return@LaunchedEffect
                if (viewedIds.add(active.id)) {
                    onIncrementView(active.id)
                }
            }

            VerticalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("tiktok_vertical_pager")
            ) { page ->
                val isCurrentPage = pagerState.currentPage == page && !pagerState.isScrollInProgress
                if (showAd && page == adPageIndex) {
                    SponsoredAdPage(
                        isActive = isCurrentPage,
                        onOpenUpload = onOpenUpload,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val reel = displayedReels[reelIndexForPage(page)]
                    TikTokPlayerPage(
                        reel = reel,
                        profile = profile,
                        avatarBitmap = avatarBitmap,
                        isActive = isCurrentPage,
                        isMuted = isMuted,
                        onToggleMute = { isMuted = !isMuted },
                        onToggleLike = { onToggleLike(reel.id, false) },
                        onDoubleTapLike = { onToggleLike(reel.id, true) },
                        onToggleSave = { onToggleSave(reel.id) },
                        onOpenComments = {
                            activeCommentReelId = reel.id
                            commentDraft = ""
                        },
                        onShare = {
                            onShare(reel)
                            val shareText = buildString {
                                if (reel.caption.isNotBlank()) append(reel.caption).append("\n\n")
                                append("Shared from TikDay by ${reel.creatorName}")
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(intent, "Share Video"))
                            }
                        },
                        onDeleteRequest = { reelPendingDelete = reel },
                        onReportRequest = { reelPendingReport = reel },
                        onOpenProfile = onOpenProfile
                    )
                }
            }
        }

        // Authentic TikTok Top Bar overlay: LIVE | Following | For You + Search icon
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .align(Alignment.TopCenter)
        ) {
            val isLiveUnlocked = profile.followersList.size >= MIN_FOLLOWERS_FOR_LIVE
            Surface(
                onClick = onOpenLive,
                shape = RoundedCornerShape(8.dp),
                color = if (isLiveUnlocked) Color(0xFFFF6B35) else Color.Black.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, if (isLiveUnlocked) Color(0xFFFF6B35) else Color.White.copy(alpha = 0.3f)),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .testTag("feed_live_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = if (isLiveUnlocked) "LIVE" else "LIVE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                FeedTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { activeTab = tab }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("feed_tab_${tab.name.lowercase()}")
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.62f)
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .width(26.dp)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) Color.White else Color.Transparent)
                        )
                    }
                }
            }

            IconButton(
                onClick = onOpenDiscover,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(40.dp)
                    .testTag("feed_search_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }

    // Comments modal bottom sheet
    val activeCommentReel = reels.find { it.id == activeCommentReelId }
    if (activeCommentReel != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeCommentReelId = null },
            sheetState = sheetState,
            containerColor = Color(0xFF141625),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "${activeCommentReel.comments.size} comments",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                Spacer(modifier = Modifier.height(10.dp))

                if (activeCommentReel.comments.isEmpty()) {
                    Text(
                        text = "No comments yet. Be the first to comment!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(activeCommentReel.comments, key = { it.id }) { comment ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = comment.author,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF00D4AA)
                                )
                                Text(
                                    text = comment.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = commentDraft,
                        onValueChange = { if (it.length <= 240) commentDraft = it },
                        placeholder = { Text("Add comment…", color = Color.White.copy(alpha = 0.5f)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tiktok_comment_input")
                    )
                    IconButton(
                        onClick = {
                            val trimmed = commentDraft.trim()
                            if (trimmed.isNotEmpty()) {
                                onAddComment(activeCommentReel.id, trimmed)
                                commentDraft = ""
                            }
                        },
                        enabled = commentDraft.isNotBlank(),
                        modifier = Modifier.testTag("tiktok_comment_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send comment",
                            tint = if (commentDraft.isNotBlank()) Color(0xFFFF6B35)
                            else Color.White.copy(alpha = 0.4f)
                        )
                    }
                }
            }
        }
    }

    // Delete confirmation
    reelPendingDelete?.let { pending ->
        AlertDialog(
            onDismissRequest = { reelPendingDelete = null },
            title = { Text(stringResource(R.string.reels_delete_title)) },
            text = { Text(stringResource(R.string.reels_delete_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        reelPendingDelete = null
                        onDeleteReel(pending)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFF6B35))
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { reelPendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
    // Report / Safety violation dialog
    reelPendingReport?.let { target ->
        AlertDialog(
            onDismissRequest = { reelPendingReport = null },
            containerColor = Color(0xFF1A1D2E),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = { Text("Report Video", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Reporting a video as sexual or adult content will immediately delete the video and ban the uploader's ID.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                    Button(
                        onClick = {
                            reelPendingReport = null
                            onReportViolation(target, "Sexual / Adult Content Violation")
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFE2C55),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("report_sexual_content_button")
                    ) {
                        Text("Sexual / Adult Content (Delete & Ban ID)", fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { reelPendingReport = null }) {
                    Text(stringResource(R.string.action_cancel), color = Color.White.copy(alpha = 0.75f))
                }
            },
            confirmButton = {}
        )
    }
}

@Composable
private fun TikTokPlayerPage(
    reel: ReelItem,
    profile: UserProfile,
    avatarBitmap: androidx.compose.ui.graphics.ImageBitmap?,
    isActive: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onToggleLike: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onToggleSave: () -> Unit,
    onOpenComments: () -> Unit,
    onShare: () -> Unit,
    onDeleteRequest: () -> Unit,
    onReportRequest: () -> Unit,
    onOpenProfile: () -> Unit
) {
    var isPausedByUser by remember(reel.id) { mutableStateOf(false) }
    var showHeartBurst by remember { mutableStateOf(false) }
    var mediaPlayerRef by remember(reel.id) { mutableStateOf<MediaPlayer?>(null) }
    var videoViewRef by remember(reel.id) { mutableStateOf<VideoView?>(null) }

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(650L)
            showHeartBurst = false
        }
    }

    LaunchedEffect(isActive, isPausedByUser) {
        val vv = videoViewRef ?: return@LaunchedEffect
        if (isActive && !isPausedByUser) {
            runCatching { if (!vv.isPlaying) vv.start() }
        } else {
            runCatching { if (vv.isPlaying) vv.pause() }
        }
    }

    LaunchedEffect(isMuted, mediaPlayerRef) {
        val vol = if (isMuted) 0f else 1f
        runCatching { mediaPlayerRef?.setVolume(vol, vol) }
    }

    DisposableEffect(reel.id) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
            mediaPlayerRef = null
            videoViewRef = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(reel.id) {
                detectTapGestures(
                    onTap = { isPausedByUser = !isPausedByUser },
                    onDoubleTap = {
                        onDoubleTapLike()
                        showHeartBurst = true
                    }
                )
            }
    ) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    videoViewRef = this
                    setVideoURI(Uri.fromFile(File(reel.videoPath)))
                    setOnPreparedListener { mp ->
                        mediaPlayerRef = mp
                        mp.isLooping = true
                        val vol = if (isMuted) 0f else 1f
                        mp.setVolume(vol, vol)
                        if (isActive && !isPausedByUser) {
                            start()
                        }
                    }
                }
            },
            update = { view -> videoViewRef = view },
            modifier = Modifier
                .fillMaxSize()
                .align(Alignment.Center)
        )

        // Bottom dark scrim gradient
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                    )
                )
        )

        // Paused icon
        AnimatedVisibility(
            visible = isPausedByUser,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.45f),
                modifier = Modifier.size(74.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Paused",
                        tint = Color.White,
                        modifier = Modifier.size(46.dp)
                    )
                }
            }
        }

        // Double-tap heart animation
        AnimatedVisibility(
            visible = showHeartBurst,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = Color(0xFFFF6B35),
                modifier = Modifier.size(100.dp)
            )
        }

        // Right-side TikTok action rail
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                onClick = onOpenProfile,
                shape = CircleShape,
                color = profile.avatarColor.color,
                border = BorderStroke(2.dp, Color.White),
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (avatarBitmap != null) {
                        Image(
                            bitmap = avatarBitmap,
                            contentDescription = "Creator profile",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    } else {
                        Text(
                            text = reel.creatorName.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            ActionRailItem(
                icon = if (reel.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                tint = if (reel.isLiked) Color(0xFFFF6B35) else Color.White,
                label = reel.likesCount.toString(),
                onClick = onToggleLike,
                tag = "tiktok_like_button"
            )

            ActionRailItem(
                icon = Icons.Rounded.ChatBubbleOutline,
                tint = Color.White,
                label = reel.comments.size.toString(),
                onClick = onOpenComments,
                tag = "tiktok_comment_button"
            )

            ActionRailItem(
                icon = if (reel.isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                tint = if (reel.isSaved) Color(0xFFFACC15) else Color.White,
                label = if (reel.isSaved) "Saved" else "Save",
                onClick = onToggleSave,
                tag = "tiktok_save_button"
            )

            ActionRailItem(
                icon = Icons.Rounded.Share,
                tint = Color.White,
                label = reel.sharesCount.toString(),
                onClick = onShare,
                tag = "tiktok_share_button"
            )

            ActionRailItem(
                icon = if (isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                tint = Color.White,
                label = if (isMuted) "Muted" else "Audio",
                onClick = onToggleMute,
                tag = "tiktok_mute_button"
            )

            ActionRailItem(
                icon = Icons.Rounded.Flag,
                tint = Color(0xFFFE2C55),
                label = "Report",
                onClick = onReportRequest,
                tag = "tiktok_report_button"
            )

            ActionRailItem(
                icon = Icons.Rounded.DeleteOutline,
                tint = Color.White.copy(alpha = 0.8f),
                label = "Delete",
                onClick = onDeleteRequest,
                tag = "tiktok_delete_button"
            )
        }

        // Bottom-left creator & caption info
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 14.dp, end = 84.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = if (profile.username.isNotBlank()) "@${profile.displayUsername}"
                else "@${reel.creatorName.lowercase().replace(" ", "_")}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.clickable(onClick = onOpenProfile)
            )
            if (reel.caption.isNotBlank()) {
                Text(
                    text = reel.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.94f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Original sound - ${reel.creatorName} · ${reel.viewsCount} views",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ActionRailItem(
    icon: ImageVector,
    tint: Color,
    label: String,
    onClick: () -> Unit,
    tag: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick)
                .testTag(tag),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(30.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
    }
}
