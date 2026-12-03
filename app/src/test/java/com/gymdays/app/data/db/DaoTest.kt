package com.gymdays.app.data.db

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import com.gymdays.app.data.db.entities.CycleEntity
import com.gymdays.app.data.db.entities.ExerciseEntity
import com.gymdays.app.data.db.entities.ExerciseSource
import com.gymdays.app.data.db.entities.LibraryExerciseEntity
import com.gymdays.app.data.db.entities.RoutineDayEntity
import com.gymdays.app.data.db.entities.RoutineEntity
import com.gymdays.app.data.db.entities.RoutineExerciseEntity
import com.gymdays.app.data.db.entities.SessionEntity
import com.gymdays.app.data.db.entities.SessionEntryEntity
import com.gymdays.app.data.db.entities.WeightKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class DaoTest {
    private lateinit var db: GymDaysDatabase
    private val today = LocalDate.of(2026, 1, 5)
    private val routine = RoutineEntity("r", "Routine", null, null, 8, true, null, 0, 0)
    private val session = SessionEntity("s", "r", "d", "c", today, 0, null, null)
    private val entry = SessionEntryEntity("e", "s", "re", "x", "Press", true, 40.0, "40", WeightKind.LOAD, null)

    @Before
    fun open() =
        runBlocking {
            db =
                Room
                    .inMemoryDatabaseBuilder(
                        RuntimeEnvironment.getApplication(),
                        GymDaysDatabase::class.java,
                    ).allowMainThreadQueries()
                    .build()
            db.routineDao().upsert(routine)
            db.routineDao().upsert(RoutineDayEntity("d", "r", 1, "Day", null))
            db.exerciseDao().upsert(
                ExerciseEntity(
                    "x",
                    ExerciseSource.CUSTOM,
                    null,
                    "Press",
                    null,
                    emptyList(),
                    emptyList(),
                    null,
                    emptyList(),
                    emptyList(),
                    emptyList(),
                    null,
                    null,
                    0,
                    0,
                ),
            )
            db.routineDao().upsert(RoutineExerciseEntity("re", "d", "x", 1, 3, 10, null, null))
            db.cycleDao().upsert(CycleEntity("c", "r", 1, today, 8, null))
            db.sessionDao().upsertSession(session)
            db.sessionDao().upsertEntry(entry)
        }

    @After fun close() = db.close()

    @Test fun deletingRoutineCascadesToSessions() =
        runBlocking {
            db.routineDao().deleteRoutine("r")
            assertNull(db.sessionDao().find("d", today))
            assertTrue(
                db
                    .sessionDao()
                    .entries("s")
                    .first()
                    .isEmpty(),
            )
        }

    @Test fun deletingRoutineExerciseKeepsEntryWithNullLink() =
        runBlocking {
            db.routineDao().deleteRoutineExercise("re")
            assertEquals(
                entry.copy(routineExerciseId = null),
                db
                    .sessionDao()
                    .entries("s")
                    .first()
                    .single(),
            )
        }

    @Test fun setActiveLeavesExactlyOneActive() =
        runBlocking {
            db.routineDao().upsert(routine.copy(id = "r2", isActive = false))
            db.routineDao().setActive("r2")
            assertEquals(
                "r2",
                db
                    .routineDao()
                    .observeRoutines()
                    .first()
                    .single { it.isActive }
                    .id,
            )
        }

    @Test fun sessionUniquePerDayAndDate() {
        assertThrows(SQLiteConstraintException::class.java) { runBlocking { db.sessionDao().upsertSession(session.copy(id = "s2")) } }
    }

    @Test fun latestWeightedEntrySkipsNoneKind() =
        runBlocking {
            db.sessionDao().upsertSession(session.copy(id = "s2", date = today.plusDays(1)))
            db.sessionDao().upsertEntry(
                entry.copy(id = "e2", sessionId = "s2", weightKg = null, weightEntered = "", weightKind = WeightKind.NONE),
            )
            assertEquals(entry, db.sessionDao().latestWeightedEntry("x"))
        }

    @Test fun ftsSearchFindsPartialName() =
        runBlocking {
            val item =
                LibraryExerciseEntity(
                    "Wide-Grip_Lat_Pulldown",
                    "Wide-Grip Lat Pulldown",
                    null,
                    null,
                    null,
                    listOf("lats"),
                    emptyList(),
                    emptyList(),
                    emptyList(),
                )
            db.libraryDao().replaceAll(listOf(item))
            assertEquals(listOf(item), db.libraryDao().search("lat* pull*"))
        }
}
