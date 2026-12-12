package com.example.ui.reels

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.ReelComment
import com.example.data.ReelItem
import com.example.data.ReelStore
import com.example.data.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReelsScreen(
    profile: UserProfile,
    initialReelId: String? = null,
    onBack: () -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reelStore = remember { ReelStore(context) }

    var reels by remember { mutableStateOf(reelStore.loadAll()) }
    var isMuted by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }
    var pendingVideoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCaption by remember { mutableStateOf("") }
    var activeCommentReelId by remember { mutableStateOf<String?>(null) }
    var commentDraft by remember { mutableStateOf("") }
    var reelPendingDelete by remember { mutableStateOf<ReelItem?>(null) }
    val viewedIds = remember { mutableSetOf<String>() }

    val creatorName = profile.name.trim().ifBlank { "You" }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingVideoUri = uri
            pendingCaption = ""
        }
    }

    fun launchVideoPicker() {
        videoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
        )
    }

    fun updateReels(transform: (List<ReelItem>) -> List<ReelItem>) {
        val next = transform(reels)
        reels = next
        reelStore.saveAll(next)
    }

    fun toggleLike(reelId: String, forceLikeOnly: Boolean = false) {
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (reels.isEmpty()) {
            // Clean TikTok-style empty state
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.size(88.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.VideoLibrary,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(42.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = stringResource(R.string.reels_empty_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.reels_empty_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = { launchVideoPicker() },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFF2D55),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                    modifier = Modifier.testTag("reels_add_first_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.reels_add_first),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            val initialPage = remember(initialReelId, reels.size) {
                if (initialReelId == null) 0
                else reels.indexOfFirst { it.id == initialReelId }.coerceAtLeast(0)
            }
            val pagerState = rememberPagerState(
                initialPage = initialPage,
                pageCount = { reels.size }
            )

            LaunchedEffect(pagerState.currentPage, reels.size) {
                val activeReel = reels.getOrNull(pagerState.currentPage) ?: return@LaunchedEffect
                if (viewedIds.add(activeReel.id)) {
                    updateReels { list ->
                        list.map { item ->
                            if (item.id == activeReel.id) item.copy(viewsCount = item.viewsCount + 1)
                            else item
                        }
                    }
                }
            }

            VerticalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("reels_vertical_pager")
            ) { page ->
                val reel = reels[page]
                val isCurrentPage = pagerState.currentPage == page && !pagerState.isScrollInProgress

                ReelPlayerPage(
                    reel = reel,
                    isActive = isCurrentPage,
                    isMuted = isMuted,
                    avatarColor = profile.avatarColor.color,
                    onToggleMute = { isMuted = !isMuted },
                    onToggleLike = { toggleLike(reel.id) },
                    onDoubleTapLike = { toggleLike(reel.id, forceLikeOnly = true) },
                    onOpenComments = {
                        activeCommentReelId = reel.id
                        commentDraft = ""
                    },
                    onShare = {
                        updateReels { list ->
                            list.map { item ->
                                if (item.id == reel.id) item.copy(sharesCount = item.sharesCount + 1)
                                else item
                            }
                        }
                        val shareText = buildString {
                            if (reel.caption.isNotBlank()) append(reel.caption).append("\n\n")
                            append("Shared from TikDay Reels by ${reel.creatorName}")
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(intent, "Share Reel"))
                        }
                    },
                    onDeleteRequest = { reelPendingDelete = reel }
                )
            }
        }

        // Top overlay header (Back, Title, Upload)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f),
                    modifier = Modifier
                        .size(42.dp)
                        .testTag("reels_back_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.reels_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Surface(
                onClick = { if (!isImporting) launchVideoPicker() },
                shape = RoundedCornerShape(50),
                color = Color(0xFFFF2D55),
                modifier = Modifier.testTag("reels_upload_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isImporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.reels_upload),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.reels_upload),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }

    // Caption dialog after selecting a video
    pendingVideoUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingVideoUri = null },
            title = { Text("Post Reel") },
            text = {
                OutlinedTextField(
                    value = pendingCaption,
                    onValueChange = { if (it.length <= 200) pendingCaption = it },
                    placeholder = { Text(stringResource(R.string.reels_caption_hint)) },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reel_caption_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val captionToSave = pendingCaption.trim()
                        pendingVideoUri = null
                        isImporting = true
                        scope.launch {
                            val savedPath = withContext(Dispatchers.IO) {
                                reelStore.importVideo(uri)
                            }
                            isImporting = false
                            if (savedPath != null) {
                                val newItem = ReelItem(
                                    videoPath = savedPath,
                                    caption = captionToSave,
                                    creatorName = creatorName
                                )
                                updateReels { listOf(newItem) + it }
                                onFeedback("Reel uploaded")
                            } else {
                                onFeedback("Could not import selected video")
                            }
                        }
                    },
                    modifier = Modifier.testTag("reel_post_confirm_button")
                ) {
                    Text("Post")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingVideoUri = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Comments modal bottom sheet
    val activeCommentReel = reels.find { it.id == activeCommentReelId }
    if (activeCommentReel != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeCommentReelId = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "${stringResource(R.string.reels_comments_title)} (${activeCommentReel.comments.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(10.dp))

                if (activeCommentReel.comments.isEmpty()) {
                    Text(
                        text = "No comments yet. Be the first to comment!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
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
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = comment.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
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
                        placeholder = { Text(stringResource(R.string.reels_comment_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reel_comment_input")
                    )
                    IconButton(
                        onClick = {
                            val trimmed = commentDraft.trim()
                            if (trimmed.isNotEmpty()) {
                                val newComment = ReelComment(author = creatorName, text = trimmed)
                                updateReels { list ->
                                    list.map {
                                        if (it.id == activeCommentReel.id) {
                                            it.copy(comments = it.comments + newComment)
                                        } else it
                                    }
                                }
                                commentDraft = ""
                            }
                        },
                        enabled = commentDraft.isNotBlank(),
                        modifier = Modifier.testTag("reel_comment_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send comment",
                            tint = if (commentDraft.isNotBlank()) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    // Delete reel confirmation dialog
    reelPendingDelete?.let { pending ->
        AlertDialog(
            onDismissRequest = { reelPendingDelete = null },
            title = { Text(stringResource(R.string.reels_delete_title)) },
            text = { Text(stringResource(R.string.reels_delete_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        reelPendingDelete = null
                        updateReels { it.filterNot { item -> item.id == pending.id } }
                        scope.launch(Dispatchers.IO) {
                            reelStore.deleteVideoFile(pending.videoPath)
                        }
                        onFeedback("Reel deleted")
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("reel_confirm_delete_button")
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
}

@Composable
private fun ReelPlayerPage(
    reel: ReelItem,
    isActive: Boolean,
    isMuted: Boolean,
    avatarColor: Color,
    onToggleMute: () -> Unit,
    onToggleLike: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onOpenComments: () -> Unit,
    onShare: () -> Unit,
    onDeleteRequest: () -> Unit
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
            update = { view ->
                videoViewRef = view
            },
            modifier = Modifier
                .fillMaxSize()
                .align(Alignment.Center)
        )

        // Subtle dark gradient scrim at bottom for readable text
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                    )
                )
        )

        // Paused icon overlay
        AnimatedVisibility(
            visible = isPausedByUser,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.5f),
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Paused",
                        tint = Color.White,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }
        }

        // Double-tap heart burst overlay
        AnimatedVisibility(
            visible = showHeartBurst,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = Color(0xFFFF2D55),
                modifier = Modifier.size(96.dp)
            )
        }

        // Right-side TikTok action rail
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = avatarColor,
                border = BorderStroke(2.dp, Color.White),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = reel.creatorName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            ReelActionIcon(
                icon = if (reel.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                tint = if (reel.isLiked) Color(0xFFFF2D55) else Color.White,
                label = reel.likesCount.toString(),
                onClick = onToggleLike,
                tag = "reel_like_button"
            )

            ReelActionIcon(
                icon = Icons.Rounded.ChatBubbleOutline,
                tint = Color.White,
                label = reel.comments.size.toString(),
                onClick = onOpenComments,
                tag = "reel_comment_button"
            )

            ReelActionIcon(
                icon = if (isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                tint = Color.White,
                label = if (isMuted) "Muted" else "Sound",
                onClick = onToggleMute,
                tag = "reel_mute_button"
            )

            ReelActionIcon(
                icon = Icons.Rounded.Share,
                tint = Color.White,
                label = "Share",
                onClick = onShare,
                tag = "reel_share_button"
            )

            ReelActionIcon(
                icon = Icons.Rounded.DeleteOutline,
                tint = Color.White.copy(alpha = 0.85f),
                label = "Delete",
                onClick = onDeleteRequest,
                tag = "reel_delete_button"
            )
        }

        // Bottom-left creator & caption info
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, end = 86.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "@${reel.creatorName.lowercase().replace(" ", "_")}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Original Audio · TikDay Reels",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "· ${reel.viewsCount} views",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ReelActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    label: String,
    onClick: () -> Unit,
    tag: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.35f),
            modifier = Modifier
                .size(46.dp)
                .testTag(tag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
    }
}
