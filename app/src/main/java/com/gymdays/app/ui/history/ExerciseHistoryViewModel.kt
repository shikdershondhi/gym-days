package com.gymdays.app.ui.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.gymdays.app.data.db.dao.EntryWithDate
import com.gymdays.app.data.db.entities.WeightKind
import com.gymdays.app.data.profile.ProfileRepository
import com.gymdays.app.data.repo.ExerciseRepository
import com.gymdays.app.data.repo.HistoryRepository
import com.gymdays.app.domain.Weight
import com.gymdays.app.domain.WeightUnit
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject

data class TrendPoint(
    val date: LocalDate,
    val kg: Double,
    val kind: WeightKind,
)

data class ExerciseHistoryUi(
    val name: String,
    val points: List<TrendPoint>,
    val rows: List<EntryWithDate>,
    val lowerIsBetter: Boolean,
    val unit: WeightUnit = WeightUnit.KG,
) {
    val hasTrend get() = points.size >= 2
}

/** An entry the user actually interacted with. Untouched rows only carry a prefilled weight and would draw false flat points. */
private val EntryWithDate.touched get() = Weight.isTouched(entry.done, entry.weightEntered)

@HiltViewModel
class ExerciseHistoryViewModel
    @Inject
    constructor(
        args: SavedStateHandle,
        exercises: ExerciseRepository,
        history: HistoryRepository,
        profile: ProfileRepository,
    ) : ViewModel() {
        private val exerciseId: String = requireNotNull(args.get<String>("exerciseId"))

        val ui: Flow<ExerciseHistoryUi?> =
            combine(
                exercises.get(exerciseId),
                history.exerciseHistory(exerciseId),
                profile.profile.map { it.unit },
            ) { exercise, entries, unit ->
                if (exercise == null) return@combine null
                val points =
                    entries
                        .asReversed()
                        .filter {
                            it.touched &&
                                it.entry.weightKg != null &&
                                it.entry.weightKind in setOf(WeightKind.LOAD, WeightKind.ASSIST)
                        }.map { TrendPoint(it.date, requireNotNull(it.entry.weightKg), it.entry.weightKind) }
                ExerciseHistoryUi(
                    exercise.name,
                    points,
                    entries.filter { it.touched || !it.entry.note.isNullOrBlank() },
                    points.count { it.kind == WeightKind.ASSIST } * 2 > points.size,
                    unit,
                )
            }
    }
