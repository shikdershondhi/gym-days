package com.gymdays.app.ui.settings

import coil3.SingletonImageLoader
import com.gymdays.app.data.io.TestProfile
import com.gymdays.app.data.library.LibraryRepository
import com.gymdays.app.data.repo.RepoFixture
import com.gymdays.app.data.seed.AssetReader
import com.gymdays.app.data.seed.BuiltInSeeder
import com.gymdays.app.domain.WeightUnit
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.robolectric.RuntimeEnvironment
import java.io.File

class SettingsViewModelTest : RepoFixture() {
    @get:Rule val folder = TemporaryFolder()
    private val profile by lazy { TestProfile(folder.root, db) }
    private val context: android.content.Context get() = RuntimeEnvironment.getApplication()

    @After fun closeProfile() = profile.close()

    private val assets = AssetReader { context.assets.open(it) }

    private fun model(
        seedAssets: AssetReader = assets,
        fetch: suspend () -> ByteArray = { error("offline") },
    ) = SettingsViewModel(
        profile.repo,
        LibraryRepository(db.libraryDao(), assets) { fetch() },
        BuiltInSeeder(db, seedAssets, profile.repo),
        context,
    )

    @Test fun refreshFailureShowsReason() =
        runBlocking {
            assertEquals("offline", model().refresh())
        }

    @Test fun concurrentCopyRequestsCreateOneRoutine() =
        runBlocking {
            val entered = kotlinx.coroutines.CompletableDeferred<Unit>()
            val release = java.util.concurrent.CountDownLatch(1)
            val vm =
                model(
                    seedAssets =
                        AssetReader { path ->
                            entered.complete(Unit)
                            check(release.await(10, java.util.concurrent.TimeUnit.SECONDS))
                            assets.open(path)
                        },
                )
            val before =
                db
                    .routineDao()
                    .observeRoutines()
                    .first()
                    .size
            val first = async(start = CoroutineStart.UNDISPATCHED) { vm.addCopy() }
            kotlinx.coroutines.withTimeout(10000) { entered.await() }
            try {
                assertTrue(vm.busy.value)
                assertNull(vm.addCopy())
                assertNull(vm.refresh())
                assertNull(vm.clearCache())
            } finally {
                release.countDown()
            }
            val confirmation = first.await()
            assertTrue(!vm.busy.value)
            assertEquals(
                before + 1,
                db
                    .routineDao()
                    .observeRoutines()
                    .first()
                    .size,
            )
            assertTrue(confirmation != vm.addCopy())
        }

    @Test fun unitSwitchPersists() =
        runBlocking {
            profile.repo.logBodyWeight(date, 70.5)
            model().setUnit(WeightUnit.LB)
            assertEquals(
                WeightUnit.LB,
                profile.repo.profile
                    .first()
                    .unit,
            )
            assertEquals(
                70.5,
                profile.repo
                    .bodyWeights()
                    .first()
                    .single()
                    .kg,
                0.0,
            )
        }

    @Test fun refreshReportsUpdatedCount() =
        runBlocking {
            val bytes =
                (1..100)
                    .joinToString(
                        prefix = "[",
                        postfix = "]",
                    ) { """{"id":"s$it","name":"Sample $it","images":[]}""" }
                    .encodeToByteArray()
            assertEquals("Updated: 100 exercises", model { bytes }.refresh())
        }

    @Test fun clearCacheOnlyClearsCoilEntries() =
        runBlocking {
            val cache = requireNotNull(SingletonImageLoader.get(context).diskCache)
            val editor = requireNotNull(cache.openEditor("fixture"))
            editor.data.toFile().writeText("cached")
            editor.commit()
            requireNotNull(cache.openSnapshot("fixture")).close()
            val unrelated = File(context.cacheDir, "other-cache").apply { writeText("keep") }
            val privateFile = File(context.filesDir, "photo-fixture").apply { writeText("keep") }
            model().clearCache()
            assertNull(cache.openSnapshot("fixture"))
            assertEquals("keep", unrelated.readText())
            assertEquals("keep", privateFile.readText())
        }

    @Test fun addFreshCopyCreatesRoutine() =
        runBlocking {
            val before =
                db
                    .routineDao()
                    .observeRoutines()
                    .first()
                    .size
            val vm = model()
            vm.addCopy()
            val catalogSize = db.exerciseDao().allExerciseRows().size
            assertTrue(catalogSize > 1)
            val secondConfirmation = vm.addCopy()
            assertEquals(catalogSize, db.exerciseDao().allExerciseRows().size)
            assertTrue(secondConfirmation.orEmpty().contains("X-Treme 2-Month"))
            assertEquals(
                before + 2,
                db
                    .routineDao()
                    .observeRoutines()
                    .first()
                    .size,
            )
        }
}
