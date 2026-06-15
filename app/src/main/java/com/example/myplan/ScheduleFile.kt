package com.example.myplan

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "schedule_files")
data class ScheduleFile(
    @PrimaryKey val fileName: String,
    val displayName: String,
    val isMain: Boolean = false
)
