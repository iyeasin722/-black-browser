package com.example.blackbrowser.network

import com.example.blackbrowser.security.UrlValidatorAndResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

interface RouteProbeExecutor {
    suspend fun probeOnce(url: String, sampleIndex: Int): DestinationSampleResult
}

/**
 * Controlled OkHttp probe executor using Android system DNS, standard system routing,
 * and strict TLS certificate verification. Never intercepts unrelated browser traffic
 * or installs custom trust managers.
 */
class OkHttpRouteProbeExecutor : RouteProbeExecutor {

    private val client = OkHttpClient.Builder()
        .dns(Dns.SYSTEM)
        .connectionPool(ConnectionPool(5, 2, TimeUnit.MINUTES))
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .callTimeout(5, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        // Strict security: never bypass certificate validation or hostname verification.
        .build()

    override suspend fun probeOnce(url: String, sampleIndex: Int): DestinationSampleResult =
        withContext(Dispatchers.IO) {
            if (!UrlValidatorAndResolver.isHttpsUrl(url)) {
                return@withContext DestinationSampleResult(
                    sampleIndex = sampleIndex,
                    success = false,
                    failureReason = "Only HTTPS test endpoints are permitted",
                )
            }

            val timing = ProbeTimingRecorder()
            val callClient = client.newBuilder()
                .eventListener(timing)
                .build()

            executeHeadOrFallback(callClient, url, timing, sampleIndex)
        }

    private fun executeHeadOrFallback(
        callClient: OkHttpClient,
        url: String,
        timing: ProbeTimingRecorder,
        sampleIndex: Int,
    ): DestinationSampleResult {
        val headRequest = Request.Builder()
            .url(url)
            .head()
            .cacheControl(CacheControl.FORCE_NETWORK)
            .header("User-Agent", "BlackBrowser-NetworkDiagnostics/1.0")
            .build()

        return try {
            callClient.newCall(headRequest).execute().use { response ->
                if (response.code == 405 || response.code == 501) {
                    val fallbackTiming = ProbeTimingRecorder()
                    val fallbackClient = client.newBuilder().eventListener(fallbackTiming).build()
                    val getRequest = Request.Builder()
                        .url(url)
                        .get()
                        .cacheControl(CacheControl.FORCE_NETWORK)
                        .header("Range", "bytes=0-1023")
                        .header("User-Agent", "BlackBrowser-NetworkDiagnostics/1.0")
                        .build()
                    fallbackClient.newCall(getRequest).execute().use { getResp ->
                        val ok = getResp.code in 200..399
                        DestinationSampleResult(
                            sampleIndex = sampleIndex,
                            dnsTimeMs = fallbackTiming.dnsDurationMs(),
                            connectTimeMs = fallbackTiming.connectDurationMs(),
                            httpsResponseTimeMs = fallbackTiming.httpsResponseDurationMs(),
                            totalLatencyMs = fallbackTiming.totalDurationMs(),
                            httpStatusCode = getResp.code,
                            success = ok,
                            failureReason = if (ok) null else "HTTP ${getResp.code}",
                        )
                    }
                } else {
                    val ok = response.code in 200..399
                    DestinationSampleResult(
                        sampleIndex = sampleIndex,
                        dnsTimeMs = timing.dnsDurationMs(),
                        connectTimeMs = timing.connectDurationMs(),
                        httpsResponseTimeMs = timing.httpsResponseDurationMs(),
                        totalLatencyMs = timing.totalDurationMs(),
                        httpStatusCode = response.code,
                        success = ok,
                        failureReason = if (ok) null else "HTTP ${response.code}",
                    )
                }
            }
        } catch (e: IOException) {
            DestinationSampleResult(
                sampleIndex = sampleIndex,
                dnsTimeMs = timing.dnsDurationMs(),
                connectTimeMs = timing.connectDurationMs(),
                httpsResponseTimeMs = null,
                totalLatencyMs = timing.totalDurationMs(),
                httpStatusCode = null,
                success = false,
                failureReason = e.message?.take(80) ?: "Connection failed",
            )
        }
    }

    private class ProbeTimingRecorder : EventListener() {
        private val callStartNs = AtomicLong(0L)
        private val callEndNs = AtomicLong(0L)
        private val dnsStartNs = AtomicLong(0L)
        private val dnsEndNs = AtomicLong(0L)
        private val connectStartNs = AtomicLong(0L)
        private val connectEndNs = AtomicLong(0L)
        private val responseStartNs = AtomicLong(0L)
        private val responseEndNs = AtomicLong(0L)

        override fun callStart(call: Call) {
            callStartNs.compareAndSet(0L, System.nanoTime())
        }

        override fun dnsStart(call: Call, domainName: String) {
            dnsStartNs.compareAndSet(0L, System.nanoTime())
        }

        override fun dnsEnd(call: Call, domainName: String, inetAddressList: List<InetAddress>) {
            dnsEndNs.set(System.nanoTime())
        }

        override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
            connectStartNs.compareAndSet(0L, System.nanoTime())
        }

        override fun connectEnd(
            call: Call,
            inetSocketAddress: InetSocketAddress,
            proxy: Proxy,
            protocol: okhttp3.Protocol?,
        ) {
            connectEndNs.set(System.nanoTime())
        }

        override fun responseHeadersStart(call: Call) {
            responseStartNs.compareAndSet(0L, System.nanoTime())
        }

        override fun responseHeadersEnd(call: Call, response: okhttp3.Response) {
            responseEndNs.set(System.nanoTime())
        }

        override fun callEnd(call: Call) {
            callEndNs.set(System.nanoTime())
        }

        override fun callFailed(call: Call, ioe: IOException) {
            callEndNs.set(System.nanoTime())
        }

        fun dnsDurationMs(): Long? = diffMs(dnsStartNs.get(), dnsEndNs.get())
        fun connectDurationMs(): Long? = diffMs(connectStartNs.get(), connectEndNs.get())
        fun httpsResponseDurationMs(): Long? = diffMs(responseStartNs.get(), responseEndNs.get())
            ?: diffMs(callStartNs.get(), responseEndNs.get())

        fun totalDurationMs(): Long? = diffMs(callStartNs.get(), callEndNs.get())

        private fun diffMs(startNs: Long, endNs: Long): Long? {
            if (startNs <= 0L || endNs <= 0L || endNs < startNs) return null
            return TimeUnit.NANOSECONDS.toMillis(endNs - startNs).coerceAtLeast(1L)
        }
    }
}

