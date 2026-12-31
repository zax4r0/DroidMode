package dev.zax4r0.droidmode.utils

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Result of streaming an OTA APK release asset to app storage.
 */
internal sealed interface ApkDownloadResult {
    data class Success(val apkFile: File) : ApkDownloadResult
    data class Error(val message: String) : ApkDownloadResult
}

/**
 * Handles OTA APK streaming (with redirect handling), integrity checking, and launching
 * Android's package installer via [FileProvider] or Porter.
 */
internal object UpdateInstaller {
    private const val TAG = "UpdateInstaller"
    private const val MIN_VALID_APK_BYTES = 50_000L
    private const val MAX_REDIRECTS = 6

    fun grantInstallPermissionsIfAvailable(appContext: Context) {
        if (!ShizukuHelper.hasPorterPermission()) return
        val userId = ShizukuHelper.currentUserId()
        ShizukuHelper.runCommand("pm grant --user $userId ${appContext.packageName} android.permission.POST_NOTIFICATIONS")
        ShizukuHelper.runCommand("appops set --user $userId ${appContext.packageName} REQUEST_INSTALL_PACKAGES allow")
    }

    fun downloadApk(
        appContext: Context,
        downloadUrl: String,
        onProgress: (progress: Int, downloadedBytes: Long, totalBytes: Long) -> Unit
    ): ApkDownloadResult {
        var currentUrl = URL(downloadUrl)
        var connection: HttpURLConnection
        var status: Int
        var redirects = 0

        while (true) {
            connection = (currentUrl.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 30000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "DroidMode-App")
                setRequestProperty("Accept", "application/octet-stream")
            }
            status = connection.responseCode
            val isRedirect = status == HttpURLConnection.HTTP_MOVED_TEMP ||
                status == HttpURLConnection.HTTP_MOVED_PERM ||
                status == HttpURLConnection.HTTP_SEE_OTHER ||
                status == 307 ||
                status == 308
            if (isRedirect && redirects < MAX_REDIRECTS) {
                val location = connection.getHeaderField("Location") ?: break
                currentUrl = URL(currentUrl, location)
                redirects++
            } else {
                break
            }
        }

        if (status != HttpURLConnection.HTTP_OK) {
            return ApkDownloadResult.Error("Download failed: Server returned HTTP $status")
        }

        val fileLength = connection.contentLengthLong.coerceAtLeast(0L)
        val downloadDir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: appContext.cacheDir
        val destinationFile = File(downloadDir, "DroidMode_update.apk")
        if (destinationFile.exists()) destinationFile.delete()

        connection.inputStream.use { input ->
            FileOutputStream(destinationFile).use { output ->
                val data = ByteArray(16 * 1024)
                var total = 0L
                var count: Int
                while (input.read(data).also { count = it } != -1) {
                    total += count
                    output.write(data, 0, count)
                    val progress = if (fileLength > 0L) {
                        ((total * 100L) / fileLength).toInt().coerceIn(0, 100)
                    } else {
                        0
                    }
                    onProgress(progress, total, fileLength)
                }
                output.flush()
            }
        }

        if (!destinationFile.exists() || destinationFile.length() < MIN_VALID_APK_BYTES) {
            return ApkDownloadResult.Error("Downloaded APK file is incomplete or corrupted")
        }
        return ApkDownloadResult.Success(destinationFile)
    }

    fun installApk(context: Context, file: File) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                val unknownSourcesIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(unknownSourcesIntent)
                return
            }

            val contentUri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(installIntent)
        }.onFailure { e ->
            Log.e(TAG, "Install launch failed", e)
        }
    }
}
