package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.local.TaskDao
import com.example.data.local.TaskEntity
import com.example.data.preferences.UserPreferences
import com.example.util.EndOfDayHelper
import com.example.util.JalaliCalendar

object AlarmScheduler {

    private const val EOD_ALARM_REQUEST_CODE = 888_001

    fun canScheduleExactAlarms(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun computeNextAlarmTriggerMillis(
        task: TaskEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): Long? {
        if (task.isCompleted) return null

        val snooze = task.snoozedUntilMillis
        if (snooze != null && snooze > nowMillis) {
            return snooze
        }

        if (!task.reminderEnabled) return null
        val epochDay = task.scheduledDateEpochDay ?: return null
        val reminderMinutes = task.reminderMinutesOfDay ?: return null

        val baseMillis = JalaliCalendar.epochDayToMillis(epochDay, reminderMinutes)
        val maxRepeats = task.reminderMaxRepeats.coerceIn(1, 10)
        val repeatIntervalMs = task.reminderRepeatIntervalMinutes.coerceAtLeast(0) * 60_000L

        if (task.reminderFiredCount >= maxRepeats) return null

        val targetMillis = if (task.reminderFiredCount == 0) {
            baseMillis
        } else if (repeatIntervalMs > 0L) {
            baseMillis + task.reminderFiredCount * repeatIntervalMs
        } else {
            return null
        }

        // Allow 45s grace if user sets reminder for the current minute
        if (targetMillis > nowMillis) return targetMillis
        if (task.reminderFiredCount == 0 && (nowMillis - targetMillis) <= 45_000L) {
            return nowMillis + 1500L
        }

        // If base time passed slightly and repeats are configured, find next upcoming repeat slot
        if (repeatIntervalMs > 0L && maxRepeats > 1) {
            for (step in (task.reminderFiredCount + 1) until maxRepeats) {
                val slot = baseMillis + step * repeatIntervalMs
                if (slot > nowMillis) return slot
            }
        }
        return null
    }

    fun scheduleTaskReminder(
        context: Context,
        task: TaskEntity,
        notificationsEnabled: Boolean
    ) {
        if (!notificationsEnabled || task.isCompleted) {
            cancelTaskReminder(context, task.id)
            return
        }
        val triggerMillis = computeNextAlarmTriggerMillis(task)
        if (triggerMillis == null) {
            cancelTaskReminder(context, task.id)
            return
        }

        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = taskPendingIntent(context, task.id)
        scheduleAlarmSafely(context, am, triggerMillis, pending)
    }

    fun scheduleExactSnooze(
        context: Context,
        taskId: Long,
        triggerAtMillis: Long,
        notificationsEnabled: Boolean
    ) {
        if (!notificationsEnabled) {
            cancelTaskReminder(context, taskId)
            return
        }
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = taskPendingIntent(context, taskId)
        scheduleAlarmSafely(context, am, triggerAtMillis, pending)
    }

    fun cancelTaskReminder(context: Context, taskId: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(taskPendingIntent(context, taskId))
        NotificationHelper.cancelTaskNotification(context, taskId)
    }

    fun scheduleEndOfDayCheck(
        context: Context,
        endOfDayMinutes: Int,
        eodReminderEnabled: Boolean,
        notificationsEnabled: Boolean
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = eodPendingIntent(context)
        if (!eodReminderEnabled || !notificationsEnabled) {
            am.cancel(pending)
            return
        }
        val status = EndOfDayHelper.evaluate(endOfDayMinutes = endOfDayMinutes)
        scheduleAlarmSafely(context, am, status.nextEodTriggerMillis, pending)
    }

    fun cancelEndOfDayCheck(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(eodPendingIntent(context))
        NotificationHelper.cancelEndOfDayNotification(context)
    }

    suspend fun rescheduleAll(
        context: Context,
        dao: TaskDao,
        prefs: UserPreferences
    ) {
        val activeTasks = dao.getAllTasksWithActiveRemindersSync()
        for (task in activeTasks) {
            scheduleTaskReminder(context, task, prefs.notificationsEnabled)
        }
        scheduleEndOfDayCheck(
            context = context,
            endOfDayMinutes = prefs.endOfDayMinutes,
            eodReminderEnabled = prefs.eodReminderEnabled,
            notificationsEnabled = prefs.notificationsEnabled
        )
    }

    private fun scheduleAlarmSafely(
        context: Context,
        am: AlarmManager,
        triggerAtMillis: Long,
        pending: PendingIntent
    ) {
        try {
            if (canScheduleExactAlarms(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        }
    }

    private fun taskPendingIntent(context: Context, taskId: Long): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TRIGGER_REMINDER
            putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId)
        }
        val reqCode = ((taskId and 0x0FFFFFFFL).toInt()) + 20_000
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun eodPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_EOD_CHECK
        }
        return PendingIntent.getBroadcast(
            context,
            EOD_ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
