package com.example.blackbrowser.ui.components

import android.annotation.SuppressLint
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.blackbrowser.data.preferences.SearchEngine
import com.example.ui.theme.BlackBrowserTheme

/**
 * Configuration model backed directly by Android [WebSettings] for [BrowserWebView].
 */
@Immutable
data class BrowserWebSettings(
    val javaScriptEnabled: Boolean = true,
    val domStorageEnabled: Boolean = true,
    val useWideViewPort: Boolean = true,
    val loadWithOverviewMode: Boolean = true,
    val supportZoom: Boolean = true,
    val builtInZoomControls: Boolean = true,
    val displayZoomControls: Boolean = false,
    val safeBrowsingEnabled: Boolean = true,
    val allowFileAccess: Boolean = false,
    val allowContentAccess: Boolean = false,
    val mediaPlaybackRequiresUserGesture: Boolean = true,
    val mixedContentMode: Int = WebSettings.MIXED_CONTENT_NEVER_ALLOW,
    val cacheMode: Int = WebSettings.LOAD_DEFAULT,
    val textZoomPercent: Int = 100,
    val userAgentString: String? = null,
)

/**
 * Drop-in [BrowserWebView] Compose wrapper backed by [AndroidView] and [WebSettings]
 * for loading a URL with JavaScript, DOM storage, and safe navigation defaults.
 */
@Composable
fun BrowserWebView(
    url: String,
    modifier: Modifier = Modifier,
    javaScriptEnabled: Boolean = true,
    domStorageEnabled: Boolean = true,
    settings: BrowserWebSettings = BrowserWebSettings(
        javaScriptEnabled = javaScriptEnabled,
        domStorageEnabled = domStorageEnabled,
    ),
    navigator: WebViewNavigator = rememberWebViewNavigator(),
    captureBackPresses: Boolean = true,
    showProgressIndicator: Boolean = true,
    showNavigationBar: Boolean = false,
    onExternalAppUri: ((String) -> Unit)? = null,
    onPageLoaded: ((String) -> Unit)? = null,
    onCreated: (WebView) -> Unit = {},
    onDispose: (WebView) -> Unit = {},
) {
    val state = rememberWebViewState(url = url)
    BrowserWebView(
        state = state,
        modifier = modifier,
        navigator = navigator,
        settings = settings,
        captureBackPresses = captureBackPresses,
        showProgressIndicator = showProgressIndicator,
        showNavigationBar = showNavigationBar,
        onExternalAppUri = onExternalAppUri,
        onPageLoaded = onPageLoaded,
        onCreated = onCreated,
        onDispose = onDispose,
    )
}

/**
 * Stateful [BrowserWebView] Compose wrapper using [AndroidView] and [WebSettings]
 * to configure JavaScript, DOM storage, viewport/zoom behavior, and safe URL loading.
 */
@Composable
fun BrowserWebView(
    state: WebViewState,
    modifier: Modifier = Modifier,
    navigator: WebViewNavigator = rememberWebViewNavigator(),
    settings: BrowserWebSettings = BrowserWebSettings(),
    captureBackPresses: Boolean = true,
    showProgressIndicator: Boolean = true,
    showNavigationBar: Boolean = false,
    onExternalAppUri: ((String) -> Unit)? = null,
    onPageLoaded: ((String) -> Unit)? = null,
    onCreated: (WebView) -> Unit = {},
    onDispose: (WebView) -> Unit = {},
) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    var lastAppliedInitialContent by remember { mutableStateOf<WebContent?>(null) }
    val latestOnExternalAppUri by rememberUpdatedState(onExternalAppUri)
    val latestOnPageLoaded by rememberUpdatedState(onPageLoaded)
    val latestOnCreated by rememberUpdatedState(onCreated)
    val latestOnDispose by rememberUpdatedState(onDispose)
    val backgroundArgb = MaterialTheme.colorScheme.background.toArgb()

    BackHandler(enabled = captureBackPresses && state.canGoBack) {
        navigator.navigateBack()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        webView?.onResume()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        webView?.onPause()
    }

    LaunchedEffect(webView, navigator) {
        val currentWebView = webView ?: return@LaunchedEffect
        navigator.navigationEvents.collect { event ->
            handleGenericNavigationEvent(
                webView = currentWebView,
                state = state,
                event = event,
                onExternalAppUri = latestOnExternalAppUri,
            )
        }
    }

    LaunchedEffect(webView, state.content) {
        val currentWebView = webView ?: return@LaunchedEffect
        val targetContent = state.content
        if (targetContent == lastAppliedInitialContent) return@LaunchedEffect
        lastAppliedInitialContent = targetContent

        when (targetContent) {
            is WebContent.Url -> {
                loadValidatedUrl(
                    webView = currentWebView,
                    state = state,
                    rawUrl = targetContent.url,
                    additionalHttpHeaders = targetContent.additionalHttpHeaders,
                    onExternalAppUri = latestOnExternalAppUri,
                )
            }
            is WebContent.Data -> {
                state.clearError()
                currentWebView.loadDataWithBaseURL(
                    targetContent.baseUrl,
                    targetContent.html,
                    targetContent.mimeType,
                    targetContent.encoding,
                    targetContent.historyUrl,
                )
            }
            WebContent.NavigatorOnly -> Unit
        }
    }

    LaunchedEffect(state.loadingState, state.lastLoadedUrl) {
        if (state.loadingState is WebViewLoadingState.Finished) {
            state.lastLoadedUrl?.takeIf { it.isNotBlank() }?.let { finishedUrl ->
                latestOnPageLoaded?.invoke(finishedUrl)
            }
        }
    }

    DisposableEffect(webView) {
        val instance = webView
        onDispose {
            if (instance != null) {
                instance.stopLoading()
                (instance.parent as? ViewGroup)?.removeView(instance)
                latestOnDispose(instance)
                instance.destroy()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("browser_webview_container"),
    ) {
        if (showNavigationBar) {
            WebViewNavigationToolbar(
                url = state.lastLoadedUrl.orEmpty(),
                title = state.pageTitle,
                isLoading = state.isLoading,
                canGoBack = state.canGoBack,
                canGoForward = state.canGoForward,
                onBack = navigator::navigateBack,
                onForward = navigator::navigateForward,
                onReloadOrStop = {
                    if (state.isLoading) navigator.stopLoading() else navigator.reload()
                },
            )
        }

        AnimatedVisibility(
            visible = showProgressIndicator && state.isLoading,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            val progressFraction = ((state.loadingState as? WebViewLoadingState.Loading)?.progress ?: 0)
                .coerceIn(0, 100) / 100f
            LinearProgressIndicator(
                progress = { progressFraction },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("browser_webview_progress"),
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("browser_webview_android_view"),
                factory = { context ->
                    WebView(context).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        setBackgroundColor(backgroundArgb)
                        applyBrowserWebSettings(this, settings)
                        webViewClient = createGenericWebViewClient(
                            state = state,
                            onExternalAppUri = { uri -> latestOnExternalAppUri?.invoke(uri) },
                        )
                        webChromeClient = createGenericWebChromeClient(state)
                        latestOnCreated(this)
                    }.also { created ->
                        webView = created
                    }
                },
                update = { view ->
                    view.setBackgroundColor(backgroundArgb)
                    applyBrowserWebSettings(view, settings)
                },
            )

            val activeError = state.error
            if (activeError != null) {
                GenericWebViewErrorView(
                    error = activeError,
                    onRetry = {
                        state.clearError()
                        navigator.reload()
                    },
                    onDismiss = { state.clearError() },
                )
            }
        }
    }
}

