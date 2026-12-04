package com.gymdays.app.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.gymdays.app.data.db.entities.RoutineDayEntity
import com.gymdays.app.data.db.entities.RoutineEntity
import com.gymdays.app.data.db.entities.RoutineExerciseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RoutineDao {
    @Query("DELETE FROM routine_exercise")
    suspend fun deleteAllRoutineExercises()

    @Query("DELETE FROM routine_day")
    suspend fun deleteAllDays()

    @Query("DELETE FROM routine")
    suspend fun deleteAllRoutines()

    @Query("SELECT * FROM routine_exercise")
    suspend fun allRoutineExerciseRows(): List<RoutineExerciseEntity>

    @Query("SELECT * FROM routine_day")
    suspend fun allRoutineDayRows(): List<RoutineDayEntity>

    @Query("SELECT * FROM routine WHERE id=:id")
    suspend fun routine(id: String): RoutineEntity

    @Query("SELECT * FROM routine_day WHERE id=:id")
    suspend fun day(id: String): RoutineDayEntity

    @Query("SELECT * FROM routine_exercise WHERE id=:id")
    suspend fun slot(id: String): RoutineExerciseEntity

    @Query("SELECT COUNT(*) FROM session WHERE dayId=:dayId")
    suspend fun sessionCountForDay(dayId: String): Int

    @Upsert
    suspend fun upsert(value: RoutineEntity)

    @Delete
    suspend fun delete(value: RoutineEntity)

    @Upsert
    suspend fun upsert(value: RoutineDayEntity)

    @Delete
    suspend fun delete(value: RoutineDayEntity)

    @Upsert
    suspend fun upsert(value: RoutineExerciseEntity)

    @Delete
    suspend fun delete(value: RoutineExerciseEntity)

    @Query("SELECT * FROM routine ORDER BY name, id")
    fun observeRoutines(): Flow<List<RoutineEntity>>

    @Query("SELECT * FROM routine WHERE isActive LIMIT 1")
    fun observeActive(): Flow<RoutineEntity?>

    @Transaction
    @Query("UPDATE routine SET isActive = (id = :id) WHERE EXISTS (SELECT 1 FROM routine WHERE id = :id)")
    suspend fun setActive(id: String)

    @Query("SELECT * FROM routine_day WHERE routineId = :routineId ORDER BY position, id")
    fun daysFor(routineId: String): Flow<List<RoutineDayEntity>>

    @Transaction
    @Query("SELECT * FROM routine_exercise WHERE dayId = :dayId ORDER BY position, id")
    fun exercisesForDay(dayId: String): Flow<List<RoutineExerciseWithExercise>>

    @Query("SELECT EXISTS(SELECT 1 FROM routine WHERE id = :id AND isActive)")
    suspend fun isActive(id: String): Boolean

    @Query("DELETE FROM routine WHERE id = :id")
    suspend fun deleteRoutine(id: String)

    @Query("DELETE FROM routine_exercise WHERE id = :id")
    suspend fun deleteRoutineExercise(id: String)
}
