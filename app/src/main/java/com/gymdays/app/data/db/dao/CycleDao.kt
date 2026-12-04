package com.gymdays.app.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.gymdays.app.data.db.entities.CycleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CycleDao {
    @Query("DELETE FROM cycle")
    suspend fun deleteAll()

    @Query("SELECT * FROM cycle")
    suspend fun allCycleRows(): List<CycleEntity>

    @Upsert
    suspend fun upsert(value: CycleEntity)

    @Query("SELECT * FROM cycle WHERE routineId = :routineId AND endedAt IS NULL ORDER BY `index` DESC LIMIT 1")
    suspend fun openCycle(routineId: String): CycleEntity?

    @Query("SELECT * FROM cycle WHERE routineId = :routineId ORDER BY `index`")
    fun cyclesFor(routineId: String): Flow<List<CycleEntity>>
}
