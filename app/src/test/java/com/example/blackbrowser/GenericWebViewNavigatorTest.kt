package com.example.blackbrowser

import com.example.blackbrowser.ui.components.WebContent
import com.example.blackbrowser.ui.components.WebViewError
import com.example.blackbrowser.ui.components.WebViewLoadingState
import com.example.blackbrowser.ui.components.WebViewNavigator
import com.example.blackbrowser.ui.components.WebViewState
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GenericWebViewNavigatorTest {

    @Test
    fun `webViewState initializes cleanly from Url content`() {
        val state = WebViewState(WebContent.Url("https://kotlinlang.org"))

        assertEquals("https://kotlinlang.org", state.lastLoadedUrl)
        assertEquals(WebViewLoadingState.Idle, state.loadingState)
        assertFalse(state.isLoading)
        assertFalse(state.canGoBack)
        assertFalse(state.canGoForward)
        assertNull(state.error)
    }

    @Test
    fun `webViewState clearError clears active error`() {
        val state = WebViewState(WebContent.NavigatorOnly)
        state.error = WebViewError(
            errorCode = -1,
            description = "Blocked unsafe link",
            failingUrl = "javascript:alert(1)",
            isBlockedScheme = true,
        )

        assertEquals("javascript:alert(1)", state.error?.failingUrl)
        state.clearError()
        assertNull(state.error)
    }

    @Test
    fun `navigator queues loadUrl and basic navigation commands in FIFO order before collection`() = runTest {
        val navigator = WebViewNavigator(this)

        navigator.loadUrl("  https://developer.android.com  ", mapOf("DNT" to "1"))
        navigator.reload()
        navigator.navigateBack()
        navigator.navigateForward()
        navigator.stopLoading()
        navigator.loadHtml("<h1>Hello</h1>", baseUrl = "https://example.com")

        val events = navigator.navigationEvents.take(6).toList()

        assertTrue(events[0] is WebViewNavigator.NavigationEvent.LoadUrl)
        val loadUrlEvent = events[0] as WebViewNavigator.NavigationEvent.LoadUrl
        assertEquals("https://developer.android.com", loadUrlEvent.url)
        assertEquals(mapOf("DNT" to "1"), loadUrlEvent.additionalHttpHeaders)

        assertEquals(WebViewNavigator.NavigationEvent.Reload, events[1])
        assertEquals(WebViewNavigator.NavigationEvent.NavigateBack, events[2])
        assertEquals(WebViewNavigator.NavigationEvent.NavigateForward, events[3])
        assertEquals(WebViewNavigator.NavigationEvent.StopLoading, events[4])
        assertTrue(events[5] is WebViewNavigator.NavigationEvent.LoadHtml)
    }
}
