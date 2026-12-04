package com.gymdays.app.data.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "week_note",
    primaryKeys = ["cycleId", "dayId", "week"],
    foreignKeys = [
        ForeignKey(
            entity = CycleEntity::class,
            parentColumns = ["id"],
            childColumns = ["cycleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("cycleId")],
)
data class WeekNoteEntity(
    val cycleId: String,
    val dayId: String,
    val week: Int,
    val text: String,
)
