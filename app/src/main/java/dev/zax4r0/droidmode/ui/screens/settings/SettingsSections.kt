package dev.zax4r0.droidmode.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.features.widgets.AppFreezerWidgetProvider
import dev.zax4r0.droidmode.features.widgets.CaffeineWidgetProvider
import dev.zax4r0.droidmode.features.widgets.DroidModeBarWidgetProvider
import dev.zax4r0.droidmode.features.widgets.DroidModeWidgetsUpdater
import dev.zax4r0.droidmode.features.widgets.NetworkSimWidgetProvider
import dev.zax4r0.droidmode.features.widgets.SmartNetworkWidgetProvider
import dev.zax4r0.droidmode.features.widgets.WifiPriorityWidgetProvider
import dev.zax4r0.droidmode.ui.components.ConnectedGroupPosition
import dev.zax4r0.droidmode.ui.components.ExpressiveLoadingSpinner
import dev.zax4r0.droidmode.ui.components.ExpressiveStatus
import dev.zax4r0.droidmode.ui.components.SettingsCategory
import dev.zax4r0.droidmode.ui.components.SettingsItem
import dev.zax4r0.droidmode.ui.components.SettingsSwitch
import dev.zax4r0.droidmode.ui.components.StatusShape
import dev.zax4r0.droidmode.ui.components.WavyDownloadProgress
import dev.zax4r0.droidmode.ui.theme.DroidModeTheme
import dev.zax4r0.droidmode.utils.ShizukuHelper
import dev.zax4r0.droidmode.utils.UpdateManager
import eu.darken.porter.sdk.PorterAvailability

