package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.TaskEntity
import com.example.util.JalaliCalendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EndOfDayReviewSheet(
    pendingTasks: List<TaskEntity>,
    activeDayEpochDay: Long,
    reviewCutoffEpochDay: Long,
    persianDigits: Boolean,
    onMoveToDate: (List<Long>, Long) -> Unit,
    onKeepTasks: (List<Long>) -> Unit,
    onDeleteTasks: (List<Long>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedIds by remember(pendingTasks) {
        mutableStateOf(pendingTasks.map { it.id }.toSet())
    }
    var showBulkDatePicker by remember { mutableStateOf(false) }

    val targetIds = selectedIds.toList()
    // "فردا" relative to review cutoff (or activeDay if activeDay > max task date, else activeDay + 1)
    val tomorrowOrNextActiveDay = remember(activeDayEpochDay, reviewCutoffEpochDay) {
        if (reviewCutoffEpochDay >= activeDayEpochDay) activeDayEpochDay + 1L else activeDayEpochDay
    }
    val tomorrowLabel = JalaliCalendar.formatRelativeDateLabel(
        tomorrowOrNextActiveDay,
        activeDayEpochDay,
        persianDigits
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.NightsStay,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "بررسی پایان روز",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "کارهای انجام‌نشده بدون تأیید شما جابجا نمی‌شوند. موارد دلخواه را انتخاب و مدیریت کنید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = {
                    selectedIds = if (selectedIds.size == pendingTasks.size) {
                        emptySet()
                    } else {
                        pendingTasks.map { it.id }.toSet()
                    }
                }) {
                    Text(
                        if (selectedIds.size == pendingTasks.size) "لغو انتخاب همه"
                        else "انتخاب همه (${JalaliCalendar.formatNumber(pendingTasks.size, persianDigits)})"
                    )
                }

                Text(
                    text = "${JalaliCalendar.formatNumber(selectedIds.size, persianDigits)} مورد انتخاب‌شده",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(pendingTasks, key = { it.id }) { task ->
                    val checked = task.id in selectedIds
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (checked) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedIds = if (checked) selectedIds - task.id else selectedIds + task.id
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedIds = if (isChecked) selectedIds + task.id else selectedIds - task.id
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                task.scheduledDateEpochDay?.let { d ->
                                    Text(
                                        text = JalaliCalendar.fromEpochDay(d).formatFull(persianDigits),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onMoveToDate(targetIds, tomorrowOrNextActiveDay)
                    },
                    enabled = targetIds.isNotEmpty(),
                    modifier = Modifier.testTag("eod_move_tomorrow")
                ) {
                    Icon(Icons.Outlined.EventRepeat, contentDescription = null)
                    Text(" انتقال به $tomorrowLabel")
                }

                FilledTonalButton(
                    onClick = { showBulkDatePicker = true },
                    enabled = targetIds.isNotEmpty(),
                    modifier = Modifier.testTag("eod_move_pick_date")
                ) {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = null)
                    Text(" تاریخ انتخابی")
                }

                OutlinedButton(
                    onClick = { onKeepTasks(targetIds) },
                    enabled = targetIds.isNotEmpty(),
                    modifier = Modifier.testTag("eod_keep_tasks")
                ) {
                    Text("باقیماندن")
                }

                OutlinedButton(
                    onClick = { onDeleteTasks(targetIds) },
                    enabled = targetIds.isNotEmpty(),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("eod_delete_tasks")
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                    Text(" حذف")
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }

    if (showBulkDatePicker) {
        JalaliDatePickerDialog(
            initialEpochDay = tomorrowOrNextActiveDay,
            todayEpochDay = activeDayEpochDay,
            persianDigits = persianDigits,
            allowClearToInbox = false,
            title = "انتقال گروهی به تاریخ",
            onDateSelected = { chosen ->
                showBulkDatePicker = false
                if (chosen != null) {
                    onMoveToDate(targetIds, chosen)
                }
            },
            onDismiss = { showBulkDatePicker = false }
        )
    }
}
