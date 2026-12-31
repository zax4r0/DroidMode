package dev.zax4r0.droidmode.features.smartnet

import android.net.Network
import android.telephony.SignalStrength
import java.net.HttpURLConnection
import kotlin.math.roundToInt

/**
 * Pure scoring facade and snapshot models for Smart Network quality evaluation.
 * Signal extraction lives in [NetworkSignalExtractor] and switching policy lives in
 * [NetworkSwitchingPolicy] while preserving a single public API surface.
 */
object NetworkQualityScorer {

    private const val EMA_ALPHA = 0.35

    enum class Action5g4g {
        HOLD,
        DOWNGRADE_TO_4G,
        PROBE_5G_RECOVERY
    }

    enum class ActionWifiData {
        HOLD,
        SWITCH_TO_MOBILE_DATA,
        PROBE_WIFI_RECOVERY
    }

    enum class PostSwitchVerdict {
        CONFIRM_SWITCH,
        CONFIRM_AND_QUARANTINE_PREVIOUS_SIM,
        ROLLBACK_AND_QUARANTINE_NEW_SIM,
        QUARANTINE_BOTH_AND_HOLD
    }

    data class CarrierAggregationInfo(
        val isCarrierAggregated: Boolean,
        val componentCarrierCount: Int,
        val totalBandwidthMhz: Int?,
        val ratDisplayLabel: String
    )

    data class SimQualitySnapshot(
        val subId: Int,
        val slotIndex: Int,
        val displayName: String,
        val isDefaultData: Boolean,
        val ratLabel: String,          // e.g. "5G+ (2CC • 120MHz)", "4G+ (3CC • 50MHz)", "5G NR", "4G LTE"
        val is5gActive: Boolean,
        val isCarrierAggregated: Boolean = false,
        val componentCarrierCount: Int = 1,
        val totalBandwidthMhz: Int? = null,
        val rsrpDbm: Int?,             // e.g. -88 dBm
        val rsrqDb: Int?,              // e.g. -9 dB
        val sinrDb: Int?,              // e.g. +14 dB
        val signalLevel: Int,          // 0..4
        val latencyMs: Int?,           // null if not probed, -1 if timeout/captive portal
        val hasInternet: Boolean = true,
        val isQuarantined: Boolean = false,
        val rawScore: Int,             // 0..100
        val emaScore: Int,             // 0..100 smoothed
        val grade: String              // "Excellent", "Good", "Fair", "Congested", "Poor", "No Internet"
    )

    data class WifiQualitySnapshot(
        val isConnected: Boolean,
        val rssiDbm: Int,              // e.g. -62 dBm
        val linkSpeedMbps: Int,        // e.g. 433 Mbps
        val isValidated: Boolean,
        val latencyMs: Int?,
        val rawScore: Int,
        val emaScore: Int,
        val grade: String
    )

    data class ExtractedRfMetrics(
        val rsrpDbm: Int?,
        val rsrqDb: Int?,
        val sinrDb: Int?,
        val level: Int,
        val isNrSignal: Boolean
    )

    /**
     * Strictly verifies that the HTTP probe returned genuine 204 No Content.
     * Carrier recharge captive portals on expired data packs return 200 OK (HTML) or 302/307 Redirect.
     */
    fun isGenuineHttp204Response(responseCode: Int): Boolean =
        responseCode == HttpURLConnection.HTTP_NO_CONTENT

    /**
     * Parses Carrier Aggregation (CA) status, Component Carrier count (1CC..5CC), and total
     * aggregated bandwidth in MHz from Android display overrides and service-state bandwidths.
     */
    fun parseCarrierAggregation(
        is5g: Boolean,
        isLteCaOverride: Boolean,
        isNrAdvancedOverride: Boolean,
        cellBandwidthsKhz: IntArray?,
        serviceStateCaReflection: Boolean = false
    ): CarrierAggregationInfo = NetworkSignalExtractor.parseCarrierAggregation(
        is5g = is5g,
        isLteCaOverride = isLteCaOverride,
        isNrAdvancedOverride = isNrAdvancedOverride,
        cellBandwidthsKhz = cellBandwidthsKhz,
        serviceStateCaReflection = serviceStateCaReflection
    )

