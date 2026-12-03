package com.gymdays.app.ui.profile

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import com.gymdays.app.data.io.ImageSanitizer
import com.gymdays.app.data.profile.ProfileRepository
import com.gymdays.app.domain.ImageUrlPolicy
import com.gymdays.app.domain.WeightUnit
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel
    @Inject
    constructor(
        private val repo: ProfileRepository,
        @ApplicationContext private val context: Context,
        private val clock: Clock,
    ) : ViewModel() {
        val profile = repo.profile
        val weights = repo.bodyWeights()

        suspend fun setUnit(unit: WeightUnit) = repo.update { it.copy(unit = unit) }

        suspend fun save(
            name: String,
            height: String,
            gym: String,
        ): String {
            if (name.isBlank() || name.trim().length > 40) return "Enter a name up to 40 characters"
            val cm = height.trim().toIntOrNull()
            if (height.isNotBlank() && cm !in 50..250) return "Enter a height from 50 to 250 cm"
            if (gym.trim().length > 60) return "Enter a gym name up to 60 characters"
            repo.update { it.copy(displayName = name.trim(), heightCm = cm, gymName = gym.trim().ifEmpty { null }) }
            return "Profile saved"
        }

        suspend fun log(
            text: String,
            unit: WeightUnit,
        ): String {
            val kg =
                text
                    .trim()
                    .replace(',', '.')
                    .toDoubleOrNull()
                    ?.times(if (unit == WeightUnit.KG) 1.0 else 0.45359237)
            if (kg == null || kg !in 20.0..400.0) return if (unit == WeightUnit.KG) "Enter 20 to 400 kg" else "Enter 44.10 to 881.84 lb"
            repo.logBodyWeight(LocalDate.now(clock), kg)
            return "Weight logged"
        }

        suspend fun photo(uri: Uri?) =
            withContext(Dispatchers.IO + NonCancellable) {
                val ref =
                    uri?.let {
                        val path = "media/${UUID.randomUUID()}.jpg"
                        requireNotNull(context.contentResolver.openInputStream(it)).use { stream ->
                            ImageSanitizer.sanitize(stream, File(context.filesDir, path)).getOrThrow()
                        }
                        path
                    }
                var old: String? = null
                try {
                    repo.update {
                        old = it.photoPath
                        it.copy(photoPath = ref)
                    }
                } catch (failure: Throwable) {
                    ref?.let(::deleteLocal)
                    throw failure
                }
                old?.let(::deleteLocal)
            }

        private fun deleteLocal(ref: String) {
            if (!ImageUrlPolicy.isLocalPhoto(ref)) return
            val file = File(context.filesDir, ref)
            val media = File(context.filesDir.canonicalFile, "media")
            if (file.canonicalFile.parentFile == media) file.delete()
        }
    }
