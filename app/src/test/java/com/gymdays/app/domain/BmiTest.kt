package com.gymdays.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BmiTest {
    @Test fun computesFromKilogramsAndCentimetres() {
        assertEquals(22.857142857, requireNotNull(Bmi.compute(70.0, 175)), 0.000001)
    }

    @Test fun rejectsMissingHeightAndInvalidMeasurements() {
        assertNull(Bmi.compute(70.0, null))
        assertNull(Bmi.compute(70.0, 0))
        assertNull(Bmi.compute(70.0, -175))
        assertNull(Bmi.compute(Double.NaN, 175))
        assertNull(Bmi.compute(0.0, 175))
    }

    @Test fun categoryUsesUnroundedBoundaries() {
        assertEquals(Bmi.Category.UNDERWEIGHT, Bmi.category(18.49))
        assertEquals(Bmi.Category.NORMAL, Bmi.category(18.5))
        assertEquals(Bmi.Category.NORMAL, Bmi.category(24.99))
        assertEquals(Bmi.Category.OVERWEIGHT, Bmi.category(25.0))
        assertEquals(Bmi.Category.OVERWEIGHT, Bmi.category(29.99))
        assertEquals(Bmi.Category.OBESE, Bmi.category(30.0))
    }
}
