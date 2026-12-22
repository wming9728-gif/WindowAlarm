package cn.xmeverylucky.pane.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "habit_records")
data class HabitRecordEntity(
    @PrimaryKey
    val dateIso: String,
    val waterCount: Int,
    val standCount: Int,
)
