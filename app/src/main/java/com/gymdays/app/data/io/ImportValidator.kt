package com.gymdays.app.data.io

import com.gymdays.app.data.db.entities.ExerciseSource
import com.gymdays.app.data.db.entities.WeightKind
import com.gymdays.app.domain.CycleMath
import com.gymdays.app.domain.ImageUrlPolicy
import com.gymdays.app.domain.WeightUnit
import com.gymdays.app.domain.YouTubeLinks
import java.time.LocalDate

/**
 * Content rules for untrusted `.gymdays` files (spec §7.1). [validate] never throws and never mutates:
 * an empty list means the file may be written to the database after [normalize] has run.
 * [normalize] performs the lenient fixes: invalid videos become null, disallowed image URLs are dropped.
 */
object ImportValidator {
    const val MAX_NAME = 100
    const val MAX_TEXT = 2000
    const val MAX_LIST = 200
    const val MAX_EXERCISES = 500
    const val MAX_IMAGES = 4
    const val MAX_ROWS = 50_000
    const val MAX_PROFILE_NAME = 40
    private const val MAX_ID = 64
    private const val MAX_WEEK_INDEX = 520
    private const val MAX_REPS_TEXT = 30
    private const val MAX_URL = 2000
    private const val MAX_WEIGHT_TEXT = 50
    private const val MAX_WEEKS = 52
    private const val MAX_ERRORS = 20
    private val setsRange = 1..20
    private val repsRange = 1..200
    private val heightRange = 50..300

    /** Every dated value must fall in this window; far-future dates would blow up the history grid (one column per week). */
    private val MIN_DATE = LocalDate.of(2000, 1, 1)
    private val MAX_DATE = LocalDate.of(2100, 12, 31)

    /** Ids end up in navigation routes, so only URL-safe characters are accepted. Every seeded library id satisfies it. */
    private val SAFE_ID = Regex("[A-Za-z0-9_-]{1,$MAX_ID}")

    /** Entry-name shape of an archived photo; the same shape is accepted as an image ref inside the JSON. */
    val MEDIA_REF = Regex("media/[0-9a-f-]{36}\\.(?:jpg|png|webp)")

    fun validate(file: RoutineFile): List<String> {
        val e = Errors()
        val routine = file.routine
        e.id("routine.id", routine.id)
        e.name("routine.name", routine.name)
        e.text("routine.description", routine.description)
        e.name("routine.author", routine.author, required = false)
        e.range("routine.cycleWeeks", routine.cycleWeeks, 1..MAX_WEEKS)
        e.size("routine.days", routine.days.size, MAX_LIST)
        e.size("exercises", file.exercises.size, MAX_EXERCISES)
        val exerciseIds = file.exercises.map { it.id }.toSet()
        e.unique("exercise ids", file.exercises.map { it.id })
        file.exercises.forEachIndexed { i, x ->
            e.exercise(
                "exercises[$i]",
                x.id,
                x.source,
                x.libraryId,
                x.name,
                x.equipmentNote,
                x.equipment,
                Lists(x.primaryMuscles, x.secondaryMuscles, x.instructions, x.cues, x.imageRefs),
            )
        }
        e.unique("day ids", routine.days.map { it.id })
        routine.days.forEachIndexed { i, day ->
            e.id("days[$i].id", day.id)
            e.name("days[$i].name", day.name)
            e.name("days[$i].focus", day.focus, required = false)
            e.size("days[$i].exercises", day.exercises.size, MAX_LIST)
            day.exercises.forEachIndexed { j, slot ->
                e.slot("days[$i].exercises[$j]", slot.sets, slot.reps, slot.repsText, slot.note)
                if (slot.exerciseId !in exerciseIds) e.add("days[$i].exercises[$j] references an unknown exercise")
            }
        }
        return e.list
    }

