package com.example.blackbrowser.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val syncEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudBookmark(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val url: String = "",
    val host: String = "",
    val folderName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudShortcut(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val url: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudHistoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val url: String = "",
    val host: String = "",
    val visitedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudTab(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val url: String = "",
    val host: String = "",
    val desktopMode: Boolean = false,
    val sortOrder: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudBrowserSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val searchEngine: String = "GOOGLE",
    val themeMode: String = "DARK",
    val homepageUrl: String = "blackbrowser://home",
    val startupBehavior: String = "RESTORE_TABS",
    val addressBarPosition: String = "TOP",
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
    val networkMode: String = "AUTO_BDIX",
    val fastModeEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

fun deterministicCloudDocId(prefix: String, uniqueKey: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(uniqueKey.trim().lowercase().toByteArray(Charsets.UTF_8))
    val hex = digest.joinToString("") { "%02x".format(it) }.take(32)
    val safePrefix = prefix.replace(Regex("[^a-zA-Z0-9_\\-]"), "").ifBlank { "doc" }
    return "${safePrefix}_$hex"
}
