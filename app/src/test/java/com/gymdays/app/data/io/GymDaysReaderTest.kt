package com.gymdays.app.data.io

import com.gymdays.app.data.io.ZipFixture.PHOTO
import com.gymdays.app.domain.GridBuilder
import com.gymdays.app.domain.GridSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.io.SequenceInputStream
import java.time.LocalDate
import java.util.Random

class GymDaysReaderTest {
    @get:Rule val temp = TemporaryFolder()
    private val reader = GymDaysReader()

    private fun read(bytes: ByteArray): ReadResult = read(ByteArrayInputStream(bytes))

    private fun read(input: InputStream): ReadResult = reader.read(input, File(temp.root, "work-${System.nanoTime()}"))

    private fun rejected(bytes: ByteArray) = (read(bytes) as ReadResult.Rejected).reason

    private fun uuid(i: Int) = "media/00000000-0000-4000-8000-%012x.jpg".format(i)

    @Test fun readsValidRoutineAndStagesMedia() {
        val file = ZipFixture.routine(exercises = listOf(ZipFixture.exercise(imageRefs = listOf(PHOTO))))
        val result = read(ZipFixture.routineZip(file, mapOf(PHOTO to byteArrayOf(1, 2, 3)))) as ReadResult.Routine
        assertEquals("Leg Day", result.file.routine.name)
        assertTrue(File(result.mediaDir, PHOTO.removePrefix("media/")).isFile)
    }

    @Test fun readsValidBackup() {
        val result = read(ZipFixture.backupZip()) as ReadResult.Backup
        assertEquals(
            "Backed Up",
            result.file.routines
                .single()
                .name,
        )
    }

    @Test fun rejectsZipSlip() {
        val bytes = ZipFixture.zip("manifest.json" to ZipFixture.manifest().toByteArray(), "../evil.txt" to byteArrayOf(1))
        assertEquals(ImportError.INVALID_CONTENT, rejected(bytes))
        assertFalse(File(temp.root, "evil.txt").exists())
    }

    @Test fun rejectsAbsolutePath() {
        assertEquals(ImportError.INVALID_CONTENT, rejected(ZipFixture.zip("/etc/evil.txt" to byteArrayOf(1))))
    }

    @Test fun rejectsBackslashAndNestedNames() {
        assertEquals(ImportError.INVALID_CONTENT, rejected(ZipFixture.zip("media\\x.jpg" to byteArrayOf(1))))
        assertEquals(ImportError.INVALID_CONTENT, rejected(ZipFixture.zip("media/../manifest.json" to byteArrayOf(1))))
        assertEquals(ImportError.INVALID_CONTENT, rejected(ZipFixture.zip("media/Not-A-Uuid.jpg" to byteArrayOf(1))))
    }

    @Test fun rejectsUnknownEntry() {
        val bytes = ZipFixture.zip("manifest.json" to ZipFixture.manifest().toByteArray(), "readme.txt" to byteArrayOf(1))
        assertEquals(ImportError.INVALID_CONTENT, rejected(bytes))
    }

    @Test fun rejectsDuplicateEntry() {
        val bytes =
            ZipFixture.zip(
                "manifest.json" to ZipFixture.manifest().toByteArray(),
                "manifexx.json" to ZipFixture.manifest().toByteArray(),
            )
        // Same length, so patching the name in both the local and central headers keeps the archive well formed.
        val text = String(bytes, Charsets.ISO_8859_1).replace("manifexx", "manifest")
        // Two local headers + two central-directory records: the patch really produced a duplicate name.
        assertEquals(4, Regex("manifest\\.json").findAll(text).count())
        assertEquals(ImportError.INVALID_CONTENT, rejected(text.toByteArray(Charsets.ISO_8859_1)))
    }

    @Test fun rejectsZipBomb() {
        val bomb = ZipFixture.zip("manifest.json" to ZipFixture.manifest().toByteArray(), uuid(1) to ByteArray(11 * 1024 * 1024))
        assertEquals(ImportError.TOO_LARGE, rejected(bomb))
    }

    @Test fun rejectsHighCompressionRatioEvenUnderEntryCap() {
        val bomb = ZipFixture.zip(uuid(1) to ByteArray(3 * 1024 * 1024))
        assertEquals(ImportError.TOO_LARGE, rejected(bomb))
    }

