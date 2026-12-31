package dev.zax4r0.droidmode.features.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import dev.zax4r0.droidmode.R
import dev.zax4r0.droidmode.features.caffeine.CaffeineController
import dev.zax4r0.droidmode.features.freezer.AppFreezerController
import dev.zax4r0.droidmode.features.network.NetworkModeController
import dev.zax4r0.droidmode.features.network.NetworkModeDrawerActivity
import dev.zax4r0.droidmode.features.smartnet.SmartNetworkController
import dev.zax4r0.droidmode.features.smartnet.SmartNetworkDrawerActivity
import dev.zax4r0.droidmode.features.wifi.WifiPriorityController
import dev.zax4r0.droidmode.utils.ProfileHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Central dispatcher and updater for all DroidMode home screen widgets.
 * Pure model builders live in [WidgetModels] and RemoteViews builders in [WidgetRemoteViews].
 */
object DroidModeWidgetsUpdater {

    const val ACTION_CAFFEINE_TOGGLE = "dev.zax4r0.droidmode.widget.ACTION_CAFFEINE_TOGGLE"
    const val ACTION_CAFFEINE_CYCLE = "dev.zax4r0.droidmode.widget.ACTION_CAFFEINE_CYCLE"
    const val ACTION_SMARTNET_TOGGLE = "dev.zax4r0.droidmode.widget.ACTION_SMARTNET_TOGGLE"
    const val ACTION_SMARTNET_TRAY = "dev.zax4r0.droidmode.widget.ACTION_SMARTNET_TRAY"
    const val ACTION_NETWORK_DRAWER = "dev.zax4r0.droidmode.widget.ACTION_NETWORK_DRAWER"
    const val ACTION_SIM_SWITCH = "dev.zax4r0.droidmode.widget.ACTION_SIM_SWITCH"
    const val ACTION_WIFI_PRIORITY_TOGGLE = "dev.zax4r0.droidmode.widget.ACTION_WIFI_PRIORITY_TOGGLE"
    const val ACTION_WIFI_PRIORITY_SWITCH_NOW = "dev.zax4r0.droidmode.widget.ACTION_WIFI_PRIORITY_SWITCH_NOW"
    const val ACTION_APP_FREEZER_TOGGLE = "dev.zax4r0.droidmode.widget.ACTION_APP_FREEZER_TOGGLE"

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    fun buildCaffeineWidgetModel(
        isActive: Boolean,
        remainingSeconds: Int,
        timeoutMinutes: Int
    ): WidgetCardModel = WidgetModels.buildCaffeineWidgetModel(isActive, remainingSeconds, timeoutMinutes)

    fun buildWifiPriorityWidgetModel(
        isEnabled: Boolean,
        connectedSsid: String?,
        inRangeCount: Int
    ): WidgetCardModel = WidgetModels.buildWifiPriorityWidgetModel(isEnabled, connectedSsid, inRangeCount)

    fun buildNetworkSimWidgetModel(
        sim: NetworkModeController.SimInfo?,
        activeSimCount: Int
    ): WidgetCardModel = WidgetModels.buildNetworkSimWidgetModel(sim, activeSimCount)

    fun buildSmartNetWidgetModel(
        isEnabled: Boolean,
        status: String
    ): WidgetCardModel = WidgetModels.buildSmartNetWidgetModel(isEnabled, status)

