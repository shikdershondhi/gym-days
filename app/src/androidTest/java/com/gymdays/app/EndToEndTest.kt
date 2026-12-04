package com.gymdays.app

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.gymdays.app.data.db.GymDaysDatabase
import com.gymdays.app.data.profile.profileStore
import com.gymdays.app.data.repo.RoutineRepository
import com.gymdays.app.ui.nav.GymDaysNavHost
import com.gymdays.app.ui.onboarding.OnboardingViewModel
import com.gymdays.app.ui.theme.GymDaysTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class EndToEndTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val testRoutine = "E2E ${java.util.UUID.randomUUID()}"
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    private fun node(label: String): SemanticsNodeInteraction {
        compose.waitUntil(15000) { compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        return compose.onNodeWithText(label)
    }

    private fun click(label: String) = node(label).performClick()

    // Give each test its own workout history. Restore the active routine even if an assertion fails.
    private fun workout(block: (ActivityScenario<MainActivity>) -> Unit) {
        runBlocking { context.profileStore.edit { it.remove(booleanPreferencesKey("onboarded")) } }
        ActivityScenario.launch(MainActivity::class.java).use {
            click("Start")
            node("Today")
        }
        val db = Room.databaseBuilder(context, GymDaysDatabase::class.java, "gymdays.db").build()
        try {
            val repo = RoutineRepository(db, Clock.systemDefaultZone())
            val original = runBlocking { db.routineDao().observeActive().first()!! }
            val copy = runBlocking { repo.duplicate(original.id).also { repo.setActive(it) } }
            try {
                ActivityScenario.launch(MainActivity::class.java).use(block)
            } finally {
                runBlocking {
                    repo.setActive(original.id)
                    db
                        .routineDao()
                        .observeRoutines()
                        .first()
                        .filter { it.id == copy || it.name == testRoutine }
                        .forEach { repo.delete(it.id) }
                }
            }
        } finally {
            db.close()
        }
    }

    private fun date(
        current: LocalDate,
        next: LocalDate,
    ) {
        click(current.toString())
        compose.onNodeWithContentDescription("Switch to text input mode").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement(next.format(DateTimeFormatter.ofPattern("MMddyyyy", Locale.US)))
        click("Select")
        node(next.toString())
    }

    private fun finish(count: Int) {
        node("0 / $count done")
        for (index in 0 until count) {
            compose.onNodeWithTag("entries").performScrollToIndex(index)
            compose.onNodeWithTag("done-$index").performClick()
            node("${index + 1} / $count done")
        }
        click("Finish workout")
    }

    @Test fun fullFirstWeek() =
        workout {
            val today = LocalDate.now()
            val first = today.minusDays(2)
            date(today, first)
            click("Day 1")
            node("0 / 9 done")
            compose.onNodeWithContentDescription("Edit weight for Incline Machine Chest Press, no weight yet").performClick()
            node("Weight (kg)").performTextReplacement("40")
            click("Save weight")
            node("40 kg")
            compose.onNodeWithContentDescription("Edit weight for Incline Machine Chest Press, 40 kg").assertExists()
            finish(9)
            date(first, today)
            click("Day 2")
            finish(10)
            click("Settings")
            node("App settings").assertIsDisplayed()
            click("History")
            node("40 kg").assertIsDisplayed()
            compose.onNodeWithContentDescription("Week 1, Incline Machine Chest Press: 40 kg").assertExists()
            node("${first.dayOfMonth}/${first.monthValue}").assertExists()
            click("Day 2")
            node("${today.dayOfMonth}/${today.monthValue}").assertExists()
        }

    @Test fun addLibraryExerciseToNewRoutineAndLog() =
        workout { scenario ->
            click("Routines")
            click("New routine")
            node("Name").performTextInput(testRoutine)
            click("OK")
            click("Add day")
            node("Name").performTextInput("Library day")
            click("OK")
            node("Day name")
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(2)
            click("Add exercise")
            node("Search exercises").performTextInput("3/4 Sit")
            click("3/4 Sit-Up")
            click("Add exercise")
            compose.waitUntil(20000) { compose.onAllNodesWithText("Search exercises").fetchSemanticsNodes().isEmpty() }
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            node("New routine")
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(testRoutine))
            compose.onNodeWithContentDescription("Options for $testRoutine").performClick()
            click("Set active")
            click("Today")
            click("Library day")
            node("3/4 Sit-Up")
            finish(1)
            click("History")
            click("Sessions")
            node("Library day").assertExists()
            node(LocalDate.now().toString()).assertExists()
        }

    @Test fun deletesFromSessionAndTrainingLogOnlyAfterConfirmation() =
        workout {
            val today = LocalDate.now()
            click("Day 1")
            node("0 / 9 done")
            click("Finish workout")
            click("Day 2")
            node("0 / 10 done")
            compose.onNodeWithContentDescription("Workout options").performClick()
            click("Delete session")
            node("Delete Day 2 on $today? The logged weights and other entries for this session will be removed.")
            click("Cancel")
            node("0 / 10 done").assertIsDisplayed()
            compose.onNodeWithContentDescription("Workout options").performClick()
            click("Delete session")
            node("Delete Day 2 on $today? The logged weights and other entries for this session will be removed.")
            compose.onNode(hasText("Delete session") and hasClickAction()).performClick()

            click("History")
            click("Sessions")
            node("Day 1").assertIsDisplayed()
            compose.onNodeWithContentDescription("Delete session Day 2 $today").assertDoesNotExist()
            compose.onNodeWithContentDescription("Delete session Day 1 $today").performClick()
            node("Delete Day 1 on $today? The logged weights and other entries for this session will be removed.")
            compose.onNode(hasText("Delete session") and hasClickAction()).performClick()
            node("No sessions yet").assertExists()
            click("Grid")
            node("Nothing logged yet").assertExists()
        }

    @Test fun fontScale2xKeepsFinishButtonUsable() =
        workout { scenario ->
            scenario.onActivity { activity ->
                val onboarding = ViewModelProvider(activity)[OnboardingViewModel::class.java]
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                        GymDaysTheme { GymDaysNavHost(onboarding) }
                    }
                }
            }
            node("Gym Days")
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Day 1"))
            click("Day 1")
            node("Finish workout").assertIsDisplayed().assertHasClickAction().performClick()
            node("Workout saved").assertExists()
        }
}
