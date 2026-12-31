package dev.zax4r0.droidmode.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.features.network.NetworkModeController
import dev.zax4r0.droidmode.ui.components.ExpressiveCard
import dev.zax4r0.droidmode.ui.components.ExpressiveIconWell

/**
 * Profile card for a physical SIM or eSIM showing slot/data badges and 5G/4G mode toggles.
 */
@Composable
fun SimNetworkCard(
    sim: NetworkModeController.SimInfo,
    enabled: Boolean,
    isLoading: Boolean,
    onSelectMode: (NetworkModeController.NetworkMode) -> Unit,
    onSetDefaultData: (() -> Unit)? = null
) {
    val cardAlpha = if (sim.isActive) 1f else 0.58f

    ExpressiveCard(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .alpha(cardAlpha),
        isActive = sim.isActive && sim.isDefaultData
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ExpressiveIconWell(
                icon = if (sim.isActive) Icons.Rounded.SignalCellularAlt else Icons.Rounded.SimCard,
                isActive = sim.isActive,
            )

            Text(
                text = sim.displayName,
                style = MaterialTheme.typography.titleMediumEmphasized,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            SimProfileBadges(
                sim = sim,
                enabled = enabled,
                onSetDefaultData = onSetDefaultData
            )
        }

        val statusText = formatSimStatusText(sim)
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (sim.isActive) {
            SimModeButtonRow(
                sim = sim,
                enabled = enabled,
                isLoading = isLoading,
                onSelectMode = onSelectMode
            )
        }
    }
}

@Composable
private fun SimProfileBadges(
    sim: NetworkModeController.SimInfo,
    enabled: Boolean,
    onSetDefaultData: (() -> Unit)?
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = if (sim.isEmbedded) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHighest
            },
            contentColor = if (sim.isEmbedded) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        ) {
            Text(
                if (sim.isEmbedded) "eSIM" else "SIM",
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelSmallEmphasized
            )
        }

        if (sim.isActive) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
            ) {
                Text(
                    "Slot ${sim.slotIndex + 1}",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmallEmphasized
                )
            }
            if (sim.isDefaultData) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Text(
                        "Data",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmallEmphasized
                    )
                }
            } else if (onSetDefaultData != null && enabled) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onSetDefaultData)
                ) {
                    Text(
                        "Use Data",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmallEmphasized
                    )
                }
            }
        } else {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.outline
            ) {
                Text(
                    "Inactive",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun SimModeButtonRow(
    sim: NetworkModeController.SimInfo,
    enabled: Boolean,
    isLoading: Boolean,
    onSelectMode: (NetworkModeController.NetworkMode) -> Unit
) {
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
            val isSelected = sim.isActive && (sim.currentMode == mode)
            val buttonEnabled = sim.isActive && enabled && !isLoading

            if (isSelected) {
                Button(
                    onClick = { onSelectMode(mode) },
                    enabled = buttonEnabled,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        maxLines = 1
                    )
                }
            } else {
                OutlinedButton(
                    onClick = { onSelectMode(mode) },
                    enabled = buttonEnabled,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun formatSimStatusText(sim: NetworkModeController.SimInfo): String = if (sim.isActive) {
    val carrier = if (sim.carrierName.isNotBlank() && !sim.carrierName.equals(sim.displayName, ignoreCase = true)) {
        " • ${sim.carrierName}"
    } else ""
    "Current: ${sim.currentMode.displayName}$carrier"
} else {
    val carrier = if (sim.carrierName.isNotBlank() && !sim.carrierName.equals(sim.displayName, ignoreCase = true)) {
        " (${sim.carrierName})"
    } else ""
    if (sim.isEmbedded) "Inactive eSIM profile$carrier" else "Inactive physical SIM$carrier"
}
