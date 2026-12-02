package com.example.blackbrowser.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class GitHubAppUpdater(
    private val client: OkHttpClient = defaultHttpClient(),
    private val apiBaseUrl: String = GitHubUpdateDefaults.GITHUB_API_BASE,
    private val rawBaseUrl: String = GitHubUpdateDefaults.RAW_GITHUB_BASE,
) {
    suspend fun checkForUpdate(
        repoInput: String,
        currentVersionName: String,
        currentVersionCode: Int,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val repoSlug = GitHubUpdateParser.normalizeRepoSlug(repoInput)
            ?: return@withContext UpdateCheckResult.Failure(
                reason = "GitHub repository is not configured. Use owner/repo format in Settings.",
                isNotConfigured = true,
            )

        val apiResult = fetchLatestReleaseFromApi(repoSlug, currentVersionName)
        val manifestResult = fetchManifestFromRaw(repoSlug, currentVersionName)

        val releaseInfo = mergeReleaseAndManifest(
            apiRelease = apiResult.release,
            manifestRelease = manifestResult.release,
        )

        if (releaseInfo == null) {
            val reason = apiResult.errorMessage
                ?: manifestResult.errorMessage
                ?: "No GitHub release or update.json found for $repoSlug."
            return@withContext UpdateCheckResult.Failure(
                reason = reason,
                isNotConfigured = apiResult.httpStatus == 404 && manifestResult.httpStatus == 404,
            )
        }

        val isNewer = AppVersionComparator.isNewerVersion(
            remoteVersionName = releaseInfo.versionName,
            remoteVersionCode = releaseInfo.versionCode,
            currentVersionName = currentVersionName,
            currentVersionCode = currentVersionCode,
        )

        if (isNewer) {
            UpdateCheckResult.UpdateFound(releaseInfo)
        } else {
            UpdateCheckResult.AlreadyUpToDate(
                currentVersion = currentVersionName,
                latestTag = releaseInfo.tagName,
            )
        }
    }

    private fun mergeReleaseAndManifest(
        apiRelease: GitHubReleaseInfo?,
        manifestRelease: GitHubReleaseInfo?,
    ): GitHubReleaseInfo? {
        if (apiRelease == null) return manifestRelease
        if (manifestRelease == null) return apiRelease

        val apiNewer = AppVersionComparator.compareSemVer(
            apiRelease.versionName,
            manifestRelease.versionName,
        ) >= 0

        return if (apiNewer) {
            val sameVersion = AppVersionComparator.compareSemVer(
                apiRelease.versionName,
                manifestRelease.versionName,
            ) == 0
            apiRelease.copy(
                versionCode = if (sameVersion) manifestRelease.versionCode else apiRelease.versionCode,
                apkDownloadUrl = apiRelease.apkDownloadUrl ?: if (sameVersion) manifestRelease.apkDownloadUrl else null,
                apkFileName = apiRelease.apkFileName ?: if (sameVersion) manifestRelease.apkFileName else null,
                apkSizeBytes = if (apiRelease.apkSizeBytes > 0L) apiRelease.apkSizeBytes else if (sameVersion) manifestRelease.apkSizeBytes else 0L,
            )
        } else {
            manifestRelease
        }
    }

    private data class FetchOutcome(
        val release: GitHubReleaseInfo? = null,
        val httpStatus: Int = 0,
        val errorMessage: String? = null,
    )

    private fun fetchLatestReleaseFromApi(repoSlug: String, currentVersionName: String): FetchOutcome {
        val url = "${apiBaseUrl.trimEnd('/')}/repos/$repoSlug/releases/latest"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "BlackBrowser-Android/$currentVersionName")
            .get()
            .build()

        return runCatching {
            client.newCall(request).execute().use { response ->
                val code = response.code
                val body = response.body?.string().orEmpty()
                when {
                    response.isSuccessful && body.isNotBlank() -> {
                        val parsed = GitHubUpdateParser.parseGitHubReleaseJson(repoSlug, body)
                        FetchOutcome(
                            release = parsed,
                            httpStatus = code,
                            errorMessage = if (parsed == null) "Could not parse GitHub release metadata." else null,
                        )
                    }
                    code == 404 -> FetchOutcome(httpStatus = 404, errorMessage = "No published GitHub release found.")
                    code == 403 -> FetchOutcome(httpStatus = 403, errorMessage = "GitHub API rate limit reached; checking raw update manifest.")
                    else -> FetchOutcome(httpStatus = code, errorMessage = "GitHub returned HTTP $code.")
                }
            }
        }.getOrElse { err ->
            FetchOutcome(errorMessage = err.localizedMessage ?: "Network error while checking GitHub.")
        }
    }

    private fun fetchManifestFromRaw(repoSlug: String, currentVersionName: String): FetchOutcome {
        val branches = listOf("main", "master")
        var lastOutcome = FetchOutcome(httpStatus = 404, errorMessage = "No update.json found on GitHub.")
        for (branch in branches) {
            val url = "${rawBaseUrl.trimEnd('/')}/$repoSlug/$branch/update.json"
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("Cache-Control", "no-cache")
                .header("User-Agent", "BlackBrowser-Android/$currentVersionName")
                .get()
                .build()

            val outcome = runCatching {
                client.newCall(request).execute().use { response ->
                    val code = response.code
                    val body = response.body?.string().orEmpty()
                    if (response.isSuccessful && body.isNotBlank()) {
                        val parsed = GitHubUpdateParser.parseUpdateManifestJson(repoSlug, body)
                        FetchOutcome(
                            release = parsed,
                            httpStatus = code,
                            errorMessage = if (parsed == null) "Invalid update.json format." else null,
                        )
                    } else {
                        FetchOutcome(httpStatus = code, errorMessage = "No update.json on $branch branch (HTTP $code).")
                    }
                }
            }.getOrElse { err ->
                FetchOutcome(errorMessage = err.localizedMessage ?: "Unable to reach GitHub raw manifest.")
            }

            if (outcome.release != null) return outcome
            lastOutcome = outcome
        }
        return lastOutcome
    }

    companion object {
        fun defaultHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .followRedirects(true)
                .build()
        }
    }
}
