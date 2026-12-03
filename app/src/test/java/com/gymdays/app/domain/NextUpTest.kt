package com.gymdays.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class NextUpTest {
    private val start = LocalDate.of(2026, 1, 5)
    private val days = listOf(DayRef("b", 2), DayRef("a", 1))

    @Test fun nextUpPrefersNeverDone() {
        assertEquals("b", NextUp.pick(days, mapOf("a" to start)))
    }

    @Test fun nextUpPicksOldest() {
        assertEquals("b", NextUp.pick(days, mapOf("a" to start, "b" to start.minusDays(1))))
    }

    @Test fun nextUpTieBreaksByPosition() {
        assertEquals("a", NextUp.pick(days, mapOf("a" to start, "b" to start)))
    }

    @Test fun nextUpEmptyReturnsNull() {
        assertNull(NextUp.pick(emptyList(), emptyMap()))
    }
}
