package com.gymdays.app.ui.history

import androidx.lifecycle.SavedStateHandle
import com.gymdays.app.data.db.entities.WeightKind
import com.gymdays.app.data.profile.ProfileRepository
import com.gymdays.app.data.profile.profileStore
import com.gymdays.app.data.repo.RepoFixture
import com.gymdays.app.domain.WeightUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment

class ExerciseHistoryViewModelTest : RepoFixture() {
    private val profile by lazy { ProfileRepository(RuntimeEnvironment.getApplication().profileStore, db) }

    private fun model(id: String = exercise) =
        ExerciseHistoryViewModel(SavedStateHandle(mapOf("exerciseId" to id)), exercises, history, profile)

    private suspend fun entryOf(
        session: String,
        exerciseId: String = exercise,
    ) = sessions
        .observeSession(session)
        .first()
        .entries
        .first { it.exerciseId == exerciseId }

    private suspend fun setWeight(
        session: String,
        text: String,
        exerciseId: String = exercise,
    ) {
        sessions.setWeight(entryOf(session, exerciseId).entryId, text, WeightUnit.KG)
    }

    @Test fun pointsSkipBodyweightAndNone() =
        runBlocking {
            sessions.setDone(entryOf(start(-7)).entryId, true) // done, no weight -> NONE
            setWeight(start(0), "30") // LOAD
            start(7) // untouched, prefilled 30 -> dropped
            sessions.setDone(entryOf(start(14)).entryId, true) // ticked with prefilled 30 -> kept
            setWeight(start(21), "bw") // BW -> dropped
            val ui = model().ui.first()!!
            assertEquals(listOf(date to 30.0, date.plusDays(14) to 30.0), ui.points.map { it.date to it.kg })
            assertTrue(ui.points.all { it.kind == WeightKind.LOAD })
            assertFalse(ui.lowerIsBetter)
        }

    @Test fun untouchedPrefilledRowsAreHidden() =
        runBlocking {
            setWeight(start(0), "30")
            start(7)
            val ui = model().ui.first()!!
            assertEquals(listOf(date), ui.rows.map { it.date })
        }

    @Test fun clearedWeightIsNotTouched() =
        runBlocking {
            setWeight(start(0), "30")
            setWeight(start(7), "") // typed then cleared: weightEntered == "", kg null, not done
            val ui = model().ui.first()!!
            assertEquals(listOf(date), ui.rows.map { it.date })
            assertEquals(listOf(date), ui.points.map { it.date })
        }

    @Test fun assistMarksLowerIsBetter() =
        runBlocking {
            setWeight(start(0), "assist 40")
            setWeight(start(7), "assist 30")
            setWeight(start(14), "10")
            val ui = model().ui.first()!!
            assertEquals(3, ui.points.size)
            assertTrue(ui.lowerIsBetter)
        }

    @Test fun singlePointShowsHint() =
        runBlocking {
            setWeight(start(0), "30")
            val ui = model().ui.first()!!
            assertEquals(1, ui.points.size)
            assertFalse(ui.hasTrend)
            setWeight(start(7), "35")
            assertTrue(model().ui.first()!!.hasTrend)
        }

    @Test fun nameAndUnitComeFromRepositories() =
        runBlocking {
            val ui = model().ui.first()!!
            assertEquals("Curl", ui.name)
            assertEquals(WeightUnit.KG, ui.unit)
        }

    @Test fun rowsFromInactiveRoutineAreNotOpenable() =
        runBlocking {
            setWeight(start(0), "20")
            val other = routines.create("Other")
            val otherDay = routines.addDay(other, "Other day", null)
            routines.addExercise(otherDay, exercise, 3, 12, null)
            routines.setActive(other)
            val activeSession = sessions.startOrResume(other, otherDay, date.plusDays(7))
            setWeight(activeSession, "25")
            val rows = model().ui.first()!!.rows
            assertEquals(listOf(date.plusDays(7), date), rows.map { it.date })
            assertEquals(listOf(true, false), rows.map { it.routineActive })
            assertEquals(otherDay, rows.first().dayId)
        }

    @Test fun missingExerciseEmitsNull() =
        runBlocking {
            assertEquals(null, model("missing").ui.first())
        }
}
