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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CalendarEventEntity
import com.example.data.DayDate
import com.example.data.currentMinuteOfDay
import com.example.data.formatHourLabel

@Composable
fun DayView(
    selectedDate: DayDate,
    liveToday: DayDate,
    liveMinuteOfDay: Int,
    events: List<CalendarEventEntity>,
    onEventClick: (CalendarEventEntity) -> Unit,
    onEmptyHourClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isToday = selectedDate == liveToday
    val nowMinute = liveMinuteOfDay
    val currentHour = nowMinute / 60

    val dayEvents = remember(events, selectedDate) {
        events.filter { it.occursOn(selectedDate) }
    }
    val allDayEvents = remember(dayEvents) {
        dayEvents.filter { it.allDay }
    }
    val timedEvents = remember(dayEvents) {
        dayEvents.filter { !it.allDay }.sortedBy { it.startMinute }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(selectedDate) {
        val scrollTarget = if (isToday) (currentHour - 1).coerceAtLeast(0) else 7
        listState.scrollToItem(scrollTarget)
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (allDayEvents.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "ALL-DAY",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(allDayEvents, key = { it.id }) { event ->
                            val color = event.eventCategory.color
                            Surface(
                                onClick = { onEventClick(event) },
                                shape = RoundedCornerShape(10.dp),
                                color = color.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, color.copy(alpha = 0.3f))
                            ) {
                                Text(
                                    text = event.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = color,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)
        ) {
            items((0..23).toList(), key = { it }) { hour ->
                val hourStart = hour * 60
                val hourEnd = hourStart + 60
                val startingEvents = timedEvents.filter { it.startMinute in hourStart until hourEnd }
                val showNowIndicator = isToday && hour == currentHour

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEmptyHourClick(hour) }
                        .testTag("day_hour_slot_$hour")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = formatHourLabel(hour),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (showNowIndicator) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (showNowIndicator) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier
                                .width(52.dp)
                                .padding(top = 2.dp)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(bottom = 12.dp)
                        ) {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                            )
                            if (showNowIndicator) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp, bottom = 4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.error)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(2.dp)
                                            .background(MaterialTheme.colorScheme.error)
                                    )
                                }
                            }
                            if (startingEvents.isEmpty()) {
                                Spacer(modifier = Modifier.height(44.dp))
                            } else {
                                Spacer(modifier = Modifier.height(6.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    startingEvents.forEach { event ->
                                        EventRowCard(
                                            event = event,
                                            onClick = { onEventClick(event) }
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
}
