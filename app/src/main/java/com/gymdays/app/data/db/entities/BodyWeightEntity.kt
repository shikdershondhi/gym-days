package com.gymdays.app.data.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(tableName = "body_weight")
data class BodyWeightEntity(
    @PrimaryKey val date: LocalDate,
    val kg: Double,
)
