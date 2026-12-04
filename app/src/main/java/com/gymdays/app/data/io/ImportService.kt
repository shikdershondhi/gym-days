package com.gymdays.app.data.io

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.gymdays.app.data.db.GymDaysDatabase
import com.gymdays.app.data.db.entities.BodyWeightEntity
import com.gymdays.app.data.db.entities.CycleEntity
import com.gymdays.app.data.db.entities.ExerciseEntity
import com.gymdays.app.data.db.entities.ExerciseSource
import com.gymdays.app.data.db.entities.RoutineDayEntity
import com.gymdays.app.data.db.entities.RoutineEntity
import com.gymdays.app.data.db.entities.RoutineExerciseEntity
import com.gymdays.app.data.db.entities.SessionEntity
import com.gymdays.app.data.db.entities.SessionEntryEntity
import com.gymdays.app.data.db.entities.WeekNoteEntity
import com.gymdays.app.data.db.entities.WeightKind
import com.gymdays.app.data.profile.ProfileRepository
import com.gymdays.app.data.repo.RoutineRepository
import com.gymdays.app.domain.ImageUrlPolicy
import com.gymdays.app.domain.WeightUnit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/** Thrown when an import or restore cannot proceed; [message] is safe to show to the user. */
class ImportFailedException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/** The backup's routines and history were restored, but saving the profile fields failed afterwards. */
class RestoreProfileException(
    cause: Throwable,
) : Exception(
        "Your backup was restored, but your profile could not be saved. Check your unit in Settings and your details in Profile.",
        cause,
    )

private const val ONE_DAY_MS = 86_400_000L

