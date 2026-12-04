package com.example.sandbox

enum class SandboxPreset(val label: String) {
    UNRESTRICTED("Unrestricted"),
    BALANCED("Balanced"),
    STRICT("Strict Lock"),
    CUSTOM("Custom")
}

enum class SandboxFilterMode {
    ALL,
    SANDBOXED,
    STRICT,
    UNRESTRICTED
}

/**
 * Per-package restriction profile configuration preparing the policy schema
 * for Android DevicePolicyManager / Managed Profile enforcement.
 */
data class SandboxRestrictionPolicy(
    val networkIsolated: Boolean = false,
    val backgroundRestricted: Boolean = false,
    val sensorsBlocked: Boolean = false,
    val clipboardProtected: Boolean = false,
    val telemetryAuditEnabled: Boolean = false
) {
    val activeRuleCount: Int
        get() = listOf(
            networkIsolated,
            backgroundRestricted,
            sensorsBlocked,
            clipboardProtected,
            telemetryAuditEnabled
        ).count { it }

    val isRestricted: Boolean
        get() = activeRuleCount > 0

    val isolationScorePercent: Int
        get() = (activeRuleCount * 20).coerceIn(0, 100)

    val resolvedPreset: SandboxPreset
        get() = when {
            this == UNRESTRICTED_POLICY -> SandboxPreset.UNRESTRICTED
            this == BALANCED_POLICY -> SandboxPreset.BALANCED
            this == STRICT_POLICY -> SandboxPreset.STRICT
            else -> SandboxPreset.CUSTOM
        }

    fun encodeToBitmask(): Int {
        var mask = 0
        if (networkIsolated) mask = mask or FLAG_NETWORK
        if (backgroundRestricted) mask = mask or FLAG_BACKGROUND
        if (sensorsBlocked) mask = mask or FLAG_SENSORS
        if (clipboardProtected) mask = mask or FLAG_CLIPBOARD
        if (telemetryAuditEnabled) mask = mask or FLAG_TELEMETRY
        return mask
    }

    companion object {
        private const val FLAG_NETWORK = 1 shl 0
        private const val FLAG_BACKGROUND = 1 shl 1
        private const val FLAG_SENSORS = 1 shl 2
        private const val FLAG_CLIPBOARD = 1 shl 3
        private const val FLAG_TELEMETRY = 1 shl 4

        val UNRESTRICTED_POLICY = SandboxRestrictionPolicy()

        val BALANCED_POLICY = SandboxRestrictionPolicy(
            networkIsolated = false,
            backgroundRestricted = true,
            sensorsBlocked = false,
            clipboardProtected = true,
            telemetryAuditEnabled = true
        )

        val STRICT_POLICY = SandboxRestrictionPolicy(
            networkIsolated = true,
            backgroundRestricted = true,
            sensorsBlocked = true,
            clipboardProtected = true,
            telemetryAuditEnabled = true
        )

        fun forPreset(preset: SandboxPreset): SandboxRestrictionPolicy = when (preset) {
            SandboxPreset.UNRESTRICTED -> UNRESTRICTED_POLICY
            SandboxPreset.BALANCED -> BALANCED_POLICY
            SandboxPreset.STRICT -> STRICT_POLICY
            SandboxPreset.CUSTOM -> BALANCED_POLICY
        }

        fun decodeFromBitmask(mask: Int): SandboxRestrictionPolicy = SandboxRestrictionPolicy(
            networkIsolated = (mask and FLAG_NETWORK) != 0,
            backgroundRestricted = (mask and FLAG_BACKGROUND) != 0,
            sensorsBlocked = (mask and FLAG_SENSORS) != 0,
            clipboardProtected = (mask and FLAG_CLIPBOARD) != 0,
            telemetryAuditEnabled = (mask and FLAG_TELEMETRY) != 0
        )
    }
}

data class SandboxEnvironmentStatus(
    val isDeviceOwner: Boolean = false,
    val isProfileOwner: Boolean = false,
    val androidApiLevel: Int = 0
) {
    val postureLabel: String
        get() = when {
            isDeviceOwner -> "DEVICE OWNER ACTIVE"
            isProfileOwner -> "WORK PROFILE OWNER"
            else -> "POLICY STAGING • DPM READY"
        }
}

enum class SandboxViewMode {
    PROFILES,
    SECURITY_REPORT
}

enum class SecurityReportFilter {
    ALL,
    RESTRICTED_ONLY,
    EXPOSED_ONLY
}

enum class PermissionCategory(val tag: String) {
    NETWORK("NET"),
    BACKGROUND("BG"),
    SENSORS("SENS"),
    CLIPBOARD_IPC("IPC"),
    GENERAL("GEN")
}

enum class PermissionAuditStatus {
    RESTRICTED_BY_SANDBOX,
    OS_DENIED,
    GRANTED_EXPOSED
}

enum class PackageRiskLevel(val label: String) {
    SECURED("SECURED"),
    MODERATE("MODERATE"),
    EXPOSED("EXPOSED")
}

