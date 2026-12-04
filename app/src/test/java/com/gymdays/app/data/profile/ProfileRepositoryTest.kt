package com.gymdays.app.data.profile

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import com.gymdays.app.data.db.GymDaysDatabase
import com.gymdays.app.data.db.entities.BodyWeightEntity
import com.gymdays.app.domain.ImageUrlPolicy
import com.gymdays.app.domain.ThemeMode
import com.gymdays.app.domain.WeightUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class ProfileRepositoryTest {
    @get:Rule val folder = TemporaryFolder()
    private val db =
        Room
            .inMemoryDatabaseBuilder(
                RuntimeEnvironment.getApplication(),
                GymDaysDatabase::class.java,
            ).allowMainThreadQueries()
            .build()
    private var job = Job()

    private fun open() =
        ProfileRepository(
            PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
                File(folder.root, "profile.preferences_pb")
            },
            db,
        )

    @After fun close() =
        runBlocking {
            job.cancelAndJoin()
            db.close()
        }

    @Test fun defaultsAreKgNotOnboarded() =
        runBlocking {
            val profile = open().profile.first()
            assertFalse(profile.onboarded)
            assertEquals("", profile.displayName)
            assertEquals(WeightUnit.KG, profile.unit)
        }

    @Test fun updatingProfileLeavesAbsentOnboardingKeyAbsent() =
        runBlocking {
            val store =
                PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
                    File(folder.root, "profile.preferences_pb")
                }
            val key =
                androidx.datastore.preferences.core
                    .booleanPreferencesKey("onboarded")
            assertFalse(store.data.first().contains(key))
            ProfileRepository(store, db).update { it.copy(gymName = "Sample gym") }
            assertFalse(store.data.first().contains(key))
        }

    @Test fun updatePersists() =
        runBlocking {
            val repo = open()
            repo.update { it.copy(displayName = "Sample", unit = WeightUnit.LB, onboarded = true) }
            job.cancelAndJoin()
            job = Job()
            assertEquals(Profile("Sample", null, null, WeightUnit.LB, null, true), open().profile.first())
        }

    @Test fun nameIsTrimmedAndCapped() =
        runBlocking {
            val repo = open()
            repo.update { it.copy(displayName = "   " + "x".repeat(50) + "  ") }
            assertEquals("x".repeat(40), repo.profile.first().displayName)
        }

    @Test fun themeDefaultsToSystemAndRoundTrips() =
        runBlocking {
            var repo = open()
            assertEquals(ThemeMode.SYSTEM, repo.themeMode.first())
            for (mode in listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM)) {
                repo.setThemeMode(mode)
                job.cancelAndJoin()
                job = Job()
                repo = open()
                assertEquals(mode, repo.themeMode.first())
            }
        }

    @Test fun membershipFieldsRoundTripAndCanBeCleared() =
        runBlocking {
            val photo = "media/00000000-0000-4000-8000-000000000001.jpg"
            var repo = open()
            assertNull(repo.profile.first().membershipNumber)
            assertNull(repo.profile.first().membershipPhoto)
            repo.update { it.copy(membershipNumber = "  ${"x".repeat(45)}  ", membershipPhoto = photo) }
            job.cancelAndJoin()
            job = Job()
            repo = open()
            val member = repo.profile.first()
            assertEquals("x".repeat(40), member.membershipNumber)
            assertEquals(photo, member.membershipPhoto)
            repo.update { it.copy(membershipNumber = "   ", membershipPhoto = "media/../invalid.jpg") }
            assertNull(repo.profile.first().membershipNumber)
            assertNull(repo.profile.first().membershipPhoto)
        }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun membershipPhotoReplacementAndClearRemoveOnlyTheOldCard() =
        runBlocking {
            val repo = open()
            val files = folder.newFolder()
            val bytes =
                ByteArrayOutputStream()
                    .also { Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
                    .toByteArray()

            repo.setPhoto(files, bytes::inputStream)
            val avatar = requireNotNull(repo.profile.first().photoPath)
            repo.setPhoto(files, bytes::inputStream, membership = true)
            val old = requireNotNull(repo.profile.first().membershipPhoto)
            assertTrue(ImageUrlPolicy.isLocalPhoto(old))
            assertNotNull(BitmapFactory.decodeFile(File(files, old).path))

            repo.setPhoto(files, bytes::inputStream, membership = true)
            val replacement = requireNotNull(repo.profile.first().membershipPhoto)
            assertTrue(File(files, replacement).isFile)
            assertFalse(File(files, old).exists())

            repo.setPhoto(files, null, membership = true)
            assertNull(repo.profile.first().membershipPhoto)
            assertFalse(File(files, replacement).exists())
            assertEquals(avatar, repo.profile.first().photoPath)
            assertTrue(File(files, avatar).isFile)
        }

    @Test fun deleteBodyWeightLeavesOtherDates() =
        runBlocking {
            val repo = open()
            val date = LocalDate.of(2026, 1, 1)
            repo.logBodyWeight(date, 70.0)
            repo.logBodyWeight(date.plusDays(1), 71.0)
            repo.deleteBodyWeight(BodyWeightEntity(date.plusDays(1), 71.0))
            assertEquals(listOf(BodyWeightEntity(date, 70.0)), repo.bodyWeights().first())
        }

    @Test fun corruptReadYieldsDefaultProfile() =
        runBlocking {
            File(folder.root, "profile.preferences_pb").writeBytes(byteArrayOf(-1, -1))
            assertEquals(Profile("", null, null, WeightUnit.KG, null, false), open().profile.first())
        }
}
