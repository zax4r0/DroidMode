package dev.zax4r0.droidmode.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import dev.zax4r0.droidmode.R
import dev.zax4r0.droidmode.features.animator.AnimatorController
import dev.zax4r0.droidmode.features.caffeine.CaffeineController
import dev.zax4r0.droidmode.features.freezer.AppFreezerController
import dev.zax4r0.droidmode.features.network.NetworkModeController
import dev.zax4r0.droidmode.features.smartnet.SmartNetworkController
import dev.zax4r0.droidmode.features.wifi.WifiPriorityController
import dev.zax4r0.droidmode.ui.components.ExpressiveStatus
import dev.zax4r0.droidmode.ui.components.ExpressiveStatusBanner
import dev.zax4r0.droidmode.ui.components.HeroAccentStyle
import dev.zax4r0.droidmode.ui.components.HeroWithFloatingTabs
import dev.zax4r0.droidmode.ui.components.PorterScaffold
import dev.zax4r0.droidmode.ui.components.rememberHeroPalette
import dev.zax4r0.droidmode.ui.theme.AppSpacing
import dev.zax4r0.droidmode.utils.ShizukuHelper
import dev.zax4r0.droidmode.utils.UpdateManager
import kotlinx.coroutines.launch

/**
 * Primary dashboard summarizing active DroidMode modules with a floating tab filter
 * (`All`, `Network`, `Focus`) anchored beneath the expressive hero card.
 */
