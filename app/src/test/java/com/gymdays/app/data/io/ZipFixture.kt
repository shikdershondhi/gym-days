package com.gymdays.app.data.io

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Builds synthetic `.gymdays` archives in memory; nothing here is real user data. */
object ZipFixture {
    val json = Json { encodeDefaults = true }
    const val PHOTO = "media/00000000-0000-4000-8000-000000000001.png"

    fun exercise(
        id: String = "e1",
        name: String = "Curl",
        libraryId: String? = null,
        imageRefs: List<String> = emptyList(),
        videoUrl: String? = null,
    ) = ExerciseDto(
        id,
        "CUSTOM",
        libraryId,
        name,
        null,
        emptyList(),
        emptyList(),
        null,
        emptyList(),
        emptyList(),
        imageRefs,
        videoUrl,
        null,
    )

    fun routine(
        name: String = "Leg Day",
        sets: Int = 3,
        cycleWeeks: Int = 8,
        exercises: List<ExerciseDto> = listOf(exercise()),
    ) = RoutineFile(
        RoutineDto(
            "r1",
            name,
            "A synthetic routine",
            "Test Author",
            cycleWeeks,
            listOf(DayDto("d1", "Day A", "Legs", exercises.map { RoutineExerciseDto(it.id, sets, 10, null, "note") })),
        ),
        exercises,
    )

    fun manifest(
        kind: Kind = Kind.routine,
        version: Int = 1,
        format: String = FORMAT,
    ) = """{"format":"$format","formatVersion":$version,"kind":"${kind.name}","appVersion":"1.0","createdAt":"2026-01-01T00:00:00Z"}"""

    fun backup() =
        BackupFile(
            bodyWeights = listOf(BodyWeightDto("2026-01-01", 80.0)),
            exercises =
                listOf(
                    BackupExerciseDto(
                        "e1",
                        "CUSTOM",
                        null,
                        "Curl",
                        null,
                        emptyList(),
                        emptyList(),
                        null,
                        emptyList(),
                        emptyList(),
                        emptyList(),
                        null,
                        null,
                        1,
                        1,
                    ),
                ),
            routines = listOf(BackupRoutineDto("r1", "Backed Up", null, null, 8, true, null, 1, 1)),
            days = listOf(RoutineDayDto("d1", "r1", 0, "Day A", null)),
            routineExercises = listOf(BackupRoutineExerciseDto("s1", "d1", "e1", 0, 3, 10, null, null)),
            cycles = listOf(CycleDto("c1", "r1", 1, "2026-01-05", 8, null)),
            sessions = listOf(SessionDto("se1", "r1", "d1", "c1", "2026-01-05", 1, null, null)),
            entries = listOf(SessionEntryDto("en1", "se1", "s1", "e1", "Curl", true, 50.0, "50", "LOAD", null)),
            weekNotes = listOf(WeekNoteDto("c1", "d1", 1, "felt good")),
            profile = ProfileDto("Test User", null, 180, "LB", "Test Gym", false),
        )

    fun zip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    fun routineZip(
        file: RoutineFile = routine(),
        media: Map<String, ByteArray> = emptyMap(),
        manifest: String = manifest(),
    ) = zip(
        "manifest.json" to manifest.toByteArray(),
        "routine.json" to json.encodeToString(file).toByteArray(),
        *media.map { it.key to it.value }.toTypedArray(),
    )

    fun backupZip(
        file: BackupFile = backup(),
        media: Map<String, ByteArray> = emptyMap(),
    ) = zip(
        "manifest.json" to manifest(Kind.backup).toByteArray(),
        "backup.json" to json.encodeToString(file).toByteArray(),
        *media.map { it.key to it.value }.toTypedArray(),
    )
}
