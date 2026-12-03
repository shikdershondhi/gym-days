package com.gymdays.app.ui.guide

import androidx.lifecycle.SavedStateHandle
import com.gymdays.app.data.db.entities.LibraryExerciseEntity
import com.gymdays.app.data.library.LibraryFetcher
import com.gymdays.app.data.library.LibraryRepository
import com.gymdays.app.data.repo.RepoFixture
import com.gymdays.app.data.seed.AssetReader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideViewModelTest : RepoFixture() {
    private val library = LibraryRepository(db.libraryDao(), AssetReader { error("unused") }, LibraryFetcher { error("unused") })
    private val url = "https://youtu.be/abcdefghijk?t=13s"

    private fun model(id: String = exercise) = GuideViewModel(SavedStateHandle(mapOf("exerciseId" to id)), exercises, library)

    @Test fun pasteValidLinkPinsVideo() =
        runBlocking {
            val vm = model()
            assertTrue(vm.pasteLink(url))
            assertEquals(
                13,
                vm.ui
                    .first()!!
                    .video!!
                    .startSeconds,
            )
        }

    @Test fun pasteInvalidLinkKeepsOld() =
        runBlocking {
            val vm = model()
            vm.pasteLink(url)
            assertFalse(vm.pasteLink("invalid"))
            assertEquals(
                "abcdefghijk",
                vm.ui
                    .first()!!
                    .video!!
                    .videoId,
            )
        }

    @Test fun removeVideoClears() =
        runBlocking {
            val vm = model()
            vm.pasteLink(url)
            vm.removeVideo()
            assertNull(vm.ui.first()!!.video)
        }

    @Test fun disallowedImageUrlFiltered() =
        runBlocking {
            val refs =
                listOf(
                    "https://example.org/a.jpg",
                    "file:///anything",
                    "content://media/external/1",
                    "asset://builtin/images/../secret.jpg",
                    "asset://other/0.jpg",
                )
            val id = exercise
            db.exerciseDao().upsert(requireNotNull(db.exerciseDao().byId(id)).copy(imageRefs = refs))
            assertTrue(
                model(id)
                    .ui
                    .first()!!
                    .images
                    .isEmpty(),
            )
        }

    @Test fun allowedImagesKept() =
        runBlocking {
            val allowed =
                listOf(
                    "asset://builtin/images/curl/0.jpg",
                    "media/00000000-0000-0000-0000-000000000001.jpg",
                    "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/Curl/0.jpg",
                )
            val id = exercise
            db.exerciseDao().upsert(requireNotNull(db.exerciseDao().byId(id)).copy(imageRefs = allowed + "https://example.org/a.jpg"))
            assertEquals(allowed, model(id).ui.first()!!.images)
        }

    @Test fun libraryDetailsFillMissingInstructions() =
        runBlocking {
            db.libraryDao().replaceAll(
                listOf(
                    LibraryExerciseEntity(
                        "Example_Row",
                        "Example Row",
                        "cable",
                        null,
                        null,
                        listOf("lats"),
                        emptyList(),
                        listOf("Pull the handle to your waist."),
                        emptyList(),
                    ),
                ),
            )
            val id = exercises.fromLibrary("Example_Row")
            val bare = exercises.get(id).first()!!
            exercises.update(bare.copy(instructions = emptyList(), primaryMuscles = emptyList()))
            val ui = model(id).ui.first()!!
            assertEquals(listOf("Pull the handle to your waist."), ui.instructions)
            assertEquals(listOf("lats"), ui.primaryMuscles)
        }

    @Test fun searchUrlUsesExerciseName() =
        runBlocking {
            assertTrue(model().searchUrl().startsWith("https://www.youtube.com/results?search_query=Curl"))
        }

    @Test fun missingExerciseEmitsNull() =
        runBlocking {
            assertNull(model("missing").ui.first())
        }
}
