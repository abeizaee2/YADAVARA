package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.notifications.NotificationHelper
import com.example.ui.MainViewModel
import com.example.ui.components.EndOfDayReviewSheet
import com.example.ui.components.TaskEditorSheet
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.SearchHistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.RooznegarTheme
import com.example.util.JalaliCalendar

object RooznegarRoutes {
    const val TODAY = "today"
    const val INBOX = "inbox"
    const val SEARCH_HISTORY = "search_history"
    const val SETTINGS = "settings"
}

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val app = application as RooznegarApp
        MainViewModel.Factory(app.container, applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntentExtras(intent)

        setContent {
            val prefs by viewModel.prefs.collectAsStateWithLifecycle()
            RooznegarTheme(
                themeMode = prefs.themeMode,
                dynamicColor = prefs.dynamicColor
            ) {
                RooznegarRootApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntentExtras(intent)
    }

    private fun handleIntentExtras(intent: Intent?) {
        if (intent == null) return
        val taskId = intent.getLongExtra(NotificationHelper.EXTRA_OPEN_TASK_ID, -1L)
        if (taskId > 0L) {
            intent.removeExtra(NotificationHelper.EXTRA_OPEN_TASK_ID)
            viewModel.openTaskById(taskId)
        }
        if (intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_EOD_REVIEW, false)) {
            intent.removeExtra(NotificationHelper.EXTRA_OPEN_EOD_REVIEW)
            viewModel.openEodReview()
        }
    }
}

