package com.gymdays.app.data.db.entities

import androidx.room.Entity
import androidx.room.Fts4

@Fts4(contentEntity = LibraryExerciseEntity::class)
@Entity(tableName = "library_exercise_fts")
data class LibraryExerciseFts(
    val name: String,
    val primaryMuscles: String,
    val equipment: String?,
)
