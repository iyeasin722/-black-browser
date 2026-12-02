package com.example.blackbrowser.network

import com.example.blackbrowser.data.preferences.BrowserPreferences
import com.example.blackbrowser.data.preferences.BrowserPreferencesRepository
import com.example.blackbrowser.data.preferences.SearchEngine
import com.example.blackbrowser.security.ResolvedInput
import com.example.blackbrowser.security.UrlValidatorAndResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

interface BdixPreferencesGateway {
    val networkModeFlow: Flow<NetworkMode>
    val fastModeEnabledFlow: Flow<Boolean>
    val userIspNameFlow: Flow<String>
    val ispCompatibilityHintFlow: Flow<IspCompatibilityHint>
    val destinationsFlow: Flow<List<BdixDestinationConfig>>
    val lastDiagnosticEpochMsFlow: Flow<Long>

    suspend fun setNetworkMode(mode: NetworkMode)
    suspend fun setFastModeEnabled(enabled: Boolean)
    suspend fun setUserIspInfo(ispName: String, hint: IspCompatibilityHint)
    suspend fun saveBdixDestinations(destinations: List<BdixDestinationConfig>)
    suspend fun setLastDiagnosticEpochMs(timestampMs: Long)
}

class DataStoreBdixPreferencesGateway(
    private val repo: BrowserPreferencesRepository,
) : BdixPreferencesGateway {
    override val networkModeFlow: Flow<NetworkMode> = repo.preferencesFlow.map { it.networkMode }.distinctUntilChanged()
    override val fastModeEnabledFlow: Flow<Boolean> = repo.preferencesFlow.map { it.fastModeEnabled }.distinctUntilChanged()
    override val userIspNameFlow: Flow<String> = repo.preferencesFlow.map { it.userIspName }.distinctUntilChanged()
    override val ispCompatibilityHintFlow: Flow<IspCompatibilityHint> =
        repo.preferencesFlow.map { it.ispCompatibilityHint }.distinctUntilChanged()
    override val destinationsFlow: Flow<List<BdixDestinationConfig>> =
        repo.preferencesFlow.map { it.bdixDestinations }.distinctUntilChanged()
    override val lastDiagnosticEpochMsFlow: Flow<Long> =
        repo.preferencesFlow.map { it.lastDiagnosticEpochMs }.distinctUntilChanged()

    override suspend fun setNetworkMode(mode: NetworkMode) = repo.setNetworkMode(mode)
    override suspend fun setFastModeEnabled(enabled: Boolean) = repo.setFastModeEnabled(enabled)
    override suspend fun setUserIspInfo(ispName: String, hint: IspCompatibilityHint) = repo.setUserIspInfo(ispName, hint)
    override suspend fun saveBdixDestinations(destinations: List<BdixDestinationConfig>) =
        repo.saveBdixDestinations(destinations)
    override suspend fun setLastDiagnosticEpochMs(timestampMs: Long) =
        repo.setLastDiagnosticEpochMs(timestampMs)
}

