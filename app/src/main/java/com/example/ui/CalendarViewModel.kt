package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.data.CalendarEventEntity
import com.example.data.CalendarRepository
import com.example.data.CalendarViewMode
import com.example.data.DayDate
import com.example.data.EventCategory
import com.example.data.EventReminder
import com.example.data.ProfileStore
import com.example.data.RepeatRule
import com.example.data.TimeZoneCatalog
import com.example.data.TimeZoneStore
import com.example.data.UserProfile
import kotlinx.coroutines.delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class LiveClock(
    val today: DayDate = DayDate.today(),
    val minuteOfDay: Int = 0,
    val formattedTime: String = "",
    val formattedDate: String = "",
    val timeZoneId: String = TimeZoneCatalog.AUTO_ID,
    val timeZoneShort: String = ""
) {
    companion object {
        fun now(timeZoneId: String = TimeZoneCatalog.AUTO_ID): LiveClock {
            val tz = TimeZoneCatalog.resolve(timeZoneId)
            val nowMillis = System.currentTimeMillis()
            val cal = Calendar.getInstance(tz).apply {
                timeInMillis = nowMillis
            }
            val nowDate = Date(nowMillis)
            val timeFmt = SimpleDateFormat("h:mm:ss a", Locale.US).apply {
                timeZone = tz
            }
            val dateFmt = SimpleDateFormat("EEE, MMM d", Locale.US).apply {
                timeZone = tz
            }
            return LiveClock(
                today = DayDate.fromCalendar(cal),
                minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE),
                formattedTime = timeFmt.format(nowDate),
                formattedDate = dateFmt.format(nowDate),
                timeZoneId = timeZoneId,
                timeZoneShort = TimeZoneCatalog.shortLabelFor(timeZoneId, tz, nowMillis)
            )
        }
    }
}

data class EditorDraft(
    val id: Long = 0L,
    val title: String = "",
    val notes: String = "",
    val location: String = "",
    val startDate: DayDate = DayDate.today(),
    val endDate: DayDate = DayDate.today(),
    val startMinute: Int = 540,
    val endMinute: Int = 600,
    val allDay: Boolean = false,
    val category: EventCategory = EventCategory.WORK,
    val reminder: EventReminder = EventReminder.MIN_15,
    val repeatRule: RepeatRule = RepeatRule.NONE,
    val createdAt: Long = 0L,
    val errorMessage: String? = null
)

