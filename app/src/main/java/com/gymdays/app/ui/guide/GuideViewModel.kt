package com.gymdays.app.ui.guide

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.gymdays.app.data.library.LibraryRepository
import com.gymdays.app.data.repo.ExerciseRepository
import com.gymdays.app.domain.ImageUrlPolicy
import com.gymdays.app.domain.YouTubeLink
import com.gymdays.app.domain.YouTubeLinks
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject

data class GuideUi(
    val name: String,
    val equipmentNote: String?,
    val images: List<String>,
    val cues: List<String>,
    val instructions: List<String>,
    val primaryMuscles: List<String>,
    val video: YouTubeLink?,
)

private const val ASSET_IMAGES = "asset://builtin/images/"
private const val MAX_LINK_LENGTH = 2048

/** Bundled assets only; remote images must pass [ImageUrlPolicy]. Everything else is dropped. */
internal fun isDisplayableImage(ref: String): Boolean =
    if (ref.startsWith(ASSET_IMAGES)) {
        val parts = ref.removePrefix(ASSET_IMAGES).split('/')
        parts.all { it.isNotEmpty() && it != "." && it != ".." && '%' !in it && '\\' !in it && !it.any(Char::isISOControl) }
    } else {
        ImageUrlPolicy.isLocalPhoto(ref) || ImageUrlPolicy.isAllowedRemote(ref)
    }

@HiltViewModel
class GuideViewModel
    @Inject
    constructor(
        args: SavedStateHandle,
        private val exercises: ExerciseRepository,
        private val library: LibraryRepository,
    ) : ViewModel() {
        val exerciseId: String = requireNotNull(args.get<String>("exerciseId"))

        val ui: Flow<GuideUi?> =
            exercises.get(exerciseId).map { item ->
                if (item == null) return@map null
                val row = item.libraryId?.let { library.byId(it) }
                GuideUi(
                    item.name,
                    item.equipmentNote,
                    item.imageRefs.filter(::isDisplayableImage),
                    item.cues,
                    item.instructions.ifEmpty { row?.instructions.orEmpty() },
                    item.primaryMuscles.ifEmpty { row?.primaryMuscles.orEmpty() },
                    item.videoUrl?.let(YouTubeLinks::parse)?.let { YouTubeLink(it.videoId, item.videoStartSeconds ?: it.startSeconds) },
                )
            }

        /** Pins the link when it parses as a YouTube link; an invalid one leaves the current video untouched. */
        suspend fun pasteLink(text: String): Boolean {
            val link = text.takeIf { it.length <= MAX_LINK_LENGTH }?.let(YouTubeLinks::parse) ?: return false
            exercises.setVideo(exerciseId, link)
            return true
        }

        suspend fun removeVideo() = exercises.setVideo(exerciseId, null)

        suspend fun searchUrl(): String =
            YouTubeLinks.searchUrl(
                exercises
                    .get(exerciseId)
                    .first()
                    ?.name
                    .orEmpty(),
            )
    }
