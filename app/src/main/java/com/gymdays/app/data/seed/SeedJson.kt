package com.gymdays.app.data.seed

import kotlinx.serialization.Serializable
import java.io.InputStream

fun interface AssetReader {
    fun open(path: String): InputStream
}

@Serializable
internal data class SeedJson(
    val days: List<SeedDay>,
)

@Serializable
internal data class SeedDay(
    val name: String,
    val focus: String,
    val exercises: List<SeedExercise>,
)

@Serializable
internal data class SeedExercise(
    val key: String,
    val libraryId: String?,
    val name: String,
    val sets: Int,
    val reps: Int,
    val equipmentNote: String,
    val equipment: String?,
    val instructions: List<String>,
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String>,
    val cues: List<String>,
    val videoUrl: String,
)
