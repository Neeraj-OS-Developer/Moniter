package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.CpuCoreTelemetry
import com.example.engine.GpuTelemetry
import com.example.engine.MemoryTelemetry
import com.example.engine.QuantumBenchmarkResult
import com.example.engine.QuantumGateConfig
import com.example.engine.QuantumStatePreset
import com.example.engine.ThermalPowerTelemetry
import com.example.ui.QuantumDashboardUiState
import com.example.ui.components.FrameTimeSparkline
import com.example.ui.components.QuantumWavefunctionCanvas
import com.example.ui.components.SegmentedTelemetryBar
import com.example.ui.theme.LocalQuantumColors
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToLong

@Composable
fun QuantumEngineScreen(
    uiState: QuantumDashboardUiState,
    onSelectStateCount: (Long) -> Unit,
    onToggleGate: ((QuantumGateConfig) -> QuantumGateConfig) -> Unit,
    onPhaseChange: (Double) -> Unit,
    onRunQuantumEngine: () -> Unit,
    onCancelQuantumEngine: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "hero") {
                QuantumHeroHeaderCard(uiState = uiState)
            }

            item(key = "quantum_control") {
                QuantumStressControlCard(
                    uiState = uiState,
                    onSelectStateCount = onSelectStateCount,
                    onToggleGate = onToggleGate,
                    onPhaseChange = onPhaseChange,
                    onRunQuantumEngine = onRunQuantumEngine,
                    onCancelQuantumEngine = onCancelQuantumEngine
                )
            }

            item(key = "cpu_monitor") {
                CpuCoreMonitorCard(
                    cores = uiState.hardware.cores,
                    coreCount = uiState.hardware.coreCount,
                    aggregateLoad = uiState.hardware.aggregateCpuLoadPercent
                )
            }

            item(key = "ram_profiler") {
                RamProfilerCard(memory = uiState.hardware.memory)
            }

            item(key = "gpu_telemetry") {
                GpuTelemetryCard(gpu = uiState.hardware.gpu)
            }

            item(key = "thermal_power") {
                ThermalPowerCard(thermal = uiState.hardware.thermalPower)
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun QuantumHeroHeaderCard(uiState: QuantumDashboardUiState) {
    val ext = LocalQuantumColors.current
    val cs = MaterialTheme.colorScheme

    Card(
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, ext.border),
        colors = CardDefaults.cardColors(containerColor = cs.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_quantum_hero_banner_1796295369873),
                contentDescription = stringResource(R.string.hero_banner_cd),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                cs.background.copy(alpha = 0.55f),
                                cs.surface.copy(alpha = 0.94f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = if (uiState.isNativeRustLoaded) {
                            stringResource(R.string.backend_rust_jni)
                        } else {
                            stringResource(R.string.backend_jvm_multicore)
                        },
                        accent = if (uiState.isNativeRustLoaded) ext.emerald else cs.primary
                    )

                    StatusPill(
                        text = "${uiState.hardware.architectureAbi.uppercase(Locale.US)} • ${
                            String.format(Locale.US, "%.0f FPS", uiState.hardware.gpu.currentFps)
                        }",
                        accent = cs.secondary
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = cs.onBackground
                    )
                    Text(
                        text = stringResource(R.string.hero_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.primary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuantumStressControlCard(
    uiState: QuantumDashboardUiState,
    onSelectStateCount: (Long) -> Unit,
    onToggleGate: ((QuantumGateConfig) -> QuantumGateConfig) -> Unit,
    onPhaseChange: (Double) -> Unit,
    onRunQuantumEngine: () -> Unit,
    onCancelQuantumEngine: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalQuantumColors.current
    val millions = uiState.selectedStateCount / 1_000_000f

    CyberPanelCard {
        SectionHeader(
            icon = Icons.Filled.Science,
            title = stringResource(R.string.quantum_engine_title),
            trailingBadge = String.format(Locale.US, "%.0fM STATES", millions),
            accent = cs.primary
        )

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(cs.background.copy(alpha = 0.72f))
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            QuantumWavefunctionCanvas(
                gateConfig = uiState.gateConfig,
                isRunning = uiState.isQuantumRunning,
                probZero = uiState.lastBenchmarkResult?.meanProbZero ?: 0.5
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.quantum_qubit_load_label),
                style = MaterialTheme.typography.titleSmall,
                color = cs.onSurfaceVariant
            )
            Text(
                text = String.format(Locale.US, "%,d states", uiState.selectedStateCount),
                style = MaterialTheme.typography.titleSmall,
                color = cs.primary
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuantumStatePreset.entries.forEach { preset ->
                val selected = uiState.selectedStateCount == preset.states
                FilterChip(
                    selected = selected,
                    onClick = { onSelectStateCount(preset.states) },
                    enabled = !uiState.isQuantumRunning,
                    label = {
                        Text(
                            text = "${preset.label} Qubits",
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = cs.primaryContainer,
                        selectedLabelColor = cs.primary,
                        containerColor = cs.surfaceVariant,
                        labelColor = cs.onSurfaceVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("preset_${preset.label.lowercase(Locale.US)}")
                )
            }
        }

        Slider(
            value = millions,
            onValueChange = { value ->
                onSelectStateCount(value.roundToLong().coerceIn(1L, 50L) * 1_000_000L)
            },
            valueRange = 1f..50f,
            steps = 48,
            enabled = !uiState.isQuantumRunning,
            colors = SliderDefaults.colors(
                thumbColor = cs.primary,
                activeTrackColor = cs.primary,
                inactiveTrackColor = cs.surfaceContainerHighest
            ),
            modifier = Modifier.testTag("qubit_load_slider")
        )

        Text(
            text = stringResource(R.string.quantum_gates_label),
            style = MaterialTheme.typography.titleSmall,
            color = cs.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))

        val gateCfg = uiState.gateConfig
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GateChip("H Hadamard", gateCfg.hadamard, !uiState.isQuantumRunning, "gate_hadamard") {
                onToggleGate { it.copy(hadamard = !it.hadamard) }
            }
            GateChip("X Pauli-X", gateCfg.pauliX, !uiState.isQuantumRunning, "gate_pauli_x") {
                onToggleGate { it.copy(pauliX = !it.pauliX) }
            }
            GateChip("Y Pauli-Y", gateCfg.pauliY, !uiState.isQuantumRunning, "gate_pauli_y") {
                onToggleGate { it.copy(pauliY = !it.pauliY) }
            }
            GateChip("Z Pauli-Z", gateCfg.pauliZ, !uiState.isQuantumRunning, "gate_pauli_z") {
                onToggleGate { it.copy(pauliZ = !it.pauliZ) }
            }
            GateChip("Rφ Phase", gateCfg.phaseShift, !uiState.isQuantumRunning, "gate_phase") {
                onToggleGate { it.copy(phaseShift = !it.phaseShift) }
            }
            GateChip("CNOT Bell", gateCfg.entangleCnot, !uiState.isQuantumRunning, "gate_cnot") {
                onToggleGate { it.copy(entangleCnot = !it.entangleCnot) }
            }
        }

        if (gateCfg.phaseShift) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.quantum_phase_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurfaceVariant
                )
                Text(
                    text = String.format(Locale.US, "%.2f rad (%.0f°)", gateCfg.phaseRadians, Math.toDegrees(gateCfg.phaseRadians)),
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.secondary
                )
            }
            Slider(
                value = gateCfg.phaseRadians.toFloat(),
                onValueChange = { onPhaseChange(it.toDouble()) },
                valueRange = 0f..(2f * PI.toFloat()),
                enabled = !uiState.isQuantumRunning,
                colors = SliderDefaults.colors(
                    thumbColor = cs.secondary,
                    activeTrackColor = cs.secondary,
                    inactiveTrackColor = cs.surfaceContainerHighest
                ),
                modifier = Modifier.testTag("phase_angle_slider")
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (uiState.isQuantumRunning) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(
                        R.string.running_quantum_status,
                        uiState.hardware.coreCount,
                        (uiState.quantumProgress * 100).toInt()
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.emerald
                )
                LinearProgressIndicator(
                    progress = { uiState.quantumProgress.coerceIn(0f, 1f) },
                    color = ext.emerald,
                    trackColor = cs.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Button(
                    onClick = onCancelQuantumEngine,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.crimsonContainer,
                        contentColor = ext.crimson
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("cancel_quantum_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.cancel_quantum_button),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        } else {
            Button(
                onClick = onRunQuantumEngine,
                colors = ButtonDefaults.buttonColors(
                    containerColor = cs.primary,
                    contentColor = cs.onPrimary
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("run_quantum_button")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.run_quantum_button),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        uiState.benchmarkError?.let { errorMsg ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = errorMsg,
                style = MaterialTheme.typography.bodySmall,
                color = ext.crimson
            )
        }

        AnimatedVisibility(visible = uiState.lastBenchmarkResult != null) {
            uiState.lastBenchmarkResult?.let { result ->
                Column {
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = ext.border)
                    Spacer(modifier = Modifier.height(14.dp))
                    QuantumBenchmarkReadout(result = result)
                }
            }
        }
    }
}

@Composable
private fun GateChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = cs.secondaryContainer,
            selectedLabelColor = cs.onSecondaryContainer,
            containerColor = cs.background.copy(alpha = 0.6f),
            labelColor = cs.onSurfaceVariant
        ),
        modifier = Modifier.testTag(tag)
    )
}

