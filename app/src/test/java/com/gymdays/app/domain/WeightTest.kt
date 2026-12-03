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

    @Test fun rangeErrorNamesKgLimit() {
        assertEquals("Weight must be above zero and at most 1000 kg.", (Weight.parse("0", KG) as ParseResult.Error).message)
        assertEquals("Weight must be above zero and at most 200 kg.", (Weight.parse("assist 250", KG) as ParseResult.Error).message)
    }

    @Test fun rangeErrorNamesLbLimit() {
        assertEquals("Weight must be above zero and at most 2204.62 lb.", (Weight.parse("9999", LB) as ParseResult.Error).message)
        assertEquals("Weight must be above zero and at most 440.92 lb.", (Weight.parse("assist 9999", LB) as ParseResult.Error).message)
    }

    @Test fun editTextKeepsExactKgWithoutEnteredText() {
        val text = Weight.editText(21.25, WeightKind.LOAD, null, KG)
        assertEquals("21.25", text)
        assertEquals(21.25, Weight.kgOf((Weight.parse(text, KG) as ParseResult.Ok).value)!!, 0.0)
    }

    @Test fun editTextKeepsExactLbWithoutEnteredText() {
        val kg = 102.5 * 0.45359237
        val text = Weight.editText(kg, WeightKind.LOAD, null, LB)
        assertEquals("102.5", text)
        assertEquals(kg, Weight.kgOf((Weight.parse(text, LB) as ParseResult.Ok).value)!!, 0.0)
    }

    @Test fun editTextPrefersEnteredTextWhenUnitUnchanged() {
        assertEquals("21.25", Weight.editText(21.25, WeightKind.LOAD, " 21,25 ", KG))
        assertEquals("Assist 12.5", Weight.editText(12.5, WeightKind.ASSIST, "assist 12.5", KG))
    }

    @Test fun editTextConvertsWhenUnitChangedSinceEntry() {
        // "102.5" was typed in lb; viewed in kg the entered text no longer matches the stored kg.
        assertEquals("46.49", Weight.editText(102.5 * 0.45359237, WeightKind.LOAD, "102.5", KG))
    }

    @Test fun editTextForBodyweightAndEmpty() {
        assertEquals("BW", Weight.editText(null, WeightKind.BW, "bw", KG))
        assertEquals("", Weight.editText(null, WeightKind.NONE, null, KG))
    }

    @Test fun stepRoundsAwayFloatNoise() {
        assertEquals("3.3", Weight.step("1.1", 2.2))
        assertEquals("Assist 17.5", Weight.step("Assist 20", -2.5))
        assertEquals("2.5", Weight.step("", 2.5))
        assertEquals("0", Weight.step("1", -2.5))
    }
}
