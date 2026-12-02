package com.example.blackbrowser.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.blackbrowser.core.TabRecord
import com.example.blackbrowser.data.local.entity.RecentlyClosedTabEntity
import com.example.ui.theme.IncognitoAccent

/**
 * Full-screen Chrome-style Tab Grid Overview supporting live tab filtering,
 * Normal vs Incognito switching, recently closed restoration, duplication,
 * and memory-safe lifecycle management.
 */
@Composable
fun ChromeTabGridOverview(
    normalTabs: List<TabRecord>,
    incognitoTabs: List<TabRecord>,
    isIncognitoSelected: Boolean,
    activeTabId: String,
    recentlyClosedTabs: List<RecentlyClosedTabEntity>,
    onSelectMode: (Boolean) -> Unit,
    onSelectTab: (tabId: String, isIncognito: Boolean) -> Unit,
    onNewTab: (isIncognito: Boolean) -> Unit,
    onDuplicateTab: (tabId: String, isIncognito: Boolean) -> Unit,
    onCloseTab: (tabId: String, isIncognito: Boolean) -> Unit,
    onCloseAllTabs: (isIncognito: Boolean) -> Unit,
    onRestoreLastClosed: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDismiss)

    var tabSearchQuery by remember { mutableStateOf("") }
    var showOverflowMenu by remember { mutableStateOf(false) }

    val displayedTabs = if (isIncognitoSelected) incognitoTabs else normalTabs
    val filteredTabs = remember(displayedTabs, tabSearchQuery) {
        val q = tabSearchQuery.trim()
        if (q.isEmpty()) {
            displayedTabs
        } else {
            displayedTabs.filter { tab ->
                tab.title.contains(q, ignoreCase = true) ||
                    tab.url.contains(q, ignoreCase = true)
            }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("chrome_tab_grid_overview"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            // Top Tab Grid Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = {
                        onNewTab(isIncognitoSelected)
                        onDismiss()
                    },
                    contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("new_tab_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.cd_new_tab),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isIncognitoSelected) "Private" else "New tab",
                        maxLines = 1,
                    )
                }

                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.weight(1f),
                ) {
                    SegmentedButton(
                        selected = !isIncognitoSelected,
                        onClick = { onSelectMode(false) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("tab_grid_normal_mode"),
                    ) {
                        Text("${normalTabs.size}", maxLines = 1)
                    }
                    SegmentedButton(
                        selected = isIncognitoSelected,
                        onClick = { onSelectMode(true) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.PrivacyTip,
                                contentDescription = stringResource(R.string.incognito_mode),
                                modifier = Modifier.size(15.dp),
                            )
                        },
                        modifier = Modifier.testTag("tab_grid_incognito_mode"),
                    ) {
                        Text("${incognitoTabs.size}", maxLines = 1)
                    }
                }

                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("tab_grid_menu_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(R.string.cd_menu),
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("New tab") },
                            leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                onNewTab(false)
                                onDismiss()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("New Incognito tab") },
                            leadingIcon = { Icon(Icons.Outlined.PrivacyTip, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                onNewTab(true)
                                onDismiss()
                            },
                        )
                        if (!isIncognitoSelected && recentlyClosedTabs.isNotEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Reopen closed tab") },
                                leadingIcon = { Icon(Icons.Default.History, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onRestoreLastClosed()
                                    onDismiss()
                                },
                            )
                        }
                        if (displayedTabs.isNotEmpty()) {
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isIncognitoSelected) "Close Incognito tabs" else "Close all tabs",
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.DeleteSweep,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onCloseAllTabs(isIncognitoSelected)
                                    if (isIncognitoSelected) onDismiss()
                                },
                                modifier = Modifier.testTag("close_all_tabs_button"),
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("tab_grid_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.cd_done),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Search Tabs Capsule
            if (displayedTabs.size > 1 || tabSearchQuery.isNotEmpty()) {
                OutlinedTextField(
                    value = tabSearchQuery,
                    onValueChange = { tabSearchQuery = it },
                    placeholder = { Text("Search your tabs") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = stringResource(R.string.cd_search_tabs),
                        )
                    },
                    trailingIcon = {
                        if (tabSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { tabSearchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.cd_clear),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("tab_grid_search_input"),
                )
            }

            AnimatedVisibility(visible = !isIncognitoSelected && recentlyClosedTabs.isNotEmpty()) {
                val lastClosed = recentlyClosedTabs.firstOrNull()
                if (lastClosed != null) {
                    Surface(
                        onClick = {
                            onRestoreLastClosed()
                            onDismiss()
                        },
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .testTag("restore_closed_tab_button"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Reopen closed: ${lastClosed.title.ifBlank { lastClosed.url }}",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "Reopen",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (filteredTabs.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyTabsGridState(
                            isIncognitoSelected = isIncognitoSelected,
                            hasFilterQuery = tabSearchQuery.isNotBlank(),
                            onOpenNewTab = {
                                onNewTab(isIncognitoSelected)
                                onDismiss()
                            },
                        )
                    }
                } else {
                    items(filteredTabs, key = { it.id }) { tab ->
                        ChromeTabGridCard(
                            tab = tab,
                            isActive = tab.id == activeTabId,
                            onSelect = {
                                onSelectTab(tab.id, tab.isIncognito)
                                onDismiss()
                            },
                            onDuplicate = { onDuplicateTab(tab.id, tab.isIncognito) },
                            onClose = { onCloseTab(tab.id, tab.isIncognito) },
                        )
                    }
                }
            }

            if (isIncognitoSelected && displayedTabs.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Private tabs clear when closed",
                            style = MaterialTheme.typography.labelMedium,
                            color = IncognitoAccent,
                        )
                        Button(
                            onClick = {
                                onCloseAllTabs(true)
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = IncognitoAccent),
                        ) {
                            Text("Close all Incognito", color = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                }
            }
        }
    }
}
