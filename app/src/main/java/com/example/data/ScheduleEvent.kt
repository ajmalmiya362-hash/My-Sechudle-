package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "schedule_events")
data class ScheduleEvent(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val dayOfWeek: Int, // 0 = Sunday .. 6 = Saturday
    val startTime: String, // "HH:MM" 24h
    val endTime: String = "", // "HH:MM" 24h or ""
    val remindMinutes: Int = 10, // -1 = none, 0, 5, 10, 15, 30, 60
    val weekStartIso: String? = null, // null = repeat every week, or "YYYY-MM-DD"
    val colorKey: String = "cobalt",
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
