package com.gymdays.app.data.io

import android.content.Context
import android.graphics.Bitmap
import com.gymdays.app.data.repo.RepoFixture
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.util.zip.ZipFile

@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class GymDaysWriterTest : RepoFixture() {
    @get:Rule val temp = TemporaryFolder()
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val profileHolder by lazy { TestProfile(temp.root, db) }
    private val profile get() = profileHolder.repo
    private val writer get() = GymDaysWriter(db, profile, context)

    @After fun stopProfile() = profileHolder.close()

    private fun contents(file: File) =
        ZipFile(file).use { zip ->
            zip.entries().asSequence().associate { it.name to zip.getInputStream(it).reader().readText() }
        }

    @Test fun routineExportHasManifestAndRoutineJsonOnly() =
        runBlocking {
            assertEquals(setOf("manifest.json", "routine.json"), contents(writer.exportRoutine(routine, temp.root)).keys)
        }

    @Test fun routineExportContainsNoWeights() =
        runBlocking {
            start()
            assertFalse(contents(writer.exportRoutine(routine, temp.root)).values.any { "weightKg" in it })
        }

    @Test fun routineExportIncludesSanitizedPhoto() =
        runBlocking {
            val ref = "media/00000000-0000-0000-0000-000000000001.jpg"
            val source = File(context.filesDir, ref)
            source.parentFile!!.mkdirs()
            source.outputStream().use { Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
            db.exerciseDao().upsert(db.exerciseDao().byId(exercise)!!.copy(imageRefs = listOf(ref)))
            ZipFile(writer.exportRoutine(routine, temp.root)).use { zip ->
                val bytes = zip.getInputStream(zip.getEntry(ref)).use { it.readBytes() }
                assertEquals(0xff, bytes[0].toInt() and 0xff)
                assertEquals(0xd8, bytes[1].toInt() and 0xff)
            }
        }

    private fun photo(ref: String) {
        val source = File(context.filesDir, ref)
        source.parentFile!!.mkdirs()
        source.outputStream().use { Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun missingOrCorruptPhotoIsDroppedInsteadOfFailingExport() =
        runBlocking {
            val missing = "media/00000000-0000-0000-0000-00000000000a.jpg"
            val corrupt = "media/00000000-0000-0000-0000-00000000000b.jpg"
            val good = "media/00000000-0000-0000-0000-00000000000c.jpg"
            photo(good)
            File(context.filesDir, corrupt).apply { parentFile!!.mkdirs() }.writeBytes(byteArrayOf(1, 2, 3))
            db.exerciseDao().upsert(db.exerciseDao().byId(exercise)!!.copy(imageRefs = listOf(missing, corrupt, good)))
            val out = contents(writer.exportRoutine(routine, temp.root))
            assertEquals(setOf("manifest.json", "routine.json", good), out.keys)
            val json = out.getValue("routine.json")
            assertTrue(json.contains(good))
            assertFalse(json.contains(missing) || json.contains(corrupt))
        }

    @Test fun backupIncludesProfilePhotoAndNoMoreThanFourImagesPerExercise() =
        runBlocking {
            val refs = (1..6).map { "media/00000000-0000-0000-0000-00000000010$it.jpg" }
            refs.forEach(::photo)
            db.exerciseDao().upsert(db.exerciseDao().byId(exercise)!!.copy(imageRefs = refs))
            val avatar = "media/00000000-0000-0000-0000-000000000200.jpg"
            photo(avatar)
            profile.update { it.copy(photoPath = avatar) }
            val out = contents(writer.exportBackup(temp.root))
            assertTrue(avatar in out.keys)
            assertEquals(4, refs.count { it in out.keys })
        }

    @Test fun oldExportsArePrunedOnNextExport() =
        runBlocking {
            val stale = File(temp.root, "stale").apply { mkdirs() }
            File(stale, "x.gymdays").writeText("x")
            stale.setLastModified(System.currentTimeMillis() - 2 * 86_400_000L)
            writer.exportRoutine(routine, temp.root)
            assertFalse(stale.exists())
        }

    @Test fun backupContainsSessions() =
        runBlocking {
            val id = start()
            assertTrue(contents(writer.exportBackup(temp.root)).getValue("backup.json").contains(id))
        }

    @Test fun fileNameIsSanitized() =
        runBlocking {
            db.routineDao().upsert(db.routineDao().routine(routine).copy(name = "../Leg Day!"))
            assertEquals("Leg Day.gymdays", writer.exportRoutine(routine, temp.root).name)
        }

    @Test fun builtinAssetRefsBecomeHttpsUrls() =
        runBlocking {
            db.exerciseDao().upsert(
                db.exerciseDao().byId(exercise)!!.copy(libraryId = "Curl", imageRefs = listOf("asset://builtin/images/curl/0.jpg")),
            )
            val json = contents(writer.exportRoutine(routine, temp.root)).getValue("routine.json")
            assertTrue(json.contains("https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/Curl/0.jpg"))
        }

    @Test fun oversizedJsonEntryLeavesNoBackup() =
        runBlocking {
            val row = db.exerciseDao().byId(exercise)!!
            val instructions = List(MAX_LIST) { "x".repeat(MAX_TEXT) }
            repeat(27) { db.exerciseDao().upsert(row.copy(id = "synthetic_$it", instructions = instructions)) }
            val out = temp.newFolder()
            val failure = runCatching { writer.exportBackup(out) }.exceptionOrNull()
            assertTrue(failure.toString(), failure is ExportException && failure.message.orEmpty().contains("10 MB"))
            assertTrue(out.listFiles()!!.isEmpty())
        }

    @Test fun oversizedCatalogLeavesNoBackup() =
        runBlocking {
            val row = db.exerciseDao().byId(exercise)!!
            for (i in 1..MAX_EXERCISES) db.exerciseDao().upsert(row.copy(id = "synthetic_$i"))
            val out = temp.newFolder()
            val failure = runCatching { writer.exportBackup(out) }.exceptionOrNull()
            assertTrue(failure is ExportException && failure.message.orEmpty().contains("exercises"))
            assertTrue(out.listFiles()!!.isEmpty())
        }
}
