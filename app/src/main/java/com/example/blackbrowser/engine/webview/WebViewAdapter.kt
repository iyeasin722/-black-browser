package com.example.blackbrowser.engine.webview

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.view.View
import android.view.autofill.AutofillManager
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import com.example.blackbrowser.engine.api.EngineConfiguration

/**
 * Isolates Android System WebView platform quirks, settings adaptation,
 * Safe Browsing checks, Autofill hints, and storage cleanup from [WebViewEngine]
 * and [WebViewSession] so UI and ViewModel layers never depend on `android.webkit`.
 */
internal object WebViewAdapter {

    private const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    fun setRemoteDebuggingEnabled(enabled: Boolean) {
        runCatching {
            WebView.setWebContentsDebuggingEnabled(enabled)
        }
    }

    fun resolveWebViewVersion(context: Context): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val pkg = runCatching { WebView.getCurrentWebViewPackage() }.getOrNull()
            if (pkg != null) {
                return "${pkg.packageName} (${pkg.versionName ?: "unknown"})"
            }
        }
        return runCatching {
            val info = context.packageManager.getPackageInfo("com.google.android.webview", 0)
            "Chromium WebView ${info.versionName ?: "System"}"
        }.getOrDefault("Android System WebView")
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun applySettings(
        target: WebView,
        config: EngineConfiguration,
        isIncognito: Boolean,
        defaultUserAgent: String,
    ) {
        val settings = target.settings
        settings.javaScriptEnabled = config.javaScriptEnabled
        settings.domStorageEnabled = config.domStorageEnabled
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.setSupportZoom(true)
        settings.setSupportMultipleWindows(true)
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.mediaPlaybackRequiresUserGesture = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.allowFileAccess = config.allowFileAccess
        settings.allowContentAccess = false
        settings.textZoom = config.textZoomPercent.coerceIn(50, 200)

        if (config.desktopMode) {
            settings.userAgentString = DESKTOP_USER_AGENT
        } else if (defaultUserAgent.isNotBlank()) {
            settings.userAgentString = defaultUserAgent
        }

        // Security best practice: never store credentials in WebView's deprecated plain-text DB.
        @Suppress("DEPRECATION")
        settings.saveFormData = false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings.safeBrowsingEnabled = config.safeBrowsingEnabled
            target.importantForAutofill = if (!isIncognito && config.autofillEnabled) {
                View.IMPORTANT_FOR_AUTOFILL_YES
            } else {
                View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            }
        }

        if (isIncognito) {
            settings.cacheMode = WebSettings.LOAD_NO_CACHE
            settings.databaseEnabled = false
            CookieManager.getInstance().setAcceptThirdPartyCookies(target, false)
        } else {
            // Respect standard HTTP Cache-Control / ETag headers and leverage connection reuse.
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            settings.databaseEnabled = true
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(config.cookiesEnabled)
            cookieManager.setAcceptThirdPartyCookies(
                target,
                config.cookiesEnabled && config.thirdPartyCookiesEnabled,
            )
        }
    }

    fun registerAutofillCallback(context: Context): Any? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val manager = context.getSystemService(AutofillManager::class.java) ?: return null
        if (!manager.isAutofillSupported) return null
        val callback = object : AutofillManager.AutofillCallback() {
            override fun onAutofillEvent(view: View, virtualId: Int, event: Int) {
                super.onAutofillEvent(view, virtualId, event)
            }
        }
        return runCatching {
            manager.registerCallback(callback)
            callback
        }.getOrNull()
    }

    fun unregisterAutofillCallback(context: Context, callbackToken: Any?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val callback = callbackToken as? AutofillManager.AutofillCallback ?: return
        val manager = context.getSystemService(AutofillManager::class.java) ?: return
        runCatching { manager.unregisterCallback(callback) }
    }

    fun finalizeAutofillSession(
        context: Context,
        isIncognito: Boolean,
        autofillEnabled: Boolean,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(AutofillManager::class.java) ?: return
        if (isIncognito || !autofillEnabled) {
            runCatching { manager.cancel() }
        } else {
            runCatching { manager.commit() }
        }
    }

    fun clearBrowsingData(
        context: Context,
        clearCache: Boolean,
        clearCookies: Boolean,
        clearStorage: Boolean,
    ) {
        if (clearCache) {
            runCatching {
                val temp = WebView(context)
                temp.clearCache(true)
                temp.destroy()
            }
        }
        if (clearCookies) {
            runCatching {
                val cookieManager = CookieManager.getInstance()
                cookieManager.removeAllCookies(null)
                cookieManager.flush()
            }
        }
        if (clearStorage) {
            runCatching {
                WebStorage.getInstance().deleteAllData()
                @Suppress("DEPRECATION")
                WebViewDatabase.getInstance(context).clearFormData()
            }
        }
    }

    fun clearIncognitoData(context: Context) {
        runCatching {
            val cookieManager = CookieManager.getInstance()
            cookieManager.removeSessionCookies(null)
            cookieManager.flush()
            val temp = WebView(context)
            temp.clearCache(true)
            temp.clearHistory()
            temp.clearFormData()
            temp.destroy()
        }
    }
}
