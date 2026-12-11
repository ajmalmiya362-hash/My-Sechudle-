package com.example.data

import java.util.Calendar
import java.util.Locale

object ScheduleDateUtils {
    fun todayCalendar(): Calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    /** Returns 0 = Sunday .. 6 = Saturday */
    fun currentDayIndex(): Int = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1

    fun currentMinutesOfDay(): Int {
        val now = Calendar.getInstance()
        return now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
    }

    fun weekStart(cal: Calendar): Calendar {
        val copy = cal.clone() as Calendar
        copy.set(Calendar.HOUR_OF_DAY, 0)
        copy.set(Calendar.MINUTE, 0)
        copy.set(Calendar.SECOND, 0)
        copy.set(Calendar.MILLISECOND, 0)
        val offsetFromSunday = copy.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        copy.add(Calendar.DAY_OF_YEAR, -offsetFromSunday)
        return copy
    }

    fun addDays(cal: Calendar, days: Int): Calendar {
        val copy = cal.clone() as Calendar
        copy.add(Calendar.DAY_OF_YEAR, days)
        return copy
    }

    fun toIsoDate(cal: Calendar): String {
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
    }

    fun parseIsoDate(iso: String): Calendar? {
        val parts = iso.split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, m - 1)
            set(Calendar.DAY_OF_MONTH, d)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    fun parseTimeMinutes(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun formatTime(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun addMinutes(hhmm: String, deltaMinutes: Int): String {
        val mins = parseTimeMinutes(hhmm) ?: return hhmm
        val target = (mins + deltaMinutes).coerceIn(0, 23 * 60 + 59)
        return formatTime(target / 60, target % 60)
    }

    fun formatDuration(start: String, end: String, isEnglish: Boolean): String {
        val s = parseTimeMinutes(start) ?: return ""
        val e = parseTimeMinutes(end) ?: return ""
        val diff = e - s
        if (diff <= 0) return ""
        val h = diff / 60
        val m = diff % 60
        return if (isEnglish) {
            when {
                h > 0 && m > 0 -> "${h}h ${m}m"
                h > 0 -> "${h}h"
                else -> "${m}m"
            }
        } else {
            when {
                h > 0 && m > 0 -> "${h} घण्टा ${m} मि"
                h > 0 -> "${h} घण्टा"
                else -> "${m} मिनेट"
            }
        }
    }
}
