package com.gymdays.app.data.repo

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryRepositoryTest : RepoFixture() {
    @Test fun gridReflectsLatestSessionPerWeek() =
        runBlocking {
            val first = start()
            val latest = start(2)
            val cycle = history.cycles(routine).first().single()
            val cell =
                history
                    .grid(routine, day, cycle.id)
                    .first()
                    .cells
                    .getValue(exercise to 1)
            assertEquals(latest, cell.sessionId)
            assertEquals(listOf(first), cell.otherSessionIds)
            assertEquals(mapOf(day to date.plusDays(2)), history.lastDonePerDay(routine).first())
            assertEquals(listOf(date.plusDays(2), date), history.exerciseHistory(exercise).first().map { it.date })
        }
}
