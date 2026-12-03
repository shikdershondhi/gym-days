package com.gymdays.app.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import coil3.SingletonImageLoader
import com.gymdays.app.data.library.LibraryRepository
import com.gymdays.app.data.library.RefreshResult
import com.gymdays.app.data.profile.ProfileRepository
import com.gymdays.app.data.seed.BuiltInSeeder
import com.gymdays.app.domain.WeightUnit
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val repo: ProfileRepository,
        private val library: LibraryRepository,
        private val seeder: BuiltInSeeder,
        @ApplicationContext private val context: Context,
    ) : ViewModel() {
        val profile = repo.profile

        suspend fun setUnit(unit: WeightUnit) = repo.update { it.copy(unit = unit) }

        suspend fun refresh() =
            when (val result = library.refresh()) {
                is RefreshResult.Updated -> "Updated: ${result.count} exercises"
                is RefreshResult.Failed -> result.reason
            }

        suspend fun addCopy(): String {
            seeder.addFreshCopy()
            return "Routine added"
        }

        suspend fun clearCache() =
            withContext(Dispatchers.IO) {
                SingletonImageLoader.get(context).diskCache?.clear()
                "Image cache cleared"
            }
    }
