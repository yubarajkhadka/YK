package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Female
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Male
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Upcoming
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AvatarColorOption
import com.example.data.CalendarEventEntity
import com.example.data.DayDate
import com.example.data.EventCategory
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import com.example.data.GenderOption
import com.example.data.ProfileStore
import com.example.data.ReelComment
import com.example.data.ReelItem
import com.example.data.ReelStore
import com.example.data.SocialListTab
import com.example.data.UserProfile
import com.example.data.loadProfileBitmap
import com.example.data.loadVideoThumbnail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSheet(
    liveToday: DayDate,
    profile: UserProfile,
    events: List<CalendarEventEntity>,
    onSaveProfile: (UserProfile) -> Unit,
    onPickPhoto: (Uri) -> Unit,
    onRemovePhoto: () -> Unit,
    onOpenReel: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val profileStore = remember { ProfileStore(context) }
    val reelStore = remember { ReelStore(context) }
    var uploadedReels by remember { mutableStateOf(reelStore.loadAll()) }
    val totalLikes = remember(uploadedReels) { uploadedReels.sumOf { it.likesCount } }
    val totalViews = remember(uploadedReels) { uploadedReels.sumOf { it.viewsCount } }
    val totalComments = remember(uploadedReels) { uploadedReels.sumOf { it.comments.size } }
    val totalShares = remember(uploadedReels) { uploadedReels.sumOf { it.sharesCount } }

    var activeCommentReelId by remember { mutableStateOf<String?>(null) }
    var commentDraft by remember { mutableStateOf("") }

    fun updateReels(transform: (List<ReelItem>) -> List<ReelItem>) {
        val next = transform(uploadedReels)
        uploadedReels = next
        reelStore.saveAll(next)
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isEditing by remember(profile) { mutableStateOf(profile.name.isBlank()) }
    var name by remember(profile) { mutableStateOf(profile.name) }
    var username by remember(profile) { mutableStateOf(profile.username) }
    var usernameError by remember(profile) { mutableStateOf<String?>(null) }
    var role by remember(profile) { mutableStateOf(profile.role) }
    var email by remember(profile) { mutableStateOf(profile.email) }
    var phone by remember(profile) { mutableStateOf(profile.phone) }
    var bio by remember(profile) { mutableStateOf(profile.bio) }
    var gender by remember(profile) { mutableStateOf(profile.gender) }
    var avatarColor by remember(profile) { mutableStateOf(profile.avatarColor) }
    var activeSocialTab by remember { mutableStateOf<SocialListTab?>(null) }
    var newSocialEntry by remember { mutableStateOf("") }

    val nowMillis = remember(profile, isEditing) { System.currentTimeMillis() }
    val canEditName = profile.canChangeName(nowMillis)
    val canEditUsername = profile.canChangeUsername(nowMillis)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickPhoto(uri)
    }

    val avatarBitmap = remember(profile.photoPath) {
        loadProfileBitmap(profile.photoPath)?.asImageBitmap()
    }

    val today = liveToday
    val todayCount = remember(events, today) { events.count { it.occursOn(today) } }
    val weekCount = remember(events, today) {
        val next7Days = List(7) { today.plusDays(it) }
        events.count { event -> next7Days.any { day -> event.occursOn(day) } }
    }
    val categoryCounts = remember(events) {
        EventCategory.entries
            .map { cat -> cat to events.count { it.eventCategory == cat } }
            .filter { it.second > 0 }
    }

    val previewInitials = remember(name) {
        UserProfile(name = name).initials
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.profile_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isEditing) {
                        TextButton(
                            onClick = { isEditing = true },
                            modifier = Modifier.testTag("profile_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_edit))
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("profile_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Avatar + Identity header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clickable {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("profile_photo_picker_avatar")
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(avatarColor.color)
                            .align(Alignment.Center),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarBitmap != null) {
                            Image(
                                bitmap = avatarBitmap,
                                contentDescription = stringResource(R.string.action_profile),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                            )
                        } else if (previewInitials.isNotEmpty()) {
                            Text(
                                text = previewInitials,
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = stringResource(R.string.action_profile),
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    // Camera edit badge
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .size(26.dp)
                            .align(Alignment.BottomEnd)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = stringResource(R.string.profile_change_photo),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = name.trim().ifBlank { stringResource(R.string.profile_default_name) },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (username.isNotBlank()) {
                        Text(
                            text = "@${UserProfile.sanitizeUsername(username)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("profile_username_display")
                        )
                    }
                    if (role.isNotBlank() || gender != GenderOption.UNSPECIFIED) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (role.isNotBlank()) {
                                Text(
                                    text = role.trim(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (gender != GenderOption.UNSPECIFIED) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (gender == GenderOption.MALE) Icons.Rounded.Male else Icons.Rounded.Female,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = gender.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (email.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = email.trim(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(
                                if (avatarBitmap != null) R.string.profile_change_photo
                                else R.string.profile_add_photo
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .padding(vertical = 2.dp)
                                .testTag("profile_add_photo_button")
                        )
                        if (avatarBitmap != null) {
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.profile_remove_photo),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onRemovePhoto)
                                    .padding(vertical = 2.dp)
                                    .testTag("profile_remove_photo_button")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // TikTok-style Following / Followers / Friends row
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SocialStatButton(
                        count = profile.followingList.size,
                        label = stringResource(R.string.profile_following),
                        onClick = {
                            activeSocialTab = SocialListTab.FOLLOWING
                            newSocialEntry = ""
                        },
                        tag = "profile_following_button",
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(28.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                    SocialStatButton(
                        count = profile.followersList.size,
                        label = stringResource(R.string.profile_followers),
                        onClick = {
                            activeSocialTab = SocialListTab.FOLLOWERS
                            newSocialEntry = ""
                        },
                        tag = "profile_followers_button",
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(28.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                    SocialStatButton(
                        count = profile.friendsList.size,
                        label = stringResource(R.string.profile_friends),
                        onClick = {
                            activeSocialTab = SocialListTab.FRIENDS
                            newSocialEntry = ""
                        },
                        tag = "profile_friends_button",
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(28.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                    SocialStatButton(
                        count = totalLikes,
                        label = "Likes",
                        onClick = { onOpenReel(uploadedReels.firstOrNull()?.id) },
                        tag = "profile_likes_button",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (isEditing) {
                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = stringResource(R.string.profile_avatar_color),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AvatarColorOption.entries.forEach { option ->
                        val selected = option == avatarColor
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(option.color)
                                .then(
                                    if (selected) Modifier.border(
                                        3.dp,
                                        MaterialTheme.colorScheme.onSurface,
                                        CircleShape
                                    ) else Modifier
                                )
                                .clickable { avatarColor = option }
                                .testTag("avatar_color_${option.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = option.label,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = { if (canEditName) name = it },
                    enabled = canEditName,
                    label = { Text(stringResource(R.string.profile_name_label)) },
                    placeholder = { Text(stringResource(R.string.profile_name_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    trailingIcon = if (!canEditName) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Locked",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null,
                    supportingText = {
                        Text(
                            text = if (!canEditName) {
                                "Locked · You can change name again in ${profile.remainingNameLockLabel(nowMillis)}"
                            } else {
                                "Can be changed once every 7 days"
                            },
                            color = if (!canEditName) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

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
                    label = { Text(stringResource(R.string.profile_username_label)) },
                    placeholder = { Text(stringResource(R.string.profile_username_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null) },
                    trailingIcon = if (!canEditUsername) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Locked",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null,
                    supportingText = {
                        Text(
                            text = when {
                                usernameError != null -> usernameError!!
                                !canEditUsername -> "Locked · You can change username again in ${profile.remainingUsernameLockLabel(nowMillis)}"
                                else -> "Must be unique · Can change once every 7 days"
                            },
                            color = if (usernameError != null || !canEditUsername) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_username_input")
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.profile_gender_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChip(
                        selected = gender == GenderOption.MALE,
                        onClick = {
                            gender = if (gender == GenderOption.MALE) GenderOption.UNSPECIFIED else GenderOption.MALE
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Male,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        label = { Text(stringResource(R.string.gender_male)) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_gender_male")
                    )
                    FilterChip(
                        selected = gender == GenderOption.FEMALE,
                        onClick = {
                            gender = if (gender == GenderOption.FEMALE) GenderOption.UNSPECIFIED else GenderOption.FEMALE
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Female,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        label = { Text(stringResource(R.string.gender_female)) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFFFE4E6),
                            selectedLabelColor = Color(0xFFBE123C),
                            selectedLeadingIconColor = Color(0xFFBE123C)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_gender_female")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text(stringResource(R.string.profile_role_label)) },
                    placeholder = { Text(stringResource(R.string.profile_role_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_role_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(stringResource(R.string.profile_email_label)) },
                    placeholder = { Text(stringResource(R.string.profile_email_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_email_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = phone,
                    onValueChange = { v -> phone = v.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' } },
                    label = { Text(stringResource(R.string.profile_phone_label)) },
                    placeholder = { Text(stringResource(R.string.profile_phone_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_phone_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text(stringResource(R.string.profile_bio_label)) },
                    placeholder = { Text(stringResource(R.string.profile_bio_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_bio_input")
                )

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (profile.name.isNotBlank()) {
                        TextButton(
                            onClick = {
                                name = profile.name
                                username = profile.username
                                role = profile.role
                                email = profile.email
                                phone = profile.phone
                                bio = profile.bio
                                gender = profile.gender
                                avatarColor = profile.avatarColor
                                isEditing = false
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    }
                    Button(
                        onClick = {
                            val saveTime = System.currentTimeMillis()
                            val trimmedNewName = name.trim()
                            val sanitizedNewUsername = UserProfile.sanitizeUsername(username)

                            val finalName = if (canEditName) trimmedNewName else profile.name
                            val finalUsername = if (canEditUsername) sanitizedNewUsername else profile.username

                            if (canEditUsername && finalUsername.isNotBlank() && profileStore.isUsernameTaken(finalUsername, profile)) {
                                usernameError = "This username is already taken. Try another one."
                                return@Button
                            }
                            usernameError = null

                            val nextNameChangedAt = if (canEditName && finalName.isNotBlank() && finalName != profile.name) {
                                saveTime
                            } else {
                                profile.nameChangedAt
                            }
                            val nextUsernameChangedAt = if (canEditUsername && finalUsername.isNotBlank() && finalUsername != profile.username) {
                                saveTime
                            } else {
                                profile.usernameChangedAt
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
                                    nameChangedAt = nextNameChangedAt,
                                    usernameChangedAt = nextUsernameChangedAt
                                )
                            )
                            isEditing = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("profile_save_button")
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            } else if (profile.bio.isNotBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = profile.bio,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(18.dp))

            // Calendar overview stats
            Text(
                text = stringResource(R.string.profile_stats_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProfileStatCard(
                    icon = Icons.Rounded.CalendarMonth,
                    label = "Total",
                    value = events.size.toString(),
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                ProfileStatCard(
                    icon = Icons.Rounded.Today,
                    label = "Today",
                    value = todayCount.toString(),
                    accent = Color(0xFF059669),
                    modifier = Modifier.weight(1f)
                )
                ProfileStatCard(
                    icon = Icons.Rounded.Upcoming,
                    label = "Next 7d",
                    value = weekCount.toString(),
                    accent = Color(0xFFD97706),
                    modifier = Modifier.weight(1f)
                )
            }

            if (categoryCounts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categoryCounts) { (category, count) ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = category.color.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = category.icon,
                                    contentDescription = null,
                                    tint = category.color,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${category.label} · $count",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = category.color,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(18.dp))

            // TikTok-style Uploaded Videos Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VideoLibrary,
                        contentDescription = null,
                        tint = Color(0xFFFF2D55),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "My Videos (${uploadedReels.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (uploadedReels.isNotEmpty()) {
                    Text(
                        text = "$totalViews views · $totalLikes likes · $totalComments cmts · $totalShares shares",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (uploadedReels.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VideoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "No videos uploaded yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = { onOpenReel(null) },
                            modifier = Modifier.testTag("profile_go_to_reels_button")
                        ) {
                            Text("Upload in Reels")
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_videos_grid"),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    uploadedReels.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            rowItems.forEach { reel ->
                                ProfileReelTile(
                                    reel = reel,
                                    onClick = { onOpenReel(reel.id) },
                                    onCommentClick = {
                                        activeCommentReelId = reel.id
                                        commentDraft = ""
                                    },
                                    onShareClick = {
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

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = stringResource(R.string.credit_made_by),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.align(Alignment.End)
            )
        }
    }

    // Comments dialog for profile videos
    val activeCommentReel = uploadedReels.find { it.id == activeCommentReelId }
    if (activeCommentReel != null) {
        val commentAuthor = profile.name.trim().ifBlank { "You" }
        AlertDialog(
            onDismissRequest = { activeCommentReelId = null },
            title = { Text("Comments (${activeCommentReel.comments.size})") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (activeCommentReel.comments.isEmpty()) {
                        Text(
                            text = "No comments yet. Add the first comment!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(activeCommentReel.comments, key = { it.id }) { comment ->
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = comment.author,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = comment.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = commentDraft,
                            onValueChange = { if (it.length <= 240) commentDraft = it },
                            placeholder = { Text(stringResource(R.string.reels_comment_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_video_comment_input")
                        )
                        IconButton(
                            onClick = {
                                val trimmed = commentDraft.trim()
                                if (trimmed.isNotEmpty()) {
                                    val newComment = ReelComment(author = commentAuthor, text = trimmed)
                                    updateReels { list ->
                                        list.map { item ->
                                            if (item.id == activeCommentReel.id) {
                                                item.copy(comments = item.comments + newComment)
                                            } else item
                                        }
                                    }
                                    commentDraft = ""
                                }
                            },
                            enabled = commentDraft.isNotBlank(),
                            modifier = Modifier.testTag("profile_video_comment_send")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send",
                                tint = if (commentDraft.isNotBlank()) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { activeCommentReelId = null }) {
                    Text("Done")
                }
            }
        )
    }

    activeSocialTab?.let { tab ->
        val currentList = when (tab) {
            SocialListTab.FOLLOWING -> profile.followingList
            SocialListTab.FOLLOWERS -> profile.followersList
            SocialListTab.FRIENDS -> profile.friendsList
        }

        fun saveUpdatedList(updated: List<String>) {
            val nextProfile = when (tab) {
                SocialListTab.FOLLOWING -> profile.copy(followingList = updated)
                SocialListTab.FOLLOWERS -> profile.copy(followersList = updated)
                SocialListTab.FRIENDS -> profile.copy(friendsList = updated)
            }
            onSaveProfile(nextProfile)
        }

        AlertDialog(
            onDismissRequest = { activeSocialTab = null },
            title = { Text("${tab.label} (${currentList.size})") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newSocialEntry,
                            onValueChange = { if (it.length <= 40) newSocialEntry = it },
                            placeholder = { Text("Add @username or name") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("social_entry_input")
                        )
                        IconButton(
                            onClick = {
                                val cleaned = newSocialEntry.trim()
                                if (cleaned.isNotEmpty() && currentList.none { it.equals(cleaned, ignoreCase = true) }) {
                                    saveUpdatedList(currentList + cleaned)
                                    newSocialEntry = ""
                                }
                            },
                            enabled = newSocialEntry.isNotBlank(),
                            modifier = Modifier.testTag("social_entry_add_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = "Add",
                                tint = if (newSocialEntry.isNotBlank()) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (currentList.isEmpty()) {
                        Text(
                            text = "No ${tab.label.lowercase()} yet. Add someone above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(currentList, key = { it }) { person ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = person,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { saveUpdatedList(currentList.filterNot { it == person }) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Delete,
                                                contentDescription = "Remove",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { activeSocialTab = null }) {
                    Text("Done")
                }
            }
        )
    }
}

@Composable
private fun ProfileReelTile(
    reel: ReelItem,
    onClick: () -> Unit,
    onCommentClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var thumbBitmap by remember(reel.videoPath) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }

    LaunchedEffect(reel.videoPath) {
        thumbBitmap = withContext(Dispatchers.IO) {
            loadVideoThumbnail(reel.videoPath)?.asImageBitmap()
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF18181B))
                .clickable(onClick = onClick)
                .testTag("profile_video_tile_${reel.id}")
        ) {
            if (thumbBitmap != null) {
                Image(
                    bitmap = thumbBitmap!!,
                    contentDescription = reel.caption.ifBlank { "Uploaded video" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier
                        .size(28.dp)
                        .align(Alignment.Center)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 5.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Views",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = reel.viewsCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = "Likes",
                        tint = if (reel.isLiked) Color(0xFFFF2D55) else Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = reel.likesCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Compact Comment & Share action bar under each video
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onCommentClick)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .testTag("profile_video_comment_${reel.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChatBubbleOutline,
                    contentDescription = "Comments",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = reel.comments.size.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onShareClick)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .testTag("profile_video_share_${reel.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Share",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = reel.sharesCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SocialStatButton(
    count: Int,
    label: String,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ProfileStatCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
