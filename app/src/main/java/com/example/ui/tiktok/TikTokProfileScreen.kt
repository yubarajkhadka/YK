package com.example.ui.tiktok

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Female
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Male
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.AvatarColorOption
import com.example.data.GenderOption
import com.example.data.ProfileStore
import com.example.data.ReelItem
import com.example.data.SocialListTab
import com.example.data.UserProfile
import com.example.data.loadProfileBitmap
import com.example.data.loadVideoThumbnail
import com.example.ui.chat.onGoogleSignInClicked
import com.example.ui.chat.signOutFromChat
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class ProfileContentTab(val icon: ImageVector, val label: String) {
    VIDEOS(Icons.Rounded.GridOn, "Videos"),
    LIKED(Icons.Rounded.Favorite, "Liked"),
    SAVED(Icons.Rounded.Bookmark, "Saved")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TikTokProfileScreen(
    profile: UserProfile,
    reels: List<ReelItem>,
    onSaveProfile: (UserProfile) -> Unit,
    onPickPhoto: (Uri) -> Unit,
    onRemovePhoto: () -> Unit,
    onOpenReel: (String) -> Unit,
    onAddComment: (String, String) -> Unit,
    onShareReel: (ReelItem) -> Unit,
    onOpenUpload: () -> Unit,
    onOpenLive: () -> Unit,
    onFeedback: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val profileStore = remember { ProfileStore(context) }

    var firebaseUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isSigningIn by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            firebaseUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    fun startGoogleAccountFlow() {
        if (isSigningIn) return
        isSigningIn = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = {
                isSigningIn = false
                showAccountSheet = false
                val user = Firebase.auth.currentUser
                firebaseUser = user
                if (user != null) {
                    val needsName = profile.name.isBlank() ||
                        profile.name.equals("Your Name", ignoreCase = true) ||
                        profile.name.equals("TikDay User", ignoreCase = true)
                    val updatedName = if (needsName && !user.displayName.isNullOrBlank()) {
                        user.displayName!!.trim()
                    } else {
                        profile.name
                    }
                    val updatedEmail = if (profile.email.isBlank() && !user.email.isNullOrBlank()) {
                        user.email!!.trim()
                    } else {
                        profile.email
                    }
                    if (updatedName != profile.name || updatedEmail != profile.email) {
                        onSaveProfile(profile.copy(name = updatedName, email = updatedEmail))
                    }
                }
                onFeedback("Account connected!")
            },
            onAuthError = { error ->
                isSigningIn = false
                onFeedback(error)
            },
            onAuthCancelled = {
                isSigningIn = false
            }
        )
    }

    var activeContentTab by remember { mutableStateOf(ProfileContentTab.VIDEOS) }
    var showEditSheet by remember { mutableStateOf(false) }
    var activeSocialTab by remember { mutableStateOf<SocialListTab?>(null) }
    var newSocialEntry by remember { mutableStateOf("") }
    var activeCommentReelId by remember { mutableStateOf<String?>(null) }
    var commentDraft by remember { mutableStateOf("") }

    val avatarBitmap = remember(profile.photoPath) {
        loadProfileBitmap(profile.photoPath)?.asImageBitmap()
    }
    val totalLikes = remember(reels) { reels.sumOf { it.likesCount } }
    val likedReels = remember(reels) { reels.filter { it.isLiked } }
    val savedReels = remember(reels) { reels.filter { it.isSaved } }
    val tabReels = when (activeContentTab) {
        ProfileContentTab.VIDEOS -> reels
        ProfileContentTab.LIKED -> likedReels
        ProfileContentTab.SAVED -> savedReels
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickPhoto(uri)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E0F1A))
            .statusBarsPadding()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top header bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            IconButton(
                onClick = { showAccountSheet = true },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(38.dp)
                    .testTag("tiktok_profile_account_button")
            ) {
                Icon(
                    imageVector = if (firebaseUser != null) Icons.Rounded.CheckCircle else Icons.Rounded.AccountCircle,
                    contentDescription = if (firebaseUser != null) "Account connected" else "Create account",
                    tint = if (firebaseUser != null) Color(0xFF25F4EE) else Color.White
                )
            }
            Text(
                text = profile.name.trim().ifBlank { "TikDay User" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center)
            )
            IconButton(
                onClick = { showEditSheet = true },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(38.dp)
                    .testTag("tiktok_profile_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = "Edit profile",
                    tint = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Centered 96dp circular avatar with photo picker badge
        Box(
            modifier = Modifier
                .size(96.dp)
                .clickable {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
                .testTag("tiktok_profile_avatar")
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(profile.avatarColor.color)
                    .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                    .align(Alignment.Center),
                contentAlignment = Alignment.Center
            ) {
                if (avatarBitmap != null) {
                    Image(
                        bitmap = avatarBitmap,
                        contentDescription = "Profile photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                } else if (profile.initials.isNotEmpty()) {
                    Text(
                        text = profile.initials,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = Color(0xFF00D4AA),
                border = BorderStroke(2.dp, Color(0xFF0E0F1A)),
                modifier = Modifier
                    .size(28.dp)
                    .align(Alignment.BottomEnd)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = "Change photo",
                        tint = Color.Black,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // @username
        Text(
            text = if (profile.username.isNotBlank()) "@${profile.displayUsername}" else "@add_username",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.92f),
            modifier = Modifier
                .clickable { showEditSheet = true }
                .testTag("tiktok_profile_username")
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Following | Followers | Friends | Likes row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TikTokProfileStat(
                count = profile.followingList.size,
                label = "Following",
                onClick = {
                    activeSocialTab = SocialListTab.FOLLOWING
                    newSocialEntry = ""
                },
                modifier = Modifier.weight(1f)
            )
            TikTokProfileStat(
                count = profile.followersList.size,
                label = "Followers",
                onClick = {
                    activeSocialTab = SocialListTab.FOLLOWERS
                    newSocialEntry = ""
                },
                modifier = Modifier.weight(1f)
            )
            TikTokProfileStat(
                count = profile.friendsList.size,
                label = "Friends",
                onClick = {
                    activeSocialTab = SocialListTab.FRIENDS
                    newSocialEntry = ""
                },
                modifier = Modifier.weight(1f)
            )
            TikTokProfileStat(
                count = totalLikes,
                label = "Likes",
                onClick = { activeContentTab = ProfileContentTab.LIKED },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Action buttons row: Edit profile | Share profile | Add friend
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { showEditSheet = true },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF22253A),
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                modifier = Modifier.testTag("tiktok_edit_profile_button")
            ) {
                Text("Edit profile", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = {
                    val shareText = buildString {
                        append("Check out ${profile.name.ifBlank { "me" }} on TikDay!")
                        if (profile.username.isNotBlank()) append(" @${profile.displayUsername}")
                    }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    runCatching { context.startActivity(Intent.createChooser(intent, "Share profile")) }
                },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                modifier = Modifier.testTag("tiktok_share_profile_button")
            ) {
                Text("Share profile", fontWeight = FontWeight.SemiBold)
            }
            Surface(
                onClick = {
                    activeSocialTab = SocialListTab.FRIENDS
                    newSocialEntry = ""
                },
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF22253A),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PersonAdd,
                        contentDescription = "Add friends",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val liveUnlocked = profile.followersList.size >= MIN_FOLLOWERS_FOR_LIVE
        Surface(
            onClick = onOpenLive,
            shape = RoundedCornerShape(50),
            color = if (liveUnlocked) Color(0xFFFF6B35) else Color(0xFF1E2133),
            border = BorderStroke(1.dp, if (liveUnlocked) Color(0xFFFF6B35) else Color.White.copy(alpha = 0.2f)),
            modifier = Modifier.testTag("profile_go_live_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (liveUnlocked) Icons.Rounded.VideoLibrary else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (liveUnlocked) "Go LIVE"
                    else "LIVE (${profile.followersList.size}/$MIN_FOLLOWERS_FOR_LIVE followers)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (firebaseUser == null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF1A1D2E),
                border = BorderStroke(1.dp, Color(0xFF25F4EE).copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("profile_create_account_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFFE2C55).copy(alpha = 0.18f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = null,
                                tint = Color(0xFFFE2C55),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Create TikDay Account",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Sign in with Google to save your account & chat live.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.68f)
                        )
                    }
                    Button(
                        onClick = { startGoogleAccountFlow() },
                        enabled = !isSigningIn,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFE2C55),
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("profile_create_account_button")
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Create", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        } else {
            Surface(
                onClick = { showAccountSheet = true },
                shape = RoundedCornerShape(50),
                color = Color(0xFF1A1D2E),
                border = BorderStroke(1.dp, Color(0xFF25F4EE).copy(alpha = 0.4f)),
                modifier = Modifier.testTag("profile_connected_account_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF25F4EE),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = firebaseUser?.email ?: "Account Connected",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Gender / Role / Bio
        if (profile.gender != GenderOption.UNSPECIFIED || profile.role.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (profile.gender != GenderOption.UNSPECIFIED) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF1E2133)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (profile.gender == GenderOption.MALE) Icons.Rounded.Male else Icons.Rounded.Female,
                                contentDescription = null,
                                tint = if (profile.gender == GenderOption.MALE) Color(0xFF00D4AA) else Color(0xFFFF6B35),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = profile.gender.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
                if (profile.role.isNotBlank()) {
                    Text(
                        text = profile.role,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF00D4AA)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = profile.bio.ifBlank { "Tap Edit profile to add a bio." },
            style = MaterialTheme.typography.bodySmall,
            color = if (profile.bio.isNotBlank()) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.45f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        )

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.credit_made_by),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.5f)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // 3-Tab Strip: Videos | Liked | Saved
        HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
        Row(modifier = Modifier.fillMaxWidth()) {
            ProfileContentTab.entries.forEach { tab ->
                val selected = activeContentTab == tab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { activeContentTab = tab }
                        .padding(top = 10.dp)
                        .testTag("profile_tab_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (selected) Color.White else Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(2.dp)
                            .background(if (selected) Color.White else Color.Transparent)
                    )
                }
            }
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

        Spacer(modifier = Modifier.height(6.dp))

        // 3-column video grid
        if (tabReels.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 44.dp, horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideoLibrary,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.4f),
                    modifier = Modifier.size(38.dp)
                )
                Text(
                    text = when (activeContentTab) {
                        ProfileContentTab.VIDEOS -> "No videos uploaded yet"
                        ProfileContentTab.LIKED -> "No liked videos yet"
                        ProfileContentTab.SAVED -> "No saved videos yet"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.65f)
                )
                if (activeContentTab == ProfileContentTab.VIDEOS) {
                    TextButton(onClick = onOpenUpload) {
                        Text("Upload your first video", color = Color(0xFFFF6B35))
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabReels.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rowItems.forEach { reel ->
                            TikTokProfileVideoTile(
                                reel = reel,
                                onClick = { onOpenReel(reel.id) },
                                onCommentClick = {
                                    activeCommentReelId = reel.id
                                    commentDraft = ""
                                },
                                onShareClick = {
                                    onShareReel(reel)
                                    val shareText = buildString {
                                        if (reel.caption.isNotBlank()) append(reel.caption).append("\n\n")
                                        append("Shared from TikDay by ${reel.creatorName}")
                                    }
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(intent, "Share Video")) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    // Comments dialog
    val activeCommentReel = reels.find { it.id == activeCommentReelId }
    if (activeCommentReel != null) {
        AlertDialog(
            onDismissRequest = { activeCommentReelId = null },
            title = { Text("Comments (${activeCommentReel.comments.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (activeCommentReel.comments.isEmpty()) {
                        Text(
                            text = "No comments yet. Add one below!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(activeCommentReel.comments, key = { it.id }) { comment ->
                                Column {
                                    Text(comment.author, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(comment.text, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = commentDraft,
                            onValueChange = { if (it.length <= 240) commentDraft = it },
                            placeholder = { Text("Add a comment…") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val trimmed = commentDraft.trim()
                                if (trimmed.isNotEmpty()) {
                                    onAddComment(activeCommentReel.id, trimmed)
                                    commentDraft = ""
                                }
                            },
                            enabled = commentDraft.isNotBlank()
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { activeCommentReelId = null }) { Text("Done") }
            }
        )
    }

    // Social list dialog (Following / Followers / Friends)
    activeSocialTab?.let { tab ->
        val currentList = when (tab) {
            SocialListTab.FOLLOWING -> profile.followingList
            SocialListTab.FOLLOWERS -> profile.followersList
            SocialListTab.FRIENDS -> profile.friendsList
        }
        fun saveList(updated: List<String>) {
            val next = when (tab) {
                SocialListTab.FOLLOWING -> profile.copy(followingList = updated)
                SocialListTab.FOLLOWERS -> profile.copy(followersList = updated)
                SocialListTab.FRIENDS -> profile.copy(friendsList = updated)
            }
            onSaveProfile(next)
        }
        AlertDialog(
            onDismissRequest = { activeSocialTab = null },
            title = { Text("${tab.label} (${currentList.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newSocialEntry,
                            onValueChange = { if (it.length <= 40) newSocialEntry = it },
                            placeholder = { Text("Add @username or name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val cleaned = newSocialEntry.trim()
                                if (cleaned.isNotEmpty() && currentList.none { it.equals(cleaned, ignoreCase = true) }) {
                                    saveList(currentList + cleaned)
                                    newSocialEntry = ""
                                }
                            },
                            enabled = newSocialEntry.isNotBlank()
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = "Add")
                        }
                    }
                    if (currentList.isEmpty()) {
                        Text("No ${tab.label.lowercase()} yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(currentList, key = { it }) { person ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(person, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    IconButton(onClick = { saveList(currentList.filterNot { it == person }) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { activeSocialTab = null }) { Text("Done") } }
        )
    }

    // Full Edit Profile Sheet (Name & Username 7-day lock + unique username + Photo + Gender + Bio)
    if (showEditSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var name by remember(profile) { mutableStateOf(profile.name) }
        var username by remember(profile) { mutableStateOf(profile.username) }
        var usernameError by remember { mutableStateOf<String?>(null) }
        var role by remember(profile) { mutableStateOf(profile.role) }
        var email by remember(profile) { mutableStateOf(profile.email) }
        var phone by remember(profile) { mutableStateOf(profile.phone) }
        var bio by remember(profile) { mutableStateOf(profile.bio) }
        var gender by remember(profile) { mutableStateOf(profile.gender) }
        var avatarColor by remember(profile) { mutableStateOf(profile.avatarColor) }

        val nowMillis = remember(profile) { System.currentTimeMillis() }
        val canEditName = profile.canChangeName(nowMillis)
        val canEditUsername = profile.canChangeUsername(nowMillis)

        ModalBottomSheet(
            onDismissRequest = { showEditSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Edit Profile", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (avatarBitmap != null) "Change photo" else "Add photo")
                    }
                    if (avatarBitmap != null) {
                        TextButton(onClick = onRemovePhoto, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                            Text("Remove photo")
                        }
                    }
                }

                // Avatar color picker
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AvatarColorOption.entries.forEach { option ->
                        val selected = option == avatarColor
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(option.color)
                                .then(if (selected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                .clickable { avatarColor = option },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) Icon(Icons.Rounded.Check, contentDescription = option.label, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { if (canEditName) name = it },
                    enabled = canEditName,
                    label = { Text("Name") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    trailingIcon = if (!canEditName) { { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) } } else null,
                    supportingText = {
                        Text(
                            text = if (!canEditName) "Locked · Change again in ${profile.remainingNameLockLabel(nowMillis)}"
                            else "Can be changed once every 7 days",
                            color = if (!canEditName) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        if (canEditUsername) {
                            username = UserProfile.sanitizeUsername(it)
                            usernameError = null
                        }
                    },
                    enabled = canEditUsername,
                    isError = usernameError != null,
                    label = { Text("Username") },
                    leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null) },
                    trailingIcon = if (!canEditUsername) { { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) } } else null,
                    supportingText = {
                        Text(
                            text = when {
                                usernameError != null -> usernameError!!
                                !canEditUsername -> "Locked · Change again in ${profile.remainingUsernameLockLabel(nowMillis)}"
                                else -> "Must be unique · Can change once every 7 days"
                            },
                            color = if (usernameError != null || !canEditUsername) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Male / Female gender chips
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = gender == GenderOption.MALE,
                        onClick = { gender = if (gender == GenderOption.MALE) GenderOption.UNSPECIFIED else GenderOption.MALE },
                        leadingIcon = { Icon(Icons.Rounded.Male, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("Male") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = gender == GenderOption.FEMALE,
                        onClick = { gender = if (gender == GenderOption.FEMALE) GenderOption.UNSPECIFIED else GenderOption.FEMALE },
                        leadingIcon = { Icon(Icons.Rounded.Female, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("Female") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFFFE4E6), selectedLabelColor = Color(0xFFBE123C)),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text("Role / Title") },
                    leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { v -> phone = v.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' } },
                    label = { Text("Phone Number") },
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Bio") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = { showEditSheet = false }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val saveTime = System.currentTimeMillis()
                            val finalName = if (canEditName) name.trim() else profile.name
                            val finalUsername = if (canEditUsername) UserProfile.sanitizeUsername(username) else profile.username

                            if (canEditUsername && finalUsername.isNotBlank() && profileStore.isUsernameTaken(finalUsername, profile)) {
                                usernameError = "This username is already taken. Try another one."
                                return@Button
                            }

                            onSaveProfile(
                                profile.copy(
                                    name = finalName,
                                    username = finalUsername,
                                    role = role.trim(),
                                    email = email.trim(),
                                    phone = phone.trim(),
                                    bio = bio.trim(),
                                    gender = gender,
                                    avatarColor = avatarColor,
                                    nameChangedAt = if (canEditName && finalName.isNotBlank() && finalName != profile.name) saveTime else profile.nameChangedAt,
                                    usernameChangedAt = if (canEditUsername && finalUsername.isNotBlank() && finalUsername != profile.username) saveTime else profile.usernameChangedAt
                                )
                            )
                            showEditSheet = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6B35), contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Save", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showAccountSheet) {
        AlertDialog(
            onDismissRequest = { showAccountSheet = false },
            containerColor = Color(0xFF1A1D2E),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = {
                Text(
                    text = if (firebaseUser != null) "Your TikDay Account" else "Create TikDay Account",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                if (firebaseUser == null) {
                    Text("Sign in with Google to create your TikDay account, keep your profile details synced, and chat live with friends.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Connected with Google",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF25F4EE),
                            fontWeight = FontWeight.SemiBold
                        )
                        if (!firebaseUser?.displayName.isNullOrBlank()) {
                            Text(
                                text = firebaseUser?.displayName.orEmpty(),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (!firebaseUser?.email.isNullOrBlank()) {
                            Text(
                                text = firebaseUser?.email.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (firebaseUser == null) {
                    Button(
                        onClick = { startGoogleAccountFlow() },
                        enabled = !isSigningIn,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFE2C55),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("account_dialog_google_button")
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Continue with Google", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Button(
                        onClick = {
                            showAccountSheet = false
                            showSignOutConfirm = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFE2C55),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("account_dialog_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sign out", fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccountSheet = false }) {
                    Text("Close", color = Color.White.copy(alpha = 0.75f))
                }
            }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            containerColor = Color(0xFF1A1D2E),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = { Text("Sign out?", fontWeight = FontWeight.Bold) },
            text = { Text("You can sign back in anytime with your Google account.") },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirm = false
                        signOutFromChat(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = {
                                firebaseUser = null
                                onFeedback("Signed out")
                            }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFE2C55),
                        contentColor = Color.White
                    )
                ) {
                    Text("Sign out", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("Cancel", color = Color.White.copy(alpha = 0.75f))
                }
            }
        )
    }
}

@Composable
private fun TikTokProfileStat(
    count: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.65f)
        )
    }
}

@Composable
private fun TikTokProfileVideoTile(
    reel: ReelItem,
    onClick: () -> Unit,
    onCommentClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var thumbBitmap by remember(reel.videoPath) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(reel.videoPath) {
        thumbBitmap = withContext(Dispatchers.IO) {
            loadVideoThumbnail(reel.videoPath)?.asImageBitmap()
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF18181B))
                .clickable(onClick = onClick)
        ) {
            if (thumbBitmap != null) {
                Image(
                    bitmap = thumbBitmap!!,
                    contentDescription = reel.caption.ifBlank { "Video" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier
                        .size(28.dp)
                        .align(Alignment.Center)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))))
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 5.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                    Text(reel.viewsCount.toString(), style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Icon(
                        Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = if (reel.isLiked) Color(0xFFFF6B35) else Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(reel.likesCount.toString(), style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 3.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onCommentClick)
                    .padding(horizontal = 3.dp, vertical = 2.dp)
            ) {
                Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "Comments", tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(13.dp))
                Text(reel.comments.size.toString(), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onShareClick)
                    .padding(horizontal = 3.dp, vertical = 2.dp)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = "Share", tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(13.dp))
                Text(reel.sharesCount.toString(), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
            }
        }
    }
}
