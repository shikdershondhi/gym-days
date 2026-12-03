package com.gymdays.app.ui.settings

import com.gymdays.app.data.io.TestProfile
import com.gymdays.app.data.library.LibraryRepository
import com.gymdays.app.data.repo.RepoFixture
import com.gymdays.app.data.seed.AssetReader
import com.gymdays.app.data.seed.BuiltInSeeder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.robolectric.RuntimeEnvironment

class SettingsViewModelTest : RepoFixture() {
    @get:Rule val folder = TemporaryFolder()
    private val profile by lazy { TestProfile(folder.root, db) }
    private val context: android.content.Context get() = RuntimeEnvironment.getApplication()

    @After fun closeProfile() = profile.close()

    private val assets = AssetReader { context.assets.open(it) }
    private val vm get() =
        SettingsViewModel(
            profile.repo,
            LibraryRepository(db.libraryDao(), assets) {
                error("offline")
            },
            BuiltInSeeder(db, assets, profile.repo),
            context,
        )

    @Test fun refreshFailureShowsReason() =
        runBlocking {
            assertEquals("offline", vm.refresh())
        }

    @Test fun addFreshCopyCreatesRoutine() =
        runBlocking {
            val before =
                db
                    .routineDao()
                    .observeRoutines()
                    .first()
                    .size
            vm.addCopy()
            assertEquals(
                before + 1,
                db
                    .routineDao()
                    .observeRoutines()
                    .first()
                    .size,
            )
        }
}
