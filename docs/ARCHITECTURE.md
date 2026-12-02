# BLACK BROWSER — Hybrid Browser Engine Architecture

**Brand:** BLACK BROWSER — Powered by Yeasin XYZ  
**Application ID:** `com.yeasinxyz.blackbrowser`  

## 1. Seven-Layer Separation

BLACK BROWSER enforces strict boundaries so the UI, browser core, persistence layer, and rendering engine remain independently testable and replaceable:

1. **User Interface (`ui/`)**  
   Jetpack Compose + Material 3 screens (`BrowserWorkspaceScreen`, `BookmarksScreen`, `HistoryScreen`, `DownloadsScreen`, `SettingsScreen`) and components (`AddressBar`, `HomeDashboard`, `TabSwitcherSheet`, `BrowserMenuSheet`).  
   *Rule:* UI packages have **zero** imports from `android.webkit.*`. Viewport rendering delegates to `BrowserEngineSession.RenderViewport(...)`.
2. **Browser Core (`core/`)**  
   `TabManager` (memory-aware active/suspended tab budget `MAX_LIVE_SESSIONS = 4`) and `EngineMigrationService`.
3. **Browser Engine Abstraction (`engine/api/`)**  
   - `BrowserEngine` & `BrowserEngineSession`
   - `BrowserEngineFactory` (`DEFAULT_ENGINE = EngineType.WEBVIEW`)
   - `EngineCapabilities` & `EngineFeature`
   - `EngineConfiguration`
   - `EngineEvents` (Kotlin `Flow` event stream)
4. **Browser Engine Implementations (`engine/webview/` & `engine/chromium/`)**  
   - **Phase 1 (`engine/webview/`):** `WebViewEngine`, `WebViewSession`, `WebViewClientImpl`, `WebChromeClientImpl` using Android System WebView (Chromium). Includes Android Autofill Framework integration (`View.IMPORTANT_FOR_AUTOFILL_YES` in normal tabs; `IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS` in Incognito) and EasyList interception via `shouldInterceptRequest`.
   - **Phase 2+ (`engine/chromium/`):** `ChromiumEngine`, `ChromiumSession`, `ChromiumAdapter`, `ChromiumEngineConfiguration`. Intentionally marked **NOT IMPLEMENTED** (`isAvailable = false`) until a native Chromium runtime is compiled and verified. Never wraps `android.webkit.WebView`.
5. **Data Layer (`data/`)**  
   - Room Database (`BlackBrowserDatabase`): `bookmarks`, `bookmark_folders`, `browsing_history`, `recently_closed_tabs`, `download_metadata`, `quick_shortcuts`.
   - DataStore Preferences (`BrowserPreferencesRepository`): theme, search engine, homepage, engine preference, privacy, ad-blocker, and autofill toggles.
   - `FaviconCache`: disk + LRU cache for normal mode, volatile memory-only map for Incognito.
6. **Android System Integration (`system/`)**  
   - `BrowserDownloadManager`: Android `DownloadManager`, `StatFs` storage checks, duplicate filename resolution, MIME & `Content-Disposition` parsing, progress/error mapping.
   - `ShareAndExternalNavigator`: Share sheets, clipboard, external `ACTION_VIEW` intents, system Autofill settings launcher.
7. **Security Layer (`security/`)**  
   - `AdBlockFilterEngine`: Thread-safe O(1) EasyList host & `$third-party` + `@@` allowlist matcher (`res/raw/easylist_hosts.txt`).
   - `UrlValidatorAndResolver`: Smart URL detection, HTTPS upgrade, dangerous scheme blocking (`javascript:`, `file:`, `content:`, `data:`), external scheme confirmation.
   - `SitePermissionManager`: Per-origin Camera, Microphone, Location consent (ephemeral in Incognito).
   - Strict SSL policy: `onReceivedSslError` always invokes `handler.cancel()`.

## 2. Hybrid Engine Roadmap

- **Phase 1 (Current):** Verified Android System WebView (`WebViewEngine`) with full HTML5, Safe Browsing, Autofill Framework, and EasyList content blocking.
- **Phase 2 (Future):** Independent Chromium build integration (`engine/chromium/`):
  - Chromium source checkout + `depot_tools`
  - GN & Ninja cross-compilation for Android ABIs (`arm64-v8a`, `armeabi-v7a`, `x86_64`)
  - Android NDK + JNI native bindings (`libblack_chromium_engine.so`)
  - Multi-process sandboxed renderer/GPU services and crash recovery
  - Continuous upstream Blink/V8/Skia security patching cadence
- **Phase 3 (Future):** Hardware-accelerated compositor tuning & custom protocol handlers (`EngineFeature.CUSTOM_PROTOCOL_HANDLERS`).
- **Phase 4 (Future):** Native C++/Mojo network-layer ad & tracker blocking engine.
