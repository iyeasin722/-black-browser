package com.example.blackbrowser.engine.api

data class EngineSelectionResult(
    val activeEngine: BrowserEngine,
    val requestedType: EngineType,
    val fallbackOccurred: Boolean,
    val fallbackReason: String? = null,
)

class BrowserEngineFactory(
    private val webViewEngineProvider: () -> BrowserEngine,
    private val chromiumEngineProvider: () -> BrowserEngine,
) {
    companion object {
        val DEFAULT_ENGINE: EngineType = EngineType.WEBVIEW
    }

    fun selectAndInitialize(preferredType: EngineType = DEFAULT_ENGINE): EngineSelectionResult {
        if (preferredType == EngineType.CHROMIUM_FUTURE) {
            val chromium = chromiumEngineProvider()
            if (chromium.isAvailable) {
                val initResult = chromium.initialize()
                if (initResult.isSuccess) {
                    return EngineSelectionResult(
                        activeEngine = chromium,
                        requestedType = preferredType,
                        fallbackOccurred = false,
                    )
                }
                val webView = createInitializedWebViewEngine()
                return EngineSelectionResult(
                    activeEngine = webView,
                    requestedType = preferredType,
                    fallbackOccurred = true,
                    fallbackReason = initResult.exceptionOrNull()?.message
                        ?: "Independent Chromium runtime initialization failed. Safely fell back to Android System WebView.",
                )
            } else {
                val webView = createInitializedWebViewEngine()
                return EngineSelectionResult(
                    activeEngine = webView,
                    requestedType = preferredType,
                    fallbackOccurred = true,
                    fallbackReason = "Independent Chromium runtime is not yet packaged in this build (Phase 2 roadmap). Running verified Android System WebView.",
                )
            }
        }

        val webView = createInitializedWebViewEngine()
        return EngineSelectionResult(
            activeEngine = webView,
            requestedType = EngineType.WEBVIEW,
            fallbackOccurred = false,
        )
    }

    fun availableEngines(): List<BrowserEngine> = listOf(
        webViewEngineProvider(),
        chromiumEngineProvider(),
    )

    private fun createInitializedWebViewEngine(): BrowserEngine {
        val engine = webViewEngineProvider()
        engine.initialize()
        return engine
    }
}
