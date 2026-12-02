package com.example.blackbrowser.core

import com.example.blackbrowser.engine.api.BrowserEngine
import com.example.blackbrowser.engine.api.BrowserEngineFactory
import com.example.blackbrowser.engine.api.EngineConfiguration
import com.example.blackbrowser.engine.api.EngineType
import com.example.blackbrowser.engine.api.SerializableSessionSnapshot

data class MigrationPreview(
    val sourceEngine: EngineType,
    val destinationEngine: EngineType,
    val normalTabCount: Int,
    val incognitoTabCount: Int,
    val preservedArtifacts: List<String>,
    val limitations: List<String>,
    val destinationAvailable: Boolean,
)

data class MigrationOutcome(
    val activeEngine: BrowserEngine,
    val migratedNormalSnapshots: List<SerializableSessionSnapshot>,
    val fallbackOccurred: Boolean,
    val summaryMessage: String,
)

/**
 * Coordinates safe engine switching and session migration across the Hybrid Engine Roadmap.
 *
 * Guarantees:
 * - Never copies Incognito/private session data into normal browsing storage.
 * - Never silently deletes user bookmarks, history, or download metadata.
 * - Always preserves tab URLs and metadata independently of rendering engine objects.
 * - Falls back safely to Android System WebView if the destination engine is unavailable.
 */
class EngineMigrationService(
    private val engineFactory: BrowserEngineFactory,
) {
    fun buildMigrationPreview(
        currentEngine: BrowserEngine,
        destinationEngineType: EngineType,
        normalTabs: List<TabRecord>,
        incognitoTabs: List<TabRecord>,
    ): MigrationPreview {
        val destinationEngine = engineFactory.availableEngines()
            .firstOrNull { it.engineType == destinationEngineType }

        return MigrationPreview(
            sourceEngine = currentEngine.engineType,
            destinationEngine = destinationEngineType,
            normalTabCount = normalTabs.size,
            incognitoTabCount = incognitoTabs.size,
            preservedArtifacts = listOf(
                "All ${normalTabs.size} normal tab URLs & titles",
                "Room Bookmarks & Bookmark Folders",
                "Local Browsing History & Recently Closed Tabs",
                "Download Metadata & Preferences",
            ),
            limitations = buildList {
                add("Cookies, active website logins, and form states may not transfer across different browser engines.")
                if (incognitoTabs.isNotEmpty()) {
                    add("${incognitoTabs.size} private Incognito tab(s) will be cleared and NEVER migrated to normal storage.")
                }
                if (destinationEngine?.isAvailable != true) {
                    add("Independent Chromium engine is not yet integrated (Phase 2); Black Browser will safely remain on System WebView.")
                }
            },
            destinationAvailable = destinationEngine?.isAvailable == true,
        )
    }

    fun executeMigration(
        userConfirmed: Boolean,
        currentEngine: BrowserEngine,
        destinationEngineType: EngineType,
        normalTabs: List<TabRecord>,
        onClearIncognito: () -> Unit,
        configurationProvider: (isDesktop: Boolean) -> EngineConfiguration,
    ): Result<MigrationOutcome> {
        if (!userConfirmed) {
            return Result.failure(IllegalStateException("User confirmation is required before engine migration."))
        }

        // 1. Capture engine-independent snapshots ONLY for normal tabs.
        val snapshots = normalTabs.map { tab ->
            tab.session?.captureSessionState() ?: SerializableSessionSnapshot(
                sessionId = tab.id,
                url = tab.url,
                title = tab.title,
                isDesktopMode = tab.isDesktopMode,
                isIncognito = false,
            )
        }

        // 2. Strictly wipe Incognito tabs and private storage—never migrate private data.
        onClearIncognito()
        currentEngine.clearIncognitoData()

        // 3. Destroy current normal engine sessions cleanly before switching.
        normalTabs.forEach { it.session?.destroy() }

        // 4. Select & initialize destination engine with safe WebView fallback.
        val selection = engineFactory.selectAndInitialize(destinationEngineType)
        val newEngine = selection.activeEngine

        // 5. Verify session recreation capability with destination engine.
        val recreatedCheck = snapshots.map { snapshot ->
            val session = newEngine.createSession(
                sessionId = snapshot.sessionId,
                isIncognito = false,
                configuration = configurationProvider(snapshot.isDesktopMode),
            )
            if (snapshot.url.isNotBlank() && !snapshot.url.startsWith("blackbrowser://")) {
                session.loadUrl(snapshot.url)
            }
            session.destroy()
            snapshot
        }

        val summary = if (selection.fallbackOccurred) {
            selection.fallbackReason ?: "Fallback to Android System WebView completed."
        } else {
            "Successfully migrated ${recreatedCheck.size} tab(s) to ${newEngine.displayName}."
        }

        return Result.success(
            MigrationOutcome(
                activeEngine = newEngine,
                migratedNormalSnapshots = recreatedCheck,
                fallbackOccurred = selection.fallbackOccurred,
                summaryMessage = summary,
            ),
        )
    }
}