    @Suppress("CyclomaticComplexMethod", "LongMethod")
    fun validate(file: BackupFile): List<String> {
        val e = Errors()
        listOf(
            "bodyWeights" to file.bodyWeights.size,
            "routines" to file.routines.size,
            "days" to file.days.size,
            "routineExercises" to file.routineExercises.size,
            "cycles" to file.cycles.size,
            "sessions" to file.sessions.size,
            "entries" to file.entries.size,
            "weekNotes" to file.weekNotes.size,
        ).forEach { (label, size) -> e.size(label, size, MAX_ROWS) }
        e.size("exercises", file.exercises.size, MAX_EXERCISES)
        e.profile(file.profile)

        e.unique("bodyWeights dates", file.bodyWeights.map { it.date })
        file.bodyWeights.forEachIndexed { i, w ->
            e.date("bodyWeights[$i].date", w.date)
            e.weight("bodyWeights[$i].kg", w.kg)
        }

        e.unique("exercise ids", file.exercises.map { it.id })
        file.exercises.forEachIndexed { i, x ->
            e.exercise(
                "exercises[$i]",
                x.id,
                x.source,
                x.libraryId,
                x.name,
                x.equipmentNote,
                x.equipment,
                Lists(x.primaryMuscles, x.secondaryMuscles, x.instructions, x.cues, x.imageRefs),
            )
            e.millis("exercises[$i].createdAt", x.createdAt)
            e.millis("exercises[$i].updatedAt", x.updatedAt)
        }

        e.unique("routine ids", file.routines.map { it.id })
        if (file.routines.count { it.isActive } > 1) e.add("more than one active routine")
        file.routines.forEachIndexed { i, r ->
            e.id("routines[$i].id", r.id)
            e.name("routines[$i].name", r.name)
            e.text("routines[$i].description", r.description)
            e.name("routines[$i].author", r.author, required = false)
            e.range("routines[$i].cycleWeeks", r.cycleWeeks, 1..MAX_WEEKS)
            e.name("routines[$i].builtInKey", r.builtInKey, required = false)
            e.millis("routines[$i].createdAt", r.createdAt)
            e.millis("routines[$i].updatedAt", r.updatedAt)
        }
        val routineIds = file.routines.map { it.id }.toSet()

        e.unique("day ids", file.days.map { it.id })
        file.days.forEachIndexed { i, d ->
            e.id("days[$i].id", d.id)
            e.name("days[$i].name", d.name)
            e.name("days[$i].focus", d.focus, required = false)
            e.range("days[$i].position", d.position, 0..MAX_ROWS)
            if (d.routineId !in routineIds) e.add("days[$i] references an unknown routine")
        }
        val dayRoutine = file.days.associate { it.id to it.routineId }

        e.unique("routineExercise ids", file.routineExercises.map { it.id })
        val exerciseIds = file.exercises.map { it.id }.toSet()
        file.routineExercises.forEachIndexed { i, s ->
            e.id("routineExercises[$i].id", s.id)
            e.slot("routineExercises[$i]", s.sets, s.reps, s.repsText, s.note)
            e.range("routineExercises[$i].position", s.position, 0..MAX_ROWS)
            if (s.dayId !in dayRoutine) e.add("routineExercises[$i] references an unknown day")
            if (s.exerciseId !in exerciseIds) e.add("routineExercises[$i] references an unknown exercise")
        }
        val slotIds = file.routineExercises.map { it.id }.toSet()

        e.unique("cycle ids", file.cycles.map { it.id })
        file.cycles.forEachIndexed { i, c ->
            e.id("cycles[$i].id", c.id)
            e.range("cycles[$i].index", c.index, 1..MAX_ROWS)
            e.range("cycles[$i].weeks", c.weeks, 1..MAX_WEEKS)
            e.date("cycles[$i].startDate", c.startDate)
            c.endedAt?.let { e.millis("cycles[$i].endedAt", it) }
            if (c.routineId !in routineIds) e.add("cycles[$i] references an unknown routine")
        }
        val cycleRoutine = file.cycles.associate { it.id to it.routineId }
        val cycleStart = file.cycles.associate { it.id to Errors.parseDate(it.startDate) }

        e.unique("session ids", file.sessions.map { it.id })
        e.unique("session day/date pairs", file.sessions.map { it.dayId to it.date })
        file.sessions.forEachIndexed { i, s ->
            e.id("sessions[$i].id", s.id)
            e.date("sessions[$i].date", s.date)
            e.millis("sessions[$i].startedAt", s.startedAt)
            s.finishedAt?.let { e.millis("sessions[$i].finishedAt", it) }
            e.text("sessions[$i].note", s.note)
            if (s.routineId !in routineIds) e.add("sessions[$i] references an unknown routine")
            if (dayRoutine[s.dayId] != s.routineId) e.add("sessions[$i] day does not belong to its routine")
            if (cycleRoutine[s.cycleId] != s.routineId) e.add("sessions[$i] cycle does not belong to its routine")
            if (s.finishedAt != null && s.finishedAt < s.startedAt) e.add("sessions[$i] finishes before it starts")
            val start = cycleStart[s.cycleId]
            val date = Errors.parseDate(s.date)
            if (start != null && date != null) {
                if (date < start) {
                    e.add("sessions[$i] is dated before its cycle starts")
                } else if (CycleMath.weekIndex(start, date) > MAX_WEEK_INDEX) {
                    e.add("sessions[$i] is too far after its cycle starts")
                }
            }
        }
        val sessionIds = file.sessions.map { it.id }.toSet()

        e.unique("entry ids", file.entries.map { it.id })
        file.entries.forEachIndexed { i, x ->
            e.id("entries[$i].id", x.id)
            e.id("entries[$i].exerciseId", x.exerciseId)
            e.name("entries[$i].exerciseNameSnapshot", x.exerciseNameSnapshot, required = false)
            e.text("entries[$i].note", x.note)
            e.text("entries[$i].weightEntered", x.weightEntered, MAX_WEIGHT_TEXT)
            x.weightKg?.let { e.weight("entries[$i].weightKg", it) }
            if (WeightKind.entries.none { it.name == x.weightKind }) e.add("entries[$i].weightKind is not recognised")
            if (x.exerciseId !in exerciseIds) e.add("entries[$i] references an unknown exercise")
            if (x.sessionId !in sessionIds) e.add("entries[$i] references an unknown session")
            if (x.routineExerciseId != null && x.routineExerciseId !in slotIds) e.add("entries[$i] references an unknown slot")
        }

        e.unique("week note keys", file.weekNotes.map { Triple(it.cycleId, it.dayId, it.week) })
        file.weekNotes.forEachIndexed { i, n ->
            // dayId "" is the cycle-level note the History screen writes (HistoryRepository.setWeekNote); only real day ids are checked.
            if (n.dayId.isNotEmpty()) {
                e.id("weekNotes[$i].dayId", n.dayId)
                if (n.dayId !in dayRoutine) e.add("weekNotes[$i] references an unknown day")
            }
            // Weeks are 1-based like GridBuilder; notes may sit on columns past the cycle length (the grid grows with sessions).
            e.range("weekNotes[$i].week", n.week, 1..MAX_WEEK_INDEX)
            e.text("weekNotes[$i].text", n.text)
            if (n.cycleId !in cycleRoutine) e.add("weekNotes[$i] references an unknown cycle")
        }
        return e.list
    }

