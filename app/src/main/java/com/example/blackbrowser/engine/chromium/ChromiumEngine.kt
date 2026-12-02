package com.example.blackbrowser.engine.chromium

import com.example.blackbrowser.engine.api.BrowserEngine
import com.example.blackbrowser.engine.api.BrowserEngineSession
import com.example.blackbrowser.engine.api.EngineCapabilities
import com.example.blackbrowser.engine.api.EngineConfiguration
import com.example.blackbrowser.engine.api.EngineType

/**
 * Phase 2+ Independent Chromium-based Browser Engine module.
 *
 * IMPORTANT:
 * - Marked as NOT IMPLEMENTED in Phase 1.
 * - Does NOT silently wrap android.webkit.WebView.
 * - BrowserEngineFactory checks [isAvailable] and safely uses WebViewEngine until
 *   the native Chromium runtime is built and verified.
 */
class ChromiumEngine(
    @Suppress("unused")
    private val chromiumConfig: ChromiumEngineConfiguration = ChromiumEngineConfiguration(),
) : BrowserEngine {

    override val engineType: EngineType = EngineType.CHROMIUM_FUTURE
    override val displayName: String = "Independent Chromium Engine (Not Implemented)"
    override val engineVersion: String = "Phase 2 Roadmap — Unpackaged"

    override val isAvailable: Boolean
        get() = ChromiumAdapter.isNativeLibraryPackaged()

    override val capabilities: EngineCapabilities = EngineCapabilities(
        supportsSafeBrowsing = false,
        supportsDesktopMode = false,
        supportsIncognitoIsolation = false,
        supportsFullscreenVideo = false,
        supportsFileUpload = false,
        supportsFindInPage = false,
        supportsTextZoom = false,
        supportsSaveWebArchive = false,
        supportsThirdPartyCookieControl = false,
        supportsRendererCrashRecovery = false,
        supportsContentBlocking = false,
        supportsSystemAutofill = false,
        supportsCustomProtocolHandlers = false,
    )

    override fun initialize(): Result<Unit> {
        return if (isAvailable) {
            Result.failure(UnsupportedOperationException("Native Chromium bootstrap not implemented."))
        } else {
            Result.failure(
                IllegalStateException(ChromiumAdapter.getIntegrationStatusSummary()),
            )
        }
    }

    override fun createSession(
        sessionId: String,
        isIncognito: Boolean,
        configuration: EngineConfiguration,
    ): BrowserEngineSession {
        throw UnsupportedOperationException(
            "Cannot create ChromiumSession: Independent Chromium runtime is NOT IMPLEMENTED.",
        )
    }

    override fun clearBrowsingData(
        clearCache: Boolean,
        clearCookies: Boolean,
        clearStorage: Boolean,
    ) = Unit

    override fun clearIncognitoData() = Unit

    override fun shutdown() = Unit
}
