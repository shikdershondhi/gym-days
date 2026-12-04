package com.gymdays.app.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import coil3.SingletonImageLoader
import com.gymdays.app.data.library.LibraryRepository
import com.gymdays.app.data.library.RefreshResult
import com.gymdays.app.data.profile.ProfileRepository
import com.gymdays.app.data.seed.BuiltInSeeder
import com.gymdays.app.domain.ThemeMode
import com.gymdays.app.domain.WeightUnit
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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
        val themeMode = repo.themeMode
        private val running = MutableStateFlow(false)
        val busy = running.asStateFlow()
        private var copiesAdded = 0

        private suspend fun runAction(action: suspend () -> String): String? {
            if (!running.compareAndSet(false, true)) return null
            return try {
                action()
            } finally {
                running.value = false
            }
        }

        suspend fun setUnit(unit: WeightUnit) = repo.update { it.copy(unit = unit) }

        suspend fun setThemeMode(mode: ThemeMode) = repo.setThemeMode(mode)

        suspend fun refresh() =
            runAction {
                when (val result = library.refresh()) {
                    is RefreshResult.Updated -> "Updated: ${result.count} exercises"
                    is RefreshResult.Failed -> result.reason
                }
            }

        suspend fun addCopy() =
            runAction {
                seeder.addFreshCopy()
                copiesAdded++
                "X-Treme 2-Month added (copies added this visit: $copiesAdded)"
            }

        suspend fun clearCache() =
            runAction {
                withContext(Dispatchers.IO) {
                    SingletonImageLoader.get(context).diskCache?.clear()
                    "Image cache cleared"
                }
            }
    }
