package com.example.blackbrowser

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.blackbrowser.engine.api.BrowserEngine
import com.example.blackbrowser.engine.api.BrowserEngineFactory
import com.example.blackbrowser.engine.api.BrowserEngineSession
import com.example.blackbrowser.engine.api.EngineCapabilities
import com.example.blackbrowser.engine.api.EngineConfiguration
import com.example.blackbrowser.engine.api.EngineEvents
import com.example.blackbrowser.engine.api.EngineFeature
import com.example.blackbrowser.engine.api.EngineType
import com.example.blackbrowser.engine.api.SerializableSessionSnapshot
import com.example.blackbrowser.engine.chromium.ChromiumEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

internal class FakeSession(
    override val sessionId: String,
    override val isIncognito: Boolean,
) : BrowserEngineSession {
    val eventBus = MutableSharedFlow<EngineEvents>(extraBufferCapacity = 16)
    override val events: Flow<EngineEvents> = eventBus

    private val backStack = mutableListOf<String>()
    private var cursor = -1
    var currentTitle: String = "Tab"
    var isDesktop: Boolean = false
    var destroyed: Boolean = false

    override fun initialize(config: EngineConfiguration) {
        isDesktop = config.desktopMode
    }

    override fun loadUrl(url: String) {
        while (backStack.size > cursor + 1) {
            backStack.removeAt(backStack.lastIndex)
        }
        backStack.add(url)
        cursor = backStack.lastIndex
        eventBus.tryEmit(EngineEvents.PageStarted(url))
        eventBus.tryEmit(EngineEvents.NavigationChanged(url, canGoBack(), canGoForward()))
    }

    override fun goBack() {
        if (canGoBack()) {
            cursor--
            val url = backStack[cursor]
            eventBus.tryEmit(EngineEvents.NavigationChanged(url, canGoBack(), canGoForward()))
        }
    }

    override fun goForward() {
        if (canGoForward()) {
            cursor++
            val url = backStack[cursor]
            eventBus.tryEmit(EngineEvents.NavigationChanged(url, canGoBack(), canGoForward()))
        }
    }

    override fun reload() = Unit
    override fun stopLoading() = Unit
    override fun setDesktopMode(enabled: Boolean) { isDesktop = enabled }
    override fun setTextZoom(percent: Int) = Unit
    override fun applyConfiguration(config: EngineConfiguration) = Unit
    override fun findAllAsync(query: String) = Unit
    override fun findNext(forward: Boolean) = Unit
    override fun clearMatches() = Unit
    override fun saveWebArchive(filePath: String, onSaved: (String?) -> Unit) = onSaved(null)
    override fun getCurrentUrl(): String? = backStack.getOrNull(cursor)
    override fun getPageTitle(): String = currentTitle
    override fun canGoBack(): Boolean = cursor > 0
    override fun canGoForward(): Boolean = cursor >= 0 && cursor < backStack.lastIndex

    override fun captureSessionState(): SerializableSessionSnapshot {
        return SerializableSessionSnapshot(
            sessionId = sessionId,
            url = getCurrentUrl().orEmpty(),
            title = currentTitle,
            isDesktopMode = isDesktop,
            isIncognito = isIncognito,
        )
    }

    override fun restoreSessionState(snapshot: SerializableSessionSnapshot): Boolean {
        if (snapshot.url.isNotBlank()) {
            loadUrl(snapshot.url)
            isDesktop = snapshot.isDesktopMode
            currentTitle = snapshot.title
            return true
        }
        return false
    }

    override fun pause() = Unit
    override fun resume() = Unit
    override fun destroy() { destroyed = true }

    @Composable
    override fun RenderViewport(modifier: Modifier, onExitFullscreenRequested: (() -> Unit) -> Unit) = Unit

    @Composable
    override fun RenderFullscreenOverlay(modifier: Modifier) = Unit
}

