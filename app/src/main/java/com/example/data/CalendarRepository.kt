package com.example.data

import kotlinx.coroutines.flow.Flow

class CalendarRepository(private val dao: CalendarDao) {

    val allEvents: Flow<List<CalendarEventEntity>> = dao.observeAllEvents()

    val eventCount: Flow<Int> = dao.observeEventCount()

    suspend fun saveEvent(event: CalendarEventEntity): Long {
        val now = System.currentTimeMillis()
        return if (event.id == 0L) {
            dao.insertEvent(event.copy(createdAt = now, updatedAt = now))
        } else {
            dao.updateEvent(event.copy(updatedAt = now))
            event.id
        }
    }

    suspend fun deleteEvent(id: Long) {
        dao.deleteEventById(id)
    }
}
