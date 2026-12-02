package com.example.blackbrowser.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.blackbrowser.data.preferences.SearchEngine
import com.example.blackbrowser.security.ResolvedInput
import com.example.blackbrowser.security.UrlValidatorAndResolver
import com.example.ui.theme.BlackBrowserTheme

internal sealed interface AddressBarSubmission {
    data class NavigateToUrl(val url: String) : AddressBarSubmission
    data class Rejected(val rawInput: String, val reason: String) : AddressBarSubmission
    data object Empty : AddressBarSubmission
}

internal fun resolveTopAddressInput(
    rawInput: String,
    searchEngine: SearchEngine = SearchEngine.GOOGLE,
    allowSearchQueries: Boolean = true,
): AddressBarSubmission {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) return AddressBarSubmission.Empty

    return when (val resolved = UrlValidatorAndResolver.resolveUserInput(trimmed, searchEngine)) {
        is ResolvedInput.WebUrl -> AddressBarSubmission.NavigateToUrl(resolved.url)
        is ResolvedInput.SearchQuery -> {
            if (allowSearchQueries) {
                AddressBarSubmission.NavigateToUrl(resolved.searchUrl)
            } else {
                AddressBarSubmission.Rejected(
                    rawInput = trimmed,
                    reason = "Please enter a valid website URL (for example, example.com).",
                )
            }
        }
        is ResolvedInput.BlockedScheme -> AddressBarSubmission.Rejected(
            rawInput = trimmed,
            reason = "Navigation to '${resolved.scheme}:' URLs was blocked for security.",
        )
        is ResolvedInput.InvalidUrl -> AddressBarSubmission.Rejected(
            rawInput = trimmed,
            reason = resolved.reason,
        )
    }
}

internal fun resolveLoadingProgressFraction(loadingState: WebViewLoadingState): Float? =
    when (loadingState) {
        is WebViewLoadingState.Loading -> loadingState.progress.coerceIn(0, 100) / 100f
        WebViewLoadingState.Idle, WebViewLoadingState.Finished -> null
    }

/**
 * Stateful top address bar wired directly to [WebViewState] and [WebViewNavigator].
 * Typing a domain/URL or search query navigates the connected [BrowserWebView] or
 * [GenericWebView] using [WebViewNavigator.loadUrl], while a [LinearProgressIndicator]
 * tracks [WebViewState.loadingState].
 */
@Composable
fun TopAddressBar(
    state: WebViewState,
    navigator: WebViewNavigator,
    modifier: Modifier = Modifier,
    searchEngine: SearchEngine = SearchEngine.GOOGLE,
    allowSearchQueries: Boolean = true,
    applyStatusBarInsets: Boolean = false,
    showBackForwardControls: Boolean = true,
) {
    TopAddressBar(
        currentUrl = state.lastLoadedUrl.orEmpty(),
        pageTitle = state.pageTitle.orEmpty(),
        isLoading = state.isLoading,
        loadingState = state.loadingState,
        hasSecurityOrLoadError = state.error?.isSslError == true || state.error?.isBlockedScheme == true,
        canGoBack = state.canGoBack,
        canGoForward = state.canGoForward,
        onNavigateBack = navigator::navigateBack,
        onNavigateForward = navigator::navigateForward,
        onReloadOrStop = {
            if (state.isLoading) navigator.stopLoading() else navigator.reload()
        },
        onSubmitUrl = { rawInput ->
            when (
                val submission = resolveTopAddressInput(
                    rawInput = rawInput,
                    searchEngine = searchEngine,
                    allowSearchQueries = allowSearchQueries,
                )
            ) {
                is AddressBarSubmission.NavigateToUrl -> {
                    state.clearError()
                    navigator.loadUrl(submission.url)
                }
                is AddressBarSubmission.Rejected -> {
                    state.error = WebViewError(
                        errorCode = -1,
                        description = submission.reason,
                        failingUrl = submission.rawInput,
                        isBlockedScheme = true,
                    )
                }
                AddressBarSubmission.Empty -> Unit
            }
        },
        modifier = modifier,
        applyStatusBarInsets = applyStatusBarInsets,
        showBackForwardControls = showBackForwardControls,
    )
}

/**
 * Stateless top address bar composable supporting URL entry, scheme safety indicators,
 * clear/go actions, back/forward navigation, and reload/stop toggles.
 */
