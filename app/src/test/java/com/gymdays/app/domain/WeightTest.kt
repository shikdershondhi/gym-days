package com.gymdays.app.domain

import com.gymdays.app.data.db.entities.WeightKind
import com.gymdays.app.domain.WeightUnit.KG
import com.gymdays.app.domain.WeightUnit.LB
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeightTest {
    @Test fun parsesPlainKg() {
        assertEquals(ParseResult.Ok(WeightInput.Load(40.0), "40"), Weight.parse("40", KG))
    }

    @Test fun parsesCommaDecimal() {
        assertEquals(40.5, Weight.kgOf((Weight.parse("40,5", KG) as ParseResult.Ok).value))
    }

    @Test fun parsesBodyweightAnyCase() {
        assertEquals(ParseResult.Ok(WeightInput.Bodyweight, " BW "), Weight.parse(" BW ", KG))
    }

    @Test fun parsesAssistInLb() {
        assertEquals(25 * 0.45359237, Weight.kgOf((Weight.parse("assist 25", LB) as ParseResult.Ok).value)!!, 1e-9)
    }

    @Test fun minusMeansAssist() {
        assertEquals(WeightInput.Assist(5.0), (Weight.parse("-5", KG) as ParseResult.Ok).value)
    }

    @Test fun emptyIsEmpty() {
        assertEquals(WeightInput.Empty, (Weight.parse("", KG) as ParseResult.Ok).value)
    }

    @Test fun rejectsZero() {
        assertTrue(Weight.parse("0", KG) is ParseResult.Error)
    }

    @Test fun rejectsHuge() {
        assertTrue(Weight.parse("1e9", KG) is ParseResult.Error)
    }

    @Test fun rejectsGarbage() {
        assertTrue(Weight.parse("forty", KG) is ParseResult.Error)
    }

    @Test fun formatsInPreferredUnit() {
        assertEquals("88 lb", Weight.format(40.0, WeightKind.LOAD, LB))
    }

    @Test fun formatsAssist() {
        assertEquals("Assist 25 kg", Weight.format(25.0, WeightKind.ASSIST, KG))
    }
}
