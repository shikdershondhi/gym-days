package com.gymdays.app.data.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "exercise")
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val source: ExerciseSource,
    val libraryId: String?,
    val name: String,
    val equipmentNote: String?,
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String>,
    val equipment: String?,
    val instructions: List<String>,
    val cues: List<String>,
    val imageRefs: List<String>,
    val videoUrl: String?,
    val videoStartSeconds: Int?,
    val createdAt: Long,
    val updatedAt: Long,
)