class AutoBdixController(
    private val networkProvider: NetworkStateProvider,
    private val routeAnalyzer: BdixRouteAnalyzer,
    private val prefsGateway: BdixPreferencesGateway,
    private val scope: CoroutineScope,
    private val autoRunOnNetworkChange: Boolean = true,
) {
    private val _uiState = MutableStateFlow(
        BlackNetworkUiState(
            networkSnapshot = networkProvider.networkState.value,
            destinations = DefaultBdixDestinations.presets,
        ),
    )
    val uiState: StateFlow<BlackNetworkUiState> = _uiState.asStateFlow()

    private var diagnosticJob: Job? = null
    private var lastAssessedSignature: String? = null

    fun start() {
        networkProvider.startObserving()

        scope.launch {
            prefsGateway.networkModeFlow.collect { mode ->
                _uiState.update { state ->
                    val updated = state.copy(
                        networkMode = mode,
                        fastModeEnabled = mode == NetworkMode.FAST_MODE || state.fastModeEnabled && mode != NetworkMode.NORMAL,
                    )
                    recomputeDerivedStatus(updated)
                }
            }
        }
        scope.launch {
            prefsGateway.fastModeEnabledFlow.collect { enabled ->
                _uiState.update { state ->
                    recomputeDerivedStatus(state.copy(fastModeEnabled = enabled))
                }
            }
        }
        scope.launch {
            prefsGateway.userIspNameFlow.collect { name ->
                _uiState.update { it.copy(userIspName = name) }
            }
        }
        scope.launch {
            prefsGateway.ispCompatibilityHintFlow.collect { hint ->
                _uiState.update { state ->
                    recomputeDerivedStatus(state.copy(ispCompatibilityHint = hint))
                }
            }
        }
        scope.launch {
            prefsGateway.destinationsFlow.collect { list ->
                _uiState.update { it.copy(destinations = list) }
            }
        }
        scope.launch {
            prefsGateway.lastDiagnosticEpochMsFlow.collect { ts ->
                if (ts > 0L) {
                    _uiState.update { it.copy(lastDiagnosticEpochMs = ts) }
                }
            }
        }
        scope.launch {
            networkProvider.networkState.collect { snapshot ->
                val previousSignature = _uiState.value.networkSnapshot.networkSignature
                _uiState.update { state ->
                    val next = state.copy(networkSnapshot = snapshot)
                    recomputeDerivedStatus(next)
                }
                val switched = snapshot.networkSignature != previousSignature ||
                    snapshot.networkSignature != lastAssessedSignature

                if (!snapshot.isConnected) {
                    lastAssessedSignature = snapshot.networkSignature
                    _uiState.update { state ->
                        recomputeDerivedStatus(
                            state.copy(
                                isRunningDiagnostics = false,
                                reports = emptyList(),
                            ),
                        )
                    }
                } else if (autoRunOnNetworkChange &&
                    switched &&
                    _uiState.value.networkMode != NetworkMode.NORMAL
                ) {
                    runDiagnosticsNow()
                }
            }
        }
    }

    fun setNetworkMode(mode: NetworkMode) {
        scope.launch {
            prefsGateway.setNetworkMode(mode)
            _uiState.update { state ->
                val updated = state.copy(
                    networkMode = mode,
                    fastModeEnabled = (mode == NetworkMode.FAST_MODE),
                )
                recomputeDerivedStatus(updated)
            }
            if (mode == NetworkMode.AUTO_BDIX || mode == NetworkMode.FAST_MODE) {
                runDiagnosticsNow()
            }
        }
    }

    fun toggleFastMode(enabled: Boolean) {
        scope.launch {
            prefsGateway.setFastModeEnabled(enabled)
            val targetMode = if (enabled) NetworkMode.FAST_MODE else NetworkMode.AUTO_BDIX
            _uiState.update { state ->
                recomputeDerivedStatus(
                    state.copy(
                        networkMode = targetMode,
                        fastModeEnabled = enabled,
                    ),
                )
            }
            if (enabled) {
                runDiagnosticsNow()
            }
        }
    }

    fun updateIspInfo(ispName: String, hint: IspCompatibilityHint) {
        scope.launch {
            prefsGateway.setUserIspInfo(ispName, hint)
            _uiState.update { state ->
                recomputeDerivedStatus(
                    state.copy(
                        userIspName = ispName.trim(),
                        ispCompatibilityHint = hint,
                    ),
                )
            }
        }
    }

    fun addTrustedDestination(name: String, rawUrl: String): Result<BdixDestinationConfig> {
        val resolved = UrlValidatorAndResolver.resolveUserInput(rawUrl, SearchEngine.GOOGLE)
        val normalizedUrl = when (resolved) {
            is ResolvedInput.WebUrl -> resolved.url
            else -> return Result.failure(IllegalArgumentException("Enter a valid HTTPS destination URL."))
        }
        if (!UrlValidatorAndResolver.isHttpsUrl(normalizedUrl)) {
            return Result.failure(IllegalArgumentException("Only HTTPS destinations are permitted for BDIX diagnostics."))
        }
        val host = UrlValidatorAndResolver.extractHost(normalizedUrl)
        if (host.isBlank()) {
            return Result.failure(IllegalArgumentException("Destination host cannot be empty."))
        }
        val current = _uiState.value.destinations
        if (current.any { it.host.equals(host, ignoreCase = true) && it.url.equals(normalizedUrl, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("This destination is already configured."))
        }
        val item = BdixDestinationConfig(
            id = "custom_${UUID.randomUUID()}",
            name = name.trim().ifBlank { host },
            url = normalizedUrl,
            host = host,
            category = "Custom Trusted",
            enabled = true,
            userApproved = true,
            isBuiltIn = false,
        )
        val updated = current + item
        _uiState.update { it.copy(destinations = updated) }
        scope.launch { prefsGateway.saveBdixDestinations(updated) }
        return Result.success(item)
    }

    fun toggleDestinationEnabled(id: String, enabled: Boolean) {
        val updated = _uiState.value.destinations.map { dest ->
            if (dest.id == id) dest.copy(enabled = enabled, userApproved = enabled || dest.userApproved) else dest
        }
        _uiState.update { it.copy(destinations = updated) }
        scope.launch { prefsGateway.saveBdixDestinations(updated) }
    }

    fun removeCustomDestination(id: String) {
        val updated = _uiState.value.destinations.filterNot { it.id == id && !it.isBuiltIn }
        _uiState.update { it.copy(destinations = updated) }
        scope.launch { prefsGateway.saveBdixDestinations(updated) }
    }

    fun runDiagnosticsNow(): Job {
        diagnosticJob?.cancel()
        val job = scope.launch {
            val snapshot = networkProvider.refreshCurrentState()
            _uiState.update { state ->
                state.copy(
                    networkSnapshot = snapshot,
                    isRunningDiagnostics = true,
                    autoBdixStatus = if (snapshot.isConnected) AutoBdixStatus.TESTING else AutoBdixStatus.OFFLINE,
                    statusSummary = if (snapshot.isConnected) {
                        "Running multi-sample DNS, TCP/TLS & HTTPS probes via ${snapshot.connectionType.label}..."
                    } else {
                        "No active internet connection. Normal browsing fallback active."
                    },
                )
            }

            if (!snapshot.isConnected) {
                lastAssessedSignature = snapshot.networkSignature
                _uiState.update { state ->
                    recomputeDerivedStatus(
                        state.copy(
                            isRunningDiagnostics = false,
                            reports = emptyList(),
                        ),
                    )
                }
                return@launch
            }

            val reports = runCatching {
                routeAnalyzer.analyzeDestinations(
                    destinations = _uiState.value.destinations,
                    networkSnapshot = snapshot,
                )
            }.getOrElse {
                emptyList()
            }

            val now = System.currentTimeMillis()
            lastAssessedSignature = snapshot.networkSignature
            prefsGateway.setLastDiagnosticEpochMs(now)

            _uiState.update { state ->
                recomputeDerivedStatus(
                    state.copy(
                        isRunningDiagnostics = false,
                        reports = reports,
                        lastDiagnosticEpochMs = now,
                    ),
                )
            }
        }
        diagnosticJob = job
        return job
    }

    fun isVerifiedLocalHost(urlOrHost: String): Boolean {
        val host = if (urlOrHost.contains("://")) {
            UrlValidatorAndResolver.extractHost(urlOrHost)
        } else {
            urlOrHost
        }
        if (host.isBlank()) return false
        return _uiState.value.reports.any { report ->
            report.isVerifiedBdixCandidate && report.destination.host.equals(host, ignoreCase = true)
        }
    }

    fun isFastModeOptimizationActive(prefs: BrowserPreferences = BrowserPreferences()): Boolean {
        val state = _uiState.value
        return state.fastModeEnabled || state.networkMode == NetworkMode.FAST_MODE || prefs.fastModeEnabled
    }

    fun stop() {
        diagnosticJob?.cancel()
        networkProvider.stopObserving()
    }

    private fun recomputeDerivedStatus(state: BlackNetworkUiState): BlackNetworkUiState {
        val verifiedReports = state.reports.filter { it.isVerifiedBdixCandidate }
        val reachableReports = state.reports.filter { it.isReachable }
        val bestMedian = verifiedReports.mapNotNull { it.medianLatencyMs }.minOrNull()
            ?: reachableReports.mapNotNull { it.medianLatencyMs }.minOrNull()

        val status = when {
            !state.networkSnapshot.isConnected -> AutoBdixStatus.OFFLINE
            state.isRunningDiagnostics -> AutoBdixStatus.TESTING
            state.networkMode == NetworkMode.NORMAL -> AutoBdixStatus.NORMAL_FALLBACK
            verifiedReports.isNotEmpty() -> AutoBdixStatus.BDIX_REACHABLE_VERIFIED
            state.reports.isNotEmpty() -> AutoBdixStatus.NO_BDIX_VERIFIED
            else -> AutoBdixStatus.NORMAL_FALLBACK
        }

        val summary = when (status) {
            AutoBdixStatus.OFFLINE ->
                "Offline. Diagnostics paused; cached offline pages remain accessible."
            AutoBdixStatus.TESTING ->
                "Assessing configured trusted destinations across repeated HTTPS probes..."
            AutoBdixStatus.BDIX_REACHABLE_VERIFIED -> {
                val fastSuffix = if (state.networkMode == NetworkMode.FAST_MODE || state.fastModeEnabled) {
                    " Fast Mode browser optimizations active."
                } else {
                    ""
                }
                "${verifiedReports.size} verified local destination(s) reachable via ${state.networkSnapshot.connectionType.label} (${bestMedian}ms best median).$fastSuffix"
            }
            AutoBdixStatus.NO_BDIX_VERIFIED -> {
                val fastSuffix = if (state.networkMode == NetworkMode.FAST_MODE || state.fastModeEnabled) {
                    " Safe browser caching optimizations remain active."
                } else {
                    ""
                }
                "No verified BDIX peering detected on ${state.networkSnapshot.connectionType.label}; automatically using normal ISP browsing.$fastSuffix"
            }
            AutoBdixStatus.NORMAL_FALLBACK -> {
                if (state.networkMode == NetworkMode.NORMAL) {
                    "Normal Mode active. Standard browser networking with zero background probes."
                } else {
                    "Normal browsing fallback active on ${state.networkSnapshot.connectionType.label}. Run diagnostics to verify destinations."
                }
            }
        }

        return state.copy(
            autoBdixStatus = status,
            verifiedDestinationsCount = verifiedReports.size,
            bestMedianLatencyMs = bestMedian,
            statusSummary = summary,
        )
    }
}
