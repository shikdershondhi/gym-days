package com.gymdays.app.data.repo

import com.gymdays.app.data.db.dao.RoutineExerciseWithExercise
import com.gymdays.app.data.db.entities.RoutineDayEntity
import com.gymdays.app.data.db.entities.RoutineEntity
import com.gymdays.app.data.db.entities.SessionEntity
import com.gymdays.app.data.db.entities.WeightKind
import java.util.UUID

internal fun newId() = UUID.randomUUID().toString()

data class RoutineWithDays(
    val routine: RoutineEntity,
    val days: List<DayWithExercises>,
)

data class DayWithExercises(
    val day: RoutineDayEntity,
    val exercises: List<RoutineExerciseWithExercise>,
)

data class SessionUi(
    val session: SessionEntity,
    val dayName: String,
    val entries: List<EntryUi>,
    val doneCount: Int,
    val total: Int,
)

data class EntryUi(
    val entryId: String,
    val exerciseId: String,
    val name: String,
    val sets: Int?,
    val reps: Int?,
    val repsText: String?,
    val done: Boolean,
    val weightKg: Double?,
    val weightKind: WeightKind,
    val weightEntered: String?,
    val note: String?,
)
