package com.example.blackbrowser.engine.api

data class EngineConfiguration(
    val isIncognito: Boolean = false,
    val javaScriptEnabled: Boolean = true,
    val domStorageEnabled: Boolean = true,
    val cookiesEnabled: Boolean = true,
    val thirdPartyCookiesEnabled: Boolean = false,
    val safeBrowsingEnabled: Boolean = true,
    val adBlockerEnabled: Boolean = true,
    val autofillEnabled: Boolean = true,
    val doNotTrackEnabled: Boolean = true,
    val desktopMode: Boolean = false,
    val textZoomPercent: Int = 100,
    val allowFileAccess: Boolean = false,
    val fastModeEnabled: Boolean = false,
)
