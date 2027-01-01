package dev.zax4r0.droidmode

import android.app.Application
import dev.zax4r0.droidmode.features.animator.AnimatorController
import dev.zax4r0.droidmode.features.caffeine.CaffeineController
import dev.zax4r0.droidmode.features.freezer.AppFreezerController
import dev.zax4r0.droidmode.features.network.NetworkModeController
import dev.zax4r0.droidmode.features.smartnet.SmartNetworkController
import dev.zax4r0.droidmode.features.widgets.DroidModeWidgetsUpdater
import dev.zax4r0.droidmode.features.wifi.WifiPriorityController
import dev.zax4r0.droidmode.utils.ProfileHelper
import dev.zax4r0.droidmode.utils.ShizukuHelper
import dev.zax4r0.droidmode.utils.UpdateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

class DroidModeApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        val isPrivateSpace = ProfileHelper.isPrivateSpace(this)

        ShizukuHelper.init()
        AppFreezerController.init(this)
        UpdateManager.init(this)

        if (!isPrivateSpace) {
            CaffeineController.init(this)
            AnimatorController.init(this)
            WifiPriorityController.init(this)
            SmartNetworkController.init(this)
        }
        DroidModeWidgetsUpdater.updateAll(this)

        appScope.launch {
            // Wait briefly for Porter binder to attach on cold process start
            delay(600L)
            ShizukuHelper.updateState(this@DroidModeApplication)
            if (!isPrivateSpace) {
                NetworkModeController.refresh(this@DroidModeApplication)
                WifiPriorityController.refresh(scan = false)
            }
            AppFreezerController.refresh(this@DroidModeApplication)
            DroidModeWidgetsUpdater.updateAll(this@DroidModeApplication)
        }

        if (!isPrivateSpace) {
            // Isolate Private Space startup so a locked/unreachable profile never blocks u0 or widgets.
            appScope.launch {
                delay(800L)
                runCatching { AppFreezerController.refreshPrivateSpace(this@DroidModeApplication) }
            }
            // Re-sync Private Space freezer & bridge whenever Porter permission becomes granted
            // (e.g. when Porter finishes binding after the initial startup delay).
            appScope.launch {
                ShizukuHelper.hasPermission
                    .filter { it }
                    .collect {
                        runCatching { AppFreezerController.refreshPrivateSpace(this@DroidModeApplication) }
                    }
            }
        }
    }
}
