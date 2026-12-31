package dev.zax4r0.droidmode.features.smartnet

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import dev.zax4r0.droidmode.features.network.NetworkModeController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground service hosting the Smart Network engine lifecycle, screen/connectivity receivers,
 * and periodic evaluation loop. Switching policy lives in [SmartNetworkSwitcher].
 */
class SmartNetworkService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val mainHandler = Handler(Looper.getMainLooper())

    private var isScreenOn = true
    private var inVoiceCall = false

    private lateinit var telephonyListeners: SmartNetworkTelephonyListeners
    private lateinit var switcher: SmartNetworkSwitcher
    private lateinit var systemEventReceiver: BroadcastReceiver
    private lateinit var networkCallback: ConnectivityManager.NetworkCallback

    private val evaluationRunnable = object : Runnable {
        override fun run() {
            if (!SmartNetworkController.isEnabled.value) {
                stopSelf()
                return
            }
            serviceScope.launch {
                switcher.evaluateAllNetworks()
            }
            // Adaptive low-power interval: 12s when screen is ON; paused when screen is OFF.
            if (isScreenOn) {
                mainHandler.postDelayed(this, EVALUATION_INTERVAL_SCREEN_ON_MS)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        SmartNetworkNotifications.createChannel(this)

        telephonyListeners = SmartNetworkTelephonyListeners(this) { inCall ->
            inVoiceCall = inCall
        }
        switcher = SmartNetworkSwitcher(
            context = this,
            listeners = telephonyListeners,
            serviceScope = serviceScope,
            mainHandler = mainHandler,
            isScreenOn = { isScreenOn },
            isInVoiceCall = { inVoiceCall },
            onStatusUpdate = { status -> SmartNetworkNotifications.update(this, status) }
        )
        systemEventReceiver = SmartNetworkReceivers.createSystemEventReceiver(
            onScreenOff = {
                isScreenOn = false
                mainHandler.removeCallbacks(evaluationRunnable)
                SmartNetworkNotifications.update(this, "Standby (Screen Off • Zero-drain passive mode)")
            },
            onScreenOn = {
                isScreenOn = true
                mainHandler.removeCallbacks(evaluationRunnable)
                mainHandler.post(evaluationRunnable)
            },
            onDefaultSubscriptionChanged = {
                serviceScope.launch {
                    NetworkModeController.refresh(this@SmartNetworkService)
                    telephonyListeners.registerPerSimListeners()
                    switcher.evaluateAllNetworks()
                }
            }
        )
        networkCallback = SmartNetworkReceivers.createNetworkCallback(
            isScreenOn = { isScreenOn },
            onNetworkEvent = { serviceScope.launch { switcher.evaluateAllNetworks() } }
        )

        runCatching { registerReceiver(systemEventReceiver, SmartNetworkReceivers.createSystemEventFilter()) }

        val cm = getSystemService(ConnectivityManager::class.java)
        val req = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            .build()
        runCatching { cm?.registerNetworkCallback(req, networkCallback) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            SmartNetworkController.updateActiveStateFromService(false, "Idle • Engine turned off")
            stopSelf()
            return START_NOT_STICKY
        }

        val notif = SmartNetworkNotifications.build(this, "Initializing Smart Network Engine...")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notif)
        }

        SmartNetworkController.updateActiveStateFromService(true, "Monitoring RF & Link Quality...")

        serviceScope.launch {
            NetworkModeController.refresh(this@SmartNetworkService)
            telephonyListeners.registerPerSimListeners()
            switcher.evaluateAllNetworks()
        }

        mainHandler.removeCallbacks(evaluationRunnable)
        mainHandler.postDelayed(evaluationRunnable, EVALUATION_INTERVAL_SCREEN_ON_MS)

        return START_STICKY
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(evaluationRunnable)
        runCatching { unregisterReceiver(systemEventReceiver) }
        val cm = getSystemService(ConnectivityManager::class.java)
        runCatching { cm?.unregisterNetworkCallback(networkCallback) }
        telephonyListeners.unregisterPerSimListeners()
        serviceScope.cancel()
        SmartNetworkController.refreshTile(this)
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = SmartNetworkNotifications.CHANNEL_ID
        const val NOTIFICATION_ID = SmartNetworkNotifications.NOTIFICATION_ID
        const val ACTION_STOP = SmartNetworkNotifications.ACTION_STOP

        private const val EVALUATION_INTERVAL_SCREEN_ON_MS = 12_000L
    }
}
