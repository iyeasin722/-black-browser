package com.example.blackbrowser.engine.api

import android.graphics.Bitmap
import android.net.Uri

enum class SecurityStatus {
    SECURE_HTTPS,
    INSECURE_HTTP,
    INTERNAL_HOME,
    WARNING_SSL,
}

enum class NetworkErrorCategory {
    NO_INTERNET,
    DNS_FAILURE,
    TIMEOUT,
    WEBSITE_UNAVAILABLE,
    HTTP_ERROR,
}

enum class SitePermissionType {
    CAMERA,
    MICROPHONE,
    LOCATION,
    PROTECTED_MEDIA,
}

enum class JsDialogType {
    ALERT,
    CONFIRM,
    PROMPT,
}

data class SslCertificateSummary(
    val failingUrl: String,
    val host: String,
    val primaryErrorLabel: String,
    val issuedTo: String,
    val issuedBy: String,
    val validUntil: String,
)

sealed interface EngineEvents {
    data class PageStarted(val url: String) : EngineEvents
    data class PageProgressChanged(val progress: Int) : EngineEvents
    data class PageCompleted(val url: String, val title: String?) : EngineEvents
    data class NavigationChanged(
        val url: String,
        val canGoBack: Boolean,
        val canGoForward: Boolean,
    ) : EngineEvents

    data class TitleReceived(val title: String) : EngineEvents
    data class FaviconReceived(val url: String, val icon: Bitmap) : EngineEvents
    data class SecurityStateChanged(val status: SecurityStatus, val host: String) : EngineEvents

    data class DownloadRequested(
        val url: String,
        val userAgent: String,
        val contentDisposition: String?,
        val mimeType: String?,
        val contentLength: Long,
    ) : EngineEvents

    data class PermissionRequested(
        val origin: String,
        val requestedTypes: Set<SitePermissionType>,
        val onDecision: (granted: Boolean) -> Unit,
    ) : EngineEvents

    data class GeolocationRequested(
        val origin: String,
        val onDecision: (granted: Boolean, retain: Boolean) -> Unit,
    ) : EngineEvents

    data class SslErrorOccurred(
        val summary: SslCertificateSummary,
    ) : EngineEvents

    data class SafeBrowsingBlocked(
        val url: String,
        val threatTypeLabel: String,
    ) : EngineEvents

    data class RendererCrashed(
        val didCrash: Boolean,
        val url: String?,
    ) : EngineEvents

    data class NetworkError(
        val failingUrl: String,
        val category: NetworkErrorCategory,
        val errorCode: Int,
        val description: String,
    ) : EngineEvents

    data class UnsupportedSchemeBlocked(
        val url: String,
        val scheme: String,
    ) : EngineEvents

    data class ExternalAppRequested(
        val url: String,
        val scheme: String,
    ) : EngineEvents

    data object FullscreenMediaRequested : EngineEvents
    data object FullscreenMediaExited : EngineEvents

    data class OpenNewTabRequested(
        val url: String,
        val isIncognito: Boolean,
    ) : EngineEvents

    data class JsDialogRequested(
        val type: JsDialogType,
        val originUrl: String,
        val message: String,
        val defaultPromptValue: String?,
        val onConfirm: (resultText: String?) -> Unit,
        val onCancel: () -> Unit,
    ) : EngineEvents

    data class FileUploadRequested(
        val acceptTypes: List<String>,
        val allowMultiple: Boolean,
        val onFilesSelected: (List<Uri>) -> Unit,
    ) : EngineEvents

    data class FindInPageResult(
        val activeMatchOrdinal: Int,
        val numberOfMatches: Int,
        val isDoneCounting: Boolean,
    ) : EngineEvents

    data class TrackerBlocked(
        val blockedUrl: String,
        val blockedHost: String,
    ) : EngineEvents
}
