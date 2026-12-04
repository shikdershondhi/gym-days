package com.gymdays.app.ui.routines

import androidx.lifecycle.SavedStateHandle
import com.gymdays.app.data.io.MIN_DATE
import com.gymdays.app.data.repo.RepoFixture
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutineEditorViewModelTest : RepoFixture() {
    private fun model() = RoutineEditorViewModel(SavedStateHandle(mapOf("id" to routine)), routines, clock)

    @Test fun startCycleEnforcesLowerBound() =
        runBlocking {
            model().startCycle(MIN_DATE.minusDays(1))
            assertTrue(db.cycleDao().allCycleRows().isEmpty())
            model().startCycle(MIN_DATE)
            assertEquals(
                MIN_DATE,
                db
                    .cycleDao()
                    .allCycleRows()
                    .single()
                    .startDate,
            )
        }

    @Test fun setsOutOfRangeRejected() =
        runBlocking {
            assertFalse(model().updateExercise(slot, 21, "12", ""))
            assertEquals(3, db.routineDao().slot(slot).sets)
        }

    @Test fun moveExerciseReorders() =
        runBlocking {
            val second = routines.addExercise(day, exercise, 2, 8, null)
            model().moveExercise(second, 0)
            assertEquals(
                second,
                db
                    .routineDao()
                    .exercisesForDay(day)
                    .first()
                    .first()
                    .routineExercise.id,
            )
        }

    @Test fun dayDeleteRequiresConfirmAndShowsSessionCount() =
        runBlocking {
            start()
            val vm = model()
            vm.requestDayDelete(day)
            assertEquals(1, vm.pendingDayDelete.value?.sessions)
            vm.cancelDayDelete()
            vm.confirmDayDelete()
            assertEquals(1, routines.sessionCountForDay(day))
            vm.requestDayDelete(day)
            vm.confirmDayDelete()
            assertEquals(0, routines.sessionCountForDay(day))
            assertTrue(
                db
                    .routineDao()
                    .daysFor(routine)
                    .first()
                    .isEmpty(),
            )
        }
}
