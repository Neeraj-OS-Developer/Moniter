package com.example.engine

import android.content.Context

/**
 * JNI bridge to `libquantum_core.so` built from `rust_core/src/lib.rs` via `cargo-ndk`.
 *
 * When the native `.so` is packaged (e.g., via GitHub Actions `build_apk.yml`), all quantum
 * workloads, `/sys/` reads, and package launches can run directly through the Rust Rayon core.
 * If the `.so` is absent in a pure-Gradle preview build, [isNativeLoaded] gracefully reports false
 * and [QuantumPhysicsEngine] transparently executes the identical multi-core algorithm on JVM threads.
 */
object QuantumNativeBridge {

    val isNativeLoaded: Boolean = try {
        System.loadLibrary("quantum_core")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    } catch (_: SecurityException) {
        false
    }

    @JvmStatic
    external fun nativeGetEngineBanner(): String

    @JvmStatic
    external fun nativeRunQuantumBenchmark(
        stateCount: Long,
        gateMask: Int,
        phaseRadians: Double
    ): String

    @JvmStatic
    external fun nativeReadSysfsTelemetryJson(): String

    @JvmStatic
    external fun nativeLaunchAndroidPackage(
        context: Context,
        packageName: String
    ): Boolean

    fun getBannerOrFallback(): String {
        return if (isNativeLoaded) {
            runCatching { nativeGetEngineBanner() }
                .getOrDefault("Rust Rayon JNI")
        } else {
            val cores = Runtime.getRuntime().availableProcessors()
            "Kotlin Parallel Engine ($cores cores • JNI Ready)"
        }
    }
}
