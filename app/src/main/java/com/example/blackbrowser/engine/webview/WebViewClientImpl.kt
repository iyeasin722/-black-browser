package com.example.blackbrowser.engine.webview

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.http.SslError
import android.os.Build
import android.webkit.RenderProcessGoneDetail
import android.webkit.SafeBrowsingResponse
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.blackbrowser.engine.api.EngineConfiguration
import com.example.blackbrowser.engine.api.EngineEvents
import com.example.blackbrowser.engine.api.NetworkErrorCategory
import com.example.blackbrowser.engine.api.SecurityStatus
import com.example.blackbrowser.engine.api.SslCertificateSummary
import com.example.blackbrowser.security.UrlNavigationPolicy
import com.example.blackbrowser.security.UrlValidatorAndResolver
import com.example.blackbrowser.security.adblock.AdBlockFilterEngine
import java.io.ByteArrayInputStream
import java.text.DateFormat
import java.util.Date

internal class WebViewClientImpl(
    private val context: Context,
    private val adBlockEngine: AdBlockFilterEngine,
    private val getConfig: () -> EngineConfiguration,
    private val emitEvent: (EngineEvents) -> Unit,
    private val onRendererTerminated: () -> Unit,
) : WebViewClient() {

    @Volatile
    var currentPageUrl: String? = null
        private set

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?,
    ): WebResourceResponse? {
        val req = request ?: return null
        val config = getConfig()
        val requestUrl = req.url?.toString() ?: return null

        val blockedByAdBlock = config.adBlockerEnabled && adBlockEngine.shouldBlock(
            requestUrl = requestUrl,
            pageUrl = currentPageUrl,
            isMainFrame = req.isForMainFrame,
        )
        val reducedByFastMode = !blockedByAdBlock &&
            config.fastModeEnabled &&
            !req.isForMainFrame &&
            isNonEssentialTelemetryBeacon(requestUrl, currentPageUrl)

        if (blockedByAdBlock || reducedByFastMode) {
            if (blockedByAdBlock) {
                val host = req.url?.host.orEmpty()
                emitEvent(EngineEvents.TrackerBlocked(blockedUrl = requestUrl, blockedHost = host))
            }
            return WebResourceResponse(
                "text/plain",
                "utf-8",
                ByteArrayInputStream(ByteArray(0)),
            )
        }
        return null
    }

    private fun isNonEssentialTelemetryBeacon(requestUrl: String, pageUrl: String?): Boolean {
        val reqHost = UrlValidatorAndResolver.extractHost(requestUrl).lowercase()
        val pageHost = UrlValidatorAndResolver.extractHost(pageUrl).lowercase()
        if (reqHost.isBlank() || reqHost == pageHost) return false
        val lower = requestUrl.lowercase()
        return lower.contains("/g/collect") ||
            lower.contains("/j/collect") ||
            lower.contains("/beacon") ||
            lower.contains("/telemetry") ||
            lower.contains("pixel.facebook.com") ||
            lower.contains("stats.g.doubleclick.net")
    }

    override fun shouldOverrideUrlLoading(
        view: WebView?,
        request: WebResourceRequest?,
    ): Boolean {
        val url = request?.url?.toString() ?: return false
        return handleUrlPolicy(url)
    }

    @Deprecated("Deprecated in Java")
    override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
        val targetUrl = url ?: return false
        return handleUrlPolicy(targetUrl)
    }

    private fun handleUrlPolicy(url: String): Boolean {
        return when (UrlValidatorAndResolver.classifyUrlForWebView(url)) {
            UrlNavigationPolicy.ALLOW_IN_WEBVIEW -> false
            UrlNavigationPolicy.OPEN_EXTERNAL_APP -> {
                val scheme = url.substringBefore(':', missingDelimiterValue = "").lowercase()
                emitEvent(EngineEvents.ExternalAppRequested(url = url, scheme = scheme))
                true
            }
            UrlNavigationPolicy.BLOCK_DANGEROUS_SCHEME -> {
                val scheme = url.substringBefore(':', missingDelimiterValue = "unknown").lowercase()
                emitEvent(EngineEvents.UnsupportedSchemeBlocked(url = url, scheme = scheme))
                true
            }
        }
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        val safeUrl = url.orEmpty()
        currentPageUrl = safeUrl
        emitEvent(EngineEvents.PageStarted(safeUrl))
        emitSecurityAndNavState(view, safeUrl)
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        val safeUrl = url.orEmpty()
        currentPageUrl = safeUrl
        emitEvent(EngineEvents.PageCompleted(url = safeUrl, title = view?.title))
        emitSecurityAndNavState(view, safeUrl)
    }

    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
        super.doUpdateVisitedHistory(view, url, isReload)
        val safeUrl = url.orEmpty()
        currentPageUrl = safeUrl
        emitSecurityAndNavState(view, safeUrl)
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?,
    ) {
        if (request?.isForMainFrame != true) return
        val failingUrl = request.url?.toString().orEmpty()
        val errorCode = error?.errorCode ?: ERROR_UNKNOWN
        val description = error?.description?.toString().orEmpty()
        val category = classifyNetworkError(errorCode)
        emitEvent(
            EngineEvents.NetworkError(
                failingUrl = failingUrl,
                category = category,
                errorCode = errorCode,
                description = description,
            ),
        )
    }

    override fun onReceivedSslError(
        view: WebView?,
        handler: SslErrorHandler?,
        error: SslError?,
    ) {
        // Security mandate: Never bypass SSL certificate errors.
        handler?.cancel()

        val failingUrl = error?.url ?: currentPageUrl.orEmpty()
        val host = UrlValidatorAndResolver.extractHost(failingUrl)
        val cert = error?.certificate
        val dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM)

        val primaryLabel = when (error?.primaryError) {
            SslError.SSL_EXPIRED -> "Certificate Expired"
            SslError.SSL_IDMISMATCH -> "Hostname Mismatch"
            SslError.SSL_NOTYETVALID -> "Certificate Not Yet Valid"
            SslError.SSL_UNTRUSTED -> "Untrusted Certificate Authority"
            SslError.SSL_DATE_INVALID -> "Certificate Date Invalid"
            else -> "Invalid SSL/TLS Certificate"
        }

        val summary = SslCertificateSummary(
            failingUrl = failingUrl,
            host = host,
            primaryErrorLabel = primaryLabel,
            issuedTo = cert?.issuedTo?.dName?.takeIf { it.isNotBlank() } ?: host,
            issuedBy = cert?.issuedBy?.dName?.takeIf { it.isNotBlank() } ?: "Unknown Issuer",
            validUntil = cert?.validNotAfterDate?.let { dateFormat.format(it) } ?: "Unknown",
        )

        emitEvent(EngineEvents.SecurityStateChanged(SecurityStatus.WARNING_SSL, host))
        emitEvent(EngineEvents.SslErrorOccurred(summary))
    }

    override fun onSafeBrowsingHit(
        view: WebView?,
        request: WebResourceRequest?,
        threatType: Int,
        callback: SafeBrowsingResponse?,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            callback?.backToSafety(true)
        }
        val url = request?.url?.toString().orEmpty()
        val label = when (threatType) {
            SAFE_BROWSING_THREAT_MALWARE -> "Malware detected"
            SAFE_BROWSING_THREAT_PHISHING -> "Deceptive / Phishing site"
            SAFE_BROWSING_THREAT_UNWANTED_SOFTWARE -> "Unwanted software"
            else -> "Unsafe website flagged by Safe Browsing"
        }
        emitEvent(EngineEvents.SafeBrowsingBlocked(url = url, threatTypeLabel = label))
    }

    override fun onRenderProcessGone(
        view: WebView?,
        detail: RenderProcessGoneDetail?,
    ): Boolean {
        val didCrash = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            detail?.didCrash() ?: true
        } else {
            true
        }
        val failingUrl = currentPageUrl
        onRendererTerminated()
        emitEvent(EngineEvents.RendererCrashed(didCrash = didCrash, url = failingUrl))
        return true
    }

    private fun emitSecurityAndNavState(view: WebView?, url: String) {
        emitEvent(
            EngineEvents.NavigationChanged(
                url = url,
                canGoBack = view?.canGoBack() ?: false,
                canGoForward = view?.canGoForward() ?: false,
            ),
        )
        val host = UrlValidatorAndResolver.extractHost(url)
        val status = when {
            url.isBlank() || url == "about:blank" -> SecurityStatus.INTERNAL_HOME
            UrlValidatorAndResolver.isHttpsUrl(url) -> SecurityStatus.SECURE_HTTPS
            else -> SecurityStatus.INSECURE_HTTP
        }
        emitEvent(EngineEvents.SecurityStateChanged(status = status, host = host))
    }

    private fun classifyNetworkError(errorCode: Int): NetworkErrorCategory {
        if (!isNetworkConnected()) {
            return NetworkErrorCategory.NO_INTERNET
        }
        return when (errorCode) {
            ERROR_HOST_LOOKUP -> NetworkErrorCategory.DNS_FAILURE
            ERROR_TIMEOUT -> NetworkErrorCategory.TIMEOUT
            ERROR_CONNECT, ERROR_FAILED_SSL_HANDSHAKE, ERROR_PROXY_AUTHENTICATION ->
                NetworkErrorCategory.WEBSITE_UNAVAILABLE
            else -> NetworkErrorCategory.WEBSITE_UNAVAILABLE
        }
    }

    private fun isNetworkConnected(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val activeNetwork = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
