package com.example.blackbrowser.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.SafeBrowsingResponse
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.blackbrowser.security.UrlNavigationPolicy
import com.example.blackbrowser.security.UrlValidatorAndResolver

internal fun handleGenericNavigationEvent(
    webView: WebView,
    state: WebViewState,
    event: WebViewNavigator.NavigationEvent,
    onExternalAppUri: ((String) -> Unit)?,
) {
    when (event) {
        is WebViewNavigator.NavigationEvent.LoadUrl -> {
            loadValidatedUrl(
                webView = webView,
                state = state,
                rawUrl = event.url,
                additionalHttpHeaders = event.additionalHttpHeaders,
                onExternalAppUri = onExternalAppUri,
            )
        }
        is WebViewNavigator.NavigationEvent.LoadHtml -> {
            state.clearError()
            webView.loadDataWithBaseURL(
                event.baseUrl,
                event.html,
                event.mimeType,
                event.encoding,
                event.historyUrl,
            )
        }
        WebViewNavigator.NavigationEvent.Reload -> {
            state.clearError()
            webView.reload()
        }
        WebViewNavigator.NavigationEvent.StopLoading -> {
            webView.stopLoading()
            state.loadingState = WebViewLoadingState.Finished
        }
        WebViewNavigator.NavigationEvent.NavigateBack -> {
            if (webView.canGoBack()) {
                state.clearError()
                webView.goBack()
            }
        }
        WebViewNavigator.NavigationEvent.NavigateForward -> {
            if (webView.canGoForward()) {
                state.clearError()
                webView.goForward()
            }
        }
    }
}