    /**
     * Computes the composite RF & Link Health score [0..100] for a cellular connection.
     * Weights: SINR (45%), RSRQ (35%), RSRP (20%), with CA/bandwidth and probe RTT adjustments.
     */
    fun computeCellularRawScore(
        rsrpDbm: Int?,
        rsrqDb: Int?,
        sinrDb: Int?,
        fallbackLevel: Int,
        is5g: Boolean,
        isValidated: Boolean,
        latencyMs: Int?,
        consecutiveProbeFailures: Int = 0,
        isCarrierAggregated: Boolean = false,
        totalBandwidthMhz: Int? = null
    ): Int {
        // Hard-cap if data pack is expired / internet probe failed consecutively
        if (consecutiveProbeFailures >= 2) {
            return 12
        }

        val rsrpNorm = rsrpDbm?.let { normalizeLinear(it.toDouble(), -120.0, -75.0) }
            ?: normalizeLinear(fallbackLevel.toDouble(), 0.0, 4.0)

        val rsrqNorm = rsrqDb?.let { normalizeLinear(it.toDouble(), -19.0, -6.0) }
            ?: rsrpNorm

        val sinrNorm = sinrDb?.let { normalizeLinear(it.toDouble(), -5.0, 20.0) }
            ?: ((rsrpNorm * 0.6) + (rsrqNorm * 0.4))

        var composite = (0.45 * sinrNorm) + (0.35 * rsrqNorm) + (0.20 * rsrpNorm)

        // Small capacity bonus for clean 5G NR when SINR & RSRQ are genuinely healthy
        if (is5g && (sinrDb == null || sinrDb >= 6) && (rsrqDb == null || rsrqDb >= -12)) {
            composite += 4.0
        }

        // Carrier Aggregation (4G+ / 5G+) & Total Channel Bandwidth (Shannon capacity) modifier
        if (sinrDb == null || sinrDb >= 2) {
            if (isCarrierAggregated) {
                composite += when {
                    totalBandwidthMhz != null && totalBandwidthMhz >= 50 -> 8.0
                    totalBandwidthMhz != null && totalBandwidthMhz >= 30 -> 6.0
                    else -> 5.0
                }
            } else if (totalBandwidthMhz != null) {
                when {
                    totalBandwidthMhz <= 5 -> composite -= 4.0   // Narrow 5MHz channel saturates easily
                    totalBandwidthMhz >= 40 -> composite += 4.0  // Wideband single carrier (e.g. n78 40-100MHz)
                }
            }
        }

        // Link validation & micro-probe RTT modifier
        if (!isValidated) {
            composite -= 20.0
        }
        if (latencyMs != null) {
            when {
                latencyMs < 0 -> composite -= 22.0       // Probe timeout / captive portal redirect
                latencyMs <= 75 -> composite += 6.0      // Snappy low-latency bearer
                latencyMs in 450..800 -> composite -= 16.0
                latencyMs > 800 -> composite -= 25.0
            }
        }

        return composite.roundToInt().coerceIn(0, 100)
    }

    /** Computes the composite Wi-Fi quality score [0..100]. */
    fun computeWifiRawScore(
        rssiDbm: Int,
        linkSpeedMbps: Int,
        isValidated: Boolean,
        latencyMs: Int?
    ): Int {
        val rssiNorm = normalizeLinear(rssiDbm.toDouble(), -90.0, -55.0)
        val speedNorm = normalizeLinear(linkSpeedMbps.toDouble(), 1.0, 150.0)

        val linkHealthNorm = when {
            !isValidated && (latencyMs == null || latencyMs < 0) -> 0.0
            !isValidated -> 20.0
            latencyMs == null -> 85.0
            latencyMs < 0 -> 5.0
            latencyMs <= 60 -> 100.0
            latencyMs <= 180 -> 80.0
            latencyMs <= 450 -> 45.0
            else -> 10.0
        }

        var composite = (0.45 * rssiNorm) + (0.25 * speedNorm) + (0.30 * linkHealthNorm)

        // Dead backhaul cap: if Wi-Fi has no internet validation and probe failed, cap below failover threshold
        if (!isValidated && latencyMs != null && latencyMs < 0) {
            composite = composite.coerceAtMost(32.0)
        }

        return composite.roundToInt().coerceIn(0, 100)
    }