@Composable
fun HomeScreen(
    bottomInset: Dp = 0.dp,
    onNavigateToTab: (Int) -> Unit = {},
    onOpenFreezer: () -> Unit = {},
    onMenuClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isPorterRunning by ShizukuHelper.isAvailable.collectAsStateWithLifecycle()
    val hasPorterPermission by ShizukuHelper.hasPermission.collectAsStateWithLifecycle()

    val isSmartNetEnabled by SmartNetworkController.isEnabled.collectAsStateWithLifecycle()
    val autoWifiData by SmartNetworkController.autoWifiDataEnabled.collectAsStateWithLifecycle()
    val auto5g4g by SmartNetworkController.auto5g4gEnabled.collectAsStateWithLifecycle()
    val autoSimSwitch by SmartNetworkController.autoSimSwitchEnabled.collectAsStateWithLifecycle()
    val smartStatus by SmartNetworkController.engineStatus.collectAsStateWithLifecycle()

    val isWifiAutoEnabled by WifiPriorityController.isEnabled.collectAsStateWithLifecycle()
    val connectedWifi by WifiPriorityController.connectedSsid.collectAsStateWithLifecycle()
    val savedWifis by WifiPriorityController.networks.collectAsStateWithLifecycle()
    val inRangeWifis by WifiPriorityController.inRange.collectAsStateWithLifecycle()

    val sims by NetworkModeController.sims.collectAsStateWithLifecycle()
    val isNetworkLoading by NetworkModeController.isLoading.collectAsStateWithLifecycle()

    val isCaffeineActive by CaffeineController.isActive.collectAsStateWithLifecycle()
    val caffeineRemaining by CaffeineController.remainingSecondsFlow.collectAsStateWithLifecycle()
    val caffeineTimeout by CaffeineController.selectedTimeout.collectAsStateWithLifecycle()
    val caffeineAbortScreenOff by CaffeineController.abortOnScreenOff.collectAsStateWithLifecycle()

    val freezableApps by AppFreezerController.apps.collectAsStateWithLifecycle()
    val selectedFreezerApps = remember(freezableApps) { freezableApps.filter { it.isSelected } }
    val frozenAppCount = remember(selectedFreezerApps) { selectedFreezerApps.count { it.isFrozen } }

    val windowScale by AnimatorController.windowScale.collectAsStateWithLifecycle()
    val transitionScale by AnimatorController.transitionScale.collectAsStateWithLifecycle()
    val animatorScale by AnimatorController.animatorScale.collectAsStateWithLifecycle()
    val isAnimatorLinked by AnimatorController.isLinked.collectAsStateWithLifecycle()
    var showAnimatorSliders by remember { mutableStateOf(false) }

    val availableUpdate by UpdateManager.availableUpdate.collectAsStateWithLifecycle()
    val downloadState by UpdateManager.downloadState.collectAsStateWithLifecycle()
    var homeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = All, 1 = Network, 2 = Focus

    LaunchedEffect(hasPorterPermission) {
        ShizukuHelper.updateState(context)
        NetworkModeController.refresh(context)
        WifiPriorityController.refresh()
    }

    val activeSim = remember(sims) {
        val actives = sims.filter { it.isActive }
        actives.firstOrNull { it.isDefaultData } ?: actives.firstOrNull()
    }
    val activeModulesCount = remember(isSmartNetEnabled, isWifiAutoEnabled, frozenAppCount, isCaffeineActive, windowScale) {
        listOf(
            isSmartNetEnabled,
            isWifiAutoEnabled,
            frozenAppCount > 0,
            isCaffeineActive,
            windowScale != 1.0f,
        ).count { it }
    }
    val heroPalette = rememberHeroPalette(
        when (homeTab) {
            1 -> HeroAccentStyle.Primary
            2 -> HeroAccentStyle.Tertiary
            else -> if (hasPorterPermission) HeroAccentStyle.Primary else HeroAccentStyle.Tertiary
        },
    )

    PorterScaffold(
        title = stringResource(R.string.app_name),
        onMenuClick = onMenuClick,
        titleBadge = if (hasPorterPermission) "Porter Ready" else null,
        actions = {
            IconButton(
                onClick = { onNavigateToTab(4) },
                modifier = Modifier.size(AppSpacing.TouchTargetMin),
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings & About")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(top = padding.calculateTopPadding())
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
            contentPadding = PaddingValues(
                top = AppSpacing.ScreenTop,
                bottom = padding.calculateBottomPadding() + bottomInset + AppSpacing.ScreenBottom,
            ),
        ) {
            item(key = "home_hero_tabs") {
                val hero = when (homeTab) {
                    1 -> HeroTuple(
                        label = "Active radio",
                        metric = activeSim?.currentMode?.shortName ?: if (connectedWifi != null) "Wi-Fi" else "Idle",
                        unit = if (connectedWifi != null && activeSim != null) "· Wi-Fi" else "",
                        detail = connectedWifi ?: activeSim?.displayName ?: "Configure SIMs & Wi-Fi below",
                        icon = Icons.Rounded.CellTower,
                        polygon = MaterialShapes.Sunny,
                        dashed = true,
                    )
                    2 -> HeroTuple(
                        label = if (isCaffeineActive) "Caffeine active" else "Focus & speed",
                        metric = when {
                            isCaffeineActive -> CaffeineController.formatDuration(caffeineRemaining)
                            frozenAppCount > 0 -> "$frozenAppCount"
                            else -> if (windowScale == 0f) "Off" else "${windowScale}x"
                        },
                        unit = when {
                            isCaffeineActive -> ""
                            frozenAppCount > 0 -> "frozen"
                            else -> "speed"
                        },
                        detail = "$frozenAppCount/${selectedFreezerApps.size} frozen · Anim ${if (windowScale == 0f) "Off" else "${windowScale}x"}",
                        icon = if (isCaffeineActive) Icons.Rounded.LocalCafe else Icons.Rounded.AcUnit,
                        polygon = MaterialShapes.SoftBurst,
                        dashed = false,
                    )
                    else -> HeroTuple(
                        label = "DroidMode status",
                        metric = "$activeModulesCount",
                        unit = "of 5 active",
                        detail = if (hasPorterPermission) {
                            "Porter · ${activeSim?.displayName ?: "${savedWifis.size} Wi-Fi saved"}"
                        } else {
                            "Connect Porter for system controls"
                        },
                        icon = Icons.Rounded.AutoAwesome,
                        polygon = MaterialShapes.Cookie12Sided,
                        dashed = true,
                    )
                }
                HeroWithFloatingTabs(
                    label = hero.label,
                    metric = hero.metric,
                    unit = hero.unit,
                    detail = hero.detail,
                    icon = hero.icon,
                    badgePolygon = hero.polygon,
                    palette = heroPalette,
                    dashedSignalArc = hero.dashed,
                    tabLabels = listOf("All", "Network", "Focus"),
                    selectedTab = homeTab,
                    onSelectTab = { homeTab = it },
                )
                Spacer(Modifier.height(AppSpacing.HeroToContent - AppSpacing.ItemGap))
            }

            if (!hasPorterPermission) {
                item(key = "porter_warning") {
                    ExpressiveStatusBanner(
                        title = if (!isPorterRunning) "Porter is not running" else "Permission required",
                        summary = if (!isPorterRunning) {
                            "Tap to open Porter and unlock system controls"
                        } else {
                            "Tap to grant Porter permission"
                        },
                        status = if (!isPorterRunning) ExpressiveStatus.Error else ExpressiveStatus.Warning,
                        onClick = { ShizukuHelper.requestPermission(context) },
                    )
                }
            }

            if (downloadState !is UpdateManager.DownloadState.Idle || availableUpdate?.isUpdateAvailable == true) {
                item(key = "ota_banner") {
                    OtaQuickBannerCard(
                        availableUpdate = availableUpdate,
                        downloadState = downloadState,
                        onOpenSettings = { onNavigateToTab(4) },
                        onInstall = { UpdateManager.installDownloadedUpdate(context) },
                        onStartDownload = { upd -> UpdateManager.startBackgroundDownload(context, upd) },
                    )
                }
            }

            if (homeTab == 0 || homeTab == 1) {
                item(key = "bento_smart_net") {
                    SmartNetworkHomeCard(
                        isEnabled = isSmartNetEnabled,
                        hasPorterPermission = hasPorterPermission,
                        smartStatus = smartStatus,
                        autoWifiData = autoWifiData,
                        auto5g4g = auto5g4g,
                        autoSimSwitch = autoSimSwitch,
                        onOpen = { onNavigateToTab(2) },
                    )
                }
                item(key = "bento_wifi") {
                    WifiPriorityHomeCard(
                        isWifiAutoEnabled = isWifiAutoEnabled,
                        hasPorterPermission = hasPorterPermission,
                        connectedWifi = connectedWifi,
                        savedWifis = savedWifis,
                        inRangeWifis = inRangeWifis,
                        onOpen = { onNavigateToTab(3) },
                        onPromote = { ssid ->
                            scope.launch { WifiPriorityController.moveToTopAndConnect(context, ssid) }
                        },
                    )
                }
                item(key = "bento_sim") {
                    SimNetworkHomeCard(
                        sims = sims,
                        hasPorterPermission = hasPorterPermission,
                        isNetworkLoading = isNetworkLoading,
                        onOpen = { onNavigateToTab(2) },
                        onSetDefaultData = { subId ->
                            scope.launch { NetworkModeController.setDefaultDataSubId(context, subId) }
                        },
                        onSetMode = { sim, mode ->
                            scope.launch { NetworkModeController.setModeForSim(context, sim, mode) }
                        },
                    )
                }
            }

            if (homeTab == 0 || homeTab == 2) {
                item(key = "bento_app_freezer") {
                    AppFreezerHomeCard(
                        selectedCount = selectedFreezerApps.size,
                        frozenCount = frozenAppCount,
                        hasPorterPermission = hasPorterPermission,
                        onOpenFreezer = onOpenFreezer,
                        onFreezeAll = { scope.launch { AppFreezerController.freezeAll(context) } },
                        onThawAll = { scope.launch { AppFreezerController.unfreezeAll(context) } },
                    )
                }
                item(key = "bento_caffeine") {
                    CaffeineHomeCard(
                        isActive = isCaffeineActive,
                        remainingSeconds = caffeineRemaining,
                        selectedTimeout = caffeineTimeout,
                        abortOnScreenOff = caffeineAbortScreenOff,
                    )
                }
                item(key = "bento_animator") {
                    AnimationSpeedHomeCard(
                        windowScale = windowScale,
                        transitionScale = transitionScale,
                        animatorScale = animatorScale,
                        isLinked = isAnimatorLinked,
                        showSliders = showAnimatorSliders,
                        onToggleSliders = { showAnimatorSliders = !showAnimatorSliders },
                    )
                }
            }
        }
    }
}

private data class HeroTuple(
    val label: String,
    val metric: String,
    val unit: String,
    val detail: String,
    val icon: ImageVector,
    val polygon: RoundedPolygon,
    val dashed: Boolean,
)
