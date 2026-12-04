package com.gymdays.app.data.io

import com.gymdays.app.data.db.entities.BodyWeightEntity
import com.gymdays.app.data.db.entities.CycleEntity
import com.gymdays.app.data.db.entities.ExerciseEntity
import com.gymdays.app.data.db.entities.RoutineDayEntity
import com.gymdays.app.data.db.entities.RoutineEntity
import com.gymdays.app.data.db.entities.RoutineExerciseEntity
import com.gymdays.app.data.db.entities.SessionEntity
import com.gymdays.app.data.db.entities.SessionEntryEntity
import com.gymdays.app.data.db.entities.WeekNoteEntity
import com.gymdays.app.data.profile.Profile
import kotlinx.serialization.Serializable

const val FORMAT = "gymdays"
const val FORMAT_VERSION = 1

@Suppress("ktlint:standard:enum-entry-name-case")
@Serializable
enum class Kind { routine, backup }

@Serializable data class Manifest(
    val format: String,
    val formatVersion: Int,
    val kind: Kind,
    val appVersion: String,
    val createdAt: String,
    val author: String? = null,
)

@Serializable data class RoutineExerciseDto(
    val exerciseId: String,
    val sets: Int,
    val reps: Int? = null,
    val repsText: String? = null,
    val note: String? = null,
)

@Serializable data class DayDto(
    val id: String,
    val name: String,
    val focus: String? = null,
    val exercises: List<RoutineExerciseDto>,
)

@Serializable data class RoutineDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val author: String? = null,
    val cycleWeeks: Int,
    val days: List<DayDto>,
)

@Serializable data class RoutineFile(
    val routine: RoutineDto,
    val exercises: List<ExerciseDto>,
)

@Serializable data class BodyWeightDto(
    val date: String,
    val kg: Double,
)

internal fun BodyWeightEntity.toBodyWeightDto() =
    BodyWeightDto(
        date.toString(),
        kg,
    )

@Serializable data class BackupExerciseDto(
    val id: String,
    val source: String,
    val libraryId: String? = null,
    val name: String,
    val equipmentNote: String? = null,
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String>,
    val equipment: String? = null,
    val instructions: List<String>,
    val cues: List<String>,
    val imageRefs: List<String>,
    val videoUrl: String? = null,
    val videoStartSeconds: Int? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

internal fun ExerciseEntity.toBackupExerciseDto() =
    BackupExerciseDto(
        id,
        source.name,
        libraryId,
        name,
        equipmentNote,
        primaryMuscles,
        secondaryMuscles,
        equipment,
        instructions,
        cues,
        imageRefs,
        videoUrl,
        videoStartSeconds,
        createdAt,
        updatedAt,
    )

@Serializable data class ExerciseDto(
    val id: String,
    val source: String,
    val libraryId: String? = null,
    val name: String,
    val equipmentNote: String? = null,
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String>,
    val equipment: String? = null,
    val instructions: List<String>,
    val cues: List<String>,
    val imageRefs: List<String>,
    val videoUrl: String? = null,
    val videoStartSeconds: Int? = null,
)

internal fun ExerciseEntity.toExerciseDto() =
    ExerciseDto(
        id,
        source.name,
        libraryId,
        name,
        equipmentNote,
        primaryMuscles,
        secondaryMuscles,
        equipment,
        instructions,
        cues,
        imageRefs,
        videoUrl,
        videoStartSeconds,
    )

@Serializable data class BackupRoutineDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val author: String? = null,
    val cycleWeeks: Int,
    val isActive: Boolean,
    val builtInKey: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

internal fun RoutineEntity.toBackupRoutineDto() =
    BackupRoutineDto(
        id,
        name,
        description,
        author,
        cycleWeeks,
        isActive,
        builtInKey,
        createdAt,
        updatedAt,
    )

@Serializable data class RoutineDayDto(
    val id: String,
    val routineId: String,
    val position: Int,
    val name: String,
    val focus: String? = null,
)

internal fun RoutineDayEntity.toRoutineDayDto() =
    RoutineDayDto(
        id,
        routineId,
        position,
        name,
        focus,
    )

@Serializable data class BackupRoutineExerciseDto(
    val id: String,
    val dayId: String,
    val exerciseId: String,
    val position: Int,
    val sets: Int,
    val reps: Int? = null,
    val repsText: String? = null,
    val note: String? = null,
)

internal fun RoutineExerciseEntity.toBackupRoutineExerciseDto() =
    BackupRoutineExerciseDto(
        id,
        dayId,
        exerciseId,
        position,
        sets,
        reps,
        repsText,
        note,
    )

@Serializable data class CycleDto(
    val id: String,
    val routineId: String,
    val index: Int,
    val startDate: String,
    val weeks: Int,
    val endedAt: Long? = null,
)

internal fun CycleEntity.toCycleDto() =
    CycleDto(
        id,
        routineId,
        index,
        startDate.toString(),
        weeks,
        endedAt,
    )

@Serializable data class SessionDto(
    val id: String,
    val routineId: String,
    val dayId: String,
    val cycleId: String,
    val date: String,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val note: String? = null,
)

internal fun SessionEntity.toSessionDto() =
    SessionDto(
        id,
        routineId,
        dayId,
        cycleId,
        date.toString(),
        startedAt,
        finishedAt,
        note,
    )

@Serializable data class SessionEntryDto(
    val id: String,
    val sessionId: String,
    val routineExerciseId: String? = null,
    val exerciseId: String,
    val exerciseNameSnapshot: String,
    val done: Boolean,
    val weightKg: Double? = null,
    val weightEntered: String? = null,
    val weightKind: String,
    val note: String? = null,
)

internal fun SessionEntryEntity.toSessionEntryDto() =
    SessionEntryDto(
        id,
        sessionId,
        routineExerciseId,
        exerciseId,
        exerciseNameSnapshot,
        done,
        weightKg,
        weightEntered,
        weightKind.name,
        note,
    )

@Serializable data class WeekNoteDto(
    val cycleId: String,
    val dayId: String,
    val week: Int,
    val text: String,
)

internal fun WeekNoteEntity.toWeekNoteDto() =
    WeekNoteDto(
        cycleId,
        dayId,
        week,
        text,
    )

@Serializable data class ProfileDto(
    val displayName: String,
    val photoPath: String? = null,
    val heightCm: Int? = null,
    val unit: String,
    val gymName: String? = null,
    val onboarded: Boolean,
)

internal fun Profile.toProfileDto() =
    ProfileDto(
        displayName,
        photoPath,
        heightCm,
        unit.name,
        gymName,
        onboarded,
    )

@Serializable data class BackupFile(
    val bodyWeights: List<BodyWeightDto>,
    val exercises: List<BackupExerciseDto>,
    val routines: List<BackupRoutineDto>,
    val days: List<RoutineDayDto>,
    val routineExercises: List<BackupRoutineExerciseDto>,
    val cycles: List<CycleDto>,
    val sessions: List<SessionDto>,
    val entries: List<SessionEntryDto>,
    val weekNotes: List<WeekNoteDto>,
    val profile: ProfileDto,
)