    fun computeEmaScore(
        previousEma: Int?,
        currentRaw: Int,
        alpha: Double = EMA_ALPHA
    ): Int {
        if (previousEma == null) return currentRaw.coerceIn(0, 100)
        val smoothed = (alpha * currentRaw) + ((1.0 - alpha) * previousEma)
        return smoothed.roundToInt().coerceIn(0, 100)
    }

    fun scoreToGrade(score: Int, hasInternet: Boolean = true, isQuarantined: Boolean = false): String = when {
        !hasInternet -> "No Internet"
        isQuarantined -> "Pack Expired"
        score >= 80 -> "Excellent"
        score >= 62 -> "Good"
        score >= 42 -> "Fair"
        score >= 25 -> "Congested"
        else -> "Poor"
    }

    /** Pure decision function for Smart 5G <-> 4G switching. */
    fun evaluate5g4gAction(
        isCurrently5g: Boolean,
        lockedTo4gByEngine: Boolean,
        emaScore: Int,
        sinrDb: Int?,
        rsrpDbm: Int?,
        consecutivePoor5gSamples: Int,
        inVoiceCall: Boolean,
        nowMs: Long,
        next5gProbeEligibleMs: Long,
        preset: SmartNetworkController.SensitivityPreset
    ): Action5g4g = NetworkSwitchingPolicy.evaluate5g4gAction(
        isCurrently5g, lockedTo4gByEngine, emaScore, sinrDb, rsrpDbm,
        consecutivePoor5gSamples, inVoiceCall, nowMs, next5gProbeEligibleMs, preset
    )

    /**
     * Pure decision function for Smart Dual-SIM default data switching with hysteresis,
     * debounce, call-safety, cooldown, and expired-data-pack quarantine check.
     */
    fun shouldSwitchDataSim(
        currentSimScore: Int,
        candidateSimScore: Int,
        consecutiveCandidateBetterSamples: Int,
        inVoiceCall: Boolean,
        nowMs: Long,
        lastSimSwitchMs: Long,
        preset: SmartNetworkController.SensitivityPreset,
        candidateQuarantineUntilMs: Long = 0L
    ): Boolean = NetworkSwitchingPolicy.shouldSwitchDataSim(
        currentSimScore, candidateSimScore, consecutiveCandidateBetterSamples,
        inVoiceCall, nowMs, lastSimSwitchMs, preset, candidateQuarantineUntilMs
    )

    /** Evaluates the rollback/quarantine verdict after switching default mobile data SIM. */
    fun evaluatePostSwitchVerification(
        previousSimHadInternet: Boolean,
        newSimHasInternet: Boolean
    ): PostSwitchVerdict = NetworkSwitchingPolicy.evaluatePostSwitchVerification(
        previousSimHadInternet, newSimHasInternet
    )

    /** Pure decision function for Smart Wi-Fi <-> Mobile Data switching. */
    fun evaluateWifiDataAction(
        isWifiConnected: Boolean,
        switchedToMobileByEngine: Boolean,
        wifiEmaScore: Int,
        bestSimEmaScore: Int,
        consecutivePoorWifiSamples: Int,
        inVoiceCall: Boolean,
        nowMs: Long,
        nextWifiProbeEligibleMs: Long,
        preset: SmartNetworkController.SensitivityPreset
    ): ActionWifiData = NetworkSwitchingPolicy.evaluateWifiDataAction(
        isWifiConnected, switchedToMobileByEngine, wifiEmaScore, bestSimEmaScore,
        consecutivePoorWifiSamples, inVoiceCall, nowMs, nextWifiProbeEligibleMs, preset
    )

    /** Extracts NR (5G) or LTE (4G) RF metrics from Android's [SignalStrength]. */
    fun extractSignalMetrics(signalStrength: SignalStrength?, is5gDisplay: Boolean): ExtractedRfMetrics =
        NetworkSignalExtractor.extractSignalMetrics(signalStrength, is5gDisplay)

    /** Returns RTT in ms only when genuine HTTP 204 No Content is received, or -1 otherwise. */
    fun measureHttp204LatencyMs(network: Network?, timeoutMs: Int = 1500): Int =
        NetworkSignalExtractor.measureHttp204LatencyMs(network, timeoutMs)

    private fun normalizeLinear(value: Double, min: Double, max: Double): Double {
        if (max <= min) return 50.0
        val clamped = value.coerceIn(min, max)
        return ((clamped - min) / (max - min)) * 100.0
    }
}
