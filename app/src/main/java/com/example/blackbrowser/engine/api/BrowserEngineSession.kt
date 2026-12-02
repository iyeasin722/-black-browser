package com.example.blackbrowser.engine.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.Flow

data class SerializableSessionSnapshot(
    val sessionId: String,
    val url: String,
    val title: String,
    val isDesktopMode: Boolean,
    val isIncognito: Boolean,
    val opaqueStateBytes: ByteArray? = null,
    val capturedAtMillis: Long = System.currentTimeMillis(),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SerializableSessionSnapshot) return false
        return sessionId == other.sessionId &&
            url == other.url &&
            title == other.title &&
            isDesktopMode == other.isDesktopMode &&
            isIncognito == other.isIncognito &&
            opaqueStateBytes.contentEquals(other.opaqueStateBytes) &&
            capturedAtMillis == other.capturedAtMillis
    }

    override fun hashCode(): Int {
        var result = sessionId.hashCode()
        result = 31 * result + url.hashCode()
        result = 31 * result + title.hashCode()
        result = 31 * result + isDesktopMode.hashCode()
        result = 31 * result + isIncognito.hashCode()
        result = 31 * result + (opaqueStateBytes?.contentHashCode() ?: 0)
        result = 31 * result + capturedAtMillis.hashCode()
        return result
    }
}

interface BrowserEngineSession {
    val sessionId: String
    val isIncognito: Boolean
    val events: Flow<EngineEvents>

    fun initialize(config: EngineConfiguration)
    fun loadUrl(url: String)
    fun goBack()
    fun goForward()
    fun reload()
    fun stopLoading()
    fun setDesktopMode(enabled: Boolean)
    fun setTextZoom(percent: Int)
    fun applyConfiguration(config: EngineConfiguration)
    fun findAllAsync(query: String)
    fun findNext(forward: Boolean)
    fun clearMatches()
    fun saveWebArchive(filePath: String, onSaved: (savedPath: String?) -> Unit)

    fun getCurrentUrl(): String?
    fun getPageTitle(): String?
    fun canGoBack(): Boolean
    fun canGoForward(): Boolean

    fun captureSessionState(): SerializableSessionSnapshot
    fun restoreSessionState(snapshot: SerializableSessionSnapshot): Boolean

    fun pause()
    fun resume()
    fun destroy()

    @Composable
    fun RenderViewport(
        modifier: Modifier,
        onExitFullscreenRequested: (() -> Unit) -> Unit,
    )

    @Composable
    fun RenderFullscreenOverlay(modifier: Modifier)
}
