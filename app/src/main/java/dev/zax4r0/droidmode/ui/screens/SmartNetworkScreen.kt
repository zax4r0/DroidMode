package dev.zax4r0.droidmode.ui.screens

import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.R
import dev.zax4r0.droidmode.features.network.NetworkModeController
import dev.zax4r0.droidmode.features.smartnet.NetworkQualityScorer
import dev.zax4r0.droidmode.features.smartnet.SmartNetworkController
import dev.zax4r0.droidmode.features.smartnet.SmartNetworkTileService
import dev.zax4r0.droidmode.ui.components.ChoiceDialog
import dev.zax4r0.droidmode.ui.components.ExpressiveCard
import dev.zax4r0.droidmode.ui.components.ExpressiveStatusBanner
import dev.zax4r0.droidmode.ui.components.PorterScaffold
import dev.zax4r0.droidmode.ui.components.SettingsCategory
import dev.zax4r0.droidmode.ui.components.SettingsItem
import dev.zax4r0.droidmode.ui.components.SettingsSwitch
import dev.zax4r0.droidmode.ui.theme.AppSpacing
import dev.zax4r0.droidmode.ui.theme.DroidModeTheme
import dev.zax4r0.droidmode.ui.components.ConnectedGroupPosition
import dev.zax4r0.droidmode.ui.components.ExpressiveStatus
import dev.zax4r0.droidmode.ui.components.QualityScoreRing
import dev.zax4r0.droidmode.utils.QuickSettingsTileManager
import dev.zax4r0.droidmode.utils.ShizukuHelper
import kotlinx.coroutines.launch

