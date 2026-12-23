package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.local.TaskEntity
import com.example.data.preferences.UserPreferences
import com.example.ui.components.JalaliDatePickerDialog
import com.example.ui.components.TaskCard
import com.example.util.JalaliCalendar

@Composable
fun SearchHistoryScreen(
    searchQuery: String,
    searchResults: List<TaskEntity>,
    completedHistory: List<TaskEntity>,
    historyDateFilterEpochDay: Long?,
    activeDayEpochDay: Long,
    prefs: UserPreferences,
    onSearchQueryChange: (String) -> Unit,
    onHistoryDateFilterChange: (Long?) -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onOpenTask: (TaskEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Search, 1 = History
    var showHistoryDatePicker by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("tab_search")
                ) {
                    Text("جستجوی آفلاین")
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("tab_history")
                ) {
                    Text("تاریخچه کارها")
                }
            }

            if (selectedTab == 0) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("جستجو در عنوان و توضیحات تمام کارها...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "پاک کردن")
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_input")
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (searchQuery.isBlank()) {
                        item {
                            EmptySectionCard(
                                icon = Icons.Outlined.Search,
                                title = "جستجوی سریع آفلاین",
                                subtitle = "عبارتی وارد کنید تا در تمام کارهای امروز، آینده، صندوق ورودی و تاریخچه جستجو شود."
                            )
                        }
                    } else if (searchResults.isEmpty()) {
                        item {
                            EmptySectionCard(
                                icon = Icons.Outlined.Search,
                                title = "نتیجه‌ای یافت نشد",
                                subtitle = "کاری با عبارت «$searchQuery» پیدا نشد."
                            )
                        }
                    } else {
                        item {
                            val countStr = JalaliCalendar.formatNumber(searchResults.size, prefs.persianDigits)
                            Text(
                                text = "$countStr نتیجه یافت شد",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(searchResults, key = { "search_${it.id}" }) { task ->
                            TaskCard(
                                task = task,
                                persianDigits = prefs.persianDigits,
                                showDateBadge = true,
                                todayEpochDay = activeDayEpochDay,
                                onToggleComplete = { onToggleTask(task) },
                                onClick = { onOpenTask(task) }
                            )
                        }
                    }
                }
            } else {
                // History Tab
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = historyDateFilterEpochDay == null,
                        onClick = { onHistoryDateFilterChange(null) },
                        label = { Text("همه روزها") }
                    )
                    AssistChip(
                        onClick = { showHistoryDatePicker = true },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                historyDateFilterEpochDay?.let {
                                    JalaliCalendar.fromEpochDay(it).formatMedium(prefs.persianDigits)
                                } ?: "فیلتر تاریخ شمسی..."
                            )
                        }
                    )
                }

                val filteredHistory = remember(completedHistory, historyDateFilterEpochDay) {
                    if (historyDateFilterEpochDay == null) {
                        completedHistory
                    } else {
                        completedHistory.filter { task ->
                            val compDay = task.completedDateEpochDay
                                ?: task.completedAtMillis?.let { JalaliCalendar.todayEpochDay(it) }
                            compDay == historyDateFilterEpochDay
                        }
                    }
                }

                val groupedByDate = remember(filteredHistory) {
                    filteredHistory.groupBy { task ->
                        task.completedDateEpochDay
                            ?: task.completedAtMillis?.let { JalaliCalendar.todayEpochDay(it) }
                            ?: activeDayEpochDay
                    }.toList().sortedByDescending { it.first }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (groupedByDate.isEmpty()) {
                        item {
                            EmptySectionCard(
                                icon = Icons.Outlined.History,
                                title = "تاریخچه خالی است",
                                subtitle = if (historyDateFilterEpochDay != null) {
                                    "در این تاریخ شمسی کار تکمیل‌شده‌ای ثبت نشده است."
                                } else {
                                    "کارهایی که تیک بزنید همراه با تاریخ تکمیل و انتقال در اینجا ثبت می‌شوند."
                                }
                            )
                        }
                    } else {
                        groupedByDate.forEach { (dateEpochDay, tasksOnDay) ->
                            item(key = "hist_header_$dateEpochDay") {
                                val headerLabel = JalaliCalendar.formatRelativeDateLabel(
                                    dateEpochDay,
                                    activeDayEpochDay,
                                    prefs.persianDigits
                                )
                                val countStr = JalaliCalendar.formatNumber(tasksOnDay.size, prefs.persianDigits)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp, bottom = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = headerLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "$countStr کار",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            items(tasksOnDay, key = { "hist_task_${it.id}" }) { task ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TaskCard(
                                        task = task,
                                        persianDigits = prefs.persianDigits,
                                        onToggleComplete = { onToggleTask(task) },
                                        onClick = { onOpenTask(task) }
                                    )
                                    HistoryLifecycleLine(task = task, persianDigits = prefs.persianDigits)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHistoryDatePicker) {
        JalaliDatePickerDialog(
            initialEpochDay = historyDateFilterEpochDay ?: activeDayEpochDay,
            todayEpochDay = activeDayEpochDay,
            persianDigits = prefs.persianDigits,
            allowClearToInbox = false,
            title = "مشاهده تاریخچه بر اساس تاریخ",
            onDateSelected = { chosen ->
                showHistoryDatePicker = false
                onHistoryDateFilterChange(chosen)
            },
            onDismiss = { showHistoryDatePicker = false }
        )
    }
}

@Composable
private fun HistoryLifecycleLine(
    task: TaskEntity,
    persianDigits: Boolean
) {
    val parts = buildList {
        val initStr = task.initialDateEpochDay?.let {
            JalaliCalendar.fromEpochDay(it).formatNumeric(persianDigits)
        } ?: "صندوق ورودی"
        add("اولیه: $initStr")

        if (task.moveCount > 0 && task.lastMovedAtMillis != null) {
            val movedStr = JalaliCalendar.fromMillis(task.lastMovedAtMillis).formatNumeric(persianDigits)
            add("انتقال: $movedStr")
        }

        task.completedAtMillis?.let { compMs ->
            val compMin = JalaliCalendar.currentMinutesOfDay(compMs)
            add("تکمیل: ${JalaliCalendar.formatTime(compMin, persianDigits)}")
        }
    }
    Text(
        text = parts.joinToString("  •  "),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 8.dp)
    )
}

@Composable
private fun EmptySectionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                modifier = Modifier.size(40.dp)
            )
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}
