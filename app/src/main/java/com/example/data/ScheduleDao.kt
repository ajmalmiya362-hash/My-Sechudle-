package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedule_events ORDER BY dayOfWeek ASC, startTime ASC")
    fun observeAllEvents(): Flow<List<ScheduleEvent>>

    @Query("SELECT * FROM schedule_events ORDER BY dayOfWeek ASC, startTime ASC")
    suspend fun getAllEventsOnce(): List<ScheduleEvent>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvent(event: ScheduleEvent)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvents(events: List<ScheduleEvent>)

    @Query("DELETE FROM schedule_events WHERE id = :id")
    suspend fun deleteEventById(id: String)
}