/**
 * Applies [BrowserWebSettings] directly onto [WebView.getSettings] ([WebSettings]).
 */
@SuppressLint("SetJavaScriptEnabled")
internal fun applyBrowserWebSettings(
    target: WebView,
    settingsConfig: BrowserWebSettings,
) {
    target.settings.apply {
        javaScriptEnabled = settingsConfig.javaScriptEnabled
        domStorageEnabled = settingsConfig.domStorageEnabled
        useWideViewPort = settingsConfig.useWideViewPort
        loadWithOverviewMode = settingsConfig.loadWithOverviewMode
        setSupportZoom(settingsConfig.supportZoom)
        builtInZoomControls = settingsConfig.builtInZoomControls
        displayZoomControls = settingsConfig.displayZoomControls
        mixedContentMode = settingsConfig.mixedContentMode
        allowFileAccess = settingsConfig.allowFileAccess
        allowContentAccess = settingsConfig.allowContentAccess
        mediaPlaybackRequiresUserGesture = settingsConfig.mediaPlaybackRequiresUserGesture
        cacheMode = settingsConfig.cacheMode
        textZoom = settingsConfig.textZoomPercent.coerceIn(50, 200)
        @Suppress("DEPRECATION")
        saveFormData = false

        if (!settingsConfig.userAgentString.isNullOrBlank()) {
            userAgentString = settingsConfig.userAgentString
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            safeBrowsingEnabled = settingsConfig.safeBrowsingEnabled
        }
    }
    target.isFocusable = true
    target.isFocusableInTouchMode = true
    target.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
}

/**
 * Self-contained browser pane pairing [TopAddressBar] with [BrowserWebView]
 * so users can type a URL and browse immediately.
 */
@Composable
fun BrowserWebViewWithAddressBar(
    initialUrl: String = "https://www.google.com",
    modifier: Modifier = Modifier,
    settings: BrowserWebSettings = BrowserWebSettings(),
    searchEngine: SearchEngine = SearchEngine.GOOGLE,
    allowSearchQueries: Boolean = true,
    applyStatusBarInsets: Boolean = false,
    onExternalAppUri: ((String) -> Unit)? = null,
) {
    val state = rememberWebViewState(url = initialUrl)
    val navigator = rememberWebViewNavigator()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        TopAddressBar(
            state = state,
            navigator = navigator,
            searchEngine = searchEngine,
            allowSearchQueries = allowSearchQueries,
            applyStatusBarInsets = applyStatusBarInsets,
        )
        BrowserWebView(
            state = state,
            navigator = navigator,
            settings = settings,
            showProgressIndicator = false,
            showNavigationBar = false,
            onExternalAppUri = onExternalAppUri,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun BrowserWebViewToolbarPreview() {
    BlackBrowserTheme {
        WebViewNavigationToolbar(
            url = "https://developer.android.com",
            title = "Android Developers",
            isLoading = true,
            canGoBack = false,
            canGoForward = false,
            onBack = {},
            onForward = {},
            onReloadOrStop = {},
        )
    }
}
