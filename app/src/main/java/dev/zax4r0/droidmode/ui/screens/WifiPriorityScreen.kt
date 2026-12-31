package dev.zax4r0.droidmode.ui.screens

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zax4r0.droidmode.R
import dev.zax4r0.droidmode.features.wifi.WifiPriorityController
import dev.zax4r0.droidmode.ui.components.ConnectedGroupPosition
import dev.zax4r0.droidmode.ui.components.ExpressiveHeroSection
import dev.zax4r0.droidmode.ui.components.ExpressiveStatus
import dev.zax4r0.droidmode.ui.components.ExpressiveStatusBanner
import dev.zax4r0.droidmode.ui.components.HeroAccentStyle
import dev.zax4r0.droidmode.ui.components.PorterScaffold
import dev.zax4r0.droidmode.ui.components.PorterSearchBar
import dev.zax4r0.droidmode.ui.components.SettingsCategory
import dev.zax4r0.droidmode.ui.components.SettingsItem
import dev.zax4r0.droidmode.ui.components.SettingsSwitch
import dev.zax4r0.droidmode.ui.components.groupPositionFor
import dev.zax4r0.droidmode.ui.components.rememberHeroPalette
import dev.zax4r0.droidmode.ui.theme.AppSpacing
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

    val isPorterRunning by ShizukuHelper.isAvailable.collectAsStateWithLifecycle()
    val hasPorterPermission by ShizukuHelper.hasPermission.collectAsStateWithLifecycle()

    val networks by WifiPriorityController.networks.collectAsStateWithLifecycle()
    val inRange by WifiPriorityController.inRange.collectAsStateWithLifecycle()
    val connectedSsid by WifiPriorityController.connectedSsid.collectAsStateWithLifecycle()
    val isEnabled by WifiPriorityController.isEnabled.collectAsStateWithLifecycle()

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
                .padding(top = padding.calculateTopPadding())
                .fillMaxSize(),
            contentPadding = PaddingValues(
                top = AppSpacing.ScreenTop,
                bottom = padding.calculateBottomPadding() + bottomInset + AppSpacing.ScreenBottom,
            ),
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

                    WifiPriorityFilterRow(
                        totalCount = networks.size,
                        inRangeCount = inRangeSavedCount,
                        onlyInRange = onlyInRange,
                        onSelectOnlyInRange = { onlyInRange = it }
                    )
                }
            }

            if (!connectedSsid.isNullOrBlank()) {
                item(key = "connected_hero") {
                    val rank = remember(networks, connectedSsid) {
                        val idx = networks.indexOfFirst { it.ssid == connectedSsid }
                        if (idx >= 0) "#${idx + 1}" else "Active"
                    }
                    val inRangeSavedCount = remember(networks, inRange) {
                        networks.count { it.ssid in inRange }
                    }
                    Spacer(Modifier.height(4.dp))
                    ExpressiveHeroSection(
                        label = "Connected Wi-Fi",
                        metric = rank,
                        unit = "priority",
                        detail = "$connectedSsid · $inRangeSavedCount saved in range",
                        icon = Icons.Rounded.Wifi,
                        badgePolygon = MaterialShapes.Sunny,
                        palette = rememberHeroPalette(HeroAccentStyle.Primary),
                        dashedSignalArc = true,
                    )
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
                itemsIndexed(filteredNetworks, key = { _, network -> network.ssid }) { listIndex, network ->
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
                        position = if (isDragging) ConnectedGroupPosition.Single else groupPositionFor(listIndex, filteredNetworks.size),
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
                Spacer(Modifier.height(AppSpacing.InlineGap))
            }
        }
    }
}
