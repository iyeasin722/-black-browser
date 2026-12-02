package com.example.blackbrowser.network

enum class NetworkMode(val label: String, val description: String) {
    AUTO_BDIX(
        label = "Auto BDIX",
        description = "Assesses verified local test destinations and falls back to normal routing when unverified.",
    ),
    FAST_MODE(
        label = "Fast Mode",
        description = "Applies safe browser-side HTTP caching, connection reuse, and background noise reduction.",
    ),
    NORMAL(
        label = "Normal Mode",
        description = "Standard browsing behavior with default system networking and no background probes.",
    ),
}

enum class ConnectionType(val label: String) {
    WIFI("Wi-Fi"),
    CELLULAR("Mobile Data"),
    ETHERNET("Ethernet"),
    VPN("VPN"),
    OTHER("Other Network"),
    OFFLINE("Offline"),
}

enum class AutoBdixStatus(val label: String) {
    NORMAL_FALLBACK("Normal Browsing Fallback"),
    TESTING("Analyzing Routes..."),
    BDIX_REACHABLE_VERIFIED("Verified Local Destinations Reachable"),
    NO_BDIX_VERIFIED("No Verified BDIX Evidence"),
    OFFLINE("No Internet Connection"),
}

enum class IspCompatibilityHint(val label: String) {
    UNKNOWN("Auto / Not Specified"),
    BDIX_FRIENDLY("ISP Supports BDIX Peering (User Note)"),
    STANDARD_ISP("Standard ISP Routing (User Note)"),
}

data class BdixDestinationConfig(
    val id: String,
    val name: String,
    val url: String,
    val host: String,
    val category: String,
    val enabled: Boolean = true,
    val userApproved: Boolean = true,
    val isBuiltIn: Boolean = false,
)

data class DestinationSampleResult(
    val sampleIndex: Int,
    val dnsTimeMs: Long? = null,
    val connectTimeMs: Long? = null,
    val httpsResponseTimeMs: Long? = null,
    val totalLatencyMs: Long? = null,
    val httpStatusCode: Int? = null,
    val success: Boolean = false,
    val failureReason: String? = null,
)

data class DestinationDiagnosticReport(
    val destination: BdixDestinationConfig,
    val samples: List<DestinationSampleResult>,
    val successfulSamples: Int,
    val totalSamples: Int,
    val avgDnsMs: Long?,
    val avgConnectMs: Long?,
    val avgHttpsResponseMs: Long?,
    val medianLatencyMs: Long?,
    val minLatencyMs: Long?,
    val maxLatencyMs: Long?,
    val isReachable: Boolean,
    val isVerifiedBdixCandidate: Boolean,
    val classificationNote: String,
    val testedAtEpochMs: Long,
)

data class NetworkSnapshot(
    val connectionType: ConnectionType = ConnectionType.OFFLINE,
    val isConnected: Boolean = false,
    val isValidated: Boolean = false,
    val isMetered: Boolean = false,
    val networkSignature: String = "none",
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
)

data class BlackNetworkUiState(
    val networkMode: NetworkMode = NetworkMode.AUTO_BDIX,
    val fastModeEnabled: Boolean = false,
    val networkSnapshot: NetworkSnapshot = NetworkSnapshot(),
    val userIspName: String = "",
    val ispCompatibilityHint: IspCompatibilityHint = IspCompatibilityHint.UNKNOWN,
    val autoBdixStatus: AutoBdixStatus = AutoBdixStatus.NORMAL_FALLBACK,
    val isRunningDiagnostics: Boolean = false,
    val destinations: List<BdixDestinationConfig> = emptyList(),
    val reports: List<DestinationDiagnosticReport> = emptyList(),
    val verifiedDestinationsCount: Int = 0,
    val bestMedianLatencyMs: Long? = null,
    val lastDiagnosticEpochMs: Long? = null,
    val statusSummary: String = "Waiting for network assessment. Normal browsing remains active.",
    val measurementDisclaimer: String =
        "Application-level DNS, TCP/TLS, and HTTPS timing only. Actual packet routing and BDIX peering are controlled by your ISP.",
)

object DefaultBdixDestinations {
    val presets: List<BdixDestinationConfig> = listOf(
        BdixDestinationConfig(
            id = "preset_bdix_net",
            name = "BDIX Exchange Portal",
            url = "https://www.bdix.net/",
            host = "www.bdix.net",
            category = "IX Reference",
            enabled = true,
            userApproved = true,
            isBuiltIn = true,
        ),
        BdixDestinationConfig(
            id = "preset_xeonbd_mirror",
            name = "Dhaka Mirror (XeonBD)",
            url = "https://mirror.xeonbd.com/",
            host = "mirror.xeonbd.com",
            category = "Local Mirror",
            enabled = true,
            userApproved = true,
            isBuiltIn = true,
        ),
        BdixDestinationConfig(
            id = "preset_buet_bdren",
            name = "BdREN Academic Network",
            url = "https://www.bdren.net.bd/",
            host = "www.bdren.net.bd",
            category = "Academic IX",
            enabled = true,
            userApproved = true,
            isBuiltIn = true,
        ),
        BdixDestinationConfig(
            id = "preset_dhakacom",
            name = "DhakaCom Peering Check",
            url = "https://www.dhakacom.com/",
            host = "www.dhakacom.com",
            category = "ISP Portal",
            enabled = false,
            userApproved = false,
            isBuiltIn = true,
        ),
    )
}