/**
 * Multi-sample route analyzer that evaluates user-approved HTTPS destinations
 * across repeated probes and distinguishes application-level measurements from ISP routing.
 */
class BdixRouteAnalyzer(
    private val probeExecutor: RouteProbeExecutor = OkHttpRouteProbeExecutor(),
    private val probesPerDestination: Int = 3,
    private val interProbeDelayMs: Long = 100L,
    private val lowLatencyThresholdMs: Long = 80L,
) {

    suspend fun analyzeDestinations(
        destinations: List<BdixDestinationConfig>,
        networkSnapshot: NetworkSnapshot,
    ): List<DestinationDiagnosticReport> {
        val activeTargets = destinations.filter { it.enabled && it.userApproved }
        if (!networkSnapshot.isConnected || activeTargets.isEmpty()) {
            return activeTargets.map { target ->
                DestinationDiagnosticReport(
                    destination = target,
                    samples = emptyList(),
                    successfulSamples = 0,
                    totalSamples = probesPerDestination,
                    avgDnsMs = null,
                    avgConnectMs = null,
                    avgHttpsResponseMs = null,
                    medianLatencyMs = null,
                    minLatencyMs = null,
                    maxLatencyMs = null,
                    isReachable = false,
                    isVerifiedBdixCandidate = false,
                    classificationNote = if (!networkSnapshot.isConnected) {
                        "No active network connection"
                    } else {
                        "Destination disabled"
                    },
                    testedAtEpochMs = System.currentTimeMillis(),
                )
            }
        }

        val reports = mutableListOf<DestinationDiagnosticReport>()
        for (target in activeTargets) {
            reports += analyzeSingleDestination(target)
        }
        return reports
    }

    suspend fun analyzeSingleDestination(target: BdixDestinationConfig): DestinationDiagnosticReport {
        val samples = mutableListOf<DestinationSampleResult>()
        val probeCount = probesPerDestination.coerceAtLeast(2)

        for (index in 1..probeCount) {
            samples += probeExecutor.probeOnce(target.url, index)
            if (index < probeCount && interProbeDelayMs > 0) {
                delay(interProbeDelayMs)
            }
        }

        val succeeded = samples.filter { it.success }
        val latencies = succeeded.mapNotNull { it.totalLatencyMs }.sorted()
        val dnsValues = succeeded.mapNotNull { it.dnsTimeMs }
        val connectValues = succeeded.mapNotNull { it.connectTimeMs }
        val httpsValues = succeeded.mapNotNull { it.httpsResponseTimeMs }

        val medianLatency = if (latencies.isNotEmpty()) {
            latencies[latencies.size / 2]
        } else {
            null
        }
        val minLatency = latencies.firstOrNull()
        val maxLatency = latencies.lastOrNull()

        val majoritySucceeded = succeeded.size >= ((probeCount + 1) / 2)
        val isReachable = succeeded.isNotEmpty()
        val lowLatencyConsistent = medianLatency != null && medianLatency <= lowLatencyThresholdMs

        // Never classify a destination as BDIX solely by its domain name (.bd, etc.).
        // Require repeated HTTPS reachability + user approval + low application-level latency.
        val isVerifiedCandidate = target.userApproved &&
            target.enabled &&
            majoritySucceeded &&
            lowLatencyConsistent

        val note = when {
            !isReachable -> {
                val lastErr = samples.lastOrNull { !it.success }?.failureReason
                "Unreachable (${lastErr ?: "Request failed"})"
            }
            !majoritySucceeded -> {
                "Intermittent (${succeeded.size}/$probeCount probes succeeded)"
            }
            isVerifiedCandidate -> {
                "Verified reachable • ${medianLatency}ms median (${succeeded.size}/$probeCount HTTPS probes)"
            }
            else -> {
                "Reachable via standard routing • ${medianLatency}ms median (above ${lowLatencyThresholdMs}ms local threshold)"
            }
        }

        return DestinationDiagnosticReport(
            destination = target,
            samples = samples,
            successfulSamples = succeeded.size,
            totalSamples = probeCount,
            avgDnsMs = dnsValues.averageOrNull(),
            avgConnectMs = connectValues.averageOrNull(),
            avgHttpsResponseMs = httpsValues.averageOrNull(),
            medianLatencyMs = medianLatency,
            minLatencyMs = minLatency,
            maxLatencyMs = maxLatency,
            isReachable = isReachable,
            isVerifiedBdixCandidate = isVerifiedCandidate,
            classificationNote = note,
            testedAtEpochMs = System.currentTimeMillis(),
        )
    }

    private fun List<Long>.averageOrNull(): Long? {
        if (isEmpty()) return null
        return (sum().toDouble() / size).toLong().coerceAtLeast(1L)
    }
}
