package com.gymdays.app.data.db

import androidx.room.TypeConverter
import com.gymdays.app.data.db.entities.ExerciseSource
import com.gymdays.app.data.db.entities.WeightKind
import kotlinx.serialization.json.Json
import java.time.LocalDate

class Converters {
    @TypeConverter fun date(value: LocalDate): String = value.toString()

    @TypeConverter fun parseDate(value: String): LocalDate = LocalDate.parse(value)

    @TypeConverter fun strings(value: List<String>): String = Json.encodeToString(value)

    @TypeConverter fun parseStrings(value: String): List<String> = Json.decodeFromString(value)

    @TypeConverter fun weightKind(value: WeightKind): String = value.name

    @TypeConverter fun parseWeightKind(value: String): WeightKind = WeightKind.valueOf(value)

    @TypeConverter fun exerciseSource(value: ExerciseSource): String = value.name

    @TypeConverter fun parseExerciseSource(value: String): ExerciseSource = ExerciseSource.valueOf(value)
}
