package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DesktopViewerScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LocalTailDeskStatusColors
import com.example.ui.viewmodel.TailDeskViewModel
import kotlinx.serialization.Serializable

@Serializable
data object DashboardRoute

@Serializable
data object HistoryRoute

@Serializable
data object SettingsRoute

@Serializable
data object DesktopViewerRoute

private data class TopLevelDestination(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTagName: String
)

private val TopLevelDestinations = listOf(
    TopLevelDestination(
        route = DashboardRoute,
        labelRes = R.string.nav_dashboard,
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTagName = "nav_dashboard_item"
    ),
    TopLevelDestination(
        route = HistoryRoute,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTagName = "nav_history_item"
    ),
    TopLevelDestination(
        route = SettingsRoute,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTagName = "nav_settings_item"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TailDeskApp(
    widthSizeClass: WindowWidthSizeClass,
    viewModel: TailDeskViewModel = viewModel()
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val statusColors = LocalTailDeskStatusColors.current

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isDesktopViewer = currentDestination?.hasRoute<DesktopViewerRoute>() == true
    val useNavigationRail = widthSizeClass != WindowWidthSizeClass.Compact
    val isExpandedWidth = widthSizeClass == WindowWidthSizeClass.Expanded

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val topBarTitleRes = when {
        currentDestination?.hasRoute<HistoryRoute>() == true -> R.string.history_title
        currentDestination?.hasRoute<SettingsRoute>() == true -> R.string.settings_title
        else -> R.string.app_name
    }

    Row(modifier = Modifier.fillMaxSize()) {
        if (useNavigationRail && !isDesktopViewer) {
            NavigationRail(
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                TopLevelDestinations.forEach { dest ->
                    val selected = currentDestination?.hasRoute(dest.route::class) == true
                    NavigationRailItem(
                        selected = selected,
                        onClick = { navigateTopLevel(dest.route) },
                        icon = {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = stringResource(dest.labelRes)
                            )
                        },
                        label = { Text(stringResource(dest.labelRes)) },
                        modifier = Modifier.testTag(dest.testTagName)
                    )
                }
            }
        }

        Scaffold(
            contentWindowInsets = if (isDesktopViewer) {
                WindowInsets(0, 0, 0, 0)
            } else {
                WindowInsets.safeDrawing
            },
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                if (!isDesktopViewer) {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = stringResource(topBarTitleRes),
                                style = MaterialTheme.typography.titleLarge
                            )
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                }
            },
            bottomBar = {
                if (!useNavigationRail && !isDesktopViewer) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentDestination?.hasRoute(dest.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTagName)
                            )
                        }
                    }
                }
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                NavHost(
                    navController = navController,
                    startDestination = DashboardRoute
                ) {
                        composable<DashboardRoute> {
                            DashboardScreen(
                                uiState = uiState,
                                isExpandedWidth = isExpandedWidth,
                                onRefresh = { viewModel.refreshRuns(showLoading = true) },
                                onStartVm = { viewModel.startDesktop() },
                                onOpenDesktop = {
                                    navController.navigate(DesktopViewerRoute) {
                                        launchSingleTop = true
                                    }
                                },
                                onStopVm = {
                                    uiState.activeRun?.let { viewModel.requestStopRun(it) }
                                },
                                onNavigateToSettings = { navigateTopLevel(SettingsRoute) },
                                onCopyMessage = { msg -> viewModel.showMessage(msg) }
                            )
                        }

                        composable<HistoryRoute> {
                            HistoryScreen(
                                uiState = uiState,
                                onRefresh = { viewModel.refreshRuns(showLoading = true) },
                                onToggleExpand = { runId -> viewModel.toggleRunStepsExpansion(runId) },
                                onRequestStop = { run -> viewModel.requestStopRun(run) },
                                onNavigateToSettings = { navigateTopLevel(SettingsRoute) }
                            )
                        }

                        composable<SettingsRoute> {
                            SettingsScreen(
                                uiState = uiState,
                                onSaveConfig = { draft, verifyFirst ->
                                    viewModel.saveSettings(
                                        draft = draft,
                                        verifyFirst = verifyFirst,
                                        onSavedSuccess = {
                                            if (verifyFirst) {
                                                navigateTopLevel(DashboardRoute)
                                            }
                                        }
                                    )
                                },
                                onExpiryAlertToggled = { enabled ->
                                    viewModel.setExpiryAlertEnabled(enabled)
                                }
                            )
                        }

                        composable<DesktopViewerRoute> {
                            DesktopViewerScreen(
                                uiState = uiState,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }
                }
            }
        }
    }

    val pendingStop = uiState.pendingStopRun
    if (pendingStop != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissStopDialog() },
            title = { Text(stringResource(R.string.dialog_stop_title)) },
            text = {
                Text(stringResource(R.string.dialog_stop_message, pendingStop.runNumber))
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmStopRun() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = statusColors.danger,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_stop_vm_button")
                ) {
                    Text(stringResource(R.string.dialog_stop_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissStopDialog() },
                    modifier = Modifier.testTag("cancel_stop_vm_button")
                ) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        )
    }
}
