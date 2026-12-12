package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CalendarViewMode
import com.example.data.DayDate
import com.example.data.UserProfile
import com.example.data.loadProfileBitmap
import com.example.ui.LiveClock
import java.util.Calendar

@Composable
fun CalendarTopBar(
    viewMode: CalendarViewMode,
    visibleMonth: DayDate,
    selectedDate: DayDate,
    liveClock: LiveClock,
    searchActive: Boolean,
    searchQuery: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onJumpToToday: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    profile: UserProfile,
    onOpenProfile: () -> Unit,
    onOpenTimeZone: () -> Unit,
    onOpenReels: () -> Unit,
    modifier: Modifier = Modifier
) {
    val today = liveClock.today
    val headerTitle = when (viewMode) {
        CalendarViewMode.MONTH, CalendarViewMode.AGENDA -> visibleMonth.monthYearLabel()
        CalendarViewMode.WEEK -> {
            val start = selectedDate.startOfWeek(Calendar.SUNDAY)
            val end = start.plusDays(6)
            if (start.month == end.month) {
                "${start.shortMonthLabel()} ${start.day}–${end.day}, ${end.year}"
            } else {
                "${start.shortMonthLabel()} ${start.day} – ${end.shortMonthLabel()} ${end.day}"
            }
        }
        CalendarViewMode.DAY -> "${selectedDate.shortMonthLabel()} ${selectedDate.day}, ${selectedDate.year}"
        CalendarViewMode.MESSAGES -> "Messages"
        CalendarViewMode.REELS -> "Reels"
    }

    val headerSubtitle = when (viewMode) {
        CalendarViewMode.DAY -> selectedDate.fullWeekdayLabel()
        CalendarViewMode.WEEK -> "Week Schedule"
        CalendarViewMode.AGENDA -> "Upcoming & Search"
        CalendarViewMode.MONTH -> if (selectedDate == today) "Today · ${today.shortWeekdayLabel()}, ${today.shortMonthLabel()} ${today.day}" else selectedDate.compactDisplayLabel()
        CalendarViewMode.MESSAGES -> "Direct Chat"
        CalendarViewMode.REELS -> "Short Videos"
    }

    val showTodayButton = when (viewMode) {
        CalendarViewMode.MONTH -> visibleMonth.year != today.year || visibleMonth.month != today.month || selectedDate != today
        CalendarViewMode.WEEK, CalendarViewMode.DAY -> selectedDate != today
        CalendarViewMode.AGENDA, CalendarViewMode.MESSAGES, CalendarViewMode.REELS -> false
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenTimeZone)
                        .padding(vertical = 2.dp, horizontal = 2.dp)
                        .testTag("live_clock_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF10B981))
                    )
                    Text(
                        text = if (liveClock.formattedTime.isNotBlank()) {
                            "${liveClock.formattedDate} · ${liveClock.formattedTime} ${liveClock.timeZoneShort} ▾"
                        } else headerSubtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("live_clock_text")
                    )
                }
            }

            if (showTodayButton && !searchActive) {
                Surface(
                    onClick = onJumpToToday,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .testTag("today_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_today),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            if (viewMode != CalendarViewMode.AGENDA && !searchActive) {
                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("nav_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.action_previous),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("nav_next_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.action_next),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!searchActive) {
                IconButton(
                    onClick = onOpenReels,
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("open_reels_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VideoLibrary,
                        contentDescription = stringResource(R.string.tab_reels),
                        tint = Color(0xFFFF2D55)
                    )
                }
            }

            IconButton(
                onClick = onToggleSearch,
                modifier = Modifier
                    .size(40.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("search_toggle_button")
            ) {
                Icon(
                    imageVector = if (searchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = stringResource(
                        if (searchActive) R.string.action_close_search else R.string.action_search
                    ),
                    tint = if (searchActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!searchActive) {
                val topAvatarBitmap = remember(profile.photoPath) {
                    loadProfileBitmap(profile.photoPath)?.asImageBitmap()
                }
                Surface(
                    onClick = onOpenProfile,
                    shape = CircleShape,
                    color = profile.avatarColor.color,
                    modifier = Modifier
                        .padding(start = 2.dp, end = 6.dp)
                        .size(34.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("profile_avatar_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (topAvatarBitmap != null) {
                            Image(
                                bitmap = topAvatarBitmap,
                                contentDescription = stringResource(R.string.action_profile),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                            )
                        } else if (profile.initials.isNotEmpty()) {
                            Text(
                                text = profile.initials,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = stringResource(R.string.action_profile),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = searchActive) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_placeholder),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Surface(
                            onClick = { onSearchQueryChange("") },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}
