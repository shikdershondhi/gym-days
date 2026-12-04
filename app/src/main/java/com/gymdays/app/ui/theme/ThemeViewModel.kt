package com.gymdays.app.ui.theme

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymdays.app.data.profile.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class ThemeViewModel
    @Inject
    constructor(
        repo: ProfileRepository,
    ) : ViewModel() {
        val mode = repo.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    }
