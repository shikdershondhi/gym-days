package com.gymdays.app.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.gymdays.app.data.db.entities.ExerciseEntity

@Dao
interface ExerciseDao {
    @Query("DELETE FROM exercise")
    suspend fun deleteAll()

    @Query("SELECT * FROM exercise")
    suspend fun allExerciseRows(): List<ExerciseEntity>

    @Query("SELECT * FROM exercise WHERE id=:id")
    fun observe(id: String): kotlinx.coroutines.flow.Flow<ExerciseEntity?>

    @Query("SELECT * FROM exercise WHERE libraryId=:libraryId ORDER BY createdAt,id LIMIT 1")
    suspend fun fromLibrary(libraryId: String): ExerciseEntity?

    @Query("SELECT * FROM exercise WHERE source = 'BUILTIN' AND name = :name ORDER BY createdAt, id LIMIT 1")
    suspend fun builtInByName(name: String): ExerciseEntity?

    @Upsert
    suspend fun upsert(value: ExerciseEntity)

    @Delete
    suspend fun delete(value: ExerciseEntity)

    @Query("SELECT * FROM exercise WHERE id = :id")
    suspend fun byId(id: String): ExerciseEntity?
}
