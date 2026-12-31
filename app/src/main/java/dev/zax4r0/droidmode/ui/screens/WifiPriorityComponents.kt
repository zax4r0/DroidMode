package dev.zax4r0.droidmode.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.ui.components.ConnectedGroupPosition
import dev.zax4r0.droidmode.ui.components.ExpressiveIconWell
import dev.zax4r0.droidmode.ui.components.connectedGroupShape

/**
 * Filter chip row toggling between all saved Wi-Fi networks and only those currently in range.
 */
@Composable
internal fun WifiPriorityFilterRow(
    totalCount: Int,
    inRangeCount: Int,
    onlyInRange: Boolean,
    onSelectOnlyInRange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = !onlyInRange,
            shape = CircleShape,
            onClick = { onSelectOnlyInRange(false) },
            label = {
                Text(
                    text = "All ($totalCount)",
                    style = MaterialTheme.typography.labelMedium
                )
            },
            leadingIcon = if (!onlyInRange) {
                {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else null
        )

        FilterChip(
            selected = onlyInRange,
            shape = CircleShape,
            onClick = { onSelectOnlyInRange(!onlyInRange) },
            label = {
                Text(
                    text = "In Range ($inRangeCount)",
                    style = MaterialTheme.typography.labelMedium
                )
            },
            leadingIcon = if (onlyInRange) {
                {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else null
        )
    }
}

/**
 * Connected-group row representing a single saved Wi-Fi network with optional promote-to-top
 * action and drag handle for reordering.
 */
@Composable
internal fun WifiNetworkCard(
    rank: Int,
    ssid: String,
    isConnected: Boolean,
    isInRange: Boolean,
    showDragHandle: Boolean,
    position: ConnectedGroupPosition = ConnectedGroupPosition.Single,
    onPromoteToTop: (() -> Unit)?,
    modifier: Modifier,
    dragHandle: Modifier
) {
    val status = when {
        isConnected -> "Connected"
        isInRange -> "In range"
        else -> "Not in range"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 1.5.dp),
        shape = connectedGroupShape(position),
        color = if (isConnected) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ExpressiveIconWell(
                icon = if (isConnected || isInRange) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                isActive = isConnected,
                size = 42.dp,
                iconSize = 20.dp,
            )

            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = ssid,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Priority #$rank • $status",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (onPromoteToTop != null) {
                IconButton(
                    onClick = onPromoteToTop,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerticalAlignTop,
                        contentDescription = "Promote to Priority #1 and connect",
                        modifier = Modifier.size(20.dp),
                        tint = if (isInRange) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (showDragHandle) {
                Box(
                    modifier = dragHandle.size(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = "Drag to reorder",
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
