package com.gymdays.app.data.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(
    tableName = "session",
    foreignKeys = [
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = RoutineDayEntity::class,
            parentColumns = ["id"],
            childColumns = ["dayId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(entity = CycleEntity::class, parentColumns = ["id"], childColumns = ["cycleId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("routineId"), Index("dayId"), Index("cycleId"), Index(value = ["dayId", "date"], unique = true)],
)
data class SessionEntity(
    @PrimaryKey val id: String,
    val routineId: String,
    val dayId: String,
    val cycleId: String,
    val date: LocalDate,
    val startedAt: Long,
    val finishedAt: Long?,
    val note: String?,
)
