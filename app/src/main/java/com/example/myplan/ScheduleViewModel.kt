package com.example.myplan

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.InputStream

class ScheduleViewModel(application: Application, private val dao: ScheduleDao) : AndroidViewModel(application) {

    private val notificationHelper = NotificationHelper(application)

    val dayMap = mapOf(
        "Пн" to "Понедельник",
        "Вт" to "Вторник",
        "Ср" to "Среда",
        "Чт" to "Четверг",
        "Пт" to "Пятница",
        "Сб" to "Суббота",
        "Вс" to "Воскресенье"
    )
    val daysOrder = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

    private val _currentFileName = MutableStateFlow<String?>(null)
    val currentFileName: StateFlow<String?> = _currentFileName

    private val _isEditorMode = MutableStateFlow(false)
    fun setEditorMode(enabled: Boolean) { _isEditorMode.value = enabled }

    @OptIn(ExperimentalCoroutinesApi::class)
    val smartScheduleListItems = combine(_currentFileName, _isEditorMode) { fileName, isEditor ->
        fileName to isEditor
    }.flatMapLatest { (fileName, isEditor) ->
        if (fileName == null) flowOf(emptyList())
        else dao.getItemsByFile(fileName).map { items ->
            buildListItemList(items, isEditor)
        }
    }

    // Локальный список для редактирования
    private val _editList = MutableStateFlow<List<ScheduleListItem>>(emptyList())
    val editList: StateFlow<List<ScheduleListItem>> = _editList

    private fun buildListItemList(items: List<ScheduleItem>, isEditor: Boolean): List<ScheduleListItem> {
        val grouped = items.groupBy { it.dayOfWeek }
        val list = mutableListOf<ScheduleListItem>()
        
        daysOrder.forEach { dayAbbr ->
            val dayItems = grouped[dayAbbr] ?: emptyList()
            if (isEditor || dayItems.isNotEmpty()) {
                list.add(ScheduleListItem.DayHeader(dayMap[dayAbbr] ?: dayAbbr))
                list.addAll(dayItems.map { ScheduleListItem.Event(it) })
                if (isEditor) list.add(ScheduleListItem.DayFooter(dayAbbr))
            }
        }
        return list
    }

    fun startEditing(fileName: String) {
        _currentFileName.value = fileName
        _isEditorMode.value = true
        viewModelScope.launch {
            dao.getItemsByFile(fileName).first().let { items ->
                _editList.value = buildListItemList(items, true)
            }
        }
    }

    val allFiles = dao.getAllFiles()
    private val _navigateToEditor = MutableSharedFlow<String>()
    val navigateToEditor = _navigateToEditor.asSharedFlow()

    init {
        loadMainFile()
        notificationHelper.scheduleDailyMorningNotification()
    }

    private fun loadMainFile() {
        viewModelScope.launch {
            val mainFile = dao.getMainFile()
            if (mainFile != null && _currentFileName.value == null) {
                _currentFileName.value = mainFile.fileName
            }
        }
    }

    fun selectFile(fileName: String) { _currentFileName.value = fileName }

    fun createNewFile(displayName: String) {
        viewModelScope.launch {
            val fullFileName = "$displayName.txt"
            val isFirst = dao.getAllFiles().first().isEmpty()
            dao.insertFile(ScheduleFile(fullFileName, displayName, isMain = isFirst))
            if (_currentFileName.value == null || isFirst) _currentFileName.value = fullFileName
            _navigateToEditor.emit(fullFileName)
        }
    }

    fun parseAndSaveSchedule(inputStream: InputStream, fullFileName: String) {
        viewModelScope.launch {
            val items = ScheduleParser.parse(inputStream, fullFileName)
            if (items.isNotEmpty()) {
                val isFirst = dao.getAllFiles().first().isEmpty()
                dao.insertFile(ScheduleFile(fullFileName, fullFileName.removeSuffix(".txt"), isMain = isFirst))
                dao.deleteItemsByFile(fullFileName)
                dao.insertItems(items)
                if (_currentFileName.value == null || isFirst) _currentFileName.value = fullFileName
                items.forEach { if (!it.startTime.isNullOrEmpty() && !it.endTime.isNullOrEmpty()) notificationHelper.scheduleNotification(it) }
            }
        }
    }

