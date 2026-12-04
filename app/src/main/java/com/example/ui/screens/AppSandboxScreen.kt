package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPasteOff
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SensorsOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.InstalledAppInfo
import com.example.sandbox.PermissionCategory
import com.example.sandbox.SandboxEnvironmentStatus
import com.example.sandbox.SandboxFilterMode
import com.example.sandbox.SandboxPreset
import com.example.sandbox.SandboxRestrictionPolicy
import com.example.sandbox.SandboxSecurityAuditor
import com.example.sandbox.SandboxViewMode
import com.example.sandbox.SecurityReportFilter
import com.example.ui.QuantumDashboardUiState
import com.example.ui.components.SegmentedTelemetryBar
import com.example.ui.theme.LocalQuantumColors
import java.util.Locale

@Composable
fun AppSandboxScreen(
    uiState: QuantumDashboardUiState,
    onSearchQueryChange: (String) -> Unit,
    onFilterModeChange: (SandboxFilterMode) -> Unit,
    onApplyPreset: (packageName: String, preset: SandboxPreset) -> Unit,
    onUpdateRule: (packageName: String, (SandboxRestrictionPolicy) -> SandboxRestrictionPolicy) -> Unit,
    onResetAllPolicies: () -> Unit,
    onRefreshPackages: () -> Unit,
    onOpenSystemAppSettings: (packageName: String) -> Unit,
    onLaunchProfiled: (appName: String, packageName: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalQuantumColors.current
    var expandedPackage by rememberSaveable { mutableStateOf<String?>(null) }
    var viewMode by rememberSaveable { mutableStateOf(SandboxViewMode.PROFILES) }
    var reportFilter by rememberSaveable { mutableStateOf(SecurityReportFilter.ALL) }

    val restrictedCount = remember(uiState.sandboxPolicies) {
        uiState.sandboxPolicies.values.count { it.isRestricted }
    }
    val strictCount = remember(uiState.sandboxPolicies) {
        uiState.sandboxPolicies.values.count { it.resolvedPreset == SandboxPreset.STRICT }
    }
    val totalActiveRules = remember(uiState.sandboxPolicies) {
        uiState.sandboxPolicies.values.sumOf { it.activeRuleCount }
    }

    val allSecurityReports = remember(uiState.installedApps, uiState.sandboxPolicies) {
        uiState.installedApps.map { app ->
            val policy = uiState.sandboxPolicies[app.packageName]
                ?: SandboxRestrictionPolicy.UNRESTRICTED_POLICY
            SandboxSecurityAuditor.evaluate(app, policy)
        }
    }

    val filteredReports = remember(allSecurityReports, uiState.sandboxSearchQuery, reportFilter) {
        val query = uiState.sandboxSearchQuery.trim().lowercase(Locale.US)
        allSecurityReports.filter { report ->
            val filterMatches = when (reportFilter) {
                SecurityReportFilter.ALL -> true
                SecurityReportFilter.RESTRICTED_ONLY -> report.restrictedCount > 0
                SecurityReportFilter.EXPOSED_ONLY -> report.exposedGrantedCount > 0
            }
            val queryMatches = query.isEmpty() ||
                report.appName.lowercase(Locale.US).contains(query) ||
                report.packageName.lowercase(Locale.US).contains(query)
            filterMatches && queryMatches
        }
    }

    val filteredPackages = remember(
        uiState.installedApps,
        uiState.sandboxPolicies,
        uiState.sandboxSearchQuery,
        uiState.sandboxFilterMode
    ) {
        val query = uiState.sandboxSearchQuery.trim().lowercase(Locale.US)
        uiState.installedApps.filter { app ->
            val policy = uiState.sandboxPolicies[app.packageName]
                ?: SandboxRestrictionPolicy.UNRESTRICTED_POLICY
            val modeMatches = when (uiState.sandboxFilterMode) {
                SandboxFilterMode.ALL -> true
                SandboxFilterMode.SANDBOXED -> policy.isRestricted
                SandboxFilterMode.STRICT -> policy.resolvedPreset == SandboxPreset.STRICT
                SandboxFilterMode.UNRESTRICTED -> !policy.isRestricted
            }
            val queryMatches = query.isEmpty() ||
                app.appName.lowercase(Locale.US).contains(query) ||
                app.packageName.lowercase(Locale.US).contains(query)
            modeMatches && queryMatches
        }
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
            item(key = "sandbox_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.sandbox_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = cs.onBackground
                        )
                        Text(
                            text = stringResource(R.string.sandbox_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary
                        )
                    }
                    IconButton(
                        onClick = onRefreshPackages,
                        modifier = Modifier.testTag("sandbox_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.refresh_apps_cd),
                            tint = cs.primary
                        )
                    }
                }
            }

            item(key = "sandbox_mode_switcher") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = viewMode == SandboxViewMode.PROFILES,
                        onClick = { viewMode = SandboxViewMode.PROFILES },
                        label = {
                            Text(
                                text = stringResource(R.string.sandbox_tab_profiles),
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = cs.primaryContainer,
                            selectedLabelColor = cs.primary,
                            containerColor = cs.surface,
                            labelColor = cs.onSurfaceVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sandbox_mode_profiles")
                    )
                    FilterChip(
                        selected = viewMode == SandboxViewMode.SECURITY_REPORT,
                        onClick = { viewMode = SandboxViewMode.SECURITY_REPORT },
                        label = {
                            Text(
                                text = stringResource(R.string.sandbox_tab_security_report),
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = cs.secondaryContainer,
                            selectedLabelColor = cs.onSecondaryContainer,
                            containerColor = cs.surface,
                            labelColor = cs.onSurfaceVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sandbox_mode_security_report")
                    )
                }
            }

            if (viewMode == SandboxViewMode.PROFILES) {
                item(key = "sandbox_overview") {
                    SandboxOverviewCard(
                        environment = uiState.sandboxEnvironment,
                        totalPackages = uiState.installedApps.size,
                        restrictedPackages = restrictedCount,
                        totalActiveRules = totalActiveRules,
                        onResetAll = onResetAllPolicies
                    )
                }
            } else {
                item(key = "security_report_overview") {
                    SecurityReportOverviewCard(reports = allSecurityReports)
                }
            }

            item(key = "sandbox_search_filter") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = uiState.sandboxSearchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.sandbox_search_hint),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = null, tint = cs.primary)
                        },
                        trailingIcon = {
                            if (uiState.sandboxSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.clear_staged_apk)
                                    )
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
                            .testTag("sandbox_search_input")
                    )

                    if (viewMode == SandboxViewMode.PROFILES) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                SandboxFilterChip(
                                    label = "${stringResource(R.string.sandbox_filter_all)} (${uiState.installedApps.size})",
                                    selected = uiState.sandboxFilterMode == SandboxFilterMode.ALL,
                                    onClick = { onFilterModeChange(SandboxFilterMode.ALL) },
                                    tag = "sandbox_filter_all"
                                )
                            }
                            item {
                                SandboxFilterChip(
                                    label = "${stringResource(R.string.sandbox_filter_sandboxed)} ($restrictedCount)",
                                    selected = uiState.sandboxFilterMode == SandboxFilterMode.SANDBOXED,
                                    onClick = { onFilterModeChange(SandboxFilterMode.SANDBOXED) },
                                    tag = "sandbox_filter_sandboxed"
                                )
                            }
                            item {
                                SandboxFilterChip(
                                    label = "${stringResource(R.string.sandbox_filter_strict)} ($strictCount)",
                                    selected = uiState.sandboxFilterMode == SandboxFilterMode.STRICT,
                                    onClick = { onFilterModeChange(SandboxFilterMode.STRICT) },
                                    tag = "sandbox_filter_strict"
                                )
                            }
                            item {
                                SandboxFilterChip(
                                    label = stringResource(R.string.sandbox_filter_unrestricted),
                                    selected = uiState.sandboxFilterMode == SandboxFilterMode.UNRESTRICTED,
                                    onClick = { onFilterModeChange(SandboxFilterMode.UNRESTRICTED) },
                                    tag = "sandbox_filter_unrestricted"
                                )
                            }
                        }
                    } else {
                        SecurityReportFilterBar(
                            selectedFilter = reportFilter,
                            totalCount = allSecurityReports.size,
                            restrictedAppsCount = allSecurityReports.count { it.restrictedCount > 0 },
                            exposedAppsCount = allSecurityReports.count { it.exposedGrantedCount > 0 },
                            onSelectFilter = { reportFilter = it }
                        )
                    }
                }
            }

            if (uiState.isLoadingApps) {
                item(key = "sandbox_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = cs.primary)
                    }
                }
            } else if (viewMode == SandboxViewMode.PROFILES) {
                if (filteredPackages.isEmpty()) {
                    item(key = "sandbox_empty") {
                        CyberPanelCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = null,
                                    tint = cs.onSurfaceVariant,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = stringResource(R.string.sandbox_empty_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = cs.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.sandbox_empty_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = filteredPackages,
                        key = { "sandbox_${it.packageName}" }
                    ) { app ->
                        val policy = uiState.sandboxPolicies[app.packageName]
                            ?: SandboxRestrictionPolicy.UNRESTRICTED_POLICY
                        val isExpanded = expandedPackage == app.packageName

                        SandboxPackageCard(
                            app = app,
                            policy = policy,
                            expanded = isExpanded,
                            onToggleExpanded = {
                                expandedPackage = if (isExpanded) null else app.packageName
                            },
                            onApplyPreset = { preset -> onApplyPreset(app.packageName, preset) },
                            onUpdateRule = { transform -> onUpdateRule(app.packageName, transform) },
                            onOpenSystemAppSettings = { onOpenSystemAppSettings(app.packageName) },
                            onLaunchProfiled = { onLaunchProfiled(app.appName, app.packageName) }
                        )
                    }
                }
            } else {
                if (filteredReports.isEmpty()) {
                    item(key = "report_empty") {
                        CyberPanelCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = null,
                                    tint = cs.onSurfaceVariant,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = stringResource(R.string.sandbox_empty_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = cs.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.sandbox_empty_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = filteredReports,
                        key = { "report_${it.packageName}" }
                    ) { report ->
                        PackageSecurityReportCard(
                            report = report,
                            onToggleCategoryRestriction = { category ->
                                onUpdateRule(report.packageName) { p ->
                                    when (category) {
                                        PermissionCategory.NETWORK -> p.copy(networkIsolated = !p.networkIsolated)
                                        PermissionCategory.BACKGROUND -> p.copy(backgroundRestricted = !p.backgroundRestricted)
                                        PermissionCategory.SENSORS -> p.copy(sensorsBlocked = !p.sensorsBlocked)
                                        PermissionCategory.CLIPBOARD_IPC -> p.copy(clipboardProtected = !p.clipboardProtected)
                                        PermissionCategory.GENERAL -> p
                                    }
                                }
                            },
                            onLockAllExposedForPackage = {
                                onUpdateRule(report.packageName) { p ->
                                    val cats = report.auditedPermissions
                                        .filter { it.status == com.example.sandbox.PermissionAuditStatus.GRANTED_EXPOSED }
                                        .map { it.category }
                                        .toSet()
                                    p.copy(
                                        networkIsolated = p.networkIsolated || (PermissionCategory.NETWORK in cats),
                                        backgroundRestricted = p.backgroundRestricted || (PermissionCategory.BACKGROUND in cats),
                                        sensorsBlocked = p.sensorsBlocked || (PermissionCategory.SENSORS in cats),
                                        clipboardProtected = p.clipboardProtected || (PermissionCategory.CLIPBOARD_IPC in cats)
                                    )
                                }
                            }
                        )
                    }
                }
            }

            item(key = "sandbox_bottom_spacer") {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun SandboxOverviewCard(
    environment: SandboxEnvironmentStatus,
    totalPackages: Int,
    restrictedPackages: Int,
    totalActiveRules: Int,
    onResetAll: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalQuantumColors.current
    val postureAccent = if (environment.isDeviceOwner || environment.isProfileOwner) {
        ext.emerald
    } else {
        cs.primary
    }

    CyberPanelCard {
        SectionHeader(
            icon = Icons.Filled.AdminPanelSettings,
            title = "API ${environment.androidApiLevel} Sandbox Foundation",
            trailingBadge = environment.postureLabel,
            accent = postureAccent
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricTile(
                label = stringResource(R.string.sandbox_managed_packages),
                value = "$totalPackages",
                accent = cs.onSurface,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = stringResource(R.string.sandbox_restricted_packages),
                value = "$restrictedPackages",
                accent = if (restrictedPackages > 0) ext.amber else cs.primary,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = stringResource(R.string.sandbox_active_rules),
                value = "$totalActiveRules",
                accent = if (totalActiveRules > 0) cs.secondary else cs.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        }

        if (restrictedPackages > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onResetAll,
                    modifier = Modifier.testTag("sandbox_reset_all_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = null,
                        tint = ext.crimson,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.sandbox_reset_all),
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.crimson
                    )
                }
            }
        }
    }
}

@Composable
private fun SandboxFilterChip(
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
private fun SandboxPackageCard(
    app: InstalledAppInfo,
    policy: SandboxRestrictionPolicy,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onApplyPreset: (SandboxPreset) -> Unit,
    onUpdateRule: ((SandboxRestrictionPolicy) -> SandboxRestrictionPolicy) -> Unit,
    onOpenSystemAppSettings: () -> Unit,
    onLaunchProfiled: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalQuantumColors.current
    val preset = policy.resolvedPreset
    val presetColor = when (preset) {
        SandboxPreset.UNRESTRICTED -> cs.onSurfaceVariant
        SandboxPreset.BALANCED -> ext.amber
        SandboxPreset.STRICT -> ext.crimson
        SandboxPreset.CUSTOM -> cs.secondary
    }

    val iconBitmap = remember(app.packageName) {
        app.icon?.toSandboxBitmap(96)
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = 1.dp,
            color = if (policy.isRestricted) presetColor.copy(alpha = 0.55f) else ext.border.copy(alpha = 0.75f)
        ),
        colors = CardDefaults.cardColors(containerColor = cs.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sandbox_pkg_card_${app.packageName}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpanded)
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
                    verticalArrangement = Arrangement.spacedBy(3.dp)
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
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "UID ${app.uid} • API ${app.targetSdk}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.mutedText
                        )
                        StatusPill(
                            text = preset.label.uppercase(Locale.US),
                            accent = presetColor
                        )
                    }
                }

                IconButton(
                    onClick = onToggleExpanded,
                    modifier = Modifier.testTag("sandbox_expand_${app.packageName}")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = stringResource(R.string.sandbox_expand_cd),
                        tint = cs.primary
                    )
                }
            }

            if (policy.isRestricted && !expanded) {
                Box(modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp)) {
                    SegmentedTelemetryBar(
                        fraction = policy.isolationScorePercent / 100f,
                        activeColor = presetColor,
                        segments = 15,
                        barHeight = 5.dp
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cs.background.copy(alpha = 0.52f))
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = ext.border.copy(alpha = 0.65f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.sandbox_preset_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant
                        )
                        Text(
                            text = "${policy.isolationScorePercent}% Isolation (${policy.activeRuleCount}/5)",
                            style = MaterialTheme.typography.labelMedium,
                            color = presetColor
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            SandboxPreset.UNRESTRICTED,
                            SandboxPreset.BALANCED,
                            SandboxPreset.STRICT
                        ).forEach { option ->
                            val selected = preset == option
                            FilterChip(
                                selected = selected,
                                onClick = { onApplyPreset(option) },
                                label = {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = when (option) {
                                        SandboxPreset.STRICT -> ext.crimsonContainer
                                        SandboxPreset.BALANCED -> ext.amber.copy(alpha = 0.2f)
                                        else -> cs.primaryContainer
                                    },
                                    selectedLabelColor = when (option) {
                                        SandboxPreset.STRICT -> ext.crimson
                                        SandboxPreset.BALANCED -> ext.amber
                                        else -> cs.primary
                                    },
                                    containerColor = cs.surface,
                                    labelColor = cs.onSurfaceVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sandbox_preset_${option.name.lowercase(Locale.US)}_${app.packageName}")
                            )
                        }
                    }

                    RestrictionToggleRow(
                        icon = Icons.Filled.WifiOff,
                        title = stringResource(R.string.sandbox_rule_network_title),
                        description = stringResource(R.string.sandbox_rule_network_desc),
                        checked = policy.networkIsolated,
                        accent = ext.crimson,
                        tag = "rule_network_${app.packageName}",
                        onCheckedChange = { checked ->
                            onUpdateRule { it.copy(networkIsolated = checked) }
                        }
                    )

                    RestrictionToggleRow(
                        icon = Icons.Filled.BatterySaver,
                        title = stringResource(R.string.sandbox_rule_background_title),
                        description = stringResource(R.string.sandbox_rule_background_desc),
                        checked = policy.backgroundRestricted,
                        accent = ext.amber,
                        tag = "rule_background_${app.packageName}",
                        onCheckedChange = { checked ->
                            onUpdateRule { it.copy(backgroundRestricted = checked) }
                        }
                    )

                    RestrictionToggleRow(
                        icon = Icons.Filled.SensorsOff,
                        title = stringResource(R.string.sandbox_rule_sensors_title),
                        description = stringResource(R.string.sandbox_rule_sensors_desc),
                        checked = policy.sensorsBlocked,
                        accent = ext.crimson,
                        tag = "rule_sensors_${app.packageName}",
                        onCheckedChange = { checked ->
                            onUpdateRule { it.copy(sensorsBlocked = checked) }
                        }
                    )

                    RestrictionToggleRow(
                        icon = Icons.Filled.ContentPasteOff,
                        title = stringResource(R.string.sandbox_rule_clipboard_title),
                        description = stringResource(R.string.sandbox_rule_clipboard_desc),
                        checked = policy.clipboardProtected,
                        accent = cs.secondary,
                        tag = "rule_clipboard_${app.packageName}",
                        onCheckedChange = { checked ->
                            onUpdateRule { it.copy(clipboardProtected = checked) }
                        }
                    )

                    RestrictionToggleRow(
                        icon = Icons.Filled.MonitorHeart,
                        title = stringResource(R.string.sandbox_rule_telemetry_title),
                        description = stringResource(R.string.sandbox_rule_telemetry_desc),
                        checked = policy.telemetryAuditEnabled,
                        accent = cs.primary,
                        tag = "rule_telemetry_${app.packageName}",
                        onCheckedChange = { checked ->
                            onUpdateRule { it.copy(telemetryAuditEnabled = checked) }
                        }
                    )

                    HorizontalDivider(color = ext.border.copy(alpha = 0.55f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenSystemAppSettings,
                            border = BorderStroke(1.dp, ext.border),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("sandbox_settings_${app.packageName}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = null,
                                tint = cs.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.sandbox_open_system_settings),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurface
                            )
                        }

                        FilledTonalButton(
                            onClick = onLaunchProfiled,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = cs.primaryContainer,
                                contentColor = cs.primary
                            ),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("sandbox_launch_${app.packageName}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RocketLaunch,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.sandbox_launch_profiled),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RestrictionToggleRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    accent: Color,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) accent else cs.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (checked) cs.onSurface else cs.onSurfaceVariant
            )
            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = LocalQuantumColors.current.mutedText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = cs.background,
                checkedTrackColor = accent,
                uncheckedThumbColor = cs.onSurfaceVariant,
                uncheckedTrackColor = cs.surfaceContainerHighest
            ),
            modifier = Modifier.testTag(tag)
        )
    }
}

private fun Drawable.toSandboxBitmap(targetPx: Int): Bitmap? = runCatching {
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
