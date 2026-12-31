package dev.zax4r0.droidmode.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import dev.zax4r0.droidmode.R
import java.io.File

/**
 * Notification channel and status builders for background OTA update downloads.
 */
internal object UpdateNotifications {
    private const val CHANNEL_ID = "droidmode_ota_update_channel"
    private const val NOTIFICATION_ID = 2004

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "OTA App Updates",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background download progress for DroidMode updates"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun notifyProgress(
        context: Context,
        versionName: String,
        progress: Int,
        downloadedBytes: Long,
        totalBytes: Long
    ) {
        runCatching {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val statusText = UpdateManager.formatDownloadStatus(
                UpdateManager.DownloadState.Downloading(versionName, progress, downloadedBytes, totalBytes)
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_smart_network)
                .setContentTitle("DroidMode Update")
                .setContentText(statusText)
                .setProgress(100, progress, totalBytes <= 0L)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .build()
            nm.notify(NOTIFICATION_ID, notification)
        }
    }

    fun notifyInstalling(context: Context, versionName: String) {
        runCatching {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_smart_network)
                .setContentTitle("Installing DroidMode v$versionName")
                .setContentText("Applying update in background...")
                .setProgress(100, 100, true)
                .setOngoing(true)
                .setSilent(true)
                .build()
            nm.notify(NOTIFICATION_ID, notification)
        }
    }

    fun notifyReadyToInstall(context: Context, versionName: String, file: File) {
        runCatching {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val contentUri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
            }
            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val pendingInstall = PendingIntent.getActivity(context, 0, installIntent, pendingFlags)

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_smart_network)
                .setContentTitle("Update Downloaded: v$versionName")
                .setContentText("Tap to install DroidMode v$versionName")
                .setContentIntent(pendingInstall)
                .setAutoCancel(true)
                .setOngoing(false)
                .build()
            nm.notify(NOTIFICATION_ID, notification)
        }
    }

    fun notifyFailed(context: Context, versionName: String, error: String) {
        runCatching {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_smart_network)
                .setContentTitle("Update v$versionName Failed")
                .setContentText(error)
                .setAutoCancel(true)
                .setOngoing(false)
                .build()
            nm.notify(NOTIFICATION_ID, notification)
        }
    }
}
