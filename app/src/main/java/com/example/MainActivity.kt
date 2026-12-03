package com.example

import android.os.Bundle
import android.view.Choreographer
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Security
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.QuantumDashboardViewModel
import com.example.ui.screens.AppLauncherScreen
import com.example.ui.screens.AppSandboxScreen
import com.example.ui.screens.QuantumEngineScreen
import com.example.ui.theme.QuantumCoreTheme
import com.example.ui.theme.VoidObsidian

class MainActivity : ComponentActivity() {

    private val viewModel: QuantumDashboardViewModel by viewModels()

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            viewModel.onChoreographerFrame(frameTimeNanos)
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(VoidObsidian.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(VoidObsidian.toArgb())
        )
        setContent {
            QuantumCoreTheme {
                QuantumCoreApp(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Choreographer.getInstance().postFrameCallback(frameCallback)
        viewModel.refreshInstalledApps()
    }

    override fun onPause() {
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        super.onPause()
    }
}

@Composable
private fun QuantumCoreApp(viewModel: QuantumDashboardViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val apkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.handlePickedExternalApk(uri)
        }
    }

    LaunchedEffect(uiState.statusToastMessage) {
        val msg = uiState.statusToastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeStatusMessage()
    }

    val cs = MaterialTheme.colorScheme
    val tabLabels = listOf(
        stringResource(R.string.tab_quantum_engine),
        stringResource(R.string.tab_apk_launcher),
        stringResource(R.string.tab_app_sandbox)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 680.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = cs.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = cs.surface,
                        contentColor = cs.onSurface
                    ) {
                        tabLabels.forEachIndexed { index, label ->
                            val selected = selectedTab == index
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = index },
                                icon = {
                                    Icon(
                                        imageVector = when (index) {
                                            0 -> if (selected) Icons.Filled.Memory else Icons.Outlined.Memory
                                            1 -> if (selected) Icons.Filled.Apps else Icons.Outlined.Apps
                                            else -> if (selected) Icons.Filled.Security else Icons.Outlined.Security
                                        },
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = cs.primary,
                                    selectedTextColor = cs.primary,
                                    indicatorColor = cs.primaryContainer,
                                    unselectedIconColor = cs.onSurfaceVariant,
                                    unselectedTextColor = cs.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(
                                    when (index) {
                                        0 -> "nav_tab_quantum"
                                        1 -> "nav_tab_launcher"
                                        else -> "nav_tab_sandbox"
                                    }
                                )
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
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = cs.surface,
                        contentColor = cs.onSurface
                    ) {
                        tabLabels.forEachIndexed { index, label ->
                            val selected = selectedTab == index
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = index },
                                icon = {
                                    Icon(
                                        imageVector = when (index) {
                                            0 -> if (selected) Icons.Filled.Memory else Icons.Outlined.Memory
                                            1 -> if (selected) Icons.Filled.Apps else Icons.Outlined.Apps
                                            else -> if (selected) Icons.Filled.Security else Icons.Outlined.Security
                                        },
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = cs.primary,
                                    selectedTextColor = cs.primary,
                                    indicatorColor = cs.primaryContainer,
                                    unselectedIconColor = cs.onSurfaceVariant,
                                    unselectedTextColor = cs.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(
                                    when (index) {
                                        0 -> "nav_rail_quantum"
                                        1 -> "nav_rail_launcher"
                                        else -> "nav_rail_sandbox"
                                    }
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        0 -> QuantumEngineScreen(
                            uiState = uiState,
                            onSelectStateCount = viewModel::setStateCount,
                            onToggleGate = viewModel::toggleGate,
                            onPhaseChange = viewModel::setPhaseRadians,
                            onRunQuantumEngine = viewModel::runQuantumStressEngine,
                            onCancelQuantumEngine = viewModel::cancelQuantumStressEngine
                        )

                        1 -> AppLauncherScreen(
                            uiState = uiState,
                            onPickExternalApk = {
                                apkPickerLauncher.launch(
                                    arrayOf(
                                        "application/vnd.android.package-archive",
                                        "application/octet-stream"
                                    )
                                )
                            },
                            onInstallStagedApk = { staged ->
                                if (!viewModel.appSandboxManager.canRequestPackageInstalls()) {
                                    viewModel.setNeedsUnknownSourcesPrompt(true)
                                } else {
                                    val intent = viewModel.appSandboxManager.createApkInstallIntent(staged.stagedFilePath)
                                    if (intent != null) {
                                        runCatching { context.startActivity(intent) }
                                            .onFailure {
                                                viewModel.showStatusMessage("Installer error: ${it.localizedMessage}")
                                            }
                                    } else {
                                        viewModel.showStatusMessage("Staged APK file not found")
                                    }
                                }
                            },
                            onClearStagedApk = viewModel::clearStagedApk,
                            onSearchQueryChange = viewModel::updateAppSearchQuery,
                            onFilterModeChange = viewModel::setAppFilterMode,
                            onRefreshApps = viewModel::refreshInstalledApps,
                            onLaunchAndBenchmark = viewModel::launchAndBenchmarkApp,
                            onOpenUnknownSourcesSettings = {
                                viewModel.setNeedsUnknownSourcesPrompt(false)
                                runCatching {
                                    context.startActivity(
                                        viewModel.appSandboxManager.createUnknownSourcesSettingsIntent()
                                    )
                                }
                            },
                            onDismissUnknownSourcesPrompt = {
                                viewModel.setNeedsUnknownSourcesPrompt(false)
                            }
                        )

                        else -> AppSandboxScreen(
                            uiState = uiState,
                            onSearchQueryChange = viewModel::updateSandboxSearchQuery,
                            onFilterModeChange = viewModel::setSandboxFilterMode,
                            onApplyPreset = viewModel::applySandboxPreset,
                            onUpdateRule = viewModel::updateSandboxRule,
                            onResetAllPolicies = viewModel::resetAllSandboxPolicies,
                            onRefreshPackages = viewModel::refreshInstalledApps,
                            onOpenSystemAppSettings = { pkg ->
                                runCatching {
                                    context.startActivity(
                                        viewModel.appSandboxManager.createAppDetailsSettingsIntent(pkg)
                                    )
                                }.onFailure {
                                    viewModel.showStatusMessage("Unable to open settings for $pkg")
                                }
                            },
                            onLaunchProfiled = viewModel::launchAndBenchmarkApp
                        )
                    }
                }
            }
        }
    }
}
