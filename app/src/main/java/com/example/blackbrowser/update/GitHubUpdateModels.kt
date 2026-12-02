package com.example.blackbrowser.update

import com.example.blackbrowser.update.SimpleJson.optBoolean
import com.example.blackbrowser.update.SimpleJson.optInt
import com.example.blackbrowser.update.SimpleJson.optLong
import com.example.blackbrowser.update.SimpleJson.optObjectList
import com.example.blackbrowser.update.SimpleJson.optString
import java.util.Locale

enum class UpdateSource {
    GITHUB_RELEASE,
    RAW_MANIFEST,
}

data class GitHubReleaseInfo(
    val repoSlug: String,
    val tagName: String,
    val versionName: String,
    val versionCode: Int,
    val releaseTitle: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
    val publishedAt: String,
    val source: UpdateSource,
)

sealed interface AppUpdateUiState {
    data object Idle : AppUpdateUiState

    data class Checking(val manual: Boolean) : AppUpdateUiState

    data class Available(
        val release: GitHubReleaseInfo,
        val isManualCheck: Boolean,
        val promptVisible: Boolean = true,
    ) : AppUpdateUiState

    data class Downloading(
        val release: GitHubReleaseInfo,
        val metadataId: Long,
        val fileName: String,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val progressPercent: Int?,
        val promptVisible: Boolean = true,
    ) : AppUpdateUiState

    data class ReadyToInstall(
        val release: GitHubReleaseInfo,
        val metadataId: Long,
        val fileName: String,
        val promptVisible: Boolean = true,
    ) : AppUpdateUiState

    data class UpToDate(
        val currentVersion: String,
        val checkedAtEpochMs: Long,
        val isManualCheck: Boolean,
    ) : AppUpdateUiState

    data class Error(
        val message: String,
        val isManualCheck: Boolean,
    ) : AppUpdateUiState
}

sealed interface UpdateCheckResult {
    data class UpdateFound(val release: GitHubReleaseInfo) : UpdateCheckResult
    data class AlreadyUpToDate(val currentVersion: String, val latestTag: String?) : UpdateCheckResult
    data class Failure(val reason: String, val isNotConfigured: Boolean = false) : UpdateCheckResult
}

object GitHubUpdateDefaults {
    const val DEFAULT_GITHUB_REPO = "iyeasin722/-black-browser"
    const val GITHUB_API_BASE = "https://api.github.com"
    const val RAW_GITHUB_BASE = "https://raw.githubusercontent.com"
}

object GitHubUpdateParser {

    private val repoSlugPattern = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")

    fun normalizeRepoSlug(rawInput: String): String? {
        var cleaned = rawInput.trim()
        if (cleaned.isEmpty()) return null

        cleaned = cleaned
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .removePrefix("github.com/")
            .removeSuffix("/")
            .removeSuffix(".git")

        val segments = cleaned.split('/').filter { it.isNotBlank() }
        if (segments.size < 2) return null

        val candidate = "${segments[0]}/${segments[1]}"
        return if (repoSlugPattern.matches(candidate)) candidate else null
    }

    fun parseGitHubReleaseJson(repoSlug: String, jsonBody: String): GitHubReleaseInfo? {
        return runCatching {
            val root = SimpleJson.parseObject(jsonBody) ?: return@runCatching null
            if (root.optBoolean("draft", false)) return@runCatching null

            val tagName = root.optString("tag_name").trim()
            val releaseName = root.optString("name").trim()
            val cleanVersion = extractVersionName(tagName.ifBlank { releaseName })
            if (cleanVersion.isBlank()) return@runCatching null

            val body = root.optString("body").trim()
                .ifBlank { "New update $tagName is available on GitHub." }
            val htmlUrl = root.optString("html_url").trim()
                .ifBlank { "https://github.com/$repoSlug/releases/latest" }
            val publishedAt = root.optString("published_at").trim()

            val assets = root.optObjectList("assets")
            val bestApk = selectBestApkAsset(assets)

            GitHubReleaseInfo(
                repoSlug = repoSlug,
                tagName = tagName.ifBlank { "v$cleanVersion" },
                versionName = cleanVersion,
                versionCode = 0,
                releaseTitle = releaseName.ifBlank { "Black Browser $cleanVersion" },
                releaseNotes = body,
                releasePageUrl = htmlUrl,
                apkDownloadUrl = bestApk?.first,
                apkFileName = bestApk?.second,
                apkSizeBytes = bestApk?.third ?: 0L,
                publishedAt = publishedAt,
                source = UpdateSource.GITHUB_RELEASE,
            )
        }.getOrNull()
    }

