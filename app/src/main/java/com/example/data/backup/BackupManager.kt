package com.example.data.backup

import com.example.data.local.RecurrenceRuleEntity
import com.example.data.local.RecurrenceType
import com.example.data.local.TaskEntity
import com.example.data.local.TaskPriority
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.util.JalaliCalendar
import org.json.JSONArray
import org.json.JSONObject

data class ParsedBackup(
    val schemaVersion: Int,
    val exportedAtMillis: Long,
    val exportedJalaliDate: String,
    val settings: UserPreferences,
    val recurrenceRules: List<RecurrenceRuleEntity>,
    val tasks: List<TaskEntity>
)

object BackupManager {

    const val APP_SIGNATURE = "Rooznegar"
    const val CURRENT_SCHEMA_VERSION = 1

    fun serialize(
        tasks: List<TaskEntity>,
        rules: List<RecurrenceRuleEntity>,
        settings: UserPreferences,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject()
        root.put("app", APP_SIGNATURE)
        root.put("schemaVersion", CURRENT_SCHEMA_VERSION)
        root.put("exportedAtMillis", nowMillis)
        root.put("exportedJalaliDate", JalaliCalendar.fromMillis(nowMillis).formatNumeric(persianDigits = false))

        val settingsObj = JSONObject().apply {
            put("endOfDayMinutes", settings.endOfDayMinutes)
            put("eodReminderEnabled", settings.eodReminderEnabled)
            put("defaultReminderEnabled", settings.defaultReminderEnabled)
            put("defaultReminderMinutes", settings.defaultReminderMinutes)
            put("defaultRepeatIntervalMinutes", settings.defaultRepeatIntervalMinutes)
            put("defaultMaxRepeats", settings.defaultMaxRepeats)
            put("notificationsEnabled", settings.notificationsEnabled)
            put("themeMode", settings.themeMode.code)
            put("dynamicColor", settings.dynamicColor)
            put("widgetShowCompleted", settings.widgetShowCompleted)
            put("widgetCompactMode", settings.widgetCompactMode)
            put("persianDigits", settings.persianDigits)
        }
        root.put("settings", settingsObj)

        val rulesArr = JSONArray()
        for (rule in rules) {
            rulesArr.put(
                JSONObject().apply {
                    put("id", rule.id)
                    put("title", rule.title)
                    put("description", rule.description)
                    put("priority", rule.priority.level)
                    putNullableInt("scheduledMinutesOfDay", rule.scheduledMinutesOfDay)
                    put("reminderEnabled", rule.reminderEnabled)
                    putNullableInt("reminderMinutesOfDay", rule.reminderMinutesOfDay)
                    put("reminderRepeatIntervalMinutes", rule.reminderRepeatIntervalMinutes)
                    put("reminderMaxRepeats", rule.reminderMaxRepeats)
                    put("recurrenceType", rule.recurrenceType.code)
                    put("intervalDays", rule.intervalDays)
                    put("weekdaysMask", rule.weekdaysMask)
                    put("jalaliDayOfMonth", rule.jalaliDayOfMonth)
                    put("startDateEpochDay", rule.startDateEpochDay)
                    putNullableLong("endDateEpochDay", rule.endDateEpochDay)
                    put("isActive", rule.isActive)
                    put("createdAtMillis", rule.createdAtMillis)
                }
            )
        }
        root.put("recurrenceRules", rulesArr)

        val tasksArr = JSONArray()
        for (task in tasks) {
            tasksArr.put(
                JSONObject().apply {
                    put("id", task.id)
                    put("title", task.title)
                    put("description", task.description)
                    putNullableLong("scheduledDateEpochDay", task.scheduledDateEpochDay)
                    putNullableInt("scheduledMinutesOfDay", task.scheduledMinutesOfDay)
                    put("priority", task.priority.level)
                    put("isCompleted", task.isCompleted)
                    put("sortOrder", task.sortOrder)
                    put("createdAtMillis", task.createdAtMillis)
                    putNullableLong("initialDateEpochDay", task.initialDateEpochDay)
                    putNullableLong("lastMovedAtMillis", task.lastMovedAtMillis)
                    putNullableLong("movedFromDateEpochDay", task.movedFromDateEpochDay)
                    put("moveCount", task.moveCount)
                    putNullableLong("completedAtMillis", task.completedAtMillis)
                    putNullableLong("completedDateEpochDay", task.completedDateEpochDay)
                    putNullableLong("eodDismissedForCycleEpochDay", task.eodDismissedForCycleEpochDay)
                    put("reminderEnabled", task.reminderEnabled)
                    putNullableInt("reminderMinutesOfDay", task.reminderMinutesOfDay)
                    put("reminderRepeatIntervalMinutes", task.reminderRepeatIntervalMinutes)
                    put("reminderMaxRepeats", task.reminderMaxRepeats)
                    put("reminderFiredCount", task.reminderFiredCount)
                    putNullableLong("snoozedUntilMillis", task.snoozedUntilMillis)
                    putNullableLong("seriesId", task.seriesId)
                    putNullableLong("occurrenceDateEpochDay", task.occurrenceDateEpochDay)
                    put("isDetachedFromSeries", task.isDetachedFromSeries)
                }
            )
        }
        root.put("tasks", tasksArr)

        return root.toString(2)
    }