class ImportService
    @Inject
    constructor(
        private val db: GymDaysDatabase,
        private val routines: RoutineRepository,
        private val profile: ProfileRepository,
        private val reader: GymDaysReader,
        private val clock: Clock,
        @ApplicationContext private val context: Context,
    ) {
        private val importRoot get() = File(context.cacheDir, "import")
        private val mediaRoot get() = File(context.filesDir, "media")

        /** Reads and validates the picked document. Only `content://` URIs are opened; `file://` is never read. */
        suspend fun preview(uri: Uri): ReadResult =
            withContext(Dispatchers.IO) {
                if (!"content".equals(uri.scheme, ignoreCase = true)) return@withContext ReadResult.Rejected(ImportError.NOT_GYMDAYS)
                pruneStale()
                val workDir = File(importRoot, UUID.randomUUID().toString()).also { it.mkdirs() }
                val stream =
                    try {
                        context.contentResolver.openInputStream(uri)
                    } catch (_: Exception) {
                        null
                    }
                if (stream == null) {
                    workDir.deleteRecursively()
                    return@withContext ReadResult.Rejected(ImportError.CORRUPT)
                }
                val result = stream.use { reader.read(it, workDir) }
                if (result is ReadResult.Rejected) workDir.deleteRecursively()
                result
            }

        /** Deletes the staged files of a preview the user cancelled. Safe to call more than once. */
        fun discard(result: ReadResult) {
            val dir =
                when (result) {
                    is ReadResult.Routine -> result.mediaDir
                    is ReadResult.Backup -> result.mediaDir
                    is ReadResult.Rejected -> return
                }.parentFile ?: return
            if (dir.parentFile?.canonicalFile == importRoot.canonicalFile) dir.deleteRecursively()
        }

        /** Adds the routine as a new, inactive routine. Existing rows are never modified (except filling a missing video). */
        suspend fun importRoutine(r: ReadResult.Routine): String =
            withContext(Dispatchers.IO) {
                val written = mutableListOf<File>()
                try {
                    val file = ImportValidator.normalize(r.file)
                    if (ImportValidator.validate(file).isNotEmpty()) throw ImportFailedException(ImportError.INVALID_CONTENT.message)
                    val used =
                        file.routine.days
                            .flatMap { it.exercises }
                            .map { it.exerciseId }
                            .toSet()
                    val needed = file.exercises.filter { it.id in used }
                    val catalog = db.exerciseDao()
                    val missing = needed.filter { it.libraryId == null || catalog.fromLibrary(it.libraryId) == null }
                    val refs = missing.associate { it.id to importMedia(it.imageRefs, r.mediaDir, written) }
                    val id =
                        try {
                            db.withTransaction { insertRoutine(file, needed, refs) }
                        } catch (failure: Throwable) {
                            written.forEach { it.delete() }
                            throw failure
                        }
                    val kept = refs.values.flatMap { it.values }.toSet()
                    written.filter { "media/${it.name}" !in kept }.forEach { it.delete() }
                    id
                } finally {
                    discard(r)
                }
            }

        private suspend fun insertRoutine(
            file: RoutineFile,
            exercises: List<ExerciseDto>,
            refs: Map<String, Map<String, String>>,
        ): String {
            val now = clock.millis()
            val catalog = db.exerciseDao()
            val dao = db.routineDao()
            val ids = HashMap<String, String>()
            for (x in exercises) {
                val existing = x.libraryId?.let { catalog.fromLibrary(it) }
                if (existing != null) {
                    ids[x.id] = existing.id
                    if (existing.videoUrl == null && x.videoUrl != null) {
                        catalog.upsert(existing.copy(videoUrl = x.videoUrl, videoStartSeconds = x.videoStartSeconds, updatedAt = now))
                    }
                } else {
                    val row =
                        ExerciseEntity(
                            newId(),
                            if (x.libraryId != null) ExerciseSource.LIBRARY else ExerciseSource.CUSTOM,
                            x.libraryId,
                            x.name,
                            x.equipmentNote,
                            x.primaryMuscles,
                            x.secondaryMuscles,
                            x.equipment,
                            x.instructions,
                            x.cues,
                            x.imageRefs.mapNotNull { if (ImportValidator.isMediaRef(it)) refs[x.id]?.get(it) else it },
                            x.videoUrl,
                            x.videoStartSeconds,
                            now,
                            now,
                        )
                    catalog.upsert(row)
                    ids[x.id] = row.id
                }
            }
            val routineId = newId()
            val source = file.routine
            dao.upsert(
                RoutineEntity(
                    routineId,
                    routines.uniqueName(source.name),
                    source.description,
                    source.author,
                    source.cycleWeeks,
                    false,
                    null,
                    now,
                    now,
                ),
            )
            source.days.forEachIndexed { position, day ->
                val dayId = newId()
                dao.upsert(RoutineDayEntity(dayId, routineId, position, day.name, day.focus))
                day.exercises.forEachIndexed { index, slot ->
                    dao.upsert(
                        RoutineExerciseEntity(
                            newId(),
                            dayId,
                            ids.getValue(slot.exerciseId),
                            index,
                            slot.sets,
                            slot.reps,
                            slot.repsText,
                            slot.note,
                        ),
                    )
                }
            }
            return routineId
        }

        /**
         * Replaces every user table with the backup. Order: (1) validate and sanitize all media before any write,
         * (2) one Room transaction that clears and inserts, (3) one DataStore edit of name/photo/height/unit/gym only.
         * Onboarding, seeding, theme and membership preferences are left alone.
         */
        suspend fun restoreBackup(r: ReadResult.Backup) {
            withContext(Dispatchers.IO) {
                val written = mutableListOf<File>()
                try {
                    val file = ImportValidator.normalize(r.file)
                    if (ImportValidator.validate(file).isNotEmpty()) throw ImportFailedException(ImportError.INVALID_CONTENT.message)
                    val candidates = mediaRoot.listFiles().orEmpty()
                    val avatar: String?
                    try {
                        val refs = file.exercises.associate { it.id to importMedia(it.imageRefs, r.mediaDir, written) }
                        avatar = importMedia(listOfNotNull(file.profile.photoPath), r.mediaDir, written).values.singleOrNull()
                        db.withTransaction { replaceAll(file, refs) }
                    } catch (failure: Throwable) {
                        written.forEach { it.delete() }
                        throw failure
                    }
                    val p = file.profile
                    try {
                        withContext(NonCancellable) {
                            profile.restoreFields(
                                p.displayName,
                                avatar,
                                p.heightCm,
                                WeightUnit.valueOf(p.unit),
                                p.gymName,
                            )
                        }
                    } catch (failure: CancellationException) {
                        throw failure
                    } catch (failure: Exception) {
                        throw RestoreProfileException(failure)
                    }
                    profile.withPhotoLock {
                        val current = profile.profile.first()
                        val kept =
                            db
                                .exerciseDao()
                                .allExerciseRows()
                                .flatMap { it.imageRefs }
                                .toSet() + listOfNotNull(current.photoPath, current.membershipPhoto)
                        val root = mediaRoot.canonicalFile
                        for (candidate in candidates) {
                            val ref = "media/${candidate.name}"
                            if (ImageUrlPolicy.isLocalPhoto(ref) &&
                                ref !in kept &&
                                candidate.isFile &&
                                candidate.canonicalFile.parentFile == root
                            ) {
                                candidate.delete()
                            }
                        }
                    }
                } finally {
                    discard(r)
                }
            }
        }

        private suspend fun replaceAll(
            file: BackupFile,
            refs: Map<String, Map<String, String>>,
        ) {
            val routineDao = db.routineDao()
            val sessionDao = db.sessionDao()
            sessionDao.deleteAllEntries()
            sessionDao.deleteAllSessions()
            db.weekNoteDao().deleteAll()
            db.cycleDao().deleteAll()
            routineDao.deleteAllRoutineExercises()
            routineDao.deleteAllDays()
            routineDao.deleteAllRoutines()
            db.exerciseDao().deleteAll()
            db.bodyWeightDao().deleteAll()

            file.exercises.forEach { x ->
                db.exerciseDao().upsert(
                    ExerciseEntity(
                        x.id,
                        ExerciseSource.valueOf(x.source),
                        x.libraryId,
                        x.name,
                        x.equipmentNote,
                        x.primaryMuscles,
                        x.secondaryMuscles,
                        x.equipment,
                        x.instructions,
                        x.cues,
                        x.imageRefs.mapNotNull { if (ImportValidator.isMediaRef(it)) refs[x.id]?.get(it) else it },
                        x.videoUrl,
                        x.videoStartSeconds,
                        x.createdAt,
                        x.updatedAt,
                    ),
                )
            }
            file.routines.forEach {
                routineDao.upsert(
                    RoutineEntity(
                        it.id,
                        it.name,
                        it.description,
                        it.author,
                        it.cycleWeeks,
                        it.isActive,
                        it.builtInKey,
                        it.createdAt,
                        it.updatedAt,
                    ),
                )
            }
            file.days.forEach { routineDao.upsert(RoutineDayEntity(it.id, it.routineId, it.position, it.name, it.focus)) }
            file.routineExercises.forEach {
                routineDao.upsert(
                    RoutineExerciseEntity(it.id, it.dayId, it.exerciseId, it.position, it.sets, it.reps, it.repsText, it.note),
                )
            }
            file.cycles.forEach {
                db.cycleDao().upsert(CycleEntity(it.id, it.routineId, it.index, LocalDate.parse(it.startDate), it.weeks, it.endedAt))
            }
            file.sessions.forEach {
                sessionDao.insertSession(
                    SessionEntity(
                        it.id,
                        it.routineId,
                        it.dayId,
                        it.cycleId,
                        LocalDate.parse(it.date),
                        it.startedAt,
                        it.finishedAt,
                        it.note,
                    ),
                )
            }
            file.entries.forEach {
                sessionDao.upsertEntry(
                    SessionEntryEntity(
                        it.id,
                        it.sessionId,
                        it.routineExerciseId,
                        it.exerciseId,
                        it.exerciseNameSnapshot,
                        it.done,
                        it.weightKg,
                        it.weightEntered,
                        WeightKind.valueOf(it.weightKind),
                        it.note,
                    ),
                )
            }
            file.weekNotes.forEach { db.weekNoteDao().upsert(WeekNoteEntity(it.cycleId, it.dayId, it.week, it.text)) }
            file.bodyWeights.forEach { db.bodyWeightDao().upsert(BodyWeightEntity(LocalDate.parse(it.date), it.kg)) }
        }

        /**
         * Re-encodes each staged photo through [ImageSanitizer] into `filesDir/media/<new uuid>.jpg`.
         * Imported bytes are never copied through; a photo that cannot be decoded is simply left out.
         */
        private fun importMedia(
            refs: List<String>,
            mediaDir: File,
            written: MutableList<File>,
        ): Map<String, String> {
            val mapping = HashMap<String, String>()
            val root = mediaDir.canonicalFile
            for (ref in refs.distinct()) {
                if (!ImportValidator.isMediaRef(ref)) continue
                val source = File(mediaDir, ref.removePrefix("media/"))
                if (source.canonicalFile.parentFile != root || !source.isFile) continue
                val name = "${UUID.randomUUID()}.jpg"
                val target = File(mediaRoot, name)
                if (source.inputStream().use { ImageSanitizer.sanitize(it, target) }.isSuccess) {
                    written += target
                    mapping[ref] = "media/$name"
                }
            }
            return mapping
        }

        private fun pruneStale() {
            val cutoff = clock.millis() - ONE_DAY_MS
            importRoot.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.deleteRecursively() }
        }

        private fun newId() = UUID.randomUUID().toString()
    }
