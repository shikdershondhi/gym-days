package com.gymdays.app.data.repo

import androidx.room.withTransaction
import com.gymdays.app.data.db.GymDaysDatabase
import com.gymdays.app.data.db.entities.ExerciseEntity
import com.gymdays.app.data.db.entities.ExerciseSource
import com.gymdays.app.data.io.MAX_IMAGES
import com.gymdays.app.data.io.MAX_LIST
import com.gymdays.app.data.io.MAX_NAME
import com.gymdays.app.data.io.MAX_TEXT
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
            require(name.isNotBlank()) { "Enter a name of up to 100 characters." }
            require(cues.joinToString("\n").length <= MAX_TEXT) { "Limit cues to 2000 characters." }
            require(
                imageRefs.size <= MAX_IMAGES && imageRefs.all { ImageUrlPolicy.isLocalPhoto(it) || ImageUrlPolicy.isAllowedRemote(it) },
            ) {
                "Choose up to four supported photos."
            }
            val link = videoUrl?.let { requireNotNull(YouTubeLinks.parse(it)) { "Enter a valid YouTube link." } }
            val now = clock.millis()
            val item =
                ExerciseEntity(
                    newId(),
                    ExerciseSource.CUSTOM,
                    null,
                    name.take(MAX_NAME),
                    null,
                    emptyList(),
                    emptyList(),
                    null,
                    emptyList(),
                    cues.take(MAX_LIST),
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

        suspend fun update(entity: ExerciseEntity) = dao.upsert(entity.copy(name = entity.name.take(MAX_NAME), updatedAt = clock.millis()))
    }
