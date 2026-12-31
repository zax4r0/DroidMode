package dev.zax4r0.droidmode.features.widgets

import dev.zax4r0.droidmode.features.caffeine.CaffeineController
import dev.zax4r0.droidmode.features.network.NetworkModeController

/**
 * Pure presentation model shared across DroidMode's 2×1 pill and 1×1 compact home screen widgets.
 */
data class WidgetCardModel(
    val title: String,
    val subtitle: String,
    val badge: String,
    val isActive: Boolean
)

/**
 * Pure widget state formatters kept free of Android [RemoteViews] for straightforward unit testing.
 */
internal object WidgetModels {

    fun buildCaffeineWidgetModel(
        isActive: Boolean,
        remainingSeconds: Int,
        timeoutMinutes: Int
    ): WidgetCardModel {
        val presetShort = CaffeineController.formatShortPreset(timeoutMinutes)
        return if (isActive) {
            val remainingLabel = if (timeoutMinutes == -1 || remainingSeconds < 0) {
                "Infinite (∞) awake"
            } else {
                "${CaffeineController.formatDuration(remainingSeconds)} left"
            }
            WidgetCardModel(
                title = "Caffeine • Awake",
                subtitle = remainingLabel,
                badge = presetShort,
                isActive = true
            )
        } else {
            WidgetCardModel(
                title = "Caffeine",
                subtitle = "Sleep normal • $presetShort",
                badge = presetShort,
                isActive = false
            )
        }
    }

    fun buildWifiPriorityWidgetModel(
        isEnabled: Boolean,
        connectedSsid: String?,
        inRangeCount: Int
    ): WidgetCardModel {
        return if (isEnabled) {
            val ssidPart = connectedSsid ?: "Scanning..."
            val rangePart = if (inRangeCount > 0) " • $inRangeCount in range" else ""
            WidgetCardModel(
                title = "Wi-Fi Priority • ON",
                subtitle = "$ssidPart$rangePart",
                badge = "Switch",
                isActive = true
            )
        } else {
            WidgetCardModel(
                title = "Wi-Fi Priority",
                subtitle = connectedSsid?.let { "$it • Auto off" } ?: "Auto-switch off",
                badge = "Switch",
                isActive = false
            )
        }
    }

    fun buildNetworkSimWidgetModel(
        sim: NetworkModeController.SimInfo?,
        activeSimCount: Int
    ): WidgetCardModel {
        if (sim == null) {
            return WidgetCardModel(
                title = "Network & SIM",
                subtitle = "Tap to open 5G/4G Drawer",
                badge = "5G/4G",
                isActive = false
            )
        }
        val slotNum = if (sim.slotIndex >= 0) " (Slot ${sim.slotIndex + 1})" else ""
        val badge = if (activeSimCount > 1) "SIM ⇄" else sim.currentMode.shortName
        return WidgetCardModel(
            title = "${sim.displayName}$slotNum",
            subtitle = sim.currentMode.displayName,
            badge = badge,
            isActive = true
        )
    }

    fun buildSmartNetWidgetModel(
        isEnabled: Boolean,
        status: String
    ): WidgetCardModel = WidgetCardModel(
        title = if (isEnabled) "Smart Net • ON" else "Smart Network",
        subtitle = if (isEnabled) status else "Tap to start • Open Tray",
        badge = "Tray",
        isActive = isEnabled
    )

    fun buildAppFreezerWidgetModel(selectedCount: Int, frozenCount: Int): WidgetCardModel {
        val allFrozen = selectedCount > 0 && frozenCount == selectedCount
        return WidgetCardModel(
            title = if (allFrozen) "Apps frozen" else "App Freezer",
            subtitle = if (selectedCount == 0) "Choose apps in DroidMode" else "$frozenCount/$selectedCount frozen",
            badge = if (allFrozen) "Unfreeze" else "Freeze",
            isActive = allFrozen
        )
    }
}
