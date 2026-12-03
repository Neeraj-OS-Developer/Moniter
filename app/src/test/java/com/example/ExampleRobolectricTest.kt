package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("QuantumCore", appName)
  }

  @Test
  fun `quantum engine preserves unit probability norm`() = kotlinx.coroutines.test.runTest {
    val engine = com.example.engine.QuantumPhysicsEngine()
    val result = engine.runSimulation(
      stateCount = 200_000L,
      config = com.example.engine.QuantumGateConfig(),
      onProgress = {}
    )
    assertEquals(1.0, result.meanProbabilityNorm, 1e-4)
    assertEquals(1.0, result.meanProbZero + result.meanProbOne, 1e-4)
  }
}
