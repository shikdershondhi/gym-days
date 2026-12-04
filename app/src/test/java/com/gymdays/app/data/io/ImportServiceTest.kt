package com.gymdays.app.data.io

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.gymdays.app.data.db.entities.ExerciseSource
import com.gymdays.app.data.db.entities.WeekNoteEntity
import com.gymdays.app.data.profile.ProfileRepository
import com.gymdays.app.data.repo.RepoFixture
import com.gymdays.app.data.repo.RoutineWithDays
import com.gymdays.app.data.seed.AssetReader
import com.gymdays.app.data.seed.BuiltInSeeder
import com.gymdays.app.data.seed.SeedFlagStore
import com.gymdays.app.domain.ImageUrlPolicy
import com.gymdays.app.domain.ThemeMode
import com.gymdays.app.domain.WeightUnit
import com.gymdays.app.domain.YouTubeLinks
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile

@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class ImportServiceTest : RepoFixture() {
    @get:Rule val temp = TemporaryFolder()
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val profileHolder by lazy { TestProfile(temp.root, db) }
    private val profile get() = profileHolder.repo

    @After fun stopProfile() = profileHolder.close()

    private val writer get() = GymDaysWriter(db, profile, context)
    private val service get() = service(profile)
    private val importRoot get() = File(context.cacheDir, "import")
    private val mediaRoot get() = File(context.filesDir, "media")

    private fun service(repo: ProfileRepository) = ImportService(db, routines, repo, GymDaysReader(), clock, context)

    private var counter = 0

    private suspend fun preview(
        bytes: ByteArray,
        svc: ImportService = service,
    ): ReadResult {
        val uri = Uri.parse("content://test.provider/doc${counter++}")
        shadowOf(context.contentResolver).registerInputStream(uri, ByteArrayInputStream(bytes))
        return svc.preview(uri)
    }

    private fun png(): ByteArray =
        ByteArrayOutputStream()
            .also { Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
            .toByteArray()

    private val profileVm get() =
        com.gymdays.app.ui.profile
            .ProfileViewModel(profile, context, clock)

    private suspend fun pickPhoto(): String {
        val uri = Uri.parse("content://test.provider/photo${counter++}")
        shadowOf(context.contentResolver).registerInputStream(uri, png().inputStream())
        profileVm.photo(uri)
        return requireNotNull(profile.profile.first().photoPath)
    }

    @Test fun replaceDeletesOldPhoto() =
        runBlocking {
            val old = pickPhoto()
            val new = pickPhoto()
            assertTrue(File(context.filesDir, new).isFile)
            assertFalse(File(context.filesDir, old).exists())
        }

    @Test fun clearDeletesOldPhoto() =
        runBlocking {
            val old = pickPhoto()
            profileVm.photo(null)
            assertEquals(null, profile.profile.first().photoPath)
            assertFalse(File(context.filesDir, old).exists())
        }

    @Test fun oddRefIsNeverDeleted() =
        runBlocking {
            val keep = File(context.filesDir, "keep").apply { writeText("synthetic") }
            profile.update { it.copy(photoPath = "media/../keep") }
            profileVm.photo(null)
            assertEquals("synthetic", keep.readText())
        }

    @Test fun pickedProfilePhotoRoundTrips() =
        runBlocking {
            val old = pickPhoto()
            val bytes = entriesOf(writer.exportBackup(temp.root))
            profileVm.photo(null)
            service.restoreBackup(preview(bytes) as ReadResult.Backup)
            val restored = requireNotNull(profile.profile.first().photoPath)
            assertNotEquals(old, restored)
            assertTrue(ImageUrlPolicy.isLocalPhoto(restored))
            assertNotNull(BitmapFactory.decodeFile(File(context.filesDir, restored).path))
        }

    @Test fun gymMembershipStaysLocalAcrossExportAndRestore() =
        runBlocking {
            profile.update { it.copy(displayName = "Sample", membershipNumber = "SAMPLE-009") }
            profile.setThemeMode(ThemeMode.DARK)
            profile.setPhoto(context.filesDir, { png().inputStream() }, membership = true)
            val card = File(context.filesDir, requireNotNull(profile.profile.first().membershipPhoto))
            val original = card.readBytes()
            val archive = writer.exportBackup(temp.root)
            ZipFile(archive).use { zip ->
                val json = zip.getInputStream(zip.getEntry("backup.json")).bufferedReader().use { it.readText() }
                assertFalse(json.contains("membership", ignoreCase = true))
                assertFalse(json.contains("SAMPLE-009"))
                assertFalse(zip.entries().asSequence().any { it.name.startsWith("media/") })
            }

            profile.update { it.copy(displayName = "Another sample", membershipNumber = "SAMPLE-010") }
            service.restoreBackup(preview(archive.readBytes()) as ReadResult.Backup)
            val restored = profile.profile.first()
            assertEquals("Sample", restored.displayName)
            assertEquals("SAMPLE-010", restored.membershipNumber)
            assertEquals("media/${card.name}", restored.membershipPhoto)
            assertTrue(original.contentEquals(card.readBytes()))
            assertEquals(ThemeMode.DARK, profile.themeMode.first())
        }

    private fun entriesOf(file: File): ByteArray =
        ZipFile(file).use { zip ->
            ZipFixture.zip(
                *zip
                    .entries()
                    .asSequence()
                    .map { it.name to zip.getInputStream(it).readBytes() }
                    .toList()
                    .toTypedArray(),
            )
        }

    private suspend fun counts() =
        listOf(
            db.exerciseDao().allExerciseRows().size,
            db
                .routineDao()
                .observeRoutines()
                .first()
                .size,
            db.routineDao().allRoutineDayRows().size,
            db.routineDao().allRoutineExerciseRows().size,
            db.cycleDao().allCycleRows().size,
            db.sessionDao().allSessionRows().size,
            db.sessionDao().allSessionEntryRows().size,
            db.weekNoteDao().allWeekNoteRows().size,
            db
                .bodyWeightDao()
                .observeAll()
                .first()
                .size,
        )

    private fun failOnInsert(table: String) {
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER fail_$table BEFORE INSERT ON $table BEGIN SELECT RAISE(ABORT, 'boom'); END")
    }

    private fun assertBoom(failure: Throwable) =
        assertTrue(
            "failed for the injected reason: $failure",
            generateSequence(failure) { it.cause }.any { it.message.orEmpty().contains("boom") },
        )

    private fun mediaFiles() = mediaRoot.listFiles().orEmpty().toList()

    private fun shape(r: RoutineWithDays) =
        r.days.map { d ->
            d.exercises.map {
                listOf(
                    it.exercise.name,
                    it.routineExercise.sets,
                    it.routineExercise.reps,
                    it.routineExercise.repsText,
                    it.routineExercise.note,
                    it.exercise.videoUrl,
                    it.exercise.videoStartSeconds,
                    it.exercise.cues,
                )
            }
        }

    @Test fun roundTripRoutineEqualsOriginal() =
        runBlocking {
            exercises.setVideo(exercise, YouTubeLinks.parse("https://youtu.be/abcdefghijk?t=30"))
            routines.updateRoutineExercise(slot, 4, null, "AMRAP", "slow down")
            val second = routines.addDay(routine, "Day B", "Pull")
            routines.addExercise(second, exercises.createCustom("Row", listOf("squeeze"), emptyList(), null), 3, 10, null)
            val original = routines.observe(routine).first()!!

            val read = preview(entriesOf(writer.exportRoutine(routine, temp.root))) as ReadResult.Routine
            val newId = service.importRoutine(read)
            val imported = routines.observe(newId).first()!!

            assertNotEquals(routine, newId)
            assertEquals(false, imported.routine.isActive)
            assertEquals(null, imported.routine.builtInKey)
            assertEquals(original.days.map { it.day.name to it.day.focus }, imported.days.map { it.day.name to it.day.focus })
            assertEquals(
                emptySet<String>(),
                original.days
                    .map { it.day.id }
                    .toSet()
                    .intersect(imported.days.map { it.day.id }.toSet()),
            )
            assertEquals(shape(original), shape(imported))
            assertEquals(original.routine.cycleWeeks, imported.routine.cycleWeeks)
            assertEquals(original.routine.description, imported.routine.description)
        }

    @Test fun importSameFileTwiceAddsSuffix() =
        runBlocking {
            routines.rename(routine, "Leg Day")
            val bytes = entriesOf(writer.exportRoutine(routine, temp.root))
            db.routineDao().deleteRoutine(routine)
            val first = service.importRoutine(preview(bytes) as ReadResult.Routine)
            val second = service.importRoutine(preview(bytes) as ReadResult.Routine)
            assertEquals(
                "Leg Day",
                routines
                    .observe(first)
                    .first()!!
                    .routine.name,
            )
            assertEquals(
                "Leg Day (2)",
                routines
                    .observe(second)
                    .first()!!
                    .routine.name,
            )
        }

    @Test fun suffixedNamesStayWithinTheNameLimit() =
        runBlocking {
            val name = "N".repeat(100)
            val bytes = ZipFixture.routineZip(ZipFixture.routine(name = name))
            val names =
                (1..3).map {
                    val id = service.importRoutine(preview(bytes) as ReadResult.Routine)
                    routines
                        .observe(id)
                        .first()!!
                        .routine.name
                }
            assertEquals(listOf(name, "N".repeat(96) + " (2)", "N".repeat(96) + " (3)"), names)
            assertTrue(names.all { it.length <= 100 })
        }

    @Test fun importNeverModifiesExistingRoutines() =
        runBlocking {
            val before = routines.observe(routine).first()
            val rows = db.exerciseDao().allExerciseRows()
            val bytes = entriesOf(writer.exportRoutine(routine, temp.root))
            service.importRoutine(preview(bytes) as ReadResult.Routine)
            assertEquals(before, routines.observe(routine).first())
            assertTrue(db.exerciseDao().allExerciseRows().containsAll(rows))
        }

    @Test fun catalogRowIsReusedAndVideoFilledOnlyWhenMissing() =
        runBlocking {
            db.exerciseDao().upsert(db.exerciseDao().byId(exercise)!!.copy(libraryId = "Curl_Lib", source = ExerciseSource.LIBRARY))
            val withVideo = ZipFixture.exercise(libraryId = "Curl_Lib", videoUrl = "https://youtu.be/abcdefghijk")
            val zip = ZipFixture.routineZip(ZipFixture.routine(exercises = listOf(withVideo)))
            val id = service.importRoutine(preview(zip) as ReadResult.Routine)
            assertEquals(1, db.exerciseDao().allExerciseRows().size)
            assertEquals(
                exercise,
                routines
                    .observe(id)
                    .first()!!
                    .days
                    .single()
                    .exercises
                    .single()
                    .exercise.id,
            )
            assertEquals("https://www.youtube.com/watch?v=abcdefghijk", db.exerciseDao().byId(exercise)!!.videoUrl)

            val other = ZipFixture.exercise(libraryId = "Curl_Lib", videoUrl = "https://youtu.be/zzzzzzzzzzz")
            service.importRoutine(preview(ZipFixture.routineZip(ZipFixture.routine(exercises = listOf(other)))) as ReadResult.Routine)
            assertEquals("https://www.youtube.com/watch?v=abcdefghijk", db.exerciseDao().byId(exercise)!!.videoUrl)
        }

    @Test fun newExercisesGetNewIdsAndSafeSource() =
        runBlocking {
            val x = ZipFixture.exercise(id = "e1").copy(source = "BUILTIN")
            val id = service.importRoutine(preview(ZipFixture.routineZip(ZipFixture.routine(exercises = listOf(x)))) as ReadResult.Routine)
            val row =
                routines
                    .observe(id)
                    .first()!!
                    .days
                    .single()
                    .exercises
                    .single()
                    .exercise
            assertNotEquals("e1", row.id)
            assertEquals(ExerciseSource.CUSTOM, row.source)
        }

    @Test fun mediaIsReencoded() =
        runBlocking {
            val original = png()
            val file = ZipFixture.routine(exercises = listOf(ZipFixture.exercise(imageRefs = listOf(ZipFixture.PHOTO))))
            val read = preview(ZipFixture.routineZip(file, mapOf(ZipFixture.PHOTO to original))) as ReadResult.Routine
            val id = service.importRoutine(read)
            val ref =
                routines
                    .observe(id)
                    .first()!!
                    .days
                    .single()
                    .exercises
                    .single()
                    .exercise.imageRefs
                    .single()
            assertTrue(ImageUrlPolicy.isLocalPhoto(ref))
            assertNotEquals(ZipFixture.PHOTO, ref)
            val bytes = File(context.filesDir, ref).readBytes()
            assertFalse(bytes.contentEquals(original))
            assertEquals(0xff, bytes[0].toInt() and 0xff)
            assertNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
        }

    @Test fun undecodableMediaIsDroppedNotCopied() =
        runBlocking {
            val file = ZipFixture.routine(exercises = listOf(ZipFixture.exercise(imageRefs = listOf(ZipFixture.PHOTO))))
            val read = preview(ZipFixture.routineZip(file, mapOf(ZipFixture.PHOTO to byteArrayOf(1, 2, 3, 4)))) as ReadResult.Routine
            val id = service.importRoutine(read)
            assertEquals(
                emptyList<String>(),
                routines
                    .observe(id)
                    .first()!!
                    .days
                    .single()
                    .exercises
                    .single()
                    .exercise.imageRefs,
            )
            assertTrue(mediaFiles().isEmpty())
        }

    @Test fun failedImportLeavesDbUnchanged() =
        runBlocking {
            val file = ZipFixture.routine(exercises = listOf(ZipFixture.exercise(imageRefs = listOf(ZipFixture.PHOTO))))
            val read = preview(ZipFixture.routineZip(file, mapOf(ZipFixture.PHOTO to png()))) as ReadResult.Routine
            val before = counts()
            failOnInsert("routine_day")
            try {
                service.importRoutine(read)
                fail("expected the import to fail")
            } catch (failure: Exception) {
                assertBoom(failure)
            }
            assertEquals(before, counts())
            assertTrue("new photos are cleaned up", mediaFiles().isEmpty())
            assertTrue("work dir is cleaned up", importRoot.listFiles().orEmpty().isEmpty())
        }

    @Test fun workDirIsRemovedAfterImportAndOnRejection() =
        runBlocking {
            assertTrue(preview("junk".toByteArray()) is ReadResult.Rejected)
            assertTrue(importRoot.listFiles().orEmpty().isEmpty())
            service.importRoutine(preview(ZipFixture.routineZip()) as ReadResult.Routine)
            assertTrue(importRoot.listFiles().orEmpty().isEmpty())
            val kept = preview(ZipFixture.routineZip()) as ReadResult.Routine
            assertTrue(importRoot.listFiles().orEmpty().isNotEmpty())
            service.discard(kept)
            assertTrue(importRoot.listFiles().orEmpty().isEmpty())
        }

    @Test fun nonContentSchemesAreNeverOpened() =
        runBlocking {
            for (raw in listOf("file:///sdcard/x.gymdays", "http://example.com/x.gymdays", "android.resource://x/1")) {
                assertEquals(ReadResult.Rejected(ImportError.NOT_GYMDAYS), service.preview(Uri.parse(raw)))
            }
        }

    @Test fun unreadableContentUriIsRejectedNotThrown() =
        runBlocking {
            assertEquals(ReadResult.Rejected(ImportError.CORRUPT), service.preview(Uri.parse("content://missing.provider/none")))
        }

    @Test fun restoreReplacesAllData() =
        runBlocking {
            start()
            val read = preview(ZipFixture.backupZip()) as ReadResult.Backup
            service.restoreBackup(read)
            assertEquals(
                listOf("r1"),
                db
                    .routineDao()
                    .observeRoutines()
                    .first()
                    .map { it.id },
            )
            assertEquals(listOf("e1"), db.exerciseDao().allExerciseRows().map { it.id })
            assertEquals(listOf("se1"), db.sessionDao().allSessionRows().map { it.id })
            assertEquals(listOf("en1"), db.sessionDao().allSessionEntryRows().map { it.id })
            assertEquals(1, db.weekNoteDao().allWeekNoteRows().size)
            assertEquals(1, db.cycleDao().allCycleRows().size)
            assertEquals(
                1,
                db
                    .bodyWeightDao()
                    .observeAll()
                    .first()
                    .size,
            )
            assertEquals(listOf("s1"), db.routineDao().allRoutineExerciseRows().map { it.id })
            val p = profile.profile.first()
            assertEquals("Test User", p.displayName)
            assertEquals(WeightUnit.LB, p.unit)
            assertEquals("Test Gym", p.gymName)
            assertEquals(180, p.heightCm)
        }

    @Test fun backupRoundTripRestoresSessionsAndPhotos() =
        runBlocking {
            val ref = "media/00000000-0000-4000-8000-0000000000aa.jpg"
            File(context.filesDir, ref).apply { parentFile!!.mkdirs() }.writeBytes(png())
            db.exerciseDao().upsert(db.exerciseDao().byId(exercise)!!.copy(imageRefs = listOf(ref)))
            val session = start()
            profile.logBodyWeight(date, 81.5)
            val bytes = entriesOf(writer.exportBackup(temp.root))
            db.routineDao().deleteRoutine(routine)
            routines.create("Something else")
            service.restoreBackup(preview(bytes) as ReadResult.Backup)
            assertEquals(
                listOf(routine),
                db
                    .routineDao()
                    .observeRoutines()
                    .first()
                    .map { it.id },
            )
            assertEquals(
                session,
                db
                    .sessionDao()
                    .allSessionRows()
                    .single()
                    .id,
            )
            assertEquals(1, db.sessionDao().allSessionEntryRows().size)
            val restoredRef =
                db
                    .exerciseDao()
                    .byId(exercise)!!
                    .imageRefs
                    .single()
            assertTrue(ImageUrlPolicy.isLocalPhoto(restoredRef))
            assertTrue(File(context.filesDir, restoredRef).isFile)
        }

    @Test fun weekNoteWrittenByTheHistoryScreenSurvivesBackupAndRestore() =
        runBlocking {
            val session = start()
            val cycle = db.cycleDao().openCycle(routine)!!
            history.setWeekNote(cycle.id, 1, "felt strong")
            assertEquals(
                "",
                db
                    .weekNoteDao()
                    .allWeekNoteRows()
                    .single()
                    .dayId,
            ) // what the app really writes
            val bytes = entriesOf(writer.exportBackup(temp.root))
            db.routineDao().deleteRoutine(routine)
            service.restoreBackup(preview(bytes) as ReadResult.Backup)
            assertEquals(
                listOf(WeekNoteEntity(cycle.id, "", 1, "felt strong")),
                db.weekNoteDao().allWeekNoteRows(),
            )
            assertEquals(
                session,
                db
                    .sessionDao()
                    .allSessionRows()
                    .single()
                    .id,
            )
        }

    @Test fun freshlySeededAppWithOneLoggedSessionRestoresExactly() =
        runBlocking {
            val flag =
                object : SeedFlagStore {
                    var seeded = false

                    override suspend fun isSeeded() = seeded

                    override suspend fun markSeeded() {
                        seeded = true
                    }
                }
            BuiltInSeeder(db, AssetReader { context.assets.open(it) }, flag).seedIfFirstRun()
            val builtIn =
                db
                    .routineDao()
                    .observeRoutines()
                    .first()
                    .first { it.builtInKey != null }
            routines.setActive(builtIn.id)
            val firstDay =
                db
                    .routineDao()
                    .daysFor(builtIn.id)
                    .first()
                    .first()
            val sessionId = sessions.startOrResume(builtIn.id, firstDay.id, date)
            val entry =
                db
                    .sessionDao()
                    .entries(sessionId)
                    .first()
                    .first()
            sessions.setWeight(entry.id, "52.5", WeightUnit.KG)
            sessions.setDone(entry.id, true)
            sessions.setEntryNote(entry.id, "easy")
            sessions.setSessionNote(sessionId, "good day")
            sessions.finish(sessionId)
            val cycle = db.cycleDao().openCycle(builtIn.id)!!
            history.setWeekNote(cycle.id, 1, "felt strong")
            history.setWeekNote(cycle.id, 2, "")
            profile.logBodyWeight(date, 81.5)
            profile.update { it.copy(displayName = "", gymName = null, heightCm = null, photoPath = null) }

            val before = counts()
            val bytes = entriesOf(writer.exportBackup(temp.root))
            val read = preview(bytes) as ReadResult.Backup // reader + validator accept what the app itself wrote
            assertTrue(ImportValidator.validate(read.file).isEmpty())
            service.restoreBackup(read)

            assertEquals(before, counts())
            assertEquals(
                listOf(""),
                db
                    .weekNoteDao()
                    .allWeekNoteRows()
                    .map { it.dayId }
                    .distinct(),
            )
            assertEquals(
                setOf("felt strong", ""),
                db
                    .weekNoteDao()
                    .allWeekNoteRows()
                    .map { it.text }
                    .toSet(),
            )
            assertEquals(
                "good day",
                db
                    .sessionDao()
                    .allSessionRows()
                    .single()
                    .note,
            )
            assertEquals(
                "easy",
                db
                    .sessionDao()
                    .allSessionEntryRows()
                    .first { it.id == entry.id }
                    .note,
            )
        }

    @Test fun failedRestoreLeavesDbUnchanged() =
        runBlocking {
            start()
            val file =
                ZipFixture.backup().let {
                    it.copy(
                        exercises =
                            it.exercises.map { x ->
                                x.copy(imageRefs = listOf(ZipFixture.PHOTO))
                            },
                    )
                }
            val read = preview(ZipFixture.backupZip(file, mapOf(ZipFixture.PHOTO to png()))) as ReadResult.Backup
            val before = counts()
            val routinesBefore = db.routineDao().observeRoutines().first()
            val profileBefore = profile.profile.first()
            val orphan =
                File(mediaRoot, "00000000-0000-0000-0000-000000000123.jpg").apply {
                    parentFile!!.mkdirs()
                    writeBytes(png())
                }
            failOnInsert("session_entry")
            try {
                service.restoreBackup(read)
                fail("expected the restore to fail")
            } catch (failure: Exception) {
                assertBoom(failure)
            }
            assertEquals(before, counts())
            assertEquals(routinesBefore, db.routineDao().observeRoutines().first())
            assertEquals(profileBefore, profile.profile.first())
            assertEquals(listOf(orphan), mediaFiles())
        }

    @Test fun failedRestoreLateInTransactionStillRollsBackClearedRows() =
        runBlocking {
            val before = counts()
            failOnInsert("body_weight")
            val read = preview(ZipFixture.backupZip()) as ReadResult.Backup
            try {
                service.restoreBackup(read)
                fail("expected the restore to fail")
            } catch (failure: Exception) {
                assertBoom(failure)
            }
            assertEquals(before, counts())
            assertEquals(
                listOf(routine),
                db
                    .routineDao()
                    .observeRoutines()
                    .first()
                    .map { it.id },
            )
        }

    @Test fun restoreKeepsSeedAndOnboardedFlags() =
        runBlocking {
            profile.update { it.copy(onboarded = true) }
            profile.markSeeded()
            val read = preview(ZipFixture.backupZip()) as ReadResult.Backup // the backup says onboarded = false
            service.restoreBackup(read)
            assertTrue(profile.profile.first().onboarded)
            assertTrue(profile.isSeeded())
            assertEquals("Test User", profile.profile.first().displayName)
        }

    @Test fun restoreWithInvalidProfileWritesNothing() =
        runBlocking {
            val bad = ZipFixture.backup().let { it.copy(profile = it.profile.copy(unit = "STONE")) }
            val read = ReadResult.Backup(Manifest(FORMAT, FORMAT_VERSION, Kind.backup, "1", "now"), bad, File(temp.root, "none/media"))
            val before = counts()
            try {
                service.restoreBackup(read)
                fail("expected the restore to be refused")
            } catch (failure: ImportFailedException) {
                assertEquals(ImportError.INVALID_CONTENT.message, failure.message)
            }
            assertEquals(before, counts())
        }

    @Test fun profileWriteFailureAfterCommitIsReportedReadably() =
        runBlocking {
            val broken =
                object : DataStore<Preferences> {
                    override val data = flowOf(emptyPreferences())

                    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
                        throw IOException("disk full")
                }
            val svc = service(ProfileRepository(broken, db))
            val read = preview(ZipFixture.backupZip(), svc) as ReadResult.Backup
            try {
                svc.restoreBackup(read)
                fail("expected a profile error")
            } catch (failure: RestoreProfileException) {
                assertTrue(failure.message!!.contains("profile could not be saved"))
                assertTrue(failure.message!!.contains("Settings"))
            }
            assertEquals(
                listOf("r1"),
                db
                    .routineDao()
                    .observeRoutines()
                    .first()
                    .map { it.id },
            )
        }

    @Test fun boundaryBackupRoundTripsWithClampedFields() =
        runBlocking {
            val name = "n".repeat(MAX_NAME)
            val note = "t".repeat(MAX_TEXT)
            routines.rename(routine, name + "x")
            routines.updateDay(day, name + "x", name + "x")
            routines.updateRoutineExercise(slot, 3, 12, null, note + "x")
            val photos = List(MAX_IMAGES) { "media/${java.util.UUID.randomUUID()}.jpg" }
            photos.forEach {
                File(context.filesDir, it).apply {
                    parentFile!!.mkdirs()
                    writeBytes(png())
                }
            }
            exercises.update(db.exerciseDao().byId(exercise)!!.copy(name = name + "x", imageRefs = photos))
            profile.update { it.copy(displayName = name, gymName = name + "x") }
            val first = sessions.startOrResume(routine, day, MIN_DATE)
            val cycle = db.sessionDao().session(first)!!.cycleId
            sessions.setSessionNote(first, note + "x")
            sessions.setEntryNote(
                db
                    .sessionDao()
                    .allSessionEntryRows()
                    .single()
                    .id,
                note + "x",
            )
            history.setWeekNote(cycle, MAX_WEEK_INDEX, note + "x")
            routines.startNewCycle(routine, MAX_DATE.minusWeeks((MAX_WEEK_INDEX - 1).toLong()))
            sessions.startOrResume(routine, day, MAX_DATE)
            val read = preview(writer.exportBackup(temp.root).readBytes()) as ReadResult.Backup
            assertEquals(emptyList<String>(), ImportValidator.validate(read.file))
            service.restoreBackup(read)
            val restored = db.exerciseDao().byId(exercise)!!
            assertEquals(MAX_IMAGES, restored.imageRefs.count { File(context.filesDir, it).isFile })
            assertEquals(name, restored.name)
            assertEquals(name, db.routineDao().routine(routine).name)
            assertEquals(name, db.routineDao().day(day).name)
            assertEquals(name, db.routineDao().day(day).focus)
            assertEquals(note, db.routineDao().slot(slot).note)
            assertEquals(note, db.sessionDao().session(first)!!.note)
            assertEquals(
                note,
                db
                    .sessionDao()
                    .allSessionEntryRows()
                    .single { it.sessionId == first }
                    .note,
            )
            assertEquals(
                note,
                db
                    .weekNoteDao()
                    .allWeekNoteRows()
                    .single()
                    .text,
            )
            assertEquals(name, profile.profile.first().gymName)
            assertEquals(
                MAX_PROFILE_NAME,
                profile.profile
                    .first()
                    .displayName.length,
            )
        }

    @Test fun sharedPhotoRestoresIndependentFilesAndSweepsOnlyOrphans() =
        runBlocking {
            val old = pickPhoto()
            val keep = File(mediaRoot, "unrelated.txt").apply { writeText("synthetic") }
            val base = ZipFixture.backup()
            val shared = ZipFixture.PHOTO.replace(".png", ".jpg")
            val file =
                base.copy(
                    exercises = base.exercises.map { it.copy(imageRefs = listOf(shared)) },
                    profile = base.profile.copy(photoPath = shared),
                )
            service.restoreBackup(preview(ZipFixture.backupZip(file, mapOf(shared to png()))) as ReadResult.Backup)
            val ref =
                db
                    .exerciseDao()
                    .allExerciseRows()
                    .first()
                    .imageRefs
                    .single()
            assertNotEquals(ref, profile.profile.first().photoPath)
            profileVm.photo(null)
            assertTrue(File(context.filesDir, ref).isFile)
            assertFalse(File(context.filesDir, old).exists())
            assertTrue(keep.isFile)
        }
}