    fun validate(manifest: Manifest): List<String> {
        val e = Errors()
        e.name("manifest.appVersion", manifest.appVersion, required = false)
        e.name("manifest.createdAt", manifest.createdAt, required = false)
        e.name("manifest.author", manifest.author, required = false)
        return e.list
    }

    fun normalize(file: RoutineFile): RoutineFile = file.copy(exercises = file.exercises.map { it.normalized() })

    fun normalize(file: BackupFile): BackupFile = file.copy(exercises = file.exercises.map { it.normalized() })

    /** Local-photo ref in the form the archive stores it (`media/<uuid>.jpg|png|webp`). */
    fun isMediaRef(ref: String) = MEDIA_REF.matches(ref)

    private fun normalRefs(refs: List<String>) =
        refs
            .filter { it.length <= MAX_URL && (isMediaRef(it) || ImageUrlPolicy.isAllowedRemote(it)) }
            .distinct()
            .take(MAX_IMAGES)

    private fun normalVideo(raw: String?) = raw?.takeIf { it.length <= MAX_URL }?.let(YouTubeLinks::parse)

    private fun ExerciseDto.normalized(): ExerciseDto {
        val link = normalVideo(videoUrl)
        return copy(imageRefs = normalRefs(imageRefs), videoUrl = link?.canonicalUrl, videoStartSeconds = link?.startSeconds)
    }

    private fun BackupExerciseDto.normalized(): BackupExerciseDto {
        val link = normalVideo(videoUrl)
        return copy(imageRefs = normalRefs(imageRefs), videoUrl = link?.canonicalUrl, videoStartSeconds = link?.startSeconds)
    }

