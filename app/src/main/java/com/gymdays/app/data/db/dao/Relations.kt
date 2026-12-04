package com.gymdays.app.data.db.dao

import androidx.room.Embedded
import androidx.room.Relation
import com.gymdays.app.data.db.entities.ExerciseEntity
import com.gymdays.app.data.db.entities.RoutineExerciseEntity
import com.gymdays.app.data.db.entities.SessionEntity
import com.gymdays.app.data.db.entities.SessionEntryEntity
import java.time.LocalDate

data class RoutineExerciseWithExercise(
    @Embedded val routineExercise: RoutineExerciseEntity,
    @Relation(parentColumn = "exerciseId", entityColumn = "id") val exercise: ExerciseEntity,
)

data class DayLastDate(
    val dayId: String,
    val date: LocalDate,
)

data class SessionWithEntries(
    @Embedded val session: SessionEntity,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val entries: List<SessionEntryEntity>,
)

data class EntryWithDate(
    @Embedded val entry: SessionEntryEntity,
    val date: LocalDate,
    /** Day of the owning session; with [date] this identifies the session screen to open. */
    val dayId: String,
    /** True when the owning session belongs to the active routine, the only one the session screen can open. */
    val routineActive: Boolean,
)
