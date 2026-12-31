package dev.zax4r0.droidmode.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.R
import dev.zax4r0.droidmode.features.animator.AnimatorController
import dev.zax4r0.droidmode.features.caffeine.CaffeineController
import dev.zax4r0.droidmode.features.freezer.AppFreezerController
import dev.zax4r0.droidmode.features.network.NetworkModeController
import dev.zax4r0.droidmode.features.smartnet.SmartNetworkController
import dev.zax4r0.droidmode.features.wifi.WifiPriorityController
import dev.zax4r0.droidmode.ui.DroidModeTheme
import dev.zax4r0.droidmode.ui.ExpressiveCard
import dev.zax4r0.droidmode.ui.ExpressiveStatusBanner
import dev.zax4r0.droidmode.ui.PorterScaffold
import dev.zax4r0.droidmode.ui.components.ExpressiveIconBadge
import dev.zax4r0.droidmode.ui.components.ExpressiveLoadingSpinner
import dev.zax4r0.droidmode.ui.components.ExpressiveStatus
import dev.zax4r0.droidmode.ui.components.HeroAccentStyle
import dev.zax4r0.droidmode.ui.components.HeroWithFloatingTabs
import dev.zax4r0.droidmode.ui.components.WavyBusyProgress
import dev.zax4r0.droidmode.ui.components.WavyDownloadProgress
import dev.zax4r0.droidmode.ui.components.rememberHeroPalette
import dev.zax4r0.droidmode.utils.ShizukuHelper
import dev.zax4r0.droidmode.utils.UpdateManager
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    bottomInset: Dp = 0.dp,
    onNavigateToTab: (Int) -> Unit = {},
    onOpenFreezer: () -> Unit = {},
    onMenuClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isPorterRunning by ShizukuHelper.isAvailable.collectAsState()
    val hasPorterPermission by ShizukuHelper.hasPermission.collectAsState()

    val isSmartNetEnabled by SmartNetworkController.isEnabled.collectAsState()
    val autoWifiData by SmartNetworkController.autoWifiDataEnabled.collectAsState()
    val auto5g4g by SmartNetworkController.auto5g4gEnabled.collectAsState()
    val autoSimSwitch by SmartNetworkController.autoSimSwitchEnabled.collectAsState()
    val smartStatus by SmartNetworkController.engineStatus.collectAsState()

    val isWifiAutoEnabled by WifiPriorityController.isEnabled.collectAsState()
    val connectedWifi by WifiPriorityController.connectedSsid.collectAsState()
    val savedWifis by WifiPriorityController.networks.collectAsState()
    val inRangeWifis by WifiPriorityController.inRange.collectAsState()

    val sims by NetworkModeController.sims.collectAsState()
    val isNetworkLoading by NetworkModeController.isLoading.collectAsState()

    val isCaffeineActive by CaffeineController.isActive.collectAsState()
    val caffeineRemaining by CaffeineController.remainingSecondsFlow.collectAsState()
    val caffeineTimeout by CaffeineController.selectedTimeout.collectAsState()
    val caffeineAbortScreenOff by CaffeineController.abortOnScreenOff.collectAsState()

    val freezableApps by AppFreezerController.apps.collectAsState()
    val selectedFreezerApps = freezableApps.filter { it.isSelected }
    val frozenAppCount = selectedFreezerApps.count { it.isFrozen }

    val windowScale by AnimatorController.windowScale.collectAsState()
    val transitionScale by AnimatorController.transitionScale.collectAsState()
    val animatorScale by AnimatorController.animatorScale.collectAsState()
    val isAnimatorLinked by AnimatorController.isLinked.collectAsState()
    var showAnimatorSliders by remember { mutableStateOf(false) }

    val availableUpdate by UpdateManager.availableUpdate.collectAsState()
    val downloadState by UpdateManager.downloadState.collectAsState()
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
            IconButton(onClick = { onNavigateToTab(4) }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings & About")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp + bottomInset)
        ) {
            item(key = "home_hero_tabs") {
                val (label, metric, unit, detail, heroIcon, badgePolygon, dashedArc) = when (homeTab) {
                    1 -> HeroTuple(
                        label = "Active radio",
                        metric = activeSim?.currentMode?.shortName ?: if (connectedWifi != null) "Wi-Fi" else "Idle",
                        unit = if (connectedWifi != null && activeSim != null) "· Wi-Fi" else "",
                        detail = buildString {
                            if (activeSim != null) append("${activeSim.displayName} (Slot ${activeSim.slotIndex + 1})")
                            if (connectedWifi != null) {
                                if (isNotEmpty()) append(" · ")
                                append(connectedWifi)
                            }
                            if (isEmpty()) append("Tap below to configure SIMs & Wi-Fi")
                        },
                        icon = Icons.Rounded.CellTower,
                        polygon = MaterialShapes.Sunny,
                        dashed = true,
                    )
                    2 -> HeroTuple(
                        label = if (isCaffeineActive) "Caffeine active" else "Focus & speed",
                        metric = if (isCaffeineActive) {
                            CaffeineController.formatDuration(caffeineRemaining)
                        } else if (frozenAppCount > 0) {
                            "$frozenAppCount"
                        } else {
                            if (windowScale == 0f) "Off" else "${windowScale}x"
                        },
                        unit = when {
                            isCaffeineActive -> ""
                            frozenAppCount > 0 -> "frozen"
                            else -> "speed"
                        },
                        detail = "$frozenAppCount/${selectedFreezerApps.size} apps frozen · Anim ${if (windowScale == 0f) "Off" else "${windowScale}x"}",
                        icon = if (isCaffeineActive) Icons.Rounded.LocalCafe else Icons.Rounded.AcUnit,
                        polygon = MaterialShapes.SoftBurst,
                        dashed = false,
                    )
                    else -> HeroTuple(
                        label = "DroidMode status",
                        metric = "$activeModulesCount",
                        unit = "of 5 active",
                        detail = if (hasPorterPermission) {
                            "Porter connected · ${activeSim?.displayName ?: "${savedWifis.size} Wi-Fi saved"}"
                        } else {
                            "Connect Porter to unlock full system controls"
                        },
                        icon = Icons.Rounded.AutoAwesome,
                        polygon = MaterialShapes.Cookie12Sided,
                        dashed = true,
                    )
                }
                HeroWithFloatingTabs(
                    label = label,
                    metric = metric,
                    unit = unit,
                    detail = detail,
                    icon = heroIcon,
                    badgePolygon = badgePolygon,
                    palette = heroPalette,
                    dashedSignalArc = dashedArc,
                    tabLabels = listOf("All", "Network", "Focus"),
                    selectedTab = homeTab,
                    onSelectTab = { homeTab = it },
                )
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
                        onClick = { ShizukuHelper.requestPermission(context) }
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
                        onStartDownload = { upd -> UpdateManager.startBackgroundDownload(context, upd) }
                    )
                }
            }

            // 1. SMART NETWORK ENGINE BENTO CARD
            if (homeTab == 0 || homeTab == 1) {
            item(key = "bento_smart_net") {
                ExpressiveCard(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    isActive = isSmartNetEnabled,
                    onClick = { onNavigateToTab(2) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ExpressiveIconBadge(
                            icon = Icons.Rounded.AutoAwesome,
                            isActive = isSmartNetEnabled,
                            activePolygon = MaterialShapes.Sunny
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Smart Network Engine",
                                    style = MaterialTheme.typography.titleMediumEmphasized
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Open Smart Net tab",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (isSmartNetEnabled) smartStatus else "Auto 5G/4G, Dual-SIM & Wi-Fi / Data",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSmartNetEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = isSmartNetEnabled,
                            enabled = hasPorterPermission || isSmartNetEnabled,
                            onCheckedChange = { SmartNetworkController.setEnabled(context, it) }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = autoWifiData,
                            onClick = { SmartNetworkController.setAutoWifiDataEnabled(context, !autoWifiData) },
                            shape = CircleShape,
                            label = { Text("Wi-Fi / Data", style = MaterialTheme.typography.labelMedium) },
                            leadingIcon = if (autoWifiData) {
                                { Icon(Icons.Rounded.Check, null, Modifier.size(16.dp)) }
                            } else null
                        )
                        FilterChip(
                            selected = auto5g4g,
                            onClick = { SmartNetworkController.setAuto5g4gEnabled(context, !auto5g4g) },
                            shape = CircleShape,
                            label = { Text("5G / 4G", style = MaterialTheme.typography.labelMedium) },
                            leadingIcon = if (auto5g4g) {
                                { Icon(Icons.Rounded.Check, null, Modifier.size(16.dp)) }
                            } else null
                        )
                        FilterChip(
                            selected = autoSimSwitch,
                            onClick = { SmartNetworkController.setAutoSimSwitchEnabled(context, !autoSimSwitch) },
                            shape = CircleShape,
                            label = { Text("Dual-SIM Data", style = MaterialTheme.typography.labelMedium) },
                            leadingIcon = if (autoSimSwitch) {
                                { Icon(Icons.Rounded.Check, null, Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }
            }

            }

            // 2. WI-FI PRIORITY BENTO CARD
            if (homeTab == 0 || homeTab == 1) {
            item(key = "bento_wifi") {
                val inRangeSaved = remember(savedWifis, inRangeWifis) {
                    savedWifis.filter { it.ssid in inRangeWifis }
                }
                ExpressiveCard(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    isActive = isWifiAutoEnabled || connectedWifi != null,
                    onClick = { onNavigateToTab(3) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ExpressiveIconBadge(
                            icon = Icons.Rounded.Wifi,
                            isActive = isWifiAutoEnabled || connectedWifi != null,
                            activePolygon = MaterialShapes.Cookie9Sided
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Wi-Fi Priority",
                                    style = MaterialTheme.typography.titleMediumEmphasized
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Open Wi-Fi tab",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val wifiSub = when {
                                connectedWifi != null -> "Connected: $connectedWifi • ${inRangeSaved.size} in range"
                                inRangeSaved.isNotEmpty() -> "${inRangeSaved.size} saved in range • ${savedWifis.size} total"
                                else -> "${savedWifis.size} saved networks"
                            }
                            Text(
                                text = wifiSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (connectedWifi != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = isWifiAutoEnabled,
                            enabled = hasPorterPermission || isWifiAutoEnabled,
                            onCheckedChange = { WifiPriorityController.setEnabled(context, it) }
                        )
                    }

                    if (inRangeSaved.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            inRangeSaved.take(3).forEachIndexed { idx, net ->
                                val isCurrent = net.ssid == connectedWifi
                                FilterChip(
                                    selected = isCurrent,
                                    shape = CircleShape,
                                    onClick = {
                                        scope.launch {
                                            WifiPriorityController.moveToTopAndConnect(context, net.ssid)
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = "#${idx + 1} ${net.ssid}",
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isCurrent) Icons.Rounded.Check else Icons.Rounded.Wifi,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                            AssistChip(
                                onClick = { onNavigateToTab(3) },
                                shape = CircleShape,
                                label = { Text("Reorder All", style = MaterialTheme.typography.labelMedium) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }

            }

            // 3. ACTIVE SIM & 5G MODE BENTO CARD
            if (homeTab == 0 || homeTab == 1) {
            item(key = "bento_sim") {
                val activeSims = remember(sims) { sims.filter { it.isActive } }
                val targetSim = remember(activeSims) {
                    activeSims.firstOrNull { it.isDefaultData } ?: activeSims.firstOrNull()
                }

                ExpressiveCard(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    isActive = targetSim != null,
                    onClick = { onNavigateToTab(2) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ExpressiveIconBadge(
                            icon = Icons.Rounded.SimCard,
                            isActive = targetSim != null,
                            activePolygon = MaterialShapes.Clover4Leaf
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "SIM & 5G Network Lock",
                                    style = MaterialTheme.typography.titleMediumEmphasized
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Open SIM tab",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val simSub = if (targetSim != null) {
                                "Data: ${targetSim.displayName} (Slot ${targetSim.slotIndex + 1}) • ${targetSim.currentMode.shortName}"
                            } else {
                                "${sims.size} SIM / eSIM profiles"
                            }
                            Text(
                                text = simSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            onClick = { onNavigateToTab(2) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("All (${sims.size})", style = MaterialTheme.typography.labelMediumEmphasized)
                        }
                    }

                    if (activeSims.size >= 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            activeSims.forEach { sim ->
                                FilterChip(
                                    selected = sim.isDefaultData,
                                    shape = CircleShape,
                                    onClick = {
                                        if (!sim.isDefaultData && hasPorterPermission) {
                                            scope.launch {
                                                NetworkModeController.setDefaultDataSubId(context, sim.subId)
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    label = {
                                        Text(
                                            text = "Data: ${sim.displayName}",
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    leadingIcon = if (sim.isDefaultData) {
                                        { Icon(Icons.Rounded.Check, null, Modifier.size(16.dp)) }
                                    } else null
                                )
                            }
                        }
                    }

                    if (targetSim != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val modes = listOf(
                                NetworkModeController.NetworkMode.MODE_NR_ONLY to "5G Only",
                                NetworkModeController.NetworkMode.MODE_LTE_ONLY to "4G Only",
                                NetworkModeController.NetworkMode.MODE_5G_PREF to "5G Auto"
                            )
                            modes.forEach { (mode, label) ->
                                val isSelected = targetSim.currentMode == mode
                                val btnEnabled = hasPorterPermission && !isNetworkLoading
                                if (isSelected) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                NetworkModeController.setModeForSim(context, targetSim, mode)
                                            }
                                        },
                                        enabled = btnEnabled,
                                        shape = CircleShape,
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                                    ) {
                                        Text(label, style = MaterialTheme.typography.labelMediumEmphasized)
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                NetworkModeController.setModeForSim(context, targetSim, mode)
                                            }
                                        },
                                        enabled = btnEnabled,
                                        shape = CircleShape,
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                                    ) {
                                        Text(label, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            }

            // 4. APP FREEZER BENTO CARD
            if (homeTab == 0 || homeTab == 2) {
            item(key = "bento_app_freezer") {
                ExpressiveCard(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    isActive = frozenAppCount > 0,
                    onClick = onOpenFreezer
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ExpressiveIconBadge(
                            icon = Icons.Rounded.AcUnit,
                            isActive = frozenAppCount > 0,
                            activePolygon = MaterialShapes.SoftBurst
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("App Freezer", style = MaterialTheme.typography.titleMediumEmphasized)
                                Icon(
                                    Icons.Rounded.ChevronRight,
                                    contentDescription = "Open App Freezer",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                if (selectedFreezerApps.isEmpty()) "Choose apps to freeze with Porter"
                                else "$frozenAppCount/${selectedFreezerApps.size} selected apps frozen",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (frozenAppCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenFreezer,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text("Grid", style = MaterialTheme.typography.labelMediumEmphasized)
                        }
                    }

                    if (selectedFreezerApps.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch { AppFreezerController.freezeAll(context) }
                                },
                                enabled = hasPorterPermission && frozenAppCount < selectedFreezerApps.size,
                                shape = CircleShape,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.AcUnit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Freeze All", style = MaterialTheme.typography.labelMedium)
                            }

                            Button(
                                onClick = {
                                    scope.launch { AppFreezerController.unfreezeAll(context) }
                                },
                                enabled = hasPorterPermission && frozenAppCount > 0,
                                shape = CircleShape,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Thaw All", style = MaterialTheme.typography.labelMediumEmphasized)
                            }
                        }
                    }
                }
            }

            }

            // 5. CAFFEINE KEEP-AWAKE BENTO CARD
            if (homeTab == 0 || homeTab == 2) {
            item(key = "bento_caffeine") {
                ExpressiveCard(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    isActive = isCaffeineActive,
                    onClick = { CaffeineController.toggle(context) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ExpressiveIconBadge(
                            icon = Icons.Rounded.LocalCafe,
                            isActive = isCaffeineActive,
                            activePolygon = MaterialShapes.Cookie12Sided,
                            activeContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            activeContentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Caffeine Keep-Awake",
                                style = MaterialTheme.typography.titleMediumEmphasized
                            )
                            Text(
                                text = if (isCaffeineActive) {
                                    "Screen stays awake • ${CaffeineController.formatDuration(caffeineRemaining)}"
                                } else {
                                    "Normal sleep • Preset: ${CaffeineController.formatPreset(caffeineTimeout)}"
                                },
                                style = if (isCaffeineActive) DroidModeTheme.text.mono else MaterialTheme.typography.bodySmall,
                                color = if (isCaffeineActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = isCaffeineActive,
                            onCheckedChange = { CaffeineController.toggle(context) }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CaffeineController.PRESETS.forEach { preset ->
                            val selected = caffeineTimeout == preset
                            val shortLabel = CaffeineController.formatShortPreset(preset)
                            FilterChip(
                                selected = selected,
                                shape = CircleShape,
                                onClick = {
                                    CaffeineController.setTimeout(context, preset)
                                    if (isCaffeineActive) {
                                        CaffeineController.start(context, preset)
                                    }
                                },
                                label = { Text(shortLabel, style = MaterialTheme.typography.labelMedium) }
                            )
                        }

                        FilterChip(
                            selected = caffeineAbortScreenOff,
                            shape = CircleShape,
                            onClick = { CaffeineController.setAbortOnScreenOff(context, !caffeineAbortScreenOff) },
                            label = { Text("Lock Off", style = MaterialTheme.typography.labelMedium) },
                            leadingIcon = if (caffeineAbortScreenOff) {
                                { Icon(Icons.Rounded.PowerSettingsNew, null, Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }
            }

            }

            // 6. ANIMATION SPEED BENTO CARD
            if (homeTab == 0 || homeTab == 2) {
            item(key = "bento_animator") {
                ExpressiveCard(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    isActive = windowScale != 1.0f,
                    onClick = { showAnimatorSliders = !showAnimatorSliders }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ExpressiveIconBadge(
                            icon = Icons.Rounded.Speed,
                            isActive = windowScale != 1.0f,
                            activePolygon = MaterialShapes.PuffyDiamond
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Animation Speed",
                                style = MaterialTheme.typography.titleMediumEmphasized
                            )
                            Text(
                                text = if (windowScale == 0f) "Animations Off (0.0x)" else "Current scale: ${windowScale}x",
                                style = DroidModeTheme.text.mono,
                                color = if (windowScale != 1.0f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = { showAnimatorSliders = !showAnimatorSliders },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                if (showAnimatorSliders) "Hide" else "Sliders",
                                style = MaterialTheme.typography.labelMediumEmphasized
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val quickScales = listOf(0.0f, 0.5f, 0.75f, 1.0f, 1.5f)
                        quickScales.forEach { preset ->
                            val isCurrent = (windowScale == preset)
                            val label = if (preset == 0f) "Off" else "${preset}x"
                            if (isCurrent) {
                                Button(
                                    onClick = { AnimatorController.applyPreset(context, preset) },
                                    enabled = AnimatorController.canModify(context),
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelMediumEmphasized)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { AnimatorController.applyPreset(context, preset) },
                                    enabled = AnimatorController.canModify(context),
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = showAnimatorSliders) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Link All 3 Scales",
                                    style = MaterialTheme.typography.bodyMediumEmphasized
                                )
                                Switch(
                                    checked = isAnimatorLinked,
                                    onCheckedChange = { AnimatorController.setLinked(context, it) }
                                )
                            }
                            AnimationScaleSlider(
                                title = stringResource(R.string.animator_window_scale),
                                value = windowScale,
                                enabled = AnimatorController.canModify(context),
                                onValueChange = { AnimatorController.setWindowScale(context, it) }
                            )
                            if (!isAnimatorLinked) {
                                AnimationScaleSlider(
                                    title = stringResource(R.string.animator_transition_scale),
                                    value = transitionScale,
                                    enabled = AnimatorController.canModify(context),
                                    onValueChange = { AnimatorController.setTransitionScale(context, it) }
                                )
                                AnimationScaleSlider(
                                    title = stringResource(R.string.animator_duration_scale),
                                    value = animatorScale,
                                    enabled = AnimatorController.canModify(context),
                                    onValueChange = { AnimatorController.setAnimatorScale(context, it) }
                                )
                            }
                        }
                    }
                }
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
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val polygon: androidx.graphics.shapes.RoundedPolygon,
    val dashed: Boolean,
)

@Composable
private fun OtaQuickBannerCard(
    availableUpdate: UpdateManager.UpdateInfo?,
    downloadState: UpdateManager.DownloadState,
    onOpenSettings: () -> Unit,
    onInstall: () -> Unit,
    onStartDownload: (UpdateManager.UpdateInfo) -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(shape)
            .clickable(onClick = onOpenSettings),
        shape = shape,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ExpressiveIconBadge(
                    icon = Icons.Rounded.SystemUpdate,
                    isActive = true,
                    size = 40.dp,
                    iconSize = 20.dp,
                    activePolygon = MaterialShapes.Sunny,
                    activeContainerColor = MaterialTheme.colorScheme.primary,
                    activeContentColor = MaterialTheme.colorScheme.onPrimary
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val title = when (downloadState) {
                        is UpdateManager.DownloadState.Downloading -> "Downloading Update..."
                        is UpdateManager.DownloadState.Installing -> "Installing Update v${downloadState.versionName}..."
                        is UpdateManager.DownloadState.ReadyToInstall -> "Update Ready: v${downloadState.versionName}"
                        is UpdateManager.DownloadState.Failed -> "Update Download Failed"
                        UpdateManager.DownloadState.Idle -> "Update Available: v${availableUpdate?.versionName.orEmpty()}"
                    }
                    val sub = when (downloadState) {
                        is UpdateManager.DownloadState.Downloading -> UpdateManager.formatDownloadStatus(downloadState)
                        is UpdateManager.DownloadState.Installing -> "Applying update via Porter..."
                        is UpdateManager.DownloadState.ReadyToInstall -> "Tap Install to apply update now"
                        is UpdateManager.DownloadState.Failed -> downloadState.message
                        UpdateManager.DownloadState.Idle -> availableUpdate?.releaseTitle.orEmpty()
                    }
                    Text(title, style = MaterialTheme.typography.titleSmallEmphasized)
                    if (sub.isNotBlank()) {
                        Text(
                            sub,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
                when (downloadState) {
                    is UpdateManager.DownloadState.ReadyToInstall -> {
                        Button(
                            onClick = onInstall,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text("Install", style = MaterialTheme.typography.labelMediumEmphasized)
                        }
                    }
                    is UpdateManager.DownloadState.Installing -> {
                        ExpressiveLoadingSpinner(size = 28.dp)
                    }
                    is UpdateManager.DownloadState.Downloading -> {
                        Text(
                            text = "${downloadState.progress}%",
                            style = DroidModeTheme.text.metric,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    else -> {
                        if (availableUpdate != null && availableUpdate.downloadUrl != null) {
                            Button(
                                onClick = { onStartDownload(availableUpdate) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text("Download", style = MaterialTheme.typography.labelMediumEmphasized)
                            }
                        }
                    }
                }
            }
            if (downloadState is UpdateManager.DownloadState.Downloading) {
                WavyDownloadProgress(progress = downloadState.progress.toFloat() / 100f)
            } else if (downloadState is UpdateManager.DownloadState.Installing) {
                WavyBusyProgress()
            }
        }
    }
}

@Composable
fun AnimationScaleSlider(
    title: String,
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                String.format("%.2fx", value),
                style = DroidModeTheme.text.metric,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0.0f..2.0f,
            steps = 7,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
