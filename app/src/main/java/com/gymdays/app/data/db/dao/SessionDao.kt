package com.gymdays.app.data.db.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.gymdays.app.data.db.entities.SessionEntity
import com.gymdays.app.data.db.entities.SessionEntryEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface SessionDao {
    @Query("DELETE FROM session WHERE id = :id")
    suspend fun deleteSession(id: String)

    @Query("DELETE FROM session_entry")
    suspend fun deleteAllEntries()

    @Query("DELETE FROM session")
    suspend fun deleteAllSessions()

    @Query("SELECT * FROM session")
    suspend fun allSessionRows(): List<SessionEntity>

    @Query("SELECT * FROM session_entry")
    suspend fun allSessionEntryRows(): List<SessionEntryEntity>

    @Query("SELECT * FROM session WHERE id=:id")
    suspend fun session(id: String): SessionEntity?

    @Query("SELECT * FROM session WHERE routineId=:routineId ORDER BY date DESC, startedAt DESC")
    fun sessions(routineId: String): Flow<List<SessionEntity>>

    @Query(
        """
        SELECT s.*, (SELECT COUNT(*) FROM session_entry e WHERE e.sessionId = s.id AND e.done) AS doneCount
        FROM session s WHERE s.routineId = :routineId ORDER BY s.date DESC, s.startedAt DESC
        """,
    )
    fun sessionSummaries(routineId: String): Flow<List<SessionSummary>>

    @Query("UPDATE session_entry SET done=:done WHERE id=:id")
    suspend fun setDone(
        id: String,
        done: Boolean,
    )

    @Query("UPDATE session_entry SET weightKg=:kg, weightEntered=:text, weightKind=:kind WHERE id=:id")
    suspend fun setWeight(
        id: String,
        kg: Double?,
        text: String,
        kind: com.gymdays.app.data.db.entities.WeightKind,
    )

    @Query("UPDATE session_entry SET note=:note WHERE id=:id")
    suspend fun setEntryNote(
        id: String,
        note: String?,
    )

    @Query("UPDATE session SET note=:note WHERE id=:id")
    suspend fun setSessionNote(
        id: String,
        note: String?,
    )

    @Query("UPDATE session SET finishedAt=COALESCE(finishedAt,:now) WHERE id=:id")
    suspend fun finish(
        id: String,
        now: Long,
    )

    @Query("SELECT * FROM session WHERE dayId = :dayId AND date = :date")
    suspend fun find(
        dayId: String,
        date: LocalDate,
    ): SessionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(value: SessionEntity)

    @Update
    suspend fun updateSession(value: SessionEntity): Int

    @Transaction
    suspend fun upsertSession(value: SessionEntity) {
        if (updateSession(value) == 0) insertSession(value)
    }

    @Upsert
    suspend fun upsertEntry(value: SessionEntryEntity)

    @Query("SELECT * FROM session_entry WHERE sessionId = :sessionId ORDER BY rowid")
    fun entries(sessionId: String): Flow<List<SessionEntryEntity>>

    @Query(
        "SELECT e.* FROM session_entry e JOIN session s ON s.id = e.sessionId WHERE e.exerciseId = :exerciseId AND e.weightKind != 'NONE' ORDER BY s.date DESC, s.startedAt DESC, e.rowid DESC LIMIT 1",
    )
    suspend fun latestWeightedEntry(exerciseId: String): SessionEntryEntity?

    @Query("SELECT dayId, MAX(date) AS date FROM session WHERE routineId = :routineId GROUP BY dayId")
    suspend fun lastSessionDatePerDay(routineId: String): List<DayLastDate>

    @Transaction
    @Query("SELECT * FROM session WHERE cycleId = :cycleId ORDER BY date, startedAt")
    fun sessionsInCycle(cycleId: String): Flow<List<SessionWithEntries>>

    @Query(
        "SELECT e.*, s.date AS date, s.dayId AS dayId, r.isActive AS routineActive FROM session_entry e JOIN session s ON s.id = e.sessionId JOIN routine r ON r.id = s.routineId WHERE e.exerciseId = :exerciseId ORDER BY s.date DESC, s.startedAt DESC",
    )
    fun entriesForExercise(exerciseId: String): Flow<List<EntryWithDate>>
}

data class SessionSummary(
    @Embedded val session: SessionEntity,
    val doneCount: Int,
)
