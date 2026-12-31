package dev.zax4r0.droidmode.features.smartnet

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.ServiceState
import android.telephony.SignalStrength
import android.telephony.TelephonyCallback
import android.telephony.TelephonyDisplayInfo
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import dev.zax4r0.droidmode.features.network.NetworkModeController
import java.util.concurrent.ConcurrentHashMap

/**
 * Passively tracks per-SIM RF metrics, Carrier Aggregation overrides, and call state
 * via [TelephonyCallback] (API 31+) with a legacy [PhoneStateListener] fallback.
 */
internal class SmartNetworkTelephonyListeners(
    private val context: Context,
    private val onCallStateChanged: (inVoiceCall: Boolean) -> Unit
) {
    val latestSignalMap = ConcurrentHashMap<Int, SignalStrength>()
    val latest5gDisplayMap = ConcurrentHashMap<Int, Boolean>()
    val latestLteCaOverrideMap = ConcurrentHashMap<Int, Boolean>()
    val latestNrAdvancedOverrideMap = ConcurrentHashMap<Int, Boolean>()
    val latestBandwidthsKhzMap = ConcurrentHashMap<Int, IntArray>()
    val latestServiceStateCaMap = ConcurrentHashMap<Int, Boolean>()

    private val registeredCallbacksApi31 = mutableMapOf<Int, Pair<TelephonyManager, TelephonyCallback>>()

    // Required for API 26–30 devices where TelephonyCallback does not exist.
    @Suppress("DEPRECATION")
    private val registeredListenersLegacy = mutableMapOf<Int, Pair<TelephonyManager, PhoneStateListener>>()

    fun registerPerSimListeners() {
        unregisterPerSimListeners()
        val baseTm = context.getSystemService(TelephonyManager::class.java) ?: return
        val activeSims = NetworkModeController.sims.value.filter { it.isActive && it.slotIndex >= 0 }

        for (sim in activeSims) {
            val subTm = baseTm.createForSubscriptionId(sim.subId)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                subTm.signalStrength?.let { latestSignalMap[sim.subId] = it }
                runCatching { subTm.serviceState }?.getOrNull()?.let { ss ->
                    updateServiceStateCache(sim.subId, ss)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                registerCallbackApi31(sim.subId, subTm)
            } else {
                registerListenerLegacy(sim.subId, subTm)
            }
        }
    }

    fun unregisterPerSimListeners() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            registeredCallbacksApi31.values.forEach { (tm, cb) ->
                runCatching { tm.unregisterTelephonyCallback(cb) }
            }
            registeredCallbacksApi31.clear()
        }
        // Required to detach legacy API 26–30 listeners without leaking TelephonyManager handles.
        @Suppress("DEPRECATION")
        registeredListenersLegacy.values.forEach { (tm, listener) ->
            runCatching { tm.listen(listener, PhoneStateListener.LISTEN_NONE) }
        }
        registeredListenersLegacy.clear()
    }

    private fun updateServiceStateCache(subId: Int, serviceState: ServiceState) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            latestBandwidthsKhzMap[subId] = serviceState.cellBandwidths
        }
        val isCaReflected = runCatching {
            val method = ServiceState::class.java.getDeclaredMethod("isUsingCarrierAggregation")
            method.isAccessible = true
            method.invoke(serviceState) as? Boolean ?: false
        }.getOrDefault(false)
        latestServiceStateCaMap[subId] = isCaReflected
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun registerCallbackApi31(subId: Int, subTm: TelephonyManager) {
        val callback = object : TelephonyCallback(),
            TelephonyCallback.SignalStrengthsListener,
            TelephonyCallback.DisplayInfoListener,
            TelephonyCallback.ServiceStateListener,
            TelephonyCallback.CallStateListener {

            override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
                latestSignalMap[subId] = signalStrength
            }

            override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
                val overrideType = telephonyDisplayInfo.overrideNetworkType
                val is5g = telephonyDisplayInfo.networkType == TelephonyManager.NETWORK_TYPE_NR ||
                    overrideType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA ||
                    overrideType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED
                latest5gDisplayMap[subId] = is5g
                latestLteCaOverrideMap[subId] =
                    (overrideType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_CA)
                latestNrAdvancedOverrideMap[subId] =
                    (overrideType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED)
            }

            override fun onServiceStateChanged(serviceState: ServiceState) {
                updateServiceStateCache(subId, serviceState)
            }

            override fun onCallStateChanged(state: Int) {
                onCallStateChanged(state != TelephonyManager.CALL_STATE_IDLE)
            }
        }
        runCatching {
            subTm.registerTelephonyCallback(context.mainExecutor, callback)
            registeredCallbacksApi31[subId] = Pair(subTm, callback)
        }
    }

    // Legacy PhoneStateListener path for API 26–30.
    @Suppress("DEPRECATION")
    private fun registerListenerLegacy(subId: Int, subTm: TelephonyManager) {
        val listener = object : PhoneStateListener() {
            @Deprecated("Deprecated in Java")
            override fun onSignalStrengthsChanged(signalStrength: SignalStrength?) {
                if (signalStrength != null) {
                    latestSignalMap[subId] = signalStrength
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onServiceStateChanged(serviceState: ServiceState?) {
                if (serviceState != null) {
                    updateServiceStateCache(subId, serviceState)
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                onCallStateChanged(state != TelephonyManager.CALL_STATE_IDLE)
            }
        }
        runCatching {
            subTm.listen(
                listener,
                PhoneStateListener.LISTEN_SIGNAL_STRENGTHS or
                    PhoneStateListener.LISTEN_SERVICE_STATE or
                    PhoneStateListener.LISTEN_CALL_STATE
            )
            registeredListenersLegacy[subId] = Pair(subTm, listener)
        }
    }
}

/**
 * Factory helpers for system event and connectivity callbacks owned by [SmartNetworkService].
 */
internal object SmartNetworkReceivers {
    const val ACTION_DEFAULT_DATA_SUB_CHANGED =
        "android.intent.action.ACTION_DEFAULT_DATA_SUBSCRIPTION_CHANGED"
    const val ACTION_DEFAULT_SUB_CHANGED =
        "android.telephony.action.DEFAULT_SUBSCRIPTION_CHANGED"

    fun createSystemEventFilter(): IntentFilter = IntentFilter().apply {
        addAction(Intent.ACTION_SCREEN_ON)
        addAction(Intent.ACTION_SCREEN_OFF)
        addAction(ACTION_DEFAULT_DATA_SUB_CHANGED)
        addAction(ACTION_DEFAULT_SUB_CHANGED)
    }

    fun createSystemEventReceiver(
        onScreenOff: () -> Unit,
        onScreenOn: () -> Unit,
        onDefaultSubscriptionChanged: () -> Unit
    ): BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> onScreenOff()
                Intent.ACTION_SCREEN_ON -> onScreenOn()
                ACTION_DEFAULT_DATA_SUB_CHANGED,
                ACTION_DEFAULT_SUB_CHANGED -> onDefaultSubscriptionChanged()
            }
        }
    }

    fun createNetworkCallback(
        isScreenOn: () -> Boolean,
        onNetworkEvent: () -> Unit
    ): ConnectivityManager.NetworkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            if (isScreenOn()) onNetworkEvent()
        }

        override fun onLost(network: Network) {
            if (isScreenOn()) onNetworkEvent()
        }
    }
}
