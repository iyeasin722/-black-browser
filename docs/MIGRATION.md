# BLACK BROWSER — Engine Migration & Build Guide

## 1. Engine Selection & Safe Fallback

`BrowserEngineFactory` enforces `DEFAULT_ENGINE = EngineType.WEBVIEW`.  
Before selecting any alternative engine (`EngineType.CHROMIUM_FUTURE`), it checks:
1. `engine.isAvailable` (native shared library packaged and verified)
2. `engine.initialize()` succeeds without exception

If either check fails, `BrowserEngineFactory` safely falls back to `WebViewEngine` and returns a descriptive `EngineSelectionResult.fallbackReason`.

## 2. Session Migration Protocol (`EngineMigrationService`)

When migrating between engines:
1. **User Confirmation Required:** `buildMigrationPreview(...)` presents preserved data and limitations (cookies/active logins may not transfer across distinct engines; Incognito tabs are never migrated).
2. **Engine-Independent Snapshots:** Normal tabs are captured as `SerializableSessionSnapshot(sessionId, url, title, isDesktopMode, isIncognito=false)`.
3. **Privacy Isolation:** All Incognito tabs, cookies, caches, and permissions are destroyed and **never** copied into normal storage.
4. **Database Continuity:** Room tables (`bookmarks`, `bookmark_folders`, `browsing_history`, `download_metadata`, `recently_closed_tabs`, `quick_shortcuts`) and DataStore preferences store zero engine-specific references and survive migration intact.

## 3. Build Instructions

### Prerequisites
- JDK 11+
- Android SDK (API 36)

### Build & Verify Commands
```bash
# Run unit & Robolectric tests
gradle :app:testDebugUnitTest

# Build debug APK
gradle :app:assembleDebug

# Build release APK / App Bundle
gradle :app:assembleRelease
```
