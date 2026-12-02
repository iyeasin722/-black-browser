package com.example.blackbrowser.engine.webview

import android.annotation.SuppressLint
import android.content.Context
import android.content.MutableContextWrapper
import android.os.Bundle
import android.os.Parcel
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.blackbrowser.engine.api.BrowserEngineSession
import com.example.blackbrowser.engine.api.EngineConfiguration
import com.example.blackbrowser.engine.api.EngineEvents
import com.example.blackbrowser.engine.api.SerializableSessionSnapshot
import com.example.blackbrowser.security.adblock.AdBlockFilterEngine
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

internal class WebViewSession(
    private val context: Context,
    override val sessionId: String,
    override val isIncognito: Boolean,
    private val adBlockEngine: AdBlockFilterEngine,
    initialConfig: EngineConfiguration,
) : BrowserEngineSession {

    companion object {
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }

    private val _events = MutableSharedFlow<EngineEvents>(
        replay = 0,
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val events: Flow<EngineEvents> = _events.asSharedFlow()

    private var config: EngineConfiguration = initialConfig
    private var defaultUserAgent: String = ""
    private val webViewContextWrapper = MutableContextWrapper(context.applicationContext)
    private var webView: WebView? = null
    private var webViewClient: WebViewClientImpl? = null
    private var autofillCallback: Any? = null
    private var customFullscreenView by mutableStateOf<View?>(null)
    private var customFullscreenCallback: WebChromeClient.CustomViewCallback? = null
    private var isDestroyed = false

    override fun initialize(config: EngineConfiguration) {
        this.config = config
        if (webView == null && !isDestroyed) {
            createWebView()
        } else {
            applyConfiguration(config)
        }
    }

    private fun createWebView(): WebView {
        val instance = WebView(webViewContextWrapper).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(android.graphics.Color.parseColor("#080B10"))
            isFocusable = true
            isFocusableInTouchMode = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }

        autofillCallback = WebViewAdapter.registerAutofillCallback(webViewContextWrapper)
        defaultUserAgent = instance.settings.userAgentString.orEmpty()

        val client = WebViewClientImpl(
            context = context,
            adBlockEngine = adBlockEngine,
            getConfig = { this.config },
            emitEvent = { event -> _events.tryEmit(event) },
            onRendererTerminated = {
                webView?.destroy()
                webView = null
            },
        )
        webViewClient = client
        instance.webViewClient = client

        instance.webChromeClient = WebChromeClientImpl(
            isIncognito = isIncognito,
            getCurrentUrl = { instance.url },
            emitEvent = { event -> _events.tryEmit(event) },
            onShowCustomFullscreenView = { view, callback ->
                customFullscreenView = view
                customFullscreenCallback = callback
            },
            onHideCustomFullscreenView = {
                customFullscreenView = null
                customFullscreenCallback = null
            },
        )

        instance.setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
            if (!url.isNullOrBlank()) {
                _events.tryEmit(
                    EngineEvents.DownloadRequested(
                        url = url,
                        userAgent = userAgent.orEmpty(),
                        contentDisposition = contentDisposition,
                        mimeType = mimeType,
                        contentLength = contentLength,
                    ),
                )
            }
        }

        instance.setFindListener { activeMatchOrdinal, numberOfMatches, isDoneCounting ->
            _events.tryEmit(
                EngineEvents.FindInPageResult(
                    activeMatchOrdinal = activeMatchOrdinal,
                    numberOfMatches = numberOfMatches,
                    isDoneCounting = isDoneCounting,
                ),
            )
        }

        WebViewAdapter.applySettings(instance, config, isIncognito, defaultUserAgent)
        webView = instance
        return instance
    }

    private fun configureWebSettings(target: WebView, cfg: EngineConfiguration) {
        WebViewAdapter.applySettings(target, cfg, isIncognito, defaultUserAgent)
    }

    override fun loadUrl(url: String) {
        val target = ensureActiveWebView() ?: return
        val headers = if (config.doNotTrackEnabled) {
            mapOf("DNT" to "1")
        } else {
            emptyMap()
        }
        target.loadUrl(url, headers)
    }

    override fun goBack() {
        webView?.let { if (it.canGoBack()) it.goBack() }
    }

    override fun goForward() {
        webView?.let { if (it.canGoForward()) it.goForward() }
    }

    override fun reload() {
        val target = ensureActiveWebView() ?: return
        target.reload()
    }

    override fun stopLoading() {
        webView?.stopLoading()
    }

    override fun setDesktopMode(enabled: Boolean) {
        config = config.copy(desktopMode = enabled)
        webView?.let { wv ->
            configureWebSettings(wv, config)
            wv.reload()
        }
    }

    override fun setTextZoom(percent: Int) {
        config = config.copy(textZoomPercent = percent.coerceIn(50, 200))
        webView?.settings?.textZoom = config.textZoomPercent
    }

    override fun applyConfiguration(config: EngineConfiguration) {
        this.config = config
        webView?.let { configureWebSettings(it, config) }
    }

    override fun findAllAsync(query: String) {
        if (query.isBlank()) {
            clearMatches()
        } else {
            webView?.findAllAsync(query)
        }
    }

    override fun findNext(forward: Boolean) {
        webView?.findNext(forward)
    }

    override fun clearMatches() {
        webView?.clearMatches()
    }

    override fun saveWebArchive(filePath: String, onSaved: (savedPath: String?) -> Unit) {
        val target = webView
        if (target == null) {
            onSaved(null)
            return
        }
        target.saveWebArchive(filePath, false) { resultPath ->
            onSaved(resultPath)
        }
    }

    override fun getCurrentUrl(): String? = webView?.url ?: webViewClient?.currentPageUrl

    override fun getPageTitle(): String? = webView?.title

    override fun canGoBack(): Boolean = webView?.canGoBack() ?: false

    override fun canGoForward(): Boolean = webView?.canGoForward() ?: false

    override fun captureSessionState(): SerializableSessionSnapshot {
        val currentUrl = getCurrentUrl().orEmpty()
        val currentTitle = getPageTitle().orEmpty()
        val stateBytes = if (!isIncognito) {
            webView?.let { wv ->
                val bundle = Bundle()
                if (wv.saveState(bundle) != null) {
                    bundleToBytes(bundle)
                } else {
                    null
                }
            }
        } else {
            null
        }
        return SerializableSessionSnapshot(
            sessionId = sessionId,
            url = currentUrl,
            title = currentTitle,
            isDesktopMode = config.desktopMode,
            isIncognito = isIncognito,
            opaqueStateBytes = stateBytes,
        )
    }

    override fun restoreSessionState(snapshot: SerializableSessionSnapshot): Boolean {
        val target = ensureActiveWebView() ?: return false
        val bytes = snapshot.opaqueStateBytes
        if (!isIncognito && bytes != null && bytes.isNotEmpty()) {
            val bundle = bytesToBundle(bytes)
            if (bundle != null && target.restoreState(bundle) != null) {
                return true
            }
        }
        if (snapshot.url.isNotBlank()) {
            loadUrl(snapshot.url)
            return true
        }
        return false
    }

    override fun pause() {
        webView?.onPause()
    }

    override fun resume() {
        webView?.onResume()
    }

    override fun destroy() {
        isDestroyed = true
        customFullscreenCallback?.onCustomViewHidden()
        customFullscreenView = null
        customFullscreenCallback = null

        WebViewAdapter.unregisterAutofillCallback(webViewContextWrapper, autofillCallback)
        autofillCallback = null
        WebViewAdapter.finalizeAutofillSession(
            context = webViewContextWrapper,
            isIncognito = isIncognito,
            autofillEnabled = config.autofillEnabled,
        )

        webView?.let { wv ->
            wv.stopLoading()
            if (isIncognito) {
                wv.clearHistory()
                wv.clearFormData()
                wv.clearCache(true)
                wv.clearMatches()
            }
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.destroy()
        }
        webView = null
        webViewContextWrapper.baseContext = context.applicationContext
    }

    @Composable
    override fun RenderViewport(
        modifier: Modifier,
        onExitFullscreenRequested: (() -> Unit) -> Unit,
    ) {
        val exitLambda: () -> Unit = {
            customFullscreenCallback?.onCustomViewHidden()
            customFullscreenView = null
            customFullscreenCallback = null
        }
        DisposableEffect(this) {
            onExitFullscreenRequested(exitLambda)
            onDispose {
                webViewContextWrapper.baseContext = context.applicationContext
            }
        }

        AndroidView(
            modifier = modifier,
            factory = { composeContext ->
                // Anchor WebView to the live Activity context so Android Autofill Framework
                // popups and password-save prompts bind cleanly to the Activity window.
                webViewContextWrapper.baseContext = composeContext
                val activeView = ensureActiveWebView() ?: WebView(webViewContextWrapper)
                (activeView.parent as? ViewGroup)?.removeView(activeView)
                activeView
            },
            update = { view ->
                if (view.parent == null) return@AndroidView
            },
        )
    }

    @Composable
    override fun RenderFullscreenOverlay(modifier: Modifier) {
        val fsView = customFullscreenView ?: return
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        (fsView.parent as? ViewGroup)?.removeView(fsView)
                        addView(
                            fsView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            ),
                        )
                    }
                },
            )
            IconButton(
                onClick = {
                    customFullscreenCallback?.onCustomViewHidden()
                    customFullscreenView = null
                    customFullscreenCallback = null
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .size(48.dp)
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                    .testTag("exit_video_fullscreen_button"),
            ) {
                Icon(
                    imageVector = Icons.Default.FullscreenExit,
                    contentDescription = "Exit fullscreen video",
                    tint = Color.White,
                )
            }
        }
    }

    private fun ensureActiveWebView(): WebView? {
        if (isDestroyed) return null
        return webView ?: createWebView()
    }



    private fun bundleToBytes(bundle: Bundle): ByteArray? {
        val parcel = Parcel.obtain()
        return try {
            parcel.writeBundle(bundle)
            parcel.marshall()
        } catch (_: Throwable) {
            null
        } finally {
            parcel.recycle()
        }
    }

    private fun bytesToBundle(bytes: ByteArray): Bundle? {
        val parcel = Parcel.obtain()
        return try {
            parcel.unmarshall(bytes, 0, bytes.size)
            parcel.setDataPosition(0)
            parcel.readBundle(javaClass.classLoader)
        } catch (_: Throwable) {
            null
        } finally {
            parcel.recycle()
        }
    }
}
