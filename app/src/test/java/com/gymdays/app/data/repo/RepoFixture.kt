package com.gymdays.app.data.repo

import androidx.room.Room
import com.gymdays.app.data.db.GymDaysDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
abstract class RepoFixture {
    val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), GymDaysDatabase::class.java).allowMainThreadQueries().build()
    val clock = Clock.systemUTC()
    val routines = RoutineRepository(db, clock)
    val sessions = SessionRepository(db, clock)
    val history = HistoryRepository(db, clock, sessions)
    val exercises = ExerciseRepository(db, clock)
    val date = LocalDate.parse("2026-01-12")
    lateinit var routine: String
    lateinit var day: String
    lateinit var exercise: String
    lateinit var slot: String

    @Before fun setup() =
        runBlocking {
            routine = routines.create("Example")
            routines.setActive(routine)
            day = routines.addDay(routine, "Day A", null)
            exercise = exercises.createCustom("Curl", emptyList(), emptyList(), null)
            slot = routines.addExercise(day, exercise, 3, 12, null)
        }

    suspend fun start(offset: Long = 0) = sessions.startOrResume(routine, day, date.plusDays(offset))

    @After fun close() = db.close()
}
