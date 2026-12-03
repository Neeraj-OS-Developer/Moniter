package com.example.sandbox

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sandboxDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "quantum_app_sandbox_policies"
)

/**
 * Persists per-package restriction profiles in Jetpack DataStore and inspects the
 * Android DevicePolicyManager posture to prepare the management sandbox foundation.
 */
class SandboxPolicyStore(private val context: Context) {

    private companion object {
        const val KEY_PREFIX = "pkg_policy_"
    }

    val policiesFlow: Flow<Map<String, SandboxRestrictionPolicy>> =
        context.sandboxDataStore.data.map { prefs ->
            val result = mutableMapOf<String, SandboxRestrictionPolicy>()
            prefs.asMap().forEach { (key, value) ->
                if (key.name.startsWith(KEY_PREFIX) && value is Int && value != 0) {
                    val packageName = key.name.removePrefix(KEY_PREFIX)
                    result[packageName] = SandboxRestrictionPolicy.decodeFromBitmask(value)
                }
            }
            result
        }

    fun inspectEnvironmentStatus(): SandboxEnvironmentStatus {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        val pkg = context.packageName
        val isDeviceOwner = runCatching { dpm?.isDeviceOwnerApp(pkg) == true }.getOrDefault(false)
        val isProfileOwner = runCatching { dpm?.isProfileOwnerApp(pkg) == true }.getOrDefault(false)

        return SandboxEnvironmentStatus(
            isDeviceOwner = isDeviceOwner,
            isProfileOwner = isProfileOwner,
            androidApiLevel = Build.VERSION.SDK_INT
        )
    }

    suspend fun setPackagePolicy(packageName: String, policy: SandboxRestrictionPolicy) {
        val key = intPreferencesKey("$KEY_PREFIX$packageName")
        val mask = policy.encodeToBitmask()
        context.sandboxDataStore.edit { prefs ->
            if (mask == 0) {
                prefs.remove(key)
            } else {
                prefs[key] = mask
            }
        }
    }

    suspend fun resetAllPolicies() {
        context.sandboxDataStore.edit { prefs ->
            val keysToRemove = prefs.asMap().keys.filter { it.name.startsWith(KEY_PREFIX) }
            keysToRemove.forEach { prefs.remove(it) }
        }
    }
}
