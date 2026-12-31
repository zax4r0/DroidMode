package dev.zax4r0.droidmode.features.smartnet

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import dev.zax4r0.droidmode.utils.ShizukuHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Manages Wi-Fi <-> Mobile Data failover and exponential-backoff Wi-Fi recovery probes
 * so [SmartNetworkSwitcher] stays focused on cellular switching orchestration.
 */
internal class SmartNetworkWifiFailover(
    private val context: Context,
    private val serviceScope: CoroutineScope,
    private val snapshotCollector: SmartNetworkSnapshotCollector,
    private val isInVoiceCall: () -> Boolean
) {
    private var consecutivePoorWifiSamples = 0
    private var switchedToMobileByEngine = false
    private var nextWifiProbeEligibleMs = 0L
    private var wifiBackoffStep = 0
    private var isProbingWifiRecovery = false

    fun handleWifiDataSwitching(
        isWifiActive: Boolean,
        wifiSnap: NetworkQualityScorer.WifiQualitySnapshot?,
        bestSimSnap: NetworkQualityScorer.SimQualitySnapshot?,
        nowMs: Long,
        preset: SmartNetworkController.SensitivityPreset
    ) {
        if (SuiteNetworkBridge.shouldPauseSwitching()) {
            return
        }
        if (!SmartNetworkController.autoWifiDataEnabled.value || !ShizukuHelper.hasPorterPermission() || isProbingWifiRecovery) {
            return
        }
        if (isWifiActive && wifiSnap != null) {
            switchedToMobileByEngine = false
            consecutivePoorWifiSamples = if (wifiSnap.emaScore < preset.wifiFailoverThreshold) {
                consecutivePoorWifiSamples + 1
            } else {
                0
            }
            val wifiAction = NetworkQualityScorer.evaluateWifiDataAction(
                isWifiConnected = true,
                switchedToMobileByEngine = false,
                wifiEmaScore = wifiSnap.emaScore,
                bestSimEmaScore = bestSimSnap?.emaScore ?: 0,
                consecutivePoorWifiSamples = consecutivePoorWifiSamples,
                inVoiceCall = isInVoiceCall(),
                nowMs = nowMs,
                nextWifiProbeEligibleMs = nextWifiProbeEligibleMs,
                preset = preset
            )
            if (wifiAction == NetworkQualityScorer.ActionWifiData.SWITCH_TO_MOBILE_DATA) {
                consecutivePoorWifiSamples = 0
                switchedToMobileByEngine = true
                val backoffMs = WIFI_RECOVERY_BASE_BACKOFF_MS * (1L shl wifiBackoffStep.coerceAtMost(3))
                nextWifiProbeEligibleMs = nowMs + backoffMs
                wifiBackoffStep = (wifiBackoffStep + 1).coerceAtMost(3)
                ShizukuHelper.runCommand("svc data enable")
                ShizukuHelper.runCommand("cmd wifi set-wifi-enabled disabled")
                SmartNetworkController.recordAction(
                    "Switched Wi-Fi -> Mobile Data (Wi-Fi score ${wifiSnap.emaScore}/100 vs ${bestSimSnap?.displayName ?: "SIM"} ${bestSimSnap?.emaScore ?: 0}/100)"
                )
            }
        } else if (!isWifiActive && switchedToMobileByEngine) {
            val wifiAction = NetworkQualityScorer.evaluateWifiDataAction(
                isWifiConnected = false,
                switchedToMobileByEngine = true,
                wifiEmaScore = 0,
                bestSimEmaScore = bestSimSnap?.emaScore ?: 0,
                consecutivePoorWifiSamples = 0,
                inVoiceCall = isInVoiceCall(),
                nowMs = nowMs,
                nextWifiProbeEligibleMs = nextWifiProbeEligibleMs,
                preset = preset
            )
            if (wifiAction == NetworkQualityScorer.ActionWifiData.PROBE_WIFI_RECOVERY) {
                probeWifiRecovery()
            }
        }
    }

    private fun probeWifiRecovery() {
        if (SuiteNetworkBridge.shouldPauseSwitching()) {
            return
        }
        isProbingWifiRecovery = true
        serviceScope.launch {
            try {
                ShizukuHelper.runCommand("cmd wifi set-wifi-enabled enabled")
                delay(12_000L)
                val cm = context.getSystemService(ConnectivityManager::class.java)
                val activeNet = cm?.activeNetwork
                val caps = activeNet?.let { cm.getNetworkCapabilities(it) }
                val wifiConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
                val wifiValidated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true

                if (wifiConnected && wifiValidated) {
                    val snap = snapshotCollector.evaluateWifiSnapshot(activeNet, caps, true, System.currentTimeMillis())
                    if (snap.emaScore >= 50) {
                        switchedToMobileByEngine = false
                        wifiBackoffStep = 0
                        SmartNetworkController.recordAction(
                            "Restored Wi-Fi connection (Score ${snap.emaScore}/100 • ${snap.rssiDbm} dBm)"
                        )
                        return@launch
                    }
                }
                val nowMs = System.currentTimeMillis()
                val backoffMs = WIFI_RECOVERY_BASE_BACKOFF_MS * (1L shl wifiBackoffStep.coerceAtMost(3))
                nextWifiProbeEligibleMs = nowMs + backoffMs
                wifiBackoffStep = (wifiBackoffStep + 1).coerceAtMost(3)
                ShizukuHelper.runCommand("cmd wifi set-wifi-enabled disabled")
            } finally {
                isProbingWifiRecovery = false
            }
        }
    }

    companion object {
        private const val WIFI_RECOVERY_BASE_BACKOFF_MS = 120_000L // 2 min -> 4 min -> 8 min -> 16 min
    }
}
