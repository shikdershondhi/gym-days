package com.gymdays.app.ui.today

import com.gymdays.app.data.io.MIN_DATE
import com.gymdays.app.data.profile.ProfileRepository
import com.gymdays.app.data.profile.profileStore
import com.gymdays.app.data.repo.RepoFixture
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import java.time.LocalDate

class TodayViewModelTest : RepoFixture() {
    private val profile by lazy { ProfileRepository(RuntimeEnvironment.getApplication().profileStore, db) }

    private fun model() = TodayViewModel(routines, history, clock, profile)

    @Test fun displaysProfileNameAndTotalTrainingDays() =
        runBlocking {
            profile.update { it.copy(displayName = "Example") }
            routines.addDay(routine, "Day B")
            val ui = model().ui.first()
            assertEquals("Example", ui.displayName)
            assertEquals(2, ui.daysTotal)
        }

    @Test fun nextUpHighlightsLeastRecentDay() =
        runBlocking {
            val next = routines.addDay(routine, "Day B")
            start()
            assertEquals(next, model().ui.first().nextUpDayId)
        }

    @Test fun futureDateRejected() =
        runBlocking {
            val today = LocalDate.now(clock)
            val vm = model()
            vm.setDate(MIN_DATE.minusDays(1))
            assertEquals(today, vm.ui.first().date)
            vm.setDate(today.plusDays(1))
            assertEquals(today, vm.ui.first().date)
        }

    @Test fun cycleOverBannerAfterLastWeek() =
        runBlocking {
            routines.startNewCycle(routine, LocalDate.now(clock).minusWeeks(8))
            assertTrue(model().ui.first().cycleOver)
        }
}
