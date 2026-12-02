package com.example.blackbrowser.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.SignalWifiOff
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.blackbrowser.network.AutoBdixStatus
import com.example.blackbrowser.network.BdixDestinationConfig
import com.example.blackbrowser.network.BlackNetworkUiState
import com.example.blackbrowser.network.ConnectionType
import com.example.blackbrowser.network.DestinationDiagnosticReport
import com.example.blackbrowser.network.IspCompatibilityHint
import com.example.blackbrowser.network.NetworkMode
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SecureGreen
import com.example.ui.theme.WarningAmber
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlackNetworkScreen(
    uiState: BlackNetworkUiState,
    onSetNetworkMode: (NetworkMode) -> Unit,
    onToggleFastMode: (Boolean) -> Unit,
    onRunDiagnostics: () -> Unit,
    onUpdateIspInfo: (ispName: String, hint: IspCompatibilityHint) -> Unit,
    onAddDestination: (name: String, url: String) -> Unit,
    onToggleDestinationEnabled: (id: String, enabled: Boolean) -> Unit,
    onRemoveCustomDestination: (id: String) -> Unit,
    onOpenUrlInBrowser: (String) -> Unit,
    onNavigateBack: () -> Unit,
) {
    BackHandler(onBack = onNavigateBack)

    var showIspDialog by remember { mutableStateOf(false) }
    var showAddDestDialog by remember { mutableStateOf(false) }

    val statusColor = when (uiState.autoBdixStatus) {
        AutoBdixStatus.BDIX_REACHABLE_VERIFIED -> SecureGreen
        AutoBdixStatus.TESTING -> MaterialTheme.colorScheme.primary
        AutoBdixStatus.NO_BDIX_VERIFIED -> WarningAmber
        AutoBdixStatus.OFFLINE -> DangerRed
        AutoBdixStatus.NORMAL_FALLBACK -> MaterialTheme.colorScheme.primary
    }

    val lastDiagnosticLabel = remember(uiState.lastDiagnosticEpochMs) {
        val ts = uiState.lastDiagnosticEpochMs
        if (ts == null || ts <= 0L) {
            "Not tested yet"
        } else {
            DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(ts))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("BLACK NETWORK")
                        Text(
                            text = "Auto BDIX & Fast Mode • Yeasin XYZ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRunDiagnostics,
                        enabled = !uiState.isRunningDiagnostics,
                        modifier = Modifier.testTag("network_refresh_btn"),
                    ) {
                        if (uiState.isRunningDiagnostics) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Run diagnostics")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Hero Status & One-Tap Fast Mode Card
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            statusColor.copy(alpha = 0.12f),
                                            Color.Transparent,
                                        ),
                                    ),
                                )
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(statusColor.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = when (uiState.networkSnapshot.connectionType) {
                                                ConnectionType.WIFI -> Icons.Default.Wifi
                                                ConnectionType.CELLULAR -> Icons.Default.CellTower
                                                ConnectionType.OFFLINE -> Icons.Default.SignalWifiOff
                                                else -> Icons.Default.NetworkCheck
                                            },
                                            contentDescription = null,
                                            tint = statusColor,
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = uiState.autoBdixStatus.label,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "${uiState.networkSnapshot.connectionType.label} • ${
                                                when {
                                                    !uiState.networkSnapshot.isConnected -> "Offline"
                                                    uiState.networkSnapshot.isValidated -> "Online (Validated)"
                                                    else -> "Connected (Limited)"
                                                }
                                            }",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = statusColor,
                                        )
                                    }
                                }

                                Surface(
                                    color = if (uiState.fastModeEnabled) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    shape = RoundedCornerShape(50),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Bolt,
                                            contentDescription = null,
                                            tint = if (uiState.fastModeEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Fast",
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                        Switch(
                                            checked = uiState.fastModeEnabled,
                                            onCheckedChange = onToggleFastMode,
                                            modifier = Modifier.testTag("network_fast_mode_switch"),
                                        )
                                    }
                                }
                            }

                            Text(
                                text = uiState.statusSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            // Key Telemetry Grid
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                TelemetryPill(
                                    label = "Verified Local",
                                    value = "${uiState.verifiedDestinationsCount}",
                                    modifier = Modifier.weight(1f),
                                )
                                TelemetryPill(
                                    label = "Best Median",
                                    value = uiState.bestMedianLatencyMs?.let { "${it} ms" } ?: "--",
                                    modifier = Modifier.weight(1f),
                                )
                                TelemetryPill(
                                    label = "Last Check",
                                    value = lastDiagnosticLabel,
                                    modifier = Modifier.weight(1.2f),
                                )
                            }

                            // 3-Mode Selector: AUTO BDIX / FAST MODE / NORMAL MODE
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                NetworkMode.entries.forEach { mode ->
                                    val selected = uiState.networkMode == mode
                                    Surface(
                                        onClick = { onSetNetworkMode(mode) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        border = BorderStroke(
                                            width = if (selected) 1.25.dp else 0.75.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("network_mode_${mode.name.lowercase()}"),
                                    ) {
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                        )
                                    }
                                }
                            }

                            Text(
                                text = uiState.networkMode.description,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Honesty & Routing Boundary Notice
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = uiState.measurementDisclaimer,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Optional ISP Information Card
                item {
                    Surface(
                        onClick = { showIspDialog = true },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.testTag("network_isp_card"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Router,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column {
                                    Text(
                                        text = if (uiState.userIspName.isNotBlank()) {
                                            "ISP: ${uiState.userIspName}"
                                        } else {
                                            "Optional ISP Details"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = uiState.ispCompatibilityHint.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit ISP info",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                // Diagnostic Trigger Row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Smart Route Analysis",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Button(
                            onClick = onRunDiagnostics,
                            enabled = !uiState.isRunningDiagnostics,
                            modifier = Modifier.testTag("network_run_diagnostics_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (uiState.isRunningDiagnostics) "Testing..." else "Run 3x Probes")
                        }
                    }
                }

                // Route Analysis Results
                if (uiState.reports.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NetworkCheck,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp),
                                )
                                Text(
                                    text = "No Diagnostic Results Yet",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = "Tap 'Run 3x Probes' to measure DNS, TCP/TLS connect, and HTTPS response times for your trusted destinations.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(uiState.reports, key = { it.destination.id }) { report ->
                        DiagnosticReportCard(
                            report = report,
                            onOpen = { onOpenUrlInBrowser(report.destination.url) },
                        )
                    }
                }

                // Configurable Trusted Test Destinations
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Trusted Test Destinations",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        TextButton(
                            onClick = { showAddDestDialog = true },
                            modifier = Modifier.testTag("network_add_destination_btn"),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add HTTPS Target")
                        }
                    }
                }

                items(uiState.destinations, key = { "cfg_${it.id}" }) { dest ->
                    DestinationConfigRow(
                        destination = dest,
                        onToggle = { enabled -> onToggleDestinationEnabled(dest.id, enabled) },
                        onRemove = { onRemoveCustomDestination(dest.id) },
                    )
                }
            }
        }
    }

    if (showIspDialog) {
        EditIspInfoDialog(
            initialName = uiState.userIspName,
            initialHint = uiState.ispCompatibilityHint,
            onSave = { name, hint ->
                onUpdateIspInfo(name, hint)
                showIspDialog = false
            },
            onDismiss = { showIspDialog = false },
        )
    }

    if (showAddDestDialog) {
        AddTrustedDestinationDialog(
            onSave = { name, url ->
                onAddDestination(name, url)
                showAddDestDialog = false
            },
            onDismiss = { showAddDestDialog = false },
        )
    }
}