    @Test fun rejectsOversizeArchive() {
        val random = Random(7)
        val big = Array(3) { i -> uuid(i + 1) to ByteArray(9 * 1024 * 1024).also(random::nextBytes) }
        assertEquals(ImportError.TOO_LARGE, rejected(ZipFixture.zip(*big)))
    }

    @Test fun rejectsTrailingBytesBeyondArchiveCap() {
        val valid = ZipFixture.routineZip()
        val stream = SequenceInputStream(ByteArrayInputStream(valid), ByteArrayInputStream(ByteArray(26 * 1024 * 1024)))
        assertEquals(ImportError.TOO_LARGE, (read(stream) as ReadResult.Rejected).reason)
    }

    @Test fun rejectsMoreThan500Entries() {
        val many = Array(501) { uuid(it) to byteArrayOf(1) }
        assertEquals(ImportError.TOO_LARGE, rejected(ZipFixture.zip(*many)))
    }

    @Test fun rejectsNewerVersion() {
        val bytes = ZipFixture.zip("manifest.json" to ZipFixture.manifest(version = 2).toByteArray(), "routine.json" to "{}".toByteArray())
        assertEquals(ImportError.NEWER_VERSION, rejected(bytes))
    }

    @Test fun rejectsWrongFormatField() {
        assertEquals(ImportError.NOT_GYMDAYS, rejected(ZipFixture.routineZip(manifest = ZipFixture.manifest(format = "other"))))
    }

    @Test fun rejectsArchiveWithoutManifestAndNonZip() {
        assertEquals(ImportError.NOT_GYMDAYS, rejected(ZipFixture.zip("routine.json" to "{}".toByteArray())))
        assertEquals(ImportError.NOT_GYMDAYS, rejected("not a zip at all".toByteArray()))
    }

    @Test fun rejectsMalformedJson() {
        val bytes = ZipFixture.zip("manifest.json" to ZipFixture.manifest().toByteArray(), "routine.json" to "{not json".toByteArray())
        assertEquals(ImportError.CORRUPT, rejected(bytes))
    }

    @Test fun rejectsTruncatedArchive() {
        val valid = ZipFixture.routineZip()
        assertEquals(ImportError.CORRUPT, rejected(valid.copyOf(valid.size / 2)))
    }

    @Test fun rejectsMissingBodyForKind() {
        assertEquals(ImportError.CORRUPT, rejected(ZipFixture.zip("manifest.json" to ZipFixture.manifest().toByteArray())))
    }

    @Test fun rejectsBothBodies() {
        val bytes =
            ZipFixture.zip(
                "manifest.json" to ZipFixture.manifest().toByteArray(),
                "routine.json" to ZipFixture.json.encodeToString(RoutineFile.serializer(), ZipFixture.routine()).toByteArray(),
                "backup.json" to "{}".toByteArray(),
            )
        assertEquals(ImportError.INVALID_CONTENT, rejected(bytes))
    }

    @Test fun rejectsOutOfRangeValues() {
        assertEquals(ImportError.INVALID_CONTENT, rejected(ZipFixture.routineZip(ZipFixture.routine(sets = 21))))
        assertEquals(ImportError.INVALID_CONTENT, rejected(ZipFixture.routineZip(ZipFixture.routine(sets = 0))))
        assertEquals(ImportError.INVALID_CONTENT, rejected(ZipFixture.routineZip(ZipFixture.routine(cycleWeeks = 53))))
        assertEquals(ImportError.INVALID_CONTENT, rejected(ZipFixture.routineZip(ZipFixture.routine(name = "x".repeat(101)))))
        val longNote = ZipFixture.routine().let { it.copy(routine = it.routine.copy(description = "x".repeat(2001))) }
        assertEquals(ImportError.INVALID_CONTENT, rejected(ZipFixture.routineZip(longNote)))
    }

    @Test fun rejectsRoutineReferencingUnknownExercise() {
        val file = ZipFixture.routine().let { it.copy(exercises = emptyList()) }
        assertEquals(ImportError.INVALID_CONTENT, rejected(ZipFixture.routineZip(file)))
    }

    @Test fun rejectsMoreThan500Exercises() {
        val file = ZipFixture.routine(exercises = (1..501).map { ZipFixture.exercise(id = "e$it") })
        assertEquals(ImportError.INVALID_CONTENT, rejected(ZipFixture.routineZip(file)))
    }

