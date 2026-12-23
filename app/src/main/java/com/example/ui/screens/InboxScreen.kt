package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
fun InboxScreen(
    tasks: List<TaskEntity>,
    activeDayEpochDay: Long,
    prefs: UserPreferences,
    onQuickCreateInboxTask: (TaskDraft) -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onOpenTask: (TaskEntity) -> Unit,
    onMoveTaskToDate: (Long, Long?) -> Unit,
    onReorderInboxTasks: (List<Long>) -> Unit,
    modifier: Modifier = Modifier
) {
    var quickTitle by remember { mutableStateOf("") }
    var showCompleted by remember { mutableStateOf(false) }
    var movingTaskId by remember { mutableStateOf<Long?>(null) }

    val pendingFromDb = remember(tasks) { tasks.filter { !it.isCompleted } }
    val completedTasks = remember(tasks) { tasks.filter { it.isCompleted } }

    val pendingList = remember { mutableStateListOf<TaskEntity>() }
    var draggingTaskId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(pendingFromDb) {
        if (draggingTaskId == null) {
            pendingList.clear()
            pendingList.addAll(pendingFromDb)
        }
    }

    val submitQuickInbox = {
        val clean = quickTitle.trim()
        if (clean.isNotEmpty()) {
            onQuickCreateInboxTask(
                TaskDraft(
                    title = clean,
                    scheduledDateEpochDay = null,
                    priority = TaskPriority.MEDIUM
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
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "inbox_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "صندوق ورودی",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "کارهای بدون تاریخ برای زمان‌بندی در روز دلخواه",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item(key = "inbox_quick_add") {
                OutlinedTextField(
                    value = quickTitle,
                    onValueChange = { quickTitle = it },
                    placeholder = { Text("ثبت ایده یا کار بدون تاریخ...") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submitQuickInbox() }),
                    trailingIcon = {
                        IconButton(
                            onClick = submitQuickInbox,
                            enabled = quickTitle.isNotBlank(),
                            modifier = Modifier.testTag("inbox_quick_add_submit")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "افزودن به صندوق ورودی")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inbox_quick_add_input")
                )
            }

            if (tasks.isEmpty()) {
                item(key = "inbox_empty") {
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
                                imageVector = Icons.Outlined.Inbox,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "صندوق ورودی خالی است",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "کارهایی که هنوز تاریخ دقیقی ندارند را اینجا نگه دارید و هر زمان خواستید به تقویم منتقل کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            itemsIndexed(
                items = pendingList,
                key = { _, item -> "inbox_pending_${item.id}" }
            ) { _, task ->
                val isDragging = draggingTaskId == task.id
                Column(
                    modifier = Modifier
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffsetY else 0f
                        },
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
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
                                val threshold = 110f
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
                                onReorderInboxTasks(pendingList.map { it.id })
                            }
                        }
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(
                            onClick = { onMoveTaskToDate(task.id, activeDayEpochDay) },
                            label = { Text("انتقال به امروز") }
                        )
                        AssistChip(
                            onClick = { onMoveTaskToDate(task.id, activeDayEpochDay + 1) },
                            label = { Text("فردا") }
                        )
                        AssistChip(
                            onClick = { movingTaskId = task.id },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("تاریخ دلخواه") }
                        )
                    }
                }
            }

            if (completedTasks.isNotEmpty()) {
                item(key = "inbox_completed_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { showCompleted = !showCompleted }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val compStr = JalaliCalendar.formatNumber(completedTasks.size, prefs.persianDigits)
                        Text(
                            text = "انجام‌شده‌های صندوق ورودی ($compStr)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = if (showCompleted) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "نمایش یا پنهان‌کردن"
                        )
                    }
                }

                if (showCompleted) {
                    itemsIndexed(
                        items = completedTasks,
                        key = { _, item -> "inbox_done_${item.id}" }
                    ) { _, task ->
                        TaskCard(
                            task = task,
                            persianDigits = prefs.persianDigits,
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

    movingTaskId?.let { targetId ->
        JalaliDatePickerDialog(
            initialEpochDay = activeDayEpochDay,
            todayEpochDay = activeDayEpochDay,
            persianDigits = prefs.persianDigits,
            allowClearToInbox = false,
            title = "انتقال کار به تاریخ شمسی",
            onDateSelected = { chosen ->
                movingTaskId = null
                if (chosen != null) {
                    onMoveTaskToDate(targetId, chosen)
                }
            },
            onDismiss = { movingTaskId = null }
        )
    }
}
