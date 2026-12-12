package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CalendarEventEntity
import com.example.data.DayDate
import com.example.data.EventCategory

@Composable
fun AgendaView(
    liveToday: DayDate,
    events: List<CalendarEventEntity>,
    searchQuery: String,
    selectedCategory: EventCategory?,
    onCategorySelected: (EventCategory?) -> Unit,
    onEventClick: (CalendarEventEntity) -> Unit,
    onAddEvent: () -> Unit,
    modifier: Modifier = Modifier
) {
    val today = liveToday
    val tomorrow = remember(today) { today.plusDays(1) }

    val filteredEvents = remember(events, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        events.filter { event ->
            val matchesCategory = selectedCategory == null || event.eventCategory == selectedCategory
            val matchesQuery = q.isEmpty() ||
                event.title.lowercase().contains(q) ||
                event.location.lowercase().contains(q) ||
                event.notes.lowercase().contains(q) ||
                event.eventCategory.label.lowercase().contains(q)
            matchesCategory && matchesQuery
        }.sortedWith(
            compareBy<CalendarEventEntity> { it.dateKey }
                .thenByDescending { it.allDay }
                .thenBy { it.startMinute }
        )
    }

    val groupedByDate = remember(filteredEvents) {
        filteredEvents.groupBy { it.startDate }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Category filter strip
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { onCategorySelected(null) },
                        label = { Text(stringResource(R.string.filter_all)) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("filter_chip_all")
                    )
                }
                items(EventCategory.entries) { category ->
                    val isSelected = selectedCategory == category
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            onCategorySelected(if (isSelected) null else category)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = category.icon,
                                contentDescription = null,
                                tint = if (isSelected) category.color else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(category.label) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = category.color.copy(alpha = 0.14f),
                            selectedLabelColor = category.color
                        ),
                        modifier = Modifier.testTag("filter_chip_${category.name.lowercase()}")
                    )
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

        if (filteredEvents.isEmpty()) {
            val isSearching = searchQuery.isNotBlank() || selectedCategory != null
            CalendarEmptyState(
                title = stringResource(
                    if (isSearching) R.string.empty_search_title else R.string.empty_agenda_title
                ),
                subtitle = stringResource(
                    if (isSearching) R.string.empty_search_subtitle else R.string.empty_agenda_subtitle
                ),
                icon = if (isSearching) Icons.Rounded.SearchOff else androidx.compose.material.icons.Icons.Rounded.EventNote,
                actionLabel = if (!isSearching) stringResource(R.string.action_new_event) else null,
                onAction = if (!isSearching) onAddEvent else null,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                groupedByDate.forEach { (date, dayEvents) ->
                    item(key = "header_${date.toIsoKey()}") {
                        val badgeLabel = when (date) {
                            today -> "TODAY"
                            tomorrow -> "TOMORROW"
                            else -> date.shortWeekdayLabel().uppercase()
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (date == today) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = badgeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (date == today) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = "${date.shortMonthLabel()} ${date.day}, ${date.year}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "${dayEvents.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(
                        items = dayEvents,
                        key = { "agenda_${it.id}" }
                    ) { event ->
                        EventRowCard(
                            event = event,
                            onClick = { onEventClick(event) }
                        )
                    }
                    item(key = "spacer_${date.toIsoKey()}") {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}