    @Test fun rejectsReferencedMediaMissingFromArchive() {
        val file = ZipFixture.routine(exercises = listOf(ZipFixture.exercise(imageRefs = listOf(PHOTO))))
        assertEquals(ImportError.CORRUPT, rejected(ZipFixture.routineZip(file)))
    }

    @Test fun dropsNonYouTubeVideoAndKeepsCanonicalYouTube() {
        val bad = ZipFixture.routine(exercises = listOf(ZipFixture.exercise(videoUrl = "https://evil.example/watch?v=abcdefghijk")))
        assertNull(
            (read(ZipFixture.routineZip(bad)) as ReadResult.Routine)
                .file.exercises
                .single()
                .videoUrl,
        )
        val good = ZipFixture.routine(exercises = listOf(ZipFixture.exercise(videoUrl = "https://youtu.be/abcdefghijk?t=12")))
        val exercise = (read(ZipFixture.routineZip(good)) as ReadResult.Routine).file.exercises.single()
        assertEquals("https://www.youtube.com/watch?v=abcdefghijk&t=12s", exercise.videoUrl)
        assertEquals(12, exercise.videoStartSeconds)
    }

    @Test fun dropsDisallowedImageUrlsAndCapsAtFour() {
        val allowed = (0..5).map { "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/Curl/$it.jpg" }
        val refs = listOf("http://example.com/a.jpg", "file:///etc/passwd", "../x.jpg", "https://evil.example/a.jpg") + allowed
        val file = ZipFixture.routine(exercises = listOf(ZipFixture.exercise(imageRefs = refs)))
        val result = read(ZipFixture.routineZip(file)) as ReadResult.Routine
        assertEquals(
            allowed.take(4),
            result.file.exercises
                .single()
                .imageRefs,
        )
    }

    @Test fun rejectsInvalidBackups() {
        val ok = ZipFixture.backup()
        val bad =
            listOf(
                ok.copy(profile = ok.profile.copy(unit = "STONE")),
                ok.copy(profile = ok.profile.copy(heightCm = 10)),
                ok.copy(profile = ok.profile.copy(displayName = "x".repeat(41))),
                ok.copy(profile = ok.profile.copy(gymName = "x".repeat(101))),
                ok.copy(profile = ok.profile.copy(photoPath = "media/../x.jpg")),
                ok.copy(profile = ok.profile.copy(photoPath = "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/a.jpg")),
                ok.copy(sessions = listOf(ok.sessions.single().copy(dayId = "nope"))),
                ok.copy(entries = listOf(ok.entries.single().copy(weightKg = 1001.0))),
                ok.copy(entries = listOf(ok.entries.single().copy(weightKind = "KILO"))),
                ok.copy(routines = ok.routines + ok.routines),
                ok.copy(sessions = ok.sessions + ok.sessions.single().copy(id = "se2")),
                ok.copy(routines = ok.routines.map { it.copy(cycleWeeks = 0) }),
                ok.copy(bodyWeights = listOf(BodyWeightDto("not-a-date", 80.0))),
            )
        bad.forEachIndexed { i, file ->
            assertEquals("case $i", ImportError.INVALID_CONTENT, rejected(ZipFixture.backupZip(file)))
        }
    }

    @Test fun validatorReportsNothingForValidFiles() {
        assertTrue(ImportValidator.validate(ZipFixture.routine()).isEmpty())
        assertTrue(ImportValidator.validate(ZipFixture.backup()).isEmpty())
    }

    private fun backupZipRejected(file: BackupFile) = rejected(ZipFixture.backupZip(file))

    @Test fun rejectsDatesOutsideTheSupportedWindow() {
        val ok = ZipFixture.backup()
        val dates = listOf("+999999999-12-31", "2101-01-01", "1999-12-31", "-000001-01-01", "0000-01-01")
        for (date in dates) {
            assertEquals(date, ImportError.INVALID_CONTENT, backupZipRejected(ok.copy(bodyWeights = listOf(BodyWeightDto(date, 80.0)))))
            assertEquals(
                date,
                ImportError.INVALID_CONTENT,
                backupZipRejected(ok.copy(cycles = listOf(ok.cycles.single().copy(startDate = date)))),
            )
            assertEquals(
                date,
                ImportError.INVALID_CONTENT,
                backupZipRejected(ok.copy(sessions = listOf(ok.sessions.single().copy(date = date)))),
            )
        }
    }

