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

## GitHub Actions Deployment Guide (Zero Local Setup)

1. **Create a GitHub repository** (public or private) and push all project files to the `main` branch:
   ```bash
   git init
   git add .
   git commit -m "Initial QuantumCore Rust JNI + Compose build"
   git branch -M main
   git remote add origin https://github.com/<your-username>/quantumcore-android.git
   git push -u origin main
   ```
2. **Trigger or monitor the build**:
   - Open your repository on GitHub and click the **Actions** tab.
   - Select **Build QuantumCore Android APK (Rust NDK + Compose)**.
   - The workflow runs automatically on every push to `main`, or click **Run workflow** (`workflow_dispatch`) to trigger manually.
3. **Download & install the `.apk` on your Android phone**:
   - Once the workflow completes with a green checkmark, open the completed run.
   - Scroll down to **Artifacts** and download **QuantumCore-Android-APK**.
   - Unzip the downloaded archive to extract `app-debug.apk` (bundled with `libquantum_core.so` for `arm64-v8a`, `armeabi-v7a`, and `x86_64`).
   - Transfer `app-debug.apk` to your Android phone (or download directly on mobile) and tap to install.
