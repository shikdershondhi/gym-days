package com.gymdays.app.ui.routines

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.gymdays.app.data.io.MAX_NAME
import com.gymdays.app.data.io.MIN_DATE
import com.gymdays.app.data.repo.RoutineRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class DayDeletion(
    val id: String,
    val sessions: Int,
)

@HiltViewModel
class RoutineEditorViewModel
    @Inject
    constructor(
        state: SavedStateHandle,
        private val repo: RoutineRepository,
        private val clock: Clock,
    ) : ViewModel() {
        private val id = checkNotNull(state.get<String>("id"))
        val routine = repo.observe(id)
        val today get() = LocalDate.now(clock)
        private val deletion = MutableStateFlow<DayDeletion?>(null)
        val pendingDayDelete = deletion.asStateFlow()

        suspend fun requestDayDelete(day: String) {
            deletion.value = DayDeletion(day, repo.sessionCountForDay(day))
        }

        fun cancelDayDelete() {
            deletion.value = null
        }

        suspend fun confirmDayDelete() {
            val day = deletion.value ?: return
            cancelDayDelete()
            repo.deleteDay(day.id)
        }

        suspend fun rename(name: String) {
            if (name.isNotBlank() && name.length <= MAX_NAME) repo.rename(id, name.trim())
        }

        suspend fun cycleWeeks(weeks: Int) {
            if (weeks in 1..52) repo.setCycleWeeks(id, weeks)
        }

        suspend fun startCycle(date: LocalDate) {
            if (date in MIN_DATE..today) repo.startNewCycle(id, date)
        }

        suspend fun addDay(name: String) {
            if (name.isNotBlank()) repo.addDay(id, name.trim())
        }

        suspend fun editDay(
            day: String,
            name: String,
            focus: String,
        ) {
            if (name.isNotBlank()) repo.updateDay(day, name.trim(), focus.ifBlank { null })
        }

        suspend fun moveExercise(
            slot: String,
            index: Int,
        ) = repo.moveExercise(slot, index)

        suspend fun removeExercise(slot: String) = repo.removeExercise(slot)

        suspend fun updateExercise(
            slot: String,
            sets: Int,
            reps: String,
            note: String,
        ): Boolean {
            if (sets !in 1..20 || !validReps(reps)) return false
            val number = reps.trim().toIntOrNull()
            repo.updateRoutineExercise(slot, sets, number, reps.trim().takeIf { number == null }, note.ifBlank { null })
            return true
        }
    }

internal fun validReps(value: String): Boolean {
    val reps = value.trim()
    return reps.isNotEmpty() &&
        reps.length <= 30 &&
        (!reps.matches(Regex("[+-]?[0-9]+")) || reps.toIntOrNull() in 1..200)
}
