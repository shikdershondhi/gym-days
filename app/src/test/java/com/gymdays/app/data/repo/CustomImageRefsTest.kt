package com.gymdays.app.data.repo

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertThrows
import org.junit.Test

class CustomImageRefsTest : RepoFixture() {
    private val local = "media/00000000-0000-0000-0000-000000000001.jpg"

    @Test fun acceptsLocalAndAllowedRemote() {
        runBlocking {
            exercises.createCustom(
                "Example",
                emptyList(),
                listOf(local, "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/example.jpg"),
                null,
            )
        }
    }

    @Test fun rejectsUnsafeRefsAndExcessPhotos() {
        val rejected =
            listOf(
                "../x.jpg",
                "file:///x",
                "content://test/x",
                "/x.jpg",
                "http://example.test/x",
                "https://example.test/x",
            ).map { listOf(it) } +
                listOf(List(5) { local })
        rejected.forEach { refs ->
            assertThrows(
                IllegalArgumentException::class.java,
            ) { runBlocking { exercises.createCustom("Example", emptyList(), refs, null) } }
        }
    }
}
