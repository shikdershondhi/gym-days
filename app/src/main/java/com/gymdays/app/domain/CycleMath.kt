package com.gymdays.app.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

object CycleMath {
    fun weekIndex(
        start: LocalDate,
        date: LocalDate,
    ): Int = (ChronoUnit.DAYS.between(start, date).coerceAtLeast(0) / 7 + 1).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    fun startAfterBackdate(
        start: LocalDate,
        sessionDate: LocalDate,
    ): LocalDate = minOf(start, sessionDate)

    fun isOver(
        start: LocalDate,
        weeks: Int,
        today: LocalDate,
    ): Boolean = weekIndex(start, today) > weeks
}
