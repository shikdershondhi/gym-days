package com.gymdays.app.data.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(
    tableName = "cycle",
    foreignKeys = [
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("routineId")],
)
data class CycleEntity(
    @PrimaryKey val id: String,
    val routineId: String,
    val index: Int,
    val startDate: LocalDate,
    val weeks: Int,
    val endedAt: Long?,
)
