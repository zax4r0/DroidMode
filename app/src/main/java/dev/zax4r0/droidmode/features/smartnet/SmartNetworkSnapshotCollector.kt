package dev.zax4r0.droidmode.features.smartnet

import android.content.Context
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.telephony.TelephonyManager
import dev.zax4r0.droidmode.features.network.NetworkModeController
import java.util.concurrent.ConcurrentHashMap

/**
 * Collects per-SIM and Wi-Fi quality snapshots with EMA smoothing, cached HTTP 204 micro-probes,
 * and dead-data-pack quarantine tracking for [SmartNetworkSwitcher].
 */
internal class SmartNetworkSnapshotCollector(
    private val context: Context,
    private val listeners: SmartNetworkTelephonyListeners,
    private val isScreenOn: () -> Boolean
) {
    private val simEmaScores = ConcurrentHashMap<Int, Int>()
    private val simLatencyCache = ConcurrentHashMap<Int, Pair<Long, Int>>() // subId -> (timestampMs, rttMs)
    private val simProbeFailuresMap = ConcurrentHashMap<Int, Int>()         // subId -> consecutive HTTP 204 failures
    private val simQuarantineUntilMsMap = ConcurrentHashMap<Int, Long>()    // subId -> quarantine expiry timestamp

    private var wifiEmaScore: Int? = null
    private var wifiLatencyCache: Pair<Long, Int>? = null

    fun clearWifiEma() {
        wifiEmaScore = null
    }

    fun quarantineUntilMs(subId: Int): Long = simQuarantineUntilMsMap[subId] ?: 0L

    fun markQuarantined(subId: Int, untilMs: Long) {
        simQuarantineUntilMsMap[subId] = untilMs
        simProbeFailuresMap[subId] = 2
    }

    fun markProbeSuccess(subId: Int, verifyTimeMs: Long, rttMs: Int) {
        simProbeFailuresMap[subId] = 0
        simLatencyCache[subId] = Pair(verifyTimeMs, rttMs)
    }

    suspend fun collectSimSnapshots(
        baseTm: TelephonyManager?,
        activeSims: List<NetworkModeController.SimInfo>,
        activeNetwork: Network?,
        isWifiActive: Boolean,
        isActiveNetworkValidated: Boolean,
        nowMs: Long
    ): LinkedHashMap<Int, NetworkQualityScorer.SimQualitySnapshot> {
        val simSnapshots = LinkedHashMap<Int, NetworkQualityScorer.SimQualitySnapshot>()
        val screenOn = isScreenOn()

        for (sim in activeSims) {
            val subTm = baseTm?.createForSubscriptionId(sim.subId)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && listeners.latestSignalMap[sim.subId] == null) {
                subTm?.signalStrength?.let { listeners.latestSignalMap[sim.subId] = it }
            }
            val sig = listeners.latestSignalMap[sim.subId]
            val is5gDisplay = listeners.latest5gDisplayMap[sim.subId]
                ?: (sim.currentMode == NetworkModeController.NetworkMode.MODE_NR_ONLY)
            val rf = NetworkQualityScorer.extractSignalMetrics(sig, is5gDisplay)
            val is5g = rf.isNrSignal || sim.currentMode == NetworkModeController.NetworkMode.MODE_NR_ONLY

            val latencyMs = resolveSimLatencyMs(
                sim = sim,
                activeNetwork = activeNetwork,
                isWifiActive = isWifiActive,
                isActiveNetworkValidated = isActiveNetworkValidated,
                screenOn = screenOn,
                nowMs = nowMs
            )

            val probeFailures = simProbeFailuresMap[sim.subId] ?: 0
            val isQuarantined = nowMs < (simQuarantineUntilMsMap[sim.subId] ?: 0L)
            val hasInternet = probeFailures < 2 && !isQuarantined

            val caInfo = NetworkQualityScorer.parseCarrierAggregation(
                is5g = is5g,
                isLteCaOverride = listeners.latestLteCaOverrideMap[sim.subId] == true,
                isNrAdvancedOverride = listeners.latestNrAdvancedOverrideMap[sim.subId] == true,
                cellBandwidthsKhz = listeners.latestBandwidthsKhzMap[sim.subId],
                serviceStateCaReflection = listeners.latestServiceStateCaMap[sim.subId] == true
            )

            val rawScore = NetworkQualityScorer.computeCellularRawScore(
                rsrpDbm = rf.rsrpDbm,
                rsrqDb = rf.rsrqDb,
                sinrDb = rf.sinrDb,
                fallbackLevel = rf.level,
                is5g = is5g,
                isValidated = if (sim.isDefaultData && !isWifiActive) isActiveNetworkValidated else true,
                latencyMs = latencyMs,
                consecutiveProbeFailures = if (isQuarantined) 2 else probeFailures,
                isCarrierAggregated = caInfo.isCarrierAggregated,
                totalBandwidthMhz = caInfo.totalBandwidthMhz
            )

            // Bypass slow EMA decay when internet is dead so failover fires promptly.
            val ema = if (!hasInternet) {
                rawScore
            } else {
                NetworkQualityScorer.computeEmaScore(simEmaScores[sim.subId], rawScore)
            }
            simEmaScores[sim.subId] = ema

            val ratLabel = if (is5g || sim.currentMode == NetworkModeController.NetworkMode.MODE_LTE_ONLY || rf.rsrpDbm != null) {
                caInfo.ratDisplayLabel
            } else {
                sim.currentMode.shortName
            }

            simSnapshots[sim.subId] = NetworkQualityScorer.SimQualitySnapshot(
                subId = sim.subId,
                slotIndex = sim.slotIndex,
                displayName = sim.displayName,
                isDefaultData = sim.isDefaultData,
                ratLabel = ratLabel,
                is5gActive = is5g,
                isCarrierAggregated = caInfo.isCarrierAggregated,
                componentCarrierCount = caInfo.componentCarrierCount,
                totalBandwidthMhz = caInfo.totalBandwidthMhz,
                rsrpDbm = rf.rsrpDbm,
                rsrqDb = rf.rsrqDb,
                sinrDb = rf.sinrDb,
                signalLevel = rf.level,
                latencyMs = latencyMs,
                hasInternet = hasInternet,
                isQuarantined = isQuarantined,
                rawScore = rawScore,
                emaScore = ema,
                grade = NetworkQualityScorer.scoreToGrade(ema, hasInternet = hasInternet, isQuarantined = isQuarantined)
            )
        }
        return simSnapshots
    }

    private suspend fun resolveSimLatencyMs(
        sim: NetworkModeController.SimInfo,
        activeNetwork: Network?,
        isWifiActive: Boolean,
        isActiveNetworkValidated: Boolean,
        screenOn: Boolean,
        nowMs: Long
    ): Int? {
        // Lightweight HTTP 204 heartbeat detects expired data packs even on 5-bar 5G.
        if (sim.isDefaultData && !isWifiActive && screenOn && !SuiteNetworkBridge.shouldPauseProbes()) {
            val cached = simLatencyCache[sim.subId]
            val cacheTtl = if ((simProbeFailuresMap[sim.subId] ?: 0) > 0 || !isActiveNetworkValidated) {
                10_000L
            } else {
                SmartNetworkProbes.PROBE_CACHE_TTL_MS
            }
            if (cached != null && nowMs - cached.first < cacheTtl) {
                return cached.second
            }
            val measured = SmartNetworkProbes.probeWithSingleRetry(activeNetwork)
            simLatencyCache[sim.subId] = Pair(nowMs, measured)
            if (measured < 0) {
                simProbeFailuresMap[sim.subId] = (simProbeFailuresMap[sim.subId] ?: 0) + 1
            } else {
                simProbeFailuresMap[sim.subId] = 0
                simQuarantineUntilMsMap.remove(sim.subId)
            }
            return measured
        }
        return simLatencyCache[sim.subId]
            ?.takeIf { nowMs - it.first < SmartNetworkProbes.PROBE_CACHE_TTL_MS }
            ?.second
    }

    fun evaluateWifiSnapshot(
        activeNetwork: Network?,
        caps: NetworkCapabilities?,
        isValidated: Boolean,
        nowMs: Long
    ): NetworkQualityScorer.WifiQualitySnapshot {
        val wm = context.applicationContext.getSystemService(WifiManager::class.java)
        val transportInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            caps?.transportInfo as? WifiInfo
        } else {
            null
        }
        // Fallback for API 26–28 where NetworkCapabilities.transportInfo is unavailable.
        @Suppress("DEPRECATION")
        val wifiInfo = transportInfo ?: wm?.connectionInfo
        val rssi = wifiInfo?.rssi?.takeIf { it in -120..-20 } ?: -70
        val linkSpeed = wifiInfo?.linkSpeed?.coerceAtLeast(1) ?: 72

        val prelimScore = NetworkQualityScorer.computeWifiRawScore(rssi, linkSpeed, isValidated, null)
        val latencyMs = if (isScreenOn() && !SuiteNetworkBridge.shouldPauseProbes() && (prelimScore < 55 || !isValidated)) {
            val cached = wifiLatencyCache
            if (cached != null && nowMs - cached.first < SmartNetworkProbes.PROBE_CACHE_TTL_MS) {
                cached.second
            } else {
                val measured = NetworkQualityScorer.measureHttp204LatencyMs(activeNetwork)
                wifiLatencyCache = Pair(nowMs, measured)
                measured
            }
        } else {
            wifiLatencyCache?.takeIf { nowMs - it.first < SmartNetworkProbes.PROBE_CACHE_TTL_MS }?.second
        }

        val raw = NetworkQualityScorer.computeWifiRawScore(rssi, linkSpeed, isValidated, latencyMs)
        val ema = NetworkQualityScorer.computeEmaScore(wifiEmaScore, raw)
        wifiEmaScore = ema

        return NetworkQualityScorer.WifiQualitySnapshot(
            isConnected = true,
            rssiDbm = rssi,
            linkSpeedMbps = linkSpeed,
            isValidated = isValidated,
            latencyMs = latencyMs,
            rawScore = raw,
            emaScore = ema,
            grade = NetworkQualityScorer.scoreToGrade(ema)
        )
    }
}
