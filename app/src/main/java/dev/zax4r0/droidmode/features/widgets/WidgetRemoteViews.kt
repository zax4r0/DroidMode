package dev.zax4r0.droidmode.features.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import dev.zax4r0.droidmode.R
import dev.zax4r0.droidmode.features.caffeine.CaffeineController
import dev.zax4r0.droidmode.features.network.NetworkModeController
import dev.zax4r0.droidmode.features.network.NetworkModeDrawerActivity
import dev.zax4r0.droidmode.features.smartnet.SmartNetworkController
import dev.zax4r0.droidmode.features.wifi.WifiPriorityController

/**
 * [RemoteViews] and [PendingIntent] factories for all DroidMode home screen widgets.
 */
internal object WidgetRemoteViews {

    fun buildResponsiveRemoteViews(
        context: Context,
        iconRes: Int,
        model: WidgetCardModel,
        rootPendingIntent: PendingIntent,
        badgePendingIntent: PendingIntent,
        pillLayoutRes: Int = R.layout.widget_pill_card
    ): RemoteViews {
        val normal = buildPillRemoteViews(context, iconRes, model, rootPendingIntent, badgePendingIntent, pillLayoutRes)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val compact = buildCompactRemoteViews(context, iconRes, model, rootPendingIntent)
            return RemoteViews(
                mapOf(
                    android.util.SizeF(40f, 40f) to compact,
                    android.util.SizeF(110f, 40f) to normal
                )
            )
        }
        return normal
    }

    fun buildControlBarRemoteViews(context: Context): RemoteViews {
        val caffActive = CaffeineController.isActive.value
        val caffSub = if (caffActive) {
            val rem = CaffeineController.remainingSecondsFlow.value
            if (CaffeineController.selectedTimeout.value == -1 || rem < 0) "∞ Awake"
            else CaffeineController.formatDuration(rem)
        } else {
            "Off (${CaffeineController.formatShortPreset(CaffeineController.selectedTimeout.value)})"
        }

        val smartActive = SmartNetworkController.isEnabled.value
        val smartSub = if (smartActive) "Active" else "Off"

        val defaultSim = NetworkModeController.getDefaultTargetSim()
        val netLabel = defaultSim?.displayName ?: "Network"
        val netSub = defaultSim?.currentMode?.shortName ?: "5G/4G"

        val wifiActive = WifiPriorityController.isEnabled.value
        val connectedWifi = WifiPriorityController.connectedSsid.value
        val wifiSub = when {
            wifiActive && !connectedWifi.isNullOrBlank() -> connectedWifi
            wifiActive -> "Active"
            else -> "Off"
        }

        return RemoteViews(context.packageName, R.layout.widget_control_bar).apply {
            setInt(
                R.id.bar_btn_caffeine,
                "setBackgroundResource",
                if (caffActive) R.drawable.bg_widget_chip_active else R.drawable.bg_widget_chip
            )
            setTextViewText(R.id.bar_sub_caffeine, caffSub)
            setOnClickPendingIntent(
                R.id.bar_btn_caffeine,
                broadcastPendingIntent(context, DroidModeBarWidgetProvider::class.java, DroidModeWidgetsUpdater.ACTION_CAFFEINE_TOGGLE, 501)
            )

            setInt(
                R.id.bar_btn_smartnet,
                "setBackgroundResource",
                if (smartActive) R.drawable.bg_widget_chip_active else R.drawable.bg_widget_chip
            )
            setTextViewText(R.id.bar_sub_smartnet, smartSub)
            setOnClickPendingIntent(
                R.id.bar_btn_smartnet,
                broadcastPendingIntent(context, DroidModeBarWidgetProvider::class.java, DroidModeWidgetsUpdater.ACTION_SMARTNET_TOGGLE, 502)
            )

            setInt(
                R.id.bar_btn_network,
                "setBackgroundResource",
                if (defaultSim != null) R.drawable.bg_widget_chip_active else R.drawable.bg_widget_chip
            )
            setTextViewText(R.id.bar_label_network, netLabel)
            setTextViewText(R.id.bar_sub_network, netSub)
            setOnClickPendingIntent(
                R.id.bar_btn_network,
                activityPendingIntent(context, NetworkModeDrawerActivity::class.java, 503)
            )

            setInt(
                R.id.bar_btn_wifi,
                "setBackgroundResource",
                if (wifiActive) R.drawable.bg_widget_chip_active else R.drawable.bg_widget_chip
            )
            setTextViewText(R.id.bar_sub_wifi, wifiSub)
            setOnClickPendingIntent(
                R.id.bar_btn_wifi,
                broadcastPendingIntent(context, DroidModeBarWidgetProvider::class.java, DroidModeWidgetsUpdater.ACTION_WIFI_PRIORITY_TOGGLE, 504)
            )
        }
    }

    fun broadcastPendingIntent(
        context: Context,
        receiverClass: Class<out AppWidgetProvider>,
        action: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, receiverClass).apply { this.action = action }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        return PendingIntent.getBroadcast(context, requestCode, intent, flags)
    }

    fun activityPendingIntent(
        context: Context,
        activityClass: Class<*>,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, activityClass).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        return PendingIntent.getActivity(context, requestCode, intent, piFlags)
    }

    private fun buildCompactRemoteViews(
        context: Context,
        iconRes: Int,
        model: WidgetCardModel,
        rootPendingIntent: PendingIntent
    ): RemoteViews = RemoteViews(context.packageName, R.layout.widget_icon_card).apply {
        setInt(
            R.id.widget_root,
            "setBackgroundResource",
            if (model.isActive) R.drawable.bg_widget_active else R.drawable.bg_widget_surface
        )
        setImageViewResource(R.id.widget_icon, iconRes)
        if (model.badge.isNotBlank()) {
            setViewVisibility(R.id.widget_badge, View.VISIBLE)
            setTextViewText(R.id.widget_badge, model.badge)
        } else {
            setViewVisibility(R.id.widget_badge, View.GONE)
        }
        setOnClickPendingIntent(R.id.widget_root, rootPendingIntent)
    }

    private fun buildPillRemoteViews(
        context: Context,
        iconRes: Int,
        model: WidgetCardModel,
        rootPendingIntent: PendingIntent,
        badgePendingIntent: PendingIntent,
        layoutRes: Int
    ): RemoteViews = RemoteViews(context.packageName, layoutRes).apply {
        setInt(
            R.id.widget_root,
            "setBackgroundResource",
            if (model.isActive) R.drawable.bg_widget_active else R.drawable.bg_widget_surface
        )
        setImageViewResource(R.id.widget_icon, iconRes)
        setTextViewText(R.id.widget_title, model.title)
        setTextViewText(R.id.widget_subtitle, model.subtitle)
        if (model.badge.isNotBlank()) {
            setViewVisibility(R.id.widget_badge, View.VISIBLE)
            setTextViewText(R.id.widget_badge, model.badge)
        } else {
            setViewVisibility(R.id.widget_badge, View.GONE)
        }
        setOnClickPendingIntent(R.id.widget_root, rootPendingIntent)
        setOnClickPendingIntent(R.id.widget_badge, badgePendingIntent)
    }
}
