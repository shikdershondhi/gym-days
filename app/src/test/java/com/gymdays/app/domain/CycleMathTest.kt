package com.gymdays.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CycleMathTest {
    private val start = LocalDate.of(2026, 1, 5)

    @Test fun weekIndexDay0IsWeek1() {
        assertEquals(1, CycleMath.weekIndex(start, start))
    }

    @Test fun weekIndexDay7IsWeek2() {
        assertEquals(2, CycleMath.weekIndex(start, start.plusDays(7)))
    }

    @Test fun weekIndexDay56IsWeek9Overtime() {
        assertEquals(9, CycleMath.weekIndex(start, start.plusDays(56)))
    }

    @Test fun backdateMovesStartEarlier() {
        assertEquals(start.minusDays(1), CycleMath.startAfterBackdate(start, start.minusDays(1)))
    }

    @Test fun backdateLaterDateKeepsStart() {
        assertEquals(start, CycleMath.startAfterBackdate(start, start.plusDays(1)))
    }

    @Test fun isOverAfterEightWeeks() {
        assertTrue(CycleMath.isOver(start, 8, start.plusDays(56)))
    }
}
