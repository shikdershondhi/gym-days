package com.gymdays.app.ui.library

import androidx.lifecycle.SavedStateHandle
import com.gymdays.app.data.repo.RepoFixture
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment

class CustomExerciseViewModelTest : RepoFixture() {
    private suspend fun saved(cues: String) =
        CustomExerciseViewModel(
            SavedStateHandle(mapOf("dayId" to day)),
            RuntimeEnvironment.getApplication(),
            exercises,
            routines,
        ).let { vm ->
            assertTrue(vm.save("  Example  ", cues, emptyList(), ""))
            db
                .routineDao()
                .exercisesForDay(day)
                .first()
                .last()
                .exercise
        }

    @Test fun emptyCuesAndTrimmedName() =
        runBlocking {
            val exercise = saved("")
            assertEquals(emptyList<String>(), exercise.cues)
            assertEquals("Example", exercise.name)
        }

    @Test fun blankLinesBetweenCuesDropped() =
        runBlocking {
            assertEquals(listOf("Brace", "Lift"), saved(" Brace \n \n Lift  ").cues)
        }
}
