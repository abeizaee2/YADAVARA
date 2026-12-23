package com.example.data.local

enum class TaskPriority(val level: Int, val labelFa: String) {
    LOW(0, "کم"),
    MEDIUM(1, "متوسط"),
    HIGH(2, "بالا"),
    URGENT(3, "فوری");

    companion object {
        fun fromLevel(level: Int): TaskPriority =
            entries.firstOrNull { it.level == level } ?: MEDIUM
    }
}

enum class RecurrenceType(val code: String, val labelFa: String) {
    NONE("NONE", "بدون تکرار"),
    DAILY("DAILY", "روزانه"),
    WEEKLY("WEEKLY", "هفتگی"),
    MONTHLY("MONTHLY", "ماهانه (شمسی)"),
    SPECIFIC_WEEKDAYS("SPECIFIC_WEEKDAYS", "روزهای خاص هفته"),
    CUSTOM_INTERVAL("CUSTOM_INTERVAL", "بازه مشخص");

    companion object {
        fun fromCode(code: String): RecurrenceType =
            entries.firstOrNull { it.code == code } ?: NONE
    }
}
