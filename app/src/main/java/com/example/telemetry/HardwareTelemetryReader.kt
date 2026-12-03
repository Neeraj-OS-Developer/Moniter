package com.example.telemetry

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import com.example.engine.CpuCoreTelemetry
import com.example.engine.GpuTelemetry
import com.example.engine.HardwareSnapshot
import com.example.engine.MemoryTelemetry
import com.example.engine.QuantumNativeBridge
import com.example.engine.ThermalPowerTelemetry
import org.json.JSONObject
import java.io.File
import kotlin.math.abs

/**
 * Reads live Android device telemetry directly from Linux `/sys/`, `/proc/`, Android ActivityManager,
 * BatteryManager, and an offscreen EGL14/GLES20 probe (plus Rust sysfs JNI when available).
 */
class HardwareTelemetryReader(private val context: Context) {

    private data class CpuTicks(val active: Long, val total: Long)

    private val previousCoreTicks = mutableMapOf<Int, CpuTicks>()
    private var cachedGpuStatic: GpuTelemetry? = null

    fun probeGpuStaticInfo(): GpuTelemetry {
        cachedGpuStatic?.let { return it }

        var vendor = "Unknown GPU"
        var renderer = "Hardware Renderer"
        var glVersion = "OpenGL ES"

        runCatching {
            val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display != EGL14.EGL_NO_DISPLAY) {
                val version = IntArray(2)
                if (EGL14.eglInitialize(display, version, 0, version, 1)) {
                    val configAttribs = intArrayOf(
                        EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                        EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                        EGL14.EGL_RED_SIZE, 8,
                        EGL14.EGL_GREEN_SIZE, 8,
                        EGL14.EGL_BLUE_SIZE, 8,
                        EGL14.EGL_NONE
                    )
                    val configs = arrayOfNulls<EGLConfig>(1)
                    val numConfigs = IntArray(1)
                    if (EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0) &&
                        numConfigs[0] > 0
                    ) {
                        val pbufferAttribs = intArrayOf(
                            EGL14.EGL_WIDTH, 1,
                            EGL14.EGL_HEIGHT, 1,
                            EGL14.EGL_NONE
                        )
                        val surface = EGL14.eglCreatePbufferSurface(display, configs[0], pbufferAttribs, 0)
                        val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
                        val eglContext = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)

                        if (surface != EGL14.EGL_NO_SURFACE && eglContext != EGL14.EGL_NO_CONTEXT) {
                            if (EGL14.eglMakeCurrent(display, surface, surface, eglContext)) {
                                vendor = GLES20.glGetString(GLES20.GL_VENDOR)?.takeIf { it.isNotBlank() } ?: vendor
                                renderer = GLES20.glGetString(GLES20.GL_RENDERER)?.takeIf { it.isNotBlank() } ?: renderer
                                glVersion = GLES20.glGetString(GLES20.GL_VERSION)?.takeIf { it.isNotBlank() } ?: glVersion
                                EGL14.eglMakeCurrent(
                                    display,
                                    EGL14.EGL_NO_SURFACE,
                                    EGL14.EGL_NO_SURFACE,
                                    EGL14.EGL_NO_CONTEXT
                                )
                            }
                        }
                        if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, eglContext)
                        if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                    }
                    EGL14.eglTerminate(display)
                }
            }
        }

        val pm = context.packageManager
        val vulkanSupported = pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL) ||
            pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION)
        val vulkanLabel = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, 0x00403000) -> "Vulkan 1.3"
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, 0x00401000) -> "Vulkan 1.1+"
            vulkanSupported -> "Vulkan 1.0+"
            else -> "OpenGL ES Only"
        }

        return GpuTelemetry(
            vendor = vendor,
            renderer = renderer,
            openGlVersion = glVersion,
            vulkanSupported = vulkanSupported,
            vulkanVersionLabel = vulkanLabel
        ).also { cachedGpuStatic = it }
    }

    fun captureSnapshot(
        currentFps: Float,
        frameTimeMs: Float,
        frameHistory: List<Float>,
        stressActive: Boolean
    ): HardwareSnapshot {
        val nativeSysfs = readNativeSysfsIfAvailable()
        val cores = readCpuCores(nativeSysfs, stressActive)
        val aggregateLoad = if (cores.isNotEmpty()) {
            cores.map { it.loadPercent }.average().toFloat()
        } else {
            0f
        }

        val memory = readMemoryTelemetry()
        val gpuBase = probeGpuStaticInfo()
        val gpu = gpuBase.copy(
            currentFps = currentFps,
            frameTimeMs = frameTimeMs,
            frameTimeHistoryMs = frameHistory
        )
        val thermalPower = readThermalAndPower(nativeSysfs)
        val primaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"

        return HardwareSnapshot(
            coreCount = cores.size.coerceAtLeast(Runtime.getRuntime().availableProcessors()),
            cores = cores,
            aggregateCpuLoadPercent = aggregateLoad,
            memory = memory,
            gpu = gpu,
            thermalPower = thermalPower,
            architectureAbi = primaryAbi
        )
    }

    fun readUsedRamMb(): Long {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0L
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return ((info.totalMem - info.availMem).coerceAtLeast(0L)) / (1024L * 1024L)
    }

    private fun readNativeSysfsIfAvailable(): JSONObject? {
        if (!QuantumNativeBridge.isNativeLoaded) return null
        return runCatching {
            val raw = QuantumNativeBridge.nativeReadSysfsTelemetryJson()
            if (raw.isNotBlank() && raw != "{}") JSONObject(raw) else null
        }.getOrNull()
    }

    private fun readCpuCores(nativeSysfs: JSONObject?, stressActive: Boolean): List<CpuCoreTelemetry> {
        val coreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val procStatLoads = readProcStatPerCoreLoad()

        // Optional native frequency map from Rust sysfs reader
        val nativeCoreFreqs = mutableMapOf<Int, Pair<Int, Int>>()
        nativeSysfs?.optJSONArray("cores")?.let { arr ->
            for (idx in 0 until arr.length()) {
                val item = arr.optJSONObject(idx) ?: continue
                val id = item.optInt("coreId", -1)
                val curKhz = item.optLong("curFreqKhz", -1L)
                val maxKhz = item.optLong("maxFreqKhz", -1L)
                if (id >= 0) {
                    nativeCoreFreqs[id] = (curKhz / 1000L).toInt() to (maxKhz / 1000L).toInt()
                }
            }
        }

        return (0 until coreCount).map { coreId ->
            val nativePair = nativeCoreFreqs[coreId]
            val curMhz = nativePair?.first?.takeIf { it > 0 }
                ?: readSysfsKhzToMhz("/sys/devices/system/cpu/cpu$coreId/cpufreq/scaling_cur_freq")
                ?: readSysfsKhzToMhz("/sys/devices/system/cpu/cpu$coreId/cpufreq/cpuinfo_cur_freq")
                ?: 0
            val maxMhz = nativePair?.second?.takeIf { it > 0 }
                ?: readSysfsKhzToMhz("/sys/devices/system/cpu/cpu$coreId/cpufreq/cpuinfo_max_freq")
                ?: readSysfsKhzToMhz("/sys/devices/system/cpu/cpu$coreId/cpufreq/scaling_max_freq")
                ?: curMhz

            val procLoad = procStatLoads[coreId]
            val derivedLoad = when {
                procLoad != null -> procLoad
                curMhz > 0 && maxMhz > 0 -> ((curMhz.toFloat() / maxMhz.toFloat()) * 100f).coerceIn(5f, 100f)
                stressActive -> 98f
                else -> 0f
            }

            CpuCoreTelemetry(
                coreId = coreId,
                currentFreqMhz = curMhz,
                maxFreqMhz = maxMhz,
                loadPercent = derivedLoad,
                isOnline = true
            )
        }
    }

    private fun readSysfsKhzToMhz(path: String): Int? = runCatching {
        val file = File(path)
        if (!file.canRead()) return null
        val khz = file.readText().trim().toLongOrNull() ?: return null
        if (khz > 0L) (khz / 1000L).toInt() else null
    }.getOrNull()

    private fun readProcStatPerCoreLoad(): Map<Int, Float> {
        val result = mutableMapOf<Int, Float>()
        runCatching {
            val file = File("/proc/stat")
            if (!file.canRead()) return result
            file.forEachLine { line ->
                if (line.startsWith("cpu") && line.length > 3 && line[3].isDigit()) {
                    val parts = line.trim().split(Regex("\\s+"))
                    val coreId = parts[0].removePrefix("cpu").toIntOrNull() ?: return@forEachLine
                    if (parts.size >= 5) {
                        val user = parts[1].toLongOrNull() ?: 0L
                        val nice = parts[2].toLongOrNull() ?: 0L
                        val system = parts[3].toLongOrNull() ?: 0L
                        val idle = parts[4].toLongOrNull() ?: 0L
                        val iowait = parts.getOrNull(5)?.toLongOrNull() ?: 0L
                        val irq = parts.getOrNull(6)?.toLongOrNull() ?: 0L
                        val softIrq = parts.getOrNull(7)?.toLongOrNull() ?: 0L

                        val active = user + nice + system + irq + softIrq
                        val total = active + idle + iowait
                        val prev = previousCoreTicks[coreId]
                        previousCoreTicks[coreId] = CpuTicks(active, total)

                        if (prev != null && total > prev.total) {
                            val dActive = (active - prev.active).coerceAtLeast(0L)
                            val dTotal = (total - prev.total).coerceAtLeast(1L)
                            result[coreId] = ((dActive.toFloat() / dTotal.toFloat()) * 100f).coerceIn(0f, 100f)
                        }
                    }
                }
            }
        }
        return result
    }

    private fun readMemoryTelemetry(): MemoryTelemetry {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val totalMb = memInfo.totalMem / (1024L * 1024L)
        val freeMb = memInfo.availMem / (1024L * 1024L)
        val usedMb = (totalMb - freeMb).coerceAtLeast(0L)

        val debugMem = Debug.MemoryInfo()
        Debug.getMemoryInfo(debugMem)
        val pssMb = debugMem.totalPss / 1024f
        val jvmUsedMb = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024f * 1024f)
        val appFootprintMb = if (pssMb > 0.5f) pssMb else jvmUsedMb

        return MemoryTelemetry(
            totalRamMb = totalMb,
            usedRamMb = usedMb,
            freeRamMb = freeMb,
            appFootprintMb = appFootprintMb
        )
    }

    private fun readThermalAndPower(nativeSysfs: JSONObject?): ThermalPowerTelemetry {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        val batteryPct = if (level >= 0) ((level * 100) / scale).coerceIn(0, 100) else 0
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val batteryTempC = tempTenths / 10f
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0

        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val currentUa = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val currentMa = if (currentUa != null && currentUa != Int.MIN_VALUE && currentUa != 0) {
            // Some Android HALs report mA directly, most report µA
            val raw = currentUa.toFloat()
            if (abs(raw) > 10_000f) raw / 1000f else raw
        } else {
            null
        }

        val powerWatts = if (currentMa != null && voltageMv > 0) {
            (abs(currentMa) * voltageMv.toFloat()) / 1_000_000f
        } else {
            null
        }

        val nativeTemp = nativeSysfs?.let {
            if (it.has("cpuTempCelsius") && !it.isNull("cpuTempCelsius")) {
                it.optDouble("cpuTempCelsius", Double.NaN).takeIf { v -> !v.isNaN() }?.toFloat()
            } else {
                null
            }
        }
        val cpuTempC = nativeTemp ?: readThermalZoneCpuTemp()

        return ThermalPowerTelemetry(
            cpuTempCelsius = cpuTempC,
            batteryTempCelsius = batteryTempC,
            batteryLevelPercent = batteryPct,
            isCharging = isCharging,
            voltageMv = voltageMv,
            currentDrawMa = currentMa,
            powerWatts = powerWatts
        )
    }

    private fun readThermalZoneCpuTemp(): Float? {
        var fallbackTemp: Float? = null
        for (zone in 0..31) {
            val tempFile = File("/sys/class/thermal/thermal_zone$zone/temp")
            if (!tempFile.canRead()) continue
            val raw = runCatching { tempFile.readText().trim().toFloatOrNull() }.getOrNull() ?: continue
            val celsius = if (raw > 1000f) raw / 1000f else raw
            if (celsius !in 5f..120f) continue

            val type = runCatching {
                File("/sys/class/thermal/thermal_zone$zone/type").readText().trim().lowercase()
            }.getOrDefault("")

            if (type.contains("cpu") || type.contains("soc") || type.contains("tsens") || type.contains("big")) {
                return celsius
            }
            if (fallbackTemp == null) {
                fallbackTemp = celsius
            }
        }
        return fallbackTemp
    }
}
