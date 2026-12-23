package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TaskEntity
import com.example.data.local.TaskPriority
import com.example.ui.theme.PriorityHighColor
import com.example.ui.theme.PriorityLowColor
import com.example.ui.theme.PriorityMediumColor
import com.example.ui.theme.PriorityUrgentColor
import com.example.util.JalaliCalendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskCard(
    task: TaskEntity,
    persianDigits: Boolean,
    isDragging: Boolean = false,
    showDragHandle: Boolean = false,
    showDateBadge: Boolean = false,
    todayEpochDay: Long = 0L,
    onToggleComplete: () -> Unit,
    onClick: () -> Unit,
    onDragStart: () -> Unit = {},
    onDragDelta: (Float) -> Unit = {},
    onDragEnd: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val priorityColor = when (task.priority) {
        TaskPriority.LOW -> PriorityLowColor
        TaskPriority.MEDIUM -> PriorityMediumColor
        TaskPriority.HIGH -> PriorityHighColor
        TaskPriority.URGENT -> PriorityUrgentColor
    }

    val containerColor by animateColorAsState(
        targetValue = when {
            isDragging -> MaterialTheme.colorScheme.surfaceContainerHigh
            task.isCompleted -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f)
            else -> MaterialTheme.colorScheme.surfaceContainerLowest
        },
        label = "card_bg"
    )

    val checkScale by animateFloatAsState(
        targetValue = if (task.isCompleted) 1f else 0.94f,
        animationSpec = spring(),
        label = "check_scale"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("task_card_${task.id}"),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        tonalElevation = if (isDragging) 6.dp else 1.dp,
        shadowElevation = if (isDragging) 8.dp else 0.dp,
        border = BorderStroke(
            width = if (isDragging) 1.5.dp else 1.dp,
            color = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Priority accent bar
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (task.isCompleted) priorityColor.copy(alpha = 0.3f) else priorityColor
                    )
            )

            // Accessible 48dp checkbox target
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .scale(checkScale)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleComplete)
                    .testTag("task_checkbox_${task.id}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(
                            if (task.isCompleted) MaterialTheme.colorScheme.primary
                            else Color.Transparent
                        )
                        .then(
                            if (!task.isCompleted) {
                                Modifier.background(Color.Transparent)
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (task.isCompleted) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "تکمیل‌شده",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Surface(
                            modifier = Modifier.size(22.dp),
                            shape = CircleShape,
                            color = Color.Transparent,
                            border = BorderStroke(2.dp, priorityColor)
                        ) {}
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (task.isCompleted) FontWeight.Normal else FontWeight.SemiBold,
                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (task.isCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (task.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val hasMeta = task.scheduledMinutesOfDay != null ||
                    task.reminderEnabled ||
                    task.seriesId != null ||
                    task.snoozedUntilMillis != null ||
                    (showDateBadge && task.scheduledDateEpochDay != null) ||
                    task.priority == TaskPriority.URGENT ||
                    task.priority == TaskPriority.HIGH

                if (hasMeta) {
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (showDateBadge) {
                            val dateText = if (task.scheduledDateEpochDay != null) {
                                JalaliCalendar.formatRelativeDateLabel(
                                    task.scheduledDateEpochDay,
                                    todayEpochDay,
                                    persianDigits
                                )
                            } else {
                                "صندوق ورودی"
                            }
                            MetaBadge(
                                icon = null,
                                text = dateText,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        task.scheduledMinutesOfDay?.let { mins ->
                            MetaBadge(
                                icon = Icons.Outlined.Schedule,
                                text = JalaliCalendar.formatTime(mins, persianDigits),
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        if (task.reminderEnabled && task.reminderMinutesOfDay != null && !task.isCompleted) {
                            val remStr = JalaliCalendar.formatTime(task.reminderMinutesOfDay, persianDigits)
                            val repeatSuffix = if (task.reminderMaxRepeats > 1 && task.reminderRepeatIntervalMinutes > 0) {
                                " (${JalaliCalendar.formatNumber(task.reminderMaxRepeats, persianDigits)}×)"
                            } else ""
                            MetaBadge(
                                icon = Icons.Outlined.NotificationsActive,
                                text = remStr + repeatSuffix,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }

                        if (task.snoozedUntilMillis != null && !task.isCompleted) {
                            MetaBadge(
                                icon = Icons.Rounded.Snooze,
                                text = "به تعویق افتاده",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }

                        if (task.seriesId != null) {
                            MetaBadge(
                                icon = Icons.Outlined.Repeat,
                                text = "تکرارشونده",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }

                        if (task.priority == TaskPriority.URGENT || task.priority == TaskPriority.HIGH) {
                            MetaBadge(
                                icon = null,
                                text = task.priority.labelFa,
                                containerColor = priorityColor.copy(alpha = 0.14f),
                                contentColor = priorityColor
                            )
                        }
                    }
                }
            }

            if (showDragHandle && !task.isCompleted) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .pointerInput(task.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { onDragStart() },
                                onDragEnd = { onDragEnd() },
                                onDragCancel = { onDragEnd() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    onDragDelta(dragAmount.y)
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = "جابجایی ترتیب",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MetaBadge(
    icon: ImageVector?,
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}
