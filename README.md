# QuantumCore — Rust JNI Quantum Engine, Hardware Profiler & APK Launcher

Hybrid **Rust Core (`rayon` + `num-complex` + `jni`) + Android Jetpack Compose (JNI)** architecture engineered for clean, reproducible APK builds in GitHub Actions and immediate preview in Android Studio.

## Architecture Overview

```text
.
├── .github/
│   └── workflows/
│       └── build_apk.yml             # Automated Rust NDK + Gradle APK CI/CD
├── rust_core/
│   ├── Cargo.toml                    # rayon, num-complex, jni, serde_json (cdylib)
│   └── src/
│       └── lib.rs                    # Multi-core Quantum Engine, /sys/ readers & JNI bridge
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml       # Scoped <queries>, REQUEST_INSTALL_PACKAGES, FileProvider
│       ├── res/xml/file_paths.xml    # FileProvider paths for staged external .apk files
│       └── java/com/example/
│           ├── MainActivity.kt
│           ├── engine/
│           │   ├── QuantumModels.kt
│           │   ├── QuantumNativeBridge.kt
│           │   └── QuantumPhysicsEngine.kt
│           ├── telemetry/
│           │   └── HardwareTelemetryReader.kt
│           ├── launcher/
│           │   └── AppSandboxManager.kt
│           └── ui/
│               ├── QuantumDashboardViewModel.kt
│               ├── components/QuantumCanvasVisuals.kt
│               ├── screens/QuantumEngineScreen.kt
│               ├── screens/AppLauncherScreen.kt
│               └── theme/{Color,Theme,Type}.kt
├── build.gradle.kts
├── settings.gradle.kts
└── gradle/libs.versions.toml
```

## GitHub Actions Release Pipeline (APK + AAB)

1. **Push all project files to GitHub** on the `main` branch:
   ```bash
   git init
   git add .
   git commit -m "Initial QuantumCore Rust JNI + Compose release pipeline"
   git branch -M main
   git remote add origin https://github.com/<your-username>/quantumcore-android.git
   git push -u origin main
   ```
2. **Optional — Use your own Play Store signing keystore**:
   - In GitHub Repository **Settings → Secrets and variables → Actions**, you may optionally add:
     - `RELEASE_KEYSTORE_BASE64` (base64-encoded JKS with key alias `upload`)
     - `RELEASE_STORE_PASSWORD`
     - `RELEASE_KEY_PASSWORD`
   - If not configured, the workflow automatically generates a valid 2048-bit RSA release upload keystore so builds succeed immediately with zero setup.
3. **Run & download Release APK + AAB**:
   - Open the **Actions** tab → **QuantumCore Release Build (APK + AAB)** (runs automatically on `push`, tag `v*`, or via **Run workflow**).
   - Download **QuantumCore-Release-APK** (for direct phone installation), **QuantumCore-Release-AAB** (for Google Play Console), or **QuantumCore-Release-APK-and-AAB** (both + `SHA256SUMS.txt`).
   - Pushing a tag like `v1.0.0` (or enabling **Publish Release APK & AAB to GitHub Releases** in manual dispatch) also creates a GitHub Release with both files attached.
