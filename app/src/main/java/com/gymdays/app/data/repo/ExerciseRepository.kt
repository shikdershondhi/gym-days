package com.gymdays.app.data.repo

import androidx.room.withTransaction
import com.gymdays.app.data.db.GymDaysDatabase
import com.gymdays.app.data.db.entities.ExerciseEntity
import com.gymdays.app.data.db.entities.ExerciseSource
import com.gymdays.app.domain.ImageUrlPolicy
import com.gymdays.app.domain.YouTubeLink
import com.gymdays.app.domain.YouTubeLinks
import java.time.Clock
import javax.inject.Inject

class ExerciseRepository
    @Inject
    constructor(
        private val db: GymDaysDatabase,
        private val clock: Clock,
    ) {
        private val dao = db.exerciseDao()

        fun get(id: String) = dao.observe(id)

        suspend fun fromLibrary(libraryId: String): String =
            db.withTransaction {
                dao.fromLibrary(libraryId)?.let { return@withTransaction it.id }
                val row = requireNotNull(db.libraryDao().byId(libraryId))
                val now = clock.millis()
                val item =
                    ExerciseEntity(
                        newId(),
                        ExerciseSource.LIBRARY,
                        row.id,
                        row.name,
                        null,
                        row.primaryMuscles,
                        row.secondaryMuscles,
                        row.equipment,
                        row.instructions,
                        emptyList(),
                        row.images.map(ImageUrlPolicy::freeExerciseDbUrl),
                        null,
                        null,
                        now,
                        now,
                    )
                dao.upsert(item)
                item.id
            }

        suspend fun createCustom(
            name: String,
            cues: List<String>,
            imageRefs: List<String>,
            videoUrl: String?,
        ): String {
            val link = videoUrl?.let { requireNotNull(YouTubeLinks.parse(it)) }
            val now = clock.millis()
            val item =
                ExerciseEntity(
                    newId(),
                    ExerciseSource.CUSTOM,
                    null,
                    name,
                    null,
                    emptyList(),
                    emptyList(),
                    null,
                    emptyList(),
                    cues,
                    imageRefs,
                    link?.canonicalUrl,
                    link?.startSeconds,
                    now,
                    now,
                )
            dao.upsert(item)
            return item.id
        }

        suspend fun setVideo(
            id: String,
            link: YouTubeLink?,
        ) = db.withTransaction {
            update(requireNotNull(dao.byId(id)).copy(videoUrl = link?.canonicalUrl, videoStartSeconds = link?.startSeconds))
        }

        suspend fun update(entity: ExerciseEntity) = dao.upsert(entity.copy(updatedAt = clock.millis()))
    }