    fun deleteFile(fileName: String) {
        viewModelScope.launch {
            dao.getItemsByFile(fileName).first().forEach { notificationHelper.cancelNotification(it.id) }
            dao.deleteItemsByFile(fileName)
            dao.deleteFileRecord(fileName)
            if (_currentFileName.value == fileName) _currentFileName.value = dao.getMainFile()?.fileName
        }
    }

    fun setAsMain(fileName: String) { viewModelScope.launch { dao.setMainFile(fileName) } }

    // --- Методы для работы с локальным списком (БЕЗ сохранения в БД) ---

    fun updateLocalEventText(eventId: Int, newText: String) {
        _editList.value = _editList.value.map { item ->
            if (item is ScheduleListItem.Event && item.item.id == eventId) {
                ScheduleListItem.Event(item.item.copy(event = newText))
            } else item
        }
    }

    fun updateLocalEventTime(eventId: Int, start: String?, end: String?) {
        _editList.value = _editList.value.map { item ->
            if (item is ScheduleListItem.Event && item.item.id == eventId) {
                ScheduleListItem.Event(item.item.copy(startTime = start, endTime = end))
            } else item
        }
    }

    fun updateLocalNotificationSettings(eventId: Int, sound: Boolean, mins: Int) {
        _editList.value = _editList.value.map { item ->
            if (item is ScheduleListItem.Event && item.item.id == eventId) {
                ScheduleListItem.Event(item.item.copy(isSoundEnabled = sound, remindMinutesBefore = mins))
            } else item
        }
    }

    fun addLocalNewPlan(dayAbbr: String) {
        val fileName = _currentFileName.value ?: return
        val tempId = -(System.currentTimeMillis() % 1000000).toInt()
        val newItem = ScheduleListItem.Event(ScheduleItem(id = tempId, fileName = fileName, dayOfWeek = dayAbbr, startTime = null, endTime = null, event = ""))
        val newList = _editList.value.toMutableList()
        val footerIndex = newList.indexOfFirst { it is ScheduleListItem.DayFooter && it.dayAbbr == dayAbbr }
        if (footerIndex != -1) newList.add(footerIndex, newItem) else newList.add(newItem)
        _editList.value = newList
    }

    fun deleteLocalItem(eventId: Int) {
        _editList.value = _editList.value.filter { !(it is ScheduleListItem.Event && it.item.id == eventId) }
    }

    // --- ФИНАЛЬНОЕ СОХРАНЕНИЕ ---
    fun saveChanges() {
        val fileName = _currentFileName.value ?: return
        viewModelScope.launch {
            // 1. Отменяем старые уведомления
            dao.getItemsByFile(fileName).first().forEach { notificationHelper.cancelNotification(it.id) }
            
            // 2. Очищаем старые данные и записываем новые
            dao.deleteItemsByFile(fileName)
            val itemsToSave = _editList.value.filterIsInstance<ScheduleListItem.Event>().map { it.item.copy(id = 0) }
            dao.insertItems(itemsToSave)
            
            // 3. Планируем новые уведомления
            dao.getItemsByFile(fileName).first().forEach { 
                if (!it.startTime.isNullOrEmpty() && !it.endTime.isNullOrEmpty()) {
                    notificationHelper.scheduleNotification(it)
                }
            }
        }
    }

    @Deprecated("Use local methods", ReplaceWith("updateLocalEventText"))
    fun updateEventText(item: ScheduleItem, text: String) {}
    @Deprecated("Use local methods", ReplaceWith("updateLocalEventTime"))
    fun updateEventTime(item: ScheduleItem, s: String?, e: String?) {}
    @Deprecated("Use local methods", ReplaceWith("addLocalNewPlan"))
    fun addNewPlan(day: String) {}
    @Deprecated("Use local methods", ReplaceWith("deleteLocalItem"))
    fun deleteItem(item: ScheduleItem) {}
}
