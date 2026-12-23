package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.local.TaskEntity
import com.example.data.local.TaskPriority
import com.example.data.preferences.UserPreferences
import com.example.data.repository.TaskDraft
import com.example.ui.components.JalaliDatePickerDialog
import com.example.ui.components.TaskCard
import com.example.util.JalaliCalendar

@Composable
fun TodayScreen(
    selectedDateEpochDay: Long,
    activeDayEpochDay: Long,
    tasks: List<TaskEntity>,
    eodPendingCount: Int,
    prefs: UserPreferences,
    onSelectDate: (Long) -> Unit,
    onJumpToToday: () -> Unit,
    onQuickCreateTask: (TaskDraft) -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onOpenTask: (TaskEntity) -> Unit,
    onReorderPendingTasks: (List<Long>) -> Unit,
    onOpenEodReview: () -> Unit,
    modifier: Modifier = Modifier
) {
    var quickTitle by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var showCompletedSection by remember { mutableStateOf(true) }

    val pendingFromDb = remember(tasks) { tasks.filter { !it.isCompleted } }
    val completedTasks = remember(tasks) { tasks.filter { it.isCompleted } }

    // Local list for responsive drag & drop reordering
    val pendingList = remember { mutableStateListOf<TaskEntity>() }
    var draggingTaskId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(pendingFromDb) {
        if (draggingTaskId == null) {
            pendingList.clear()
            pendingList.addAll(pendingFromDb)
        }
    }

    val listState = rememberLazyListState()
    val selectedJalali = remember(selectedDateEpochDay) {
        JalaliCalendar.fromEpochDay(selectedDateEpochDay)
    }

    val submitQuickAdd = {
        val clean = quickTitle.trim()
        if (clean.isNotEmpty()) {
            onQuickCreateTask(
                TaskDraft(
                    title = clean,
                    scheduledDateEpochDay = selectedDateEpochDay,
                    priority = TaskPriority.MEDIUM,
                    reminderEnabled = prefs.defaultReminderEnabled,
                    reminderMinutesOfDay = if (prefs.defaultReminderEnabled) prefs.defaultReminderMinutes else null,
                    reminderRepeatIntervalMinutes = prefs.defaultRepeatIntervalMinutes,
                    reminderMaxRepeats = prefs.defaultMaxRepeats
                )
            )
            quickTitle = ""
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Jalali Header & Date Switcher
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (selectedDateEpochDay - activeDayEpochDay) {
                                    0L -> "امروز"
                                    1L -> "فردا"
                                    -1L -> "دیروز"
                                    else -> JalaliCalendar.WEEKDAY_NAMES[
                                        JalaliCalendar.dayOfWeekPersian(selectedDateEpochDay)
                                    ]
                                },
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = selectedJalali.formatFull(prefs.persianDigits),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (selectedDateEpochDay != activeDayEpochDay) {
                                TextButton(onClick = onJumpToToday) {
                                    Text("برو به امروز")
                                }
                            }
                            IconButton(onClick = { onSelectDate(selectedDateEpochDay - 1) }) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "روز قبل"
                                )
                            }
                            IconButton(onClick = { showDatePicker = true }) {
                                Icon(
                                    Icons.Outlined.CalendarMonth,
                                    contentDescription = "تقویم شمسی",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { onSelectDate(selectedDateEpochDay + 1) }) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "روز بعد"
                                )
                            }
                        }
                    }

                    // 7-day Jalali strip centered around selectedDateEpochDay
                    JalaliWeekStrip(
                        selectedEpochDay = selectedDateEpochDay,
                        todayEpochDay = activeDayEpochDay,
                        persianDigits = prefs.persianDigits,
                        onSelectDate = onSelectDate
                    )
                }
            }

            // End-of-Day Review Alert Banner
            if (eodPendingCount > 0) {
                item(key = "eod_banner") {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenEodReview)
                            .testTag("eod_review_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NightsStay,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "بررسی پایان روز",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                val countStr = JalaliCalendar.formatNumber(eodPendingCount, prefs.persianDigits)
                                Text(
                                    text = "$countStr کار انجام‌نشده منتظر تصمیم شماست",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            FilledTonalButton(
                                onClick = onOpenEodReview,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                )
                            ) {
                                Text("بررسی")
                            }
                        }
                    }
                }
            }

            // Quick Add Bar (Title only required)
            item(key = "quick_add") {
                OutlinedTextField(
                    value = quickTitle,
                    onValueChange = { quickTitle = it },
                    placeholder = { Text("ثبت سریع کار برای این روز...") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submitQuickAdd() }),
                    trailingIcon = {
                        IconButton(
                            onClick = submitQuickAdd,
                            enabled = quickTitle.isNotBlank(),
                            modifier = Modifier.testTag("quick_add_submit")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "افزودن سریع کار",
                                tint = if (quickTitle.isNotBlank()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_add_input")
                )
            }

            // Progress summary if tasks exist
            if (tasks.isNotEmpty()) {
                item(key = "progress") {
                    val total = tasks.size
                    val done = completedTasks.size
                    val progress = if (total > 0) done.toFloat() / total.toFloat() else 0f
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                        val doneStr = JalaliCalendar.formatNumber(done, prefs.persianDigits)
                        val totalStr = JalaliCalendar.formatNumber(total, prefs.persianDigits)
                        Text(
                            text = "$doneStr از $totalStr انجام‌شده",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Empty State
            if (tasks.isEmpty()) {
                item(key = "empty_state") {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.TaskAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "برنامه این روز خالی است",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "از کادر بالا سریع کار اضافه کنید یا دکمه + پایین را بزنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Pending Tasks with Drag & Drop Reorder
            if (pendingList.isNotEmpty()) {
                itemsIndexed(
                    items = pendingList,
                    key = { _, item -> "pending_${item.id}" }
                ) { index, task ->
                    val isDragging = draggingTaskId == task.id
                    TaskCard(
                        task = task,
                        persianDigits = prefs.persianDigits,
                        isDragging = isDragging,
                        showDragHandle = pendingList.size > 1,
                        onToggleComplete = { onToggleTask(task) },
                        onClick = { onOpenTask(task) },
                        onDragStart = {
                            draggingTaskId = task.id
                            dragOffsetY = 0f
                        },
                        onDragDelta = { deltaY ->
                            dragOffsetY += deltaY
                            val currentIdx = pendingList.indexOfFirst { it.id == task.id }
                            if (currentIdx >= 0) {
                                val threshold = 92f
                                if (dragOffsetY > threshold && currentIdx < pendingList.lastIndex) {
                                    val moved = pendingList.removeAt(currentIdx)
                                    pendingList.add(currentIdx + 1, moved)
                                    dragOffsetY -= threshold
                                } else if (dragOffsetY < -threshold && currentIdx > 0) {
                                    val moved = pendingList.removeAt(currentIdx)
                                    pendingList.add(currentIdx - 1, moved)
                                    dragOffsetY += threshold
                                }
                            }
                        },
                        onDragEnd = {
                            if (draggingTaskId != null) {
                                draggingTaskId = null
                                dragOffsetY = 0f
                                onReorderPendingTasks(pendingList.map { it.id })
                            }
                        },
                        modifier = Modifier
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffsetY else 0f
                            }
                    )
                }
            }

            // Completed Tasks Separate Collapsible Section
            if (completedTasks.isNotEmpty()) {
                item(key = "completed_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { showCompletedSection = !showCompletedSection }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val compCountStr = JalaliCalendar.formatNumber(completedTasks.size, prefs.persianDigits)
                        Text(
                            text = "کارهای انجام‌شده ($compCountStr)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = if (showCompletedSection) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "باز یا بسته کردن بخش انجام‌شده‌ها",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (showCompletedSection) {
                    itemsIndexed(
                        items = completedTasks,
                        key = { _, item -> "done_${item.id}" }
                    ) { _, task ->
                        TaskCard(
                            task = task,
                            persianDigits = prefs.persianDigits,
                            showDragHandle = false,
                            onToggleComplete = { onToggleTask(task) },
                            onClick = { onOpenTask(task) }
                        )
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(76.dp))
            }
        }
    }

    if (showDatePicker) {
        JalaliDatePickerDialog(
            initialEpochDay = selectedDateEpochDay,
            todayEpochDay = activeDayEpochDay,
            persianDigits = prefs.persianDigits,
            allowClearToInbox = false,
            onDateSelected = { chosen ->
                showDatePicker = false
                if (chosen != null) onSelectDate(chosen)
            },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
private fun JalaliWeekStrip(
    selectedEpochDay: Long,
    todayEpochDay: Long,
    persianDigits: Boolean,
    onSelectDate: (Long) -> Unit
) {
    // Show 7 days centered with selected date or current week Sat..Fri
    val dow = JalaliCalendar.dayOfWeekPersian(selectedEpochDay)
    val weekStart = selectedEpochDay - dow
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        for (i in 0..6) {
            val day = weekStart + i
            val j = JalaliCalendar.fromEpochDay(day)
            val isSelected = day == selectedEpochDay
            val isToday = day == todayEpochDay

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.small)
                    .clickable { onSelectDate(day) },
                shape = MaterialTheme.shapes.small,
                color = when {
                    isSelected -> MaterialTheme.colorScheme.primary
                    isToday -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = if (isToday && !isSelected) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                } else null
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = JalaliCalendar.WEEKDAY_SHORT_NAMES[i],
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            i == 6 -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Text(
                        text = JalaliCalendar.formatNumber(j.day, persianDigits),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }
    }
}