internal fun loadValidatedUrl(
    webView: WebView,
    state: WebViewState,
    rawUrl: String,
    additionalHttpHeaders: Map<String, String>,
    onExternalAppUri: ((String) -> Unit)?,
) {
    val cleanUrl = rawUrl.trim()
    if (cleanUrl.isEmpty()) return

    when (UrlValidatorAndResolver.classifyUrlForWebView(cleanUrl)) {
        UrlNavigationPolicy.ALLOW_IN_WEBVIEW -> {
            state.clearError()
            state.lastLoadedUrl = cleanUrl
            webView.loadUrl(cleanUrl, additionalHttpHeaders)
        }
        UrlNavigationPolicy.OPEN_EXTERNAL_APP -> {
            if (onExternalAppUri != null) {
                onExternalAppUri(cleanUrl)
            } else {
                state.error = WebViewError(
                    errorCode = -1,
                    description = "External application links are not handled in this view.",
                    failingUrl = cleanUrl,
                    isBlockedScheme = true,
                )
            }
        }
        UrlNavigationPolicy.BLOCK_DANGEROUS_SCHEME -> {
            val scheme = cleanUrl.substringBefore(':', missingDelimiterValue = "unknown").lowercase()
            state.error = WebViewError(
                errorCode = -1,
                description = "Navigation to '$scheme:' URLs was blocked for security.",
                failingUrl = cleanUrl,
                isBlockedScheme = true,
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
internal fun applySafeWebSettings(
    target: WebView,
    config: WebViewSettingsConfig,
) {
    target.settings.apply {
        javaScriptEnabled = config.javaScriptEnabled
        domStorageEnabled = config.domStorageEnabled
        useWideViewPort = config.useWideViewPort
        loadWithOverviewMode = config.loadWithOverviewMode
        builtInZoomControls = config.supportZoom
        displayZoomControls = false
        setSupportZoom(config.supportZoom)
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        allowFileAccess = config.allowFileAccess
        allowContentAccess = config.allowContentAccess
        textZoom = config.textZoomPercent.coerceIn(50, 200)
        @Suppress("DEPRECATION")
        saveFormData = false
        if (!config.userAgent.isNullOrBlank()) {
            userAgentString = config.userAgent
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            safeBrowsingEnabled = config.safeBrowsingEnabled
        }
    }
    target.isFocusable = true
    target.isFocusableInTouchMode = true
    target.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
}

internal fun createGenericWebViewClient(
    state: WebViewState,
    onExternalAppUri: (String) -> Unit,
): WebViewClient = object : WebViewClient() {

    override fun shouldOverrideUrlLoading(
        view: WebView?,
        request: WebResourceRequest?,
    ): Boolean {
        val url = request?.url?.toString() ?: return false
        return checkUrlOverride(url)
    }

    @Deprecated("Deprecated in Java")
    override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
        val targetUrl = url ?: return false
        return checkUrlOverride(targetUrl)
    }

    private fun checkUrlOverride(url: String): Boolean {
        return when (UrlValidatorAndResolver.classifyUrlForWebView(url)) {
            UrlNavigationPolicy.ALLOW_IN_WEBVIEW -> false
            UrlNavigationPolicy.OPEN_EXTERNAL_APP -> {
                onExternalAppUri(url)
                true
            }
            UrlNavigationPolicy.BLOCK_DANGEROUS_SCHEME -> {
                val scheme = url.substringBefore(':', missingDelimiterValue = "unknown").lowercase()
                state.error = WebViewError(
                    errorCode = -1,
                    description = "Blocked unsafe '$scheme:' navigation.",
                    failingUrl = url,
                    isBlockedScheme = true,
                )
                true
            }
        }
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        state.clearError()
        state.loadingState = WebViewLoadingState.Loading(0)
        if (view != null) {
            state.syncNavigationState(view, url)
        }
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        state.loadingState = WebViewLoadingState.Finished
        if (view != null) {
            state.syncNavigationState(view, url)
        }
    }

    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
        super.doUpdateVisitedHistory(view, url, isReload)
        if (view != null) {
            state.syncNavigationState(view, url)
        }
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?,
    ) {
        if (request?.isForMainFrame != true) return
        state.loadingState = WebViewLoadingState.Finished
        state.error = WebViewError(
            errorCode = error?.errorCode ?: ERROR_UNKNOWN,
            description = error?.description?.toString().orEmpty(),
            failingUrl = request.url?.toString().orEmpty(),
        )
    }

    override fun onReceivedSslError(
        view: WebView?,
        handler: SslErrorHandler?,
        error: SslError?,
    ) {
        // Security requirement: never ignore SSL certificate errors.
        handler?.cancel()
        state.loadingState = WebViewLoadingState.Finished
        state.error = WebViewError(
            errorCode = error?.primaryError ?: -1,
            description = "SSL certificate verification failed for this website.",
            failingUrl = error?.url ?: state.lastLoadedUrl.orEmpty(),
            isSslError = true,
        )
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
        state.loadingState = WebViewLoadingState.Finished
        state.error = WebViewError(
            errorCode = threatType,
            description = "Blocked unsafe website flagged by Safe Browsing.",
            failingUrl = request?.url?.toString().orEmpty(),
            isBlockedScheme = true,
        )
    }

    override fun onRenderProcessGone(
        view: WebView?,
        detail: RenderProcessGoneDetail?,
    ): Boolean {
        (view?.parent as? ViewGroup)?.removeView(view)
        view?.destroy()
        state.loadingState = WebViewLoadingState.Finished
        state.error = WebViewError(
            errorCode = -1,
            description = "The web page renderer process stopped unexpectedly.",
            failingUrl = state.lastLoadedUrl.orEmpty(),
        )
        return true
    }
}

internal fun createGenericWebChromeClient(state: WebViewState): WebChromeClient =
    object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            state.loadingState = if (newProgress >= 100) {
                WebViewLoadingState.Finished
            } else {
                WebViewLoadingState.Loading(newProgress.coerceIn(0, 99))
            }
        }

        override fun onReceivedTitle(view: WebView?, title: String?) {
            if (!title.isNullOrBlank()) {
                state.pageTitle = title
            }
        }
    }
