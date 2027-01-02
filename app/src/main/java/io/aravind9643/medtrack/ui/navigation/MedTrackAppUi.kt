package io.aravind9643.medtrack.ui.navigation

import android.Manifest
import android.content.Intent
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.aravind9643.medtrack.MedTrackApp
import io.aravind9643.medtrack.R
import io.aravind9643.medtrack.ui.components.LocalIs24Hour
import io.aravind9643.medtrack.ui.components.LocalScreenScope
import io.aravind9643.medtrack.ui.components.LocalSharedScope
import io.aravind9643.medtrack.ui.components.Settle
import io.aravind9643.medtrack.ui.screens.AppLockScreen
import io.aravind9643.medtrack.ui.screens.HistoryScreen
import io.aravind9643.medtrack.ui.screens.MedicineDetailScreen
import io.aravind9643.medtrack.ui.screens.MedicineEditorScreen
import io.aravind9643.medtrack.ui.screens.MedicinesScreen
import io.aravind9643.medtrack.ui.screens.OnboardingScreen
import io.aravind9643.medtrack.ui.screens.SettingsActions
import io.aravind9643.medtrack.ui.screens.SettingsScreen
import io.aravind9643.medtrack.ui.screens.TodayScreen
import io.aravind9643.medtrack.viewmodel.MainViewModel
import io.aravind9643.medtrack.viewmodel.MedTrackUiState
import io.aravind9643.core.ui.motion.Motion
import io.aravind9643.core.ui.theme.LocalReduceMotion
import io.aravind9643.core.update.UpdateState
import java.time.LocalDate
import kotlinx.coroutines.flow.collectLatest

enum class AppTab(
    @param:StringRes val labelRes: Int,
    @param:DrawableRes val iconRes: Int
) {
    TODAY(R.string.tab_today, R.drawable.ic_today),
    MEDICINES(R.string.tab_medicines, R.drawable.ic_pill),
    HISTORY(R.string.tab_history, R.drawable.ic_history)
}

/** What fills the screen. Anything other than a tab sits on top of the tab it was opened from. */
private sealed interface Route {
    val key: String
    /** How far above the tabs this sits; decides which way a change of screen moves. */
    val depth: Int

    data class Tab(val tab: AppTab) : Route { override val key get() = tab.name; override val depth get() = 0 }
    data object Settings : Route { override val key get() = "settings"; override val depth get() = 1 }
    data class Detail(val id: Long) : Route { override val key get() = "detail_$id"; override val depth get() = 1 }
    data class Editor(val id: Long) : Route { override val key get() = "editor_$id"; override val depth get() = 2 }
}

/** A tab further along, or a screen opened on top, comes in from the end; going back comes in from the start. */
private fun AnimatedContentTransitionScope<Route>.screenChange(still: Boolean): ContentTransform {
    val from = initialState
    val to = targetState
    val deeper = if (from is Route.Tab && to is Route.Tab) to.tab > from.tab else to.depth > from.depth
    return if (deeper) Motion.forward(still) togetherWith Motion.forwardGone(still) else Motion.back(still) togetherWith Motion.backGone(still)
}

