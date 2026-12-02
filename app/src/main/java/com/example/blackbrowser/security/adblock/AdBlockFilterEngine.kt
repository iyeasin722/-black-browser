package com.example.blackbrowser.security.adblock

import android.content.Context
import com.example.R
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.URI
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

data class AdBlockStats(
    val totalRuleCount: Int = 0,
    val exceptionRuleCount: Int = 0,
    val sessionBlockedCount: Int = 0,
)

class AdBlockFilterEngine {

    private data class FilterRuleSet(
        val allBlockedHosts: Set<String> = emptySet(),
        val thirdPartyBlockedHosts: Set<String> = emptySet(),
        val exceptionHosts: Set<String> = emptySet(),
    )

    private val ruleSetRef = AtomicReference(FilterRuleSet())
    private val blockedCounter = AtomicInteger(0)

    fun loadFromRawResource(context: Context) {
        runCatching {
            context.resources.openRawResource(R.raw.easylist_hosts).use { stream ->
                loadFromInputStream(stream)
            }
        }
    }

    fun loadFromInputStream(inputStream: InputStream) {
        val lines = BufferedReader(InputStreamReader(inputStream)).use { reader ->
            reader.readLines()
        }
        loadRules(lines)
    }

    fun loadRules(lines: List<String>) {
        val allBlocked = HashSet<String>(512)
        val thirdPartyBlocked = HashSet<String>(512)
        val exceptions = HashSet<String>(64)

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("!") || line.startsWith("[")) continue

            if (line.startsWith("@@")) {
                val host = extractHostPattern(line.removePrefix("@@"))
                if (host != null) {
                    exceptions.add(host)
                }
                continue
            }

            // Skip cosmetic CSS element hiding rules (e.g. ##.ad-banner)
            if (line.contains("##") || line.contains("#@#")) continue

            val isThirdPartyOnly = line.contains("\$third-party") || line.contains(",third-party")
            val rulePart = line.substringBefore("$")
            val host = extractHostPattern(rulePart) ?: continue

            if (isThirdPartyOnly) {
                thirdPartyBlocked.add(host)
            } else {
                allBlocked.add(host)
            }
        }

        ruleSetRef.set(
            FilterRuleSet(
                allBlockedHosts = allBlocked,
                thirdPartyBlockedHosts = thirdPartyBlocked,
                exceptionHosts = exceptions,
            ),
        )
    }

    fun shouldBlock(
        requestUrl: String,
        pageUrl: String?,
        isMainFrame: Boolean,
    ): Boolean {
        // Never block top-level user navigation so users can always visit any site intentionally.
        if (isMainFrame) return false

        val requestHost = extractHostFromUrl(requestUrl) ?: return false
        val ruleSet = ruleSetRef.get()

        if (matchesHostOrParent(requestHost, ruleSet.exceptionHosts)) {
            return false
        }

        if (matchesHostOrParent(requestHost, ruleSet.allBlockedHosts)) {
            blockedCounter.incrementAndGet()
            return true
        }

        if (matchesHostOrParent(requestHost, ruleSet.thirdPartyBlockedHosts)) {
            val pageHost = pageUrl?.let(::extractHostFromUrl)
            if (pageHost == null || !isSameRegistrableSite(requestHost, pageHost)) {
                blockedCounter.incrementAndGet()
                return true
            }
        }

        return false
    }

    fun getStats(): AdBlockStats {
        val rules = ruleSetRef.get()
        return AdBlockStats(
            totalRuleCount = rules.allBlockedHosts.size + rules.thirdPartyBlockedHosts.size,
            exceptionRuleCount = rules.exceptionHosts.size,
            sessionBlockedCount = blockedCounter.get(),
        )
    }

    private fun extractHostPattern(pattern: String): String? {
        var cleaned = pattern.trim()
        if (cleaned.startsWith("||")) {
            cleaned = cleaned.removePrefix("||")
        } else if (cleaned.startsWith("0.0.0.0 ")) {
            cleaned = cleaned.removePrefix("0.0.0.0 ").trim()
        } else if (cleaned.startsWith("127.0.0.1 ")) {
            cleaned = cleaned.removePrefix("127.0.0.1 ").trim()
        }

        // Strip trailing EasyList separator or path wildcards
        cleaned = cleaned
            .substringBefore("^")
            .substringBefore("/")
            .substringBefore("*")
            .trim()
            .lowercase()

        if (cleaned.isEmpty() || !cleaned.contains(".") || cleaned.contains(" ")) {
            return null
        }
        return cleaned
    }

    private fun extractHostFromUrl(url: String): String? {
        val parsed = runCatching { URI(url) }.getOrNull() ?: return null
        val scheme = parsed.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return null
        return parsed.host?.lowercase()?.takeIf { it.isNotBlank() }
    }

    private fun matchesHostOrParent(host: String, set: Set<String>): Boolean {
        if (set.isEmpty()) return false
        var current: String? = host
        while (current != null) {
            if (set.contains(current)) return true
            val dotIndex = current.indexOf('.')
            current = if (dotIndex >= 0 && dotIndex + 1 < current.length) {
                current.substring(dotIndex + 1)
            } else {
                null
            }
        }
        return false
    }

    private fun isSameRegistrableSite(hostA: String, hostB: String): Boolean {
        if (hostA == hostB) return true
        val rootA = approximateRegistrableDomain(hostA)
        val rootB = approximateRegistrableDomain(hostB)
        return rootA == rootB
    }

    private fun approximateRegistrableDomain(host: String): String {
        val parts = host.split('.').filter { it.isNotBlank() }
        return if (parts.size >= 2) {
            "${parts[parts.size - 2]}.${parts[parts.size - 1]}"
        } else {
            host
        }
    }
}
