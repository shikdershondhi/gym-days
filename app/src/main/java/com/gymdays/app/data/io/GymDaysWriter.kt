package com.gymdays.app.data.io

import android.content.Context
import androidx.room.withTransaction
import com.gymdays.app.BuildConfig
import com.gymdays.app.data.db.GymDaysDatabase
import com.gymdays.app.data.db.entities.BodyWeightEntity
import com.gymdays.app.data.db.entities.CycleEntity
import com.gymdays.app.data.db.entities.ExerciseEntity
import com.gymdays.app.data.db.entities.RoutineDayEntity
import com.gymdays.app.data.db.entities.RoutineEntity
import com.gymdays.app.data.db.entities.RoutineExerciseEntity
import com.gymdays.app.data.db.entities.SessionEntity
import com.gymdays.app.data.db.entities.SessionEntryEntity
import com.gymdays.app.data.db.entities.WeekNoteEntity
import com.gymdays.app.data.profile.ProfileRepository
import com.gymdays.app.domain.ImageUrlPolicy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject

private const val ASSISTED = "asset://builtin/images/assisted-pull-up/"
private const val ILLUSTRATIONS = "https://raw.githubusercontent.com/hitmanrepo/open-exercise-illustrations/main/images/assisted-pull-up/"
private const val ONE_DAY_MS = 86_400_000L
private val BUILTIN_ASSET = Regex("asset://builtin/images/[a-z0-9-]+/[01]\\.jpg")

