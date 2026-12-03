package com.gymdays.app.domain

import com.gymdays.app.data.db.entities.WeightKind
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
