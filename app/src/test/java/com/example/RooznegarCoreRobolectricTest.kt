package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupManager
import com.example.data.local.AppDatabase
import com.example.data.local.RecurrenceType
import com.example.data.local.TaskPriority
import com.example.data.preferences.PreferencesRepository
import com.example.data.preferences.ThemeMode
import com.example.data.repository.TaskDraft
import com.example.data.repository.TaskRepository
import com.example.util.JalaliCalendar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RooznegarCoreRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: PreferencesRepository
    private lateinit var repo: TaskRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefsRepo = PreferencesRepository(context)
        repo = TaskRepository(context, db, prefsRepo)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun createReorderMoveAndSearchTasks_preservesLifecycleAndOrder() = runTest {
        val today = JalaliCalendar.civilToEpochDay(2026, 11, 28)

        // 1. Create Inbox task (only title required)
        val inboxId = repo.createTask(TaskDraft(title = "یادداشت بدون تاریخ"))
        val inboxList = repo.observeInboxTasks().first()
        assertEquals(1, inboxList.size)
        assertNull(inboxList.first().initialDateEpochDay)

        // 2. Move Inbox task to today -> preserves initialDateEpochDay (null) & records move timestamp
        repo.moveTaskToDate(inboxId, today)
        val movedTask = repo.getTaskById(inboxId)!!
        assertEquals(today, movedTask.scheduledDateEpochDay)
        assertNull(movedTask.initialDateEpochDay)
        assertNotNull(movedTask.lastMovedAtMillis)
        assertEquals(1, movedTask.moveCount)

        // 3. Create 2 more tasks for today and reorder permanently
        val id2 = repo.createTask(TaskDraft(title = "کار دوم", scheduledDateEpochDay = today))
        val id3 = repo.createTask(TaskDraft(title = "کار سوم", scheduledDateEpochDay = today))
        repo.reorderTasks(listOf(id3, inboxId, id2))

        val ordered = repo.observeTasksForDate(today).first()
        assertEquals(listOf(id3, inboxId, id2), ordered.map { it.id })

        // 4. Offline search finds task across DB
        val found = repo.searchTasks("بدون تاریخ").first()
        assertEquals(1, found.size)
        assertEquals(inboxId, found.first().id)
    }

    @Test
    fun completingRecurringTask_generatesOnlyNextOccurrenceWithoutDuplicates() = runTest {
        val start = JalaliCalendar.jalaliToEpochDay(1405, 9, 7)
        val firstId = repo.createTask(
            TaskDraft(
                title = "مطالعه روزانه",
                scheduledDateEpochDay = start,
                priority = TaskPriority.HIGH,
                recurrenceType = RecurrenceType.DAILY
            )
        )

        val firstTask = repo.getTaskById(firstId)!!
        assertNotNull(firstTask.seriesId)

        // Complete occurrence 1
        repo.setTaskCompleted(firstId, true)

        val completedFirst = repo.getTaskById(firstId)!!
        assertTrue(completedFirst.isCompleted)
        assertNotNull(completedFirst.completedAtMillis)

        // Next day has 1 uncompleted occurrence
        val tomorrowTasks = repo.observeTasksForDate(start + 1).first()
        assertEquals(1, tomorrowTasks.size)
        assertFalse(tomorrowTasks.first().isCompleted)
        assertEquals(firstTask.seriesId, tomorrowTasks.first().seriesId)

        // History contains completed occurrence
        val history = repo.observeCompletedHistory().first()
        assertEquals(1, history.size)
        assertEquals(firstId, history.first().id)
    }

    @Test
    fun backupExportValidationAndAtomicRestore_worksSafely() = runTest {
        val today = JalaliCalendar.jalaliToEpochDay(1405, 9, 7)
        prefsRepo.setThemeMode(ThemeMode.DARK)
        prefsRepo.setEndOfDayMinutes(23 * 60)

        repo.createTask(
            TaskDraft(
                title = "کار پشتیبان",
                description = "توضیحات تستی",
                scheduledDateEpochDay = today,
                priority = TaskPriority.URGENT,
                reminderEnabled = true,
                reminderMinutesOfDay = 10 * 60
            )
        )

        val json = repo.exportBackupJson()

        // Invalid JSON must fail validation without touching DB
        assertTrue(BackupManager.parseAndValidate("{broken").isFailure)
        assertTrue(BackupManager.parseAndValidate("""{"app":"Other","schemaVersion":1}""").isFailure)
        assertTrue(BackupManager.parseAndValidate("""{"app":"Rooznegar","schemaVersion":99}""").isFailure)

        // Valid JSON parses cleanly
        val parsed = BackupManager.parseAndValidate(json).getOrThrow()
        assertEquals(1, parsed.tasks.size)
        assertEquals(ThemeMode.DARK, parsed.settings.themeMode)
        assertEquals(23 * 60, parsed.settings.endOfDayMinutes)

        // Wipe DB and restore atomically
        db.taskDao().deleteAllTasks()
        assertEquals(0, repo.observeTasksForDate(today).first().size)

        repo.restoreBackup(parsed)
        val restored = repo.observeTasksForDate(today).first()
        assertEquals(1, restored.size)
        assertEquals("کار پشتیبان", restored.first().title)
        assertEquals(TaskPriority.URGENT, restored.first().priority)
    }
}
