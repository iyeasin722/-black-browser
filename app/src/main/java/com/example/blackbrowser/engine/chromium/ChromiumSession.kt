package com.example.blackbrowser.engine.chromium

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.blackbrowser.engine.api.BrowserEngineSession
import com.example.blackbrowser.engine.api.EngineConfiguration
import com.example.blackbrowser.engine.api.EngineEvents
import com.example.blackbrowser.engine.api.SerializableSessionSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Future Phase 2 Chromium session stub.
 * Intentionally NOT IMPLEMENTED and NEVER wraps android.webkit.WebView.
 */
class ChromiumSession(
    override val sessionId: String,
    override val isIncognito: Boolean,
) : BrowserEngineSession {

    override val events: Flow<EngineEvents> = emptyFlow()

    override fun initialize(config: EngineConfiguration) {
        throw UnsupportedOperationException(NOT_IMPLEMENTED_MESSAGE)
    }

    override fun loadUrl(url: String) {
        throw UnsupportedOperationException(NOT_IMPLEMENTED_MESSAGE)
    }

    override fun goBack() = Unit
    override fun goForward() = Unit
    override fun reload() = Unit
    override fun stopLoading() = Unit
    override fun setDesktopMode(enabled: Boolean) = Unit
    override fun setTextZoom(percent: Int) = Unit
    override fun applyConfiguration(config: EngineConfiguration) = Unit
    override fun findAllAsync(query: String) = Unit
    override fun findNext(forward: Boolean) = Unit
    override fun clearMatches() = Unit

    override fun saveWebArchive(filePath: String, onSaved: (String?) -> Unit) {
        onSaved(null)
    }

    override fun getCurrentUrl(): String? = null
    override fun getPageTitle(): String? = null
    override fun canGoBack(): Boolean = false
    override fun canGoForward(): Boolean = false

    override fun captureSessionState(): SerializableSessionSnapshot {
        return SerializableSessionSnapshot(
            sessionId = sessionId,
            url = "",
            title = "",
            isDesktopMode = false,
            isIncognito = isIncognito,
        )
    }

    override fun restoreSessionState(snapshot: SerializableSessionSnapshot): Boolean = false

    override fun pause() = Unit
    override fun resume() = Unit
    override fun destroy() = Unit

    @Composable
    override fun RenderViewport(
        modifier: Modifier,
        onExitFullscreenRequested: (() -> Unit) -> Unit,
    ) {
        // Not implemented: Independent Chromium compositor surface is unavailable in Phase 1.
    }

    @Composable
    override fun RenderFullscreenOverlay(modifier: Modifier) {
        // Not implemented.
    }

    companion object {
        private const val NOT_IMPLEMENTED_MESSAGE =
            "ChromiumSession is NOT IMPLEMENTED. Phase 1 uses Android System WebView."
    }
}
