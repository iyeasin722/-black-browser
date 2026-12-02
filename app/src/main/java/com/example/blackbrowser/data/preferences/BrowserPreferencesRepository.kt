package com.example.blackbrowser.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.blackbrowser.cloud.CloudBrowserSettings
import com.example.blackbrowser.engine.api.EngineConfiguration
import com.example.blackbrowser.engine.api.EngineType
import com.example.blackbrowser.network.BdixDestinationConfig
import com.example.blackbrowser.network.DefaultBdixDestinations
import com.example.blackbrowser.network.IspCompatibilityHint
import com.example.blackbrowser.network.NetworkMode
import com.example.blackbrowser.update.GitHubUpdateDefaults
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class SearchEngine(val label: String, val homeUrl: String) {
    GOOGLE("Google", "https://www.google.com"),
    BING("Bing", "https://www.bing.com"),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com"),
}

enum class AppThemeMode(val label: String) {
    LIGHT("Chrome Light"),
    DARK("Chrome Dark"),
    SYSTEM("Follow System"),
}

enum class AddressBarPosition(val label: String) {
    TOP("Top"),
    BOTTOM("Bottom"),
}

enum class StartupBehavior(val label: String) {
    HOMEPAGE("Open Homepage"),
    RESTORE_TABS("Restore Previous Session"),
    NEW_TAB("Open Fresh Tab"),
}

data class BrowserPreferences(
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val homepageUrl: String = INTERNAL_HOMEPAGE_URI,
    val startupBehavior: StartupBehavior = StartupBehavior.RESTORE_TABS,
    val addressBarPosition: AddressBarPosition = AddressBarPosition.TOP,
    val showHomeButton: Boolean = true,
    val showBookmarkButton: Boolean = true,
    val javaScriptEnabled: Boolean = true,
    val cookiesEnabled: Boolean = true,
    val thirdPartyCookiesEnabled: Boolean = false,
    val safeBrowsingEnabled: Boolean = true,
    val adBlockerEnabled: Boolean = true,
    val autofillEnabled: Boolean = true,
    val doNotTrackEnabled: Boolean = true,
    val desktopSiteDefault: Boolean = false,
    val textZoomPercent: Int = 100,
    val clearIncognitoOnExit: Boolean = true,
    val defaultDownloadFolder: String = "Downloads",
    val preferredLanguage: String = "System Default",
    val preferredEngine: EngineType = EngineType.WEBVIEW,
    val networkMode: NetworkMode = NetworkMode.AUTO_BDIX,
    val fastModeEnabled: Boolean = false,
    val userIspName: String = "",
    val ispCompatibilityHint: IspCompatibilityHint = IspCompatibilityHint.UNKNOWN,
    val bdixDestinations: List<BdixDestinationConfig> = DefaultBdixDestinations.presets,
    val lastDiagnosticEpochMs: Long = 0L,
    val githubUpdateRepo: String = GitHubUpdateDefaults.DEFAULT_GITHUB_REPO,
    val autoCheckUpdates: Boolean = true,
    val dismissedUpdateTag: String = "",
) {
    companion object {
        const val INTERNAL_HOMEPAGE_URI = "blackbrowser://home"
    }

    fun toEngineConfiguration(
        isIncognito: Boolean,
        desktopOverride: Boolean? = null,
        effectiveFastMode: Boolean = fastModeEnabled || networkMode == NetworkMode.FAST_MODE,
    ): EngineConfiguration {
        return EngineConfiguration(
            isIncognito = isIncognito,
            javaScriptEnabled = javaScriptEnabled,
            domStorageEnabled = true,
            cookiesEnabled = if (isIncognito) true else cookiesEnabled,
            thirdPartyCookiesEnabled = if (isIncognito) false else thirdPartyCookiesEnabled,
            safeBrowsingEnabled = safeBrowsingEnabled,
            adBlockerEnabled = adBlockerEnabled,
            autofillEnabled = if (isIncognito) false else autofillEnabled,
            doNotTrackEnabled = doNotTrackEnabled,
            desktopMode = desktopOverride ?: desktopSiteDefault,
            textZoomPercent = textZoomPercent,
            allowFileAccess = false,
            fastModeEnabled = if (isIncognito) false else effectiveFastMode,
        )
    }
}

