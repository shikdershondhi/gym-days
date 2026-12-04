package com.gymdays.app.data.repo

import androidx.room.withTransaction
import com.gymdays.app.data.db.GymDaysDatabase
import com.gymdays.app.data.db.entities.CycleEntity
import com.gymdays.app.data.db.entities.RoutineDayEntity
import com.gymdays.app.data.db.entities.RoutineEntity
import com.gymdays.app.data.db.entities.RoutineExerciseEntity
import com.gymdays.app.data.io.MAX_NAME
import com.gymdays.app.data.io.MAX_TEXT
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

class RoutineRepository
    @Inject
    constructor(
        private val db: GymDaysDatabase,
        private val clock: Clock,
    ) {
        private val dao = db.routineDao()

        private fun observeStructure(id: String?) =
            db.invalidationTracker.createFlow("routine", "routine_day", "routine_exercise", "exercise").map {
                db.withTransaction {
                    val routine = if (id == null) dao.observeActive().first() else dao.observeRoutines().first().find { it.id == id }
                    routine?.let { structure(it) }
                }
            }

        private suspend fun structure(routine: RoutineEntity) =
            RoutineWithDays(
                routine,
                dao.daysFor(routine.id).first().map {
                    DayWithExercises(it, dao.exercisesForDay(it.id).first())
                },
            )

        fun observeActive() = observeStructure(null)

        fun observeAll() = dao.observeRoutines()

        fun observe(id: String) = observeStructure(id)

        suspend fun uniqueName(base: String): String {
            val names = observeAll().first().map { it.name }.toSet()
            val bounded = base.take(MAX_NAME)
            if (bounded !in names) return bounded
            // Suffixed names stay within the 100-character name limit the import validator enforces.
            return generateSequence(2) { it + 1 }
                .map { n ->
                    val suffix = " ($n)"
                    base.take(MAX_NAME - suffix.length) + suffix
                }.first { it !in names }
        }

        suspend fun create(name: String): String =
            db.withTransaction {
                val id = newId()
                val now = clock.millis()
                dao.upsert(RoutineEntity(id, uniqueName(name), null, null, 8, dao.observeActive().first() == null, null, now, now))
                id
            }

        suspend fun duplicate(id: String): String =
            db.withTransaction {
                val source = structure(dao.routine(id))
                val copy = newId()
                val now = clock.millis()
                dao.upsert(
                    source.routine.copy(
                        id = copy,
                        name = uniqueName(source.routine.name),
                        isActive = false,
                        builtInKey = null,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
                for (day in source.days) {
                    val dayId = newId()
                    dao.upsert(day.day.copy(id = dayId, routineId = copy))
                    day.exercises.forEach { dao.upsert(it.routineExercise.copy(id = newId(), dayId = dayId)) }
                }
                copy
            }

        suspend fun rename(
            id: String,
            name: String,
        ) = db.withTransaction {
            dao.upsert(dao.routine(id).copy(name = name.take(MAX_NAME), updatedAt = clock.millis()))
        }

        suspend fun setCycleWeeks(
            id: String,
            weeks: Int,
        ) = db.withTransaction {
            require(weeks > 0)
            dao.upsert(dao.routine(id).copy(cycleWeeks = weeks, updatedAt = clock.millis()))
        }

        /** Returns false if the routine is active at the time of deletion. */
        suspend fun delete(id: String): Boolean =
            db.withTransaction {
                if (dao.isActive(id)) return@withTransaction false
                dao.deleteRoutine(id)
                true
            }

        suspend fun setActive(id: String) = dao.setActive(id)

        suspend fun addDay(
            routineId: String,
            name: String,
            focus: String? = null,
        ): String =
            db.withTransaction {
                val day =
                    RoutineDayEntity(
                        newId(),
                        routineId,
                        (
                            dao
                                .daysFor(routineId)
                                .first()
                                .lastOrNull()
                                ?.position ?: -1
                        ) + 1,
                        name.take(MAX_NAME),
                        focus?.take(MAX_NAME),
                    )
                dao.upsert(day)
                day.id
            }

        suspend fun updateDay(
            dayId: String,
            name: String,
            focus: String?,
        ) = db.withTransaction {
            dao.upsert(dao.day(dayId).copy(name = name.take(MAX_NAME), focus = focus?.take(MAX_NAME)))
        }

        suspend fun deleteDay(dayId: String) = db.withTransaction { dao.delete(dao.day(dayId)) }

        suspend fun sessionCountForDay(dayId: String) = dao.sessionCountForDay(dayId)

        suspend fun moveDay(
            dayId: String,
            toPosition: Int,
        ) = db.withTransaction {
            val day = dao.day(dayId)
            val days = dao.daysFor(day.routineId).first().toMutableList()
            days.remove(day)
            days.add(toPosition.coerceIn(0, days.size), day)
            days.forEachIndexed { index, item -> dao.upsert(item.copy(position = index)) }
        }

        /** Resolves the catalog item and inserts its day slot in a single transaction. */
        suspend fun addCatalogExercise(
            dayId: String,
            sets: Int,
            reps: Int?,
            repsText: String?,
            resolveExercise: suspend () -> String,
        ): String = db.withTransaction { addExercise(dayId, resolveExercise(), sets, reps, repsText) }

        suspend fun addExercise(
            dayId: String,
            exerciseId: String,
            sets: Int,
            reps: Int?,
            repsText: String?,
        ): String =
            db.withTransaction {
                val position =
                    (
                        dao
                            .exercisesForDay(dayId)
                            .first()
                            .lastOrNull()
                            ?.routineExercise
                            ?.position ?: -1
                    ) + 1
                val slot = RoutineExerciseEntity(newId(), dayId, exerciseId, position, sets, reps, repsText, null)
                dao.upsert(slot)
                slot.id
            }

        suspend fun updateRoutineExercise(
            id: String,
            sets: Int,
            reps: Int?,
            repsText: String?,
            note: String?,
        ) = db.withTransaction {
            dao.upsert(dao.slot(id).copy(sets = sets, reps = reps, repsText = repsText, note = note?.take(MAX_TEXT)))
        }

        suspend fun moveExercise(
            id: String,
            toPosition: Int,
        ) = db.withTransaction {
            val slot = dao.slot(id)
            val slots =
                dao
                    .exercisesForDay(slot.dayId)
                    .first()
                    .map { it.routineExercise }
                    .toMutableList()
            slots.remove(slot)
            slots.add(toPosition.coerceIn(0, slots.size), slot)
            slots.forEachIndexed { index, item -> dao.upsert(item.copy(position = index)) }
        }

        suspend fun removeExercise(id: String) = dao.deleteRoutineExercise(id)

        suspend fun startNewCycle(
            routineId: String,
            start: LocalDate,
        ) = db.withTransaction {
            val cycles = db.cycleDao()
            cycles.openCycle(routineId)?.let { cycles.upsert(it.copy(endedAt = clock.millis())) }
            val index =
                (
                    cycles
                        .cyclesFor(routineId)
                        .first()
                        .lastOrNull()
                        ?.index ?: 0
                ) + 1
            cycles.upsert(CycleEntity(newId(), routineId, index, start, dao.routine(routineId).cycleWeeks, null))
        }
    }
