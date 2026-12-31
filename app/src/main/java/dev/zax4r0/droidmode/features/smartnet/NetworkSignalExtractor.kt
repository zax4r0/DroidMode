package dev.zax4r0.droidmode.features.smartnet

import android.net.Network
import android.os.Build
import android.telephony.CellInfo
import android.telephony.CellSignalStrengthGsm
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.CellSignalStrengthWcdma
import android.telephony.SignalStrength
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

/**
 * Low-level telephony signal extraction, Carrier Aggregation parsing, and HTTP 204 reachability
 * probing helpers delegated to by [NetworkQualityScorer].
 */
internal object NetworkSignalExtractor {

    fun parseCarrierAggregation(
        is5g: Boolean,
        isLteCaOverride: Boolean,
        isNrAdvancedOverride: Boolean,
        cellBandwidthsKhz: IntArray?,
        serviceStateCaReflection: Boolean = false
    ): NetworkQualityScorer.CarrierAggregationInfo {
        val validBwKhz = cellBandwidthsKhz?.filter { it > 0 }.orEmpty()
        val bwCount = validBwKhz.size
        val totalMhz = if (validBwKhz.isNotEmpty()) {
            (validBwKhz.sum() / 1000.0).roundToInt().coerceAtLeast(1)
        } else {
            null
        }

        val isCa = isLteCaOverride || isNrAdvancedOverride || serviceStateCaReflection || bwCount >= 2
        val ccCount = when {
            bwCount >= 2 -> bwCount
            isCa -> 2
            else -> 1
        }

        val label = if (is5g) {
            when {
                isCa && ccCount >= 2 && totalMhz != null -> "5G+ (${ccCount}CC • ${totalMhz}MHz)"
                isCa && totalMhz != null -> "5G+ (${totalMhz}MHz)"
                isCa -> "5G+ NR-CA"
                totalMhz != null -> "5G NR (${totalMhz}MHz)"
                else -> "5G NR"
            }
        } else {
            when {
                isCa && ccCount >= 2 && totalMhz != null -> "4G+ (${ccCount}CC • ${totalMhz}MHz)"
                isCa && totalMhz != null -> "4G+ (${totalMhz}MHz)"
                isCa -> "4G+ LTE-CA"
                totalMhz != null -> "4G LTE (${totalMhz}MHz)"
                else -> "4G LTE"
            }
        }

        return NetworkQualityScorer.CarrierAggregationInfo(
            isCarrierAggregated = isCa,
            componentCarrierCount = ccCount,
            totalBandwidthMhz = totalMhz,
            ratDisplayLabel = label
        )
    }

    /**
     * Extracts NR (5G) or LTE (4G) RF metrics from Android's [SignalStrength] without requiring
     * location permission.
     */
    fun extractSignalMetrics(
        signalStrength: SignalStrength?,
        is5gDisplay: Boolean
    ): NetworkQualityScorer.ExtractedRfMetrics {
        if (signalStrength == null) {
            return NetworkQualityScorer.ExtractedRfMetrics(null, null, null, 0, is5gDisplay)
        }

        val overallLevel = signalStrength.level.coerceIn(0, 4)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val nr = signalStrength.getCellSignalStrengths(CellSignalStrengthNr::class.java).firstOrNull()
            if (nr != null) {
                val rsrp = validMetricOrNull(nr.ssRsrp, -140, -40) ?: validMetricOrNull(nr.csiRsrp, -140, -40)
                val rsrq = validMetricOrNull(nr.ssRsrq, -30, 0) ?: validMetricOrNull(nr.csiRsrq, -30, 0)
                val sinr = validMetricOrNull(nr.ssSinr, -25, 45) ?: validMetricOrNull(nr.csiSinr, -25, 45)
                if (rsrp != null || rsrq != null || sinr != null) {
                    return NetworkQualityScorer.ExtractedRfMetrics(
                        rsrpDbm = rsrp,
                        rsrqDb = rsrq,
                        sinrDb = sinr,
                        level = nr.level.coerceIn(0, 4),
                        isNrSignal = true
                    )
                }
            }

            val lte = signalStrength.getCellSignalStrengths(CellSignalStrengthLte::class.java).firstOrNull()
            if (lte != null) {
                val rsrp = validMetricOrNull(lte.rsrp, -140, -40) ?: validMetricOrNull(lte.dbm, -140, -40)
                val rsrq = validMetricOrNull(lte.rsrq, -30, 0)
                val sinr = validMetricOrNull(lte.rssnr, -25, 40)
                return NetworkQualityScorer.ExtractedRfMetrics(
                    rsrpDbm = rsrp,
                    rsrqDb = rsrq,
                    sinrDb = sinr,
                    level = lte.level.coerceIn(0, 4),
                    isNrSignal = is5gDisplay
                )
            }

            val wcdma = signalStrength.getCellSignalStrengths(CellSignalStrengthWcdma::class.java).firstOrNull()
            if (wcdma != null) {
                val dbm = validMetricOrNull(wcdma.dbm, -125, -45)
                return NetworkQualityScorer.ExtractedRfMetrics(dbm, null, null, wcdma.level.coerceIn(0, 4), false)
            }

            val gsm = signalStrength.getCellSignalStrengths(CellSignalStrengthGsm::class.java).firstOrNull()
            if (gsm != null) {
                val dbm = validMetricOrNull(gsm.dbm, -125, -45)
                return NetworkQualityScorer.ExtractedRfMetrics(dbm, null, null, gsm.level.coerceIn(0, 4), false)
            }
        }

        return NetworkQualityScorer.ExtractedRfMetrics(null, null, null, overallLevel, is5gDisplay)
    }

    /**
     * Lightweight HTTP 204 micro-probe (< 200 bytes) over a specific [Network] to detect dead
     * backhaul, expired data packs (captive portal 200/302 redirects), or high RTT.
     */
    fun measureHttp204LatencyMs(network: Network?, timeoutMs: Int = 1500): Int {
        return try {
            val url = URL("https://connectivitycheck.gstatic.com/generate_204")
            val start = System.nanoTime()
            val conn = ((network?.openConnection(url) ?: url.openConnection()) as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                useCaches = false
                requestMethod = "HEAD"
            }
            try {
                val code = conn.responseCode
                val elapsedMs = ((System.nanoTime() - start) / 1_000_000L).toInt()
                if (NetworkQualityScorer.isGenuineHttp204Response(code)) elapsedMs.coerceAtLeast(1) else -1
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            -1
        }
    }

    private fun validMetricOrNull(value: Int, minValid: Int, maxValid: Int): Int? {
        if (value == CellInfo.UNAVAILABLE || value == Int.MAX_VALUE || value == Int.MIN_VALUE) return null
        return if (value in minValid..maxValid) value else null
    }
}
