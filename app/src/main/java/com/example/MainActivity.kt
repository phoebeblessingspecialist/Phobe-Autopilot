package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.MainViewModel
import com.example.ui.components.PhobeLogoMark
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MonitorSetupScreen
import com.example.ui.screens.NetworkScreen
import com.example.ui.screens.RunsScreen
import com.example.ui.theme.PhobeAutopilotTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler

private enum class AppTab(
    val route: String,
    @param:StringRes val navLabelRes: Int,
    @param:StringRes val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("home", R.string.nav_home, R.string.title_home, Icons.Filled.Home, Icons.Outlined.Home),
    MONITOR("monitor", R.string.nav_monitor, R.string.title_monitor, Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline),
    RUNS("runs", R.string.nav_runs, R.string.title_runs, Icons.Filled.Timeline, Icons.Outlined.Timeline),
    NETWORK("network", R.string.nav_network, R.string.title_network, Icons.Filled.Hub, Icons.Outlined.Hub),
    ACCOUNT("account", R.string.nav_account, R.string.title_account, Icons.Filled.AccountCircle, Icons.Outlined.AccountCircle),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()

            PhobeAutopilotTheme(darkTheme = preferences.darkMode) {
                PhobeAutopilotShell(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhobeAutopilotShell(viewModel: MainViewModel) {
    val context = LocalContext.current
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val monitors by viewModel.monitors.collectAsStateWithLifecycle()
    val recentResults by viewModel.recentResults.collectAsStateWithLifecycle()
    val reports by viewModel.reports.collectAsStateWithLifecycle()
    val connections by viewModel.networkConnections.collectAsStateWithLifecycle()
    val upcomingChecks by viewModel.upcomingChecks.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val selectedMonitorId by viewModel.selectedMonitorId.collectAsStateWithLifecycle()
    val isRunningCheck by viewModel.isRunningManualCheck.collectAsStateWithLifecycle()
    val testingConnectionId by viewModel.testingConnectionId.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val openLiveRequest by viewModel.openLiveViewRequest.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            viewModel.setNotificationsEnabled(false)
            viewModel.postToast("Notifications permission denied. You can enable it later in Settings.")
        }
    }

    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    // Back press on secondary tabs returns smoothly to Home
    if (currentTab != AppTab.HOME) {
        BackHandler { currentTab = AppTab.HOME }
    }

    val overallState = viewModel.computeOverallState(monitors, preferences.monitoringEnabled)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (currentTab == AppTab.HOME) {
                                PhobeLogoMark(size = 30.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                            }
                            Text(
                                text = stringResource(currentTab.titleRes),
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                    },
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp,
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                modifier = Modifier.testTag("nav_tab_${tab.route}"),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.navLabelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.navLabelRes), maxLines = 1) },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                modifier = Modifier.testTag("nav_rail_${tab.route}"),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.navLabelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.navLabelRes)) },
                            )
                        }
                    }
                }

                Crossfade(
                    targetState = currentTab,
                    label = "tab_transition",
                    modifier = Modifier.weight(1f),
                ) { tab ->
                    when (tab) {
                        AppTab.HOME -> HomeScreen(
                            preferences = preferences,
                            overallState = overallState,
                            monitors = monitors,
                            recentResults = recentResults,
                            upcomingChecks = upcomingChecks,
                            onToggleMonitoring = viewModel::toggleAllMonitoring,
                            onNewMonitor = { currentTab = AppTab.MONITOR },
                            onOpenMonitorRun = { id ->
                                viewModel.selectMonitor(id, requestLiveView = true)
                                currentTab = AppTab.RUNS
                            },
                            onRunNow = { monitor -> viewModel.runCheckNow(monitor) },
                        )

                        AppTab.MONITOR -> MonitorSetupScreen(
                            formState = formState,
                            onNameChange = viewModel::updateFormName,
                            onUrlChange = viewModel::updateFormUrl,
                            onCheckTypeChange = viewModel::updateFormCheckType,
                            onViewportChange = viewModel::updateFormViewport,
                            onDurationChange = viewModel::updateFormDuration,
                            onFrequencyChange = viewModel::updateFormFrequency,
                            onNotifyFailureChange = viewModel::updateFormNotifyFailure,
                            onNotifyChangeChange = viewModel::updateFormNotifyChange,
                            onNotifyWeeklyChange = viewModel::updateFormNotifyWeekly,
                            onVerificationMethodChange = viewModel::updateVerificationMethod,
                            onRegenerateToken = viewModel::regenerateVerificationToken,
                            onVerifyOwnership = viewModel::verifyDomainOwnership,
                            onSaveAndStart = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    preferences.notificationsEnabled &&
                                    ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    ) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                viewModel.saveAndStartMonitor { newId ->
                                    viewModel.selectMonitor(newId, requestLiveView = true)
                                    currentTab = AppTab.RUNS
                                }
                            },
                            onCopiedToast = { viewModel.postToast(context.getString(R.string.monitor_copied)) },
                        )

                        AppTab.RUNS -> RunsScreen(
                            monitors = monitors,
                            selectedMonitorId = selectedMonitorId,
                            results = recentResults,
                            openLiveInitially = openLiveRequest,
                            isRunningBackgroundCheck = isRunningCheck,
                            onConsumeLiveRequest = viewModel::consumeLiveViewRequest,
                            onSelectMonitor = { id -> viewModel.selectMonitor(id) },
                            onRunBackgroundCheck = viewModel::runCheckNow,
                            onRecordLiveSnapshot = viewModel::recordLiveInspectionResult,
                            onSaveScreenshot = viewModel::saveScreenshotBitmap,
                            onExportCsv = viewModel::exportCsv,
                            onDeleteMonitor = viewModel::deleteMonitor,
                            onNavigateToSetup = { currentTab = AppTab.MONITOR },
                            onPostToast = viewModel::postToast,
                        )

                        AppTab.NETWORK -> NetworkScreen(
                            connections = connections,
                            testingConnectionId = testingConnectionId,
                            onSelectConnection = viewModel::selectConnection,
                            onTestConnection = viewModel::testConnection,
                            onSaveConnection = viewModel::saveConnection,
                            onDeleteConnection = viewModel::deleteConnection,
                        )

                        AppTab.ACCOUNT -> AccountScreen(
                            preferences = preferences,
                            reports = reports,
                            onUpdateProfile = viewModel::updateProfile,
                            onToggleDarkMode = viewModel::setDarkMode,
                            onToggleNotifications = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    ) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                viewModel.setNotificationsEnabled(enabled)
                            },
                            onChangeDefaultFrequency = viewModel::setDefaultFrequency,
                            onGenerateReport = viewModel::generateWeeklyReportNow,
                            onDownloadReport = viewModel::shareReport,
                            onDeleteAllData = viewModel::deleteAllData,
                        )
                    }
                }
            }
        }
    }
}
