package dev.zax4r0.droidmode.ui.screens.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.zax4r0.droidmode.ui.components.ExpressiveIconWell
import dev.zax4r0.droidmode.ui.components.ExpressiveLoadingSpinner
import dev.zax4r0.droidmode.ui.components.WavyBusyProgress
import dev.zax4r0.droidmode.ui.components.WavyDownloadProgress
import dev.zax4r0.droidmode.ui.theme.AppSpacing
import dev.zax4r0.droidmode.ui.theme.DroidModeTheme
import dev.zax4r0.droidmode.utils.UpdateManager

/** Borderless tonal OTA update banner surfaced when a newer build is available or downloading. */
@Composable
internal fun OtaQuickBannerCard(
    availableUpdate: UpdateManager.UpdateInfo?,
    downloadState: UpdateManager.DownloadState,
    onOpenSettings: () -> Unit,
    onInstall: () -> Unit,
    onStartDownload: (UpdateManager.UpdateInfo) -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.ScreenHorizontal)
            .clip(shape)
            .clickable(onClick = onOpenSettings),
        shape = shape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
            ) {
                ExpressiveIconWell(icon = Icons.Rounded.SystemUpdate, isActive = true)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val title = when (downloadState) {
                        is UpdateManager.DownloadState.Downloading -> "Downloading Update…"
                        is UpdateManager.DownloadState.Installing -> "Installing v${downloadState.versionName}…"
                        is UpdateManager.DownloadState.ReadyToInstall -> "Update Ready: v${downloadState.versionName}"
                        is UpdateManager.DownloadState.Failed -> "Update Download Failed"
                        UpdateManager.DownloadState.Idle -> "Update Available: v${availableUpdate?.versionName.orEmpty()}"
                    }
                    val sub = when (downloadState) {
                        is UpdateManager.DownloadState.Downloading -> UpdateManager.formatDownloadStatus(downloadState)
                        is UpdateManager.DownloadState.Installing -> "Applying update via Porter…"
                        is UpdateManager.DownloadState.ReadyToInstall -> "Tap Install to apply update now"
                        is UpdateManager.DownloadState.Failed -> downloadState.message
                        UpdateManager.DownloadState.Idle -> availableUpdate?.releaseTitle.orEmpty()
                    }
                    Text(title, style = MaterialTheme.typography.titleSmallEmphasized)
                    if (sub.isNotBlank()) {
                        Text(
                            sub,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                when (downloadState) {
                    is UpdateManager.DownloadState.ReadyToInstall -> Button(
                        onClick = onInstall,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    ) { Text("Install", style = MaterialTheme.typography.labelMediumEmphasized) }
                    is UpdateManager.DownloadState.Installing -> ExpressiveLoadingSpinner(size = 28.dp)
                    is UpdateManager.DownloadState.Downloading -> Text(
                        text = "${downloadState.progress}%",
                        style = DroidModeTheme.text.metric,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    else -> availableUpdate?.takeIf { it.downloadUrl != null }?.let { upd ->
                        Button(
                            onClick = { onStartDownload(upd) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        ) { Text("Download", style = MaterialTheme.typography.labelMediumEmphasized) }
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

/** Shared stepped slider for Window, Transition, and Animator duration scales. */
@Composable
fun AnimationScaleSlider(
    title: String,
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.InlineGap, vertical = AppSpacing.LabelToValue),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(String.format("%.2fx", value), style = DroidModeTheme.text.metric, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0.0f..2.0f,
            steps = 7,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
