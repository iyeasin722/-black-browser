package com.example.blackbrowser.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.blackbrowser.cloud.CloudBookmark
import com.example.blackbrowser.cloud.CloudBrowserSettings
import com.example.blackbrowser.cloud.CloudHistoryEntry
import com.example.blackbrowser.cloud.CloudShortcut
import com.example.blackbrowser.cloud.CloudTab
import com.example.blackbrowser.cloud.CloudUiState
import com.example.blackbrowser.cloud.GoogleSignInButton

@Composable
internal fun SignedOutCloudContent(
    localBookmarksCount: Int,
    localShortcutsCount: Int,
    localHistoryCount: Int,
    localNormalTabsCount: Int,
    signInError: String?,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudSync,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "Black Browser Google Cloud Sync",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "All-Data Sync via Google Cloud Firestore",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    Text(
                        text = "Sign in with Google to sync bookmarks ($localBookmarksCount), shortcuts ($localShortcutsCount), history ($localHistoryCount), open tabs ($localNormalTabsCount), and browser settings across devices.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Privacy Lock: Incognito tabs, downloads, and saved credentials never leave your device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    GoogleSignInButton(
                        onAuthSuccess = onAuthSuccess,
                        onAuthError = onAuthError,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    )

                    if (!signInError.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Text(
                                    text = signInError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun LazyListScope.cloudSettingsSection(
    settingsState: CloudUiState<CloudBrowserSettings?>,
    isBusy: Boolean,
    onApplySettings: () -> Unit,
) {
    item {
        Text(
            text = "Synced Browser Settings",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    when (settingsState) {
        is CloudUiState.Loading -> item { CloudLoadingCard("Loading synced settings...") }
        is CloudUiState.Error -> item { CloudErrorCard(settingsState.message) }
        is CloudUiState.Success -> {
            val settings = settingsState.data
            if (settings == null) {
                item {
                    CloudEmptyCard(
                        title = "No settings backed up yet",
                        subtitle = "Changes to settings auto-sync, or tap Upload to Cloud to save your profile settings.",
                    )
                }
            } else {
                item {
                    CloudBrowserSettingsCard(
                        settings = settings,
                        isBusy = isBusy,
                        onApplySettings = onApplySettings,
                    )
                }
            }
        }
    }
}

internal fun LazyListScope.cloudTabsSection(
    tabsState: CloudUiState<List<CloudTab>>,
    isBusy: Boolean,
    onOpenUrl: (String) -> Unit,
    onDeleteTab: (String) -> Unit,
    onRequestClearAll: () -> Unit,
) {
    item {
        val tabsList = (tabsState as? CloudUiState.Success)?.data.orEmpty()
        val countSuffix = (tabsState as? CloudUiState.Success)?.data?.size?.let { " ($it)" }.orEmpty()
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Synced Open Tabs$countSuffix",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            if (tabsList.isNotEmpty()) {
                TextButton(
                    onClick = onRequestClearAll,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("cloud_clear_tabs_button"),
                ) {
                    Text("Clear Cloud")
                }
            }
        }
    }
    when (tabsState) {
        is CloudUiState.Loading -> item { CloudLoadingCard("Loading synced tabs...") }
        is CloudUiState.Error -> item { CloudErrorCard(tabsState.message) }
        is CloudUiState.Success -> {
            if (tabsState.data.isEmpty()) {
                item {
                    CloudEmptyCard(
                        title = "No open tabs synced yet",
                        subtitle = "Normal open tabs sync automatically while signed in.",
                    )
                }
            } else {
                items(tabsState.data, key = { "tab_${it.id}" }) { tab ->
                    CloudTabRow(
                        tab = tab,
                        onOpen = { onOpenUrl(tab.url) },
                        onDelete = { onDeleteTab(tab.id) },
                    )
                }
            }
        }
    }
}

internal fun LazyListScope.cloudBookmarksSection(
    bookmarksState: CloudUiState<List<CloudBookmark>>,
    onOpenUrl: (String) -> Unit,
    onDeleteBookmark: (String) -> Unit,
) {
    item {
        val countSuffix = (bookmarksState as? CloudUiState.Success)?.data?.size?.let { " ($it)" }.orEmpty()
        Text(
            text = "Synced Cloud Bookmarks$countSuffix",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
    when (bookmarksState) {
        is CloudUiState.Loading -> item { CloudLoadingCard("Loading synced bookmarks...") }
        is CloudUiState.Error -> item { CloudErrorCard(bookmarksState.message) }
        is CloudUiState.Success -> {
            if (bookmarksState.data.isEmpty()) {
                item {
                    CloudEmptyCard(
                        title = "No bookmarks backed up yet",
                        subtitle = "Bookmarks sync automatically or via Upload to Cloud.",
                    )
                }
            } else {
                items(bookmarksState.data, key = { "bm_${it.id}" }) { bookmark ->
                    CloudBookmarkRow(
                        bookmark = bookmark,
                        onOpen = { onOpenUrl(bookmark.url) },
                        onDelete = { onDeleteBookmark(bookmark.id) },
                    )
                }
            }
        }
    }
}

internal fun LazyListScope.cloudShortcutsSection(
    shortcutsState: CloudUiState<List<CloudShortcut>>,
    onOpenUrl: (String) -> Unit,
    onDeleteShortcut: (String) -> Unit,
) {
    item {
        val countSuffix = (shortcutsState as? CloudUiState.Success)?.data?.size?.let { " ($it)" }.orEmpty()
        Text(
            text = "Synced Quick Shortcuts$countSuffix",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
    when (shortcutsState) {
        is CloudUiState.Loading -> item { CloudLoadingCard("Loading synced shortcuts...") }
        is CloudUiState.Error -> item { CloudErrorCard(shortcutsState.message) }
        is CloudUiState.Success -> {
            if (shortcutsState.data.isEmpty()) {
                item {
                    CloudEmptyCard(
                        title = "No shortcuts backed up yet",
                        subtitle = "Homepage quick shortcuts sync automatically or via Upload to Cloud.",
                    )
                }
            } else {
                items(shortcutsState.data, key = { "sc_${it.id}" }) { shortcut ->
                    CloudShortcutRow(
                        shortcut = shortcut,
                        onOpen = { onOpenUrl(shortcut.url) },
                        onDelete = { onDeleteShortcut(shortcut.id) },
                    )
                }
            }
        }
    }
}

internal fun LazyListScope.cloudHistorySection(
    historyState: CloudUiState<List<CloudHistoryEntry>>,
    isBusy: Boolean,
    onOpenUrl: (String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onRequestClearAll: () -> Unit,
) {
    item {
        val cloudHistoryList = (historyState as? CloudUiState.Success)?.data.orEmpty()
        val countSuffix = (historyState as? CloudUiState.Success)?.data?.size?.let { " ($it)" }.orEmpty()
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Synced Browsing History$countSuffix",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            if (cloudHistoryList.isNotEmpty()) {
                TextButton(
                    onClick = onRequestClearAll,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("cloud_clear_history_button"),
                ) {
                    Text("Clear Cloud")
                }
            }
        }
    }
    when (historyState) {
        is CloudUiState.Loading -> item { CloudLoadingCard("Loading synced browsing history...") }
        is CloudUiState.Error -> item { CloudErrorCard(historyState.message) }
        is CloudUiState.Success -> {
            if (historyState.data.isEmpty()) {
                item {
                    CloudEmptyCard(
                        title = "No browsing history backed up yet",
                        subtitle = "Normal visits auto-sync while signed in, or tap Upload to Cloud.",
                    )
                }
            } else {
                items(historyState.data, key = { "his_${it.id}" }) { entry ->
                    CloudHistoryRow(
                        entry = entry,
                        onOpen = { onOpenUrl(entry.url) },
                        onDelete = { onDeleteEntry(entry.id) },
                    )
                }
            }
        }
    }
}
