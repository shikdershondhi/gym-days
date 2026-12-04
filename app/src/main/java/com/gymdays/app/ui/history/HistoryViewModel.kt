package com.gymdays.app.ui.history

import androidx.lifecycle.ViewModel
import com.gymdays.app.data.db.entities.CycleEntity
import com.gymdays.app.data.db.entities.WeightKind
import com.gymdays.app.data.profile.ProfileRepository
import com.gymdays.app.data.repo.DayWithExercises
import com.gymdays.app.data.repo.HistoryRepository
import com.gymdays.app.data.repo.RoutineRepository
import com.gymdays.app.domain.CycleMath
import com.gymdays.app.domain.Grid
import com.gymdays.app.domain.GridCell
import com.gymdays.app.domain.Weight
import com.gymdays.app.domain.WeightUnit
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

data class DayTab(
    val id: String,
    val name: String,
)

data class CycleOption(
    val id: String,
    val label: String,
)

data class MonthSpan(
    val label: String,
    val startWeek: Int,
    val weeks: Int,
)

/** One logged cell. [date] and the owning day identify the session; [others] counts extra sessions in the same week. */
data class GridCellUi(
    val text: String,
    val date: LocalDate,
    val sessionId: String,
    val others: Int,
)

data class GridRowUi(
    val exerciseId: String,
    val name: String,
    val prescription: String,
    val cells: List<GridCellUi?>,
)

data class SessionRowUi(
    val sessionId: String,
    val dayId: String,
    val dayName: String,
    val date: LocalDate,
    val doneCount: Int,
    val cycleId: String,
    val cycleIndex: Int,
    val cycleWeek: Int,
)

data class HistoryUi(
    val dayTabs: List<DayTab> = emptyList(),
    val selectedDayId: String? = null,
    val cycles: List<CycleOption> = emptyList(),
    val selectedCycleId: String? = null,
    val grid: Grid? = null,
    val rows: List<GridRowUi> = emptyList(),
    val weekNotes: Map<Int, String> = emptyMap(),
    val months: List<MonthSpan> = emptyList(),
    val dates: List<String> = emptyList(),
    val sessions: List<SessionRowUi> = emptyList(),
    /** True when the selected day has nothing logged in the selected cycle (drives the hint). */
    val isEmpty: Boolean = true,
)

