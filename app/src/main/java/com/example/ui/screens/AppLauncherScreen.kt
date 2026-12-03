package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.ExternalApkInfo
import com.example.engine.InstalledAppInfo
import com.example.engine.LaunchBenchmarkRecord
import com.example.ui.AppFilterMode
import com.example.ui.QuantumDashboardUiState
import com.example.ui.theme.LocalQuantumColors
import java.util.Locale

@Composable
fun AppLauncherScreen(
    uiState: QuantumDashboardUiState,
    onPickExternalApk: () -> Unit,
    onInstallStagedApk: (ExternalApkInfo) -> Unit,
    onClearStagedApk: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onFilterModeChange: (AppFilterMode) -> Unit,
    onRefreshApps: () -> Unit,
    onLaunchAndBenchmark: (appName: String, packageName: String) -> Unit,
    onOpenUnknownSourcesSettings: () -> Unit,
    onDismissUnknownSourcesPrompt: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalQuantumColors.current

    val filteredApps = remember(uiState.installedApps, uiState.appSearchQuery, uiState.appFilterMode) {
        val query = uiState.appSearchQuery.trim().lowercase(Locale.US)
        uiState.installedApps.filter { app ->
            val modeMatches = when (uiState.appFilterMode) {
                AppFilterMode.ALL -> true
                AppFilterMode.USER -> !app.isSystemApp
                AppFilterMode.SYSTEM -> app.isSystemApp
            }
            val queryMatches = query.isEmpty() ||
                app.appName.lowercase(Locale.US).contains(query) ||
                app.packageName.lowercase(Locale.US).contains(query)
            modeMatches && queryMatches
        }
    }

    if (uiState.needsUnknownSourcesPrompt) {
        AlertDialog(
            onDismissRequest = onDismissUnknownSourcesPrompt,
            containerColor = cs.surface,
            titleContentColor = cs.onSurface,
            textContentColor = cs.onSurfaceVariant,
            title = { Text(stringResource(R.string.install_apk_button)) },
            text = { Text(stringResource(R.string.unknown_sources_prompt)) },
            confirmButton = {
                TextButton(onClick = onOpenUnknownSourcesSettings) {
                    Text(stringResource(R.string.open_install_settings), color = cs.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissUnknownSourcesPrompt) {
                    Text(stringResource(R.string.dismiss), color = cs.onSurfaceVariant)
                }
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "launcher_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.launcher_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = cs.onBackground
                        )
                        Text(
                            text = stringResource(R.string.launcher_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary
                        )
                    }
                    IconButton(
                        onClick = onRefreshApps,
                        modifier = Modifier.testTag("refresh_apps_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.refresh_apps_cd),
                            tint = cs.primary
                        )
                    }
                }
            }

            item(key = "external_apk_card") {
                ExternalApkSandboxCard(
                    stagedApk = uiState.stagedExternalApk,
                    isStaging = uiState.isStagingApk,
                    onPickExternalApk = onPickExternalApk,
                    onInstallStagedApk = onInstallStagedApk,
                    onLaunchInstalledApk = { pkg, label -> onLaunchAndBenchmark(label, pkg) },
                    onClearStagedApk = onClearStagedApk
                )
            }

            item(key = "latest_benchmark") {
                AnimatedVisibility(visible = uiState.latestLaunchBenchmark != null) {
                    uiState.latestLaunchBenchmark?.let { latest ->
                        LatestLaunchBenchmarkCard(record = latest)
                    }
                }
            }

            item(key = "search_and_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = uiState.appSearchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.search_apps_hint),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = null, tint = cs.primary)
                        },
                        trailingIcon = {
                            if (uiState.appSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear_staged_apk))
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = cs.primary,
                            unfocusedBorderColor = ext.border,
                            focusedContainerColor = cs.surface,
                            unfocusedContainerColor = cs.surface
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_apps_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val userCount = remember(uiState.installedApps) { uiState.installedApps.count { !it.isSystemApp } }
                        val sysCount = remember(uiState.installedApps) { uiState.installedApps.count { it.isSystemApp } }

                        AppFilterChip(
                            label = "${stringResource(R.string.filter_all)} (${uiState.installedApps.size})",
                            selected = uiState.appFilterMode == AppFilterMode.ALL,
                            onClick = { onFilterModeChange(AppFilterMode.ALL) },
                            tag = "filter_all"
                        )
                        AppFilterChip(
                            label = "${stringResource(R.string.filter_user)} ($userCount)",
                            selected = uiState.appFilterMode == AppFilterMode.USER,
                            onClick = { onFilterModeChange(AppFilterMode.USER) },
                            tag = "filter_user"
                        )
                        AppFilterChip(
                            label = "${stringResource(R.string.filter_system)} ($sysCount)",
                            selected = uiState.appFilterMode == AppFilterMode.SYSTEM,
                            onClick = { onFilterModeChange(AppFilterMode.SYSTEM) },
                            tag = "filter_system"
                        )
                    }
                }
            }

            if (uiState.isLoadingApps) {
                item(key = "loading_apps") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = cs.primary)
                    }
                }
            } else if (filteredApps.isEmpty()) {
                item(key = "empty_apps") {
                    CyberPanelCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Apps,
                                contentDescription = null,
                                tint = cs.onSurfaceVariant,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = stringResource(R.string.empty_apps_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = cs.onSurface
                            )
                            Text(
                                text = stringResource(R.string.empty_apps_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(
                    items = filteredApps,
                    key = { it.packageName }
                ) { app ->
                    InstalledAppRowCard(
                        app = app,
                        onLaunchAndBenchmark = {
                            onLaunchAndBenchmark(app.appName, app.packageName)
                        }
                    )
                }
            }

            item(key = "bottom_pad") {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun ExternalApkSandboxCard(
    stagedApk: ExternalApkInfo?,
    isStaging: Boolean,
    onPickExternalApk: () -> Unit,
    onInstallStagedApk: (ExternalApkInfo) -> Unit,
    onLaunchInstalledApk: (packageName: String, appLabel: String) -> Unit,
    onClearStagedApk: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalQuantumColors.current

    CyberPanelCard {
        SectionHeader(
            icon = Icons.Filled.InstallMobile,
            title = stringResource(R.string.pick_external_apk_button),
            trailingBadge = "SAF + FILEPROVIDER",
            accent = cs.secondary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.pick_external_apk_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = onPickExternalApk,
            enabled = !isStaging,
            colors = ButtonDefaults.buttonColors(
                containerColor = cs.secondary,
                contentColor = cs.onSecondary
            ),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("pick_external_apk_button")
        ) {
            if (isStaging) {
                CircularProgressIndicator(
                    color = cs.onSecondary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Icon(Icons.Filled.FileOpen, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.pick_external_apk_button),
                style = MaterialTheme.typography.labelLarge
            )
        }

        AnimatedVisibility(visible = stagedApk != null) {
            stagedApk?.let { apk ->
                Spacer(modifier = Modifier.height(14.dp))
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = cs.background.copy(alpha = 0.72f)),
                    border = BorderStroke(1.dp, cs.secondary.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = apk.appLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = cs.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = String.format(Locale.US, "%.2f MB", apk.fileSizeBytes / (1024.0 * 1024.0)),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.primary
                            )
                        }
                        Text(
                            text = "${apk.packageName ?: apk.fileName} • v${apk.versionName ?: "?"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onInstallStagedApk(apk) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = cs.primary,
                                    contentColor = cs.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("install_staged_apk_button")
                            ) {
                                Text(stringResource(R.string.install_apk_button))
                            }
                            if (apk.isAlreadyInstalled && apk.packageName != null) {
                                FilledTonalButton(
                                    onClick = { onLaunchInstalledApk(apk.packageName, apk.appLabel) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("launch_staged_apk_button")
                                ) {
                                    Text(stringResource(R.string.launch_installed_apk_button), color = ext.emerald)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onClearStagedApk,
                                    border = BorderStroke(1.dp, ext.border),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(stringResource(R.string.clear_staged_apk))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LatestLaunchBenchmarkCard(record: LaunchBenchmarkRecord) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalQuantumColors.current
    val deltaPrefix = if (record.ramDeltaMb >= 0) "+" else ""
    val deltaColor = if (record.ramDeltaMb > 120) ext.amber else ext.emerald

    CyberPanelCard {
        SectionHeader(
            icon = Icons.Filled.Timer,
            title = stringResource(R.string.benchmark_latest_title),
            trailingBadge = if (record.launchedViaJni) "JNI LAUNCH" else "INTENT LAUNCH",
            accent = ext.emerald
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "${record.appName} (${record.packageName})",
            style = MaterialTheme.typography.bodySmall,
            color = cs.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricTile(
                label = stringResource(R.string.benchmark_latency),
                value = "${record.launchLatencyMs} ms",
                accent = cs.primary,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = stringResource(R.string.benchmark_ram_delta),
                value = "$deltaPrefix${record.ramDeltaMb} MB",
                accent = deltaColor,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricTile(
                label = stringResource(R.string.benchmark_ram_before),
                value = "${record.ramBeforeMb} MB",
                accent = cs.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = stringResource(R.string.benchmark_ram_after),
                value = "${record.ramAfterMb} MB",
                accent = cs.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun AppFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val cs = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = cs.primaryContainer,
            selectedLabelColor = cs.primary,
            containerColor = cs.surface,
            labelColor = cs.onSurfaceVariant
        ),
        modifier = Modifier.testTag(tag)
    )
}

@Composable
private fun InstalledAppRowCard(
    app: InstalledAppInfo,
    onLaunchAndBenchmark: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalQuantumColors.current

    val iconBitmap = remember(app.packageName) {
        app.icon?.toSafeBitmap(96)
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, ext.border.copy(alpha = 0.75f)),
        colors = CardDefaults.cardColors(containerColor = cs.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap.asImageBitmap(),
                    contentDescription = app.appName,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(cs.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Android,
                        contentDescription = app.appName,
                        tint = cs.primary
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "v${app.versionName} • ${if (app.isSystemApp) "SYSTEM" else "USER"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (app.isSystemApp) cs.onSurfaceVariant else ext.emerald
                )
            }

            FilledTonalButton(
                onClick = onLaunchAndBenchmark,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = cs.primaryContainer,
                    contentColor = cs.primary
                ),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("launch_app_${app.packageName}")
            ) {
                Icon(
                    imageVector = Icons.Filled.RocketLaunch,
                    contentDescription = stringResource(R.string.launch_and_benchmark),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Launch",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

private fun Drawable.toSafeBitmap(targetPx: Int): Bitmap? = runCatching {
    if (this is BitmapDrawable && bitmap != null && !bitmap.isRecycled) {
        return bitmap
    }
    val w = intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(targetPx) ?: targetPx
    val h = intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(targetPx) ?: targetPx
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    setBounds(0, 0, canvas.width, canvas.height)
    draw(canvas)
    bmp
}.getOrNull()
