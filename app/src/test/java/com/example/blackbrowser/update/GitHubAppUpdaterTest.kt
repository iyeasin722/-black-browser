package com.example.blackbrowser.update

import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubAppUpdaterTest {

    @Test
    fun `normalizeRepoSlug handles short slugs and full github URLs`() {
        assertEquals("yeasinxyz/black-browser", GitHubUpdateParser.normalizeRepoSlug("yeasinxyz/black-browser"))
        assertEquals("yeasinxyz/black-browser", GitHubUpdateParser.normalizeRepoSlug("https://github.com/yeasinxyz/black-browser"))
        assertEquals("yeasinxyz/black-browser", GitHubUpdateParser.normalizeRepoSlug("https://github.com/yeasinxyz/black-browser.git"))
        assertEquals("yeasinxyz/black-browser", GitHubUpdateParser.normalizeRepoSlug("github.com/yeasinxyz/black-browser/releases"))
        assertEquals("iyeasin722/-black-browser", GitHubUpdateParser.normalizeRepoSlug("https://github.com/iyeasin722/-black-browser"))
        assertNull(GitHubUpdateParser.normalizeRepoSlug("invalid-repo-name"))
        assertNull(GitHubUpdateParser.normalizeRepoSlug(""))
    }

    @Test
    fun `version comparator handles semver and versionCode accurately`() {
        assertTrue(AppVersionComparator.isNewerVersion("1.0.1", 0, "1.0.0", 1))
        assertTrue(AppVersionComparator.isNewerVersion("v1.10.0", 0, "1.2.0", 1))
        assertTrue(AppVersionComparator.isNewerVersion("1.0.0", 2, "1.0.0", 1))
        assertTrue(AppVersionComparator.compareSemVer("1.0.0", "1.0.0-beta.1") > 0)
        assertFalse(AppVersionComparator.isNewerVersion("1.0.0", 1, "1.0.0", 1))
        assertFalse(AppVersionComparator.isNewerVersion("0.9.9", 1, "1.0.0", 1))
    }

    @Test
    fun `parseGitHubReleaseJson prefers release apk asset over debug apk`() {
        val json = """
            {
              "tag_name": "v1.2.0",
              "name": "Black Browser 1.2.0",
              "body": "- Faster BDIX mode\n- Fixed downloads",
              "html_url": "https://github.com/yeasinxyz/black-browser/releases/tag/v1.2.0",
              "published_at": "2026-12-01T10:00:00Z",
              "draft": false,
              "assets": [
                {
                  "name": "app-debug.apk",
                  "size": 10485760,
                  "browser_download_url": "https://github.com/yeasinxyz/black-browser/releases/download/v1.2.0/app-debug.apk"
                },
                {
                  "name": "BlackBrowser-release.apk",
                  "size": 9437184,
                  "browser_download_url": "https://github.com/yeasinxyz/black-browser/releases/download/v1.2.0/BlackBrowser-release.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = GitHubUpdateParser.parseGitHubReleaseJson("yeasinxyz/black-browser", json)
        assertEquals("1.2.0", parsed?.versionName)
        assertEquals("v1.2.0", parsed?.tagName)
        assertEquals("BlackBrowser-release.apk", parsed?.apkFileName)
        assertEquals(9437184L, parsed?.apkSizeBytes)
        assertEquals(UpdateSource.GITHUB_RELEASE, parsed?.source)
    }

    @Test
    fun `parseUpdateManifestJson reads versionCode and fallbackApkUrl`() {
        val manifest = """
            {
              "versionCode": 4,
              "versionName": "1.1.0",
              "tag": "v1.1.0",
              "title": "Black Browser 1.1.0",
              "releaseNotes": "New Obsidian update",
              "fallbackApkUrl": "https://raw.githubusercontent.com/yeasinxyz/black-browser/main/APK_DOWNLOAD/app-debug.apk",
              "apkSizeBytes": 12582912
            }
        """.trimIndent()

        val parsed = GitHubUpdateParser.parseUpdateManifestJson("yeasinxyz/black-browser", manifest)
        assertEquals(4, parsed?.versionCode)
        assertEquals("1.1.0", parsed?.versionName)
        assertEquals(
            "https://raw.githubusercontent.com/yeasinxyz/black-browser/main/APK_DOWNLOAD/app-debug.apk",
            parsed?.apkDownloadUrl,
        )
        assertEquals("app-debug.apk", parsed?.apkFileName)
        assertEquals(UpdateSource.RAW_MANIFEST, parsed?.source)
    }

    @Test
    fun `parseUpdateManifestJson resolves relative apkUrl against raw github main branch`() {
        val manifest = """
            {
              "versionCode": 1,
              "versionName": "1.0.0",
              "tag": "v1.0.0",
              "apkUrl": "APK_DOWNLOAD/BlackBrowser-v1.0.0.apk",
              "apkFileName": "BlackBrowser-v1.0.0.apk"
            }
        """.trimIndent()

        val parsed = GitHubUpdateParser.parseUpdateManifestJson("yeasinxyz/black-browser", manifest)
        assertEquals(
            "https://raw.githubusercontent.com/yeasinxyz/black-browser/main/APK_DOWNLOAD/BlackBrowser-v1.0.0.apk",
            parsed?.apkDownloadUrl,
        )
    }

    @Test
    fun `updater falls back to raw update json when github releases returns 404`() = runBlocking {
        val client = mockClient { url ->
            when {
                url.endsWith("/releases/latest") -> 404 to """{"message":"Not Found"}"""
                url.endsWith("/main/update.json") -> 200 to """
                    {
                      "versionCode": 3,
                      "versionName": "1.0.2",
                      "tag": "v1.0.2",
                      "releaseNotes": "Direct main branch APK update",
                      "apkUrl": "https://raw.githubusercontent.com/yeasinxyz/black-browser/main/APK_DOWNLOAD/BlackBrowser-v1.0.2.apk",
                      "apkSizeBytes": 8388608
                    }
                """.trimIndent()
                else -> 404 to "{}"
            }
        }

        val updater = GitHubAppUpdater(
            client = client,
            apiBaseUrl = "https://mock.api.github.com",
            rawBaseUrl = "https://mock.raw.githubusercontent.com",
        )

        val result = updater.checkForUpdate(
            repoInput = "https://github.com/yeasinxyz/black-browser",
            currentVersionName = "1.0.0",
            currentVersionCode = 1,
        )

        assertTrue(result is UpdateCheckResult.UpdateFound)
        val found = result as UpdateCheckResult.UpdateFound
        assertEquals("1.0.2", found.release.versionName)
        assertEquals(3, found.release.versionCode)
        assertEquals("BlackBrowser-v1.0.2.apk", found.release.apkFileName)
    }

    @Test
    fun `updater returns AlreadyUpToDate when github version matches installed version`() = runBlocking {
        val client = mockClient { url ->
            when {
                url.endsWith("/releases/latest") -> 200 to """
                    {
                      "tag_name": "v1.0.0",
                      "name": "Black Browser 1.0.0",
                      "body": "Initial release",
                      "html_url": "https://github.com/yeasinxyz/black-browser/releases/tag/v1.0.0",
                      "assets": []
                    }
                """.trimIndent()
                else -> 404 to "{}"
            }
        }

        val updater = GitHubAppUpdater(
            client = client,
            apiBaseUrl = "https://mock.api.github.com",
            rawBaseUrl = "https://mock.raw.githubusercontent.com",
        )

        val result = updater.checkForUpdate(
            repoInput = "yeasinxyz/black-browser",
            currentVersionName = "1.0.0",
            currentVersionCode = 1,
        )

        assertTrue(result is UpdateCheckResult.AlreadyUpToDate)
    }

    private fun mockClient(handler: (String) -> Pair<Int, String>): OkHttpClient {
        val interceptor = Interceptor { chain ->
            val request = chain.request()
            val (code, body) = handler(request.url.toString())
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code == 200) "OK" else "Error")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }
        return OkHttpClient.Builder().addInterceptor(interceptor).build()
    }
}
