package com.example.blackbrowser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.BuildConfig
import com.example.R
import com.example.blackbrowser.update.AppUpdateUiState
import com.example.blackbrowser.update.AppVersionComparator
import com.example.ui.theme.SecureGreen

@Composable
fun AppUpdateDialog(
    updateState: AppUpdateUiState,
    onDownloadUpdate: () -> Unit,
    onOpenDownloadsFolder: () -> Unit,
    onOpenGitHubRelease: () -> Unit,
    onDismiss: (skipThisVersion: Boolean) -> Unit,
) {
    val shouldShow = when (updateState) {
        is AppUpdateUiState.Available -> updateState.promptVisible
        is AppUpdateUiState.Downloading -> updateState.promptVisible
        is AppUpdateUiState.ReadyToInstall -> updateState.promptVisible
        else -> false
    }
    if (!shouldShow) return

    Dialog(onDismissRequest = { onDismiss(false) }) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (updateState) {
                    is AppUpdateUiState.Available -> {
                        val release = updateState.release
                        UpdateDialogHeader(
                            icon = Icons.Default.SystemUpdate,
                            tint = MaterialTheme.colorScheme.primary,
                            title = stringResource(R.string.update_available_title),
                            subtitle = "v${BuildConfig.VERSION_NAME} → v${release.versionName}",
                        )

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = release.releaseTitle,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    val sizeLabel = AppVersionComparator.formatBytes(release.apkSizeBytes)
                                    if (sizeLabel.isNotBlank()) {
                                        Spacer(Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        ) {
                                            Text(
                                                text = sizeLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 170.dp)
                                        .verticalScroll(rememberScrollState()),
                                ) {
                                    Text(
                                        text = release.releaseNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                if (!release.apkFileName.isNullOrBlank()) {
                                    Text(
                                        text = "Package: ${release.apkFileName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        if (!release.apkDownloadUrl.isNullOrBlank()) {
                            Button(
                                onClick = onDownloadUpdate,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("update_download_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Download Update APK")
                            }
                        } else {
                            Button(
                                onClick = onOpenGitHubRelease,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("update_open_github_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Download from GitHub Release")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = { onDismiss(true) },
                                modifier = Modifier.testTag("update_skip_button"),
                            ) {
                                Text("Skip v${release.versionName}")
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (!release.apkDownloadUrl.isNullOrBlank()) {
                                    TextButton(
                                        onClick = onOpenGitHubRelease,
                                        modifier = Modifier.testTag("update_open_github_button"),
                                    ) {
                                        Text("GitHub")
                                    }
                                }
                                TextButton(
                                    onClick = { onDismiss(false) },
                                    modifier = Modifier.testTag("update_later_button"),
                                ) {
                                    Text("Later")
                                }
                            }
                        }
                    }

                    is AppUpdateUiState.Downloading -> {
                        UpdateDialogHeader(
                            icon = Icons.Default.Download,
                            tint = MaterialTheme.colorScheme.primary,
                            title = stringResource(R.string.update_downloading_title),
                            subtitle = updateState.fileName,
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (updateState.progressPercent != null) {
                                LinearProgressIndicator(
                                    progress = { (updateState.progressPercent / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                )
                            }

                            val progressText = buildString {
                                if (updateState.progressPercent != null) {
                                    append("${updateState.progressPercent}% • ")
                                }
                                val downloaded = AppVersionComparator.formatBytes(updateState.downloadedBytes)
                                val total = AppVersionComparator.formatBytes(updateState.totalBytes)
                                when {
                                    downloaded.isNotBlank() && total.isNotBlank() -> append("$downloaded / $total")
                                    downloaded.isNotBlank() -> append("$downloaded downloaded")
                                    else -> append("Downloading via Android Download Manager...")
                                }
                            }
                            Text(
                                text = progressText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(
                                onClick = { onDismiss(false) },
                                modifier = Modifier.testTag("update_hide_progress_button"),
                            ) {
                                Text("Continue in Background")
                            }
                        }
                    }

                    is AppUpdateUiState.ReadyToInstall -> {
                        UpdateDialogHeader(
                            icon = Icons.Default.CheckCircle,
                            tint = SecureGreen,
                            title = stringResource(R.string.update_ready_title),
                            subtitle = "Version ${updateState.release.versionName}",
                        )

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SecureGreen.copy(alpha = 0.1f),
                            border = BorderStroke(0.75.dp, SecureGreen.copy(alpha = 0.35f)),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = updateState.fileName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Saved to your Downloads folder. Tap \"Open Downloads\" and select the APK file to complete the update.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Button(
                            onClick = onOpenDownloadsFolder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update_open_downloads_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Open Downloads")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            OutlinedButton(
                                onClick = onOpenGitHubRelease,
                                modifier = Modifier.testTag("update_open_github_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("View on GitHub")
                            }
                            TextButton(
                                onClick = { onDismiss(false) },
                                modifier = Modifier.testTag("update_later_button"),
                            ) {
                                Text("Close")
                            }
                        }
                    }

                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun UpdateDialogHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    title: String,
    subtitle: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f))
                .border(1.dp, tint.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = stringResource(R.string.cd_app_update),
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
