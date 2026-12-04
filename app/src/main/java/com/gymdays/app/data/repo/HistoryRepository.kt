package com.gymdays.app.data.repo

import com.gymdays.app.data.db.GymDaysDatabase
import com.gymdays.app.data.db.entities.WeekNoteEntity
import com.gymdays.app.data.io.MAX_TEXT
import com.gymdays.app.domain.CycleMath
import com.gymdays.app.domain.GridBuilder
import com.gymdays.app.domain.GridCellValue
import com.gymdays.app.domain.GridSession
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

class HistoryRepository
    @Inject
    constructor(
        private val db: GymDaysDatabase,
        private val clock: Clock,
    ) {
        private val dao = db.sessionDao()

        fun sessions(routineId: String) = dao.sessions(routineId)

        fun cycles(routineId: String) = db.cycleDao().cyclesFor(routineId)

        fun grid(
            routineId: String,
            dayId: String,
            cycleId: String,
        ) = combine(cycles(routineId), dao.sessionsInCycle(cycleId), db.routineDao().exercisesForDay(dayId)) { cycles, logged, exercises ->
            val cycle = cycles.first { it.id == cycleId }
            val sessions =
                logged.filter { it.session.dayId == dayId }.map { row ->
                    GridSession(
                        row.session.id,
                        row.session.date,
                        row.session.startedAt,
                        row.entries.associate {
                            it.exerciseId to
                                GridCellValue(it.weightKg, it.weightKind, it.done, it.weightEntered)
                        },
                    )
                }
            val ids = (exercises.map { it.exercise.id } + sessions.flatMap { it.entries.keys }).distinct()
            GridBuilder.build(ids, cycle.weeks, cycle.startDate, sessions)
        }

        fun weekNotes(cycleId: String) =
            db.weekNoteDao().notesFor(cycleId).map { notes ->
                notes.filter { it.dayId.isEmpty() }.associate {
                    it.week to
                        it.text
                }
            }

        suspend fun setWeekNote(
            cycleId: String,
            week: Int,
            text: String,
        ) = db.weekNoteDao().upsert(WeekNoteEntity(cycleId, "", week, text.take(MAX_TEXT)))

        fun exerciseHistory(exerciseId: String) = dao.entriesForExercise(exerciseId)

        fun lastDonePerDay(routineId: String) =
            db.invalidationTracker.createFlow("session").map {
                dao.lastSessionDatePerDay(routineId).associate {
                    it.dayId to
                        it.date
                }
            }

        fun thisWeek(
            routineId: String,
            today: LocalDate = LocalDate.now(clock),
        ) = combine(cycles(routineId), sessions(routineId), db.routineDao().daysFor(routineId)) { cycles, sessions, days ->
            val open = cycles.find { it.endedAt == null } ?: return@combine emptyList()
            val week = CycleMath.weekIndex(open.startDate, today)
            val names = days.associate { it.id to it.name }
            sessions
                .filter {
                    it.cycleId == open.id &&
                        CycleMath.weekIndex(
                            open.startDate,
                            it.date,
                        ) == week
                }.sortedBy { it.date }
                .mapNotNull { row ->
                    names[row.dayId]?.let {
                        row.date to
                            it
                    }
                }
        }
    }
