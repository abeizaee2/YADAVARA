package com.example.data.local

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun fromPriority(value: TaskPriority): Int = value.level

    @TypeConverter
    fun toPriority(level: Int): TaskPriority = TaskPriority.fromLevel(level)

    @TypeConverter
    fun fromRecurrenceType(value: RecurrenceType): String = value.code

    @TypeConverter
    fun toRecurrenceType(code: String): RecurrenceType = RecurrenceType.fromCode(code)
}