    @Test fun acceptsTheEdgesOfTheDateWindow() {
        val ok = ZipFixture.backup()
        val file = ok.copy(bodyWeights = listOf(BodyWeightDto("2000-01-01", 80.0), BodyWeightDto("2100-12-31", 81.0)))
        assertTrue(ImportValidator.validate(file).isEmpty())
    }

    @Test fun inRangeExtremeStillBuildsABoundedGrid() {
        val ok = ZipFixture.backup()
        val start = LocalDate.of(2000, 1, 1)
        val last = start.plusWeeks(519) // week index 520, the most the validator allows
        val file =
            ok.copy(
                cycles = listOf(ok.cycles.single().copy(startDate = start.toString())),
                sessions = listOf(ok.sessions.single().copy(date = last.toString())),
            )
        val result = read(ZipFixture.backupZip(file)) as ReadResult.Backup
        val grid = GridBuilder.build(listOf("e1"), 8, start, listOf(GridSession("se1", last, 1, emptyMap())))
        assertEquals(520, grid.columns)
        assertEquals(1, result.file.sessions.size)
        // One week further, or the far end of the window, is refused instead of producing thousands of columns.
        for (date in listOf(start.plusWeeks(520).toString(), "2100-12-31")) {
            assertEquals(
                date,
                ImportError.INVALID_CONTENT,
                backupZipRejected(file.copy(sessions = listOf(file.sessions.single().copy(date = date)))),
            )
        }
    }

    @Test fun rejectsSessionBeforeItsCycleStarts() {
        val ok = ZipFixture.backup()
        val file = ok.copy(sessions = listOf(ok.sessions.single().copy(date = "2026-01-04")))
        assertEquals(ImportError.INVALID_CONTENT, backupZipRejected(file))
    }

    @Test fun rejectsUnsafeIdsAndLibraryIds() {
        val ok = ZipFixture.backup()
        for (bad in listOf("a/b", "{id}", "a b", "a?x", "x".repeat(65), "..")) {
            val renamed =
                ok.copy(
                    routines = listOf(ok.routines.single().copy(id = bad)),
                    days = emptyList(),
                    cycles = emptyList(),
                    sessions = emptyList(),
                    routineExercises = emptyList(),
                    entries = emptyList(),
                    weekNotes = emptyList(),
                )
            assertEquals(bad, ImportError.INVALID_CONTENT, backupZipRejected(renamed))
            assertEquals(
                bad,
                ImportError.INVALID_CONTENT,
                rejected(ZipFixture.routineZip(ZipFixture.routine(exercises = listOf(ZipFixture.exercise(libraryId = bad))))),
            )
        }
        assertEquals(
            ImportError.INVALID_CONTENT,
            rejected(ZipFixture.routineZip(ZipFixture.routine(exercises = listOf(ZipFixture.exercise(id = "e/1"))))),
        )
        assertEquals(
            ImportError.INVALID_CONTENT,
            rejected(ZipFixture.routineZip(ZipFixture.routine(exercises = listOf(ZipFixture.exercise(id = "e{1}"))))),
        )
        // Library ids as shipped in the catalog (letters, digits, underscore, hyphen) are fine.
        val good = ZipFixture.routine(exercises = listOf(ZipFixture.exercise(libraryId = "3_4_Sit-Up")))
        assertTrue(ImportValidator.validate(good).isEmpty())
    }

    @Test fun rejectsBackupCrossReferenceErrors() {
        val ok = ZipFixture.backup()
        val bad =
            listOf(
                ok.copy(entries = listOf(ok.entries.single().copy(exerciseId = "ghost"))),
                ok.copy(weekNotes = listOf(ok.weekNotes.single().copy(dayId = "ghost"))),
                ok.copy(weekNotes = listOf(ok.weekNotes.single().copy(week = 0))),
                ok.copy(weekNotes = listOf(ok.weekNotes.single().copy(week = 521))),
                ok.copy(sessions = listOf(ok.sessions.single().copy(startedAt = 100, finishedAt = 99))),
            )
        bad.forEachIndexed { i, file -> assertEquals("case $i", ImportError.INVALID_CONTENT, backupZipRejected(file)) }
        // Notes on columns past the cycle length are what the grid itself allows, so they stay valid.
        val late = ok.copy(weekNotes = listOf(ok.weekNotes.single().copy(week = 12)))
        assertTrue(ImportValidator.validate(late).isEmpty())
        val equal = ok.copy(sessions = listOf(ok.sessions.single().copy(startedAt = 100, finishedAt = 100)))
        assertTrue(ImportValidator.validate(equal).isEmpty())
    }

