package com.example.blackbrowser.engine.webview

import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.view.View
import android.webkit.GeolocationPermissions
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import com.example.blackbrowser.engine.api.EngineEvents
import com.example.blackbrowser.engine.api.JsDialogType
import com.example.blackbrowser.engine.api.SitePermissionType
import java.util.concurrent.atomic.AtomicBoolean

internal class WebChromeClientImpl(
    private val isIncognito: Boolean,
    private val getCurrentUrl: () -> String?,
    private val emitEvent: (EngineEvents) -> Unit,
    private val onShowCustomFullscreenView: (View, CustomViewCallback?) -> Unit,
    private val onHideCustomFullscreenView: () -> Unit,
) : WebChromeClient() {

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        super.onProgressChanged(view, newProgress)
        emitEvent(EngineEvents.PageProgressChanged(newProgress.coerceIn(0, 100)))
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        super.onReceivedTitle(view, title)
        val safeTitle = title?.trim().orEmpty()
        if (safeTitle.isNotEmpty()) {
            emitEvent(EngineEvents.TitleReceived(safeTitle))
        }
    }

    override fun onReceivedIcon(view: WebView?, icon: Bitmap?) {
        super.onReceivedIcon(view, icon)
        val url = view?.url ?: getCurrentUrl().orEmpty()
        if (icon != null && url.isNotBlank()) {
            emitEvent(EngineEvents.FaviconReceived(url = url, icon = icon))
        }
    }

    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
        if (view == null) {
            callback?.onCustomViewHidden()
            return
        }
        onShowCustomFullscreenView(view, callback)
        emitEvent(EngineEvents.FullscreenMediaRequested)
    }

    override fun onHideCustomView() {
        onHideCustomFullscreenView()
        emitEvent(EngineEvents.FullscreenMediaExited)
    }

    override fun onPermissionRequest(request: PermissionRequest?) {
        val req = request ?: return
        val mappedTypes = req.resources.mapNotNull { res ->
            when (res) {
                PermissionRequest.RESOURCE_VIDEO_CAPTURE -> SitePermissionType.CAMERA
                PermissionRequest.RESOURCE_AUDIO_CAPTURE -> SitePermissionType.MICROPHONE
                PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID -> SitePermissionType.PROTECTED_MEDIA
                else -> null
            }
        }.toSet()

        if (mappedTypes.isEmpty()) {
            req.deny()
            return
        }

        val origin = req.origin?.toString() ?: getCurrentUrl().orEmpty()
        val handled = AtomicBoolean(false)
        emitEvent(
            EngineEvents.PermissionRequested(
                origin = origin,
                requestedTypes = mappedTypes,
                onDecision = { granted ->
                    if (handled.compareAndSet(false, true)) {
                        if (granted) {
                            req.grant(req.resources)
                        } else {
                            req.deny()
                        }
                    }
                },
            ),
        )
    }

    override fun onGeolocationPermissionsShowPrompt(
        origin: String?,
        callback: GeolocationPermissions.Callback?,
    ) {
        val cb = callback ?: return
        val safeOrigin = origin ?: getCurrentUrl().orEmpty()
        val handled = AtomicBoolean(false)
        emitEvent(
            EngineEvents.GeolocationRequested(
                origin = safeOrigin,
                onDecision = { granted, retain ->
                    if (handled.compareAndSet(false, true)) {
                        cb.invoke(safeOrigin, granted, retain && !isIncognito)
                    }
                },
            ),
        )
    }

    override fun onShowFileChooser(
        webView: WebView?,
        filePathCallback: ValueCallback<Array<Uri>>?,
        fileChooserParams: FileChooserParams?,
    ): Boolean {
        val cb = filePathCallback ?: return false
        val acceptTypes = fileChooserParams?.acceptTypes
            ?.filter { it.isNotBlank() }
            ?.ifEmpty { listOf("*/*") }
            ?: listOf("*/*")
        val allowMultiple = fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE
        val handled = AtomicBoolean(false)

        emitEvent(
            EngineEvents.FileUploadRequested(
                acceptTypes = acceptTypes,
                allowMultiple = allowMultiple,
                onFilesSelected = { uris ->
                    if (handled.compareAndSet(false, true)) {
                        if (uris.isEmpty()) {
                            cb.onReceiveValue(null)
                        } else {
                            cb.onReceiveValue(uris.toTypedArray())
                        }
                    }
                },
            ),
        )
        return true
    }

    override fun onJsAlert(
        view: WebView?,
        url: String?,
        message: String?,
        result: JsResult?,
    ): Boolean {
        val res = result ?: return false
        val handled = AtomicBoolean(false)
        emitEvent(
            EngineEvents.JsDialogRequested(
                type = JsDialogType.ALERT,
                originUrl = url.orEmpty(),
                message = message.orEmpty(),
                defaultPromptValue = null,
                onConfirm = {
                    if (handled.compareAndSet(false, true)) res.confirm()
                },
                onCancel = {
                    if (handled.compareAndSet(false, true)) res.cancel()
                },
            ),
        )
        return true
    }

    override fun onJsConfirm(
        view: WebView?,
        url: String?,
        message: String?,
        result: JsResult?,
    ): Boolean {
        val res = result ?: return false
        val handled = AtomicBoolean(false)
        emitEvent(
            EngineEvents.JsDialogRequested(
                type = JsDialogType.CONFIRM,
                originUrl = url.orEmpty(),
                message = message.orEmpty(),
                defaultPromptValue = null,
                onConfirm = {
                    if (handled.compareAndSet(false, true)) res.confirm()
                },
                onCancel = {
                    if (handled.compareAndSet(false, true)) res.cancel()
                },
            ),
        )
        return true
    }

    override fun onJsPrompt(
        view: WebView?,
        url: String?,
        message: String?,
        defaultValue: String?,
        result: JsPromptResult?,
    ): Boolean {
        val res = result ?: return false
        val handled = AtomicBoolean(false)
        emitEvent(
            EngineEvents.JsDialogRequested(
                type = JsDialogType.PROMPT,
                originUrl = url.orEmpty(),
                message = message.orEmpty(),
                defaultPromptValue = defaultValue,
                onConfirm = { text ->
                    if (handled.compareAndSet(false, true)) {
                        res.confirm(text.orEmpty())
                    }
                },
                onCancel = {
                    if (handled.compareAndSet(false, true)) res.cancel()
                },
            ),
        )
        return true
    }

    override fun onCreateWindow(
        view: WebView?,
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: Message?,
    ): Boolean {
        val hitTest = view?.hitTestResult
        val directUrl = hitTest?.extra
        if (!directUrl.isNullOrBlank() && (directUrl.startsWith("http://") || directUrl.startsWith("https://"))) {
            emitEvent(EngineEvents.OpenNewTabRequested(url = directUrl, isIncognito = isIncognito))
            return false
        }

        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
        val context = view?.context ?: return false
        val tempWebView = WebView(context)
        tempWebView.webViewClient = object : android.webkit.WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: android.webkit.WebResourceRequest?,
            ): Boolean {
                val target = request?.url?.toString()
                if (!target.isNullOrBlank()) {
                    emitEvent(EngineEvents.OpenNewTabRequested(url = target, isIncognito = isIncognito))
                }
                tempWebView.destroy()
                return true
            }
        }
        transport.webView = tempWebView
        resultMsg.sendToTarget()
        return true
    }
}
