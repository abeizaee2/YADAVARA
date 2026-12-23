package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.backup.BackupManager
import com.example.data.backup.ParsedBackup
import com.example.data.local.RecurrenceRuleEntity
import com.example.data.local.TaskEntity
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.data.repository.TaskDraft
import com.example.notifications.AlarmScheduler
import com.example.util.EndOfDayHelper
import com.example.util.EndOfDayStatus
import com.example.widget.TaskWidgetUpdater
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val container: AppContainer,
    private val appContext: android.content.Context
) : ViewModel() {

    private val repo = container.taskRepository
    private val prefsRepo = container.preferencesRepository

    val prefs: StateFlow<UserPreferences> = prefsRepo.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPreferences()
    )

    private val clockTickMillis = MutableStateFlow(System.currentTimeMillis())

    val eodStatus: StateFlow<EndOfDayStatus> = combine(clockTickMillis, prefs) { now, p ->
        EndOfDayHelper.evaluate(nowMillis = now, endOfDayMinutes = p.endOfDayMinutes)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = EndOfDayHelper.evaluate()
    )

    val activeDayEpochDay: StateFlow<Long> = eodStatus.map { it.activeDayEpochDay }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = EndOfDayHelper.evaluate().activeDayEpochDay
    )

    private val _selectedDateEpochDay = MutableStateFlow(EndOfDayHelper.evaluate().activeDayEpochDay)
    val selectedDateEpochDay: StateFlow<Long> = _selectedDateEpochDay.asStateFlow()

    val selectedDayTasks: StateFlow<List<TaskEntity>> = _selectedDateEpochDay
        .flatMapLatest { day -> repo.observeTasksForDate(day) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val inboxTasks: StateFlow<List<TaskEntity>> = repo.observeInboxTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val eodPendingTasks: StateFlow<List<TaskEntity>> = eodStatus
        .flatMapLatest { status ->
            repo.observeEodPendingTasks(status.reviewCutoffEpochDay, status.currentCycleEpochDay)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val searchResults: StateFlow<List<TaskEntity>> = _searchQuery
        .flatMapLatest { q ->
            if (q.isBlank()) flowOf(emptyList()) else repo.searchTasks(q)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _historyDateFilterEpochDay = MutableStateFlow<Long?>(null)
    val historyDateFilterEpochDay: StateFlow<Long?> = _historyDateFilterEpochDay.asStateFlow()

    val completedHistory: StateFlow<List<TaskEntity>> = repo.observeCompletedHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Editor Sheet state
    private val _isEditorOpen = MutableStateFlow(false)
    val isEditorOpen: StateFlow<Boolean> = _isEditorOpen.asStateFlow()

    private val _editingTask = MutableStateFlow<TaskEntity?>(null)
    val editingTask: StateFlow<TaskEntity?> = _editingTask.asStateFlow()

    private val _editingRule = MutableStateFlow<RecurrenceRuleEntity?>(null)
    val editingRule: StateFlow<RecurrenceRuleEntity?> = _editingRule.asStateFlow()

    private val _editorDefaultDate = MutableStateFlow<Long?>(null)
    val editorDefaultDate: StateFlow<Long?> = _editorDefaultDate.asStateFlow()

    // EOD Sheet state
    private val _isEodSheetOpen = MutableStateFlow(false)
    val isEodSheetOpen: StateFlow<Boolean> = _isEodSheetOpen.asStateFlow()

    // Backup Restore Preview
    private val _pendingBackupPreview = MutableStateFlow<ParsedBackup?>(null)
    val pendingBackupPreview: StateFlow<ParsedBackup?> = _pendingBackupPreview.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    fun refreshClockAndDay() {
        val oldActive = activeDayEpochDay.value
        val now = System.currentTimeMillis()
        clockTickMillis.value = now
        val newActive = EndOfDayHelper.evaluate(now, prefs.value.endOfDayMinutes).activeDayEpochDay
        if (_selectedDateEpochDay.value == oldActive && newActive != oldActive) {
            _selectedDateEpochDay.value = newActive
        }
    }

    fun selectDate(epochDay: Long) {
        _selectedDateEpochDay.value = epochDay
    }

    fun jumpToToday() {
        refreshClockAndDay()
        _selectedDateEpochDay.value = activeDayEpochDay.value
    }

    fun openNewTaskEditor(defaultDateEpochDay: Long?) {
        _editingTask.value = null
        _editingRule.value = null
        _editorDefaultDate.value = defaultDateEpochDay
        _isEditorOpen.value = true
    }

    fun openEditTaskEditor(task: TaskEntity) {
        viewModelScope.launch {
            val rule = task.seriesId?.let { repo.getRecurrenceRuleById(it) }
            _editingTask.value = task
            _editingRule.value = rule
            _editorDefaultDate.value = task.scheduledDateEpochDay
            _isEditorOpen.value = true
        }
    }

    fun openTaskById(taskId: Long) {
        viewModelScope.launch {
            val task = repo.getTaskById(taskId) ?: return@launch
            openEditTaskEditor(task)
        }
    }

    fun closeEditor() {
        _isEditorOpen.value = false
        _editingTask.value = null
        _editingRule.value = null
    }

    fun saveSingleTask(draft: TaskDraft) {
        viewModelScope.launch {
            val existing = _editingTask.value
            if (existing == null) {
                repo.createTask(draft)
                _snackbarMessages.tryEmit("کار جدید ثبت شد")
            } else {
                repo.updateTaskSingleOccurrence(existing.id, draft)
                _snackbarMessages.tryEmit("کار به‌روزرسانی شد")
            }
            closeEditor()
        }
    }

    fun saveSeriesTask(seriesId: Long, draft: TaskDraft) {
        viewModelScope.launch {
            val existing = _editingTask.value ?: return@launch
            repo.updateEntireSeries(existing.id, seriesId, draft)
            _snackbarMessages.tryEmit("برنامه تکرار به‌روزرسانی شد")
            closeEditor()
        }
    }

    fun deleteSingleTask(taskId: Long) {
        viewModelScope.launch {
            repo.deleteTaskOnly(taskId)
            _snackbarMessages.tryEmit("کار حذف شد")
            closeEditor()
        }
    }

    fun deleteEntireSeries(seriesId: Long) {
        viewModelScope.launch {
            repo.deleteEntireSeries(seriesId)
            _snackbarMessages.tryEmit("کل برنامه تکرار حذف شد")
            closeEditor()
        }
    }

    fun toggleTaskCompleted(task: TaskEntity) {
        viewModelScope.launch {
            repo.setTaskCompleted(task.id, !task.isCompleted)
        }
    }

    fun snoozeTask(taskId: Long, minutes: Int) {
        viewModelScope.launch {
            repo.snoozeTask(taskId, minutes)
            _snackbarMessages.tryEmit("یادآور به مدت $minutes دقیقه به تعویق افتاد")
        }
    }

    fun reorderTasks(orderedIds: List<Long>) {
        viewModelScope.launch {
            repo.reorderTasks(orderedIds)
        }
    }

    fun moveTaskToDate(taskId: Long, targetDateEpochDay: Long?) {
        viewModelScope.launch {
            repo.moveTaskToDate(taskId, targetDateEpochDay)
            _snackbarMessages.tryEmit(
                if (targetDateEpochDay == null) "به صندوق ورودی منتقل شد" else "تاریخ کار تغییر یافت"
            )
        }
    }

    // End of Day Review actions
    fun openEodReview() {
        _isEodSheetOpen.value = true
    }

    fun closeEodReview() {
        _isEodSheetOpen.value = false
    }

    fun moveEodTasksToDate(taskIds: List<Long>, targetDateEpochDay: Long) {
        viewModelScope.launch {
            repo.bulkMoveTasksToDate(taskIds, targetDateEpochDay)
            _snackbarMessages.tryEmit("کارهای انتخاب‌شده منتقل شدند")
            if (eodPendingTasks.value.isEmpty()) _isEodSheetOpen.value = false
        }
    }

    fun keepEodTasks(taskIds: List<Long>) {
        viewModelScope.launch {
            repo.dismissEodTasks(taskIds, eodStatus.value.currentCycleEpochDay)
            _snackbarMessages.tryEmit("کارها در تاریخ فعلی باقی ماندند")
            _isEodSheetOpen.value = false
        }
    }

    fun deleteEodTasks(taskIds: List<Long>) {
        viewModelScope.launch {
            repo.bulkDeleteTasks(taskIds)
            _snackbarMessages.tryEmit("کارهای انتخاب‌شده حذف شدند")
            if (eodPendingTasks.value.isEmpty()) _isEodSheetOpen.value = false
        }
    }

    // Search & History
    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setHistoryDateFilter(epochDay: Long?) {
        _historyDateFilterEpochDay.value = epochDay
    }

    // Settings
    fun setEndOfDayMinutes(minutes: Int) {
        viewModelScope.launch {
            prefsRepo.setEndOfDayMinutes(minutes)
            clockTickMillis.value = System.currentTimeMillis()
            val p = prefsRepo.getPreferencesSync()
            AlarmScheduler.scheduleEndOfDayCheck(
                appContext,
                p.endOfDayMinutes,
                p.eodReminderEnabled,
                p.notificationsEnabled
            )
        }
    }

    fun setEodReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setEodReminderEnabled(enabled)
            val p = prefsRepo.getPreferencesSync()
            AlarmScheduler.scheduleEndOfDayCheck(
                appContext,
                p.endOfDayMinutes,
                p.eodReminderEnabled,
                p.notificationsEnabled
            )
        }
    }

    fun setDefaultReminderEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setDefaultReminderEnabled(enabled) }
    }

    fun setDefaultReminderMinutes(minutes: Int) {
        viewModelScope.launch { prefsRepo.setDefaultReminderMinutes(minutes) }
    }

    fun setDefaultRepeatInterval(minutes: Int) {
        viewModelScope.launch { prefsRepo.setDefaultRepeatIntervalMinutes(minutes) }
    }

    fun setDefaultMaxRepeats(count: Int) {
        viewModelScope.launch { prefsRepo.setDefaultMaxRepeats(count) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setNotificationsEnabled(enabled)
            repo.rescheduleAllAlarms()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setDynamicColor(enabled) }
    }

    fun setWidgetShowCompleted(show: Boolean) {
        viewModelScope.launch {
            prefsRepo.setWidgetShowCompleted(show)
            TaskWidgetUpdater.updateAll(appContext)
        }
    }

    fun setWidgetCompactMode(compact: Boolean) {
        viewModelScope.launch {
            prefsRepo.setWidgetCompactMode(compact)
            TaskWidgetUpdater.updateAll(appContext)
        }
    }

    fun setPersianDigits(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setPersianDigits(enabled)
            TaskWidgetUpdater.updateAll(appContext)
        }
    }

    // Backup & Restore
    suspend fun generateBackupJson(): String = repo.exportBackupJson()

    fun validateBackupJson(json: String) {
        val result = BackupManager.parseAndValidate(json)
        result.onSuccess { parsed ->
            _pendingBackupPreview.value = parsed
        }.onFailure { err ->
            _snackbarMessages.tryEmit(err.message ?: "فایل پشتیبان معتبر نیست.")
        }
    }

    fun confirmRestoreBackup() {
        val parsed = _pendingBackupPreview.value ?: return
        viewModelScope.launch {
            runCatching {
                repo.restoreBackup(parsed)
            }.onSuccess {
                _pendingBackupPreview.value = null
                refreshClockAndDay()
                _snackbarMessages.tryEmit("بازیابی پشتیبان با موفقیت انجام شد")
            }.onFailure { err ->
                _pendingBackupPreview.value = null
                _snackbarMessages.tryEmit("خطا در بازیابی: ${err.message ?: "نامشخص"}")
            }
        }
    }

    fun cancelRestorePreview() {
        _pendingBackupPreview.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessages.tryEmit(msg)
    }

    class Factory(
        private val container: AppContainer,
        private val appContext: android.content.Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container, appContext) as T
        }
    }
}
