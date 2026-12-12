package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.CalendarViewMode
import com.example.data.TimeZoneCatalog
import com.example.ui.chat.MessagesHost
import com.example.ui.components.AgendaView
import com.example.ui.components.CalendarTopBar
import com.example.ui.components.DayView
import com.example.ui.components.EventDetailSheet
import com.example.ui.components.EventEditorSheet
import com.example.ui.components.MonthView
import com.example.ui.components.ProfileSheet
import com.example.ui.components.WeekView
import com.example.ui.reels.ReelsScreen
import kotlinx.coroutines.launch

private data class NavTab(
    val mode: CalendarViewMode,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NAV_TABS = listOf(
    NavTab(CalendarViewMode.MONTH, R.string.tab_month, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    NavTab(CalendarViewMode.WEEK, R.string.tab_week, Icons.Rounded.DateRange, Icons.Outlined.DateRange),
    NavTab(CalendarViewMode.DAY, R.string.tab_day, Icons.Rounded.Today, Icons.Outlined.Today),
    NavTab(CalendarViewMode.AGENDA, R.string.tab_agenda, Icons.Rounded.ViewAgenda, Icons.Outlined.ViewAgenda),
    NavTab(CalendarViewMode.MESSAGES, R.string.tab_messages, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline)
)

@Composable
fun CalendarApp(viewModel: CalendarViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val appScope = rememberCoroutineScope()
    var selectedReelId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.eventsFeedback.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Back handling for secondary search/view states
    BackHandler(enabled = state.searchActive) {
        viewModel.setSearchActive(false)
    }
    BackHandler(enabled = !state.searchActive && state.viewMode != CalendarViewMode.MONTH) {
        viewModel.setViewMode(CalendarViewMode.MONTH)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (state.viewMode != CalendarViewMode.MESSAGES && state.viewMode != CalendarViewMode.REELS) {
                    FloatingActionButton(
                        onClick = { viewModel.openNewEventEditor(date = state.selectedDate) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("add_event_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.action_new_event)
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail && state.viewMode != CalendarViewMode.REELS) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        NAV_TABS.forEach { tab ->
                            val selected = state.viewMode == tab.mode
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (tab.mode != CalendarViewMode.AGENDA && state.searchActive) {
                                        viewModel.setSearchActive(false)
                                    }
                                    viewModel.setViewMode(tab.mode)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_tab_${tab.mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (state.viewMode == CalendarViewMode.REELS) WindowInsets(0, 0, 0, 0).let { androidx.compose.foundation.layout.PaddingValues(0.dp) } else innerPadding)
            ) {
                if (useRail && state.viewMode != CalendarViewMode.REELS) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        NAV_TABS.forEach { tab ->
                            val selected = state.viewMode == tab.mode
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab.mode != CalendarViewMode.AGENDA && state.searchActive) {
                                        viewModel.setSearchActive(false)
                                    }
                                    viewModel.setViewMode(tab.mode)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("rail_tab_${tab.mode.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (state.viewMode == CalendarViewMode.REELS) Modifier
                                else Modifier.widthIn(max = 760.dp)
                            )
                    ) {
                        if (state.viewMode != CalendarViewMode.MESSAGES && state.viewMode != CalendarViewMode.REELS) {
                            CalendarTopBar(
                                viewMode = state.viewMode,
                                visibleMonth = state.visibleMonth,
                                selectedDate = state.selectedDate,
                                liveClock = state.liveClock,
                                searchActive = state.searchActive,
                                searchQuery = state.searchQuery,
                                onPrevious = viewModel::navigatePrevious,
                                onNext = viewModel::navigateNext,
                                onJumpToToday = viewModel::jumpToToday,
                                onToggleSearch = { viewModel.setSearchActive(!state.searchActive) },
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                profile = state.profile,
                                onOpenProfile = viewModel::openProfile,
                                onOpenTimeZone = viewModel::openTimeZoneDialog,
                                onOpenReels = { viewModel.setViewMode(CalendarViewMode.REELS) }
                            )
                        }

                        Crossfade(
                            targetState = state.viewMode,
                            label = "calendar_view_switch",
                            modifier = Modifier.weight(1f)
                        ) { mode ->
                            when (mode) {
                                CalendarViewMode.MONTH -> MonthView(
                                    visibleMonth = state.visibleMonth,
                                    selectedDate = state.selectedDate,
                                    liveToday = state.liveClock.today,
                                    events = state.events,
                                    onSelectDate = viewModel::selectDate,
                                    onEventClick = viewModel::openEventDetail,
                                    onAddEventForSelectedDate = {
                                        viewModel.openNewEventEditor(date = state.selectedDate)
                                    }
                                )
                                CalendarViewMode.WEEK -> WeekView(
                                    selectedDate = state.selectedDate,
                                    liveToday = state.liveClock.today,
                                    events = state.events,
                                    onSelectDate = viewModel::selectDate,
                                    onEventClick = viewModel::openEventDetail,
                                    onAddEventForDate = { date ->
                                        viewModel.openNewEventEditor(date = date)
                                    }
                                )
                                CalendarViewMode.DAY -> DayView(
                                    selectedDate = state.selectedDate,
                                    liveToday = state.liveClock.today,
                                    liveMinuteOfDay = state.liveClock.minuteOfDay,
                                    events = state.events,
                                    onEventClick = viewModel::openEventDetail,
                                    onEmptyHourClick = { hour ->
                                        viewModel.openNewEventEditor(
                                            date = state.selectedDate,
                                            startHour = hour
                                        )
                                    }
                                )
                                CalendarViewMode.AGENDA -> AgendaView(
                                    liveToday = state.liveClock.today,
                                    events = state.events,
                                    searchQuery = state.searchQuery,
                                    selectedCategory = state.selectedCategory,
                                    onCategorySelected = viewModel::selectCategoryFilter,
                                    onEventClick = viewModel::openEventDetail,
                                    onAddEvent = {
                                        viewModel.openNewEventEditor(date = state.selectedDate)
                                    }
                                )
                                CalendarViewMode.MESSAGES -> MessagesHost(
                                    fallbackDisplayName = state.profile.name,
                                    onFeedback = { msg ->
                                        appScope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )
                                CalendarViewMode.REELS -> ReelsScreen(
                                    profile = state.profile,
                                    initialReelId = selectedReelId,
                                    onBack = {
                                        selectedReelId = null
                                        viewModel.setViewMode(CalendarViewMode.MONTH)
                                    },
                                    onFeedback = { msg ->
                                        appScope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )
                            }
                        }

                        if (state.viewMode != CalendarViewMode.REELS) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Text(
                                    text = stringResource(R.string.credit_made_by),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                    modifier = Modifier.testTag("creator_credit_text")
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Event detail bottom sheet
    state.detailEvent?.let { event ->
        EventDetailSheet(
            event = event,
            onDismiss = viewModel::closeEventDetail,
            onEdit = { viewModel.openEditEventEditor(event) },
            onDelete = { viewModel.requestDeleteEvent(event) }
        )
    }

    // Create / edit event bottom sheet
    state.editorDraft?.let { draft ->
        EventEditorSheet(
            draft = draft,
            onUpdateDraft = viewModel::updateEditorDraft,
            onSave = viewModel::saveDraft,
            onDismiss = viewModel::closeEditor
        )
    }

    // Delete confirmation dialog
    state.eventPendingDelete?.let { pending ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteConfirmation,
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmDeleteEvent,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_delete_button")
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDeleteConfirmation) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Profile bottom sheet
    if (state.showProfileSheet) {
        ProfileSheet(
            liveToday = state.liveClock.today,
            profile = state.profile,
            events = state.events,
            onSaveProfile = viewModel::saveProfile,
            onPickPhoto = viewModel::updateProfilePhoto,
            onRemovePhoto = viewModel::removeProfilePhoto,
            onOpenReel = { reelId ->
                selectedReelId = reelId
                viewModel.closeProfile()
                viewModel.setViewMode(CalendarViewMode.REELS)
            },
            onDismiss = viewModel::closeProfile
        )
    }

    // Time zone selector dialog
    if (state.showTimeZoneDialog) {
        AlertDialog(
            onDismissRequest = viewModel::closeTimeZoneDialog,
            title = { Text("Select Time Zone") },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(TimeZoneCatalog.options, key = { it.id }) { option ->
                        val selected = state.liveClock.timeZoneId == option.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { viewModel.selectTimeZone(option.id) }
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                                .testTag("tz_option_${option.shortCode.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { viewModel.selectTimeZone(option.id) }
                            )
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::closeTimeZoneDialog) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