class GymDaysWriter
    @Inject
    constructor(
        private val db: GymDaysDatabase,
        private val profile: ProfileRepository,
        @ApplicationContext private val context: Context,
    ) {
        private val json =
            Json {
                encodeDefaults = true
                explicitNulls = false
            }

        suspend fun exportRoutine(
            routineId: String,
            outDir: File,
        ): File =
            withContext(Dispatchers.IO) {
                val dao = db.routineDao()
                val (row, days) =
                    db.withTransaction {
                        dao.routine(routineId) to
                            dao.daysFor(routineId).first().map { it to dao.exercisesForDay(it.id).first() }
                    }
                val dir = freshDir(outDir)
                try {
                    val media = sanitizePhotos(days.flatMap { it.second }.flatMap { photoRefs(it.exercise) }, dir)
                    val exercises = linkedMapOf<String, ExerciseDto>()
                    val dayDtos =
                        days.map { (day, slots) ->
                            DayDto(
                                day.id,
                                day.name,
                                day.focus,
                                slots.map { joined ->
                                    exercises.getOrPut(joined.exercise.id) { portable(joined.exercise, media.keys).toExerciseDto() }
                                    with(joined.routineExercise) { RoutineExerciseDto(exerciseId, sets, reps, repsText, note) }
                                },
                            )
                        }
                    val file =
                        RoutineFile(
                            with(row) { RoutineDto(id, name, description, author, cycleWeeks, dayDtos) },
                            exercises.values.toList(),
                        )
                    validateExport(ImportValidator.validate(file))
                    archive(dir, fileName(row.name), Kind.routine, row.author, json.encodeToString(file), media)
                } catch (failure: Throwable) {
                    dir.deleteRecursively()
                    throw failure
                }
            }

        suspend fun exportBackup(outDir: File): File =
            withContext(Dispatchers.IO) {
                val current = profile.profile.first().toProfileDto()
                val snapshot =
                    db.withTransaction {
                        Snapshot(
                            bodyWeights = db.bodyWeightDao().observeAll().first(),
                            exercises = db.exerciseDao().allExerciseRows(),
                            routines = db.routineDao().observeRoutines().first(),
                            days = db.routineDao().allRoutineDayRows(),
                            routineExercises = db.routineDao().allRoutineExerciseRows(),
                            cycles = db.cycleDao().allCycleRows(),
                            sessions = db.sessionDao().allSessionRows(),
                            entries = db.sessionDao().allSessionEntryRows(),
                            weekNotes = db.weekNoteDao().allWeekNoteRows(),
                        )
                    }
                val dir = freshDir(outDir)
                try {
                    val profilePhoto = current.photoPath?.takeIf(ImageUrlPolicy::isLocalPhoto)
                    val media = sanitizePhotos(snapshot.exercises.flatMap(::photoRefs) + listOfNotNull(profilePhoto), dir)
                    val backup =
                        BackupFile(
                            bodyWeights = snapshot.bodyWeights.map { it.toBodyWeightDto() },
                            exercises = snapshot.exercises.map { portable(it, media.keys).toBackupExerciseDto() },
                            routines = snapshot.routines.map { it.toBackupRoutineDto() },
                            days = snapshot.days.map { it.toRoutineDayDto() },
                            routineExercises = snapshot.routineExercises.map { it.toBackupRoutineExerciseDto() },
                            cycles = snapshot.cycles.map { it.toCycleDto() },
                            sessions = snapshot.sessions.map { it.toSessionDto() },
                            entries = snapshot.entries.map { it.toSessionEntryDto() },
                            weekNotes = snapshot.weekNotes.map { it.toWeekNoteDto() },
                            profile = current.copy(photoPath = profilePhoto?.takeIf { it in media }),
                        )
                    validateExport(ImportValidator.validate(backup))
                    archive(dir, "gymdays-backup-${LocalDate.now()}", Kind.backup, null, json.encodeToString(backup), media)
                } catch (failure: Throwable) {
                    dir.deleteRecursively()
                    throw failure
                }
            }

        private class Snapshot(
            val bodyWeights: List<BodyWeightEntity>,
            val exercises: List<ExerciseEntity>,
            val routines: List<RoutineEntity>,
            val days: List<RoutineDayEntity>,
            val routineExercises: List<RoutineExerciseEntity>,
            val cycles: List<CycleEntity>,
            val sessions: List<SessionEntity>,
            val entries: List<SessionEntryEntity>,
            val weekNotes: List<WeekNoteEntity>,
        )

        private fun fileName(routineName: String) =
            routineName
                .replace(Regex("[^A-Za-z0-9 _-]"), "")
                .trim()
                .take(60)
                .trimEnd()
                .ifBlank { "routine" }

        /** Image refs an exported exercise may carry: app photos, allowlisted https URLs, built-in assets as https. At most four. */
        private fun portableRefs(row: ExerciseEntity): List<String> =
            row.imageRefs
                .mapNotNull { ref ->
                    when {
                        ImageUrlPolicy.isLocalPhoto(ref) || ImageUrlPolicy.isAllowedRemote(ref) -> ref
                        ref == ASSISTED + "0.jpg" -> ILLUSTRATIONS + "start.webp"
                        ref == ASSISTED + "1.jpg" -> ILLUSTRATIONS + "end.webp"
                        BUILTIN_ASSET.matches(ref) && row.libraryId != null ->
                            runCatching { ImageUrlPolicy.freeExerciseDbUrl("${row.libraryId}/${ref.substringAfterLast('/')}") }.getOrNull()
                        else -> null
                    }
                }.distinct()
                .take(MAX_IMAGES)

        private fun photoRefs(row: ExerciseEntity) = portableRefs(row).filter(ImageUrlPolicy::isLocalPhoto)

        /** Drops local photos that could not be bundled so the file never points at a missing media entry. */
        private fun portable(
            row: ExerciseEntity,
            bundled: Set<String>,
        ) = row.copy(imageRefs = portableRefs(row).filter { !ImageUrlPolicy.isLocalPhoto(it) || it in bundled })

        /** Re-encodes every local photo through [ImageSanitizer]; photos that are missing or unreadable are skipped. */
        private fun sanitizePhotos(
            refs: List<String>,
            dir: File,
        ): Map<String, File> {
            val media = linkedMapOf<String, File>()
            for (ref in refs.distinct()) {
                if (!ImageUrlPolicy.isLocalPhoto(ref)) continue
                val source = File(context.filesDir, ref)
                if (!source.isFile) continue
                val target = File(dir, "media-${media.size}.tmp")
                if (source.inputStream().use { ImageSanitizer.sanitize(it, target, maxPx = 1600, quality = 80) }.isSuccess) {
                    media[ref] =
                        target
                }
            }
            return media
        }

        private fun freshDir(outDir: File): File {
            val cutoff = System.currentTimeMillis() - ONE_DAY_MS
            outDir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.deleteRecursively() }
            return File(outDir, UUID.randomUUID().toString()).also { check(it.mkdirs()) }
        }

        private fun archive(
            dir: File,
            name: String,
            kind: Kind,
            author: String?,
            payload: String,
            media: Map<String, File>,
        ): File {
            val result = File(dir, "$name.gymdays")
            val manifest = Manifest(FORMAT, FORMAT_VERSION, kind, BuildConfig.VERSION_NAME, Instant.now().toString(), author)
            validateExport(ImportValidator.validate(manifest))
            val header = json.encodeToString(manifest).toByteArray()
            val body = payload.toByteArray()
            val sizes = media.values.map { it.length() } + listOf(header.size.toLong(), body.size.toLong())
            if (sizes.size > MAX_ENTRIES) throw ExportException("This export has too many files. Remove some custom photos and try again.")
            if (header.size > MAX_MANIFEST_BYTES || sizes.any { it > MAX_ENTRY_BYTES }) {
                throw ExportException(
                    "A file in this export exceeds the 10 MB restore limit. Reduce custom photos or saved records and try again.",
                )
            }
            if (sizes.sum() > MAX_TOTAL_BYTES) throw ExportException("The unpacked export exceeds the 60 MB restore limit.")
            ZipOutputStream(result.outputStream().buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write(header)
                // Bound the compression ratio of highly repetitive legal notes.
                if (body.size > RATIO_FLOOR_BYTES) zip.setLevel(0)
                zip.putNextEntry(ZipEntry("$kind.json"))
                zip.write(body)
                zip.setLevel(0)
                for ((ref, file) in media) {
                    zip.putNextEntry(ZipEntry(ref))
                    file.inputStream().use { it.copyTo(zip) }
                }
            }
            media.values.forEach { it.delete() }
            if (result.length() >
                MAX_ARCHIVE_BYTES
            ) {
                throw ExportException("Your export exceeds the 25 MB restore limit. Remove some custom photos and try again.")
            }
            return result
        }
    }

internal class ExportException(
    message: String,
) : Exception(message)

private fun validateExport(errors: List<String>) {
    errors.firstOrNull()?.let { throw ExportException("This export contains data Gym Days could not restore: $it") }
}