    @Test fun weekNoteDayIdMustBeEmptyOrAKnownSafeDay() {
        val ok = ZipFixture.backup()
        val note = ok.weekNotes.single()
        // "" is the cycle-level note the History screen writes; a real day id must exist and be URL-safe.
        assertTrue(ImportValidator.validate(ok.copy(weekNotes = listOf(note.copy(dayId = "")))).isEmpty())
        assertTrue(ImportValidator.validate(ok.copy(weekNotes = listOf(note.copy(dayId = "d1")))).isEmpty())
        for (bad in listOf("ghost", "a/b", "{d1}")) {
            assertEquals(bad, ImportError.INVALID_CONTENT, backupZipRejected(ok.copy(weekNotes = listOf(note.copy(dayId = bad)))))
        }
        val badDay = ok.days.single().copy(id = "d/1")
        val withBadDay =
            ok.copy(
                days = listOf(badDay),
                routineExercises = listOf(ok.routineExercises.single().copy(dayId = "d/1")),
                sessions = listOf(ok.sessions.single().copy(dayId = "d/1")),
                weekNotes = listOf(note.copy(dayId = "d/1")),
            )
        assertEquals(ImportError.INVALID_CONTENT, backupZipRejected(withBadDay))
        // The cycle must still exist and the week must still be in range for cycle-level notes.
        assertEquals(ImportError.INVALID_CONTENT, backupZipRejected(ok.copy(weekNotes = listOf(note.copy(dayId = "", cycleId = "ghost")))))
        assertEquals(ImportError.INVALID_CONTENT, backupZipRejected(ok.copy(weekNotes = listOf(note.copy(dayId = "", week = 0)))))
    }

    @Test fun rejectsDeeplyNestedJsonWithoutCrashing() {
        val depth = 200_000
        val nested = "[".repeat(depth) + "]".repeat(depth)
        val routine = ZipFixture.json.encodeToString(ZipFixture.routine()).removeSuffix("}") + ""","junk":$nested}"""
        val bytes =
            ZipFixture.zip("manifest.json" to ZipFixture.manifest().toByteArray(), "routine.json" to routine.toByteArray())
        assertTrue(read(bytes) is ReadResult.Rejected)
        val manifest = ZipFixture.manifest().removeSuffix("}") + ""","junk":$nested}"""
        val inManifest = ZipFixture.zip("manifest.json" to manifest.toByteArray(), "routine.json" to "{}".toByteArray())
        assertTrue(read(inManifest) is ReadResult.Rejected)
    }

    @Test fun rejectsHugeJsonArrays() {
        val one = ZipFixture.json.encodeToString(ZipFixture.exercise())
        val count = (9_000_000 / (one.length + 1))
        val body = """{"routine":${ZipFixture.json.encodeToString(
            ZipFixture.routine().routine,
        )},"exercises":[${List(count) { one }.joinToString(",")}]}"""
        assertTrue(body.length < 10 * 1024 * 1024)
        val bytes = ZipFixture.zip("manifest.json" to ZipFixture.manifest().toByteArray(), "routine.json" to body.toByteArray())
        assertTrue(read(bytes) is ReadResult.Rejected)
        val numbers = """{"routine":${ZipFixture.json.encodeToString(
            ZipFixture.routine().routine,
        )},"exercises":[${"0,".repeat(4_000_000)}0]}"""
        val bytes2 = ZipFixture.zip("manifest.json" to ZipFixture.manifest().toByteArray(), "routine.json" to numbers.toByteArray())
        assertTrue(read(bytes2) is ReadResult.Rejected)
    }

    @Test fun rejectionRemovesWorkDir() {
        val work = File(temp.root, "work-reject")
        reader.read(ByteArrayInputStream("junk".toByteArray()), work)
        assertFalse(work.exists())
    }
}
