package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.TaskEntity
import com.example.util.JalaliCalendar

object NotificationHelper {

    const val CHANNEL_REMINDERS = "rooznegar_reminders"
    const val CHANNEL_EOD = "rooznegar_eod"

    const val EXTRA_OPEN_TASK_ID = "extra_open_task_id"
    const val EXTRA_OPEN_EOD_REVIEW = "extra_open_eod_review"
    const val EXTRA_OPEN_QUICK_ADD = "extra_open_quick_add"

    private const val EOD_NOTIFICATION_ID = 999

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                "یادآوری کارها",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "اعلان‌های یادآوری زمان‌بندی‌شده کارهای روزانه"
                enableVibration(true)
            }

            val eodChannel = NotificationChannel(
                CHANNEL_EOD,
                "بررسی پایان روز",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "یادآور بررسی کارهای انجام‌نشده در پایان روز"
            }

            nm.createNotificationChannel(reminderChannel)
            nm.createNotificationChannel(eodChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun notificationIdForTask(taskId: Long): Int =
        ((taskId and 0x0FFFFFFFL).toInt()) + 1000

    fun showTaskReminderNotification(
        context: Context,
        task: TaskEntity,
        persianDigits: Boolean = true
    ) {
        if (!hasNotificationPermission(context)) return
        createChannels(context)

        val notifId = notificationIdForTask(task.id)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TASK_ID, task.id)
        }
        val openPending = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val completeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_COMPLETE_TASK
            putExtra(ReminderReceiver.EXTRA_TASK_ID, task.id)
        }
        val completePending = PendingIntent.getBroadcast(
            context,
            notifId * 10 + 1,
            completeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snooze15Pending = buildSnoozePendingIntent(context, task.id, notifId * 10 + 2, 15)
        val snooze30Pending = buildSnoozePendingIntent(context, task.id, notifId * 10 + 3, 30)
        val snooze60Pending = buildSnoozePendingIntent(context, task.id, notifId * 10 + 4, 60)

        val timeText = task.reminderMinutesOfDay?.let {
            "ساعت ${JalaliCalendar.formatTime(it, persianDigits)}"
        } ?: "یادآوری کار"

        val bodyText = buildString {
            if (task.description.isNotBlank()) {
                append(task.description.take(120))
            } else {
                append(timeText)
                if (task.reminderMaxRepeats > 1) {
                    val currentTry = (task.reminderFiredCount + 1).coerceAtMost(task.reminderMaxRepeats)
                    val curFa = JalaliCalendar.formatNumber(currentTry, persianDigits)
                    val maxFa = JalaliCalendar.formatNumber(task.reminderMaxRepeats, persianDigits)
                    append(" • نوبت $curFa از $maxFa")
                }
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_rooznegar)
            .setContentTitle(task.title)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(0, "انجام شد", completePending)
            .addAction(0, "۱۵ دقیقه", snooze15Pending)
            .addAction(0, "۳۰ دقیقه", snooze30Pending)
            .addAction(0, "۱ ساعت", snooze60Pending)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    private fun buildSnoozePendingIntent(
        context: Context,
        taskId: Long,
        requestCode: Int,
        minutes: Int
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_SNOOZE_TASK
            putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId)
            putExtra(ReminderReceiver.EXTRA_SNOOZE_MINUTES, minutes)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun cancelTaskNotification(context: Context, taskId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationIdForTask(taskId))
    }

    fun showEndOfDayNotification(
        context: Context,
        pendingCount: Int,
        persianDigits: Boolean = true
    ) {
        if (pendingCount <= 0) {
            cancelEndOfDayNotification(context)
            return
        }
        if (!hasNotificationPermission(context)) return
        createChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_EOD_REVIEW, true)
        }
        val openPending = PendingIntent.getActivity(
            context,
            EOD_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val countStr = JalaliCalendar.formatNumber(pendingCount, persianDigits)
        val notification = NotificationCompat.Builder(context, CHANNEL_EOD)
            .setSmallIcon(R.drawable.ic_stat_rooznegar)
            .setContentTitle("جمع‌بندی پایان روز")
            .setContentText("$countStr کار انجام‌نشده منتظر تصمیم شماست (انتقال، ماندن یا حذف).")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(EOD_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        }
    }

    fun cancelEndOfDayNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(EOD_NOTIFICATION_ID)
    }
}
