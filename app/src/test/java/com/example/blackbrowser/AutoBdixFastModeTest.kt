package com.example.blackbrowser

import com.example.blackbrowser.data.preferences.BrowserPreferencesRepository
import com.example.blackbrowser.network.AutoBdixController
import com.example.blackbrowser.network.AutoBdixStatus
import com.example.blackbrowser.network.BdixDestinationConfig
import com.example.blackbrowser.network.BdixPreferencesGateway
import com.example.blackbrowser.network.BdixRouteAnalyzer
import com.example.blackbrowser.network.ConnectionType
import com.example.blackbrowser.network.DefaultBdixDestinations
import com.example.blackbrowser.network.DestinationSampleResult
import com.example.blackbrowser.network.IspCompatibilityHint
import com.example.blackbrowser.network.NetworkMode
import com.example.blackbrowser.network.NetworkSnapshot
import com.example.blackbrowser.network.NetworkStateProvider
import com.example.blackbrowser.network.RouteProbeExecutor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeNetworkStateProvider(
    initial: NetworkSnapshot,
) : NetworkStateProvider {
    private val _state = MutableStateFlow(initial)
    override val networkState: StateFlow<NetworkSnapshot> = _state

    override fun refreshCurrentState(): NetworkSnapshot = _state.value

    fun emit(snapshot: NetworkSnapshot) {
        _state.value = snapshot
    }
}

private class FakeBdixPreferencesGateway : BdixPreferencesGateway {
    private val _mode = MutableStateFlow(NetworkMode.AUTO_BDIX)
    private val _fast = MutableStateFlow(false)
    private val _ispName = MutableStateFlow("")
    private val _hint = MutableStateFlow(IspCompatibilityHint.UNKNOWN)
    private val _destinations = MutableStateFlow(DefaultBdixDestinations.presets)
    private val _lastTs = MutableStateFlow(0L)

    override val networkModeFlow: Flow<NetworkMode> = _mode
    override val fastModeEnabledFlow: Flow<Boolean> = _fast
    override val userIspNameFlow: Flow<String> = _ispName
    override val ispCompatibilityHintFlow: Flow<IspCompatibilityHint> = _hint
    override val destinationsFlow: Flow<List<BdixDestinationConfig>> = _destinations
    override val lastDiagnosticEpochMsFlow: Flow<Long> = _lastTs

    override suspend fun setNetworkMode(mode: NetworkMode) {
        _mode.value = mode
        _fast.value = (mode == NetworkMode.FAST_MODE)
    }

    override suspend fun setFastModeEnabled(enabled: Boolean) {
        _fast.value = enabled
        _mode.value = if (enabled) NetworkMode.FAST_MODE else NetworkMode.AUTO_BDIX
    }

    override suspend fun setUserIspInfo(ispName: String, hint: IspCompatibilityHint) {
        _ispName.value = ispName
        _hint.value = hint
    }

    override suspend fun saveBdixDestinations(destinations: List<BdixDestinationConfig>) {
        _destinations.value = destinations
    }

    override suspend fun setLastDiagnosticEpochMs(timestampMs: Long) {
        _lastTs.value = timestampMs
    }
}

private class ScriptedProbeExecutor(
    private val responder: (url: String, sampleIndex: Int) -> DestinationSampleResult,
) : RouteProbeExecutor {
    override suspend fun probeOnce(url: String, sampleIndex: Int): DestinationSampleResult {
        return responder(url, sampleIndex)
    }
}

class AutoBdixFastModeTest {

    private lateinit var scope: CoroutineScope