@Composable
private fun QuantumBenchmarkReadout(result: QuantumBenchmarkResult) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalQuantumColors.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = result.backend,
                style = MaterialTheme.typography.labelSmall,
                color = ext.emerald,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = String.format(Locale.US, "%,d ops", result.totalQuantumOps),
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                label = stringResource(R.string.metric_exec_time),
                value = String.format(Locale.US, "%.1f ms", result.elapsedMs),
                accent = cs.primary,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = stringResource(R.string.metric_mqops),
                value = String.format(Locale.US, "%.2f MQOPS", result.mqops),
                accent = ext.emerald,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                label = stringResource(R.string.metric_prob_norm),
                value = String.format(Locale.US, "%.6f", result.meanProbabilityNorm),
                accent = cs.secondary,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = stringResource(R.string.metric_entanglement),
                value = String.format(Locale.US, "%.1f%%", result.entanglementFidelity * 100.0),
                accent = ext.amber,
                modifier = Modifier.weight(1f)
            )
        }

        // Born Probability Collapse Bar |0⟩ vs |1⟩
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${stringResource(R.string.metric_collapse_zero)}: ${
                        String.format(Locale.US, "%.2f%%", result.meanProbZero * 100.0)
                    }",
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary
                )
                Text(
                    text = "${stringResource(R.string.metric_collapse_one)}: ${
                        String.format(Locale.US, "%.2f%%", result.meanProbOne * 100.0)
                    }",
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.secondary
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(cs.secondary)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(result.meanProbZero.toFloat().coerceIn(0.05f, 0.95f))
                        .height(10.dp)
                        .background(cs.primary)
                )
            }
        }
    }
}

