package com.gymdays.app.ui.library

import androidx.lifecycle.SavedStateHandle
import com.gymdays.app.data.db.entities.LibraryExerciseEntity
import com.gymdays.app.data.library.LibraryRepository
import com.gymdays.app.data.repo.RepoFixture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryPickViewModelTest : RepoFixture() {
    private fun args() = SavedStateHandle(mapOf("dayId" to day))

    private fun model() =
        LibraryPickViewModel(
            args(),
            LibraryRepository(db.libraryDao(), {
                error("unused")
            }, { error("unused") }),
            db.libraryDao(),
            exercises,
            routines,
        )

    @Before fun seedLibrary() =
        runBlocking {
            db.libraryDao().insertAll(
                listOf(LibraryExerciseEntity("sample", "Sample", null, null, null, emptyList(), emptyList(), emptyList(), emptyList())),
            )
        }

    @Test fun queryDebouncedAndSearched() =
        runTest {
            val vm = model()
            vm.query.value = "unmatched"
            val result = async { vm.results.first() }
            runCurrent()
            advanceTimeBy(200)
            vm.query.value = "sam"
            runCurrent()
            advanceTimeBy(249)
            runCurrent()
            assertFalse(result.isCompleted)
            advanceTimeBy(1)
            assertEquals("sample", result.await().single().id)
        }

    @Test fun addCreatesRoutineExercise() =
        runBlocking {
            model().add("sample", 3, "12")
            assertEquals(
                2,
                db
                    .routineDao()
                    .exercisesForDay(day)
                    .first()
                    .size,
            )
        }

    @Test fun addingSameLibraryExerciseTwiceReusesCatalogRow() =
        runBlocking {
            val vm = model()
            repeat(2) { vm.add("sample", 3, "12") }
            val slots =
                db
                    .routineDao()
                    .exercisesForDay(day)
                    .first()
                    .drop(1)
            assertEquals(2, slots.size)
            assertEquals(1, slots.map { it.exercise.id }.distinct().size)
        }

    @Test fun customValidationErrorSurfaced() =
        runBlocking {
            val vm = CustomExerciseViewModel(args(), org.robolectric.RuntimeEnvironment.getApplication(), exercises, routines)
            assertFalse(vm.save("Sample", "", listOf("../invalid"), ""))
            assertTrue(
                vm.error.value
                    .orEmpty()
                    .contains("photo", true),
            )
        }
}