    private class Lists(
        val primary: List<String>,
        val secondary: List<String>,
        val instructions: List<String>,
        val cues: List<String>,
        val imageRefs: List<String>,
    )

    private class Errors {
        val list = mutableListOf<String>()

        fun add(message: String) {
            if (list.size < MAX_ERRORS) list += message
        }

        fun id(
            label: String,
            value: String,
        ) {
            if (!SAFE_ID.matches(value)) add("$label is missing, too long or has unsafe characters")
        }

        fun name(
            label: String,
            value: String?,
            required: Boolean = true,
        ) {
            if (value == null) {
                if (required) add("$label is missing")
            } else if ((required && value.isBlank()) || value.length > MAX_NAME) {
                add("$label is empty or too long")
            }
        }

        fun text(
            label: String,
            value: String?,
            max: Int = MAX_TEXT,
        ) {
            if (value != null && value.length > max) add("$label is too long")
        }

        fun range(
            label: String,
            value: Int?,
            range: IntRange,
        ) {
            if (value != null && value !in range) add("$label is out of range")
        }

        fun size(
            label: String,
            size: Int,
            max: Int,
        ) {
            if (size > max) add("$label has too many items")
        }

        fun unique(
            label: String,
            values: List<Any>,
        ) {
            if (values.toSet().size != values.size) add("$label are not unique")
        }

        fun date(
            label: String,
            value: String,
        ) {
            if (parseDate(value) == null) add("$label is not a date between 2000 and 2100")
        }

        companion object {
            /** The parsed date, or null when it is malformed or outside [MIN_DATE]..[MAX_DATE]. */
            fun parseDate(value: String): LocalDate? =
                value
                    .takeIf { it.length <= MAX_NAME }
                    ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    ?.takeIf { it in MIN_DATE..MAX_DATE }
        }

        fun weight(
            label: String,
            value: Double,
        ) {
            if (!(value >= 0.0 && value <= 1000.0)) add("$label is out of range")
        }

        fun millis(
            label: String,
            value: Long,
        ) {
            if (value < 0) add("$label is negative")
        }

        fun slot(
            label: String,
            sets: Int,
            reps: Int?,
            repsText: String?,
            note: String?,
        ) {
            range("$label.sets", sets, setsRange)
            range("$label.reps", reps, repsRange)
            text("$label.repsText", repsText, MAX_REPS_TEXT)
            text("$label.note", note)
        }

        fun profile(profile: ProfileDto) {
            text("profile.displayName", profile.displayName, MAX_PROFILE_NAME)
            text("profile.gymName", profile.gymName, MAX_NAME)
            val height = profile.heightCm
            if (height != null && height !in heightRange) add("profile.heightCm is out of range")
            if (WeightUnit.entries.none { it.name == profile.unit }) add("profile.unit is not recognised")
            val photo = profile.photoPath
            if (photo != null && !ImageUrlPolicy.isLocalPhoto(photo)) add("profile.photoPath is not a local photo")
        }

        @Suppress("LongParameterList")
        fun exercise(
            label: String,
            id: String,
            source: String,
            libraryId: String?,
            name: String,
            equipmentNote: String?,
            equipment: String?,
            lists: Lists,
        ) {
            id("$label.id", id)
            if (ExerciseSource.entries.none { it.name == source }) add("$label.source is not recognised")
            if (libraryId != null && !SAFE_ID.matches(libraryId)) add("$label.libraryId is invalid")
            name("$label.name", name)
            text("$label.equipmentNote", equipmentNote)
            name("$label.equipment", equipment, required = false)
            listOf(
                "primaryMuscles" to lists.primary,
                "secondaryMuscles" to lists.secondary,
            ).forEach { (field, items) ->
                size("$label.$field", items.size, MAX_LIST)
                if (items.any { it.length > MAX_NAME }) add("$label.$field has an item that is too long")
            }
            listOf("instructions" to lists.instructions, "cues" to lists.cues).forEach { (field, items) ->
                size("$label.$field", items.size, MAX_LIST)
                if (items.any { it.length > MAX_TEXT }) add("$label.$field has an item that is too long")
            }
            size("$label.imageRefs", lists.imageRefs.size, MAX_LIST)
        }
    }
}
