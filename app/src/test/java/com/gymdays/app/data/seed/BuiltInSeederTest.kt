package com.gymdays.app.data.seed

import androidx.room.Room
import com.gymdays.app.data.db.GymDaysDatabase
import com.gymdays.app.domain.YouTubeLinks
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class BuiltInSeederTest {
    private val context = RuntimeEnvironment.getApplication()
    private val db = Room.inMemoryDatabaseBuilder(context, GymDaysDatabase::class.java).allowMainThreadQueries().build()
    private val dao = db.routineDao()
    private val flag =
        object : SeedFlagStore {
            var seeded = false

            override suspend fun isSeeded() = seeded

            override suspend fun markSeeded() {
                seeded = true
            }
        }
    private val seeder = BuiltInSeeder(db, AssetReader { context.assets.open(it) }, flag)

    @After fun close() = db.close()

    private suspend fun days() = dao.daysFor(dao.observeActive().first()!!.id).first()

    private suspend fun exercises() = days().flatMap { dao.exercisesForDay(it.id).first() }

    @Test fun seedsOnceWithTwoDaysAnd19Exercises() =
        runBlocking {
            assertTrue(seeder.seedIfFirstRun())
            assertFalse(seeder.seedIfFirstRun())
            assertEquals(1, dao.observeRoutines().first().size)
            assertEquals(2, days().size)
            assertEquals(19, exercises().size)
        }

    @Test fun seedOrderAndSetsMatchPdf() =
        runBlocking {
            seeder.seedIfFirstRun()
            val all = exercises()
            assertEquals("Incline Machine Chest Press", all.first().exercise.name)
            assertEquals(3 to 12, all.first().routineExercise.let { it.sets to it.reps })
            assertEquals("Walking Lunges", all[17].exercise.name)
            assertEquals(3 to 20, all[17].routineExercise.let { it.sets to it.reps })
        }

    @Test fun seedVideosAreValidYouTube() =
        runBlocking {
            seeder.seedIfFirstRun()
            val exercises = exercises().map { it.exercise }
            exercises.forEach { assertNotNull(YouTubeLinks.parse(it.videoUrl!!)) }
            assertEquals(569, exercises.single { it.name == "Back Squat" }.videoStartSeconds)
        }

    @Test fun seedImagesExistInAssets() =
        runBlocking {
            seeder.seedIfFirstRun()
            exercises().forEach { row ->
                assertEquals(2, row.exercise.imageRefs.size)
                row.exercise.imageRefs.forEach { ref ->
                    context.assets.open(ref.removePrefix("asset://")).use { assertTrue(it.read() >= 0) }
                }
            }
        }

    @Test fun addFreshCopyReusesCatalogExercises() =
        runBlocking {
            seeder.seedIfFirstRun()
            val originalIds = exercises().map { it.routineExercise.exerciseId }
            val copy = seeder.addFreshCopy()
            val routines = dao.observeRoutines().first()
            assertEquals(2, routines.size)
            assertFalse(routines.single { it.id == copy }.isActive)
            val count =
                db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM exercise").use {
                    it.moveToFirst()
                    it.getInt(0)
                }
            assertEquals(19, count)
            val copyIds =
                dao.daysFor(copy).first().flatMap { day ->
                    dao.exercisesForDay(day.id).first().map { it.routineExercise.exerciseId }
                }
            assertEquals(originalIds, copyIds)
        }

    @Test fun addFreshCopyCreatesSecondRoutineNotActive() =
        runBlocking {
            seeder.seedIfFirstRun()
            val id = seeder.addFreshCopy()
            val routines = dao.observeRoutines().first()
            assertEquals(2, routines.size)
            assertFalse(routines.single { it.id == id }.isActive)
        }
}
