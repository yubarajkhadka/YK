package com.example.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Simple API-24-safe calendar date representation (month is 1..12).
 */
data class DayDate(
    val year: Int,
    val month: Int,
    val day: Int
) : Comparable<DayDate> {

    override fun compareTo(other: DayDate): Int {
        if (year != other.year) return year - other.year
        if (month != other.month) return month - other.month
        return day - other.day
    }

    fun toIsoKey(): String = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    fun toEpochMillisUtc(): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
        }
        return cal.timeInMillis
    }

    fun toLocalCalendar(): Calendar {
        return Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
        }
    }

    fun dayOfWeek(): Int {
        // 1 = Sunday, 2 = Monday, ..., 7 = Saturday
        return toLocalCalendar().get(Calendar.DAY_OF_WEEK)
    }

    fun plusDays(days: Int): DayDate {
        val cal = toLocalCalendar().apply { add(Calendar.DAY_OF_MONTH, days) }
        return fromCalendar(cal)
    }

    fun plusMonths(months: Int): DayDate {
        val cal = toLocalCalendar().apply { add(Calendar.MONTH, months) }
        return fromCalendar(cal)
    }

    fun daysInMonth(): Int {
        return toLocalCalendar().getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun firstOfMonth(): DayDate = DayDate(year, month, 1)

    fun startOfWeek(firstDayOfWeek: Int = Calendar.SUNDAY): DayDate {
        val dow = dayOfWeek()
        val diff = (dow - firstDayOfWeek + 7) % 7
        return plusDays(-diff)
    }

    fun monthYearLabel(): String {
        val monthNames = arrayOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )
        return "${monthNames[(month - 1).coerceIn(0, 11)]} $year"
    }

    fun shortMonthLabel(): String {
        val shortNames = arrayOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
        )
        return shortNames[(month - 1).coerceIn(0, 11)]
    }

    fun shortWeekdayLabel(): String {
        val names = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        return names[(dayOfWeek() - 1).coerceIn(0, 6)]
    }

    fun fullWeekdayLabel(): String {
        val names = arrayOf(
            "Sunday", "Monday", "Tuesday", "Wednesday",
            "Thursday", "Friday", "Saturday"
        )
        return names[(dayOfWeek() - 1).coerceIn(0, 6)]
    }

    fun fullDisplayLabel(): String = "${fullWeekdayLabel()}, ${shortMonthLabel()} $day, $year"

    fun compactDisplayLabel(): String = "${shortWeekdayLabel()}, ${shortMonthLabel()} $day"

    companion object {
        fun today(): DayDate = fromCalendar(Calendar.getInstance())

        fun fromCalendar(cal: Calendar): DayDate = DayDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )

        fun fromEpochMillisUtc(millis: Long): DayDate {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = millis
            }
            return DayDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun parseIso(key: String): DayDate? {
            val parts = key.split("-")
            if (parts.size != 3) return null
            val y = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val d = parts[2].toIntOrNull() ?: return null
            if (m !in 1..12 || d !in 1..31) return null
            return DayDate(y, m, d)
        }
    }
}

fun formatMinuteOfDay(minute: Int): String {
    val clamped = minute.coerceIn(0, 1440)
    val h24 = (clamped / 60) % 24
    val m = clamped % 60
    val period = if (h24 < 12) "AM" else "PM"
    val h12 = when {
        h24 == 0 -> 12
        h24 > 12 -> h24 - 12
        else -> h24
    }
    return if (clamped == 1440) "12:00 AM" else String.format(Locale.US, "%d:%02d %s", h12, m, period)
}

fun formatHourLabel(hour24: Int): String {
    return when {
        hour24 == 0 -> "12 AM"
        hour24 < 12 -> "$hour24 AM"
        hour24 == 12 -> "12 PM"
        else -> "${hour24 - 12} PM"
    }
}

fun currentMinuteOfDay(): Int {
    val now = Calendar.getInstance()
    return now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
}

