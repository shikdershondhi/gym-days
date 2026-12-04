package com.gymdays.app.ui.session

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.gymdays.app.data.profile.ProfileRepository
import com.gymdays.app.data.profile.profileStore
import com.gymdays.app.data.repo.RepoFixture
import com.gymdays.app.domain.WeightUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModelTest : RepoFixture() {
    private val models = mutableListOf<SessionViewModel>()
    private val profile by lazy { ProfileRepository(RuntimeEnvironment.getApplication().profileStore, db) }

    @Before fun dispatcher() {
        Dispatchers.setMain(Dispatchers.Default)
    }

    @After fun stopModels() {
        models.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
    }

    private fun model(
        selected: LocalDate = date,
        existingOnly: Boolean = false,
    ) = SessionViewModel(
        SavedStateHandle(mapOf("dayId" to day, "date" to selected.toString(), "existingOnly" to existingOnly)),
        routines,
        sessions,
        profile,
        clock,
    ).also(models::add)

    @Test fun toggleUpdatesDoneCount() =
        runBlocking {
            val vm = model()
            val row =
                vm.ui
                    .filterNotNull()
                    .first()
                    .entries
                    .single()
            vm.toggle(row.entryId)
            assertEquals(
                1,
                vm.ui
                    .filterNotNull()
                    .first { it.doneCount == 1 }
                    .doneCount,
            )
        }

    @Test fun invalidWeightReturnsErrorAndKeepsValue() =
        runBlocking {
            val vm = model()
            val id =
                vm.ui
                    .filterNotNull()
                    .first()
                    .entries
                    .single()
                    .entryId
            profile.update { it.copy(unit = WeightUnit.LB) }
            assertNull(vm.submitWeight(id, "30"))
            assertTrue(vm.submitWeight(id, "9999")!!.contains("lb"))
            assertEquals(
                "30",
                sessions
                    .observeSession(
                        vm.ui.value!!
                            .session.id,
                    ).first()
                    .entries
                    .single()
                    .weightEntered,
            )
        }

    @Test fun toggleOfMissingEntryIsNoOp() =
        runBlocking {
            val vm = model()
            vm.ui.filterNotNull().first()
            vm.toggle("missing-entry")
            assertEquals(
                0,
                sessions
                    .observeSession(
                        vm.ui.value!!
                            .session.id,
                    ).first()
                    .doneCount,
            )
        }

    @Test fun finishSetsFinishedAt() =
        runBlocking {
            val vm = model()
            vm.ui.filterNotNull().first()
            vm.finish()
            assertNotNull(
                vm.ui
                    .filterNotNull()
                    .first { it.session.finishedAt != null }
                    .session.finishedAt,
            )
        }

    @Test fun reopenSameDayResumes() =
        runBlocking {
            val first = model().ui.filterNotNull().first()
            assertEquals(
                first.session.id,
                model()
                    .ui
                    .filterNotNull()
                    .first()
                    .session.id,
            )
        }

    @Test fun missingHistorySessionDoesNotStartAnotherWorkout() =
        runBlocking {
            val id = start()
            assertEquals(
                id,
                model(existingOnly = true)
                    .ui
                    .filterNotNull()
                    .first()
                    .session.id,
            )
            sessions.deleteSession(id)
            val vm = model(existingOnly = true)
            vm.error.filterNotNull().first()
            assertNull(vm.ui.value)
            assertTrue(history.sessions(routine).first().isEmpty())
        }

    @Test fun futureDateClampedBeforeStarting() =
        runBlocking {
            val today = LocalDate.now(clock)
            assertEquals(
                today,
                model(today.plusDays(3))
                    .ui
                    .filterNotNull()
                    .first()
                    .session.date,
            )
        }

    @Test fun missingDayShowsRecoveryMessage() =
        runBlocking {
            routines.deleteDay(day)
            assertTrue(
                model()
                    .error
                    .filterNotNull()
                    .first()
                    .contains("Return to Today"),
            )
        }
}
