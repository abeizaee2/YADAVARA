package com.example.widget

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.example.R
import com.example.RooznegarApp
import com.example.data.local.TaskEntity
import com.example.util.EndOfDayHelper
import com.example.util.JalaliCalendar
import kotlinx.coroutines.runBlocking

class TaskWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return TaskRemoteViewsFactory(applicationContext)
    }
}

private class TaskRemoteViewsFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var tasks: List<TaskEntity> = emptyList()
    private var persianDigits: Boolean = true
    private var compactMode: Boolean = false

    override fun onCreate() {}

    override fun onDataSetChanged() {
        val app = context.applicationContext as RooznegarApp
        runBlocking {
            val prefs = app.container.preferencesRepository.getPreferencesSync()
            persianDigits = prefs.persianDigits
            compactMode = prefs.widgetCompactMode
            val eod = EndOfDayHelper.evaluate(endOfDayMinutes = prefs.endOfDayMinutes)
            val allToday = app.container.database.taskDao().getTasksForDateSync(eod.activeDayEpochDay)
            tasks = if (prefs.widgetShowCompleted) {
                allToday
            } else {
                allToday.filter { !it.isCompleted }
            }
        }
    }

    override fun onDestroy() {
        tasks = emptyList()
    }

    override fun getCount(): Int = tasks.size

    override fun getViewAt(position: Int): RemoteViews {
        val task = tasks.getOrNull(position)
            ?: return RemoteViews(context.packageName, R.layout.widget_task_item)

        val views = RemoteViews(context.packageName, R.layout.widget_task_item)
        views.setTextViewText(R.id.widget_item_title, task.title)
        views.setImageViewResource(
            R.id.widget_item_check,
            if (task.isCompleted) R.drawable.ic_widget_check_on else R.drawable.ic_widget_check_off
        )

        if (task.isCompleted) {
            views.setInt(
                R.id.widget_item_title,
                "setPaintFlags",
                Paint.STRIKE_THRU_TEXT_FLAG or Paint.ANTI_ALIAS_FLAG
            )
            views.setTextColor(R.id.widget_item_title, 0xFF7D8C89.toInt())
        } else {
            views.setInt(R.id.widget_item_title, "setPaintFlags", Paint.ANTI_ALIAS_FLAG)
            views.setTextColor(R.id.widget_item_title, 0xFF172422.toInt())
        }

        val metaParts = mutableListOf<String>()
        if (!compactMode) {
            task.scheduledMinutesOfDay?.let {
                metaParts.add(JalaliCalendar.formatTime(it, persianDigits))
            }
            if (task.seriesId != null) {
                metaParts.add("تکرارشونده")
            }
        }
        if (metaParts.isNotEmpty()) {
            views.setViewVisibility(R.id.widget_item_meta, View.VISIBLE)
            views.setTextViewText(R.id.widget_item_meta, metaParts.joinToString(" • "))
        } else {
            views.setViewVisibility(R.id.widget_item_meta, View.GONE)
        }

        val fillInIntent = Intent().apply {
            putExtra(TaskWidgetProvider.EXTRA_TASK_ID, task.id)
            putExtra(TaskWidgetProvider.EXTRA_NEW_COMPLETED, !task.isCompleted)
        }
        views.setOnClickFillInIntent(R.id.widget_item_root, fillInIntent)
        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long = tasks.getOrNull(position)?.id ?: position.toLong()

    override fun hasStableIds(): Boolean = true
}
