package com.gymdays.app.ui.guide

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class ExternalLinksTest {
    @Test fun httpsBecomesViewIntent() {
        val intent = viewIntent("https://www.youtube.com/watch?v=abcdefghijk")!!
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://www.youtube.com/watch?v=abcdefghijk", intent.data.toString())
    }

    @Test fun otherSchemesRejected() {
        listOf("http://example.org", "file:///x", "content://x/1", "intent://x#Intent;end", "javascript:alert(1)", "").forEach {
            assertNull(it, viewIntent(it))
        }
    }
}
