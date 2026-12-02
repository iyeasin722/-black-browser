# BLACK BROWSER — AUTO BDIX INTERNET FAST MODE

**Brand:** Powered by Yeasin XYZ  
**Module Package:** `com.example.blackbrowser.network`

## Architectural Principles

BDIX (Bangladesh Internet Exchange) is an ISP interconnection ecosystem, not an independent internet link. BLACK BROWSER uses normal Android system networking (`ConnectivityManager`, `NetworkCapabilities`, `Dns.SYSTEM`) and standard ISP packet routing:

- Never bypasses ISP routing, system DNS, or HTTPS certificate verification.
- Never installs custom TLS certificates or runs unauthorized proxies/VPNs.
- Never classifies a website or destination as BDIX-connected based solely on its domain name (e.g., `.bd`).
- Automatically falls back to standard browsing whenever BDIX reachability cannot be verified.

## Components

1. **`NetworkMonitor.kt` (`AndroidNetworkMonitor`)**
   - Uses `ConnectivityManager.registerDefaultNetworkCallback` and `NetworkCapabilities` to observe Wi-Fi, Mobile Data (`CELLULAR`), Ethernet, VPN, metered status, and network switches in real time.
2. **`BdixRouteAnalyzer.kt` (`OkHttpRouteProbeExecutor`)**
   - Executes **3 repeated controlled HTTPS probes** (`HEAD` with `Cache-Control: no-cache`, falling back to minimal `Range` `GET` only on `405`/`501`) per enabled, user-approved destination.
   - Uses OkHttp `EventListener` to measure application-level **DNS resolution time**, **TCP/TLS connection time**, **HTTPS response time**, and **median/min/max latency**.
   - Clearly labels all metrics as application-level measurements rather than ISP-layer routing guarantees.
3. **`AutoBdixController.kt`**
   - Coordinates three explicit modes persisted in **DataStore (`BrowserPreferencesRepository`)**:
     - `AUTO_BDIX`: Automatically assesses configured destinations when connectivity is available or switches (Wi-Fi <-> Mobile Data).
     - `FAST_MODE`: Enables safe browser-side optimizations alongside route diagnostics.
     - `NORMAL`: Standard browsing with zero background diagnostic probes.
4. **Safe Browser-Side Fast Mode Optimizations**
   - **WebView (`WebViewAdapter` & `WebViewClientImpl`)**: Respects standard HTTP `Cache-Control`/`ETag` caching headers on normal tabs (`LOAD_DEFAULT`, never applied in Incognito), reuses underlying Chromium HTTP/2 & QUIC connections, and drops non-essential third-party analytics/telemetry beacons without disrupting main-frame navigation or authentication flows.
5. **BLACK NETWORK Dashboard (`BlackNetworkScreen.kt`)**
   - Displays current connection type, network validation status, Auto BDIX verification state, last diagnostic timestamp, optional user ISP context, per-destination DNS/Connect/HTTPS/Median telemetry, one-tap Fast Mode switch, and trusted HTTPS destination controls.
