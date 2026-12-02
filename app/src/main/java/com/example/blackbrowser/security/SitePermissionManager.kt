package com.example.blackbrowser.security

import android.content.Context
import android.net.Uri
import android.os.Build
import android.view.autofill.AutofillManager
import com.example.blackbrowser.engine.api.SitePermissionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap

data class SitePermissionEntry(
    val origin: String,
    val type: SitePermissionType,
    val granted: Boolean,
)

class SitePermissionManager(context: Context) {
    private val prefs = context.getSharedPreferences("black_browser_site_permissions", Context.MODE_PRIVATE)
    private val incognitoGrants = ConcurrentHashMap<String, Boolean>()

    private val _savedPermissions = MutableStateFlow<List<SitePermissionEntry>>(emptyList())
    val savedPermissions: StateFlow<List<SitePermissionEntry>> = _savedPermissions.asStateFlow()

    init {
        reloadSavedPermissions()
    }

    fun normalizeOrigin(rawUrlOrOrigin: String): String {
        val parsed = runCatching { Uri.parse(rawUrlOrOrigin) }.getOrNull()
        val scheme = parsed?.scheme
        val host = parsed?.host
        return if (!scheme.isNullOrBlank() && !host.isNullOrBlank()) {
            val port = if (parsed.port > 0) ":${parsed.port}" else ""
            "$scheme://$host$port"
        } else {
            rawUrlOrOrigin.trim()
        }
    }

    fun getSavedDecision(
        origin: String,
        type: SitePermissionType,
        isIncognito: Boolean,
    ): Boolean? {
        val key = permissionKey(normalizeOrigin(origin), type)
        if (isIncognito) {
            return incognitoGrants[key]
        }
        return if (prefs.contains(key)) prefs.getBoolean(key, false) else null
    }

    fun recordDecision(
        origin: String,
        type: SitePermissionType,
        granted: Boolean,
        isIncognito: Boolean,
    ) {
        val normOrigin = normalizeOrigin(origin)
        val key = permissionKey(normOrigin, type)
        if (isIncognito) {
            incognitoGrants[key] = granted
            return
        }
        prefs.edit().putBoolean(key, granted).apply()
        reloadSavedPermissions()
    }

    fun revokePermission(origin: String, type: SitePermissionType) {
        val key = permissionKey(normalizeOrigin(origin), type)
        prefs.edit().remove(key).apply()
        reloadSavedPermissions()
    }

    fun clearAllSavedPermissions() {
        prefs.edit().clear().apply()
        _savedPermissions.update { emptyList() }
    }

    fun clearIncognitoPermissions() {
        incognitoGrants.clear()
    }

    private fun permissionKey(origin: String, type: SitePermissionType): String {
        return "${type.name}|$origin"
    }

    private fun reloadSavedPermissions() {
        val entries = prefs.all.mapNotNull { (key, value) ->
            val parts = key.split("|", limit = 2)
            if (parts.size != 2 || value !is Boolean) return@mapNotNull null
            val type = runCatching { SitePermissionType.valueOf(parts[0]) }.getOrNull() ?: return@mapNotNull null
            SitePermissionEntry(
                origin = parts[1],
                type = type,
                granted = value,
            )
        }.sortedBy { it.origin }
        _savedPermissions.value = entries
    }
}

data class SystemAutofillStatus(
    val supportedByOs: Boolean,
    val serviceEnabledInSystem: Boolean,
    val providerSummary: String,
)

object SecurityPolicy {
    fun getSystemAutofillStatus(context: Context): SystemAutofillStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return SystemAutofillStatus(
                supportedByOs = false,
                serviceEnabledInSystem = false,
                providerSummary = "Requires Android 8.0 (API 26) or newer",
            )
        }
        val manager = context.getSystemService(AutofillManager::class.java)
        if (manager == null || !manager.isAutofillSupported) {
            return SystemAutofillStatus(
                supportedByOs = false,
                serviceEnabledInSystem = false,
                providerSummary = "System Autofill Framework unavailable on this device",
            )
        }
        val enabled = manager.hasEnabledAutofillServices()
        val componentName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            manager.autofillServiceComponentName?.packageName
        } else {
            null
        }
        return SystemAutofillStatus(
            supportedByOs = true,
            serviceEnabledInSystem = enabled,
            providerSummary = when {
                enabled && !componentName.isNullOrBlank() -> "Active system provider: $componentName"
                enabled -> "Active system password manager enabled"
                else -> "No system Autofill provider selected in Android Settings"
            },
        )
    }
}
