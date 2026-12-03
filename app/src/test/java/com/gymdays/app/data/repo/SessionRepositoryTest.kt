package com.gymdays.app.data.repo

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
