package com.example.blackbrowser.security

import com.example.blackbrowser.data.preferences.SearchEngine
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

sealed interface ResolvedInput {
    data class WebUrl(val url: String) : ResolvedInput
    data class SearchQuery(val query: String, val searchUrl: String) : ResolvedInput
    data class BlockedScheme(val rawInput: String, val scheme: String) : ResolvedInput
    data class InvalidUrl(val rawInput: String, val reason: String) : ResolvedInput
}

enum class UrlNavigationPolicy {
    ALLOW_IN_WEBVIEW,
    OPEN_EXTERNAL_APP,
    BLOCK_DANGEROUS_SCHEME,
}

object UrlValidatorAndResolver {
    private val allowedWebSchemes = setOf("http", "https")
    private val externalAppSchemes = setOf("tel", "mailto", "sms", "geo", "market", "intent")
    private val dangerousSchemes = setOf("javascript", "file", "content", "data", "vbscript")

    private val domainPattern = Regex(
        "^(localhost|([a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,})(:\\d{1,5})?(/.*)?$"
    )
    private val ipv4Pattern = Regex(
        "^((25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\.){3}(25[0-5]|2[0-4]\\d|[01]?\\d\\d?)(:\\d{1,5})?(/.*)?$"
    )

    fun resolveUserInput(
        rawInput: String,
        searchEngine: SearchEngine,
    ): ResolvedInput {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return ResolvedInput.SearchQuery("", buildSearchUrl("", searchEngine))
        }

        if (trimmed.equals("about:blank", ignoreCase = true)) {
            return ResolvedInput.WebUrl("about:blank")
        }

        val colonIndex = trimmed.indexOf(':')
        val hasExplicitScheme = colonIndex > 0 &&
            trimmed.substring(0, colonIndex).all { it.isLetterOrDigit() || it == '+' || it == '-' || it == '.' }

        if (hasExplicitScheme) {
            val scheme = trimmed.substring(0, colonIndex).lowercase()
            return when {
                scheme in allowedWebSchemes -> validateHttpUrl(trimmed)
                scheme in dangerousSchemes -> ResolvedInput.BlockedScheme(trimmed, scheme)
                else -> ResolvedInput.BlockedScheme(trimmed, scheme)
            }
        }

        val noSpaces = !trimmed.any { it.isWhitespace() }
        if (noSpaces && (domainPattern.matches(trimmed) || ipv4Pattern.matches(trimmed))) {
            val defaultScheme = if (trimmed.startsWith("localhost", ignoreCase = true) || ipv4Pattern.matches(trimmed)) {
                "http://"
            } else {
                "https://"
            }
            return ResolvedInput.WebUrl("$defaultScheme$trimmed")
        }

        return ResolvedInput.SearchQuery(
            query = trimmed,
            searchUrl = buildSearchUrl(trimmed, searchEngine),
        )
    }

    private fun validateHttpUrl(rawUrl: String): ResolvedInput {
        if (rawUrl.any { it.isWhitespace() }) {
            return ResolvedInput.InvalidUrl(rawUrl, "URLs cannot contain spaces.")
        }
        val uri = runCatching { URI(rawUrl) }.getOrElse {
            return ResolvedInput.InvalidUrl(rawUrl, "Malformed URL syntax.")
        }
        val host = uri.host
        if (host.isNullOrBlank()) {
            return ResolvedInput.InvalidUrl(rawUrl, "Missing website host name.")
        }
        if (host.contains("..") || host.startsWith(".") || host.endsWith(".")) {
            return ResolvedInput.InvalidUrl(rawUrl, "Invalid domain host '$host'.")
        }
        if (uri.port != -1 && uri.port !in 1..65535) {
            return ResolvedInput.InvalidUrl(rawUrl, "Port number out of valid range.")
        }
        return ResolvedInput.WebUrl(rawUrl)
    }

    fun buildSearchUrl(query: String, searchEngine: SearchEngine): String {
        val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.toString())
        return when (searchEngine) {
            SearchEngine.GOOGLE -> "https://www.google.com/search?q=$encoded"
            SearchEngine.BING -> "https://www.bing.com/search?q=$encoded"
            SearchEngine.DUCKDUCKGO -> "https://duckduckgo.com/?q=$encoded"
        }
    }

    fun classifyUrlForWebView(url: String): UrlNavigationPolicy {
        if (url.equals("about:blank", ignoreCase = true)) {
            return UrlNavigationPolicy.ALLOW_IN_WEBVIEW
        }
        val scheme = runCatching { URI(url).scheme?.lowercase() }.getOrNull()
            ?: url.substringBefore(':', missingDelimiterValue = "").lowercase()
        return when {
            scheme in allowedWebSchemes -> UrlNavigationPolicy.ALLOW_IN_WEBVIEW
            scheme in externalAppSchemes -> UrlNavigationPolicy.OPEN_EXTERNAL_APP
            scheme in dangerousSchemes -> UrlNavigationPolicy.BLOCK_DANGEROUS_SCHEME
            scheme.isBlank() -> UrlNavigationPolicy.BLOCK_DANGEROUS_SCHEME
            else -> UrlNavigationPolicy.OPEN_EXTERNAL_APP
        }
    }

    fun extractHost(url: String?): String {
        if (url.isNullOrBlank()) return ""
        return runCatching { URI(url).host.orEmpty() }.getOrDefault("")
    }

    fun isHttpsUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return url.startsWith("https://", ignoreCase = true)
    }
}
