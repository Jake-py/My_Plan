package com.example.myplan

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedule_items WHERE fileName = :fileName ORDER BY id ASC")
    fun getItemsByFile(fileName: String): Flow<List<ScheduleItem>>

    @Query("SELECT * FROM schedule_items WHERE id = :id")
    suspend fun getItemById(id: Int): ScheduleItem?

    @Query("SELECT * FROM schedule_items")
    suspend fun getAllItems(): List<ScheduleItem>

    @Query("SELECT * FROM schedule_items WHERE dayOfWeek = :dayAbbr")
    suspend fun getItemsByDay(dayAbbr: String): List<ScheduleItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<ScheduleItem>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: ScheduleItem): Long

    @Update
    suspend fun updateItem(item: ScheduleItem)

    @Delete
    suspend fun deleteItem(item: ScheduleItem)

    @Query("DELETE FROM schedule_items WHERE fileName = :fileName")
    suspend fun deleteItemsByFile(fileName: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFile(file: ScheduleFile)

    @Query("SELECT * FROM schedule_files")
    fun getAllFiles(): Flow<List<ScheduleFile>>

    @Query("SELECT * FROM schedule_files WHERE isMain = 1 LIMIT 1")
    suspend fun getMainFile(): ScheduleFile?

    @Transaction
    suspend fun setMainFile(fileName: String) {
        clearMainFiles()
        markFileAsMain(fileName)
    }

    @Query("UPDATE schedule_files SET isMain = 0")
    suspend fun clearMainFiles()

    @Query("UPDATE schedule_files SET isMain = 1 WHERE fileName = :fileName")
    suspend fun markFileAsMain(fileName: String)

    @Query("DELETE FROM schedule_files WHERE fileName = :fileName")
    suspend fun deleteFileRecord(fileName: String)
}
