package com.example.myplan

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "schedule_items")
data class ScheduleItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val fileName: String, // Which file this item belongs to
    val dayOfWeek: String, // Пн, Вт, etc.
    val startTime: String?,
    val endTime: String?,
    val event: String,
    val isSoundEnabled: Boolean = true,
    val remindMinutesBefore: Int = 10
)
