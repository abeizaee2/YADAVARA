package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "rooznegar_prefs")

enum class ThemeMode(val code: String, val labelFa: String) {
    SYSTEM("SYSTEM", "پیروی از سیستم"),
    LIGHT("LIGHT", "روشن"),
    DARK("DARK", "تاریک");

    companion object {
        fun fromCode(code: String?): ThemeMode =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

data class UserPreferences(
    val endOfDayMinutes: Int = 0, // 00:00 default
    val eodReminderEnabled: Boolean = true,
    val defaultReminderEnabled: Boolean = false,
    val defaultReminderMinutes: Int = 540, // 09:00
    val defaultRepeatIntervalMinutes: Int = 10,
    val defaultMaxRepeats: Int = 1,
    val notificationsEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val widgetShowCompleted: Boolean = false,
    val widgetCompactMode: Boolean = false,
    val persianDigits: Boolean = true
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val END_OF_DAY_MINUTES = intPreferencesKey("end_of_day_minutes")
        val EOD_REMINDER_ENABLED = booleanPreferencesKey("eod_reminder_enabled")
        val DEFAULT_REMINDER_ENABLED = booleanPreferencesKey("default_reminder_enabled")
        val DEFAULT_REMINDER_MINUTES = intPreferencesKey("default_reminder_minutes")
        val DEFAULT_REPEAT_INTERVAL = intPreferencesKey("default_repeat_interval_minutes")
        val DEFAULT_MAX_REPEATS = intPreferencesKey("default_max_repeats")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val WIDGET_SHOW_COMPLETED = booleanPreferencesKey("widget_show_completed")
        val WIDGET_COMPACT_MODE = booleanPreferencesKey("widget_compact_mode")
        val PERSIAN_DIGITS = booleanPreferencesKey("persian_digits")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            endOfDayMinutes = (prefs[Keys.END_OF_DAY_MINUTES] ?: 0).coerceIn(0, 1439),
            eodReminderEnabled = prefs[Keys.EOD_REMINDER_ENABLED] ?: true,
            defaultReminderEnabled = prefs[Keys.DEFAULT_REMINDER_ENABLED] ?: false,
            defaultReminderMinutes = (prefs[Keys.DEFAULT_REMINDER_MINUTES] ?: 540).coerceIn(0, 1439),
            defaultRepeatIntervalMinutes = (prefs[Keys.DEFAULT_REPEAT_INTERVAL] ?: 10).coerceIn(0, 180),
            defaultMaxRepeats = (prefs[Keys.DEFAULT_MAX_REPEATS] ?: 1).coerceIn(1, 10),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            themeMode = ThemeMode.fromCode(prefs[Keys.THEME_MODE]),
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            widgetShowCompleted = prefs[Keys.WIDGET_SHOW_COMPLETED] ?: false,
            widgetCompactMode = prefs[Keys.WIDGET_COMPACT_MODE] ?: false,
            persianDigits = prefs[Keys.PERSIAN_DIGITS] ?: true
        )
    }

    suspend fun getPreferencesSync(): UserPreferences = preferencesFlow.first()

    suspend fun setEndOfDayMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.END_OF_DAY_MINUTES] = minutes.coerceIn(0, 1439) }
    }

    suspend fun setEodReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.EOD_REMINDER_ENABLED] = enabled }
    }

    suspend fun setDefaultReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DEFAULT_REMINDER_ENABLED] = enabled }
    }

    suspend fun setDefaultReminderMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_REMINDER_MINUTES] = minutes.coerceIn(0, 1439) }
    }

    suspend fun setDefaultRepeatIntervalMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_REPEAT_INTERVAL] = minutes.coerceIn(0, 180) }
    }

    suspend fun setDefaultMaxRepeats(count: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_MAX_REPEATS] = count.coerceIn(1, 10) }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.code }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setWidgetShowCompleted(show: Boolean) {
        context.dataStore.edit { it[Keys.WIDGET_SHOW_COMPLETED] = show }
    }

    suspend fun setWidgetCompactMode(compact: Boolean) {
        context.dataStore.edit { it[Keys.WIDGET_COMPACT_MODE] = compact }
    }

    suspend fun setPersianDigits(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PERSIAN_DIGITS] = enabled }
    }

    suspend fun restorePreferences(prefs: UserPreferences) {
        context.dataStore.edit { store ->
            store[Keys.END_OF_DAY_MINUTES] = prefs.endOfDayMinutes.coerceIn(0, 1439)
            store[Keys.EOD_REMINDER_ENABLED] = prefs.eodReminderEnabled
            store[Keys.DEFAULT_REMINDER_ENABLED] = prefs.defaultReminderEnabled
            store[Keys.DEFAULT_REMINDER_MINUTES] = prefs.defaultReminderMinutes.coerceIn(0, 1439)
            store[Keys.DEFAULT_REPEAT_INTERVAL] = prefs.defaultRepeatIntervalMinutes.coerceIn(0, 180)
            store[Keys.DEFAULT_MAX_REPEATS] = prefs.defaultMaxRepeats.coerceIn(1, 10)
            store[Keys.NOTIFICATIONS_ENABLED] = prefs.notificationsEnabled
            store[Keys.THEME_MODE] = prefs.themeMode.code
            store[Keys.DYNAMIC_COLOR] = prefs.dynamicColor
            store[Keys.WIDGET_SHOW_COMPLETED] = prefs.widgetShowCompleted
            store[Keys.WIDGET_COMPACT_MODE] = prefs.widgetCompactMode
            store[Keys.PERSIAN_DIGITS] = prefs.persianDigits
        }
    }
}
