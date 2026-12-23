package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.RooznegarApp
import com.example.util.EndOfDayHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val app = context.applicationContext as RooznegarApp
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = app.container.taskRepository
                val prefs = app.container.preferencesRepository.getPreferencesSync()

                when (action) {
                    ACTION_TRIGGER_REMINDER -> {
                        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
                        if (taskId > 0L) {
                            val task = repo.getTaskById(taskId)
                            if (task != null && !task.isCompleted && prefs.notificationsEnabled) {
                                NotificationHelper.showTaskReminderNotification(
                                    context = context,
                                    task = task,
                                    persianDigits = prefs.persianDigits
                                )
                                val updatedCount = task.reminderFiredCount + 1
                                val updatedTask = task.copy(
                                    reminderFiredCount = updatedCount,
                                    snoozedUntilMillis = null
                                )
                                repo.updateTaskRaw(updatedTask)

                                // Schedule next repeat if configured and within limit
                                if (updatedTask.reminderEnabled &&
                                    updatedTask.reminderRepeatIntervalMinutes > 0 &&
                                    updatedCount < updatedTask.reminderMaxRepeats
                                ) {
                                    val nextRepeatMillis = System.currentTimeMillis() +
                                        updatedTask.reminderRepeatIntervalMinutes * 60_000L
                                    AlarmScheduler.scheduleExactSnooze(
                                        context = context,
                                        taskId = updatedTask.id,
                                        triggerAtMillis = nextRepeatMillis,
                                        notificationsEnabled = prefs.notificationsEnabled
                                    )
                                }
                            }
                        }
                    }

                    ACTION_COMPLETE_TASK -> {
                        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
                        if (taskId > 0L) {
                            repo.setTaskCompleted(taskId, true)
                            NotificationHelper.cancelTaskNotification(context, taskId)
                        }
                    }

                    ACTION_SNOOZE_TASK -> {
                        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
                        val minutes = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 15)
                        if (taskId > 0L) {
                            repo.snoozeTask(taskId, minutes)
                            NotificationHelper.cancelTaskNotification(context, taskId)
                        }
                    }

                    ACTION_EOD_CHECK -> {
                        if (prefs.notificationsEnabled && prefs.eodReminderEnabled) {
                            val status = EndOfDayHelper.evaluate(endOfDayMinutes = prefs.endOfDayMinutes)
                            val pending = repo.getEodPendingTasksSync(
                                cutoffEpochDay = status.reviewCutoffEpochDay,
                                cycleEpochDay = status.currentCycleEpochDay
                            )
                            if (pending.isNotEmpty()) {
                                NotificationHelper.showEndOfDayNotification(
                                    context = context,
                                    pendingCount = pending.size,
                                    persianDigits = prefs.persianDigits
                                )
                            }
                        }
                        AlarmScheduler.scheduleEndOfDayCheck(
                            context = context,
                            endOfDayMinutes = prefs.endOfDayMinutes,
                            eodReminderEnabled = prefs.eodReminderEnabled,
                            notificationsEnabled = prefs.notificationsEnabled
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER_REMINDER = "com.example.action.TRIGGER_REMINDER"
        const val ACTION_COMPLETE_TASK = "com.example.action.COMPLETE_TASK"
        const val ACTION_SNOOZE_TASK = "com.example.action.SNOOZE_TASK"
        const val ACTION_EOD_CHECK = "com.example.action.EOD_CHECK"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    }
}
