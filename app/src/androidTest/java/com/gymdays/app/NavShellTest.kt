package com.gymdays.app

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.gymdays.app.data.profile.profileStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NavShellTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun navigationShowsFiveTabsInOrderAndOpensSettings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking { context.profileStore.data.first() }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var compact = false
            scenario.onActivity { compact = it.resources.configuration.screenWidthDp < 600 }
            compose.waitUntil(10000) {
                listOf("Skip", "Today").any { compose.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() }
            }
            if (compose.onAllNodesWithText("Skip").fetchSemanticsNodes().isNotEmpty()) {
                compose.onNodeWithText("Skip").performClick()
                compose.waitUntil(10000) { compose.onAllNodesWithText("Today").fetchSemanticsNodes().isNotEmpty() }
            }
            val positions =
                listOf("Today", "Routines", "History", "Profile", "Settings").map { label ->
                    val tab = compose.onNodeWithText(label)
                    tab.assertIsDisplayed()
                    val bounds = tab.fetchSemanticsNode().boundsInRoot
                    if (compact) bounds.left else bounds.top
                }
            assertTrue(positions.zipWithNext().all { (before, after) -> before < after })
            compose.onNodeWithText("History").performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithText("Sessions").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Sessions").assertIsDisplayed()
            compose.onNodeWithText("Profile").performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithText("Body weight").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Settings").performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithText("App settings").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("App settings").assertIsDisplayed()
            compose.onNodeWithText("Settings").assertIsSelected()
            compose.onNodeWithText("Licenses & credits").performScrollTo().performClick()
            compose.onNodeWithText("Licenses & credits").assertIsDisplayed()
            compose.onNodeWithText("App settings").assertDoesNotExist()
        }
    }

    @Test
    fun switchingTabsResetsTheLeftTabToItsDefaultView() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking { context.profileStore.data.first() }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(10000) {
                listOf("Skip", "Today").any { compose.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() }
            }
            if (compose.onAllNodesWithText("Skip").fetchSemanticsNodes().isNotEmpty()) {
                compose.onNodeWithText("Skip").performClick()
                compose.waitUntil(10000) { compose.onAllNodesWithText("Today").fetchSemanticsNodes().isNotEmpty() }
            }
            compose.onNodeWithText("History").performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithText("Sessions").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Grid").assertIsSelected()
            compose.onNodeWithText("Sessions").performClick()
            compose.onNodeWithText("Sessions").assertIsSelected()
            compose.onNodeWithText("Routines").performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithText("Your routines").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("History").performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithText("Grid").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Grid").assertIsSelected()
        }
    }
}
