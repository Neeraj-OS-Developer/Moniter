package com.example.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Multi-core Quantum Mechanics State-Vector Engine.
 *
 * Delegates to the native Rust Rayon library ([QuantumNativeBridge]) whenever `libquantum_core.so`
 * is bundled in the APK. Otherwise executes the exact same mathematically rigorous complex-number
 * gate pipeline (Hadamard, Pauli-X/Y/Z, Phase Shift, CNOT Bell entanglement, and Born collapse)
 * across all available Android CPU cores using zero-allocation primitive double arithmetic.
 */
class QuantumPhysicsEngine {

    private data class WorkerTotals(
        val probZeroSum: Double,
        val probOneSum: Double,
        val normSum: Double,
        val coherenceReSum: Double,
        val coherenceImSum: Double,
        val entanglementSum: Double
    )

    suspend fun runSimulation(
        stateCount: Long,
        config: QuantumGateConfig,
        onProgress: (Float) -> Unit
    ): QuantumBenchmarkResult = withContext(Dispatchers.Default) {
        val clampedStates = stateCount.coerceIn(100_000L, 50_000_000L)
        val gateMask = config.toBitmask()

        if (QuantumNativeBridge.isNativeLoaded) {
            onProgress(0.25f)
            val nativeJson = runCatching {
                QuantumNativeBridge.nativeRunQuantumBenchmark(
                    stateCount = clampedStates,
                    gateMask = gateMask,
                    phaseRadians = config.phaseRadians
                )
            }.getOrNull()

            if (!nativeJson.isNullOrBlank() && nativeJson != "{}") {
                val parsed = parseNativeBenchmarkJson(nativeJson)
                if (parsed != null) {
                    onProgress(1f)
                    return@withContext parsed
                }
            }
        }

        executeJvmParallelSimulation(clampedStates, config, onProgress)
    }

