package com.example.engine

import android.graphics.drawable.Drawable

enum class QuantumStatePreset(val label: String, val states: Long) {
    ONE_MILLION("1M", 1_000_000L),
    TEN_MILLION("10M", 10_000_000L),
    FIFTY_MILLION("50M", 50_000_000L)
}

data class QuantumGateConfig(
    val hadamard: Boolean = true,
    val pauliX: Boolean = true,
    val pauliY: Boolean = false,
    val pauliZ: Boolean = true,
    val phaseShift: Boolean = true,
    val entangleCnot: Boolean = true,
    val phaseRadians: Double = Math.PI / 4.0
) {
    fun toBitmask(): Int {
        var mask = 0
        if (hadamard) mask = mask or GATE_HADAMARD
        if (pauliX) mask = mask or GATE_PAULI_X
        if (pauliY) mask = mask or GATE_PAULI_Y
        if (pauliZ) mask = mask or GATE_PAULI_Z
        if (phaseShift) mask = mask or GATE_PHASE_SHIFT
        if (entangleCnot) mask = mask or GATE_ENTANGLE_CNOT
        return mask
    }

    val activeGateCount: Int
        get() = listOf(hadamard, pauliX, pauliY, pauliZ, phaseShift, entangleCnot)
            .count { it }
            .coerceAtLeast(1)

    companion object {
        const val GATE_HADAMARD = 1 shl 0
        const val GATE_PAULI_X = 1 shl 1
        const val GATE_PAULI_Y = 1 shl 2
        const val GATE_PAULI_Z = 1 shl 3
        const val GATE_PHASE_SHIFT = 1 shl 4
        const val GATE_ENTANGLE_CNOT = 1 shl 5
    }
}

data class QuantumBenchmarkResult(
    val statesSimulated: Long,
    val totalQuantumOps: Long,
    val elapsedMs: Double,
    val mqops: Double,
    val meanProbZero: Double,
    val meanProbOne: Double,
    val meanProbabilityNorm: Double,
    val interferenceVisibility: Double,
    val entanglementFidelity: Double,
    val threadsUsed: Int,
    val backend: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class CpuCoreTelemetry(
    val coreId: Int,
    val currentFreqMhz: Int,
    val maxFreqMhz: Int,
    val loadPercent: Float,
    val isOnline: Boolean = true
)

data class MemoryTelemetry(
    val totalRamMb: Long = 0L,
    val usedRamMb: Long = 0L,
    val freeRamMb: Long = 0L,
    val appFootprintMb: Float = 0f
) {
    val usageFraction: Float
        get() = if (totalRamMb > 0L) (usedRamMb.toFloat() / totalRamMb.toFloat()).coerceIn(0f, 1f) else 0f
}

data class GpuTelemetry(
    val vendor: String = "Probing GPU...",
    val renderer: String = "Initializing EGL",
    val openGlVersion: String = "OpenGL ES",
    val vulkanSupported: Boolean = false,
    val vulkanVersionLabel: String = "Unavailable",
    val currentFps: Float = 0f,
    val frameTimeMs: Float = 0f,
    val frameTimeHistoryMs: List<Float> = emptyList()
)

data class ThermalPowerTelemetry(
    val cpuTempCelsius: Float? = null,
    val batteryTempCelsius: Float = 0f,
    val batteryLevelPercent: Int = 0,
    val isCharging: Boolean = false,
    val voltageMv: Int = 0,
    val currentDrawMa: Float? = null,
    val powerWatts: Float? = null
)

data class HardwareSnapshot(
    val coreCount: Int = Runtime.getRuntime().availableProcessors(),
    val cores: List<CpuCoreTelemetry> = emptyList(),
    val aggregateCpuLoadPercent: Float = 0f,
    val memory: MemoryTelemetry = MemoryTelemetry(),
    val gpu: GpuTelemetry = GpuTelemetry(),
    val thermalPower: ThermalPowerTelemetry = ThermalPowerTelemetry(),
    val architectureAbi: String = "unknown"
)

data class AppPermissionInfo(
    val permissionName: String,
    val shortName: String,
    val isGrantedByOs: Boolean
)

data class InstalledAppInfo(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val isSystemApp: Boolean,
    val icon: Drawable?,
    val uid: Int = 0,
    val targetSdk: Int = 0,
    val requestedPermissions: List<AppPermissionInfo> = emptyList()
)

data class LaunchBenchmarkRecord(
    val appName: String,
    val packageName: String,
    val launchLatencyMs: Long,
    val ramBeforeMb: Long,
    val ramAfterMb: Long,
    val ramDeltaMb: Long,
    val launchedViaJni: Boolean,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class ExternalApkInfo(
    val fileName: String,
    val stagedFilePath: String,
    val fileSizeBytes: Long,
    val appLabel: String,
    val packageName: String?,
    val versionName: String?,
    val isAlreadyInstalled: Boolean
)
