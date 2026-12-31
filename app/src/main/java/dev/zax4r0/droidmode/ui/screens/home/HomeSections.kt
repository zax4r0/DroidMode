package dev.zax4r0.droidmode.ui.screens.home

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.features.network.NetworkModeController
import dev.zax4r0.droidmode.features.smartnet.SmartNetworkController
import dev.zax4r0.droidmode.features.wifi.WifiPriorityController
import dev.zax4r0.droidmode.ui.components.ExpressiveCard
import dev.zax4r0.droidmode.ui.components.ExpressiveIconWell
import dev.zax4r0.droidmode.ui.theme.AppSpacing

/** Dashboard summary card for the Smart Network Engine. */
@Composable
internal fun SmartNetworkHomeCard(
    isEnabled: Boolean,
    hasPorterPermission: Boolean,
    smartStatus: String,
    autoWifiData: Boolean,
    auto5g4g: Boolean,
    autoSimSwitch: Boolean,
    onOpen: () -> Unit,
) {
    val context = LocalContext.current
    ExpressiveCard(
        modifier = Modifier.padding(horizontal = AppSpacing.ScreenHorizontal),
        isActive = isEnabled,
        onClick = onOpen,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
        ) {
            ExpressiveIconWell(icon = Icons.Rounded.AutoAwesome, isActive = isEnabled)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.LabelToValue),
                ) {
                    Text("Smart Network Engine", style = MaterialTheme.typography.titleMediumEmphasized)
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Open Smart Net tab",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = if (isEnabled) smartStatus else "Auto 5G/4G, Dual-SIM & Wi-Fi / Data",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Switch(
                checked = isEnabled,
                enabled = hasPorterPermission || isEnabled,
                onCheckedChange = { SmartNetworkController.setEnabled(context, it) },
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
        ) {
            FilterChip(
                selected = autoWifiData,
                onClick = { SmartNetworkController.setAutoWifiDataEnabled(context, !autoWifiData) },
                shape = CircleShape,
                label = { Text("Wi-Fi / Data", style = MaterialTheme.typography.labelMedium) },
                leadingIcon = if (autoWifiData) {
                    { Icon(Icons.Rounded.Check, null, Modifier.size(16.dp)) }
                } else null,
            )
            FilterChip(
                selected = auto5g4g,
                onClick = { SmartNetworkController.setAuto5g4gEnabled(context, !auto5g4g) },
                shape = CircleShape,
                label = { Text("5G / 4G", style = MaterialTheme.typography.labelMedium) },
                leadingIcon = if (auto5g4g) {
                    { Icon(Icons.Rounded.Check, null, Modifier.size(16.dp)) }
                } else null,
            )
            FilterChip(
                selected = autoSimSwitch,
                onClick = { SmartNetworkController.setAutoSimSwitchEnabled(context, !autoSimSwitch) },
                shape = CircleShape,
                label = { Text("Dual-SIM Data", style = MaterialTheme.typography.labelMedium) },
                leadingIcon = if (autoSimSwitch) {
                    { Icon(Icons.Rounded.Check, null, Modifier.size(16.dp)) }
                } else null,
            )
        }
    }
}

