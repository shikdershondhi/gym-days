package com.gymdays.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageUrlPolicyTest {
    private val base = "https://raw.githubusercontent.com"

    @Test fun allowsFreeExerciseDb() {
        assertTrue(ImageUrlPolicy.isAllowedRemote("$base/yuhonas/free-exercise-db/main/exercises/Test/0.jpg"))
    }

    @Test fun allowsIllustrations() {
        assertTrue(ImageUrlPolicy.isAllowedRemote("$base/hitmanrepo/open-exercise-illustrations/main/images/test.jpg"))
    }

    @Test fun rejectsOtherRepo() {
        assertFalse(ImageUrlPolicy.isAllowedRemote("$base/yuhonas/other/main/test.jpg"))
    }

    @Test fun rejectsHttp() {
        assertFalse(ImageUrlPolicy.isAllowedRemote("http://raw.githubusercontent.com/yuhonas/free-exercise-db/main/test.jpg"))
    }

    @Test fun rejectsLookalikeHost() {
        assertFalse(ImageUrlPolicy.isAllowedRemote("$base.evil.com/yuhonas/free-exercise-db/main/test.jpg"))
    }

    @Test fun rejectsTraversal() {
        assertFalse(ImageUrlPolicy.isAllowedRemote("$base/yuhonas/free-exercise-db/%2e%2e/other/test.jpg"))
    }

    @Test fun buildsImageUrl() {
        assertEquals("$base/yuhonas/free-exercise-db/main/exercises/3_4_Sit-Up/0.jpg", ImageUrlPolicy.freeExerciseDbUrl("3_4_Sit-Up/0.jpg"))
    }
}
