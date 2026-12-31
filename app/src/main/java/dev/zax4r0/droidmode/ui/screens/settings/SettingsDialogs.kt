package dev.zax4r0.droidmode.ui.screens.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.R
import dev.zax4r0.droidmode.features.animator.AnimatorTileService
import dev.zax4r0.droidmode.features.caffeine.CaffeineTileService
import dev.zax4r0.droidmode.features.network.DataSimTileService
import dev.zax4r0.droidmode.features.network.NetworkModeTileService
import dev.zax4r0.droidmode.features.smartnet.SmartNetworkController
import dev.zax4r0.droidmode.features.smartnet.SmartNetworkTileService
import dev.zax4r0.droidmode.ui.components.ChoiceDialog
import dev.zax4r0.droidmode.ui.components.ExpressiveIconBadge
import dev.zax4r0.droidmode.ui.components.WavyDownloadProgress
import dev.zax4r0.droidmode.ui.theme.AppSpacing
import dev.zax4r0.droidmode.ui.theme.DroidModeTheme
import dev.zax4r0.droidmode.utils.UpdateManager

@Composable
internal fun CaffeineVariantDialog(
    onDismiss: () -> Unit,
    onAddTile: (Class<*>, String, Int) -> Unit,
) {
    ChoiceDialog(
        title = "Choose Caffeine Tile Variant",
        choices = listOf(
            "Caffeine Toggle (Infinite keep-awake mode)",
            "Caffeine Cycle (Cycle 1m, 5m, 10m, 30m, 1h presets)",
        ),
        selected = 0,
        onDismiss = onDismiss,
        onSelect = {
            onDismiss()
            onAddTile(CaffeineTileService::class.java, "Caffeine", R.drawable.ic_coffee)
        },
    )
}

@Composable
internal fun NetworkVariantDialog(
    onDismiss: () -> Unit,
    onAddTile: (Class<*>, String, Int) -> Unit,
) {
    ChoiceDialog(
        title = "Choose Network Tile Variant",
        choices = listOf(
            "Network Mode Drawer (5G/4G/Auto drawer selector)",
            "Data SIM Switcher (1-tap switch default mobile data SIM)",
        ),
        selected = 0,
        onDismiss = onDismiss,
        onSelect = { idx ->
            onDismiss()
            val targetService = if (idx == 0) NetworkModeTileService::class.java else DataSimTileService::class.java
            val label = if (idx == 0) "Network Mode" else "Data SIM"
            onAddTile(targetService, label, R.drawable.ic_signal_cellular)
        },
    )
}

@Composable
internal fun SmartNetTileDialog(
    onDismiss: () -> Unit,
    onAddTile: (Class<*>, String, Int) -> Unit,
) {
    val context = LocalContext.current
    val modes = SmartNetworkController.TileClickMode.entries
    val selectedIdx = modes.indexOf(SmartNetworkController.tileClickMode.value).coerceAtLeast(0)
    ChoiceDialog(
        title = "Choose Smart Network Tile Behavior",
        choices = modes.map { it.displayName },
        selected = selectedIdx,
        onDismiss = onDismiss,
        onSelect = { idx ->
            onDismiss()
            SmartNetworkController.setTileClickMode(context, modes[idx])
            onAddTile(SmartNetworkTileService::class.java, "Smart Network", R.drawable.ic_smart_network)
        },
    )
}

@Composable
internal fun AnimatorVariantDialog(
    onDismiss: () -> Unit,
    onAddTile: (Class<*>, String, Int) -> Unit,
) {
    ChoiceDialog(
        title = "Choose Animator Tile Variant",
        choices = listOf(
            "Speed Boost (Toggle 0.5x / 1.0x animations)",
            "Animations Off (Toggle 0.0x / 1.0x animations)",
        ),
        selected = 0,
        onDismiss = onDismiss,
        onSelect = {
            onDismiss()
            onAddTile(AnimatorTileService::class.java, "Animator", R.drawable.ic_speed)
        },
    )
}

/** Release notes & background download dialog shown when an OTA update is available. */
@Composable
internal fun UpdateAvailableDialog(
    update: UpdateManager.UpdateInfo,
    downloadState: UpdateManager.DownloadState,
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val context = LocalContext.current
    val isDownloading = downloadState is UpdateManager.DownloadState.Downloading
    val isReadyToInstall = (downloadState as? UpdateManager.DownloadState.ReadyToInstall)?.versionName == update.versionName

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            ExpressiveIconBadge(
                icon = Icons.Rounded.SystemUpdate,
                isActive = true,
                size = 52.dp,
                iconSize = 26.dp,
                activePolygon = MaterialShapes.Sunny,
            )
        },
        title = {
            Text("Update Available: v${update.versionName}", style = MaterialTheme.typography.titleLargeEmphasized)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (update.releaseTitle.isNotBlank()) {
                    Text(update.releaseTitle, style = MaterialTheme.typography.titleSmallEmphasized)
                }
                if (update.releaseNotes.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = update.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(AppSpacing.RowPaddingVertical),
                        )
                    }
                }
                when (downloadState) {
                    is UpdateManager.DownloadState.Downloading -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        WavyDownloadProgress(progress = downloadState.progress.toFloat() / 100f)
                        Text(
                            UpdateManager.formatDownloadStatus(downloadState),
                            style = DroidModeTheme.text.mono,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    is UpdateManager.DownloadState.Failed -> Text(
                        downloadState.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    else -> {}
                }
            }
        },
        confirmButton = {
            when {
                isReadyToInstall -> Button(
                    onClick = { onDismiss(); UpdateManager.installDownloadedUpdate(context) },
                    shape = CircleShape,
                ) { Text("Install Now", style = MaterialTheme.typography.labelLargeEmphasized) }
                update.downloadUrl != null -> Button(
                    onClick = {
                        UpdateManager.startBackgroundDownload(
                            context = context,
                            update = update,
                            onError = { err -> Toast.makeText(context, err, Toast.LENGTH_LONG).show() },
                        )
                    },
                    enabled = !isDownloading,
                    shape = CircleShape,
                ) {
                    Text(
                        if (isDownloading) "Downloading in BG…" else "Download & Install",
                        style = MaterialTheme.typography.labelLargeEmphasized,
                    )
                }
                else -> Button(
                    onClick = { onOpenUrl(update.htmlUrl) },
                    shape = CircleShape,
                ) { Text("View on GitHub", style = MaterialTheme.typography.labelLargeEmphasized) }
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, shape = CircleShape) {
                Text(if (isDownloading) "Hide" else "Later")
            }
        },
    )
}
