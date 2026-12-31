package dev.zax4r0.droidmode.features.smartnet

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.TelephonyNetworkSpecifier
import android.os.Build
import android.os.Handler
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Outcome of probing a candidate SIM before changing the default data subscription.
 */
internal enum class PreProbeStatus {
    CONFIRMED_HAS_INTERNET,
    CONFIRMED_NO_INTERNET,
    UNSUPPORTED_ON_DSDS
}

/**
 * Active HTTP 204 micro-probing helpers used by [SmartNetworkSwitcher] to detect captive portals,
 * dead backhaul, and expired data packs across cellular and Wi-Fi links.
 */
internal object SmartNetworkProbes {
    const val PROBE_CACHE_TTL_MS = 36_000L

    /**
     * Attempts to request a temporary cellular [Network] bound to [candidateSubId] before switching.
     * On DSDA devices where the secondary SIM can open a data bearer simultaneously, this verifies
     * internet before switching; on single-radio DSDS devices where the request times out, returns
     * [PreProbeStatus.UNSUPPORTED_ON_DSDS] so post-switch verification handles it.
     */
    suspend fun tryPreSwitchProbeOnCandidate(
        context: Context,
        mainHandler: Handler,
        candidateSubId: Int
    ): PreProbeStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return PreProbeStatus.UNSUPPORTED_ON_DSDS
        val cm = context.getSystemService(ConnectivityManager::class.java)
            ?: return PreProbeStatus.UNSUPPORTED_ON_DSDS

        val deferredNet = CompletableDeferred<Network?>()
        val specifier = TelephonyNetworkSpecifier.Builder()
            .setSubscriptionId(candidateSubId)
            .build()
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .setNetworkSpecifier(specifier)
            .build()

        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                deferredNet.complete(network)
            }

            override fun onUnavailable() {
                deferredNet.complete(null)
            }
        }

        return try {
            cm.requestNetwork(request, cb, mainHandler, 2200)
            val candidateNet = withTimeoutOrNull(2400L) { deferredNet.await() }
                ?: return PreProbeStatus.UNSUPPORTED_ON_DSDS

            val rtt = NetworkQualityScorer.measureHttp204LatencyMs(candidateNet, timeoutMs = 1500)
            if (rtt > 0) PreProbeStatus.CONFIRMED_HAS_INTERNET else PreProbeStatus.CONFIRMED_NO_INTERNET
        } catch (_: Exception) {
            PreProbeStatus.UNSUPPORTED_ON_DSDS
        } finally {
            runCatching { cm.unregisterNetworkCallback(cb) }
        }
    }

    suspend fun probeWithSingleRetry(network: Network?): Int {
        val first = NetworkQualityScorer.measureHttp204LatencyMs(network, timeoutMs = 1500)
        if (first > 0) return first
        delay(1200L)
        return NetworkQualityScorer.measureHttp204LatencyMs(network, timeoutMs = 1800)
    }
}
