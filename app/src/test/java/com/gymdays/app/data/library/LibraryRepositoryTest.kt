package com.gymdays.app.data.library

import androidx.room.Room
import com.gymdays.app.data.db.GymDaysDatabase
import com.gymdays.app.data.seed.AssetReader
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class LibraryRepositoryTest {
    private val context = RuntimeEnvironment.getApplication()
    private val db = Room.inMemoryDatabaseBuilder(context, GymDaysDatabase::class.java).allowMainThreadQueries().build()
    private var reads = 0
    private var fetch: () -> String = { error("unexpected network call") }
    private val repo =
        LibraryRepository(
            db.libraryDao(),
            AssetReader {
                reads++
                context.assets.open(it)
            },
            LibraryFetcher { fetch().toByteArray() },
        )

    @After fun close() = db.close()

    @Test fun ensureLoadedImportsBundle() =
        runBlocking {
            repo.ensureLoaded()
            repo.ensureLoaded()
            assertEquals(876, db.libraryDao().count())
            assertEquals(1, reads)
        }

    @Test fun searchPrefixFindsLatPulldown() =
        runBlocking {
            repo.ensureLoaded()
            assertTrue(repo.search("lat pull").any { it.id == "Wide-Grip_Lat_Pulldown" })
        }

    @Test fun searchStripsFtsOperators() =
        runBlocking {
            repo.ensureLoaded()
            assertEquals(repo.search("curl"), repo.search("curl\" OR *"))
        }

    @Test fun filterByEquipment() =
        runBlocking {
            repo.ensureLoaded()
            val results = repo.search("", equipment = "barbell")
            assertTrue(results.isNotEmpty() && results.size <= 50)
            assertTrue(results.all { it.equipment == "barbell" })
        }

    private fun sample(image: String = "Curl/0.jpg") =
        (1..120).joinToString(prefix = "[", postfix = "]") {
            """{"id":"id$it","name":"Sample $it","images":["$image"],"unknown":true}"""
        }

    @Test fun refreshReplacesOnValidData() =
        runBlocking {
            repo.ensureLoaded()
            fetch = { sample() }
            assertEquals(RefreshResult.Updated(120), repo.refresh())
            assertEquals(120, db.libraryDao().count())
            assertNotNull(repo.byId("id1"))
        }

    private fun rejects(block: () -> String) =
        runBlocking {
            repo.ensureLoaded()
            fetch = block
            assertTrue(repo.refresh() is RefreshResult.Failed)
            assertEquals(876, db.libraryDao().count())
            assertNotNull(repo.byId("Wide-Grip_Lat_Pulldown"))
        }

    @Test fun refreshKeepsOldOnInvalidJson() = rejects { "broken" }

    @Test fun refreshKeepsOldOnTooFewItems() = rejects { "[]" }

    @Test fun refreshKeepsOldOnFetchError() = rejects { throw IOException() }

    @Test fun refreshRejectsPolicyOnlyImagePath() =
        runBlocking {
            repo.ensureLoaded()
            val before = db.libraryDao().sorted()
            assertEquals(876, before.size)
            fetch = { sample("../0.jpg") }
            assertTrue(repo.refresh() is RefreshResult.Failed)
            assertEquals(before, db.libraryDao().sorted())
        }

    @Test fun refreshRejectsTraversalImagePath() = rejects { sample("../x/0.jpg") }

    @Test fun invalidCatalogIdRejectsEntireRefresh() = rejects { sample().replace("id1", "bad/id1") }

    @Test fun hangingRefreshReleasesMutex() =
        kotlinx.coroutines.test.runTest {
            val hanging =
                LibraryRepository(
                    db.libraryDao(),
                    AssetReader { context.assets.open(it) },
                    LibraryFetcher { kotlinx.coroutines.awaitCancellation() },
                )
            assertEquals(RefreshResult.Failed("Exercise library refresh timed out. Try again."), hanging.refresh())
            assertEquals(RefreshResult.Updated(876), hanging.ensureLoaded())
        }
}
