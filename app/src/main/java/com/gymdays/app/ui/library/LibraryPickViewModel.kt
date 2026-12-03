package com.gymdays.app.ui.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.gymdays.app.data.db.dao.LibraryDao
import com.gymdays.app.data.library.LibraryRepository
import com.gymdays.app.data.repo.ExerciseRepository
import com.gymdays.app.data.repo.RoutineRepository
import com.gymdays.app.ui.routines.validReps
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import javax.inject.Inject

@OptIn(FlowPreview::class)
@HiltViewModel
class LibraryPickViewModel
    @Inject
    constructor(
        args: SavedStateHandle,
        library: LibraryRepository,
        private val dao: LibraryDao,
        private val exercises: ExerciseRepository,
        private val routines: RoutineRepository,
    ) : ViewModel() {
        val dayId = requireNotNull(args.get<String>("dayId"))
        val query = MutableStateFlow("")
        val muscle = MutableStateFlow<String?>(null)
        val equipment = MutableStateFlow<String?>(null)
        val results = combine(query.debounce(250), muscle, equipment) { q, m, e -> library.search(q, m, e) }

        suspend fun muscles() = dao.distinctMuscles()

        suspend fun equipmentOptions() = dao.distinctEquipment()

        suspend fun add(
            id: String,
            sets: Int,
            reps: String,
        ) {
            require(sets in 1..20 && validReps(reps))
            val number = reps.trim().toIntOrNull()
            routines.addCatalogExercise(dayId, sets, number, reps.trim().takeIf { number == null }) { exercises.fromLibrary(id) }
        }
    }
