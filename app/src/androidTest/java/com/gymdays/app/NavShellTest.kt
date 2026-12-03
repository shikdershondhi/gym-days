package com.gymdays.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class NavShellTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun bottomBarShowsFourTabs() {
        compose.waitUntil(10000) {
            listOf("Skip", "Today").any { compose.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() }
        }
        if (compose.onAllNodesWithText("Skip").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithText("Skip").performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithText("Today").fetchSemanticsNodes().isNotEmpty() }
        }
        listOf("Today", "Routines", "History", "Profile").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
        compose.onNodeWithText("History").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("Sessions").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Sessions").assertIsDisplayed()
    }
}
