package dev.zax4r0.droidmode.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.R
import dev.zax4r0.droidmode.features.animator.AnimatorTileService
import dev.zax4r0.droidmode.features.caffeine.CaffeineTileService
import dev.zax4r0.droidmode.features.network.DataSimTileService
import dev.zax4r0.droidmode.features.network.NetworkModeTileService
import dev.zax4r0.droidmode.features.smartnet.SmartNetworkController
import dev.zax4r0.droidmode.features.smartnet.SmartNetworkTileService
import dev.zax4r0.droidmode.features.widgets.AppFreezerWidgetProvider
import dev.zax4r0.droidmode.features.widgets.CaffeineWidgetProvider
import dev.zax4r0.droidmode.features.widgets.DroidModeBarWidgetProvider
import dev.zax4r0.droidmode.features.widgets.DroidModeWidgetsUpdater
import dev.zax4r0.droidmode.features.widgets.NetworkSimWidgetProvider
import dev.zax4r0.droidmode.features.widgets.SmartNetworkWidgetProvider
import dev.zax4r0.droidmode.features.widgets.WifiPriorityWidgetProvider
import dev.zax4r0.droidmode.ui.AboutDialog
import dev.zax4r0.droidmode.ui.ChoiceDialog
import dev.zax4r0.droidmode.ui.DroidModeTheme
import dev.zax4r0.droidmode.ui.OpenSourceLicensesDialog
import dev.zax4r0.droidmode.ui.PorterScaffold
import dev.zax4r0.droidmode.ui.SettingsCategory
import dev.zax4r0.droidmode.ui.SettingsItem
import dev.zax4r0.droidmode.ui.SettingsSwitch
import dev.zax4r0.droidmode.ui.components.ConnectedGroupPosition
import dev.zax4r0.droidmode.ui.components.ExpressiveIconBadge
import dev.zax4r0.droidmode.ui.components.ExpressiveLoadingSpinner
import dev.zax4r0.droidmode.ui.components.ExpressiveStatus
import dev.zax4r0.droidmode.ui.components.StatusShape
import dev.zax4r0.droidmode.ui.components.WavyDownloadProgress
import dev.zax4r0.droidmode.utils.ProfileHelper
import dev.zax4r0.droidmode.utils.QuickSettingsTileManager
import dev.zax4r0.droidmode.utils.SettingsHelper
import dev.zax4r0.droidmode.utils.ShizukuHelper
import dev.zax4r0.droidmode.utils.UpdateManager
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    bottomInset: Dp = 0.dp,
    onMenuClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isPrivateSpace = remember { ProfileHelper.isPrivateSpace(context) }

    val isPorterRunning by ShizukuHelper.isAvailable.collectAsState()
    val hasPorterPermission by ShizukuHelper.hasPermission.collectAsState()
    val activeBackend by ShizukuHelper.backend.collectAsState()
    val porterAvailability by ShizukuHelper.availability.collectAsState()
    val backendName = ShizukuHelper.activeBackendLabel(activeBackend)
    val hasWriteSecure = remember(hasPorterPermission) {
        SettingsHelper.hasWriteSecureSettings(context)
    }

    var showCaffeineVariantDialog by remember { mutableStateOf(false) }
    var showNetworkVariantDialog by remember { mutableStateOf(false) }
    var showSmartNetTileDialog by remember { mutableStateOf(false) }
    var showAnimatorVariantDialog by remember { mutableStateOf(false) }
    var showAnimatorScreen by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }

    if (showAnimatorScreen) {
        AnimatorScreen(
            bottomInset = bottomInset,
            onBack = { showAnimatorScreen = false }
        )
        return
    }

    var isCheckingUpdate by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    val availableUpdate by UpdateManager.availableUpdate.collectAsState()
    val downloadState by UpdateManager.downloadState.collectAsState()
    val includePreReleases by UpdateManager.includePreReleases.collectAsState()

    fun openUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Cannot open browser: $url", Toast.LENGTH_SHORT).show()
        }
    }

    fun addTile(serviceClass: Class<*>, title: String, @DrawableRes iconRes: Int) {
        scope.launch {
            QuickSettingsTileManager.addTileToLast(context, serviceClass, title, iconRes) { _, msg ->
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    if (showCaffeineVariantDialog) {
        val choices = listOf(
            "Caffeine Toggle (Infinite keep-awake mode)",
            "Caffeine Cycle (Cycle 1m, 5m, 10m, 30m, 1h presets)"
        )
        ChoiceDialog(
            title = "Choose Caffeine Tile Variant",
            choices = choices,
            selected = 0,
            onDismiss = { showCaffeineVariantDialog = false },
            onSelect = { _ ->
                showCaffeineVariantDialog = false
                addTile(CaffeineTileService::class.java, "Caffeine", R.drawable.ic_coffee)
            }
        )
    }

    if (showNetworkVariantDialog) {
        val choices = listOf(
            "Network Mode Drawer (5G/4G/Auto drawer selector)",
            "Data SIM Switcher (1-tap switch default mobile data SIM)"
        )
        ChoiceDialog(
            title = "Choose Network Tile Variant",
            choices = choices,
            selected = 0,
            onDismiss = { showNetworkVariantDialog = false },
            onSelect = { idx ->
                showNetworkVariantDialog = false
                val targetService = if (idx == 0) {
                    NetworkModeTileService::class.java
                } else {
                    DataSimTileService::class.java
                }
                val label = if (idx == 0) "Network Mode" else "Data SIM"
                addTile(targetService, label, R.drawable.ic_signal_cellular)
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

    if (showAnimatorVariantDialog) {
        val choices = listOf(
            "Speed Boost (Toggle 0.5x / 1.0x animations)",
            "Animations Off (Toggle 0.0x / 1.0x animations)"
        )
        ChoiceDialog(
            title = "Choose Animator Tile Variant",
            choices = choices,
            selected = 0,
            onDismiss = { showAnimatorVariantDialog = false },
            onSelect = { _ ->
                showAnimatorVariantDialog = false
                addTile(AnimatorTileService::class.java, "Animator", R.drawable.ic_speed)
            }
        )
    }

    if (showAboutDialog) {
        AboutDialog(
            onDismiss = { showAboutDialog = false },
            onOpenUrl = { url ->
                showAboutDialog = false
                openUrl(url)
            }
        )
    }

    if (showLicensesDialog) {
        OpenSourceLicensesDialog(
            onDismiss = { showLicensesDialog = false },
            onOpenUrl = { url ->
                showLicensesDialog = false
                openUrl(url)
            }
        )
    }

    if (showUpdateDialog && availableUpdate != null) {
        val update = availableUpdate!!
        val isDownloading = downloadState is UpdateManager.DownloadState.Downloading
        val isReadyToInstall = (downloadState as? UpdateManager.DownloadState.ReadyToInstall)?.versionName == update.versionName
        AlertDialog(
            onDismissRequest = { showUpdateDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                ExpressiveIconBadge(
                    icon = Icons.Rounded.SystemUpdate,
                    isActive = true,
                    size = 52.dp,
                    iconSize = 26.dp,
                    activePolygon = MaterialShapes.Sunny
                )
            },
            title = {
                Text(
                    "Update Available: v${update.versionName}",
                    style = MaterialTheme.typography.titleLargeEmphasized
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (update.releaseTitle.isNotBlank()) {
                        Text(
                            update.releaseTitle,
                            style = MaterialTheme.typography.titleSmallEmphasized
                        )
                    }
                    if (update.releaseNotes.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = update.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    when (val state = downloadState) {
                        is UpdateManager.DownloadState.Downloading -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                WavyDownloadProgress(progress = state.progress.toFloat() / 100f)
                                Text(
                                    UpdateManager.formatDownloadStatus(state),
                                    style = DroidModeTheme.text.mono,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        is UpdateManager.DownloadState.Failed -> {
                            Text(
                                state.message,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        else -> {}
                    }
                }
            },
            confirmButton = {
                when {
                    isReadyToInstall -> {
                        Button(
                            onClick = {
                                showUpdateDialog = false
                                UpdateManager.installDownloadedUpdate(context)
                            },
                            shape = CircleShape
                        ) {
                            Text("Install Now", style = MaterialTheme.typography.labelLargeEmphasized)
                        }
                    }
                    update.downloadUrl != null -> {
                        Button(
                            onClick = {
                                UpdateManager.startBackgroundDownload(
                                    context = context,
                                    update = update,
                                    onError = { err ->
                                        Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                                    }
                                )
                            },
                            enabled = !isDownloading,
                            shape = CircleShape
                        ) {
                            Text(
                                if (isDownloading) "Downloading in BG..." else "Download & Install",
                                style = MaterialTheme.typography.labelLargeEmphasized
                            )
                        }
                    }
                    else -> {
                        Button(
                            onClick = { openUrl(update.htmlUrl) },
                            shape = CircleShape
                        ) {
                            Text("View on GitHub", style = MaterialTheme.typography.labelLargeEmphasized)
                        }
                    }
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showUpdateDialog = false },
                    shape = CircleShape
                ) {
                    Text(if (isDownloading) "Hide (Keep Downloading)" else "Later")
                }
            }
        )
    }

    PorterScaffold(
        title = "Settings & About",
        onMenuClick = onMenuClick,
        titleBadge = "v${UpdateManager.getCurrentVersion(context)}"
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            item(key = "cat_updates") {
                SettingsCategory("Software Updates (OTA)")
            }

            item(key = "check_updates") {
                val updateSummary = when (val state = downloadState) {
                    is UpdateManager.DownloadState.Downloading -> UpdateManager.formatDownloadStatus(state)
                    is UpdateManager.DownloadState.Installing -> "Installing v${state.versionName}..."
                    is UpdateManager.DownloadState.ReadyToInstall -> "Downloaded v${state.versionName} • Ready to install"
                    is UpdateManager.DownloadState.Failed -> state.message
                    UpdateManager.DownloadState.Idle -> {
                        if (isCheckingUpdate) {
                            "Checking GitHub Releases..."
                        } else if (availableUpdate?.isUpdateAvailable == true) {
                            "Update available: v${availableUpdate!!.versionName} • Tap to view or download"
                        } else {
                            "OTA updates via GitHub • Current: v${UpdateManager.getCurrentVersion(context)}"
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsItem(
                        title = "Check for Updates",
                        icon = Icons.Rounded.SystemUpdate,
                        summary = updateSummary,
                        position = ConnectedGroupPosition.First,
                        trailing = {
                            when (val state = downloadState) {
                                is UpdateManager.DownloadState.Downloading -> {
                                    Text(
                                        "${state.progress}%",
                                        style = DroidModeTheme.text.metric,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                is UpdateManager.DownloadState.Installing -> {
                                    ExpressiveLoadingSpinner(size = 24.dp)
                                }
                                is UpdateManager.DownloadState.ReadyToInstall -> {
                                    Button(
                                        onClick = { UpdateManager.installDownloadedUpdate(context) },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Text("Install", style = MaterialTheme.typography.labelMediumEmphasized)
                                    }
                                }
                                else -> {
                                    if (isCheckingUpdate) {
                                        ExpressiveLoadingSpinner(size = 24.dp)
                                    } else {
                                        FilledTonalButton(
                                            onClick = {
                                                if (availableUpdate?.isUpdateAvailable == true) {
                                                    showUpdateDialog = true
                                                } else {
                                                    scope.launch {
                                                        isCheckingUpdate = true
                                                        val info = UpdateManager.checkForUpdate(context)
                                                        isCheckingUpdate = false
                                                        if (info != null && info.isUpdateAvailable) {
                                                            showUpdateDialog = true
                                                        } else {
                                                            Toast.makeText(
                                                                context,
                                                                "You are using the latest version (v${UpdateManager.getCurrentVersion(context)})",
                                                                Toast.LENGTH_SHORT
                                                            ).show()
                                                        }
                                                    }
                                                }
                                            },
                                            shape = CircleShape,
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                if (availableUpdate?.isUpdateAvailable == true) "Update" else "Check",
                                                style = MaterialTheme.typography.labelMediumEmphasized
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        onClick = {
                            when (downloadState) {
                                is UpdateManager.DownloadState.Downloading -> showUpdateDialog = true
                                is UpdateManager.DownloadState.ReadyToInstall -> UpdateManager.installDownloadedUpdate(context)
                                else -> {
                                    if (availableUpdate?.isUpdateAvailable == true) {
                                        showUpdateDialog = true
                                    } else if (!isCheckingUpdate) {
                                        scope.launch {
                                            isCheckingUpdate = true
                                            val info = UpdateManager.checkForUpdate(context)
                                            isCheckingUpdate = false
                                            if (info != null && info.isUpdateAvailable) {
                                                showUpdateDialog = true
                                            } else {
                                                Toast.makeText(
                                                    context,
                                                    "You are using the latest version (v${UpdateManager.getCurrentVersion(context)})",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    )

                    val dl = downloadState
                    if (dl is UpdateManager.DownloadState.Downloading) {
                        WavyDownloadProgress(
                            progress = dl.progress.toFloat() / 100f,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            item(key = "beta_optin") {
                SettingsSwitch(
                    title = "Receive Pre-Release (Beta) Updates",
                    icon = Icons.Rounded.Science,
                    checked = includePreReleases,
                    position = ConnectedGroupPosition.Middle,
                    summary = if (includePreReleases) {
                        "Opted in • OTA checks both beta pre-releases and stable releases"
                    } else {
                        "Stable only • Toggle on to receive early beta builds via OTA"
                    },
                    onCheckedChange = { UpdateManager.setIncludePreReleases(context, it) }
                )
            }

            item(key = "whats_new") {
                SettingsItem(
                    title = "What's New in v${UpdateManager.getCurrentVersion(context)}",
                    icon = Icons.Rounded.AutoAwesome,
                    summary = "View changelog & new features in this release",
                    position = ConnectedGroupPosition.Last,
                    onClick = { UpdateManager.openWhatsNew() }
                )
            }

            if (!isPrivateSpace) {
                item(key = "cat_power_tools") {
                    SettingsCategory("Power Tools")
                }

                item(key = "tool_animator") {
                    SettingsItem(
                        title = "System Speed & Animation Scales",
                        icon = Icons.Rounded.Speed,
                        summary = "Configure Window, Transition, Duration scales with Live Motion Sandbox",
                        onClick = { showAnimatorScreen = true }
                    )
                }

                item(key = "cat_tiles") {
                    SettingsCategory("Quick Settings Tiles")
                }

                item(key = "tile_caffeine") {
                    SettingsItem(
                        title = "Caffeine Tile",
                        icon = Icons.Rounded.LocalCafe,
                        summary = "Choose variant (Toggle vs Cycle) • Appends to end of QS panel",
                        position = ConnectedGroupPosition.First,
                        trailing = {
                            FilledTonalButton(
                                onClick = { showCaffeineVariantDialog = true },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text("Add", style = MaterialTheme.typography.labelMediumEmphasized)
                            }
                        },
                        onClick = { showCaffeineVariantDialog = true }
                    )
                }

                item(key = "tile_smart_net") {
                    SettingsItem(
                        title = "Smart Network Tile",
                        icon = Icons.Rounded.AutoAwesome,
                        summary = "Tap to toggle or open tray • Hold tile to open Smart Wi-Fi/Data/5G Tray",
                        position = ConnectedGroupPosition.Middle,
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

                item(key = "tile_network") {
                    SettingsItem(
                        title = "Network & SIM Tile",
                        icon = Icons.Rounded.CellTower,
                        summary = "Choose variant (Network Drawer vs Data SIM) • Appends to end of QS panel",
                        position = ConnectedGroupPosition.Middle,
                        trailing = {
                            FilledTonalButton(
                                onClick = { showNetworkVariantDialog = true },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text("Add", style = MaterialTheme.typography.labelMediumEmphasized)
                            }
                        },
                        onClick = { showNetworkVariantDialog = true }
                    )
                }

                item(key = "tile_animator") {
                    SettingsItem(
                        title = "Animation Speed Tile",
                        icon = Icons.Rounded.Speed,
                        summary = "Choose variant (Speed Boost vs Off) • Appends to end of QS panel",
                        position = ConnectedGroupPosition.Last,
                        trailing = {
                            FilledTonalButton(
                                onClick = { showAnimatorVariantDialog = true },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text("Add", style = MaterialTheme.typography.labelMediumEmphasized)
                            }
                        },
                        onClick = { showAnimatorVariantDialog = true }
                    )
                }

                item(key = "cat_widgets") {
                    SettingsCategory("Home Screen Widgets")
                }

                item(key = "widget_control_bar") {
                    SettingsItem(
                        title = "DroidMode 4×1 Control Bar",
                        icon = Icons.Rounded.Widgets,
                        summary = "All-in-one dock: Caffeine, Smart Net, 5G/SIM Drawer & Wi-Fi Priority",
                        position = ConnectedGroupPosition.First,
                        trailing = {
                            FilledTonalButton(
                                onClick = {
                                    DroidModeWidgetsUpdater.requestPinWidget(
                                        context,
                                        DroidModeBarWidgetProvider::class.java,
                                        "DroidMode 4×1 Control Bar"
                                    )
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text("Pin", style = MaterialTheme.typography.labelMediumEmphasized)
                            }
                        },
                        onClick = {
                            DroidModeWidgetsUpdater.requestPinWidget(
                                context,
                                DroidModeBarWidgetProvider::class.java,
                                "DroidMode 4×1 Control Bar"
                            )
                        }
                    )
                }

                item(key = "widget_caffeine") {
                    SettingsItem(
                        title = "Caffeine Widget (2×1)",
                        icon = Icons.Rounded.LocalCafe,
                        summary = "Tap card to toggle Awake • Tap badge to cycle 5m / 10m / 30m / 1h / ∞",
                        position = ConnectedGroupPosition.Middle,
                        trailing = {
                            FilledTonalButton(
                                onClick = {
                                    DroidModeWidgetsUpdater.requestPinWidget(
                                        context,
                                        CaffeineWidgetProvider::class.java,
                                        "Caffeine Widget"
                                    )
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text("Pin", style = MaterialTheme.typography.labelMediumEmphasized)
                            }
                        },
                        onClick = {
                            DroidModeWidgetsUpdater.requestPinWidget(
                                context,
                                CaffeineWidgetProvider::class.java,
                                "Caffeine Widget"
                            )
                        }
                    )
                }

                item(key = "widget_app_freezer") {
                    SettingsItem(
                        title = "App Freezer Widget (2×1)",
                        icon = Icons.Rounded.AcUnit,
                        summary = "One tap freezes all selected apps; tap again when all are frozen to unfreeze them",
                        position = ConnectedGroupPosition.Middle,
                        trailing = {
                            FilledTonalButton(
                                onClick = {
                                    DroidModeWidgetsUpdater.requestPinWidget(
                                        context,
                                        AppFreezerWidgetProvider::class.java,
                                        "App Freezer Widget"
                                    )
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text("Pin", style = MaterialTheme.typography.labelMediumEmphasized)
                            }
                        },
                        onClick = {
                            DroidModeWidgetsUpdater.requestPinWidget(
                                context,
                                AppFreezerWidgetProvider::class.java,
                                "App Freezer Widget"
                            )
                        }
                    )
                }

                item(key = "widget_smart_net") {
                    SettingsItem(
                        title = "Smart Network Widget (2×1)",
                        icon = Icons.Rounded.AutoAwesome,
                        summary = "Tap card to toggle engine • Tap Tray badge to open Smart Network Drawer",
                        position = ConnectedGroupPosition.Middle,
                        trailing = {
                            FilledTonalButton(
                                onClick = {
                                    DroidModeWidgetsUpdater.requestPinWidget(
                                        context,
                                        SmartNetworkWidgetProvider::class.java,
                                        "Smart Network Widget"
                                    )
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text("Pin", style = MaterialTheme.typography.labelMediumEmphasized)
                            }
                        },
                        onClick = {
                            DroidModeWidgetsUpdater.requestPinWidget(
                                context,
                                SmartNetworkWidgetProvider::class.java,
                                "Smart Network Widget"
                            )
                        }
                    )
                }

                item(key = "widget_network_sim") {
                    SettingsItem(
                        title = "Network & Data SIM Widget (2×1)",
                        icon = Icons.Rounded.CellTower,
                        summary = "Tap card for 5G/4G Mode Drawer • Tap SIM Switch badge to change Data SIM",
                        position = ConnectedGroupPosition.Middle,
                        trailing = {
                            FilledTonalButton(
                                onClick = {
                                    DroidModeWidgetsUpdater.requestPinWidget(
                                        context,
                                        NetworkSimWidgetProvider::class.java,
                                        "Network & Data SIM Widget"
                                    )
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text("Pin", style = MaterialTheme.typography.labelMediumEmphasized)
                            }
                        },
                        onClick = {
                            DroidModeWidgetsUpdater.requestPinWidget(
                                context,
                                NetworkSimWidgetProvider::class.java,
                                "Network & Data SIM Widget"
                            )
                        }
                    )
                }

                item(key = "widget_wifi_priority") {
                    SettingsItem(
                        title = "Wi-Fi Priority Widget (2×1)",
                        icon = Icons.Rounded.Wifi,
                        summary = "Tap card to toggle auto-switch • Tap Switch badge for #1 Wi-Fi in range",
                        position = ConnectedGroupPosition.Last,
                        trailing = {
                            FilledTonalButton(
                                onClick = {
                                    DroidModeWidgetsUpdater.requestPinWidget(
                                        context,
                                        WifiPriorityWidgetProvider::class.java,
                                        "Wi-Fi Priority Widget"
                                    )
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text("Pin", style = MaterialTheme.typography.labelMediumEmphasized)
                            }
                        },
                        onClick = {
                            DroidModeWidgetsUpdater.requestPinWidget(
                                context,
                                WifiPriorityWidgetProvider::class.java,
                                "Wi-Fi Priority Widget"
                            )
                        }
                    )
                }
            }

            item(key = "cat_permissions") {
                SettingsCategory("System Permissions & Privileges")
            }

            item(key = "perm_shizuku") {
                val isNotInstalled = porterAvailability is eu.darken.porter.sdk.PorterAvailability.NotInstalled
                SettingsItem(
                    title = "Porter Service",
                    icon = Icons.Rounded.VerifiedUser,
                    position = if (isPrivateSpace) ConnectedGroupPosition.Single else ConnectedGroupPosition.First,
                    summary = when {
                        hasPorterPermission && isPrivateSpace -> "Connected via $backendName • App Freezer & isolated sidecar active"
                        hasPorterPermission -> "Connected via $backendName • Full telephony, Wi-Fi & freezer control active"
                        isPorterRunning -> "$backendName running • Tap to grant permission"
                        isNotInstalled -> "Not installed • Tap to open Porter setup guide"
                        else -> "Not running • Tap to open Porter"
                    },
                    trailing = {
                        StatusShape(
                            status = when {
                                hasPorterPermission -> ExpressiveStatus.Success
                                isPorterRunning -> ExpressiveStatus.Warning
                                else -> ExpressiveStatus.Error
                            },
                            size = 28.dp
                        )
                    },
                    onClick = {
                        if (!hasPorterPermission) ShizukuHelper.requestPermission(context)
                        else ShizukuHelper.updateState(context)
                    }
                )
            }

            if (!isPrivateSpace) {
                item(key = "perm_write_secure") {
                    SettingsItem(
                        title = "Write Secure Settings",
                        icon = Icons.Rounded.Security,
                        position = ConnectedGroupPosition.Last,
                        summary = if (hasWriteSecure || hasPorterPermission) {
                            "Active • System animation scales unlocked"
                        } else {
                            "Not granted • Grant Porter permission to auto-unlock"
                        },
                        trailing = {
                            StatusShape(
                                status = if (hasWriteSecure || hasPorterPermission) {
                                    ExpressiveStatus.Success
                                } else {
                                    ExpressiveStatus.Warning
                                },
                                size = 28.dp
                            )
                        },
                        onClick = { ShizukuHelper.updateState(context) }
                    )
                }
            }

            item(key = "cat_about") {
                SettingsCategory("About & Open Source")
            }

            item(key = "about_app") {
                SettingsItem(
                    title = "DroidMode v${UpdateManager.getCurrentVersion(context)}",
                    icon = Icons.Rounded.Info,
                    summary = "Advanced Android utility suite • Tap for details",
                    position = ConnectedGroupPosition.First,
                    onClick = { showAboutDialog = true }
                )
            }

            item(key = "about_dev") {
                SettingsItem(
                    title = "Developer: zax4r0",
                    icon = Icons.Rounded.Person,
                    summary = "github.com/zax4r0 • zax4r0.dev",
                    position = ConnectedGroupPosition.Middle,
                    onClick = { openUrl("https://github.com/zax4r0") }
                )
            }

            item(key = "about_repo") {
                SettingsItem(
                    title = "GitHub Repository",
                    icon = Icons.Rounded.Code,
                    summary = "github.com/zax4r0/DroidMode",
                    position = ConnectedGroupPosition.Middle,
                    onClick = { openUrl("https://github.com/zax4r0/DroidMode") }
                )
            }

            item(key = "about_license") {
                SettingsItem(
                    title = "License",
                    icon = Icons.AutoMirrored.Rounded.Article,
                    summary = "MIT Open Source License",
                    position = ConnectedGroupPosition.Middle,
                    onClick = { openUrl("https://opensource.org/licenses/MIT") }
                )
            }

            item(key = "about_third_party") {
                SettingsItem(
                    title = "Third-Party Credits & Licenses",
                    icon = Icons.Rounded.Gavel,
                    summary = "Porter API, ARSCLib, apksig, HiddenApiBypass, AndroidX & fonts",
                    position = ConnectedGroupPosition.Last,
                    onClick = { showLicensesDialog = true }
                )
            }

            item(key = "end_spacer") {
                Spacer(Modifier.height(32.dp + bottomInset))
            }
        }
    }
}
