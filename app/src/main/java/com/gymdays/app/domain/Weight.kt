package com.gymdays.app.domain

import com.gymdays.app.data.db.entities.WeightKind
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToInt

enum class WeightUnit { KG, LB }

sealed interface WeightInput {
    data class Load(
        val kg: Double,
    ) : WeightInput

    data class Assist(
        val kg: Double,
    ) : WeightInput

    data object Bodyweight : WeightInput

    data object Empty : WeightInput
}

sealed interface ParseResult {
    data class Ok(
        val value: WeightInput,
        val entered: String,
    ) : ParseResult

    data class Error(
        val message: String,
    ) : ParseResult
}

object Weight {
    private const val KG_PER_LB = 0.45359237
    private val number = Regex("""(?:(assist\s+|a\s+|-))?(\d+(?:[.,]\d+)?|[.,]\d+)""")

    fun parse(
        text: String,
        unit: WeightUnit,
    ): ParseResult {
        val normalized = text.trim().lowercase()
        if (normalized.isEmpty()) return ParseResult.Ok(WeightInput.Empty, text)
        if (normalized == "bw" || normalized == "bodyweight") return ParseResult.Ok(WeightInput.Bodyweight, text)
        val match = number.matchEntire(normalized) ?: return ParseResult.Error("Enter a weight, BW, or assist followed by a weight.")
        val assist = match.groupValues[1].isNotEmpty()
        val amount = match.groupValues[2].replace(',', '.').toDouble()
        val kg = if (unit == WeightUnit.KG) amount else amount * KG_PER_LB
        val maximum = if (assist) 200 else 1000
        if (kg <= 0 || kg > maximum) {
            val limit = if (unit == WeightUnit.KG) "$maximum kg" else "${kotlin.math.floor(maximum / KG_PER_LB * 100) / 100} lb"
            return ParseResult.Error("Weight must be above zero and at most $limit.")
        }
        return ParseResult.Ok(if (assist) WeightInput.Assist(kg) else WeightInput.Load(kg), text)
    }

    fun kgOf(input: WeightInput): Double? =
        when (input) {
            is WeightInput.Assist -> input.kg
            is WeightInput.Load -> input.kg
            WeightInput.Bodyweight, WeightInput.Empty -> null
        }

    fun toKind(input: WeightInput): WeightKind =
        when (input) {
            is WeightInput.Assist -> WeightKind.ASSIST
            is WeightInput.Load -> WeightKind.LOAD
            WeightInput.Bodyweight -> WeightKind.BW
            WeightInput.Empty -> WeightKind.NONE
        }

    /**
     * The single definition of "the user actually interacted with this entry". Prefilled-but-skipped entries only carry
     * last time's weight (no entered text, not done) and must not be shown as logged data (grid, trend chart, history rows).
     */
    fun isTouched(
        done: Boolean,
        weightEntered: String?,
    ): Boolean = done || !weightEntered.isNullOrBlank()

    private val amount = Regex("""\d+(?:[.,]\d+)?|[.,]\d+""")

    private fun plain(value: Double): String =
        BigDecimal
            .valueOf(value)
            .setScale(2, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()

    /**
     * Text for the weight editor: exact, never the display rounding of [format]. The text originally typed wins while it
     * still describes the stored kg in [unit]; otherwise (prefilled value, or unit changed since) kg is converted to
     * [unit] and kept to 2 decimals.
     */
    fun editText(
        kg: Double?,
        kind: WeightKind,
        entered: String?,
        unit: WeightUnit,
    ): String {
        if (kind == WeightKind.BW) return "BW"
        if (kg == null || kind == WeightKind.NONE) return ""
        val typed = entered?.trim().orEmpty()
        val typedKg = if (typed.isEmpty()) null else (parse(typed, unit) as? ParseResult.Ok)?.value?.let(::kgOf)
        val typedAmount =
            if (typedKg != null && kotlin.math.abs(typedKg - kg) < 1e-9) amount.find(typed)?.value?.replace(',', '.') else null
        val number = typedAmount ?: plain(if (unit == WeightUnit.KG) kg else kg / KG_PER_LB)
        return (if (kind == WeightKind.ASSIST) "Assist " else "") + number
    }

    /** Adds [delta] to the number in [text] (keeping an "Assist " prefix), rounded to 2 decimals so no float noise leaks in. */
    fun step(
        text: String,
        delta: Double,
    ): String {
        val assist = text.trim().startsWith("assist", ignoreCase = true)
        val current =
            amount
                .find(text)
                ?.value
                ?.replace(',', '.')
                ?.toDoubleOrNull() ?: 0.0
        return (if (assist) "Assist " else "") + plain((current + delta).coerceAtLeast(0.0))
    }

    fun format(
        kg: Double?,
        kind: WeightKind,
        unit: WeightUnit,
    ): String {
        if (kind == WeightKind.BW) return "BW"
        if (kg == null || kind == WeightKind.NONE) return "—"
        val weight =
            when (unit) {
                WeightUnit.KG -> ((kg * 2).roundToInt() / 2.0).toString().removeSuffix(".0") + " kg"
                WeightUnit.LB -> (kg / KG_PER_LB).roundToInt().toString() + " lb"
            }
        return if (kind == WeightKind.ASSIST) "Assist $weight" else weight
    }
}
