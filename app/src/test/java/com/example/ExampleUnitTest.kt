package com.example

import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun quantumEngine_preservesUnitNormAndEntanglement() = kotlinx.coroutines.test.runTest {
    val engine = com.example.engine.QuantumPhysicsEngine()
    val result = engine.runSimulation(
      stateCount = 200_000L,
      config = com.example.engine.QuantumGateConfig(
        hadamard = true,
        pauliX = true,
        pauliY = true,
        pauliZ = true,
        phaseShift = true,
        entangleCnot = true
      ),
      onProgress = {}
    )
    assertEquals(200_000L, result.statesSimulated)
    assertEquals(1.0, result.meanProbabilityNorm, 1e-4)
    assertEquals(1.0, result.meanProbZero + result.meanProbOne, 1e-4)
    assertTrue("Expected positive MQOPS", result.mqops > 0.0)
    assertTrue("Expected non-zero CNOT entanglement", result.entanglementFidelity > 0.05)
  }

  @Test
  fun quantumEngine_withoutCnotHasZeroEntanglement() = kotlinx.coroutines.test.runTest {
    val engine = com.example.engine.QuantumPhysicsEngine()
    val result = engine.runSimulation(
      stateCount = 100_000L,
      config = com.example.engine.QuantumGateConfig(
        hadamard = true,
        pauliX = false,
        pauliY = false,
        pauliZ = false,
        phaseShift = false,
        entangleCnot = false
      ),
      onProgress = {}
    )
    assertEquals(1.0, result.meanProbabilityNorm, 1e-4)
    assertEquals(0.0, result.entanglementFidelity, 1e-6)
  }

  @Test
  fun sandboxPolicy_bitmaskRoundTripAndPresets() {
    val strict = com.example.sandbox.SandboxRestrictionPolicy.forPreset(
      com.example.sandbox.SandboxPreset.STRICT
    )
    assertEquals(com.example.sandbox.SandboxPreset.STRICT, strict.resolvedPreset)
    assertEquals(100, strict.isolationScorePercent)
    assertEquals(
      strict,
      com.example.sandbox.SandboxRestrictionPolicy.decodeFromBitmask(strict.encodeToBitmask())
    )

    val custom = strict.copy(sensorsBlocked = false)
    assertEquals(com.example.sandbox.SandboxPreset.CUSTOM, custom.resolvedPreset)
    assertEquals(80, custom.isolationScorePercent)
    assertEquals(
      custom,
      com.example.sandbox.SandboxRestrictionPolicy.decodeFromBitmask(custom.encodeToBitmask())
    )
  }
}