    @Before
    fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `bdix-supported isp and low-latency verified destination marks reachable candidate`() = runBlocking {
        val network = FakeNetworkStateProvider(
            NetworkSnapshot(
                connectionType = ConnectionType.WIFI,
                isConnected = true,
                isValidated = true,
                networkSignature = "wifi-bdix-isp",
            ),
        )
        val analyzer = BdixRouteAnalyzer(
            probeExecutor = ScriptedProbeExecutor { url, idx ->
                if (url.contains("bdix.net")) {
                    DestinationSampleResult(
                        sampleIndex = idx,
                        dnsTimeMs = 4L,
                        connectTimeMs = 8L,
                        httpsResponseTimeMs = 12L,
                        totalLatencyMs = 24L,
                        httpStatusCode = 200,
                        success = true,
                    )
                } else {
                    DestinationSampleResult(sampleIndex = idx, success = false, failureReason = "Timeout")
                }
            },
            probesPerDestination = 3,
            interProbeDelayMs = 0L,
            lowLatencyThresholdMs = 80L,
        )
        val controller = AutoBdixController(network, analyzer, FakeBdixPreferencesGateway(), scope, autoRunOnNetworkChange = false)
        controller.start()
        controller.updateIspInfo("Link3", IspCompatibilityHint.BDIX_FRIENDLY)
        controller.runDiagnosticsNow().join()

        val state = controller.uiState.value
        assertEquals(ConnectionType.WIFI, state.networkSnapshot.connectionType)
        assertEquals(AutoBdixStatus.BDIX_REACHABLE_VERIFIED, state.autoBdixStatus)
        assertEquals(1, state.verifiedDestinationsCount)
        assertEquals(24L, state.bestMedianLatencyMs)
        assertTrue(controller.isVerifiedLocalHost("https://www.bdix.net/speed"))
    }

    @Test
    fun `bd domain name alone is never classified as BDIX when latency is high or non-local`() = runBlocking {
        val analyzer = BdixRouteAnalyzer(
            probeExecutor = ScriptedProbeExecutor { _, idx ->
                DestinationSampleResult(
                    sampleIndex = idx,
                    dnsTimeMs = 45L,
                    connectTimeMs = 95L,
                    httpsResponseTimeMs = 130L,
                    totalLatencyMs = 270L,
                    httpStatusCode = 200,
                    success = true,
                )
            },
            probesPerDestination = 3,
            interProbeDelayMs = 0L,
            lowLatencyThresholdMs = 80L,
        )
        val bdDomainTarget = BdixDestinationConfig(
            id = "bd_site",
            name = "Any Bangladesh Site",
            url = "https://portal.example.com.bd/",
            host = "portal.example.com.bd",
            category = "Custom",
            enabled = true,
            userApproved = true,
        )

        val report = analyzer.analyzeSingleDestination(bdDomainTarget)
        assertTrue(report.isReachable)
        assertFalse(report.isVerifiedBdixCandidate)
        assertEquals(270L, report.medianLatencyMs)
    }

    @Test
    fun `unavailable destination and diagnostic failure fall back gracefully to normal browsing`() = runBlocking {
        val network = FakeNetworkStateProvider(
            NetworkSnapshot(
                connectionType = ConnectionType.CELLULAR,
                isConnected = true,
                isValidated = true,
                isMetered = true,
                networkSignature = "mobile-data-1",
            ),
        )
        val analyzer = BdixRouteAnalyzer(
            probeExecutor = ScriptedProbeExecutor { _, idx ->
                DestinationSampleResult(
                    sampleIndex = idx,
                    success = false,
                    failureReason = "ConnectException: unreachable",
                )
            },
            probesPerDestination = 3,
            interProbeDelayMs = 0L,
        )
        val controller = AutoBdixController(network, analyzer, FakeBdixPreferencesGateway(), scope, autoRunOnNetworkChange = false)
        controller.start()
        controller.runDiagnosticsNow().join()

        val state = controller.uiState.value
        assertEquals(ConnectionType.CELLULAR, state.networkSnapshot.connectionType)
        assertEquals(AutoBdixStatus.NO_BDIX_VERIFIED, state.autoBdixStatus)
        assertEquals(0, state.verifiedDestinationsCount)
        assertTrue(state.reports.all { !it.isReachable && !it.isVerifiedBdixCandidate })
        assertTrue(state.statusSummary.contains("normal ISP browsing", ignoreCase = true))
    }

