package com.example.blackbrowser.ui.components

import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * Content descriptor for [GenericWebView].
 */
sealed interface WebContent {
    data class Url(
        val url: String,
        val additionalHttpHeaders: Map<String, String> = emptyMap(),
    ) : WebContent

    data class Data(
        val html: String,
        val baseUrl: String? = null,
        val mimeType: String = "text/html",
        val encoding: String = "utf-8",
        val historyUrl: String? = null,
    ) : WebContent

    data object NavigatorOnly : WebContent
}

/**
 * Loading lifecycle state exposed by [WebViewState].
 */
sealed interface WebViewLoadingState {
    data object Idle : WebViewLoadingState
    data class Loading(val progress: Int) : WebViewLoadingState
    data object Finished : WebViewLoadingState
}

/**
 * Represents a failure encountered while loading or navigating inside [GenericWebView].
 */
data class WebViewError(
    val errorCode: Int,
    val description: String,
    val failingUrl: String,
    val isSslError: Boolean = false,
    val isBlockedScheme: Boolean = false,
)

/**
 * Safe, configurable settings for [GenericWebView].
 */
data class WebViewSettingsConfig(
    val javaScriptEnabled: Boolean = true,
    val domStorageEnabled: Boolean = true,
    val supportZoom: Boolean = true,
    val useWideViewPort: Boolean = true,
    val loadWithOverviewMode: Boolean = true,
    val safeBrowsingEnabled: Boolean = true,
    val allowFileAccess: Boolean = false,
    val allowContentAccess: Boolean = false,
    val textZoomPercent: Int = 100,
    val userAgent: String? = null,
)

/**
 * Holds observable navigation and loading state for [GenericWebView].
 */
@Stable
class WebViewState(initialContent: WebContent) {
    var content: WebContent by mutableStateOf(initialContent)
    var lastLoadedUrl: String? by mutableStateOf(
        (initialContent as? WebContent.Url)?.url,
    )
        internal set
    var pageTitle: String? by mutableStateOf(null)
        internal set
    var loadingState: WebViewLoadingState by mutableStateOf(WebViewLoadingState.Idle)
        internal set
    var canGoBack: Boolean by mutableStateOf(false)
        internal set
    var canGoForward: Boolean by mutableStateOf(false)
        internal set
    var error: WebViewError? by mutableStateOf(null)
        internal set

    val isLoading: Boolean
        get() = loadingState is WebViewLoadingState.Loading

    fun clearError() {
        error = null
    }

    internal fun syncNavigationState(webView: WebView, url: String?) {
        if (!url.isNullOrBlank()) {
            lastLoadedUrl = url
        }
        canGoBack = webView.canGoBack()
        canGoForward = webView.canGoForward()
        val title = webView.title
        if (!title.isNullOrBlank()) {
            pageTitle = title
        }
    }
}

/**
 * Programmatic navigation controller for [GenericWebView], supporting [loadUrl],
 * [loadHtml], [reload], [stopLoading], [navigateBack], and [navigateForward].
 */
@Stable
class WebViewNavigator(
    private val coroutineScope: CoroutineScope,
) {
    internal sealed interface NavigationEvent {
        data class LoadUrl(
            val url: String,
            val additionalHttpHeaders: Map<String, String> = emptyMap(),
        ) : NavigationEvent

        data class LoadHtml(
            val html: String,
            val baseUrl: String? = null,
            val mimeType: String = "text/html",
            val encoding: String = "utf-8",
            val historyUrl: String? = null,
        ) : NavigationEvent

        data object Reload : NavigationEvent
        data object StopLoading : NavigationEvent
        data object NavigateBack : NavigationEvent
        data object NavigateForward : NavigationEvent
    }

    private val _navigationEvents = Channel<NavigationEvent>(capacity = Channel.BUFFERED)
    internal val navigationEvents: Flow<NavigationEvent> = _navigationEvents.receiveAsFlow()

    fun loadUrl(
        url: String,
        additionalHttpHeaders: Map<String, String> = emptyMap(),
    ) {
        dispatch(
            NavigationEvent.LoadUrl(
                url = url.trim(),
                additionalHttpHeaders = additionalHttpHeaders,
            ),
        )
    }

    fun loadHtml(
        html: String,
        baseUrl: String? = null,
        mimeType: String = "text/html",
        encoding: String = "utf-8",
        historyUrl: String? = null,
    ) {
        dispatch(
            NavigationEvent.LoadHtml(
                html = html,
                baseUrl = baseUrl,
                mimeType = mimeType,
                encoding = encoding,
                historyUrl = historyUrl,
            ),
        )
    }

    fun reload() {
        dispatch(NavigationEvent.Reload)
    }

    fun stopLoading() {
        dispatch(NavigationEvent.StopLoading)
    }

    fun navigateBack() {
        dispatch(NavigationEvent.NavigateBack)
    }

    fun navigateForward() {
        dispatch(NavigationEvent.NavigateForward)
    }

    private fun dispatch(event: NavigationEvent) {
        if (_navigationEvents.trySend(event).isFailure) {
            coroutineScope.launch {
                _navigationEvents.send(event)
            }
        }
    }
}

@Composable
fun rememberWebViewState(
    url: String,
    additionalHttpHeaders: Map<String, String> = emptyMap(),
): WebViewState = remember(url, additionalHttpHeaders) {
    WebViewState(
        initialContent = WebContent.Url(
            url = url,
            additionalHttpHeaders = additionalHttpHeaders,
        ),
    )
}

@Composable
fun rememberWebViewStateWithHTMLData(
    data: String,
    baseUrl: String? = null,
    mimeType: String = "text/html",
    encoding: String = "utf-8",
    historyUrl: String? = null,
): WebViewState = remember(data, baseUrl, mimeType, encoding, historyUrl) {
    WebViewState(
        initialContent = WebContent.Data(
            html = data,
            baseUrl = baseUrl,
            mimeType = mimeType,
            encoding = encoding,
            historyUrl = historyUrl,
        ),
    )
}

@Composable
fun rememberWebViewNavigator(
    coroutineScope: CoroutineScope = rememberCoroutineScope(),
): WebViewNavigator = remember(coroutineScope) {
    WebViewNavigator(coroutineScope = coroutineScope)
}
