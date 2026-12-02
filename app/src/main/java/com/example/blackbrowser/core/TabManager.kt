package com.example.blackbrowser.core

import com.example.blackbrowser.engine.api.BrowserEngine
import com.example.blackbrowser.engine.api.BrowserEngineSession
import com.example.blackbrowser.engine.api.EngineConfiguration
import com.example.blackbrowser.engine.api.SecurityStatus
import com.example.blackbrowser.engine.api.SerializableSessionSnapshot
import java.util.UUID

data class TabRecord(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New Tab",
    val url: String = "",
    val isIncognito: Boolean = false,
    val isDesktopMode: Boolean = false,
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val securityStatus: SecurityStatus = SecurityStatus.INTERNAL_HOME,
    val blockedTrackersCount: Int = 0,
    val isSuspended: Boolean = false,
    val lastActivatedAt: Long = System.currentTimeMillis(),
    val snapshot: SerializableSessionSnapshot? = null,
    val session: BrowserEngineSession? = null,
)

/**
 * Memory-aware multi-tab coordinator.
 * Keeps at most [MAX_LIVE_SESSIONS] active rendering sessions in RAM on 3GB-6GB devices,
 * suspending older background tabs into [SerializableSessionSnapshot]s.
 */
class TabManager {
    companion object {
        const val MAX_LIVE_SESSIONS = 4
    }

    fun enforceMemoryBudget(
        tabs: List<TabRecord>,
        activeTabId: String,
    ): List<TabRecord> {
        val liveBackgroundTabs = tabs
            .filter { it.id != activeTabId && it.session != null }
            .sortedByDescending { it.lastActivatedAt }

        val allowedBackgroundCount = (MAX_LIVE_SESSIONS - 1).coerceAtLeast(1)
        if (liveBackgroundTabs.size <= allowedBackgroundCount) {
            return tabs
        }

        val idsToSuspend = liveBackgroundTabs.drop(allowedBackgroundCount).map { it.id }.toSet()
        return tabs.map { tab ->
            if (tab.id in idsToSuspend && tab.session != null) {
                val captured = tab.session.captureSessionState()
                tab.session.destroy()
                tab.copy(
                    isSuspended = true,
                    snapshot = captured,
                    session = null,
                )
            } else {
                tab
            }
        }
    }

    fun ensureSessionForTab(
        tab: TabRecord,
        engine: BrowserEngine,
        config: EngineConfiguration,
    ): TabRecord {
        if (tab.session != null) {
            tab.session.resume()
            return tab.copy(
                isSuspended = false,
                lastActivatedAt = System.currentTimeMillis(),
            )
        }
        val newSession = engine.createSession(
            sessionId = tab.id,
            isIncognito = tab.isIncognito,
            configuration = config.copy(desktopMode = tab.isDesktopMode),
        )
        val snap = tab.snapshot
        if (snap != null && snap.url.isNotBlank() && !snap.url.startsWith("blackbrowser://")) {
            newSession.restoreSessionState(snap)
        } else if (tab.url.isNotBlank() && !tab.url.startsWith("blackbrowser://")) {
            newSession.loadUrl(tab.url)
        }
        return tab.copy(
            session = newSession,
            isSuspended = false,
            lastActivatedAt = System.currentTimeMillis(),
        )
    }
}
