package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.data.backup.BackupManager
import com.example.data.backup.ParsedBackup
import com.example.data.local.AppDatabase
import com.example.data.local.RecurrenceRuleEntity
import com.example.data.local.RecurrenceType
import com.example.data.local.TaskEntity
import com.example.data.local.TaskPriority
import com.example.data.preferences.PreferencesRepository
import com.example.notifications.AlarmScheduler
import com.example.util.EndOfDayHelper
import com.example.util.JalaliCalendar
import com.example.util.RecurrenceEngine
import com.example.widget.TaskWidgetUpdater
import kotlinx.coroutines.flow.Flow

data class TaskDraft(
    val title: String,
    val description: String = "",
    val scheduledDateEpochDay: Long? = null,
    val scheduledMinutesOfDay: Int? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val reminderEnabled: Boolean = false,
    val reminderMinutesOfDay: Int? = null,
    val reminderRepeatIntervalMinutes: Int = 0,
    val reminderMaxRepeats: Int = 1,
    val recurrenceType: RecurrenceType = RecurrenceType.NONE,
    val intervalDays: Int = 1,
    val weekdaysMask: Int = 0,
    val jalaliDayOfMonth: Int = 1,
    val recurrenceEndDateEpochDay: Long? = null
)

class TaskRepository(
    private val context: Context,
    private val database: AppDatabase,
    private val preferencesRepository: PreferencesRepository
) {
    private val dao = database.taskDao()

    fun observeTasksForDate(epochDay: Long): Flow<List<TaskEntity>> =
        dao.observeTasksForDate(epochDay)

    fun observeInboxTasks(): Flow<List<TaskEntity>> =
        dao.observeInboxTasks()

    fun observeEodPendingTasks(cutoffEpochDay: Long, cycleEpochDay: Long): Flow<List<TaskEntity>> =
        dao.observeEodPendingTasks(cutoffEpochDay, cycleEpochDay)

    suspend fun getEodPendingTasksSync(cutoffEpochDay: Long, cycleEpochDay: Long): List<TaskEntity> =
        dao.getEodPendingTasksSync(cutoffEpochDay, cycleEpochDay)

    fun searchTasks(query: String): Flow<List<TaskEntity>> =
        dao.searchTasks(query.trim())

    fun observeCompletedHistory(): Flow<List<TaskEntity>> =
        dao.observeCompletedHistory()

    fun observeAllRecurrenceRules(): Flow<List<RecurrenceRuleEntity>> =
        dao.observeAllRecurrenceRules()

    suspend fun getTaskById(id: Long): TaskEntity? = dao.getTaskById(id)

    suspend fun getRecurrenceRuleById(id: Long): RecurrenceRuleEntity? = dao.getRecurrenceRuleById(id)

    suspend fun updateTaskRaw(task: TaskEntity) {
        dao.updateTask(task)
    }

    suspend fun createTask(draft: TaskDraft): Long {
        val prefs = preferencesRepository.getPreferencesSync()
        val now = System.currentTimeMillis()
        val cleanTitle = draft.title.trim()
        require(cleanTitle.isNotEmpty()) { "عنوان کار نمی‌تواند خالی باشد." }

        val eodStatus = EndOfDayHelper.evaluate(now, prefs.endOfDayMinutes)
        var createdTask: TaskEntity? = null

        if (draft.recurrenceType == RecurrenceType.NONE) {
            val targetDate = draft.scheduledDateEpochDay
            val sortOrder = if (targetDate != null) {
                dao.getNextSortOrderForDate(targetDate)
            } else {
                dao.getNextSortOrderForInbox()
            }
            val entity = TaskEntity(
                title = cleanTitle,
                description = draft.description.trim(),
                scheduledDateEpochDay = targetDate,
                scheduledMinutesOfDay = draft.scheduledMinutesOfDay,
                priority = draft.priority,
                sortOrder = sortOrder,
                createdAtMillis = now,
                initialDateEpochDay = targetDate,
                reminderEnabled = draft.reminderEnabled && targetDate != null && draft.reminderMinutesOfDay != null,
                reminderMinutesOfDay = draft.reminderMinutesOfDay,
                reminderRepeatIntervalMinutes = draft.reminderRepeatIntervalMinutes,
                reminderMaxRepeats = draft.reminderMaxRepeats.coerceIn(1, 10)
            )
            val id = dao.insertTask(entity)
            createdTask = entity.copy(id = id)
        } else {
            val rawStart = draft.scheduledDateEpochDay ?: eodStatus.activeDayEpochDay
            val alignedStart = RecurrenceEngine.alignInitialOccurrenceDate(
                startDateEpochDay = rawStart,
                type = draft.recurrenceType,
                weekdaysMask = draft.weekdaysMask,
                endDateEpochDay = draft.recurrenceEndDateEpochDay
            ) ?: rawStart

            val jalaliStart = JalaliCalendar.fromEpochDay(alignedStart)
            val rule = RecurrenceRuleEntity(
                title = cleanTitle,
                description = draft.description.trim(),
                priority = draft.priority,
                scheduledMinutesOfDay = draft.scheduledMinutesOfDay,
                reminderEnabled = draft.reminderEnabled && draft.reminderMinutesOfDay != null,
                reminderMinutesOfDay = draft.reminderMinutesOfDay,
                reminderRepeatIntervalMinutes = draft.reminderRepeatIntervalMinutes,
                reminderMaxRepeats = draft.reminderMaxRepeats.coerceIn(1, 10),
                recurrenceType = draft.recurrenceType,
                intervalDays = draft.intervalDays.coerceAtLeast(1),
                weekdaysMask = draft.weekdaysMask,
                jalaliDayOfMonth = if (draft.recurrenceType == RecurrenceType.MONTHLY) {
                    draft.jalaliDayOfMonth.coerceIn(1, 31)
                } else {
                    jalaliStart.day
                },
                startDateEpochDay = alignedStart,
                endDateEpochDay = draft.recurrenceEndDateEpochDay,
                isActive = true,
                createdAtMillis = now
            )

            database.withTransaction {
                val ruleId = dao.insertRecurrenceRule(rule)
                val sortOrder = dao.getNextSortOrderForDate(alignedStart)
                val firstTask = TaskEntity(
                    title = rule.title,
                    description = rule.description,
                    scheduledDateEpochDay = alignedStart,
                    scheduledMinutesOfDay = rule.scheduledMinutesOfDay,
                    priority = rule.priority,
                    sortOrder = sortOrder,
                    createdAtMillis = now,
                    initialDateEpochDay = alignedStart,
                    reminderEnabled = rule.reminderEnabled,
                    reminderMinutesOfDay = rule.reminderMinutesOfDay,
                    reminderRepeatIntervalMinutes = rule.reminderRepeatIntervalMinutes,
                    reminderMaxRepeats = rule.reminderMaxRepeats,
                    seriesId = ruleId,
                    occurrenceDateEpochDay = alignedStart,
                    isDetachedFromSeries = false
                )
                val id = dao.insertTask(firstTask)
                createdTask = firstTask.copy(id = id)
            }
        }

        createdTask?.let { task ->
            AlarmScheduler.scheduleTaskReminder(context, task, prefs.notificationsEnabled)
        }
        TaskWidgetUpdater.updateAll(context)
        return createdTask?.id ?: 0L
    }

    suspend fun updateTaskSingleOccurrence(taskId: Long, draft: TaskDraft) {
        val existing = dao.getTaskById(taskId) ?: return
        val prefs = preferencesRepository.getPreferencesSync()
        val now = System.currentTimeMillis()
        val cleanTitle = draft.title.trim()
        require(cleanTitle.isNotEmpty()) { "عنوان کار نمی‌تواند خالی باشد." }

        val dateChanged = existing.scheduledDateEpochDay != draft.scheduledDateEpochDay
        val reminderChanged = existing.reminderEnabled != draft.reminderEnabled ||
            existing.reminderMinutesOfDay != draft.reminderMinutesOfDay ||
            dateChanged

        val newSortOrder = if (dateChanged) {
            if (draft.scheduledDateEpochDay != null) {
                dao.getNextSortOrderForDate(draft.scheduledDateEpochDay)
            } else {
                dao.getNextSortOrderForInbox()
            }
        } else {
            existing.sortOrder
        }

        // If user converts a non-recurring task to recurring, create a rule and attach!
        if (existing.seriesId == null && draft.recurrenceType != RecurrenceType.NONE) {
            val rawStart = draft.scheduledDateEpochDay
                ?: EndOfDayHelper.evaluate(now, prefs.endOfDayMinutes).activeDayEpochDay
            val alignedStart = RecurrenceEngine.alignInitialOccurrenceDate(
                startDateEpochDay = rawStart,
                type = draft.recurrenceType,
                weekdaysMask = draft.weekdaysMask,
                endDateEpochDay = draft.recurrenceEndDateEpochDay
            ) ?: rawStart
            val jStart = JalaliCalendar.fromEpochDay(alignedStart)

            var updatedEntity: TaskEntity? = null
            database.withTransaction {
                val ruleId = dao.insertRecurrenceRule(
                    RecurrenceRuleEntity(
                        title = cleanTitle,
                        description = draft.description.trim(),
                        priority = draft.priority,
                        scheduledMinutesOfDay = draft.scheduledMinutesOfDay,
                        reminderEnabled = draft.reminderEnabled && draft.reminderMinutesOfDay != null,
                        reminderMinutesOfDay = draft.reminderMinutesOfDay,
                        reminderRepeatIntervalMinutes = draft.reminderRepeatIntervalMinutes,
                        reminderMaxRepeats = draft.reminderMaxRepeats.coerceIn(1, 10),
                        recurrenceType = draft.recurrenceType,
                        intervalDays = draft.intervalDays.coerceAtLeast(1),
                        weekdaysMask = draft.weekdaysMask,
                        jalaliDayOfMonth = if (draft.recurrenceType == RecurrenceType.MONTHLY) {
                            draft.jalaliDayOfMonth.coerceIn(1, 31)
                        } else jStart.day,
                        startDateEpochDay = alignedStart,
                        endDateEpochDay = draft.recurrenceEndDateEpochDay,
                        isActive = true,
                        createdAtMillis = now
                    )
                )
                val updated = existing.copy(
                    title = cleanTitle,
                    description = draft.description.trim(),
                    scheduledDateEpochDay = alignedStart,
                    scheduledMinutesOfDay = draft.scheduledMinutesOfDay,
                    priority = draft.priority,
                    sortOrder = if (existing.scheduledDateEpochDay != alignedStart) {
                        dao.getNextSortOrderForDate(alignedStart)
                    } else existing.sortOrder,
                    lastMovedAtMillis = if (existing.scheduledDateEpochDay != alignedStart) now else existing.lastMovedAtMillis,
                    movedFromDateEpochDay = if (existing.scheduledDateEpochDay != alignedStart) existing.scheduledDateEpochDay else existing.movedFromDateEpochDay,
                    moveCount = if (existing.scheduledDateEpochDay != alignedStart) existing.moveCount + 1 else existing.moveCount,
                    eodDismissedForCycleEpochDay = if (existing.scheduledDateEpochDay != alignedStart) null else existing.eodDismissedForCycleEpochDay,
                    reminderEnabled = draft.reminderEnabled && draft.reminderMinutesOfDay != null,
                    reminderMinutesOfDay = draft.reminderMinutesOfDay,
                    reminderRepeatIntervalMinutes = draft.reminderRepeatIntervalMinutes,
                    reminderMaxRepeats = draft.reminderMaxRepeats.coerceIn(1, 10),
                    reminderFiredCount = 0,
                    snoozedUntilMillis = null,
                    seriesId = ruleId,
                    occurrenceDateEpochDay = alignedStart,
                    isDetachedFromSeries = false
                )
                dao.updateTask(updated)
                updatedEntity = updated
            }
            updatedEntity?.let { AlarmScheduler.scheduleTaskReminder(context, it, prefs.notificationsEnabled) }
            TaskWidgetUpdater.updateAll(context)
            return
        }

        val updated = existing.copy(
            title = cleanTitle,
            description = draft.description.trim(),
            scheduledDateEpochDay = draft.scheduledDateEpochDay,
            scheduledMinutesOfDay = draft.scheduledMinutesOfDay,
            priority = draft.priority,
            sortOrder = newSortOrder,
            lastMovedAtMillis = if (dateChanged) now else existing.lastMovedAtMillis,
            movedFromDateEpochDay = if (dateChanged) existing.scheduledDateEpochDay else existing.movedFromDateEpochDay,
            moveCount = if (dateChanged) existing.moveCount + 1 else existing.moveCount,
            eodDismissedForCycleEpochDay = if (dateChanged) null else existing.eodDismissedForCycleEpochDay,
            reminderEnabled = draft.reminderEnabled && draft.scheduledDateEpochDay != null && draft.reminderMinutesOfDay != null,
            reminderMinutesOfDay = draft.reminderMinutesOfDay,
            reminderRepeatIntervalMinutes = draft.reminderRepeatIntervalMinutes,
            reminderMaxRepeats = draft.reminderMaxRepeats.coerceIn(1, 10),
            reminderFiredCount = if (reminderChanged) 0 else existing.reminderFiredCount,
            snoozedUntilMillis = if (reminderChanged) null else existing.snoozedUntilMillis,
            isDetachedFromSeries = existing.seriesId != null
        )

        dao.updateTask(updated)
        if (updated.reminderEnabled && !updated.isCompleted) {
            AlarmScheduler.scheduleTaskReminder(context, updated, prefs.notificationsEnabled)
        } else {
            AlarmScheduler.cancelTaskReminder(context, updated.id)
        }
        TaskWidgetUpdater.updateAll(context)
    }

    suspend fun updateEntireSeries(taskId: Long, seriesId: Long, draft: TaskDraft) {
        val existingRule = dao.getRecurrenceRuleById(seriesId) ?: run {
            updateTaskSingleOccurrence(taskId, draft)
            return
        }
        val prefs = preferencesRepository.getPreferencesSync()
        val now = System.currentTimeMillis()
        val cleanTitle = draft.title.trim()
        require(cleanTitle.isNotEmpty()) { "عنوان کار نمی‌تواند خالی باشد." }

        val updatedTasks = mutableListOf<TaskEntity>()
        val cancelledTaskIds = mutableListOf<Long>()

        database.withTransaction {
            if (draft.recurrenceType == RecurrenceType.NONE) {
                // Convert back to single non-recurring task
                val pending = dao.getPendingSeriesTasks(seriesId)
                for (t in pending) {
                    if (t.id == taskId) {
                        val u = t.copy(
                            title = cleanTitle,
                            description = draft.description.trim(),
                            scheduledDateEpochDay = draft.scheduledDateEpochDay,
                            scheduledMinutesOfDay = draft.scheduledMinutesOfDay,
                            priority = draft.priority,
                            reminderEnabled = draft.reminderEnabled && draft.scheduledDateEpochDay != null && draft.reminderMinutesOfDay != null,
                            reminderMinutesOfDay = draft.reminderMinutesOfDay,
                            reminderRepeatIntervalMinutes = draft.reminderRepeatIntervalMinutes,
                            reminderMaxRepeats = draft.reminderMaxRepeats.coerceIn(1, 10),
                            reminderFiredCount = 0,
                            snoozedUntilMillis = null,
                            seriesId = null,
                            occurrenceDateEpochDay = null,
                            isDetachedFromSeries = false
                        )
                        dao.updateTask(u)
                        updatedTasks.add(u)
                    } else {
                        dao.deleteTaskById(t.id)
                        cancelledTaskIds.add(t.id)
                    }
                }
                dao.updateRecurrenceRule(existingRule.copy(isActive = false))
            } else {
                val updatedRule = existingRule.copy(
                    title = cleanTitle,
                    description = draft.description.trim(),
                    priority = draft.priority,
                    scheduledMinutesOfDay = draft.scheduledMinutesOfDay,
                    reminderEnabled = draft.reminderEnabled && draft.reminderMinutesOfDay != null,
                    reminderMinutesOfDay = draft.reminderMinutesOfDay,
                    reminderRepeatIntervalMinutes = draft.reminderRepeatIntervalMinutes,
                    reminderMaxRepeats = draft.reminderMaxRepeats.coerceIn(1, 10),
                    recurrenceType = draft.recurrenceType,
                    intervalDays = draft.intervalDays.coerceAtLeast(1),
                    weekdaysMask = draft.weekdaysMask,
                    jalaliDayOfMonth = draft.jalaliDayOfMonth.coerceIn(1, 31),
                    endDateEpochDay = draft.recurrenceEndDateEpochDay,
                    isActive = true
                )
                dao.updateRecurrenceRule(updatedRule)

                val pending = dao.getPendingSeriesTasks(seriesId)
                for (t in pending) {
                    val dateChanged = (t.id == taskId && draft.scheduledDateEpochDay != null && draft.scheduledDateEpochDay != t.scheduledDateEpochDay)
                    val targetDate = if (t.id == taskId && draft.scheduledDateEpochDay != null) {
                        draft.scheduledDateEpochDay
                    } else {
                        t.scheduledDateEpochDay
                    }
                    val u = t.copy(
                        title = updatedRule.title,
                        description = updatedRule.description,
                        priority = updatedRule.priority,
                        scheduledDateEpochDay = targetDate,
                        scheduledMinutesOfDay = updatedRule.scheduledMinutesOfDay,
                        lastMovedAtMillis = if (dateChanged) now else t.lastMovedAtMillis,
                        movedFromDateEpochDay = if (dateChanged) t.scheduledDateEpochDay else t.movedFromDateEpochDay,
                        moveCount = if (dateChanged) t.moveCount + 1 else t.moveCount,
                        occurrenceDateEpochDay = if (dateChanged) targetDate else t.occurrenceDateEpochDay,
                        reminderEnabled = updatedRule.reminderEnabled && targetDate != null,
                        reminderMinutesOfDay = updatedRule.reminderMinutesOfDay,
                        reminderRepeatIntervalMinutes = updatedRule.reminderRepeatIntervalMinutes,
                        reminderMaxRepeats = updatedRule.reminderMaxRepeats,
                        reminderFiredCount = 0,
                        snoozedUntilMillis = null
                    )
                    dao.updateTask(u)
                    updatedTasks.add(u)
                }
            }
        }

        for (cid in cancelledTaskIds) {
            AlarmScheduler.cancelTaskReminder(context, cid)
        }
        for (ut in updatedTasks) {
            AlarmScheduler.scheduleTaskReminder(context, ut, prefs.notificationsEnabled)
        }
        TaskWidgetUpdater.updateAll(context)
    }

    suspend fun setTaskCompleted(taskId: Long, completed: Boolean) {
        val prefs = preferencesRepository.getPreferencesSync()
        val now = System.currentTimeMillis()
        val eodStatus = EndOfDayHelper.evaluate(now, prefs.endOfDayMinutes)

        var updatedTask: TaskEntity? = null
        var newlyGeneratedNextTask: TaskEntity? = null

        database.withTransaction {
            val task = dao.getTaskById(taskId) ?: return@withTransaction
            if (task.isCompleted == completed) return@withTransaction

            val updated = if (completed) {
                task.copy(
                    isCompleted = true,
                    completedAtMillis = now,
                    completedDateEpochDay = eodStatus.activeDayEpochDay,
                    snoozedUntilMillis = null
                )
            } else {
                task.copy(
                    isCompleted = false,
                    completedAtMillis = null,
                    completedDateEpochDay = null
                )
            }
            dao.updateTask(updated)
            updatedTask = updated

            // If completing a recurring occurrence, generate ONLY the next uncreated occurrence
            if (completed && task.seriesId != null) {
                val rule = dao.getRecurrenceRuleById(task.seriesId)
                if (rule != null && rule.isActive) {
                    val anchorDate = task.occurrenceDateEpochDay
                        ?: task.scheduledDateEpochDay
                        ?: eodStatus.activeDayEpochDay
                    val nextDate = RecurrenceEngine.computeNextOccurrenceForRule(rule, anchorDate)
                    if (nextDate != null) {
                        val existingCount = dao.countOccurrencesForSeriesAndDate(rule.id, nextDate)
                        if (existingCount == 0) {
                            val nextSortOrder = dao.getNextSortOrderForDate(nextDate)
                            val nextTask = TaskEntity(
                                title = rule.title,
                                description = rule.description,
                                scheduledDateEpochDay = nextDate,
                                scheduledMinutesOfDay = rule.scheduledMinutesOfDay,
                                priority = rule.priority,
                                sortOrder = nextSortOrder,
                                createdAtMillis = now,
                                initialDateEpochDay = nextDate,
                                reminderEnabled = rule.reminderEnabled,
                                reminderMinutesOfDay = rule.reminderMinutesOfDay,
                                reminderRepeatIntervalMinutes = rule.reminderRepeatIntervalMinutes,
                                reminderMaxRepeats = rule.reminderMaxRepeats,
                                seriesId = rule.id,
                                occurrenceDateEpochDay = nextDate,
                                isDetachedFromSeries = false
                            )
                            val newId = dao.insertTask(nextTask)
                            newlyGeneratedNextTask = nextTask.copy(id = newId)
                        }
                    }
                }
            }
        }

        updatedTask?.let { task ->
            if (task.isCompleted) {
                AlarmScheduler.cancelTaskReminder(context, task.id)
            } else {
                AlarmScheduler.scheduleTaskReminder(context, task, prefs.notificationsEnabled)
            }
        }
        newlyGeneratedNextTask?.let { next ->
            AlarmScheduler.scheduleTaskReminder(context, next, prefs.notificationsEnabled)
        }
        TaskWidgetUpdater.updateAll(context)
    }

    suspend fun snoozeTask(taskId: Long, snoozeMinutes: Int) {
        val prefs = preferencesRepository.getPreferencesSync()
        val task = dao.getTaskById(taskId) ?: return
        if (task.isCompleted) return
        val triggerAt = System.currentTimeMillis() + snoozeMinutes.coerceAtLeast(1) * 60_000L
        val updated = task.copy(snoozedUntilMillis = triggerAt)
        dao.updateTask(updated)
        AlarmScheduler.scheduleExactSnooze(
            context = context,
            taskId = taskId,
            triggerAtMillis = triggerAt,
            notificationsEnabled = prefs.notificationsEnabled
        )
    }

    suspend fun moveTaskToDate(taskId: Long, targetDateEpochDay: Long?) {
        bulkMoveTasksToDate(listOf(taskId), targetDateEpochDay)
    }

    suspend fun bulkMoveTasksToDate(taskIds: List<Long>, targetDateEpochDay: Long?) {
        if (taskIds.isEmpty()) return
        val prefs = preferencesRepository.getPreferencesSync()
        val now = System.currentTimeMillis()
        val updatedTasks = mutableListOf<TaskEntity>()

        database.withTransaction {
            var nextSort = if (targetDateEpochDay != null) {
                dao.getNextSortOrderForDate(targetDateEpochDay)
            } else {
                dao.getNextSortOrderForInbox()
            }
            for (id in taskIds) {
                val task = dao.getTaskById(id) ?: continue
                if (task.scheduledDateEpochDay == targetDateEpochDay) {
                    // Even if staying on same date, clear EOD dismissal if moved explicitly
                    continue
                }
                val updated = task.copy(
                    scheduledDateEpochDay = targetDateEpochDay,
                    sortOrder = nextSort++,
                    lastMovedAtMillis = now,
                    movedFromDateEpochDay = task.scheduledDateEpochDay,
                    moveCount = task.moveCount + 1,
                    eodDismissedForCycleEpochDay = null,
                    reminderFiredCount = 0,
                    snoozedUntilMillis = null,
                    reminderEnabled = task.reminderEnabled && targetDateEpochDay != null,
                    isDetachedFromSeries = task.seriesId != null
                )
                dao.updateTask(updated)
                updatedTasks.add(updated)
            }
        }

        for (t in updatedTasks) {
            if (t.reminderEnabled && !t.isCompleted) {
                AlarmScheduler.scheduleTaskReminder(context, t, prefs.notificationsEnabled)
            } else {
                AlarmScheduler.cancelTaskReminder(context, t.id)
            }
        }
        TaskWidgetUpdater.updateAll(context)
    }

    suspend fun dismissEodTasks(taskIds: List<Long>, cycleEpochDay: Long) {
        if (taskIds.isEmpty()) return
        database.withTransaction {
            for (id in taskIds) {
                val task = dao.getTaskById(id) ?: continue
                dao.updateTask(task.copy(eodDismissedForCycleEpochDay = cycleEpochDay))
            }
        }
    }

    suspend fun reorderTasks(orderedTaskIds: List<Long>) {
        if (orderedTaskIds.isEmpty()) return
        dao.updateSortOrders(orderedTaskIds)
        TaskWidgetUpdater.updateAll(context)
    }

    suspend fun deleteTaskOnly(taskId: Long) {
        AlarmScheduler.cancelTaskReminder(context, taskId)
        dao.deleteTaskById(taskId)
        TaskWidgetUpdater.updateAll(context)
    }

    suspend fun bulkDeleteTasks(taskIds: List<Long>) {
        if (taskIds.isEmpty()) return
        for (id in taskIds) {
            AlarmScheduler.cancelTaskReminder(context, id)
        }
        dao.deleteTasksByIds(taskIds)
        TaskWidgetUpdater.updateAll(context)
    }

    suspend fun deleteEntireSeries(seriesId: Long) {
        val pending = dao.getPendingSeriesTasks(seriesId)
        for (t in pending) {
            AlarmScheduler.cancelTaskReminder(context, t.id)
        }
        database.withTransaction {
            dao.deletePendingTasksForSeries(seriesId)
            val rule = dao.getRecurrenceRuleById(seriesId)
            if (rule != null) {
                dao.updateRecurrenceRule(rule.copy(isActive = false))
            }
        }
        TaskWidgetUpdater.updateAll(context)
    }

    suspend fun exportBackupJson(): String {
        val tasks = dao.getAllTasksSync()
        val rules = dao.getAllRecurrenceRulesSync()
        val settings = preferencesRepository.getPreferencesSync()
        return BackupManager.serialize(tasks, rules, settings)
    }

    suspend fun restoreBackup(parsed: ParsedBackup) {
        // Cancel existing alarms before wiping
        val currentActive = dao.getAllTasksWithActiveRemindersSync()
        for (task in currentActive) {
            AlarmScheduler.cancelTaskReminder(context, task.id)
        }

        dao.replaceAllDataAtomic(
            rules = parsed.recurrenceRules,
            tasks = parsed.tasks
        )
        preferencesRepository.restorePreferences(parsed.settings)

        AlarmScheduler.rescheduleAll(
            context = context,
            dao = dao,
            prefs = parsed.settings
        )
        TaskWidgetUpdater.updateAll(context)
    }

    suspend fun rescheduleAllAlarms() {
        val prefs = preferencesRepository.getPreferencesSync()
        AlarmScheduler.rescheduleAll(context, dao, prefs)
    }
}
