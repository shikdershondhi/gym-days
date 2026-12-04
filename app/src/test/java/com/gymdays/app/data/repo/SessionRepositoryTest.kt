package com.gymdays.app.data.repo

import com.gymdays.app.data.db.entities.WeightKind
import com.gymdays.app.domain.ParseResult
import com.gymdays.app.domain.Weight
import com.gymdays.app.domain.WeightUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionRepositoryTest : RepoFixture() {
    @Test fun startOrResumeReturnsSameSessionSameDay() = runBlocking { assertEquals(start(), start()) }

    @Test fun startCreatesCycleAtFirstSessionDate() =
        runBlocking {
            start()
            assertEquals(date, db.cycleDao().openCycle(routine)?.startDate)
        }

    @Test fun backdatedSessionMovesCycleStart() =
        runBlocking {
            start()
            start(-4)
            assertEquals(date.minusDays(4), db.cycleDao().openCycle(routine)?.startDate)
        }

    @Test fun resumeAfterToggleAndWeightKeepsEverything() =
        runBlocking {
            val other = exercises.createCustom("Row", emptyList(), emptyList(), null)
            routines.addExercise(day, other, 3, 10, null)
            val id = start()
            val (first, second) = sessions.observeSession(id).first().entries
            sessions.setDone(first.entryId, true)
            sessions.setWeight(second.entryId, "40", WeightUnit.KG)
            val reopened = SessionRepository(db, clock)
            val resumed = reopened.startOrResume(routine, day, date)
            assertEquals(id, resumed)
            val ui = reopened.observeSession(resumed).first()
            assertEquals(1, ui.doneCount)
            assertEquals(2, ui.entries.size)
            assertEquals(first.copy(done = true), ui.entries[0])
            assertEquals(second.copy(weightKg = 40.0, weightKind = WeightKind.LOAD, weightEntered = "40"), ui.entries[1])
        }

    private suspend fun logWeight(): String {
        val id = start()
        sessions.setWeight(
            sessions
                .observeSession(id)
                .first()
                .entries
                .single()
                .entryId,
            "40",
            WeightUnit.KG,
        )
        return id
    }

    @Test fun prefillUsesLatestWeightedAcrossRoutines() =
        runBlocking {
            logWeight()
            val other = routines.create("Second")
            routines.setActive(other)
            val d = routines.addDay(other, "Second day", null)
            routines.addExercise(d, exercise, 2, 8, null)
            val id = sessions.startOrResume(other, d, date.plusDays(1))
            assertEquals(
                40.0,
                sessions
                    .observeSession(id)
                    .first()
                    .entries
                    .single()
                    .weightKg,
            )
        }

    @Test fun prefillUsesCurrentUnit() =
        runBlocking {
            logWeight()
            val (kg, kind) = sessions.prefill(exercise)
            assertEquals("88 lb", Weight.format(kg, kind, WeightUnit.LB))
        }

    @Test fun setWeightRejectsInvalidAndKeepsOld() =
        runBlocking {
            val id = logWeight()
            val entry =
                sessions
                    .observeSession(id)
                    .first()
                    .entries
                    .single()
            assertTrue(sessions.setWeight(entry.entryId, "invalid", WeightUnit.KG) is ParseResult.Error)
            assertEquals(
                entry,
                sessions
                    .observeSession(id)
                    .first()
                    .entries
                    .single(),
            )
        }

    @Test fun toggleAndWeightPersistAcrossRepositoryInstances() =
        runBlocking {
            val id = logWeight()
            sessions.setDone(
                sessions
                    .observeSession(id)
                    .first()
                    .entries
                    .single()
                    .entryId,
                true,
            )
            val ui = SessionRepository(db, clock).observeSession(id).first()
            assertEquals(1, ui.doneCount)
            assertEquals("40", ui.entries.single().weightEntered)
        }
}
