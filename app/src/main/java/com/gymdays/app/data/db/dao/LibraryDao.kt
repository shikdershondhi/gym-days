package com.gymdays.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.gymdays.app.data.db.entities.LibraryExerciseEntity
import kotlinx.serialization.json.Json

@Dao
interface LibraryDao {
    @Query("SELECT * FROM library_exercise ORDER BY name, id")
    suspend fun sorted(): List<LibraryExerciseEntity>

    @Query("SELECT count(*) FROM library_exercise")
    suspend fun count(): Int

    @Query("DELETE FROM library_exercise")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(list: List<LibraryExerciseEntity>)

    @Transaction
    suspend fun replaceAll(list: List<LibraryExerciseEntity>) {
        deleteAll()
        insertAll(list)
    }

    @Query(
        "SELECT e.* FROM library_exercise e JOIN library_exercise_fts ON e.rowid = library_exercise_fts.docid WHERE library_exercise_fts MATCH :ftsQuery ORDER BY e.name, e.id LIMIT :limit",
    )
    suspend fun search(
        ftsQuery: String,
        limit: Int = 50,
    ): List<LibraryExerciseEntity>

    @Query("SELECT * FROM library_exercise WHERE id = :id")
    suspend fun byId(id: String): LibraryExerciseEntity?

    @Query("SELECT DISTINCT equipment FROM library_exercise WHERE equipment IS NOT NULL ORDER BY equipment")
    suspend fun distinctEquipment(): List<String>

    @Query("SELECT DISTINCT primaryMuscles FROM library_exercise UNION SELECT DISTINCT secondaryMuscles FROM library_exercise")
    suspend fun muscleGroups(): List<String>

    suspend fun distinctMuscles(): List<String> = muscleGroups().flatMap { Json.decodeFromString<List<String>>(it) }.distinct().sorted()
}
