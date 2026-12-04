package com.gymdays.app.data.repo

import com.gymdays.app.data.db.entities.LibraryExerciseEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutineRepositoryTest : RepoFixture() {
    @Test fun duplicateCopiesStructureNotHistory() =
        runBlocking {
            start()
            val copy = routines.duplicate(routine)
            val result = routines.observe(copy).first()!!
            assertFalse(result.routine.isActive)
            val copiedDay = result.days.single()
            assertNotEquals(day, copiedDay.day.id)
            assertEquals(
                exercise,
                copiedDay.exercises
                    .single()
                    .exercise.id,
            )
            assertTrue(history.sessions(copy).first().isEmpty())
        }

    @Test fun uniqueNameAddsSuffix() = runBlocking { assertEquals("Example (2)", routines.uniqueName("Example")) }

    @Test fun fromLibraryReusesExistingRow() =
        runBlocking {
            db.libraryDao().insertAll(
                listOf(
                    LibraryExerciseEntity("sample", "Lift", null, null, null, emptyList(), emptyList(), emptyList(), listOf("Lift/0.jpg")),
                ),
            )
            assertEquals(exercises.fromLibrary("sample"), exercises.fromLibrary("sample"))
        }

    @Test fun startNewCycleEndsOld() =
        runBlocking {
            start()
            routines.startNewCycle(routine, date.plusWeeks(8))
            val cycles = history.cycles(routine).first()
            assertNotNull(cycles.first().endedAt)
            assertEquals(2, cycles.last().index)
        }

    @Test fun editingRoutineDoesNotChangePastEntries() =
        runBlocking {
            val id = start()
            exercises.update(exercises.get(exercise).first()!!.copy(name = "Renamed"))
            assertEquals(
                "Curl",
                sessions
                    .observeSession(id)
                    .first()
                    .entries
                    .single()
                    .name,
            )
        }

    @Test fun removeExerciseKeepsPastEntries() =
        runBlocking {
            val id = start()
            routines.removeExercise(slot)
            assertEquals(
                "Curl",
                sessions
                    .observeSession(id)
                    .first()
                    .entries
                    .single()
                    .name,
            )
            assertNull(
                history
                    .exerciseHistory(exercise)
                    .first()
                    .single()
                    .entry.routineExerciseId,
            )
        }

    @Test fun sessionCountForDayCountsLoggedSessions() =
        runBlocking {
            start()
            start()
            start(1)
            val other = routines.addDay(routine, "Other", null)
            sessions.startOrResume(routine, other, date)
            assertEquals(2, routines.sessionCountForDay(day))
        }

    @Test fun activeRoutineCannotBeDeleted() =
        runBlocking {
            val session = start()
            assertFalse(routines.delete(routine))
            assertEquals(
                routine,
                routines
                    .observeActive()
                    .first()
                    ?.routine
                    ?.id,
            )
            assertEquals(
                session,
                history
                    .sessions(routine)
                    .first()
                    .single()
                    .id,
            )
        }

    @Test fun inactiveRoutineCanBeDeleted() =
        runBlocking {
            val second = routines.create("Second")
            assertTrue(routines.delete(second))
            assertNull(routines.observe(second).first())
            assertEquals(
                routine,
                routines
                    .observeActive()
                    .first()
                    ?.routine
                    ?.id,
            )
        }

    @Test fun deleteDayRemovesItsSessions() =
        runBlocking {
            start()
            routines.deleteDay(day)
            assertTrue(history.sessions(routine).first().isEmpty())
            assertTrue(history.exerciseHistory(exercise).first().isEmpty())
        }
}