    fun handleAction(context: Context, intent: Intent) {
        val appCtx = context.applicationContext
        if (ProfileHelper.isPrivateSpace(appCtx) && intent.action != ACTION_APP_FREEZER_TOGGLE) {
            return
        }
        when (intent.action) {
            ACTION_CAFFEINE_TOGGLE -> {
                CaffeineController.init(appCtx)
                CaffeineController.toggle(appCtx)
                updateAll(appCtx)
            }
            ACTION_CAFFEINE_CYCLE -> {
                CaffeineController.init(appCtx)
                CaffeineController.cycleTimeout(appCtx)
                updateAll(appCtx)
            }
            ACTION_SMARTNET_TOGGLE -> {
                SmartNetworkController.init(appCtx)
                SmartNetworkController.toggle(appCtx)
                updateAll(appCtx)
            }
            ACTION_SMARTNET_TRAY -> {
                val trayIntent = Intent(appCtx, SmartNetworkDrawerActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                runCatching { appCtx.startActivity(trayIntent) }
            }
            ACTION_NETWORK_DRAWER -> {
                val drawerIntent = Intent(appCtx, NetworkModeDrawerActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                runCatching { appCtx.startActivity(drawerIntent) }
            }
            ACTION_SIM_SWITCH -> scope.launch {
                if (NetworkModeController.sims.value.isEmpty()) NetworkModeController.refresh(appCtx)
                if (NetworkModeController.sims.value.count { it.isActive } > 1) {
                    NetworkModeController.toggleDefaultDataSim(appCtx)
                } else {
                    NetworkModeController.toggleDefaultDataSimMode(appCtx)
                }
                updateAll(appCtx)
            }
            ACTION_WIFI_PRIORITY_TOGGLE -> {
                WifiPriorityController.init(appCtx)
                val next = !WifiPriorityController.isEnabled.value
                WifiPriorityController.setEnabled(appCtx, next)
                if (next) {
                    scope.launch {
                        WifiPriorityController.switchToHighestPriorityNow()
                        updateAll(appCtx)
                    }
                }
                updateAll(appCtx)
            }
            ACTION_WIFI_PRIORITY_SWITCH_NOW -> {
                WifiPriorityController.init(appCtx)
                scope.launch {
                    WifiPriorityController.switchToHighestPriorityNow()
                    updateAll(appCtx)
                }
            }
            ACTION_APP_FREEZER_TOGGLE -> {
                AppFreezerController.init(appCtx)
                scope.launch {
                    AppFreezerController.refresh(appCtx)
                    AppFreezerController.performBulkAction(appCtx)
                    updateAll(appCtx)
                }
            }
        }
    }

    fun updateAll(context: Context) {
        runCatching {
            val appCtx = context.applicationContext
            val mgr = AppWidgetManager.getInstance(appCtx)
            if (ProfileHelper.isPrivateSpace(appCtx)) {
                updateAppFreezerWidgets(appCtx, mgr)
                return
            }
            updateCaffeineWidgets(appCtx, mgr)
            updateSmartNetWidgets(appCtx, mgr)
            updateNetworkSimWidgets(appCtx, mgr)
            updateWifiPriorityWidgets(appCtx, mgr)
            updateBarWidgets(appCtx, mgr)
            updateAppFreezerWidgets(appCtx, mgr)
        }
    }

    fun updateCaffeineWidgets(context: Context, mgr: AppWidgetManager = AppWidgetManager.getInstance(context)) {
        val ids = mgr.getAppWidgetIds(ComponentName(context, CaffeineWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val model = buildCaffeineWidgetModel(
            isActive = CaffeineController.isActive.value,
            remainingSeconds = CaffeineController.remainingSecondsFlow.value,
            timeoutMinutes = CaffeineController.selectedTimeout.value
        )
        for (id in ids) {
            mgr.updateAppWidget(
                id,
                WidgetRemoteViews.buildResponsiveRemoteViews(
                    context, R.drawable.ic_coffee, model,
                    WidgetRemoteViews.broadcastPendingIntent(context, CaffeineWidgetProvider::class.java, ACTION_CAFFEINE_TOGGLE, 101),
                    WidgetRemoteViews.broadcastPendingIntent(context, CaffeineWidgetProvider::class.java, ACTION_CAFFEINE_CYCLE, 102)
                )
            )
        }
    }

    fun updateSmartNetWidgets(context: Context, mgr: AppWidgetManager = AppWidgetManager.getInstance(context)) {
        val ids = mgr.getAppWidgetIds(ComponentName(context, SmartNetworkWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val model = buildSmartNetWidgetModel(
            isEnabled = SmartNetworkController.isEnabled.value,
            status = SmartNetworkController.engineStatus.value
        )
        for (id in ids) {
            mgr.updateAppWidget(
                id,
                WidgetRemoteViews.buildResponsiveRemoteViews(
                    context, R.drawable.ic_smart_network, model,
                    WidgetRemoteViews.broadcastPendingIntent(context, SmartNetworkWidgetProvider::class.java, ACTION_SMARTNET_TOGGLE, 201),
                    WidgetRemoteViews.activityPendingIntent(context, SmartNetworkDrawerActivity::class.java, 202)
                )
            )
        }
    }

    fun updateNetworkSimWidgets(context: Context, mgr: AppWidgetManager = AppWidgetManager.getInstance(context)) {
        val ids = mgr.getAppWidgetIds(ComponentName(context, NetworkSimWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val activeSims = NetworkModeController.sims.value.filter { it.isActive }
        val model = buildNetworkSimWidgetModel(NetworkModeController.getDefaultTargetSim(), activeSims.size)
        for (id in ids) {
            mgr.updateAppWidget(
                id,
                WidgetRemoteViews.buildResponsiveRemoteViews(
                    context, R.drawable.ic_signal_cellular, model,
                    WidgetRemoteViews.activityPendingIntent(context, NetworkModeDrawerActivity::class.java, 301),
                    WidgetRemoteViews.broadcastPendingIntent(context, NetworkSimWidgetProvider::class.java, ACTION_SIM_SWITCH, 302)
                )
            )
        }
    }

    fun updateWifiPriorityWidgets(context: Context, mgr: AppWidgetManager = AppWidgetManager.getInstance(context)) {
        val ids = mgr.getAppWidgetIds(ComponentName(context, WifiPriorityWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val model = buildWifiPriorityWidgetModel(
            isEnabled = WifiPriorityController.isEnabled.value,
            connectedSsid = WifiPriorityController.connectedSsid.value,
            inRangeCount = WifiPriorityController.inRange.value.size
        )
        for (id in ids) {
            mgr.updateAppWidget(
                id,
                WidgetRemoteViews.buildResponsiveRemoteViews(
                    context, R.drawable.ic_wifi, model,
                    WidgetRemoteViews.broadcastPendingIntent(context, WifiPriorityWidgetProvider::class.java, ACTION_WIFI_PRIORITY_TOGGLE, 401),
                    WidgetRemoteViews.broadcastPendingIntent(context, WifiPriorityWidgetProvider::class.java, ACTION_WIFI_PRIORITY_SWITCH_NOW, 402)
                )
            )
        }
    }

    fun updateBarWidgets(context: Context, mgr: AppWidgetManager = AppWidgetManager.getInstance(context)) {
        val ids = mgr.getAppWidgetIds(ComponentName(context, DroidModeBarWidgetProvider::class.java))
        if (ids.isEmpty()) return
        for (id in ids) {
            mgr.updateAppWidget(id, WidgetRemoteViews.buildControlBarRemoteViews(context))
        }
    }

    fun updateAppFreezerWidgets(context: Context, mgr: AppWidgetManager = AppWidgetManager.getInstance(context)) {
        val ids = mgr.getAppWidgetIds(ComponentName(context, AppFreezerWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val selected = AppFreezerController.apps.value.filter { it.isSelected }
        val model = WidgetModels.buildAppFreezerWidgetModel(selected.size, selected.count { it.isFrozen })
        for (id in ids) {
            val pending = WidgetRemoteViews.broadcastPendingIntent(
                context, AppFreezerWidgetProvider::class.java, ACTION_APP_FREEZER_TOGGLE, 601
            )
            mgr.updateAppWidget(
                id,
                WidgetRemoteViews.buildResponsiveRemoteViews(
                    context, R.drawable.ic_freezer, model, pending, pending, R.layout.widget_app_freezer_pill
                )
            )
        }
    }

    fun requestPinWidget(
        context: Context,
        providerClass: Class<out AppWidgetProvider>,
        label: String
    ) {
        val mgr = AppWidgetManager.getInstance(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && mgr.isRequestPinAppWidgetSupported) {
            val provider = ComponentName(context, providerClass)
            val extras = Bundle().apply {
                if (providerClass == AppFreezerWidgetProvider::class.java) {
                    val selected = AppFreezerController.apps.value.filter { it.isSelected }
                    val model = WidgetModels.buildAppFreezerWidgetModel(selected.size, selected.count { it.isFrozen })
                    val pending = WidgetRemoteViews.broadcastPendingIntent(
                        context, providerClass, ACTION_APP_FREEZER_TOGGLE, 601
                    )
                    putParcelable(
                        AppWidgetManager.EXTRA_APPWIDGET_PREVIEW,
                        WidgetRemoteViews.buildResponsiveRemoteViews(
                            context, R.drawable.ic_freezer, model, pending, pending, R.layout.widget_app_freezer_pill
                        )
                    )
                }
            }
            if (!mgr.requestPinAppWidget(provider, extras, null)) {
                showManualPinToast(context, label)
            }
        } else {
            showManualPinToast(context, label)
        }
    }

    private fun showManualPinToast(context: Context, label: String) {
        Toast.makeText(
            context,
            "Long-press your Home Screen → Widgets → DroidMode to add $label",
            Toast.LENGTH_LONG
        ).show()
    }
}

abstract class BaseDroidModeWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        DroidModeWidgetsUpdater.updateAll(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action?.startsWith("dev.zax4r0.droidmode.widget.") == true) {
            DroidModeWidgetsUpdater.handleAction(context, intent)
        }
    }
}

class CaffeineWidgetProvider : BaseDroidModeWidgetProvider()
class SmartNetworkWidgetProvider : BaseDroidModeWidgetProvider()
class NetworkSimWidgetProvider : BaseDroidModeWidgetProvider()
class WifiPriorityWidgetProvider : BaseDroidModeWidgetProvider()
class DroidModeBarWidgetProvider : BaseDroidModeWidgetProvider()
class AppFreezerWidgetProvider : BaseDroidModeWidgetProvider()
