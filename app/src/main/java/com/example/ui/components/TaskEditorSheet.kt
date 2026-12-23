package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.RecurrenceRuleEntity
import com.example.data.local.RecurrenceType
import com.example.data.local.TaskEntity
import com.example.data.local.TaskPriority
import com.example.data.preferences.UserPreferences
import com.example.data.repository.TaskDraft
import com.example.util.JalaliCalendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorSheet(
    existingTask: TaskEntity?,
    existingRule: RecurrenceRuleEntity?,
    defaultDateEpochDay: Long?,
    todayEpochDay: Long,
    prefs: UserPreferences,
    onDismiss: () -> Unit,
    onSaveSingle: (TaskDraft) -> Unit,
    onSaveSeries: (Long, TaskDraft) -> Unit,
    onDeleteSingle: (Long) -> Unit,
    onDeleteSeries: (Long) -> Unit,
    onSnooze: (Long, Int) -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember { mutableStateOf(existingTask?.title ?: "") }
    var description by remember { mutableStateOf(existingTask?.description ?: "") }
    var scheduledDateEpochDay by remember {
        mutableStateOf(
            if (existingTask != null) existingTask.scheduledDateEpochDay else defaultDateEpochDay
        )
    }
    var scheduledMinutesOfDay by remember { mutableStateOf(existingTask?.scheduledMinutesOfDay) }
    var priority by remember { mutableStateOf(existingTask?.priority ?: TaskPriority.MEDIUM) }

    var reminderEnabled by remember {
        mutableStateOf(
            existingTask?.reminderEnabled
                ?: (prefs.defaultReminderEnabled && defaultDateEpochDay != null)
        )
    }
    var reminderMinutesOfDay by remember {
        mutableStateOf(
            existingTask?.reminderMinutesOfDay
                ?: existingTask?.scheduledMinutesOfDay
                ?: prefs.defaultReminderMinutes
        )
    }
    var reminderRepeatInterval by remember {
        mutableIntStateOf(
            existingTask?.reminderRepeatIntervalMinutes ?: prefs.defaultRepeatIntervalMinutes
        )
    }
    var reminderMaxRepeats by remember {
        mutableIntStateOf(
            existingTask?.reminderMaxRepeats ?: prefs.defaultMaxRepeats
        )
    }

    var recurrenceType by remember {
        mutableStateOf(existingRule?.recurrenceType ?: RecurrenceType.NONE)
    }
    var intervalDays by remember {
        mutableIntStateOf(existingRule?.intervalDays ?: 2)
    }
    var weekdaysMask by remember {
        mutableIntStateOf(existingRule?.weekdaysMask ?: (1 shl JalaliCalendar.dayOfWeekPersian(todayEpochDay)))
    }
    var jalaliDayOfMonth by remember {
        mutableIntStateOf(
            existingRule?.jalaliDayOfMonth
                ?: JalaliCalendar.fromEpochDay(scheduledDateEpochDay ?: todayEpochDay).day
        )
    }
    var recurrenceEndDateEpochDay by remember {
        mutableStateOf(existingRule?.endDateEpochDay)
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTaskTimePicker by remember { mutableStateOf(false) }
    var showReminderTimePicker by remember { mutableStateOf(false) }
    var showRecurrenceEndPicker by remember { mutableStateOf(false) }
    var showSeriesSaveDialog by remember { mutableStateOf(false) }
    var showSeriesDeleteDialog by remember { mutableStateOf(false) }
    var showTitleError by remember { mutableStateOf(false) }

    val buildDraft: () -> TaskDraft = {
        val effectiveDate = if (recurrenceType != RecurrenceType.NONE && scheduledDateEpochDay == null) {
            todayEpochDay
        } else {
            scheduledDateEpochDay
        }
        TaskDraft(
            title = title.trim(),
            description = description.trim(),
            scheduledDateEpochDay = effectiveDate,
            scheduledMinutesOfDay = scheduledMinutesOfDay,
            priority = priority,
            reminderEnabled = reminderEnabled && effectiveDate != null,
            reminderMinutesOfDay = if (reminderEnabled) reminderMinutesOfDay else null,
            reminderRepeatIntervalMinutes = reminderRepeatInterval,
            reminderMaxRepeats = reminderMaxRepeats,
            recurrenceType = recurrenceType,
            intervalDays = intervalDays,
            weekdaysMask = weekdaysMask,
            jalaliDayOfMonth = jalaliDayOfMonth,
            recurrenceEndDateEpochDay = recurrenceEndDateEpochDay
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (existingTask == null) "افزودن کار جدید" else "ویرایش و جزئیات کار",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (showTitleError && it.isNotBlank()) showTitleError = false
                },
                label = { Text("عنوان کار *") },
                placeholder = { Text("مثلاً ارسال گزارش، مطالعه کتاب...") },
                isError = showTitleError,
                supportingText = if (showTitleError) {
                    { Text("وارد کردن عنوان کار الزامی است.") }
                } else null,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_title_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("توضیحات (اختیاری)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_description_input")
            )

            // Date selection
            SectionLabel(icon = Icons.Outlined.CalendarMonth, text = "تاریخ اجرا (تقویم شمسی)")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = scheduledDateEpochDay == todayEpochDay,
                    onClick = { scheduledDateEpochDay = todayEpochDay },
                    label = { Text("امروز") }
                )
                FilterChip(
                    selected = scheduledDateEpochDay == todayEpochDay + 1,
                    onClick = { scheduledDateEpochDay = todayEpochDay + 1 },
                    label = { Text("فردا") }
                )
                FilterChip(
                    selected = scheduledDateEpochDay == null && recurrenceType == RecurrenceType.NONE,
                    onClick = {
                        scheduledDateEpochDay = null
                        recurrenceType = RecurrenceType.NONE
                        reminderEnabled = false
                    },
                    label = { Text("صندوق ورودی") }
                )
                AssistChip(
                    onClick = { showDatePicker = true },
                    label = {
                        val text = scheduledDateEpochDay?.let {
                            JalaliCalendar.fromEpochDay(it).formatMedium(prefs.persianDigits)
                        } ?: "انتخاب از تقویم..."
                        Text(text)
                    }
                )
            }

            // Time & Priority
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { showTaskTimePicker = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Outlined.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        scheduledMinutesOfDay?.let {
                            "ساعت ${JalaliCalendar.formatTime(it, prefs.persianDigits)}"
                        } ?: "ساعت (اختیاری)"
                    )
                }
            }

            // Priority Chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "اولویت",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriority.entries.forEach { item ->
                        FilterChip(
                            selected = priority == item,
                            onClick = { priority = item },
                            label = { Text(item.labelFa) }
                        )
                    }
                }
            }

            HorizontalDivider()

            // Reminder section
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectionLabel(icon = Icons.Outlined.NotificationsActive, text = "یادآوری و اعلان")
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            onRequestNotificationPermission()
                            if (scheduledDateEpochDay == null) {
                                scheduledDateEpochDay = todayEpochDay
                            }
                            if (reminderMinutesOfDay == null) {
                                reminderMinutesOfDay = scheduledMinutesOfDay ?: prefs.defaultReminderMinutes
                            }
                        }
                        reminderEnabled = enabled
                    },
                    modifier = Modifier.testTag("editor_reminder_switch")
                )
            }

            AnimatedVisibility(visible = reminderEnabled) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ساعت یادآوری", style = MaterialTheme.typography.bodyMedium)
                            AssistChip(
                                onClick = { showReminderTimePicker = true },
                                label = {
                                    Text(
                                        JalaliCalendar.formatTime(
                                            reminderMinutesOfDay ?: prefs.defaultReminderMinutes,
                                            prefs.persianDigits
                                        )
                                    )
                                }
                            )
                        }

                        Text("فاصله یادآوری مجدد", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0 to "بدون تکرار", 5 to "۵ دقیقه", 10 to "۱۰ دقیقه", 15 to "۱۵ دقیقه", 30 to "۳۰ دقیقه", 60 to "۱ ساعت")
                                .forEach { (mins, label) ->
                                    FilterChip(
                                        selected = reminderRepeatInterval == mins,
                                        onClick = {
                                            reminderRepeatInterval = mins
                                            if (mins == 0) reminderMaxRepeats = 1
                                            else if (reminderMaxRepeats < 2) reminderMaxRepeats = 2
                                        },
                                        label = { Text(label) }
                                    )
                                }
                        }

                        if (reminderRepeatInterval > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("تعداد تکرار اعلان", style = MaterialTheme.typography.bodyMedium)
                                StepperControl(
                                    value = reminderMaxRepeats,
                                    range = 1..10,
                                    persianDigits = prefs.persianDigits,
                                    suffix = "بار",
                                    onValueChange = { reminderMaxRepeats = it }
                                )
                            }
                        }
                    }
                }
            }

            // Quick Snooze when editing an existing unfinished task
            if (existingTask != null && !existingTask.isCompleted) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.Snooze,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text("تعویق اعلان:", style = MaterialTheme.typography.labelMedium)
                    listOf(15 to "۱۵د", 30 to "۳۰د", 60 to "۱س").forEach { (mins, label) ->
                        AssistChip(
                            onClick = {
                                onSnooze(existingTask.id, mins)
                                onDismiss()
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }

            HorizontalDivider()

            // Recurrence section
            SectionLabel(icon = Icons.Outlined.Repeat, text = "تکرار خودکار")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RecurrenceType.entries.forEach { type ->
                    FilterChip(
                        selected = recurrenceType == type,
                        onClick = {
                            recurrenceType = type
                            if (type != RecurrenceType.NONE && scheduledDateEpochDay == null) {
                                scheduledDateEpochDay = todayEpochDay
                            }
                            if (type == RecurrenceType.MONTHLY) {
                                jalaliDayOfMonth = JalaliCalendar.fromEpochDay(
                                    scheduledDateEpochDay ?: todayEpochDay
                                ).day
                            }
                        },
                        label = { Text(type.labelFa) }
                    )
                }
            }

            AnimatedVisibility(visible = recurrenceType != RecurrenceType.NONE) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when (recurrenceType) {
                            RecurrenceType.SPECIFIC_WEEKDAYS -> {
                                Text("روزهای هفته", style = MaterialTheme.typography.labelMedium)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    JalaliCalendar.WEEKDAY_SHORT_NAMES.forEachIndexed { dow, label ->
                                        val selected = (weekdaysMask and (1 shl dow)) != 0
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                weekdaysMask = weekdaysMask xor (1 shl dow)
                                            },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                            }
                            RecurrenceType.CUSTOM_INTERVAL -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("فاصله تکرار", style = MaterialTheme.typography.bodyMedium)
                                    StepperControl(
                                        value = intervalDays,
                                        range = 2..180,
                                        persianDigits = prefs.persianDigits,
                                        suffix = "روز",
                                        onValueChange = { intervalDays = it }
                                    )
                                }
                            }
                            RecurrenceType.MONTHLY -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("روز ماه شمسی", style = MaterialTheme.typography.bodyMedium)
                                    StepperControl(
                                        value = jalaliDayOfMonth,
                                        range = 1..31,
                                        persianDigits = prefs.persianDigits,
                                        suffix = "ام",
                                        onValueChange = { jalaliDayOfMonth = it }
                                    )
                                }
                            }
                            else -> Unit
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("تاریخ پایان تکرار", style = MaterialTheme.typography.bodyMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AssistChip(
                                    onClick = { showRecurrenceEndPicker = true },
                                    label = {
                                        Text(
                                            recurrenceEndDateEpochDay?.let {
                                                JalaliCalendar.fromEpochDay(it).formatNumeric(prefs.persianDigits)
                                            } ?: "نامحدود"
                                        )
                                    }
                                )
                                if (recurrenceEndDateEpochDay != null) {
                                    TextButton(onClick = { recurrenceEndDateEpochDay = null }) {
                                        Text("حذف")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Preserved lifecycle dates for existing tasks
            if (existingTask != null) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SectionLabel(icon = Icons.Outlined.History, text = "سوابق و تاریخ‌های ثبت‌شده")
                        val createdStr = JalaliCalendar.fromMillis(existingTask.createdAtMillis).formatFull(prefs.persianDigits)
                        val initialDateStr = existingTask.initialDateEpochDay?.let {
                            JalaliCalendar.fromEpochDay(it).formatNumeric(prefs.persianDigits)
                        } ?: "صندوق ورودی"
                        Text(
                            text = "تاریخ ثبت اولیه: $createdStr (برنامه اولیه: $initialDateStr)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        existingTask.lastMovedAtMillis?.let { movedAt ->
                            val movedStr = JalaliCalendar.fromMillis(movedAt).formatFull(prefs.persianDigits)
                            val fromStr = existingTask.movedFromDateEpochDay?.let {
                                JalaliCalendar.fromEpochDay(it).formatNumeric(prefs.persianDigits)
                            } ?: "صندوق ورودی"
                            val countStr = JalaliCalendar.formatNumber(existingTask.moveCount, prefs.persianDigits)
                            Text(
                                text = "آخرین انتقال ($countStr بار): $movedStr (از $fromStr)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        existingTask.completedAtMillis?.let { compAt ->
                            val compStr = JalaliCalendar.fromMillis(compAt).formatFull(prefs.persianDigits)
                            val compMin = JalaliCalendar.currentMinutesOfDay(compAt)
                            Text(
                                text = "تاریخ تکمیل: $compStr ساعت ${JalaliCalendar.formatTime(compMin, prefs.persianDigits)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (existingTask != null) {
                    OutlinedButton(
                        onClick = {
                            if (existingTask.seriesId != null) {
                                showSeriesDeleteDialog = true
                            } else {
                                onDeleteSingle(existingTask.id)
                            }
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("حذف")
                    }
                }

                Button(
                    onClick = {
                        if (title.isBlank()) {
                            showTitleError = true
                            return@Button
                        }
                        if (existingTask?.seriesId != null) {
                            showSeriesSaveDialog = true
                        } else {
                            onSaveSingle(buildDraft())
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("editor_save_button")
                ) {
                    Text(if (existingTask == null) "ثبت کار" else "ذخیره تغییرات")
                }
            }
        }
    }

    if (showDatePicker) {
        JalaliDatePickerDialog(
            initialEpochDay = scheduledDateEpochDay,
            todayEpochDay = todayEpochDay,
            persianDigits = prefs.persianDigits,
            allowClearToInbox = recurrenceType == RecurrenceType.NONE,
            onDateSelected = { chosen ->
                scheduledDateEpochDay = chosen
                if (chosen == null) reminderEnabled = false
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    if (showTaskTimePicker) {
        JalaliTimePickerDialog(
            title = "ساعت انجام کار",
            initialMinutesOfDay = scheduledMinutesOfDay ?: prefs.defaultReminderMinutes,
            allowClear = true,
            onTimeSelected = { mins ->
                scheduledMinutesOfDay = mins
                if (mins != null && !reminderEnabled) {
                    reminderMinutesOfDay = mins
                }
                showTaskTimePicker = false
            },
            onDismiss = { showTaskTimePicker = false }
        )
    }

    if (showReminderTimePicker) {
        JalaliTimePickerDialog(
            title = "ساعت یادآوری",
            initialMinutesOfDay = reminderMinutesOfDay ?: scheduledMinutesOfDay ?: prefs.defaultReminderMinutes,
            allowClear = false,
            onTimeSelected = { mins ->
                if (mins != null) reminderMinutesOfDay = mins
                showReminderTimePicker = false
            },
            onDismiss = { showReminderTimePicker = false }
        )
    }

    if (showRecurrenceEndPicker) {
        JalaliDatePickerDialog(
            initialEpochDay = recurrenceEndDateEpochDay ?: (scheduledDateEpochDay ?: todayEpochDay) + 30,
            todayEpochDay = todayEpochDay,
            persianDigits = prefs.persianDigits,
            allowClearToInbox = false,
            title = "تاریخ پایان تکرار",
            onDateSelected = { chosen ->
                recurrenceEndDateEpochDay = chosen
                showRecurrenceEndPicker = false
            },
            onDismiss = { showRecurrenceEndPicker = false }
        )
    }

    if (showSeriesSaveDialog && existingTask?.seriesId != null) {
        AlertDialog(
            onDismissRequest = { showSeriesSaveDialog = false },
            title = { Text("ذخیره کار تکرارشونده") },
            text = { Text("تغییرات فقط روی همین نوبت اعمال شود یا کل برنامه تکرار به‌روزرسانی گردد؟") },
            confirmButton = {
                Button(onClick = {
                    showSeriesSaveDialog = false
                    onSaveSeries(existingTask.seriesId, buildDraft())
                }) {
                    Text("کل برنامه تکرار")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSeriesSaveDialog = false
                    onSaveSingle(buildDraft())
                }) {
                    Text("فقط این نوبت")
                }
            }
        )
    }

    if (showSeriesDeleteDialog && existingTask != null) {
        AlertDialog(
            onDismissRequest = { showSeriesDeleteDialog = false },
            title = { Text("حذف کار تکرارشونده") },
            text = { Text("فقط این نوبت حذف شود یا کل برنامه تکرار متوقف گردد؟ (سوابق انجام‌شده حفظ می‌شوند)") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showSeriesDeleteDialog = false
                        existingTask.seriesId?.let(onDeleteSeries)
                    }
                ) {
                    Text("حذف کل تکرار")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSeriesDeleteDialog = false
                    onDeleteSingle(existingTask.id)
                }) {
                    Text("فقط این نوبت")
                }
            }
        )
    }
}

@Composable
private fun SectionLabel(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun StepperControl(
    value: Int,
    range: IntRange,
    persianDigits: Boolean,
    suffix: String,
    onValueChange: (Int) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = { if (value > range.first) onValueChange(value - 1) },
            enabled = value > range.first
        ) {
            Icon(Icons.Rounded.Remove, contentDescription = "کاهش")
        }
        Text(
            text = "${JalaliCalendar.formatNumber(value, persianDigits)} $suffix",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        IconButton(
            onClick = { if (value < range.last) onValueChange(value + 1) },
            enabled = value < range.last
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "افزایش")
        }
    }
}
