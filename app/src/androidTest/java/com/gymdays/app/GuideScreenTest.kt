package com.gymdays.app

import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.platform.app.InstrumentationRegistry
import com.gymdays.app.domain.YouTubeLink
import com.gymdays.app.ui.components.ExerciseImage
import com.gymdays.app.ui.guide.YouTubePlayer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class GuideScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun guideShowsPlaceholderWhenImageFails() {
        compose.setContent { ExerciseImage("asset://builtin/images/missing/0.jpg", "Start frame") }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithContentDescription("Image unavailable").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Image unavailable").assertIsDisplayed()
    }

    @Test fun bundledImageLoadsOffline() {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val key = assets.list("builtin/images")!!.first()
        compose.setContent { ExerciseImage("asset://builtin/images/$key/0.jpg", "Start frame") }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithContentDescription("Start frame").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Start frame").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithContentDescription("Image unavailable").fetchSemanticsNodes().isEmpty())
    }

    @Test fun playerWebViewHasFileAndContentAccessDisabled() {
        compose.setContent { YouTubePlayer(YouTubeLink("aqz-KE-bpKQ", null), {}) }
        compose.waitUntil(10_000) { findWebView(compose.activity.window.decorView) != null }
        val web = findWebView(compose.activity.window.decorView)!!
        var snapshot = Triple(true, true, false)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            snapshot = Triple(web.settings.allowFileAccess, web.settings.allowContentAccess, web.settings.javaScriptEnabled)
        }
        assertFalse(snapshot.first)
        assertFalse(snapshot.second)
        assertTrue(snapshot.third)
    }

    /** With the hardening applied the embed page must still load: the IFrame API injects an iframe (needs network). */
    @Test fun playerPageStillLoadsWithHardenedSettings() {
        assumeTrue("needs network access to www.youtube.com", youTubeReachable())
        compose.setContent { YouTubePlayer(YouTubeLink("aqz-KE-bpKQ", null), {}) }
        compose.waitUntil(10_000) { findWebView(compose.activity.window.decorView) != null }
        val web = findWebView(compose.activity.window.decorView)!!
        var frames = "null"
        compose.waitUntil(30_000) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                web.evaluateJavascript("document.getElementsByTagName('iframe').length") { frames = it }
            }
            Thread.sleep(500)
            frames != "null" && frames != "0"
        }
    }

    private fun youTubeReachable(): Boolean =
        try {
            val connection = URL("https://www.youtube.com/").openConnection() as HttpURLConnection
            connection.requestMethod = "HEAD"
            connection.connectTimeout = 3_000
            connection.readTimeout = 3_000
            connection.instanceFollowRedirects = false
            connection.responseCode > 0
        } catch (_: IOException) {
            false
        }

    private fun findWebView(view: View): WebView? {
        if (view is WebView) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) findWebView(view.getChildAt(i))?.let { return it }
        }
        return null
    }
}
