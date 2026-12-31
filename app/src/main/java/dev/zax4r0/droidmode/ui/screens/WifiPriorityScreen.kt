package dev.zax4r0.droidmode.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.zax4r0.droidmode.R
import dev.zax4r0.droidmode.features.wifi.WifiPriorityController
import dev.zax4r0.droidmode.ui.ExpressiveStatusBanner
import dev.zax4r0.droidmode.ui.PorterScaffold
import dev.zax4r0.droidmode.ui.PorterSearchBar
import dev.zax4r0.droidmode.ui.SettingsCategory
import dev.zax4r0.droidmode.ui.SettingsItem
import dev.zax4r0.droidmode.ui.SettingsSwitch
import dev.zax4r0.droidmode.ui.components.ExpressiveIconBadge
import dev.zax4r0.droidmode.ui.components.ExpressiveStatus
import dev.zax4r0.droidmode.utils.ShizukuHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WifiPriorityScreen(
    bottomInset: Dp = 0.dp,
    onMenuClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isPorterRunning by ShizukuHelper.isAvailable.collectAsState()
    val hasPorterPermission by ShizukuHelper.hasPermission.collectAsState()

    val networks by WifiPriorityController.networks.collectAsState()
    val inRange by WifiPriorityController.inRange.collectAsState()
    val connectedSsid by WifiPriorityController.connectedSsid.collectAsState()
    val isEnabled by WifiPriorityController.isEnabled.collectAsState()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var onlyInRange by rememberSaveable { mutableStateOf(false) }
    val isFiltering = searchQuery.isNotBlank() || onlyInRange

    val filteredNetworks = remember(networks, searchQuery, onlyInRange, inRange) {
        WifiPriorityController.filterNetworks(
            networks = networks,
            query = searchQuery,
            onlyInRange = onlyInRange,
            inRange = inRange
        )
    }

    val listState = rememberLazyListState()
    var draggingSsid by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var lastSwapOffset by remember { mutableStateOf<Int?>(null) }
    var didReorder by remember { mutableStateOf(false) }
    val latestNetworks by rememberUpdatedState(networks)

    fun endDrag() {
        val shouldSwitchNow = didReorder
        draggingSsid = null
        dragOffset = 0f
        lastSwapOffset = null
        didReorder = false
        if (shouldSwitchNow) {
            scope.launch {
                WifiPriorityController.switchToHighestPriorityNow()
            }
        }
    }

    fun checkSwap() {
        val key = draggingSsid ?: return
        val visible = listState.layoutInfo.visibleItemsInfo
        val dragged = visible.firstOrNull { it.key == key } ?: return
        if (dragged.offset == lastSwapOffset) return
        val centre = dragged.offset + dragOffset + dragged.size / 2f
        val target = visible.firstOrNull { item ->
            item.key != key &&
                latestNetworks.any { it.ssid == item.key } &&
                centre >= item.offset && centre < item.offset + item.size
        } ?: return
        val from = latestNetworks.indexOfFirst { it.ssid == key }
        val to = latestNetworks.indexOfFirst { it.ssid == target.key }
        if (from < 0 || to < 0) return
        WifiPriorityController.move(context, from, to)
        didReorder = true
        dragOffset += dragged.offset - target.offset
        lastSwapOffset = dragged.offset
    }

    LaunchedEffect(hasPorterPermission) {
        ShizukuHelper.updateState(context)
        while (true) {
            WifiPriorityController.refresh()
            delay(5_000)
        }
    }

    LaunchedEffect(draggingSsid) {
        while (draggingSsid != null) {
            val info = listState.layoutInfo
            val dragged = info.visibleItemsInfo.firstOrNull { it.key == draggingSsid }
            if (dragged != null) {
                val centre = dragged.offset + dragOffset + dragged.size / 2f
                val step = when {
                    centre < info.viewportStartOffset + 96f -> -18f
                    centre > info.viewportEndOffset - 96f -> 18f
                    else -> 0f
                }
                if (step != 0f) {
                    dragOffset += listState.scrollBy(step)
                    checkSwap()
                }
            }
            delay(16)
        }
    }

    PorterScaffold(
        title = stringResource(R.string.wifi_priority_title),
        onMenuClick = onMenuClick,
        titleBadge = if (hasPorterPermission) "Porter Ready" else null,
        actions = {
            IconButton(
                onClick = { scope.launch { WifiPriorityController.refresh(scan = true) } },
                enabled = hasPorterPermission,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
            }
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            item(key = "category_switch") {
                SettingsCategory(stringResource(R.string.wifi_priority_title))
            }

            if (!hasPorterPermission) {
                item(key = "porter_warning") {
                    ExpressiveStatusBanner(
                        title = if (!isPorterRunning) "Porter is not running" else "Permission required",
                        summary = if (!isPorterRunning) {
                            "Start Porter to switch Wi-Fi networks"
                        } else {
                            "Tap to grant Porter permission"
                        },
                        status = if (!isPorterRunning) ExpressiveStatus.Error else ExpressiveStatus.Warning,
                        onClick = { ShizukuHelper.requestPermission(context) }
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }

            item(key = "switch") {
                SettingsSwitch(
                    title = "Auto-switch by priority",
                    icon = Icons.Rounded.Wifi,
                    checked = isEnabled,
                    summary = if (isEnabled) {
                        "Connects to the highest saved network in range"
                    } else {
                        "Off • Reordering still switches immediately"
                    },
                    enabled = hasPorterPermission || isEnabled,
                    onCheckedChange = { WifiPriorityController.setEnabled(context, it) }
                )
            }

            item(key = "search_bar") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PorterSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Search saved Wi-Fi networks..."
                    )

                    val inRangeSavedCount = remember(networks, inRange) {
                        networks.count { it.ssid in inRange }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !onlyInRange,
                            shape = CircleShape,
                            onClick = { onlyInRange = false },
                            label = {
                                Text(
                                    text = "All (${networks.size})",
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
                            onClick = { onlyInRange = !onlyInRange },
                            label = {
                                Text(
                                    text = "In Range ($inRangeSavedCount)",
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
            }

            if (!connectedSsid.isNullOrBlank()) {
                item(key = "connected_hero") {
                    val rank = remember(networks, connectedSsid) {
                        val idx = networks.indexOfFirst { it.ssid == connectedSsid }
                        if (idx >= 0) "#${idx + 1}" else "Active"
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            ExpressiveIconBadge(
                                icon = Icons.Rounded.Wifi,
                                isActive = true,
                                size = 48.dp,
                                iconSize = 24.dp,
                                activePolygon = MaterialShapes.Cookie12Sided,
                                activeContainerColor = MaterialTheme.colorScheme.primary,
                                activeContentColor = MaterialTheme.colorScheme.onPrimary
                            )

                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Connected Now",
                                        style = MaterialTheme.typography.labelMediumEmphasized,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "Priority $rank",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmallEmphasized,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Text(
                                    text = connectedSsid!!,
                                    style = MaterialTheme.typography.titleLargeEmphasized,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            item(key = "category_networks") {
                val label = if (isFiltering) {
                    "Showing ${filteredNetworks.size} of ${networks.size} • Tap promote to connect"
                } else {
                    "Saved networks • Drag or tap promote to prioritize & connect"
                }
                SettingsCategory(label)
            }

            if (networks.isEmpty()) {
                item(key = "empty") {
                    SettingsItem(
                        title = "No saved networks",
                        icon = Icons.Rounded.WifiOff,
                        summary = if (hasPorterPermission) "Refreshing..." else "Grant Porter permission to read saved networks",
                        onClick = { scope.launch { WifiPriorityController.refresh() } }
                    )
                }
            } else if (filteredNetworks.isEmpty()) {
                item(key = "no_matches") {
                    SettingsItem(
                        title = "No matching Wi-Fi networks",
                        icon = Icons.Rounded.SearchOff,
                        summary = "Tap to clear search & filters",
                        onClick = {
                            searchQuery = ""
                            onlyInRange = false
                        }
                    )
                }
            } else {
                itemsIndexed(filteredNetworks, key = { _, network -> network.ssid }) { _, network ->
                    val trueRank = remember(networks, network.ssid) {
                        networks.indexOfFirst { it.ssid == network.ssid } + 1
                    }
                    val isDragging = draggingSsid == network.ssid
                    WifiNetworkCard(
                        rank = trueRank,
                        ssid = network.ssid,
                        isConnected = network.ssid == connectedSsid,
                        isInRange = network.ssid in inRange,
                        showDragHandle = !isFiltering,
                        onPromoteToTop = if (trueRank > 1) {
                            {
                                scope.launch {
                                    WifiPriorityController.moveToTopAndConnect(context, network.ssid)
                                }
                            }
                        } else null,
                        modifier = if (isDragging) {
                            Modifier
                                .zIndex(1f)
                                .graphicsLayer { translationY = dragOffset }
                        } else {
                            Modifier.animateItem()
                        },
                        dragHandle = Modifier.pointerInput(network.ssid, isFiltering) {
                            if (!isFiltering) {
                                detectDragGestures(
                                    onDragStart = {
                                        draggingSsid = network.ssid
                                        dragOffset = 0f
                                        lastSwapOffset = null
                                        didReorder = false
                                    },
                                    onDragEnd = { endDrag() },
                                    onDragCancel = { endDrag() },
                                    onDrag = { change, drag ->
                                        change.consume()
                                        dragOffset += drag.y
                                        checkSwap()
                                    }
                                )
                            }
                        }
                    )
                }
            }

            item(key = "end") {
                Spacer(Modifier.height(32.dp + bottomInset))
            }
        }
    }
}

@Composable
private fun WifiNetworkCard(
    rank: Int,
    ssid: String,
    isConnected: Boolean,
    isInRange: Boolean,
    showDragHandle: Boolean,
    onPromoteToTop: (() -> Unit)?,
    modifier: Modifier,
    dragHandle: Modifier
) {
    val borderColor = if (isConnected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    }
    val status = when {
        isConnected -> "Connected"
        isInRange -> "In range"
        else -> "Not in range"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        color = if (isConnected) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ExpressiveIconBadge(
                icon = if (isConnected || isInRange) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                isActive = isConnected,
                size = 38.dp,
                iconSize = 18.dp,
                activePolygon = MaterialShapes.Cookie9Sided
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
