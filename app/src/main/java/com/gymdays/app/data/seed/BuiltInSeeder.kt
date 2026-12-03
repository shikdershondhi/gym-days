package com.gymdays.app.data.seed

import androidx.room.withTransaction
import com.gymdays.app.data.db.GymDaysDatabase
import com.gymdays.app.data.db.entities.ExerciseEntity
import com.gymdays.app.data.db.entities.ExerciseSource
import com.gymdays.app.data.db.entities.RoutineDayEntity
import com.gymdays.app.data.db.entities.RoutineEntity
import com.gymdays.app.data.db.entities.RoutineExerciseEntity
import com.gymdays.app.domain.YouTubeLinks
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject

class BuiltInSeeder
    @Inject
    constructor(
        private val db: GymDaysDatabase,
        private val assets: AssetReader,
        private val flag: SeedFlagStore,
    ) {
        private val key = "xtreme-2-month"

        suspend fun seedIfFirstRun(): Boolean {
            if (flag.isSeeded()) return false
            val inserted =
                db.withTransaction {
                    if (db
                            .routineDao()
                            .observeRoutines()
                            .first()
                            .any { it.builtInKey == key }
                    ) {
                        false
                    } else {
                        insertCopy()
                        true
                    }
                }
            flag.markSeeded()
            return inserted
        }

        suspend fun addFreshCopy(): String = db.withTransaction { insertCopy() }

        private suspend fun insertCopy(): String {
            val routineId = uuid()
            val dao = db.routineDao()
            val now = System.currentTimeMillis()
            val description =
                "The sheet lists 12 reps for one-arm rows and 20 for walking lunges. " +
                    "Confirm with your trainer how those reps are counted across sides."
            val seed = assets.open("builtin/$key.json").bufferedReader().use { Json.decodeFromString<SeedJson>(it.readText()) }
            dao.upsert(
                RoutineEntity(routineId, "X-Treme 2-Month", description, null, 8, dao.observeRoutines().first().isEmpty(), key, now, now),
            )
            seed.days.forEachIndexed { position, day ->
                val dayId = uuid()
                dao.upsert(RoutineDayEntity(dayId, routineId, position, day.name, day.focus))
                day.exercises.forEachIndexed { index, item ->
                    val exerciseId = catalogExerciseId(item, now)
                    dao.upsert(RoutineExerciseEntity(uuid(), dayId, exerciseId, index, item.sets, item.reps, null, null))
                }
            }
            return routineId
        }

        private suspend fun catalogExerciseId(
            item: SeedExercise,
            now: Long,
        ): String {
            val catalog = db.exerciseDao()
            val existing = if (item.libraryId != null) catalog.fromLibrary(item.libraryId) else catalog.builtInByName(item.name)
            if (existing != null) return existing.id
            val exerciseId = uuid()
            val link = requireNotNull(YouTubeLinks.parse(item.videoUrl))
            catalog.upsert(
                ExerciseEntity(
                    exerciseId,
                    ExerciseSource.BUILTIN,
                    item.libraryId,
                    item.name,
                    item.equipmentNote,
                    item.primaryMuscles,
                    item.secondaryMuscles,
                    item.equipment,
                    item.instructions,
                    item.cues,
                    listOf(0, 1).map { "asset://builtin/images/${item.key}/$it.jpg" },
                    link.canonicalUrl,
                    link.startSeconds,
                    now,
                    now,
                ),
            )
            return exerciseId
        }

        private fun uuid() = UUID.randomUUID().toString()
    }
