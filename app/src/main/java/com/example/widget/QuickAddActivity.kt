package com.example.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.RooznegarApp
import com.example.data.local.TaskPriority
import com.example.data.preferences.UserPreferences
import com.example.data.repository.TaskDraft
import com.example.ui.theme.RooznegarTheme
import com.example.util.EndOfDayHelper
import kotlinx.coroutines.launch

class QuickAddActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as RooznegarApp

        setContent {
            val prefs by app.container.preferencesRepository.preferencesFlow
                .collectAsStateWithLifecycle(initialValue = UserPreferences())

            RooznegarTheme(
                themeMode = prefs.themeMode,
                dynamicColor = prefs.dynamicColor
            ) {
                QuickAddDialogContent(
                    prefs = prefs,
                    onSave = { title, targetDate ->
                        lifecycleScope.launch {
                            app.container.taskRepository.createTask(
                                TaskDraft(
                                    title = title,
                                    scheduledDateEpochDay = targetDate,
                                    priority = TaskPriority.MEDIUM,
                                    reminderEnabled = prefs.defaultReminderEnabled && targetDate != null,
                                    reminderMinutesOfDay = if (prefs.defaultReminderEnabled) prefs.defaultReminderMinutes else null,
                                    reminderRepeatIntervalMinutes = prefs.defaultRepeatIntervalMinutes,
                                    reminderMaxRepeats = prefs.defaultMaxRepeats
                                )
                            )
                            finish()
                        }
                    },
                    onDismiss = { finish() }
                )
            }
        }
    }
}

@Composable
private fun QuickAddDialogContent(
    prefs: UserPreferences,
    onSave: (String, Long?) -> Unit,
    onDismiss: () -> Unit
) {
    val activeDay = remember(prefs.endOfDayMinutes) {
        EndOfDayHelper.evaluate(endOfDayMinutes = prefs.endOfDayMinutes).activeDayEpochDay
    }
    var title by remember { mutableStateOf("") }
    var targetIndex by remember { mutableIntStateOf(0) } // 0=Today, 1=Tomorrow, 2=Inbox
    val focusRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    val submit: () -> Unit = {
        val clean = title.trim()
        if (clean.isNotEmpty() && !saving) {
            saving = true
            val targetDate = when (targetIndex) {
                0 -> activeDay
                1 -> activeDay + 1L
                else -> null
            }
            scope.launch { onSave(clean, targetDate) }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .imePadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ثبت سریع کار",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "بستن")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان کار") },
                    placeholder = { Text("مثلاً تماس با مشتری یا خرید نان...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("widget_quick_add_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = targetIndex == 0,
                        onClick = { targetIndex = 0 },
                        label = { Text("امروز") }
                    )
                    FilterChip(
                        selected = targetIndex == 1,
                        onClick = { targetIndex = 1 },
                        label = { Text("فردا") }
                    )
                    FilterChip(
                        selected = targetIndex == 2,
                        onClick = { targetIndex = 2 },
                        label = { Text("صندوق ورودی") }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = submit,
                    enabled = title.isNotBlank() && !saving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("widget_quick_add_save")
                ) {
                    Text("افزودن کار")
                }
            }
        }
    }
}