@Composable
fun TopAddressBar(
    currentUrl: String,
    pageTitle: String,
    isLoading: Boolean,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onNavigateBack: () -> Unit,
    onNavigateForward: () -> Unit,
    onReloadOrStop: () -> Unit,
    onSubmitUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    loadingState: WebViewLoadingState = if (isLoading) WebViewLoadingState.Loading(0) else WebViewLoadingState.Idle,
    hasSecurityOrLoadError: Boolean = false,
    applyStatusBarInsets: Boolean = false,
    showBackForwardControls: Boolean = true,
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    var isFocused by remember { mutableStateOf(false) }
    var textValue by remember { mutableStateOf(TextFieldValue(currentUrl)) }

    LaunchedEffect(currentUrl, isFocused) {
        if (!isFocused) {
            textValue = TextFieldValue(currentUrl)
        }
    }

    val displayHost = remember(currentUrl) {
        UrlValidatorAndResolver.extractHost(currentUrl).ifBlank { currentUrl }
    }

    val submitCurrentText = {
        val target = textValue.text.trim()
        if (target.isNotEmpty()) {
            onSubmitUrl(target)
            focusManager.clearFocus()
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (applyStatusBarInsets) {
                    Modifier.windowInsetsPadding(WindowInsets.statusBars)
                } else {
                    Modifier
                },
            )
            .testTag("top_address_bar"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (showBackForwardControls) {
                    IconButton(
                        onClick = onNavigateBack,
                        enabled = canGoBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("top_address_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                    IconButton(
                        onClick = onNavigateForward,
                        enabled = canGoForward,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("top_address_forward_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = stringResource(R.string.cd_forward),
                        )
                    }
                }

                // URL / Search input pill
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(
                            width = if (isFocused) 1.5.dp else 1.dp,
                            color = if (isFocused) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            shape = RoundedCornerShape(24.dp),
                        )
                        .padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val isHttps = UrlValidatorAndResolver.isHttpsUrl(currentUrl)
                    val (secIcon, secTint) = when {
                        hasSecurityOrLoadError -> Icons.Default.Warning to MaterialTheme.colorScheme.error
                        isHttps -> Icons.Default.Lock to MaterialTheme.colorScheme.tertiary
                        else -> Icons.Default.Public to MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Icon(
                        imageVector = secIcon,
                        contentDescription = stringResource(R.string.cd_security),
                        tint = secTint,
                        modifier = Modifier.size(18.dp),
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = !isFocused) {
                                textValue = TextFieldValue(
                                    text = currentUrl,
                                    selection = TextRange(0, currentUrl.length),
                                )
                                focusRequester.requestFocus()
                            },
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (!isFocused && currentUrl.isNotBlank()) {
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                Text(
                                    text = displayHost,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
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
                            value = if (isFocused || currentUrl.isBlank()) textValue else TextFieldValue(""),
                            onValueChange = { textValue = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go,
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = { submitCurrentText() },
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
                                        }
                                    }
                                }
                                .testTag("top_address_input"),
                            decorationBox = { innerTextField ->
                                if ((isFocused || currentUrl.isBlank()) && textValue.text.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.top_address_placeholder),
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

                    AnimatedVisibility(visible = isFocused && textValue.text.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { textValue = TextFieldValue("") },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("top_address_clear_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.cd_clear),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(
                                onClick = submitCurrentText,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("top_address_go_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                                    contentDescription = stringResource(R.string.cd_navigate_go),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    if (!isFocused && currentUrl.isNotBlank()) {
                        IconButton(
                            onClick = onReloadOrStop,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("top_address_reload_button"),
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
            }

            val targetProgress = resolveLoadingProgressFraction(loadingState)
            if (targetProgress != null) {
                val animatedProgress by animateFloatAsState(
                    targetValue = targetProgress.coerceAtLeast(0.05f),
                    label = "top_address_loading_progress",
                )
                if (targetProgress <= 0f) {
                    LinearProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .testTag("top_address_progress_indicator"),
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .testTag("top_address_progress_indicator"),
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
}

@Preview(showBackground = true)
@Composable
private fun TopAddressBarPreview() {
    BlackBrowserTheme {
        TopAddressBar(
            currentUrl = "https://kotlinlang.org/docs/home.html",
            pageTitle = "Kotlin Documentation",
            isLoading = true,
            loadingState = WebViewLoadingState.Loading(65),
            canGoBack = true,
            canGoForward = false,
            onNavigateBack = {},
            onNavigateForward = {},
            onReloadOrStop = {},
            onSubmitUrl = {},
        )
    }
}
