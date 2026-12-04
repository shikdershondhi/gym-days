package com.gymdays.app.domain

import com.gymdays.app.data.db.entities.WeightKind
import java.time.LocalDate

data class GridSession(
    val sessionId: String,
    val date: LocalDate,
    val startedAt: Long,
    val entries: Map<String, GridCellValue>,
)

data class GridCellValue(
    val weightKg: Double?,
    val kind: WeightKind,
    val done: Boolean,
    val weightEntered: String? = null,
) {
    /** See [Weight.isTouched]: false for entries that only carry a prefilled weight. */
    val touched get() = Weight.isTouched(done, weightEntered)
}

data class Grid(
    val columns: Int,
    val dates: List<LocalDate?>,
    val cells: Map<Pair<String, Int>, GridCell>,
)

data class GridCell(
    val value: GridCellValue,
    val sessionId: String,
    val otherSessionIds: List<String>,
)

object GridBuilder {
    fun build(
        exerciseIds: List<String>,
        weeks: Int,
        cycleStart: LocalDate,
        sessions: List<GridSession>,
    ): Grid {
        val byWeek = sessions.groupBy { CycleMath.weekIndex(cycleStart, it.date) }
        val columns = maxOf(weeks, byWeek.keys.maxOrNull() ?: 0)
        val dates = MutableList<LocalDate?>(columns) { null }
        val cells = mutableMapOf<Pair<String, Int>, GridCell>()
        for ((week, group) in byWeek) {
            val ordered =
                group.sortedWith(
                    compareByDescending<GridSession> { it.date }.thenByDescending { it.startedAt }.thenBy { it.sessionId },
                )
            val latest = ordered.first()
            dates[week - 1] = latest.date
            val others = ordered.drop(1).map { it.sessionId }
            for (exerciseId in exerciseIds) {
                val value = latest.entries[exerciseId] ?: continue
                cells[exerciseId to week] = GridCell(value, latest.sessionId, others)
            }
        }
        return Grid(columns, dates, cells)
    }
}
