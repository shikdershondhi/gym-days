package com.gymdays.app.data.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "session_entry",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = RoutineExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineExerciseId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("sessionId"), Index("routineExerciseId"), Index("exerciseId")],
)
data class SessionEntryEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val routineExerciseId: String?,
    val exerciseId: String,
    val exerciseNameSnapshot: String,
    val done: Boolean,
    val weightKg: Double?,
    val weightEntered: String?,
    val weightKind: WeightKind,
    val note: String?,
)
