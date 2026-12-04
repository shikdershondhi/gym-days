package com.gymdays.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SmokeTest {
    @Test
    fun appIdIsGymDays() {
        assertEquals("com.gymdays.app", BuildConfig.APPLICATION_ID)
    }
}