private val Context.browserDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "black_browser_preferences",
)

class BrowserPreferencesRepository(private val context: Context) {

    private object Keys {
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val HOMEPAGE_URL = stringPreferencesKey("homepage_url")
        val STARTUP_BEHAVIOR = stringPreferencesKey("startup_behavior")
        val ADDRESS_BAR_POSITION = stringPreferencesKey("address_bar_position")
        val SHOW_HOME_BUTTON = booleanPreferencesKey("show_home_button")
        val SHOW_BOOKMARK_BUTTON = booleanPreferencesKey("show_bookmark_button")
        val JAVASCRIPT_ENABLED = booleanPreferencesKey("javascript_enabled")
        val COOKIES_ENABLED = booleanPreferencesKey("cookies_enabled")
        val THIRD_PARTY_COOKIES = booleanPreferencesKey("third_party_cookies")
        val SAFE_BROWSING = booleanPreferencesKey("safe_browsing")
        val AD_BLOCKER = booleanPreferencesKey("ad_blocker_enabled")
        val AUTOFILL_ENABLED = booleanPreferencesKey("autofill_enabled")
        val DO_NOT_TRACK = booleanPreferencesKey("do_not_track")
        val DESKTOP_SITE_DEFAULT = booleanPreferencesKey("desktop_site_default")
        val TEXT_ZOOM_PERCENT = intPreferencesKey("text_zoom_percent")
        val CLEAR_INCOGNITO_ON_EXIT = booleanPreferencesKey("clear_incognito_on_exit")
        val DEFAULT_DOWNLOAD_FOLDER = stringPreferencesKey("default_download_folder")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val PREFERRED_ENGINE = stringPreferencesKey("preferred_engine")
        val NETWORK_MODE = stringPreferencesKey("network_mode")
        val FAST_MODE_ENABLED = booleanPreferencesKey("fast_mode_enabled")
        val USER_ISP_NAME = stringPreferencesKey("user_isp_name")
        val ISP_COMPATIBILITY_HINT = stringPreferencesKey("isp_compatibility_hint")
        val BDIX_DESTINATIONS_JSON = stringPreferencesKey("bdix_destinations_json")
        val LAST_DIAGNOSTIC_EPOCH_MS = androidx.datastore.preferences.core.longPreferencesKey("last_diagnostic_epoch_ms")
        val GITHUB_UPDATE_REPO = stringPreferencesKey("github_update_repo")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val DISMISSED_UPDATE_TAG = stringPreferencesKey("dismissed_update_tag")
    }

