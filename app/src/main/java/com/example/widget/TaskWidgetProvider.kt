package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.RooznegarApp
import com.example.util.EndOfDayHelper
import com.example.util.JalaliCalendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TaskWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        val app = context.applicationContext as RooznegarApp
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val prefs = app.container.preferencesRepository.getPreferencesSync()
                val eod = EndOfDayHelper.evaluate(endOfDayMinutes = prefs.endOfDayMinutes)
                val todayTasks = app.container.database.taskDao().getTasksForDateSync(eod.activeDayEpochDay)
                val remaining = todayTasks.count { !it.isCompleted }
                val dateLabel = JalaliCalendar.fromEpochDay(eod.activeDayEpochDay).formatFull(prefs.persianDigits)
                val remainingLabel = if (remaining == 0) {
                    "همه کارهای امروز انجام شد"
                } else {
                    val countStr = JalaliCalendar.formatNumber(remaining, prefs.persianDigits)
                    "$countStr کار باقیمانده"
                }

                for (widgetId in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.widget_rooznegar)
                    views.setTextViewText(R.id.widget_date_text, dateLabel)
                    views.setTextViewText(R.id.widget_remaining_text, remainingLabel)

                    // Open MainActivity on header tap
                    val openAppIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val openAppPending = PendingIntent.getActivity(
                        context,
                        widgetId,
                        openAppIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_header, openAppPending)

                    // Quick add activity on + button tap
                    val quickAddIntent = Intent(context, QuickAddActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val quickAddPending = PendingIntent.getActivity(
                        context,
                        widgetId + 10_000,
                        quickAddIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_quick_add_btn, quickAddPending)

                    // RemoteViewsService adapter for scrollable list
                    val serviceIntent = Intent(context, TaskWidgetService::class.java).apply {
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                        data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
                    }
                    views.setRemoteAdapter(R.id.widget_task_list, serviceIntent)
                    views.setEmptyView(R.id.widget_task_list, R.id.widget_empty_view)

                    // Template PendingIntent for clicking task items to toggle completion
                    val toggleTemplate = Intent(context, TaskWidgetProvider::class.java).apply {
                        action = ACTION_TOGGLE_TASK
                    }
                    val togglePending = PendingIntent.getBroadcast(
                        context,
                        widgetId + 20_000,
                        toggleTemplate,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                    )
                    views.setPendingIntentTemplate(R.id.widget_task_list, togglePending)

                    appWidgetManager.updateAppWidget(widgetId, views)
                    appWidgetManager.notifyAppWidgetViewDataChanged(widgetId, R.id.widget_task_list)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE_TASK) {
            val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
            val newCompleted = intent.getBooleanExtra(EXTRA_NEW_COMPLETED, true)
            if (taskId > 0L) {
                val pendingResult = goAsync()
                val app = context.applicationContext as RooznegarApp
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        app.container.taskRepository.setTaskCompleted(taskId, newCompleted)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_TASK = "com.example.widget.ACTION_TOGGLE_TASK"
        const val EXTRA_TASK_ID = "extra_widget_task_id"
        const val EXTRA_NEW_COMPLETED = "extra_widget_new_completed"
    }
}
