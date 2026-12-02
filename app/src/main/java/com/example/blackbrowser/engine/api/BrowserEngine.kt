package com.example.blackbrowser.engine.api

interface BrowserEngine {
    val engineType: EngineType
    val displayName: String
    val engineVersion: String
    val isAvailable: Boolean
    val capabilities: EngineCapabilities

    fun initialize(): Result<Unit>

    fun createSession(
        sessionId: String,
        isIncognito: Boolean,
        configuration: EngineConfiguration,
    ): BrowserEngineSession

    fun clearBrowsingData(
        clearCache: Boolean,
        clearCookies: Boolean,
        clearStorage: Boolean,
    )

    fun clearIncognitoData()

    fun shutdown()
}
