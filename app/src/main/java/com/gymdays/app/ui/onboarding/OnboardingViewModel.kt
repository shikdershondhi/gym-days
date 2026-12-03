package com.gymdays.app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymdays.app.data.library.LibraryRepository
import com.gymdays.app.data.profile.ProfileRepository
import com.gymdays.app.data.repo.RoutineRepository
import com.gymdays.app.data.seed.BuiltInSeeder
import com.gymdays.app.domain.WeightUnit
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel
    @Inject
    constructor(
        private val profiles: ProfileRepository,
        private val seeder: BuiltInSeeder,
        private val library: LibraryRepository,
        routines: RoutineRepository,
    ) : ViewModel() {
        val onboarded = profiles.profile.map { it.onboarded }
        val active = routines.observeActive()
        private val saving = MutableStateFlow(false)
        val busy = saving.asStateFlow()
        private val failed = MutableStateFlow(false)
        val showError = failed.asStateFlow()

        init {
            viewModelScope.launch { if (onboarded.first()) library.ensureLoaded() }
        }

        fun start(
            name: String,
            unit: WeightUnit,
        ) {
            if (!saving.compareAndSet(false, true)) return
            viewModelScope.launch {
                try {
                    failed.value = false
                    seeder.seedIfFirstRun()
                    profiles.update { it.copy(displayName = name, unit = unit, onboarded = true) }
                    launch { library.ensureLoaded() }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed.value = true
                } finally {
                    saving.value = false
                }
            }
        }
    }
