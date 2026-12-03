package com.gymdays.app.ui.library

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.gymdays.app.data.repo.ExerciseRepository
import com.gymdays.app.data.repo.RoutineRepository
import com.gymdays.app.domain.ImageUrlPolicy
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import javax.inject.Inject

@HiltViewModel
class CustomExerciseViewModel
    @Inject
    constructor(
        private val args: SavedStateHandle,
        @ApplicationContext private val context: Context,
        private val exercises: ExerciseRepository,
        private val routines: RoutineRepository,
    ) : ViewModel() {
        private val day = requireNotNull(args.get<String>("dayId"))
        private val message = MutableStateFlow<String?>(null)
        val error = message.asStateFlow()

        val draftPhotos = args.getStateFlow("photos", arrayListOf<String>())

        fun keepPhoto(ref: String) {
            require(ImageUrlPolicy.isLocalPhoto(ref))
            args["photos"] = ArrayList(draftPhotos.value + ref)
        }

        fun removePhoto(ref: String) {
            if (ref in draftPhotos.value && ImageUrlPolicy.isLocalPhoto(ref)) {
                File(context.filesDir, ref).delete()
                args["photos"] = ArrayList(draftPhotos.value - ref)
            }
        }

        override fun onCleared() {
            draftPhotos.value.forEach(::removePhoto)
        }

        suspend fun save(
            name: String,
            cues: String,
            photos: List<String>,
            video: String,
        ): Boolean =
            try {
                routines.addCatalogExercise(day, 3, 12, null) {
                    val cueLines = cues.lines().map(String::trim).filter(String::isNotEmpty)
                    exercises.createCustom(name.trim(), cueLines, photos, video.trim().ifBlank { null })
                }
                args["photos"] = arrayListOf<String>()
                true
            } catch (e: IllegalArgumentException) {
                message.value = e.message ?: "Check the exercise details."
                false
            }
    }
