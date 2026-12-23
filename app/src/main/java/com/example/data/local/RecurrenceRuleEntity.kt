package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recurrence_rules")
data class RecurrenceRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val scheduledMinutesOfDay: Int? = null,
    val reminderEnabled: Boolean = false,
    val reminderMinutesOfDay: Int? = null,
    val reminderRepeatIntervalMinutes: Int = 0,
    val reminderMaxRepeats: Int = 1,
    val recurrenceType: RecurrenceType = RecurrenceType.DAILY,
    val intervalDays: Int = 1,
    val weekdaysMask: Int = 0, // bit 0 = Saturday .. bit 6 = Friday
    val jalaliDayOfMonth: Int = 1,
    val startDateEpochDay: Long,
    val endDateEpochDay: Long? = null,
    val isActive: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)
