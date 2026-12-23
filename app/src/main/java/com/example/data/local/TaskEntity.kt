package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tasks",
    indices = [
        Index(value = ["scheduledDateEpochDay"]),
        Index(value = ["isCompleted"]),
        Index(value = ["seriesId"]),
        Index(value = ["completedDateEpochDay"])
    ]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val scheduledDateEpochDay: Long? = null, // null = Inbox (صندوق ورودی)
    val scheduledMinutesOfDay: Int? = null,  // 0..1439
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0,

    // Preserved lifecycle timestamps & dates
    val createdAtMillis: Long = System.currentTimeMillis(),
    val initialDateEpochDay: Long? = null,
    val lastMovedAtMillis: Long? = null,
    val movedFromDateEpochDay: Long? = null,
    val moveCount: Int = 0,
    val completedAtMillis: Long? = null,
    val completedDateEpochDay: Long? = null,

    // End-of-day review tracking (cycle = reviewCutoffEpochDay dismissed by user)
    val eodDismissedForCycleEpochDay: Long? = null,

    // Reminder & Notification settings
    val reminderEnabled: Boolean = false,
    val reminderMinutesOfDay: Int? = null,
    val reminderRepeatIntervalMinutes: Int = 0, // 0 = no repeat, else 5/10/15/30/60
    val reminderMaxRepeats: Int = 1,
    val reminderFiredCount: Int = 0,
    val snoozedUntilMillis: Long? = null,

    // Recurrence linkage
    val seriesId: Long? = null,
    val occurrenceDateEpochDay: Long? = null,
    val isDetachedFromSeries: Boolean = false
)
