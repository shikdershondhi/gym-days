package com.gymdays.app.ui.history

import com.gymdays.app.data.profile.ProfileRepository
import com.gymdays.app.data.profile.profileStore
import com.gymdays.app.data.repo.RepoFixture
import com.gymdays.app.domain.WeightUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment

class HistoryViewModelTest : RepoFixture() {
    private val profile by lazy { ProfileRepository(RuntimeEnvironment.getApplication().profileStore, db) }

    private fun model() = HistoryViewModel(routines, history, profile)

    private suspend fun setWeight(
        session: String,
        exerciseId: String,
        text: String,
    ) {
        val entry =
            sessions
                .observeSession(session)
                .first()
                .entries
                .first { it.exerciseId == exerciseId }
        sessions.setWeight(entry.entryId, text, WeightUnit.KG)
    }

    @Test fun switchingDayReloadsGrid() =
        runBlocking {
            val other = routines.addDay(routine, "Day B", null)
            val press = exercises.createCustom("Press", emptyList(), emptyList(), null)
            routines.addExercise(other, press, 4, 8, null)
            val session = start()
            setWeight(session, exercise, "20")
            val vm = model()
            val first = vm.ui.first()
            assertEquals(listOf("Day A", "Day B"), first.dayTabs.map { it.name })
            assertEquals(day, first.selectedDayId)
            assertEquals(listOf("Curl"), first.rows.map { it.name })
            assertEquals("3×12", first.rows.single().prescription)
            assertEquals(
                "20 kg",
                first.rows
                    .single()
                    .cells[0]!!
                    .text,
            )
            vm.selectDay(other)
            val second = vm.ui.first()
            assertEquals(other, second.selectedDayId)
            assertEquals(listOf("Press"), second.rows.map { it.name })
            assertEquals("4×8", second.rows.single().prescription)
            assertTrue(second.isEmpty)
        }

    @Test fun cellsShowWeightTickOrBlank() =
        runBlocking {
            val press = exercises.createCustom("Press", emptyList(), emptyList(), null)
            val dips = exercises.createCustom("Dips", emptyList(), emptyList(), null)
            routines.addExercise(day, press, 3, 10, null)
            routines.addExercise(day, dips, 3, 10, null)
            val session = start()
            setWeight(session, exercise, "42.5")
            val entries = sessions.observeSession(session).first().entries
            sessions.setDone(entries.first { it.exerciseId == press }.entryId, true)
            val rows =
                model()
                    .ui
                    .first()
                    .rows
                    .associate { it.name to it.cells[0]!!.text }
            assertEquals(mapOf("Curl" to "42.5 kg", "Press" to "✓", "Dips" to ""), rows)
        }

    @Test fun untouchedEntriesShowBlankCells() =
        runBlocking {
            start() // opened, no interaction
            assertEquals(
                "",
                model()
                    .ui
                    .first()
                    .rows
                    .single()
                    .cells[0]!!
                    .text,
            )
        }

    @Test fun prefilledButSkippedEntryShowsBlankNotLastWeeksWeight() =
        runBlocking {
            setWeight(start(0), exercise, "30")
            start(7) // prefilled with 30 kg, never touched
            val cells =
                model()
                    .ui
                    .first()
                    .rows
                    .single()
                    .cells
            assertEquals("30 kg", cells[0]!!.text)
            assertEquals("", cells[1]!!.text)
        }

    @Test fun weekNoteSaves() =
        runBlocking {
            start()
            val vm = model()
            vm.setWeekNote(1, "Deload week")
            assertEquals("Deload week", vm.ui.first().weekNotes[1])
        }

    @Test fun overtimeColumnAppears() =
        runBlocking {
            start()
            start(8 * 7)
            val ui = model().ui.first()
            assertEquals(9, ui.grid!!.columns)
            assertEquals(listOf("MONTH 1" to 4, "MONTH 2" to 4, "MONTH 3" to 1), ui.months.map { it.label to it.weeks })
            assertEquals(9, ui.dates.size)
            assertNotNull(ui.rows.single().cells[8])
            assertNull(ui.rows.single().cells[4])
        }

    @Test fun emptyHistoryShowsHint() =
        runBlocking {
            val ui = model().ui.first()
            assertTrue(ui.isEmpty)
            assertEquals(listOf("Curl"), ui.rows.map { it.name })
        }

    @Test fun routineWithZeroCyclesDoesNotCrash() =
        runBlocking {
            assertTrue(history.cycles(routine).first().isEmpty())
            val ui = model().ui.first()
            assertNull(ui.grid)
            assertNull(ui.selectedCycleId)
            assertTrue(ui.cycles.isEmpty())
            assertTrue(ui.isEmpty)
        }

    @Test fun noActiveRoutineIsEmpty() =
        runBlocking {
            db.routineDao().deleteRoutine(routine)
            val ui = model().ui.first()
            assertTrue(ui.dayTabs.isEmpty())
            assertTrue(ui.isEmpty)
        }

    @Test fun cycleOptionsAreLabelled() =
        runBlocking {
            start()
            val ui = model().ui.first()
            assertEquals("Cycle 1 · from 12 Jan", ui.cycles.single().label)
            assertEquals(ui.cycles.single().id, ui.selectedCycleId)
        }

    @Test fun sessionsListIsNewestFirst() =
        runBlocking {
            start()
            start(7)
            val list = model().ui.first().sessions
            assertEquals(listOf(date.plusDays(7), date), list.map { it.date })
            assertEquals("Day A", list.first().dayName)
        }

    @Test fun cellOpensSessionByDayAndDate() =
        runBlocking {
            start()
            start(2)
            val cell =
                model()
                    .ui
                    .first()
                    .rows
                    .single()
                    .cells[0]!!
            assertEquals(date.plusDays(2), cell.date)
            assertEquals(1, cell.others)
        }
}
