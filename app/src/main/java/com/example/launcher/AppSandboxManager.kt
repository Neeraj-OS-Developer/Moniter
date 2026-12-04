package com.example.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.engine.ExternalApkInfo
import com.example.engine.InstalledAppInfo
import com.example.engine.LaunchBenchmarkRecord
import com.example.engine.QuantumNativeBridge
import com.example.telemetry.HardwareTelemetryReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Manages installed application discovery, timed app launches with RAM delta profiling,
 * and external `.apk` staging, manifest inspection, and PackageInstaller launching via FileProvider.
 */
class AppSandboxManager(
    private val context: Context,
    private val telemetryReader: HardwareTelemetryReader
) {

    suspend fun loadInstalledApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val seenPackages = HashSet<String>()
        val apps = mutableListOf<InstalledAppInfo>()

        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || !seenPackages.add(pkg)) continue

            val appName = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
            val icon = runCatching { info.loadIcon(pm) }.getOrNull()
            val pkgInfo = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(
                        pkg,
                        PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
                }
            }.getOrNull()

            val appInfo = pkgInfo?.applicationInfo
            val flags = appInfo?.flags ?: 0
            val isSystem = (flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val version = pkgInfo?.versionName ?: "1.0"

            val rawPerms = pkgInfo?.requestedPermissions ?: emptyArray()
            val rawFlags = pkgInfo?.requestedPermissionsFlags ?: IntArray(0)
            val permissions = rawPerms.mapIndexed { idx, permName ->
                val granted = idx < rawFlags.size &&
                    (rawFlags[idx] and android.content.pm.PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
                val shortLabel = permName.substringAfterLast('.')
                com.example.engine.AppPermissionInfo(
                    permissionName = permName,
                    shortName = shortLabel,
                    isGrantedByOs = granted
                )
            }

            apps.add(
                InstalledAppInfo(
                    appName = appName,
                    packageName = pkg,
                    versionName = version,
                    isSystemApp = isSystem,
                    icon = icon,
                    uid = appInfo?.uid ?: 0,
                    targetSdk = appInfo?.targetSdkVersion ?: 0,
                    requestedPermissions = permissions
                )
            )
        }

        apps.sortedWith(compareBy<InstalledAppInfo> { it.isSystemApp }.thenBy { it.appName.lowercase() })
    }

    suspend fun launchAndBenchmarkApp(
        appName: String,
        packageName: String
    ): LaunchBenchmarkRecord? = withContext(Dispatchers.Main) {
        val ramBefore = telemetryReader.readUsedRamMb()
        val startMs = SystemClock.elapsedRealtime()

        var launchedViaJni = false
        var launched = false

        if (QuantumNativeBridge.isNativeLoaded) {
            launched = runCatching {
                QuantumNativeBridge.nativeLaunchAndroidPackage(context, packageName)
            }.getOrDefault(false)
            launchedViaJni = launched
        }

        if (!launched) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                ?: return@withContext null
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            launched = runCatching {
                context.startActivity(launchIntent)
                true
            }.getOrDefault(false)
        }

        if (!launched) return@withContext null

        val dispatchLatencyMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)

        // Allow Android ActivityManager a brief window to allocate target process memory
        delay(450L)
        val ramAfter = telemetryReader.readUsedRamMb()

        LaunchBenchmarkRecord(
            appName = appName,
            packageName = packageName,
            launchLatencyMs = dispatchLatencyMs,
            ramBeforeMb = ramBefore,
            ramAfterMb = ramAfter,
            ramDeltaMb = ramAfter - ramBefore,
            launchedViaJni = launchedViaJni
        )
    }

    suspend fun stageExternalApk(uri: Uri): ExternalApkInfo? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val displayName = queryDisplayName(uri) ?: "external_test_${System.currentTimeMillis()}.apk"
        val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }

        val apkDir = File(context.cacheDir, "apks").apply { mkdirs() }
        // Clean up older staged APKs to avoid unbounded cache growth
        apkDir.listFiles()?.forEach { it.delete() }

        val stagedFile = File(apkDir, safeName)
        val copied = runCatching {
            resolver.openInputStream(uri)?.use { input ->
                stagedFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } != null
        }.getOrDefault(false)

        if (!copied || !stagedFile.exists()) return@withContext null

        val pm = context.packageManager
        val archiveInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    stagedFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(stagedFile.absolutePath, 0)
            }
        }.getOrNull()

        val archiveAppInfo = archiveInfo?.applicationInfo?.apply {
            sourceDir = stagedFile.absolutePath
            publicSourceDir = stagedFile.absolutePath
        }

        val label = archiveAppInfo?.let { runCatching { pm.getApplicationLabel(it).toString() }.getOrNull() }
            ?: safeName.removeSuffix(".apk")
        val pkgName = archiveInfo?.packageName
        val versionName = archiveInfo?.versionName
        val isInstalled = pkgName != null && isPackageInstalled(pkgName)

        ExternalApkInfo(
            fileName = safeName,
            stagedFilePath = stagedFile.absolutePath,
            fileSizeBytes = stagedFile.length(),
            appLabel = label,
            packageName = pkgName,
            versionName = versionName,
            isAlreadyInstalled = isInstalled
        )
    }

    fun isPackageInstalled(packageName: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createUnknownSourcesSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createApkInstallIntent(stagedFilePath: String): Intent? {
        val file = File(stagedFilePath)
        if (!file.exists()) return null

        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createAppDetailsSettingsIntent(packageName: String): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val col = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (col >= 0) cursor.getString(col) else null
            } else {
                null
            }
        }
    }.getOrNull()
}
