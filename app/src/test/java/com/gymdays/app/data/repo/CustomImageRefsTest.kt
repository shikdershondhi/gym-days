package com.gymdays.app.data.repo

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CustomImageRefsTest : RepoFixture() {
    private val local = "media/00000000-0000-0000-0000-000000000001.jpg"

    @Test fun acceptsLocalAndAllowedRemote() {
        runBlocking {
            val refs = listOf(local, "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/example.jpg")
            val id = exercises.createCustom("Example", emptyList(), refs, null)
            assertEquals(refs, db.exerciseDao().byId(id)?.imageRefs)
        }
    }

    @Test fun rejectsUnsafeRefsAndExcessPhotos() {
        val rejected =
            listOf(
                "../x.jpg",
                local.replaceFirst("0000", "ABCD"),
                "$local\n",
                "media/../x.jpg",
                local.replace(".jpg", ".png"),
                "file:///x",
                "content://test/x",
                "/x.jpg",
                "http://example.test/x",
                "https://example.test/x",
            ).map { listOf(it) } +
                listOf(List(5) { local }, listOf(local, "media/../x.jpg"))
        val before = catalogSize()
        rejected.forEach { refs ->
            assertThrows(
                IllegalArgumentException::class.java,
            ) { runBlocking { exercises.createCustom("Example", emptyList(), refs, null) } }
            assertEquals(before, catalogSize())
        }
    }

    private fun catalogSize() =
        db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM exercise").use {
            check(it.moveToFirst())
            it.getInt(0)
        }
}