@Composable
private fun CpuCoreMonitorCard(
    cores: List<CpuCoreTelemetry>,
    coreCount: Int,
    aggregateLoad: Float
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalQuantumColors.current

    CyberPanelCard {
        SectionHeader(
            icon = Icons.Filled.DeveloperBoard,
            title = stringResource(R.string.section_cpu_monitor),
            trailingBadge = "${stringResource(R.string.cpu_cores_badge, coreCount)} • ${aggregateLoad.toInt()}%",
            accent = cs.primary
        )
        Spacer(modifier = Modifier.height(12.dp))

        val rows = cores.chunked(2)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { core ->
                        val barColor = when {
                            core.loadPercent >= 85f -> ext.crimson
                            core.loadPercent >= 55f -> ext.amber
                            else -> cs.primary
                        }
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = cs.background.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, ext.border.copy(alpha = 0.7f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "CPU ${core.coreId}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = cs.onSurface
                                    )
                                    Text(
                                        text = "${core.loadPercent.toInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = barColor
                                    )
                                }
                                SegmentedTelemetryBar(
                                    fraction = core.loadPercent / 100f,
                                    activeColor = barColor,
                                    segments = 10,
                                    barHeight = 7.dp
                                )
                                Text(
                                    text = if (core.currentFreqMhz > 0) {
                                        if (core.maxFreqMhz > 0) {
                                            "${core.currentFreqMhz} / ${core.maxFreqMhz} MHz"
                                        } else {
                                            "${core.currentFreqMhz} MHz"
                                        }
                                    } else {
                                        "cpufreq restricted"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun RamProfilerCard(memory: MemoryTelemetry) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalQuantumColors.current
    val pct = (memory.usageFraction * 100f).toInt()
    val accent = if (pct >= 85) ext.crimson else ext.emerald

    CyberPanelCard {
        SectionHeader(
            icon = Icons.Filled.Memory,
            title = stringResource(R.string.section_ram_profiler),
            trailingBadge = "$pct% USED",
            accent = accent
        )
        Spacer(modifier = Modifier.height(12.dp))

        SegmentedTelemetryBar(
            fraction = memory.usageFraction,
            activeColor = accent,
            segments = 22,
            barHeight = 12.dp
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricTile(
                label = stringResource(R.string.ram_total),
                value = "${memory.totalRamMb} MB",
                accent = cs.onSurface,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = stringResource(R.string.ram_used),
                value = "${memory.usedRamMb} MB",
                accent = accent,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricTile(
                label = stringResource(R.string.ram_free),
                value = "${memory.freeRamMb} MB",
                accent = cs.primary,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = stringResource(R.string.ram_app_footprint),
                value = String.format(Locale.US, "%.1f MB", memory.appFootprintMb),
                accent = cs.secondary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun GpuTelemetryCard(gpu: GpuTelemetry) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalQuantumColors.current

    CyberPanelCard {
        SectionHeader(
            icon = Icons.Filled.Speed,
            title = stringResource(R.string.section_gpu_telemetry),
            trailingBadge = gpu.vulkanVersionLabel,
            accent = cs.secondary
        )
        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            KeyValueTelemetryRow(stringResource(R.string.gpu_vendor), gpu.vendor, cs.onSurface)
            KeyValueTelemetryRow(stringResource(R.string.gpu_renderer), gpu.renderer, cs.primary)
            KeyValueTelemetryRow(stringResource(R.string.gpu_api), gpu.openGlVersion, cs.onSurfaceVariant)
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricTile(
                label = stringResource(R.string.gpu_fps),
                value = String.format(Locale.US, "%.1f FPS", gpu.currentFps),
                accent = ext.emerald,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = stringResource(R.string.gpu_frame_time),
                value = String.format(Locale.US, "%.2f ms", gpu.frameTimeMs),
                accent = cs.primary,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .background(cs.background.copy(alpha = 0.65f))
                .padding(8.dp)
        ) {
            FrameTimeSparkline(frameTimesMs = gpu.frameTimeHistoryMs)
        }
    }
}

@Composable
private fun ThermalPowerCard(thermal: ThermalPowerTelemetry) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalQuantumColors.current
    val cpuTempText = thermal.cpuTempCelsius?.let { String.format(Locale.US, "%.1f °C", it) } ?: "Sensor Restricted"
    val tempColor = when {
        (thermal.cpuTempCelsius ?: thermal.batteryTempCelsius) >= 48f -> ext.crimson
        (thermal.cpuTempCelsius ?: thermal.batteryTempCelsius) >= 39f -> ext.amber
        else -> ext.emerald
    }

    CyberPanelCard {
        SectionHeader(
            icon = if (thermal.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.Thermostat,
            title = stringResource(R.string.section_thermal_power),
            trailingBadge = if (thermal.isCharging) "CHARGING" else "BATTERY",
            accent = tempColor
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricTile(
                label = stringResource(R.string.thermal_cpu),
                value = cpuTempText,
                accent = tempColor,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = stringResource(R.string.thermal_battery),
                value = String.format(Locale.US, "%.1f °C", thermal.batteryTempCelsius),
                accent = ext.amber,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricTile(
                label = stringResource(R.string.power_battery_level),
                value = "${thermal.batteryLevelPercent}% • ${thermal.voltageMv} mV",
                accent = cs.primary,
                modifier = Modifier.weight(1f)
            )
            val drainText = when {
                thermal.currentDrawMa != null && thermal.powerWatts != null ->
                    String.format(Locale.US, "%.0f mA (%.2f W)", thermal.currentDrawMa, thermal.powerWatts)
                thermal.currentDrawMa != null ->
                    String.format(Locale.US, "%.0f mA", thermal.currentDrawMa)
                else -> "N/A"
            }
            MetricTile(
                label = stringResource(R.string.power_drain),
                value = drainText,
                accent = cs.secondary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
internal fun CyberPanelCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalQuantumColors.current
    Card(
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, ext.border),
        colors = CardDefaults.cardColors(containerColor = cs.surface),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
internal fun SectionHeader(
    icon: ImageVector,
    title: String,
    trailingBadge: String,
    accent: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        StatusPill(text = trailingBadge, accent = accent)
    }
}

@Composable
internal fun StatusPill(text: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalQuantumColors.current
    Surface(
        shape = MaterialTheme.shapes.small,
        color = cs.background.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, ext.border.copy(alpha = 0.65f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun KeyValueTelemetryRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