/** Dashboard summary card for saved Wi-Fi priority switching. */
@Composable
internal fun WifiPriorityHomeCard(
    isWifiAutoEnabled: Boolean,
    hasPorterPermission: Boolean,
    connectedWifi: String?,
    savedWifis: List<WifiPriorityController.SavedNetwork>,
    inRangeWifis: Set<String>,
    onOpen: () -> Unit,
    onPromote: (String) -> Unit,
) {
    val context = LocalContext.current
    val inRangeSaved = remember(savedWifis, inRangeWifis) {
        savedWifis.filter { it.ssid in inRangeWifis }
    }
    ExpressiveCard(
        modifier = Modifier.padding(horizontal = AppSpacing.ScreenHorizontal),
        isActive = isWifiAutoEnabled || connectedWifi != null,
        onClick = onOpen,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
        ) {
            ExpressiveIconWell(icon = Icons.Rounded.Wifi, isActive = isWifiAutoEnabled || connectedWifi != null)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.LabelToValue),
                ) {
                    Text("Wi-Fi Priority", style = MaterialTheme.typography.titleMediumEmphasized)
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Open Wi-Fi tab",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val wifiSub = when {
                    connectedWifi != null -> "Connected: $connectedWifi · ${inRangeSaved.size} in range"
                    inRangeSaved.isNotEmpty() -> "${inRangeSaved.size} saved in range · ${savedWifis.size} total"
                    else -> "${savedWifis.size} saved networks"
                }
                Text(
                    text = wifiSub,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (connectedWifi != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Switch(
                checked = isWifiAutoEnabled,
                enabled = hasPorterPermission || isWifiAutoEnabled,
                onCheckedChange = { WifiPriorityController.setEnabled(context, it) },
            )
        }

        if (inRangeSaved.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                inRangeSaved.take(3).forEachIndexed { idx, net ->
                    val isCurrent = net.ssid == connectedWifi
                    FilterChip(
                        selected = isCurrent,
                        shape = CircleShape,
                        onClick = { onPromote(net.ssid) },
                        label = { Text("#${idx + 1} ${net.ssid}", style = MaterialTheme.typography.labelMedium, maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isCurrent) Icons.Rounded.Check else Icons.Rounded.Wifi,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
                AssistChip(
                    onClick = onOpen,
                    shape = CircleShape,
                    label = { Text("Reorder All", style = MaterialTheme.typography.labelMedium) },
                    trailingIcon = {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                )
            }
        }
    }
}

/** Dashboard summary card for active SIM selection and quick 5G/4G mode switching. */
@Composable
internal fun SimNetworkHomeCard(
    sims: List<NetworkModeController.SimInfo>,
    hasPorterPermission: Boolean,
    isNetworkLoading: Boolean,
    onOpen: () -> Unit,
    onSetDefaultData: (Int) -> Unit,
    onSetMode: (NetworkModeController.SimInfo, NetworkModeController.NetworkMode) -> Unit,
) {
    val activeSims = remember(sims) { sims.filter { it.isActive } }
    val targetSim = remember(activeSims) {
        activeSims.firstOrNull { it.isDefaultData } ?: activeSims.firstOrNull()
    }

    ExpressiveCard(
        modifier = Modifier.padding(horizontal = AppSpacing.ScreenHorizontal),
        isActive = targetSim != null,
        onClick = onOpen,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
        ) {
            ExpressiveIconWell(icon = Icons.Rounded.SimCard, isActive = targetSim != null)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.LabelToValue),
                ) {
                    Text("SIM & 5G Lock", style = MaterialTheme.typography.titleMediumEmphasized)
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Open SIM tab",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val simSub = if (targetSim != null) {
                    "Data: ${targetSim.displayName} (Slot ${targetSim.slotIndex + 1}) · ${targetSim.currentMode.shortName}"
                } else {
                    "${sims.size} SIM / eSIM profiles"
                }
                Text(
                    text = simSub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FilledTonalButton(
                onClick = onOpen,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text("All (${sims.size})", style = MaterialTheme.typography.labelMediumEmphasized)
            }
        }

        if (targetSim != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
            ) {
                val modes = listOf(
                    NetworkModeController.NetworkMode.MODE_NR_ONLY to "5G Only",
                    NetworkModeController.NetworkMode.MODE_LTE_ONLY to "4G Only",
                    NetworkModeController.NetworkMode.MODE_5G_PREF to "5G Auto",
                )
                modes.forEach { (mode, label) ->
                    val isSelected = targetSim.currentMode == mode
                    val btnEnabled = hasPorterPermission && !isNetworkLoading
                    if (isSelected) {
                        Button(
                            onClick = { onSetMode(targetSim, mode) },
                            enabled = btnEnabled,
                            shape = CircleShape,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        ) { Text(label, style = MaterialTheme.typography.labelMediumEmphasized) }
                    } else {
                        OutlinedButton(
                            onClick = { onSetMode(targetSim, mode) },
                            enabled = btnEnabled,
                            shape = CircleShape,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        ) { Text(label, style = MaterialTheme.typography.labelMedium) }
                    }
                }
            }
        } else if (activeSims.size >= 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
            ) {
                activeSims.forEach { sim ->
                    FilterChip(
                        selected = sim.isDefaultData,
                        shape = CircleShape,
                        onClick = { if (!sim.isDefaultData && hasPorterPermission) onSetDefaultData(sim.subId) },
                        modifier = Modifier.weight(1f),
                        label = { Text("Data: ${sim.displayName}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        }
    }
}
