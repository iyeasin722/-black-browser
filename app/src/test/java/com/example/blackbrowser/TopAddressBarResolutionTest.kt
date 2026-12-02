package com.example.blackbrowser

import com.example.blackbrowser.data.preferences.SearchEngine
import com.example.blackbrowser.ui.components.AddressBarSubmission
import com.example.blackbrowser.ui.components.WebViewLoadingState
import com.example.blackbrowser.ui.components.resolveLoadingProgressFraction
import com.example.blackbrowser.ui.components.resolveTopAddressInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TopAddressBarResolutionTest {

    @Test
    fun `resolveTopAddressInput normalizes bare domain to https`() {
        val result = resolveTopAddressInput("  kotlinlang.org/docs  ")
        assertTrue(result is AddressBarSubmission.NavigateToUrl)
        assertEquals("https://kotlinlang.org/docs", (result as AddressBarSubmission.NavigateToUrl).url)
    }

    @Test
    fun `resolveTopAddressInput turns search query into search URL when allowed`() {
        val result = resolveTopAddressInput(
            rawInput = "jetpack compose webview",
            searchEngine = SearchEngine.GOOGLE,
            allowSearchQueries = true,
        )
        assertTrue(result is AddressBarSubmission.NavigateToUrl)
        assertTrue((result as AddressBarSubmission.NavigateToUrl).url.startsWith("https://www.google.com/search?q="))
    }

    @Test
    fun `resolveTopAddressInput rejects search query when URL-only mode is enabled`() {
        val result = resolveTopAddressInput(
            rawInput = "not a url",
            allowSearchQueries = false,
        )
        assertTrue(result is AddressBarSubmission.Rejected)
    }

    @Test
    fun `resolveTopAddressInput blocks dangerous schemes`() {
        val jsResult = resolveTopAddressInput("javascript:alert(1)")
        assertTrue(jsResult is AddressBarSubmission.Rejected)

        val fileResult = resolveTopAddressInput("file:///etc/passwd")
        assertTrue(fileResult is AddressBarSubmission.Rejected)
    }

    @Test
    fun `resolveTopAddressInput ignores blank input`() {
        assertEquals(AddressBarSubmission.Empty, resolveTopAddressInput("   "))
    }

    @Test
    fun `resolveLoadingProgressFraction reflects WebViewLoadingState accurately`() {
        assertNull(resolveLoadingProgressFraction(WebViewLoadingState.Idle))
        assertNull(resolveLoadingProgressFraction(WebViewLoadingState.Finished))
        assertEquals(0f, resolveLoadingProgressFraction(WebViewLoadingState.Loading(0))!!, 0.001f)
        assertEquals(0.45f, resolveLoadingProgressFraction(WebViewLoadingState.Loading(45))!!, 0.001f)
        assertEquals(1f, resolveLoadingProgressFraction(WebViewLoadingState.Loading(120))!!, 0.001f)
    }
}
