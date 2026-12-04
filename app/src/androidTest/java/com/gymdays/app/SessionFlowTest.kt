package com.gymdays.app

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.gymdays.app.data.profile.profileStore
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class SessionFlowTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun tickAllAndFinishReturnsToTodayWithCheck() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking { context.profileStore.edit { it.remove(booleanPreferencesKey("onboarded")) } }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(10000) { compose.onAllNodesWithText("Start").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Start").performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithText("Day 1").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Day 1").assertIsDisplayed()
            compose.onNodeWithText("Day 1").performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithText("0 / 9 done").fetchSemanticsNodes().isNotEmpty() }
            for (index in 0..8) {
                compose.onNodeWithTag("entries").performScrollToIndex(index)
                compose.onNodeWithTag("done-$index").performClick()
                compose.waitUntil(10000) { compose.onAllNodesWithText("${index + 1} / 9 done").fetchSemanticsNodes().isNotEmpty() }
            }
            compose.onNodeWithText("9 / 9 done").assertIsDisplayed()
            compose.onNodeWithText("Finish workout").performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithText("Done this week", substring = true).fetchSemanticsNodes().isNotEmpty() }
        }
    }
}