internal class FakeWebViewEngine : BrowserEngine {
    override val engineType = EngineType.WEBVIEW
    override val displayName = "Fake Verified WebView"
    override val engineVersion = "131.0"
    override val isAvailable = true
    override val capabilities = EngineCapabilities(
        supportsSafeBrowsing = true,
        supportsDesktopMode = true,
        supportsIncognitoIsolation = true,
        supportsFullscreenVideo = true,
        supportsFileUpload = true,
        supportsFindInPage = true,
        supportsTextZoom = true,
        supportsSaveWebArchive = true,
        supportsThirdPartyCookieControl = true,
        supportsRendererCrashRecovery = true,
        supportsContentBlocking = true,
        supportsSystemAutofill = true,
        supportsCustomProtocolHandlers = false,
    )

    var initialized = false
    var incognitoClearedCount = 0
    val createdSessions = mutableListOf<FakeSession>()

    override fun initialize(): Result<Unit> {
        initialized = true
        return Result.success(Unit)
    }

    override fun createSession(
        sessionId: String,
        isIncognito: Boolean,
        configuration: EngineConfiguration,
    ): BrowserEngineSession {
        val s = FakeSession(sessionId, isIncognito)
        s.initialize(configuration)
        createdSessions.add(s)
        return s
    }

    override fun clearBrowsingData(clearCache: Boolean, clearCookies: Boolean, clearStorage: Boolean) = Unit
    override fun clearIncognitoData() { incognitoClearedCount++ }
    override fun shutdown() = Unit
}

class EngineAbstractionAndFactoryTest {

    @Test
    fun `default engine selects verified webview and initializes cleanly`() {
        val fakeWebView = FakeWebViewEngine()
        val factory = BrowserEngineFactory(
            webViewEngineProvider = { fakeWebView },
            chromiumEngineProvider = { ChromiumEngine() },
        )

        val selection = factory.selectAndInitialize()
        assertEquals(EngineType.WEBVIEW, selection.activeEngine.engineType)
        assertFalse(selection.fallbackOccurred)
        assertTrue(fakeWebView.initialized)
    }

    @Test
    fun `selecting unimplemented chromium engine safely falls back to webview`() {
        val fakeWebView = FakeWebViewEngine()
        val chromium = ChromiumEngine()
        assertFalse(chromium.isAvailable)

        val factory = BrowserEngineFactory(
            webViewEngineProvider = { fakeWebView },
            chromiumEngineProvider = { chromium },
        )

        val selection = factory.selectAndInitialize(EngineType.CHROMIUM_FUTURE)
        assertEquals(EngineType.WEBVIEW, selection.activeEngine.engineType)
        assertTrue(selection.fallbackOccurred)
        assertTrue(selection.fallbackReason?.contains("WebView") == true)
    }

    @Test
    fun `session supports url loading, back, forward, and snapshot restoration`() {
        val engine = FakeWebViewEngine()
        engine.initialize()
        val session = engine.createSession("tab-1", isIncognito = false, EngineConfiguration())

        session.loadUrl("https://example.com")
        session.loadUrl("https://developer.android.com")
        assertEquals("https://developer.android.com", session.getCurrentUrl())
        assertTrue(session.canGoBack())
        assertFalse(session.canGoForward())

        session.goBack()
        assertEquals("https://example.com", session.getCurrentUrl())
        assertTrue(session.canGoForward())

        session.goForward()
        assertEquals("https://developer.android.com", session.getCurrentUrl())

        val snapshot = session.captureSessionState()
        val restored = engine.createSession("tab-1", isIncognito = false, EngineConfiguration())
        assertTrue(restored.restoreSessionState(snapshot))
        assertEquals("https://developer.android.com", restored.getCurrentUrl())
    }

    @Test
    fun `engine capability gating reports unsupported future features accurately`() {
        val engine = FakeWebViewEngine()
        assertTrue(engine.capabilities.isSupported(EngineFeature.CONTENT_BLOCKING))
        assertTrue(engine.capabilities.isSupported(EngineFeature.SYSTEM_AUTOFILL))
        assertFalse(engine.capabilities.isSupported(EngineFeature.CUSTOM_PROTOCOL_HANDLERS))
        assertTrue(engine.capabilities.unsupportedReason(EngineFeature.CUSTOM_PROTOCOL_HANDLERS)?.contains("Phase 3") == true)
    }
}
