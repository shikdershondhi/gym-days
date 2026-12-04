package com.gymdays.app.data.repo

import androidx.room.withTransaction
import com.gymdays.app.data.db.GymDaysDatabase
import com.gymdays.app.data.db.entities.CycleEntity
import com.gymdays.app.data.db.entities.SessionEntity
import com.gymdays.app.data.db.entities.SessionEntryEntity
import com.gymdays.app.data.db.entities.WeightKind
import com.gymdays.app.data.io.MAX_TEXT
import com.gymdays.app.domain.CycleMath
import com.gymdays.app.domain.ParseResult
import com.gymdays.app.domain.Weight
import com.gymdays.app.domain.WeightUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

class SessionRepository
    @Inject
    constructor(
        private val db: GymDaysDatabase,
        private val clock: Clock,
    ) {
        private val dao = db.sessionDao()
        private val routines = db.routineDao()

        suspend fun startOrResume(
            routineId: String,
            dayId: String,
            date: LocalDate,
        ): String =
            db.withTransaction {
                val routine = routines.routine(routineId)
                require(routine.isActive && routines.day(dayId).routineId == routineId)
                dao.find(dayId, date)?.let { return@withTransaction it.id }
                val cycles = db.cycleDao()
                val open = cycles.openCycle(routineId)
                val cycle =
                    open?.copy(startDate = CycleMath.startAfterBackdate(open.startDate, date))
                        ?: CycleEntity(newId(), routineId, 1, date, routine.cycleWeeks, null)
                if (open != cycle) cycles.upsert(cycle)
                val session = SessionEntity(newId(), routineId, dayId, cycle.id, date, clock.millis(), null, null)
                dao.insertSession(session)
                for (slot in routines.exercisesForDay(dayId).first()) {
                    val (kg, kind) = prefill(slot.exercise.id)
                    dao.upsertEntry(
                        SessionEntryEntity(
                            newId(),
                            session.id,
                            slot.routineExercise.id,
                            slot.exercise.id,
                            slot.exercise.name,
                            false,
                            kg,
                            null,
                            kind,
                            null,
                        ),
                    )
                }
                session.id
            }

        suspend fun findSessionId(
            dayId: String,
            date: LocalDate,
        ) = dao.find(dayId, date)?.id

        suspend fun deleteSession(id: String) = dao.deleteSession(id)

        fun observeSession(id: String) =
            db.invalidationTracker.createFlow("session", "session_entry", "routine_day", "routine_exercise").mapNotNull {
                db.withTransaction {
                    val session = dao.session(id) ?: return@withTransaction null
                    val prescriptions =
                        routines.exercisesForDay(session.dayId).first().associate {
                            it.routineExercise.id to
                                it.routineExercise
                        }
                    val entries =
                        dao.entries(id).first().map {
                            val slot = prescriptions[it.routineExerciseId]
                            EntryUi(
                                it.id,
                                it.exerciseId,
                                it.exerciseNameSnapshot,
                                slot?.sets,
                                slot?.reps,
                                slot?.repsText,
                                it.done,
                                it.weightKg,
                                it.weightKind,
                                it.weightEntered,
                                it.note,
                            )
                        }
                    SessionUi(session, routines.day(session.dayId).name, entries, entries.count { it.done }, entries.size)
                }
            }

        suspend fun setDone(
            entryId: String,
            done: Boolean,
        ) = dao.setDone(entryId, done)

        suspend fun setWeight(
            entryId: String,
            text: String,
            unit: WeightUnit,
        ): ParseResult {
            val result = Weight.parse(text, unit)
            if (result is ParseResult.Ok) dao.setWeight(entryId, Weight.kgOf(result.value), result.entered, Weight.toKind(result.value))
            return result
        }

        suspend fun setEntryNote(
            entryId: String,
            note: String?,
        ) = dao.setEntryNote(entryId, note?.take(MAX_TEXT))

        suspend fun setSessionNote(
            sessionId: String,
            note: String?,
        ) = dao.setSessionNote(sessionId, note?.take(MAX_TEXT))

        suspend fun finish(sessionId: String) = dao.finish(sessionId, clock.millis())

        suspend fun prefill(exerciseId: String): Pair<Double?, WeightKind> {
            val entry = dao.latestWeightedEntry(exerciseId)
            return entry?.weightKg to (entry?.weightKind ?: WeightKind.NONE)
        }
    }
