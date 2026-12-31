package dev.zax4r0.droidmode.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.IBinder
import android.util.Log
import eu.darken.porter.sdk.PermissionState
import eu.darken.porter.sdk.Porter
import eu.darken.porter.sdk.PorterAvailability
import eu.darken.porter.sdk.PorterBackend
import eu.darken.porter.sdk.PorterConnection
import eu.darken.porter.sdk.PorterConnectionLostException
import eu.darken.porter.sdk.PorterConnectionState
import eu.darken.porter.sdk.PorterException
import eu.darken.porter.sdk.PorterIncompatibility
import eu.darken.porter.sdk.extras.PorterShellException
import eu.darken.porter.sdk.extras.PorterSystemServices
import eu.darken.porter.sdk.extras.exec
import eu.darken.porter.sdk.extras.startProcess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File

object ShizukuHelper {

    private const val TAG = "PorterHelper"
    private const val APP_PACKAGE = "dev.zax4r0.droidmode"
    const val PORTER_SETUP_URL = "https://porter.darken.eu/setup"

    private val helperScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var initialized = false
    @Volatile private var permissionsGrantedOnce = false

    private val _isAvailable = MutableStateFlow(false)
    val isAvailable: StateFlow<Boolean> = _isAvailable

    private val _hasPermission = MutableStateFlow(false)
    val hasPermission: StateFlow<Boolean> = _hasPermission

    private val _permanentlyDenied = MutableStateFlow(false)
    val permanentlyDenied: StateFlow<Boolean> = _permanentlyDenied

    private val _backend = MutableStateFlow<PorterBackend?>(null)
    val backend: StateFlow<PorterBackend?> = _backend

    private val _availability = MutableStateFlow<PorterAvailability?>(null)
    val availability: StateFlow<PorterAvailability?> = _availability

    private val _incompatibility = MutableStateFlow<PorterIncompatibility?>(null)
    val incompatibility: StateFlow<PorterIncompatibility?> = _incompatibility

    // Android assigns each user/profile a block of 100,000 UIDs; myUid() / 100_000 identifies this profile.
    fun currentUserId(): Int = android.os.Process.myUid() / 100_000

    fun init() {
        synchronized(this) {
            if (initialized) return
            initialized = true
        }
        helperScope.launch {
            Porter.state.collectLatest { state ->
                when (state) {
                    is PorterConnectionState.Connected -> {
                        val connection = state.connection
                        _isAvailable.value = true
                        _backend.value = connection.backend
                        _incompatibility.value = null
                        connection.permission.collect { perm ->
                            val granted = perm is PermissionState.Granted
                            _hasPermission.value = granted
                            _permanentlyDenied.value = (perm as? PermissionState.Denied)?.permanentlyDenied == true
                            if (granted && !permissionsGrantedOnce) {
                                permissionsGrantedOnce = true
                                grantBootstrapPermissions(connection)
                            }
                        }
                    }
                    is PorterConnectionState.Incompatible -> {
                        _isAvailable.value = false
                        _hasPermission.value = false
                        _permanentlyDenied.value = false
                        _backend.value = state.incompatibility.backend
                        _incompatibility.value = state.incompatibility
                    }
                    PorterConnectionState.Disconnected -> {
                        _isAvailable.value = false
                        _hasPermission.value = false
                        _permanentlyDenied.value = false
                        _backend.value = null
                        _incompatibility.value = null
                    }
                }
            }
        }
    }

    private fun grantBootstrapPermissions(connection: PorterConnection) {
        val userId = currentUserId()
        helperScope.launch {
            runCatching {
                connection.exec("sh", "-c", "pm grant --user $userId $APP_PACKAGE android.permission.POST_NOTIFICATIONS", dir = "/")
                connection.exec("sh", "-c", "pm grant --user $userId $APP_PACKAGE android.permission.WRITE_SECURE_SETTINGS", dir = "/")
                connection.exec("sh", "-c", "appops set --user $userId $APP_PACKAGE REQUEST_INSTALL_PACKAGES allow", dir = "/")
            }.onFailure { e ->
                Log.w(TAG, "Bootstrap permission grant failed", e)
            }
        }
    }

