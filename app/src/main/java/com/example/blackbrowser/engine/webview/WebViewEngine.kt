package com.example.blackbrowser.engine.webview

import android.content.Context
import android.os.Build
import com.example.blackbrowser.engine.api.BrowserEngine
import com.example.blackbrowser.engine.api.BrowserEngineSession
import com.example.blackbrowser.engine.api.EngineCapabilities
import com.example.blackbrowser.engine.api.EngineConfiguration
import com.example.blackbrowser.engine.api.EngineType
import com.example.blackbrowser.security.adblock.AdBlockFilterEngine

class WebViewEngine(
    private val context: Context,
    private val adBlockEngine: AdBlockFilterEngine,
) : BrowserEngine {

    override val engineType: EngineType = EngineType.WEBVIEW
    override val displayName: String = "Android System WebView (Chromium)"

    override val engineVersion: String by lazy {
        WebViewAdapter.resolveWebViewVersion(context)
    }

    override val isAvailable: Boolean = true

    override val capabilities: EngineCapabilities = EngineCapabilities(
        supportsSafeBrowsing = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
        supportsDesktopMode = true,
        supportsIncognitoIsolation = true,
        supportsFullscreenVideo = true,
        supportsFileUpload = true,
        supportsFindInPage = true,
        supportsTextZoom = true,
        supportsSaveWebArchive = true,
        supportsThirdPartyCookieControl = true,
        supportsRendererCrashRecovery = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
        supportsContentBlocking = true,
        supportsSystemAutofill = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
        supportsCustomProtocolHandlers = false,
    )

    override fun initialize(): Result<Unit> {
        return runCatching {
            // Ensure remote WebView debugging is always disabled in production builds.
            WebViewAdapter.setRemoteDebuggingEnabled(false)
            adBlockEngine.loadFromRawResource(context)
        }
    }

    override fun createSession(
        sessionId: String,
        isIncognito: Boolean,
        configuration: EngineConfiguration,
    ): BrowserEngineSession {
        return WebViewSession(
            context = context,
            sessionId = sessionId,
            isIncognito = isIncognito,
            adBlockEngine = adBlockEngine,
            initialConfig = configuration,
        ).apply {
            initialize(configuration)
        }
    }

    override fun clearBrowsingData(
        clearCache: Boolean,
        clearCookies: Boolean,
        clearStorage: Boolean,
    ) {
        WebViewAdapter.clearBrowsingData(
            context = context,
            clearCache = clearCache,
            clearCookies = clearCookies,
            clearStorage = clearStorage,
        )
    }

    override fun clearIncognitoData() {
        WebViewAdapter.clearIncognitoData(context)
    }

    override fun shutdown() {
        // System WebView engine lifecycle is managed per session.
    }
}
