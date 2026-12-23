package com.example

import android.app.Application
import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.TaskRepository
import com.example.notifications.AlarmScheduler
import com.example.notifications.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    val database: AppDatabase = AppDatabase.getInstance(context)
    val preferencesRepository: PreferencesRepository = PreferencesRepository(context)
    val taskRepository: TaskRepository = TaskRepository(context, database, preferencesRepository)
}

class RooznegarApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.createChannels(this)
        appScope.launch {
            val prefs = container.preferencesRepository.getPreferencesSync()
            AlarmScheduler.scheduleEndOfDayCheck(
                context = this@RooznegarApp,
                endOfDayMinutes = prefs.endOfDayMinutes,
                eodReminderEnabled = prefs.eodReminderEnabled,
                notificationsEnabled = prefs.notificationsEnabled
            )
        }
    }
}
