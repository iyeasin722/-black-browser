package com.example.blackbrowser.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.blackbrowser.cloud.CloudSyncRepository
import com.example.blackbrowser.cloud.CloudSyncViewModel
import com.example.blackbrowser.cloud.CloudTab
import com.example.blackbrowser.cloud.CloudUiState
import com.example.blackbrowser.cloud.UserProfile
import com.example.blackbrowser.cloud.authStateFlow
import com.example.blackbrowser.cloud.signOutFromCloud
import com.example.blackbrowser.core.TabRecord
import com.example.blackbrowser.data.preferences.BrowserPreferencesRepository
import com.example.blackbrowser.data.repository.BookmarkRepository
import com.example.blackbrowser.data.repository.HistoryRepository
import com.example.blackbrowser.data.repository.QuickShortcutRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudSyncScreen(
    localBookmarkRepo: BookmarkRepository,
    localShortcutRepo: QuickShortcutRepository,
    localHistoryRepo: HistoryRepository,
    localPreferencesRepo: BrowserPreferencesRepository,
    localBookmarksCount: Int,
    localShortcutsCount: Int,
    localHistoryCount: Int,
    localNormalTabsCount: Int,
    normalTabsProvider: () -> List<TabRecord>,
    onRestoreCloudTabs: (List<CloudTab>) -> Int,
    onPreferencesRestored: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onNavigateBack: () -> Unit,
) {
    BackHandler(onBack = onNavigateBack)

    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var signInError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.cloud_sync_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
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
            val user = currentUser
            if (user == null) {
                SignedOutCloudContent(
                    localBookmarksCount = localBookmarksCount,
                    localShortcutsCount = localShortcutsCount,
                    localHistoryCount = localHistoryCount,
                    localNormalTabsCount = localNormalTabsCount,
                    signInError = signInError,
                    onAuthSuccess = { signInError = null },
                    onAuthError = { signInError = it },
                )
            } else {
                key(user.uid) {
                    val syncViewModel: CloudSyncViewModel = viewModel(
                        key = user.uid,
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                val db = FirebaseFirestore.getInstance(
                                    app.getString(R.string.firestore_database_id),
                                )
                                CloudSyncViewModel(
                                    repository = CloudSyncRepository(db, Firebase.auth),
                                    localBookmarkRepo = localBookmarkRepo,
                                    localShortcutRepo = localShortcutRepo,
                                    localHistoryRepo = localHistoryRepo,
                                    localPreferencesRepo = localPreferencesRepo,
                                    normalTabsProvider = normalTabsProvider,
                                    onRestoreCloudTabs = onRestoreCloudTabs,
                                    onPreferencesRestored = onPreferencesRestored,
                                    currentUserId = user.uid,
                                    initialDisplayName = user.displayName
                                        ?: user.email
                                        ?: "Black Browser User",
                                )
                            }
                        },
                    )
                    SignedInCloudContent(
                        user = user,
                        viewModel = syncViewModel,
                        localBookmarksCount = localBookmarksCount,
                        localShortcutsCount = localShortcutsCount,
                        localHistoryCount = localHistoryCount,
                        localNormalTabsCount = localNormalTabsCount,
                        onOpenUrl = onOpenUrl,
                    )
                }
            }
        }
    }
}

@Composable
private fun SignedInCloudContent(
    user: FirebaseUser,
    viewModel: CloudSyncViewModel,
    localBookmarksCount: Int,
    localShortcutsCount: Int,
    localHistoryCount: Int,
    localNormalTabsCount: Int,
    onOpenUrl: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val bookmarksState by viewModel.cloudBookmarks.collectAsStateWithLifecycle()
    val shortcutsState by viewModel.cloudShortcuts.collectAsStateWithLifecycle()
    val historyState by viewModel.cloudHistory.collectAsStateWithLifecycle()
    val tabsState by viewModel.cloudTabs.collectAsStateWithLifecycle()
    val settingsState by viewModel.cloudSettings.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showClearTabsDialog by remember { mutableStateOf(false) }

    val syncEnabled = (profileState as? CloudUiState.Success<UserProfile?>)?.data?.syncEnabled ?: true

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.85.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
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
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = user.displayName?.takeIf { it.isNotBlank() } ?: "Black Browser User",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!user.email.isNullOrBlank()) {
                                    Text(
                                        text = user.email!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { signOutFromCloud(credentialManager, scope) },
                            modifier = Modifier.testTag("cloud_sign_out_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Sign Out")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Google Cloud Sync Enabled",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "Device: $localBookmarksCount bookmarks, $localShortcutsCount shortcuts, $localHistoryCount visits, $localNormalTabsCount tabs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = syncEnabled,
                            onCheckedChange = viewModel::setSyncEnabled,
                            enabled = !isBusy,
                            modifier = Modifier.testTag("cloud_sync_enabled_switch"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = viewModel::syncLocalToCloud,
                            enabled = !isBusy && syncEnabled,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cloud_upload_button"),
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Upload to Cloud", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = viewModel::importCloudToLocal,
                            enabled = !isBusy && syncEnabled,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cloud_restore_button"),
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore to Device", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    if (isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        if (!statusMessage.isNullOrBlank() || !errorMessage.isNullOrBlank()) {
            item {
                val isError = !errorMessage.isNullOrBlank()
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = errorMessage ?: statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = viewModel::clearMessages) {
                            Text("Dismiss")
                        }
                    }
                }
            }
        }

        cloudSettingsSection(
            settingsState = settingsState,
            isBusy = isBusy,
            onApplySettings = viewModel::applyCloudSettingsNow,
        )
        cloudTabsSection(
            tabsState = tabsState,
            isBusy = isBusy,
            onOpenUrl = onOpenUrl,
            onDeleteTab = viewModel::deleteCloudTab,
            onRequestClearAll = { showClearTabsDialog = true },
        )
        cloudBookmarksSection(
            bookmarksState = bookmarksState,
            onOpenUrl = onOpenUrl,
            onDeleteBookmark = viewModel::deleteCloudBookmark,
        )
        cloudShortcutsSection(
            shortcutsState = shortcutsState,
            onOpenUrl = onOpenUrl,
            onDeleteShortcut = viewModel::deleteCloudShortcut,
        )
        cloudHistorySection(
            historyState = historyState,
            isBusy = isBusy,
            onOpenUrl = onOpenUrl,
            onDeleteEntry = viewModel::deleteCloudHistoryEntry,
            onRequestClearAll = { showClearHistoryDialog = true },
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Clear Cloud Browsing History?") },
            text = { Text("This deletes your synced browsing history log from Google Cloud Firestore.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearCloudHistory()
                        showClearHistoryDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Clear Cloud") }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showClearTabsDialog) {
        AlertDialog(
            onDismissRequest = { showClearTabsDialog = false },
            title = { Text("Clear Synced Open Tabs?") },
            text = { Text("This removes your synced open tabs list from Google Cloud Firestore.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearCloudTabs()
                        showClearTabsDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Clear Cloud") }
            },
            dismissButton = {
                TextButton(onClick = { showClearTabsDialog = false }) { Text("Cancel") }
            },
        )
    }
}
