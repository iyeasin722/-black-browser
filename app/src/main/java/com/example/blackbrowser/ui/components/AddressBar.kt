package com.example.blackbrowser.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.blackbrowser.data.preferences.SearchEngine
import com.example.blackbrowser.engine.api.SecurityStatus
import com.example.blackbrowser.security.UrlValidatorAndResolver
import com.example.blackbrowser.system.ShareAndExternalNavigator
import com.example.blackbrowser.ui.viewmodel.AutocompleteSuggestion
import com.example.ui.theme.DangerRed
import com.example.ui.theme.IncognitoAccent
import com.example.ui.theme.SecureGreen
import com.example.ui.theme.WarningAmber

@Composable
fun AddressBar(
    currentUrl: String,
    pageTitle: String,
    isLoading: Boolean,
    progress: Int,
    securityStatus: SecurityStatus,
    isIncognito: Boolean,
    isBookmarked: Boolean,
    showHomeButton: Boolean,
    searchEngine: SearchEngine,
    adBlockerEnabled: Boolean,
    blockedCount: Int,
    tabCount: Int,
    suggestions: List<AutocompleteSuggestion>,
    focusSignal: Int,
    onQueryChanged: (String) -> Unit,
    onSubmitInput: (String) -> Unit,
    onHome: () -> Unit,
    onOpenSiteInfo: () -> Unit,
    onToggleBookmark: () -> Unit,
    onVoiceSearch: () -> Unit,
    onReloadOrStop: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenMenu: () -> Unit,
    onClearSuggestions: () -> Unit,
    onDismissFocus: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    var isFocused by remember { mutableStateOf(false) }
    var textValue by remember { mutableStateOf(TextFieldValue(currentUrl)) }
    var clipboardUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(currentUrl, isFocused) {
        if (!isFocused) {
            textValue = TextFieldValue(currentUrl)
        }
    }

    LaunchedEffect(focusSignal) {
        if (focusSignal > 0) {
            textValue = TextFieldValue(
                text = currentUrl,
                selection = TextRange(0, currentUrl.length),
            )
            focusRequester.requestFocus()
        }
    }

    LaunchedEffect(isFocused) {
        if (isFocused) {
            val clip = ShareAndExternalNavigator.readFromClipboard(context).trim()
            clipboardUrl = if (clip.startsWith("http://", ignoreCase = true) || clip.startsWith("https://", ignoreCase = true)) {
                clip
            } else {
                null
            }
        }
    }

    val displayHost = remember(currentUrl) {
        UrlValidatorAndResolver.extractHost(currentUrl).ifBlank { currentUrl }
    }
    val hasActivePage = currentUrl.isNotBlank() && !currentUrl.startsWith("blackbrowser://")
    val barAccent = if (isIncognito) IncognitoAccent else MaterialTheme.colorScheme.primary
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) barAccent else MaterialTheme.colorScheme.surfaceVariant,
        label = "omnibox_border",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (showHomeButton && !isFocused) {
                IconButton(
                    onClick = onHome,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("omnibox_home_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = stringResource(R.string.cd_home),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Sleek Obsidian Capsule Omnibox
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(
                        width = if (isFocused) 1.5.dp else 0.9.dp,
                        color = borderColor,
                        shape = RoundedCornerShape(26.dp),
                    )
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val (secIcon, secTint) = when {
                    isIncognito && !hasActivePage -> Icons.Outlined.PrivacyTip to IncognitoAccent
                    securityStatus == SecurityStatus.SECURE_HTTPS -> Icons.Default.Lock to SecureGreen
                    securityStatus == SecurityStatus.WARNING_SSL -> Icons.Default.Warning to DangerRed
                    securityStatus == SecurityStatus.INSECURE_HTTP -> Icons.Default.Warning to WarningAmber
                    else -> Icons.Default.Search to barAccent
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(secTint.copy(alpha = 0.12f))
                        .clickable {
                            if (hasActivePage) onOpenSiteInfo() else focusRequester.requestFocus()
                        }
                        .testTag("omnibox_security_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = secIcon,
                        contentDescription = stringResource(R.string.cd_site_info),
                        tint = secTint,
                        modifier = Modifier.size(17.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .clickable(enabled = !isFocused) {
                            textValue = TextFieldValue(
                                text = currentUrl,
                                selection = TextRange(0, currentUrl.length),
                            )
                            focusRequester.requestFocus()
                        },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (!isFocused && hasActivePage) {
                        Column {
                            Text(
                                text = displayHost,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (pageTitle.isNotBlank() && pageTitle != displayHost) {
                                Text(
                                    text = pageTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    BasicTextField(
                        value = if (isFocused || !hasActivePage) textValue else TextFieldValue(""),
                        onValueChange = { updated ->
                            textValue = updated
                            onQueryChanged(updated.text)
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(barAccent),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go,
                        ),
                        keyboardActions = KeyboardActions(
                            onGo = {
                                val target = textValue.text.trim()
                                if (target.isNotEmpty()) {
                                    onSubmitInput(target)
                                }
                                focusManager.clearFocus()
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .onFocusChanged { focusState ->
                                val nowFocused = focusState.isFocused
                                if (nowFocused != isFocused) {
                                    isFocused = nowFocused
                                    if (nowFocused) {
                                        textValue = TextFieldValue(
                                            text = currentUrl,
                                            selection = TextRange(0, currentUrl.length),
                                        )
                                    } else {
                                        onClearSuggestions()
                                        onDismissFocus()
                                    }
                                }
                            }
                            .testTag("address_bar_input"),
                        decorationBox = { innerTextField ->
                            if ((isFocused || !hasActivePage) && textValue.text.isEmpty()) {
                                Text(
                                    text = if (isIncognito) {
                                        "Search privately or type URL"
                                    } else {
                                        "Search ${searchEngine.label} or type URL"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            innerTextField()
                        },
                    )
                }

                if (adBlockerEnabled && blockedCount > 0 && !isFocused) {
                    Surface(
                        onClick = onOpenSiteInfo,
                        color = barAccent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.padding(end = 2.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = stringResource(R.string.cd_adblock),
                                tint = barAccent,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = blockedCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = barAccent,
                            )
                        }
                    }
                }

                if (isFocused && textValue.text.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            textValue = TextFieldValue("")
                            onQueryChanged("")
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("address_clear_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.cd_clear),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else if (isFocused || !hasActivePage) {
                    IconButton(
                        onClick = onVoiceSearch,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("address_voice_search_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = stringResource(R.string.cd_voice_search),
                            tint = barAccent,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                } else {
                    if (!isIncognito) {
                        IconButton(
                            onClick = onToggleBookmark,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("omnibox_bookmark_star"),
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = stringResource(R.string.cd_add_bookmark),
                                tint = if (isBookmarked) barAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = onReloadOrStop,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("address_reload_stop_button"),
                    ) {
                        Icon(
                            imageVector = if (isLoading) Icons.Default.Close else Icons.Default.Refresh,
                            contentDescription = stringResource(if (isLoading) R.string.cd_stop else R.string.cd_reload),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Tab count switcher button
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenTabs)
                    .testTag("tab_switcher_button"),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(23.dp)
                        .background(barAccent.copy(alpha = 0.1f), RoundedCornerShape(7.dp))
                        .border(
                            width = 1.75.dp,
                            color = barAccent,
                            shape = RoundedCornerShape(7.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (tabCount > 99) "99+" else tabCount.toString(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isIncognito) IncognitoAccent else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            IconButton(
                onClick = onOpenMenu,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("browser_menu_button"),
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.cd_menu),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        AnimatedVisibility(visible = isFocused) {
            ChromeOmniboxSuggestionsPanel(
                context = context,
                queryText = textValue.text,
                clipboardUrl = clipboardUrl,
                searchEngine = searchEngine,
                suggestions = suggestions,
                onPasteText = { pasted ->
                    textValue = TextFieldValue(pasted, TextRange(pasted.length))
                    onQueryChanged(pasted)
                },
                onSelectAll = {
                    val txt = textValue.text
                    textValue = TextFieldValue(txt, TextRange(0, txt.length))
                },
                onNavigateSuggestion = { target ->
                    onSubmitInput(target)
                    focusManager.clearFocus()
                },
            )
        }

        val animatedProgress by animateFloatAsState(
            targetValue = progress.coerceIn(0, 100) / 100f,
            label = "omnibox_load_progress",
        )
        if (isLoading) {
            if (progress <= 0) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = barAccent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            } else {
                LinearProgressIndicator(
                    progress = { animatedProgress.coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = barAccent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        } else {
            HorizontalDivider(
                thickness = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }
    }
}
