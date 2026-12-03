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
