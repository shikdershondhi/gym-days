package com.gymdays.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionCompareTest {
    @Test
    fun comparesNumericComponentsAndIgnoresBuildMetadata() {
        assertEquals(0, compareVersions("v1.2.0", "1.2.0+build.1"))
        assertTrue(compareVersions("1.9.99", "1.10.0")!! < 0)
        assertTrue(compareVersions("1.2.1", "1.2.0")!! > 0)
        assertTrue(compareVersions("2.0.0", "1.9999999999999999999999.0")!! > 0)
    }

    @Test
    fun appliesSemVerPrereleasePrecedence() {
        val ordered =
            listOf("1.0.0-alpha", "1.0.0-alpha.1", "1.0.0-alpha.beta", "1.0.0-beta.2", "1.0.0-beta.11", "1.0.0", "1.0.1-rc.1")
        ordered.zipWithNext().forEach { (older, newer) ->
            assertTrue(compareVersions(older, newer)!! < 0)
            assertTrue(compareVersions(newer, older)!! > 0)
        }
    }

    @Test
    fun rejectsMalformedVersionsOnEitherSide() {
        listOf("", "v", "1.2", "v01.2.0", "1.2.0-01", "1.2.0-rc.", "1.2.0+", "v1.2.0/other", " 1.2.0").forEach { malformed ->
            assertNull(malformed, compareVersions(malformed, "1.2.0"))
            assertNull(malformed, compareVersions("1.2.0", malformed))
        }
    }
}
