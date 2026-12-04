package com.gymdays.app.data.profile

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import com.gymdays.app.data.db.GymDaysDatabase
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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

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

    @Test fun corruptReadYieldsDefaultProfile() =
        runBlocking {
            File(folder.root, "profile.preferences_pb").writeBytes(byteArrayOf(-1, -1))
            assertEquals(Profile("", null, null, WeightUnit.KG, null, false), open().profile.first())
        }
}
