package dev.zax4r0.droidmode.features.smartnet

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.telephony.TelephonyManager
import dev.zax4r0.droidmode.features.network.NetworkModeController
import dev.zax4r0.droidmode.utils.ShizukuHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import java.util.concurrent.ConcurrentHashMap

/**
 * Stateful decision engine for Smart Network switching (Wi-Fi/Data, 5G/4G, and Dual-SIM failover).
 * Runs inside [SmartNetworkService]'s coroutine scope using passive RF caches from [listeners].
 */
internal class SmartNetworkSwitcher(
    private val context: Context,
    listeners: SmartNetworkTelephonyListeners,
    serviceScope: CoroutineScope,
    private val mainHandler: Handler,
    isScreenOn: () -> Boolean,
    private val isInVoiceCall: () -> Boolean,
    private val onStatusUpdate: (String) -> Unit
) {
    private val snapshotCollector = SmartNetworkSnapshotCollector(context, listeners, isScreenOn)
    private val wifiFailover = SmartNetworkWifiFailover(context, serviceScope, snapshotCollector, isInVoiceCall)

    private val consecutivePoor5gMap = ConcurrentHashMap<Int, Int>()
    private val lockedTo4gByEngineMap = ConcurrentHashMap<Int, Boolean>()
    private val next5gProbeEligibleMsMap = ConcurrentHashMap<Int, Long>()
    private val backoffStep5gMap = ConcurrentHashMap<Int, Int>()

    private var consecutiveCandidateBetterCount = 0
    private var lastCandidateSubId = -1
    private var lastSimSwitchMs = 0L
    private var isVerifyingSimSwitch = false

    suspend fun evaluateAllNetworks() {
        if (isVerifyingSimSwitch) return
        val nowMs = System.currentTimeMillis()
        val preset = SmartNetworkController.sensitivityPreset.value
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val baseTm = context.getSystemService(TelephonyManager::class.java)

        val activeNetwork = cm?.activeNetwork
        val activeCaps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val isWifiActive = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val isActiveNetworkValidated =
            activeCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true

        val wifiSnap = if (isWifiActive) {
            snapshotCollector.evaluateWifiSnapshot(activeNetwork, activeCaps, isActiveNetworkValidated, nowMs)
        } else {
            snapshotCollector.clearWifiEma()
            null
        }

        val activeSims = NetworkModeController.sims.value.filter { it.isActive && it.slotIndex >= 0 }
        val simSnapshots = snapshotCollector.collectSimSnapshots(
            baseTm = baseTm,
            activeSims = activeSims,
            activeNetwork = activeNetwork,
            isWifiActive = isWifiActive,
            isActiveNetworkValidated = isActiveNetworkValidated,
            nowMs = nowMs
        )

        val bestSimSnap = simSnapshots.values
            .filter { !it.isQuarantined }
            .maxByOrNull { it.emaScore } ?: simSnapshots.values.maxByOrNull { it.emaScore }
        val defaultSimSnap = simSnapshots.values.firstOrNull { it.isDefaultData } ?: bestSimSnap

        wifiFailover.handleWifiDataSwitching(isWifiActive, wifiSnap, bestSimSnap, nowMs, preset)

        // Pause cellular switching on healthy Wi-Fi to save battery & avoid unnecessary modem resets.
        if (isWifiActive && (wifiSnap == null || wifiSnap.emaScore >= preset.wifiStayThreshold)) {
            val status = "Wi-Fi Active (${wifiSnap?.emaScore ?: 90}/100 • ${wifiSnap?.grade ?: "Good"}) • Cellular Standby"
            SmartNetworkController.updateSnapshots(wifiSnap, simSnapshots, status)
            onStatusUpdate(status)
            return
        }

        if (!ShizukuHelper.hasPorterPermission()) {
            val status = "Waiting for Porter / Shizuku permission"
            SmartNetworkController.updateSnapshots(wifiSnap, simSnapshots, status)
            onStatusUpdate(status)
            return
        }

        handle5g4gSwitching(activeSims, defaultSimSnap, nowMs, preset)

        if (handleDualSimSwitching(activeSims, simSnapshots, defaultSimSnap, nowMs, preset)) {
            return
        }

        val statusSummary = if (defaultSimSnap != null) {
            "Active: ${defaultSimSnap.displayName} (${defaultSimSnap.ratLabel} • Score ${defaultSimSnap.emaScore}/100 ${defaultSimSnap.grade})"
        } else {
            "Monitoring active networks..."
        }
        SmartNetworkController.updateSnapshots(wifiSnap, simSnapshots, statusSummary)
        onStatusUpdate(statusSummary)
        SmartNetworkController.refreshTile(context)
    }

    private suspend fun handle5g4gSwitching(
        activeSims: List<NetworkModeController.SimInfo>,
        defaultSimSnap: NetworkQualityScorer.SimQualitySnapshot?,
        nowMs: Long,
        preset: SmartNetworkController.SensitivityPreset
    ) {
        if (SuiteNetworkBridge.shouldPauseSwitching()) {
            return
        }
        // Only downgrade 5G->4G for RF degradation, never for an expired data pack on clean 5G.
        if (!SmartNetworkController.auto5g4gEnabled.value || defaultSimSnap == null || !defaultSimSnap.hasInternet) {
            return
        }
        val targetSimInfo = activeSims.firstOrNull { it.subId == defaultSimSnap.subId } ?: return
        val subId = defaultSimSnap.subId
        val poorCount = if (defaultSimSnap.is5gActive && defaultSimSnap.emaScore < preset.poor5gScoreThreshold) {
            (consecutivePoor5gMap[subId] ?: 0) + 1
        } else {
            0
        }
        consecutivePoor5gMap[subId] = poorCount

        val action5g4g = NetworkQualityScorer.evaluate5g4gAction(
            isCurrently5g = defaultSimSnap.is5gActive,
            lockedTo4gByEngine = lockedTo4gByEngineMap[subId] == true,
            emaScore = defaultSimSnap.emaScore,
            sinrDb = defaultSimSnap.sinrDb,
            rsrpDbm = defaultSimSnap.rsrpDbm,
            consecutivePoor5gSamples = poorCount,
            inVoiceCall = isInVoiceCall(),
            nowMs = nowMs,
            next5gProbeEligibleMs = next5gProbeEligibleMsMap[subId] ?: 0L,
            preset = preset
        )

        when (action5g4g) {
            NetworkQualityScorer.Action5g4g.DOWNGRADE_TO_4G -> {
                consecutivePoor5gMap[subId] = 0
                lockedTo4gByEngineMap[subId] = true
                val step = backoffStep5gMap[subId] ?: 0
                val backoffMs = NR_RECOVERY_BASE_BACKOFF_MS * (1L shl step.coerceAtMost(3))
                next5gProbeEligibleMsMap[subId] = nowMs + backoffMs
                backoffStep5gMap[subId] = (step + 1).coerceAtMost(3)
                NetworkModeController.setModeForSim(context, targetSimInfo, NetworkModeController.NetworkMode.MODE_LTE_ONLY)
                SmartNetworkController.recordAction(
                    "Locked ${targetSimInfo.displayName} to 4G Only (5G score ${defaultSimSnap.emaScore}/100, SINR ${defaultSimSnap.sinrDb ?: "?"}dB)"
                )
            }
            NetworkQualityScorer.Action5g4g.PROBE_5G_RECOVERY -> {
                lockedTo4gByEngineMap[subId] = false
                NetworkModeController.setModeForSim(context, targetSimInfo, NetworkModeController.NetworkMode.MODE_5G_PREF)
                SmartNetworkController.recordAction(
                    "Restored ${targetSimInfo.displayName} to 5G Auto (4G score ${defaultSimSnap.emaScore}/100 healthy)"
                )
            }
            NetworkQualityScorer.Action5g4g.HOLD -> Unit
        }
    }

    private suspend fun handleDualSimSwitching(
        activeSims: List<NetworkModeController.SimInfo>,
        simSnapshots: Map<Int, NetworkQualityScorer.SimQualitySnapshot>,
        defaultSimSnap: NetworkQualityScorer.SimQualitySnapshot?,
        nowMs: Long,
        preset: SmartNetworkController.SensitivityPreset
    ): Boolean {
        if (SuiteNetworkBridge.shouldPauseSwitching()) {
            return false
        }
        if (!SmartNetworkController.autoSimSwitchEnabled.value || activeSims.size < 2 || defaultSimSnap == null) {
            return false
        }
        val candidateSnap = simSnapshots.values
            .filter { it.subId != defaultSimSnap.subId }
            .maxByOrNull { it.emaScore } ?: return false
        val candidateQuarantineUntil = snapshotCollector.quarantineUntilMs(candidateSnap.subId)

        // Fast-track switch away from an expired data pack without waiting 3 debounce ticks.
        if (!defaultSimSnap.hasInternet && nowMs >= candidateQuarantineUntil) {
            consecutiveCandidateBetterCount = preset.simSamplesRequired
        } else if (candidateSnap.emaScore >= defaultSimSnap.emaScore + preset.simHysteresisDelta) {
            if (lastCandidateSubId == candidateSnap.subId) {
                consecutiveCandidateBetterCount++
            } else {
                lastCandidateSubId = candidateSnap.subId
                consecutiveCandidateBetterCount = 1
            }
        } else {
            consecutiveCandidateBetterCount = 0
        }

        val shouldSwitch = NetworkQualityScorer.shouldSwitchDataSim(
            currentSimScore = defaultSimSnap.emaScore,
            candidateSimScore = candidateSnap.emaScore,
            consecutiveCandidateBetterSamples = consecutiveCandidateBetterCount,
            inVoiceCall = isInVoiceCall(),
            nowMs = nowMs,
            lastSimSwitchMs = lastSimSwitchMs,
            preset = preset,
            candidateQuarantineUntilMs = candidateQuarantineUntil
        )
        if (!shouldSwitch) return false

        consecutiveCandidateBetterCount = 0
        performVerifiedSimSwitch(defaultSimSnap, candidateSnap, nowMs)
        return true
    }

    private suspend fun performVerifiedSimSwitch(
        previousSimSnap: NetworkQualityScorer.SimQualitySnapshot,
        candidateSnap: NetworkQualityScorer.SimQualitySnapshot,
        nowMs: Long
    ) {
        isVerifyingSimSwitch = true
        try {
            val preProbeResult = SmartNetworkProbes.tryPreSwitchProbeOnCandidate(
                context,
                mainHandler,
                candidateSnap.subId
            )
            if (preProbeResult == PreProbeStatus.CONFIRMED_NO_INTERNET) {
                snapshotCollector.markQuarantined(candidateSnap.subId, nowMs + SIM_NO_DATA_QUARANTINE_MS)
                SmartNetworkController.recordAction(
                    "Blocked switch to ${candidateSnap.displayName} (Pre-switch ping failed: data pack expired • Quarantined 20m)"
                )
                return
            }

            lastSimSwitchMs = nowMs
            NetworkModeController.setDefaultDataSubId(context, candidateSnap.subId)
            SmartNetworkController.recordAction(
                "Switching Data to ${candidateSnap.displayName} • Verifying internet..."
            )

            // Wait for the candidate SIM's PDN data bearer to attach before probing.
            delay(6_000L)

            val activeNet = context.getSystemService(ConnectivityManager::class.java)?.activeNetwork
            val rtt = SmartNetworkProbes.probeWithSingleRetry(activeNet)
            val verdict = NetworkQualityScorer.evaluatePostSwitchVerification(
                previousSimHadInternet = previousSimSnap.hasInternet,
                newSimHasInternet = (rtt > 0)
            )
            applyPostSwitchVerdict(verdict, previousSimSnap, candidateSnap, rtt, System.currentTimeMillis())
        } finally {
            isVerifyingSimSwitch = false
        }
    }

    private suspend fun applyPostSwitchVerdict(
        verdict: NetworkQualityScorer.PostSwitchVerdict,
        previousSimSnap: NetworkQualityScorer.SimQualitySnapshot,
        candidateSnap: NetworkQualityScorer.SimQualitySnapshot,
        rtt: Int,
        verifyTimeMs: Long
    ) {
        when (verdict) {
            NetworkQualityScorer.PostSwitchVerdict.ROLLBACK_AND_QUARANTINE_NEW_SIM -> {
                snapshotCollector.markQuarantined(candidateSnap.subId, verifyTimeMs + SIM_NO_DATA_QUARANTINE_MS)
                NetworkModeController.setDefaultDataSubId(context, previousSimSnap.subId)
                SmartNetworkController.recordAction(
                    "Rolled back to ${previousSimSnap.displayName} (${candidateSnap.displayName} has no internet / pack expired • Quarantined 20m)"
                )
            }
            NetworkQualityScorer.PostSwitchVerdict.CONFIRM_AND_QUARANTINE_PREVIOUS_SIM -> {
                snapshotCollector.markQuarantined(previousSimSnap.subId, verifyTimeMs + SIM_NO_DATA_QUARANTINE_MS)
                snapshotCollector.markProbeSuccess(candidateSnap.subId, verifyTimeMs, rtt)
                SmartNetworkController.recordAction(
                    "Switched to ${candidateSnap.displayName} (${rtt}ms ping OK • Quarantined expired ${previousSimSnap.displayName} for 20m)"
                )
            }
            NetworkQualityScorer.PostSwitchVerdict.QUARANTINE_BOTH_AND_HOLD -> {
                snapshotCollector.markQuarantined(previousSimSnap.subId, verifyTimeMs + SIM_NO_DATA_QUARANTINE_MS)
                snapshotCollector.markQuarantined(candidateSnap.subId, verifyTimeMs + SIM_NO_DATA_QUARANTINE_MS)
                SmartNetworkController.recordAction(
                    "Warning: Both ${previousSimSnap.displayName} and ${candidateSnap.displayName} failed HTTP 204 internet check"
                )
            }
            NetworkQualityScorer.PostSwitchVerdict.CONFIRM_SWITCH -> {
                snapshotCollector.markProbeSuccess(candidateSnap.subId, verifyTimeMs, rtt)
                SmartNetworkController.recordAction(
                    "Switched Data SIM to ${candidateSnap.displayName} (Verified ${rtt}ms ping • Score ${candidateSnap.emaScore} vs ${previousSimSnap.emaScore})"
                )
            }
        }
    }

    companion object {
        private const val NR_RECOVERY_BASE_BACKOFF_MS = 180_000L   // 3 min -> 6 min -> 12 min -> 24 min
        private const val SIM_NO_DATA_QUARANTINE_MS = 1_200_000L   // 20 min quarantine for expired data pack
    }
}
