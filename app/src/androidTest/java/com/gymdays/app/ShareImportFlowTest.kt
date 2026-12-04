package com.gymdays.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.FileProvider
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.gymdays.app.data.db.GymDaysDatabase
import com.gymdays.app.data.io.ExportShare
import com.gymdays.app.data.io.GymDaysWriter
import com.gymdays.app.data.profile.ProfileRepository
import com.gymdays.app.data.profile.profileStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ShareImportFlowTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val builtIn = "X-Treme 2-Month"

    private fun waitForText(text: String) = compose.waitUntil(15000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun withDatabase(block: suspend (GymDaysDatabase) -> Unit) {
        val db = Room.databaseBuilder(context, GymDaysDatabase::class.java, "gymdays.db").build()
        try {
            runBlocking { block(db) }
        } finally {
            db.close()
        }
    }

    private fun removeImportedCopies() =
        withDatabase { db ->
            db
                .routineDao()
                .observeRoutines()
                .first()
                .filter { it.name.startsWith("$builtIn (") }
                .forEach { db.routineDao().deleteRoutine(it.id) }
        }

    @Test fun shareThenImportRoundTrip() {
        runBlocking { context.profileStore.edit { it.remove(booleanPreferencesKey("onboarded")) } }
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForText("Start")
            compose.onNodeWithText("Start").performClick()
            waitForText("Day 1")
        }
        removeImportedCopies()

        lateinit var sent: Intent
        var uri: Uri? = null
        withDatabase { db ->
            val writer = GymDaysWriter(db, ProfileRepository(context.profileStore, db), context)
            val source =
                db
                    .routineDao()
                    .observeRoutines()
                    .first()
                    .first { it.builtInKey != null }
            assertEquals(builtIn, source.name)
            val share = ExportShare(writer, context)
            val file = share.routineFile(source.id)
            assertTrue(file.name.endsWith(".gymdays"))
            // The real share intent: content:// via our FileProvider, read grant only.
            val chooser = share.chooser(file, "Share")
            assertEquals(Intent.ACTION_CHOOSER, chooser.action)
            sent = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
            uri = sent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            assertEquals(uri, FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.files", file))
        }
        assertNotNull(uri)
        assertEquals("content", uri!!.scheme)
        assertEquals("application/octet-stream", sent.type)
        assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION, sent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
        assertEquals(0, sent.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION)

        // Feed the shared file back through the same VIEW path another app would use.
        val open =
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/octet-stream")
                .setClass(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ActivityScenario.launch<MainActivity>(open).use {
            waitForText("Import a routine")
            compose.onNodeWithText(builtIn).assertIsDisplayed()
            compose.onNodeWithText("Import").performClick()
            waitForText("$builtIn (2)")
            compose.onNodeWithText("$builtIn (2)").assertIsDisplayed()
        }
        removeImportedCopies()
    }
}
