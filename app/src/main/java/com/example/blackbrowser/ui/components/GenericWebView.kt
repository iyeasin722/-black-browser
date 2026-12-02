package com.example.blackbrowser.ui.components

import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.R
import com.example.blackbrowser.security.UrlValidatorAndResolver
import com.example.ui.theme.BlackBrowserTheme

/**
 * Generic reusable Compose WebView component for displaying web content with
 * safe scheme enforcement, SSL protection, lifecycle awareness, and programmatic
 * navigation via [WebViewNavigator].
 */
@Composable
fun GenericWebView(
    state: WebViewState,
    modifier: Modifier = Modifier,
    navigator: WebViewNavigator = rememberWebViewNavigator(),
    config: WebViewSettingsConfig = WebViewSettingsConfig(),
    captureBackPresses: Boolean = true,
    showProgressIndicator: Boolean = true,
    showNavigationBar: Boolean = false,
    onExternalAppUri: ((String) -> Unit)? = null,
    onCreated: (WebView) -> Unit = {},
    onDispose: (WebView) -> Unit = {},
) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    var lastAppliedInitialContent by remember { mutableStateOf<WebContent?>(null) }
    val latestOnExternalAppUri by rememberUpdatedState(onExternalAppUri)
    val latestOnCreated by rememberUpdatedState(onCreated)
    val latestOnDispose by rememberUpdatedState(onDispose)
    val containerBackgroundArgb = MaterialTheme.colorScheme.background.toArgb()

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
            .testTag("generic_webview_container"),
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
            val progressValue = ((state.loadingState as? WebViewLoadingState.Loading)?.progress ?: 0)
                .coerceIn(0, 100) / 100f
            LinearProgressIndicator(
                progress = { progressValue },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("generic_webview_progress"),
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("generic_webview_android_view"),
                factory = { context ->
                    WebView(context).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        setBackgroundColor(containerBackgroundArgb)
                        applySafeWebSettings(this, config)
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
                    view.setBackgroundColor(containerBackgroundArgb)
                    applySafeWebSettings(view, config)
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

@Composable
fun WebViewNavigationToolbar(
    url: String,
    title: String?,
    isLoading: Boolean,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReloadOrStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isHttps = UrlValidatorAndResolver.isHttpsUrl(url)
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(
                onClick = onBack,
                enabled = canGoBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("generic_webview_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                )
            }
            IconButton(
                onClick = onForward,
                enabled = canGoForward,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("generic_webview_forward_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = stringResource(R.string.cd_forward),
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (isHttps) Icons.Default.Lock else Icons.Default.Public,
                        contentDescription = stringResource(R.string.cd_security),
                        tint = if (isHttps) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        if (!title.isNullOrBlank()) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = url.ifBlank { "about:blank" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            IconButton(
                onClick = onReloadOrStop,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("generic_webview_reload_button"),
            ) {
                Icon(
                    imageVector = if (isLoading) Icons.Default.Close else Icons.Default.Refresh,
                    contentDescription = if (isLoading) {
                        stringResource(R.string.cd_stop)
                    } else {
                        stringResource(R.string.cd_reload)
                    },
                )
            }
        }
    }
}

@Composable
internal fun GenericWebViewErrorView(
    error: WebViewError,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.94f))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .testTag("generic_webview_error_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (error.isSslError) Icons.Default.GppBad else Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = when {
                            error.isSslError -> stringResource(R.string.webview_ssl_error_title)
                            error.isBlockedScheme -> stringResource(R.string.webview_blocked_scheme_title)
                            else -> stringResource(R.string.webview_network_error_title)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Text(
                    text = error.description.ifBlank { "Error ${error.errorCode}" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (error.failingUrl.isNotBlank()) {
                    Text(
                        text = error.failingUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!error.isSslError && !error.isBlockedScheme) {
                        Button(
                            onClick = onRetry,
                            modifier = Modifier.testTag("generic_webview_retry_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.webview_retry))
                        }
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("generic_webview_dismiss_error_button"),
                    ) {
                        Text(stringResource(R.string.webview_dismiss))
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun WebViewNavigationToolbarPreview() {
    BlackBrowserTheme {
        WebViewNavigationToolbar(
            url = "https://kotlinlang.org",
            title = "Kotlin Programming Language",
            isLoading = false,
            canGoBack = true,
            canGoForward = false,
            onBack = {},
            onForward = {},
            onReloadOrStop = {},
        )
    }
}
