package com.gymdays.app

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.gymdays.app.data.profile.profileStore
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class OnboardingFlowTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun onboardingStartLandsOnTodayWithBuiltInRoutine() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking { context.profileStore.edit { it.remove(booleanPreferencesKey("onboarded")) } }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(10000) { compose.onAllNodesWithText("Start").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Settings").assertDoesNotExist()
            compose.onNodeWithText("Start").performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithText("Day 1").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Day 1").assertIsDisplayed()
            compose.onNodeWithText("Day 2").assertIsDisplayed()
            compose.onNodeWithText("Settings").assertIsDisplayed()
        }
    }
}
