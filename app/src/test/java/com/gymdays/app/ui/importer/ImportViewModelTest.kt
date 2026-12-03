package com.gymdays.app.ui.importer

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.lifecycle.SavedStateHandle
import com.gymdays.app.data.io.ExportShare
import com.gymdays.app.data.io.GymDaysReader
import com.gymdays.app.data.io.GymDaysWriter
import com.gymdays.app.data.io.ImportError
import com.gymdays.app.data.io.ImportService
import com.gymdays.app.data.io.TestProfile
import com.gymdays.app.data.io.ZipFixture
import com.gymdays.app.data.repo.RepoFixture
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream
import java.io.File

class ImportViewModelTest : RepoFixture() {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @get:Rule val temp = TemporaryFolder()
    private val profileHolder by lazy { TestProfile(temp.root, db) }
    private val profile get() = profileHolder.repo

    @After fun stopProfile() = profileHolder.close()

    private val service get() = ImportService(db, routines, profile, GymDaysReader(), clock, context)
    private val importRoot get() = File(context.cacheDir, "import")

    private fun vm(
        uri: String?,
        bytes: ByteArray? = null,
    ): ImportViewModel {
        if (uri != null && bytes != null) shadowOf(context.contentResolver).registerInputStream(Uri.parse(uri), ByteArrayInputStream(bytes))
        val args = if (uri == null) emptyMap() else mapOf("uri" to uri)
        return ImportViewModel(SavedStateHandle(args), service, ExportShare(GymDaysWriter(db, profile, context), context))
    }

    /** `load()` runs in viewModelScope (Main), so the test thread must keep idling the main looper until it finishes. */
    private fun settle(done: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (!done()) {
            check(System.currentTimeMillis() < deadline) { "timed out waiting for the view model" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
    }

    private fun ImportViewModel.loaded() {
        load()
        settle { state.value != ImportUiState.Loading }
    }

    private suspend fun routineIds() =
        db
            .routineDao()
            .observeRoutines()
            .first()
            .map { it.id }

    @Test fun previewShowsCounts() =
        runBlocking {
            val file = ZipFixture.routine(exercises = listOf(ZipFixture.exercise("e1"), ZipFixture.exercise("e2", "Row")))
            val vm = vm("content://test.provider/a", ZipFixture.routineZip(file))
            assertEquals(ImportUiState.Loading, vm.state.value)
            vm.loaded()
            assertEquals(ImportUiState.RoutineReady("Leg Day", "Test Author", dayCount = 1, exerciseCount = 2), vm.state.value)
        }

    @Test fun rejectedShowsMessage() =
        runBlocking {
            val vm = vm("content://test.provider/b", "not a gym days file".toByteArray())
            vm.loaded()
            assertEquals(ImportUiState.Rejected(ImportError.NOT_GYMDAYS.message), vm.state.value)
        }

    @Test fun newerVersionShowsItsOwnMessage() =
        runBlocking {
            val bytes = ZipFixture.routineZip(manifest = ZipFixture.manifest(version = 2))
            val vm = vm("content://test.provider/c", bytes)
            vm.loaded()
            assertEquals(ImportUiState.Rejected(ImportError.NEWER_VERSION.message), vm.state.value)
        }

    @Test fun fileSchemeRejected() =
        runBlocking {
            for (raw in listOf("file:///sdcard/x.gymdays", "http://example.com/x.gymdays")) {
                val vm = vm(raw)
                vm.loaded()
                assertEquals(ImportUiState.Rejected(ImportError.NOT_GYMDAYS.message), vm.state.value)
            }
            assertTrue(importRoot.listFiles().orEmpty().isEmpty())
        }

    @Test fun missingUriIsRejected() =
        runBlocking {
            val vm = vm(null)
            vm.loaded()
            assertEquals(ImportUiState.Rejected(ImportError.NOT_GYMDAYS.message), vm.state.value)
        }

    @Test fun restoreRequiresConfirmation() =
        runBlocking {
            val before = routineIds()
            val vm = vm("content://test.provider/d", ZipFixture.backupZip())
            vm.loaded()
            val ready = vm.state.value as ImportUiState.BackupReady
            assertTrue("2026" in ready.date)

            vm.confirmRestore() // no confirmation requested yet
            assertEquals(ready, vm.state.value)
            assertEquals(before, routineIds())

            vm.requestRestore()
            assertTrue(vm.confirmingRestore.value)
            vm.cancelRestore()
            assertFalse(vm.confirmingRestore.value)
            vm.confirmRestore() // cancelled, so still a no-op
            assertEquals(before, routineIds())

            vm.requestRestore()
            vm.confirmRestore()
            assertEquals(ImportUiState.Restored(null), vm.state.value)
            assertEquals(listOf("r1"), routineIds())
        }

    @Test fun restoreCannotBeRequestedForARoutineFile() =
        runBlocking {
            val vm = vm("content://test.provider/e", ZipFixture.routineZip())
            vm.loaded()
            vm.requestRestore()
            assertFalse(vm.confirmingRestore.value)
        }

    @Test fun confirmImportAddsTheRoutine() =
        runBlocking {
            val vm = vm("content://test.provider/f", ZipFixture.routineZip())
            vm.loaded()
            vm.confirmImport()
            val done = vm.state.value as ImportUiState.Imported
            assertEquals(
                "Leg Day",
                routines
                    .observe(done.routineId)
                    .first()!!
                    .routine.name,
            )
            assertTrue(importRoot.listFiles().orEmpty().isEmpty())
        }

    @Test fun failedImportShowsReadableMessage() =
        runBlocking {
            val vm = vm("content://test.provider/g", ZipFixture.routineZip())
            vm.loaded()
            db.openHelper.writableDatabase.execSQL("CREATE TRIGGER nope BEFORE INSERT ON routine BEGIN SELECT RAISE(ABORT, 'boom'); END")
            val before = routineIds()
            vm.confirmImport()
            assertEquals(ImportUiState.Failed("Something went wrong. Nothing was changed."), vm.state.value)
            assertEquals(before, routineIds())
        }

    @Test fun closeDiscardsStagedFilesAndLoadIsIdempotent() =
        runBlocking {
            val vm = vm("content://test.provider/h", ZipFixture.routineZip())
            vm.loaded()
            vm.loaded()
            assertEquals(1, importRoot.listFiles().orEmpty().size)
            vm.close()
            assertTrue(importRoot.listFiles().orEmpty().isEmpty())
        }

    @Test fun secondLoadWhileOneIsRunningIsIgnored() =
        runBlocking {
            val vm = vm("content://test.provider/i", ZipFixture.routineZip())
            vm.load()
            vm.load() // the first has not finished; this must not start another preview
            settle { vm.state.value != ImportUiState.Loading }
            vm.load() // finished: ignored too
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(1, importRoot.listFiles().orEmpty().size)
            assertTrue(vm.state.value is ImportUiState.RoutineReady)
        }
}
