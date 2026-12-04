package com.gymdays.app.ui.today

/** The hero day and the days listed below it; the hero is not repeated in [rest]. */
data class TodaySplit(
    val next: DayCardUi?,
    val rest: List<DayCardUi>,
)

fun splitNextUp(
    days: List<DayCardUi>,
    nextUpDayId: String?,
): TodaySplit {
    val next = days.find { it.dayId == nextUpDayId }
    return TodaySplit(next, if (next == null) days else days.filter { it !== next })
}
