package com.example.blackbrowser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.blackbrowser.core.MigrationPreview
import com.example.blackbrowser.engine.api.JsDialogType
import com.example.blackbrowser.engine.api.NetworkErrorCategory
import com.example.blackbrowser.engine.api.SitePermissionType
import com.example.blackbrowser.ui.viewmodel.BrowserPromptDialog
import com.example.blackbrowser.ui.viewmodel.FindInPageUiState
import com.example.blackbrowser.ui.viewmodel.PageErrorOverlay
import com.example.ui.theme.DangerRed
import com.example.ui.theme.WarningAmber

@Composable
fun FindInPageBar(
    state: FindInPageUiState,
    onQueryChanged: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChanged,
                placeholder = { Text("Find in page") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("find_in_page_input"),
            )
            Text(
                text = if (state.totalMatches > 0) "${state.activeMatchIndex}/${state.totalMatches}" else "0/0",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            IconButton(onClick = onPrev, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = stringResource(R.string.cd_find_prev))
            }
            IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = stringResource(R.string.cd_find_next))
            }
            IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cd_close))
            }
        }
    }
}

@Composable
fun PageErrorOverlayCard(
    error: PageErrorOverlay,
    onRetry: () -> Unit,
    onGoBackToSafety: () -> Unit,
    onRecoverCrash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier.widthIn(max = 520.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (error) {
                    is PageErrorOverlay.NetworkError -> {
                        val (icon, title, detail) = when (error.category) {
                            NetworkErrorCategory.NO_INTERNET -> Triple(
                                Icons.Default.WifiOff,
                                "No Internet Connection",
                                "Check your Wi-Fi or mobile data connection and try loading the page again.",
                            )
                            NetworkErrorCategory.DNS_FAILURE -> Triple(
                                Icons.Default.Dns,
                                "Server DNS Address Not Found",
                                "The domain name could not be resolved (${error.description}). Verify the URL spelling.",
                            )
                            NetworkErrorCategory.TIMEOUT -> Triple(
                                Icons.Default.Warning,
                                "Connection Timed Out",
                                "The server took too long to respond (${error.description}).",
                            )
                            else -> Triple(
                                Icons.Default.Warning,
                                "Website Unavailable",
                                "Black Browser could not reach ${error.url} (${error.description.ifBlank { "Error ${error.errorCode}" }}).",
                            )
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.size(42.dp),
                        )
                        Text(title, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (error.url.isNotBlank()) {
                            Text(
                                text = error.url,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = onRetry, modifier = Modifier.testTag("error_retry_button")) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Try Again")
                            }
                            OutlinedButton(onClick = onGoBackToSafety) {
                                Text("Go Back")
                            }
                        }
                    }

                    is PageErrorOverlay.SslError -> {
                        Icon(
                            imageVector = Icons.Default.GppBad,
                            contentDescription = null,
                            tint = DangerRed,
                            modifier = Modifier.size(44.dp),
                        )
                        Text("Your Connection Is Not Private", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Black Browser blocked this page because its SSL/TLS certificate failed security verification (${error.summary.primaryErrorLabel}). Certificate errors cannot be bypassed.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text("Host: ${error.summary.host}", style = MaterialTheme.typography.labelSmall)
                                Text("Issued To: ${error.summary.issuedTo}", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Issued By: ${error.summary.issuedBy}", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Expires: ${error.summary.validUntil}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Button(
                            onClick = onGoBackToSafety,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.testTag("ssl_back_to_safety_button"),
                        ) {
                            Text("Back to Safety")
                        }
                    }

                    is PageErrorOverlay.SafeBrowsingWarning -> {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = DangerRed,
                            modifier = Modifier.size(44.dp),
                        )
                        Text("Dangerous Site Blocked", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Safe Browsing flagged ${error.url} for: ${error.threatLabel}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(onClick = onGoBackToSafety) {
                            Text("Back to Safety")
                        }
                    }

                    is PageErrorOverlay.RendererCrashed -> {
                        Icon(
                            imageVector = Icons.Default.Memory,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(42.dp),
                        )
                        Text("Tab Process Stopped", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "The isolated Chromium WebView renderer process terminated unexpectedly. Your other tabs and data remain safe.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = onRecoverCrash, modifier = Modifier.testTag("recover_tab_button")) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reload Tab")
                            }
                            OutlinedButton(onClick = onGoBackToSafety) {
                                Text("Go Home")
                            }
                        }
                    }

                    is PageErrorOverlay.UnsupportedScheme -> {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = DangerRed,
                            modifier = Modifier.size(42.dp),
                        )
                        Text("Blocked Navigation Scheme", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "For your security, Black Browser blocked navigation to the '${error.scheme}:' URL scheme.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = onGoBackToSafety) {
                            Text("Back to Safety")
                        }
                    }

                    is PageErrorOverlay.InvalidUrl -> {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.size(42.dp),
                        )
                        Text("Invalid Website Address", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "${error.reason} Check the address format and try again.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (error.url.isNotBlank()) {
                            Text(
                                text = error.url,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = onGoBackToSafety,
                            modifier = Modifier.testTag("invalid_url_back_button"),
                        ) {
                            Text("Go Back")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BrowserPromptDialogs(
    prompt: BrowserPromptDialog?,
    migrationPreview: MigrationPreview?,
    onRequestAndroidPermissionsAndGrant: (
        types: Set<SitePermissionType>,
        onResult: (Boolean) -> Unit,
    ) -> Unit,
    onConfirmExternalApp: (String) -> Unit,
    onDismissPrompt: () -> Unit,
    onConfirmMigration: (MigrationPreview) -> Unit,
    onDismissMigration: () -> Unit,
) {
    when (prompt) {
        is BrowserPromptDialog.SitePermissionPrompt -> {
            val labels = prompt.types.joinToString(" & ") { type ->
                when (type) {
                    SitePermissionType.CAMERA -> "Camera"
                    SitePermissionType.MICROPHONE -> "Microphone"
                    SitePermissionType.LOCATION -> "Location"
                    SitePermissionType.PROTECTED_MEDIA -> "Protected Media ID"
                }
            }
            AlertDialog(
                onDismissRequest = { prompt.onDecision(false) },
                title = { Text("Site Permission Request") },
                text = {
                    Text("${prompt.origin} wants permission to use your $labels.")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onRequestAndroidPermissionsAndGrant(prompt.types) { granted ->
                                prompt.onDecision(granted)
                            }
                        },
                    ) {
                        Text("Allow")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { prompt.onDecision(false) }) {
                        Text("Block")
                    }
                },
            )
        }

        is BrowserPromptDialog.GeolocationPrompt -> {
            var rememberChoice by remember { mutableStateOf(true) }
            AlertDialog(
                onDismissRequest = { prompt.onDecision(false, false) },
                title = { Text("Location Request") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${prompt.origin} wants to access your device location.")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = rememberChoice,
                                onCheckedChange = { rememberChoice = it },
                            )
                            Text("Remember decision for this site", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onRequestAndroidPermissionsAndGrant(setOf(SitePermissionType.LOCATION)) { granted ->
                                prompt.onDecision(granted, rememberChoice)
                            }
                        },
                    ) {
                        Text("Allow")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { prompt.onDecision(false, rememberChoice) }) {
                        Text("Block")
                    }
                },
            )
        }

        is BrowserPromptDialog.JsDialogPrompt -> {
            var inputText by remember(prompt) { mutableStateOf(prompt.defaultValue.orEmpty()) }
            AlertDialog(
                onDismissRequest = prompt.onCancel,
                title = {
                    Text(
                        text = prompt.originUrl.ifBlank { "Page Message" },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(prompt.message)
                        if (prompt.type == JsDialogType.PROMPT) {
                            OutlinedTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = { prompt.onConfirm(inputText) }) {
                        Text("OK")
                    }
                },
                dismissButton = {
                    if (prompt.type != JsDialogType.ALERT) {
                        TextButton(onClick = prompt.onCancel) {
                            Text("Cancel")
                        }
                    }
                },
            )
        }

        is BrowserPromptDialog.ExternalAppPrompt -> {
            AlertDialog(
                onDismissRequest = onDismissPrompt,
                title = { Text("Open External Application?") },
                text = {
                    Text("This link (${prompt.scheme}:) wants to open an external app on your device:\n\n${prompt.url}")
                },
                confirmButton = {
                    Button(onClick = { onConfirmExternalApp(prompt.url) }) {
                        Text("Open App")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissPrompt) {
                        Text("Stay in Browser")
                    }
                },
            )
        }

        null -> Unit
    }

    if (migrationPreview != null) {
        AlertDialog(
            onDismissRequest = onDismissMigration,
            title = { Text("Confirm Engine Migration") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Target: ${migrationPreview.destinationEngine.displayName}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Text("Preserved Data:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    migrationPreview.preservedArtifacts.forEach { item ->
                        Text("• $item", style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Important Limitations:", style = MaterialTheme.typography.labelMedium, color = WarningAmber)
                    migrationPreview.limitations.forEach { note ->
                        Text("• $note", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = { onConfirmMigration(migrationPreview) }) {
                    Text(if (migrationPreview.destinationAvailable) "Migrate Session" else "Verify & Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissMigration) {
                    Text("Cancel")
                }
            },
        )
    }
}
