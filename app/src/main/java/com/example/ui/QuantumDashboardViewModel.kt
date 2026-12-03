package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.engine.ExternalApkInfo
import com.example.engine.HardwareSnapshot
import com.example.engine.InstalledAppInfo
import com.example.engine.LaunchBenchmarkRecord
import com.example.engine.QuantumBenchmarkResult
import com.example.engine.QuantumGateConfig
import com.example.engine.QuantumNativeBridge
import com.example.engine.QuantumPhysicsEngine
import com.example.engine.QuantumStatePreset
import com.example.launcher.AppSandboxManager
import com.example.sandbox.SandboxEnvironmentStatus
import com.example.sandbox.SandboxFilterMode
import com.example.sandbox.SandboxPolicyStore
import com.example.sandbox.SandboxPreset
import com.example.sandbox.SandboxRestrictionPolicy
import com.example.telemetry.HardwareTelemetryReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.cancellation.CancellationException

enum class AppFilterMode { ALL, USER, SYSTEM }

data class QuantumDashboardUiState(
    val isNativeRustLoaded: Boolean = QuantumNativeBridge.isNativeLoaded,
    val engineBanner: String = QuantumNativeBridge.getBannerOrFallback(),
    val selectedStateCount: Long = QuantumStatePreset.ONE_MILLION.states,
    val gateConfig: QuantumGateConfig = QuantumGateConfig(),
    val isQuantumRunning: Boolean = false,
    val quantumProgress: Float = 0f,
    val lastBenchmarkResult: QuantumBenchmarkResult? = null,
    val benchmarkError: String? = null,
    val hardware: HardwareSnapshot = HardwareSnapshot(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val isLoadingApps: Boolean = true,
    val appSearchQuery: String = "",
    val appFilterMode: AppFilterMode = AppFilterMode.ALL,
    val latestLaunchBenchmark: LaunchBenchmarkRecord? = null,
    val launchHistory: List<LaunchBenchmarkRecord> = emptyList(),
    val stagedExternalApk: ExternalApkInfo? = null,
    val isStagingApk: Boolean = false,
    val needsUnknownSourcesPrompt: Boolean = false,
    val statusToastMessage: String? = null,
    val sandboxPolicies: Map<String, SandboxRestrictionPolicy> = emptyMap(),
    val sandboxSearchQuery: String = "",
    val sandboxFilterMode: SandboxFilterMode = SandboxFilterMode.ALL,
    val sandboxEnvironment: SandboxEnvironmentStatus = SandboxEnvironmentStatus()
)

class QuantumDashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val telemetryReader = HardwareTelemetryReader(application.applicationContext)
    private val quantumEngine = QuantumPhysicsEngine()
    private val sandboxPolicyStore = SandboxPolicyStore(application.applicationContext)
    val appSandboxManager = AppSandboxManager(application.applicationContext, telemetryReader)

    private val _uiState = MutableStateFlow(
        QuantumDashboardUiState(sandboxEnvironment = sandboxPolicyStore.inspectEnvironmentStatus())
    )
    val uiState: StateFlow<QuantumDashboardUiState> = _uiState.asStateFlow()

    private data class FrameSample(
        val fps: Float = 60f,
        val frameTimeMs: Float = 16.6f,
        val history: List<Float> = emptyList()
    )

    private val latestFrameSample = AtomicReference(FrameSample())
    private val rollingFrameTimes = ArrayDeque<Float>(40)
    private var lastFrameNanos = 0L
    private var quantumJob: Job? = null

    init {
        startHardwareTelemetryLoop()
        observeSandboxPolicies()
        refreshInstalledApps()
    }

    private fun observeSandboxPolicies() {
        viewModelScope.launch {
            sandboxPolicyStore.policiesFlow.collect { policies ->
                _uiState.update { it.copy(sandboxPolicies = policies) }
            }
        }
    }

    fun onChoreographerFrame(frameTimeNanos: Long) {
        if (lastFrameNanos != 0L) {
            val deltaMs = ((frameTimeNanos - lastFrameNanos) / 1_000_000.0).toFloat()
            if (deltaMs in 1f..250f) {
                synchronized(rollingFrameTimes) {
                    if (rollingFrameTimes.size >= 36) {
                        rollingFrameTimes.removeFirst()
                    }
                    rollingFrameTimes.addLast(deltaMs)
                    val avgMs = rollingFrameTimes.average().toFloat().coerceAtLeast(1f)
                    val fps = (1000f / avgMs).coerceIn(1f, 240f)
                    latestFrameSample.set(
                        FrameSample(
                            fps = fps,
                            frameTimeMs = avgMs,
                            history = rollingFrameTimes.toList()
                        )
                    )
                }
            }
        }
        lastFrameNanos = frameTimeNanos
    }

    private fun startHardwareTelemetryLoop() {
        viewModelScope.launch(Dispatchers.IO) {
            telemetryReader.probeGpuStaticInfo()
            while (isActive) {
                val sample = latestFrameSample.get()
                val snapshot = telemetryReader.captureSnapshot(
                    currentFps = sample.fps,
                    frameTimeMs = sample.frameTimeMs,
                    frameHistory = sample.history,
                    stressActive = _uiState.value.isQuantumRunning
                )
                _uiState.update { it.copy(hardware = snapshot) }
                delay(1000L)
            }
        }
    }

    fun setStateCount(states: Long) {
        _uiState.update {
            it.copy(selectedStateCount = states.coerceIn(1_000_000L, 50_000_000L))
        }
    }

    fun toggleGate(transform: (QuantumGateConfig) -> QuantumGateConfig) {
        _uiState.update { state ->
            val updated = transform(state.gateConfig)
            // Ensure at least one quantum gate remains active
            if (updated.toBitmask() == 0) state else state.copy(gateConfig = updated)
        }
    }

    fun setPhaseRadians(radians: Double) {
        _uiState.update {
            it.copy(gateConfig = it.gateConfig.copy(phaseRadians = radians.coerceIn(0.0, 2.0 * Math.PI)))
        }
    }

    fun runQuantumStressEngine() {
        if (_uiState.value.isQuantumRunning) return

        val stateCount = _uiState.value.selectedStateCount
        val config = _uiState.value.gateConfig

        quantumJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isQuantumRunning = true,
                    quantumProgress = 0.02f,
                    benchmarkError = null
                )
            }
            try {
                val result = quantumEngine.runSimulation(
                    stateCount = stateCount,
                    config = config,
                    onProgress = { progress ->
                        _uiState.update { it.copy(quantumProgress = progress) }
                    }
                )
                _uiState.update {
                    it.copy(
                        isQuantumRunning = false,
                        quantumProgress = 1f,
                        lastBenchmarkResult = result
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        isQuantumRunning = false,
                        quantumProgress = 0f,
                        statusToastMessage = "Quantum simulation aborted"
                    )
                }
            } catch (e: Throwable) {
                _uiState.update {
                    it.copy(
                        isQuantumRunning = false,
                        quantumProgress = 0f,
                        benchmarkError = e.message ?: "Simulation failed"
                    )
                }
            }
        }
    }

    fun cancelQuantumStressEngine() {
        quantumJob?.cancel()
        quantumJob = null
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingApps = true) }
            val apps = appSandboxManager.loadInstalledApps()
            val updatedStaged = _uiState.value.stagedExternalApk?.let { staged ->
                val installed = staged.packageName?.let { appSandboxManager.isPackageInstalled(it) } ?: false
                staged.copy(isAlreadyInstalled = installed)
            }
            _uiState.update {
                it.copy(
                    installedApps = apps,
                    isLoadingApps = false,
                    stagedExternalApk = updatedStaged
                )
            }
        }
    }

    fun updateAppSearchQuery(query: String) {
        _uiState.update { it.copy(appSearchQuery = query) }
    }

    fun setAppFilterMode(mode: AppFilterMode) {
        _uiState.update { it.copy(appFilterMode = mode) }
    }

    fun launchAndBenchmarkApp(appName: String, packageName: String) {
        viewModelScope.launch {
            val record = appSandboxManager.launchAndBenchmarkApp(appName, packageName)
            if (record != null) {
                _uiState.update { state ->
                    state.copy(
                        latestLaunchBenchmark = record,
                        launchHistory = (listOf(record) + state.launchHistory).take(8)
                    )
                }
            } else {
                _uiState.update {
                    it.copy(statusToastMessage = "Unable to launch $appName")
                }
            }
        }
    }

    fun handlePickedExternalApk(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isStagingApk = true, statusToastMessage = null) }
            val staged = appSandboxManager.stageExternalApk(uri)
            if (staged != null) {
                _uiState.update {
                    it.copy(
                        isStagingApk = false,
                        stagedExternalApk = staged,
                        statusToastMessage = "Staged ${staged.fileName}"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isStagingApk = false,
                        statusToastMessage = "Could not read selected .apk file"
                    )
                }
            }
        }
    }

    fun clearStagedApk() {
        _uiState.update { it.copy(stagedExternalApk = null) }
    }

    fun setNeedsUnknownSourcesPrompt(show: Boolean) {
        _uiState.update { it.copy(needsUnknownSourcesPrompt = show) }
    }

    fun showStatusMessage(message: String) {
        _uiState.update { it.copy(statusToastMessage = message) }
    }

    fun consumeStatusMessage() {
        _uiState.update { it.copy(statusToastMessage = null) }
    }

    fun updateSandboxSearchQuery(query: String) {
        _uiState.update { it.copy(sandboxSearchQuery = query) }
    }

    fun setSandboxFilterMode(mode: SandboxFilterMode) {
        _uiState.update { it.copy(sandboxFilterMode = mode) }
    }

    fun applySandboxPreset(packageName: String, preset: SandboxPreset) {
        val policy = SandboxRestrictionPolicy.forPreset(preset)
        viewModelScope.launch {
            sandboxPolicyStore.setPackagePolicy(packageName, policy)
        }
    }

    fun updateSandboxRule(
        packageName: String,
        transform: (SandboxRestrictionPolicy) -> SandboxRestrictionPolicy
    ) {
        val current = _uiState.value.sandboxPolicies[packageName] ?: SandboxRestrictionPolicy.UNRESTRICTED_POLICY
        val updated = transform(current)
        viewModelScope.launch {
            sandboxPolicyStore.setPackagePolicy(packageName, updated)
        }
    }

    fun resetAllSandboxPolicies() {
        viewModelScope.launch {
            sandboxPolicyStore.resetAllPolicies()
            _uiState.update { it.copy(statusToastMessage = "All sandbox restriction profiles reset") }
        }
    }
}