    fun updateState(context: Context? = null) {
        val connection = Porter.connection.value
        _isAvailable.value = connection != null
        _backend.value = connection?.backend
        val currentPerm = connection?.permission?.value
        _hasPermission.value = currentPerm is PermissionState.Granted
        _permanentlyDenied.value = (currentPerm as? PermissionState.Denied)?.permanentlyDenied == true

        helperScope.launch {
            if (connection != null) {
                runCatching {
                    val perm = connection.checkPermission()
                    _hasPermission.value = perm is PermissionState.Granted
                    _permanentlyDenied.value = (perm as? PermissionState.Denied)?.permanentlyDenied == true
                    if (perm is PermissionState.Granted && !permissionsGrantedOnce) {
                        permissionsGrantedOnce = true
                        grantBootstrapPermissions(connection)
                    }
                }.onFailure { e ->
                    Log.w(TAG, "checkPermission failed", e)
                }
            }
            if (context != null) {
                runCatching {
                    _availability.value = Porter.availability(context.applicationContext)
                }.onFailure { e ->
                    Log.w(TAG, "availability check failed", e)
                }
            }
        }
    }

    fun currentConnection(): PorterConnection? = Porter.connection.value

    fun isPorterRunning(): Boolean = Porter.connection.value != null

    fun hasPorterPermission(): Boolean {
        val connection = Porter.connection.value ?: return false
        return connection.permission.value is PermissionState.Granted
    }

    fun getUid(): Int = Porter.connection.value?.uid ?: -1

    fun activeBackendLabel(backend: PorterBackend? = _backend.value): String = when (backend) {
        PorterBackend.SHIZUKU -> "Shizuku"
        PorterBackend.PORTER, null -> "Porter"
    }

    fun wrapSystemService(serviceName: String): IBinder? {
        val connection = Porter.connection.value ?: return null
        if (connection.permission.value !is PermissionState.Granted) return null
        val binder = runCatching { PorterSystemServices.getSystemService(serviceName) }.getOrNull() ?: return null
        return connection.wrap(binder)
    }

    fun requestPermission(context: Context? = null) {
        val connection = Porter.connection.value
        if (connection == null) {
            if (context != null) openManagerOrSetup(context)
            return
        }
        helperScope.launch {
            try {
                val state = connection.checkPermission()
                when (state) {
                    PermissionState.Granted -> {
                        _hasPermission.value = true
                        _permanentlyDenied.value = false
                    }
                    is PermissionState.Denied -> {
                        if (state.permanentlyDenied) {
                            _permanentlyDenied.value = true
                            if (context != null) openManagerOrSetup(context)
                            return@launch
                        }
                        val next = connection.requestPermission()
                        _hasPermission.value = next is PermissionState.Granted
                        _permanentlyDenied.value = (next as? PermissionState.Denied)?.permanentlyDenied == true
                    }
                }
            } catch (_: PorterConnectionLostException) {
                // Porter restarted while the dialog was up; the next connection arrives on Porter.state
            } catch (e: PorterException) {
                Log.e(TAG, "Failed to request Porter permission", e)
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error requesting Porter permission", e)
            }
        }
    }