enum class EventCategory(
    val label: String,
    val color: Color,
    val softColor: Color,
    val icon: ImageVector
) {
    WORK(
        label = "Work",
        color = Color(0xFF2563EB),
        softColor = Color(0xFFDBEAFE),
        icon = Icons.Rounded.Work
    ),
    PERSONAL(
        label = "Personal",
        color = Color(0xFF7C3AED),
        softColor = Color(0xFFEDE9FE),
        icon = Icons.Rounded.Person
    ),
    HEALTH(
        label = "Health",
        color = Color(0xFF059669),
        softColor = Color(0xFFD1FAE5),
        icon = Icons.Rounded.Favorite
    ),
    STUDY(
        label = "Study",
        color = Color(0xFFD97706),
        softColor = Color(0xFFFEF3C7),
        icon = Icons.Rounded.School
    ),
    FINANCE(
        label = "Finance",
        color = Color(0xFF0D9488),
        softColor = Color(0xFFCCFBF1),
        icon = Icons.Rounded.AccountBalanceWallet
    ),
    TRAVEL(
        label = "Travel",
        color = Color(0xFFE11D48),
        softColor = Color(0xFFFFE4E6),
        icon = Icons.Rounded.Flight
    );

    companion object {
        fun fromName(raw: String): EventCategory =
            entries.firstOrNull { it.name == raw } ?: WORK
    }
}

enum class EventReminder(val label: String) {
    NONE("No reminder"),
    MIN_10("10 min before"),
    MIN_15("15 min before"),
    MIN_30("30 min before"),
    HOUR_1("1 hour before"),
    DAY_1("1 day before");

    companion object {
        fun fromName(raw: String): EventReminder =
            entries.firstOrNull { it.name == raw } ?: MIN_15
    }
}

enum class RepeatRule(val label: String) {
    NONE("Does not repeat"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly");

    companion object {
        fun fromName(raw: String): RepeatRule =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class CalendarViewMode(val label: String) {
    MONTH("Month"),
    WEEK("Week"),
    DAY("Day"),
    AGENDA("Agenda"),
    MESSAGES("Messages"),
    REELS("Reels")
}

@Entity(tableName = "calendar_events")
data class CalendarEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val location: String = "",
    val dateKey: String,
    val endDateKey: String = dateKey,
    val startMinute: Int = 540,
    val endMinute: Int = 600,
    val allDay: Boolean = false,
    val category: String = EventCategory.WORK.name,
    val reminder: String = EventReminder.MIN_15.name,
    val repeatRule: String = RepeatRule.NONE.name,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val eventCategory: EventCategory get() = EventCategory.fromName(category)
    val eventReminder: EventReminder get() = EventReminder.fromName(reminder)
    val eventRepeatRule: RepeatRule get() = RepeatRule.fromName(repeatRule)
    val startDate: DayDate get() = DayDate.parseIso(dateKey) ?: DayDate.today()
    val endDate: DayDate get() = DayDate.parseIso(endDateKey) ?: startDate

    fun timeRangeLabel(): String {
        return if (allDay) "All day"
        else "${formatMinuteOfDay(startMinute)} – ${formatMinuteOfDay(endMinute)}"
    }

    fun occursOn(target: DayDate): Boolean {
        val start = startDate
        val end = if (endDate < start) start else endDate
        if (target < start) return false
        return when (eventRepeatRule) {
            RepeatRule.NONE -> target in start..end
            RepeatRule.DAILY -> true
            RepeatRule.WEEKLY -> target.dayOfWeek() == start.dayOfWeek()
            RepeatRule.MONTHLY -> {
                val maxDay = target.daysInMonth()
                val effectiveDay = minOf(start.day, maxDay)
                target.day == effectiveDay
            }
        }
    }
}

data class EventOccurrence(
    val event: CalendarEventEntity,
    val date: DayDate
)
