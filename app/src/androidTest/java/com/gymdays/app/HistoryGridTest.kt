package com.gymdays.app

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.gymdays.app.data.db.entities.WeightKind
import com.gymdays.app.domain.Grid
import com.gymdays.app.domain.GridCell
import com.gymdays.app.domain.GridCellValue
import com.gymdays.app.ui.history.GridCellUi
import com.gymdays.app.ui.history.GridRowUi
import com.gymdays.app.ui.history.GridTable
import com.gymdays.app.ui.history.HistoryUi
import com.gymdays.app.ui.history.MonthSpan
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class HistoryGridTest {
    @get:Rule val compose = createComposeRule()

    private val date = LocalDate.parse("2026-01-12")
    private val ui =
        HistoryUi(
            selectedCycleId = "cycle",
            grid = Grid(2, listOf(date, null), mapOf(("e" to 1) to GridCell(GridCellValue(20.0, WeightKind.LOAD, true), "s", listOf("t")))),
            rows = listOf(GridRowUi("e", "Curl", "3×12", listOf(GridCellUi("20 kg", date, "s", 1), null))),
            months = listOf(MonthSpan("MONTH 1", 1, 2)),
            dates = listOf("12/1", ""),
            isEmpty = false,
        )

    @Test fun cellAndNameTapsAreReportedAndTargetsAreLargeEnough() {
        var session: LocalDate? = null
        var exercise: String? = null
        compose.setContent { GridTable(ui, { session = it }, { exercise = it }, { _, _ -> }) }
        compose.onNodeWithText("20 kg +1").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithContentDescription("Week 1, Curl: 20 kg, 1 more sessions").performClick()
        compose.onNodeWithContentDescription("History for Curl").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(date, session)
        assertEquals("e", exercise)
    }

    /** Switching cycle must show that cycle's note, and typing must save against the new cycle only. */
    @Test fun weekNoteFollowsSelectedCycle() {
        val saved = mutableListOf<Pair<Int, String>>()
        val current = mutableStateOf(ui.copy(selectedCycleId = "one", weekNotes = mapOf(1 to "first cycle note")))
        compose.setContent { GridTable(current.value, {}, {}, { week, text -> saved += week to text }) }
        compose.onNodeWithContentDescription("Note for week 1").assertTextEquals("first cycle note")
        compose.runOnIdle { current.value = ui.copy(selectedCycleId = "two", weekNotes = mapOf(1 to "second cycle note")) }
        compose.onNodeWithContentDescription("Note for week 1").assertTextEquals("second cycle note")
        assertEquals(emptyList<Pair<Int, String>>(), saved)
        compose.onNodeWithContentDescription("Note for week 1").performTextInput("!")
        compose.runOnIdle { assertEquals("second cycle note!", saved.last().second) }
    }
}
