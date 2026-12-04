package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.sandbox.AuditedPermission
import com.example.sandbox.PackageRiskLevel
import com.example.sandbox.PackageSecurityReport
import com.example.sandbox.PermissionAuditStatus
import com.example.sandbox.PermissionCategory
import com.example.sandbox.SandboxRestrictionPolicy
import com.example.sandbox.SecurityReportFilter
import com.example.ui.components.SegmentedTelemetryBar
import com.example.ui.theme.LocalQuantumColors
import java.util.Locale

@Composable
internal fun SecurityReportOverviewCard(
    reports: List<PackageSecurityReport>
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalQuantumColors.current

    val totalRestricted = remember(reports) { reports.sumOf { it.restrictedCount } }
    val totalExposed = remember(reports) { reports.sumOf { it.exposedGrantedCount } }
    val totalOsDenied = remember(reports) { reports.sumOf { it.osDeniedCount } }
    val totalPerms = (totalRestricted + totalExposed + totalOsDenied).coerceAtLeast(1)
    val coveragePct = (((totalRestricted + totalOsDenied).toFloat() / totalPerms.toFloat()) * 100f).toInt()

    CyberPanelCard {
        SectionHeader(
            icon = Icons.Filled.GppGood,
            title = stringResource(R.string.report_overview_title),
            trailingBadge = "$coveragePct% COVERED",
            accent = ext.emerald
        )
        Spacer(modifier = Modifier.height(12.dp))

        PermissionAuditBreakdownBar(
            restricted = totalRestricted,
            osDenied = totalOsDenied,
            exposed = totalExposed
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LegendDot(stringResource(R.string.report_legend_restricted), ext.emerald)
            LegendDot(stringResource(R.string.report_legend_denied), cs.secondary)
            LegendDot(stringResource(R.string.report_legend_exposed), ext.crimson)
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricTile(
                label = stringResource(R.string.report_metric_restricted),
                value = "$totalRestricted",
                accent = ext.emerald,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = stringResource(R.string.report_metric_exposed),
                value = "$totalExposed",
                accent = if (totalExposed > 0) ext.crimson else ext.emerald,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = stringResource(R.string.report_metric_os_denied),
                value = "$totalOsDenied",
                accent = cs.secondary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PermissionAuditBreakdownBar(
    restricted: Int,
    osDenied: Int,
    exposed: Int
) {
    val ext = LocalQuantumColors.current
    val cs = MaterialTheme.colorScheme
    val total = (restricted + osDenied + exposed).coerceAtLeast(1).toFloat()
    val rFrac = restricted / total
    val dFrac = osDenied / total
    val eFrac = exposed / total

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(12.dp)
            .clip(RoundedCornerShape(6.dp))
    ) {
        val w = size.width
        val h = size.height
        val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())

        drawRoundRect(
            color = cs.surfaceContainerHighest,
            size = Size(w, h),
            cornerRadius = radius
        )

        var cursorX = 0f
        if (rFrac > 0f) {
            val segW = w * rFrac
            drawRect(color = ext.emerald, topLeft = Offset(cursorX, 0f), size = Size(segW, h))
            cursorX += segW
        }
        if (dFrac > 0f) {
            val segW = w * dFrac
            drawRect(color = cs.secondary, topLeft = Offset(cursorX, 0f), size = Size(segW, h))
            cursorX += segW
        }
        if (eFrac > 0f) {
            val segW = (w - cursorX).coerceAtLeast(0f)
            drawRect(color = ext.crimson, topLeft = Offset(cursorX, 0f), size = Size(segW, h))
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun SecurityReportFilterBar(
    selectedFilter: SecurityReportFilter,
    totalCount: Int,
    restrictedAppsCount: Int,
    exposedAppsCount: Int,
    onSelectFilter: (SecurityReportFilter) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            FilterChip(
                selected = selectedFilter == SecurityReportFilter.ALL,
                onClick = { onSelectFilter(SecurityReportFilter.ALL) },
                label = {
                    Text(
                        "${stringResource(R.string.report_filter_all)} ($totalCount)",
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = cs.primaryContainer,
                    selectedLabelColor = cs.primary,
                    containerColor = cs.surface,
                    labelColor = cs.onSurfaceVariant
                ),
                modifier = Modifier.testTag("report_filter_all")
            )
        }
        item {
            FilterChip(
                selected = selectedFilter == SecurityReportFilter.RESTRICTED_ONLY,
                onClick = { onSelectFilter(SecurityReportFilter.RESTRICTED_ONLY) },
                label = {
                    Text(
                        "${stringResource(R.string.report_filter_restricted)} ($restrictedAppsCount)",
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = cs.primaryContainer,
                    selectedLabelColor = cs.primary,
                    containerColor = cs.surface,
                    labelColor = cs.onSurfaceVariant
                ),
                modifier = Modifier.testTag("report_filter_restricted")
            )
        }
        item {
            FilterChip(
                selected = selectedFilter == SecurityReportFilter.EXPOSED_ONLY,
                onClick = { onSelectFilter(SecurityReportFilter.EXPOSED_ONLY) },
                label = {
                    Text(
                        "${stringResource(R.string.report_filter_exposed)} ($exposedAppsCount)",
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = cs.primaryContainer,
                    selectedLabelColor = cs.primary,
                    containerColor = cs.surface,
                    labelColor = cs.onSurfaceVariant
                ),
                modifier = Modifier.testTag("report_filter_exposed")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PackageSecurityReportCard(
    report: PackageSecurityReport,
    onToggleCategoryRestriction: (PermissionCategory) -> Unit,
    onLockAllExposedForPackage: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalQuantumColors.current
    var showAllPermissions by remember(report.packageName) { mutableStateOf(false) }

    val riskColor = when (report.riskLevel) {
        PackageRiskLevel.SECURED -> ext.emerald
        PackageRiskLevel.MODERATE -> ext.amber
        PackageRiskLevel.EXPOSED -> ext.crimson
    }

    val hasLockableExposed = remember(report.auditedPermissions) {
        report.auditedPermissions.any {
            it.status == PermissionAuditStatus.GRANTED_EXPOSED && it.category != PermissionCategory.GENERAL
        }
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, riskColor.copy(alpha = 0.45f)),
        colors = CardDefaults.cardColors(containerColor = cs.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("security_report_card_${report.packageName}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = report.appName,
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = report.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(text = report.riskLevel.label, accent = riskColor)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${report.restrictedCount} restricted • ${report.exposedGrantedCount} exposed • ${report.osDeniedCount} denied",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant
                )
                Text(
                    text = "${(report.coverageFraction * 100f).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = riskColor
                )
            }

            SegmentedTelemetryBar(
                fraction = report.coverageFraction,
                activeColor = riskColor,
                segments = 16,
                barHeight = 6.dp
            )

            if (report.auditedPermissions.isEmpty()) {
                Text(
                    text = stringResource(R.string.report_no_permissions),
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.mutedText
                )
            } else {
                val visiblePerms = if (showAllPermissions) {
                    report.auditedPermissions
                } else {
                    report.auditedPermissions.take(8)
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    visiblePerms.forEach { perm ->
                        PermissionAuditChip(
                            permission = perm,
                            onClick = {
                                if (perm.category != PermissionCategory.GENERAL) {
                                    onToggleCategoryRestriction(perm.category)
                                }
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (report.auditedPermissions.size > 8) {
                        TextButton(
                            onClick = { showAllPermissions = !showAllPermissions },
                            modifier = Modifier.testTag("report_toggle_more_${report.packageName}")
                        ) {
                            Text(
                                text = if (showAllPermissions) {
                                    stringResource(R.string.report_show_less)
                                } else {
                                    stringResource(R.string.report_show_more, report.auditedPermissions.size)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.primary
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    if (hasLockableExposed) {
                        FilledTonalButton(
                            onClick = onLockAllExposedForPackage,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = ext.crimsonContainer,
                                contentColor = ext.crimson
                            ),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("report_lock_exposed_${report.packageName}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.report_lock_all_exposed),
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
private fun PermissionAuditChip(
    permission: AuditedPermission,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalQuantumColors.current

    val (accent, icon) = when (permission.status) {
        PermissionAuditStatus.RESTRICTED_BY_SANDBOX -> ext.emerald to Icons.Filled.Lock
        PermissionAuditStatus.GRANTED_EXPOSED -> {
            val c = if (permission.category == PermissionCategory.GENERAL) ext.amber else ext.crimson
            c to Icons.Filled.WarningAmber
        }
        PermissionAuditStatus.OS_DENIED -> cs.secondary to Icons.Filled.Block
    }

    val actionable = permission.category != PermissionCategory.GENERAL

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = if (actionable) {
            Modifier.clickable(onClick = onClick)
        } else {
            Modifier
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = permission.status.name.lowercase(Locale.US),
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "[${permission.category.tag}] ${permission.shortName}",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
