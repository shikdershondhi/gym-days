package com.gymdays.app.domain

import com.gymdays.app.data.db.entities.WeightKind
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class GridBuilderTest {
    private val start = LocalDate.of(2026, 1, 5)
    private val weight = GridCellValue(40.0, WeightKind.LOAD, true)
    private val first = GridSession("old", start.plusDays(7), 1, mapOf("x" to weight))

    @Test fun gridLatestSessionInWeekWins() {
        val next = first.copy(sessionId = "new", date = first.date.plusDays(1), entries = mapOf("x" to weight.copy(weightKg = 45.0)))
        val grid = GridBuilder.build(listOf("x"), 8, start, listOf(next, first))
        assertEquals(next.date, grid.dates[1])
        assertEquals(GridCell(weight.copy(weightKg = 45.0), "new", listOf("old")), grid.cells["x" to 2])
    }

    @Test fun gridExtendsColumnsForOvertime() {
        val grid = GridBuilder.build(listOf("x"), 8, start, listOf(first.copy(date = start.plusDays(56))))
        assertEquals(9, grid.columns)
        assertEquals(start.plusDays(56), grid.dates.last())
    }
}
