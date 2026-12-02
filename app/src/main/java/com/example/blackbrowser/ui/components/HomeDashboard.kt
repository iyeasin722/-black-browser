package com.example.blackbrowser.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.blackbrowser.data.local.entity.HistoryEntity
import com.example.blackbrowser.data.local.entity.QuickShortcutEntity
import com.example.blackbrowser.data.local.entity.RecentlyClosedTabEntity
import com.example.blackbrowser.data.preferences.SearchEngine
import com.example.blackbrowser.network.AutoBdixStatus
import com.example.blackbrowser.network.BlackNetworkUiState
import com.example.blackbrowser.security.adblock.AdBlockStats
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
    onFocusSearchBar: () -> Unit,
    onVoiceSearch: () -> Unit,
    onGoogleShortcutClick: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onReopenLastClosed: () -> Unit,
    onAddShortcut: (title: String, url: String) -> Unit,
    onRemoveShortcut: (Long) -> Unit,
    onToggleIncognito: () -> Unit,
    onToggleFastMode: (Boolean) -> Unit,
    onOpenCloudSync: () -> Unit,
    onOpenNetworkDashboard: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddShortcutDialog by remember { mutableStateOf(false) }
    val accent by animateColorAsState(
        targetValue = if (isIncognito) IncognitoAccent else MaterialTheme.colorScheme.primary,
        label = "home_accent",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
                ),
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Obsidian Glass Brand Hero Command Card
            item {
                Card(
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.6f),
                                MaterialTheme.colorScheme.outlineVariant,
                            ),
                        ),
                    ),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(172.dp),
                    ) {
                        Image(
                            painter = painterResource(
                                id = if (isIncognito) R.drawable.img_hero_incognito else R.drawable.img_hero_obsidian_v2,
                            ),
                            contentDescription = "Black Browser obsidian backdrop",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0x6605070B),
                                            Color(0xD905070B),
                                            Color(0xF505070B),
                                        ),
                                    ),
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    color = Color(0xBB0D131D),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(0.75.dp, accent.copy(alpha = 0.45f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(if (isIncognito) IncognitoAccent else SecureGreen),
                                        )
                                        Text(
                                            text = when {
                                                isIncognito -> "Incognito Noir"
                                                adBlockerEnabled -> "Shields • ${adBlockStats.totalRuleCount} Rules"
                                                safeBrowsingEnabled -> "Safe Browsing On"
                                                else -> "Standard Privacy"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                        )
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        onClick = onToggleIncognito,
                                        color = if (isIncognito) IncognitoAccent else Color(0xCC131C28),
                                        shape = RoundedCornerShape(50),
                                        border = if (!isIncognito) BorderStroke(0.75.dp, Color(0x55FFFFFF)) else null,
                                        modifier = Modifier.testTag("home_incognito_toggle"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.PrivacyTip,
                                                contentDescription = stringResource(R.string.incognito_mode),
                                                tint = if (isIncognito) Color(0xFF06040D) else Color.White,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Text(
                                                text = if (isIncognito) "Exit Private" else "Incognito",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isIncognito) Color(0xFF06040D) else Color.White,
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = onOpenCloudSync,
                                        color = Color(0xCC131C28),
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("home_cloud_sync_avatar"),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.AccountCircle,
                                                contentDescription = stringResource(R.string.cd_cloud_sync),
                                                tint = accent,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_launcher_emblem),
                                        contentDescription = "Black Browser logo",
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
                                    )
                                    Column {
                                        Text(
                                            text = "BLACK BROWSER",
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = Color.White,
                                        )
                                        Text(
                                            text = stringResource(R.string.brand_tagline),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = accent,
                                        )
                                    }
                                }

                                Surface(
                                    color = Color(0xAA0C1119),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(0.75.dp, Color(0x33FFFFFF)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (isIncognito) Icons.Outlined.PrivacyTip else Icons.Default.Shield,
                                            contentDescription = null,
                                            tint = if (isIncognito) IncognitoAccent else SecureGreen,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = if (isIncognito) "Zero Trace" else "${adBlockStats.sessionBlockedCount} blocked",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Spotlight Floating Search Capsule
            item {
                Surface(
                    onClick = onFocusSearchBar,
                    shape = RoundedCornerShape(30.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = 1.15.dp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.7f),
                                MaterialTheme.colorScheme.outline,
                            ),
                        ),
                    ),
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("home_search_launcher"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 10.dp, end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Text(
                            text = if (isIncognito) "Search privately or type URL" else "Search ${searchEngine.label} or type URL",
                            style = MaterialTheme.typography.bodyMedium,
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
                                tint = accent,
                            )
                        }
                        Surface(
                            onClick = onGoogleShortcutClick,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(0.75.dp, accent.copy(alpha = 0.35f)),
                            modifier = Modifier.testTag("home_google_shortcut"),
                        ) {
                            Text(
                                text = "Google",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }

            // Speed-Dial 4-Column Tactile Squircle Grid
            val tileItems = shortcuts.take(7)
            val gridEntries = tileItems.map<QuickShortcutEntity, ShortcutSlot> { ShortcutSlot.Site(it) } + ShortcutSlot.Add
            val rows = gridEntries.chunked(4)
            items(rows) { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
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

            // Command Hub Bento Row (Bookmarks, History, Downloads, Settings)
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

            if (!isIncognito && recentlyClosedTabs.isNotEmpty()) {
                item {
                    RecentlyClosedHomeCard(
                        closedTab = recentlyClosedTabs.first(),
                        onReopen = onReopenLastClosed,
                    )
                }
            }

            // BLACK NETWORK / Auto BDIX Fast Mode Strip
            item {
                val badgeColor = when (networkUiState.autoBdixStatus) {
                    AutoBdixStatus.BDIX_REACHABLE_VERIFIED -> SecureGreen
                    AutoBdixStatus.TESTING -> accent
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    onClick = onOpenNetworkDashboard,
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = 0.9.dp,
                        color = if (networkUiState.fastModeEnabled) {
                            accent.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    ),
                    modifier = Modifier.testTag("home_black_network_card"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (networkUiState.fastModeEnabled) Icons.Default.Bolt else Icons.Default.NetworkCheck,
                                    contentDescription = "Black Network",
                                    tint = accent,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(badgeColor),
                                    )
                                    Text(
                                        text = "BLACK NETWORK • ${networkUiState.networkSnapshot.connectionType.label}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = buildString {
                                        append(networkUiState.autoBdixStatus.label)
                                        networkUiState.bestMedianLatencyMs?.let { append(" • ${it}ms") }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Switch(
                            checked = networkUiState.fastModeEnabled,
                            onCheckedChange = onToggleFastMode,
                            modifier = Modifier.testTag("home_fast_mode_switch"),
                        )
                    }
                }
            }

            if (isIncognito) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, IncognitoAccent.copy(alpha = 0.4f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PrivacyTip,
                                    contentDescription = null,
                                    tint = IncognitoAccent,
                                )
                                Text(
                                    text = "You've gone Incognito",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = stringResource(R.string.incognito_disclaimer),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (!isIncognito && recentHistory.isNotEmpty()) {
                item {
                    Text(
                        text = "Recently Visited",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                items(recentHistory.take(5), key = { it.id }) { entry ->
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

private sealed interface ShortcutSlot {
    data class Site(val entity: QuickShortcutEntity) : ShortcutSlot
    data object Add : ShortcutSlot
}
