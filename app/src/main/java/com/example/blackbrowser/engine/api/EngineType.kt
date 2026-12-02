package com.example.blackbrowser.engine.api

enum class EngineType(
    val id: String,
    val displayName: String,
) {
    WEBVIEW(
        id = "webview",
        displayName = "Android System WebView (Chromium)",
    ),
    CHROMIUM_FUTURE(
        id = "chromium_future",
        displayName = "Independent Chromium Engine (Phase 2)",
    ),
}
