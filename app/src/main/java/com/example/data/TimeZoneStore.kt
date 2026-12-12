package com.example.data

import android.content.Context
import java.util.Calendar
import java.util.TimeZone

data class AppTimeZone(
    val id: String,
    val label: String,
    val shortCode: String
)

object TimeZoneCatalog {
    const val AUTO_ID = "auto"

    val options = listOf(
        AppTimeZone(AUTO_ID, "Device Time (Auto)", "AUTO"),
        AppTimeZone("Asia/Kathmandu", "Nepal (Kathmandu, UTC+5:45)", "NPT"),
        AppTimeZone("Asia/Kolkata", "India (Kolkata, UTC+5:30)", "IST"),
        AppTimeZone("Asia/Dubai", "UAE (Dubai, UTC+4:00)", "GST"),
        AppTimeZone("Asia/Riyadh", "Saudi Arabia (Riyadh, UTC+3:00)", "AST"),
        AppTimeZone("Asia/Qatar", "Qatar (Doha, UTC+3:00)", "AST"),
        AppTimeZone("Asia/Kuala_Lumpur", "Malaysia (KL, UTC+8:00)", "MYT"),
        AppTimeZone("UTC", "UTC / GMT", "UTC"),
        AppTimeZone("Europe/London", "UK (London)", "UK"),
        AppTimeZone("America/Los_Angeles", "USA Pacific (LA)", "PT"),
        AppTimeZone("America/New_York", "USA Eastern (NY)", "ET")
    )

    fun resolve(id: String): TimeZone {
        return if (id.isBlank() || id == AUTO_ID) {
            TimeZone.getDefault()
        } else {
            TimeZone.getTimeZone(id)
        }
    }

    fun shortLabelFor(id: String, tz: TimeZone, nowMillis: Long): String {
        val match = options.find { it.id == id && it.id != AUTO_ID }
        if (match != null) return match.shortCode
        return tz.getDisplayName(tz.inDaylightTime(java.util.Date(nowMillis)), TimeZone.SHORT)
    }

    fun todayIn(id: String): DayDate {
        val tz = resolve(id)
        val cal = Calendar.getInstance(tz)
        return DayDate.fromCalendar(cal)
    }
}

class TimeZoneStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): String {
        return prefs.getString(KEY_TIME_ZONE_ID, TimeZoneCatalog.AUTO_ID)
            ?: TimeZoneCatalog.AUTO_ID
    }

    fun save(timeZoneId: String) {
        prefs.edit().putString(KEY_TIME_ZONE_ID, timeZoneId).apply()
    }

    companion object {
        private const val PREFS_NAME = "daymark_clock_prefs"
        private const val KEY_TIME_ZONE_ID = "selected_time_zone_id"
    }
}
