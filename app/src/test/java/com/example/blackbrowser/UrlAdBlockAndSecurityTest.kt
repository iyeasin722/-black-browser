package com.example.blackbrowser

import android.app.DownloadManager
import com.example.blackbrowser.data.preferences.SearchEngine
import com.example.blackbrowser.security.ResolvedInput
import com.example.blackbrowser.security.UrlNavigationPolicy
import com.example.blackbrowser.security.UrlValidatorAndResolver
import com.example.blackbrowser.security.adblock.AdBlockFilterEngine
import com.example.blackbrowser.system.BrowserDownloadManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlAdBlockAndSecurityTest {

    @Test
    fun `smart address bar distinguishes domains from search queries and upgrades to https`() {
        val domainResult = UrlValidatorAndResolver.resolveUserInput("example.com/docs", SearchEngine.GOOGLE)
        assertTrue(domainResult is ResolvedInput.WebUrl)
        assertEquals("https://example.com/docs", (domainResult as ResolvedInput.WebUrl).url)

        val searchResult = UrlValidatorAndResolver.resolveUserInput("android webview autofill", SearchEngine.DUCKDUCKGO)
        assertTrue(searchResult is ResolvedInput.SearchQuery)
        assertTrue((searchResult as ResolvedInput.SearchQuery).searchUrl.startsWith("https://duckduckgo.com/?q="))
    }

    @Test
    fun `malformed explicit http and https urls are flagged as InvalidUrl`() {
        assertTrue(UrlValidatorAndResolver.resolveUserInput("https://", SearchEngine.GOOGLE) is ResolvedInput.InvalidUrl)
        assertTrue(UrlValidatorAndResolver.resolveUserInput("https://bad host.com", SearchEngine.GOOGLE) is ResolvedInput.InvalidUrl)
        assertTrue(UrlValidatorAndResolver.resolveUserInput("https://example..com", SearchEngine.GOOGLE) is ResolvedInput.InvalidUrl)
        assertTrue(UrlValidatorAndResolver.resolveUserInput("javascript:alert(1)", SearchEngine.GOOGLE) is ResolvedInput.BlockedScheme)
    }

    @Test
    fun `dangerous schemes are blocked and external schemes prompt`() {
        assertEquals(
            UrlNavigationPolicy.BLOCK_DANGEROUS_SCHEME,
            UrlValidatorAndResolver.classifyUrlForWebView("javascript:alert(1)"),
        )
        assertEquals(
            UrlNavigationPolicy.BLOCK_DANGEROUS_SCHEME,
            UrlValidatorAndResolver.classifyUrlForWebView("file:///data/data/secret.txt"),
        )
        assertEquals(
            UrlNavigationPolicy.OPEN_EXTERNAL_APP,
            UrlValidatorAndResolver.classifyUrlForWebView("mailto:test@example.com"),
        )
        assertEquals(
            UrlNavigationPolicy.ALLOW_IN_WEBVIEW,
            UrlValidatorAndResolver.classifyUrlForWebView("https://yeasinxyz.com"),
        )
    }

    @Test
    fun `easylist adblocker blocks third-party ads, respects exceptions, and spares main frame`() {
        val adBlocker = AdBlockFilterEngine()
        adBlocker.loadRules(
            listOf(
                "! Comment line",
                "||doubleclick.net^\$third-party",
                "||adservice.google.com^",
                "@@||accounts.google.com^",
            ),
        )

        // Third-party ad script blocked on example.com
        assertTrue(
            adBlocker.shouldBlock(
                requestUrl = "https://pubads.g.doubleclick.net/gampad/ads",
                pageUrl = "https://news.example.com/article",
                isMainFrame = false,
            ),
        )

        // Main frame navigation is never blocked
        assertFalse(
            adBlocker.shouldBlock(
                requestUrl = "https://adservice.google.com/",
                pageUrl = "https://adservice.google.com/",
                isMainFrame = true,
            ),
        )

        // Exception rule allows essential login flow
        assertFalse(
            adBlocker.shouldBlock(
                requestUrl = "https://accounts.google.com/ServiceLogin",
                pageUrl = "https://example.com",
                isMainFrame = false,
            ),
        )
    }

    @Test
    fun `hosts file lines work alongside EasyList rules and stats track blocks`() {
        val adBlocker = AdBlockFilterEngine()
        adBlocker.loadRules(
            listOf(
                "0.0.0.0 tracker.badnetwork.test",
                "127.0.0.1 banner.ads.test",
            ),
        )
        assertTrue(
            adBlocker.shouldBlock(
                requestUrl = "https://tracker.badnetwork.test/pixel.gif",
                pageUrl = "https://publisher.example.com",
                isMainFrame = false,
            ),
        )
        assertEquals(1, adBlocker.getStats().sessionBlockedCount)
    }

    @Test
    fun `download error codes map to clear user messages`() {
        assertTrue(
            BrowserDownloadManager.mapDownloadErrorReason(DownloadManager.ERROR_INSUFFICIENT_SPACE)
                .contains("storage", ignoreCase = true),
        )
        assertTrue(
            BrowserDownloadManager.mapDownloadErrorReason(DownloadManager.ERROR_HTTP_DATA_ERROR)
                .contains("interrupted", ignoreCase = true),
        )
        assertTrue(
            BrowserDownloadManager.mapDownloadErrorReason(DownloadManager.ERROR_UNHANDLED_HTTP_CODE)
                .contains("authentication", ignoreCase = true),
        )
    }
}