@Composable
private fun RooznegarRootApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val activeDay by viewModel.activeDayEpochDay.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDateEpochDay.collectAsStateWithLifecycle()
    val selectedDayTasks by viewModel.selectedDayTasks.collectAsStateWithLifecycle()
    val inboxTasks by viewModel.inboxTasks.collectAsStateWithLifecycle()
    val eodPendingTasks by viewModel.eodPendingTasks.collectAsStateWithLifecycle()
    val eodStatus by viewModel.eodStatus.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val completedHistory by viewModel.completedHistory.collectAsStateWithLifecycle()
    val historyDateFilter by viewModel.historyDateFilterEpochDay.collectAsStateWithLifecycle()

    val isEditorOpen by viewModel.isEditorOpen.collectAsStateWithLifecycle()
    val editingTask by viewModel.editingTask.collectAsStateWithLifecycle()
    val editingRule by viewModel.editingRule.collectAsStateWithLifecycle()
    val editorDefaultDate by viewModel.editorDefaultDate.collectAsStateWithLifecycle()
    val isEodSheetOpen by viewModel.isEodSheetOpen.collectAsStateWithLifecycle()
    val pendingBackupPreview by viewModel.pendingBackupPreview.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshClockAndDay()
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            viewModel.showMessage("مجوز اعلان رد شد؛ یادآوری‌ها بدون اعلان نوار وضعیت کار نخواهند کرد.")
        }
    }

    val requestNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val navItems = remember {
        listOf(
            NavDestinationItem(
                route = RooznegarRoutes.TODAY,
                label = "روزانه",
                selectedIcon = Icons.Filled.Today,
                unselectedIcon = Icons.Outlined.Today,
                testTag = "nav_today"
            ),
            NavDestinationItem(
                route = RooznegarRoutes.INBOX,
                label = "صندوق",
                selectedIcon = Icons.Filled.Inbox,
                unselectedIcon = Icons.Outlined.Inbox,
                testTag = "nav_inbox"
            ),
            NavDestinationItem(
                route = RooznegarRoutes.SEARCH_HISTORY,
                label = "جستجو و تاریخچه",
                selectedIcon = Icons.Filled.Search,
                unselectedIcon = Icons.Outlined.Search,
                testTag = "nav_search_history"
            ),
            NavDestinationItem(
                route = RooznegarRoutes.SETTINGS,
                label = "تنظیمات",
                selectedIcon = Icons.Filled.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                testTag = "nav_settings"
            )
        )
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: RooznegarRoutes.TODAY
    val pendingInboxCount = remember(inboxTasks) { inboxTasks.count { !it.isCompleted } }

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    val iconVec = if (selected) item.selectedIcon else item.unselectedIcon
                                    if (item.route == RooznegarRoutes.INBOX && pendingInboxCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge {
                                                    Text(
                                                        JalaliCalendar.formatNumber(
                                                            pendingInboxCount,
                                                            prefs.persianDigits
                                                        )
                                                    )
                                                }
                                            }
                                        ) {
                                            Icon(iconVec, contentDescription = item.label)
                                        }
                                    } else {
                                        Icon(iconVec, contentDescription = item.label)
                                    }
                                },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (currentRoute == RooznegarRoutes.TODAY || currentRoute == RooznegarRoutes.INBOX) {
                    FloatingActionButton(
                        onClick = {
                            val defaultDate = if (currentRoute == RooznegarRoutes.TODAY) selectedDate else null
                            viewModel.openNewTaskEditor(defaultDate)
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_task")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "افزودن کار با جزئیات")
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                    ) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = RooznegarRoutes.TODAY
                    ) {
                        composable(RooznegarRoutes.TODAY) {
                            TodayScreen(
                                selectedDateEpochDay = selectedDate,
                                activeDayEpochDay = activeDay,
                                tasks = selectedDayTasks,
                                eodPendingCount = eodPendingTasks.size,
                                prefs = prefs,
                                onSelectDate = viewModel::selectDate,
                                onJumpToToday = viewModel::jumpToToday,
                                onQuickCreateTask = viewModel::saveSingleTask,
                                onToggleTask = viewModel::toggleTaskCompleted,
                                onOpenTask = viewModel::openEditTaskEditor,
                                onReorderPendingTasks = viewModel::reorderTasks,
                                onOpenEodReview = viewModel::openEodReview
                            )
                        }

                        composable(RooznegarRoutes.INBOX) {
                            InboxScreen(
                                tasks = inboxTasks,
                                activeDayEpochDay = activeDay,
                                prefs = prefs,
                                onQuickCreateInboxTask = viewModel::saveSingleTask,
                                onToggleTask = viewModel::toggleTaskCompleted,
                                onOpenTask = viewModel::openEditTaskEditor,
                                onMoveTaskToDate = viewModel::moveTaskToDate,
                                onReorderInboxTasks = viewModel::reorderTasks
                            )
                        }

                        composable(RooznegarRoutes.SEARCH_HISTORY) {
                            SearchHistoryScreen(
                                searchQuery = searchQuery,
                                searchResults = searchResults,
                                completedHistory = completedHistory,
                                historyDateFilterEpochDay = historyDateFilter,
                                activeDayEpochDay = activeDay,
                                prefs = prefs,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onHistoryDateFilterChange = viewModel::setHistoryDateFilter,
                                onToggleTask = viewModel::toggleTaskCompleted,
                                onOpenTask = viewModel::openEditTaskEditor
                            )
                        }

                        composable(RooznegarRoutes.SETTINGS) {
                            SettingsScreen(
                                prefs = prefs,
                                pendingBackupPreview = pendingBackupPreview,
                                onSetEndOfDayMinutes = viewModel::setEndOfDayMinutes,
                                onSetEodReminderEnabled = viewModel::setEodReminderEnabled,
                                onSetNotificationsEnabled = viewModel::setNotificationsEnabled,
                                onSetDefaultReminderEnabled = viewModel::setDefaultReminderEnabled,
                                onSetDefaultReminderMinutes = viewModel::setDefaultReminderMinutes,
                                onSetDefaultRepeatInterval = viewModel::setDefaultRepeatInterval,
                                onSetDefaultMaxRepeats = viewModel::setDefaultMaxRepeats,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetDynamicColor = viewModel::setDynamicColor,
                                onSetPersianDigits = viewModel::setPersianDigits,
                                onSetWidgetShowCompleted = viewModel::setWidgetShowCompleted,
                                onSetWidgetCompactMode = viewModel::setWidgetCompactMode,
                                onRequestNotificationPermission = requestNotificationPermission,
                                onGenerateBackupJson = viewModel::generateBackupJson,
                                onValidateBackupJson = viewModel::validateBackupJson,
                                onConfirmRestoreBackup = viewModel::confirmRestoreBackup,
                                onCancelRestorePreview = viewModel::cancelRestorePreview,
                                onShowMessage = viewModel::showMessage
                            )
                        }
                    }
                }
            }
        }
    }

    if (isEditorOpen) {
        TaskEditorSheet(
            existingTask = editingTask,
            existingRule = editingRule,
            defaultDateEpochDay = editorDefaultDate,
            todayEpochDay = activeDay,
            prefs = prefs,
            onDismiss = viewModel::closeEditor,
            onSaveSingle = viewModel::saveSingleTask,
            onSaveSeries = viewModel::saveSeriesTask,
            onDeleteSingle = viewModel::deleteSingleTask,
            onDeleteSeries = viewModel::deleteEntireSeries,
            onSnooze = viewModel::snoozeTask,
            onRequestNotificationPermission = requestNotificationPermission
        )
    }

    if (isEodSheetOpen && eodPendingTasks.isNotEmpty()) {
        EndOfDayReviewSheet(
            pendingTasks = eodPendingTasks,
            activeDayEpochDay = eodStatus.activeDayEpochDay,
            reviewCutoffEpochDay = eodStatus.reviewCutoffEpochDay,
            persianDigits = prefs.persianDigits,
            onMoveToDate = viewModel::moveEodTasksToDate,
            onKeepTasks = viewModel::keepEodTasks,
            onDeleteTasks = viewModel::deleteEodTasks,
            onDismiss = viewModel::closeEodReview
        )
    }
}