    fun parseUpdateManifestJson(repoSlug: String, jsonBody: String): GitHubReleaseInfo? {
        return runCatching {
            val root = SimpleJson.parseObject(jsonBody) ?: return@runCatching null
            val versionCode = root.optInt("versionCode", 0).coerceAtLeast(0)
            val rawVersionName = root.optString("versionName").trim()
            val rawTag = root.optString("tag").trim()
            val cleanVersion = extractVersionName(rawVersionName.ifBlank { rawTag })
            if (cleanVersion.isBlank() && versionCode <= 0) return@runCatching null

            val effectiveVersion = cleanVersion.ifBlank { "$versionCode.0.0" }
            val effectiveTag = rawTag.ifBlank { "v$effectiveVersion" }
            val title = root.optString("title").trim()
                .ifBlank { "Black Browser $effectiveVersion" }
            val notes = root.optString("releaseNotes").trim()
                .ifBlank { root.optString("changelog").trim() }
                .ifBlank { "New update $effectiveTag is ready to download." }
            val primaryApkUrl = resolveManifestApkUrl(repoSlug, root.optString("apkUrl").trim())
            val fallbackApkUrl = resolveManifestApkUrl(repoSlug, root.optString("fallbackApkUrl").trim())
            val resolvedApkUrl = primaryApkUrl ?: fallbackApkUrl
            val apkFileName = root.optString("apkFileName").trim().ifBlank {
                resolvedApkUrl?.substringAfterLast('/')?.substringBefore('?')?.ifBlank { null }
                    ?: "BlackBrowser-$effectiveTag.apk"
            }
            val apkSize = root.optLong("apkSizeBytes", 0L).coerceAtLeast(0L)
            val pageUrl = root.optString("releasePageUrl").trim()
                .ifBlank { "https://github.com/$repoSlug/releases/latest" }
            val publishedAt = root.optString("publishedAt").trim()

            GitHubReleaseInfo(
                repoSlug = repoSlug,
                tagName = effectiveTag,
                versionName = effectiveVersion,
                versionCode = versionCode,
                releaseTitle = title,
                releaseNotes = notes,
                releasePageUrl = pageUrl,
                apkDownloadUrl = resolvedApkUrl,
                apkFileName = apkFileName,
                apkSizeBytes = apkSize,
                publishedAt = publishedAt,
                source = UpdateSource.RAW_MANIFEST,
            )
        }.getOrNull()
    }

    private fun resolveManifestApkUrl(repoSlug: String, rawUrl: String): String? {
        if (rawUrl.isBlank()) return null
        if (rawUrl.startsWith("http://", ignoreCase = true) || rawUrl.startsWith("https://", ignoreCase = true)) {
            return rawUrl
        }
        val cleanedPath = rawUrl.trimStart('.', '/')
        return "${GitHubUpdateDefaults.RAW_GITHUB_BASE}/$repoSlug/main/$cleanedPath"
    }

    fun extractVersionName(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val match = Regex("[0-9]+(?:\\.[0-9]+)*(?:-[A-Za-z0-9.]+)?").find(trimmed)
        return match?.value ?: trimmed.removePrefix("v").removePrefix("V")
    }

    private fun selectBestApkAsset(assets: List<Map<String, Any?>>): Triple<String, String, Long>? {
        val apkAssets = assets.mapNotNull { asset ->
            val name = asset.optString("name").trim()
            val url = asset.optString("browser_download_url").trim()
            val size = asset.optLong("size", 0L).coerceAtLeast(0L)
            if (name.endsWith(".apk", ignoreCase = true) &&
                (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true))
            ) {
                Triple(url, name, size)
            } else {
                null
            }
        }
        if (apkAssets.isEmpty()) return null

        return apkAssets.firstOrNull { (_, name, _) ->
            name.contains("release", ignoreCase = true) || name.contains("universal", ignoreCase = true)
        } ?: apkAssets.firstOrNull { (_, name, _) ->
            !name.contains("debug", ignoreCase = true)
        } ?: apkAssets.first()
    }
}

object AppVersionComparator {

    fun isNewerVersion(
        remoteVersionName: String,
        remoteVersionCode: Int,
        currentVersionName: String,
        currentVersionCode: Int,
    ): Boolean {
        if (remoteVersionCode > 0 && currentVersionCode > 0 && remoteVersionCode > currentVersionCode) {
            return true
        }
        return compareSemVer(remoteVersionName, currentVersionName) > 0
    }

    fun compareSemVer(left: String, right: String): Int {
        val leftParts = parseNumericParts(left)
        val rightParts = parseNumericParts(right)
        val maxLen = maxOf(leftParts.size, rightParts.size)
        for (i in 0 until maxLen) {
            val l = leftParts.getOrElse(i) { 0 }
            val r = rightParts.getOrElse(i) { 0 }
            if (l != r) return l.compareTo(r)
        }

        val leftPre = left.substringAfter('-', missingDelimiterValue = "")
        val rightPre = right.substringAfter('-', missingDelimiterValue = "")
        return when {
            leftPre.isEmpty() && rightPre.isNotEmpty() -> 1
            leftPre.isNotEmpty() && rightPre.isEmpty() -> -1
            else -> leftPre.compareTo(rightPre, ignoreCase = true)
        }
    }

    private fun parseNumericParts(raw: String): List<Int> {
        val cleaned = GitHubUpdateParser.extractVersionName(raw)
            .substringBefore('-')
            .substringBefore('+')
        if (cleaned.isBlank()) return listOf(0)
        return cleaned.split('.').map { segment ->
            segment.filter { it.isDigit() }.toIntOrNull() ?: 0
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return ""
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.1f MB", mb)
    }
}
