package com.gymdays.app.data.repo

import com.gymdays.app.domain.WeightUnit
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HistoryRepositoryTest : RepoFixture() {
    @Test fun deletingSessionRemovesItsEntriesAndRefreshesGridAndWeeklyProgress() =
        runBlocking {
            withTimeout(10_000) {
                val deleted = start()
                val kept = start(7)
                val deletedEntry =
                    db
                        .sessionDao()
                        .entries(deleted)
                        .first()
                        .single()
                sessions.setWeight(deletedEntry.id, "40", WeightUnit.KG)
                sessions.setDone(deletedEntry.id, true)
                val keptEntries = db.sessionDao().entries(kept).first()
                val cycle = history.cycles(routine).first().single()
                history.setWeekNote(cycle.id, 1, "Example note")
                val grids = Channel<Set<Pair<String, Int>>>(Channel.UNLIMITED)
                val weeks = Channel<Map<String, LocalDate>>(Channel.UNLIMITED)
                launch { history.grid(routine, day, cycle.id).take(2).collect { grids.send(it.cells.keys) } }
                launch { history.thisWeek(routine, date).take(2).collect { weeks.send(it) } }
                assertEquals(setOf(exercise to 1, exercise to 2), grids.receive())
                assertEquals(mapOf(day to date), weeks.receive())
                assertEquals(listOf(0, 1), history.sessionSummaries(routine).first().map { it.doneCount })

                history.deleteSession(deleted)

                assertEquals(setOf(exercise to 2), grids.receive())
                assertTrue(weeks.receive().isEmpty())
                assertNull(sessions.findSessionId(day, date))
                assertTrue(
                    db
                        .sessionDao()
                        .entries(deleted)
                        .first()
                        .isEmpty(),
                )
                assertEquals(keptEntries, db.sessionDao().entries(kept).first())
                assertEquals(listOf(kept), history.sessions(routine).first().map { it.id })
                assertEquals(mapOf(1 to "Example note"), history.weekNotes(cycle.id).first())
            }
        }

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
