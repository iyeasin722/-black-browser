package com.example.blackbrowser.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.blackbrowser.data.local.entity.RecentlyClosedTabEntity

/**
 * Redesigned browser command sheet featuring a labeled 5-action quick dock,
 * bento toggles, zoom capsule, and organized workspace links.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserMenuSheet(
    hasActivePage: Boolean,
    canGoForward: Boolean,
    isLoading: Boolean,
    isIncognito: Boolean,
    isBookmarked: Boolean,
    isDesktopMode: Boolean,
    adBlockerEnabled: Boolean,
    blockedCount: Int,
    fastModeEnabled: Boolean,
    networkStatusLabel: String,
    textZoomPercent: Int,
    recentlyClosedTabs: List<RecentlyClosedTabEntity>,
    onForward: () -> Unit,
    onReloadOrStop: () -> Unit,
    onOpenSiteInfo: () -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onToggleAdBlocker: (Boolean) -> Unit,
    onToggleFastMode: (Boolean) -> Unit,
    onFindInPage: () -> Unit,
    onZoomChange: (Int) -> Unit,
    onAddToHomeShortcuts: () -> Unit,
    onSaveOffline: () -> Unit,
    onDownloadPage: () -> Unit,
    onShare: () -> Unit,
    onCopyUrl: () -> Unit,
    onOpenExternally: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onReopenClosedUrl: (String) -> Unit,
    onOpenNetworkDashboard: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenCloudSync: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var expandRecentTabs by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Labeled 5-Action Command Dock
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MenuTopDockAction(
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        label = "Forward",
                        description = stringResource(R.string.cd_forward),
                        enabled = canGoForward,
                        onClick = { onForward(); onDismiss() },
                        testTag = "menu_top_forward",
                        modifier = Modifier.weight(1f),
                    )
                    MenuTopDockAction(
                        icon = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        label = if (isBookmarked) "Saved" else "Save",
                        description = stringResource(R.string.cd_add_bookmark),
                        enabled = hasActivePage && !isIncognito,
                        active = isBookmarked,
                        onClick = { onToggleBookmark(); onDismiss() },
                        testTag = "menu_top_bookmark",
                        modifier = Modifier.weight(1f),
                    )
                    MenuTopDockAction(
                        icon = Icons.Default.Download,
                        label = "Download",
                        description = "Download page",
                        enabled = hasActivePage,
                        onClick = { onDownloadPage(); onDismiss() },
                        testTag = "menu_top_download",
                        modifier = Modifier.weight(1f),
                    )
                    MenuTopDockAction(
                        icon = Icons.Default.Info,
                        label = "Site Info",
                        description = stringResource(R.string.cd_site_info),
                        enabled = hasActivePage,
                        onClick = { onDismiss(); onOpenSiteInfo() },
                        testTag = "menu_top_site_info",
                        modifier = Modifier.weight(1f),
                    )
                    MenuTopDockAction(
                        icon = if (isLoading) Icons.Default.Close else Icons.Default.Refresh,
                        label = if (isLoading) "Stop" else "Reload",
                        description = stringResource(if (isLoading) R.string.cd_stop else R.string.cd_reload),
                        enabled = hasActivePage,
                        onClick = { onReloadOrStop(); onDismiss() },
                        testTag = "menu_top_reload",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Tab Creation Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MenuQuickBentoCard(
                    icon = Icons.Default.Add,
                    title = "New tab",
                    subtitle = "Normal",
                    active = false,
                    onClick = { onNewTab(); onDismiss() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("menu_new_tab"),
                )
                MenuQuickBentoCard(
                    icon = Icons.Outlined.PrivacyTip,
                    title = "Incognito",
                    subtitle = "Private",
                    active = isIncognito,
                    onClick = { onNewIncognitoTab(); onDismiss() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("menu_new_incognito_tab"),
                )
            }

            // Navigation Hub Group
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(4.dp)) {
                    MenuActionRow(
                        icon = Icons.Default.History,
                        title = "History",
                        onClick = { onOpenHistory(); onDismiss() },
                        testTag = "menu_history",
                    )
                    MenuActionRow(
                        icon = Icons.Default.Download,
                        title = "Downloads",
                        onClick = { onOpenDownloads(); onDismiss() },
                        testTag = "menu_downloads",
                    )
                    MenuActionRow(
                        icon = Icons.Default.Bookmark,
                        title = "Bookmarks",
                        onClick = { onOpenBookmarks(); onDismiss() },
                        testTag = "menu_bookmarks",
                    )
                    if (recentlyClosedTabs.isNotEmpty() && !isIncognito) {
                        Surface(
                            onClick = { expandRecentTabs = !expandRecentTabs },
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tab,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = "Recent tabs (${recentlyClosedTabs.size})",
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = if (expandRecentTabs) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        AnimatedVisibility(visible = expandRecentTabs) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 8.dp, bottom = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                recentlyClosedTabs.take(5).forEach { closed ->
                                    Surface(
                                        onClick = {
                                            onReopenClosedUrl(closed.url)
                                            onDismiss()
                                        },
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                        ) {
                                            Text(
                                                text = closed.title.ifBlank { closed.url },
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = closed.url,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (hasActivePage) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MenuQuickBentoCard(
                        icon = Icons.Default.DesktopWindows,
                        title = "Desktop site",
                        subtitle = if (isDesktopMode) "Active" else "Mobile",
                        active = isDesktopMode,
                        onClick = { onToggleDesktopMode(); onDismiss() },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_desktop_site_row"),
                    )
                    MenuQuickBentoCard(
                        icon = Icons.Default.Fullscreen,
                        title = "Fullscreen",
                        subtitle = "Immersive",
                        active = false,
                        onClick = { onToggleFullscreen(); onDismiss() },
                        modifier = Modifier.weight(1f),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(4.dp)) {
                        MenuActionRow(icon = Icons.Default.Share, title = "Share...", onClick = { onShare(); onDismiss() })
                        MenuActionRow(icon = Icons.Default.ContentCopy, title = "Copy link", onClick = { onCopyUrl(); onDismiss() })
                        MenuActionRow(icon = Icons.Default.FindInPage, title = "Find in page", onClick = { onFindInPage(); onDismiss() })
                        MenuActionRow(icon = Icons.Default.AddToHomeScreen, title = "Add to Home shortcuts", onClick = { onAddToHomeShortcuts(); onDismiss() })
                        MenuActionRow(
                            icon = Icons.Default.SaveAlt,
                            title = "Save page offline (.mht)",
                            enabled = !isIncognito,
                            onClick = { onSaveOffline(); onDismiss() },
                        )
                        MenuActionRow(icon = Icons.AutoMirrored.Filled.OpenInNew, title = "Open in external app", onClick = { onOpenExternally(); onDismiss() })
                    }
                }
            }

            // Shield, Fast Mode, and Zoom Capsules
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Ad & Tracker Shield", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (adBlockerEnabled) "$blockedCount blocked on page" else "Disabled",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = adBlockerEnabled,
                        onCheckedChange = onToggleAdBlocker,
                        modifier = Modifier.testTag("menu_adblock_switch"),
                    )
                }
            }

            Surface(
                onClick = { onOpenNetworkDashboard(); onDismiss() },
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Auto BDIX Fast Mode", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = networkStatusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Switch(
                        checked = fastModeEnabled,
                        onCheckedChange = onToggleFastMode,
                        modifier = Modifier.testTag("menu_fast_mode_switch"),
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Page Zoom", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onZoomChange((textZoomPercent - 10).coerceAtLeast(60)) },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "Decrease text zoom")
                        }
                        Text(
                            text = "$textZoomPercent%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                        IconButton(
                            onClick = { onZoomChange((textZoomPercent + 10).coerceAtMost(180)) },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "Increase text zoom")
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            MenuActionRow(
                icon = Icons.Default.NetworkCheck,
                title = "Black Network (Auto BDIX)",
                onClick = { onOpenNetworkDashboard(); onDismiss() },
                testTag = "menu_black_network",
            )
            MenuActionRow(
                icon = Icons.Default.CloudSync,
                title = "Cloud Sync & Account",
                onClick = { onOpenCloudSync(); onDismiss() },
                testTag = "menu_cloud_sync",
            )
            MenuActionRow(
                icon = Icons.Default.Settings,
                title = "Settings",
                onClick = { onOpenSettings(); onDismiss() },
                testTag = "menu_settings",
            )
        }
    }
}
