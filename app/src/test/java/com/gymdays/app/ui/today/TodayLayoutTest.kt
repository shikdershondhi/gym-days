package com.gymdays.app.ui.today

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TodayLayoutTest {
    private fun day(id: String) = DayCardUi(id, "Day $id", null, 5, null)

    private val d1 = day("1")
    private val d2 = day("2")
    private val d3 = day("3")

    @Test fun nextUpDayMovesOutOfTheListKeepingOrder() {
        val split = splitNextUp(listOf(d1, d2, d3), "2")
        assertEquals(d2, split.next)
        assertEquals(listOf(d1, d3), split.rest)
    }

    @Test fun noNextUpIdKeepsEveryDayInTheList() {
        val split = splitNextUp(listOf(d1, d2), null)
        assertNull(split.next)
        assertEquals(listOf(d1, d2), split.rest)
    }

    @Test fun unknownNextUpIdKeepsEveryDayInTheList() {
        val split = splitNextUp(listOf(d1, d2), "missing")
        assertNull(split.next)
        assertEquals(listOf(d1, d2), split.rest)
    }

    @Test fun emptyDaysGiveAnEmptySplit() {
        assertEquals(TodaySplit(null, emptyList()), splitNextUp(emptyList(), "1"))
    }
}
