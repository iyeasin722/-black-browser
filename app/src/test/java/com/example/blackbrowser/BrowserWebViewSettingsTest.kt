package com.example.blackbrowser

import android.webkit.WebSettings
import com.example.blackbrowser.ui.components.BrowserWebSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserWebViewSettingsTest {

    @Test
    fun `default BrowserWebSettings enables JavaScript, DOM storage, and safe security bounds`() {
        val defaults = BrowserWebSettings()

        assertTrue(defaults.javaScriptEnabled)
        assertTrue(defaults.domStorageEnabled)
        assertTrue(defaults.useWideViewPort)
        assertTrue(defaults.loadWithOverviewMode)
        assertTrue(defaults.supportZoom)
        assertTrue(defaults.builtInZoomControls)
        assertFalse(defaults.displayZoomControls)
        assertTrue(defaults.safeBrowsingEnabled)
        assertFalse(defaults.allowFileAccess)
        assertFalse(defaults.allowContentAccess)
        assertEquals(WebSettings.MIXED_CONTENT_NEVER_ALLOW, defaults.mixedContentMode)
        assertEquals(WebSettings.LOAD_DEFAULT, defaults.cacheMode)
        assertEquals(100, defaults.textZoomPercent)
        assertNull(defaults.userAgentString)
    }

    @Test
    fun `custom BrowserWebSettings preserves explicit overrides`() {
        val custom = BrowserWebSettings(
            javaScriptEnabled = false,
            domStorageEnabled = false,
            textZoomPercent = 125,
            userAgentString = "BlackBrowser/1.0",
        )

        assertFalse(custom.javaScriptEnabled)
        assertFalse(custom.domStorageEnabled)
        assertEquals(125, custom.textZoomPercent)
        assertEquals("BlackBrowser/1.0", custom.userAgentString)
    }
}