    @Test
    fun `network switching from wifi to mobile data to offline updates state and triggers reassessment`() = runBlocking {
        val wifiSnapshot = NetworkSnapshot(
            connectionType = ConnectionType.WIFI,
            isConnected = true,
            isValidated = true,
            networkSignature = "wifi-1",
        )
        val cellularSnapshot = NetworkSnapshot(
            connectionType = ConnectionType.CELLULAR,
            isConnected = true,
            isValidated = true,
            isMetered = true,
            networkSignature = "cell-1",
        )
        val offlineSnapshot = NetworkSnapshot(
            connectionType = ConnectionType.OFFLINE,
            isConnected = false,
            isValidated = false,
            networkSignature = "offline",
        )
        val network = FakeNetworkStateProvider(wifiSnapshot)
        val analyzer = BdixRouteAnalyzer(
            probeExecutor = ScriptedProbeExecutor { _, idx ->
                val isWifi = network.networkState.value.connectionType == ConnectionType.WIFI
                DestinationSampleResult(
                    sampleIndex = idx,
                    dnsTimeMs = if (isWifi) 5L else 40L,
                    connectTimeMs = if (isWifi) 10L else 120L,
                    httpsResponseTimeMs = if (isWifi) 15L else 160L,
                    totalLatencyMs = if (isWifi) 30L else 320L,
                    httpStatusCode = 200,
                    success = true,
                )
            },
            probesPerDestination = 3,
            interProbeDelayMs = 0L,
            lowLatencyThresholdMs = 80L,
        )
        val controller = AutoBdixController(network, analyzer, FakeBdixPreferencesGateway(), scope, autoRunOnNetworkChange = true)
        controller.start()
        controller.runDiagnosticsNow().join()
        assertEquals(AutoBdixStatus.BDIX_REACHABLE_VERIFIED, controller.uiState.value.autoBdixStatus)

        // Switch from Wi-Fi to Mobile Data
        network.emit(cellularSnapshot)
        controller.runDiagnosticsNow().join()
        assertEquals(ConnectionType.CELLULAR, controller.uiState.value.networkSnapshot.connectionType)
        assertEquals(AutoBdixStatus.NO_BDIX_VERIFIED, controller.uiState.value.autoBdixStatus)

        // Switch to Offline
        network.emit(offlineSnapshot)
        assertEquals(AutoBdixStatus.OFFLINE, controller.uiState.value.autoBdixStatus)
        assertTrue(controller.uiState.value.reports.isEmpty())
    }

    @Test
    fun `normal mode disables background probing and fast mode toggles optimization flag`() = runBlocking {
        val network = FakeNetworkStateProvider(
            NetworkSnapshot(
                connectionType = ConnectionType.WIFI,
                isConnected = true,
                isValidated = true,
                networkSignature = "wifi-2",
            ),
        )
        val analyzer = BdixRouteAnalyzer(
            probeExecutor = ScriptedProbeExecutor { _, idx ->
                DestinationSampleResult(sampleIndex = idx, totalLatencyMs = 20L, httpStatusCode = 200, success = true)
            },
            probesPerDestination = 3,
            interProbeDelayMs = 0L,
        )
        val controller = AutoBdixController(network, analyzer, FakeBdixPreferencesGateway(), scope, autoRunOnNetworkChange = false)
        controller.start()

        controller.toggleFastMode(true)
        assertEquals(NetworkMode.FAST_MODE, controller.uiState.value.networkMode)
        assertTrue(controller.uiState.value.fastModeEnabled)
        assertTrue(controller.isFastModeOptimizationActive())

        controller.setNetworkMode(NetworkMode.NORMAL)
        assertEquals(NetworkMode.NORMAL, controller.uiState.value.networkMode)
        assertFalse(controller.uiState.value.fastModeEnabled)
        assertEquals(AutoBdixStatus.NORMAL_FALLBACK, controller.uiState.value.autoBdixStatus)
    }

    @Test
    fun `trusted destination management rejects non-https and persists json roundtrip`() = runBlocking {
        val network = FakeNetworkStateProvider(NetworkSnapshot(ConnectionType.WIFI, true, true, false, "wifi-3"))
        val analyzer = BdixRouteAnalyzer(
            probeExecutor = ScriptedProbeExecutor { _, idx -> DestinationSampleResult(idx, success = false) },
            interProbeDelayMs = 0L,
        )
        val controller = AutoBdixController(network, analyzer, FakeBdixPreferencesGateway(), scope, autoRunOnNetworkChange = false)
        controller.start()

        val httpAttempt = controller.addTrustedDestination("Insecure", "http://example.com")
        assertTrue(httpAttempt.isFailure)

        val httpsAttempt = controller.addTrustedDestination("Trusted Mirror", "https://mirror.example.org/")
        assertTrue(httpsAttempt.isSuccess)

        val encoded = BrowserPreferencesRepository.encodeDestinations(controller.uiState.value.destinations)
        val decoded = BrowserPreferencesRepository.decodeDestinations(encoded)
        assertTrue(decoded.any { it.host == "mirror.example.org" && it.url == "https://mirror.example.org/" })
    }
}