@Composable
fun SmartNetworkScreen(
    bottomInset: Dp = 0.dp,
    includeScaffold: Boolean = true
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isPorterRunning by ShizukuHelper.isAvailable.collectAsStateWithLifecycle()
    val hasPorterPermission by ShizukuHelper.hasPermission.collectAsStateWithLifecycle()

    val isSmartNetEnabled by SmartNetworkController.isEnabled.collectAsStateWithLifecycle()
    val autoWifiData by SmartNetworkController.autoWifiDataEnabled.collectAsStateWithLifecycle()
    val auto5g4g by SmartNetworkController.auto5g4gEnabled.collectAsStateWithLifecycle()
    val autoSimSwitch by SmartNetworkController.autoSimSwitchEnabled.collectAsStateWithLifecycle()
    val smartSensitivity by SmartNetworkController.sensitivityPreset.collectAsStateWithLifecycle()
    val smartStatus by SmartNetworkController.engineStatus.collectAsStateWithLifecycle()
    val smartLastAction by SmartNetworkController.lastActionLog.collectAsStateWithLifecycle()
    val wifiSnapshot by SmartNetworkController.wifiSnapshot.collectAsStateWithLifecycle()
    val simSnapshots by SmartNetworkController.simSnapshots.collectAsStateWithLifecycle()

    var showSensitivityDialog by remember { mutableStateOf(false) }
    var showSmartNetTileDialog by remember { mutableStateOf(false) }

    fun addTile(serviceClass: Class<*>, title: String, @DrawableRes iconRes: Int) {
        scope.launch {
            QuickSettingsTileManager.addTileToLast(context, serviceClass, title, iconRes) { _, msg ->
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(hasPorterPermission) {
        ShizukuHelper.updateState(context)
        NetworkModeController.refresh(context)
    }

    if (showSensitivityDialog) {
        val presets = SmartNetworkController.SensitivityPreset.entries
        val choices = presets.map { it.displayName }
        val selectedIdx = presets.indexOf(smartSensitivity).coerceAtLeast(0)
        ChoiceDialog(
            title = stringResource(R.string.smart_net_sensitivity_title),
            choices = choices,
            selected = selectedIdx,
            onDismiss = { showSensitivityDialog = false },
            onSelect = { idx ->
                SmartNetworkController.setSensitivityPreset(context, presets[idx])
            }
        )
    }

    if (showSmartNetTileDialog) {
        val modes = SmartNetworkController.TileClickMode.entries
        val choices = modes.map { it.displayName }
        val selectedIdx = modes.indexOf(SmartNetworkController.tileClickMode.value).coerceAtLeast(0)
        ChoiceDialog(
            title = "Choose Smart Network Tile Behavior",
            choices = choices,
            selected = selectedIdx,
            onDismiss = { showSmartNetTileDialog = false },
            onSelect = { idx ->
                showSmartNetTileDialog = false
                SmartNetworkController.setTileClickMode(context, modes[idx])
                addTile(SmartNetworkTileService::class.java, "Smart Network", R.drawable.ic_smart_network)
            }
        )
    }

    val content: @Composable (PaddingValues) -> Unit = { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(top = padding.calculateTopPadding())
                .fillMaxSize(),
            contentPadding = PaddingValues(
                top = AppSpacing.ScreenTop,
                bottom = padding.calculateBottomPadding() + bottomInset + AppSpacing.ScreenBottom,
            ),
        ) {
            item(key = "category_engine") {
                SettingsCategory(stringResource(R.string.smart_net_title))
            }

            if (!hasPorterPermission) {
                item(key = "porter_warning") {
                    ExpressiveStatusBanner(
                        title = if (!isPorterRunning) "Porter is not running" else "Permission required",
                        summary = if (!isPorterRunning) {
                            "Start Porter to auto-switch network modes & data SIM"
                        } else {
                            "Tap to grant Porter permission"
                        },
                        status = if (!isPorterRunning) ExpressiveStatus.Error else ExpressiveStatus.Warning,
                        onClick = { ShizukuHelper.requestPermission(context) }
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }

            item(key = "master_switch") {
                SettingsSwitch(
                    title = stringResource(R.string.smart_net_master_title),
                    icon = Icons.Rounded.AutoAwesome,
                    checked = isSmartNetEnabled,
                    summary = if (isSmartNetEnabled) {
                        smartStatus
                    } else {
                        stringResource(R.string.smart_net_master_summary_off)
                    },
                    enabled = hasPorterPermission || isSmartNetEnabled,
                    onCheckedChange = { SmartNetworkController.setEnabled(context, it) }
                )
            }

            item(key = "telemetry_card") {
                SmartNetworkTelemetryCard(
                    isEnabled = isSmartNetEnabled,
                    status = smartStatus,
                    lastAction = smartLastAction,
                    wifiSnapshot = wifiSnapshot,
                    simSnapshots = simSnapshots
                )
            }

            item(key = "category_rules") {
                SettingsCategory("Auto-Switching Rules")
            }

            item(key = "rule_wifi_data") {
                SettingsSwitch(
                    title = stringResource(R.string.smart_net_wifi_data_title),
                    icon = Icons.Rounded.Wifi,
                    checked = autoWifiData,
                    summary = stringResource(R.string.smart_net_wifi_data_summary),
                    position = ConnectedGroupPosition.First,
                    onCheckedChange = { SmartNetworkController.setAutoWifiDataEnabled(context, it) }
                )
            }

            item(key = "rule_5g_4g") {
                SettingsSwitch(
                    title = stringResource(R.string.smart_net_5g_4g_title),
                    icon = Icons.Rounded.NetworkCell,
                    checked = auto5g4g,
                    summary = stringResource(R.string.smart_net_5g_4g_summary),
                    position = ConnectedGroupPosition.Middle,
                    onCheckedChange = { SmartNetworkController.setAuto5g4gEnabled(context, it) }
                )
            }

            item(key = "rule_dual_sim") {
                SettingsSwitch(
                    title = stringResource(R.string.smart_net_dual_sim_title),
                    icon = Icons.Rounded.SimCard,
                    checked = autoSimSwitch,
                    summary = stringResource(R.string.smart_net_dual_sim_summary),
                    position = ConnectedGroupPosition.Middle,
                    onCheckedChange = { SmartNetworkController.setAutoSimSwitchEnabled(context, it) }
                )
            }

            item(key = "sensitivity") {
                SettingsItem(
                    title = stringResource(R.string.smart_net_sensitivity_title),
                    icon = Icons.Rounded.Speed,
                    summary = "Preset: ${smartSensitivity.displayName}",
                    position = ConnectedGroupPosition.Last,
                    onClick = { showSensitivityDialog = true }
                )
            }

            item(key = "category_qs") {
                SettingsCategory("Quick Settings Tile & Tray")
            }

            item(key = "qs_tile") {
                SettingsItem(
                    title = "Smart Network Tile",
                    icon = Icons.Rounded.AutoAwesome,
                    summary = "Tap to toggle or open tray • Hold tile to open Smart Wi-Fi/Data/5G Tray",
                    trailing = {
                        FilledTonalButton(
                            onClick = { showSmartNetTileDialog = true },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text("Add", style = MaterialTheme.typography.labelMediumEmphasized)
                        }
                    },
                    onClick = { showSmartNetTileDialog = true }
                )
            }

            item(key = "end") {
                Spacer(Modifier.height(AppSpacing.InlineGap))
            }
        }
    }

    if (includeScaffold) {
        PorterScaffold(
            title = stringResource(R.string.smart_net_title),
            titleBadge = if (hasPorterPermission) "Porter Ready" else null,
            actions = {
                IconButton(
                    onClick = { scope.launch { NetworkModeController.refresh(context) } },
                    enabled = hasPorterPermission,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                }
            }
        ) { padding ->
            content(padding)
        }
    } else {
        content(PaddingValues(0.dp))
    }
}

@Composable
fun SmartNetworkTelemetryCard(
    isEnabled: Boolean,
    status: String,
    lastAction: String,
    wifiSnapshot: NetworkQualityScorer.WifiQualitySnapshot?,
    simSnapshots: Map<Int, NetworkQualityScorer.SimQualitySnapshot>
) {
    val statusColors = DroidModeTheme.status

    ExpressiveCard(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        isActive = isEnabled
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Live Network Quality Telemetry",
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.primary
            )
            Surface(
                shape = CircleShape,
                color = if (isEnabled) statusColors.successContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = if (isEnabled) statusColors.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                Text(
                    text = if (isEnabled) "Active" else "Standby",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmallEmphasized
                )
            }
        }

        if (wifiSnapshot != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QualityScoreRing(score = wifiSnapshot.emaScore, grade = wifiSnapshot.grade, ringSize = 52.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Wi-Fi",
                        style = MaterialTheme.typography.titleSmallEmphasized
                    )
                    Text(
                        text = "${wifiSnapshot.rssiDbm} dBm • ${wifiSnapshot.linkSpeedMbps} Mbps",
                        style = DroidModeTheme.text.packageId,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (simSnapshots.isEmpty() && wifiSnapshot == null) {
            Text(
                text = if (isEnabled) status else "Turn on Smart Network Auto-Switcher to monitor SINR, RSRQ, RSRP & latency",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        simSnapshots.values.forEach { snap ->
            val metrics = buildList {
                snap.sinrDb?.let { add("SINR ${it}dB") }
                snap.rsrqDb?.let { add("RSRQ ${it}dB") }
                snap.rsrpDbm?.let { add("RSRP ${it}dBm") }
                snap.latencyMs?.takeIf { it > 0 }?.let { add("${it}ms") }
            }.joinToString(" • ").ifBlank { "Level ${snap.signalLevel}/4" }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QualityScoreRing(score = snap.emaScore, grade = snap.grade, ringSize = 52.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${snap.displayName} • ${snap.ratLabel}" + if (snap.isDefaultData) " [Data]" else "",
                        style = MaterialTheme.typography.titleSmallEmphasized
                    )
                    Text(
                        text = metrics,
                        style = DroidModeTheme.text.packageId,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        Text(
            text = "Last action: $lastAction",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
