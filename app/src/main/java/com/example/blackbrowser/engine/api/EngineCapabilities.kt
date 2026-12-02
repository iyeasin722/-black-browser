package com.example.blackbrowser.engine.api

enum class EngineFeature(val label: String) {
    SAFE_BROWSING("Safe Browsing"),
    DESKTOP_MODE("Desktop Site Mode"),
    INCOGNITO_ISOLATION("Incognito Isolation"),
    FULLSCREEN_VIDEO("Fullscreen HTML5 Video"),
    FILE_UPLOAD("File Upload Chooser"),
    FIND_IN_PAGE("Find in Page"),
    TEXT_ZOOM("Text Zoom Scaling"),
    SAVE_WEB_ARCHIVE("Save Page Offline"),
    THIRD_PARTY_COOKIE_CONTROL("Third-Party Cookie Control"),
    RENDERER_CRASH_RECOVERY("Renderer Crash Recovery"),
    CONTENT_BLOCKING("EasyList Ad & Tracker Blocker"),
    SYSTEM_AUTOFILL("Android System Autofill"),
    CUSTOM_PROTOCOL_HANDLERS("Custom Protocol Handlers (Phase 3)"),
}

data class EngineCapabilities(
    val supportsSafeBrowsing: Boolean,
    val supportsDesktopMode: Boolean,
    val supportsIncognitoIsolation: Boolean,
    val supportsFullscreenVideo: Boolean,
    val supportsFileUpload: Boolean,
    val supportsFindInPage: Boolean,
    val supportsTextZoom: Boolean,
    val supportsSaveWebArchive: Boolean,
    val supportsThirdPartyCookieControl: Boolean,
    val supportsRendererCrashRecovery: Boolean,
    val supportsContentBlocking: Boolean,
    val supportsSystemAutofill: Boolean,
    val supportsCustomProtocolHandlers: Boolean = false,
) {
    fun isSupported(feature: EngineFeature): Boolean = when (feature) {
        EngineFeature.SAFE_BROWSING -> supportsSafeBrowsing
        EngineFeature.DESKTOP_MODE -> supportsDesktopMode
        EngineFeature.INCOGNITO_ISOLATION -> supportsIncognitoIsolation
        EngineFeature.FULLSCREEN_VIDEO -> supportsFullscreenVideo
        EngineFeature.FILE_UPLOAD -> supportsFileUpload
        EngineFeature.FIND_IN_PAGE -> supportsFindInPage
        EngineFeature.TEXT_ZOOM -> supportsTextZoom
        EngineFeature.SAVE_WEB_ARCHIVE -> supportsSaveWebArchive
        EngineFeature.THIRD_PARTY_COOKIE_CONTROL -> supportsThirdPartyCookieControl
        EngineFeature.RENDERER_CRASH_RECOVERY -> supportsRendererCrashRecovery
        EngineFeature.CONTENT_BLOCKING -> supportsContentBlocking
        EngineFeature.SYSTEM_AUTOFILL -> supportsSystemAutofill
        EngineFeature.CUSTOM_PROTOCOL_HANDLERS -> supportsCustomProtocolHandlers
    }

    fun unsupportedReason(feature: EngineFeature): String? {
        if (isSupported(feature)) return null
        return when (feature) {
            EngineFeature.CUSTOM_PROTOCOL_HANDLERS ->
                "Custom protocol handlers are scheduled for Phase 3 of the Hybrid Engine Roadmap."
            EngineFeature.SAFE_BROWSING ->
                "Safe Browsing requires Android 8.0 (API 26) or newer on this device."
            EngineFeature.SYSTEM_AUTOFILL ->
                "Android Autofill Framework requires Android 8.0 (API 26) or newer."
            else ->
                "${feature.label} is not supported by the active browser engine."
        }
    }
}
