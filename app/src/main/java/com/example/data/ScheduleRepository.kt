package com.example.data

import android.content.Context
import com.example.reminders.ReminderScheduler
import kotlinx.coroutines.flow.Flow

class ScheduleRepository(
    private val context: Context,
    private val scheduleDao: ScheduleDao
) {
    val allEvents: Flow<List<ScheduleEvent>> = scheduleDao.observeAllEvents()

    suspend fun saveEvent(event: ScheduleEvent) {
        scheduleDao.upsertEvent(event)
        ReminderScheduler.scheduleEvent(context, event)
    }

    suspend fun saveEvents(events: List<ScheduleEvent>) {
        scheduleDao.upsertEvents(events)
        events.forEach { ReminderScheduler.scheduleEvent(context, it) }
    }

    suspend fun deleteEvent(id: String) {
        scheduleDao.deleteEventById(id)
        ReminderScheduler.cancelEvent(context, id)
    }

    suspend fun syncAllAlarms() {
        val events = scheduleDao.getAllEventsOnce()
        ReminderScheduler.rescheduleAll(context, events)
    }
}
