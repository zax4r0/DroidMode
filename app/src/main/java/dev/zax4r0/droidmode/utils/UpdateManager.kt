package dev.zax4r0.droidmode.utils

import android.app.Activity
import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.lang.ref.WeakReference
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * Checks GitHub releases, coordinates background OTA downloads on a process-level scope,
 * and exposes release/What's New state to Compose screens.
 */
object UpdateManager {

    private const val TAG = "UpdateManager"
    private const val PREFS_NAME = "update_manager_prefs"
    private const val KEY_INCLUDE_PRERELEASES = "include_prereleases"
    private const val KEY_LAST_SEEN_VERSION = "last_seen_version"

    private const val GITHUB_LATEST_URL = "https://api.github.com/repos/zax4r0/DroidMode/releases/latest"
    private const val GITHUB_RELEASES_LIST_URL = "https://api.github.com/repos/zax4r0/DroidMode/releases?per_page=10"
    private const val AUTO_CHECK_INTERVAL_MS = 15 * 60 * 1000L

    // Process-level scope so downloads survive tab switches, dialog dismissal, and app backgrounding.
    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var resumedActivityRef: WeakReference<Activity>? = null
    @Volatile private var pendingAutoInstallFile: File? = null
    @Volatile private var lastAutoCheckElapsedMs: Long = 0L

    private val _includePreReleases = MutableStateFlow(false)
    val includePreReleases: StateFlow<Boolean> = _includePreReleases

    private val _showWhatsNew = MutableStateFlow(false)
    val showWhatsNew: StateFlow<Boolean> = _showWhatsNew

    private val _availableUpdate = MutableStateFlow<UpdateInfo?>(null)
    val availableUpdate: StateFlow<UpdateInfo?> = _availableUpdate

    private val _downloadState = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val downloadState: StateFlow<DownloadState> = _downloadState

    data class WhatsNewItem(
        val badge: String,
        val title: String,
        val description: String
    )

    sealed interface DownloadState {
        data object Idle : DownloadState
        data class Downloading(
            val versionName: String,
            val progress: Int,
            val downloadedBytes: Long,
            val totalBytes: Long
        ) : DownloadState
        data class Installing(val versionName: String) : DownloadState
        data class ReadyToInstall(val versionName: String, val apkFile: File) : DownloadState
        data class Failed(val versionName: String, val message: String) : DownloadState
    }