data class AuditedPermission(
    val permissionName: String,
    val shortName: String,
    val category: PermissionCategory,
    val status: PermissionAuditStatus,
    val enforcedByRule: String? = null
)

data class PackageSecurityReport(
    val packageName: String,
    val appName: String,
    val policy: SandboxRestrictionPolicy,
    val auditedPermissions: List<AuditedPermission>,
    val restrictedCount: Int,
    val osDeniedCount: Int,
    val exposedGrantedCount: Int,
    val riskLevel: PackageRiskLevel
) {
    val totalPermissions: Int get() = auditedPermissions.size
    val coverageFraction: Float
        get() = if (totalPermissions == 0) {
            1f
        } else {
            ((restrictedCount + osDeniedCount).toFloat() / totalPermissions.toFloat()).coerceIn(0f, 1f)
        }
}

object SandboxSecurityAuditor {

    fun classifyPermission(permissionName: String): PermissionCategory {
        val upper = permissionName.uppercase()
        return when {
            upper.contains("INTERNET") ||
                upper.contains("NETWORK") ||
                upper.contains("WIFI") ||
                upper.contains("BLUETOOTH") ||
                upper.contains("NFC") ||
                upper.contains("NEARBY_") -> PermissionCategory.NETWORK

            upper.contains("WAKE_LOCK") ||
                upper.contains("BOOT_COMPLETED") ||
                upper.contains("FOREGROUND_SERVICE") ||
                upper.contains("ALARM") ||
                upper.contains("BATTERY") ||
                upper.contains("POST_NOTIFICATIONS") ||
                upper.contains("BACKGROUND") -> PermissionCategory.BACKGROUND

            upper.contains("CAMERA") ||
                upper.contains("AUDIO") ||
                upper.contains("LOCATION") ||
                upper.contains("SENSOR") ||
                upper.contains("ACTIVITY_RECOGNITION") ||
                upper.contains("BIOMETRIC") -> PermissionCategory.SENSORS

            upper.contains("QUERY_ALL_PACKAGES") ||
                upper.contains("SYSTEM_ALERT_WINDOW") ||
                upper.contains("USAGE_STATS") ||
                upper.contains("CLIPBOARD") ||
                upper.contains("READ_LOGS") ||
                upper.contains("BIND_") ||
                upper.contains("INSTALL_PACKAGES") -> PermissionCategory.CLIPBOARD_IPC

            else -> PermissionCategory.GENERAL
        }
    }

    fun evaluate(
        app: com.example.engine.InstalledAppInfo,
        policy: SandboxRestrictionPolicy
    ): PackageSecurityReport {
        val audited = app.requestedPermissions.map { perm ->
            val category = classifyPermission(perm.permissionName)
            val enforcedRule = when (category) {
                PermissionCategory.NETWORK -> if (policy.networkIsolated) "Network Isolation" else null
                PermissionCategory.BACKGROUND -> if (policy.backgroundRestricted) "Background Cap" else null
                PermissionCategory.SENSORS -> if (policy.sensorsBlocked) "Sensor Guard" else null
                PermissionCategory.CLIPBOARD_IPC -> if (policy.clipboardProtected) "IPC Guard" else null
                PermissionCategory.GENERAL -> null
            }
            val status = when {
                enforcedRule != null -> PermissionAuditStatus.RESTRICTED_BY_SANDBOX
                !perm.isGrantedByOs -> PermissionAuditStatus.OS_DENIED
                else -> PermissionAuditStatus.GRANTED_EXPOSED
            }
            AuditedPermission(
                permissionName = perm.permissionName,
                shortName = perm.shortName,
                category = category,
                status = status,
                enforcedByRule = enforcedRule
            )
        }.sortedWith(
            compareBy<AuditedPermission> {
                when (it.status) {
                    PermissionAuditStatus.RESTRICTED_BY_SANDBOX -> 0
                    PermissionAuditStatus.GRANTED_EXPOSED -> 1
                    PermissionAuditStatus.OS_DENIED -> 2
                }
            }.thenBy { it.shortName }
        )

        val restrictedCount = audited.count { it.status == PermissionAuditStatus.RESTRICTED_BY_SANDBOX }
        val osDeniedCount = audited.count { it.status == PermissionAuditStatus.OS_DENIED }
        val exposedGrantedCount = audited.count { it.status == PermissionAuditStatus.GRANTED_EXPOSED }

        val sensitiveExposed = audited.count {
            it.status == PermissionAuditStatus.GRANTED_EXPOSED && it.category != PermissionCategory.GENERAL
        }

        val riskLevel = when {
            sensitiveExposed == 0 -> PackageRiskLevel.SECURED
            sensitiveExposed <= 2 || restrictedCount > 0 -> PackageRiskLevel.MODERATE
            else -> PackageRiskLevel.EXPOSED
        }

        return PackageSecurityReport(
            packageName = app.packageName,
            appName = app.appName,
            policy = policy,
            auditedPermissions = audited,
            restrictedCount = restrictedCount,
            osDeniedCount = osDeniedCount,
            exposedGrantedCount = exposedGrantedCount,
            riskLevel = riskLevel
        )
    }
}
