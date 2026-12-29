package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CellTower
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AppDestination
import com.example.ui.QciProbeViewModel
import com.example.ui.screens.EngineeringGuideScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.QosProbeScreen
import com.example.ui.screens.RfDashboardScreen
import com.example.ui.theme.CyanSignal
import com.example.ui.theme.CyanSignalContainer
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.QciProbeTheme
import com.example.ui.theme.SurfaceLow

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            QciProbeTheme {
                QciProbeApp()
            }
        }
    }
}

private data class NavTabSpec(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val appTabs = listOf(
    NavTabSpec(
        destination = AppDestination.RF,
        labelRes = R.string.nav_rf,
        selectedIcon = Icons.Filled.CellTower,
        unselectedIcon = Icons.Outlined.CellTower,
        testTag = "nav_tab_rf"
    ),
    NavTabSpec(
        destination = AppDestination.QOS,
        labelRes = R.string.nav_qos,
        selectedIcon = Icons.Filled.Speed,
        unselectedIcon = Icons.Outlined.Speed,
        testTag = "nav_tab_qos"
    ),
    NavTabSpec(
        destination = AppDestination.GUIDE,
        labelRes = R.string.nav_guide,
        selectedIcon = Icons.Filled.Build,
        unselectedIcon = Icons.Outlined.Build,
        testTag = "nav_tab_guide"
    ),
    NavTabSpec(
        destination = AppDestination.HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_tab_history"
    )
)

@Composable
fun QciProbeApp(
    viewModel: QciProbeViewModel = viewModel()
) {
    val selectedDest by viewModel.selectedDestination.collectAsStateWithLifecycle()
    val rfState by viewModel.rfState.collectAsStateWithLifecycle()
    val qosState by viewModel.qosState.collectAsStateWithLifecycle()
    val records by viewModel.records.collectAsStateWithLifecycle()
    val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()
    val compareMode by viewModel.compareMode.collectAsStateWithLifecycle()
    val compareSelectedIds by viewModel.compareSelectedIds.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Lifecycle-bound telemetry monitoring
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.startMonitoring()
                Lifecycle.Event.ON_STOP -> viewModel.stopMonitoring()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopMonitoring()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back gesture on secondary tabs returns smoothly to RF dashboard
    BackHandler(enabled = selectedDest != AppDestination.RF) {
        viewModel.selectDestination(AppDestination.RF)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 640.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = SurfaceLow,
                        tonalElevation = 0.dp
                    ) {
                        appTabs.forEach { tab ->
                            val isSelected = selectedDest == tab.destination
                            val label = stringResource(tab.labelRes)
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { viewModel.selectDestination(tab.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(text = label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CyanSignal,
                                    selectedTextColor = CyanSignal,
                                    indicatorColor = CyanSignalContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = SurfaceLow
                    ) {
                        appTabs.forEach { tab ->
                            val isSelected = selectedDest == tab.destination
                            val label = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = { viewModel.selectDestination(tab.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(text = label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CyanSignal,
                                    selectedTextColor = CyanSignal,
                                    indicatorColor = CyanSignalContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (selectedDest) {
                        AppDestination.RF -> RfDashboardScreen(
                            rfState = rfState,
                            onRefreshNow = viewModel::refreshRfNow,
                            onPermissionsResult = viewModel::refreshRfNow,
                            onSaveSnapshot = viewModel::saveCurrentRfSnapshot,
                            onNavigateToProbe = { viewModel.selectDestination(AppDestination.QOS) }
                        )

                        AppDestination.QOS -> QosProbeScreen(
                            rfState = rfState,
                            qosState = qosState,
                            onStartProbe = viewModel::startQosProbe,
                            onCancelProbe = viewModel::cancelQosProbe,
                            onSaveReport = viewModel::saveCurrentQosReport,
                            onOpenGuideTab = { viewModel.selectDestination(AppDestination.GUIDE) }
                        )

                        AppDestination.GUIDE -> EngineeringGuideScreen(
                            onNotify = viewModel::emitNotice
                        )

                        AppDestination.HISTORY -> HistoryScreen(
                            records = records,
                            activeFilter = historyFilter,
                            compareMode = compareMode,
                            compareSelectedIds = compareSelectedIds,
                            onFilterChange = viewModel::setHistoryFilter,
                            onToggleCompareMode = viewModel::toggleCompareMode,
                            onToggleCompareSelect = viewModel::toggleCompareSelection,
                            onUpdateVerification = viewModel::updateRecordVerification,
                            onDeleteRecord = viewModel::deleteRecord,
                            onClearAll = viewModel::clearAllRecords,
                            onNavigateToProbe = { viewModel.selectDestination(AppDestination.QOS) }
                        )
                    }
                }
            }
        }
    }
}
