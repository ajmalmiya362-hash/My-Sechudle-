package com.example

import com.example.data.ScheduleDateUtils
import com.example.data.ScheduleEvent
import com.example.export.IcsExporter
import com.example.reminders.ReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun icsExportIncludesWeeklyRecurrenceAndValarm() {
        val event = ScheduleEvent(
            id = "ev-1",
            title = "English Literature",
            dayOfWeek = 1,
            startTime = "09:30",
            endTime = "10:45",
            remindMinutes = 10,
            weekStartIso = null,
            note = "Room 204"
        )
        val ics = IcsExporter.buildIcsContent(listOf(event))
        assertTrue(ics.contains("BEGIN:VCALENDAR"))
        assertTrue(ics.contains("RRULE:FREQ=WEEKLY"))
        assertTrue(ics.contains("SUMMARY:English Literature"))
        assertTrue(ics.contains("TRIGGER:-PT10M"))
    }

    @Test
    fun reminderTriggerSchedulesInFuture() {
        val event = ScheduleEvent(
            id = "ev-2",
            title = "Math",
            dayOfWeek = 3,
            startTime = "14:00",
            remindMinutes = 15,
            weekStartIso = null
        )
        val now = 1_765_000_000_000L
        val trigger = ReminderScheduler.computeNextTriggerMillis(event, now)
        assertNotNull(trigger)
        assertTrue(trigger!! > now)
    }

    @Test
    fun durationFormattingWorksForBothLanguages() {
        assertEquals("1h 15m", ScheduleDateUtils.formatDuration("09:00", "10:15", isEnglish = true))
        assertEquals("45 मिनेट", ScheduleDateUtils.formatDuration("09:00", "09:45", isEnglish = false))
    }
}
