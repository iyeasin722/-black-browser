package com.example.blackbrowser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.blackbrowser.data.local.entity.HistoryEntity
import com.example.blackbrowser.data.local.entity.QuickShortcutEntity
import com.example.blackbrowser.data.local.entity.RecentlyClosedTabEntity
import com.example.blackbrowser.data.preferences.SearchEngine
import com.example.blackbrowser.network.AutoBdixStatus
import com.example.blackbrowser.network.BlackNetworkUiState
import com.example.blackbrowser.security.adblock.AdBlockStats
import com.example.ui.theme.GoogleBlue
import com.example.ui.theme.GoogleGreen
import com.example.ui.theme.GoogleRed
import com.example.ui.theme.GoogleYellow
import com.example.ui.theme.IncognitoAccent
import com.example.ui.theme.SecureGreen

@Composable
fun HomeDashboard(
    isIncognito: Boolean,
    searchEngine: SearchEngine,
    adBlockerEnabled: Boolean,
    adBlockStats: AdBlockStats,
    safeBrowsingEnabled: Boolean,
    networkUiState: BlackNetworkUiState,
    shortcuts: List<QuickShortcutEntity>,
    recentHistory: List<HistoryEntity>,
    recentlyClosedTabs: List<RecentlyClosedTabEntity>,
    tabCount: Int,
    onFocusSearchBar: () -> Unit,
    onVoiceSearch: () -> Unit,
    onGoogleShortcutClick: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onReopenLastClosed: () -> Unit,
    onAddShortcut: (title: String, url: String) -> Unit,
    onRemoveShortcut: (Long) -> Unit,
    onToggleIncognito: () -> Unit,
    onToggleFastMode: (Boolean) -> Unit,
    onOpenTabs: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenCloudSync: () -> Unit,
    onOpenNetworkDashboard: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddShortcutDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Chrome Top New-Tab Toolbar: Home (left) | Profile + [Tabs] + Menu (right)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.statusBars)
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onGoogleShortcutClick,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("home_top_home_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Home,
                            contentDescription = stringResource(R.string.cd_home),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = onOpenCloudSync,
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("home_cloud_sync_avatar"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = stringResource(R.string.cd_cloud_sync),
                                tint = if (isIncognito) IncognitoAccent else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(30.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenTabs)
                                .testTag("tab_switcher_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .border(
                                        width = 1.8.dp,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        shape = RoundedCornerShape(6.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (tabCount > 99) "99+" else tabCount.toString(),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        }

                        IconButton(
                            onClick = onOpenMenu,
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("browser_menu_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.cd_menu),
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }
            }

            // Centered Chrome Brand Wordmark
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isIncognito) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PrivacyTip,
                                    contentDescription = stringResource(R.string.incognito_mode),
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                            Text(
                                text = "You've gone Incognito",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    } else if (searchEngine == SearchEngine.GOOGLE) {
                        GoogleWordmark()
                    } else {
                        Text(
                            text = searchEngine.label,
                            fontSize = 38.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            letterSpacing = (-1).sp,
                        )
                    }
                }
            }

            // Large Pill Search Bar ("Search Google or type URL")
            item {
                Surface(
                    onClick = onFocusSearchBar,
                    shape = RoundedCornerShape(32.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("home_search_launcher"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 16.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (!isIncognito && searchEngine == SearchEngine.GOOGLE) {
                            GoogleMonogramBadge()
                        } else {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp),
                            )
                        }

                        Text(
                            text = if (isIncognito) "Search privately or type URL" else "Search ${searchEngine.label} or type URL",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        IconButton(
                            onClick = onVoiceSearch,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("home_voice_search_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = stringResource(R.string.cd_voice_search),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp),
                            )
                        }

                        IconButton(
                            onClick = { onOpenUrl("https://lens.google.com") },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("home_visual_search_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CenterFocusStrong,
                                contentDescription = "Visual search",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }
            }

            // Two Equal Action Pills below Search Bar (Fast Mode + Incognito)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val fastActive = networkUiState.fastModeEnabled
                    Surface(
                        onClick = { onToggleFastMode(!fastActive) },
                        shape = RoundedCornerShape(24.dp),
                        color = if (fastActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("home_fast_mode_switch"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = if (fastActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = if (fastActive) "Fast Mode On" else "Fast Mode",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = if (fastActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Surface(
                        onClick = onToggleIncognito,
                        shape = RoundedCornerShape(24.dp),
                        color = if (isIncognito) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("home_incognito_toggle"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PrivacyTip,
                                contentDescription = stringResource(R.string.incognito_mode),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = if (isIncognito) "Exit Incognito" else "Incognito",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Shortcuts Surface Card (4-Column Circular Shortcuts + Add new)
            item {
                val tileItems = shortcuts.take(7)
                val gridEntries = tileItems.map<QuickShortcutEntity, ShortcutSlot> { ShortcutSlot.Site(it) } + ShortcutSlot.Add
                val rows = gridEntries.chunked(4)

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                rowItems.forEach { slot ->
                                    when (slot) {
                                        is ShortcutSlot.Site -> ShortcutTile(
                                            shortcut = slot.entity,
                                            onClick = { onOpenUrl(slot.entity.url) },
                                            onRemove = { onRemoveShortcut(slot.entity.id) },
                                            modifier = Modifier.weight(1f),
                                        )
                                        ShortcutSlot.Add -> AddShortcutTile(
                                            onClick = { showAddShortcutDialog = true },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("home_add_shortcut_btn"),
                                        )
                                    }
                                }
                                repeat(4 - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // "Continue with this tab" Chrome Card
            if (!isIncognito) {
                val continueEntry = recentlyClosedTabs.firstOrNull()?.let { it.title to it.url }
                    ?: recentHistory.firstOrNull()?.let { it.title to it.url }

                if (continueEntry != null) {
                    item {
                        ContinueTabCard(
                            title = continueEntry.first,
                            url = continueEntry.second,
                            onOpen = {
                                if (recentlyClosedTabs.isNotEmpty()) {
                                    onReopenLastClosed()
                                } else {
                                    onOpenUrl(continueEntry.second)
                                }
                            },
                            onSeeMore = onOpenHistory,
                        )
                    }
                }
            }

            // Compact Quick Tools Row (Bookmarks, History, Downloads, Settings)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HubActionTile(
                        icon = Icons.Default.Bookmark,
                        label = "Bookmarks",
                        onClick = onOpenBookmarks,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_bookmarks_btn"),
                    )
                    HubActionTile(
                        icon = Icons.Default.History,
                        label = "History",
                        onClick = onOpenHistory,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_history_btn"),
                    )
                    HubActionTile(
                        icon = Icons.Default.Download,
                        label = "Downloads",
                        onClick = onOpenDownloads,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_downloads_btn"),
                    )
                    HubActionTile(
                        icon = Icons.Default.Settings,
                        label = "Settings",
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_settings_btn"),
                    )
                }
            }

            if (isIncognito) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Private Browsing Mode",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.incognito_disclaimer),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Compact Shield & Network Strip
            item {
                val badgeColor = when (networkUiState.autoBdixStatus) {
                    AutoBdixStatus.BDIX_REACHABLE_VERIFIED -> SecureGreen
                    AutoBdixStatus.TESTING -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    onClick = onOpenNetworkDashboard,
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.testTag("home_black_network_card"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${networkUiState.networkSnapshot.connectionType.label} • ${networkUiState.autoBdixStatus.label}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    if (adBlockerEnabled) append("${adBlockStats.sessionBlockedCount} ads blocked")
                                    else if (safeBrowsingEnabled) append("Safe Browsing On")
                                    else append("Standard Privacy")
                                    networkUiState.bestMedianLatencyMs?.let { append(" • ${it}ms") }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                            )
                        }
                        Text(
                            text = "Network",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            if (!isIncognito && recentHistory.size > 1) {
                items(recentHistory.drop(1).take(4), key = { it.id }) { entry ->
                    RecentHistoryRowCard(
                        entry = entry,
                        onClick = { onOpenUrl(entry.url) },
                    )
                }
            }
        }
    }

    if (showAddShortcutDialog) {
        AddShortcutDialog(
            onDismiss = { showAddShortcutDialog = false },
            onSave = { title, url ->
                onAddShortcut(title, url)
                showAddShortcutDialog = false
            },
        )
    }
}

@Composable
private fun GoogleWordmark() {
    val word = buildAnnotatedString {
        withStyle(SpanStyle(color = GoogleBlue)) { append("G") }
        withStyle(SpanStyle(color = GoogleRed)) { append("o") }
        withStyle(SpanStyle(color = GoogleYellow)) { append("o") }
        withStyle(SpanStyle(color = GoogleBlue)) { append("g") }
        withStyle(SpanStyle(color = GoogleGreen)) { append("l") }
        withStyle(SpanStyle(color = GoogleRed)) { append("e") }
    }
    Text(
        text = word,
        fontSize = 42.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-1.2).sp,
    )
}

@Composable
private fun GoogleMonogramBadge() {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Color.White),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "G",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = GoogleBlue,
        )
    }
}

private sealed interface ShortcutSlot {
    data class Site(val entity: QuickShortcutEntity) : ShortcutSlot
    data object Add : ShortcutSlot
}