@Composable
private fun TelemetryPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DiagnosticReportCard(
    report: DestinationDiagnosticReport,
    onOpen: () -> Unit,
) {
    val badgeColor = when {
        report.isVerifiedBdixCandidate -> SecureGreen
        report.isReachable -> MaterialTheme.colorScheme.primary
        else -> DangerRed
    }
    val badgeText = when {
        report.isVerifiedBdixCandidate -> "Verified Local Reachable"
        report.isReachable -> "Standard Reachable"
        else -> "Unreachable"
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, badgeColor.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = when {
                                report.isVerifiedBdixCandidate -> Icons.Default.Verified
                                report.isReachable -> Icons.Default.CheckCircle
                                else -> Icons.Default.Warning
                            },
                            contentDescription = null,
                            tint = badgeColor,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = report.destination.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "${report.destination.host} • $badgeText (${report.successfulSamples}/${report.totalSamples} probes)",
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                    )
                }

                AnimatedVisibility(visible = report.isReachable) {
                    OutlinedButton(
                        onClick = onOpen,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text("Open", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open destination",
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MetricBox("DNS", report.avgDnsMs?.let { "${it}ms" } ?: "--", Modifier.weight(1f))
                MetricBox("Connect", report.avgConnectMs?.let { "${it}ms" } ?: "--", Modifier.weight(1f))
                MetricBox("HTTPS", report.avgHttpsResponseMs?.let { "${it}ms" } ?: "--", Modifier.weight(1f))
                MetricBox("Median", report.medianLatencyMs?.let { "${it}ms" } ?: "--", Modifier.weight(1f))
            }

            Text(
                text = report.classificationNote + (
                    if (report.minLatencyMs != null && report.maxLatencyMs != null) {
                        " • Range ${report.minLatencyMs}–${report.maxLatencyMs}ms"
                    } else {
                        ""
                    }
                    ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MetricBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
        }
    }
}

@Composable
private fun DestinationConfigRow(
    destination: BdixDestinationConfig,
    onToggle: (Boolean) -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = destination.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${destination.host} • ${destination.category}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!destination.isBuiltIn) {
                    IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Remove custom destination",
                            tint = DangerRed,
                        )
                    }
                }
                Switch(
                    checked = destination.enabled,
                    onCheckedChange = onToggle,
                )
            }
        }
    }
}

@Composable
private fun EditIspInfoDialog(
    initialName: String,
    initialHint: IspCompatibilityHint,
    onSave: (String, IspCompatibilityHint) -> Unit,
    onDismiss: () -> Unit,
) {
    var ispName by remember { mutableStateOf(initialName) }
    var selectedHint by remember { mutableStateOf(initialHint) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Optional ISP Information") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "This optional note helps label your connection context. BDIX support is only claimed when verified by live destination probes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = ispName,
                    onValueChange = { ispName = it },
                    label = { Text("ISP Name (Optional)") },
                    placeholder = { Text("e.g., Link3, Amber IT, Carnival") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                HorizontalDivider()
                IspCompatibilityHint.entries.forEach { hint ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selectedHint == hint, onClick = { selectedHint = hint })
                        Spacer(Modifier.width(6.dp))
                        Text(hint.label, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(ispName, selectedHint) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun AddTrustedDestinationDialog(
    onSave: (name: String, url: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Trusted HTTPS Destination") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Only user-approved HTTPS destinations are probed. Avoid adding untrusted or private endpoints.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Destination Label") },
                    placeholder = { Text("Local Mirror") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("HTTPS URL") },
                    placeholder = { Text("https://mirror.example.net/") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, url) },
                enabled = url.startsWith("https://", ignoreCase = true) && url.length > 10,
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