    data class UpdateInfo(
        val versionName: String,
        val releaseTitle: String,
        val releaseNotes: String,
        val downloadUrl: String?,
        val htmlUrl: String,
        val isPreRelease: Boolean,
        val isUpdateAvailable: Boolean
    )

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _includePreReleases.value = prefs.getBoolean(KEY_INCLUDE_PRERELEASES, false)
        val currentVersion = getCurrentVersion(context)
        val lastSeenVersion = prefs.getString(KEY_LAST_SEEN_VERSION, null)
        if (shouldShowWhatsNew(lastSeenVersion, currentVersion)) {
            _showWhatsNew.value = true
        }
        val appContext = context.applicationContext
        lastAutoCheckElapsedMs = android.os.SystemClock.elapsedRealtime()
        downloadScope.launch { checkForUpdate(appContext) }
    }

    fun onActivityResumed(activity: Activity) {
        resumedActivityRef = WeakReference(activity)
        val pending = pendingAutoInstallFile
        if (pending != null && pending.exists()) {
            pendingAutoInstallFile = null
            installApk(activity, pending)
        }
        val now = android.os.SystemClock.elapsedRealtime()
        if (canStartDownload(_downloadState.value) &&
            (lastAutoCheckElapsedMs == 0L || now - lastAutoCheckElapsedMs >= AUTO_CHECK_INTERVAL_MS)
        ) {
            lastAutoCheckElapsedMs = now
            val appContext = activity.applicationContext
            downloadScope.launch { checkForUpdate(appContext) }
        }
    }

    fun onActivityPaused(activity: Activity) {
        if (resumedActivityRef?.get() === activity) {
            resumedActivityRef = null
        }
    }

    fun dismissWhatsNew(context: Context) {
        val currentVersion = getCurrentVersion(context).trim().removePrefix("v")
        _showWhatsNew.value = false
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_LAST_SEEN_VERSION, currentVersion).apply()
    }

    fun openWhatsNew() {
        _showWhatsNew.value = true
    }

    internal fun shouldShowWhatsNew(lastSeenVersion: String?, currentVersion: String): Boolean {
        val cleanCurr = currentVersion.trim().removePrefix("v")
        if (cleanCurr.isEmpty()) return false
        val cleanLast = lastSeenVersion?.trim()?.removePrefix("v") ?: return true
        return cleanLast != cleanCurr
    }

    fun getWhatsNewHighlights(version: String): List<WhatsNewItem> = listOf(
        WhatsNewItem(
            badge = "M3E UI",
            title = "Expressive Heroes, Floating Tabs & Connected Groups",
            description = "Redesigned Home, Cellular, App Freezer, Wi-Fi Priority, Animator, and Settings with layered landscape hero banners, overlapping floating tab capsules, press-morphing action bars, and connected surface groups with animated icon wells."
        ),
        WhatsNewItem(
            badge = "M3E Icon",
            title = "Material 3 Expressive Adaptive App Icon",
            description = "12-petal SoftBurst cookie in Cobalt Blue, sculpted Droid mode-toggle visor, crisp Pixel Material You monochrome layer, and high-DPI raster assets."
        ),
        WhatsNewItem(
            badge = "Private Space",
            title = "Manage Private Space from One Single App",
            description = "Personal | Private space hero tabs inside App Freezer with an emerald privacy theme and event-driven Drawer Bridge — no second DroidMode install needed."
        ),
        WhatsNewItem(
            badge = "Porter SDK",
            title = "Native Porter SDK Integration",
            description = "Connects directly over the native Porter wire (with automatic Shizuku fallback), using Porter's managed shell service and binder forwarding."
        )
    )

    fun setIncludePreReleases(context: Context, include: Boolean) {
        _includePreReleases.value = include
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_INCLUDE_PRERELEASES, include).apply()
        val appContext = context.applicationContext
        downloadScope.launch { checkForUpdate(appContext, include) }
    }

    internal fun canStartDownload(state: DownloadState): Boolean =
        state !is DownloadState.Downloading && state !is DownloadState.Installing

    internal fun formatDownloadStatus(state: DownloadState.Downloading): String {
        if (state.totalBytes > 0L) {
            val downMb = state.downloadedBytes.toDouble() / (1024.0 * 1024.0)
            val totalMb = state.totalBytes.toDouble() / (1024.0 * 1024.0)
            return String.format(
                Locale.US,
                "Downloading v%s • %d%% (%.1f / %.1f MB)",
                state.versionName,
                state.progress,
                downMb,
                totalMb
            )
        }
        return "Downloading v${state.versionName} • ${state.progress}%"
    }

    fun getCurrentVersion(context: Context): String = runCatching {
        val pInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                android.content.pm.PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            // Legacy PackageManager overload required for API 26–32.
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        pInfo.versionName ?: "1.0.0"
    }.getOrDefault("1.0.0")

    suspend fun checkForUpdate(
        context: Context,
        includeBetas: Boolean = _includePreReleases.value
    ): UpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val endpoint = if (includeBetas) GITHUB_RELEASES_LIST_URL else GITHUB_LATEST_URL
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 10000
                setRequestProperty("Accept", "application/vnd.github.v3+json")
                setRequestProperty("User-Agent", "DroidMode-App")
            }

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "GitHub API returned response code: ${connection.responseCode}")
                return@withContext null
            }

            val jsonText = connection.inputStream.bufferedReader().use { it.readText() }
            val json = if (includeBetas) {
                val arr = JSONArray(jsonText)
                (0 until arr.length())
                    .asSequence()
                    .map { arr.getJSONObject(it) }
                    .firstOrNull { !it.optBoolean("draft", false) }
                    ?: return@withContext null
            } else {
                JSONObject(jsonText)
            }

            val tagName = json.optString("tag_name", "").removePrefix("v")
            val assets = json.optJSONArray("assets")
            val downloadUrl = assets?.let { list ->
                (0 until list.length())
                    .asSequence()
                    .map { list.getJSONObject(it) }
                    .firstOrNull { it.optString("name", "").endsWith(".apk", ignoreCase = true) }
                    ?.optString("browser_download_url")
                    ?.takeIf { it.isNotBlank() }
            }

            val isAvailable = isNewerVersion(getCurrentVersion(context), tagName)
            val info = UpdateInfo(
                versionName = tagName,
                releaseTitle = json.optString("name", "v$tagName"),
                releaseNotes = json.optString("body", ""),
                downloadUrl = downloadUrl,
                htmlUrl = json.optString("html_url", "https://github.com/zax4r0/essentialsx/releases"),
                isPreRelease = json.optBoolean("prerelease", false),
                isUpdateAvailable = isAvailable
            )
            _availableUpdate.value = if (isAvailable) info else null
            info
        } catch (e: Exception) {
            Log.e(TAG, "Failed to check for updates", e)
            null
        }
    }

    /**
     * Starts an uninterrupted background download on the process-level [downloadScope].
     * Switching tabs, dismissing the update dialog, or minimizing the app will NOT stop the download.
     */
    fun startBackgroundDownload(
        context: Context,
        update: UpdateInfo,
        onError: ((String) -> Unit)? = null
    ) {
        val downloadUrl = update.downloadUrl ?: return
        if (!canStartDownload(_downloadState.value)) return

        val appContext = context.applicationContext
        pendingAutoInstallFile = null
        _downloadState.value = DownloadState.Downloading(update.versionName, 0, 0L, 0L)
        UpdateNotifications.ensureChannel(appContext)
        UpdateNotifications.notifyProgress(appContext, update.versionName, 0, 0L, 0L)

        downloadScope.launch {
            try {
                UpdateInstaller.grantInstallPermissionsIfAvailable(appContext)
                var lastNotifiedProgress = -1
                val result = UpdateInstaller.downloadApk(appContext, downloadUrl) { progress, total, fileLength ->
                    _downloadState.value = DownloadState.Downloading(
                        versionName = update.versionName,
                        progress = progress,
                        downloadedBytes = total,
                        totalBytes = fileLength
                    )
                    if (progress != lastNotifiedProgress && (progress % 5 == 0 || progress == 100)) {
                        lastNotifiedProgress = progress
                        UpdateNotifications.notifyProgress(appContext, update.versionName, progress, total, fileLength)
                    }
                }

                when (result) {
                    is ApkDownloadResult.Error -> {
                        _downloadState.value = DownloadState.Failed(update.versionName, result.message)
                        UpdateNotifications.notifyFailed(appContext, update.versionName, result.message)
                        withContext(Dispatchers.Main) { onError?.invoke(result.message) }
                    }
                    is ApkDownloadResult.Success -> finishDownloadAndInstall(appContext, update.versionName, result.apkFile)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Background download error", e)
                val msg = "Download error: ${e.localizedMessage ?: "Unknown error"}"
                _downloadState.value = DownloadState.Failed(update.versionName, msg)
                UpdateNotifications.notifyFailed(appContext, update.versionName, msg)
                withContext(Dispatchers.Main) { onError?.invoke(msg) }
            }
        }
    }

    private suspend fun finishDownloadAndInstall(appContext: Context, versionName: String, apkFile: File) {
        // Try privileged Shizuku/Porter install first so updates succeed even if backgrounded.
        if (ShizukuHelper.hasPorterPermission()) {
            _downloadState.value = DownloadState.Installing(versionName)
            UpdateNotifications.notifyInstalling(appContext, versionName)
            val (installedViaShizuku, _) = ShizukuHelper.installApk(apkFile, ShizukuHelper.currentUserId())
            if (installedViaShizuku) return
        }

        _downloadState.value = DownloadState.ReadyToInstall(versionName, apkFile)
        UpdateNotifications.notifyReadyToInstall(appContext, versionName, apkFile)

        val activeActivity = resumedActivityRef?.get()
        if (activeActivity != null) {
            withContext(Dispatchers.Main) { installApk(activeActivity, apkFile) }
        } else {
            pendingAutoInstallFile = apkFile
        }
    }

    fun installDownloadedUpdate(context: Context) {
        val ready = _downloadState.value as? DownloadState.ReadyToInstall ?: return
        if (!ready.apkFile.exists()) return

        if (ShizukuHelper.hasPorterPermission()) {
            val appContext = context.applicationContext
            _downloadState.value = DownloadState.Installing(ready.versionName)
            UpdateNotifications.notifyInstalling(appContext, ready.versionName)
            downloadScope.launch {
                val (ok, _) = ShizukuHelper.installApk(ready.apkFile, ShizukuHelper.currentUserId())
                if (!ok) {
                    _downloadState.value = DownloadState.ReadyToInstall(ready.versionName, ready.apkFile)
                    withContext(Dispatchers.Main) {
                        installApk(resumedActivityRef?.get() ?: context, ready.apkFile)
                    }
                }
            }
            return
        }

        installApk(resumedActivityRef?.get() ?: context, ready.apkFile)
    }

    fun installApk(context: Context, file: File) = UpdateInstaller.installApk(context, file)

    /**
     * SemVer-compliant version comparison supporting pre-release suffixes (e.g. "1.1.0-beta.2" vs "1.1.0").
     * Stable releases outrank pre-releases sharing the same core [major, minor, patch] tuple.
     */
    fun isNewerVersion(current: String, latest: String): Boolean {
        val currClean = current.trim().removePrefix("v")
        val lateClean = latest.trim().removePrefix("v")
        if (currClean == lateClean) return false

        val currBaseAndPre = currClean.split("-", limit = 2)
        val lateBaseAndPre = lateClean.split("-", limit = 2)
        val currBaseParts = currBaseAndPre[0].split(".").map { it.toIntOrNull() ?: 0 }
        val lateBaseParts = lateBaseAndPre[0].split(".").map { it.toIntOrNull() ?: 0 }

        for (i in 0 until maxOf(currBaseParts.size, lateBaseParts.size)) {
            val c = currBaseParts.getOrElse(i) { 0 }
            val l = lateBaseParts.getOrElse(i) { 0 }
            if (l > c) return true
            if (l < c) return false
        }

        val currPre = currBaseAndPre.getOrNull(1)
        val latePre = lateBaseAndPre.getOrNull(1)
        if (currPre != null && latePre == null) return true
        if (currPre == null && latePre != null) return false
        if (currPre != null && latePre != null) {
            val currNums = Regex("""\d+""").findAll(currPre).mapNotNull { it.value.toIntOrNull() }.toList()
            val lateNums = Regex("""\d+""").findAll(latePre).mapNotNull { it.value.toIntOrNull() }.toList()
            for (i in 0 until maxOf(currNums.size, lateNums.size)) {
                val c = currNums.getOrElse(i) { 0 }
                val l = lateNums.getOrElse(i) { 0 }
                if (l > c) return true
                if (l < c) return false
            }
            return latePre > currPre
        }
        return false
    }
}
