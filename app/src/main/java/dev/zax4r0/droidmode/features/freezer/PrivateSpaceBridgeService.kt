package dev.zax4r0.droidmode.features.freezer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.zax4r0.droidmode.MainActivity
import dev.zax4r0.droidmode.R
import dev.zax4r0.droidmode.utils.ShizukuHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Collections

/**
 * Lightweight, event-driven foreground service running in Personal space (u0) that listens
 * to kernel-filtered `logcat -s DroidModeSidecarBridge:I` (0% CPU when idle, <5ms wakeup)
 * so greyscale sidecar icons inside Android Private Space (u10+) can unfreeze & launch apps
 * directly without needing a second DroidMode installation inside Private Space.
 */
class PrivateSpaceBridgeService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var bridgeJob: Job? = null
    private val handledSeqs: MutableSet<String> = Collections.synchronizedSet(LinkedHashSet())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (ShizukuHelper.currentUserId() != 0) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_STOP) {
            _isRunning.value = false
            stopSelf()
            return START_NOT_STICKY
        }

        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notif)
        }
        _isRunning.value = true

        synchronized(this) {
            if (bridgeJob?.isActive != true) {
                bridgeJob = serviceScope.launch { runBridgeLoop() }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        _isRunning.value = false
        bridgeJob?.cancel()
        bridgeJob = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private suspend fun runBridgeLoop() {
        val bridgeStartWallMs = System.currentTimeMillis()
        while (serviceScope.isActive) {
            // Wait passively until Porter permission is granted (zero polling)
            if (!ShizukuHelper.hasPorterPermission()) {
                ShizukuHelper.hasPermission.first { it }
            }
            if (!shouldBridgeBeActive(applicationContext)) {
                stopSelf()
                return
            }

            Log.i(TAG, "Starting event-driven Private Space sidecar bridge stream")
            val exitCode = runCatching {
                ShizukuHelper.streamShellLines(LOGCAT_BRIDGE_CMD) { line ->
                    handleBridgeLine(line, bridgeStartWallMs)
                }
            }.onFailure { e ->
                Log.w(TAG, "Bridge stream interrupted", e)
            }.getOrDefault(-1)

            if (!serviceScope.isActive) break
            Log.d(TAG, "Bridge stream ended (code=$exitCode); reconnecting shortly")
            delay(2_000L)
        }
    }

    private fun handleBridgeLine(line: String, bridgeStartWallMs: Long) {
        val event = parseBridgeLaunchLine(line) ?: return
        if (event.timestampMs < bridgeStartWallMs - STALE_EVENT_GRACE_MS) {
            return
        }
        if (!handledSeqs.add(event.seq)) {
            return
        }
        if (handledSeqs.size > 200) {
            val iter = handledSeqs.iterator()
            if (iter.hasNext()) {
                iter.next()
                iter.remove()
            }
        }

        val expectedUserId = AppFreezerController.privateSpaceInfo.value?.userId
            ?: getSavedBridgeUserId(applicationContext)
        if (expectedUserId <= 0 || event.userId != expectedUserId) {
            Log.w(TAG, "Ignoring bridge event for unexpected user ${event.userId} (expected $expectedUserId)")
            return
        }

        // Security allowlist: only unfreeze/launch packages explicitly selected in this profile's freezer
        val allowed = AppFreezerController.selectedPackages(applicationContext, event.userId)
        if (event.packageName !in allowed) {
            Log.w(TAG, "Ignoring bridge event for unselected package u${event.userId}/${event.packageName}")
            return
        }

        Log.i(TAG, "Bridge caught Private Space icon tap: u${event.userId}/${event.packageName}")
        serviceScope.launch {
            val launched = AppFreezerController.launchApp(
                context = applicationContext,
                packageName = event.packageName,
                targetUserId = event.userId,
                forceUnfreeze = true
            )
            if (!launched) {
                Log.w(TAG, "Bridge failed to unfreeze/launch u${event.userId}/${event.packageName}")
            }
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Private Space Freezer Bridge",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            setShowBadge(false)
            description = "Listens for taps on greyscale Private Space freezer icons"
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, launchIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_freezer)
            .setContentTitle("Private Space Freezer Ready")
            .setContentText("Listening for Private Space greyscale icon taps")
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    internal data class BridgeLaunchEvent(
        val userId: Int,
        val packageName: String,
        val timestampMs: Long,
        val seq: String
    )

    companion object {
        private const val TAG = "PrivateSpaceBridge"
        private const val CHANNEL_ID = "private_space_bridge_channel"
        private const val NOTIFICATION_ID = 2005
        private const val PREFS = "app_freezer"
        private const val KEY_BRIDGE_USER_ID = "private_space_bridge_user_id"
        private const val ACTION_STOP = "action_stop_private_space_bridge"
        private const val STALE_EVENT_GRACE_MS = 3_000L
        const val BRIDGE_LOG_TAG = "DroidModeSidecarBridge"
        internal const val LOGCAT_BRIDGE_CMD = "logcat -b main -T 1 -v raw -s $BRIDGE_LOG_TAG:I"

        private val BRIDGE_LINE_REGEX = Regex(
            """LAUNCH\s+user=(\d+)\s+pkg=([A-Za-z0-9_]+(?:\.[A-Za-z0-9_]+)+)\s+ts=(\d+)\s+seq=(\S+)"""
        )

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning

        internal fun parseBridgeLaunchLine(line: String): BridgeLaunchEvent? {
            val match = BRIDGE_LINE_REGEX.find(line.trim()) ?: return null
            val userId = match.groupValues[1].toIntOrNull() ?: return null
            val pkg = match.groupValues[2]
            val ts = match.groupValues[3].toLongOrNull() ?: return null
            val seq = match.groupValues[4]
            if (userId <= 0) return null
            return BridgeLaunchEvent(userId, pkg, ts, seq)
        }

        fun getSavedBridgeUserId(context: Context): Int =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt(KEY_BRIDGE_USER_ID, -1)

        internal fun resolveShouldBridgeRun(
            hasSelected: Boolean,
            privateSpaceDetected: Boolean,
            privateSpaceUnlocked: Boolean,
            sidecarInstalled: Boolean,
            savedBridgeUserId: Int
        ): Boolean {
            if (!hasSelected) return false
            // Only treat sidecarInstalled=false as authoritative when Private Space is unlocked and scanned.
            return if (privateSpaceDetected && privateSpaceUnlocked) {
                sidecarInstalled
            } else {
                savedBridgeUserId > 0
            }
        }

        fun shouldBridgeBeActive(context: Context): Boolean {
            if (ShizukuHelper.currentUserId() != 0) return false
            val psInfo = AppFreezerController.privateSpaceInfo.value
            val savedUserId = getSavedBridgeUserId(context)
            val userId = psInfo?.userId ?: savedUserId
            if (userId <= 0) return false
            val hasSelected = AppFreezerController.selectedPackages(context, userId).isNotEmpty()
            return resolveShouldBridgeRun(
                hasSelected = hasSelected,
                privateSpaceDetected = psInfo != null,
                privateSpaceUnlocked = psInfo?.isUnlocked == true,
                sidecarInstalled = AppFreezerController.privateSpaceSidecarInstalled.value,
                savedBridgeUserId = savedUserId
            )
        }

        fun syncServiceState(context: Context) {
            val appContext = context.applicationContext
            if (ShizukuHelper.currentUserId() != 0) return

            val psInfo = AppFreezerController.privateSpaceInfo.value
            val sidecarInstalled = AppFreezerController.privateSpaceSidecarInstalled.value
            val savedUserId = getSavedBridgeUserId(appContext)
            val userId = psInfo?.userId ?: savedUserId
            val hasSelected = userId > 0 && AppFreezerController.selectedPackages(appContext, userId).isNotEmpty()

            val shouldRun = resolveShouldBridgeRun(
                hasSelected = hasSelected,
                privateSpaceDetected = psInfo != null,
                privateSpaceUnlocked = psInfo?.isUnlocked == true,
                sidecarInstalled = sidecarInstalled,
                savedBridgeUserId = savedUserId
            )

            val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (shouldRun && userId > 0) {
                prefs.edit().putInt(KEY_BRIDGE_USER_ID, userId).apply()
                if (!_isRunning.value) {
                    runCatching {
                        ContextCompat.startForegroundService(
                            appContext,
                            Intent(appContext, PrivateSpaceBridgeService::class.java)
                        )
                    }.onFailure { e ->
                        Log.w(TAG, "Unable to start PrivateSpaceBridgeService", e)
                    }
                }
            } else {
                // Only clear saved bridge userId when we have authoritative state (unlocked scan or empty list).
                val canClearSaved = (psInfo != null && psInfo.isUnlocked && !sidecarInstalled) || !hasSelected
                if (canClearSaved && savedUserId > 0) {
                    prefs.edit().remove(KEY_BRIDGE_USER_ID).apply()
                }
                if (_isRunning.value) {
                    runCatching {
                        appContext.stopService(Intent(appContext, PrivateSpaceBridgeService::class.java))
                    }
                }
            }
        }
    }
}
