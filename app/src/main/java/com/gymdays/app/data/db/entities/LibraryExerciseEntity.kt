package com.gymdays.app.data.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "library_exercise")
data class LibraryExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val equipment: String?,
    val category: String?,
    val level: String?,
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String>,
    val instructions: List<String>,
    val images: List<String>,
)