data class CalendarUiState(
    val viewMode: CalendarViewMode = CalendarViewMode.MONTH,
    val selectedDate: DayDate = DayDate.today(),
    val visibleMonth: DayDate = DayDate.today().firstOfMonth(),
    val events: List<CalendarEventEntity> = emptyList(),
    val searchQuery: String = "",
    val searchActive: Boolean = false,
    val selectedCategory: EventCategory? = null,
    val detailEvent: CalendarEventEntity? = null,
    val editorDraft: EditorDraft? = null,
    val eventPendingDelete: CalendarEventEntity? = null,
    val profile: UserProfile = UserProfile(),
    val showProfileSheet: Boolean = false,
    val liveClock: LiveClock = LiveClock.now(),
    val showTimeZoneDialog: Boolean = false,
    val isLoading: Boolean = true
)

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(
    private val repository: CalendarRepository,
    private val profileStore: ProfileStore,
    private val timeZoneStore: TimeZoneStore
) : ViewModel() {

    private val initialTimeZoneId = timeZoneStore.load()
    private val initialToday = TimeZoneCatalog.todayIn(initialTimeZoneId)

    private data class LocalControls(
        val viewMode: CalendarViewMode = CalendarViewMode.MONTH,
        val selectedDate: DayDate = DayDate.today(),
        val visibleMonth: DayDate = DayDate.today().firstOfMonth(),
        val searchQuery: String = "",
        val searchActive: Boolean = false,
        val selectedCategory: EventCategory? = null,
        val detailEvent: CalendarEventEntity? = null,
        val editorDraft: EditorDraft? = null,
        val eventPendingDelete: CalendarEventEntity? = null,
        val profile: UserProfile = UserProfile(),
        val showProfileSheet: Boolean = false,
        val timeZoneId: String = TimeZoneCatalog.AUTO_ID,
        val showTimeZoneDialog: Boolean = false
    )

    private val controls = MutableStateFlow(
        LocalControls(
            selectedDate = initialToday,
            visibleMonth = initialToday.firstOfMonth(),
            profile = profileStore.load(),
            timeZoneId = initialTimeZoneId
        )
    )

    private val _eventsFeedback = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val eventsFeedback = _eventsFeedback.asSharedFlow()

    private val liveClockFlow = controls
        .map { it.timeZoneId }
        .distinctUntilChanged()
        .flatMapLatest { tzId ->
            flow {
                var lastToday = TimeZoneCatalog.todayIn(tzId)
                while (true) {
                    val nowClock = LiveClock.now(tzId)
                    if (nowClock.today != lastToday) {
                        val previousToday = lastToday
                        lastToday = nowClock.today
                        // If the user was viewing yesterday/previous today, roll forward automatically.
                        controls.update { c ->
                            if (c.selectedDate == previousToday) {
                                c.copy(
                                    selectedDate = nowClock.today,
                                    visibleMonth = nowClock.today.firstOfMonth()
                                )
                            } else {
                                c
                            }
                        }
                    }
                    emit(nowClock)
                    delay(1000L)
                }
            }
        }

    val uiState: StateFlow<CalendarUiState> = combine(
        repository.allEvents,
        controls,
        liveClockFlow
    ) { events, c, clock ->
        CalendarUiState(
            viewMode = c.viewMode,
            selectedDate = c.selectedDate,
            visibleMonth = c.visibleMonth,
            events = events,
            searchQuery = c.searchQuery,
            searchActive = c.searchActive,
            selectedCategory = c.selectedCategory,
            detailEvent = c.detailEvent?.let { d -> events.find { it.id == d.id } },
            editorDraft = c.editorDraft,
            eventPendingDelete = c.eventPendingDelete,
            profile = c.profile,
            showProfileSheet = c.showProfileSheet,
            liveClock = clock,
            showTimeZoneDialog = c.showTimeZoneDialog,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = CalendarUiState(
            selectedDate = initialToday,
            visibleMonth = initialToday.firstOfMonth(),
            liveClock = LiveClock.now(initialTimeZoneId)
        )
    )

    fun setViewMode(mode: CalendarViewMode) {
        controls.update { it.copy(viewMode = mode) }
    }

    fun selectDate(date: DayDate) {
        controls.update {
            it.copy(
                selectedDate = date,
                visibleMonth = date.firstOfMonth()
            )
        }
    }

    fun jumpToToday() {
        val today = TimeZoneCatalog.todayIn(controls.value.timeZoneId)
        controls.update {
            it.copy(
                selectedDate = today,
                visibleMonth = today.firstOfMonth()
            )
        }
    }

    fun openTimeZoneDialog() {
        controls.update { it.copy(showTimeZoneDialog = true) }
    }

    fun closeTimeZoneDialog() {
        controls.update { it.copy(showTimeZoneDialog = false) }
    }

    fun selectTimeZone(timeZoneId: String) {
        timeZoneStore.save(timeZoneId)
        val today = TimeZoneCatalog.todayIn(timeZoneId)
        controls.update {
            it.copy(
                timeZoneId = timeZoneId,
                selectedDate = today,
                visibleMonth = today.firstOfMonth(),
                showTimeZoneDialog = false
            )
        }
        val label = TimeZoneCatalog.options.find { it.id == timeZoneId }?.label ?: timeZoneId
        _eventsFeedback.tryEmit("Time zone set to $label")
    }

    fun navigatePrevious() {
        controls.update { state ->
            when (state.viewMode) {
                CalendarViewMode.MONTH, CalendarViewMode.AGENDA -> {
                    val prevMonth = state.visibleMonth.plusMonths(-1)
                    state.copy(visibleMonth = prevMonth)
                }
                CalendarViewMode.WEEK -> {
                    val prevWeek = state.selectedDate.plusDays(-7)
                    state.copy(selectedDate = prevWeek, visibleMonth = prevWeek.firstOfMonth())
                }
                CalendarViewMode.DAY -> {
                    val prevDay = state.selectedDate.plusDays(-1)
                    state.copy(selectedDate = prevDay, visibleMonth = prevDay.firstOfMonth())
                }
                CalendarViewMode.MESSAGES, CalendarViewMode.REELS -> state
            }
        }
    }

    fun navigateNext() {
        controls.update { state ->
            when (state.viewMode) {
                CalendarViewMode.MONTH, CalendarViewMode.AGENDA -> {
                    val nextMonth = state.visibleMonth.plusMonths(1)
                    state.copy(visibleMonth = nextMonth)
                }
                CalendarViewMode.WEEK -> {
                    val nextWeek = state.selectedDate.plusDays(7)
                    state.copy(selectedDate = nextWeek, visibleMonth = nextWeek.firstOfMonth())
                }
                CalendarViewMode.DAY -> {
                    val nextDay = state.selectedDate.plusDays(1)
                    state.copy(selectedDate = nextDay, visibleMonth = nextDay.firstOfMonth())
                }
                CalendarViewMode.MESSAGES, CalendarViewMode.REELS -> state
            }
        }
    }

    fun setSearchActive(active: Boolean) {
        controls.update {
            it.copy(
                searchActive = active,
                searchQuery = if (!active) "" else it.searchQuery,
                viewMode = if (active) CalendarViewMode.AGENDA else it.viewMode
            )
        }
    }

    fun updateSearchQuery(query: String) {
        controls.update { it.copy(searchQuery = query) }
    }

    fun selectCategoryFilter(category: EventCategory?) {
        controls.update { it.copy(selectedCategory = category) }
    }

    fun openEventDetail(event: CalendarEventEntity) {
        controls.update { it.copy(detailEvent = event) }
    }

    fun closeEventDetail() {
        controls.update { it.copy(detailEvent = null) }
    }

    fun openNewEventEditor(
        date: DayDate = controls.value.selectedDate,
        startHour: Int? = null
    ) {
        val defaultStartMinute = if (startHour != null) {
            (startHour.coerceIn(0, 23)) * 60
        } else {
            val now = Calendar.getInstance()
            val nextHour = (now.get(Calendar.HOUR_OF_DAY) + 1).coerceAtMost(23)
            nextHour * 60
        }
        val defaultEndMinute = (defaultStartMinute + 60).coerceAtMost(1440)
        controls.update {
            it.copy(
                detailEvent = null,
                editorDraft = EditorDraft(
                    startDate = date,
                    endDate = date,
                    startMinute = defaultStartMinute,
                    endMinute = defaultEndMinute
                )
            )
        }
    }

    fun openEditEventEditor(event: CalendarEventEntity) {
        controls.update {
            it.copy(
                detailEvent = null,
                editorDraft = EditorDraft(
                    id = event.id,
                    title = event.title,
                    notes = event.notes,
                    location = event.location,
                    startDate = event.startDate,
                    endDate = event.endDate,
                    startMinute = event.startMinute,
                    endMinute = event.endMinute,
                    allDay = event.allDay,
                    category = event.eventCategory,
                    reminder = event.eventReminder,
                    repeatRule = event.eventRepeatRule,
                    createdAt = event.createdAt
                )
            )
        }
    }

    fun updateEditorDraft(transform: (EditorDraft) -> EditorDraft) {
        controls.update { state ->
            state.editorDraft?.let { current ->
                state.copy(editorDraft = transform(current).copy(errorMessage = null))
            } ?: state
        }
    }

    fun closeEditor() {
        controls.update { it.copy(editorDraft = null) }
    }

    fun saveDraft() {
        val draft = controls.value.editorDraft ?: return
        val trimmedTitle = draft.title.trim()
        if (trimmedTitle.isEmpty()) {
            controls.update {
                it.copy(editorDraft = draft.copy(errorMessage = "Please enter an event title"))
            }
            return
        }
        val normalizedEndDate = if (draft.endDate < draft.startDate) draft.startDate else draft.endDate
        if (!draft.allDay && draft.startDate == normalizedEndDate && draft.endMinute <= draft.startMinute) {
            controls.update {
                it.copy(editorDraft = draft.copy(errorMessage = "End time must be after start time"))
            }
            return
        }

        val entity = CalendarEventEntity(
            id = draft.id,
            title = trimmedTitle.take(120),
            notes = draft.notes.trim().take(1000),
            location = draft.location.trim().take(200),
            dateKey = draft.startDate.toIsoKey(),
            endDateKey = normalizedEndDate.toIsoKey(),
            startMinute = if (draft.allDay) 0 else draft.startMinute,
            endMinute = if (draft.allDay) 1440 else draft.endMinute,
            allDay = draft.allDay,
            category = draft.category.name,
            reminder = draft.reminder.name,
            repeatRule = draft.repeatRule.name,
            createdAt = if (draft.id == 0L) System.currentTimeMillis() else draft.createdAt
        )

        viewModelScope.launch {
            repository.saveEvent(entity)
            controls.update {
                it.copy(
                    editorDraft = null,
                    selectedDate = draft.startDate,
                    visibleMonth = draft.startDate.firstOfMonth()
                )
            }
            _eventsFeedback.tryEmit(if (draft.id == 0L) "Event created" else "Event updated")
        }
    }

    fun requestDeleteEvent(event: CalendarEventEntity) {
        controls.update { it.copy(eventPendingDelete = event) }
    }

    fun dismissDeleteConfirmation() {
        controls.update { it.copy(eventPendingDelete = null) }
    }

    fun confirmDeleteEvent() {
        val target = controls.value.eventPendingDelete ?: return
        viewModelScope.launch {
            repository.deleteEvent(target.id)
            controls.update {
                it.copy(
                    eventPendingDelete = null,
                    detailEvent = if (it.detailEvent?.id == target.id) null else it.detailEvent,
                    editorDraft = if (it.editorDraft?.id == target.id) null else it.editorDraft
                )
            }
            _eventsFeedback.tryEmit("Event deleted")
        }
    }

    fun openProfile() {
        controls.update { it.copy(showProfileSheet = true) }
    }

    fun closeProfile() {
        controls.update { it.copy(showProfileSheet = false) }
    }

    fun saveProfile(profile: UserProfile) {
        profileStore.save(profile)
        controls.update { it.copy(profile = profile) }
        _eventsFeedback.tryEmit("Profile saved")
    }

    fun updateProfilePhoto(uri: Uri) {
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                profileStore.importProfilePhoto(uri)
            }
            if (savedPath != null) {
                val updated = controls.value.profile.copy(photoPath = savedPath)
                profileStore.save(updated)
                controls.update { it.copy(profile = updated) }
                _eventsFeedback.tryEmit("Profile photo updated")
            } else {
                _eventsFeedback.tryEmit("Could not load selected photo")
            }
        }
    }

    fun removeProfilePhoto() {
        val current = controls.value.profile
        if (current.photoPath.isBlank()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                profileStore.deletePhotoFile(current.photoPath)
            }
            val updated = current.copy(photoPath = "")
            profileStore.save(updated)
            controls.update { it.copy(profile = updated) }
            _eventsFeedback.tryEmit("Profile photo removed")
        }
    }
}
