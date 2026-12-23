package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Query(
        "SELECT * FROM tasks " +
            "WHERE scheduledDateEpochDay = :epochDay " +
            "ORDER BY isCompleted ASC, sortOrder ASC, id ASC"
    )
    fun observeTasksForDate(epochDay: Long): Flow<List<TaskEntity>>

    @Query(
        "SELECT * FROM tasks " +
            "WHERE scheduledDateEpochDay = :epochDay " +
            "ORDER BY isCompleted ASC, sortOrder ASC, id ASC"
    )
    suspend fun getTasksForDateSync(epochDay: Long): List<TaskEntity>

    @Query(
        "SELECT * FROM tasks " +
            "WHERE scheduledDateEpochDay IS NULL " +
            "ORDER BY isCompleted ASC, sortOrder ASC, id ASC"
    )
    fun observeInboxTasks(): Flow<List<TaskEntity>>

    @Query(
        "SELECT * FROM tasks " +
            "WHERE isCompleted = 0 " +
            "AND scheduledDateEpochDay IS NOT NULL " +
            "AND scheduledDateEpochDay <= :cutoffEpochDay " +
            "AND (eodDismissedForCycleEpochDay IS NULL OR eodDismissedForCycleEpochDay < :cycleEpochDay) " +
            "ORDER BY scheduledDateEpochDay ASC, sortOrder ASC, id ASC"
    )
    fun observeEodPendingTasks(cutoffEpochDay: Long, cycleEpochDay: Long): Flow<List<TaskEntity>>

    @Query(
        "SELECT * FROM tasks " +
            "WHERE isCompleted = 0 " +
            "AND scheduledDateEpochDay IS NOT NULL " +
            "AND scheduledDateEpochDay <= :cutoffEpochDay " +
            "AND (eodDismissedForCycleEpochDay IS NULL OR eodDismissedForCycleEpochDay < :cycleEpochDay) " +
            "ORDER BY scheduledDateEpochDay ASC, sortOrder ASC, id ASC"
    )
    suspend fun getEodPendingTasksSync(cutoffEpochDay: Long, cycleEpochDay: Long): List<TaskEntity>

    @Query(
        "SELECT * FROM tasks " +
            "WHERE title LIKE '%' || :query || '%' " +
            "OR description LIKE '%' || :query || '%' " +
            "ORDER BY isCompleted ASC, scheduledDateEpochDay DESC, sortOrder ASC, id DESC"
    )
    fun searchTasks(query: String): Flow<List<TaskEntity>>

    @Query(
        "SELECT * FROM tasks " +
            "WHERE isCompleted = 1 " +
            "ORDER BY completedAtMillis DESC, id DESC"
    )
    fun observeCompletedHistory(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY id ASC")
    suspend fun getAllTasksSync(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE isCompleted = 0 AND (reminderEnabled = 1 OR snoozedUntilMillis IS NOT NULL)")
    suspend fun getAllTasksWithActiveRemindersSync(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getTaskById(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE id = :id")
    fun observeTaskById(id: Long): Flow<TaskEntity?>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM tasks WHERE scheduledDateEpochDay = :epochDay")
    suspend fun getNextSortOrderForDate(epochDay: Long): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM tasks WHERE scheduledDateEpochDay IS NULL")
    suspend fun getNextSortOrderForInbox(): Int

    @Query(
        "SELECT COUNT(*) FROM tasks " +
            "WHERE seriesId = :seriesId AND occurrenceDateEpochDay = :occurrenceEpochDay"
    )
    suspend fun countOccurrencesForSeriesAndDate(seriesId: Long, occurrenceEpochDay: Long): Int

    @Query(
        "SELECT * FROM tasks " +
            "WHERE seriesId = :seriesId AND isCompleted = 0 AND isDetachedFromSeries = 0 " +
            "ORDER BY scheduledDateEpochDay ASC"
    )
    suspend fun getPendingSeriesTasks(seriesId: Long): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<TaskEntity>)

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Update
    suspend fun updateTasks(tasks: List<TaskEntity>)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Long)

    @Query("DELETE FROM tasks WHERE id IN (:ids)")
    suspend fun deleteTasksByIds(ids: List<Long>)

    @Query("DELETE FROM tasks WHERE seriesId = :seriesId AND isCompleted = 0")
    suspend fun deletePendingTasksForSeries(seriesId: Long)

    @Query("DELETE FROM tasks")
    suspend fun deleteAllTasks()

    // Recurrence Rules
    @Query("SELECT * FROM recurrence_rules ORDER BY id ASC")
    fun observeAllRecurrenceRules(): Flow<List<RecurrenceRuleEntity>>

    @Query("SELECT * FROM recurrence_rules ORDER BY id ASC")
    suspend fun getAllRecurrenceRulesSync(): List<RecurrenceRuleEntity>

    @Query("SELECT * FROM recurrence_rules WHERE id = :id")
    suspend fun getRecurrenceRuleById(id: Long): RecurrenceRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurrenceRule(rule: RecurrenceRuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurrenceRules(rules: List<RecurrenceRuleEntity>)

    @Update
    suspend fun updateRecurrenceRule(rule: RecurrenceRuleEntity)

    @Query("DELETE FROM recurrence_rules WHERE id = :id")
    suspend fun deleteRecurrenceRuleById(id: Long)

    @Query("DELETE FROM recurrence_rules")
    suspend fun deleteAllRecurrenceRules()

    @Transaction
    suspend fun replaceAllDataAtomic(
        rules: List<RecurrenceRuleEntity>,
        tasks: List<TaskEntity>
    ) {
        deleteAllTasks()
        deleteAllRecurrenceRules()
        if (rules.isNotEmpty()) insertRecurrenceRules(rules)
        if (tasks.isNotEmpty()) insertTasks(tasks)
    }

    @Transaction
    suspend fun updateSortOrders(orderedIds: List<Long>) {
        orderedIds.forEachIndexed { index, taskId ->
            updateSingleSortOrder(taskId, index)
        }
    }

    @Query("UPDATE tasks SET sortOrder = :sortOrder WHERE id = :taskId")
    suspend fun updateSingleSortOrder(taskId: Long, sortOrder: Int)
}
