package com.example.myplan

import java.io.InputStream

object ScheduleParser {
    fun parse(inputStream: InputStream, fileName: String): List<ScheduleItem> {
        val items = mutableListOf<ScheduleItem>()
        val reader = inputStream.bufferedReader()
        var currentDay: String? = null
        
        var tempTimeStart: String? = null
        var tempEvent: String? = null
        var tempTimeEnd: String? = null

        fun saveCurrentItem() {
            if (tempEvent != null && currentDay != null) {
                items.add(ScheduleItem(
                    fileName = fileName,
                    dayOfWeek = currentDay!!,
                    startTime = tempTimeStart,
                    endTime = tempTimeEnd,
                    event = tempEvent!!
                ))
                tempTimeStart = null
                tempEvent = null
                tempTimeEnd = null
            }
        }

        reader.forEachLine { line ->
            val trimmed = line.trim()
            when {
                trimmed.startsWith("#") -> {
                    saveCurrentItem()
                    currentDay = trimmed.substringAfter("#").trim()
                }
                trimmed.startsWith("-") -> {
                    tempTimeStart = trimmed.substringAfter("-").trim().removeSurrounding("[", "]").takeIf { it.isNotBlank() }
                }
                trimmed.startsWith("=") -> {
                    tempEvent = trimmed.substringAfter("=").trim().removeSurrounding("[", "]").takeIf { it.isNotBlank() }
                }
                trimmed.startsWith("+") -> {
                    tempTimeEnd = trimmed.substringAfter("+").trim().removeSurrounding("[", "]").takeIf { it.isNotBlank() }
                    saveCurrentItem()
                }
            }
        }
        saveCurrentItem()
        
        return items
    }
}
