package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CalendarEventEntity
import com.example.data.DayDate

private val WEEKDAY_HEADERS = listOf("S", "M", "T", "W", "T", "F", "S")

@Composable
fun MonthView(
    visibleMonth: DayDate,
    selectedDate: DayDate,
    liveToday: DayDate,
    events: List<CalendarEventEntity>,
    onSelectDate: (DayDate) -> Unit,
    onEventClick: (CalendarEventEntity) -> Unit,
    onAddEventForSelectedDate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val today = liveToday

    val gridDates = remember(visibleMonth) {
        val first = visibleMonth.firstOfMonth()
        val leadingDays = first.dayOfWeek() - 1 // 0 for Sunday
        val daysInMonth = visibleMonth.daysInMonth()
        val totalCells = ((leadingDays + daysInMonth + 6) / 7) * 7
        val startDate = first.plusDays(-leadingDays)
        List(totalCells) { index -> startDate.plusDays(index) }
    }

    val selectedDayEvents = remember(events, selectedDate) {
        events
            .filter { it.occursOn(selectedDate) }
            .sortedWith(compareByDescending<CalendarEventEntity> { it.allDay }.thenBy { it.startMinute }.thenBy { it.title })
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Month Calendar Card
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                ) {
                    WEEKDAY_HEADERS.forEachIndexed { index, label ->
                        val isWeekend = index == 0 || index == 6
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isWeekend) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                gridDates.chunked(7).forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        week.forEach { date ->
                            val inCurrentMonth = date.month == visibleMonth.month && date.year == visibleMonth.year
                            val isSelected = date == selectedDate
                            val isToday = date == today
                            val dayEvents = remember(events, date) {
                                events.filter { it.occursOn(date) }
                            }

                            MonthDayCell(
                                date = date,
                                inCurrentMonth = inCurrentMonth,
                                isSelected = isSelected,
                                isToday = isToday,
                                eventColors = dayEvents.map { it.eventCategory.color }.distinct().take(3),
                                onClick = { onSelectDate(date) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

        // Selected Day Events Header + List
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = if (selectedDate == today) "Today" else selectedDate.fullWeekdayLabel(),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${selectedDate.shortMonthLabel()} ${selectedDate.day}, ${selectedDate.year}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = when (selectedDayEvents.size) {
                        0 -> "Free"
                        1 -> "1 event"
                        else -> "${selectedDayEvents.size} events"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }

        if (selectedDayEvents.isEmpty()) {
            CalendarEmptyState(
                title = stringResource(R.string.empty_day_title),
                subtitle = stringResource(R.string.empty_day_subtitle),
                actionLabel = stringResource(R.string.action_new_event),
                onAction = onAddEventForSelectedDate,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = selectedDayEvents,
                    key = { "${it.id}_${selectedDate.toIsoKey()}" }
                ) { event ->
                    EventRowCard(
                        event = event,
                        onClick = { onEventClick(event) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthDayCell(
    date: DayDate,
    inCurrentMonth: Boolean,
    isSelected: Boolean,
    isToday: Boolean,
    eventColors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .aspectRatio(0.95f)
            .padding(2.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("month_day_${date.toIsoKey()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = when {
                isSelected -> MaterialTheme.colorScheme.primary
                isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                else -> Color.Transparent
            },
            border = if (isToday && !isSelected) {
                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
            } else null,
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = date.day.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                    color = when {
                        isSelected -> MaterialTheme.colorScheme.onPrimary
                        isToday -> MaterialTheme.colorScheme.primary
                        inCurrentMonth -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(6.dp)
        ) {
            eventColors.forEach { dotColor ->
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (inCurrentMonth) dotColor else dotColor.copy(alpha = 0.4f))
                )
            }
        }
    }
}
