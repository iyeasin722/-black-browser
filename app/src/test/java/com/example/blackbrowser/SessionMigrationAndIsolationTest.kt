package com.example.blackbrowser

import com.example.blackbrowser.core.EngineMigrationService
import com.example.blackbrowser.core.TabManager
import com.example.blackbrowser.core.TabRecord
import com.example.blackbrowser.engine.api.BrowserEngineFactory
import com.example.blackbrowser.engine.api.EngineConfiguration
import com.example.blackbrowser.engine.api.EngineType
import com.example.blackbrowser.engine.chromium.ChromiumEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionMigrationAndIsolationTest {

    @Test
    fun `engine migration requires user confirmation`() {
        val currentEngine = FakeWebViewEngine().apply { initialize() }
        val factory = BrowserEngineFactory({ FakeWebViewEngine() }, { ChromiumEngine() })
        val migrationService = EngineMigrationService(factory)

        val result = migrationService.executeMigration(
            userConfirmed = false,
            currentEngine = currentEngine,
            destinationEngineType = EngineType.CHROMIUM_FUTURE,
            normalTabs = emptyList(),
            onClearIncognito = {},
            configurationProvider = { EngineConfiguration(desktopMode = it) },
        )

        assertTrue(result.isFailure)
    }

    @Test
    fun `migration preserves normal tabs, wipes incognito data, and falls back safely`() {
        val currentEngine = FakeWebViewEngine().apply { initialize() }
        val factory = BrowserEngineFactory({ FakeWebViewEngine() }, { ChromiumEngine() })
        val migrationService = EngineMigrationService(factory)

        val normalSession = currentEngine.createSession("n1", isIncognito = false, EngineConfiguration()).apply {
            loadUrl("https://kotlinlang.org")
        }
        val incognitoSession = currentEngine.createSession("p1", isIncognito = true, EngineConfiguration(isIncognito = true)).apply {
            loadUrl("https://private.example.com")
        }

        val normalTabs = listOf(TabRecord(id = "n1", url = "https://kotlinlang.org", title = "Kotlin", session = normalSession))
        val incognitoTabs = listOf(TabRecord(id = "p1", url = "https://private.example.com", title = "Private", isIncognito = true, session = incognitoSession))

        val preview = migrationService.buildMigrationPreview(
            currentEngine = currentEngine,
            destinationEngineType = EngineType.CHROMIUM_FUTURE,
            normalTabs = normalTabs,
            incognitoTabs = incognitoTabs,
        )
        assertEquals(1, preview.normalTabCount)
        assertEquals(1, preview.incognitoTabCount)
        assertFalse(preview.destinationAvailable)

        var incognitoCleared = false
        val outcome = migrationService.executeMigration(
            userConfirmed = true,
            currentEngine = currentEngine,
            destinationEngineType = EngineType.CHROMIUM_FUTURE,
            normalTabs = normalTabs,
            onClearIncognito = { incognitoCleared = true },
            configurationProvider = { EngineConfiguration(desktopMode = it) },
        ).getOrThrow()

        assertTrue(incognitoCleared)
        assertEquals(1, currentEngine.incognitoClearedCount)
        assertTrue(outcome.fallbackOccurred)
        assertEquals(1, outcome.migratedNormalSnapshots.size)
        assertEquals("https://kotlinlang.org", outcome.migratedNormalSnapshots.first().url)
        assertFalse(outcome.migratedNormalSnapshots.any { it.isIncognito || it.url.contains("private") })
    }

    @Test
    fun `tab manager suspends oldest background tabs beyond memory budget`() {
        val engine = FakeWebViewEngine().apply { initialize() }
        val manager = TabManager()

        val tabs = (1..6).map { idx ->
            val s = engine.createSession("t$idx", isIncognito = false, EngineConfiguration()).apply {
                loadUrl("https://example.com/$idx")
            }
            TabRecord(
                id = "t$idx",
                url = "https://example.com/$idx",
                lastActivatedAt = idx * 1000L,
                session = s,
            )
        }

        val enforced = manager.enforceMemoryBudget(tabs, activeTabId = "t6")
        val liveCount = enforced.count { it.session != null }
        assertEquals(TabManager.MAX_LIVE_SESSIONS, liveCount)

        // Oldest tabs (t1, t2) should be suspended with snapshot preserved
        val t1 = enforced.first { it.id == "t1" }
        assertTrue(t1.isSuspended)
        assertNull(t1.session)
        assertEquals("https://example.com/1", t1.snapshot?.url)
    }
}