private const val WEEKS_PER_MONTH = 4
private val cycleDate = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel
    @Inject
    constructor(
        private val routines: RoutineRepository,
        private val history: HistoryRepository,
        profile: ProfileRepository,
    ) : ViewModel() {
        private val selectedDay = MutableStateFlow<String?>(null)
        private val selectedCycle = MutableStateFlow<String?>(null)
        private val unit = profile.profile.map { it.unit }

        val ui: Flow<HistoryUi> =
            routines.observeActive().flatMapLatest { active ->
                if (active == null) return@flatMapLatest flowOf(HistoryUi())
                val routineId = active.routine.id
                val weeks = active.routine.cycleWeeks
                combine(
                    history.cycles(routineId),
                    history.sessionSummaries(routineId),
                    selectedDay,
                    selectedCycle,
                    unit,
                ) { cycles, sessions, day, cycle, weightUnit ->
                    val cyclesById = cycles.associateBy { it.id }
                    val names = active.days.associate { it.day.id to it.day.name }
                    Selection(
                        active.days,
                        cycles,
                        day?.takeIf { id -> active.days.any { it.day.id == id } } ?: active.days
                            .firstOrNull()
                            ?.day
                            ?.id,
                        resolveCycle(cycles, cycle),
                        weightUnit,
                        sessions.mapNotNull { (row, doneCount) ->
                            val sessionCycle = cyclesById[row.cycleId] ?: return@mapNotNull null
                            SessionRowUi(
                                row.id,
                                row.dayId,
                                names[row.dayId].orEmpty(),
                                row.date,
                                doneCount,
                                sessionCycle.id,
                                sessionCycle.index,
                                CycleMath.weekIndex(sessionCycle.startDate, row.date),
                            )
                        },
                    )
                }.flatMapLatest { selection -> content(routineId, selection, weeks) }
            }

        private class Selection(
            val days: List<DayWithExercises>,
            val cycles: List<CycleEntity>,
            val dayId: String?,
            val cycleId: String?,
            val unit: WeightUnit,
            val sessions: List<SessionRowUi>,
        )

        private fun content(
            routineId: String,
            selection: Selection,
            defaultWeeks: Int,
        ): Flow<HistoryUi> {
            val day = selection.days.firstOrNull { it.day.id == selection.dayId }
            val cycleId = selection.cycleId
            val base =
                HistoryUi(
                    dayTabs = selection.days.map { DayTab(it.day.id, it.day.name) },
                    selectedDayId = selection.dayId,
                    cycles = selection.cycles.map { CycleOption(it.id, "Cycle ${it.index} · from ${it.startDate.format(cycleDate)}") },
                    selectedCycleId = cycleId,
                    sessions = selection.sessions,
                )
            if (day == null || cycleId == null) {
                return flowOf(base.copy(rows = day?.let { rows(it, null, selection.unit) }.orEmpty(), months = months(defaultWeeks)))
            }
            // The repository throws NoSuchElementException if the cycle vanishes mid-flight; treat that as "no grid".
            val grid: Flow<Grid?> =
                history
                    .grid(routineId, day.day.id, cycleId)
                    .map<Grid, Grid?> { it }
                    .catch { if (it is NoSuchElementException) emit(null) else throw it }
            return combine(grid, history.weekNotes(cycleId)) { value, notes ->
                base.copy(
                    grid = value,
                    rows = rows(day, value, selection.unit),
                    weekNotes = notes,
                    months = months(value?.columns ?: defaultWeeks),
                    dates = value?.dates?.map { d -> d?.let { "${it.dayOfMonth}/${it.monthValue}" }.orEmpty() }.orEmpty(),
                    isEmpty = value == null || value.cells.isEmpty(),
                )
            }
        }

        private fun rows(
            day: DayWithExercises,
            grid: Grid?,
            unit: WeightUnit,
        ) = day.exercises.map { slot ->
            val repsPart = slot.routineExercise.repsText ?: slot.routineExercise.reps?.toString()
            val exerciseId = slot.exercise.id
            GridRowUi(
                exerciseId,
                slot.exercise.name,
                listOfNotNull(slot.routineExercise.sets.toString(), repsPart).joinToString("×"),
                grid?.let { g ->
                    List(g.columns) { week -> g.cells[exerciseId to week + 1]?.let { cell -> cellUi(cell, g.dates[week], unit) } }
                }
                    ?: emptyList(),
            )
        }

        private fun cellUi(
            cell: GridCell,
            date: LocalDate?,
            unit: WeightUnit,
        ): GridCellUi? {
            val value = cell.value
            val text =
                when {
                    !value.touched -> "" // prefill only: last time's weight is not data for this session
                    value.kind == WeightKind.BW || (value.weightKg != null && value.kind != WeightKind.NONE) ->
                        Weight.format(value.weightKg, value.kind, unit)
                    value.done -> "✓"
                    else -> ""
                }
            return date?.let { GridCellUi(text, it, cell.sessionId, cell.otherSessionIds.size) }
        }

        private fun months(columns: Int) =
            List((columns + WEEKS_PER_MONTH - 1) / WEEKS_PER_MONTH) { month ->
                val start = month * WEEKS_PER_MONTH + 1
                MonthSpan("MONTH ${month + 1}", start, minOf(WEEKS_PER_MONTH, columns - start + 1))
            }

        private fun resolveCycle(
            cycles: List<CycleEntity>,
            selected: String?,
        ): String? = cycles.firstOrNull { it.id == selected }?.id ?: (cycles.lastOrNull { it.endedAt == null } ?: cycles.lastOrNull())?.id

        fun selectDay(id: String) {
            selectedDay.value = id
        }

        fun selectCycle(id: String) {
            selectedCycle.value = id
        }

        suspend fun deleteSession(id: String) = history.deleteSession(id)

        suspend fun setWeekNote(
            week: Int,
            text: String,
        ) {
            val active = routines.observeActive().first() ?: return
            val cycleId = resolveCycle(history.cycles(active.routine.id).first(), selectedCycle.value) ?: return
            history.setWeekNote(cycleId, week, text)
        }
    }
