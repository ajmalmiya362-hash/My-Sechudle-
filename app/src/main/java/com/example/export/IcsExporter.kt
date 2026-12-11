package com.example.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.ScheduleDateUtils
import com.example.data.ScheduleEvent
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object IcsExporter {
    fun buildIcsContent(events: List<ScheduleEvent>): String {
        if (events.isEmpty()) return ""
        val lines = mutableListOf(
            "BEGIN:VCALENDAR",
            "VERSION:2.0",
            "PRODID:-//My Schedule//Android//EN",
            "CALSCALE:GREGORIAN"
        )
        val stampFmt = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val dtStamp = stampFmt.format(Date())
        val fallbackWeekStart = ScheduleDateUtils.weekStart(ScheduleDateUtils.todayCalendar())

        events.forEach { event ->
            val baseWeek = event.weekStartIso?.let { ScheduleDateUtils.parseIsoDate(it) } ?: fallbackWeekStart
            val eventDate = ScheduleDateUtils.addDays(baseWeek, event.dayOfWeek.coerceIn(0, 6))
            val dateDigits = ScheduleDateUtils.toIsoDate(eventDate).replace("-", "")
            val startMins = ScheduleDateUtils.parseTimeMinutes(event.startTime) ?: return@forEach
            val endMins = ScheduleDateUtils.parseTimeMinutes(event.endTime)
            val effectiveEnd = if (endMins != null && endMins > startMins) {
                event.endTime
            } else {
                ScheduleDateUtils.addMinutes(event.startTime, 45)
            }

            val dtStart = "${dateDigits}T${event.startTime.replace(":", "")}00"
            val dtEnd = "${dateDigits}T${effectiveEnd.replace(":", "")}00"

            lines.add("BEGIN:VEVENT")
            lines.add("UID:${event.id}@myschedule.app")
            lines.add("DTSTAMP:$dtStamp")
            lines.add("DTSTART:$dtStart")
            lines.add("DTEND:$dtEnd")
            if (event.weekStartIso.isNullOrBlank()) {
                lines.add("RRULE:FREQ=WEEKLY")
            }
            lines.add("SUMMARY:${escapeIcs(event.title)}")
            if (event.note.isNotBlank()) {
                lines.add("DESCRIPTION:${escapeIcs(event.note)}")
            }
            if (event.remindMinutes >= 0) {
                lines.add("BEGIN:VALARM")
                lines.add("ACTION:DISPLAY")
                lines.add("DESCRIPTION:${escapeIcs(event.title)}")
                lines.add("TRIGGER:-PT${event.remindMinutes}M")
                lines.add("END:VALARM")
            }
            lines.add("END:VEVENT")
        }
        lines.add("END:VCALENDAR")
        return lines.joinToString("\r\n")
    }

    fun shareIcsFile(context: Context, events: List<ScheduleEvent>): Boolean {
        val ics = buildIcsContent(events)
        if (ics.isBlank()) return false

        val dir = File(context.cacheDir, "calendar").apply { mkdirs() }
        val file = File(dir, "My-Schedule.ics")
        file.writeText(ics, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/calendar"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "My Schedule (.ics)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Export My-Schedule.ics").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        return true
    }

    private fun escapeIcs(text: String): String =
        text.replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace("\r\n", "\\n")
            .replace("\n", "\\n")
}