internal fun LazyListScope.updatesSection(
    isCheckingUpdate: Boolean,
    availableUpdate: UpdateManager.UpdateInfo?,
    downloadState: UpdateManager.DownloadState,
    includePreReleases: Boolean,
    onCheckUpdates: () -> Unit,
    onTogglePreRelease: (Boolean) -> Unit,
) {
    item(key = "cat_updates") { SettingsCategory("Software Updates (OTA)") }
    item(key = "check_updates") {
        val context = LocalContext.current
        val currentVersion = UpdateManager.getCurrentVersion(context)
        val updateSummary = when (downloadState) {
            is UpdateManager.DownloadState.Downloading -> UpdateManager.formatDownloadStatus(downloadState)
            is UpdateManager.DownloadState.Installing -> "Installing v${downloadState.versionName}…"
            is UpdateManager.DownloadState.ReadyToInstall -> "Downloaded v${downloadState.versionName} · Ready"
            is UpdateManager.DownloadState.Failed -> downloadState.message
            UpdateManager.DownloadState.Idle -> when {
                isCheckingUpdate -> "Checking GitHub Releases…"
                availableUpdate?.isUpdateAvailable == true -> "Update available: v${availableUpdate.versionName}"
                else -> "OTA via GitHub · Current: v$currentVersion"
            }
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            SettingsItem(
                title = "Check for Updates",
                icon = Icons.Rounded.SystemUpdate,
                summary = updateSummary,
                position = ConnectedGroupPosition.First,
                trailing = {
                    when (downloadState) {
                        is UpdateManager.DownloadState.Downloading -> Text(
                            "${downloadState.progress}%",
                            style = DroidModeTheme.text.metric,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        is UpdateManager.DownloadState.Installing -> ExpressiveLoadingSpinner(size = 24.dp)
                        is UpdateManager.DownloadState.ReadyToInstall -> Button(
                            onClick = { UpdateManager.installDownloadedUpdate(context) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        ) { Text("Install", style = MaterialTheme.typography.labelMediumEmphasized) }
                        else -> if (isCheckingUpdate) {
                            ExpressiveLoadingSpinner(size = 24.dp)
                        } else {
                            ActionPillButton(
                                label = if (availableUpdate?.isUpdateAvailable == true) "Update" else "Check",
                                onClick = onCheckUpdates,
                            )
                        }
                    }
                },
                onClick = onCheckUpdates,
            )
            if (downloadState is UpdateManager.DownloadState.Downloading) {
                WavyDownloadProgress(
                    progress = downloadState.progress.toFloat() / 100f,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
        }
    }
    item(key = "beta_optin") {
        SettingsSwitch(
            title = "Pre-Release (Beta) Updates",
            icon = Icons.Rounded.Science,
            checked = includePreReleases,
            position = ConnectedGroupPosition.Middle,
            summary = if (includePreReleases) "Checks beta and stable releases" else "Stable releases only",
            onCheckedChange = onTogglePreRelease,
        )
    }
    item(key = "whats_new") {
        val version = UpdateManager.getCurrentVersion(LocalContext.current)
        SettingsItem(
            title = "What's New in v$version",
            icon = Icons.Rounded.AutoAwesome,
            summary = "View changelog & highlights in this release",
            position = ConnectedGroupPosition.Last,
            onClick = { UpdateManager.openWhatsNew() },
        )
    }
}

internal fun LazyListScope.powerToolsSection(onOpenAnimator: () -> Unit) {
    item(key = "cat_power_tools") { SettingsCategory("Power Tools") }
    item(key = "tool_animator") {
        SettingsItem(
            title = "System Speed & Animation Scales",
            icon = Icons.Rounded.Speed,
            summary = "Configure Window, Transition, Duration scales with Motion Sandbox",
            onClick = onOpenAnimator,
        )
    }
}

internal fun LazyListScope.quickSettingsTilesSection(
    onAddCaffeine: () -> Unit,
    onAddSmartNet: () -> Unit,
    onAddNetwork: () -> Unit,
    onAddAnimator: () -> Unit,
) {
    item(key = "cat_tiles") { SettingsCategory("Quick Settings Tiles") }
    item(key = "tile_caffeine") {
        SettingsItem(
            title = "Caffeine Tile",
            icon = Icons.Rounded.LocalCafe,
            summary = "Toggle or cycle keep-awake presets",
            position = ConnectedGroupPosition.First,
            trailing = { ActionPillButton("Add", onAddCaffeine) },
            onClick = onAddCaffeine,
        )
    }
    item(key = "tile_smart_net") {
        SettingsItem(
            title = "Smart Network Tile",
            icon = Icons.Rounded.AutoAwesome,
            summary = "Toggle engine or open Smart Wi-Fi/Data/5G Tray",
            position = ConnectedGroupPosition.Middle,
            trailing = { ActionPillButton("Add", onAddSmartNet) },
            onClick = onAddSmartNet,
        )
    }
    item(key = "tile_network") {
        SettingsItem(
            title = "Network & SIM Tile",
            icon = Icons.Rounded.CellTower,
            summary = "Network Drawer or 1-tap Data SIM switcher",
            position = ConnectedGroupPosition.Middle,
            trailing = { ActionPillButton("Add", onAddNetwork) },
            onClick = onAddNetwork,
        )
    }
    item(key = "tile_animator") {
        SettingsItem(
            title = "Animation Speed Tile",
            icon = Icons.Rounded.Speed,
            summary = "Speed Boost (0.5x) or Animations Off (0.0x)",
            position = ConnectedGroupPosition.Last,
            trailing = { ActionPillButton("Add", onAddAnimator) },
            onClick = onAddAnimator,
        )
    }
}

internal fun LazyListScope.widgetsSection() {
    item(key = "cat_widgets") { SettingsCategory("Home Screen Widgets") }
    val widgets = listOf(
        Triple("DroidMode 4×1 Control Bar", "Caffeine, Smart Net, 5G/SIM & Wi-Fi dock", DroidModeBarWidgetProvider::class.java) to Icons.Rounded.Widgets,
        Triple("Caffeine Widget (2×1)", "Toggle Awake or cycle timeout presets", CaffeineWidgetProvider::class.java) to Icons.Rounded.LocalCafe,
        Triple("App Freezer Widget (2×1)", "One tap freezes or thaws all selected apps", AppFreezerWidgetProvider::class.java) to Icons.Rounded.AcUnit,
        Triple("Smart Network Widget (2×1)", "Toggle engine or open Smart Network Drawer", SmartNetworkWidgetProvider::class.java) to Icons.Rounded.AutoAwesome,
        Triple("Network & Data SIM Widget (2×1)", "5G/4G Mode Drawer & quick Data SIM switch", NetworkSimWidgetProvider::class.java) to Icons.Rounded.CellTower,
        Triple("Wi-Fi Priority Widget (2×1)", "Toggle auto-switch or jump to #1 Wi-Fi", WifiPriorityWidgetProvider::class.java) to Icons.Rounded.Wifi,
    )
    widgets.forEachIndexed { index, (meta, icon) ->
        val (title, summary, providerClass) = meta
        val pos = when (index) {
            0 -> ConnectedGroupPosition.First
            widgets.lastIndex -> ConnectedGroupPosition.Last
            else -> ConnectedGroupPosition.Middle
        }
        item(key = "widget_$index") {
            val context = LocalContext.current
            val pin = { DroidModeWidgetsUpdater.requestPinWidget(context, providerClass, title) }
            SettingsItem(
                title = title,
                icon = icon,
                summary = summary,
                position = pos,
                trailing = { ActionPillButton("Pin", pin) },
                onClick = pin,
            )
        }
    }
}

internal fun LazyListScope.permissionsSection(
    isPrivateSpace: Boolean,
    isPorterRunning: Boolean,
    hasPorterPermission: Boolean,
    hasWriteSecure: Boolean,
    backendName: String,
    porterAvailability: PorterAvailability?,
) {
    item(key = "cat_permissions") { SettingsCategory("System Permissions & Privileges") }
    item(key = "perm_shizuku") {
        val context = LocalContext.current
        val isNotInstalled = porterAvailability is PorterAvailability.NotInstalled
        SettingsItem(
            title = "Porter Service",
            icon = Icons.Rounded.VerifiedUser,
            position = if (isPrivateSpace) ConnectedGroupPosition.Single else ConnectedGroupPosition.First,
            summary = when {
                hasPorterPermission && isPrivateSpace -> "Connected via $backendName · Freezer active"
                hasPorterPermission -> "Connected via $backendName · Full control active"
                isPorterRunning -> "$backendName running · Tap to grant"
                isNotInstalled -> "Not installed · Tap for setup guide"
                else -> "Not running · Tap to open Porter"
            },
            trailing = {
                StatusShape(
                    status = when {
                        hasPorterPermission -> ExpressiveStatus.Success
                        isPorterRunning -> ExpressiveStatus.Warning
                        else -> ExpressiveStatus.Error
                    },
                    size = 28.dp,
                )
            },
            onClick = {
                if (!hasPorterPermission) ShizukuHelper.requestPermission(context)
                else ShizukuHelper.updateState(context)
            },
        )
    }
    if (!isPrivateSpace) {
        item(key = "perm_write_secure") {
            val context = LocalContext.current
            SettingsItem(
                title = "Write Secure Settings",
                icon = Icons.Rounded.Security,
                position = ConnectedGroupPosition.Last,
                summary = if (hasWriteSecure || hasPorterPermission) {
                    "Active · Animation scales unlocked"
                } else {
                    "Not granted · Grant Porter to unlock"
                },
                trailing = {
                    StatusShape(
                        status = if (hasWriteSecure || hasPorterPermission) {
                            ExpressiveStatus.Success
                        } else {
                            ExpressiveStatus.Warning
                        },
                        size = 28.dp,
                    )
                },
                onClick = { ShizukuHelper.updateState(context) },
            )
        }
    }
}

internal fun LazyListScope.aboutSection(
    onOpenAbout: () -> Unit,
    onOpenLicenses: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    item(key = "cat_about") { SettingsCategory("About & Open Source") }
    item(key = "about_app") {
        SettingsItem(
            title = "DroidMode v${UpdateManager.getCurrentVersion(LocalContext.current)}",
            icon = Icons.Rounded.Info,
            summary = "Advanced Android utility suite · Tap for details",
            position = ConnectedGroupPosition.First,
            onClick = onOpenAbout,
        )
    }
    item(key = "about_dev") {
        SettingsItem(
            title = "Developer: zax4r0",
            icon = Icons.Rounded.Person,
            summary = "github.com/zax4r0 · zax4r0.dev",
            position = ConnectedGroupPosition.Middle,
            onClick = { onOpenUrl("https://github.com/zax4r0") },
        )
    }
    item(key = "about_repo") {
        SettingsItem(
            title = "GitHub Repository",
            icon = Icons.Rounded.Code,
            summary = "github.com/zax4r0/DroidMode",
            position = ConnectedGroupPosition.Middle,
            onClick = { onOpenUrl("https://github.com/zax4r0/DroidMode") },
        )
    }
    item(key = "about_license") {
        SettingsItem(
            title = "License",
            icon = Icons.AutoMirrored.Rounded.Article,
            summary = "MIT Open Source License",
            position = ConnectedGroupPosition.Middle,
            onClick = { onOpenUrl("https://opensource.org/licenses/MIT") },
        )
    }
    item(key = "about_third_party") {
        SettingsItem(
            title = "Third-Party Credits & Licenses",
            icon = Icons.Rounded.Gavel,
            summary = "Porter API, ARSCLib, apksig, HiddenApiBypass, AndroidX",
            position = ConnectedGroupPosition.Last,
            onClick = onOpenLicenses,
        )
    }
}

@Composable
private fun ActionPillButton(label: String, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMediumEmphasized)
    }
}
