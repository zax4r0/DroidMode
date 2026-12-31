package dev.zax4r0.droidmode.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.features.network.NetworkModeController
import dev.zax4r0.droidmode.features.smartnet.SmartNetworkController
import dev.zax4r0.droidmode.ui.components.PorterScaffold
import dev.zax4r0.droidmode.ui.components.HeroAccentStyle
import dev.zax4r0.droidmode.ui.components.HeroWithFloatingTabs
import dev.zax4r0.droidmode.ui.components.rememberHeroPalette
import dev.zax4r0.droidmode.ui.theme.AppSpacing
import dev.zax4r0.droidmode.ui.theme.LocalReducedMotion
import dev.zax4r0.droidmode.ui.theme.expressiveSharedAxisTransition
import dev.zax4r0.droidmode.utils.ShizukuHelper
import kotlinx.coroutines.launch

@Composable
fun CellularScreen(
    bottomInset: Dp = 0.dp,
    initialSubTab: Int = 0,
    onMenuClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var subTab by rememberSaveable { mutableIntStateOf(initialSubTab) }
    val reducedMotion = LocalReducedMotion.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val hasPorterPermission by ShizukuHelper.hasPermission.collectAsStateWithLifecycle()
    val isNetworkLoading by NetworkModeController.isLoading.collectAsStateWithLifecycle()
    val sims by NetworkModeController.sims.collectAsStateWithLifecycle()
    val isSmartNetEnabled by SmartNetworkController.isEnabled.collectAsStateWithLifecycle()
    val smartStatus by SmartNetworkController.engineStatus.collectAsStateWithLifecycle()
    val simSnapshots by SmartNetworkController.simSnapshots.collectAsStateWithLifecycle()

    val activeSim = remember(sims) {
        val actives = sims.filter { it.isActive }
        actives.firstOrNull { it.isDefaultData } ?: actives.firstOrNull()
    }
    val bestScore = remember(simSnapshots) {
        simSnapshots.values.firstOrNull { it.isDefaultData } ?: simSnapshots.values.maxByOrNull { it.emaScore }
    }
    val palette = rememberHeroPalette(
        if (subTab == 0) HeroAccentStyle.Primary else HeroAccentStyle.Tertiary,
    )

    PorterScaffold(
        title = "Cellular & Dual SIM",
        onMenuClick = onMenuClick,
        titleBadge = if (hasPorterPermission) "Porter Ready" else null,
        actions = {
            IconButton(
                onClick = { scope.launch { NetworkModeController.refresh(context) } },
                enabled = !isNetworkLoading,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh SIMs")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            Spacer(Modifier.height(AppSpacing.ScreenTop))
            HeroWithFloatingTabs(
                label = if (subTab == 0) {
                    activeSim?.let { "${it.displayName} · Slot ${it.slotIndex + 1}" } ?: "Cellular radios"
                } else {
                    if (isSmartNetEnabled) "Smart Net active" else "Smart Net standby"
                },
                metric = if (subTab == 0) {
                    activeSim?.currentMode?.shortName ?: "${sims.size}"
                } else {
                    bestScore?.let { "${it.emaScore}" } ?: if (isSmartNetEnabled) "On" else "Off"
                },
                unit = if (subTab == 0) {
                    if (activeSim != null) "mode" else "SIMs"
                } else {
                    if (bestScore != null) "/ 100" else ""
                },
                detail = if (subTab == 0) {
                    val activeCount = sims.count { it.isActive }
                    "$activeCount active of ${sims.size} profiles · Tap below to switch"
                } else {
                    if (isSmartNetEnabled) smartStatus else "Auto 5G/4G, Dual-SIM & Wi-Fi / Data"
                },
                icon = if (subTab == 0) Icons.Rounded.SimCard else Icons.Rounded.AutoAwesome,
                badgePolygon = if (subTab == 0) MaterialShapes.Clover4Leaf else MaterialShapes.Sunny,
                palette = palette,
                dashedSignalArc = true,
                tabLabels = listOf("SIMs & 5G", "Smart Net"),
                selectedTab = subTab,
                onSelectTab = { subTab = it },
            )
            Spacer(Modifier.height(AppSpacing.HeroToContent))

            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = subTab,
                    transitionSpec = {
                        expressiveSharedAxisTransition(
                            forward = targetState >= initialState,
                            reducedMotion = reducedMotion,
                            rtl = isRtl
                        )
                    },
                    label = "cellularTabAnim"
                ) { target ->
                    when (target) {
                        0 -> SimManagerScreen(bottomInset = bottomInset, includeScaffold = false)
                        else -> SmartNetworkScreen(bottomInset = bottomInset, includeScaffold = false)
                    }
                }
            }
        }
    }
}
