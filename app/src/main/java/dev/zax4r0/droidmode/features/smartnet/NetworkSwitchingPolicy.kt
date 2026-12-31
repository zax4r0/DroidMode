package dev.zax4r0.droidmode.features.smartnet

/**
 * Pure decision policy for Smart Network switching (5G/4G downgrade & recovery, Dual-SIM
 * failover with hysteresis/quarantine, post-switch rollback verdicts, and Wi-Fi failover).
 */
internal object NetworkSwitchingPolicy {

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
    ): NetworkQualityScorer.Action5g4g {
        if (inVoiceCall) return NetworkQualityScorer.Action5g4g.HOLD

        if (isCurrently5g) {
            val isSeverelyDegraded = emaScore < preset.poor5gScoreThreshold ||
                (sinrDb != null && sinrDb <= -3 && emaScore < 48) ||
                (rsrpDbm != null && rsrpDbm <= -116 && emaScore < 45)

            if (isSeverelyDegraded && consecutivePoor5gSamples >= preset.poor5gSamplesRequired) {
                return NetworkQualityScorer.Action5g4g.DOWNGRADE_TO_4G
            }
            return NetworkQualityScorer.Action5g4g.HOLD
        }

        if (lockedTo4gByEngine && nowMs >= next5gProbeEligibleMs && emaScore >= 60) {
            return NetworkQualityScorer.Action5g4g.PROBE_5G_RECOVERY
        }

        return NetworkQualityScorer.Action5g4g.HOLD
    }

    fun shouldSwitchDataSim(
        currentSimScore: Int,
        candidateSimScore: Int,
        consecutiveCandidateBetterSamples: Int,
        inVoiceCall: Boolean,
        nowMs: Long,
        lastSimSwitchMs: Long,
        preset: SmartNetworkController.SensitivityPreset,
        candidateQuarantineUntilMs: Long = 0L
    ): Boolean {
        if (inVoiceCall) return false
        if (nowMs < candidateQuarantineUntilMs) return false
        if (nowMs - lastSimSwitchMs < preset.simCooldownMs) return false
        if (currentSimScore >= preset.simLowThreshold) return false
        if (candidateSimScore < currentSimScore + preset.simHysteresisDelta) return false
        if (consecutiveCandidateBetterSamples < preset.simSamplesRequired) return false
        return true
    }

    fun evaluatePostSwitchVerification(
        previousSimHadInternet: Boolean,
        newSimHasInternet: Boolean
    ): NetworkQualityScorer.PostSwitchVerdict = when {
        previousSimHadInternet && !newSimHasInternet ->
            NetworkQualityScorer.PostSwitchVerdict.ROLLBACK_AND_QUARANTINE_NEW_SIM
        !previousSimHadInternet && newSimHasInternet ->
            NetworkQualityScorer.PostSwitchVerdict.CONFIRM_AND_QUARANTINE_PREVIOUS_SIM
        !previousSimHadInternet && !newSimHasInternet ->
            NetworkQualityScorer.PostSwitchVerdict.QUARANTINE_BOTH_AND_HOLD
        else ->
            NetworkQualityScorer.PostSwitchVerdict.CONFIRM_SWITCH
    }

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
    ): NetworkQualityScorer.ActionWifiData {
        if (inVoiceCall) return NetworkQualityScorer.ActionWifiData.HOLD

        if (isWifiConnected) {
            if (wifiEmaScore >= preset.wifiStayThreshold) {
                return NetworkQualityScorer.ActionWifiData.HOLD
            }
            val wifiDegraded = wifiEmaScore < preset.wifiFailoverThreshold
            val mobileSignificantlyBetter = bestSimEmaScore >= (wifiEmaScore + 15) && bestSimEmaScore >= 45
            if (wifiDegraded && mobileSignificantlyBetter && consecutivePoorWifiSamples >= preset.wifiPoorSamplesRequired) {
                return NetworkQualityScorer.ActionWifiData.SWITCH_TO_MOBILE_DATA
            }
            return NetworkQualityScorer.ActionWifiData.HOLD
        }

        if (switchedToMobileByEngine && nowMs >= nextWifiProbeEligibleMs) {
            return NetworkQualityScorer.ActionWifiData.PROBE_WIFI_RECOVERY
        }

        return NetworkQualityScorer.ActionWifiData.HOLD
    }
}
