package com.gymdays.app.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.gymdays.app.data.db.entities.BodyWeightEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BodyWeightDao {
    @Query("DELETE FROM body_weight")
    suspend fun deleteAll()

    @Upsert
    suspend fun upsert(value: BodyWeightEntity)

    @Delete
    suspend fun delete(value: BodyWeightEntity)

    @Query("SELECT * FROM body_weight ORDER BY date")
    fun observeAll(): Flow<List<BodyWeightEntity>>
}
