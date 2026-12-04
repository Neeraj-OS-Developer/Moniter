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

  @Test
  fun securityAuditor_classifiesAndRestrictsPermissions() {
    val sampleApp = com.example.engine.InstalledAppInfo(
      appName = "Sample",
      packageName = "com.test.sample",
      versionName = "1.0",
      isSystemApp = false,
      icon = null,
      requestedPermissions = listOf(
        com.example.engine.AppPermissionInfo("android.permission.INTERNET", "INTERNET", true),
        com.example.engine.AppPermissionInfo("android.permission.CAMERA", "CAMERA", true),
        com.example.engine.AppPermissionInfo("android.permission.WAKE_LOCK", "WAKE_LOCK", false)
      )
    )
    val policy = com.example.sandbox.SandboxRestrictionPolicy(
      networkIsolated = true,
      sensorsBlocked = false
    )
    val report = com.example.sandbox.SandboxSecurityAuditor.evaluate(sampleApp, policy)
    assertEquals(1, report.restrictedCount)
    assertEquals(1, report.exposedGrantedCount)
    assertEquals(1, report.osDeniedCount)
    assertEquals(com.example.sandbox.PackageRiskLevel.MODERATE, report.riskLevel)
  }
}
