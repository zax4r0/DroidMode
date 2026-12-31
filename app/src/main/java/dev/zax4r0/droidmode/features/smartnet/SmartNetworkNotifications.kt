package dev.zax4r0.droidmode.features.smartnet

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import dev.zax4r0.droidmode.MainActivity
import dev.zax4r0.droidmode.R

/**
 * Notification channel and ongoing status builder for [SmartNetworkService].
 */
internal object SmartNetworkNotifications {
    const val CHANNEL_ID = "smart_network_engine_channel"
    const val NOTIFICATION_ID = 2003
    const val ACTION_STOP = "action_stop_smart_network"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.smart_net_notif_channel),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
        }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    fun update(context: Context, content: String) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID, build(context, content))
    }

    fun build(context: Context, content: String): Notification {
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val launchPending = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, SmartNetworkService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            context,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_smart_network)
            .setContentTitle(context.getString(R.string.smart_net_notif_title))
            .setContentText(content)
            .setContentIntent(launchPending)
            .addAction(0, context.getString(R.string.smart_net_notif_stop), stopPending)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }
}
