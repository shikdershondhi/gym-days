package com.gymdays.app.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.gymdays.app.data.db.entities.WeekNoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WeekNoteDao {
    @Query("DELETE FROM week_note")
    suspend fun deleteAll()

    @Query("SELECT * FROM week_note")
    suspend fun allWeekNoteRows(): List<WeekNoteEntity>

    @Upsert
    suspend fun upsert(value: WeekNoteEntity)

    @Delete
    suspend fun delete(value: WeekNoteEntity)

    @Query("SELECT * FROM week_note WHERE cycleId = :cycleId ORDER BY week, dayId")
    fun notesFor(cycleId: String): Flow<List<WeekNoteEntity>>
}