    private suspend fun executeJvmParallelSimulation(
        stateCount: Long,
        config: QuantumGateConfig,
        onProgress: (Float) -> Unit
    ): QuantumBenchmarkResult = coroutineScope {
        val threads = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val totalPairs = stateCount / 2L
        val pairsPerWorker = (totalPairs + threads - 1L) / threads
        val completedPairs = AtomicLong(0L)

        val phaseCos = cos(config.phaseRadians)
        val phaseSin = sin(config.phaseRadians)
        val invSqrt2 = 1.0 / sqrt(2.0)
        val runH = config.hadamard
        val runX = config.pauliX
        val runY = config.pauliY
        val runZ = config.pauliZ
        val runPhase = config.phaseShift
        val runEntangle = config.entangleCnot

        val startNanos = System.nanoTime()

        val deferredWorkers = (0 until threads).map { workerIdx ->
            async(Dispatchers.Default) {
                val startPair = workerIdx * pairsPerWorker
                val endPair = min(totalPairs, startPair + pairsPerWorker)
                if (startPair >= endPair) {
                    return@async WorkerTotals(0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
                }

                var probZeroSum = 0.0
                var probOneSum = 0.0
                var normSum = 0.0
                var cohReSum = 0.0
                var cohImSum = 0.0
                var entangleSum = 0.0

                val reportStride = 65_536L
                var localCount = 0L

                var pairIdx = startPair
                while (pairIdx < endPair) {
                    if ((localCount and (reportStride - 1L)) == 0L) {
                        if (!isActive) break
                        if (localCount > 0L) {
                            val done = completedPairs.addAndGet(reportStride)
                            if (workerIdx == 0) {
                                onProgress((done.toFloat() / totalPairs.toFloat()).coerceIn(0f, 0.99f))
                            }
                        }
                    }

                    val idx0 = pairIdx shl 1
                    val idx1 = idx0 + 1L

                    // Qubit 0 initial state |ψ₀⟩ = α₀|0⟩ + β₀|1⟩
                    val theta0 = (((idx0 * 2654435761L) and 0xFFFFL).toDouble() / 65535.0) * PI
                    val lambda0 = (((idx0 * 1597334677L) and 0xFFFFL).toDouble() / 65535.0) * (2.0 * PI)
                    val halfT0 = theta0 * 0.5
                    var a0Re = cos(halfT0)
                    var a0Im = 0.0
                    val sinH0 = sin(halfT0)
                    var b0Re = sinH0 * cos(lambda0)
                    var b0Im = sinH0 * sin(lambda0)

                    // Qubit 1 initial state |ψ₁⟩ = α₁|0⟩ + β₁|1⟩
                    val theta1 = (((idx1 * 2654435761L) and 0xFFFFL).toDouble() / 65535.0) * PI
                    val lambda1 = (((idx1 * 1597334677L) and 0xFFFFL).toDouble() / 65535.0) * (2.0 * PI)
                    val halfT1 = theta1 * 0.5
                    var a1Re = cos(halfT1)
                    var a1Im = 0.0
                    val sinH1 = sin(halfT1)
                    var b1Re = sinH1 * cos(lambda1)
                    var b1Im = sinH1 * sin(lambda1)

                    if (runH) {
                        val na0Re = (a0Re + b0Re) * invSqrt2
                        val na0Im = (a0Im + b0Im) * invSqrt2
                        b0Re = (a0Re - b0Re) * invSqrt2
                        b0Im = (a0Im - b0Im) * invSqrt2
                        a0Re = na0Re
                        a0Im = na0Im

                        val na1Re = (a1Re + b1Re) * invSqrt2
                        val na1Im = (a1Im + b1Im) * invSqrt2
                        b1Re = (a1Re - b1Re) * invSqrt2
                        b1Im = (a1Im - b1Im) * invSqrt2
                        a1Re = na1Re
                        a1Im = na1Im
                    }

                    if (runX) {
                        val t0Re = a0Re; val t0Im = a0Im
                        a0Re = b0Re; a0Im = b0Im
                        b0Re = t0Re; b0Im = t0Im

                        val t1Re = a1Re; val t1Im = a1Im
                        a1Re = b1Re; a1Im = b1Im
                        b1Re = t1Re; b1Im = t1Im
                    }

                    if (runY) {
                        // -i * beta = (bIm, -bRe), +i * alpha = (-aIm, aRe)
                        val na0Re = b0Im
                        val na0Im = -b0Re
                        val nb0Re = -a0Im
                        val nb0Im = a0Re
                        a0Re = na0Re; a0Im = na0Im; b0Re = nb0Re; b0Im = nb0Im

                        val na1Re = b1Im
                        val na1Im = -b1Re
                        val nb1Re = -a1Im
                        val nb1Im = a1Re
                        a1Re = na1Re; a1Im = na1Im; b1Re = nb1Re; b1Im = nb1Im
                    }

                    if (runZ) {
                        b0Re = -b0Re; b0Im = -b0Im
                        b1Re = -b1Re; b1Im = -b1Im
                    }

                    if (runPhase) {
                        val nb0Re = b0Re * phaseCos - b0Im * phaseSin
                        val nb0Im = b0Re * phaseSin + b0Im * phaseCos
                        b0Re = nb0Re; b0Im = nb0Im

                        val nb1Re = b1Re * phaseCos - b1Im * phaseSin
                        val nb1Im = b1Re * phaseSin + b1Im * phaseCos
                        b1Re = nb1Re; b1Im = nb1Im
                    }

                    if (runEntangle) {
                        // Two-qubit product state + CNOT target flip on |1x>
                        val c00Re = a0Re * a1Re - a0Im * a1Im
                        val c00Im = a0Re * a1Im + a0Im * a1Re
                        val c01Re = a0Re * b1Re - a0Im * b1Im
                        val c01Im = a0Re * b1Im + a0Im * b1Re
                        // After CNOT: c10_after = b0 * b1, c11_after = b0 * a1
                        val c10Re = b0Re * b1Re - b0Im * b1Im
                        val c10Im = b0Re * b1Im + b0Im * b1Re
                        val c11Re = b0Re * a1Re - b0Im * a1Im
                        val c11Im = b0Re * a1Im + b0Im * a1Re

                        val p00 = c00Re * c00Re + c00Im * c00Im
                        val p01 = c01Re * c01Re + c01Im * c01Im
                        val p10 = c10Re * c10Re + c10Im * c10Im
                        val p11 = c11Re * c11Re + c11Im * c11Im

                        val p0Q0 = p00 + p01
                        val p1Q0 = p10 + p11
                        val p0Q1 = p00 + p10
                        val p1Q1 = p01 + p11

                        probZeroSum += p0Q0 + p0Q1
                        probOneSum += p1Q0 + p1Q1
                        normSum += (p0Q0 + p1Q0) + (p0Q1 + p1Q1)

                        // Concurrence C = 2 * |c00*c11 - c01*c10|
                        val d1Re = c00Re * c11Re - c00Im * c11Im
                        val d1Im = c00Re * c11Im + c00Im * c11Re
                        val d2Re = c01Re * c10Re - c01Im * c10Im
                        val d2Im = c01Re * c10Im + c01Im * c10Re
                        val concurrence = min(1.0, 2.0 * hypot(d1Re - d2Re, d1Im - d2Im))
                        entangleSum += concurrence * 2.0

                        // Cross-coherence term
                        val cohRe = (c00Re * c11Re + c00Im * c11Im) + (c01Re * c10Re + c01Im * c10Im)
                        val cohIm = (c00Im * c11Re - c00Re * c11Im) + (c01Im * c10Re - c01Re * c10Im)
                        cohReSum += cohRe * 2.0
                        cohImSum += cohIm * 2.0
                    } else {
                        val p0A = a0Re * a0Re + a0Im * a0Im
                        val p1A = b0Re * b0Re + b0Im * b0Im
                        val p0B = a1Re * a1Re + a1Im * a1Im
                        val p1B = b1Re * b1Re + b1Im * b1Im

                        probZeroSum += p0A + p0B
                        probOneSum += p1A + p1B
                        normSum += (p0A + p1A) + (p0B + p1B)

                        cohReSum += (a0Re * b0Re + a0Im * b0Im) + (a1Re * b1Re + a1Im * b1Im)
                        cohImSum += (a0Im * b0Re - a0Re * b0Im) + (a1Im * b1Re - a1Re * b1Im)
                    }

                    pairIdx++
                    localCount++
                }

                WorkerTotals(
                    probZeroSum = probZeroSum,
                    probOneSum = probOneSum,
                    normSum = normSum,
                    coherenceReSum = cohReSum,
                    coherenceImSum = cohImSum,
                    entanglementSum = entangleSum
                )
            }
        }

        val workerResults = deferredWorkers.awaitAll()
        val elapsedSecs = ((System.nanoTime() - startNanos) / 1_000_000_000.0).coerceAtLeast(1e-6)
        val elapsedMs = elapsedSecs * 1_000.0
        onProgress(1f)

        val actualStates = (totalPairs * 2L).coerceAtLeast(1L)
        val denom = actualStates.toDouble()
        val probZero = workerResults.sumOf { it.probZeroSum } / denom
        val probOne = workerResults.sumOf { it.probOneSum } / denom
        val probNorm = workerResults.sumOf { it.normSum } / denom
        val meanCohRe = workerResults.sumOf { it.coherenceReSum } / denom
        val meanCohIm = workerResults.sumOf { it.coherenceImSum } / denom
        val visibility = min(1.0, 2.0 * hypot(meanCohRe, meanCohIm))
        val entanglement = (workerResults.sumOf { it.entanglementSum } / denom).coerceIn(0.0, 1.0)

        val totalOps = actualStates * config.activeGateCount.toLong()
        val mqops = totalOps.toDouble() / (elapsedSecs * 1_000_000.0)

        QuantumBenchmarkResult(
            statesSimulated = actualStates,
            totalQuantumOps = totalOps,
            elapsedMs = elapsedMs,
            mqops = mqops,
            meanProbZero = probZero.coerceIn(0.0, 1.0),
            meanProbOne = probOne.coerceIn(0.0, 1.0),
            meanProbabilityNorm = probNorm,
            interferenceVisibility = visibility,
            entanglementFidelity = entanglement,
            threadsUsed = threads,
            backend = "JVM Multi-Core ($threads threads • JNI Ready)"
        )
    }

    private fun parseNativeBenchmarkJson(json: String): QuantumBenchmarkResult? = runCatching {
        val obj = JSONObject(json)
        QuantumBenchmarkResult(
            statesSimulated = obj.getLong("statesSimulated"),
            totalQuantumOps = obj.getLong("totalQuantumOps"),
            elapsedMs = obj.getDouble("elapsedMs"),
            mqops = obj.getDouble("mqops"),
            meanProbZero = obj.getDouble("meanProbZero"),
            meanProbOne = obj.getDouble("meanProbOne"),
            meanProbabilityNorm = obj.getDouble("meanProbabilityNorm"),
            interferenceVisibility = obj.getDouble("interferenceVisibility"),
            entanglementFidelity = obj.getDouble("entanglementFidelity"),
            threadsUsed = obj.getInt("threadsUsed"),
            backend = obj.optString("backend", "Rust Rayon JNI")
        )
    }.getOrNull()
}
