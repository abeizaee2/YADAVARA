package com.example.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.backup.ParsedBackup
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.notifications.AlarmScheduler
import com.example.notifications.NotificationHelper
import com.example.ui.components.JalaliTimePickerDialog
import com.example.util.JalaliCalendar
import com.example.widget.TaskWidgetProvider
import com.example.widget.TaskWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    pendingBackupPreview: ParsedBackup?,
    onSetEndOfDayMinutes: (Int) -> Unit,
    onSetEodReminderEnabled: (Boolean) -> Unit,
    onSetNotificationsEnabled: (Boolean) -> Unit,
    onSetDefaultReminderEnabled: (Boolean) -> Unit,
    onSetDefaultReminderMinutes: (Int) -> Unit,
    onSetDefaultRepeatInterval: (Int) -> Unit,
    onSetDefaultMaxRepeats: (Int) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetPersianDigits: (Boolean) -> Unit,
    onSetWidgetShowCompleted: (Boolean) -> Unit,
    onSetWidgetCompactMode: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onGenerateBackupJson: suspend () -> String,
    onValidateBackupJson: (String) -> Unit,
    onConfirmRestoreBackup: () -> Unit,
    onCancelRestorePreview: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showEodTimePicker by remember { mutableStateOf(false) }
    var showDefaultReminderTimePicker by remember { mutableStateOf(false) }

    val hasNotifPerm = NotificationHelper.hasNotificationPermission(context)
    val canExactAlarm = AlarmScheduler.canScheduleExactAlarms(context)

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = withContext(Dispatchers.IO) { onGenerateBackupJson() }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("خطا در باز کردن فایل خروجی")
                    }
                }.onSuccess {
                    onShowMessage("فایل پشتیبان با موفقیت ذخیره شد")
                }.onFailure { err ->
                    onShowMessage("خطا در تهیه پشتیبان: ${err.message ?: "نامشخص"}")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            input.bufferedReader(Charsets.UTF_8).readText()
                        } ?: error("امکان خواندن فایل انتخاب‌شده وجود ندارد")
                    }
                }.onSuccess { text ->
                    onValidateBackupJson(text)
                }.onFailure { err ->
                    onShowMessage("خطا در خواندن فایل: ${err.message ?: "نامشخص"}")
                }
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "تنظیمات و پشتیبان‌گیری",
                    style = MaterialTheme.typography.headlineMedium
                )
            }

            // 1. End of Day Section
            item {
                SettingsGroupCard(
                    icon = Icons.Outlined.NightsStay,
                    title = "مدیریت پایان روز"
                ) {
                    SettingsActionRow(
                        title = "ساعت پایان روز",
                        subtitle = "پیش‌فرض ۰۰:۰۰ (زمان بررسی کارهای انجام‌نشده)",
                        trailing = {
                            AssistChip(
                                onClick = { showEodTimePicker = true },
                                label = {
                                    Text(JalaliCalendar.formatTime(prefs.endOfDayMinutes, prefs.persianDigits))
                                },
                                modifier = Modifier.testTag("settings_eod_time_btn")
                            )
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SettingsSwitchRow(
                        title = "اعلان جمع‌بندی پایان روز",
                        subtitle = "در پایان روز برای بررسی کارهای انجام‌نشده اعلان ارسال شود",
                        checked = prefs.eodReminderEnabled,
                        onCheckedChange = onSetEodReminderEnabled
                    )
                }
            }

            // 2. Notifications & Permissions & Default Reminder
            item {
                SettingsGroupCard(
                    icon = Icons.Outlined.NotificationsActive,
                    title = "یادآوری و اعلان‌ها"
                ) {
                    SettingsSwitchRow(
                        title = "فعال‌بودن اعلان‌های برنامه",
                        subtitle = "کنترل کلی نمایش اعلان یادآوری کارها",
                        checked = prefs.notificationsEnabled,
                        onCheckedChange = onSetNotificationsEnabled
                    )

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPerm) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "مجوز ارسال اعلان غیرفعال است",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "برای دریافت یادآوری‌ها مجوز اعلان را فعال کنید.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(onClick = onRequestNotificationPermission) {
                                Text("اعطای مجوز")
                            }
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Alarm,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = if (canExactAlarm) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                                    )
                                    Text(
                                        text = if (canExactAlarm) "زمان‌بندی دقیق آلارم فعال است" else "زمان‌بندی دقیق آلارم محدود است",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Text(
                                    text = if (canExactAlarm) "یادآوری‌ها در ثانیه دقیق اجرا می‌شوند."
                                    else "برای دقت کامل در پس‌زمینه، دسترسی زنگ دقیق را باز کنید.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!canExactAlarm) {
                                FilledTonalButton(onClick = {
                                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    runCatching { context.startActivity(intent) }
                                }) {
                                    Text("تنظیم")
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    SettingsSwitchRow(
                        title = "یادآوری پیش‌فرض برای کار جدید",
                        subtitle = "فعال‌سازی خودکار یادآور هنگام ثبت کار جدید",
                        checked = prefs.defaultReminderEnabled,
                        onCheckedChange = onSetDefaultReminderEnabled
                    )

                    if (prefs.defaultReminderEnabled) {
                        SettingsActionRow(
                            title = "ساعت پیش‌فرض یادآوری",
                            subtitle = null,
                            trailing = {
                                AssistChip(
                                    onClick = { showDefaultReminderTimePicker = true },
                                    label = {
                                        Text(JalaliCalendar.formatTime(prefs.defaultReminderMinutes, prefs.persianDigits))
                                    }
                                )
                            }
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "فاصله یادآوری مجدد پیش‌فرض",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0 to "بدون تکرار", 5 to "۵د", 10 to "۱۰د", 15 to "۱۵د", 30 to "۳۰د")
                                .forEach { (mins, label) ->
                                    FilterChip(
                                        selected = prefs.defaultRepeatIntervalMinutes == mins,
                                        onClick = { onSetDefaultRepeatInterval(mins) },
                                        label = { Text(label) }
                                    )
                                }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("تعداد تکرار پیش‌فرض اعلان", style = MaterialTheme.typography.bodyMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (prefs.defaultMaxRepeats > 1) onSetDefaultMaxRepeats(prefs.defaultMaxRepeats - 1) },
                                enabled = prefs.defaultMaxRepeats > 1
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "کاهش")
                            }
                            Text(
                                text = "${JalaliCalendar.formatNumber(prefs.defaultMaxRepeats, prefs.persianDigits)} بار",
                                style = MaterialTheme.typography.titleSmall
                            )
                            IconButton(
                                onClick = { if (prefs.defaultMaxRepeats < 10) onSetDefaultMaxRepeats(prefs.defaultMaxRepeats + 1) },
                                enabled = prefs.defaultMaxRepeats < 10
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "افزایش")
                            }
                        }
                    }
                }
            }

            // 3. Appearance & Theme
            item {
                SettingsGroupCard(
                    icon = Icons.Outlined.Palette,
                    title = "ظاهر و نمایش"
                ) {
                    Text("تم برنامه", style = MaterialTheme.typography.bodyMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.labelFa) }
                            )
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        SettingsSwitchRow(
                            title = "رنگ پویا (Material You)",
                            subtitle = "هماهنگی رنگ برنامه با تصویر زمینه دستگاه",
                            checked = prefs.dynamicColor,
                            onCheckedChange = onSetDynamicColor
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SettingsSwitchRow(
                        title = "نمایش اعداد فارسی",
                        subtitle = "استفاده از ارقام فارسی (۰ تا ۹) در تقویم و ساعت‌ها",
                        checked = prefs.persianDigits,
                        onCheckedChange = onSetPersianDigits
                    )
                }
            }

            // 4. Widget Settings
            item {
                SettingsGroupCard(
                    icon = Icons.Outlined.Widgets,
                    title = "تنظیمات ویجت صفحه اصلی"
                ) {
                    SettingsSwitchRow(
                        title = "نمایش کارهای انجام‌شده در ویجت",
                        subtitle = "اگر خاموش باشد فقط کارهای باقیمانده نمایش داده می‌شوند",
                        checked = prefs.widgetShowCompleted,
                        onCheckedChange = onSetWidgetShowCompleted
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SettingsSwitchRow(
                        title = "حالت فشرده ویجت",
                        subtitle = "نمایش عنوان کارها با جزئیات کمتر برای جا شدن کارهای بیشتر",
                        checked = prefs.widgetCompactMode,
                        onCheckedChange = onSetWidgetCompactMode
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                TaskWidgetUpdater.updateAll(context)
                                onShowMessage("ویجت به‌روزرسانی شد")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("به‌روزرسانی ویجت")
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            val awm = AppWidgetManager.getInstance(context)
                            if (awm.isRequestPinAppWidgetSupported) {
                                FilledTonalButton(
                                    onClick = {
                                        val provider = ComponentName(context, TaskWidgetProvider::class.java)
                                        awm.requestPinAppWidget(provider, null, null)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("افزودن به صفحه اصلی")
                                }
                            }
                        }
                    }
                }
            }

            // 5. Backup & Restore (SAF)
            item {
                SettingsGroupCard(
                    icon = Icons.Outlined.Backup,
                    title = "پشتیبان‌گیری و بازیابی آفلاین"
                ) {
                    Text(
                        text = "فایل پشتیبان نسخه‌بندی‌شده شامل تمام کارها، تاریخ‌های اولیه/انتقال/تکمیل، ترتیب، یادآوری‌ها، تکرارها و تنظیمات است.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val todayStr = JalaliCalendar.fromMillis(System.currentTimeMillis())
                                    .formatNumeric(persianDigits = false)
                                    .replace('/', '_')
                                exportLauncher.launch("rooznegar_backup_$todayStr.json")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("backup_export_btn")
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("خروجی بکاپ")
                        }

                        OutlinedButton(
                            onClick = {
                                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("backup_import_btn")
                        ) {
                            Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("بازیابی فایل")
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }

    if (showEodTimePicker) {
        JalaliTimePickerDialog(
            title = "ساعت پایان روز",
            initialMinutesOfDay = prefs.endOfDayMinutes,
            allowClear = false,
            onTimeSelected = { mins ->
                showEodTimePicker = false
                if (mins != null) onSetEndOfDayMinutes(mins)
            },
            onDismiss = { showEodTimePicker = false }
        )
    }

    if (showDefaultReminderTimePicker) {
        JalaliTimePickerDialog(
            title = "ساعت پیش‌فرض یادآوری",
            initialMinutesOfDay = prefs.defaultReminderMinutes,
            allowClear = false,
            onTimeSelected = { mins ->
                showDefaultReminderTimePicker = false
                if (mins != null) onSetDefaultReminderMinutes(mins)
            },
            onDismiss = { showDefaultReminderTimePicker = false }
        )
    }

    pendingBackupPreview?.let { preview ->
        val taskCountStr = JalaliCalendar.formatNumber(preview.tasks.size, prefs.persianDigits)
        val ruleCountStr = JalaliCalendar.formatNumber(preview.recurrenceRules.size, prefs.persianDigits)
        val dateStr = JalaliCalendar.fromMillis(preview.exportedAtMillis).formatFull(prefs.persianDigits)

        AlertDialog(
            onDismissRequest = onCancelRestorePreview,
            title = { Text("تأیید بازیابی پشتیبان") },
            text = {
                Text(
                    "فایل پشتیبان معتبر است.\n\n" +
                        "تاریخ تهیه: $dateStr\n" +
                        "تعداد کارها: $taskCountStr\n" +
                        "قوانین تکرار: $ruleCountStr\n\n" +
                        "با تأیید، داده‌های فعلی با این فایل جایگزین شده و اعلان‌ها و ویجت مجدداً همگام‌سازی می‌شوند."
                )
            },
            confirmButton = {
                Button(onClick = onConfirmRestoreBackup) {
                    Text("بازیابی اطلاعات")
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelRestorePreview) {
                    Text("انصراف")
                }
            }
        )
    }
}

@Composable
private fun SettingsGroupCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String?,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        trailing()
    }
}
