package com.gymdays.app.domain

import java.time.LocalDate

data class DayRef(
    val id: String,
    val position: Int,
)

object NextUp {
    fun pick(
        days: List<DayRef>,
        lastDone: Map<String, LocalDate>,
    ): String? = days.minWithOrNull(compareBy<DayRef> { lastDone[it.id] }.thenBy { it.position })?.id
}