private const val NEW_MEDICINE = 0L

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun MedTrackAppUi(uiState: MedTrackUiState, viewModel: MainViewModel) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf(AppTab.TODAY) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var detailId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editorId by rememberSaveable { mutableStateOf<Long?>(null) }
    var isUnlocked by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setRemindersEnabled(true)
        }
    }
    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openNotificationSettings(context)
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackup { json ->
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    }
                }
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader(Charsets.UTF_8).readText()
                }
            }.getOrNull()?.let { json ->
                viewModel.restoreBackup(json)
            }
        }
    }

    fun share(type: String, subject: String, body: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            this.type = type
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(intent, subject))
    }
    val shareReport = { viewModel.exportClinicalCsv { share("text/csv", "MedTrack dose history", it) } }

    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (uiState.preferences.hasCompletedOnboarding) viewModel.checkForUpdatesIfDue()
    }
    val themeStore = (context.applicationContext as MedTrackApp).themeStore
    val theme by themeStore.settings.collectAsStateWithLifecycle()
    val still = LocalReduceMotion.current

    LaunchedEffect(viewModel) {
        // The newest message replaces the one showing, so its Undo always matches the last action.
        viewModel.events.collectLatest { event ->
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = if (event.undoAction != null) "Undo" else null,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                event.undoAction?.invoke()
            }
        }
    }

    if (uiState.preferences.biometricLockEnabled && !isUnlocked && uiState.preferences.hasCompletedOnboarding) {
        AppLockScreen(onUnlocked = { isUnlocked = true })
        return
    }

    CompositionLocalProvider(LocalIs24Hour provides DateFormat.is24HourFormat(context)) {
        if (!uiState.preferences.hasCompletedOnboarding) {
            OnboardingScreen(
                initialUserName = uiState.preferences.userName,
                initialRemindersEnabled = uiState.preferences.remindersEnabled,
                onRequestNotificationPermission = {
                    // Before Android 13 notifications are allowed from the start.
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) requestNotifications()
                },
                onFinish = { userName, remindersEnabled ->
                    isUnlocked = true
                    settingsOpen = false
                    tab = AppTab.TODAY
                    viewModel.completeOnboarding(userName = userName, remindersEnabled = remindersEnabled)
                }
            )
            return@CompositionLocalProvider
        }

        val route: Route = editorId?.let { Route.Editor(it) }
            ?: detailId?.let { Route.Detail(it) }
            ?: if (settingsOpen) Route.Settings else Route.Tab(tab)

        // The editor handles back itself, to guard unsaved changes.
        BackHandler(enabled = route !is Route.Editor && route != Route.Tab(AppTab.TODAY)) {
            when (route) {
                is Route.Detail -> detailId = null
                Route.Settings -> settingsOpen = false
                else -> tab = AppTab.TODAY
            }
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp
            Row(Modifier.fillMaxSize()) {
                if (useRail && route is Route.Tab) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                        AppTab.entries.forEach { entry ->
                            NavigationRailItem(
                                selected = tab == entry,
                                onClick = { tab = entry },
                                icon = { TabIcon(entry, tab == entry, uiState.lowStockCount) },
                                label = { Text(stringResource(entry.labelRes)) }
                            )
                        }
                    }
                }
                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        AnimatedVisibility(
                            visible = !useRail && route is Route.Tab,
                            enter = expandVertically(tween(320, easing = Settle)) + fadeIn(),
                            exit = shrinkVertically(tween(260, easing = Settle)) + fadeOut()
                        ) {
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                                AppTab.entries.forEach { entry ->
                                    NavigationBarItem(
                                        selected = tab == entry,
                                        onClick = { tab = entry },
                                        icon = { TabIcon(entry, tab == entry, uiState.lowStockCount) },
                                        label = { Text(stringResource(entry.labelRes)) }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    val screens = rememberSaveableStateHolder()
                    SharedTransitionLayout(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                        AnimatedContent(
                            targetState = route,
                            transitionSpec = { screenChange(still) },
                            contentKey = { it.key },
                            label = "route"
                        ) { target ->
                            val content: @Composable () -> Unit = {
                                when (target) {
                                    is Route.Tab -> when (target.tab) {
                                        AppTab.TODAY -> TodayScreen(
                                            uiState = uiState,
                                            onSelectDate = viewModel::selectDate,
                                            onLog = viewModel::markDoses,
                                            onUndo = { viewModel.undoDoses(listOf(it)) },
                                            onLogPrn = { med, note, millis -> viewModel.logPrnDose(med, uiState.selectedDate, note, millis) },
                                            onUndoPrn = viewModel::undoPrnLog,
                                            onAddMedication = { editorId = NEW_MEDICINE },
                                            onOpenSettings = { settingsOpen = true },
                                            update = (updateState as? UpdateState.Available)?.update
                                                ?.takeIf { it.version != uiState.preferences.dismissedUpdate },
                                            // Settings shows the update, with its notes and download.
                                            onUpdate = { settingsOpen = true },
                                            onUpdateLater = viewModel::postponeUpdate
                                        )
                                        AppTab.MEDICINES -> MedicinesScreen(
                                            uiState = uiState,
                                            onOpen = { detailId = it.id },
                                            onAdd = { editorId = NEW_MEDICINE },
                                            onOpenSettings = { settingsOpen = true }
                                        )
                                        AppTab.HISTORY -> HistoryScreen(
                                            uiState = uiState,
                                            onSelectPeriod = viewModel::setInsightsPeriod,
                                            onShareReport = shareReport,
                                            onOpenSettings = { settingsOpen = true }
                                        )
                                    }

                                    is Route.Detail -> uiState.medications.find { it.id == target.id }?.let { med ->
                                        MedicineDetailScreen(
                                            medication = med,
                                            uiState = uiState,
                                            onBack = { detailId = null },
                                            onEdit = { editorId = med.id },
                                            onAdjustStock = { viewModel.refillStock(med, it) },
                                            onTogglePaused = { viewModel.togglePaused(med) },
                                            onDelete = {
                                                detailId = null
                                                viewModel.deleteMedication(med)
                                            }
                                        )
                                    }

                                    is Route.Editor -> {
                                        val editing = uiState.medications.find { it.id == target.id }
                                        if (editing != null || target.id == NEW_MEDICINE) {
                                            MedicineEditorScreen(
                                                editing = editing,
                                                today = uiState.today,
                                                colorsInUse = uiState.medications.map { it.colorArgb },
                                                onClose = { editorId = null },
                                                onSave = { med -> viewModel.saveMedication(med) { editorId = null } }
                                            )
                                        }
                                    }

                                    Route.Settings -> SettingsScreen(
                                        uiState = uiState,
                                        theme = theme,
                                        updater = viewModel.updater,
                                        update = updateState,
                                        onBack = { settingsOpen = false },
                                        actions = SettingsActions(
                                            onTheme = { new -> themeStore.update { new } },
                                            onReminders = viewModel::setRemindersEnabled,
                                            onRefillAlerts = viewModel::setRefillAlertsEnabled,
                                            onAppLock = { enabled ->
                                                if (enabled) isUnlocked = true
                                                viewModel.setBiometricLockEnabled(enabled)
                                            },
                                            onSnoozeMinutes = viewModel::setSnoozeMinutes,
                                            onUserName = viewModel::setUserName,
                                            // Android stops showing the prompt after two refusals; its settings page always works.
                                            onRequestNotifications = { openNotificationSettings(context) },
                                            onTestNotification = viewModel::sendTestNotification,
                                            onSaveBackup = { createBackupLauncher.launch("medtrack-backup-${LocalDate.now()}.json") },
                                            onRestoreBackup = {
                                                openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                            },
                                            onShareBackup = { viewModel.exportBackup { share("application/json", "MedTrack backup", it) } },
                                            onShareReport = shareReport,
                                            onClearData = viewModel::clearAllData,
                                            onReplayIntro = viewModel::replayOnboarding,
                                            onAutoUpdate = viewModel::setAutoUpdateCheck
                                        )
                                    )
                                }
                            }
                            // Tabs keep their scroll position; a form starts fresh each time it is opened.
                            CompositionLocalProvider(LocalSharedScope provides this@SharedTransitionLayout, LocalScreenScope provides this@AnimatedContent) {
                                if (target is Route.Tab) screens.SaveableStateProvider(target.key, content) else content()
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun openNotificationSettings(context: android.content.Context) {
    runCatching {
        context.startActivity(
            Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
        )
    }
}

@Composable
private fun TabIcon(tab: AppTab, selected: Boolean, lowStockCount: Int) {
    val lift by animateFloatAsState(if (selected) 1f else 0f, spring(0.4f, 500f), label = "tab")
    val icon = @Composable {
        Icon(
            painterResource(tab.iconRes),
            contentDescription = null,
            modifier = Modifier.size(24.dp).graphicsLayer {
                scaleX = 1f + lift * 0.12f
                scaleY = 1f + lift * 0.12f
                rotationZ = if (tab == AppTab.MEDICINES) lift * 90f else 0f
            }
        )
    }
    if (tab == AppTab.MEDICINES && lowStockCount > 0) {
        BadgedBox(badge = {
            Badge(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary,
                modifier = Modifier.semantics { contentDescription = "$lowStockCount running low" }
            ) { Text(lowStockCount.toString()) }
        }) { icon() }
    } else {
        icon()
    }
}