    val preferencesFlow: Flow<BrowserPreferences> = context.browserDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            BrowserPreferences(
                searchEngine = prefs[Keys.SEARCH_ENGINE]?.let { runCatching { SearchEngine.valueOf(it) }.getOrNull() }
                    ?: SearchEngine.GOOGLE,
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                    ?: AppThemeMode.LIGHT,
                homepageUrl = prefs[Keys.HOMEPAGE_URL] ?: BrowserPreferences.INTERNAL_HOMEPAGE_URI,
                startupBehavior = prefs[Keys.STARTUP_BEHAVIOR]?.let { runCatching { StartupBehavior.valueOf(it) }.getOrNull() }
                    ?: StartupBehavior.RESTORE_TABS,
                addressBarPosition = prefs[Keys.ADDRESS_BAR_POSITION]?.let { runCatching { AddressBarPosition.valueOf(it) }.getOrNull() }
                    ?: AddressBarPosition.TOP,
                showHomeButton = prefs[Keys.SHOW_HOME_BUTTON] ?: true,
                showBookmarkButton = prefs[Keys.SHOW_BOOKMARK_BUTTON] ?: true,
                javaScriptEnabled = prefs[Keys.JAVASCRIPT_ENABLED] ?: true,
                cookiesEnabled = prefs[Keys.COOKIES_ENABLED] ?: true,
                thirdPartyCookiesEnabled = prefs[Keys.THIRD_PARTY_COOKIES] ?: false,
                safeBrowsingEnabled = prefs[Keys.SAFE_BROWSING] ?: true,
                adBlockerEnabled = prefs[Keys.AD_BLOCKER] ?: true,
                autofillEnabled = prefs[Keys.AUTOFILL_ENABLED] ?: true,
                doNotTrackEnabled = prefs[Keys.DO_NOT_TRACK] ?: true,
                desktopSiteDefault = prefs[Keys.DESKTOP_SITE_DEFAULT] ?: false,
                textZoomPercent = (prefs[Keys.TEXT_ZOOM_PERCENT] ?: 100).coerceIn(50, 200),
                clearIncognitoOnExit = prefs[Keys.CLEAR_INCOGNITO_ON_EXIT] ?: true,
                defaultDownloadFolder = prefs[Keys.DEFAULT_DOWNLOAD_FOLDER] ?: "Downloads",
                preferredLanguage = prefs[Keys.PREFERRED_LANGUAGE] ?: "System Default",
                preferredEngine = prefs[Keys.PREFERRED_ENGINE]?.let { runCatching { EngineType.valueOf(it) }.getOrNull() }
                    ?: EngineType.WEBVIEW,
                networkMode = prefs[Keys.NETWORK_MODE]?.let { runCatching { NetworkMode.valueOf(it) }.getOrNull() }
                    ?: NetworkMode.AUTO_BDIX,
                fastModeEnabled = prefs[Keys.FAST_MODE_ENABLED] ?: false,
                userIspName = prefs[Keys.USER_ISP_NAME] ?: "",
                ispCompatibilityHint = prefs[Keys.ISP_COMPATIBILITY_HINT]?.let {
                    runCatching { IspCompatibilityHint.valueOf(it) }.getOrNull()
                } ?: IspCompatibilityHint.UNKNOWN,
                bdixDestinations = decodeDestinations(prefs[Keys.BDIX_DESTINATIONS_JSON]),
                lastDiagnosticEpochMs = prefs[Keys.LAST_DIAGNOSTIC_EPOCH_MS] ?: 0L,
                githubUpdateRepo = prefs[Keys.GITHUB_UPDATE_REPO] ?: GitHubUpdateDefaults.DEFAULT_GITHUB_REPO,
                autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
                dismissedUpdateTag = prefs[Keys.DISMISSED_UPDATE_TAG] ?: "",
            )
        }

    suspend fun setSearchEngine(engine: SearchEngine) = edit { it[Keys.SEARCH_ENGINE] = engine.name }
    suspend fun setThemeMode(mode: AppThemeMode) = edit { it[Keys.THEME_MODE] = mode.name }
    suspend fun setHomepageUrl(url: String) = edit { it[Keys.HOMEPAGE_URL] = url.ifBlank { BrowserPreferences.INTERNAL_HOMEPAGE_URI } }
    suspend fun setStartupBehavior(behavior: StartupBehavior) = edit { it[Keys.STARTUP_BEHAVIOR] = behavior.name }
    suspend fun setAddressBarPosition(position: AddressBarPosition) = edit { it[Keys.ADDRESS_BAR_POSITION] = position.name }
    suspend fun setShowHomeButton(show: Boolean) = edit { it[Keys.SHOW_HOME_BUTTON] = show }
    suspend fun setShowBookmarkButton(show: Boolean) = edit { it[Keys.SHOW_BOOKMARK_BUTTON] = show }
    suspend fun setJavaScriptEnabled(enabled: Boolean) = edit { it[Keys.JAVASCRIPT_ENABLED] = enabled }
    suspend fun setCookiesEnabled(enabled: Boolean) = edit { it[Keys.COOKIES_ENABLED] = enabled }
    suspend fun setThirdPartyCookiesEnabled(enabled: Boolean) = edit { it[Keys.THIRD_PARTY_COOKIES] = enabled }
    suspend fun setSafeBrowsingEnabled(enabled: Boolean) = edit { it[Keys.SAFE_BROWSING] = enabled }
    suspend fun setAdBlockerEnabled(enabled: Boolean) = edit { it[Keys.AD_BLOCKER] = enabled }
    suspend fun setAutofillEnabled(enabled: Boolean) = edit { it[Keys.AUTOFILL_ENABLED] = enabled }
    suspend fun setDoNotTrackEnabled(enabled: Boolean) = edit { it[Keys.DO_NOT_TRACK] = enabled }
    suspend fun setDesktopSiteDefault(enabled: Boolean) = edit { it[Keys.DESKTOP_SITE_DEFAULT] = enabled }
    suspend fun setTextZoomPercent(percent: Int) = edit { it[Keys.TEXT_ZOOM_PERCENT] = percent.coerceIn(50, 200) }
    suspend fun setClearIncognitoOnExit(enabled: Boolean) = edit { it[Keys.CLEAR_INCOGNITO_ON_EXIT] = enabled }
    suspend fun setDefaultDownloadFolder(folder: String) = edit { it[Keys.DEFAULT_DOWNLOAD_FOLDER] = folder }
    suspend fun setPreferredLanguage(lang: String) = edit { it[Keys.PREFERRED_LANGUAGE] = lang }
    suspend fun setPreferredEngine(engineType: EngineType) = edit { it[Keys.PREFERRED_ENGINE] = engineType.name }

    suspend fun setNetworkMode(mode: NetworkMode) = edit {
        it[Keys.NETWORK_MODE] = mode.name
        it[Keys.FAST_MODE_ENABLED] = (mode == NetworkMode.FAST_MODE)
    }

    suspend fun setFastModeEnabled(enabled: Boolean) = edit {
        it[Keys.FAST_MODE_ENABLED] = enabled
        it[Keys.NETWORK_MODE] = if (enabled) NetworkMode.FAST_MODE.name else NetworkMode.AUTO_BDIX.name
    }

    suspend fun setUserIspInfo(ispName: String, hint: IspCompatibilityHint) = edit {
        it[Keys.USER_ISP_NAME] = ispName.trim()
        it[Keys.ISP_COMPATIBILITY_HINT] = hint.name
    }

    suspend fun saveBdixDestinations(destinations: List<BdixDestinationConfig>) = edit {
        it[Keys.BDIX_DESTINATIONS_JSON] = encodeDestinations(destinations)
    }

    suspend fun setLastDiagnosticEpochMs(timestampMs: Long) = edit {
        it[Keys.LAST_DIAGNOSTIC_EPOCH_MS] = timestampMs
    }

    suspend fun setGithubUpdateRepo(repo: String) = edit {
        it[Keys.GITHUB_UPDATE_REPO] = repo.trim()
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) = edit {
        it[Keys.AUTO_CHECK_UPDATES] = enabled
    }

    suspend fun setDismissedUpdateTag(tag: String) = edit {
        it[Keys.DISMISSED_UPDATE_TAG] = tag.trim()
    }

    suspend fun applyCloudSettings(settings: CloudBrowserSettings) = edit {
        val searchEngine = enumValues<SearchEngine>().firstOrNull { it.name == settings.searchEngine }
            ?: SearchEngine.GOOGLE
        val themeMode = enumValues<AppThemeMode>().firstOrNull { it.name == settings.themeMode }
            ?: AppThemeMode.DARK
        val startupBehavior = enumValues<StartupBehavior>().firstOrNull { it.name == settings.startupBehavior }
            ?: StartupBehavior.RESTORE_TABS
        val addressBarPosition = enumValues<AddressBarPosition>().firstOrNull { it.name == settings.addressBarPosition }
            ?: AddressBarPosition.TOP
        val networkMode = enumValues<NetworkMode>().firstOrNull { it.name == settings.networkMode }
            ?: NetworkMode.AUTO_BDIX

        it[Keys.SEARCH_ENGINE] = searchEngine.name
        it[Keys.THEME_MODE] = themeMode.name
        it[Keys.HOMEPAGE_URL] = settings.homepageUrl.trim().ifBlank { BrowserPreferences.INTERNAL_HOMEPAGE_URI }.take(2048)
        it[Keys.STARTUP_BEHAVIOR] = startupBehavior.name
        it[Keys.ADDRESS_BAR_POSITION] = addressBarPosition.name
        it[Keys.SHOW_HOME_BUTTON] = settings.showHomeButton
        it[Keys.SHOW_BOOKMARK_BUTTON] = settings.showBookmarkButton
        it[Keys.JAVASCRIPT_ENABLED] = settings.javaScriptEnabled
        it[Keys.COOKIES_ENABLED] = settings.cookiesEnabled
        it[Keys.THIRD_PARTY_COOKIES] = settings.thirdPartyCookiesEnabled
        it[Keys.SAFE_BROWSING] = settings.safeBrowsingEnabled
        it[Keys.AD_BLOCKER] = settings.adBlockerEnabled
        it[Keys.AUTOFILL_ENABLED] = settings.autofillEnabled
        it[Keys.DO_NOT_TRACK] = settings.doNotTrackEnabled
        it[Keys.DESKTOP_SITE_DEFAULT] = settings.desktopSiteDefault
        it[Keys.TEXT_ZOOM_PERCENT] = settings.textZoomPercent.coerceIn(50, 200)
        it[Keys.CLEAR_INCOGNITO_ON_EXIT] = settings.clearIncognitoOnExit
        it[Keys.DEFAULT_DOWNLOAD_FOLDER] = settings.defaultDownloadFolder.trim().ifBlank { "Downloads" }.take(120)
        it[Keys.PREFERRED_LANGUAGE] = settings.preferredLanguage.trim().ifBlank { "System Default" }.take(80)
        it[Keys.NETWORK_MODE] = networkMode.name
        it[Keys.FAST_MODE_ENABLED] = settings.fastModeEnabled
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.browserDataStore.edit(block)
    }

    companion object {
        internal fun encodeDestinations(list: List<BdixDestinationConfig>): String {
            return list.joinToString("\n") { item ->
                listOf(
                    enc(item.id),
                    enc(item.name),
                    enc(item.url),
                    enc(item.host),
                    enc(item.category),
                    item.enabled.toString(),
                    item.userApproved.toString(),
                    item.isBuiltIn.toString(),
                ).joinToString("|")
            }
        }

        internal fun decodeDestinations(raw: String?): List<BdixDestinationConfig> {
            if (raw.isNullOrBlank()) return DefaultBdixDestinations.presets
            return runCatching {
                raw.lineSequence()
                    .filter { it.isNotBlank() }
                    .mapNotNull { line ->
                        val parts = line.split('|')
                        if (parts.size < 8) return@mapNotNull null
                        val url = dec(parts[2])
                        val host = dec(parts[3])
                        if (url.isBlank() || host.isBlank()) return@mapNotNull null
                        BdixDestinationConfig(
                            id = dec(parts[0]),
                            name = dec(parts[1]),
                            url = url,
                            host = host,
                            category = dec(parts[4]),
                            enabled = parts[5].toBooleanStrictOrNull() ?: true,
                            userApproved = parts[6].toBooleanStrictOrNull() ?: true,
                            isBuiltIn = parts[7].toBooleanStrictOrNull() ?: false,
                        )
                    }
                    .toList()
                    .ifEmpty { DefaultBdixDestinations.presets }
            }.getOrDefault(DefaultBdixDestinations.presets)
        }

        private fun enc(value: String): String =
            URLEncoder.encode(value, StandardCharsets.UTF_8.name())

        private fun dec(value: String): String =
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
    }
}