    fun openManagerOrSetup(context: Context) {
        val appContext = context.applicationContext
        helperScope.launch {
            val avail = runCatching { Porter.availability(appContext) }.getOrNull()
            _availability.value = avail
            val detectedPkg = when (avail) {
                is PorterAvailability.InstalledNotConnected -> avail.packageName
                is PorterAvailability.Connected -> avail.packageName
                is PorterAvailability.Incompatible -> avail.packageName
                else -> null
            }
            val candidatePackages = listOfNotNull(
                detectedPkg,
                "eu.zax4r0.porter",
                "eu.darken.porter"
            ).distinct()
            val launchIntent = candidatePackages.firstNotNullOfOrNull { pkg ->
                appContext.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            val targetIntent = launchIntent ?: Intent(Intent.ACTION_VIEW, Uri.parse(PORTER_SETUP_URL)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { appContext.startActivity(targetIntent) }
                .onFailure { e -> Log.w(TAG, "Could not launch Porter or setup page", e) }
        }
    }

    fun runCommandAsync(cmd: String) {
        val connection = Porter.connection.value ?: return
        if (connection.permission.value !is PermissionState.Granted) return
        helperScope.launch {
            try {
                withTimeout(30_000L) {
                    connection.exec("sh", "-c", cmd, dir = "/")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error executing async command: $cmd", e)
            }
        }
    }

    fun runCommand(cmd: String): Boolean {
        val connection = Porter.connection.value ?: return false
        if (connection.permission.value !is PermissionState.Granted) return false
        return try {
            val result = runBlocking {
                withTimeout(30_000L) {
                    connection.exec("sh", "-c", cmd, dir = "/")
                }
            }
            result.exitCode == 0
        } catch (e: PorterException) {
            Log.e(TAG, "Porter error executing command: $cmd", e)
            false
        } catch (e: PorterShellException) {
            Log.e(TAG, "Porter shell error executing command: $cmd", e)
            false
        } catch (e: Exception) {
            Log.e(TAG, "Error executing command: $cmd", e)
            false
        }
    }

    fun runCommandWithOutput(cmd: String): String? {
        val connection = Porter.connection.value ?: return null
        if (connection.permission.value !is PermissionState.Granted) return null
        return try {
            val result = runBlocking {
                withTimeout(30_000L) {
                    connection.exec("sh", "-c", cmd, dir = "/")
                }
            }
            result.output.trim()
        } catch (e: PorterException) {
            Log.e(TAG, "Porter error executing command with output: $cmd", e)
            null
        } catch (e: PorterShellException) {
            Log.e(TAG, "Porter shell error executing command with output: $cmd", e)
            null
        } catch (e: Exception) {
            Log.e(TAG, "Error executing command with output: $cmd", e)
            null
        }
    }

    fun installApk(file: File, userId: Int = currentUserId()): Pair<Boolean, String> {
        val connection = Porter.connection.value ?: return false to "Porter not connected"
        if (connection.permission.value !is PermissionState.Granted) return false to "Porter permission not granted"
        val tmpPath = "/data/local/tmp/sidecar_install_${userId}_${System.currentTimeMillis()}.apk"
        val cmd = "cat > '$tmpPath' && chmod 644 '$tmpPath' && pm install -r -d --user $userId '$tmpPath'; RET=\$?; rm -f '$tmpPath'; exit \$RET"
        return try {
            runBlocking {
                withTimeout(120_000L) {
                    val process = connection.startProcess("sh", "-c", cmd, dir = "/")
                    try {
                        val stdoutDeferred = async(Dispatchers.IO) {
                            process.inputStream.bufferedReader().use { it.readText() }
                        }
                        val stderrDeferred = async(Dispatchers.IO) {
                            process.errorStream.bufferedReader().use { it.readText() }
                        }
                        process.outputStream.use { out ->
                            file.inputStream().use { input ->
                                input.copyTo(out)
                            }
                            out.flush()
                        }
                        val code = process.waitFor()
                        val stdout = stdoutDeferred.await()
                        val stderr = stderrDeferred.await()
                        val output = (stdout + "\n" + stderr).trim()
                        if (code != 0) {
                            Log.e(TAG, "installApk failed (code $code): $output")
                            false to (if (output.isNotBlank()) output else "Exit code $code")
                        } else {
                            true to output
                        }
                    } finally {
                        process.destroy()
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "installApk exception", e)
            false to (e.message ?: "Exception during install")
        }
    }

    /**
     * Streams stdout lines from a long-running Porter shell command (e.g. `logcat -s ...`),
     * automatically terminating the remote shell process if the calling coroutine is cancelled.
     */
    suspend fun streamShellLines(
        cmd: String,
        onLine: suspend (String) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        val connection = Porter.connection.value ?: return@withContext -1
        if (connection.permission.value !is PermissionState.Granted) return@withContext -1
        val process = connection.startProcess("sh", "-c", cmd, dir = "/")
        val job = currentCoroutineContext()[kotlinx.coroutines.Job]
        val cancelHandle = job?.invokeOnCompletion {
            runCatching { process.destroy() }
        }
        try {
            val reader = process.inputStream.bufferedReader()
            while (currentCoroutineContext().isActive) {
                val line = try {
                    reader.readLine()
                } catch (_: Exception) {
                    null
                } ?: break
                onLine(line)
            }
            runCatching { process.waitFor() }.getOrDefault(-1)
        } finally {
            cancelHandle?.dispose()
            runCatching { process.destroy() }
        }
    }

    fun uninstallPackage(packageName: String, userId: Int = currentUserId()): Pair<Boolean, String> {
        val connection = Porter.connection.value ?: return false to "Porter not connected"
        if (connection.permission.value !is PermissionState.Granted) return false to "Porter permission not granted"
        if (!packageName.matches(Regex("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+"))) {
            return false to "Invalid package name"
        }
        val cmd = "pm uninstall --user $userId '$packageName'"
        return try {
            val result = runBlocking {
                withTimeout(30_000L) {
                    connection.exec("sh", "-c", cmd, dir = "/")
                }
            }
            val output = (result.output + "\n" + result.errors).trim()
            if (result.exitCode != 0) {
                Log.w(TAG, "uninstallPackage($packageName, u$userId) failed (code ${result.exitCode}): $output")
                false to (if (output.isNotBlank()) output else "Exit code ${result.exitCode}")
            } else {
                true to output
            }
        } catch (e: Exception) {
            Log.e(TAG, "uninstallPackage exception", e)
            false to (e.message ?: "Exception during uninstall")
        }
    }
}
