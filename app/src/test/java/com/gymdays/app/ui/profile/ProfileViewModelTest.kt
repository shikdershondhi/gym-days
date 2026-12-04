package com.gymdays.app.ui.profile

import android.graphics.Bitmap
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.gymdays.app.data.io.TestProfile
import com.gymdays.app.data.profile.ProfileRepository
import com.gymdays.app.data.repo.RepoFixture
import com.gymdays.app.domain.WeightUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

class ProfileViewModelTest : RepoFixture() {
    @get:Rule val folder = TemporaryFolder()
    private val profile by lazy { TestProfile(folder.root, db) }
    private val context: android.content.Context get() = RuntimeEnvironment.getApplication()

    @After fun closeProfile() = profile.close()

    private val vm get() = ProfileViewModel(profile.repo, context, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC))

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun failedProfileWriteKeepsOldPhotoAndRemovesNewFile() {
        val media = File(context.filesDir, "media").apply { mkdirs() }
        val old = File(media, "${UUID.randomUUID()}.jpg").apply { writeText("old photo") }
        val original = media.list().orEmpty().toSet()
        val prefs = preferencesOf(stringPreferencesKey("photo") to "media/${old.name}")
        val store =
            object : DataStore<Preferences> {
                override val data = flowOf(prefs)

                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                    val ref = requireNotNull(transform(prefs)[stringPreferencesKey("photo")])
                    assertTrue(File(context.filesDir, ref).isFile && ref != "media/${old.name}")
                    throw IOException("synthetic write failure")
                }
            }
        val source = folder.newFile("input.png")
        source.outputStream().use { Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        val model = ProfileViewModel(ProfileRepository(store, db), context, clock)
        val failure = assertThrows(IOException::class.java) { runBlocking { model.photo(Uri.fromFile(source)) } }
        assertEquals("synthetic write failure", failure.message)
        assertEquals(original, media.list().orEmpty().toSet())
        assertEquals("old photo", old.readText())
    }

    @Test fun unitSwitchPersists() =
        runBlocking {
            vm.setUnit(WeightUnit.LB)
            assertEquals(
                WeightUnit.LB,
                profile.repo.profile
                    .first()
                    .unit,
            )
        }

    @Test fun bodyWeightBoundariesAndSameDayReplacement() =
        runBlocking {
            val model = vm
            for ((unit, values) in listOf(
                WeightUnit.KG to listOf("20" to 20.0, "400" to 400.0, "70,5" to 70.5),
                WeightUnit.LB to listOf("44.10" to 44.10 * 0.45359237, "881.84" to 881.84 * 0.45359237),
            )) {
                for ((text, kg) in values) {
                    assertEquals(text, "Weight logged", model.log(text, unit))
                    assertEquals(
                        kg,
                        model.weights
                            .first()
                            .single()
                            .kg,
                        0.000001,
                    )
                }
            }
            val saved = model.weights.first()
            for ((unit, limits) in listOf(WeightUnit.KG to listOf("19.9", "400.1"), WeightUnit.LB to listOf("44.09", "881.85"))) {
                val message = if (unit == WeightUnit.KG) "Enter 20 to 400 kg" else "Enter 44.10 to 881.84 lb"
                for (invalid in limits + listOf("NaN", "", "-1")) {
                    assertEquals(invalid, message, model.log(invalid, unit))
                    assertEquals(saved, model.weights.first())
                }
            }
        }

    @Test fun bodyWeightOutOfRangeRejected() =
        runBlocking {
            assertEquals("Enter 44.10 to 881.84 lb", vm.log("44", WeightUnit.LB))
            assertEquals(
                0,
                profile.repo
                    .bodyWeights()
                    .first()
                    .size,
            )
        }
}
