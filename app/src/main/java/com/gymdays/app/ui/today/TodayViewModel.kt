package com.gymdays.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymdays.app.data.io.MIN_DATE
import com.gymdays.app.data.repo.HistoryRepository
import com.gymdays.app.data.repo.RoutineRepository
import com.gymdays.app.domain.CycleMath
import com.gymdays.app.domain.DayRef
import com.gymdays.app.domain.NextUp
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class DayCardUi(
    val dayId: String,
    val name: String,
    val focus: String?,
    val exerciseCount: Int,
    val doneThisWeekOn: LocalDate?,
)

data class TodayUi(
    val date: LocalDate,
    val routineName: String? = null,
    val days: List<DayCardUi> = emptyList(),
    val nextUpDayId: String? = null,
    val thisWeek: List<Pair<LocalDate, String>> = emptyList(),
    val cycleOver: Boolean = false,
    val cycleWeeks: Int = 0,
    val routineId: String? = null,
)

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel
    @Inject
    constructor(
        private val routines: RoutineRepository,
        history: HistoryRepository,
        private val clock: Clock,
    ) : ViewModel() {
        val today get() = LocalDate.now(clock)
        private val date = MutableStateFlow(today)
        val ui =
            routines.observeActive().flatMapLatest { active ->
                if (active == null) return@flatMapLatest date.map { TodayUi(it) }
                val routine = active.routine
                combine(
                    date,
                    history.lastDonePerDay(routine.id),
                    history.thisWeek(routine.id),
                    history.cycles(routine.id),
                ) { selected, last, week, cycles ->
                    val cycle = cycles.find { it.endedAt == null }
                    val days =
                        active.days.map { (day, exercises) ->
                            val done =
                                last[day.id]?.takeIf {
                                    cycle != null &&
                                        CycleMath.weekIndex(cycle.startDate, it) == CycleMath.weekIndex(cycle.startDate, today) &&
                                        (it to day.name) in week
                                }
                            DayCardUi(day.id, day.name, day.focus, exercises.size, done)
                        }
                    TodayUi(
                        selected,
                        routine.name,
                        days,
                        NextUp.pick(active.days.map { DayRef(it.day.id, it.day.position) }, last),
                        week,
                        cycle?.let { CycleMath.isOver(it.startDate, it.weeks, today) } == true,
                        cycle?.weeks ?: routine.cycleWeeks,
                        routine.id,
                    )
                }
            }

        fun setDate(value: LocalDate) {
            if (value in MIN_DATE..today) date.value = value
        }

        fun startCycle(id: String) {
            viewModelScope.launch { routines.startNewCycle(id, today) }
        }
    }