    fun parseAndValidate(jsonString: String): Result<ParsedBackup> {
        return runCatching {
            if (jsonString.isBlank()) {
                throw IllegalArgumentException("فایل پشتیبان خالی است.")
            }
            val root = JSONObject(jsonString)

            val appSig = root.optString("app", "")
            if (appSig != APP_SIGNATURE) {
                throw IllegalArgumentException("این فایل متعلق به برنامه روزنگار نیست.")
            }

            if (!root.has("schemaVersion")) {
                throw IllegalArgumentException("نسخه ساختار فایل پشتیبان مشخص نیست.")
            }
            val schemaVersion = root.getInt("schemaVersion")
            if (schemaVersion < 1 || schemaVersion > CURRENT_SCHEMA_VERSION) {
                throw IllegalArgumentException("نسخه فایل پشتیبان ($schemaVersion) با این نسخه برنامه سازگار نیست.")
            }

            val exportedAtMillis = root.optLong("exportedAtMillis", System.currentTimeMillis())
            val exportedJalaliDate = root.optString("exportedJalaliDate", "")

            val settingsObj = root.optJSONObject("settings")
                ?: throw IllegalArgumentException("بخش تنظیمات در فایل پشتیبان یافت نشد.")

            val settings = UserPreferences(
                endOfDayMinutes = settingsObj.optInt("endOfDayMinutes", 0).coerceIn(0, 1439),
                eodReminderEnabled = settingsObj.optBoolean("eodReminderEnabled", true),
                defaultReminderEnabled = settingsObj.optBoolean("defaultReminderEnabled", false),
                defaultReminderMinutes = settingsObj.optInt("defaultReminderMinutes", 540).coerceIn(0, 1439),
                defaultRepeatIntervalMinutes = settingsObj.optInt("defaultRepeatIntervalMinutes", 10).coerceIn(0, 180),
                defaultMaxRepeats = settingsObj.optInt("defaultMaxRepeats", 1).coerceIn(1, 10),
                notificationsEnabled = settingsObj.optBoolean("notificationsEnabled", true),
                themeMode = ThemeMode.fromCode(settingsObj.optString("themeMode", "SYSTEM")),
                dynamicColor = settingsObj.optBoolean("dynamicColor", false),
                widgetShowCompleted = settingsObj.optBoolean("widgetShowCompleted", false),
                widgetCompactMode = settingsObj.optBoolean("widgetCompactMode", false),
                persianDigits = settingsObj.optBoolean("persianDigits", true)
            )

            val rulesArr = root.optJSONArray("recurrenceRules")
                ?: throw IllegalArgumentException("بخش قوانین تکرار در فایل پشتیبان نامعتبر است.")
            val rules = mutableListOf<RecurrenceRuleEntity>()
            val ruleIds = HashSet<Long>()
            for (i in 0 until rulesArr.length()) {
                val obj = rulesArr.getJSONObject(i)
                val id = obj.getLong("id")
                if (id <= 0L || !ruleIds.add(id)) {
                    throw IllegalArgumentException("شناسه تکراری یا نامعتبر در قوانین تکرار (ردیف ${i + 1}).")
                }
                val title = obj.getString("title").trim()
                if (title.isEmpty()) {
                    throw IllegalArgumentException("عنوان قانون تکرار در ردیف ${i + 1} خالی است.")
                }
                val typeCode = obj.getString("recurrenceType")
                if (RecurrenceType.entries.none { it.code == typeCode }) {
                    throw IllegalArgumentException("نوع تکرار نامعتبر در ردیف ${i + 1}.")
                }
                rules.add(
                    RecurrenceRuleEntity(
                        id = id,
                        title = title,
                        description = obj.optString("description", ""),
                        priority = TaskPriority.fromLevel(obj.optInt("priority", TaskPriority.MEDIUM.level)),
                        scheduledMinutesOfDay = obj.optNullableInt("scheduledMinutesOfDay")?.coerceIn(0, 1439),
                        reminderEnabled = obj.optBoolean("reminderEnabled", false),
                        reminderMinutesOfDay = obj.optNullableInt("reminderMinutesOfDay")?.coerceIn(0, 1439),
                        reminderRepeatIntervalMinutes = obj.optInt("reminderRepeatIntervalMinutes", 0).coerceIn(0, 180),
                        reminderMaxRepeats = obj.optInt("reminderMaxRepeats", 1).coerceIn(1, 10),
                        recurrenceType = RecurrenceType.fromCode(typeCode),
                        intervalDays = obj.optInt("intervalDays", 1).coerceAtLeast(1),
                        weekdaysMask = obj.optInt("weekdaysMask", 0),
                        jalaliDayOfMonth = obj.optInt("jalaliDayOfMonth", 1).coerceIn(1, 31),
                        startDateEpochDay = obj.getLong("startDateEpochDay"),
                        endDateEpochDay = obj.optNullableLong("endDateEpochDay"),
                        isActive = obj.optBoolean("isActive", true),
                        createdAtMillis = obj.optLong("createdAtMillis", exportedAtMillis)
                    )
                )
            }

            val tasksArr = root.optJSONArray("tasks")
                ?: throw IllegalArgumentException("بخش کارها در فایل پشتیبان نامعتبر است.")
            val tasks = mutableListOf<TaskEntity>()
            val taskIds = HashSet<Long>()
            for (i in 0 until tasksArr.length()) {
                val obj = tasksArr.getJSONObject(i)
                val id = obj.getLong("id")
                if (id <= 0L || !taskIds.add(id)) {
                    throw IllegalArgumentException("شناسه تکراری یا نامعتبر در فهرست کارها (ردیف ${i + 1}).")
                }
                val title = obj.getString("title").trim()
                if (title.isEmpty()) {
                    throw IllegalArgumentException("عنوان کار در ردیف ${i + 1} خالی است.")
                }
                val seriesId = obj.optNullableLong("seriesId")
                if (seriesId != null && seriesId !in ruleIds) {
                    throw IllegalArgumentException("ارجاع به قانون تکرار ناموجود در کار ردیف ${i + 1}.")
                }
                tasks.add(
                    TaskEntity(
                        id = id,
                        title = title,
                        description = obj.optString("description", ""),
                        scheduledDateEpochDay = obj.optNullableLong("scheduledDateEpochDay"),
                        scheduledMinutesOfDay = obj.optNullableInt("scheduledMinutesOfDay")?.coerceIn(0, 1439),
                        priority = TaskPriority.fromLevel(obj.optInt("priority", TaskPriority.MEDIUM.level)),
                        isCompleted = obj.optBoolean("isCompleted", false),
                        sortOrder = obj.optInt("sortOrder", i),
                        createdAtMillis = obj.optLong("createdAtMillis", exportedAtMillis),
                        initialDateEpochDay = obj.optNullableLong("initialDateEpochDay"),
                        lastMovedAtMillis = obj.optNullableLong("lastMovedAtMillis"),
                        movedFromDateEpochDay = obj.optNullableLong("movedFromDateEpochDay"),
                        moveCount = obj.optInt("moveCount", 0).coerceAtLeast(0),
                        completedAtMillis = obj.optNullableLong("completedAtMillis"),
                        completedDateEpochDay = obj.optNullableLong("completedDateEpochDay"),
                        eodDismissedForCycleEpochDay = obj.optNullableLong("eodDismissedForCycleEpochDay"),
                        reminderEnabled = obj.optBoolean("reminderEnabled", false),
                        reminderMinutesOfDay = obj.optNullableInt("reminderMinutesOfDay")?.coerceIn(0, 1439),
                        reminderRepeatIntervalMinutes = obj.optInt("reminderRepeatIntervalMinutes", 0).coerceIn(0, 180),
                        reminderMaxRepeats = obj.optInt("reminderMaxRepeats", 1).coerceIn(1, 10),
                        reminderFiredCount = obj.optInt("reminderFiredCount", 0).coerceAtLeast(0),
                        snoozedUntilMillis = obj.optNullableLong("snoozedUntilMillis"),
                        seriesId = seriesId,
                        occurrenceDateEpochDay = obj.optNullableLong("occurrenceDateEpochDay"),
                        isDetachedFromSeries = obj.optBoolean("isDetachedFromSeries", false)
                    )
                )
            }

            ParsedBackup(
                schemaVersion = schemaVersion,
                exportedAtMillis = exportedAtMillis,
                exportedJalaliDate = exportedJalaliDate,
                settings = settings,
                recurrenceRules = rules,
                tasks = tasks
            )
        }
    }

    private fun JSONObject.putNullableLong(key: String, value: Long?) {
        if (value == null) put(key, JSONObject.NULL) else put(key, value)
    }

    private fun JSONObject.putNullableInt(key: String, value: Int?) {
        if (value == null) put(key, JSONObject.NULL) else put(key, value)
    }

    private fun JSONObject.optNullableLong(key: String): Long? {
        return if (!has(key) || isNull(key)) null else getLong(key)
    }

    private fun JSONObject.optNullableInt(key: String): Int? {
        return if (!has(key) || isNull(key)) null else getInt(key)
    }
}
