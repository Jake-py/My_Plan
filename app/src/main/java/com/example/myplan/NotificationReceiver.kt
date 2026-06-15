package com.example.myplan

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

class NotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val helper = NotificationHelper(context)
        val database = AppDatabase.getDatabase(context)
        val dao = database.scheduleDao()

        when (intent.action) {
            "ACTION_EVENT_NOTIFICATION" -> {
                val itemId = intent.getIntExtra("ITEM_ID", -1)
                if (itemId != -1) {
                    CoroutineScope(Dispatchers.IO).launch {
                        val item = dao.getItemById(itemId)
                        item?.let {
                            val title = "Now: ${it.event}"
                            val message = "Time [1]: ${it.startTime} --> ${it.endTime}"
                            helper.showNotification(title, message, it.isSoundEnabled, it.id)
                            
                            // Reschedule for next week
                            helper.scheduleNotification(it)
                        }
                    }
                }
            }
            "ACTION_DAILY_MORNING" -> {
                CoroutineScope(Dispatchers.IO).launch {
                    val dayAbbr = getCurrentDayAbbr()
                    val items = dao.getItemsByDay(dayAbbr)
                    
                    // Filter for "Method 2" items: those with startTime but no endTime (wait, request says method 2 is 'общее время')
                    // Actually, looking at the request:
                    // 1) start and finish -> Now: (plan), Time [1]: (start) -> (finish)
                    // 2) total time -> Now: (plan), Time [2]: (allocated time)
                    
                    // Let's assume Method 2 is when startTime is present but endTime is NULL (as per pickSingleTime in EditScheduleActivity)
                    val method2Items = items.filter { !it.startTime.isNullOrEmpty() && it.endTime.isNullOrEmpty() }
                    
                    method2Items.forEachIndexed { index, item ->
                        val title = "Now: ${item.event}"
                        val message = "Time [2]: ${item.startTime}"
                        helper.showNotification(title, message, item.isSoundEnabled, 100000 + item.id)
                    }
                }
            }
            Intent.ACTION_BOOT_COMPLETED -> {
                CoroutineScope(Dispatchers.IO).launch {
                    val allItems = dao.getAllItems()
                    allItems.forEach { item ->
                        if (!item.startTime.isNullOrEmpty() && !item.endTime.isNullOrEmpty()) {
                            helper.scheduleNotification(item)
                        }
                    }
                    helper.scheduleDailyMorningNotification()
                }
            }
        }
    }

    private fun getCurrentDayAbbr(): String {
        val calendar = Calendar.getInstance()
        return when (calendar.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "Пн"
            Calendar.TUESDAY -> "Вт"
            Calendar.WEDNESDAY -> "Ср"
            Calendar.THURSDAY -> "Чт"
            Calendar.FRIDAY -> "Пт"
            Calendar.SATURDAY -> "Сб"
            Calendar.SUNDAY -> "Вс"
            else -> "Пн"
        }
    }
}
