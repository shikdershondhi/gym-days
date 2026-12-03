package com.gymdays.app.data.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "routine")
data class RoutineEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String?,
    val author: String?,
    val cycleWeeks: Int,
    val isActive: Boolean,
    val builtInKey: String?,
    val createdAt: Long,
    val updatedAt: Long,
)
